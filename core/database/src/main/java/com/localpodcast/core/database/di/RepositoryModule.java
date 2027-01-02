package com.localpodcast.core.database.di;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.common.time.LocalTimeProvider;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.repository.DataStoreSettingsRepository;
import com.localpodcast.core.database.repository.DownloadRepositoryImpl;
import com.localpodcast.core.database.repository.EpisodeRepositoryImpl;
import com.localpodcast.core.database.repository.FeedSourceRepositoryImpl;
import com.localpodcast.core.database.repository.InboxRepositoryImpl;
import com.localpodcast.core.database.repository.NotesRepositoryImpl;
import com.localpodcast.core.database.repository.OpmlRepositoryImpl;
import com.localpodcast.core.database.repository.PlaybackProgressRepositoryImpl;
import com.localpodcast.core.database.repository.PlaybackQueueRepositoryImpl;
import com.localpodcast.core.database.repository.StatsRepositoryImpl;
import com.localpodcast.core.database.repository.SubscriptionRepository;
import com.localpodcast.core.model.repository.DiscoverSettingsRepository;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.FeedSourceRepository;
import com.localpodcast.core.model.repository.InboxRepository;
import com.localpodcast.core.model.repository.NotesRepository;
import com.localpodcast.core.model.repository.OpmlRepository;
import com.localpodcast.core.model.repository.PlaybackProgressRepository;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;
import com.localpodcast.core.model.repository.PlaybackSettingsRepository;
import com.localpodcast.core.model.repository.SettingsRepository;
import com.localpodcast.core.model.repository.StatsRepository;
import com.localpodcast.core.model.repository.SubscriptionNotificationSettingsRepository;
import com.localpodcast.core.network.FeedHttpClient;
import com.localpodcast.core.parser.FeedParser;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

import androidx.datastore.core.DataStore;
import androidx.datastore.preferences.core.Preferences;

/**
 * 仓库与共享组件的依赖绑定。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class RepositoryModule {

    private RepositoryModule() {
    }

    /** 写队列：所有写操作串行执行。 */
    @Provides
    @Singleton
    public static WriteQueue provideWriteQueue() {
        return new SerialWriteQueue();
    }

    @Provides
    @Singleton
    public static FeedParser provideFeedParser() {
        return new FeedParser();
    }

    @Provides
    @Singleton
    public static FeedRepository provideFeedRepository(AppDatabase database, FeedHttpClient httpClient,
                                                       FeedParser parser, WriteQueue writeQueue, Clock clock) {
        return new SubscriptionRepository(database, httpClient, parser, writeQueue, clock);
    }

    @Provides
    @Singleton
    public static EpisodeRepository provideEpisodeRepository(AppDatabase database, WriteQueue writeQueue,
                                                             Clock clock) {
        return new EpisodeRepositoryImpl(database, writeQueue, clock);
    }

    @Provides
    @Singleton
    public static InboxRepository provideInboxRepository(AppDatabase database, WriteQueue writeQueue,
                                                         Clock clock) {
        return new InboxRepositoryImpl(database, writeQueue, clock);
    }

    @Provides
    @Singleton
    public static FeedSourceRepository provideFeedSourceRepository(AppDatabase database,
                                                                   FeedHttpClient httpClient,
                                                                   FeedParser parser,
                                                                   WriteQueue writeQueue,
                                                                   Clock clock) {
        return new FeedSourceRepositoryImpl(database, httpClient, parser, writeQueue, clock);
    }

    /** 下载任务仓库：下载状态、进度与配额统计的唯一事实来源。 */
    @Provides
    @Singleton
    public static DownloadRepository provideDownloadRepository(AppDatabase database, WriteQueue writeQueue,
                                                              Clock clock) {
        return new DownloadRepositoryImpl(database, writeQueue, clock);
    }

    @Provides
    @Singleton
    public static OpmlRepository provideOpmlRepository(AppDatabase database, FeedHttpClient httpClient,
                                                       FeedParser parser, WriteQueue writeQueue, Clock clock) {
        return new OpmlRepositoryImpl(database, httpClient, parser, writeQueue, clock);
    }

    @Provides
    @Singleton
    public static SettingsRepository provideSettingsRepository(DataStore<Preferences> dataStore) {
        return new DataStoreSettingsRepository(dataStore);
    }

    /** 下载相关设置：配额、自动清理策略与"仅 Wi-Fi"开关。 */
    @Provides
    @Singleton
    public static DownloadSettingsRepository provideDownloadSettingsRepository(
            DataStore<Preferences> dataStore) {
        return new DataStoreSettingsRepository(dataStore);
    }

    @Provides
    @Singleton
    public static PlaybackQueueRepository providePlaybackQueueRepository(AppDatabase database,
                                                                        WriteQueue writeQueue, Clock clock) {
        return new PlaybackQueueRepositoryImpl(database.queueDao(), writeQueue, clock);
    }

    @Provides
    @Singleton
    public static PlaybackProgressRepository providePlaybackProgressRepository(AppDatabase database,
                                                                              WriteQueue writeQueue, Clock clock) {
        return new PlaybackProgressRepositoryImpl(database.playbackProgressDao(), writeQueue, clock);
    }

    @Provides
    @Singleton
    public static PlaybackSettingsRepository providePlaybackSettingsRepository(
            DataStore<Preferences> dataStore) {
        return new DataStoreSettingsRepository(dataStore);
    }

    @Provides
    @Singleton
    public static SubscriptionNotificationSettingsRepository provideSubscriptionNotificationSettingsRepository(
            DataStore<Preferences> dataStore) {
        return new DataStoreSettingsRepository(dataStore);
    }

    @Provides
    @Singleton
    public static DiscoverSettingsRepository provideDiscoverSettingsRepository(
            DataStore<Preferences> dataStore) {
        return new DataStoreSettingsRepository(dataStore);
    }

    /** 统计仓库：收听会话落库、按本地日聚合与统计查询。 */
    /** 学习笔记仓库：书签、笔记、标签、片段剪藏、图片附件与笔记关联。 */
    @Provides
    @Singleton
    public static NotesRepository provideNotesRepository(AppDatabase database, WriteQueue writeQueue,
                                                         Clock clock) {
        return new NotesRepositoryImpl(database, writeQueue, clock);
    }

    @Provides
    @Singleton
    public static StatsRepository provideStatsRepository(AppDatabase database, WriteQueue writeQueue,
                                                         LocalTimeProvider localTimeProvider) {
        return new StatsRepositoryImpl(database, writeQueue, localTimeProvider);
    }
}
