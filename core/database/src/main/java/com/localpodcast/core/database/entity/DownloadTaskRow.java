package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Embedded;

/**
 * 下载任务联表行：任务本体 + 剧集标题 + 所属订阅。
 */
public class DownloadTaskRow {

    /** 下载任务本体。 */
    @Embedded
    public DownloadTaskEntity task;

    /** 剧集标题。 */
    @ColumnInfo(name = "episode_title")
    public String episodeTitle;

    /** 所属订阅 id。 */
    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 所属订阅标题。 */
    @ColumnInfo(name = "feed_title")
    public String feedTitle;
}
