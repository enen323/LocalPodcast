package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.SubtitleCue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/**
 * 字幕轨控制单测：开关与当前字幕选择。
 */
public class SubtitleControllerTest {

    @Test
    public void textIsReturnedForTheCoveringCue() {
        SubtitleController controller = new SubtitleController();
        controller.setCues(Arrays.asList(
                new SubtitleCue(0L, 1_000L, "第一句"),
                new SubtitleCue(1_000L, 2_000L, "第二句")));
        controller.setEnabled(true);

        assertEquals("第一句", controller.textAt(500L));
        assertEquals("第二句", controller.textAt(1_500L));
    }

    @Test
    public void noTextIsReturnedBetweenCues() {
        SubtitleController controller = new SubtitleController();
        controller.setCues(Collections.singletonList(new SubtitleCue(1_000L, 2_000L, "只有一句")));
        controller.setEnabled(true);

        assertNull(controller.textAt(0L));
        assertNull(controller.textAt(5_000L));
    }

    @Test
    public void disabledSubtitlesReturnNoText() {
        SubtitleController controller = new SubtitleController();
        controller.setCues(Collections.singletonList(new SubtitleCue(0L, 5_000L, "文本")));

        assertFalse(controller.isEnabled());
        assertNull(controller.textAt(1_000L));
    }

    @Test
    public void emptyCueListMeansNoSubtitles() {
        SubtitleController controller = new SubtitleController();

        controller.setCues(Collections.emptyList());

        assertFalse(controller.hasCues());
    }

    @Test
    public void cuesAreReportedWhenPresent() {
        SubtitleController controller = new SubtitleController();

        controller.setCues(Collections.singletonList(new SubtitleCue(0L, 1_000L, "文本")));

        assertTrue(controller.hasCues());
        assertEquals(1, controller.getCues().size());
    }
}
