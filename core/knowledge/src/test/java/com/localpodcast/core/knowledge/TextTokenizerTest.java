package com.localpodcast.core.knowledge;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class TextTokenizerTest {

    @Test
    public void tokenizesChineseAndEnglishAndFiltersStopWords() {
        List<String> tokens = TextTokenizer.tokenize("远程办公 Remote Work 的 关键 是 团队信任");
        assertTrue(tokens.contains("远程"));
        assertTrue(tokens.contains("办公"));
        assertTrue(tokens.contains("远程办公"));
        assertTrue(tokens.contains("remote"));
        assertTrue(tokens.contains("work"));
        assertTrue(tokens.contains("团队"));
        assertFalse(tokens.contains("的"));
        assertFalse(tokens.contains("是"));
    }

    @Test
    public void contentWordsAndQuestionKeywordsDropQuestionWords() {
        List<String> words = TextTokenizer.contentWords("嘉宾对远程办公的观点是什么？");
        assertTrue(words.contains("远程办公") || words.contains("远程"));
        List<String> keywords = TextTokenizer.questionKeywords("这期讲了哪些书？");
        assertTrue(keywords.contains("这期") || keywords.contains("书"));
        assertFalse(keywords.contains("哪些"));
    }
}
