package com.localpodcast.core.download.di;

import android.content.Context;

import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.download.AndroidNetworkAvailability;
import com.localpodcast.core.download.AutoCleanupService;
import com.localpodcast.core.download.AutoDownloadService;
import com.localpodcast.core.download.CleanupScheduler;
import com.localpodcast.core.download.DownloadFileStore;
import com.localpodcast.core.download.DownloadQuotaManager;
import com.localpodcast.core.download.DownloadReconciler;
import com.localpodcast.core.download.DownloadScheduler;
import com.localpodcast.core.download.DownloadServiceImpl;
import com.localpodcast.core.download.DownloadSlotSignal;
import com.localpodcast.core.download.DownloadTaskRunner;
import com.localpodcast.core.download.DownloadWorkCanceller;
import com.localpodcast.core.download.EpisodeDownloader;
import com.localpodcast.core.download.FeedRefreshScheduler;
import com.localpodcast.core.download.NetworkAvailability;
import com.localpodcast.core.download.StatFsStorageSpaceChecker;
import com.localpodcast.core.download.StorageSpaceChecker;
import com.localpodcast.core.model.DownloadGuard;
import com.localpodcast.core.model.repository.DownloadRepository;
import com.localpodcast.core.model.repository.DownloadService;
import com.localpodcast.core.model.repository.DownloadSettingsRepository;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.network.HttpClientProvider;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/**
 * 下载相关的依赖绑定。
 */
@Module
@InstallIn(SingletonComponent.class)
public final class DownloadModule {

    private DownloadModule() {
    }

    @Provides
    @Singleton
    public static FeedRefreshScheduler provideFeedRefreshScheduler(@ApplicationContext Context context) {
        return new FeedRefreshScheduler(context);
    }

    /** 下载任务取消器：取消订阅时终止该订阅的下载任务。 */
    @Provides
    @Singleton
    public static DownloadWorkCanceller provideDownloadWorkCanceller(@ApplicationContext Context context) {
        return new DownloadWorkCanceller(context);
    }

    /** 下载文件存储：App 专属外部目录。 */
    @Provides
    @Singleton
    public static DownloadFileStore provideDownloadFileStore(@ApplicationContext Context context) {
        return DownloadFileStore.forContext(context);
    }

    /** 设备可用空间查询。 */
    @Provides
    @Singleton
    public static StorageSpaceChecker provideStorageSpaceChecker(DownloadFileStore fileStore) {
        return new StatFsStorageSpaceChecker(fileStore.getRootDirectory());
    }

    /** 断点续传下载器。 */
    @Provides
    @Singleton
    public static EpisodeDownloader provideEpisodeDownloader() {
        return new EpisodeDownloader(HttpClientProvider.createDownloadClient());
    }

    /** 下载任务调度器。 */
    @Provides
    @Singleton
    public static DownloadScheduler provideDownloadScheduler(@ApplicationContext Context context) {
        return new DownloadScheduler(context);
    }

    /** 网络可用性查询：下载任务在执行前据此判断能否开始下载。 */
    @Provides
    @Singleton
    public static NetworkAvailability provideNetworkAvailability(@ApplicationContext Context context) {
        return new AndroidNetworkAvailability(context);
    }

    /** 下载名额释放信号。 */
    @Provides
    @Singleton
    public static DownloadSlotSignal provideDownloadSlotSignal() {
        return new DownloadSlotSignal();
    }

    /** 每日维护任务调度器。 */
    @Provides
    @Singleton
    public static CleanupScheduler provideCleanupScheduler(@ApplicationContext Context context) {
        return new CleanupScheduler(context);
    }

    /** 配额与淘汰管理。 */
    @Provides
    @Singleton
    public static DownloadQuotaManager provideDownloadQuotaManager(DownloadRepository repository,
                                                                   DownloadFileStore fileStore,
                                                                   DownloadGuard guard, Clock clock) {
        return new DownloadQuotaManager(repository, fileStore, guard, clock);
    }

    /** 启动对账、孤儿清理与排队任务重新调度。 */
    @Provides
    @Singleton
    public static DownloadReconciler provideDownloadReconciler(DownloadRepository repository,
                                                               DownloadFileStore fileStore, Clock clock,
                                                               DownloadScheduler scheduler) {
        return new DownloadReconciler(repository, fileStore, clock, scheduler);
    }

    /** 自动清理。 */
    @Provides
    @Singleton
    public static AutoCleanupService provideAutoCleanupService(DownloadRepository repository,
                                                               DownloadSettingsRepository settingsRepository,
                                                               DownloadQuotaManager quotaManager,
                                                               DownloadGuard guard, Clock clock) {
        return new AutoCleanupService(repository, settingsRepository, quotaManager, guard, clock);
    }

    /** 自动下载新剧集。 */
    @Provides
    @Singleton
    public static AutoDownloadService provideAutoDownloadService(FeedRepository feedRepository,
                                                                 DownloadRepository repository,
                                                                 DownloadScheduler scheduler,
                                                                 DownloadSettingsRepository settingsRepository,
                                                                 Clock clock) {
        return new AutoDownloadService(feedRepository, repository, scheduler, settingsRepository, clock);
    }

    /** 下载任务执行器。 */
    @Provides
    @Singleton
    public static DownloadTaskRunner provideDownloadTaskRunner(DownloadRepository repository,
                                                               EpisodeRepository episodeRepository,
                                                               DownloadFileStore fileStore,
                                                               StorageSpaceChecker spaceChecker,
                                                               DownloadQuotaManager quotaManager,
                                                               EpisodeDownloader downloader,
                                                               DownloadSettingsRepository settingsRepository,
                                                               DownloadSlotSignal slotSignal,
                                                               Clock clock,
                                                               AutoCleanupService autoCleanupService) {
        return new DownloadTaskRunner(repository, episodeRepository, fileStore, spaceChecker,
                quotaManager, downloader, settingsRepository, slotSignal, clock, autoCleanupService);
    }

    /** 界面层的下载操作入口。 */
    @Provides
    @Singleton
    public static DownloadService provideDownloadService(DownloadRepository repository,
                                                         DownloadScheduler scheduler,
                                                         DownloadFileStore fileStore,
                                                         DownloadQuotaManager quotaManager,
                                                         DownloadSettingsRepository settingsRepository,
                                                         EpisodeRepository episodeRepository,
                                                         DownloadGuard guard, Clock clock) {
        return new DownloadServiceImpl(repository, scheduler, fileStore, quotaManager,
                settingsRepository, episodeRepository, guard, clock);
    }
}
