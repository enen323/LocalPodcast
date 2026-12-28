package com.localpodcast.core.database.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.common.concurrent.SerialWriteQueue;
import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.LiveDataTestSupport;
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedCategoryEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.EpisodeFilter;
import com.localpodcast.core.model.EpisodeItem;
import com.localpodcast.core.model.EpisodeQuery;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 剧集列表查询单测：排序、分页、搜索转义、状态与分类筛选、计数口径。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EpisodeListQueryTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase database;
    private EpisodeRepositoryImpl repository;
    private SerialWriteQueue writeQueue;
    private long feedId;
    private long otherFeedId;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        writeQueue = new SerialWriteQueue();
        repository = new EpisodeRepositoryImpl(database, writeQueue, () -> 1_000L);
        feedId = database.feedDao().insert(feed("https://example.com/feed.xml", "示例播客"));
        otherFeedId = database.feedDao().insert(feed("https://example.com/other.xml", "其它播客"));
    }

    @After
    public void tearDown() {
        writeQueue.shutdown();
        database.close();
    }

    @Test
    public void episodesAreOrderedByPublishedAtDescThenIdDesc() throws Exception {
        insertEpisode(feedId, "older", 1_000L);
        insertEpisode(feedId, "newer", 3_000L);
        insertEpisode(feedId, "same", 2_000L);

        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0)));

        assertEquals(3, items.size());
        assertEquals("newer", items.get(0).getEpisode().title);
        assertEquals("same", items.get(1).getEpisode().title);
        assertEquals("older", items.get(2).getEpisode().title);
    }

    @Test
    public void firstPageContainsTwentyEpisodes() throws Exception {
        for (int i = 0; i < 55; i++) {
            insertEpisode(feedId, "ep-" + i, 1_000L + i);
        }

        List<EpisodeItem> first = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0)));

        assertEquals(20, first.size());
        assertEquals("ep-54", first.get(0).getEpisode().title);
    }

    @Test
    public void loadingMorePagesReturnsRemainingEpisodesWithoutDuplicates() throws Exception {
        for (int i = 0; i < 55; i++) {
            insertEpisode(feedId, "ep-" + i, 1_000L + i);
        }

        List<EpisodeItem> first = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0)));
        List<EpisodeItem> second = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 20)));
        List<EpisodeItem> third = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 40)));

        Set<Long> ids = new HashSet<>();
        List<EpisodeItem> all = new ArrayList<>();
        all.addAll(first);
        all.addAll(second);
        all.addAll(third);
        for (EpisodeItem item : all) {
            assertTrue("剧集重复出现", ids.add(item.getEpisodeId()));
        }
        assertEquals(55, ids.size());
        assertEquals(20, second.size());
        assertEquals(15, third.size());
    }

    @Test
    public void searchEscapesWildcardCharacters() throws Exception {
        insertEpisode(feedId, "100% 纯度", 1_000L);
        insertEpisode(feedId, "下划线_测试", 2_000L);

        List<EpisodeItem> percent = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0).withKeyword("%")));
        List<EpisodeItem> underscore = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0).withKeyword("_")));

        assertEquals(1, percent.size());
        assertEquals("100% 纯度", percent.get(0).getEpisode().title);
        assertEquals(1, underscore.size());
        assertEquals("下划线_测试", underscore.get(0).getEpisode().title);
    }

    @Test
    public void searchMatchesTitleDescriptionAndFeedTitle() throws Exception {
        EpisodeEntity episode = insertEpisode(feedId, "中文标题", 1_000L);
        episode.description = "正文里的关键词";
        database.episodeDao().update(episode);

        assertEquals(1, LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0).withKeyword("中文"))).size());
        assertEquals(1, LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0).withKeyword("正文"))).size());
        assertEquals(1, LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(0, 20, 0).withKeyword("示例"))).size());
    }

    @Test
    public void searchMatchesAuthorAndFeedDescription() throws Exception {
        FeedEntity first = database.feedDao().findById(feedId);
        first.author = "知名主播张三";
        first.description = "专注深度访谈的播客";
        database.feedDao().update(first);
        FeedEntity second = database.feedDao().findById(otherFeedId);
        second.author = "另一位主播";
        second.description = "生活随笔";
        database.feedDao().update(second);
        insertEpisode(feedId, "示例一", 1_000L);
        insertEpisode(feedId, "示例二", 2_000L);
        insertEpisode(otherFeedId, "示例三", 3_000L);

        EpisodeQuery byAuthor = query(0, 20, 0).withKeyword("张三");
        List<EpisodeItem> authorItems = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(byAuthor));
        assertEquals(2, authorItems.size());
        assertEquals(Integer.valueOf(2),
                LiveDataTestSupport.awaitValue(repository.observeEpisodeCount(byAuthor)));

        EpisodeQuery byDescription = query(0, 20, 0).withKeyword("深度访谈");
        List<EpisodeItem> descriptionItems = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(byDescription));
        assertEquals(2, descriptionItems.size());
        assertEquals(Integer.valueOf(2),
                LiveDataTestSupport.awaitValue(repository.observeEpisodeCount(byDescription)));

        // 关键词与分类取交集
        insertCategory(feedId, "科技");
        assertEquals(2, LiveDataTestSupport.awaitValue(repository.observeEpisodeItems(
                query(0, 20, 0).withCategory("科技").withKeyword("张三"))).size());

        // 旧搜索接口同样命中主播与订阅简介
        assertEquals(2, LiveDataTestSupport.awaitValue(
                repository.search("张三", 20, 0)).size());
        assertEquals(2, LiveDataTestSupport.awaitValue(
                repository.search("深度访谈", 20, 0)).size());
    }

    @Test
    public void unplayedFilterIncludesEpisodesWithoutProgressAndNotCompleted() throws Exception {
        long noProgress = insertEpisode(feedId, "无进度", 1_000L).id;
        long notCompleted = insertEpisode(feedId, "未完成", 2_000L).id;
        long completed = insertEpisode(feedId, "已完成", 3_000L).id;
        insertProgress(noProgress, 0L, false);
        insertProgress(notCompleted, 1_000L, false);
        insertProgress(completed, 9_000L, true);

        List<EpisodeItem> unplayed = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0).withFilter(EpisodeFilter.UNPLAYED)));

        Set<Long> ids = new HashSet<>();
        for (EpisodeItem item : unplayed) {
            ids.add(item.getEpisodeId());
        }
        assertTrue(ids.contains(noProgress));
        assertTrue(ids.contains(notCompleted));
        assertFalse(ids.contains(completed));
    }

    @Test
    public void downloadedFilterRequiresCompletedStateAndExistingFile() throws Exception {
        long downloaded = insertEpisode(feedId, "已下载", 1_000L).id;
        long missingFile = insertEpisode(feedId, "文件丢失", 2_000L).id;
        long notCompleted = insertEpisode(feedId, "下载中", 3_000L).id;

        File existing = temporaryFile();
        insertDownload(downloaded, DownloadState.COMPLETED, existing.getAbsolutePath());
        insertDownload(missingFile, DownloadState.COMPLETED,
                new File(existing.getParentFile(), "not-exists.bin").getAbsolutePath());
        insertDownload(notCompleted, DownloadState.DOWNLOADING, existing.getAbsolutePath());

        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0).withFilter(EpisodeFilter.DOWNLOADED)));

        assertEquals(1, items.size());
        assertEquals(downloaded, items.get(0).getEpisodeId());
        assertTrue(items.get(0).isDownloaded());
    }

    @Test
    public void favoriteFilterOnlyReturnsFavorites() throws Exception {
        long favorite = insertEpisode(feedId, "收藏的", 1_000L).id;
        insertEpisode(feedId, "普通的", 2_000L);
        repository.setFavorite(favorite, true);

        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0).withFilter(EpisodeFilter.FAVORITE)));

        assertEquals(1, items.size());
        assertEquals(favorite, items.get(0).getEpisodeId());
        assertTrue(items.get(0).isFavorite());
    }

    @Test
    public void categoryFilterRestrictsToThatCategory() throws Exception {
        insertCategory(feedId, "科技");
        insertCategory(otherFeedId, "生活");
        insertEpisode(feedId, "科技剧集", 1_000L);
        insertEpisode(otherFeedId, "生活剧集", 2_000L);

        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(0, 20, 0).withCategory("科技")));

        assertEquals(1, items.size());
        assertEquals("科技剧集", items.get(0).getEpisode().title);
    }

    @Test
    public void uncategorizedCategoryReturnsFeedsWithoutCategory() throws Exception {
        insertCategory(feedId, "科技");
        insertEpisode(feedId, "科技剧集", 1_000L);
        insertEpisode(otherFeedId, "无分类剧集", 2_000L);

        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(0, 20, 0).withCategory("未分类")));

        assertEquals(1, items.size());
        assertEquals("无分类剧集", items.get(0).getEpisode().title);
    }

    @Test
    public void categoryAndSearchAreCombinedWithAnd() throws Exception {
        insertCategory(feedId, "科技");
        insertCategory(otherFeedId, "生活");
        insertEpisode(feedId, "科技关键词", 1_000L);
        insertEpisode(feedId, "科技其它", 2_000L);
        insertEpisode(otherFeedId, "生活关键词", 3_000L);

        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(0, 20, 0).withCategory("科技").withKeyword("关键词")));

        assertEquals(1, items.size());
        assertEquals("科技关键词", items.get(0).getEpisode().title);
    }

    @Test
    public void countMatchesListSize() throws Exception {
        insertEpisode(feedId, "ep-1", 1_000L);
        insertEpisode(feedId, "ep-2", 2_000L);
        insertEpisode(otherFeedId, "ep-3", 3_000L);

        EpisodeQuery query = query(feedId, 20, 0);
        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(repository.observeEpisodeItems(query));
        Integer count = LiveDataTestSupport.awaitValue(repository.observeEpisodeCount(query));

        assertNotNull(count);
        assertEquals(items.size(), count.intValue());
    }

    @Test
    public void downloadedCountUsesTheSameRuleAsTheList() throws Exception {
        long downloaded = insertEpisode(feedId, "已下载", 1_000L).id;
        long missingFile = insertEpisode(feedId, "文件丢失", 2_000L).id;
        File existing = temporaryFile();
        insertDownload(downloaded, DownloadState.COMPLETED, existing.getAbsolutePath());
        insertDownload(missingFile, DownloadState.COMPLETED,
                new File(existing.getParentFile(), "not-exists.bin").getAbsolutePath());

        EpisodeQuery query = query(feedId, 20, 0).withFilter(EpisodeFilter.DOWNLOADED);
        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(repository.observeEpisodeItems(query));
        Integer count = LiveDataTestSupport.awaitValue(repository.observeEpisodeCount(query));

        assertEquals(1, items.size());
        assertNotNull(count);
        assertEquals(items.size(), count.intValue());
    }

    @Test
    public void feedTitleIsExposedOnListItems() throws Exception {
        insertEpisode(feedId, "带订阅名的剧集", 1_000L);

        List<EpisodeItem> items = LiveDataTestSupport.awaitValue(
                repository.observeEpisodeItems(query(feedId, 20, 0)));

        assertEquals("示例播客", items.get(0).getFeedTitle());
    }

    private EpisodeQuery query(long feedId, int limit, int offset) {
        return EpisodeQuery.builder().feedId(feedId).limit(limit).offset(offset).build();
    }

    private EpisodeEntity insertEpisode(long feedId, String title, long publishedAt) {
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-" + feedId + "-" + title;
        episode.title = title;
        episode.publishedAt = publishedAt;
        episode.inFeed = true;
        episode.id = database.episodeDao().insert(episode);
        return episode;
    }

    private void insertProgress(long episodeId, long positionMs, boolean completed) {
        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episodeId;
        progress.positionMs = positionMs;
        progress.completed = completed;
        database.playbackProgressDao().upsert(progress);
    }

    private void insertDownload(long episodeId, DownloadState state, String path) {
        DownloadTaskEntity task = new DownloadTaskEntity();
        task.episodeId = episodeId;
        task.state = state;
        task.localPath = path;
        database.downloadTaskDao().upsert(task);
    }

    private void insertCategory(long feedId, String category) {
        FeedCategoryEntity entity = new FeedCategoryEntity();
        entity.feedId = feedId;
        entity.category = category;
        database.feedDao().insertCategory(entity);
    }

    private static File temporaryFile() throws IOException {
        File file = Files.createTempFile("episode-", ".mp3").toFile();
        file.deleteOnExit();
        return file;
    }

    private static FeedEntity feed(String url, String title) {
        FeedEntity entity = new FeedEntity();
        entity.url = url;
        entity.title = title;
        return entity;
    }
}
