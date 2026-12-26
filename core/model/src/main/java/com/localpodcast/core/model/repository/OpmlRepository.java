package com.localpodcast.core.model.repository;

import com.localpodcast.core.model.OpmlExportResult;
import com.localpodcast.core.model.OpmlImportResult;

/**
 * OPML 导入导出仓库接口。
 */
public interface OpmlRepository {

    /**
     * 导入 OPML 2.0：展平嵌套 outline，按规范化地址去重。
     *
     * @param opmlXml OPML 文本
     * @return 导入结果（新增 / 重复跳过 / 失败 数量）
     */
    OpmlImportResult importOpml(String opmlXml);

    /** 导出全部订阅为 OPML 2.0 文本。 */
    OpmlExportResult exportOpml();
}
