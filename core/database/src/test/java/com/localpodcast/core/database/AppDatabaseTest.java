package com.localpodcast.core.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.database.entity.QueueItemEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 验证数据库建表、唯一约束、外键级联与索引（DB-01）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AppDatabaseTest {

    private AppDatabase database;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
    }

    @After
    public void tearDown() {
        database.close();
    }

    @Test
    public void databaseIsCreatedSuccessfully() {
        assertNotNull(database);
        assertNotNull(database.getOpenHelper().getWritableDatabase());
    }

    @Test
    public void allCoreTablesAreCreated() {
        Set<String> tables = tableNames();

        assertTrue(tables.containsAll(Arrays.asList("feeds", "feed_categories", "episodes",
                "playback_progress", "queue_items", "download_tasks", "listening_sessions", "app_meta")));
    }

    @Test
    public void feedUrlIsUnique() {
        database.feedDao().insert(feed("https://example.com/feed.xml", "订阅"));
        long second = database.feedDao().insert(feed("https://example.com/feed.xml", "重复"));

        assertEquals(-1L, second);
        assertEquals(1, database.feedDao().getAll().size());
    }

    @Test
    public void episodeGuidIsUniquePerFeed() {
        long feedId = database.feedDao().insert(feed("https://example.com/feed.xml", "订阅"));
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-1";
        assertTrue(database.episodeDao().insert(episode) > 0);

        EpisodeEntity duplicate = new EpisodeEntity();
        duplicate.feedId = feedId;
        duplicate.guid = "guid-1";
        assertEquals(-1L, database.episodeDao().insert(duplicate));
    }

    @Test
    public void deletingFeedCascadesToEpisodesProgressQueueAndDownloadTasks() {
        long feedId = database.feedDao().insert(feed("https://example.com/feed.xml", "订阅"));
        EpisodeEntity episode = new EpisodeEntity();
        episode.feedId = feedId;
        episode.guid = "guid-1";
        long episodeId = database.episodeDao().insert(episode);

        PlaybackProgressEntity progress = new PlaybackProgressEntity();
        progress.episodeId = episodeId;
        database.playbackProgressDao().upsert(progress);

        QueueItemEntity queueItem = new QueueItemEntity();
        queueItem.episodeId = episodeId;
        queueItem.position = 0;
        database.queueDao().insert(queueItem);

        DownloadTaskEntity downloadTask = new DownloadTaskEntity();
        downloadTask.episodeId = episodeId;
        database.downloadTaskDao().upsert(downloadTask);

        database.feedDao().deleteById(feedId);

        assertEquals(0, database.episodeDao().getByFeed(feedId).size());
        assertNull(database.playbackProgressDao().findByEpisode(episodeId));
        assertNull(database.queueDao().findByEpisode(episodeId));
        assertNull(database.downloadTaskDao().findByEpisode(episodeId));
    }

    @Test
    public void expectedIndicesAreCreated() {
        Set<String> indices = indexNames();

        assertTrue(indices.contains("index_feeds_url"));
        assertTrue(indices.contains("index_episodes_feed_id_guid"));
        assertTrue(indices.contains("index_episodes_feed_id_published_at"));
        assertTrue(indices.contains("index_episodes_feed_id_favorite"));
    }

    @Test
    public void everySubscriptionPreferenceColumnExists() {
        Set<String> columns = columnNames("feeds");

        assertTrue(columns.containsAll(Arrays.asList("auto_download_enabled", "auto_download_limit",
                "auto_delete_after_days", "playback_speed_override", "skip_intro_ms", "skip_outro_ms",
                "skip_silence_override", "volume_boost_override")));
    }

    private Set<String> tableNames() {
        Set<String> names = new HashSet<>();
        SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
        try (Cursor cursor = sqlite.query("SELECT name FROM sqlite_master WHERE type='table'")) {
            while (cursor.moveToNext()) {
                names.add(cursor.getString(0));
            }
        }
        return names;
    }

    private Set<String> indexNames() {
        Set<String> names = new HashSet<>();
        SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
        try (Cursor cursor = sqlite.query("SELECT name FROM sqlite_master WHERE type='index'")) {
            while (cursor.moveToNext()) {
                names.add(cursor.getString(0));
            }
        }
        return names;
    }

    private Set<String> columnNames(String table) {
        Set<String> names = new HashSet<>();
        SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
        try (Cursor cursor = sqlite.query("PRAGMA table_info(" + table + ")")) {
            while (cursor.moveToNext()) {
                names.add(cursor.getString(1));
            }
        }
        return names;
    }

    private static FeedEntity feed(String url, String title) {
        FeedEntity entity = new FeedEntity();
        entity.url = url;
        entity.title = title;
        return entity;
    }
}
