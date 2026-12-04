package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/** 프리셋 코드(한 줄 글자): 되돌리기, 앞뒤 글·줄바꿈·띄어쓰기 견디기, 깨진 코드 알리기. */
public class PresetCodeTest {
    private static final String JSON = "{\"app\":\"newswipe-preset\",\"version\":1,\"name\":\"균형 배열 + 다크\","
            + "\"settings\":{\"key_radius\":{\"type\":\"int\",\"value\":12}}}";

    @Test
    public void roundTrip() {
        String code = PresetCode.encode(JSON);
        assertTrue(code.startsWith(PresetCode.PREFIX));
        assertFalse(code.contains("\n"));
        assertFalse(code.contains("="));   // 채움 문자 없이
        assertEquals(JSON, PresetCode.decode(code));
    }

    @Test
    public void toleratesSurroundingTextAndWrapping() {
        String code = PresetCode.encode(JSON);
        String body = code.substring(PresetCode.PREFIX.length());
        // 메신저가 줄을 바꿔 넣고 앞뒤에 다른 글을 붙였다.
        String wrapped = "NewSwipe 프리셋 '균형 배열'\n" + PresetCode.PREFIX + body.substring(0, 10) + "\n " + body.substring(10)
                + "\n\n이거 써 봐!";
        assertEquals(JSON, PresetCode.decode(wrapped));
    }

    @Test
    public void ignoresWordsAfterTheCode() {
        String code = PresetCode.encode(JSON);
        assertEquals(JSON, PresetCode.decode(code + "\nthanks a lot"));
        assertEquals(JSON, PresetCode.decode(code + " abc"));
    }

    @Test
    public void readsStandardBase64Alphabet() {
        String code = PresetCode.encode(JSON);
        String body = code.substring(PresetCode.PREFIX.length());
        String std = PresetCode.PREFIX + body.replace('-', '+').replace('_', '/');
        assertEquals(JSON, PresetCode.decode(std));
    }

    @Test
    public void noCodeIsNull() {
        assertNull(PresetCode.decode("그냥 글"));
        assertNull(PresetCode.decode(null));
        assertFalse(PresetCode.contains("{\"app\":\"newswipe-preset\"}"));
    }

    @Test
    public void truncatedCodeIsReported() {
        String code = PresetCode.encode(JSON);
        try {
            PresetCode.decode(code.substring(0, code.length() - 12));
            fail("truncated code was accepted");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().length() > 0);
        }
    }

    @Test
    public void garbageIsReported() {
        try {
            PresetCode.decode(PresetCode.PREFIX + "abcdefghijklmnop");
            fail("garbage was accepted");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }
}
