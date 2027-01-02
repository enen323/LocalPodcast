package com.localpodcast.core.common.navigation;

/**
 * 跨页面导航契约。
 *
 * <p>功能模块之间不互相依赖，跨模块跳转统一由宿主（{@code :app}）实现该契约完成。
 */
public interface AppNavigator {

    /** 打开节目详情页。 */
    void openFeedDetail(long feedId);

    /** 打开剧集详情页。 */
    void openEpisodeDetail(long episodeId);

    /** 打开新节目收件箱。 */
    void openInbox();

    /** 打开搜索页。 */
    void openSearch();

    /** 打开播客发现页。 */
    void openDiscover();

    /** 打开收藏页。 */
    void openFavorites();

    /** 打开播放器（可带播放位置，单位毫秒）。 */
    void openPlayer(long episodeId, long positionMs);

    /** 打开播放队列页。 */
    void openQueue();

    /**
     * 立即播放某个剧集：替换队列并播放。
     *
     * <p>播放需要启动播放服务，因此由宿主应用统一发起。
     *
     * @param episodeId 剧集 id
     */
    void playEpisode(long episodeId);

    /**
     * 从指定位置继续播放某个剧集：替换队列并从该位置开始播放。
     *
     * <p>播放历史中的"继续播放"使用该入口，进度位置来自最近一次会话。
     *
     * @param episodeId  剧集 id
     * @param positionMs 起始位置（毫秒）
     */
    void playEpisodeFrom(long episodeId, long positionMs);

    /**
     * 把剧集加入播放队列末尾。
     *
     * @param episodeId 剧集 id
     */
    void enqueueEpisode(long episodeId);

    /** 打开设置页。 */
    void openSettings();

    /**
     * 打开播客问答页。
     *
     * @param episodeId 0 表示整个本地播客库，&gt;0 表示仅对该期提问
     */
    void openKnowledgeAsk(long episodeId);

    /** 打开指定剧集的知识卡片页。 */
    void openKnowledgeCard(long episodeId);

    /** 打开指定剧集的笔记与收藏页（书签、笔记、标签、片段、图片、关联）。 */
    void openEpisodeNotes(long episodeId);

    /** 打开指定剧集的完整文字稿页。 */
    void openTranscript(long episodeId);

    /** 打开标签管理页。 */
    void openTagManagement();

    /** 必要时申请通知权限（Android 13+）；授权或无需申请时执行回调。 */
    void requestNotificationPermission(Runnable onReady);
}
