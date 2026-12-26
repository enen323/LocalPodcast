package com.localpodcast.core.model;

/**
 * 本地媒体可用性校验结果。
 *
 * <p>播放前确认剧集的本地文件是否仍然存在：文件缺失时把下载状态修正为失败并记录原因，
 * 让界面可以给出可读提示而不是静默失败。
 */
public final class LocalMediaCheck {

    /** 本地媒体状态。 */
    public enum State {

        /** 没有下载记录。 */
        NONE,

        /** 下载尚未完成。 */
        PENDING,

        /** 下载记录为已完成，但本地文件已经缺失。 */
        MISSING,

        /** 本地文件可用。 */
        AVAILABLE
    }

    private final State state;
    private final String localPath;
    private final String reason;

    private LocalMediaCheck(State state, String localPath, String reason) {
        this.state = state;
        this.localPath = localPath;
        this.reason = reason;
    }

    /** 没有下载记录。 */
    public static LocalMediaCheck none() {
        return new LocalMediaCheck(State.NONE, null, "尚未下载");
    }

    /** 下载尚未完成。 */
    public static LocalMediaCheck pending() {
        return new LocalMediaCheck(State.PENDING, null, "下载尚未完成");
    }

    /**
     * 本地文件可用。
     *
     * @param localPath 本地文件路径
     */
    public static LocalMediaCheck available(String localPath) {
        return new LocalMediaCheck(State.AVAILABLE, localPath, null);
    }

    /**
     * 下载记录存在但文件缺失。
     *
     * @param reason 可读的失败原因
     */
    public static LocalMediaCheck missing(String reason) {
        return new LocalMediaCheck(State.MISSING, null, reason);
    }

    /** 本地媒体状态。 */
    public State getState() {
        return state;
    }

    /** 本地文件路径；不可用时为 null。 */
    public String getLocalPath() {
        return localPath;
    }

    /** 不可用的原因；可用时为 null。 */
    public String getReason() {
        return reason;
    }

    /** 本地文件是否可用。 */
    public boolean isAvailable() {
        return state == State.AVAILABLE;
    }

    /** 是否是"下载记录存在但文件缺失"。 */
    public boolean isMissing() {
        return state == State.MISSING;
    }
}
