package com.localpodcast.core.playback;

import com.localpodcast.core.model.SubtitleCue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 字幕轨控制：持有字幕条目并按播放位置选出当前字幕。
 *
 * <p>字幕按起始时间升序保存；没有字幕或字幕开关关闭时不返回任何文本，
 * 界面据此隐藏字幕入口。
 */
public final class SubtitleController {

    private List<SubtitleCue> cues = Collections.emptyList();
    private boolean enabled;

    /** 设置字幕条目。 */
    public void setCues(List<SubtitleCue> newCues) {
        this.cues = newCues == null ? Collections.emptyList() : new ArrayList<>(newCues);
    }

    /** 当前字幕条目。 */
    public List<SubtitleCue> getCues() {
        return cues;
    }

    /** 是否存在可用字幕。 */
    public boolean hasCues() {
        return !cues.isEmpty();
    }

    /** 开关字幕显示。 */
    public void setEnabled(boolean value) {
        this.enabled = value;
    }

    /** 字幕开关状态。 */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 取出给定播放位置对应的字幕文本。
     *
     * @return 字幕文本；没有对应条目时返回 null
     */
    public String textAt(long positionMs) {
        if (!enabled || cues.isEmpty()) {
            return null;
        }
        for (SubtitleCue cue : cues) {
            if (cue.contains(positionMs)) {
                return cue.getText();
            }
        }
        return null;
    }
}
