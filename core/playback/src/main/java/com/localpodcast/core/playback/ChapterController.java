package com.localpodcast.core.playback;

import com.localpodcast.core.model.Chapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 章节控制：持有章节列表并按播放位置选出当前章节。
 */
public final class ChapterController {

    private List<Chapter> chapters = Collections.emptyList();

    /** 设置章节列表。 */
    public void setChapters(List<Chapter> newChapters) {
        this.chapters = newChapters == null ? Collections.emptyList() : new ArrayList<>(newChapters);
    }

    /** 当前章节列表。 */
    public List<Chapter> getChapters() {
        return chapters;
    }

    /** 是否存在章节。 */
    public boolean hasChapters() {
        return !chapters.isEmpty();
    }

    /**
     * 取出给定播放位置所在的章节。
     *
     * @return 章节；位置早于第一个章节时返回 null
     */
    public Chapter chapterAt(long positionMs) {
        Chapter result = null;
        for (Chapter chapter : chapters) {
            if (chapter.getStartMs() > positionMs) {
                break;
            }
            if (chapter.contains(positionMs)) {
                result = chapter;
            }
        }
        return result;
    }

    /**
     * 当前章节在列表中的下标；没有匹配时返回 -1。
     */
    public int indexAt(long positionMs) {
        for (int i = 0; i < chapters.size(); i++) {
            if (chapters.get(i).contains(positionMs)) {
                return i;
            }
        }
        return -1;
    }
}
