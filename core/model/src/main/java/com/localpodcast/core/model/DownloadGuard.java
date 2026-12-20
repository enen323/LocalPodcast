package com.localpodcast.core.model;

/**
 * 下载与播放之间的守卫契约。
 *
 * <p>实现位于播放层：下载模块通过该接口判断某个剧集是否正在播放，
 * 以及本地文件被删除后如何安全地停止或切换播放，避免 core 模块之间形成依赖环。
 */
public interface DownloadGuard {

    /**
     * 指定剧集是否正在播放。
     */
    boolean isCurrentlyPlaying(long episodeId);

    /**
     * 本地文件被删除后的处理：停止播放或切换到在线流。
     *
     * @param episodeId 本地文件被删除的剧集 id
     */
    void onLocalFileRemoved(long episodeId);
}
