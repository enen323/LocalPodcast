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

    /** 打开搜索页。 */
    void openSearch();

    /** 打开收藏页。 */
    void openFavorites();

    /** 打开播放器（可带播放位置，单位毫秒）。 */
    void openPlayer(long episodeId, long positionMs);

    /** 打开设置页。 */
    void openSettings();
}
