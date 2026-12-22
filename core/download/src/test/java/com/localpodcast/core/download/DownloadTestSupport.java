package com.localpodcast.core.download;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.EpisodeRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 下载模块测试替身：剧集仓库、设置仓库、空间检查、播放守卫与固定时钟。
 */
public final class DownloadTestSupport {

    private DownloadTestSupport() {
    }

    /** 固定时钟。 */
    public static final class FixedClock implements Clock {

        private final AtomicLong now;

        public FixedClock(long now) {
            this.now = new AtomicLong(now);
        }

        @Override
        public long nowMillis() {
            return now.get();
        }

        public void set(long value) {
            now.set(value);
        }

        public void advance(long delta) {
            now.addAndGet(delta);
        }
    }

    /** 内存剧集仓库。 */
    public static final class FakeEpisodeRepository implements EpisodeRepository {

        private final Map<Long, Episode> episodes = new HashMap<>();
        private final MutableLiveData<List<Episode>> liveData =
                new MutableLiveData<>(Collections.emptyList());

        /** 新增剧集并返回 id。 */
        public long addEpisode(long id, String enclosureUrl, Long sizeBytes) {
            Episode episode = new Episode();
            episode.id = id;
            episode.feedId = 1L;
            episode.guid = "guid-" + id;
            episode.title = "剧集 " + id;
            episode.enclosureUrl = enclosureUrl;
            episode.mimeType = "audio/mpeg";
            episode.sizeBytes = sizeBytes;
            episodes.put(id, episode);
            liveData.setValue(new ArrayList<>(episodes.values()));
            return id;
        }

        @Override
        public Episode findEpisodeById(long episodeId) {
            return episodes.get(episodeId);
        }

        @Override
        public void setFavorite(long episodeId, boolean favorite) {
            Episode episode = episodes.get(episodeId);
            if (episode != null) {
                episode.favorite = favorite;
            }
        }

        @Override
        public void saveProgress(long episodeId, long positionMs, long durationMs, boolean completed) {
            // 测试替身不落库
        }

        @Override
        public PlaybackProgress findProgress(long episodeId) {
            return null;
        }

        @Override
        public LiveData<List<Episode>> observeEpisodes(long feedId, int limit, int offset) {
            return liveData;
        }

        @Override
        public LiveData<List<Episode>> observeAllEpisodes(int limit, int offset) {
            return liveData;
        }

        @Override
        public LiveData<List<Episode>> observeFavorites() {
            return liveData;
        }

        @Override
        public LiveData<List<Episode>> search(String query, int limit, int offset) {
            return liveData;
        }

        @Override
        public LiveData<List<EpisodeItem>> observeEpisodeItems(EpisodeQuery query) {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public LiveData<Integer> observeEpisodeCount(EpisodeQuery query) {
            return new MutableLiveData<>(0);
        }

        @Override
        public DownloadState findDownloadState(long episodeId) {
            return null;
        }

        @Override
        public String findLocalFilePath(long episodeId) {
            return null;
        }

        @Override
        public LocalMediaCheck checkLocalMedia(long episodeId) {
            return LocalMediaCheck.none();
        }
    }

    /** 内存下载设置仓库。 */
    public static final class FakeDownloadSettingsRepository implements DownloadSettingsRepository {

        private long quotaBytes = 1024L * 1024L * 1024L;
        private boolean autoCleanupEnabled;
        private int keepUnplayed = 3;
        private int deleteAfterDays = 7;
        private boolean wifiOnly = true;

        @Override
        public long getDownloadQuotaBytes() {
            return quotaBytes;
        }

        @Override
        public void setDownloadQuotaBytes(long bytes) {
            quotaBytes = bytes;
        }

        @Override
        public boolean isAutoCleanupEnabled() {
            return autoCleanupEnabled;
        }

        @Override
        public void setAutoCleanupEnabled(boolean enabled) {
            autoCleanupEnabled = enabled;
        }

        @Override
        public int getAutoCleanupKeepUnplayed() {
            return keepUnplayed;
        }

        @Override
        public void setAutoCleanupKeepUnplayed(int count) {
            keepUnplayed = count;
        }

        @Override
        public int getAutoCleanupDeleteAfterDays() {
            return deleteAfterDays;
        }

        @Override
        public void setAutoCleanupDeleteAfterDays(int days) {
            deleteAfterDays = days;
        }

        @Override
        public boolean isAutoDownloadWifiOnly() {
            return wifiOnly;
        }

        @Override
        public void setAutoDownloadWifiOnly(boolean wifiOnly) {
            this.wifiOnly = wifiOnly;
        }
    }

    /** 可注入的网络可用性。 */
    public static final class FakeNetworkAvailability implements NetworkAvailability {

        private boolean connected = true;
        private boolean unmetered = true;

        /** 设置网络是否可用。 */
        public void setConnected(boolean value) {
            connected = value;
        }

        /** 设置当前网络是否不计费。 */
        public void setUnmetered(boolean value) {
            unmetered = value;
        }

        @Override
        public boolean isConnected() {
            return connected;
        }

        @Override
        public boolean isUnmetered() {
            return unmetered;
        }
    }

    /** 可注入的设备空间。 */
    public static final class FakeStorageSpaceChecker implements StorageSpaceChecker {

        private long availableBytes = Long.MAX_VALUE;

        public FakeStorageSpaceChecker(long availableBytes) {
            this.availableBytes = availableBytes;
        }

        public void setAvailableBytes(long value) {
            availableBytes = value;
        }

        @Override
        public long availableBytes() {
            return availableBytes;
        }
    }

    /** 可注入的播放守卫。 */
    public static final class FakeDownloadGuard implements DownloadGuard {

        private final java.util.Set<Long> playing = new java.util.HashSet<>();
        private final List<Long> removed = new ArrayList<>();

        @Override
        public boolean isCurrentlyPlaying(long episodeId) {
            return playing.contains(episodeId);
        }

        @Override
        public void onLocalFileRemoved(long episodeId) {
            removed.add(episodeId);
        }

        /** 标记为正在播放。 */
        public void setPlaying(long episodeId, boolean value) {
            if (value) {
                playing.add(episodeId);
            } else {
                playing.remove(episodeId);
            }
        }

        /** 收到"本地文件被删除"通知的剧集。 */
        public List<Long> getRemoved() {
            return removed;
        }
    }
}
