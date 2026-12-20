package com.localpodcast.core.database.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.dao.EpisodeDao;
import com.localpodcast.core.database.dao.PlaybackProgressDao;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.database.mapper.DomainMappers;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.EpisodeRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * 剧集仓库实现：读取走 Room LiveData，写入（收藏、进度）进入写队列。
 */
public final class EpisodeRepositoryImpl implements EpisodeRepository {

    /** 每页剧集数量。 */
    public static final int PAGE_SIZE = 20;

    private final EpisodeDao episodeDao;
    private final PlaybackProgressDao progressDao;
    private final WriteQueue writeQueue;
    private final Clock clock;

    public EpisodeRepositoryImpl(AppDatabase database, WriteQueue writeQueue, Clock clock) {
        this.episodeDao = database.episodeDao();
        this.progressDao = database.playbackProgressDao();
        this.writeQueue = writeQueue;
        this.clock = clock;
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
    public Episode findEpisodeById(long episodeId) {
        EpisodeEntity entity = episodeDao.findById(episodeId);
        return entity == null ? null : DomainMappers.toDomain(entity);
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
