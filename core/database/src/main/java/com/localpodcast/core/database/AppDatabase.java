package com.localpodcast.core.database;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import com.localpodcast.core.database.dao.AppMetaDao;
import com.localpodcast.core.database.dao.CustomCategoryDao;
import com.localpodcast.core.database.dao.DownloadTaskDao;
import com.localpodcast.core.database.dao.EpisodeDao;
import com.localpodcast.core.database.dao.FeedDao;
import com.localpodcast.core.database.dao.FeedSourceDao;
import com.localpodcast.core.database.dao.InboxDao;
import com.localpodcast.core.database.dao.KnowledgeDao;
import com.localpodcast.core.database.dao.ListeningSessionDao;
import com.localpodcast.core.database.dao.ListeningStatsDailyDao;
import com.localpodcast.core.database.dao.NotesDao;
import com.localpodcast.core.database.dao.PlaybackProgressDao;
import com.localpodcast.core.database.dao.QueueDao;
import com.localpodcast.core.database.dao.StatsDao;
import com.localpodcast.core.database.entity.AppMetaEntity;
import com.localpodcast.core.database.entity.BookmarkEntity;
import com.localpodcast.core.database.entity.ClipEntity;
import com.localpodcast.core.database.entity.CustomCategoryEntity;
import com.localpodcast.core.database.entity.DatabaseConverters;
import com.localpodcast.core.database.entity.DownloadTaskEntity;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.EpisodeNoteEntity;
import com.localpodcast.core.database.entity.EpisodeRelationEntity;
import com.localpodcast.core.database.entity.EpisodeTagEntity;
import com.localpodcast.core.database.entity.EpisodeTranscriptEntity;
import com.localpodcast.core.database.entity.FeedCategoryEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.database.entity.FeedSourceEntity;
import com.localpodcast.core.database.entity.InboxEntryEntity;
import com.localpodcast.core.database.entity.KnowledgeCardEntity;
import com.localpodcast.core.database.entity.ListeningSessionEntity;
import com.localpodcast.core.database.entity.ListeningStatsDailyEntity;
import com.localpodcast.core.database.entity.NoteImageEntity;
import com.localpodcast.core.database.entity.NoteTagEntity;
import com.localpodcast.core.database.entity.PlaybackProgressEntity;
import com.localpodcast.core.database.entity.QueueItemEntity;
import com.localpodcast.core.database.entity.TagEntity;
import com.localpodcast.core.database.entity.TranscriptChunkEntity;

/**
 * 应用数据库：订阅、剧集、播放进度、队列、下载任务、收听会话与通用元数据。
 *
 * <p>schema JSON 导出到 {@code core/database/schemas} 并随仓库提交；
 * 版本 1 为基础结构，版本 2 追加每订阅偏好与收藏字段（见 {@link Migrations#MIGRATION_1_2}），
 * 版本 3 追加自动下载开启时间戳（见 {@link Migrations#MIGRATION_2_3}），
 * 版本 4 追加按本地日聚合的收听统计表（见 {@link Migrations#MIGRATION_3_4}），
 * 版本 5 追加转写文本、分块索引与知识卡片表（见 {@link Migrations#MIGRATION_4_5}）；
 * 版本 6 追加收件箱、自定义分类、通知与健康检查字段（见 {@link Migrations#MIGRATION_5_6}）；
 * 版本 7 追加多 RSS 源表（见 {@link Migrations#MIGRATION_6_7}）；
 * 版本 8 追加时间点书签表（见 {@link Migrations#MIGRATION_7_8}）；
 * 版本 9 追加听后笔记、标签、片段剪藏、图片附件与笔记关联表（见 {@link Migrations#MIGRATION_8_9}）。
 */
@Database(
        entities = {
                FeedEntity.class,
                FeedCategoryEntity.class,
                EpisodeEntity.class,
                PlaybackProgressEntity.class,
                QueueItemEntity.class,
                DownloadTaskEntity.class,
                ListeningSessionEntity.class,
                ListeningStatsDailyEntity.class,
                AppMetaEntity.class,
                EpisodeTranscriptEntity.class,
                TranscriptChunkEntity.class,
                KnowledgeCardEntity.class,
                InboxEntryEntity.class,
                CustomCategoryEntity.class,
                FeedSourceEntity.class,
                BookmarkEntity.class,
                EpisodeNoteEntity.class,
                TagEntity.class,
                NoteTagEntity.class,
                EpisodeTagEntity.class,
                ClipEntity.class,
                NoteImageEntity.class,
                EpisodeRelationEntity.class
        },
        version = 9,
        exportSchema = true)
@TypeConverters({DatabaseConverters.class})
public abstract class AppDatabase extends RoomDatabase {

    public abstract FeedDao feedDao();

    public abstract EpisodeDao episodeDao();

    public abstract PlaybackProgressDao playbackProgressDao();

    public abstract QueueDao queueDao();

    public abstract DownloadTaskDao downloadTaskDao();

    public abstract ListeningSessionDao listeningSessionDao();

    public abstract ListeningStatsDailyDao listeningStatsDailyDao();

    public abstract StatsDao statsDao();

    public abstract AppMetaDao appMetaDao();

    public abstract KnowledgeDao knowledgeDao();

    public abstract InboxDao inboxDao();

    public abstract CustomCategoryDao customCategoryDao();

    public abstract FeedSourceDao feedSourceDao();

    public abstract NotesDao notesDao();
}
