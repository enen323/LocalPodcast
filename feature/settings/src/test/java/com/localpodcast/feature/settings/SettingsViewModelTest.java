package com.localpodcast.feature.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;

import com.localpodcast.core.common.time.Clock;

import org.junit.Rule;
import org.junit.Test;

/**
 * 设置页 ViewModel 占位实现的单元测试。
 *
 * <p>验证 ViewModel 可以在不启动 Activity 的情况下被直接构造与断言，
 * 且依赖的 {@link Clock} 可被替换为固定时钟。
 */
public class SettingsViewModelTest {

    private static final long FIXED_NOW = 42L;

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Test
    public void loadingStartsDisabled() {
        SettingsViewModel viewModel = new SettingsViewModel(fixedClock());

        LiveData<Boolean> loading = viewModel.getLoading();

        assertFalse(Boolean.TRUE.equals(loading.getValue()));
    }

    @Test
    public void refreshedAtComesFromInjectedClock() {
        SettingsViewModel viewModel = new SettingsViewModel(fixedClock());

        assertEquals(Long.valueOf(FIXED_NOW), viewModel.getRefreshedAt().getValue());
    }

    private static Clock fixedClock() {
        return () -> FIXED_NOW;
    }
}
