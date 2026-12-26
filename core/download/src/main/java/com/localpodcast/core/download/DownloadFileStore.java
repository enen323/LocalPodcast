package com.localpodcast.core.download;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 下载文件存储：决定文件存放位置与命名规则。
 *
 * <p>文件放在 App 专属外部目录（{@code getExternalFilesDir(DIRECTORY_PODCASTS)}），
 * 不需要存储权限，卸载 App 时由系统一并清理；外部目录不可用时回退到应用私有目录。
 *
 * <p>文件名为 {@code <剧集 id>.<扩展名>}，扩展名由 MIME 或地址推导并过滤非法字符，
 * 不使用剧集标题，避免路径穿越与非法字符。
 */
public final class DownloadFileStore {

    /** 分片文件后缀。 */
    public static final String PART_SUFFIX = ".part";

    /** 私有目录下的下载子目录名。 */
    public static final String PRIVATE_SUBDIRECTORY = "podcasts";

    private final File rootDirectory;

    public DownloadFileStore(File rootDirectory) {
        this.rootDirectory = rootDirectory == null ? new File(".") : rootDirectory;
    }

    /**
     * 基于应用上下文构造：优先使用 App 专属外部目录。
     */
    public static DownloadFileStore forContext(Context context) {
        if (context == null) {
            return new DownloadFileStore(new File(PRIVATE_SUBDIRECTORY));
        }
        Context appContext = context.getApplicationContext();
        File directory = null;
        try {
            directory = appContext.getExternalFilesDir(Environment.DIRECTORY_PODCASTS);
        } catch (RuntimeException ignored) {
            // 外部存储不可用时回退到内部目录
        }
        if (directory == null) {
            directory = new File(appContext.getFilesDir(), PRIVATE_SUBDIRECTORY);
        }
        return new DownloadFileStore(directory);
    }

    /** 下载根目录。 */
    public File getRootDirectory() {
        return rootDirectory;
    }

    /**
     * 最终文件路径。
     *
     * @param episodeId 剧集 id
     * @param mimeType  媒体 MIME 类型，可为 null
     * @param url       媒体地址，可为 null
     */
    public File finalFile(long episodeId, String mimeType, String url) {
        return new File(rootDirectory, episodeId + "." + extensionFor(mimeType, url));
    }

    /**
     * 分片文件路径：与最终文件同目录，追加 {@code .part} 后缀。
     */
    public File partFile(File finalFile) {
        return new File(finalFile.getParentFile(), finalFile.getName() + PART_SUFFIX);
    }

    /**
     * 剧集 id 对应的最终文件（按既有命名规则推导）。
     */
    public File finalFileFor(long episodeId) {
        return findFinalFile(episodeId);
    }

    /**
     * 在下载目录中查找剧集 id 对应的最终文件；找不到时返回 null。
     */
    public File findFinalFile(long episodeId) {
        File[] files = listFiles();
        if (files == null) {
            return null;
        }
        String prefix = episodeId + ".";
        for (File file : files) {
            String name = file.getName();
            if (name.startsWith(prefix) && !name.endsWith(PART_SUFFIX)) {
                return file;
            }
        }
        return null;
    }

    /**
     * 在下载目录中查找剧集 id 对应的分片文件；找不到时返回 null。
     */
    public File findPartFile(long episodeId) {
        File[] files = listFiles();
        if (files == null) {
            return null;
        }
        String prefix = episodeId + ".";
        for (File file : files) {
            String name = file.getName();
            if (name.startsWith(prefix) && name.endsWith(PART_SUFFIX)) {
                return file;
            }
        }
        return null;
    }

    /** 下载目录中的全部文件。 */
    public File[] listFiles() {
        File[] files = rootDirectory.listFiles();
        return files == null ? new File[0] : files;
    }

    /** 下载目录中的全部文件路径。 */
    public List<String> listFilePaths() {
        List<String> paths = new ArrayList<>();
        for (File file : listFiles()) {
            paths.add(file.getAbsolutePath());
        }
        return paths;
    }

    /**
     * 解析剧集 id：文件名前缀为数字时返回其值，否则返回 -1。
     */
    public static long episodeIdOf(File file) {
        if (file == null) {
            return -1L;
        }
        String name = file.getName();
        int dot = name.indexOf('.');
        String prefix = dot > 0 ? name.substring(0, dot) : name;
        try {
            return Long.parseLong(prefix);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /**
     * 扩展名推导：优先 MIME，其次地址后缀，最后回退为 mp3。
     */
    public static String extensionFor(String mimeType, String url) {
        String fromMime = extensionFromMime(mimeType);
        if (fromMime != null) {
            return fromMime;
        }
        String fromUrl = extensionFromUrl(url);
        if (fromUrl != null) {
            return fromUrl;
        }
        return "mp3";
    }

    /** 依据 MIME 推导扩展名。 */
    static String extensionFromMime(String mimeType) {
        if (mimeType == null) {
            return null;
        }
        String value = mimeType.trim().toLowerCase(Locale.ROOT);
        int semicolon = value.indexOf(';');
        if (semicolon >= 0) {
            value = value.substring(0, semicolon).trim();
        }
        switch (value) {
            case "audio/mpeg":
            case "audio/mp3":
            case "audio/x-mpeg":
                return "mp3";
            case "audio/mp4":
            case "audio/x-m4a":
                return "m4a";
            case "audio/aac":
            case "audio/aacp":
                return "aac";
            case "audio/ogg":
                return "ogg";
            case "audio/opus":
            case "application/ogg":
                return "opus";
            case "audio/wav":
            case "audio/x-wav":
            case "audio/wave":
                return "wav";
            case "audio/flac":
            case "audio/x-flac":
                return "flac";
            case "video/mp4":
                return "mp4";
            case "video/webm":
                return "webm";
            default:
                return null;
        }
    }

    /** 依据地址后缀推导扩展名；只接受 1~5 位字母数字。 */
    static String extensionFromUrl(String url) {
        if (url == null) {
            return null;
        }
        String value = url.trim();
        int hash = value.indexOf('#');
        if (hash >= 0) {
            value = value.substring(0, hash);
        }
        int query = value.indexOf('?');
        if (query >= 0) {
            value = value.substring(0, query);
        }
        int slash = value.lastIndexOf('/');
        String segment = slash >= 0 ? value.substring(slash + 1) : value;
        int dot = segment.lastIndexOf('.');
        if (dot < 0 || dot == segment.length() - 1) {
            return null;
        }
        String extension = segment.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (extension.isEmpty() || extension.length() > 5) {
            return null;
        }
        for (int i = 0; i < extension.length(); i++) {
            char c = extension.charAt(i);
            boolean legal = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
            if (!legal) {
                return null;
            }
        }
        return extension;
    }
}
