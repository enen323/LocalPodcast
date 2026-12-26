package com.localpodcast.core.model;

/**
 * 解析过程中被跳过的条目及其原因。
 *
 * <p>用于容错场景：单条数据畸形时跳过该条并记录原因，其余条目照常解析。
 */
public class SkippedItem {

    /** 条目在订阅源中的序号（0 基）。 */
    public final int index;

    /** 条目标识（guid 或标题），便于用户定位。 */
    public final String identifier;

    /** 跳过原因。 */
    public final String reason;

    public SkippedItem(int index, String identifier, String reason) {
        this.index = index;
        this.identifier = identifier;
        this.reason = reason;
    }

    @Override
    public String toString() {
        return "[" + index + "] " + identifier + " → " + reason;
    }
}
