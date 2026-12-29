package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.Bookmark;

import java.util.List;

/**
 * 时间点书签仓库接口。
 *
 * <p>书签持久化在 {@code bookmarks} 表，随剧集级联删除；写操作经串行写队列提交。
 */
public interface BookmarkRepository {

    /** 观察某剧集的书签（按时间点升序）。 */
    LiveData<List<Bookmark>> observeBookmarks(long episodeId);

    /** 读取某剧集的书签（阻塞读，按时间点升序）。 */
    List<Bookmark> getBookmarks(long episodeId);

    /** 新增书签，返回书签 id。 */
    long addBookmark(long episodeId, long positionMs, String note);

    /** 删除单个书签。 */
    void deleteBookmark(long bookmarkId);
}
