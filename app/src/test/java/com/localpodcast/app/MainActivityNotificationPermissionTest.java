package com.localpodcast.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Looper;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.localpodcast.core.database.AppDatabase;
import com.localpodcast.core.database.entity.EpisodeEntity;
import com.localpodcast.core.database.entity.FeedEntity;
import com.localpodcast.core.model.QueueEntry;
import com.localpodcast.core.model.repository.PlaybackQueueRepository;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowToast;

import java.io.File;
import java.util.List;

import javax.inject.Inject;
import javax.xml.parsers.DocumentBuilderFactory;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * 通知权限适配的界面级单测（验收项 BG-04）。
 *
 * <p>覆盖：用户拒绝通知权限后仍然可以播放，并提示通知不可用；
 * 清单中声明了播放所需的通知与前台服务权限。
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4.class)
@Config(application = HiltTestApplication.class, sdk = 34)
public class MainActivityNotificationPermissionTest {

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    AppDatabase database;

    @Inject
    PlaybackQueueRepository queueRepository;

    @Test
    public void denyingTheNotificationPermissionStillPlaysAndShowsTheHint() throws Exception {
        hiltRule.inject();
        long episodeId = seedEpisode();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                ShadowActivity shadow = shadowOf(activity);
                shadow.denyPermissions(Manifest.permission.POST_NOTIFICATIONS);

                activity.playEpisode(episodeId);

                // Robolectric 不会弹出系统权限对话框，这里手动回放“用户拒绝”的结果。
                ShadowActivity.PermissionsRequest request = shadow.getLastRequestedPermission();
                assertNotNull("应当发起过通知权限申请", request);
                activity.onRequestPermissionsResult(request.requestCode,
                        request.requestedPermissions,
                        new int[]{PackageManager.PERMISSION_DENIED});
                shadowOf(Looper.getMainLooper()).idle();

                assertEquals("通知不可用，后台播放仍可继续",
                        ShadowToast.getTextOfLatestToast());
            });
        }

        // 权限被拒绝并不会拦下播放：队列里已经放入该剧集。
        List<QueueEntry> queue = queueRepository.getCommittedQueue();
        assertEquals("拒绝权限后仍然应当继续播放", 1, queue.size());
        assertEquals(episodeId, queue.get(0).getEpisodeId());
    }

    @Test
    public void theNotificationPermissionIsRequestedOnlyOnce() throws Exception {
        hiltRule.inject();
        long episodeId = seedEpisode();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                ShadowActivity shadow = shadowOf(activity);
                shadow.denyPermissions(Manifest.permission.POST_NOTIFICATIONS);

                activity.playEpisode(episodeId);
                ShadowActivity.PermissionsRequest first = shadow.getLastRequestedPermission();
                assertNotNull("首次播放应当申请通知权限", first);

                activity.playEpisode(episodeId);
                ShadowActivity.PermissionsRequest second = shadow.getLastRequestedPermission();
                assertEquals("同一进程内只申请一次通知权限",
                        first.requestCode, second.requestCode);
            });
        }
    }

    /**
     * 写入一条订阅与一条剧集，供播放流程使用。
     *
     * <p>数据库不允许主线程访问，因此写入放在独立线程上完成。
     *
     * @return 写入的剧集 id
     * @throws InterruptedException 等待写入线程被打断
     */
    private long seedEpisode() throws InterruptedException {
        final long[] episodeId = new long[1];
        Thread worker = new Thread(() -> {
            FeedEntity feed = new FeedEntity();
            feed.url = "https://example.com/feed.xml";
            feed.title = "示例订阅";
            long feedId = database.feedDao().insert(feed);

            EpisodeEntity episode = new EpisodeEntity();
            episode.feedId = feedId;
            episode.guid = "episode-" + feedId;
            episode.title = "第一期";
            episode.mimeType = "audio/mpeg";
            episode.publishedAt = 1_700_000_000_000L;
            episodeId[0] = database.episodeDao().insert(episode);
        }, "seed-episode");
        worker.start();
        worker.join(10_000L);
        assertTrue("剧集写入超时", episodeId[0] > 0L);
        return episodeId[0];
    }

    @Test
    public void theManifestDeclaresTheNotificationAndForegroundPermissions() throws Exception {
        Document manifest = parseManifest();

        assertNotNull(manifest);
        assertTrue(hasPermission(manifest, "android.permission.POST_NOTIFICATIONS"));
        assertTrue(hasPermission(manifest, "android.permission.FOREGROUND_SERVICE"));
        assertTrue(hasPermission(manifest,
                "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"));
    }

    @Test
    public void theManifestDoesNotRequestStoragePermissions() throws Exception {
        Document manifest = parseManifest();

        assertTrue(!hasPermission(manifest, "android.permission.READ_EXTERNAL_STORAGE"));
        assertTrue(!hasPermission(manifest, "android.permission.WRITE_EXTERNAL_STORAGE"));
        assertTrue(!hasPermission(manifest, "android.permission.MANAGE_EXTERNAL_STORAGE"));
    }

    private static boolean hasPermission(Document manifest, String name) {
        NodeList nodes = manifest.getElementsByTagName("uses-permission");
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            if (name.equals(element.getAttribute("android:name"))) {
                return true;
            }
        }
        return false;
    }

    private static Document parseManifest() throws Exception {
        File manifest = findManifest();
        assertNotNull("找不到应用清单", manifest);
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        return factory.newDocumentBuilder().parse(manifest);
    }

    private static File findManifest() {
        File dir = new File("").getAbsoluteFile();
        while (dir != null) {
            File candidate = new File(dir, "src/main/AndroidManifest.xml");
            if (candidate.isFile()) {
                return candidate;
            }
            dir = dir.getParentFile();
        }
        return null;
    }
}
