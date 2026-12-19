package com.localpodcast.core.database.placeholder;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * M0 骨架占位实体。
 *
 * <p>Room 的 {@code @Database} 不接受空的实体集合：实体数为 0 时，Room 生成的
 * {@code AppDatabase_Impl} 会残留一个非法的尾随逗号而无法通过 javac 编译。
 * 因此这里保留一个最小的占位实体，用来验证 Room annotationProcessor 链路可用
 * （会生成 {@code AppDatabase_Impl}）。
 *
 * <p>真正的 Feed / Episode / DownloadTask 等实体与 DAO 在 M1 补齐，
 * 本实体届时会被替换。
 */
@Entity(tableName = "m0_placeholder")
public class M0PlaceholderEntity {

    @PrimaryKey
    private final long id;

    public M0PlaceholderEntity(long id) {
        this.id = id;
    }

    public long getId() {
        return id;
    }
}
