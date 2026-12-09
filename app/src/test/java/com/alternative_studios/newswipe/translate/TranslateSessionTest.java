package com.alternative_studios.newswipe.translate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TranslateSessionTest {

    private static TranslateSession session() {
        TranslateSession s = new TranslateSession();
        s.configure("EN-US");
        return s;
    }

    @Test
    public void blankTextNeedsNoRequest() {
        TranslateSession s = session();
        assertNull(s.prepare(""));
        assertNull(s.prepare("  \n"));
    }

    @Test
    public void staleResultsAreIgnoredButCached() {
        TranslateSession s = session();
        TranslateSession.Request first = s.prepare("안녕");
        TranslateSession.Request second = s.prepare("안녕하세요");
        assertFalse(s.isCurrent(first));
        assertNull(s.accept(first, new Translator.Result("Hi", "KO")));
        assertNotNull(s.cached(s.prepare("안녕")));   // 되돌렸다가 다시 번역하면 기억에서 꺼낸다
        TranslateSession.Request third = s.prepare("안녕하세요");
        assertEquals(second.target, third.target);
        assertEquals("Hello", s.accept(third, new Translator.Result("Hello", "KO")));
    }

    @Test
    public void trailingWhitespaceIsKeptAfterTranslation() {
        TranslateSession s = session();
        assertEquals("안녕", s.prepare("  안녕 ").text);
        assertEquals("Hi ", TranslateSession.output("안녕 ", "Hi"));
        assertEquals("Hi\n", TranslateSession.output("안녕\n", "Hi"));
        assertEquals("", TranslateSession.output("   ", "Hi"));
    }

    @Test
    public void requestGoesToTheChosenTargetWithoutSource() {
        TranslateSession s = session();
        TranslateSession.Request r = s.prepare("Good morning");
        assertEquals("EN-US", r.target);
        // 대상 언어로 쓴 글이어도 다시 보내지 않는다 (엔진이 준 그대로 넣는다)
        assertEquals("Good morning", s.accept(r, new Translator.Result("Good morning", "EN")));
    }

    @Test
    public void changingLanguagesChangesTheRequest() {
        TranslateSession s = session();
        TranslateSession.Request r = s.prepare("안녕");
        s.accept(r, new Translator.Result("Hi", "KO"));
        s.configure("JA");
        TranslateSession.Request r2 = s.prepare("안녕");
        assertEquals("JA", r2.target);
        assertNull(s.cached(r2));
    }

    @Test
    public void cancelDropsInFlightRequests() {
        TranslateSession s = session();
        TranslateSession.Request r = s.prepare("안녕");
        s.cancel();
        assertFalse(s.isCurrent(r));
        assertNull(s.accept(r, new Translator.Result("Hi", "KO")));
        assertNotNull(s.cached(s.prepare("안녕")));   // 결과는 기억해 둔다
    }

    @Test
    public void tooLongTextIsNotSent() {
        TranslateSession s = session();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i <= TranslateSession.MAX_CHARS; i++) b.append('가');
        assertTrue(TranslateSession.tooLong(s.prepare(b.toString())));
        assertFalse(TranslateSession.tooLong(s.prepare("가")));
    }

    @Test
    public void clearCacheForgetsOtherEnginesResults() {
        TranslateSession s = session();
        s.accept(s.prepare("하나"), new Translator.Result("One", "KO"));
        s.clearCache();
        assertNull(s.cached(s.prepare("하나")));
    }

    @Test
    public void cacheKeepsSameResultObject() {
        TranslateSession s = session();
        Translator.Result res = new Translator.Result("One", "KO");
        s.accept(s.prepare("하나"), res);
        assertSame(res, s.cached(s.prepare("하나")));
    }
}
