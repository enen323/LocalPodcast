package com.localpodcast.core.knowledge;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 基于 TextRank 的抽取式摘要：从转写原文中挑选最具代表性的句子，不生成原文之外的内容。
 */
public final class ExtractiveSummarizer {

    private static final Pattern SENTENCE_SPLIT = Pattern.compile("[^。！？!?；;\\n]+[。！？!?；;]?");
    private static final Pattern OPINION_CUE = Pattern.compile(
            "认为|觉得|观点|看法|主张|建议|应该|支持|反对|事实是|我觉|其实");
    private static final int MAX_SENTENCE_CHARS = 120;

    private ExtractiveSummarizer() {
    }

    /** 切分句子，过滤过短与空白片段。 */
    public static List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            return sentences;
        }
        Matcher matcher = SENTENCE_SPLIT.matcher(text.replace('\r', '\n'));
        while (matcher.find()) {
            String sentence = matcher.group().trim();
            if (sentence.length() >= 6) {
                sentences.add(sentence);
            }
        }
        return sentences;
    }

    /**
     * 生成摘要：返回按原文顺序排列的 top {@code maxSentences} 句。
     */
    public static String summarize(String text, int maxSentences) {
        List<String> sentences = splitSentences(text);
        if (sentences.isEmpty()) {
            return "";
        }
        if (sentences.size() <= maxSentences) {
            return join(sentences);
        }
        double[] scores = rankSentences(sentences);
        Integer[] indices = new Integer[sentences.size()];
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i;
        }
        Arrays.sort(indices, Comparator.comparingDouble((Integer i) -> scores[i]).reversed());
        int take = Math.min(maxSentences, sentences.size());
        List<String> selected = new ArrayList<>();
        for (int i = 0; i < take; i++) {
            selected.add(sentences.get(indices[i]));
        }
        selected.sort(Comparator.comparingInt(sentences::indexOf));
        return join(selected);
    }

    /** 取最具代表性的一句话（用于章节摘要）。 */
    public static String summarizeOne(String text) {
        return summarize(text, 1);
    }

    /** 按 TextRank 得分返回每句权重（下标与 {@link #splitSentences} 一致）。 */
    public static double[] rankSentences(List<String> sentences) {
        int size = sentences.size();
        double[] scores = new double[size];
        if (size == 0) {
            return scores;
        }
        List<Set<String>> tokenSets = new ArrayList<>(size);
        for (String sentence : sentences) {
            tokenSets.add(TextTokenizer.uniqueTokens(sentence));
        }
        double[][] similarity = new double[size][size];
        double[] sumSimilarity = new double[size];
        for (int i = 0; i < size; i++) {
            scores[i] = 1.0d;
            for (int j = 0; j < size; j++) {
                if (i == j) {
                    continue;
                }
                double sim = similarity(tokenSets.get(i), tokenSets.get(j));
                similarity[i][j] = sim;
                sumSimilarity[j] += sim;
            }
        }
        for (int iteration = 0; iteration < 12; iteration++) {
            double[] next = new double[size];
            for (int i = 0; i < size; i++) {
                double accumulated = 0.0d;
                for (int j = 0; j < size; j++) {
                    if (i != j && sumSimilarity[j] > 0.0d) {
                        accumulated += similarity[i][j] / sumSimilarity[j] * scores[j];
                    }
                }
                next[i] = 0.15d + 0.85d * accumulated;
            }
            scores = next;
        }
        // 位置与信息密度微调：开头句、含书名/数字/英文专名的句子略微加权。
        for (int i = 0; i < size; i++) {
            String sentence = sentences.get(i);
            if (i == 0) {
                scores[i] *= 1.15d;
            } else if (i == size - 1) {
                scores[i] *= 1.05d;
            }
            if (sentence.contains("《") || OPINION_CUE.matcher(sentence).find()) {
                scores[i] *= 1.12d;
            }
        }
        return scores;
    }

    /** 观点句加权打分（供问答意图使用）。 */
    public static double opinionScore(String sentence) {
        double score = 0.0d;
        if (OPINION_CUE.matcher(sentence).find()) {
            score += 2.0d;
        }
        if (sentence.contains("我") || sentence.contains("我们")) {
            score += 0.4d;
        }
        score += Math.min(1.0d, TextTokenizer.uniqueTokens(sentence).size() / 20.0d);
        return score;
    }

    private static double similarity(Set<String> left, Set<String> right) {
        if (left.isEmpty() || right.isEmpty()) {
            return 0.0d;
        }
        int overlap = 0;
        for (String token : left) {
            if (right.contains(token)) {
                overlap++;
            }
        }
        if (overlap == 0) {
            return 0.0d;
        }
        double denominator = Math.log(left.size() + 1.0d) + Math.log(right.size() + 1.0d) + 1.0d;
        return overlap / denominator;
    }

    private static String join(List<String> sentences) {
        StringBuilder builder = new StringBuilder();
        for (String sentence : sentences) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(sentence.length() > MAX_SENTENCE_CHARS
                    ? sentence.substring(0, MAX_SENTENCE_CHARS) : sentence);
        }
        return builder.toString().trim();
    }

}
