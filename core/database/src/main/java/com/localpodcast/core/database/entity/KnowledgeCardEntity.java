package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * 播客知识卡片表：摘要、自动章节与提取出的关键词/人物/书籍/链接，随剧集级联删除。
 */
@Entity(tableName = "knowledge_cards",
        foreignKeys = @ForeignKey(entity = EpisodeEntity.class,
                parentColumns = "id",
                childColumns = "episode_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("episode_id"), @Index("feed_id")})
public class KnowledgeCardEntity {

    @PrimaryKey
    @ColumnInfo(name = "episode_id")
    public long episodeId;

    @ColumnInfo(name = "feed_id")
    public long feedId;

    @ColumnInfo(name = "episode_title")
    public String episodeTitle;

    @ColumnInfo(name = "feed_title")
    public String feedTitle;

    @ColumnInfo(name = "summary")
    public String summary;

    @ColumnInfo(name = "keywords_json")
    public String keywordsJson;

    @ColumnInfo(name = "persons_json")
    public String personsJson;

    @ColumnInfo(name = "books_json")
    public String booksJson;

    @ColumnInfo(name = "links_json")
    public String linksJson;

    @ColumnInfo(name = "chapters_json")
    public String chaptersJson;

    /** TRANSCRIPT / SHOWNOTES。 */
    @ColumnInfo(name = "source")
    public String source;

    @ColumnInfo(name = "generated_at")
    public long generatedAt;
}
