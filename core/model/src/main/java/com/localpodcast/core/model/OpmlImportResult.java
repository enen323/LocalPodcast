package com.localpodcast.core.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * OPML 导入结果。
 */
public final class OpmlImportResult {

    /** 导入状态。 */
    public enum Status {
        /** 导入完成（可能包含失败条目）。 */
        SUCCESS,
        /** OPML 非法，未做任何改动。 */
        ERROR
    }

    private final Status status;
    private final int importedCount;
    private final int duplicateCount;
    private final int failedCount;
    private final String errorMessage;
    private final List<OpmlEntry> entries;

    private OpmlImportResult(Status status, int importedCount, int duplicateCount, int failedCount,
                             String errorMessage, List<OpmlEntry> entries) {
        this.status = status;
        this.importedCount = importedCount;
        this.duplicateCount = duplicateCount;
        this.failedCount = failedCount;
        this.errorMessage = errorMessage;
        this.entries = entries == null ? Collections.emptyList() : Collections.unmodifiableList(entries);
    }

    /** 导入完成。 */
    public static OpmlImportResult success(int imported, int duplicates, int failed, List<OpmlEntry> entries) {
        return new OpmlImportResult(Status.SUCCESS, imported, duplicates, failed, null,
                entries == null ? new ArrayList<>() : new ArrayList<>(entries));
    }

    /** OPML 非法。 */
    public static OpmlImportResult error(String errorMessage) {
        return new OpmlImportResult(Status.ERROR, 0, 0, 0, errorMessage, new ArrayList<>());
    }

    public Status getStatus() {
        return status;
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    /** 新增成功的订阅数。 */
    public int getImportedCount() {
        return importedCount;
    }

    /** 重复跳过数。 */
    public int getDuplicateCount() {
        return duplicateCount;
    }

    /** 失败数。 */
    public int getFailedCount() {
        return failedCount;
    }

    /** 错误信息。 */
    public String getErrorMessage() {
        return errorMessage;
    }

    /** 解析出的条目列表。 */
    public List<OpmlEntry> getEntries() {
        return entries;
    }
}
