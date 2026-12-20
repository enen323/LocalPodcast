package com.localpodcast.core.playback;

import androidx.media3.common.MediaItem;

/**
 * MediaItem 构建工厂。
 *
 * <p>媒体 id 使用剧集 id，便于会话与队列按剧集对齐；HLS 源固定使用
 * {@code application/x-mpegURL} 的 MIME 类型。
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
}
