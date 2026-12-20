package com.localpodcast.core.playback;

import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;

import com.localpodcast.core.model.PlaybackMediaItem;

/**
 * MediaItem 构建工厂。
 *
 * <p>媒体 id 使用剧集 id，便于会话与队列按剧集对齐；HLS 源固定使用
 * {@code application/x-mpegURL} 的 MIME 类型。元数据携带剧集标题、订阅名与封面，
 * 媒体通知、锁屏与系统媒体控件据此展示内容。
 */
public final class MediaItemFactory {

    private MediaItemFactory() {
    }

    /**
     * 构建 MediaItem。
     *
     * @param episodeId  剧集 id
     * @param uri        播放地址
     * @param mimeType   MIME 类型，可为 null
     */
    public static MediaItem create(long episodeId, String uri, String mimeType) {
        MediaItem.Builder builder = new MediaItem.Builder()
                .setMediaId(String.valueOf(episodeId));
        if (uri != null && !uri.trim().isEmpty()) {
            builder.setUri(uri.trim());
        }
        if (mimeType != null && !mimeType.trim().isEmpty()) {
            builder.setMimeType(mimeType.trim());
        }
        return builder.build();
    }

    /**
     * 构建带元数据的 MediaItem。
     *
     * @param item 播放列表条目
     */
    public static MediaItem create(PlaybackMediaItem item) {
        if (item == null) {
            return MediaItem.EMPTY;
        }
        MediaItem.Builder builder = new MediaItem.Builder()
                .setMediaId(String.valueOf(item.getEpisodeId()));
        if (item.getUri() != null && !item.getUri().trim().isEmpty()) {
            builder.setUri(item.getUri().trim());
        }
        if (item.getMimeType() != null && !item.getMimeType().trim().isEmpty()) {
            builder.setMimeType(item.getMimeType().trim());
        }
        MediaMetadata.Builder metadata = new MediaMetadata.Builder();
        if (item.getTitle() != null) {
            metadata.setTitle(item.getTitle());
        }
        if (item.getFeedTitle() != null) {
            metadata.setArtist(item.getFeedTitle());
        }
        if (item.hasArtwork()) {
            metadata.setArtworkUri(Uri.parse(item.getArtworkUrl().trim()));
        }
        builder.setMediaMetadata(metadata.build());
        return builder.build();
    }
}
