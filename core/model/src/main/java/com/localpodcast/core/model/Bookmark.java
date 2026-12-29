package com.localpodcast.core.model;

import java.util.Objects;

/**
 * 时间点书签领域模型，对应 {@code bookmarks} 表。
 *
 * <p>保存某个剧集播放过程中某一时间点及用户备注，随剧集级联删除。
 */
public final class Bookmark {

    private final long id;
    private final long episodeId;
    private final long positionMs;
    private final String note;
    private final long createdAt;

    public Bookmark(long id, long episodeId, long positionMs, String note, long createdAt) {
        this.id = id;
        this.episodeId = episodeId;
        this.positionMs = Math.max(0L, positionMs);
        this.note = note == null ? "" : note;
        this.createdAt = createdAt;
    }

    /** 书签 id。 */
    public long getId() {
        return id;
    }

    /** 所属剧集 id。 */
    public long getEpisodeId() {
        return episodeId;
    }

    /** 书签时间点（毫秒）。 */
    public long getPositionMs() {
        return positionMs;
    }

    /** 用户备注；无备注时为空字符串。 */
    public String getNote() {
        return note;
    }

    /** 创建时间戳（毫秒）。 */
    public long getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Bookmark)) {
            return false;
        }
        Bookmark that = (Bookmark) other;
        return id == that.id && episodeId == that.episodeId
                && positionMs == that.positionMs && createdAt == that.createdAt
                && Objects.equals(note, that.note);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, episodeId, positionMs, note, createdAt);
    }
}
