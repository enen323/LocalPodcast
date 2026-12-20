package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.Episode;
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
}
