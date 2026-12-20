package com.localpodcast.core.playback;

/**
 * 文本抓取抽象：用于拉取章节 JSON 与字幕文件。
 */
public interface TextFetcher {

    /**
     * 同步抓取文本内容。
     *
     * @return 文本内容；失败时返回 null
     */
    String fetchText(String url);
}
