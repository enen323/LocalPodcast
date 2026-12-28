package com.localpodcast.feature.subscriptions;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.feature.subscriptions.databinding.FragmentInboxBinding;
import com.localpodcast.feature.subscriptions.databinding.ItemInboxBinding;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证收件箱布局能被 ViewBinding 正确解析。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class InboxLayoutTest {

    @Test
    public void inboxLayoutInflatesWithViewBinding() {
        FragmentInboxBinding binding =
                FragmentInboxBinding.inflate(LayoutInflater.from(themedContext()));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.unreadCount);
        assertNotNull(binding.markAllRead);
        assertNotNull(binding.categoryChips);
        assertNotNull(binding.swipeRefresh);
        assertNotNull(binding.inboxList);
        assertNotNull(binding.emptyState);
        assertNotNull(binding.emptyTitle);
        assertNotNull(binding.emptyMessage);
    }

    @Test
    public void inboxItemLayoutInflatesWithViewBinding() {
        ItemInboxBinding binding = ItemInboxBinding.inflate(LayoutInflater.from(themedContext()));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.cover);
        assertNotNull(binding.feedTitle);
        assertNotNull(binding.title);
        assertNotNull(binding.archive);
        assertNotNull(binding.date);
        assertNotNull(binding.duration);
        assertNotNull(binding.status);
        assertNotNull(binding.play);
    }

    private static Context themedContext() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
    }
}
