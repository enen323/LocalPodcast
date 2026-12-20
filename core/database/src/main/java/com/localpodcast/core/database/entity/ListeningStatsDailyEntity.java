package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;

/**
 * 按本地日聚合的收听统计。
 *
 * <p>这是统计口径的持久化事实来源：它既不与订阅建立外键（取消订阅不会回溯扣减累计时长），
 * 也不随播放历史清空而删除（清空历史只影响展示用的会话记录）。
 *
 * <p>{@code day_start_ms} 是该本地日 00:00 的时间戳，聚合时按本地时区切日。
 */
@Entity(tableName = "listening_stats_daily",
        primaryKeys = {"day_start_ms", "feed_id"},
        indices = {@Index("feed_id")})
public class ListeningStatsDailyEntity {

    /** 本地日起始时间戳（毫秒）。 */
    @ColumnInfo(name = "day_start_ms")
    public long dayStartMs;

    /** 订阅 id 快照；订阅已删除时仍保留。 */
    @ColumnInfo(name = "feed_id")
    public long feedId;

    /** 订阅标题快照。 */
    @ColumnInfo(name = "feed_title")
    public String feedTitle;

    /** 该本地日内该订阅的收听时长（毫秒）。 */
    @ColumnInfo(name = "listened_ms")
    public long listenedMs;
}
