package com.localpodcast.core.model;

/**
 * 通用键值元数据，对应 {@code app_meta} 表。
 */
public class AppMeta {

    /** 键（主键）。 */
    public final String key;

    /** 值。 */
    public final String value;

    public AppMeta(String key, String value) {
        this.key = key;
        this.value = value;
    }
}
