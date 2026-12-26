package com.localpodcast.core.database.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.localpodcast.core.model.MediaKind;

/**
 * 剧集表：{@code (feed_id, guid)} 唯一，随订阅级联删除。
 */
@Entity(tableName = "episodes",
        foreignKeys = @ForeignKey(entity = FeedEntity.class,
                parentColumns = "id",
                childColumns = "feed_id",
                onDelete = ForeignKey.CASCADE),
        indices = {
                @Index(value = {"feed_id", "guid"}, unique = true),
                @Index(value = {"feed_id", "published_at"}),
                @Index(value = {"feed_id", "favorite"})
        })
public class EpisodeEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 稳定标识；原始 guid 缺失时由解析器合成。 */
    @NonNull
    @ColumnInfo(name = "guid")
    public String guid = "";

    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "link")
    public String link;

    @ColumnInfo(name = "description")
    public String description;

    @ColumnInfo(name = "content_html")
    public String contentHtml;

    @ColumnInfo(name = "enclosure_url")
    public String enclosureUrl;

    @ColumnInfo(name = "mime_type")
    public String mimeType;

    @ColumnInfo(name = "size_bytes")
    public Long sizeBytes;

    @ColumnInfo(name = "duration_ms")
    public Long durationMs;

    @ColumnInfo(name = "published_at")
    public Long publishedAt;

    @ColumnInfo(name = "image_url")
    public String imageUrl;

    @ColumnInfo(name = "chapters_url")
    public String chaptersUrl;

    @ColumnInfo(name = "transcript_url")
    public String transcriptUrl;

    @ColumnInfo(name = "transcript_type")
    public String transcriptType;

    /** 主媒体类型（AUDIO / VIDEO）。 */
    @NonNull
    @ColumnInfo(name = "media_kind")
    public MediaKind mediaKind = MediaKind.AUDIO;

    @ColumnInfo(name = "alternate_url")
    public String alternateUrl;

    @ColumnInfo(name = "alternate_mime_type")
    public String alternateMimeType;

    /** 是否收藏。 */
    @ColumnInfo(name = "favorite", defaultValue = "0")
    public boolean favorite;

    /** 是否仍在订阅源中。 */
    @ColumnInfo(name = "in_feed")
    public boolean inFeed = true;

    @ColumnInfo(name = "added_at")
    public long addedAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
