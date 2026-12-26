package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.EpisodeDao;
import com.localpodcast.core.database.dao.PlaybackProgressDao;
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.EpisodeListRow;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.database.mapper.DomainMappers;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.EpisodeRepository;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * 剧集仓库实现：读取走 Room LiveData，写入（收藏、进度）进入写队列。
 *
 * <p>列表查询把剧集、播放进度与下载任务联表读取，筛选口径与计数使用同一套条件；
 * “已下载”额外校验本地文件是否存在。
 */
public final class EpisodeRepositoryImpl implements EpisodeRepository {

    /** 每页剧集数量。 */
    public static final int PAGE_SIZE = 20;

    private final AppDatabase database;
    private final EpisodeDao episodeDao;
    private final PlaybackProgressDao progressDao;
    private final WriteQueue writeQueue;
    private final Clock clock;
    private final ExecutorService fileCheckExecutor;

    public EpisodeRepositoryImpl(AppDatabase database, WriteQueue writeQueue, Clock clock) {
        this.database = database;
        this.episodeDao = database.episodeDao();
        this.progressDao = database.playbackProgressDao();
        this.writeQueue = writeQueue;
        this.clock = clock;
        this.fileCheckExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "podcast-file-check");
                thread.setDaemon(true);
                return thread;
            }
        });
    }

    @Override
    public LiveData<List<Episode>> observeEpisodes(long feedId, int limit, int offset) {
        return Transformations.map(episodeDao.observeByFeed(feedId, limit, offset),
                entities -> map(entities));
    }

    @Override
    public LiveData<List<Episode>> observeAllEpisodes(int limit, int offset) {
        return Transformations.map(episodeDao.observeAll(limit, offset), entities -> map(entities));
    }

    @Override
    public LiveData<List<Episode>> observeFavorites() {
        return Transformations.map(episodeDao.observeFavorites(), entities -> map(entities));
    }

    @Override
    public LiveData<List<Episode>> search(String query, int limit, int offset) {
        String pattern = escapeLike(query == null ? "" : query.trim());
        return Transformations.map(episodeDao.search(pattern, limit, offset), entities -> map(entities));
    }

    @Override
    public LiveData<List<EpisodeItem>> observeEpisodeItems(EpisodeQuery query) {
        EpisodeQuery effective = query == null ? EpisodeQuery.builder().build() : query;
        if (effective.getFilter() != EpisodeFilter.DOWNLOADED) {
            return mapRows(episodeDao.observeList(effective.getFeedId(), effective.getCategory(),
                    Category.UNCLASSIFIED, effective.getKeyword(),
                    escapeLike(effective.getKeyword() == null ? "" : effective.getKeyword()),
                    effective.getFilter().name(), effective.getLimit(), effective.getOffset()));
        }
        LiveData<List<EpisodeItem>> all = mapRows(episodeDao.observeList(effective.getFeedId(),
                effective.getCategory(), Category.UNCLASSIFIED, effective.getKeyword(),
                escapeLike(effective.getKeyword() == null ? "" : effective.getKeyword()),
                EpisodeFilter.DOWNLOADED.name(), -1, 0));
        return Transformations.map(all, items -> sliceDownloaded(items, effective));
    }

    @Override
    public LiveData<Integer> observeEpisodeCount(EpisodeQuery query) {
        EpisodeQuery effective = query == null ? EpisodeQuery.builder().build() : query;
        if (effective.getFilter() != EpisodeFilter.DOWNLOADED) {
            return episodeDao.observeCount(effective.getFeedId(), effective.getCategory(),
                    Category.UNCLASSIFIED, effective.getKeyword(),
                    escapeLike(effective.getKeyword() == null ? "" : effective.getKeyword()),
                    effective.getFilter().name());
        }
        LiveData<List<EpisodeItem>> all = mapRows(episodeDao.observeList(effective.getFeedId(),
                effective.getCategory(), Category.UNCLASSIFIED, effective.getKeyword(),
                escapeLike(effective.getKeyword() == null ? "" : effective.getKeyword()),
                EpisodeFilter.DOWNLOADED.name(), -1, 0));
        return Transformations.map(all, items -> {
            if (items == null) {
                return 0;
            }
            int count = 0;
            for (EpisodeItem item : items) {
                if (item.isDownloaded()) {
                    count++;
                }
            }
            return count;
        });
    }

    @Override
    public DownloadState findDownloadState(long episodeId) {
        DownloadTaskEntity task = database.downloadTaskDao().findByEpisode(episodeId);
        if (task == null) {
            return null;
        }
        try {
            return DownloadState.valueOf(task.state.name());
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public Episode findEpisodeById(long episodeId) {
        EpisodeEntity entity = episodeDao.findById(episodeId);
        return entity == null ? null : DomainMappers.toDomain(entity);
    }

    @Override
    public String findLocalFilePath(long episodeId) {
        LocalMediaCheck check = checkLocalMedia(episodeId);
        return check.isAvailable() ? check.getLocalPath() : null;
    }

    @Override
    public LocalMediaCheck checkLocalMedia(long episodeId) {
        DownloadTaskEntity task = database.downloadTaskDao().findByEpisode(episodeId);
        if (task == null) {
            return LocalMediaCheck.none();
        }
        if (task.state != DownloadState.COMPLETED) {
            return LocalMediaCheck.pending();
        }
        if (task.localPath == null || task.localPath.trim().isEmpty()) {
            markLocalFileMissing(task, "下载记录缺少文件路径");
            return LocalMediaCheck.missing("下载记录缺少文件路径，请重新下载");
        }
        if (fileExists(task.localPath)) {
            return LocalMediaCheck.available(task.localPath);
        }
        // 下载记录为已完成但文件缺失：修正状态并记录原因，界面据此提示重新下载。
        markLocalFileMissing(task, "本地文件缺失：" + task.localPath);
        return LocalMediaCheck.missing("本地文件缺失，请重新下载");
    }

    /** 把"已完成但文件缺失"的下载任务修正为失败并记录原因。 */
    private void markLocalFileMissing(DownloadTaskEntity task, String reason) {
        task.state = DownloadState.FAILED;
        task.errorMessage = reason;
        task.updatedAt = clock.nowMillis();
        writeQueue.submit(() -> database.downloadTaskDao().upsert(task));
    }

    @Override
    public void setFavorite(long episodeId, boolean favorite) {
        long now = clock.nowMillis();
        write(() -> episodeDao.updateFavorite(episodeId, favorite, now));
    }

    @Override
    public void saveProgress(long episodeId, long positionMs, long durationMs, boolean completed) {
        long now = clock.nowMillis();
        write(() -> {
            PlaybackProgressEntity progress = new PlaybackProgressEntity();
            progress.episodeId = episodeId;
            progress.positionMs = positionMs;
            progress.durationMs = durationMs;
            progress.completed = completed;
            progress.lastPlayedAt = now;
            progress.updatedAt = now;
            progressDao.upsert(progress);
        });
    }

    @Override
    public PlaybackProgress findProgress(long episodeId) {
        PlaybackProgressEntity entity = progressDao.findByEpisode(episodeId);
        return entity == null ? null : DomainMappers.toDomain(entity);
    }

    /** 行数据转条目：本地文件校验在后台线程完成。 */
    private LiveData<List<EpisodeItem>> mapRows(LiveData<List<EpisodeListRow>> source) {
        MediatorLiveData<List<EpisodeItem>> result = new MediatorLiveData<>();
        result.addSource(source, rows -> {
            List<EpisodeListRow> snapshot = rows == null
                    ? Collections.emptyList() : new ArrayList<>(rows);
            fileCheckExecutor.execute(() -> result.postValue(toItems(snapshot)));
        });
        return result;
    }

    private static List<EpisodeItem> toItems(List<EpisodeListRow> rows) {
        List<EpisodeItem> items = new ArrayList<>(rows.size());
        for (EpisodeListRow row : rows) {
            Episode episode = DomainMappers.toDomain(row.episode);
            long positionMs = row.positionMs == null ? 0L : row.positionMs;
            boolean completed = Boolean.TRUE.equals(row.completed);
            DownloadState state = parseState(row.downloadState);
            boolean fileExists = fileExists(row.localPath);
            items.add(new EpisodeItem(episode, row.feedTitle, positionMs, completed, state,
                    row.localPath, fileExists));
        }
        return Collections.unmodifiableList(items);
    }

    /** “已下载”口径：本地文件校验通过后再分页。 */
    private static List<EpisodeItem> sliceDownloaded(List<EpisodeItem> items, EpisodeQuery query) {
        List<EpisodeItem> downloaded = new ArrayList<>();
        if (items != null) {
            for (EpisodeItem item : items) {
                if (item.isDownloaded()) {
                    downloaded.add(item);
                }
            }
        }
        int from = Math.min(query.getOffset(), downloaded.size());
        int to = Math.min(from + query.getLimit(), downloaded.size());
        return Collections.unmodifiableList(new ArrayList<>(downloaded.subList(from, to)));
    }

    private static DownloadState parseState(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return DownloadState.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static boolean fileExists(String path) {
        if (path == null || path.trim().isEmpty()) {
            return false;
        }
        try {
            File file = new File(path);
            return file.isFile() && file.canRead();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static List<Episode> map(List<EpisodeEntity> entities) {
        List<Episode> result = new ArrayList<>();
        if (entities == null) {
            return result;
        }
        for (EpisodeEntity entity : entities) {
            result.add(DomainMappers.toDomain(entity));
        }
        return result;
    }

    /** 转义 LIKE 通配符，避免用户输入的 % 与 _ 被当作通配符。 */
    static String escapeLike(String raw) {
        StringBuilder builder = new StringBuilder("%");
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '%' || c == '_' || c == '!') {
                builder.append('!');
            }
            builder.append(c);
        }
        return builder.append('%').toString();
    }

    private void write(Runnable task) {
        try {
            writeQueue.submitAndWait(() -> {
                task.run();
                return null;
            });
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("写操作失败", e);
        }
    }
}
