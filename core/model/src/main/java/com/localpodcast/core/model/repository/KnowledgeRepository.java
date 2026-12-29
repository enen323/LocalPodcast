package com.localpodcast.core.model.repository;

import androidx.lifecycle.LiveData;

import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.knowledge.KnowledgeCard;

import java.util.List;

/**
 * 播客知识库契约：转写导入、知识卡片生成与离线问答。
 *
 * <p>所有数据以 Room 为唯一数据源；调用方需在后台线程（TaskRunner）执行写与问答操作。
 */
public interface KnowledgeRepository {

    /**
     * 导入 SRT/VTT 转写文本并重建分块索引与知识卡片。
     *
     * @param episodeId 剧集 id
     * @param content   字幕原文
     * @param source    来源标记（LOCAL / REMOTE）
     * @return 解析出有效字幕条目时为 true
     */
    boolean importTranscript(long episodeId, String content, String source);

    /** 抓取剧集 {@code transcriptUrl} 指向的远程字幕并建立索引。 */
    boolean fetchRemoteTranscript(long episodeId);

    /** 是否已存在本地转写索引。 */
    boolean hasTranscript(long episodeId);

    /** 观察某期剧集已缓存的文字稿条目（按时间升序）；没有缓存时为空列表。 */
    LiveData<java.util.List<SubtitleCue>> observeTranscript(long episodeId);

    /** 已建立转写索引的剧集数量。 */
    int countIndexedEpisodes();

    /** 读取已缓存的知识卡片；不存在返回 null。 */
    KnowledgeCard getCard(long episodeId);

    /** 构造或读取知识卡片；{@code forceRefresh=true} 时重新生成。 */
    KnowledgeCard generateCard(long episodeId, boolean forceRefresh);

    /** 观察单集知识卡片。 */
    LiveData<KnowledgeCard> observeCard(long episodeId);

    /** 观察全部知识卡片（按剧集 id 倒序）。 */
    LiveData<List<KnowledgeCard>> observeCards();

    /**
     * 本地检索增强问答。
     *
     * @param question  用户问题
     * @param episodeId 0 表示整个本地播客库，&gt;0 表示仅该期剧集
     * @return 抽取式答案与带时间戳的证据引用
     */
    AnswerResult ask(String question, long episodeId);
}
