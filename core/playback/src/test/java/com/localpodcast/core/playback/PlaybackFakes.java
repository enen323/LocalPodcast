package com.localpodcast.core.playback;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackError;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.PlaybackMediaItem;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.model.repository.StatsRepository;
import com.localpodcast.core.model.FeedListeningStat;
import com.localpodcast.core.model.ListeningSession;
import com.localpodcast.core.model.PlaybackHistoryItem;
import com.localpodcast.core.model.StatsSummary;
import com.localpodcast.core.model.UnplayedEpisode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 播放核心测试替身：内存队列、进度仓库、设置仓库、可控时钟与播放器。
 */
public final class PlaybackFakes {

    private PlaybackFakes() {
    }

    /** 可手动推进的时钟。 */
    public static final class FakeClock implements Clock {

        private long now;

        public FakeClock(long start) {
            this.now = start;
        }

        @Override
        public long nowMillis() {
            return now;
        }

        /** 推进时钟。 */
        public void advance(long deltaMs) {
            now += deltaMs;
        }
    }

    /** 可手动触发的延时调度器。 */
    public static final class FakeScheduler implements Scheduler {

        private Runnable pending;

        @Override
        public void postDelayed(Runnable task, long delayMs) {
            pending = task;
        }

        @Override
        public void remove(Runnable task) {
            if (pending == task) {
                pending = null;
            }
        }

        /** 是否存在待执行任务。 */
        public boolean hasPending() {
            return pending != null;
        }

        /** 执行一次待执行任务（模拟一次周期 tick）。 */
        public void tick() {
            Runnable task = pending;
            pending = null;
            if (task != null) {
                task.run();
            }
        }
    }

    /** 内存播放队列。 */
    public static final class FakeQueueRepository implements PlaybackQueueRepository {

        private final MutableLiveData<List<QueueEntry>> queue = new MutableLiveData<>();
        private final List<Long> episodeIds = new ArrayList<>();

        public FakeQueueRepository() {
            queue.setValue(new ArrayList<>());
        }

        private void publish() {
            List<QueueEntry> entries = new ArrayList<>();
            for (int i = 0; i < episodeIds.size(); i++) {
                entries.add(new QueueEntry(episodeIds.get(i), "剧集 " + episodeIds.get(i),
                        "订阅", i, 0L, 60_000L));
            }
            queue.setValue(entries);
        }

        @Override
        public LiveData<List<QueueEntry>> observeQueue() {
            return queue;
        }

        @Override
        public List<QueueEntry> getQueue() {
            return queue.getValue();
        }

        @Override
        public List<QueueEntry> getCommittedQueue() {
            // 测试替身写入是同步的，直接返回当前队列。
            return queue.getValue();
        }

        @Override
        public void replaceQueue(long episodeId) {
            episodeIds.clear();
            episodeIds.add(episodeId);
            publish();
        }

        @Override
        public void insertNext(long episodeId, long currentEpisodeId) {
            episodeIds.remove(Long.valueOf(episodeId));
            int index = episodeIds.indexOf(Long.valueOf(currentEpisodeId));
            int target = index < 0 ? 0 : index + 1;
            episodeIds.add(target, episodeId);
            publish();
        }

        @Override
        public void appendToQueue(long episodeId) {
            if (episodeIds.contains(episodeId)) {
                return;
            }
            episodeIds.add(episodeId);
            publish();
        }

        @Override
        public void removeFromQueue(long episodeId) {
            episodeIds.remove(Long.valueOf(episodeId));
            publish();
        }

        @Override
        public void moveInQueue(int fromIndex, int toIndex) {
            if (fromIndex < 0 || fromIndex >= episodeIds.size()) {
                return;
            }
            int target = Math.max(0, Math.min(episodeIds.size() - 1, toIndex));
            Long moved = episodeIds.remove(fromIndex);
            episodeIds.add(target, moved);
            publish();
        }

        @Override
        public void clearQueue() {
            episodeIds.clear();
            publish();
        }

        /** 当前队列中的剧集 id。 */
        public List<Long> episodeIds() {
            return new ArrayList<>(episodeIds);
        }
    }

    /** 内存播放进度仓库。 */
    public static final class FakeProgressRepository implements PlaybackProgressRepository {

        private final MutableLiveData<PlaybackProgress> observed = new MutableLiveData<>();
        private final Map<Long, PlaybackProgress> entries = new LinkedHashMap<>();
        private int saveCount;

        @Override
        public LiveData<PlaybackProgress> observeProgress(long episodeId) {
            return observed;
        }

        @Override
        public PlaybackProgress findProgress(long episodeId) {
            return entries.get(episodeId);
        }

        @Override
        public PlaybackProgress findMostRecentlyPlayed() {
            PlaybackProgress latest = null;
            for (PlaybackProgress progress : entries.values()) {
                if (latest == null || progress.lastPlayedAt > latest.lastPlayedAt) {
                    latest = progress;
                }
            }
            return latest;
        }

        @Override
        public void save(long episodeId, long positionMs, long durationMs, boolean completed) {
            saveCount++;
            PlaybackProgress existing = entries.get(episodeId);
            PlaybackProgress progress = new PlaybackProgress();
            progress.episodeId = episodeId;
            progress.positionMs = positionMs;
            progress.durationMs = durationMs;
            progress.completed = completed || (existing != null && existing.completed);
            progress.lastPlayedAt = System.currentTimeMillis();
            progress.updatedAt = progress.lastPlayedAt;
            entries.put(episodeId, progress);
        }

        @Override
        public void markCompleted(long episodeId, long durationMs) {
            PlaybackProgress existing = entries.get(episodeId);
            save(episodeId, existing == null ? 0L : existing.positionMs, durationMs, true);
        }

        @Override
        public void reset(long episodeId) {
            entries.remove(episodeId);
        }

        /** 落库次数。 */
        public int saveCount() {
            return saveCount;
        }

        /** 预置一条进度记录。 */
        public void put(long episodeId, long positionMs, long durationMs, boolean completed) {
            PlaybackProgress progress = new PlaybackProgress();
            progress.episodeId = episodeId;
            progress.positionMs = positionMs;
            progress.durationMs = durationMs;
            progress.completed = completed;
            progress.lastPlayedAt = System.currentTimeMillis();
            entries.put(episodeId, progress);
        }
    }

    /** 内存播放设置仓库。 */
    public static final class FakeSettingsRepository implements PlaybackSettingsRepository {

        private PlaybackEnhancements enhancements = PlaybackEnhancements.defaults();
        private SleepTimerOption sleepTimerOption = SleepTimerOption.OFF;
        private PlaybackScene playbackScene = PlaybackScene.NONE;

        @Override
        public PlaybackEnhancements getEnhancements() {
            return enhancements;
        }

        @Override
        public void setEnhancements(PlaybackEnhancements value) {
            enhancements = value == null ? PlaybackEnhancements.defaults() : value;
        }

        @Override
        public float getDefaultSpeed() {
            return enhancements.getDefaultSpeed();
        }

        @Override
        public void setDefaultSpeed(float speed) {
            setEnhancements(new PlaybackEnhancements(speed, enhancements.getSkipIntroMs(),
                    enhancements.getSkipOutroMs(), enhancements.isSkipSilence(),
                    enhancements.getVolumeBoostDb(), enhancements.getResumeAfterPauseMs()));
        }

        @Override
        public SleepTimerOption getSleepTimerOption() {
            return sleepTimerOption;
        }

        @Override
        public void setSleepTimerOption(SleepTimerOption option) {
            sleepTimerOption = option == null ? SleepTimerOption.OFF : option;
        }

        @Override
        public PlaybackScene getPlaybackScene() {
            return playbackScene;
        }

        @Override
        public void setPlaybackScene(PlaybackScene scene) {
            playbackScene = PlaybackScene.normalize(scene);
        }
    }

    /** 内存统计仓库：记录落库的收听会话。 */
    public static final class FakeStatsRepository implements StatsRepository {

        /** 一次落库调用。 */
        public static final class Record {
            public final ListeningSession session;
            public final long feedId;
            public final String feedTitle;
            public final Map<Long, Long> daily;

            Record(ListeningSession session, long feedId, String feedTitle, Map<Long, Long> daily) {
                this.session = session;
                this.feedId = feedId;
                this.feedTitle = feedTitle;
                this.daily = daily == null ? Collections.emptyMap() : daily;
            }
        }

        public final List<Record> records = new ArrayList<>();

        @Override
        public void recordSession(ListeningSession session, long feedId, String feedTitle,
                                  Map<Long, Long> dailyListenedMs) {
            records.add(new Record(session, feedId, feedTitle, dailyListenedMs));
        }

        @Override
        public LiveData<StatsSummary> observeSummary() {
            return new MutableLiveData<>(StatsSummary.empty());
        }

        @Override
        public LiveData<List<FeedListeningStat>> observeFeedRanking() {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public LiveData<List<UnplayedEpisode>> observeUnplayedEpisodes() {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public LiveData<List<PlaybackHistoryItem>> observeHistory() {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public StatsSummary findSummary() {
            return StatsSummary.empty();
        }

        @Override
        public void clearHistory() {
            records.clear();
        }

        @Override
        public void refreshWindow() {
            // 测试替身无需处理
        }

        /** 不同会话（剧集 + 开始时间）的数量：周期落库不会产生新会话。 */
        public int sessionCount() {
            java.util.Set<String> keys = new java.util.LinkedHashSet<>();
            for (Record record : records) {
                keys.add(record.session.episodeId + "@" + record.session.startedAt);
            }
            return keys.size();
        }

        /** 落库的总收听时长（按本地日增量求和）。 */
        public long dailyTotal() {
            long total = 0L;
            for (Record record : records) {
                for (Long value : record.daily.values()) {
                    total += value;
                }
            }
            return total;
        }

        /** 某剧集最后一次落库的累计收听时长。 */
        public long listenedFor(long episodeId) {
            long max = 0L;
            for (Record record : records) {
                if (record.session.episodeId == episodeId) {
                    max = Math.max(max, record.session.listenedMs);
                }
            }
            return max;
        }

        /** 最后一次落库的会话。 */
        public Record lastRecord() {
            return records.isEmpty() ? null : records.get(records.size() - 1);
        }
    }

    /** 可控的播放器替身。 */
    public static final class FakePlayerGateway implements PlayerGateway {

        private Listener listener;
        private long episodeId;
        private String uri;
        private String mimeType;
        private long positionMs;
        private long durationMs;
        private long bufferedMs;
        private boolean playing;
        private int state = STATE_IDLE;
        private float speed = 1.0f;
        private int volumeBoostDb;
        private boolean skipSilence;
        private int prepareCount;
        private int playCount;
        private int pauseCount;
        private int stopCount;
        private float volume = 1.0f;
        private List<PlaybackMediaItem> playlist = new ArrayList<>();
        private int playlistStartIndex = -1;

        @Override
        public void prepare(long episodeId, String uri, String mimeType, long startPositionMs) {
            this.episodeId = episodeId;
            this.uri = uri;
            this.mimeType = mimeType;
            this.positionMs = startPositionMs;
            this.state = STATE_BUFFERING;
            this.prepareCount++;
        }

        @Override
        public void preparePlaylist(List<PlaybackMediaItem> items, int startIndex, long startPositionMs) {
            this.playlist = new ArrayList<>(items);
            this.playlistStartIndex = startIndex;
            PlayerGateway.super.preparePlaylist(items, startIndex, startPositionMs);
        }

        @Override
        public void updatePlaylist(List<PlaybackMediaItem> items, int currentIndex) {
            this.playlist = new ArrayList<>(items);
            this.playlistStartIndex = currentIndex;
        }

        @Override
        public void play() {
            playing = true;
            playCount++;
        }

        @Override
        public void pause() {
            playing = false;
            pauseCount++;
        }

        @Override
        public void stop() {
            playing = false;
            state = STATE_IDLE;
            stopCount++;
        }

        @Override
        public void seekTo(long positionMs) {
            this.positionMs = Math.max(0L, positionMs);
        }

        @Override
        public long getPositionMs() {
            return positionMs;
        }

        @Override
        public long getDurationMs() {
            return durationMs;
        }

        @Override
        public long getBufferedPositionMs() {
            return bufferedMs;
        }

        @Override
        public boolean isPlaying() {
            return playing;
        }

        @Override
        public int getState() {
            return state;
        }

        @Override
        public void setSpeed(float value) {
            this.speed = value;
        }

        @Override
        public void setVolume(float value) {
            this.volume = value;
        }

        /** 当前音量。 */
        public float volume() {
            return volume;
        }

        /** 最近一次装载的播放列表。 */
        public List<PlaybackMediaItem> playlist() {
            return playlist;
        }

        /** 最近一次装载的播放列表中当前项的下标。 */
        public int playlistStartIndex() {
            return playlistStartIndex;
        }

        @Override
        public void setVolumeBoostDb(int gainDb) {
            this.volumeBoostDb = gainDb;
        }

        @Override
        public void setSkipSilence(boolean enabled) {
            this.skipSilence = enabled;
        }

        @Override
        public void setListener(Listener listener) {
            this.listener = listener;
        }

        /** 触发状态变化回调。 */
        public void emitState(int newState) {
            state = newState;
            if (listener != null) {
                listener.onStateChanged(newState);
            }
        }

        /** 触发播放状态回调。 */
        public void emitPlaying(boolean value) {
            playing = value;
            if (listener != null) {
                listener.onIsPlayingChanged(value);
            }
        }

        /** 触发跳转回调。 */
        public void emitDiscontinuity(long newPositionMs) {
            positionMs = newPositionMs;
            if (listener != null) {
                listener.onPositionDiscontinuity(newPositionMs);
            }
        }

        /** 触发播放结束回调。 */
        public void emitEnded() {
            if (listener != null) {
                listener.onMediaEnded();
            }
        }

        /** 触发错误回调。 */
        public void emitError(PlaybackError error) {
            if (listener != null) {
                listener.onError(error);
            }
        }

        /** 设置媒体时长。 */
        public void setDurationMs(long value) {
            durationMs = value;
        }

        /** 设置播放位置。 */
        public void setPositionMs(long value) {
            positionMs = value;
        }

        /** 当前倍速。 */
        public float speed() {
            return speed;
        }

        /** 音量增强增益。 */
        public int volumeBoostDb() {
            return volumeBoostDb;
        }

        /** 是否跳过静音。 */
        public boolean skipSilence() {
            return skipSilence;
        }

        /** 装载次数。 */
        public int prepareCount() {
            return prepareCount;
        }

        /** 播放次数。 */
        public int playCount() {
            return playCount;
        }

        /** 暂停次数。 */
        public int pauseCount() {
            return pauseCount;
        }

        /** 停止次数。 */
        public int stopCount() {
            return stopCount;
        }

        /** 已装载的剧集 id。 */
        public long preparedEpisodeId() {
            return episodeId;
        }

        /** 已装载的地址。 */
        public String preparedUri() {
            return uri;
        }

        /** 已装载的 MIME 类型。 */
        public String preparedMimeType() {
            return mimeType;
        }
    }
}
