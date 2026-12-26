package com.localpodcast.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.os.Bundle;

import androidx.hilt.work.HiltWorkerFactory;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.Configuration;
import androidx.work.WorkManager;
import androidx.work.impl.WorkManagerImpl;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 后台任务框架装配单测。
 *
 * <p>框架自带的默认初始化器会在 ContentProvider 阶段用默认配置初始化，
 * 应用提供的 {@link Configuration.Provider} 不会被读取，
 * {@code @HiltWorker} 无法被创建，入队的下载任务会一直停在"等待下载"。
 * 因此清单中必须移除默认初始化器，并由应用用 Hilt 的 WorkerFactory 初始化。
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = LocalPodcastApplication.class, sdk = 34)
public class WorkManagerSetupTest {

    /** 框架默认初始化器的元数据名称。 */
    private static final String DEFAULT_INITIALIZER = "androidx.work.WorkManagerInitializer";

    @Test
    public void defaultWorkManagerInitializerIsRemovedFromTheManifest() {
        Context context = ApplicationProvider.getApplicationContext();
        Bundle metaData = providerMetaData(context);
        if (metaData == null) {
            // 初始化器整体被移除时同样满足要求。
            return;
        }
        assertFalse("清单中必须移除后台任务框架的默认初始化器，否则应用的 Hilt WorkerFactory 不会生效",
                metaData.containsKey(DEFAULT_INITIALIZER));
    }

    @Test
    public void workManagerIsConfiguredWithTheHiltWorkerFactory() {
        Context context = ApplicationProvider.getApplicationContext();
        WorkManager workManager = WorkManager.getInstance(context);
        Configuration configuration = ((WorkManagerImpl) workManager).getConfiguration();
        assertNotNull("WorkManager 配置不应为空", configuration);
        assertTrue("WorkManager 必须使用 Hilt 的 WorkerFactory，实际为 "
                        + configuration.getWorkerFactory(),
                configuration.getWorkerFactory() instanceof HiltWorkerFactory);
    }

    /** 读取初始化器提供者的元数据；提供者不存在时返回 null。 */
    private static Bundle providerMetaData(Context context) {
        PackageManager packageManager = context.getPackageManager();
        try {
            ProviderInfo info = packageManager.getProviderInfo(
                    new ComponentName(context, "androidx.startup.InitializationProvider"),
                    PackageManager.GET_META_DATA);
            return info == null ? null : info.metaData;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }
}
