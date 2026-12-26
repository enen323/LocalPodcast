package com.localpodcast.app;

/**
 * 通知权限协调器。
 *
 * <p>Android 13（API 33）起，媒体播放通知需要 {@code POST_NOTIFICATIONS} 运行时权限。
 * 本类只封装“是否需要申请 / 申请之后如何继续”的判定逻辑，不依赖 Activity，
 * 便于单元测试（验收项 BG-04）。
 *
 * <p>约定：用户拒绝后不重复弹窗，播放照常进行，只提示通知不可用。
 */
public final class NotificationPermissionController {

    /** 需要运行时通知权限的最低系统版本。 */
    public static final int MIN_SDK = 33;

    private final int sdkInt;
    private boolean granted;
    private boolean requested;
    private boolean denied;

    /**
     * @param sdkInt  系统版本号
     * @param granted 当前是否已获得通知权限
     */
    public NotificationPermissionController(int sdkInt, boolean granted) {
        this.sdkInt = sdkInt;
        this.granted = granted;
    }

    /** 是否需要申请通知权限。 */
    public boolean needsPermission() {
        return sdkInt >= MIN_SDK && !granted && !requested;
    }

    /** 是否已经获得通知权限（系统版本低于 13 时视为始终可用）。 */
    public boolean isGranted() {
        return sdkInt < MIN_SDK || granted;
    }

    /** 用户是否拒绝过通知权限。 */
    public boolean isDenied() {
        return denied;
    }

    /** 标记已发起申请：同一进程内只申请一次。 */
    public void markRequested() {
        requested = true;
    }

    /**
     * 记录用户的授权结果。
     *
     * @param result 是否授权
     */
    public void onResult(boolean result) {
        this.granted = result;
        this.denied = !result;
    }
}
