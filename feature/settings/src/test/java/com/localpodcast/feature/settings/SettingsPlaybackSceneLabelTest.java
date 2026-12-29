package com.localpodcast.feature.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.model.PlaybackScene;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 设置页播放场景文案单测。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SettingsPlaybackSceneLabelTest {

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
    }

    @Test
    public void sceneLabelsCoverEveryScene() {
        assertEquals(context.getString(R.string.feature_settings_scene_none),
                SettingsFragment.sceneLabel(context, PlaybackScene.NONE));
        assertEquals(context.getString(R.string.feature_settings_scene_commute),
                SettingsFragment.sceneLabel(context, PlaybackScene.COMMUTE));
        assertEquals(context.getString(R.string.feature_settings_scene_bedside),
                SettingsFragment.sceneLabel(context, PlaybackScene.BEDSIDE));
        assertEquals(context.getString(R.string.feature_settings_scene_workout),
                SettingsFragment.sceneLabel(context, PlaybackScene.WORKOUT));
        assertTrue(SettingsFragment.sceneLabel(context, null)
                .equals(context.getString(R.string.feature_settings_scene_none)));
    }
}
