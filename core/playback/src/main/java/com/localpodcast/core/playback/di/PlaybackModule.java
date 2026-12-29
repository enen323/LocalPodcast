package com.localpodcast.core.playback.di;

import com.localpodcast.core.common.concurrent.TaskRunner;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;
import com.localpodcast.core.model.repository.PlaybackSceneController;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.model.repository.StatsRepository;
import com.localpodcast.core.playback.AndroidAudioFocusRequester;
import com.localpodcast.core.playback.AudioFocusRequester;
import com.localpodcast.core.playback.HandlerScheduler;
import com.localpodcast.core.playback.MainThreadExecutor;
import com.localpodcast.core.playback.OkHttpTextFetcher;
import com.localpodcast.core.playback.PlaybackController;
import com.localpodcast.core.playback.PlaybackDownloadGuard;
import com.localpodcast.core.playback.PlaybackServiceLauncher;
import com.localpodcast.core.playback.PlaybackServiceStarter;
import com.localpodcast.core.playback.TextFetcher;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

import android.content.Context;

import okhttp3.OkHttpClient;

/**
 * 播放相关依赖绑定。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class PlaybackModule {

    private PlaybackModule() {
    }

    /** 文本抓取器：用于拉取章节 JSON 与字幕文件。 */
    @Provides
    @Singleton
    public static TextFetcher provideTextFetcher(OkHttpClient client) {
        return new OkHttpTextFetcher(client);
    }

    /** 播放服务启动器：播放前确保前台播放服务已运行。 */
    @Provides
    @Singleton
    public static PlaybackServiceStarter providePlaybackServiceStarter(
            @ApplicationContext Context context) {
        return new PlaybackServiceLauncher(context);
    }

    /** 音频焦点申请器：播放时申请焦点，处理来电与其他播放器的抢占。 */
    @Provides
    @Singleton
    public static AudioFocusRequester provideAudioFocusRequester(
            @ApplicationContext Context context) {
        return new AndroidAudioFocusRequester(context);
    }

    /**
     * 播放核心控制器：全局唯一，播放服务与界面共享同一实例。
     */
    @Provides
    @Singleton
    public static PlaybackController providePlaybackController(
            PlaybackQueueRepository queueRepository,
            PlaybackProgressRepository progressRepository,
            PlaybackSettingsRepository settingsRepository,
            EpisodeRepository episodeRepository,
            FeedRepository feedRepository,
            Clock clock,
            TaskRunner taskRunner,
            TextFetcher textFetcher,
            PlaybackServiceStarter serviceStarter,
            AudioFocusRequester audioFocusRequester,
            StatsRepository statsRepository,
            LocalTimeProvider localTimeProvider) {
        return new PlaybackController(queueRepository, progressRepository, settingsRepository,
                episodeRepository, feedRepository, clock, taskRunner,
                new MainThreadExecutor(), new HandlerScheduler(), textFetcher, serviceStarter,
                audioFocusRequester, statsRepository, localTimeProvider);
    }

    /** 播放场景切换入口：设置页通过该接口切换场景而不依赖完整播放控制器。 */
    @Provides
    @Singleton
    public static PlaybackSceneController providePlaybackSceneController(
            PlaybackController controller) {
        return controller;
    }

    /** 下载守卫：播放层向下载层提供"正在播放"信息与本地文件删除后的切换处理。 */
    @Provides
    @Singleton
    public static DownloadGuard provideDownloadGuard(PlaybackController controller) {
        return new PlaybackDownloadGuard(controller);
    }
}
