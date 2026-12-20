package com.localpodcast.core.parser.xml;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 按 XML 声明解码字节。
 *
 * <p>支持 UTF-8、ISO-8859-1 等声明编码；未声明或不支持的编码回退到 UTF-8。
 */
public final class XmlEncoding {

    private static final Pattern ENCODING = Pattern.compile(
            "encoding\\s*=\\s*[\"']([\\w.\\-]+)[\"']", Pattern.CASE_INSENSITIVE);

    private XmlEncoding() {
    }

    /**
     * 把 XML 字节解码为字符串。
     */
    public static String decode(byte[] raw) {
        if (raw == null || raw.length == 0) {
            return "";
        }
        int offset = 0;
        Charset charset = StandardCharsets.UTF_8;
        if (raw.length >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB
                && (raw[2] & 0xFF) == 0xBF) {
            offset = 3;
        } else if (raw.length >= 2 && ((raw[0] & 0xFF) == 0xFE && (raw[1] & 0xFF) == 0xFF)) {
            return new String(raw, offset, raw.length - offset, StandardCharsets.UTF_16BE);
        } else if (raw.length >= 2 && ((raw[0] & 0xFF) == 0xFF && (raw[1] & 0xFF) == 0xFE)) {
            return new String(raw, offset, raw.length - offset, StandardCharsets.UTF_16LE);
        } else {
            charset = detectCharset(raw);
        }
        return new String(raw, offset, raw.length - offset, charset);
    }

    private static Charset detectCharset(byte[] raw) {
        int length = Math.min(raw.length, 512);
        String head = new String(raw, 0, length, StandardCharsets.ISO_8859_1);
        Matcher matcher = ENCODING.matcher(head);
        if (!matcher.find()) {
            return StandardCharsets.UTF_8;
        }
        String name = matcher.group(1);
        try {
            if ("utf-8".equalsIgnoreCase(name) || "utf8".equalsIgnoreCase(name)) {
                return StandardCharsets.UTF_8;
            }
            if ("iso-8859-1".equalsIgnoreCase(name) || "latin1".equalsIgnoreCase(name)
                    || "iso8859-1".equalsIgnoreCase(name)) {
                return StandardCharsets.ISO_8859_1;
            }
            if ("us-ascii".equalsIgnoreCase(name) || "ascii".equalsIgnoreCase(name)) {
                return StandardCharsets.US_ASCII;
            }
            if ("utf-16".equalsIgnoreCase(name)) {
                return StandardCharsets.UTF_16;
            }
            return Charset.forName(name);
        } catch (RuntimeException e) {
            return StandardCharsets.UTF_8;
        }
    }
}
