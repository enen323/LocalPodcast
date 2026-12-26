package com.localpodcast.core.common.file;

import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * OPML 文件读写：导出文件写入 cache 目录，导入文件从内容提供器读取。
 *
 * <p>文件读写只在这里发生，界面层与 ViewModel 不直接访问文件系统。
 */
public final class OpmlFileStore {

    /** 导出文件所在子目录。 */
    public static final String EXPORT_DIRECTORY = "opml";

    /** 导出文件名。 */
    public static final String EXPORT_FILE_NAME = "subscriptions.opml";

    private final Context context;

    public OpmlFileStore(Context context) {
        this.context = context == null ? null : context.getApplicationContext();
    }

    /**
     * 把 OPML 文本写入 cache 目录。
     *
     * @return 生成的文件
     * @throws IOException 写入失败
     */
    public File writeExport(String xml) throws IOException {
        File directory = new File(context.getCacheDir(), EXPORT_DIRECTORY);
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("无法创建导出目录：" + directory.getAbsolutePath());
        }
        File file = new File(directory, EXPORT_FILE_NAME);
        try (OutputStream out = new FileOutputStream(file)) {
            out.write((xml == null ? "" : xml).getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    /**
     * 读取内容提供器返回的文本。
     *
     * @param uri 文件地址
     * @return 文件文本
     * @throws IOException 读取失败
     */
    public String readText(Uri uri) throws IOException {
        if (uri == null) {
            throw new IOException("文件地址为空");
        }
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IOException("无法打开所选文件");
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = in.read(chunk)) > 0) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        }
    }
}
