package com.localpodcast.core.parser.subtitle;

/**
 * 侧车字幕格式。
 */
public enum SubtitleFormat {

    /** SubRip（{@code .srt}）。 */
    SRT,

    /** WebVTT（{@code .vtt}）。 */
    VTT;

    /**
     * 按声明类型解析；无法识别时返回 null（交给内容嗅探）。
     */
    public static SubtitleFormat fromType(String type) {
        if (type == null) {
            return null;
        }
        String normalized = type.trim().toLowerCase();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.contains("vtt") || normalized.contains("webvtt")) {
            return VTT;
        }
        if (normalized.contains("srt") || normalized.contains("subrip")) {
            return SRT;
        }
        if (normalized.contains("text/vtt")) {
            return VTT;
        }
        if (normalized.contains("application/x-subrip")) {
            return SRT;
        }
        return null;
    }
}
