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
        s.configure("KO", "EN-US", TranslateDirection.AUTO);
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
        assertNotNull(s.cached(s.prepare("안녕")));   // 지웠다가 다시 치면 기억에서 꺼낸다
        TranslateSession.Request third = s.prepare("안녕하세요");
        assertEquals(second.target, third.target);
        TranslateSession.Outcome o = s.accept(third, new Translator.Result("Hello", "KO"));
        assertNull(o.retry);
        assertEquals("Hello", o.text);
        assertEquals("Hello", s.shownText());
    }

    @Test
    public void trailingWhitespaceDoesNotResend() {
        TranslateSession s = session();
        TranslateSession.Request r = s.prepare("안녕");
        s.accept(r, new Translator.Result("Hi", "KO"));
        TranslateSession.Request spaced = s.prepare("안녕 ");
        assertTrue(s.isShown(spaced));
        assertEquals("Hi ", TranslateSession.output("안녕 ", s.shownText()));
        assertEquals("Hi\n", TranslateSession.output("안녕\n", "Hi"));
        assertEquals("", TranslateSession.output("   ", "Hi"));
    }

    @Test
    public void autoRetriesOnceWhenSourceWasTheTargetLanguage() {
        TranslateSession s = new TranslateSession();
        s.configure("DE", "EN-US", TranslateDirection.AUTO);
        TranslateSession.Request r = s.prepare("Good morning");
        assertEquals("EN-US", r.target);
        TranslateSession.Outcome o = s.accept(r, new Translator.Result("Good morning", "EN"));
        assertNotNull(o.retry);
        assertEquals("DE", o.retry.target);
        assertEquals("EN-US", o.retry.source);
        assertTrue(o.retry.retry);
        TranslateSession.Outcome done = s.accept(o.retry, new Translator.Result("Guten Morgen", "EN"));
        assertNull(done.retry);   // 다시 보낸 요청은 또 다시 보내지 않는다
        assertEquals("Guten Morgen", done.text);
        // 같은 글을 다시 치면 두 결과 모두 기억에 있다
        TranslateSession.Request again = s.prepare("Good morning ");
        Translator.Result cached = s.cached(again);
        assertNotNull(cached);
        TranslateSession.Outcome o2 = s.accept(again, cached);
        assertNotNull(s.cached(o2.retry));
    }

    @Test
    public void changingLanguagesInvalidatesShownTranslation() {
        TranslateSession s = session();
        TranslateSession.Request r = s.prepare("안녕");
        s.accept(r, new Translator.Result("Hi", "KO"));
        s.configure("KO", "JA", TranslateDirection.AUTO);
        TranslateSession.Request r2 = s.prepare("안녕");
        assertFalse(s.isShown(r2));
        assertEquals("JA", r2.target);
        assertNull(s.cached(r2));
    }

    @Test
    public void clearShownDropsInFlightRequests() {
        TranslateSession s = session();
        TranslateSession.Request r = s.prepare("안녕");
        s.clearShown();
        assertNull(s.accept(r, new Translator.Result("Hi", "KO")));
        assertNull(s.shownText());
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
        TranslateSession.Request r = s.prepare("하나");
        s.accept(r, new Translator.Result("One", "KO"));
        s.clearCache();
        TranslateSession.Request again = s.prepare("하나");
        assertNull(s.cached(again));
        assertFalse(s.isShown(again));
    }

    @Test
    public void cacheKeepsSameResultObject() {
        TranslateSession s = session();
        TranslateSession.Request r = s.prepare("하나");
        Translator.Result res = new Translator.Result("One", "KO");
        s.accept(r, res);
        assertSame(res, s.cached(s.prepare("하나")));
    }
}
