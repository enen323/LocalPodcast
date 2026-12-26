package com.localpodcast.core.common.text;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * 订阅地址校验与规范化。
 *
 * <p>规范化规则：去除首尾空白；协议与主机名转小写；去掉默认端口（http:80 / https:443）；
 * 去掉片段（#...）；去掉路径末尾多余的斜杠；保留查询串原样。
 * 规范化结果用于订阅去重与条件请求的稳定标识。
 */
public final class UrlNormalizer {

    private UrlNormalizer() {
    }

    /**
     * 校验地址是否为可订阅的 http/https 地址。
     */
    public static boolean isValid(String rawUrl) {
        return normalize(rawUrl) != null;
    }

    /**
     * 规范化地址；地址非法（空白、非 http/https、无法解析）时返回 null。
     */
    public static String normalize(String rawUrl) {
        if (rawUrl == null) {
            return null;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            return null;
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            return null;
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            return null;
        }
        String host = uri.getHost();
        if (host == null || host.isEmpty()) {
            return null;
        }
        host = host.toLowerCase(Locale.ROOT);
        int port = uri.getPort();
        if (("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443)) {
            port = -1;
        }
        String path = uri.getRawPath();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        StringBuilder builder = new StringBuilder(scheme).append("://").append(host);
        if (port > 0) {
            builder.append(':').append(port);
        }
        builder.append(path);
        if (uri.getRawQuery() != null) {
            builder.append('?').append(uri.getRawQuery());
        }
        return builder.toString();
    }
}
