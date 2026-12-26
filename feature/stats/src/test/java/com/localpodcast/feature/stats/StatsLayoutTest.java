package com.localpodcast.feature.stats;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.feature.stats.databinding.FragmentStatsBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsEmptyBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsFeedBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsHistoryBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsSectionBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsSummaryBinding;
import com.localpodcast.feature.stats.databinding.ItemStatsUnplayedBinding;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证统计页布局能被 ViewBinding 正确解析。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class StatsLayoutTest {

    @Test
    public void statsLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        FragmentStatsBinding binding =
                FragmentStatsBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.statsTabs);
        assertNotNull(binding.statsList);
        assertNotNull(binding.statsProgress);
    }

    @Test
    public void summaryLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemStatsSummaryBinding binding =
                ItemStatsSummaryBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.todayValue);
        assertNotNull(binding.last7DaysValue);
        assertNotNull(binding.totalValue);
        assertNotNull(binding.listenedCount);
    }

    @Test
    public void sectionLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemStatsSectionBinding binding =
                ItemStatsSectionBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.sectionTitle);
        assertNotNull(binding.sectionAction);
    }

    @Test
    public void feedItemLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemStatsFeedBinding binding =
                ItemStatsFeedBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.feedTitle);
        assertNotNull(binding.feedDuration);
    }

    @Test
    public void unplayedItemLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemStatsUnplayedBinding binding =
                ItemStatsUnplayedBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.unplayedTitle);
        assertNotNull(binding.unplayedMeta);
        assertNotNull(binding.unplayedContent);
        assertNotNull(binding.unplayedReset);
    }

    @Test
    public void historyItemLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemStatsHistoryBinding binding =
                ItemStatsHistoryBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.historyTitle);
        assertNotNull(binding.historyMeta);
        assertNotNull(binding.historyContent);
        assertNotNull(binding.historyPlay);
    }

    @Test
    public void emptyLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemStatsEmptyBinding binding =
                ItemStatsEmptyBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.emptyText);
    }

    /** Material 组件需要 Material3 主题才能正确解析。 */
    private static Context themedContext() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
    }
}
