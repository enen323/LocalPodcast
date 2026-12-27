package com.localpodcast.core.model.knowledge;

/**
 * 问答回答的证据引用：携带剧集与播放位置，供界面一键跳转。
 */
public final class AnswerCitation {

    private final long episodeId;
    private final String episodeTitle;
    private final String feedTitle;
    private final long startMs;
    private final long endMs;
    private final String excerpt;
    private final double score;

    public AnswerCitation(long episodeId, String episodeTitle, String feedTitle,
                          long startMs, long endMs, String excerpt, double score) {
        this.episodeId = episodeId;
        this.episodeTitle = episodeTitle == null ? "" : episodeTitle;
        this.feedTitle = feedTitle == null ? "" : feedTitle;
        this.startMs = Math.max(0L, startMs);
        this.endMs = Math.max(this.startMs, endMs);
        this.excerpt = excerpt == null ? "" : excerpt.trim();
        this.score = score;
    }

    public long getEpisodeId() {
        return episodeId;
    }

    public String getEpisodeTitle() {
        return episodeTitle;
    }

    public String getFeedTitle() {
        return feedTitle;
    }

    public long getStartMs() {
        return startMs;
    }

    public long getEndMs() {
        return endMs;
    }

    public String getExcerpt() {
        return excerpt;
    }

    public double getScore() {
        return score;
    }
}
