package com.localpodcast.feature.episodes;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.EpisodeRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 测试替身：内存中的剧集仓库，支持筛选、分页与收藏写入。
 */
class FakeEpisodeRepository implements EpisodeRepository {

    final List<EpisodeItem> items = new ArrayList<>();
    final Map<Long, String> categories = new HashMap<>();
    final List<Long> favoriteUpdates = new ArrayList<>();
    final List<EpisodeQuery> queries = new ArrayList<>();
    final Map<Long, String> localFilePaths = new HashMap<>();

    @Override
    public LiveData<List<EpisodeItem>> observeEpisodeItems(EpisodeQuery query) {
        queries.add(query);
        MutableLiveData<List<EpisodeItem>> live = new MutableLiveData<>();
        live.setValue(filter(query));
        return live;
    }

    @Override
    public LiveData<Integer> observeEpisodeCount(EpisodeQuery query) {
        MutableLiveData<Integer> live = new MutableLiveData<>();
        live.setValue(match(query).size());
        return live;
    }

    @Override
    public LiveData<List<Episode>> observeEpisodes(long feedId, int limit, int offset) {
        return new MutableLiveData<>();
    }

    @Override
    public LiveData<List<Episode>> observeAllEpisodes(int limit, int offset) {
        return new MutableLiveData<>();
    }

    @Override
    public LiveData<List<Episode>> observeFavorites() {
        return new MutableLiveData<>();
    }

    @Override
    public LiveData<List<Episode>> search(String query, int limit, int offset) {
        return new MutableLiveData<>();
    }

    @Override
    public Episode findEpisodeById(long episodeId) {
        for (EpisodeItem item : items) {
            if (item.getEpisodeId() == episodeId) {
                return item.getEpisode();
            }
        }
        return null;
    }

    @Override
    public void setFavorite(long episodeId, boolean favorite) {
        favoriteUpdates.add(episodeId);
    }

    @Override
    public void saveProgress(long episodeId, long positionMs, long durationMs, boolean completed) {
    }

    @Override
    public PlaybackProgress findProgress(long episodeId) {
        return null;
    }

    @Override
    public DownloadState findDownloadState(long episodeId) {
        return null;
    }

    @Override
    public String findLocalFilePath(long episodeId) {
        return localFilePaths.get(episodeId);
    }

    private List<EpisodeItem> filter(EpisodeQuery query) {
        List<EpisodeItem> matched = match(query);
        int from = Math.min(query.getOffset(), matched.size());
        int to = Math.min(from + query.getLimit(), matched.size());
        return new ArrayList<>(matched.subList(from, to));
    }

    /** 满足条件的全部剧集（不应用分页）。 */
    private List<EpisodeItem> match(EpisodeQuery query) {
        List<EpisodeItem> matched = new ArrayList<>();
        for (EpisodeItem item : items) {
            if (query.getFeedId() != 0L && item.getEpisode().feedId != query.getFeedId()) {
                continue;
            }
            if (query.getCategory() != null) {
                String category = categories.get(item.getEpisodeId());
                if (!query.getCategory().equals(category)) {
                    continue;
                }
            }
            if (query.getKeyword() != null) {
                String keyword = query.getKeyword();
                boolean matchedKeyword = item.getEpisode().title != null
                        && item.getEpisode().title.contains(keyword);
                if (!matchedKeyword) {
                    continue;
                }
            }
            EpisodeFilter filter = query.getFilter();
            if (filter == EpisodeFilter.UNPLAYED && !item.isUnplayed()) {
                continue;
            }
            if (filter == EpisodeFilter.DOWNLOADED && !item.isDownloaded()) {
                continue;
            }
            if (filter == EpisodeFilter.FAVORITE && !item.isFavorite()) {
                continue;
            }
            matched.add(item);
        }
        return matched;
    }

    /** 追加一条剧集。 */
    EpisodeItem add(long episodeId, long feedId, String title, long publishedAt) {
        Episode episode = new Episode();
        episode.id = episodeId;
        episode.feedId = feedId;
        episode.title = title;
        episode.publishedAt = publishedAt;
        episode.durationMs = 60_000L;
        episode.enclosureUrl = "https://example.com/" + episodeId + ".mp3";
        EpisodeItem item = new EpisodeItem(episode, "播客", 0L, false, null, null, false);
        items.add(item);
        return item;
    }

    /** 标记为收藏。 */
    FakeEpisodeRepository favorite(long episodeId) {
        for (EpisodeItem item : items) {
            if (item.getEpisodeId() == episodeId) {
                item.getEpisode().favorite = true;
            }
        }
        return this;
    }
}
