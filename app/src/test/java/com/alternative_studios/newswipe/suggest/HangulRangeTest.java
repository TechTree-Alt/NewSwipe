package com.alternative_studios.newswipe.suggest;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HangulRangeTest {
    @Test
    public void splitCandidatesMatchWholeWordsAcrossSyllableBoundaries() {
        String[] inputs = {"", "ㄱ", "ㅣ", "가", "각", "간", "갉", "고", "구", "그", "안너", "안녕", "a"};
        String[] words = {"", "가", "각", "가게", "가는", "갈게", "갉아", "과", "괴물", "그냥",
                "귀", "안녕", "안녕하세요", "a", "abc", "ㅣ"};
        for (String input : inputs) {
            HangulRange.Prefix prefix = new HangulRange.Prefix(input);
            for (String word : words) {
                for (int i = 0; i <= word.length(); i++) {
                    assertEquals(input + " / " + word + " @ " + i, HangulRange.startsWith(word, input),
                            prefix.accepts(word.substring(0, i), word.substring(i)));
                }
            }
        }
    }
}
