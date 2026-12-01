package com.alternative_studios.newswipe.online;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.alternative_studios.newswipe.translate.TranslateEngines;
import com.alternative_studios.newswipe.translate.Translator;

import org.junit.Test;

public class DeepLRequestsTest {

    @Test
    public void freeKeysUseFreeHost() {
        assertEquals("https://api-free.deepl.com", DeepLRequests.base("0123abcd-0000-1111-2222-333344445555:fx"));
        assertEquals("https://api.deepl.com", DeepLRequests.base("0123abcd-0000-1111-2222-333344445555"));
        assertTrue(DeepLRequests.isFreeKey(" abcdefgh:fx "));
    }

    @Test
    public void cleansPastedKeys() {
        assertEquals("abc-123:fx", DeepLRequests.clean("  abc-123:fx\n"));
        assertEquals("abc-123:fx", DeepLRequests.clean("DeepL-Auth-Key abc-123:fx"));
        assertEquals("abc-123:fx", DeepLRequests.clean("\"abc-123:fx\""));
        assertEquals("", DeepLRequests.clean(null));
    }

    @Test
    public void rejectsKeysThatCannotGoInAHeader() {
        assertTrue(DeepLRequests.isValidKey("0123abcd-0000-1111-2222-333344445555:fx"));
        assertFalse(DeepLRequests.isValidKey("abc def ghi"));
        assertFalse(DeepLRequests.isValidKey("abcdefgh\r\nX-Evil: 1"));
        assertFalse(DeepLRequests.isValidKey("키키키키키키키키"));
        assertFalse(DeepLRequests.isValidKey("short"));
        assertFalse(DeepLRequests.isValidKey(null));
    }

    @Test
    public void buildsJsonBody() {
        assertEquals("{\"text\":[\"안녕\"],\"target_lang\":\"EN-US\"}", DeepLRequests.translateBody("안녕", null, "EN-US"));
        assertEquals("{\"text\":[\"Hi\"],\"target_lang\":\"KO\",\"source_lang\":\"EN\"}",
                DeepLRequests.translateBody("Hi", "EN-US", "KO"));   // 원문 언어는 지역을 뗀다
        assertEquals("{\"text\":[\"你好\"],\"target_lang\":\"KO\",\"source_lang\":\"ZH\"}",
                DeepLRequests.translateBody("你好", "ZH-HANT", "KO"));
        assertEquals("{\"text\":[\"a\\\"b\\\\c\\nd\\te\\u0001\"],\"target_lang\":\"KO\"}",
                DeepLRequests.translateBody("a\"b\\c\nd\te\u0001", "", "KO"));
    }

    @Test
    public void mapsStatusCodes() {
        assertEquals(Translator.Failure.AUTH, DeepLRequests.failure(403).kind);
        assertEquals(Translator.Failure.AUTH, DeepLRequests.failure(401).kind);
        assertEquals(Translator.Failure.QUOTA, DeepLRequests.failure(456).kind);
        assertEquals(Translator.Failure.RATE, DeepLRequests.failure(429).kind);
        assertEquals(Translator.Failure.OTHER, DeepLRequests.failure(503).kind);
        assertEquals(Translator.Failure.OTHER, DeepLRequests.failure(418).kind);
        assertTrue(DeepLRequests.failure(418).getMessage().contains("418"));
        assertEquals(Translator.Failure.NETWORK, DeepLRequests.offline(new java.io.IOException()).kind);
    }

    @Test
    public void translatorNeedsAValidKey() {
        assertEquals(null, GitHubOnline.INSTANCE.translator(TranslateEngines.DEEPL, "", ""));
        assertEquals(null, GitHubOnline.INSTANCE.translator(TranslateEngines.DEEPL, "bad key here", ""));
        assertTrue(GitHubOnline.INSTANCE.translator(TranslateEngines.DEEPL, " 0123abcd-0000-1111:fx ", "") instanceof DeepL);
    }
}
