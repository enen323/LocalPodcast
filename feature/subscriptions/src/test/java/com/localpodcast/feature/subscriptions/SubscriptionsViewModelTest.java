package com.localpodcast.feature.subscriptions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;

import com.localpodcast.core.common.time.Clock;

import org.junit.Rule;
import org.junit.Test;

/**
 * 订阅页 ViewModel 占位实现的单元测试。
 *
 * <p>验证 ViewModel 可以在不启动 Activity 的情况下被直接构造与断言，
 * 且依赖的 {@link Clock} 可被替换为固定时钟。
 */
public class SubscriptionsViewModelTest {

    private static final long FIXED_NOW = 42L;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Test
    public void loadingStartsDisabled() {
        SubscriptionsViewModel viewModel = new SubscriptionsViewModel(fixedClock());

        LiveData<Boolean> loading = viewModel.getLoading();

        assertFalse(Boolean.TRUE.equals(loading.getValue()));
    }

    @Test
    public void refreshedAtComesFromInjectedClock() {
        SubscriptionsViewModel viewModel = new SubscriptionsViewModel(fixedClock());

        assertEquals(Long.valueOf(FIXED_NOW), viewModel.getRefreshedAt().getValue());
    }

    private static Clock fixedClock() {
        return () -> FIXED_NOW;
    }
}
