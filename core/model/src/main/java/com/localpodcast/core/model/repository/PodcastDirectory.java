package com.localpodcast.core.model.repository;

import com.localpodcast.core.model.DiscoverResult;

/**
 * 播客目录源抽象。
 *
 * <p>只接收分类与数量，不接收用户订阅列表或任何设备信息；按需调用在线目录接口。
 * 默认实现为 iTunes Search / Apple Marketing Tools 榜单，可由宿主替换或配置。
 */
public interface PodcastDirectory {

    /** 热门榜分类标识。 */
    String CATEGORY_TOP = "TOP";

    /**
     * 按分类拉取候选播客。
     *
     * @param categoryKey 分类标识（如 TOP、TECHNOLOGY）；未知标识按搜索词处理
     * @param limit       最多返回条数
     * @return 查询结果（不会抛异常）
     */
    DiscoverResult fetch(String categoryKey, int limit);
}
