package com.localpodcast.core.model;

/**
 * 播放进度领域模型，对应 {@code playback_progress} 表。
 */
public class PlaybackProgress {

    /** 剧集 id（主键）。 */
    public long episodeId;

    /** 已播放位置（毫秒）。 */
    public long positionMs;

    /** 媒体总时长（毫秒）。 */
    public long durationMs;

    /** 是否已完成（完成判定由播放层写入）。 */
    public boolean completed;

    /** 最后播放时间戳（毫秒）。 */
    public Long lastPlayedAt;

    /** 记录更新时间戳（毫秒）。 */
    public long updatedAt;
}
