package com.localpodcast.app;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 验证 {@link LocalPodcastApplication} 能在 Robolectric 环境下完成 Hilt 组件图初始化。
 */
@RunWith(AndroidJUnit4.class)
@Config(application = LocalPodcastApplication.class, sdk = 34)
public class LocalPodcastApplicationTest {

    @Test
    public void applicationContextIsLocalPodcastApplication() {
        Application application = ApplicationProvider.getApplicationContext();

        assertNotNull(application);
        assertTrue(application instanceof LocalPodcastApplication);
        assertTrue(application.getPackageName().startsWith("com.localpodcast.app"));
    }

    @Test
    public void workManagerConfigurationIsProvided() {
        LocalPodcastApplication application =
                (LocalPodcastApplication) ApplicationProvider.getApplicationContext();

        assertNotNull(application.getWorkManagerConfiguration());
    }
}
