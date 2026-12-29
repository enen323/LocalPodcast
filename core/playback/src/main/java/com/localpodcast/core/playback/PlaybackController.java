package com.localpodcast.core.playback;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.common.time.SystemLocalTimeProvider;
import com.localpodcast.core.model.Chapter;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.LocalMediaCheck;
import com.localpodcast.core.model.MediaSourceType;
import com.localpodcast.core.model.PlaybackEnhancements;
import com.localpodcast.core.model.PlaybackError;
import com.localpodcast.core.model.PlaybackMediaItem;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.PlaybackProgress;
import com.localpodcast.core.model.PlaybackScene;
import com.localpodcast.core.model.PlaybackSpeed;
import com.localpodcast.core.model.PlaybackState;
import com.localpodcast.core.model.PlaybackStatus;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.model.SleepTimerOption;
import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;
import com.localpodcast.core.model.repository.PlaybackSceneController;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.model.repository.StatsRepository;
import com.localpodcast.core.parser.chapters.ChaptersParser;
import com.localpodcast.core.parser.subtitle.SubtitleFormat;
import com.localpodcast.core.parser.subtitle.SubtitleParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * 播放核心控制器。
 *
 * <p>统一编排队列、进度落库、完成判定、倍速、睡眠定时、字幕与章节、播放增强与错误恢复。
 * 状态由服务端（播放服务持有播放器）驱动并以不可变快照对外暴露，界面只读观察，
 * 因此迷你播放条与全屏播放器看到的始终是同一份状态。
 *
 * <p>线程约定：仓库读取会阻塞，放在后台线程执行；播放器调用必须在主线程执行，
 * 因此所有播放器交互都经由主线程执行器投递。
 */
public final class PlaybackController implements PlaybackSceneController {

    /** 状态刷新间隔（毫秒）。 */
    public static final long TICK_INTERVAL_MS = 1000L;

    private final PlaybackQueueRepository queueRepository;
    private final PlaybackProgressRepository progressRepository;
    private final PlaybackSettingsRepository settingsRepository;
    private final EpisodeRepository episodeRepository;
    private final FeedRepository feedRepository;
    private final Clock clock;
    private final TaskRunner backgroundRunner;
    private final Executor mainExecutor;
    private final Scheduler scheduler;
    private final TextFetcher textFetcher;
    private final PlaybackServiceStarter serviceStarter;

    private final ProgressSaver progressSaver;
    private final ListeningSessionTracker sessionTracker;
    private final SleepTimerController sleepTimer;
    private final AudioFocusController audioFocus;
    private final SubtitleController subtitles = new SubtitleController();
    private final ChapterController chapters = new ChapterController();

    private final MutableLiveData<PlaybackState> state =
            new MutableLiveData<>(PlaybackState.empty());
    private final MutableLiveData<List<Chapter>> chapterList =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> subtitleText = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> subtitlesEnabled = new MutableLiveData<>(Boolean.FALSE);
    private final MutableLiveData<SleepTimerOption> sleepTimerOption =
            new MutableLiveData<>(SleepTimerOption.OFF);
    private final MutableLiveData<PlaybackScene> playbackScene =
            new MutableLiveData<>(PlaybackScene.NONE);
    private final MutableLiveData<Boolean> chaptersAvailable = new MutableLiveData<>(Boolean.FALSE);

    private final Runnable tickTask = new Runnable() {
        @Override
        public void run() {
            onTick();
        }
    };

    private PlayerGateway gateway;
    private Episode currentEpisode;
    private String currentFeedTitle;
    private String currentArtworkUrl;
    private long currentEpisodeId;
    private MediaSourceType currentSourceType = MediaSourceType.UNPLAYABLE;
    private EffectivePlaybackSettings effectiveSettings = EffectivePlaybackSettings.defaults();
    private PlaybackError currentError;
    private boolean userPaused;
    private long pausedPositionMs;
    private boolean completionHandled;
    private boolean outroHandled;
    private long playToken;
    private boolean ticking;
    private long pendingEpisodeId;
    private long pendingStartMs;
    private boolean explicitPlayRequested;
    private boolean resumeSuppressed;
    private boolean episodeAdvancing;
    private volatile PlaybackScene currentScene = PlaybackScene.NONE;
    private volatile boolean sceneTouched;
    private volatile boolean sceneSleepTimerActive;

    public PlaybackController(PlaybackQueueRepository queueRepository,
                              PlaybackProgressRepository progressRepository,
                              PlaybackSettingsRepository settingsRepository,
                              EpisodeRepository episodeRepository,
                              FeedRepository feedRepository,
                              Clock clock,
                              TaskRunner backgroundRunner,
                              Executor mainExecutor,
                              Scheduler scheduler,
                              TextFetcher textFetcher) {
        this(queueRepository, progressRepository, settingsRepository, episodeRepository, feedRepository,
                clock, backgroundRunner, mainExecutor, scheduler, textFetcher, null);
    }

    public PlaybackController(PlaybackQueueRepository queueRepository,
                              PlaybackProgressRepository progressRepository,
                              PlaybackSettingsRepository settingsRepository,
                              EpisodeRepository episodeRepository,
                              FeedRepository feedRepository,
                              Clock clock,
                              TaskRunner backgroundRunner,
                              Executor mainExecutor,
                              Scheduler scheduler,
                              TextFetcher textFetcher,
                              PlaybackServiceStarter serviceStarter) {
        this(queueRepository, progressRepository, settingsRepository, episodeRepository, feedRepository,
                clock, backgroundRunner, mainExecutor, scheduler, textFetcher, serviceStarter, null);
    }

    public PlaybackController(PlaybackQueueRepository queueRepository,
                              PlaybackProgressRepository progressRepository,
                              PlaybackSettingsRepository settingsRepository,
                              EpisodeRepository episodeRepository,
                              FeedRepository feedRepository,
                              Clock clock,
                              TaskRunner backgroundRunner,
                              Executor mainExecutor,
                              Scheduler scheduler,
                              TextFetcher textFetcher,
                              PlaybackServiceStarter serviceStarter,
                              AudioFocusRequester audioFocusRequester) {
        this(queueRepository, progressRepository, settingsRepository, episodeRepository, feedRepository,
                clock, backgroundRunner, mainExecutor, scheduler, textFetcher, serviceStarter,
                audioFocusRequester, null, null);
    }

    /**
     * 完整构造：额外注入统计仓库与本地时间，用于收听时长采集。
     *
     * @param statsRepository  统计仓库；为 null 时不记录收听会话
     * @param localTimeProvider 本地时间；为 null 时使用系统时区
     */
    public PlaybackController(PlaybackQueueRepository queueRepository,
                              PlaybackProgressRepository progressRepository,
                              PlaybackSettingsRepository settingsRepository,
                              EpisodeRepository episodeRepository,
                              FeedRepository feedRepository,
                              Clock clock,
                              TaskRunner backgroundRunner,
                              Executor mainExecutor,
                              Scheduler scheduler,
                              TextFetcher textFetcher,
                              PlaybackServiceStarter serviceStarter,
                              AudioFocusRequester audioFocusRequester,
                              StatsRepository statsRepository,
                              LocalTimeProvider localTimeProvider) {
        this.queueRepository = queueRepository;
        this.progressRepository = progressRepository;
        this.settingsRepository = settingsRepository;
        this.episodeRepository = episodeRepository;
        this.feedRepository = feedRepository;
        this.clock = clock;
        this.backgroundRunner = backgroundRunner;
        this.mainExecutor = mainExecutor;
        this.scheduler = scheduler;
        this.textFetcher = textFetcher;
        this.serviceStarter = serviceStarter;
        this.progressSaver = new ProgressSaver(clock);
        this.sleepTimer = new SleepTimerController(clock);
        this.audioFocus = new AudioFocusController(audioFocusRequester);
        if (audioFocusRequester != null) {
            audioFocusRequester.setOnFocusChangeListener(this::onAudioFocusChange);
        }
        this.sessionTracker = new ListeningSessionTracker(clock,
                localTimeProvider == null ? new SystemLocalTimeProvider() : localTimeProvider,
                backgroundRunner, statsRepository);
        // 恢复上次选择的播放场景（只恢复场景选择，不自动重新开始睡眠计时）。
        backgroundRunner.execute(() -> {
            if (sceneTouched) {
                return;
            }
            final PlaybackScene stored = PlaybackScene.normalize(
                    settingsRepository.getPlaybackScene());
            mainExecutor.execute(() -> {
                if (!sceneTouched) {
                    currentScene = stored;
                    playbackScene.setValue(stored);
                }
            });
        });
    }

    // ------------------------------------------------------------ 对外状态

    /** 播放状态快照。 */
    public LiveData<PlaybackState> getState() {
        return state;
    }

    /** 当前剧集的章节列表。 */
    public LiveData<List<Chapter>> getChapters() {
        return chapterList;
    }

    /** 是否存在可用章节。 */
    public LiveData<Boolean> hasChapters() {
        return chaptersAvailable;
    }

    /** 当前字幕文本；没有字幕时为 null。 */
    public LiveData<String> getSubtitleText() {
        return subtitleText;
    }

    /** 字幕开关状态。 */
    public LiveData<Boolean> getSubtitlesEnabled() {
        return subtitlesEnabled;
    }

    /** 睡眠定时选项。 */
    public LiveData<SleepTimerOption> getSleepTimerOption() {
        return sleepTimerOption;
    }

    /** 当前播放场景。 */
    public LiveData<PlaybackScene> getPlaybackScene() {
        return playbackScene;
    }

    /** 当前剧集 id；没有播放内容时为 0。 */
    public long getCurrentEpisodeId() {
        return currentEpisodeId;
    }

    /** 当前剧集所属订阅 id；没有播放内容时为 0。 */
    public long getCurrentFeedId() {
        return currentEpisode == null ? 0L : currentEpisode.feedId;
    }

    /** 当前剧集；没有播放内容时返回 null。 */
    public Episode getCurrentEpisode() {
        return currentEpisode;
    }

    /**
     * 播放队列（按位置升序）。
     *
     * <p>队列持久化在 Room，界面直接观察该 LiveData 即可实时刷新。
     */
    public LiveData<List<QueueEntry>> getQueue() {
        return queueRepository.observeQueue();
    }

    /** 当前章节在章节列表中的下标；没有章节或不在任何章节内时返回 -1。 */
    public int getCurrentChapterIndex() {
        if (gateway == null) {
            return -1;
        }
        return chapters.indexAt(gateway.getPositionMs());
    }

    // ------------------------------------------------------------ 播放器接入

    /**
     * 绑定播放器实例（由播放服务在创建时调用）。
     */
    public void attachPlayer(PlayerGateway player) {
        this.gateway = player;
        if (player == null) {
            return;
        }
        player.setListener(gatewayListener);
        if (pendingEpisodeId > 0L) {
            // 服务刚创建，播放器已就绪，继续之前请求的播放。
            long episodeId = pendingEpisodeId;
            long startMs = pendingStartMs;
            pendingEpisodeId = 0L;
            pendingStartMs = 0L;
            loadAndApply(episodeId, startMs, true);
        }
    }

    /**
     * 解绑播放器实例（播放服务销毁时调用）。
     */
    public void detachPlayer() {
        stopTicking();
        // 服务销毁：结束并落库当前收听会话，避免服务重建后重复计数。
        sessionTracker.flush();
        if (gateway != null) {
            gateway.setListener(null);
        }
        gateway = null;
        userPaused = true;
        publishState();
    }

    private final PlayerGateway.Listener gatewayListener = new PlayerGateway.Listener() {
        @Override
        public void onStateChanged(int playbackState) {
            publishState();
            sessionTracker.onPlaybackStateChanged(playbackState,
                    gateway != null && gateway.isPlaying());
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            publishState();
            sessionTracker.onPlaybackStateChanged(
                    gateway == null ? PlayerGateway.STATE_IDLE : gateway.getState(), isPlaying);
        }

        @Override
        public void onPositionDiscontinuity(long positionMs) {
            pausedPositionMs = positionMs;
            publishState();
        }

        @Override
        public void onMediaEnded() {
            handleMediaEnded();
        }

        @Override
        public void onError(PlaybackError error) {
            currentError = error;
            publishState();
        }

        @Override
        public void onMediaItemAdvanced(long episodeId) {
            handleMediaItemAdvanced(episodeId);
        }
    };

    // ------------------------------------------------------------ 播放控制

    /**
     * 立即播放：替换队列并播放该剧集。
     */
    public void playNow(long episodeId) {
        playNow(episodeId, 0L);
    }

    /**
     * 立即播放并从指定位置开始：替换队列后从该位置续播。
     *
     * @param episodeId      剧集 id
     * @param requestedStartMs 起始位置（毫秒），0 表示从头开始
     */
    public void playNow(long episodeId, long requestedStartMs) {
        queueRepository.replaceQueue(episodeId);
        playEpisode(episodeId, requestedStartMs);
    }

    /**
     * 播放队列中的指定项（不改变队列顺序）。
     *
     * <p>用于队列页点击某一项直接播放；队列顺序保持不变，
     * 该项播放结束后按队列顺序继续。
     */
    public void playQueueItem(long episodeId) {
        playEpisode(episodeId, 0L);
    }

    /**
     * 下一首播放：插入到当前播放项之后。
     */
    public void playNext(long episodeId) {
        queueRepository.insertNext(episodeId, currentEpisodeId);
        syncPlaylist();
    }

    /**
     * 加入队列末尾。
     */
    public void enqueue(long episodeId) {
        queueRepository.appendToQueue(episodeId);
        syncPlaylist();
    }

    /**
     * 播放指定剧集。
     *
     * @param episodeId      剧集 id
     * @param requestedStartMs 请求的起始位置；大于 0 时优先于已保存的进度
     */
    public void playEpisode(final long episodeId, final long requestedStartMs) {
        if (episodeId <= 0L) {
            return;
        }
        explicitPlayRequested = true;
        pendingEpisodeId = episodeId;
        pendingStartMs = requestedStartMs;
        if (gateway == null) {
            // 播放器尚未就绪（播放服务未运行）：先启动服务，
            // 服务创建播放器后会通过 attachPlayer 继续本次播放。
            startPlaybackService();
            return;
        }
        pendingEpisodeId = 0L;
        pendingStartMs = 0L;
        loadAndApply(episodeId, requestedStartMs, true);
    }

    /** 启动播放服务（播放服务未运行时）。 */
    private void startPlaybackService() {
        if (serviceStarter == null) {
            return;
        }
        try {
            serviceStarter.start();
        } catch (RuntimeException e) {
            // 启动失败时保留播放请求，稍后由界面重试。
        }
    }

    /**
     * 恢复上次播放会话。
     *
     * <p>进程被杀或播放服务重建后调用：读取最近播放过的剧集与已保存进度，
     * 把媒体装载到播放器并定位到上次位置（不自动播放，等待用户操作）。
     * 队列为空时把该剧集补回队列，保持“当前播放项在队列中”的约定。
     */
    public void restoreSession() {
        if (gateway == null || currentEpisode != null || explicitPlayRequested) {
            return;
        }
        final long token = ++playToken;
        backgroundRunner.execute(() -> {
            PlaybackProgress progress = progressRepository.findMostRecentlyPlayed();
            if (progress == null) {
                return;
            }
            Episode episode = episodeRepository.findEpisodeById(progress.episodeId);
            if (episode == null) {
                return;
            }
            if (queueRepository.getQueue().isEmpty()) {
                queueRepository.replaceQueue(episode.id);
            }
            loadAndApply(progress.episodeId, 0L, false, token);
        });
    }

    /**
     * 读取剧集并把媒体装载到播放器。
     *
     * @param episodeId        剧集 id
     * @param requestedStartMs 请求的起始位置；大于 0 时优先于已保存的进度
     * @param autoPlay         是否立即播放
     */
    private void loadAndApply(long episodeId, long requestedStartMs, boolean autoPlay) {
        loadAndApply(episodeId, requestedStartMs, autoPlay, ++playToken);
    }

    /**
     * 读取剧集并把媒体装载到播放器（带播放令牌）。
     *
     * @param token 播放令牌；令牌过期时放弃本次装载，避免旧请求覆盖新会话
     */
    private void loadAndApply(final long episodeId, final long requestedStartMs,
                               final boolean autoPlay, final long token) {
        backgroundRunner.execute(() -> {
            Episode episode = episodeRepository.findEpisodeById(episodeId);
            if (episode == null) {
                currentError = new PlaybackError(PlaybackError.Kind.UNKNOWN, "剧集不存在", false);
                publishState();
                return;
            }
            PlaybackProgress progress = progressRepository.findProgress(episodeId);
            // 校验本地文件是否仍然存在；缺失时下载状态会被修正，这里拿到可读原因。
            LocalMediaCheck checkedMedia = episodeRepository.checkLocalMedia(episodeId);
            final LocalMediaCheck localMedia = checkedMedia == null
                    ? LocalMediaCheck.none() : checkedMedia;
            String localPath = localMedia.isAvailable() ? localMedia.getLocalPath() : null;
            MediaSourceType sourceType = MediaSourceResolver.resolve(episode, localPath);
            String uri = MediaSourceResolver.resolveUri(episode, sourceType, localPath);
            String mimeType = MediaSourceResolver.resolveMimeType(episode, sourceType, localPath);
            long resumeMs = requestedStartMs > 0L
                    ? requestedStartMs
                    : PlaybackCompletionPolicy.resumePositionMs(progress);
            PlaybackPreferences preferences = feedRepository.findPlaybackPreferences(episode.feedId);
            PlaybackEnhancements global = settingsRepository.getEnhancements();
            PlaybackScene scene = resolveSceneForBackground();
            playbackScene.postValue(scene);
            EffectivePlaybackSettings settings = PlaybackEnhancementResolver.resolve(scene, global,
                    preferences);
            Feed feed = feedRepository.findFeedById(episode.feedId);
            final String feedTitle = feed == null ? null : feed.title;
            final String feedImage = feed == null ? null : feed.imageUrl;
            // 播放列表与队列保持一致，媒体会话才有完整时间线，上一条/下一条才能导航。
            final List<PlaybackMediaItem> playlist = buildPlaylist(episode, feedTitle, feedImage);
            final int startIndex = indexOfEpisode(playlist, episodeId);
            mainExecutor.execute(() -> {
                if (token != playToken) {
                    return;
                }
                applyPlayback(episode, playlist, startIndex, sourceType, localMedia, resumeMs, settings,
                        feedTitle, feedImage, autoPlay);
                if (!autoPlay) {
                    userPaused = true;
                    publishState();
                }
            });
        });
    }

    /**
     * 应用一次播放：装载媒体、设置增强参数并开始播放。
     *
     * @param autoPlay 是否立即开始播放；恢复上次会话时为 false，等待用户操作
     */
    private void applyPlayback(Episode episode, List<PlaybackMediaItem> playlist, int startIndex,
                               MediaSourceType sourceType, LocalMediaCheck localMedia, long resumeMs,
                               EffectivePlaybackSettings settings,
                               String feedTitle, String feedImage, boolean autoPlay) {
        if (sourceType == MediaSourceType.VIDEO_UNSUPPORTED) {
            currentError = new PlaybackError(PlaybackError.Kind.UNKNOWN,
                    "当前版本暂不支持视频播放", false);
            publishState();
            return;
        }
        String uri = startIndex >= 0 && startIndex < playlist.size()
                ? playlist.get(startIndex).getUri() : null;
        if (sourceType == MediaSourceType.UNPLAYABLE || uri == null) {
            // 本地文件缺失时给出可读原因，便于界面提示重新下载。
            String reason = localMedia != null && localMedia.isMissing()
                    ? localMedia.getReason() : "该剧集没有可播放的音频";
            currentError = new PlaybackError(PlaybackError.Kind.UNKNOWN, reason, false);
            publishState();
            return;
        }
        currentEpisode = episode;
        currentEpisodeId = episode.id;
        currentFeedTitle = feedTitle;
        currentArtworkUrl = artworkOf(episode, feedImage);
        currentSourceType = sourceType;
        effectiveSettings = settings;
        currentError = null;
        userPaused = false;
        completionHandled = false;
        outroHandled = false;
        pausedPositionMs = 0L;
        // 切换剧集：结束并落库上一集的收听会话。
        sessionTracker.onEpisodeChanged(episode.id, episode.feedId, feedTitle);

        long start = Math.max(0L, resumeMs);
        if (settings.getSkipIntroMs() > 0 && start < settings.getSkipIntroMs()) {
            start = settings.getSkipIntroMs();
        }
        if (gateway != null) {
            gateway.setSpeed(settings.getSpeed());
            gateway.setSkipSilence(settings.isSkipSilence());
            gateway.setVolumeBoostDb(settings.getVolumeBoostDb());
            gateway.preparePlaylist(playlist, startIndex, start);
            if (autoPlay) {
                // 先申请音频焦点再开始播放，避免与其他播放器抢占声道。
                audioFocus.requestFocus();
                gateway.play();
            } else {
                gateway.pause();
            }
            sessionTracker.onPlaybackStateChanged(gateway.getState(), gateway.isPlaying());
        }
        publishState();
        startTicking();
        loadChapters(episode);
        loadTranscript(episode);
    }

    /** 播放 / 暂停切换。 */
    public void togglePlayPause() {
        mainExecutor.execute(() -> {
            if (gateway == null || currentEpisode == null) {
                return;
            }
            if (gateway.isPlaying()) {
                pausePlayback();
            } else {
                resumePlayback();
            }
        });
    }

    /** 暂停播放并立即保存进度；同时释放音频焦点。 */
    public void pausePlayback() {
        pauseInternal(true);
    }

    /**
     * 暂停播放并保存进度。
     *
     * @param releaseFocus 是否释放音频焦点；由音频焦点变化触发的暂停需要保留焦点请求，
     *                     以便系统恢复焦点后能够继续播放
     */
    private void pauseInternal(boolean releaseFocus) {
        if (gateway == null) {
            return;
        }
        gateway.pause();
        userPaused = true;
        pausedPositionMs = gateway.getPositionMs();
        // 暂停：结束并落库当前收听会话。
        sessionTracker.onPause();
        saveProgressNow();
        if (releaseFocus) {
            audioFocus.abandonFocus();
        }
        publishState();
    }

    /**
     * 耳机断开：立即暂停且不自动恢复（验收项 BG-06）。
     */
    public void pauseForBecomingNoisy() {
        resumeSuppressed = true;
        pauseInternal(true);
    }

    /**
     * 音频焦点变化处理（验收项 BG-05）。
     *
     * @param change 取值与 {@code AudioManager.AUDIOFOCUS_*} 一致
     */
    public void onAudioFocusChange(int change) {
        if (gateway == null) {
            return;
        }
        boolean wasPlaying = gateway.isPlaying();
        AudioFocusController.FocusAction action = audioFocus.onFocusChange(change, wasPlaying);
        if (action.shouldReleaseFocus()) {
            audioFocus.abandonFocus();
        }
        Float volume = action.getVolume();
        if (volume != null) {
            gateway.setVolume(volume.floatValue());
        }
        if (action.isPause()) {
            pauseInternal(false);
            return;
        }
        if (action.isResume()) {
            if (resumeSuppressed) {
                // 耳机断开等场景：焦点恢复也不自动恢复播放。
                return;
            }
            userPaused = false;
            gateway.play();
            publishState();
        }
    }

    /** 继续播放；启用“暂停后自动回退”时先回退指定时长。 */
    public void resumePlayback() {
        if (gateway == null) {
            return;
        }
        int backMs = effectiveSettings == null ? 0 : effectiveSettings.getResumeAfterPauseMs();
        if (backMs > 0 && pausedPositionMs > 0L) {
            gateway.seekTo(Math.max(0L, pausedPositionMs - backMs));
            pausedPositionMs = Math.max(0L, pausedPositionMs - backMs);
        }
        userPaused = false;
        resumeSuppressed = false;
        // 先申请音频焦点再开始播放，避免与其他播放器抢占声道。
        audioFocus.requestFocus();
        gateway.play();
        // 恢复播放：重新开始一个收听会话。
        sessionTracker.onResume();
        publishState();
    }

    /** 跳转到指定位置。 */
    public void seekTo(long positionMs) {
        mainExecutor.execute(() -> {
            if (gateway == null) {
                return;
            }
            gateway.seekTo(Math.max(0L, positionMs));
            pausedPositionMs = Math.max(0L, positionMs);
            // 跳转：结束并落库当前收听会话。
            sessionTracker.onSeek(Math.max(0L, positionMs));
            saveProgressNow();
            publishState();
        });
    }

    /**
     * 停止播放并保存进度。
     *
     * <p>会在主线程同步执行，调用方需位于主线程。
     */
    public void stopPlayback() {
        if (gateway != null) {
            saveProgressNow();
            gateway.pause();
            gateway.stop();
        }
        // 停止播放：结束并落库当前收听会话。
        sessionTracker.onStop();
        stopTicking();
        audioFocus.abandonFocus();
        resumeSuppressed = false;
        currentEpisode = null;
        currentEpisodeId = 0L;
        currentFeedTitle = null;
        currentArtworkUrl = null;
        currentSourceType = MediaSourceType.UNPLAYABLE;
        currentError = null;
        userPaused = true;
        state.postValue(PlaybackState.empty());
    }

    /**
     * 重新装载当前剧集。
     *
     * <p>本地下载文件被删除后调用：播放源重新解析，自动回落到在线流播放，
     * 播放位置保持不变。
     */
    public void reloadCurrentEpisode() {
        if (currentEpisodeId <= 0L) {
            return;
        }
        long position = gateway == null ? 0L : gateway.getPositionMs();
        boolean playing = gateway != null && gateway.isPlaying();
        loadAndApply(currentEpisodeId, position, playing);
    }

    /**
     * 立即保存当前进度（暂停、跳转、停止、服务销毁时调用）。
     *
     * <p>会在主线程同步执行，调用方需位于主线程。
     */
    public void flushProgress() {
        saveProgressNow();
    }

    /** 队列操作：移除单项；移除当前播放项时自动播放下一项。 */
    public void removeFromQueue(final long episodeId) {
        backgroundRunner.execute(() -> {
            List<QueueEntry> before = queueRepository.getCommittedQueue();
            int index = indexOf(before, episodeId);
            QueueEntry successor = null;
            if (index >= 0 && index + 1 < before.size()) {
                successor = before.get(index + 1);
            }
            queueRepository.removeFromQueue(episodeId);
            syncPlaylist();
            if (episodeId != currentEpisodeId) {
                return;
            }
            final QueueEntry next = successor;
            mainExecutor.execute(() -> {
                if (next != null) {
                    playEpisode(next.getEpisodeId(), 0L);
                } else {
                    stopPlayback();
                }
            });
        });
    }

    /** 队列操作：拖动排序。 */
    public void moveInQueue(int fromIndex, int toIndex) {
        queueRepository.moveInQueue(fromIndex, toIndex);
        syncPlaylist();
    }

    /** 队列操作：清空队列并停止播放。 */
    public void clearQueue() {
        queueRepository.clearQueue();
        stopPlayback();
    }

    /** 播放队列中的下一项；没有下一项时停止播放并保存进度。 */
    public void playNextInQueue() {
        backgroundRunner.execute(() -> {
            List<QueueEntry> queue = queueRepository.getCommittedQueue();
            int index = indexOf(queue, currentEpisodeId);
            QueueEntry next = null;
            if (index >= 0 && index + 1 < queue.size()) {
                next = queue.get(index + 1);
            }
            final QueueEntry target = next;
            mainExecutor.execute(() -> {
                if (target != null) {
                    playEpisode(target.getEpisodeId(), 0L);
                } else {
                    stopPlayback();
                }
            });
        });
    }

    /**
     * 播放队列中的上一项；没有上一项时保持当前播放。
     *
     * <p>供通知栏按钮、耳机媒体键与锁屏控件调用。
     */
    public void playPreviousInQueue() {
        backgroundRunner.execute(() -> {
            List<QueueEntry> queue = queueRepository.getCommittedQueue();
            int index = indexOf(queue, currentEpisodeId);
            QueueEntry previous = null;
            if (index > 0) {
                previous = queue.get(index - 1);
            }
            final QueueEntry target = previous;
            if (target == null) {
                return;
            }
            mainExecutor.execute(() -> playEpisode(target.getEpisodeId(), 0L));
        });
    }

    // ------------------------------------------------------------ 倍速与定时

    /**
     * 设置倍速：立即生效且不中断，并写入全局默认值。
     */
    public void setSpeed(final float speed) {
        final float normalized = PlaybackSpeed.normalize(speed);
        backgroundRunner.execute(() -> settingsRepository.setDefaultSpeed(normalized));
        mainExecutor.execute(() -> {
            effectiveSettings = new EffectivePlaybackSettings(normalized,
                    effectiveSettings.getSkipIntroMs(), effectiveSettings.getSkipOutroMs(),
                    effectiveSettings.isSkipSilence(), effectiveSettings.getVolumeBoostDb(),
                    effectiveSettings.getResumeAfterPauseMs());
            if (gateway != null) {
                gateway.setSpeed(normalized);
            }
            publishState();
        });
    }

    /** 设置睡眠定时。 */
    public void setSleepTimer(final SleepTimerOption option) {
        sceneSleepTimerActive = false;
        sleepTimer.start(option);
        sleepTimerOption.postValue(option);
        backgroundRunner.execute(() -> settingsRepository.setSleepTimerOption(option));
    }

    /** 取消睡眠定时。 */
    public void cancelSleepTimer() {
        sceneSleepTimerActive = false;
        sleepTimer.cancel();
        sleepTimerOption.postValue(SleepTimerOption.OFF);
        backgroundRunner.execute(() -> settingsRepository.setSleepTimerOption(SleepTimerOption.OFF));
    }

    /**
     * 切换播放场景。
     *
     * <p>场景参数立即作用于当前播放（若正在播放），并持久化选择；
     * 睡前场景会启动 30 分钟睡眠定时，离开睡前场景时只取消由场景自动启动的定时。
     */
    public void setPlaybackScene(final PlaybackScene scene) {
        final PlaybackScene target = PlaybackScene.normalize(scene);
        sceneTouched = true;
        currentScene = target;
        playbackScene.setValue(target);
        handleSceneSleepTimer(target);
        backgroundRunner.execute(() -> {
            settingsRepository.setPlaybackScene(target);
            if (currentEpisode == null) {
                return;
            }
            PlaybackPreferences preferences =
                    feedRepository.findPlaybackPreferences(currentEpisode.feedId);
            PlaybackEnhancements global = settingsRepository.getEnhancements();
            EffectivePlaybackSettings resolved =
                    PlaybackEnhancementResolver.resolve(target, global, preferences);
            mainExecutor.execute(() -> applySettings(resolved));
        });
    }

    /** 睡眠定时剩余时间（毫秒）。 */
    public long getSleepTimerRemainingMs() {
        return sleepTimer.getRemainingMs();
    }

    // ------------------------------------------------------------ 字幕与章节

    /** 开关字幕。 */
    public void setSubtitlesEnabled(boolean enabled) {
        subtitles.setEnabled(enabled);
        subtitlesEnabled.postValue(enabled);
        publishSubtitle(gateway == null ? 0L : gateway.getPositionMs());
    }

    /**
     * 字幕开关状态。
     */
    public boolean isSubtitlesEnabled() {
        return subtitles.isEnabled();
    }

    /**
     * 使用本地字幕文件内容替换当前字幕轨。
     */
    public void applyLocalSubtitle(String content, SubtitleFormat format) {
        List<SubtitleCue> cues = SubtitleParser.parse(content, format);
        subtitles.setCues(cues);
        publishSubtitle(gateway == null ? 0L : gateway.getPositionMs());
    }

    /** 是否存在可用字幕。 */
    public boolean hasSubtitles() {
        return subtitles.hasCues();
    }

    /** 当前章节（按播放位置）。 */
    public Chapter currentChapter(long positionMs) {
        return chapters.chapterAt(positionMs);
    }

    /** 拉取当前剧集的章节。 */
    private void loadChapters(final Episode episode) {
        final long episodeId = episode.id;
        final String chaptersUrl = episode.chaptersUrl;
        if (chaptersUrl == null || chaptersUrl.trim().isEmpty()) {
            chapters.setChapters(Collections.emptyList());
            chapterList.postValue(Collections.emptyList());
            chaptersAvailable.postValue(Boolean.FALSE);
            return;
        }
        backgroundRunner.execute(() -> {
            String json = textFetcher == null ? null : textFetcher.fetchText(chaptersUrl);
            List<Chapter> parsed = ChaptersParser.parse(json);
            mainExecutor.execute(() -> {
                if (currentEpisodeId != episodeId) {
                    return;
                }
                chapters.setChapters(parsed);
                chapterList.postValue(parsed);
                chaptersAvailable.postValue(Boolean.valueOf(!parsed.isEmpty()));
            });
        });
    }

    /** 拉取当前剧集的字幕。 */
    private void loadTranscript(final Episode episode) {
        final long episodeId = episode.id;
        final String transcriptUrl = episode.transcriptUrl;
        if (transcriptUrl == null || transcriptUrl.trim().isEmpty()) {
            return;
        }
        backgroundRunner.execute(() -> {
            String content = textFetcher == null ? null : textFetcher.fetchText(transcriptUrl);
            if (content == null) {
                return;
            }
            SubtitleFormat format = SubtitleFormat.fromType(episode.transcriptType);
            List<SubtitleCue> cues = SubtitleParser.parse(content, format);
            mainExecutor.execute(() -> {
                if (currentEpisodeId != episodeId) {
                    return;
                }
                subtitles.setCues(cues);
                publishSubtitle(gateway == null ? 0L : gateway.getPositionMs());
            });
        });
    }

    // ------------------------------------------------------------ 播放增强

    /**
     * 更新全局播放增强设置，并立即作用于当前播放。
     */
    public void updateGlobalEnhancements(final PlaybackEnhancements enhancements) {
        final PlaybackEnhancements target = enhancements == null
                ? PlaybackEnhancements.defaults() : enhancements;
        backgroundRunner.execute(() -> {
            settingsRepository.setEnhancements(target);
            if (currentEpisode == null) {
                return;
            }
            PlaybackPreferences preferences =
                    feedRepository.findPlaybackPreferences(currentEpisode.feedId);
            PlaybackScene scene = resolveSceneForBackground();
            EffectivePlaybackSettings resolved =
                    PlaybackEnhancementResolver.resolve(scene, target, preferences);
            mainExecutor.execute(() -> applySettings(resolved));
        });
    }

    /**
     * 更新某订阅的播放偏好覆盖；修改后立即作用于当前播放（若为该订阅下的剧集）。
     */
    public void updateFeedPreferences(final long feedId, final PlaybackPreferences preferences) {
        backgroundRunner.execute(() -> {
            feedRepository.updatePlaybackPreferences(feedId, preferences);
            if (currentEpisode == null || currentEpisode.feedId != feedId) {
                return;
            }
            PlaybackEnhancements global = settingsRepository.getEnhancements();
            PlaybackScene scene = resolveSceneForBackground();
            EffectivePlaybackSettings resolved =
                    PlaybackEnhancementResolver.resolve(scene, global, preferences);
            mainExecutor.execute(() -> applySettings(resolved));
        });
    }

    /** 读取当前场景；若尚未由用户切换则从设置仓库加载。 */
    private PlaybackScene resolveSceneForBackground() {
        if (sceneTouched) {
            return currentScene;
        }
        PlaybackScene stored = PlaybackScene.normalize(settingsRepository.getPlaybackScene());
        currentScene = stored;
        return stored;
    }

    /** 应用场景附带的睡眠定时动作。 */
    private void handleSceneSleepTimer(PlaybackScene target) {
        SleepTimerOption enterOption = target.getSleepTimerOnEnter();
        if (enterOption != null && enterOption != SleepTimerOption.OFF) {
            sleepTimer.start(enterOption);
            sleepTimerOption.postValue(enterOption);
            sceneSleepTimerActive = true;
            backgroundRunner.execute(() -> settingsRepository.setSleepTimerOption(enterOption));
            return;
        }
        if (sceneSleepTimerActive) {
            sceneSleepTimerActive = false;
            sleepTimer.cancel();
            sleepTimerOption.postValue(SleepTimerOption.OFF);
            backgroundRunner.execute(() ->
                    settingsRepository.setSleepTimerOption(SleepTimerOption.OFF));
        }
    }

    /** 应用生效中的增强设置。 */
    private void applySettings(EffectivePlaybackSettings settings) {
        effectiveSettings = settings;
        if (gateway != null) {
            gateway.setSpeed(settings.getSpeed());
            gateway.setSkipSilence(settings.isSkipSilence());
            gateway.setVolumeBoostDb(settings.getVolumeBoostDb());
        }
        publishState();
    }

    // ------------------------------------------------------------ 错误恢复

    /**
     * 重试当前播放：重新装载媒体并从上次位置继续。
     */
    public void retry() {
        if (currentEpisode == null) {
            return;
        }
        long position = gateway == null ? 0L : gateway.getPositionMs();
        currentError = null;
        playEpisode(currentEpisodeId, position);
    }

    // ------------------------------------------------------------ 内部实现

    /** 周期任务：刷新状态、落库进度、判定完成与处理定时。 */
    private void onTick() {
        ticking = false;
        if (gateway == null) {
            return;
        }
        long position = gateway.getPositionMs();
        long duration = gateway.getDurationMs() > 0L
                ? gateway.getDurationMs() : episodeDuration();

        // 收听时长采集：只在正在播放且就绪时累计，缓冲与暂停不计。
        sessionTracker.onTick(position);

        if (sleepTimer.isExpired()) {
            sleepTimer.cancel();
            sleepTimerOption.postValue(SleepTimerOption.OFF);
            sceneSleepTimerActive = false;
            pausePlayback();
        }

        if (!outroHandled && shouldSkipOutro(position, duration)) {
            outroHandled = true;
            saveProgressNow();
            playNextInQueue();
            return;
        }

        progressSaver.record(position, duration);
        if (progressSaver.isDue()) {
            saveProgressNow();
        }

        if (!completionHandled && PlaybackCompletionPolicy.isCompleted(position, duration)) {
            completionHandled = true;
            markCompleted(duration);
        }

        publishSubtitle(position);
        publishState();
        scheduleTick();
    }

    /** 是否到达跳过片尾的触发点。 */
    private boolean shouldSkipOutro(long positionMs, long durationMs) {
        int skipOutro = effectiveSettings == null ? 0 : effectiveSettings.getSkipOutroMs();
        if (skipOutro <= 0 || durationMs <= 0L) {
            return false;
        }
        return positionMs >= durationMs - skipOutro;
    }

    /** 媒体播放结束：落库、标记完成、清理定时并播放下一项。 */
    private void handleMediaEnded() {
        saveProgressNow();
        // 播放结束：结束并落库当前收听会话。
        sessionTracker.flush();
        long duration = gateway == null ? episodeDuration() : gateway.getDurationMs();
        if (!completionHandled) {
            completionHandled = true;
            markCompleted(duration > 0L ? duration : episodeDuration());
        }
        if (sleepTimer.getOption().isEndOfEpisode()) {
            // “本集结束”定时：暂停并保留会话，不自动切到下一项。
            sleepTimer.cancel();
            sleepTimerOption.postValue(SleepTimerOption.OFF);
            userPaused = true;
            publishState();
            return;
        }
        playNextInQueue();
    }

    /**
     * 播放器在播放列表内自动推进到下一项。
     *
     * <p>当前剧集已播完：落库并标记完成，然后切换到新的当前剧集。
     *
     * @param episodeId 新的播放项对应的剧集 id
     */
    private void handleMediaItemAdvanced(long episodeId) {
        final long finishedEpisodeId = currentEpisodeId;
        if (finishedEpisodeId <= 0L || episodeId <= 0L || episodeId == finishedEpisodeId) {
            return;
        }
        // 播放器已经推进到下一项，此期间不能用新项的位置覆盖旧项的进度。
        episodeAdvancing = true;
        long duration = episodeDuration();
        long position = progressSaver.getPositionMs();
        if (duration > 0L) {
            position = duration;
        }
        if (!completionHandled) {
            completionHandled = true;
            final long finalDuration = duration;
            final long finalPosition = position;
            backgroundRunner.execute(() -> progressRepository.save(finishedEpisodeId,
                    finalPosition, finalDuration, true));
        }
        backgroundRunner.execute(() -> {
            Episode episode = episodeRepository.findEpisodeById(episodeId);
            if (episode == null) {
                episodeAdvancing = false;
                return;
            }
            Feed feed = feedRepository.findFeedById(episode.feedId);
            final String feedTitle = feed == null ? null : feed.title;
            final String feedImage = feed == null ? null : feed.imageUrl;
            mainExecutor.execute(() -> {
                episodeAdvancing = false;
                currentEpisode = episode;
                currentEpisodeId = episode.id;
                currentFeedTitle = feedTitle;
                currentArtworkUrl = artworkOf(episode, feedImage);
                currentError = null;
                userPaused = false;
                completionHandled = false;
                outroHandled = false;
                pausedPositionMs = 0L;
                // 播放列表自动推进：结束上一集的收听会话并切换到新剧集。
                sessionTracker.onEpisodeChanged(episode.id, episode.feedId, feedTitle);
                if (gateway != null) {
                    sessionTracker.onPlaybackStateChanged(gateway.getState(), gateway.isPlaying());
                }
                publishState();
                loadChapters(episode);
                loadTranscript(episode);
            });
        });
    }

    // ------------------------------------------------------------ 播放列表

    /**
     * 按队列顺序组装播放列表。
     *
     * <p>播放列表与持久化队列保持一致：媒体会话据此提供完整时间线，
     * 上一条 / 下一条与系统媒体控件才能正确导航。
     *
     * @param current   当前剧集
     * @param feedTitle 当前订阅标题
     * @param feedImage 当前订阅封面
     */
    private List<PlaybackMediaItem> buildPlaylist(Episode current, String feedTitle, String feedImage) {
        List<PlaybackMediaItem> playlist = new ArrayList<>();
        if (current == null) {
            return playlist;
        }
        List<QueueEntry> queue = queueRepository.getCommittedQueue();
        for (QueueEntry entry : queue) {
            Episode episode = episodeRepository.findEpisodeById(entry.getEpisodeId());
            if (episode == null) {
                continue;
            }
            String localPath = episodeRepository.findLocalFilePath(episode.id);
            MediaSourceType type = MediaSourceResolver.resolve(episode, localPath);
            if (!type.isPlayable()) {
                continue;
            }
            Feed feed = feedRepository.findFeedById(episode.feedId);
            playlist.add(new PlaybackMediaItem(episode.id, episode.title,
                    feed == null ? "" : feed.title,
                    artworkOf(episode, feed == null ? null : feed.imageUrl),
                    MediaSourceResolver.resolveUri(episode, type, localPath),
                    MediaSourceResolver.resolveMimeType(episode, type, localPath)));
        }
        if (indexOfEpisode(playlist, current.id) < 0) {
            // 当前剧集不在队列中（例如刚被加入）：放在队首，保证播放列表与播放内容一致。
            playlist.add(0, currentItem(current, feedTitle, feedImage));
        }
        return playlist;
    }

    /** 当前剧集对应的播放列表条目。 */
    private PlaybackMediaItem currentItem(Episode current, String feedTitle, String feedImage) {
        String localPath = episodeRepository.findLocalFilePath(current.id);
        MediaSourceType type = MediaSourceResolver.resolve(current, localPath);
        return new PlaybackMediaItem(current.id, current.title,
                feedTitle == null ? "" : feedTitle,
                artworkOf(current, feedImage),
                MediaSourceResolver.resolveUri(current, type, localPath),
                MediaSourceResolver.resolveMimeType(current, type, localPath));
    }

    /** 队列变化后同步播放列表，不打断当前播放。 */
    private void syncPlaylist() {
        if (gateway == null || currentEpisode == null) {
            return;
        }
        final Episode current = currentEpisode;
        final String feedTitle = currentFeedTitle;
        final String feedImage = currentArtworkUrl;
        backgroundRunner.execute(() -> {
            List<PlaybackMediaItem> playlist = buildPlaylist(current, feedTitle, feedImage);
            int index = indexOfEpisode(playlist, current.id);
            mainExecutor.execute(() -> {
                if (gateway == null) {
                    return;
                }
                gateway.updatePlaylist(playlist, index);
            });
        });
    }

    /** 播放列表中剧集 id 的下标；不存在时返回 -1。 */
    private static int indexOfEpisode(List<PlaybackMediaItem> items, long episodeId) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getEpisodeId() == episodeId) {
                return i;
            }
        }
        return -1;
    }

    /** 剧集封面：优先剧集自带封面，其次订阅封面。 */
    private static String artworkOf(Episode episode, String feedImage) {
        if (episode != null && episode.imageUrl != null && !episode.imageUrl.trim().isEmpty()) {
            return episode.imageUrl;
        }
        return feedImage;
    }

    /** 标记当前剧集已完成。 */
    private void markCompleted(long durationMs) {
        if (currentEpisodeId <= 0L) {
            return;
        }
        long position = gateway == null ? 0L : gateway.getPositionMs();
        backgroundRunner.execute(() -> progressRepository.save(currentEpisodeId,
                Math.max(position, durationMs), durationMs, true));
    }

    /** 立即保存进度。 */
    private void saveProgressNow() {
        if (currentEpisodeId <= 0L || gateway == null || episodeAdvancing) {
            return;
        }
        long position = gateway.getPositionMs();
        long duration = gateway.getDurationMs() > 0L
                ? gateway.getDurationMs() : episodeDuration();
        progressSaver.record(position, duration);
        progressSaver.markSaved();
        boolean completed = PlaybackCompletionPolicy.isCompleted(position, duration);
        backgroundRunner.execute(() ->
                progressRepository.save(currentEpisodeId, position, duration, completed));
    }

    /** 剧集自带时长。 */
    private long episodeDuration() {
        if (currentEpisode == null || currentEpisode.durationMs == null) {
            return 0L;
        }
        return currentEpisode.durationMs;
    }

    /** 启动周期任务。 */
    private void startTicking() {
        if (ticking) {
            return;
        }
        ticking = true;
        scheduleTick();
    }

    private void scheduleTick() {
        scheduler.postDelayed(tickTask, TICK_INTERVAL_MS);
    }

    /** 停止周期任务。 */
    private void stopTicking() {
        ticking = false;
        scheduler.remove(tickTask);
    }

    /** 发布播放状态快照。 */
    private void publishState() {
        if (currentEpisode == null) {
            // 没有播放内容时仍要带上错误信息（例如视频源不支持、剧集不存在）。
            state.postValue(new PlaybackState(0L, null, null, null, false, 0L, 0L, 0L,
                    effectiveSettings == null ? PlaybackSpeed.DEFAULT : effectiveSettings.getSpeed(),
                    PlaybackStatus.IDLE, currentError));
            return;
        }
        boolean playing = gateway != null && gateway.isPlaying();
        long position = gateway == null ? 0L : gateway.getPositionMs();
        long duration = gateway == null ? 0L : gateway.getDurationMs();
        if (duration <= 0L) {
            duration = episodeDuration();
        }
        long buffered = gateway == null ? 0L : gateway.getBufferedPositionMs();
        PlaybackStatus status = mapStatus(gateway == null
                ? PlayerGateway.STATE_IDLE : gateway.getState());
        state.postValue(new PlaybackState(currentEpisodeId, currentEpisode.title,
                currentFeedTitle, currentArtworkUrl, playing, position,
                duration, buffered, effectiveSettings.getSpeed(), status, currentError));
    }

    /** 发布当前字幕文本。 */
    private void publishSubtitle(long positionMs) {
        String text = subtitles.textAt(positionMs);
        if (text == null) {
            subtitleText.postValue(null);
        } else {
            subtitleText.postValue(text);
        }
    }

    private static PlaybackStatus mapStatus(int playerState) {
        if (playerState == PlayerGateway.STATE_BUFFERING) {
            return PlaybackStatus.BUFFERING;
        }
        if (playerState == PlayerGateway.STATE_READY) {
            return PlaybackStatus.READY;
        }
        if (playerState == PlayerGateway.STATE_ENDED) {
            return PlaybackStatus.ENDED;
        }
        return PlaybackStatus.IDLE;
    }

    private static int indexOf(List<QueueEntry> queue, long episodeId) {
        if (queue == null) {
            return -1;
        }
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).getEpisodeId() == episodeId) {
                return i;
            }
        }
        return -1;
    }

    /** 播放是否被用户主动暂停（用于区分自动暂停）。 */
    public boolean isUserPaused() {
        return userPaused;
    }

    /** 当前使用的播放源类型。 */
    public MediaSourceType getCurrentSourceType() {
        return currentSourceType;
    }

    /** 当前生效的播放增强设置。 */
    public EffectivePlaybackSettings getEffectiveSettings() {
        return effectiveSettings;
    }
}
