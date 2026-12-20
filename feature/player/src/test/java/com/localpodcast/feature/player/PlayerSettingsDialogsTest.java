package com.localpodcast.feature.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.localpodcast.core.model.SleepTimerOption;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 播放器设置对话框的文案与选项单测。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerSettingsDialogsTest {

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
    }

    @Test
    public void sleepTimerLabelsCoverEveryOption() {
        assertEquals(context.getString(R.string.feature_player_option_off),
                PlayerSettingsDialogs.sleepTimerLabel(context, SleepTimerOption.OFF));
        assertEquals(context.getString(R.string.feature_player_sleep_timer_end_of_episode),
                PlayerSettingsDialogs.sleepTimerLabel(context, SleepTimerOption.END_OF_EPISODE));
        assertTrue(PlayerSettingsDialogs.sleepTimerLabel(context, SleepTimerOption.MINUTES_15)
                .contains("15"));
        assertTrue(PlayerSettingsDialogs.sleepTimerLabel(context, SleepTimerOption.MINUTES_60)
                .contains("60"));
    }

    @Test
    public void nullSleepTimerIsTreatedAsOff() {
        assertEquals(context.getString(R.string.feature_player_option_off),
                PlayerSettingsDialogs.sleepTimerLabel(context, null));
    }
}
