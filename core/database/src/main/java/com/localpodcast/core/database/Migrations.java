package com.localpodcast.core.database;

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

    /** 7 → 8：新增时间点书签表。 */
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

    private Migrations() {
    }
}
