package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Embedded;

/**
 * 收件箱列表行：收件箱状态 + 剧集本体 + 订阅信息 + 播放/下载状态。
 */
public class InboxRow {

    @Embedded
    public EpisodeEntity episode;

    @ColumnInfo(name = "archived_at")
    public Long archivedAt;

    @ColumnInfo(name = "received_at")
    public long receivedAt;

    @ColumnInfo(name = "feed_title")
    public String feedTitle;

    @ColumnInfo(name = "feed_image_url")
    public String feedImageUrl;

    @ColumnInfo(name = "progress_completed")
    public Boolean completed;

    @ColumnInfo(name = "download_state")
    public String downloadState;
}
