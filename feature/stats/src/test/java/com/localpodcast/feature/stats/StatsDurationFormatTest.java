package com.localpodcast.feature.stats;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/**
 * 收听时长格式化单测：分钟与小时的边界。
 */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 34)
public class StatsDurationFormatTest {

    @Test
    public void zeroDurationIsShownAsZeroMinutes() {
        assertEquals("0 分钟", format(0L));
    }

    @Test
    public void negativeDurationIsShownAsZeroMinutes() {
        assertEquals("0 分钟", format(-5_000L));
    }

    @Test
    public void lessThanOneMinuteIsShownAsZeroMinutes() {
        assertEquals("0 分钟", format(45_000L));
    }

    @Test
    public void minutesAreShownWithoutPadding() {
        assertEquals("1 分钟", format(60_000L));
        assertEquals("45 分钟", format(45L * 60_000L));
    }

    @Test
    public void hoursAndMinutesAreShownWithPaddedMinutes() {
        assertEquals("1 小时 00 分", format(60L * 60_000L));
        assertEquals("1 小时 05 分", format(65L * 60_000L));
        assertEquals("2 小时 30 分", format(150L * 60_000L));
    }

    private static String format(long durationMs) {
        Context context = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_Material3_DayNight);
        return StatsDurationFormat.format(context, durationMs);
    }
}
