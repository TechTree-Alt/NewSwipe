package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/** 테마 코드(한 줄 글자): 되돌리기, 앞뒤 글·줄바꿈·띄어쓰기 견디기, 깨진 코드 알리기. */
public class ThemeCodeTest {
    private static final String JSON = "newswipe-shared-theme 1\nname=벚꽃 + 다크\ntheme_c_bg=-990228\ntheme_c_radius=12\n";

    @Test
    public void roundTrip() {
        String code = ThemeCode.encode(JSON);
        assertTrue(code.startsWith(ThemeCode.PREFIX));
        assertFalse(code.contains("\n"));
        assertFalse(code.contains("="));   // 채움 문자 없이
        assertEquals(JSON, ThemeCode.decode(code));
    }

    @Test
    public void toleratesSurroundingTextAndWrapping() {
        String code = ThemeCode.encode(JSON);
        String body = code.substring(ThemeCode.PREFIX.length());
        // 메신저가 줄을 바꿔 넣고 앞뒤에 다른 글을 붙였다.
        String wrapped = "NewSwipe 테마 '벚꽃'\n" + ThemeCode.PREFIX + body.substring(0, 10) + "\n " + body.substring(10)
                + "\n\n이거 써 봐!";
        assertEquals(JSON, ThemeCode.decode(wrapped));
    }

    @Test
    public void ignoresWordsAfterTheCode() {
        String code = ThemeCode.encode(JSON);
        assertEquals(JSON, ThemeCode.decode(code + "\nthanks a lot"));
        assertEquals(JSON, ThemeCode.decode(code + " abc"));
    }

    @Test
    public void readsStandardBase64Alphabet() {
        String code = ThemeCode.encode(JSON);
        String body = code.substring(ThemeCode.PREFIX.length());
        String std = ThemeCode.PREFIX + body.replace('-', '+').replace('_', '/');
        assertEquals(JSON, ThemeCode.decode(std));
    }

    @Test
    public void longTextAfterCodeIsCut() {
        // 코드 뒤에 아주 긴 글이 이어져도 (낱말 수가 많아도) 코드만 읽는다
        StringBuilder tail = new StringBuilder();
        for (int i = 0; i < 50_000; i++) tail.append(" word");
        assertEquals(JSON, ThemeCode.decode(ThemeCode.encode(JSON) + tail));
    }

    @Test
    public void noCodeIsNull() {
        assertNull(ThemeCode.decode("그냥 글"));
        assertNull(ThemeCode.decode(null));
    }

    @Test
    public void truncatedCodeIsReported() {
        String code = ThemeCode.encode(JSON);
        try {
            ThemeCode.decode(code.substring(0, code.length() - 12));
            fail("truncated code was accepted");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().length() > 0);
        }
    }

    @Test
    public void garbageIsReported() {
        try {
            ThemeCode.decode(ThemeCode.PREFIX + "abcdefghijklmnop");
            fail("garbage was accepted");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }
}
