package com.localpodcast.core.model;

/**
 * 播放列表条目：媒体会话、通知与锁屏使用的媒体描述。
 *
 * <p>把剧集、订阅与播放源打包为一份不可变快照，使播放核心可以在后台线程一次性
 * 组装出完整的播放列表，并交给播放器建立会话时间线。
 */
public final class PlaybackMediaItem {

    private final long episodeId;
    private final String title;
    private final String feedTitle;
    private final String artworkUrl;
    private final String uri;
    private final String mimeType;

    public PlaybackMediaItem(long episodeId, String title, String feedTitle, String artworkUrl,
                             String uri, String mimeType) {
        this.episodeId = episodeId;
        this.title = title;
        this.feedTitle = feedTitle;
        this.artworkUrl = artworkUrl;
        this.uri = uri;
        this.mimeType = mimeType;
    }

    /** 剧集 id。 */
    public long getEpisodeId() {
        return episodeId;
    }

    /** 剧集标题。 */
    public String getTitle() {
        return title;
    }

    /** 所属订阅标题。 */
    public String getFeedTitle() {
        return feedTitle;
    }

    /** 封面地址。 */
    public String getArtworkUrl() {
        return artworkUrl;
    }

    /** 播放地址（网络地址或本地文件路径）。 */
    public String getUri() {
        return uri;
    }

    /** MIME 类型；可能为 null。 */
    public String getMimeType() {
        return mimeType;
    }

    /** 封面地址是否可用。 */
    public boolean hasArtwork() {
        return artworkUrl != null && !artworkUrl.trim().isEmpty();
    }
}
