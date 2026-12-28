package com.localpodcast.core.model;

/**
 * 订阅刷新结果。
 *
 * <p>{@link Status#UPDATED} 表示拿到新内容并已写入本地；{@link Status#NOT_MODIFIED} 表示服务端返回 304，
 * 仅更新成功时间；{@link Status#FAILED} 表示刷新失败，本地旧数据保持不变并记录错误。
 */
public final class RefreshResult {

    /** 刷新状态。 */
    public enum Status {
        /** 已更新。 */
        UPDATED,
        /** 内容未变化（304）。 */
        NOT_MODIFIED,
        /** 刷新失败。 */
        FAILED
    }

    private final Status status;
    private final int httpCode;
    private final int newEpisodeCount;
    private final int updatedEpisodeCount;
    private final int missingEpisodeCount;
    private final int skippedItemCount;
    private final String message;
    private final String switchedSourceUrl;

    private RefreshResult(Status status, int httpCode, int newEpisodeCount, int updatedEpisodeCount,
                          int missingEpisodeCount, int skippedItemCount, String message,
                          String switchedSourceUrl) {
        this.status = status;
        this.httpCode = httpCode;
        this.newEpisodeCount = newEpisodeCount;
        this.updatedEpisodeCount = updatedEpisodeCount;
        this.missingEpisodeCount = missingEpisodeCount;
        this.skippedItemCount = skippedItemCount;
        this.message = message;
        this.switchedSourceUrl = switchedSourceUrl;
    }

    /** 已更新。 */
    public static RefreshResult updated(int httpCode, int newEpisodes, int updatedEpisodes,
                                        int missingEpisodes, int skippedItems) {
        return updated(httpCode, newEpisodes, updatedEpisodes, missingEpisodes, skippedItems, null);
    }

    /** 已更新，并记录故障转移切换到的备用源地址。 */
    public static RefreshResult updated(int httpCode, int newEpisodes, int updatedEpisodes,
                                        int missingEpisodes, int skippedItems,
                                        String switchedSourceUrl) {
        return new RefreshResult(Status.UPDATED, httpCode, newEpisodes, updatedEpisodes,
                missingEpisodes, skippedItems, null, switchedSourceUrl);
    }

    /** 内容未变化。 */
    public static RefreshResult notModified(int httpCode) {
        return new RefreshResult(Status.NOT_MODIFIED, httpCode, 0, 0, 0, 0, null, null);
    }

    /** 刷新失败。 */
    public static RefreshResult failed(String message, int httpCode) {
        return new RefreshResult(Status.FAILED, httpCode, 0, 0, 0, 0, message, null);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isUpdated() {
        return status == Status.UPDATED;
    }

    public boolean isNotModified() {
        return status == Status.NOT_MODIFIED;
    }

    public boolean isFailed() {
        return status == Status.FAILED;
    }

    /** HTTP 状态码。 */
    public int getHttpCode() {
        return httpCode;
    }

    /** 新增剧集数。 */
    public int getNewEpisodeCount() {
        return newEpisodeCount;
    }

    /** 更新剧集数。 */
    public int getUpdatedEpisodeCount() {
        return updatedEpisodeCount;
    }

    /** 本次响应中消失的剧集数（已标记 inFeed=false）。 */
    public int getMissingEpisodeCount() {
        return missingEpisodeCount;
    }

    /** 解析时被跳过的条目数。 */
    public int getSkippedItemCount() {
        return skippedItemCount;
    }

    /** 可直接展示给用户的错误信息。 */
    public String getMessage() {
        return message;
    }

    /** 本次刷新是否切换到了备用源（返回新生效的源地址）。 */
    public String getSwitchedSourceUrl() {
        return switchedSourceUrl;
    }
}
