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

    private Migrations() {
    }
}
