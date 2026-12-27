package com.localpodcast.core.knowledge;

import com.localpodcast.core.model.knowledge.AnswerCitation;
import com.localpodcast.core.model.knowledge.AnswerResult;
import com.localpodcast.core.model.knowledge.KnowledgeCard;
import com.localpodcast.core.model.knowledge.KnowledgeChapter;
import com.localpodcast.core.model.knowledge.KnowledgeLink;
import com.localpodcast.core.model.knowledge.TranscriptChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 本地检索增强问答（RAG）：BM25 + 短语/实体加权检索，抽取式组装答案并附时间戳引用。
 *
 * <p>完全离线运行，不调用云端模型；回答只引用本地转写原文，检索不到证据时明确告知，
 * 不编造内容。每个证据引用都携带 {@code episodeId + startMs}，界面可直接跳转播放。
 */
public final class LocalRagEngine {

    /** 问题意图，决定证据加权与答案组织方式。 */
    public enum Intent {
        BOOKS, PERSONS, LINKS, OPINION, SUMMARY, CHAPTERS, GENERAL
    }

    private static final double K1 = 1.5d;
    private static final double B = 0.75d;
    private static final double MIN_SCORE = 0.35d;
    private static final int MAX_EXCERPT_CHARS = 160;
    private static final Pattern BOOK_PATTERN = Pattern.compile("《([^》\\n]{1,60})》");
    private static final Pattern OPINION_PATTERN = Pattern.compile("认为|觉得|观点|看法|主张|建议|应该|支持|反对");

    private LocalRagEngine() {
    }

    /** 待检索的一个分块及其所属剧集元信息。 */
    public static final class ChunkDoc {
        private final TranscriptChunk chunk;
        private final String episodeTitle;
        private final String feedTitle;
        private final KnowledgeCard card;

        public ChunkDoc(TranscriptChunk chunk, String episodeTitle, String feedTitle,
                        KnowledgeCard card) {
            this.chunk = chunk;
            this.episodeTitle = episodeTitle == null ? "" : episodeTitle;
            this.feedTitle = feedTitle == null ? "" : feedTitle;
            this.card = card;
        }

        public TranscriptChunk getChunk() {
            return chunk;
        }

        public String getEpisodeTitle() {
            return episodeTitle;
        }

        public String getFeedTitle() {
            return feedTitle;
        }

        public KnowledgeCard getCard() {
            return card;
        }
    }

    private static final class ScoredDoc {
        private final ChunkDoc doc;
        private final double score;

        private ScoredDoc(ChunkDoc doc, double score) {
            this.doc = doc;
            this.score = score;
        }
    }

    /** 识别问题意图。 */
    public static Intent detectIntent(String question) {
        if (question == null) {
            return Intent.GENERAL;
        }
        String q = question.toLowerCase(Locale.ROOT);
        if (q.contains("书") || q.contains("书单") || q.contains("书目") || q.contains("读过")
                || q.contains("推荐了哪") || q.contains("book")) {
            return Intent.BOOKS;
        }
        if (q.contains("链接") || q.contains("网址") || q.contains("url") || q.contains("参考地址")) {
            return Intent.LINKS;
        }
        if (q.contains("观点") || q.contains("看法") || q.contains("怎么看") || q.contains("态度")
                || q.contains("认为") || q.contains("评价") || q.contains("opinion")) {
            return Intent.OPINION;
        }
        if (q.contains("人物") || q.contains("谁") || q.contains("名字") || q.contains("作者是谁")
                || q.contains("who")) {
            return Intent.PERSONS;
        }
        if (q.contains("章节") || q.contains("结构") || q.contains("分几部分") || q.contains("目录")) {
            return Intent.CHAPTERS;
        }
        if (q.contains("总结") || q.contains("摘要") || q.contains("讲了什么") || q.contains("主要内容")
                || q.contains("概括") || q.contains("summary")) {
            return Intent.SUMMARY;
        }
        return Intent.GENERAL;
    }

    /**
     * 回答用户问题。
     *
     * @param question      用户问题
     * @param docs          本地转写分块（单期或全库）
     * @param scopeEpisodeId 0 表示全库，&gt;0 表示单期
     */
    public static AnswerResult answer(String question, List<ChunkDoc> docs, long scopeEpisodeId) {
        String safeQuestion = question == null ? "" : question.trim();
        if (docs == null || docs.isEmpty() || safeQuestion.isEmpty()) {
            return noEvidence(safeQuestion, "本地播客库还没有可用的转写索引。请先导入 SRT/VTT 转写或抓取远程字幕。",
                    scopeEpisodeId);
        }
        Intent intent = detectIntent(safeQuestion);
        List<ScoredDoc> ranked = rank(question, docs, intent, scopeEpisodeId);
        if (ranked.isEmpty() || ranked.get(0).score < MIN_SCORE) {
            return noEvidence(safeQuestion,
                    "本地转写中未找到与这个问题相关的内容。可以换一个关键词，或确认该期已导入转写文本。",
                    scopeEpisodeId);
        }
        switch (intent) {
            case BOOKS:
                return answerBooks(safeQuestion, ranked, scopeEpisodeId);
            case PERSONS:
                return answerPersons(safeQuestion, ranked, scopeEpisodeId);
            case LINKS:
                return answerLinks(safeQuestion, ranked, scopeEpisodeId);
            case OPINION:
                return answerOpinion(safeQuestion, ranked, scopeEpisodeId);
            case SUMMARY:
                return answerSummary(safeQuestion, ranked, scopeEpisodeId);
            case CHAPTERS:
                return answerChapters(safeQuestion, ranked, scopeEpisodeId);
            default:
                return answerExtractive(safeQuestion, ranked, scopeEpisodeId, false);
        }
    }

    /** BM25 + 短语/实体加权排序，并按单期或全库做多样性截取。 */
    static List<ScoredDoc> rank(String question, List<ChunkDoc> docs, Intent intent, long scopeEpisodeId) {
        List<String> queryTokens = new ArrayList<>(TextTokenizer.uniqueTokens(question));
        List<String> queryPhrases = TextTokenizer.questionKeywords(question);
        Map<String, Integer> docLengths = new HashMap<>();
        Map<String, Map<String, Integer>> docTerms = new HashMap<>();
        Map<String, Integer> documentFrequency = new HashMap<>();
        int totalLength = 0;

        for (ChunkDoc doc : docs) {
            String key = keyOf(doc);
            List<String> tokens = TextTokenizer.tokenize(doc.getChunk().getText());
            Map<String, Integer> tf = new HashMap<>();
            for (String token : tokens) {
                tf.merge(token, 1, Integer::sum);
            }
            docTerms.put(key, tf);
            docLengths.put(key, tokens.size());
            totalLength += tokens.size();
            for (String term : queryTokens) {
                if (tf.containsKey(term)) {
                    documentFrequency.merge(term, 1, Integer::sum);
                }
            }
        }
        if (totalLength == 0 || docLengths.values().stream().allMatch(length -> length == 0)) {
            return Collections.emptyList();
        }
        double avgLength = totalLength / (double) docs.size();
        int totalDocs = docs.size();

        List<ScoredDoc> scored = new ArrayList<>();
        for (ChunkDoc doc : docs) {
            String key = keyOf(doc);
            Map<String, Integer> tf = docTerms.get(key);
            int length = docLengths.getOrDefault(key, 0);
            double score = 0.0d;
            Set<String> seenTerms = new HashSet<>();
            for (String term : queryTokens) {
                if (!seenTerms.add(term)) {
                    continue;
                }
                int count = tf.getOrDefault(term, 0);
                if (count == 0) {
                    continue;
                }
                int df = documentFrequency.getOrDefault(term, 0);
                double idf = Math.log(1.0d + (totalDocs - df + 0.5d) / (df + 0.5d));
                score += idf * (count * (K1 + 1.0d))
                        / (count + K1 * (1.0d - B + B * length / Math.max(1.0d, avgLength)));
            }
            String text = doc.getChunk().getText();
            for (String phrase : queryPhrases) {
                if (text.contains(phrase)) {
                    score += phrase.length() >= 3 ? 1.8d : 0.9d;
                }
            }
            score += intentBonus(text, intent);
            if (score > 0.0d) {
                scored.add(new ScoredDoc(doc, score));
            }
        }
        scored.sort((left, right) -> Double.compare(right.score, left.score));

        if (scopeEpisodeId > 0L) {
            return trim(scored, 5, Integer.MAX_VALUE);
        }
        return trim(scored, 8, 2);
    }

    private static double intentBonus(String text, Intent intent) {
        switch (intent) {
            case BOOKS:
                return (text.contains("《") ? 3.0d : 0.0d) + (text.contains("书") ? 0.6d : 0.0d);
            case LINKS:
                return text.contains("http://") || text.contains("https://") ? 3.0d : 0.0d;
            case PERSONS:
                return OPINION_PATTERN.matcher(text).find() ? 1.0d : 0.0d;
            case OPINION:
                return OPINION_PATTERN.matcher(text).find() ? 2.0d : 0.0d;
            default:
                return 0.0d;
        }
    }

    private static List<ScoredDoc> trim(List<ScoredDoc> ranked, int maxTotal, int maxPerEpisode) {
        List<ScoredDoc> result = new ArrayList<>();
        Map<Long, Integer> perEpisode = new HashMap<>();
        for (ScoredDoc item : ranked) {
            long episodeId = item.doc.getChunk().getEpisodeId();
            int used = perEpisode.getOrDefault(episodeId, 0);
            if (used >= maxPerEpisode) {
                continue;
            }
            result.add(item);
            perEpisode.put(episodeId, used + 1);
            if (result.size() >= maxTotal) {
                break;
            }
        }
        return result;
    }

    private static String keyOf(ChunkDoc doc) {
        return doc.getChunk().getEpisodeId() + ":" + doc.getChunk().getStartMs() + ":"
                + doc.getChunk().getEndMs();
    }

    private static AnswerResult answerBooks(String question, List<ScoredDoc> ranked, long scope) {
        Map<String, AnswerCitation> books = new LinkedHashMap<>();
        for (ScoredDoc item : timeOrdered(ranked)) {
            TranscriptChunk chunk = item.doc.getChunk();
            Matcher matcher = BOOK_PATTERN.matcher(chunk.getText());
            while (matcher.find()) {
                String book = matcher.group(1).trim();
                if (!book.isEmpty() && !books.containsKey(book)) {
                    long startMs = estimateTime(chunk, matcher.start());
                    String excerpt = excerptAround(chunk.getText(), matcher.start());
                    books.put(book, new AnswerCitation(chunk.getEpisodeId(), item.doc.getEpisodeTitle(),
                            item.doc.getFeedTitle(), startMs, chunk.getEndMs(), excerpt, item.score));
                }
            }
        }
        if (books.isEmpty()) {
            return answerExtractive(question, ranked, scope, false);
        }
        StringBuilder builder = new StringBuilder(scope > 0L ? "本期转写中提到的书：" : "本地转写中提到的书：");
        int index = 0;
        for (String book : books.keySet()) {
            if (index++ > 0) {
                builder.append("、");
            }
            builder.append("《").append(book).append("》")
                    .append("（").append(EntityExtractor.formatTime(books.get(book).getStartMs())).append("）");
        }
        return new AnswerResult(question, builder.toString(), new ArrayList<>(books.values()), true, scope);
    }

    private static AnswerResult answerPersons(String question, List<ScoredDoc> ranked, long scope) {
        List<TranscriptChunk> chunks = new ArrayList<>();
        for (ScoredDoc item : timeOrdered(ranked)) {
            chunks.add(item.doc.getChunk());
        }
        Map<String, Long> persons = EntityExtractor.extractPersonsFromChunks(chunks);
        if (persons.isEmpty()) {
            return answerExtractive(question, ranked, scope, false);
        }
        List<AnswerCitation> citations = new ArrayList<>();
        StringBuilder builder = new StringBuilder(scope > 0L ? "本期转写中提到的人物：" : "本地转写中提到的人物：");
        int index = 0;
        for (Map.Entry<String, Long> entry : persons.entrySet()) {
            if (index++ > 0) {
                builder.append("、");
            }
            builder.append(entry.getKey())
                    .append("（").append(EntityExtractor.formatTime(entry.getValue())).append("）");
            ScoredDoc match = findDocAt(ranked, entry.getValue());
            citations.add(new AnswerCitation(match.doc.getChunk().getEpisodeId(),
                    match.doc.getEpisodeTitle(), match.doc.getFeedTitle(), entry.getValue(),
                    match.doc.getChunk().getEndMs(), "提到 " + entry.getKey(), match.score));
        }
        return new AnswerResult(question, builder.toString(), citations, true, scope);
    }

    private static AnswerResult answerLinks(String question, List<ScoredDoc> ranked, long scope) {
        List<AnswerCitation> citations = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        StringBuilder builder = new StringBuilder(scope > 0L ? "本期转写中提到的链接：" : "本地转写中提到的链接：");
        int index = 0;
        for (ScoredDoc item : timeOrdered(ranked)) {
            for (KnowledgeLink link : EntityExtractor.extractLinksFromChunks(
                    Collections.singletonList(item.doc.getChunk()))) {
                if (!seen.add(link.getUrl())) {
                    continue;
                }
                if (index++ > 0) {
                    builder.append("\n");
                }
                builder.append(link.getUrl())
                        .append("（").append(EntityExtractor.formatTime(link.getStartMs())).append("）");
                citations.add(new AnswerCitation(item.doc.getChunk().getEpisodeId(),
                        item.doc.getEpisodeTitle(), item.doc.getFeedTitle(), link.getStartMs(),
                        item.doc.getChunk().getEndMs(), link.getUrl(), item.score));
            }
        }
        if (citations.isEmpty()) {
            return answerExtractive(question, ranked, scope, false);
        }
        return new AnswerResult(question, builder.toString(), citations, true, scope);
    }

    private static AnswerResult answerOpinion(String question, List<ScoredDoc> ranked, long scope) {
        return answerExtractive(question, ranked, scope, true);
    }

    private static AnswerResult answerSummary(String question, List<ScoredDoc> ranked, long scope) {
        if (scope > 0L) {
            KnowledgeCard card = ranked.get(0).doc.getCard();
            if (card != null && !card.getSummary().isEmpty()) {
                List<AnswerCitation> citations = new ArrayList<>();
                for (ScoredDoc item : timeOrdered(ranked).subList(0, Math.min(2, ranked.size()))) {
                    TranscriptChunk chunk = item.doc.getChunk();
                    citations.add(new AnswerCitation(chunk.getEpisodeId(), item.doc.getEpisodeTitle(),
                            item.doc.getFeedTitle(), chunk.getStartMs(), chunk.getEndMs(),
                            firstSentence(chunk.getText()), item.score));
                }
                return new AnswerResult(question, card.getSummary(), citations, true, scope);
            }
        }
        return answerExtractive(question, ranked, scope, false);
    }

    private static AnswerResult answerChapters(String question, List<ScoredDoc> ranked, long scope) {
        if (scope > 0L) {
            KnowledgeCard card = ranked.get(0).doc.getCard();
            if (card != null && !card.getChapters().isEmpty()) {
                List<AnswerCitation> citations = new ArrayList<>();
                StringBuilder builder = new StringBuilder("本期自动章节：\n");
                int index = 0;
                for (KnowledgeChapter chapter : card.getChapters()) {
                    if (index++ > 0) {
                        builder.append("\n");
                    }
                    builder.append(index).append(". ").append(chapter.getTitle())
                            .append("（").append(EntityExtractor.formatTime(chapter.getStartMs())).append("）");
                    citations.add(new AnswerCitation(card.getEpisodeId(), card.getEpisodeTitle(),
                            card.getFeedTitle(), chapter.getStartMs(), chapter.getEndMs(),
                            chapter.getTitle(), 1.0d));
                }
                return new AnswerResult(question, builder.toString(), citations, true, scope);
            }
        }
        return answerExtractive(question, ranked, scope, false);
    }

    /** 从高相关分块中抽取代表性句子，按播放时间顺序给出证据引用。 */
    private static AnswerResult answerExtractive(String question, List<ScoredDoc> ranked,
                                                 long scope, boolean preferOpinion) {
        List<String> queryTerms = TextTokenizer.questionKeywords(question);
        List<SentenceHit> hits = new ArrayList<>();
        for (ScoredDoc item : ranked) {
            TranscriptChunk chunk = item.doc.getChunk();
            for (String sentence : ExtractiveSummarizer.splitSentences(chunk.getText())) {
                double score = item.score * 0.5d;
                if (preferOpinion) {
                    score += ExtractiveSummarizer.opinionScore(sentence) * 2.0d;
                }
                for (String term : queryTerms) {
                    if (sentence.contains(term)) {
                        score += 1.5d;
                    }
                }
                if (score <= 0.0d) {
                    continue;
                }
                int position = chunk.getText().indexOf(sentence);
                long startMs = position >= 0 ? estimateTime(chunk, position) : chunk.getStartMs();
                hits.add(new SentenceHit(item, sentence, startMs, score));
            }
        }
        if (hits.isEmpty()) {
            return noEvidence(question, "本地转写中未找到足够相关内容，请尝试更具体的关键词。", scope);
        }
        hits.sort((left, right) -> Double.compare(right.score, left.score));
        List<SentenceHit> selected = new ArrayList<>();
        Set<String> seenSentences = new HashSet<>();
        for (SentenceHit hit : hits) {
            if (seenSentences.add(hit.sentence)) {
                selected.add(hit);
            }
            if (selected.size() >= 3) {
                break;
            }
        }
        selected.sort(Comparator.comparingLong(hit -> hit.startMs));
        StringBuilder answer = new StringBuilder(preferOpinion ? "根据转写，相关观点如下：\n" : "");
        List<AnswerCitation> citations = new ArrayList<>();
        for (int i = 0; i < selected.size(); i++) {
            SentenceHit hit = selected.get(i);
            if (preferOpinion) {
                answer.append(i + 1).append(". ");
            }
            String excerpt = truncate(hit.sentence, MAX_EXCERPT_CHARS);
            if (i > 0 && !preferOpinion) {
                answer.append("\n");
            }
            answer.append(excerpt);
            TranscriptChunk chunk = hit.item.doc.getChunk();
            citations.add(new AnswerCitation(chunk.getEpisodeId(), hit.item.doc.getEpisodeTitle(),
                    hit.item.doc.getFeedTitle(), hit.startMs, chunk.getEndMs(), excerpt, hit.score));
        }
        return new AnswerResult(question, answer.toString(), citations, true, scope);
    }

    /** 按句内字符位置估算句首时间，比整块起始时间更精确。 */
    private static long estimateTime(TranscriptChunk chunk, int offsetInChunk) {
        if (chunk.getEndMs() <= chunk.getStartMs() || chunk.getText().isEmpty()) {
            return chunk.getStartMs();
        }
        double ratio = Math.max(0.0d, Math.min(1.0d, offsetInChunk / (double) chunk.getText().length()));
        return chunk.getStartMs() + (long) ((chunk.getEndMs() - chunk.getStartMs()) * ratio);
    }

    private static String excerptAround(String text, int offset) {
        int start = Math.max(0, offset - 30);
        int end = Math.min(text.length(), offset + MAX_EXCERPT_CHARS);
        String excerpt = text.substring(start, end).trim();
        return truncate(start > 0 ? "…" + excerpt : excerpt, MAX_EXCERPT_CHARS + 1);
    }

    private static String firstSentence(String text) {
        List<String> sentences = ExtractiveSummarizer.splitSentences(text);
        String value = sentences.isEmpty() ? text : sentences.get(0);
        return truncate(value, MAX_EXCERPT_CHARS);
    }

    private static String truncate(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxChars ? text : text.substring(0, maxChars) + "…";
    }

    private static List<ScoredDoc> timeOrdered(List<ScoredDoc> ranked) {
        List<ScoredDoc> ordered = new ArrayList<>(ranked);
        ordered.sort(Comparator.comparingLong((ScoredDoc item) -> item.doc.getChunk().getStartMs())
                .thenComparingLong(item -> item.doc.getChunk().getEpisodeId()));
        return ordered;
    }

    private static ScoredDoc findDocAt(List<ScoredDoc> ranked, long startMs) {
        ScoredDoc best = ranked.get(0);
        for (ScoredDoc item : ranked) {
            TranscriptChunk chunk = item.doc.getChunk();
            if (startMs >= chunk.getStartMs() && startMs <= chunk.getEndMs()) {
                return item;
            }
            if (Math.abs(chunk.getStartMs() - startMs) < Math.abs(best.doc.getChunk().getStartMs() - startMs)) {
                best = item;
            }
        }
        return best;
    }

    private static AnswerResult noEvidence(String question, String message, long scope) {
        return new AnswerResult(question, message, Collections.emptyList(), false, scope);
    }

    private static final class SentenceHit {
        private final ScoredDoc item;
        private final String sentence;
        private final long startMs;
        private final double score;

        private SentenceHit(ScoredDoc item, String sentence, long startMs, double score) {
            this.item = item;
            this.sentence = sentence;
            this.startMs = startMs;
            this.score = score;
        }
    }
}
