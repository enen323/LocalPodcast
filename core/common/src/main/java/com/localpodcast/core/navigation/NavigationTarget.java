package com.localpodcast.core.navigation;

import android.app.Activity;

import com.localpodcast.core.common.navigation.AppNavigator;

/**
 * 导航契约的获取入口：界面层通过它跳转，避免直接依赖具体宿主实现。
 */
public final class NavigationTarget {

    private NavigationTarget() {
    }

    /**
     * 从宿主 Activity 取得导航契约；宿主未实现时返回 null。
     */
    public static AppNavigator from(Activity activity) {
        if (activity instanceof AppNavigator) {
            return (AppNavigator) activity;
        }
        return null;
    }
}
