package com.localpodcast.feature.player;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.event.Event;
import com.localpodcast.core.model.Chapter;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.NotesRepository;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.parser.subtitle.SubtitleFormat;
import com.localpodcast.core.playback.PlaybackController;

import java.util.Collections;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * 播放器页 ViewModel。
 *
 * <p>汇总播放核心、章节、字幕、定时与队列状态为不可变的 {@link PlayerUiState}；
 * 界面只读观察该状态，因此旋转或重建后状态不会漂移。
 * 所有播放操作都转发给 {@link PlaybackController}，页面本身不持有播放器。
 */
@HiltViewModel
public class PlayerViewModel extends ViewModel {

    private final PlaybackController controller;
    private final EpisodeRepository episodeRepository;
    private final FeedRepository feedRepository;
    private final PlaybackSettingsRepository settingsRepository;
    private final TaskRunner taskRunner;
    private final NotesRepository notesRepository;

    private final MediatorLiveData<PlayerUiState> state = new MediatorLiveData<>();
    private final MutableLiveData<List<Chapter>> chapters =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<DownloadState> downloadState = new MutableLiveData<>();
    private final MutableLiveData<PlaybackEnhancements> globalEnhancements =
            new MutableLiveData<>(PlaybackEnhancements.defaults());
    private final MutableLiveData<PlaybackPreferences> feedPreferences =
            new MutableLiveData<>(PlaybackPreferences.followGlobal());
    private final MutableLiveData<Event<String>> messages = new MutableLiveData<>();

    private PlaybackState playbackState = PlaybackState.empty();
    private boolean subtitlesEnabled;
    private String subtitleText;
    private SleepTimerOption sleepTimerOption = SleepTimerOption.OFF;
    private int queueSize;
    private long loadedEpisodeId = -1L;
    private long loadedFeedId = -1L;

    /** 测试与旧调用方使用：不含笔记仓储时书签/剪藏操作为空操作。 */
    public PlayerViewModel(PlaybackController controller,
                           EpisodeRepository episodeRepository,
                           FeedRepository feedRepository,
                           PlaybackSettingsRepository settingsRepository,
                           TaskRunner taskRunner) {
        this(controller, episodeRepository, feedRepository, settingsRepository, taskRunner, null);
    }

    @Inject
    public PlayerViewModel(PlaybackController controller,
                           EpisodeRepository episodeRepository,
                           FeedRepository feedRepository,
                           PlaybackSettingsRepository settingsRepository,
                           TaskRunner taskRunner,
                           NotesRepository notesRepository) {
        this.controller = controller;
        this.episodeRepository = episodeRepository;
        this.feedRepository = feedRepository;
        this.settingsRepository = settingsRepository;
        this.taskRunner = taskRunner;
        this.notesRepository = notesRepository;
        observeSources();
        reloadGlobalEnhancements();
        // 先发布一份空状态，界面无需处理 null 状态。
        publishState();
    }

    /** 播放器界面状态。 */
    public LiveData<PlayerUiState> getState() {
        return state;
    }

    /** 当前剧集的章节列表。 */
    public LiveData<List<Chapter>> getChapters() {
        return chapters;
    }

    /** 全局播放增强设置。 */
    public LiveData<PlaybackEnhancements> getGlobalEnhancements() {
        return globalEnhancements;
    }

    /** 当前订阅的播放偏好覆盖。 */
    public LiveData<PlaybackPreferences> getFeedPreferences() {
        return feedPreferences;
    }

    /** 一次性提示消息。 */
    public LiveData<Event<String>> getMessages() {
        return messages;
    }

    /** 当前播放场景。 */
    public LiveData<PlaybackScene> getPlaybackScene() {
        return controller.getPlaybackScene();
    }

    // ------------------------------------------------------------ 播放操作

    /** 播放 / 暂停切换。 */
    public void togglePlayPause() {
        controller.togglePlayPause();
    }

    /** 跳转到指定位置（毫秒）。 */
    public void seekTo(long positionMs) {
        controller.seekTo(positionMs);
    }

    /** 后退固定时长。 */
    public void skipBack(long deltaMs) {
        long position = playbackState.getPositionMs();
        controller.seekTo(Math.max(0L, position - deltaMs));
    }

    /** 前进固定时长。 */
    public void skipForward(long deltaMs) {
        long position = playbackState.getPositionMs();
        long duration = playbackState.getDurationMs();
        long target = position + deltaMs;
        if (duration > 0L) {
            target = Math.min(target, duration);
        }
        controller.seekTo(Math.max(0L, target));
    }

    /** 跳转到章节起点。 */
    public void playChapter(Chapter chapter) {
        if (chapter == null) {
            return;
        }
        controller.seekTo(Math.max(0L, chapter.getStartMs()));
    }

    /** 设置倍速：立即生效且不中断。 */
    public void setSpeed(float speed) {
        controller.setSpeed(speed);
    }

    /** 设置睡眠定时。 */
    public void setSleepTimer(SleepTimerOption option) {
        controller.setSleepTimer(option);
    }

    /** 取消睡眠定时。 */
    public void cancelSleepTimer() {
        controller.cancelSleepTimer();
    }

    /** 切换字幕显示。 */
    public void toggleSubtitles() {
        boolean next = !subtitlesEnabled;
        controller.setSubtitlesEnabled(next);
        subtitlesEnabled = next;
        publishState();
    }

    /** 使用本地字幕文件内容替换当前字幕轨。 */
    public void applyLocalSubtitle(String content, SubtitleFormat format) {
        controller.applyLocalSubtitle(content, format);
        publishState();
    }

    /** 是否有可用字幕。 */
    public boolean hasSubtitles() {
        return controller.hasSubtitles();
    }

    /** 重试当前播放。 */
    public void retry() {
        controller.retry();
    }

    /** 在当前播放位置添加时间点书签。 */
    public void addBookmark(String title, String note) {
        if (notesRepository == null) {
            return;
        }
        long episodeId = playbackState.getEpisodeId();
        long positionMs = playbackState.getPositionMs();
        if (episodeId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            notesRepository.addBookmark(episodeId, positionMs, title, note);
            messages.postValue(new Event<>("书签已添加"));
        });
    }

    /** 添加精彩片段剪藏；起止时间非法时提示错误。 */
    public void addClip(long startMs, long endMs, String title, String note) {
        if (notesRepository == null) {
            return;
        }
        long episodeId = playbackState.getEpisodeId();
        if (episodeId <= 0L) {
            return;
        }
        taskRunner.execute(() -> {
            try {
                notesRepository.addClip(episodeId, startMs, endMs, title, note);
                messages.postValue(new Event<>("片段已保存"));
            } catch (IllegalArgumentException e) {
                messages.postValue(new Event<>(e.getMessage() == null
                        ? "片段结束时间必须晚于开始时间" : e.getMessage()));
            }
        });
    }

    // ------------------------------------------------------------ 播放增强

    /** 更新全局播放增强设置，并立即作用于当前播放。 */
    public void updateGlobalEnhancements(PlaybackEnhancements enhancements) {
        controller.updateGlobalEnhancements(enhancements);
        globalEnhancements.setValue(enhancements == null
                ? PlaybackEnhancements.defaults() : enhancements);
    }

    /** 切换播放场景，并立即作用于当前播放。 */
    public void setPlaybackScene(PlaybackScene scene) {
        controller.setPlaybackScene(scene);
    }

    /** 更新当前订阅的播放偏好覆盖，并立即作用于当前播放。 */
    public void updateFeedPreferences(PlaybackPreferences preferences) {
        long feedId = controller.getCurrentFeedId();
        if (feedId <= 0L) {
            return;
        }
        PlaybackPreferences target = preferences == null
                ? PlaybackPreferences.followGlobal() : preferences;
        controller.updateFeedPreferences(feedId, target);
        feedPreferences.setValue(target);
    }

    // ------------------------------------------------------------ 内部实现

    /** 订阅播放核心的各个状态源。 */
    private void observeSources() {
        state.addSource(controller.getState(), value -> {
            playbackState = value == null ? PlaybackState.empty() : value;
            syncEpisode(playbackState.getEpisodeId());
            syncFeedPreferences();
            publishState();
        });
        state.addSource(controller.getChapters(), value -> {
            chapters.setValue(value == null ? Collections.emptyList() : value);
            publishState();
        });
        state.addSource(controller.getSubtitleText(), value -> {
            subtitleText = value;
            publishState();
        });
        state.addSource(controller.getSubtitlesEnabled(), value -> {
            subtitlesEnabled = Boolean.TRUE.equals(value);
            publishState();
        });
        state.addSource(controller.getSleepTimerOption(), value -> {
            sleepTimerOption = value == null ? SleepTimerOption.OFF : value;
            publishState();
        });
        state.addSource(controller.getQueue(), value -> {
            queueSize = value == null ? 0 : value.size();
            publishState();
        });
        state.addSource(downloadState, value -> publishState());
    }

    /** 剧集切换时刷新下载状态与订阅偏好。 */
    private void syncEpisode(long episodeId) {
        if (episodeId == loadedEpisodeId) {
            return;
        }
        loadedEpisodeId = episodeId;
        if (episodeId <= 0L) {
            downloadState.setValue(null);
            return;
        }
        taskRunner.execute(() ->
                downloadState.postValue(episodeRepository.findDownloadState(episodeId)));
    }

    /** 读取全局播放增强设置。 */
    private void reloadGlobalEnhancements() {
        taskRunner.execute(() ->
                globalEnhancements.postValue(settingsRepository.getEnhancements()));
    }

    /**
     * 读取当前订阅的播放偏好覆盖。
     *
     * <p>订阅未变化时不会重复读取，避免界面观察与刷新之间形成回环。
     */
    public void reloadFeedPreferences() {
        syncFeedPreferences();
    }

    /**
     * 当前订阅变化时重新读取播放偏好覆盖。
     *
     * <p>只在订阅 id 变化时读取一次；没有当前订阅时发布“跟随全局”。
     * 重复调用不会产生新的发布，因此界面可以安全地反复触发刷新。
     */
    private void syncFeedPreferences() {
        long feedId = controller.getCurrentFeedId();
        if (feedId == loadedFeedId) {
            return;
        }
        loadedFeedId = feedId;
        if (feedId <= 0L) {
            feedPreferences.setValue(PlaybackPreferences.followGlobal());
            return;
        }
        taskRunner.execute(() -> {
            PlaybackPreferences preferences = feedRepository.findPlaybackPreferences(feedId);
            PlaybackPreferences target = preferences == null
                    ? PlaybackPreferences.followGlobal() : preferences;
            if (target.equals(feedPreferences.getValue())) {
                return;
            }
            feedPreferences.postValue(target);
        });
    }

    /** 发布界面状态快照。 */
    private void publishState() {
        state.setValue(new PlayerUiState(
                playbackState.getEpisodeId(),
                playbackState.getTitle(),
                playbackState.getFeedTitle(),
                playbackState.getArtworkUrl(),
                playbackState.isPlaying(),
                playbackState.getPositionMs(),
                playbackState.getDurationMs(),
                playbackState.getSpeed(),
                playbackState.getStatus(),
                playbackState.getError(),
                subtitlesEnabled,
                controller.hasSubtitles(),
                subtitleText,
                sleepTimerOption,
                controller.getSleepTimerRemainingMs(),
                chapters.getValue() != null && !chapters.getValue().isEmpty(),
                controller.getCurrentChapterIndex(),
                queueSize,
                downloadState.getValue()));
    }
}
