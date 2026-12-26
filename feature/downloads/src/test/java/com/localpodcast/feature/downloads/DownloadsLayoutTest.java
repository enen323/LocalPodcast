package com.localpodcast.feature.downloads;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.feature.downloads.databinding.FragmentDownloadsBinding;
import com.localpodcast.feature.downloads.databinding.ItemDownloadBinding;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证下载页布局能被 ViewBinding 正确解析。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class DownloadsLayoutTest {

    @Test
    public void downloadsLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        FragmentDownloadsBinding binding =
                FragmentDownloadsBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.title);
        assertNotNull(binding.usage);
        assertNotNull(binding.quota);
        assertNotNull(binding.filterGroup);
        assertNotNull(binding.filterAll);
        assertNotNull(binding.filterDownloading);
        assertNotNull(binding.filterQueued);
        assertNotNull(binding.filterPaused);
        assertNotNull(binding.filterCompleted);
        assertNotNull(binding.filterFailed);
        assertNotNull(binding.list);
        assertNotNull(binding.empty);
        assertNotNull(binding.progress);
    }

    @Test
    public void downloadItemLayoutInflatesWithViewBinding() {
        Context context = themedContext();

        ItemDownloadBinding binding = ItemDownloadBinding.inflate(LayoutInflater.from(context));

        assertNotNull(binding.getRoot());
        assertNotNull(binding.title);
        assertNotNull(binding.feedTitle);
        assertNotNull(binding.stateText);
        assertNotNull(binding.progress);
        assertNotNull(binding.sizeText);
        assertNotNull(binding.pause);
        assertNotNull(binding.resume);
        assertNotNull(binding.cancel);
        assertNotNull(binding.retry);
        assertNotNull(binding.delete);
    }

    /** Material 组件需要 Material3 主题才能正确解析。 */
    private static Context themedContext() {
        return new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
    }
}
