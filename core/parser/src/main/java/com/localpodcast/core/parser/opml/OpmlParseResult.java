package com.localpodcast.core.parser.opml;

import com.localpodcast.core.model.OpmlEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * OPML 解析结果。
 */
public final class OpmlParseResult {

    private final List<OpmlEntry> entries;
    private final String errorMessage;

    private OpmlParseResult(List<OpmlEntry> entries, String errorMessage) {
        this.entries = entries == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(entries));
        this.errorMessage = errorMessage;
    }

    /** 解析成功。 */
    public static OpmlParseResult success(List<OpmlEntry> entries) {
        return new OpmlParseResult(entries, null);
    }

    /** 解析失败。 */
    public static OpmlParseResult error(String errorMessage) {
        return new OpmlParseResult(new ArrayList<>(), errorMessage);
    }

    /** 是否为合法 OPML。 */
    public boolean isValid() {
        return errorMessage == null;
    }

    /** 展平后的订阅条目。 */
    public List<OpmlEntry> getEntries() {
        return entries;
    }

    /** 错误信息，合法时为 null。 */
    public String getErrorMessage() {
        return errorMessage;
    }
}
