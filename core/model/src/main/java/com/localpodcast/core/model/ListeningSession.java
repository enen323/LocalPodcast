package com.localpodcast.core.model;

/**
 * 收听会话，对应 {@code listening_sessions} 表。
 */
public class ListeningSession {

    /** 主键。 */
    public long id;

    /** 剧集 id。 */
    public long episodeId;

    /** 开始时间戳（毫秒）。 */
    public long startedAt;

    /** 结束时间戳（毫秒），未结束时为 null。 */
    public Long endedAt;

    /** 实际收听时长（毫秒，wall-clock，不按倍速折算）。 */
    public long listenedMs;

    /** 本次会话到达过的最大播放位置（毫秒）。 */
    public long maxPositionMs;
}
