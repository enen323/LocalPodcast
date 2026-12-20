package com.localpodcast.core.database.entity;

import androidx.room.TypeConverter;

import com.localpodcast.core.model.DownloadState;
import com.localpodcast.core.model.MediaKind;

/**
 * Room 类型转换器：枚举以字符串形式落库。
 */
public final class DatabaseConverters {

    private DatabaseConverters() {
    }

    @TypeConverter
    public static String fromMediaKind(MediaKind kind) {
        return kind == null ? null : kind.name();
    }

    @TypeConverter
    public static MediaKind toMediaKind(String value) {
        if (value == null) {
            return MediaKind.AUDIO;
        }
        try {
            return MediaKind.valueOf(value);
        } catch (IllegalArgumentException e) {
            return MediaKind.AUDIO;
        }
    }

    @TypeConverter
    public static String fromDownloadState(DownloadState state) {
        return state == null ? null : state.name();
    }

    @TypeConverter
    public static DownloadState toDownloadState(String value) {
        if (value == null) {
            return DownloadState.QUEUED;
        }
        try {
            return DownloadState.valueOf(value);
        } catch (IllegalArgumentException e) {
            return DownloadState.QUEUED;
        }
    }
}
