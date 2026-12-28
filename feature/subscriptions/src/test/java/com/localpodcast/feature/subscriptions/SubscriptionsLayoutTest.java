package com.localpodcast.feature.subscriptions;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.feature.subscriptions.databinding.DialogAddSubscriptionBinding;
import com.localpodcast.feature.subscriptions.databinding.FragmentSubscriptionsBinding;
import com.localpodcast.feature.subscriptions.databinding.ItemSubscriptionBinding;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证订阅页相关布局能被 ViewBinding 正确解析。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class SubscriptionsLayoutTest {

    @Test
    public void subscriptionsLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        FragmentSubscriptionsBinding binding =
                FragmentSubscriptionsBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.categoryChips);
        assertNotNull(binding.errorContainer);
        assertNotNull(binding.errorMessage);
        assertNotNull(binding.errorRetry);
        assertNotNull(binding.swipeRefresh);
        assertNotNull(binding.feedList);
        assertNotNull(binding.emptyState);
        assertNotNull(binding.emptyTitle);
        assertNotNull(binding.emptyMessage);
        assertNotNull(binding.emptyAdd);
        assertNotNull(binding.emptyImport);
        assertNotNull(binding.addFab);
    }

    @Test
    public void subscriptionItemLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemSubscriptionBinding binding =
                ItemSubscriptionBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.cover);
        assertNotNull(binding.title);
        assertNotNull(binding.unread);
        assertNotNull(binding.updated);
        assertNotNull(binding.errorText);
        assertNotNull(binding.refreshButton);
        assertNotNull(binding.sourcesButton);
        assertNotNull(binding.healthText);
        assertNotNull(binding.removeButton);
    }

    @Test
    public void addSubscriptionDialogLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        DialogAddSubscriptionBinding binding =
                DialogAddSubscriptionBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.urlInput);
        assertNotNull(binding.urlLayout);
    }

    /** Material 组件需要 Material3 主题才能正确解析。 */
    private static Context themedContext() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
    }
}
