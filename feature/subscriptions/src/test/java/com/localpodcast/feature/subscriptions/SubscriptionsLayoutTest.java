package com.localpodcast.feature.subscriptions;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.LayoutInflater;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.feature.subscriptions.databinding.FragmentSubscriptionsBinding;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证占位布局能被 ViewBinding 正确解析并生成绑定类。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class SubscriptionsLayoutTest {

    @Test
    public void placeholderLayoutInflatesWithViewBinding() {
        Context context = ApplicationProvider.getApplicationContext();

        FragmentSubscriptionsBinding binding =
                FragmentSubscriptionsBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.placeholderTitle);
        assertNotNull(binding.placeholderMessage);
        assertNotNull(binding.placeholderProgress);
        assertNotNull(context.getString(R.string.feature_subscriptions_title));
        assertNotNull(context.getString(R.string.feature_subscriptions_message));
    }
}
