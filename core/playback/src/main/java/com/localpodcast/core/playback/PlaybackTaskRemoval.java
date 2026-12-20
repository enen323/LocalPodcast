package com.localpodcast.core.playback;

/**
 * 从最近任务划掉 App 时的收尾动作。
 *
 * <p>主人已确认的行为（计划书第 12 节第 10 项）：划掉任务即停止播放。
 * 这里把"保存进度 → 停止播放 → 退出前台 → 移除通知"整理成独立单元，
 * 便于单元测试逐项验证，播放服务只负责调用。
 */
public final class PlaybackTaskRemoval {

    /** 前台状态与通知的清理入口。 */
    public interface Notifier {

        /** 移除常驻媒体通知。 */
        void cancelNotification();

        /** 让服务退出前台。 */
        void stopForeground();
    }

    private final PlaybackController controller;
    private final Notifier notifier;

    /**
     * @param controller 播放核心
     * @param notifier   前台状态与通知的清理入口
     */
    public PlaybackTaskRemoval(PlaybackController controller, Notifier notifier) {
        this.controller = controller;
        this.notifier = notifier;
    }

    /** 执行收尾动作。 */
    public void handle() {
        if (controller != null) {
            // 先保存进度再停止，保证重新打开可以续播。
            controller.flushProgress();
            controller.stopPlayback();
        }
        if (notifier != null) {
            notifier.cancelNotification();
            notifier.stopForeground();
        }
    }
}
