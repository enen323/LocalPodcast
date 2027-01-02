package com.localpodcast.core.knowledge;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.localpodcast.core.common.concurrent.WriteQueue;
import com.localpodcast.core.common.time.Clock;
import com.localpodcast.core.database.dao.KnowledgeDao;
import com.localpodcast.core.database.entity.EpisodeTranscriptEntity;
import com.localpodcast.core.database.entity.KnowledgeCardEntity;
import com.localpodcast.core.database.entity.TranscriptChunkEntity;
import com.localpodcast.core.model.Episode;
import com.localpodcast.core.model.Feed;
import com.localpodcast.core.model.FetchResult;
import com.localpodcast.core.model.SubtitleCue;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.model.knowledge.TranscriptChunk;
import com.localpodcast.core.model.knowledge.TranscriptSegment;
import com.localpodcast.core.model.repository.EpisodeRepository;
import com.localpodcast.core.model.repository.FeedRepository;
import com.localpodcast.core.model.repository.KnowledgeRepository;
import com.localpodcast.core.network.FeedHttpClient;
import com.localpodcast.core.parser.shownotes.ShownotesCleaner;

import org.jsoup.Jsoup;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 播客知识库实现：Room 为唯一数据源，写操作经单线程写队列串行提交。
 */
public final class KnowledgeRepositoryImpl implements KnowledgeRepository {

    private final KnowledgeDao dao;
    private final EpisodeRepository episodeRepository;
    private final FeedRepository feedRepository;
    private final FeedHttpClient httpClient;
    private final WriteQueue writeQueue;
    private final Clock clock;
    private final Gson gson = new Gson();

    public KnowledgeRepositoryImpl(KnowledgeDao dao, EpisodeRepository episodeRepository,
                                   FeedRepository feedRepository, FeedHttpClient httpClient,
                                   WriteQueue writeQueue, Clock clock) {
        this.dao = dao;
        this.episodeRepository = episodeRepository;
        this.feedRepository = feedRepository;
        this.httpClient = httpClient;
        this.writeQueue = writeQueue;
        this.clock = clock;
    }

    @Override
    public boolean importTranscript(long episodeId, String content, String source) {
        List<TranscriptSegment> segments = parseSegments(content);
        if (segments.isEmpty()) {
            return false;
        }
        try {
            return writeQueue.submitAndWait(() -> {
                Episode episode = episodeRepository.findEpisodeById(episodeId);
                if (episode == null) {
                    return false;
                }
                indexTranscript(episode, segments, source == null ? "LOCAL" : source);
                return true;
            });
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public boolean fetchRemoteTranscript(long episodeId) {
        Episode episode = episodeRepository.findEpisodeById(episodeId);
        if (episode == null || episode.transcriptUrl == null || episode.transcriptUrl.trim().isEmpty()) {
            return false;
        }
        FetchResult result = httpClient.fetch(episode.transcriptUrl.trim(), null, null);
        if (!result.isSuccess()) {
            return false;
        }
        String content = new String(result.getBody(), StandardCharsets.UTF_8);
        return importTranscript(episodeId, content, "REMOTE");
    }

    @Override
    public boolean hasTranscript(long episodeId) {
        return dao.findTranscript(episodeId) != null;
    }

    @Override
    public LiveData<List<SubtitleCue>> observeTranscript(long episodeId) {
        MediatorLiveData<List<SubtitleCue>> result = new MediatorLiveData<>();
        result.addSource(dao.observeTranscript(episodeId), entity -> {
            List<SubtitleCue> cues = new ArrayList<>();
            if (entity != null) {
                for (TranscriptSegment segment : toSegments(entity.segmentsJson)) {
                    cues.add(new SubtitleCue(segment.getStartMs(), segment.getEndMs(),
                            segment.getText()));
                }
            }
            result.setValue(cues);
        });
        return result;
    }

    @Override
    public int countIndexedEpisodes() {
        return dao.countTranscripts();
    }

    @Override
    public KnowledgeCard getCard(long episodeId) {
        return fromEntity(dao.findCard(episodeId));
    }

    @Override
    public KnowledgeCard generateCard(long episodeId, boolean forceRefresh) {
        if (!forceRefresh) {
            KnowledgeCard cached = getCard(episodeId);
            if (cached != null) {
                return cached;
            }
        }
        try {
            return writeQueue.submitAndWait(() -> {
                Episode episode = episodeRepository.findEpisodeById(episodeId);
                if (episode == null) {
                    return null;
                }
                EpisodeTranscriptEntity transcript = dao.findTranscript(episodeId);
                if (transcript == null && episode.transcriptUrl != null
                        && !episode.transcriptUrl.trim().isEmpty()) {
                    if (fetchRemoteTranscript(episodeId)) {
                        transcript = dao.findTranscript(episodeId);
                    }
                }
                List<TranscriptSegment> segments = transcript == null
                        ? new ArrayList<>()
                        : toSegments(transcript.segmentsJson);
                KnowledgeCard card = KnowledgeCardGenerator.generate(episodeId, episode.feedId,
                        episode.title, feedTitleOf(episode.feedId), segments,
                        shownotesTextOf(episode), clock.nowMillis());
                if (card == null) {
                    return null;
                }
                dao.saveCard(toEntity(card));
                return card;
            });
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public LiveData<KnowledgeCard> observeCard(long episodeId) {
        MediatorLiveData<KnowledgeCard> result = new MediatorLiveData<>();
        result.addSource(dao.observeCard(episodeId), entity -> result.setValue(fromEntity(entity)));
        return result;
    }

    @Override
    public LiveData<List<KnowledgeCard>> observeCards() {
        MediatorLiveData<List<KnowledgeCard>> result = new MediatorLiveData<>();
        result.addSource(dao.observeCards(), entities -> {
            List<KnowledgeCard> cards = new ArrayList<>();
            if (entities != null) {
                for (KnowledgeCardEntity entity : entities) {
                    cards.add(fromEntity(entity));
                }
            }
            result.setValue(cards);
        });
        return result;
    }

    @Override
    public AnswerResult ask(String question, long episodeId) {
        List<TranscriptChunkEntity> chunkRows = episodeId > 0L
                ? dao.getChunksByEpisode(episodeId) : dao.getAllChunks();
        if (chunkRows.isEmpty()) {
            return new AnswerResult(question,
                    "本地播客库还没有可用的转写索引。请先导入 SRT/VTT 转写或抓取远程字幕。",
                    java.util.Collections.emptyList(), false, episodeId);
        }
        Map<Long, String[]> titles = new HashMap<>();
        KnowledgeCard singleCard = episodeId > 0L ? getCard(episodeId) : null;
        List<LocalRagEngine.ChunkDoc> docs = new ArrayList<>();
        for (TranscriptChunkEntity row : chunkRows) {
            String[] titlePair = titles.computeIfAbsent(row.episodeId, this::titlesOf);
            TranscriptChunk chunk = new TranscriptChunk(row.episodeId, row.feedId,
                    row.startMs, row.endMs, row.text);
            docs.add(new LocalRagEngine.ChunkDoc(chunk, titlePair[0], titlePair[1],
                    row.episodeId == episodeId ? singleCard : null));
        }
        return LocalRagEngine.answer(question, docs, episodeId);
    }

    /** 解析并重建转写索引、分块与知识卡片（调用方应已在写队列中）。 */
    private void indexTranscript(Episode episode, List<TranscriptSegment> segments, String source) {
        long now = clock.nowMillis();
        EpisodeTranscriptEntity transcript = new EpisodeTranscriptEntity();
        transcript.episodeId = episode.id;
        transcript.source = source;
        transcript.segmentsJson = gson.toJson(toSegmentRows(segments));
        transcript.segmentCount = segments.size();
        transcript.updatedAt = now;
        dao.saveTranscript(transcript);

        List<TranscriptChunk> chunks = TranscriptChunker.chunk(segments, episode.id, episode.feedId);
        List<TranscriptChunkEntity> chunkRows = new ArrayList<>(chunks.size());
        for (TranscriptChunk chunk : chunks) {
            TranscriptChunkEntity row = new TranscriptChunkEntity();
            row.episodeId = chunk.getEpisodeId();
            row.feedId = chunk.getFeedId();
            row.startMs = chunk.getStartMs();
            row.endMs = chunk.getEndMs();
            row.text = chunk.getText();
            chunkRows.add(row);
        }
        dao.replaceChunks(episode.id, chunkRows);

        KnowledgeCard card = KnowledgeCardGenerator.generate(episode.id, episode.feedId,
                episode.title, feedTitleOf(episode.feedId), segments,
                shownotesTextOf(episode), now);
        if (card != null) {
            dao.saveCard(toEntity(card));
        }
    }

    private static List<TranscriptSegment> parseSegments(String content) {
        List<SubtitleCue> cues = com.localpodcast.core.parser.subtitle.SubtitleParser.parse(content, null);
        List<TranscriptSegment> segments = new ArrayList<>(cues.size());
        for (SubtitleCue cue : cues) {
            segments.add(new TranscriptSegment(cue.getStartMs(), cue.getEndMs(), cue.getText()));
        }
        return segments;
    }

    private String[] titlesOf(long episodeId) {
        Episode episode = episodeRepository.findEpisodeById(episodeId);
        if (episode == null) {
            return new String[]{"", ""};
        }
        return new String[]{episode.title == null ? "" : episode.title, feedTitleOf(episode.feedId)};
    }

    private String feedTitleOf(long feedId) {
        Feed feed = feedRepository == null ? null : feedRepository.findFeedById(feedId);
        return feed == null || feed.title == null ? "" : feed.title;
    }

    private static String shownotesTextOf(Episode episode) {
        String html = episode.contentHtml != null && !episode.contentHtml.trim().isEmpty()
                ? episode.contentHtml : episode.description;
        if (html == null || html.trim().isEmpty()) {
            return "";
        }
        String cleaned = ShownotesCleaner.clean(html).getHtml();
        try {
            return Jsoup.parse(cleaned).text().trim();
        } catch (RuntimeException e) {
            return cleaned.replaceAll("<[^>]+>", " ").trim();
        }
    }

    // —— Gson 持久化 DTO：使用简单可变 POJO，避免 Android 上反序列化不可变类的问题 ——

    private static final class SegmentRow {
        long startMs;
        long endMs;
        String text;
    }

    private static final class ChapterRow {
        String title;
        long startMs;
        long endMs;
        String summary;
        List<String> keywords;
    }

    private static final class LinkRow {
        String label;
        String url;
        long startMs;
    }

    private List<SegmentRow> toSegmentRows(List<TranscriptSegment> segments) {
        List<SegmentRow> rows = new ArrayList<>(segments.size());
        for (TranscriptSegment segment : segments) {
            SegmentRow row = new SegmentRow();
            row.startMs = segment.getStartMs();
            row.endMs = segment.getEndMs();
            row.text = segment.getText();
            rows.add(row);
        }
        return rows;
    }

    private List<TranscriptSegment> toSegments(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        List<SegmentRow> rows = gson.fromJson(json, new TypeToken<List<SegmentRow>>() {}.getType());
        List<TranscriptSegment> segments = new ArrayList<>();
        if (rows != null) {
            for (SegmentRow row : rows) {
                segments.add(new TranscriptSegment(row.startMs, row.endMs, row.text));
            }
        }
        return segments;
    }

    private KnowledgeCardEntity toEntity(KnowledgeCard card) {
        List<ChapterRow> chapterRows = new ArrayList<>();
        for (KnowledgeChapter chapter : card.getChapters()) {
            ChapterRow row = new ChapterRow();
            row.title = chapter.getTitle();
            row.startMs = chapter.getStartMs();
            row.endMs = chapter.getEndMs();
            row.summary = chapter.getSummary();
            row.keywords = chapter.getKeywords();
            chapterRows.add(row);
        }
        List<LinkRow> linkRows = new ArrayList<>();
        for (KnowledgeLink link : card.getLinks()) {
            LinkRow row = new LinkRow();
            row.label = link.getLabel();
            row.url = link.getUrl();
            row.startMs = link.getStartMs();
            linkRows.add(row);
        }
        KnowledgeCardEntity entity = new KnowledgeCardEntity();
        entity.episodeId = card.getEpisodeId();
        entity.feedId = card.getFeedId();
        entity.episodeTitle = card.getEpisodeTitle();
        entity.feedTitle = card.getFeedTitle();
        entity.summary = card.getSummary();
        entity.keywordsJson = gson.toJson(card.getKeywords());
        entity.personsJson = gson.toJson(card.getPersons());
        entity.booksJson = gson.toJson(card.getBooks());
        entity.linksJson = gson.toJson(linkRows);
        entity.chaptersJson = gson.toJson(chapterRows);
        entity.source = card.getSource();
        entity.generatedAt = card.getGeneratedAt();
        return entity;
    }

    private KnowledgeCard fromEntity(KnowledgeCardEntity entity) {
        if (entity == null) {
            return null;
        }
        List<String> keywords = stringList(entity.keywordsJson);
        List<String> persons = stringList(entity.personsJson);
        List<String> books = stringList(entity.booksJson);
        List<KnowledgeChapter> chapters = new ArrayList<>();
        List<ChapterRow> chapterRows = gson.fromJson(entity.chaptersJson,
                new TypeToken<List<ChapterRow>>() {}.getType());
        if (chapterRows != null) {
            for (ChapterRow row : chapterRows) {
                chapters.add(new KnowledgeChapter(row.title, row.startMs, row.endMs,
                        row.summary, row.keywords));
            }
        }
        List<KnowledgeLink> links = new ArrayList<>();
        List<LinkRow> linkRows = gson.fromJson(entity.linksJson,
                new TypeToken<List<LinkRow>>() {}.getType());
        if (linkRows != null) {
            for (LinkRow row : linkRows) {
                links.add(new KnowledgeLink(row.label, row.url, row.startMs));
            }
        }
        return new KnowledgeCard(entity.episodeId, entity.feedId, entity.episodeTitle,
                entity.feedTitle, entity.summary, keywords, persons, books, links,
                chapters, entity.generatedAt, entity.source);
    }

    private List<String> stringList(String json) {
        List<String> values = gson.fromJson(json, new TypeToken<List<String>>() {}.getType());
        return values == null ? new ArrayList<>() : values;
    }
}
