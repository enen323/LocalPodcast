package com.localpodcast.core.parser.subtitle;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.localpodcast.core.model.SubtitleCue;

import org.junit.Test;

import java.util.List;

/**
 * 侧车字幕解析单测：SRT / VTT、时间轴换算与畸形条目跳过。
 */
public class SubtitleParserTest {

    @Test
    public void srtIsParsedIntoCues() {
        String content = "1\n00:00:01,000 --> 00:00:03,500\n第一句\n\n"
                + "2\n00:00:04,000 --> 00:00:06,000\n第二句\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.SRT);

        assertEquals(2, cues.size());
        assertEquals(1_000L, cues.get(0).getStartMs());
        assertEquals(3_500L, cues.get(0).getEndMs());
        assertEquals("第一句", cues.get(0).getText());
        assertEquals(4_000L, cues.get(1).getStartMs());
    }

    @Test
    public void vttIsParsedIntoCues() {
        String content = "WEBVTT\n\n00:00:01.000 --> 00:00:03.500\n第一句\n\n"
                + "00:00:04.000 --> 00:00:06.000\n第二句\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.VTT);

        assertEquals(2, cues.size());
        assertEquals(1_000L, cues.get(0).getStartMs());
        assertEquals(3_500L, cues.get(0).getEndMs());
    }

    @Test
    public void formatIsDetectedFromTheContent() {
        assertEquals(SubtitleFormat.VTT,
                SubtitleParser.detect("WEBVTT\n\n00:00:01.000 --> 00:00:02.000\n文本\n"));
        assertEquals(SubtitleFormat.SRT,
                SubtitleParser.detect("1\n00:00:01,000 --> 00:00:02,000\n文本\n"));
    }

    @Test
    public void malformedCueIsSkippedWithoutBreakingTheRest() {
        String content = "1\nnot-a-timestamp --> ???\n坏条目\n\n"
                + "2\n00:00:04,000 --> 00:00:06,000\n好条目\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.SRT);

        assertEquals(1, cues.size());
        assertEquals("好条目", cues.get(0).getText());
    }

    @Test
    public void cueWithEndBeforeStartIsSkipped() {
        String content = "1\n00:00:05,000 --> 00:00:02,000\n坏条目\n\n"
                + "2\n00:00:04,000 --> 00:00:06,000\n好条目\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.SRT);

        assertEquals(1, cues.size());
        assertEquals("好条目", cues.get(0).getText());
    }

    @Test
    public void cueWithoutTextIsSkipped() {
        String content = "1\n00:00:01,000 --> 00:00:03,000\n\n"
                + "2\n00:00:04,000 --> 00:00:06,000\n好条目\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.SRT);

        assertEquals(1, cues.size());
    }

    @Test
    public void invalidContentProducesNoCues() {
        assertTrue(SubtitleParser.parse("", SubtitleFormat.SRT).isEmpty());
        assertTrue(SubtitleParser.parse(null, SubtitleFormat.SRT).isEmpty());
        assertTrue(SubtitleParser.parse("随便一段文字", SubtitleFormat.SRT).isEmpty());
    }

    @Test
    public void timestampsAreConvertedToMilliseconds() {
        assertEquals(0L, SubtitleParser.parseTimestamp("00:00:00,000"));
        assertEquals(1_000L, SubtitleParser.parseTimestamp("00:00:01,000"));
        assertEquals(61_500L, SubtitleParser.parseTimestamp("00:01:01,500"));
        assertEquals(3_661_000L, SubtitleParser.parseTimestamp("01:01:01,000"));
        assertEquals(3_661_500L, SubtitleParser.parseTimestamp("01:01:01.500"));
    }

    @Test
    public void minutesOnlyTimestampsAreSupported() {
        assertEquals(90_000L, SubtitleParser.parseTimestamp("01:30,000"));
    }

    @Test
    public void invalidTimestampsReturnMinusOne() {
        assertEquals(-1L, SubtitleParser.parseTimestamp("abc"));
        assertEquals(-1L, SubtitleParser.parseTimestamp("00:99:00,000"));
        assertEquals(-1L, SubtitleParser.parseTimestamp(""));
    }

    @Test
    public void vttCueSettingsAreIgnored() {
        String content = "WEBVTT\n\n00:00:01.000 --> 00:00:03.000 align:start position:10%\n文本\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.VTT);

        assertEquals(1, cues.size());
        assertEquals(1_000L, cues.get(0).getStartMs());
        assertEquals(3_000L, cues.get(0).getEndMs());
    }

    @Test
    public void vttNotesAndStylesAreIgnored() {
        String content = "WEBVTT\n\nNOTE 这是注释\n忽略我\n\nSTYLE\n::cue { color: red }\n\n"
                + "00:00:01.000 --> 00:00:03.000\n文本\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.VTT);

        assertEquals(1, cues.size());
        assertEquals("文本", cues.get(0).getText());
    }

    @Test
    public void multiLineCueTextIsKept() {
        String content = "1\n00:00:01,000 --> 00:00:03,000\n第一行\n第二行\n";

        List<SubtitleCue> cues = SubtitleParser.parse(content, SubtitleFormat.SRT);

        assertEquals(1, cues.size());
        assertEquals("第一行\n第二行", cues.get(0).getText());
    }

    @Test
    public void declaredTypeIsResolved() {
        assertEquals(SubtitleFormat.VTT, SubtitleFormat.fromType("text/vtt"));
        assertEquals(SubtitleFormat.SRT, SubtitleFormat.fromType("application/x-subrip"));
        assertEquals(SubtitleFormat.VTT, SubtitleFormat.fromType("text/vtt; charset=utf-8"));
        assertEquals(null, SubtitleFormat.fromType("text/plain"));
        assertEquals(null, SubtitleFormat.fromType(null));
    }
}
