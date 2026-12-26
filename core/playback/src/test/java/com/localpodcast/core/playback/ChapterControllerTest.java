package com.localpodcast.core.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.Chapter;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/**
 * 章节控制单测：当前章节选择与高亮下标。
 */
public class ChapterControllerTest {

    @Test
    public void chapterIsSelectedByPosition() {
        ChapterController controller = new ChapterController();
        controller.setChapters(Arrays.asList(
                new Chapter("开场", 0L, 60_000L, null, null),
                new Chapter("正题", 60_000L, 120_000L, null, null)));

        assertEquals("正题", controller.chapterAt(90_000L).getTitle());
        assertEquals(1, controller.indexAt(90_000L));
    }

    @Test
    public void positionBeforeFirstChapterHasNoMatch() {
        ChapterController controller = new ChapterController();
        controller.setChapters(Collections.singletonList(
                new Chapter("正题", 10_000L, 60_000L, null, null)));

        assertNull(controller.chapterAt(5_000L));
        assertEquals(-1, controller.indexAt(5_000L));
    }

    @Test
    public void chapterWithoutEndTimeCoversTheRest() {
        ChapterController controller = new ChapterController();
        controller.setChapters(Collections.singletonList(
                new Chapter("正题", 0L, Chapter.UNKNOWN_END, null, null)));

        assertEquals("正题", controller.chapterAt(3_600_000L).getTitle());
    }

    @Test
    public void emptyChapterListIsHandled() {
        ChapterController controller = new ChapterController();

        assertFalse(controller.hasChapters());
        assertNull(controller.chapterAt(1_000L));
        assertEquals(-1, controller.indexAt(1_000L));
    }
}
