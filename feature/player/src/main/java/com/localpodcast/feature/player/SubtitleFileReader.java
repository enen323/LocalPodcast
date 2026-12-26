package com.localpodcast.feature.player;

import android.content.Context;
import android.net.Uri;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 本地字幕文件读取。
 *
 * <p>通过系统文件选择器返回的 {@code content://} 地址读取文本内容；
 * 读取失败返回 null，调用方据此提示用户，不抛出异常。
 */
public final class SubtitleFileReader {

    /** 单个字幕文件读取上限（字符数），避免超大文件拖垮内存。 */
    public static final int MAX_LENGTH = 512 * 1024;

    private SubtitleFileReader() {
    }

    /**
     * 读取字幕文本。
     *
     * @param context 上下文
     * @param uri     文件地址
     * @return 文件内容；读取失败时返回 null
     */
    public static String read(Context context, Uri uri) {
        if (context == null || uri == null) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return null;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (builder.length() > MAX_LENGTH) {
                        break;
                    }
                    builder.append(line).append('\n');
                }
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
        if (builder.length() == 0) {
            return null;
        }
        return builder.toString();
    }
}
