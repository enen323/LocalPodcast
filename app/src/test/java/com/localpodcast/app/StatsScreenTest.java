package com.localpodcast.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.tabs.TabLayout;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

/**
 * 统计页界面测试：页面可达、空态展示与清空历史的确认提示。
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
@Config(application = HiltTestApplication.class, sdk = 34)
public class StatsScreenTest {

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Test
    public void statsScreenShowsTheSummaryWithZeroValues() {
        hiltRule.inject();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View root = navigateToStats(activity);
                TextView today = root.findViewById(com.localpodcast.feature.stats.R.id.todayValue);
                assertNotNull(today);
                assertEquals("0 分钟", today.getText().toString());
            });
        }
    }

    @Test
    public void clearingTheHistoryAsksForConfirmation() {
        hiltRule.inject();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View root = navigateToStats(activity);
                TabLayout tabs = root.findViewById(com.localpodcast.feature.stats.R.id.statsTabs);
                assertNotNull(tabs);
                tabs.getTabAt(2).select();
                Robolectric.flushForegroundThreadScheduler();

                RecyclerView list = root.findViewById(com.localpodcast.feature.stats.R.id.statsList);
                layout(list);

                View clear = findActionButton(list);
                assertNotNull("历史标签页应提供清空入口", clear);
                clear.performClick();

                Dialog dialog = ShadowDialog.getLatestDialog();
                assertNotNull("清空播放历史需要确认提示", dialog);
                assertTrue(dialog.isShowing());
            });
        }
    }

    /** 跳转到统计页并返回其根视图。 */
    private View navigateToStats(MainActivity activity) {
        NavHostFragment host = (NavHostFragment) activity.getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        assertNotNull(host);
        NavController navController = host.getNavController();
        navController.navigate(R.id.statsFragment);
        Robolectric.flushForegroundThreadScheduler();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        Fragment fragment = host.getChildFragmentManager().getPrimaryNavigationFragment();
        assertNotNull(fragment);
        View view = fragment.getView();
        assertNotNull(view);
        return view;
    }

    /** 让列表完成一次布局，生成条目视图。 */
    private void layout(RecyclerView list) {
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1080, 1920);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    /** 在列表条目中查找"清空"按钮。 */
    private View findActionButton(RecyclerView list) {
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            View action = child.findViewById(com.localpodcast.feature.stats.R.id.sectionAction);
            if (action != null && action.getVisibility() == View.VISIBLE) {
                return action;
            }
        }
        return null;
    }
}
