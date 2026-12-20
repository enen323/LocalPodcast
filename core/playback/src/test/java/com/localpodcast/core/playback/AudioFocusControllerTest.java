package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.media.AudioManager;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 音频焦点状态机单测（验收项 BG-05）。
 *
 * <p>覆盖：申请与释放焦点、永久丢失立即暂停、短暂丢失恢复后继续、
 * duck 场景压低音量并恢复。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AudioFocusControllerTest {

    private FakeAudioFocusRequester requester;
    private AudioFocusController controller;

    @Before
    public void setUp() {
        requester = new FakeAudioFocusRequester();
        controller = new AudioFocusController(requester);
    }

    @Test
    public void focusIsRequestedWhenPlaybackStarts() {
        assertFalse(controller.isFocusHeld());
        assertTrue(controller.requestFocus());
        assertTrue(controller.isFocusHeld());
        assertEquals(1, requester.requestCount);
    }

    @Test
    public void abandoningFocusReleasesTheRequest() {
        controller.requestFocus();
        controller.abandonFocus();
        assertFalse(controller.isFocusHeld());
        assertEquals(1, requester.abandonCount);
    }

    @Test
    public void permanentFocusLossPausesAndNeverResumes() {
        controller.requestFocus();

        AudioFocusController.FocusAction action =
                controller.onFocusChange(AudioManager.AUDIOFOCUS_LOSS, true);

        assertTrue(action.isPause());
        assertTrue(action.shouldReleaseFocus());
        assertFalse(action.isResume());
        assertFalse(controller.isFocusHeld());
    }

    @Test
    public void transientFocusLossPausesAndResumesWhenFocusReturns() {
        controller.requestFocus();

        AudioFocusController.FocusAction loss =
                controller.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, true);
        assertTrue(loss.isPause());
        assertFalse(loss.shouldReleaseFocus());

        AudioFocusController.FocusAction gain =
                controller.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, false);
        assertTrue(gain.isResume());
        assertEquals(Float.valueOf(1.0f), gain.getVolume());
    }

    @Test
    public void transientFocusLossWhilePausedDoesNotResume() {
        controller.requestFocus();
        controller.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, false);

        AudioFocusController.FocusAction gain =
                controller.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, false);

        assertFalse(gain.isResume());
        assertEquals(Float.valueOf(1.0f), gain.getVolume());
    }

    @Test
    public void duckLowersVolumeToAtMostTwentyPercent() {
        controller.requestFocus();

        AudioFocusController.FocusAction action =
                controller.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, true);

        assertFalse(action.isPause());
        assertFalse(action.isResume());
        assertEquals(Float.valueOf(0.2f), action.getVolume());
        assertTrue(AudioFocusController.DUCK_VOLUME <= 0.2f);
    }

    @Test
    public void gainRestoresVolumeAfterDuck() {
        controller.requestFocus();
        controller.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, true);

        AudioFocusController.FocusAction gain =
                controller.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, true);

        assertEquals(Float.valueOf(1.0f), gain.getVolume());
    }

    /** 测试替身：记录焦点申请与释放次数。 */
    private static final class FakeAudioFocusRequester implements AudioFocusRequester {

        int requestCount;
        int abandonCount;
        boolean granted = true;
        OnFocusChangeListener listener;

        @Override
        public boolean requestFocus() {
            requestCount++;
            return granted;
        }

        @Override
        public void abandonFocus() {
            abandonCount++;
        }

        @Override
        public void setOnFocusChangeListener(OnFocusChangeListener newListener) {
            this.listener = newListener;
        }
    }
}
