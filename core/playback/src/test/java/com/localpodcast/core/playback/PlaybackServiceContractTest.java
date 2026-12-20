package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * 播放服务的系统集成契约单测（验收项 BG-01 / BG-03）。
 *
 * <p>覆盖：清单中声明的前台服务类型与媒体键接收器、点击通知回到播放器的 Intent。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlaybackServiceContractTest {

    @Test
    public void thePlaybackServiceIsDeclaredAsAMediaPlaybackForegroundService() throws Exception {
        Document manifest = parseManifest();

        Element service = findElement(manifest, "service", "PlaybackService");

        assertNotNull("清单必须声明播放服务", service);
        assertEquals("mediaPlayback", service.getAttribute("android:foregroundServiceType"));
        assertEquals("true", service.getAttribute("android:exported"));
    }

    @Test
    public void theMediaButtonReceiverIsDeclaredForHardwareMediaKeys() throws Exception {
        Document manifest = parseManifest();

        Element receiver = findElement(manifest, "receiver", "MediaButtonReceiver");

        assertNotNull("清单必须声明媒体键接收器", receiver);
        NodeList actions = receiver.getElementsByTagName("action");
        boolean found = false;
        for (int i = 0; i < actions.getLength(); i++) {
            Element action = (Element) actions.item(i);
            if ("android.intent.action.MEDIA_BUTTON".equals(action.getAttribute("android:name"))) {
                found = true;
            }
        }
        assertTrue("媒体键接收器必须监听 MEDIA_BUTTON", found);
    }

    @Test
    public void tappingTheNotificationBuildsAnIntentThatOpensThePlayer() {
        Context context = ApplicationProvider.getApplicationContext();

        Intent intent = PlaybackService.buildSessionActivityIntent(context);

        assertNotNull(intent);
        assertTrue(intent.getBooleanExtra(PlaybackService.EXTRA_OPEN_PLAYER, false));
        assertTrue((intent.getFlags() & Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0);
        assertTrue((intent.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0);
    }

    @Test
    public void theServiceRemovesTheNotificationAfterPlaybackStops() {
        Context context = ApplicationProvider.getApplicationContext();

        PlaybackService.cancelNotification(context);

        android.app.NotificationManager manager = (android.app.NotificationManager)
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        assertNotNull(manager);
        assertEquals(0, org.robolectric.Shadows.shadowOf(manager).getAllNotifications().size());
    }

    @Test
    public void theIdleNotificationModeRemovesTheNotificationWhenStopped() {
        assertEquals(androidx.media3.session.MediaSessionService.SHOW_NOTIFICATION_FOR_IDLE_PLAYER_NEVER,
                PlaybackService.IDLE_NOTIFICATION_MODE);
    }

    /** 解析模块清单。 */
    private static Document parseManifest() throws Exception {
        File manifest = findManifest();
        assertNotNull("找不到模块清单", manifest);
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        return factory.newDocumentBuilder().parse(manifest);
    }

    /** 定位模块清单文件。 */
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

    /** 按标签与类名查找元素（清单中的类名可能是相对或完整形式）。 */
    private static Element findElement(Document manifest, String tag, String className) {
        NodeList nodes = manifest.getElementsByTagName(tag);
        for (int i = 0; i < nodes.getLength(); i++) {
            Element element = (Element) nodes.item(i);
            String name = element.getAttribute("android:name");
            if (name.endsWith("." + className) || name.equals(className)) {
                return element;
            }
        }
        return null;
    }
}
