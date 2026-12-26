package com.localpodcast.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 通知权限协调器单测（验收项 BG-04）。
 *
 * <p>覆盖：Android 13 以下无需申请、13 及以上首次播放前申请一次、
 * 授权后不再申请、拒绝后仍然可以播放但会被记录。
 */
public class NotificationPermissionControllerTest {

    @Test
    public void systemsBelowAndroid13DoNotNeedRuntimePermission() {
        NotificationPermissionController controller =
                new NotificationPermissionController(30, false);

        assertFalse(controller.needsPermission());
        assertTrue(controller.isGranted());
    }

    @Test
    public void android13NeedsPermissionBeforeTheFirstPlayback() {
        NotificationPermissionController controller =
                new NotificationPermissionController(33, false);

        assertTrue(controller.needsPermission());

        controller.markRequested();

        assertFalse(controller.needsPermission());
    }

    @Test
    public void grantedPermissionIsNeverRequestedAgain() {
        NotificationPermissionController controller =
                new NotificationPermissionController(33, true);

        assertFalse(controller.needsPermission());
        assertTrue(controller.isGranted());
        assertFalse(controller.isDenied());
    }

    @Test
    public void denialStillAllowsPlaybackAndIsRemembered() {
        NotificationPermissionController controller =
                new NotificationPermissionController(33, false);
        controller.markRequested();

        controller.onResult(false);

        assertFalse(controller.needsPermission());
        assertFalse(controller.isGranted());
        assertTrue(controller.isDenied());
    }

    @Test
    public void approvalClearsTheDeniedFlag() {
        NotificationPermissionController controller =
                new NotificationPermissionController(33, false);
        controller.onResult(false);
        assertTrue(controller.isDenied());

        controller.onResult(true);

        assertFalse(controller.isDenied());
        assertTrue(controller.isGranted());
    }
}
