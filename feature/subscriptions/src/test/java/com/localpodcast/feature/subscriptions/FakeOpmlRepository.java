package com.localpodcast.feature.subscriptions;

import com.localpodcast.core.model.OpmlExportResult;
import com.localpodcast.core.model.OpmlImportResult;
import com.localpodcast.core.model.repository.OpmlRepository;

/**
 * 测试替身：内存中的 OPML 仓库。
 */
class FakeOpmlRepository implements OpmlRepository {

    OpmlImportResult importResult = OpmlImportResult.success(1, 0, 0, null);
    OpmlExportResult exportResult = new OpmlExportResult("<opml/>", 1);
    String lastImportedXml;

    @Override
    public OpmlImportResult importOpml(String opmlXml) {
        lastImportedXml = opmlXml;
        return importResult;
    }

    @Override
    public OpmlExportResult exportOpml() {
        return exportResult;
    }
}
