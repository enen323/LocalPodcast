package com.localpodcast.core.database.entity;

import androidx.room.ColumnInfo;
import androidx.room.Embedded;

/**
 * 剧集列表行：剧集本体 + 播放进度 + 下载状态。
 *
 * <p>由 {@code episodes} 与 {@code playback_progress}、{@code download_tasks} 联表查询得到，
 * 列名前缀区分同名列，避免歧义。
 */
public class EpisodeListRow {

    /** 剧集本体。 */
    @Embedded
    public EpisodeEntity episode;

    /** 已播放位置（毫秒），没有进度记录时为 null。 */
    @ColumnInfo(name = "progress_position_ms")
    public Long positionMs;

    /** 进度记录里的时长（毫秒）。 */
    @ColumnInfo(name = "progress_duration_ms")
    public Long progressDurationMs;

    /** 是否已听完。 */
    @ColumnInfo(name = "progress_completed")
    public Boolean completed;

    /** 下载状态（枚举名）。 */
    @ColumnInfo(name = "download_state")
    public String downloadState;

    /** 下载文件路径。 */
    @ColumnInfo(name = "download_local_path")
    public String localPath;

    /** 所属订阅标题。 */
    @ColumnInfo(name = "feed_title")
    public String feedTitle;
}
