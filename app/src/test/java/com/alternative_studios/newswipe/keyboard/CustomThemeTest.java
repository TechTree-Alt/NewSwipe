package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 내 테마의 값: 범위 맞추기, 설정 값으로 오가기, 색 코드, 키 모양 바꾸기, 색 하나로 맞추기, 추천 스타일. */
public class CustomThemeTest {

    @Test
    public void valuesAreClampedAndColorsOpaque() {
        CustomTheme t = new CustomTheme(0x00112233, 0x80FFFFFF, 0, 0, 0, 0, 150, 9, -3, 5, false);
        assertEquals(0xFF112233, t.background);
        assertEquals(0xFFFFFFFF, t.key);
        assertEquals(100, t.keyAlpha);
        assertEquals(CustomTheme.MAX_BORDER_Q, t.borderQ);
        assertEquals(CustomTheme.MAX_BORDER, t.borderDp(), 0f);
        assertEquals(0, t.radiusDp);
        // 그림자는 0(없음)이거나 최소값 이상
        assertTrue(t.shadow == 0 || t.shadow >= CustomTheme.MIN_SHADOW_ON);
        assertEquals(0, CustomTheme.DEFAULT.withKeyAlpha(-10).keyAlpha);
        assertEquals(CustomTheme.MAX_RADIUS, CustomTheme.DEFAULT.withRadius(99).radiusDp);
        assertEquals(100, CustomTheme.DEFAULT.withShadow(500).shadow);
        assertEquals(0, CustomTheme.DEFAULT.withShadow(0).shadow);
    }

    @Test
    public void valuesRoundTrip() {
        for (CustomTheme.Starter s : CustomTheme.starters()) {
            Map<String, Object> v = s.theme.toValues();
            for (String k : v.keySet()) assertTrue(k, CustomTheme.isKey(k));
            assertEquals(s.en, s.theme, CustomTheme.fromValues(v));
        }
        CustomTheme t = CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_TEXT, 0xFF123456).withBold(true).withBorder(2).withKeyAlpha(35);
        assertEquals(t, CustomTheme.fromValues(t.toValues()));
        assertEquals(t.hashCode(), CustomTheme.fromValues(t.toValues()).hashCode());
    }

    @Test
    public void fromValuesIgnoresWrongTypesAndFillsDefaults() {
        Map<String, Object> m = new HashMap<>();
        m.put(CustomTheme.BACKGROUND, "not a color");
        m.put(CustomTheme.KEY, 0xFF102030);
        m.put(CustomTheme.RADIUS, 12L);   // Long도 읽는다 (JSON에서 온 값)
        m.put(CustomTheme.BOLD, 1);       // 타입이 다르면 기본값
        m.put("other_key", 5);
        CustomTheme t = CustomTheme.fromValues(m);
        assertEquals(CustomTheme.DEFAULT.background, t.background);
        assertEquals(0xFF102030, t.key);
        assertEquals(12, t.radiusDp);
        assertEquals(CustomTheme.DEFAULT.bold, t.bold);
        assertEquals(CustomTheme.DEFAULT, CustomTheme.fromValues(new HashMap<>()));
    }

    @Test
    public void isKey() {
        assertTrue(CustomTheme.isKey(CustomTheme.BACKGROUND));
        assertTrue(CustomTheme.isKey(CustomTheme.BOLD));
        assertFalse(CustomTheme.isKey("theme_custom"));
        assertFalse(CustomTheme.isKey("theme_mode"));
        assertFalse(CustomTheme.isKey(null));
    }

    @Test
    public void slots() {
        CustomTheme t = CustomTheme.DEFAULT;
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < CustomTheme.SLOTS; i++) {
            int c = 0xFF000000 | (i * 0x111111 + 0x010203);
            CustomTheme n = t.withColor(i, c);
            assertEquals(c, n.color(i));
            for (int j = 0; j < CustomTheme.SLOTS; j++) if (j != i) assertEquals(t.color(j), n.color(j));
            seen.add(CustomTheme.hex(n.color(i)));
        }
        assertEquals(CustomTheme.SLOTS, seen.size());
    }

    @Test
    public void hexParsing() {
        assertEquals(Integer.valueOf(0xFF1A2B3C), CustomTheme.parseHex("#1a2b3c"));
        assertEquals(Integer.valueOf(0xFF1A2B3C), CustomTheme.parseHex("1A2B3C"));
        assertEquals(Integer.valueOf(0xFFAABBCC), CustomTheme.parseHex("#abc"));
        assertEquals(Integer.valueOf(0xFFAABBCC), CustomTheme.parseHex(" abc "));
        assertNull(CustomTheme.parseHex("#12345"));
        assertNull(CustomTheme.parseHex("#GGGGGG"));
        assertNull(CustomTheme.parseHex(""));
        assertNull(CustomTheme.parseHex(null));
        assertEquals("#1A2B3C", CustomTheme.hex(0xFF1A2B3C));
        assertEquals("#1A2B3C", CustomTheme.hex(0x001A2B3C));
    }

    @Test
    public void hsvRoundTrip() {
        int[] colors = {0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFF2F62E8, 0xFFFFFFFF, 0xFF000000, 0xFF808080, 0xFFE91E63, 0xFF123456};
        for (int c : colors) {
            float[] hsv = CustomTheme.toHsv(c);
            int back = CustomTheme.fromHsv(hsv[0], hsv[1], hsv[2]);
            for (int shift = 0; shift <= 16; shift += 8) {
                int a = (c >> shift) & 0xFF, b = (back >> shift) & 0xFF;
                assertTrue(CustomTheme.hex(c) + " → " + CustomTheme.hex(back), Math.abs(a - b) <= 1);
            }
            assertEquals(0xFF, back >>> 24);
        }
    }

    @Test
    public void contrast() {
        assertEquals(21.0, CustomTheme.contrast(0xFF000000, 0xFFFFFFFF), 0.01);
        assertEquals(1.0, CustomTheme.contrast(0xFF2F62E8, 0xFF2F62E8), 0.0001);
        assertEquals(0xFFFFFFFF, CustomTheme.onColor(0xFF000000));
        assertNotEquals(0xFFFFFFFF, CustomTheme.onColor(0xFFFFFFFF));
        CustomTheme invisible = CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_TEXT, CustomTheme.DEFAULT.key);
        assertTrue(invisible.textContrast() < CustomTheme.LOW_CONTRAST);
        assertTrue(CustomTheme.DEFAULT.textContrast() >= CustomTheme.LOW_CONTRAST);
    }

    @Test
    public void styles() {
        CustomTheme t = CustomTheme.DEFAULT.withShadow(40);
        assertEquals(CustomTheme.STYLE_FILLED, t.style());

        CustomTheme fb = t.withStyle(CustomTheme.STYLE_FILLED_BORDER);
        assertEquals(CustomTheme.STYLE_FILLED_BORDER, fb.style());
        assertEquals(t.keyAlpha, fb.keyAlpha);
        assertEquals(40, fb.shadow);
        assertTrue("테두리가 키·바탕에 묻히지 않는다", CustomTheme.contrast(fb.borderColor, fb.key) >= 1.3);

        CustomTheme outline = fb.withStyle(CustomTheme.STYLE_OUTLINE);
        assertEquals(CustomTheme.STYLE_OUTLINE, outline.style());
        assertEquals(0, outline.keyAlpha);
        assertEquals(fb.borderQ, outline.borderQ);
        assertEquals("배경이 없으면 그림자도 없다", 0, outline.shadow);

        CustomTheme text = outline.withStyle(CustomTheme.STYLE_TEXT_ONLY);
        assertEquals(CustomTheme.STYLE_TEXT_ONLY, text.style());
        assertEquals(0, text.borderQ);
        assertEquals(0, text.keyAlpha);

        CustomTheme back = text.withStyle(CustomTheme.STYLE_FILLED);
        assertEquals(CustomTheme.STYLE_FILLED, back.style());
        assertEquals(100, back.keyAlpha);

        // 이미 그 모양이면 세부 값을 지킨다
        CustomTheme soft = t.withKeyAlpha(40).withBorder(3);
        assertEquals(soft, soft.withStyle(CustomTheme.STYLE_FILLED_BORDER));
    }

    @Test
    public void harmonizedKeepsLightnessAndReadability() {
        int[] bases = {0xFFE91E63, 0xFF2F62E8, 0xFF00897B, 0xFFFBC02D, 0xFF000000, 0xFFFFFFFF, 0xFF808080};
        for (int base : bases) {
            CustomTheme light = CustomTheme.DEFAULT.harmonized(base, false);
            assertFalse(CustomTheme.hex(base), light.dark());
            assertTrue(CustomTheme.hex(base), light.textContrast() >= 4.5);
            CustomTheme dark = CustomTheme.DEFAULT.harmonized(base, true);
            assertTrue(CustomTheme.hex(base), dark.dark());
            assertTrue(CustomTheme.hex(base), dark.textContrast() >= 4.5);
        }
        // 모양은 그대로
        CustomTheme shaped = CustomTheme.DEFAULT.withBorder(2).withRadius(15).withBold(true);
        CustomTheme h = shaped.harmonized(0xFF00897B, false);
        assertEquals(2f, h.borderDp(), 0f);
        assertEquals(15, h.radiusDp);
        assertTrue(h.bold);
    }

    @Test
    public void startersAreDistinctAndReadable() {
        Set<CustomTheme> seen = new HashSet<>();
        for (CustomTheme.Starter s : CustomTheme.starters()) {
            assertTrue(s.en, seen.add(s.theme));
            assertFalse(s.ko.isEmpty());
            assertFalse(s.en.isEmpty());
            assertTrue(s.en + " " + s.theme.textContrast(), s.theme.textContrast() >= 3.0);
        }
        assertTrue(seen.size() >= 8);
    }

    @Test
    public void derivedColors() {
        CustomTheme glass = CustomTheme.DEFAULT.withKeyAlpha(0);
        assertEquals(glass.background, glass.keyOnBackground());
        assertEquals(0, glass.faceAlpha());
        assertEquals(255, CustomTheme.DEFAULT.faceAlpha());
        // 키 배경이 없어도 말풍선은 바탕과 구분된다
        assertTrue(CustomTheme.contrast(glass.popup(), glass.background) >= 1.1);
        assertNotEquals(CustomTheme.DEFAULT.key, CustomTheme.DEFAULT.keyPressed());
    }

    @Test
    public void quarterBorders() {
        CustomTheme t = CustomTheme.DEFAULT.withBorderQ(5);
        assertEquals(5, t.borderQ);
        assertEquals(1.25f, t.borderDp(), 0f);
        assertEquals(CustomTheme.STYLE_FILLED_BORDER, t.style());
        assertEquals(t, CustomTheme.fromValues(t.toValues()));
        assertEquals(CustomTheme.MAX_BORDER_Q, CustomTheme.DEFAULT.withBorderQ(99).borderQ);
        assertEquals(0, CustomTheme.DEFAULT.withBorderQ(-1).borderQ);
        assertEquals(8, CustomTheme.DEFAULT.withBorder(2).borderQ);
        assertEquals("0.25dp", CustomTheme.borderText(1));
        assertEquals("0.5dp", CustomTheme.borderText(2));
        assertEquals("0.75dp", CustomTheme.borderText(3));
        assertEquals("1dp", CustomTheme.borderText(4));
        assertEquals("2.25dp", CustomTheme.borderText(9));
    }

    @Test
    public void oldBorderValuesAreReadInDp() {
        // 예전 설정(theme_c_border, dp 단위)은 네 배로 읽는다. 새 값이 있으면 새 값을 쓴다.
        Map<String, Object> m = new HashMap<>();
        m.put(CustomTheme.BORDER_DP_OLD, 2);
        assertEquals(8, CustomTheme.fromValues(m).borderQ);
        m.put(CustomTheme.BORDER, 3);
        assertEquals(3, CustomTheme.fromValues(m).borderQ);
        assertFalse("새로 저장하는 값에는 예전 이름이 없다", CustomTheme.DEFAULT.toValues().containsKey(CustomTheme.BORDER_DP_OLD));
        assertTrue(CustomTheme.isKey(CustomTheme.BORDER_DP_OLD));
    }

    @Test
    public void shapes() {
        for (int s : KeyShape.ALL) {
            CustomTheme t = CustomTheme.DEFAULT.withShape(s);
            assertEquals(s, t.shape);
            assertEquals(t, CustomTheme.fromValues(t.toValues()));
            // 형태를 바꿔도 다른 값은 그대로, 다른 값을 바꿔도 형태는 그대로
            assertEquals(s, t.withStyle(CustomTheme.STYLE_OUTLINE).harmonized(0xFF00897B, true).withBorderQ(3).shape);
        }
        assertEquals(KeyShape.ROUNDED, CustomTheme.DEFAULT.withShape(99).shape);
        assertEquals(KeyShape.ROUNDED, CustomTheme.DEFAULT.withShape(-1).shape);
        assertNotEquals(CustomTheme.DEFAULT, CustomTheme.DEFAULT.withShape(KeyShape.PILL));
    }
}
