package com.localpodcast.core.common.file;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/**
 * 笔记图片附件存储：把用户选择的图片复制到应用专属外部目录，不申请存储权限。
 *
 * <p>文件读写只在这里发生；删除时校验目标确实位于附件目录内，避免误删其他文件。
 */
public final class NoteImageStore {

    /** 附件子目录名。 */
    public static final String DIRECTORY = "note_images";

    private final Context context;

    public NoteImageStore(Context context) {
        this.context = context == null ? null : context.getApplicationContext();
    }

    /** 导入结果：本地路径、MIME 类型与字节数。 */
    public static final class SavedImage {

        private final String localPath;
        private final String mimeType;
        private final long sizeBytes;

        public SavedImage(String localPath, String mimeType, long sizeBytes) {
            this.localPath = localPath;
            this.mimeType = mimeType == null ? "" : mimeType;
            this.sizeBytes = sizeBytes;
        }

        public String getLocalPath() {
            return localPath;
        }

        public String getMimeType() {
            return mimeType;
        }

        public long getSizeBytes() {
            return sizeBytes;
        }
    }

    /**
     * 读取用户选择的图片并复制到附件目录。
     *
     * @param uri      内容提供器地址
     * @param mimeType 类型提示，可为空
     * @return 保存结果
     * @throws IOException 无法打开或写入
     */
    public SavedImage importImage(Uri uri, String mimeType) throws IOException {
        if (context == null) {
            throw new IOException("应用上下文不可用");
        }
        if (uri == null) {
            throw new IOException("图片地址为空");
        }
        String resolvedType = mimeType;
        if (resolvedType == null || resolvedType.trim().isEmpty()) {
            try {
                resolvedType = context.getContentResolver().getType(uri);
            } catch (RuntimeException ignored) {
                resolvedType = null;
            }
        }
        if (resolvedType == null || resolvedType.trim().isEmpty()) {
            resolvedType = "image/jpeg";
        }
        File directory = storageDirectory();
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("无法创建图片目录：" + directory.getAbsolutePath());
        }
        File file = new File(directory, UUID.randomUUID().toString() + extensionFor(resolvedType));
        long total = 0L;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IOException("无法打开所选图片");
            }
            try (OutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                    total += read;
                }
            }
        } catch (IOException | RuntimeException e) {
            if (file.exists()) {
                // 复制失败不留下半截文件。
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
            throw e instanceof IOException ? (IOException) e
                    : new IOException("读取图片失败", e);
        }
        return new SavedImage(file.getAbsolutePath(), resolvedType, total);
    }

    /**
     * 删除附件文件；只允许删除附件目录内的文件。
     *
     * @param localPath 本地绝对路径
     * @return 确实删除了文件时为 true
     */
    public boolean delete(String localPath) {
        if (context == null || localPath == null || localPath.trim().isEmpty()) {
            return false;
        }
        try {
            File directory = storageDirectory();
            File target = new File(localPath).getCanonicalFile();
            String directoryPath = directory.getCanonicalPath();
            if (!target.getPath().startsWith(directoryPath + File.separator)) {
                return false;
            }
            return target.isFile() && target.delete();
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** 附件目录。 */
    public File storageDirectory() {
        File base = context == null ? null : context.getExternalFilesDir(null);
        if (base == null && context != null) {
            base = context.getFilesDir();
        }
        return new File(base, DIRECTORY);
    }

    private static String extensionFor(String mimeType) {
        String normalized = mimeType == null ? "" : mimeType.trim().toLowerCase();
        if (normalized.contains("png")) {
            return ".png";
        }
        if (normalized.contains("webp")) {
            return ".webp";
        }
        if (normalized.contains("gif")) {
            return ".gif";
        }
        return ".jpg";
    }
}
