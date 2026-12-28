package com.localpodcast.feature.discover;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.feature.discover.databinding.FragmentDiscoverBinding;
import com.localpodcast.feature.discover.databinding.ItemDiscoverBinding;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证发现页布局能被 ViewBinding 正确解析。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class DiscoverLayoutTest {

    @Test
    public void discoverFragmentLayoutInflatesWithTabsAndList() {
        FragmentDiscoverBinding binding =
                FragmentDiscoverBinding.inflate(LayoutInflater.from(themedContext()));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.title);
        assertNotNull(binding.categoryTabs);
        assertNotNull(binding.swipeRefresh);
        assertNotNull(binding.discoverList);
        assertNotNull(binding.progress);
        assertNotNull(binding.stateContainer);
        assertNotNull(binding.stateTitle);
        assertNotNull(binding.stateMessage);
        assertNotNull(binding.retryButton);
    }

    @Test
    public void discoverItemLayoutInflatesWithCoverAndSubscribeButton() {
        ItemDiscoverBinding binding = ItemDiscoverBinding.inflate(LayoutInflater.from(themedContext()));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.cover);
        assertNotNull(binding.title);
        assertNotNull(binding.author);
        assertNotNull(binding.meta);
        assertNotNull(binding.description);
        assertNotNull(binding.subscribe);
    }

    private static Context themedContext() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
    }
}
