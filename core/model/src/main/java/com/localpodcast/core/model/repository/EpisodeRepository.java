package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.PlaybackProgress;

import java.util.List;

/**
 * 剧集仓库接口。
 */
public interface EpisodeRepository {

    /** 观察某订阅下的剧集（按发布时间倒序，分页）。 */
    LiveData<List<Episode>> observeEpisodes(long feedId, int limit, int offset);

    /** 观察全部剧集（按发布时间倒序，分页）。 */
    LiveData<List<Episode>> observeAllEpisodes(int limit, int offset);

    /** 观察收藏的剧集。 */
    LiveData<List<Episode>> observeFavorites();

    /** 搜索剧集（标题、简介、订阅标题，大小写不敏感）。 */
    LiveData<List<Episode>> search(String query, int limit, int offset);

    /** 按 id 查询剧集（阻塞读）。 */
    Episode findEpisodeById(long episodeId);

    /** 收藏 / 取消收藏。 */
    void setFavorite(long episodeId, boolean favorite);

    /** 保存播放进度与完成状态。 */
    void saveProgress(long episodeId, long positionMs, long durationMs, boolean completed);

    /** 查询播放进度（阻塞读）。 */
    PlaybackProgress findProgress(long episodeId);

    /**
     * 观察满足查询条件的剧集列表条目。
     *
     * <p>条目包含播放进度与下载状态；筛选口径与 {@link #observeEpisodeCount(EpisodeQuery)} 一致。
     */
    LiveData<List<EpisodeItem>> observeEpisodeItems(EpisodeQuery query);

    /**
     * 观察满足查询条件的剧集总数。
     *
     * <p>口径与列表查询完全一致（含“已下载”的本地文件校验）。
     */
    LiveData<Integer> observeEpisodeCount(EpisodeQuery query);

    /**
     * 查询剧集的下载状态；没有下载记录时返回 null。
     */
    DownloadState findDownloadState(long episodeId);

    /**
     * 查询剧集已下载完成的本地文件路径。
     *
     * <p>只有下载状态为完成且本地文件真实存在时返回路径，否则返回 null，
     * 用于播放时优先使用本地文件。
     */
    String findLocalFilePath(long episodeId);

    /**
     * 校验剧集的本地文件是否仍然存在。
     *
     * <p>下载记录为已完成但文件缺失时，会把下载状态修正为失败并记录原因，
     * 避免数据库与文件系统长期不一致。
     *
     * <p>默认实现按“本地文件路径是否存在”给出结论；需要顺带修正下载状态的实现
     * 应当覆盖本方法。
     *
     * @param episodeId 剧集 id
     * @return 本地媒体可用性校验结果
     */
    default LocalMediaCheck checkLocalMedia(long episodeId) {
        String path = findLocalFilePath(episodeId);
        return path == null ? LocalMediaCheck.none() : LocalMediaCheck.available(path);
    }
}
