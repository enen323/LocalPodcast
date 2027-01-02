package com.localpodcast.core.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.localpodcast.core.database.entity.FeedEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * 数据库迁移单测：1 → 2 → 3 → 4 迁移后既有数据不丢失（DB-01）。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MigrationTest {

    private static final String DB_NAME = "migration-test.db";

    private Context context;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(DB_NAME);
    }

    @After
    public void tearDown() {
        context.deleteDatabase(DB_NAME);
    }

    @Test
    public void exportedSchemaFilesExist() {
        assertNotNull(schemaFile(1));
        assertNotNull(schemaFile(2));
        assertNotNull(schemaFile(3));
        assertNotNull(schemaFile(4));
        assertNotNull(schemaFile(5));
        assertNotNull(schemaFile(6));
        assertNotNull(schemaFile(7));
        assertNotNull(schemaFile(8));
        assertNotNull(schemaFile(9));
    }

    @Test
    public void migrationFrom1To4KeepsExistingData() {
        JsonObject schema = readSchema(1);

        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 1);
        seedVersion1Data(databaseFile);

        AppDatabase database = openWithMigrations();
        try {
            // 触发打开与迁移
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();

            FeedEntity feed = database.feedDao().findByUrl("https://example.com/feed.xml");
            assertNotNull(feed);
            assertEquals("旧订阅", feed.title);
            assertEquals(1, database.episodeDao().getByFeed(feed.id).size());
            assertEquals("旧剧集", database.episodeDao().getByFeed(feed.id).get(0).title);

            // 新增字段使用迁移中的默认值
            assertTrue(!feed.autoDownloadEnabled);
            assertEquals(3, feed.autoDownloadLimit);
            assertEquals(7, feed.autoDeleteAfterDays);
            assertEquals(null, feed.playbackSpeedOverride);
            assertEquals(null, feed.skipIntroMs);

            // 收藏字段可用
            long episodeId = database.episodeDao().getByFeed(feed.id).get(0).id;
            database.episodeDao().updateFavorite(episodeId, true, 1_000L);
            assertTrue(database.episodeDao().findById(episodeId).favorite);

            // 新增的自动下载开启时间戳字段可用
            assertEquals(null, feed.autoDownloadEnabledAt);

            // 新增的按日聚合表可用
            database.listeningStatsDailyDao().upsert(dailyEntity(1_000L, feed.id, "旧订阅"));

            // identity hash 已更新为版本 4
            try (Cursor cursor = sqlite.query("SELECT identity_hash FROM room_master_table")) {
                assertTrue(cursor.moveToFirst());
                assertEquals(readSchema(9).getAsJsonObject("database").get("identityHash").getAsString(),
                        cursor.getString(0));
            }
        } finally {
            database.close();
        }
    }

    /**
     * 版本 2 → 3：新增自动下载开启时间戳字段，既有数据不丢失。
     */
    @Test
    public void migrationFrom2To3AddsAutoDownloadEnabledAt() {
        JsonObject schema = readSchema(2);
        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 2);
        seedVersion1Data(databaseFile);

        AppDatabase database = openWithMigrations();
        try {
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
            FeedEntity feed = database.feedDao().findByUrl("https://example.com/feed.xml");
            assertNotNull(feed);
            assertEquals("旧订阅", feed.title);
            assertEquals(null, feed.autoDownloadEnabledAt);

            // 新字段可写入
            database.feedDao().updateAutoDownload(feed.id, true, 5, 1234L, 2000L);
            assertEquals(Long.valueOf(1234L),
                    database.feedDao().findById(feed.id).autoDownloadEnabledAt);

            try (Cursor cursor = sqlite.query("SELECT identity_hash FROM room_master_table")) {
                assertTrue(cursor.moveToFirst());
                assertEquals(readSchema(9).getAsJsonObject("database").get("identityHash").getAsString(),
                        cursor.getString(0));
            }
        } finally {
            database.close();
        }
    }

    /**
     * 版本 3 → 4：新增按本地日聚合的统计表，既有数据不丢失。
     */
    @Test
    public void migrationFrom3To4AddsListeningStatsDailyTable() {
        JsonObject schema = readSchema(3);
        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 3);
        seedVersion1Data(databaseFile);

        AppDatabase database = openWithMigrations();
        try {
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();

            // 既有数据仍在
            FeedEntity feed = database.feedDao().findByUrl("https://example.com/feed.xml");
            assertNotNull(feed);
            assertEquals("旧订阅", feed.title);
            assertEquals(1, database.episodeDao().getByFeed(feed.id).size());

            // 新表已创建并可写入
            assertEquals(0, database.listeningStatsDailyDao().getAll().size());
            database.listeningStatsDailyDao().upsert(dailyEntity(60_000L, feed.id, "旧订阅"));
            assertEquals(1, database.listeningStatsDailyDao().getAll().size());
            assertEquals(60_000L, database.listeningStatsDailyDao().getAll().get(0).listenedMs);

            try (Cursor cursor = sqlite.query("SELECT identity_hash FROM room_master_table")) {
                assertTrue(cursor.moveToFirst());
                assertEquals(readSchema(9).getAsJsonObject("database").get("identityHash").getAsString(),
                        cursor.getString(0));
            }
        } finally {
            database.close();
        }
    }

    /**
     * 版本 4 → 5：新增转写、分块索引与知识卡片表，且随剧集级联删除。
     */
    @Test
    public void migrationFrom4To5AddsKnowledgeTables() {
        JsonObject schema = readSchema(4);
        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 4);
        seedVersion1Data(databaseFile);

        AppDatabase database = openWithMigrations();
        try {
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
            FeedEntity feed = database.feedDao().findByUrl("https://example.com/feed.xml");
            assertNotNull(feed);
            long episodeId = database.episodeDao().getByFeed(feed.id).get(0).id;

            com.localpodcast.core.database.entity.EpisodeTranscriptEntity transcript =
                    new com.localpodcast.core.database.entity.EpisodeTranscriptEntity();
            transcript.episodeId = episodeId;
            transcript.source = "LOCAL";
            transcript.segmentsJson = "[]";
            transcript.segmentCount = 0;
            transcript.updatedAt = 1_000L;
            database.knowledgeDao().saveTranscript(transcript);

            com.localpodcast.core.database.entity.TranscriptChunkEntity chunk =
                    new com.localpodcast.core.database.entity.TranscriptChunkEntity();
            chunk.episodeId = episodeId;
            chunk.feedId = feed.id;
            chunk.startMs = 1_000L;
            chunk.endMs = 5_000L;
            chunk.text = "测试转写分块";
            database.knowledgeDao().insertChunks(java.util.Collections.singletonList(chunk));

            com.localpodcast.core.database.entity.KnowledgeCardEntity card =
                    new com.localpodcast.core.database.entity.KnowledgeCardEntity();
            card.episodeId = episodeId;
            card.feedId = feed.id;
            card.summary = "测试摘要";
            card.source = "TRANSCRIPT";
            card.generatedAt = 1_000L;
            database.knowledgeDao().saveCard(card);

            assertEquals(1, database.knowledgeDao().countTranscripts());
            assertEquals(1, database.knowledgeDao().getChunksByEpisode(episodeId).size());
            assertNotNull(database.knowledgeDao().findCard(episodeId));

            sqlite.execSQL("DELETE FROM episodes WHERE id = " + episodeId);
            assertEquals(0, database.knowledgeDao().countTranscripts());
            assertTrue(database.knowledgeDao().getChunksByEpisode(episodeId).isEmpty());
            assertNull(database.knowledgeDao().findCard(episodeId));

            try (Cursor cursor = sqlite.query("SELECT identity_hash FROM room_master_table")) {
                assertTrue(cursor.moveToFirst());
                assertEquals(readSchema(9).getAsJsonObject("database").get("identityHash").getAsString(),
                        cursor.getString(0));
            }
        } finally {
            database.close();
        }
    }

    /**
     * 版本 5 → 6：新增收件箱、自定义分类、通知与健康检查字段；写入收件箱基线。
     */
    @Test
    public void migrationFrom5To6AddsInboxAndCategories() throws InterruptedException {
        JsonObject schema = readSchema(5);
        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 5);
        seedVersion1Data(databaseFile);

        long before = System.currentTimeMillis();
        AppDatabase database = openWithMigrations();
        try {
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
            FeedEntity feed = database.feedDao().findByUrl("https://example.com/feed.xml");
            assertNotNull(feed);
            assertEquals("旧订阅", feed.title);
            assertEquals(1, database.episodeDao().getByFeed(feed.id).size());

            // 新字段默认值
            assertFalse(feed.notifyEnabled);
            assertEquals(0, feed.consecutiveFailures);
            assertNull(feed.lastErrorType);
            assertNull(feed.lastHealthCheckAt);
            assertEquals("FEED", database.feedDao().getCategories(feed.id).isEmpty()
                    ? "FEED" : database.feedDao().getCategories(feed.id).get(0));

            // 收件箱基线写入迁移时刻，历史剧集不进入收件箱
            assertNotNull(database.appMetaDao().find("inbox_baseline_at"));
            long baseline = Long.parseLong(database.appMetaDao().find("inbox_baseline_at").value);
            assertTrue(baseline >= before);
            assertEquals(0, LiveDataTestSupport.awaitValue(
                    database.inboxDao().observeUnreadCount()).intValue());

            // 新表可用
            com.localpodcast.core.database.entity.CustomCategoryEntity custom =
                    new com.localpodcast.core.database.entity.CustomCategoryEntity();
            custom.name = "我的分类";
            custom.createdAt = 1_000L;
            database.customCategoryDao().insert(custom);
            assertEquals(1, database.customCategoryDao().getAll().size());
            assertEquals(0, database.inboxDao().getUnreadFeedEpisodes().size());

            try (Cursor cursor = sqlite.query("SELECT identity_hash FROM room_master_table")) {
                assertTrue(cursor.moveToFirst());
                assertEquals(readSchema(9).getAsJsonObject("database").get("identityHash").getAsString(),
                        cursor.getString(0));
            }
        } finally {
            database.close();
        }
    }

    /**
     * 版本 6 → 7：新增 feed_sources 表，并为既有订阅写入当前生效主源。
     */
    @Test
    public void migrationFrom6To7SeedsPrimaryFeedSource() {
        JsonObject schema = readSchema(6);
        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 6);
        seedVersion1Data(databaseFile);

        AppDatabase database = openWithMigrations();
        try {
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
            java.util.List<com.localpodcast.core.database.entity.FeedSourceEntity> sources =
                    database.feedSourceDao().getByFeed(1L);
            assertEquals(1, sources.size());
            assertEquals("https://example.com/feed.xml", sources.get(0).url);
            assertEquals(com.localpodcast.core.database.entity.FeedSourceEntity.STATUS_ACTIVE,
                    sources.get(0).status);
            assertEquals(0, sources.get(0).priority);

            try (Cursor cursor = sqlite.query("SELECT identity_hash FROM room_master_table")) {
                assertTrue(cursor.moveToFirst());
                assertEquals(readSchema(9).getAsJsonObject("database").get("identityHash").getAsString(),
                        cursor.getString(0));
            }
        } finally {
            database.close();
        }
    }

    /**
     * 版本 7 → 9：经 7→8 书签表与 8→9 笔记表后，数据完整且新表可用。
     */
    @Test
    public void migrationFrom7To8AddsNotesTables() throws InterruptedException {
        JsonObject schema = readSchema(7);
        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 7);
        seedVersion1Data(databaseFile);

        AppDatabase database = openWithMigrations();
        try {
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
            FeedEntity feed = database.feedDao().findByUrl("https://example.com/feed.xml");
            assertNotNull(feed);
            long episodeId = database.episodeDao().getByFeed(feed.id).get(0).id;

            com.localpodcast.core.database.entity.BookmarkEntity bookmark =
                    new com.localpodcast.core.database.entity.BookmarkEntity();
            bookmark.episodeId = episodeId;
            bookmark.positionMs = 12_000L;
            bookmark.title = "书签";
            bookmark.note = "备注";
            bookmark.createdAt = 1_000L;
            bookmark.updatedAt = 1_000L;
            long bookmarkId = database.notesDao().insertBookmark(bookmark);
            assertTrue(bookmarkId > 0L);

            com.localpodcast.core.database.entity.EpisodeNoteEntity note =
                    new com.localpodcast.core.database.entity.EpisodeNoteEntity();
            note.episodeId = episodeId;
            note.content = "听后笔记";
            note.updatedAt = 1_000L;
            database.notesDao().upsertNote(note);

            com.localpodcast.core.database.entity.TagEntity tag =
                    new com.localpodcast.core.database.entity.TagEntity();
            tag.name = "重点";
            tag.color = "#FF0000";
            tag.createdAt = 1_000L;
            long tagId = database.notesDao().insertTag(tag);
            assertTrue(tagId > 0L);

            com.localpodcast.core.database.entity.NoteTagEntity noteTag =
                    new com.localpodcast.core.database.entity.NoteTagEntity();
            noteTag.episodeId = episodeId;
            noteTag.tagId = tagId;
            database.notesDao().insertNoteTag(noteTag);

            com.localpodcast.core.database.entity.ClipEntity clip =
                    new com.localpodcast.core.database.entity.ClipEntity();
            clip.episodeId = episodeId;
            clip.startMs = 1_000L;
            clip.endMs = 5_000L;
            clip.title = "片段";
            clip.createdAt = 1_000L;
            clip.updatedAt = 1_000L;
            assertTrue(database.notesDao().insertClip(clip) > 0L);

            com.localpodcast.core.database.entity.NoteImageEntity image =
                    new com.localpodcast.core.database.entity.NoteImageEntity();
            image.episodeId = episodeId;
            image.localPath = "/tmp/a.jpg";
            image.mimeType = "image/jpeg";
            image.sizeBytes = 42L;
            image.createdAt = 1_000L;
            assertTrue(database.notesDao().insertImage(image) > 0L);

            // 级联删除：删除剧集后笔记、书签、片段与笔记标签关联都被清理
            sqlite.execSQL("DELETE FROM episodes WHERE id = " + episodeId);
            assertFalse(database.notesDao().getAllTags().isEmpty());
            assertNull(database.notesDao().findNote(episodeId));
            assertTrue(LiveDataTestSupport.awaitValue(
                    database.notesDao().observeBookmarks(episodeId)).isEmpty());
            assertTrue(LiveDataTestSupport.awaitValue(
                    database.notesDao().observeTagsForNote(episodeId)).isEmpty());
        } finally {
            database.close();
        }
    }

    /**
     * 版本 8（develop#2 书签 schema）→ 9：旧 bookmarks 数据迁入 episode_bookmarks，
     * 且新增笔记表可用。
     */
    @Test
    public void migrationFromLegacyV8CopiesBookmarks() throws InterruptedException {
        JsonObject schema = readSchema(8);
        File databaseFile = context.getDatabasePath(DB_NAME);
        createVersionDatabase(databaseFile, schema, 8);
        seedVersion1Data(databaseFile);
        SQLiteDatabase legacy = SQLiteDatabase.openOrCreateDatabase(databaseFile, null);
        try {
            legacy.execSQL("INSERT INTO bookmarks (episode_id, position_ms, note, created_at)"
                    + " VALUES (1, 12345, '旧书签备注', 999)");
        } finally {
            legacy.close();
        }

        AppDatabase database = openWithMigrations();
        try {
            SupportSQLiteDatabase sqlite = database.getOpenHelper().getWritableDatabase();
            java.util.List<com.localpodcast.core.database.entity.BookmarkEntity> copied =
                    LiveDataTestSupport.awaitValue(
                            database.notesDao().observeBookmarks(1L));
            assertEquals(1, copied.size());
            assertEquals(12345L, copied.get(0).positionMs);
            assertEquals("旧书签备注", copied.get(0).note);
            assertEquals(999L, copied.get(0).createdAt);

            try (Cursor cursor = sqlite.query("SELECT identity_hash FROM room_master_table")) {
                assertTrue(cursor.moveToFirst());
                assertEquals(readSchema(9).getAsJsonObject("database").get("identityHash").getAsString(),
                        cursor.getString(0));
            }
        } finally {
            database.close();
        }
    }

    /** 以完整迁移链打开数据库。 */
    private AppDatabase openWithMigrations() {
        return Room.databaseBuilder(context, AppDatabase.class, DB_NAME)
                .addMigrations(Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3,
                        Migrations.MIGRATION_3_4, Migrations.MIGRATION_4_5,
                        Migrations.MIGRATION_5_6, Migrations.MIGRATION_6_7,
                        Migrations.MIGRATION_7_8, Migrations.MIGRATION_8_9)
                .allowMainThreadQueries()
                .build();
    }

    /** 构造一条按日聚合记录。 */
    private static com.localpodcast.core.database.entity.ListeningStatsDailyEntity dailyEntity(
            long listenedMs, long feedId, String feedTitle) {
        com.localpodcast.core.database.entity.ListeningStatsDailyEntity entity =
                new com.localpodcast.core.database.entity.ListeningStatsDailyEntity();
        entity.dayStartMs = 1_700_000_000_000L;
        entity.feedId = feedId;
        entity.feedTitle = feedTitle;
        entity.listenedMs = listenedMs;
        return entity;
    }

    /** 用导出的 schema 手工建库。 */
    private void createVersionDatabase(File file, JsonObject schema, int version) {
        file.getParentFile().mkdirs();
        SQLiteDatabase sqlite = SQLiteDatabase.openOrCreateDatabase(file, null);
        try {
            JsonArray entities = schema.getAsJsonObject("database").getAsJsonArray("entities");
            for (JsonElement element : entities) {
                JsonObject entity = element.getAsJsonObject();
                String table = entity.get("tableName").getAsString();
                String createSql = entity.get("createSql").getAsString()
                        .replace("${TABLE_NAME}", table);
                sqlite.execSQL(createSql);
                JsonArray indices = entity.has("indices")
                        ? entity.getAsJsonArray("indices") : new JsonArray();
                for (JsonElement indexElement : indices) {
                    String indexSql = indexElement.getAsJsonObject().get("createSql").getAsString()
                            .replace("${TABLE_NAME}", table);
                    sqlite.execSQL(indexSql);
                }
            }
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS room_master_table"
                    + " (id INTEGER PRIMARY KEY,identity_hash TEXT)");
            sqlite.execSQL("INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES (42, ?)",
                    new Object[]{schema.getAsJsonObject("database").get("identityHash").getAsString()});
            sqlite.execSQL("PRAGMA user_version = " + version);
        } finally {
            sqlite.close();
        }
    }

    private void seedVersion1Data(File file) {
        SQLiteDatabase sqlite = SQLiteDatabase.openOrCreateDatabase(file, null);
        try {
            sqlite.execSQL("INSERT INTO feeds (id, url, title, site_url, description, image_url, author,"
                    + " etag, last_modified, last_fetched_at, last_success_at, last_error, sort_order,"
                    + " keep_updated, subscribed_at, updated_at)"
                    + " VALUES (1, 'https://example.com/feed.xml', '旧订阅', NULL, NULL, NULL, NULL,"
                    + " NULL, NULL, NULL, NULL, NULL, 0, 1, 100, 100)");
            sqlite.execSQL("INSERT INTO episodes (id, feed_id, guid, title, link, description,"
                    + " content_html, enclosure_url, mime_type, size_bytes, duration_ms, published_at,"
                    + " image_url, chapters_url, transcript_url, transcript_type, media_kind,"
                    + " alternate_url, alternate_mime_type, in_feed, added_at, updated_at)"
                    + " VALUES (1, 1, 'old-guid', '旧剧集', NULL, NULL, NULL, NULL, NULL, NULL, NULL,"
                    + " NULL, NULL, NULL, NULL, NULL, 'AUDIO', NULL, NULL, 1, 100, 100)");
        } finally {
            sqlite.close();
        }
    }

    private JsonObject readSchema(int version) {
        File file = schemaFile(version);
        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, JsonObject.class);
        } catch (Exception e) {
            throw new IllegalStateException("无法读取 schema " + version, e);
        }
    }

    /** 在工程目录中定位导出的 schema 文件。 */
    private File schemaFile(int version) {
        String relative = "core/database/schemas/com.localpodcast.core.database.AppDatabase/" + version + ".json";
        File current = new File(System.getProperty("user.dir"));
        for (int i = 0; i < 6 && current != null; i++) {
            File candidate = new File(current, relative);
            if (candidate.isFile()) {
                return candidate;
            }
            File moduleRelative = new File(current,
                    "schemas/com.localpodcast.core.database.AppDatabase/" + version + ".json");
            if (moduleRelative.isFile()) {
                return moduleRelative;
            }
            current = current.getParentFile();
        }
        return null;
    }
}
