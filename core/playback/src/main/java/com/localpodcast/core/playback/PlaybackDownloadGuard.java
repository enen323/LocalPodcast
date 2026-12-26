package com.localpodcast.core.playback;

import com.localpodcast.core.model.DownloadGuard;

/**
 * 播放层的下载守卫。
 *
 * <p>回答"某剧集是否正在播放"，并在本地下载文件被删除时安全地把播放切回在线流，
 * 避免播放层与下载层互相依赖。
 */
public final class PlaybackDownloadGuard implements DownloadGuard {

    private final PlaybackController controller;

    public PlaybackDownloadGuard(PlaybackController controller) {
        this.controller = controller;
    }

    @Override
    public boolean isCurrentlyPlaying(long episodeId) {
        if (controller == null || episodeId <= 0L) {
            return false;
        }
        return controller.getCurrentEpisodeId() == episodeId;
    }

    @Override
    public void onLocalFileRemoved(long episodeId) {
        if (!isCurrentlyPlaying(episodeId)) {
            return;
        }
        // 重新装载当前剧集：本地文件已不存在，播放源自动回落到在线流。
        controller.reloadCurrentEpisode();
    }
}
