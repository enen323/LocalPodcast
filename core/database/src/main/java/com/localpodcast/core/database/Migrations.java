package com.localpodcast.core.database;

import android.database.Cursor;

import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * 数据库迁移。
 *
 * <p>版本 1 为基础结构（订阅、分类、剧集、进度、队列、下载任务、收听会话、元数据）；
 * 版本 2 追加每订阅偏好字段与剧集收藏字段，并补齐 {@code (feed_id, favorite)} 索引。
 */
public final class Migrations {

    /** 1 → 2：新增每订阅偏好字段与收藏字段。 */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE feeds ADD COLUMN auto_download_enabled INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE feeds ADD COLUMN auto_download_limit INTEGER NOT NULL DEFAULT 3");
            database.execSQL("ALTER TABLE feeds ADD COLUMN auto_delete_after_days INTEGER NOT NULL DEFAULT 7");
            database.execSQL("ALTER TABLE feeds ADD COLUMN playback_speed_override REAL");
            database.execSQL("ALTER TABLE feeds ADD COLUMN skip_intro_ms INTEGER");
            database.execSQL("ALTER TABLE feeds ADD COLUMN skip_outro_ms INTEGER");
            database.execSQL("ALTER TABLE feeds ADD COLUMN skip_silence_override INTEGER");
            database.execSQL("ALTER TABLE feeds ADD COLUMN volume_boost_override INTEGER");
            database.execSQL("ALTER TABLE episodes ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0");
            database.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_episodes_feed_id_favorite ON episodes (feed_id, favorite)");
        }
    };

    /** 2 → 3：新增自动下载开启时间戳，用于判定"开启之后新增的剧集"。 */
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE feeds ADD COLUMN auto_download_enabled_at INTEGER");
        }
    };

    /** 3 → 4：新增按本地日聚合的收听统计表。 */
    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `listening_stats_daily` ("
                    + "`day_start_ms` INTEGER NOT NULL, "
                    + "`feed_id` INTEGER NOT NULL, "
                    + "`feed_title` TEXT, "
                    + "`listened_ms` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`day_start_ms`, `feed_id`))");
            database.execSQL("CREATE INDEX IF NOT EXISTS index_listening_stats_daily_feed_id"
                    + " ON listening_stats_daily (`feed_id`)");
        }
    };

    /** 4 → 5：新增转写文本、检索分块与知识卡片表（播客问答 / 自动章节与摘要）。 */
    public static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `episode_transcripts` ("
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`source` TEXT, "
                    + "`segments_json` TEXT, "
                    + "`segment_count` INTEGER NOT NULL, "
                    + "`updated_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`episode_id`), "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_transcripts_episode_id`"
                    + " ON `episode_transcripts` (`episode_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `transcript_chunks` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`feed_id` INTEGER NOT NULL, "
                    + "`start_ms` INTEGER NOT NULL, "
                    + "`end_ms` INTEGER NOT NULL, "
                    + "`text` TEXT, "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_transcript_chunks_episode_id`"
                    + " ON `transcript_chunks` (`episode_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_transcript_chunks_feed_id`"
                    + " ON `transcript_chunks` (`feed_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_cards` ("
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`feed_id` INTEGER NOT NULL, "
                    + "`episode_title` TEXT, "
                    + "`feed_title` TEXT, "
                    + "`summary` TEXT, "
                    + "`keywords_json` TEXT, "
                    + "`persons_json` TEXT, "
                    + "`books_json` TEXT, "
                    + "`links_json` TEXT, "
                    + "`chapters_json` TEXT, "
                    + "`source` TEXT, "
                    + "`generated_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`episode_id`), "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_cards_episode_id`"
                    + " ON `knowledge_cards` (`episode_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_cards_feed_id`"
                    + " ON `knowledge_cards` (`feed_id`)");
        }
    };

    /** 5 → 6：新增收件箱、自定义分类、更新通知与健康检查字段。 */
    public static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `inbox_entries` ("
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`archived_at` INTEGER, "
                    + "`received_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`episode_id`), "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_inbox_entries_archived_at`"
                    + " ON `inbox_entries` (`archived_at`)");

            // 老用户不会被历史剧集灌满收件箱：基线为迁移执行时刻
            database.execSQL("INSERT OR REPLACE INTO `app_meta` (`key`, `value`) VALUES"
                    + " ('inbox_baseline_at', '" + System.currentTimeMillis() + "')");

            database.execSQL("CREATE TABLE IF NOT EXISTS `custom_categories` ("
                    + "`name` TEXT NOT NULL, "
                    + "`sort_order` INTEGER NOT NULL DEFAULT 0, "
                    + "`created_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`name`))");

            database.execSQL("ALTER TABLE `feed_categories` ADD COLUMN `origin`"
                    + " TEXT NOT NULL DEFAULT 'FEED'");

            database.execSQL("ALTER TABLE `feeds` ADD COLUMN `notify_enabled`"
                    + " INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `feeds` ADD COLUMN `consecutive_failures`"
                    + " INTEGER NOT NULL DEFAULT 0");
            database.execSQL("ALTER TABLE `feeds` ADD COLUMN `last_error_type` TEXT");
            database.execSQL("ALTER TABLE `feeds` ADD COLUMN `last_health_check_at` INTEGER");
        }
    };

    /** 6 → 7：新增多 RSS 源表，并为既有订阅写入当前生效主源。 */
    public static final Migration MIGRATION_6_7 = new Migration(6, 7) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `feed_sources` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`feed_id` INTEGER NOT NULL, "
                    + "`url` TEXT NOT NULL, "
                    + "`priority` INTEGER NOT NULL DEFAULT 0, "
                    + "`etag` TEXT, "
                    + "`last_modified` TEXT, "
                    + "`status` TEXT NOT NULL, "
                    + "`last_error` TEXT, "
                    + "`last_success_at` INTEGER, "
                    + "FOREIGN KEY(`feed_id`) REFERENCES `feeds`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_sources_feed_id`"
                    + " ON `feed_sources` (`feed_id`)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_feed_sources_url`"
                    + " ON `feed_sources` (`url`)");
            database.execSQL("INSERT OR IGNORE INTO `feed_sources`"
                    + " (`feed_id`, `url`, `priority`, `etag`, `last_modified`, `status`,"
                    + " `last_error`, `last_success_at`)"
                    + " SELECT `id`, `url`, 0, `etag`, `last_modified`, 'ACTIVE',"
                    + " `last_error`, `last_success_at` FROM `feeds`");
        }
    };

    /** 7 → 8：新增时间点书签表（与 develop#2 书签/播放场景分支保持同一版本历史）。 */
    public static final Migration MIGRATION_7_8 = new Migration(7, 8) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `bookmarks` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`position_ms` INTEGER NOT NULL, "
                    + "`note` TEXT, "
                    + "`created_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS"
                    + " `index_bookmarks_episode_id_position_ms`"
                    + " ON `bookmarks` (`episode_id`, `position_ms`)");
        }
    };

    /**
     * 8 → 9：新增笔记/标签/片段/图片/关联表，并把旧版本 v8（develop#2）的
     * `bookmarks` 数据迁入 `episode_bookmarks`。
     *
     * <p>所有建表语句均使用 IF NOT EXISTS，以兼容此前已用其它 v8 schema 打开过的库。
     */
    public static final Migration MIGRATION_8_9 = new Migration(8, 9) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `episode_bookmarks` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`position_ms` INTEGER NOT NULL, "
                    + "`title` TEXT, "
                    + "`note` TEXT, "
                    + "`created_at` INTEGER NOT NULL, "
                    + "`updated_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_bookmarks_episode_id`"
                    + " ON `episode_bookmarks` (`episode_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_bookmarks_episode_id_position_ms`"
                    + " ON `episode_bookmarks` (`episode_id`, `position_ms`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `episode_notes` ("
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`content` TEXT, "
                    + "`updated_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`episode_id`), "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");

            database.execSQL("CREATE TABLE IF NOT EXISTS `tags` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT, "
                    + "`color` TEXT, "
                    + "`created_at` INTEGER NOT NULL)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name`"
                    + " ON `tags` (`name`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `note_tags` ("
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`tag_id` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`episode_id`, `tag_id`), "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episode_notes`(`episode_id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE, "
                    + "FOREIGN KEY(`tag_id`) REFERENCES `tags`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_note_tags_episode_id`"
                    + " ON `note_tags` (`episode_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_note_tags_tag_id`"
                    + " ON `note_tags` (`tag_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `episode_tags` ("
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`tag_id` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`episode_id`, `tag_id`), "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE, "
                    + "FOREIGN KEY(`tag_id`) REFERENCES `tags`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_tags_episode_id`"
                    + " ON `episode_tags` (`episode_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_tags_tag_id`"
                    + " ON `episode_tags` (`tag_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `clips` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`start_ms` INTEGER NOT NULL, "
                    + "`end_ms` INTEGER NOT NULL, "
                    + "`title` TEXT, "
                    + "`note` TEXT, "
                    + "`created_at` INTEGER NOT NULL, "
                    + "`updated_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_clips_episode_id`"
                    + " ON `clips` (`episode_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `note_images` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`episode_id` INTEGER NOT NULL, "
                    + "`local_path` TEXT, "
                    + "`mime_type` TEXT, "
                    + "`size_bytes` INTEGER NOT NULL, "
                    + "`created_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`episode_id`) REFERENCES `episode_notes`(`episode_id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_note_images_episode_id`"
                    + " ON `note_images` (`episode_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `episode_relations` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`from_episode_id` INTEGER NOT NULL, "
                    + "`to_episode_id` INTEGER NOT NULL, "
                    + "`note` TEXT, "
                    + "`created_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`from_episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE, "
                    + "FOREIGN KEY(`to_episode_id`) REFERENCES `episodes`(`id`)"
                    + " ON UPDATE NO ACTION ON DELETE CASCADE )");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_relations_from_episode_id`"
                    + " ON `episode_relations` (`from_episode_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_episode_relations_to_episode_id`"
                    + " ON `episode_relations` (`to_episode_id`)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS"
                    + " `index_episode_relations_from_episode_id_to_episode_id`"
                    + " ON `episode_relations` (`from_episode_id`, `to_episode_id`)");

            // develop#2 的 v8 只创建了 bookmarks 表：存在时把旧书签迁入当前表，避免用户数据丢失。
            boolean hasLegacyBookmarks = false;
            Cursor cursor = database.query(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name='bookmarks'");
            if (cursor != null) {
                try {
                    hasLegacyBookmarks = cursor.moveToFirst();
                } finally {
                    cursor.close();
                }
            }
            if (hasLegacyBookmarks) {
                database.execSQL("INSERT INTO `episode_bookmarks`"
                        + " (`episode_id`, `position_ms`, `title`, `note`,"
                        + " `created_at`, `updated_at`)"
                        + " SELECT `episode_id`, `position_ms`, '', `note`,"
                        + " `created_at`, `created_at` FROM `bookmarks`");
            }
        }
    };

    private Migrations() {
    }
}
