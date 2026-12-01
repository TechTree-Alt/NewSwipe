package com.alternative_studios.newswipe.translate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class TranslateDirectionTest {

    @Test
    public void detectsScripts() {
        assertEquals(TranslateDirection.HANGUL, TranslateDirection.script("안녕하세요"));
        assertEquals(TranslateDirection.HANGUL, TranslateDirection.script("ㄱ"));   // 조합 중인 자모
        assertEquals(TranslateDirection.LATIN, TranslateDirection.script("Hello, world!"));
        assertEquals(TranslateDirection.KANA, TranslateDirection.script("日本語を話します"));   // 한자가 많아도 가나가 있으면 일본어
        assertEquals(TranslateDirection.HAN, TranslateDirection.script("你好世界"));
        assertEquals(TranslateDirection.CYRILLIC, TranslateDirection.script("Привет"));
        assertEquals(TranslateDirection.NONE, TranslateDirection.script("123 !? 😀"));
        assertEquals(TranslateDirection.HANGUL, TranslateDirection.script("오늘 meeting 있어요"));   // 많은 쪽
    }

    @Test
    public void autoTranslatesTheirLanguageIntoMine() {
        assertEquals("EN-US", TranslateDirection.target("안녕하세요", "KO", "EN-US", TranslateDirection.AUTO));
        assertEquals("KO", TranslateDirection.target("Hello", "KO", "EN-US", TranslateDirection.AUTO));
        assertEquals("KO", TranslateDirection.target("こんにちは", "KO", "JA", TranslateDirection.AUTO));
        assertEquals("JA", TranslateDirection.target("안녕", "KO", "JA", TranslateDirection.AUTO));
        // 글자만으로 가릴 수 없으면 번역할 언어로 (감지 결과를 보고 다시 옮긴다)
        assertEquals("EN-US", TranslateDirection.target("Hallo", "DE", "EN-US", TranslateDirection.AUTO));
        assertEquals("EN-US", TranslateDirection.target("123", "KO", "EN-US", TranslateDirection.AUTO));
        // 한자만 쓴 글: 일본어와 중국어가 모두 쓰므로 번역할 언어로
        assertEquals("ZH-HANS", TranslateDirection.target("你好", "JA", "ZH-HANS", TranslateDirection.AUTO));
    }

    @Test
    public void fixedDirections() {
        assertEquals("EN-US", TranslateDirection.target("Hello", "KO", "EN-US", TranslateDirection.FORWARD));
        assertEquals("KO", TranslateDirection.target("안녕", "KO", "EN-US", TranslateDirection.REVERSE));
        assertNull(TranslateDirection.source("EN-US", "KO", "EN-US", TranslateDirection.AUTO));
        assertEquals("KO", TranslateDirection.source("EN-US", "KO", "EN-US", TranslateDirection.FORWARD));
        assertEquals("EN-US", TranslateDirection.source("KO", "KO", "EN-US", TranslateDirection.REVERSE));
    }

    @Test
    public void retriesWhenDetectedLanguageIsTheTarget() {
        assertEquals("DE", TranslateDirection.retryTarget("EN", "EN-US", "DE", "EN-US", TranslateDirection.AUTO));
        assertNull(TranslateDirection.retryTarget("DE", "EN-US", "DE", "EN-US", TranslateDirection.AUTO));
        assertNull(TranslateDirection.retryTarget("EN", "EN-US", "DE", "EN-US", TranslateDirection.FORWARD));
        assertNull(TranslateDirection.retryTarget("", "EN-US", "DE", "EN-US", TranslateDirection.AUTO));
        // 두 언어가 같은 말이면 다시 옮기지 않는다
        assertNull(TranslateDirection.retryTarget("EN", "EN-US", "EN-GB", "EN-US", TranslateDirection.AUTO));
    }

    @Test
    public void cyclesModesAndLabels() {
        assertEquals(TranslateDirection.FORWARD, TranslateDirection.next(TranslateDirection.AUTO));
        assertEquals(TranslateDirection.REVERSE, TranslateDirection.next(TranslateDirection.FORWARD));
        assertEquals(TranslateDirection.AUTO, TranslateDirection.next(TranslateDirection.REVERSE));
        assertEquals("KO ⇄ EN", TranslateDirection.label("KO", "EN-US", TranslateDirection.AUTO));
        assertEquals("KO → EN", TranslateDirection.label("KO", "EN-US", TranslateDirection.FORWARD));
        assertEquals("EN → KO", TranslateDirection.label("KO", "EN-US", TranslateDirection.REVERSE));
    }

    @Test
    public void languages() {
        assertEquals("EN", TranslateLanguages.base("EN-US"));
        assertEquals("ZH", TranslateLanguages.base("ZH-HANT"));
        assertEquals("KO", TranslateLanguages.base("ko"));
        assertEquals("영어 (미국)", TranslateLanguages.name("EN-US"));
        assertEquals("KO", TranslateLanguages.orDefault("XX", "KO"));
        assertEquals("JA", TranslateLanguages.orDefault("JA", "KO"));
        assertEquals("KO", TranslateLanguages.codes()[0]);
    }
}
