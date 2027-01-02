package com.localpodcast.core.model;

/**
 * 笔记图片附件：文件保存在应用专属外部目录，表内记录路径与元数据。
 */
public final class NoteImage {

    private final long id;
    private final long episodeId;
    private final String localPath;
    private final String mimeType;
    private final long sizeBytes;
    private final long createdAt;

    public NoteImage(long id, long episodeId, String localPath, String mimeType,
                     long sizeBytes, long createdAt) {
        this.id = id;
        this.episodeId = episodeId;
        this.localPath = localPath == null ? "" : localPath;
        this.mimeType = mimeType == null ? "" : mimeType;
        this.sizeBytes = sizeBytes;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public String getLocalPath() {
        return localPath;
    }

    public String getMimeType() {
        return mimeType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}
