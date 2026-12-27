package com.localpodcast.core.knowledge;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 中英文混合分词与可读词提取（纯 Java，离线运行）。
 *
 * <p>中文采用 2-gram 加短连续短语的方案，兼顾召回与零依赖；英文按词边界切分并小写化。
 * 命中停用词的词项会被过滤，避免"的/了/what"等高频虚词干扰检索与关键词排序。
 */
public final class TextTokenizer {

    private static final Set<String> ZH_STOP_WORDS = new HashSet<>(Arrays.asList(
            "的", "了", "和", "与", "在", "是", "有", "就", "都", "也", "而", "及", "等", "这", "那",
            "个", "我们", "你们", "他们", "这个", "那个", "这些", "那些", "什么", "怎么", "如何",
            "哪些", "为什么", "可以", "是不是", "一下", "一个", "一些", "因为", "所以", "但是",
            "如果", "然后", "还有", "就是", "这里", "那里", "今天", "现在", "其实", "已经",
            "关于", "对于", "通过", "以及", "或者", "不是", "没有", "这样", "那样",
            "知道", "觉得", "认为", "说", "讲", "聊", "嗯", "啊", "吧", "呢", "吗", "呀",
            "这期", "本期", "节目", "播客", "大家", "嘉宾", "主持", "主持人", "听众", "朋友",
            "欢迎", "收听", "感谢", "再见", "下期", "本期节目", "欢迎收听", "感谢收听", "聊聊",
            "谈到", "说到", "最后", "更多", "官网", "他说", "她说", "他还", "她还"));

    private static final Set<String> EN_STOP_WORDS = new HashSet<>(Arrays.asList(
            "a", "an", "the", "and", "or", "but", "if", "of", "to", "in", "on", "at", "for",
            "with", "by", "from", "is", "are", "was", "were", "be", "been", "being", "have",
            "has", "had", "do", "does", "did", "it", "its", "this", "that", "these", "those",
            "we", "you", "they", "he", "she", "i", "me", "my", "our", "your", "their", "what",
            "which", "who", "how", "why", "when", "where", "can", "could", "should", "would",
            "will", "just", "so", "as", "not", "no", "yes", "about", "into", "than", "then"));

    /** 疑问词与话题前缀：用于清洗问题关键词与短语。 */
    private static final String[] PHRASE_PREFIXES = {
            "这期", "本期", "哪些", "什么", "如何", "怎么", "为什么", "有没有", "是否",
            "多少", "关于", "对于", "通过", "以及", "一下", "一个", "可以", "请", "问"
    };

    private static final java.util.regex.Pattern URL_PATTERN =
            java.util.regex.Pattern.compile("https?://[^\\s<>\"'）)】\\]]+");

    /** 中文虚词：用于把连续汉字串切成可读短语。 */
    private static final char[] ZH_SPLITTERS = {
            '的', '了', '和', '与', '在', '是', '有', '就', '都', '也', '而', '及', '等', '这', '那',
            '把', '被', '给', '对', '从', '到', '但', '并', '或', '向', '让', '使',
            '吗', '呢', '吧', '啊', '嗯', '呀', '着', '过', '地', '得',
            '我', '你', '他', '她', '它', '们', '说', '还', '又', '很', '太', '更', '最',
            '不', '没', '要', '会', '能', '可', '让', '使', '为', '以', '只', '才', '再',
            '先', '已', '将', '却', '比', '咱', '您'
    };

    /** 关键词短语里不应出现的虚词字符，避免切出"他说/听本"这类跨词碎片。 */
    private static final String FUNCTION_CHARS = "的了是在和与也就都还很太更最不要会能可让使为以这那它他她我们您你";

    private TextTokenizer() {
    }

    /**
     * 分词用于检索（同一词可多次出现，供 BM25 统计词频）。
     */
    public static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return tokens;
        }
        String lower = stripUrls(text).toLowerCase(Locale.ROOT);
        int length = lower.length();
        int i = 0;
        while (i < length) {
            int codePoint = lower.codePointAt(i);
            int charCount = Character.charCount(codePoint);
            if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN) {
                int start = i;
                while (i < length
                        && Character.UnicodeScript.of(lower.codePointAt(i)) == Character.UnicodeScript.HAN) {
                    i += Character.charCount(lower.codePointAt(i));
                }
                addHanTokens(lower.substring(start, i), tokens);
            } else if (isAsciiWordChar((char) codePoint)) {
                int start = i;
                while (i < length && isAsciiWordChar(lower.charAt(i))) {
                    i++;
                }
                String word = lower.substring(start, i);
                if (word.length() >= 2 && !EN_STOP_WORDS.contains(word)) {
                    tokens.add(word);
                }
            } else {
                i += charCount;
            }
        }
        return tokens;
    }

    /** 去重词项集合（用于相似度与 IDF 文档频率统计）。 */
    public static Set<String> uniqueTokens(String text) {
        return new LinkedHashSet<>(tokenize(text));
    }

    /**
     * 提取可读的关键词候选（中文 2–6 字短语与英文单词），按出现顺序去重。
     */
    public static List<String> contentWords(String text) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        Set<String> seen = new HashSet<>();
        String body = stripUrls(text);
        java.util.regex.Matcher english = java.util.regex.Pattern
                .compile("[A-Za-z][A-Za-z0-9-]{1,}").matcher(body);
        while (english.find()) {
            String word = english.group().toLowerCase(Locale.ROOT);
            if (!EN_STOP_WORDS.contains(word) && seen.add(word)) {
                result.add(word);
            }
        }
        java.util.regex.Matcher han = java.util.regex.Pattern.compile("[\\u3400-\\u9fff]{2,}").matcher(body);
        while (han.find()) {
            String run = trimStopAffixes(han.group());
            int start = 0;
            for (int i = 0; i <= run.length(); i++) {
                if (i == run.length() || isSplitter(run.charAt(i))) {
                    if (i - start >= 2) {
                        String phrase = stripTopicPrefix(run.substring(start, i));
                        if (phrase.length() >= 2 && phrase.length() <= 6
                                && !ZH_STOP_WORDS.contains(phrase) && !hasFunctionChar(phrase)
                                && seen.add(phrase)) {
                            result.add(phrase);
                        } else if (i - start > 6) {
                            // 长句按 2-gram 提供候选，稍后由 TF-IDF 挑选高信息量短语。
                            for (int j = start; j + 2 <= i; j++) {
                                String gram = run.substring(j, j + 2);
                                if (!ZH_STOP_WORDS.contains(gram) && !hasFunctionChar(gram)
                                        && seen.add(gram)) {
                                    result.add(gram);
                                }
                            }
                        }
                    }
                    start = i + 1;
                }
            }
        }
        return result;
    }

    /** 问题中的关键词：去掉提问词后保留实词（允许"书"这类单字实词）。 */
    public static List<String> questionKeywords(String question) {
        List<String> words = new ArrayList<>();
        if (question == null) {
            return words;
        }
        Set<String> seen = new HashSet<>();
        for (String word : contentWords(question)) {
            String cleaned = stripQuestionPrefix(word);
            if (cleaned.length() >= 1 && !ZH_STOP_WORDS.contains(cleaned)
                    && !EN_STOP_WORDS.contains(cleaned) && !isQuestionWord(cleaned)
                    && seen.add(cleaned)) {
                words.add(cleaned);
            }
        }
        return words;
    }

    private static String stripTopicPrefix(String phrase) {
        for (String prefix : new String[]{"关于", "对于", "通过", "以及"}) {
            if (phrase.startsWith(prefix) && phrase.length() - prefix.length() >= 2) {
                return phrase.substring(prefix.length());
            }
        }
        return phrase;
    }

    private static String stripQuestionPrefix(String word) {
        for (String prefix : PHRASE_PREFIXES) {
            if (word.startsWith(prefix) && word.length() > prefix.length()) {
                return word.substring(prefix.length());
            }
        }
        return word;
    }

    private static String stripUrls(String text) {
        return URL_PATTERN.matcher(text).replaceAll(" ");
    }

    private static boolean isQuestionWord(String word) {
        return word.contains("什么") || word.contains("哪些") || word.contains("如何")
                || word.contains("怎么") || word.contains("为什么") || word.contains("有没有")
                || word.contains("多少") || word.contains("是否") || word.equals("question")
                || word.equals("what") || word.equals("which") || word.equals("how")
                || word.equals("why") || word.equals("who");
    }

    /** 为一个连续汉字串添加 2-gram 与（长度适中时的）完整短语词项。 */
    private static void addHanTokens(String run, List<String> tokens) {
        if (run.length() < 2) {
            return;
        }
        if (run.length() <= 6 && !ZH_STOP_WORDS.contains(run)) {
            tokens.add(run);
        }
        for (int i = 0; i + 2 <= run.length(); i++) {
            String gram = run.substring(i, i + 2);
            if (!ZH_STOP_WORDS.contains(gram)) {
                tokens.add(gram);
            }
        }
    }

    private static boolean isAsciiWordChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
    }

    /** 去掉连续汉字串首尾的停用词，避免"欢迎收听本期节目"这类客套话切出跨界碎片。 */
    private static String trimStopAffixes(String run) {
        boolean changed = true;
        while (changed && run.length() >= 2) {
            changed = false;
            for (String stop : ZH_STOP_WORDS) {
                if (stop.length() < 2) {
                    continue;
                }
                if (run.startsWith(stop)) {
                    run = run.substring(stop.length());
                    changed = true;
                } else if (run.endsWith(stop)) {
                    run = run.substring(0, run.length() - stop.length());
                    changed = true;
                }
            }
        }
        return run;
    }

    private static boolean hasFunctionChar(String phrase) {
        for (int i = 0; i < phrase.length(); i++) {
            if (FUNCTION_CHARS.indexOf(phrase.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSplitter(char c) {
        for (char splitter : ZH_SPLITTERS) {
            if (c == splitter) {
                return true;
            }
        }
        return false;
    }
}
