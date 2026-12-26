package com.localpodcast.core.parser.syndication;

import com.localpodcast.core.common.text.UrlNormalizer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * 剧集标识合成。
 *
 * <p>当订阅源没有提供 guid 时，用“规范化媒体地址（无媒体地址时退化为剧集链接或标题）+ 发布时间”
 * 合成稳定标识，保证同一剧集在多次刷新中不会被重复插入。
 */
public final class GuidFactory {

    private static final String PREFIX = "synth:";

    private GuidFactory() {
    }

    /**
     * 合成稳定标识。
     *
     * @param enclosureUrl 媒体地址，可为 null
     * @param link         剧集页面地址，可为 null
     * @param title        标题，可为 null
     * @param publishedAt  发布时间戳，可为 null
     */
    public static String synthesize(String enclosureUrl, String link, String title, Long publishedAt) {
        StringBuilder basis = new StringBuilder();
        String normalized = UrlNormalizer.normalize(enclosureUrl);
        if (normalized != null) {
            basis.append(normalized);
        } else if (link != null && !link.trim().isEmpty()) {
            basis.append(link.trim().toLowerCase(Locale.ROOT));
        } else if (title != null && !title.trim().isEmpty()) {
            basis.append(title.trim().toLowerCase(Locale.ROOT));
        } else {
            basis.append("unknown");
        }
        basis.append('|').append(publishedAt == null ? "" : publishedAt);
        return PREFIX + sha256(basis.toString());
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                hex.append(String.format(Locale.ROOT, "%02x", bytes[i]));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
