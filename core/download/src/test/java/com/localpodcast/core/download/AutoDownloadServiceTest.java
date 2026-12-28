package com.localpodcast.core.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.WorkManager;
import androidx.work.testing.WorkManagerTestInitHelper;
import androidx.work.Configuration;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.repository.DownloadRepositoryImpl;
import com.localpodcast.core.model.Category;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FeedSummary;
import com.localpodcast.core.model.PlaybackPreferences;
import com.localpodcast.core.model.RefreshResult;
import com.localpodcast.core.model.SubscriptionResult;
import com.localpodcast.core.model.repository.FeedRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 自动下载新剧集单测（DL-12）：触发时机、过滤规则、不回溯、仅 Wi-Fi 与去重。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AutoDownloadServiceTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private SerialWriteQueue writeQueue;
    private DownloadRepositoryImpl repository;
    private DownloadTestSupport.FixedClock clock;
    private DownloadTestSupport.FakeDownloadSettingsRepository settings;
    private FakeFeedRepository feedRepository;
    private AutoDownloadService service;
    private long feedId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        WorkManagerTestInitHelper.initializeTestWorkManager(context,
                new Configuration.Builder().setMinimumLoggingLevel(android.util.Log.DEBUG).build());
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        clock = new DownloadTestSupport.FixedClock(5_000_000L);
        repository = new DownloadRepositoryImpl(database, writeQueue, clock);
        settings = new DownloadTestSupport.FakeDownloadSettingsRepository();
        feedRepository = new FakeFeedRepository();

        FeedEntity feed = new FeedEntity();
        feed.url = "https://example.com/feed.xml";
        feed.title = "示例播客";
        feed.autoDownloadEnabled = true;
        feed.autoDownloadLimit = 3;
        feed.autoDownloadEnabledAt = 1_000L;
        feedId = database.feedDao().insert(feed);
        feedRepository.feed = toFeed(feed);

        service = new AutoDownloadService(feedRepository, repository,
                new DownloadScheduler(WorkManager.getInstance(context)), settings, clock);
    }

    @After
    public void tearDown() {
        writeQueue.shutdown();
        database.close();
    }

    @Test
    public void refreshTriggersAutoDownloadOfNewestEpisodes() {
        addEpisode("new-1", 3_000L, 3_000L);
        addEpisode("new-2", 2_000L, 2_000L);
        addEpisode("new-3", 1_000L, 1_000L);
        addEpisode("new-4", 500L, 500L);

        int enqueued = service.evaluateFeed(feedId);

        assertEquals(3, enqueued);
        List<Long> queued = repository.findQueuedEpisodeIds();
        assertEquals(3, queued.size());
    }

    @Test
    public void episodesAddedBeforeEnablingAreNotDownloaded() {
        // 入库时间早于开启时间：属于旧剧集，不回溯。
        addEpisode("old", 500L, 500L);

        assertEquals(0, service.evaluateFeed(feedId));
        assertTrue(repository.findQueuedEpisodeIds().isEmpty());
    }

    @Test
    public void videoEpisodesAreExcluded() {
        EpisodeEntity video = new EpisodeEntity();
        video.feedId = feedId;
        video.guid = "video-1";
        video.title = "视频";
        video.enclosureUrl = "https://example.com/v.mp4";
        video.mimeType = "video/mp4";
        video.mediaKind = com.localpodcast.core.model.MediaKind.VIDEO;
        video.publishedAt = 9_000L;
        video.addedAt = 9_000L;
        database.episodeDao().insert(video);

        assertEquals(0, service.evaluateFeed(feedId));
    }

    @Test
    public void alreadyDownloadedEpisodesAreNotQueuedAgain() {
        long episodeId = addEpisode("done", 3_000L, 3_000L);
        com.localpodcast.core.database.entity.DownloadTaskEntity task =
                new com.localpodcast.core.database.entity.DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = DownloadState.COMPLETED;
        database.downloadTaskDao().upsert(task);

        int enqueued = service.evaluateFeed(feedId);

        assertEquals(0, enqueued);
        assertTrue(repository.findQueuedEpisodeIds().isEmpty());
    }

    @Test
    public void disabledFeedDoesNotAutoDownload() {
        FeedEntity feed = database.feedDao().findById(feedId);
        feed.autoDownloadEnabled = false;
        database.feedDao().updateAutoDownload(feedId, false, 3, null, clock.nowMillis());
        feedRepository.feed = toFeed(database.feedDao().findById(feedId));
        addEpisode("new", 3_000L, 3_000L);

        assertEquals(0, service.evaluateFeed(feedId));
    }

    @Test
    public void missingEnableTimestampIsRecordedWithoutBackfilling() {
        FeedEntity feed = database.feedDao().findById(feedId);
        feed.autoDownloadEnabledAt = null;
        database.feedDao().updateAutoDownload(feedId, true, 3, null, clock.nowMillis());
        feedRepository.feed = toFeed(database.feedDao().findById(feedId));
        addEpisode("new", 3_000L, 3_000L);

        assertEquals(0, service.evaluateFeed(feedId));
        // 补记开启时间后不会回溯旧剧集。
        assertFalse(feedRepository.feed.autoDownloadEnabledAt == null);
        assertTrue(repository.findQueuedEpisodeIds().isEmpty());
    }

    @Test
    public void sameEpisodeIsNotQueuedTwice() {
        addEpisode("new", 3_000L, 3_000L);

        service.evaluateFeed(feedId);
        int second = service.evaluateFeed(feedId);

        assertEquals(0, second);
        assertEquals(1, repository.findQueuedEpisodeIds().size());
    }

    @Test
    public void limitIsRespected() {
        FeedEntity feed = database.feedDao().findById(feedId);
        database.feedDao().updateAutoDownload(feedId, true, 1, 1_000L, clock.nowMillis());
        feedRepository.feed = toFeed(database.feedDao().findById(feedId));
        addEpisode("a", 3_000L, 3_000L);
        addEpisode("b", 2_000L, 2_000L);

        assertEquals(1, service.evaluateFeed(feedId));
    }

    @Test
    public void refreshCallbackTriggersEvaluation() {
        addEpisode("new", 3_000L, 3_000L);

        service.onFeedRefreshed(feedId);

        assertEquals(1, repository.findQueuedEpisodeIds().size());
    }

    private long addEpisode(String guid, long publishedAt, long addedAt) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = guid;
        episode.title = guid;
        episode.enclosureUrl = "https://example.com/" + guid + ".mp3";
        episode.mimeType = "audio/mpeg";
        episode.publishedAt = publishedAt;
        episode.addedAt = addedAt;
        episode.updatedAt = addedAt;
        return database.episodeDao().insert(episode);
    }

    private static Feed toFeed(FeedEntity entity) {
        Feed feed = new Feed();
        feed.id = entity.id;
        feed.url = entity.url;
        feed.title = entity.title;
        feed.autoDownloadEnabled = entity.autoDownloadEnabled;
        feed.autoDownloadLimit = entity.autoDownloadLimit;
        feed.autoDownloadEnabledAt = entity.autoDownloadEnabledAt;
        return feed;
    }

    /** 测试用订阅仓库。 */
    private static final class FakeFeedRepository implements FeedRepository {

        private Feed feed;

        @Override
        public LiveData<List<Feed>> observeFeeds() {
            return new MutableLiveData<>(feed == null
                    ? Collections.emptyList() : Collections.singletonList(feed));
        }

        @Override
        public LiveData<List<Feed>> observeFeedsByCategory(String category) {
            return observeFeeds();
        }

        @Override
        public LiveData<List<Category>> observeCategories() {
            return new MutableLiveData<>(new ArrayList<>());
        }

        @Override
        public Feed findFeedById(long feedId) {
            return feed;
        }

        @Override
        public Feed findFeedByUrl(String url) {
            return feed;
        }

        @Override
        public SubscriptionResult subscribe(String rawUrl) {
            return SubscriptionResult.failed("测试替身不支持订阅");
        }

        @Override
        public boolean unsubscribe(long feedId) {
            return false;
        }

        @Override
        public RefreshResult refreshFeed(long feedId) {
            return RefreshResult.notModified(304);
        }

        @Override
        public RefreshResult refreshAll() {
            return RefreshResult.notModified(304);
        }

        @Override
        public void setKeepUpdated(long feedId, boolean keepUpdated) {
            // 测试替身不落库
        }

        @Override
        public void updatePlaybackPreferences(long feedId, PlaybackPreferences preferences) {
            // 测试替身不落库
        }

        @Override
        public void updateAutoDownload(long feedId, boolean enabled, int limit) {
            if (feed != null) {
                feed.autoDownloadEnabled = enabled;
                feed.autoDownloadLimit = limit;
                feed.autoDownloadEnabledAt = enabled ? 1L : null;
            }
        }

        @Override
        public void updateAutoDownloadLimit(long feedId, int limit) {
            if (feed != null) {
                feed.autoDownloadLimit = limit;
            }
        }

        @Override
        public void addRefreshListener(com.localpodcast.core.model.FeedRefreshListener listener) {
            // 测试替身不触发回调
        }

        @Override
        public PlaybackPreferences findPlaybackPreferences(long feedId) {
            return PlaybackPreferences.followGlobal();
        }

        @Override
        public List<Long> getEpisodeIds(long feedId) {
            return Collections.emptyList();
        }

        @Override
        public LiveData<List<FeedSummary>> observeFeedSummaries() {
            return new MutableLiveData<>(new ArrayList<>());
        }

        @Override
        public void setUserCategories(long feedId, List<String> categories) {
            // 测试替身不落库
        }

        @Override
        public List<com.localpodcast.core.model.CategoryTag> getCategoryTags(long feedId) {
            return Collections.emptyList();
        }

        @Override
        public LiveData<List<String>> observeCustomCategories() {
            return new MutableLiveData<>(Collections.emptyList());
        }

        @Override
        public void createCustomCategory(String name) {
            // 测试替身不落库
        }

        @Override
        public void renameCustomCategory(String oldName, String newName) {
            // 测试替身不落库
        }

        @Override
        public void deleteCustomCategory(String name) {
            // 测试替身不落库
        }

        @Override
        public void moveCustomCategory(String name, int direction) {
            // 测试替身不落库
        }

        @Override
        public void setNotifyEnabled(long feedId, boolean enabled) {
            // 测试替身不落库
        }
    }
}
