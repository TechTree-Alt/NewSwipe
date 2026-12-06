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

/** 내 테마의 값: 범위 맞추기, 설정 값으로 오가기, 색 코드, 키 모양 바꾸기, 색 하나로 맞추기, 추천 스타일, 다크 모드 색. */
public class CustomThemeTest {

    @Test
    public void valuesAreClampedAndColorsOpaque() {
        CustomTheme t = new CustomTheme(0x00112233, 0x80FFFFFF, 0, 0, 0, 0, true, 9, -3, 5, false);
        assertEquals(0xFF112233, t.background);
        assertEquals(0xFFFFFFFF, t.key);
        assertTrue(t.filled);
        assertEquals(CustomTheme.MAX_BORDER_Q, t.borderQ);
        assertEquals(CustomTheme.MAX_BORDER, t.borderDp(), 0f);
        assertEquals(0, t.radiusDp);
        // 그림자는 0(없음)이거나 최소값 이상
        assertTrue(t.shadow == 0 || t.shadow >= CustomTheme.MIN_SHADOW_ON);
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
        CustomTheme t = CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_TEXT, 0xFF123456).withBold(true).withBorder(2).withFilled(false)
                .withDarkColor(CustomTheme.SLOT_KEY, 0xFF223344);
        assertEquals(t, CustomTheme.fromValues(t.toValues()));
        assertEquals(t.hashCode(), CustomTheme.fromValues(t.toValues()).hashCode());
        // 밑줄 두께·둥근 끝도 저장되고, 두께는 범위 안으로
        CustomTheme u = CustomTheme.DEFAULT.withShape(KeyShape.UNDERLINE).withLineQ(7).withLineLen(80).withLineRound(false);
        assertEquals(u, CustomTheme.fromValues(u.toValues()));
        assertNotEquals(u, u.withLineRound(true));
        assertNotEquals(u, u.withLineLen(60));
        assertEquals(0.8f, u.lineFraction(), 0.0001f);
        assertEquals(CustomTheme.MAX_LINE_LEN, u.withLineLen(500).lineLen);
        assertEquals(CustomTheme.MIN_LINE_LEN, u.withLineLen(0).lineLen);
        assertEquals(CustomTheme.MAX_LINE_Q, u.withLineQ(99).lineQ);
        assertEquals(CustomTheme.MIN_LINE_Q, u.withLineQ(0).lineQ);
        assertEquals(3.5f, u.lineDp(), 0f);
        assertEquals("3.5dp", CustomTheme.lineText(7));
        assertEquals("2dp", CustomTheme.lineText(4));
        // 예전 값(밑줄 값 없음)은 기본 두께·둥근 끝
        java.util.Map<String, Object> old = CustomTheme.DEFAULT.toValues();
        old.remove(CustomTheme.LINE);
        old.remove(CustomTheme.LINE_ROUND);
        old.remove(CustomTheme.LINE_LEN);
        assertEquals(CustomTheme.DEFAULT_LINE_LEN, CustomTheme.fromValues(old).lineLen);
        assertEquals(CustomTheme.DEFAULT_LINE_Q, CustomTheme.fromValues(old).lineQ);
        assertTrue(CustomTheme.fromValues(old).lineRound);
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
            for (int j = 0; j < CustomTheme.SLOTS; j++) {
                // 숫자 줄·도구 막대는 따로 고르지 않으면 글자 키·기능키를 따른다
                if (j != i && !(CustomTheme.linked(j) && CustomTheme.linkOf(j) == i)) assertEquals(t.color(j), n.color(j));
            }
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
        assertTrue(fb.filled);
        assertEquals(40, fb.shadow);
        assertTrue("테두리가 키·바탕에 묻히지 않는다", CustomTheme.contrast(fb.borderColor, fb.key) >= 1.3);

        CustomTheme outline = fb.withStyle(CustomTheme.STYLE_OUTLINE);
        assertEquals(CustomTheme.STYLE_OUTLINE, outline.style());
        assertFalse(outline.filled);
        assertEquals(fb.borderQ, outline.borderQ);
        assertEquals("배경이 없으면 그림자도 없다", 0, outline.shadow);

        CustomTheme text = outline.withStyle(CustomTheme.STYLE_TEXT_ONLY);
        assertEquals(CustomTheme.STYLE_TEXT_ONLY, text.style());
        assertEquals(0, text.borderQ);
        assertFalse(text.filled);

        CustomTheme back = text.withStyle(CustomTheme.STYLE_FILLED);
        assertEquals(CustomTheme.STYLE_FILLED, back.style());
        assertTrue(back.filled);

        // 이미 그 모양이면 세부 값을 지킨다
        CustomTheme soft = t.withBorder(3);
        assertEquals(soft, soft.withStyle(CustomTheme.STYLE_FILLED_BORDER));
    }

    @Test
    public void harmonizedKeepsLightnessAndReadability() {
        int[] bases = {0xFFE91E63, 0xFF2F62E8, 0xFF00897B, 0xFFFBC02D, 0xFF000000, 0xFFFFFFFF, 0xFF808080};
        for (int base : bases) {
            CustomTheme light = harmonized(CustomTheme.DEFAULT, base, false);
            assertFalse(CustomTheme.hex(base), light.dark());
            assertTrue(CustomTheme.hex(base), light.textContrast() >= 4.5);
            CustomTheme dark = harmonized(CustomTheme.DEFAULT, base, true);
            assertTrue(CustomTheme.hex(base), dark.dark());
            assertTrue(CustomTheme.hex(base), dark.textContrast() >= 4.5);
        }
        // 모양은 그대로
        CustomTheme shaped = CustomTheme.DEFAULT.withBorder(2).withRadius(15).withBold(true);
        CustomTheme h = harmonized(shaped, 0xFF00897B, false);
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
        CustomTheme glass = CustomTheme.DEFAULT.withFilled(false);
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
            assertEquals(s, harmonized(t.withStyle(CustomTheme.STYLE_OUTLINE), 0xFF00897B, true).withBorderQ(3).shape);
        }
        assertEquals(KeyShape.ROUNDED, CustomTheme.DEFAULT.withShape(99).shape);
        assertEquals(KeyShape.ROUNDED, CustomTheme.DEFAULT.withShape(-1).shape);
        assertNotEquals(CustomTheme.DEFAULT, CustomTheme.DEFAULT.withShape(KeyShape.PILL));
    }

    @Test
    public void oldKeyAlphaIsReadAsFill() {
        // 예전 '키 배경 진하기' 0%는 배경 없는 키, 그 밖에는 칠한 키. 새 값이 있으면 새 값을 쓴다.
        Map<String, Object> m = new HashMap<>();
        m.put(CustomTheme.KEY_ALPHA_OLD, 0);
        assertFalse(CustomTheme.fromValues(m).filled);
        m.put(CustomTheme.KEY_ALPHA_OLD, 40);
        assertTrue(CustomTheme.fromValues(m).filled);
        m.put(CustomTheme.FILL, false);
        assertFalse(CustomTheme.fromValues(m).filled);
        assertFalse(CustomTheme.DEFAULT.toValues().containsKey(CustomTheme.KEY_ALPHA_OLD));
        assertEquals(CustomTheme.DEFAULT.withFilled(false), CustomTheme.fromValues(CustomTheme.DEFAULT.withFilled(false).toValues()));
    }

    @Test
    public void defaultDarkIsNewSwipeDark() {
        CustomTheme d = CustomTheme.DEFAULT.forMode(true);
        assertTrue(d.dark());
        assertEquals(0xFF1B1C1F, d.background);
        assertEquals(0xFF3A3B40, d.key);
        assertEquals(0xFFECECEF, d.text);
        assertFalse(CustomTheme.DEFAULT.hasDarkColors());
        assertEquals(CustomTheme.DEFAULT, CustomTheme.DEFAULT.forMode(false));
    }

    @Test
    public void darkColorsAreKeptSeparately() {
        CustomTheme t = CustomTheme.DEFAULT.withDarkColor(CustomTheme.SLOT_ACCENT, 0xFFFF8800);
        assertTrue(t.darkCustom(CustomTheme.SLOT_ACCENT));
        assertFalse(t.darkCustom(CustomTheme.SLOT_KEY));
        assertTrue(t.hasDarkColors());
        assertEquals(0xFFFF8800, t.color(CustomTheme.SLOT_ACCENT, true));
        assertEquals(CustomTheme.DEFAULT.accent, t.accent);   // 라이트 색은 그대로
        assertEquals(0xFFFF8800, t.forMode(true).accent);
        // 다크 색은 저장하고 다시 읽는다 (따로 고른 칸만 저장한다)
        Map<String, Object> v = t.toValues();
        assertEquals(0xFFFF8800, v.get(CustomTheme.DARK_PREFIX + "accent"));
        assertEquals(1, v.keySet().stream().filter(k -> k.startsWith(CustomTheme.DARK_PREFIX)).count());
        assertTrue(CustomTheme.isKey(CustomTheme.DARK_PREFIX + "accent"));
        CustomTheme back = CustomTheme.fromValues(v);
        assertEquals(t, back);
        assertTrue(back.darkCustom(CustomTheme.SLOT_ACCENT));
        assertNotEquals(CustomTheme.DEFAULT, t);
        // 자동으로 되돌리기
        assertEquals(CustomTheme.DEFAULT, t.withDarkAuto());
        assertFalse(t.withDarkAuto().hasDarkColors());
        // withColor(slot, c, dark)
        assertEquals(t, CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_ACCENT, 0xFFFF8800, true));
        assertEquals(CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_ACCENT, 0xFFFF8800),
                CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_ACCENT, 0xFFFF8800, false));
    }

    @Test
    public void autoDarkFollowsLightUnlessCustom() {
        CustomTheme t = CustomTheme.DEFAULT.withDarkColor(CustomTheme.SLOT_KEY, 0xFF102030);
        CustomTheme changed = t.withColor(CustomTheme.SLOT_BACKGROUND, 0xFFFCE4EC).withColor(CustomTheme.SLOT_KEY, 0xFFFFF0F5);
        assertNotEquals(t.color(CustomTheme.SLOT_BACKGROUND, true), changed.color(CustomTheme.SLOT_BACKGROUND, true));
        assertEquals("따로 고른 다크 색은 라이트 색을 바꿔도 그대로", 0xFF102030, changed.color(CustomTheme.SLOT_KEY, true));
        // 모양을 바꿔도 다크 색은 남는다
        assertEquals(0xFF102030, changed.withRadius(3).withShape(KeyShape.UNDERLINE).withFilled(false).color(CustomTheme.SLOT_KEY, true));
    }

    @Test
    public void autoDarkIsDarkAndReadable() {
        for (CustomTheme.Starter s : CustomTheme.starters()) {
            CustomTheme d = s.theme.forMode(true);
            assertTrue(s.en, d.dark());
            assertTrue(s.en + " " + s.theme.textContrast(true), s.theme.textContrast(true) >= 3.0);
            if (s.theme.dark()) assertEquals("이미 어두운 테마는 그대로", s.theme.background, d.background);
        }
        for (int base : new int[]{0xFFE91E63, 0xFF2F62E8, 0xFF00897B, 0xFFFBC02D, 0xFFFFFFFF}) {
            CustomTheme light = harmonized(CustomTheme.DEFAULT, base, false);
            assertTrue(CustomTheme.hex(base), light.forMode(true).dark());
            assertTrue(CustomTheme.hex(base), light.textContrast(true) >= 4.5);
        }
    }

    @Test
    public void numberAndToolbarFollowKeysUnlessSet() {
        CustomTheme t = CustomTheme.DEFAULT;
        assertFalse(t.ownColor(CustomTheme.SLOT_NUMBER));
        assertFalse(t.ownColor(CustomTheme.SLOT_TOOLBAR));
        assertEquals(t.key, t.number);
        assertEquals(t.function, t.toolbar);
        // 따로 고르지 않은 칸은 저장하지 않는다 (예전 테마와 같은 값)
        assertFalse(t.toValues().containsKey(CustomTheme.NUMBER));
        assertFalse(t.toValues().containsKey(CustomTheme.TOOLBAR));
        // 글자 키·기능키를 바꾸면 따라 바뀐다 (다크 모드도)
        CustomTheme k = t.withColor(CustomTheme.SLOT_KEY, 0xFFFFF0F5).withColor(CustomTheme.SLOT_FUNCTION, 0xFFF8BBD0);
        assertEquals(0xFFFFF0F5, k.number);
        assertEquals(0xFFF8BBD0, k.toolbar);
        assertEquals(k.color(CustomTheme.SLOT_KEY, true), k.color(CustomTheme.SLOT_NUMBER, true));
        assertEquals(k.color(CustomTheme.SLOT_FUNCTION, true), k.color(CustomTheme.SLOT_TOOLBAR, true));
        CustomTheme dk = t.withDarkColor(CustomTheme.SLOT_KEY, 0xFF223344);
        assertEquals(0xFF223344, dk.color(CustomTheme.SLOT_NUMBER, true));
        assertEquals(0xFF223344, dk.forMode(true).number);

        // 따로 고르면 그 색 그대로, 글자 키를 바꿔도 그대로이고 저장·읽기로 오간다
        CustomTheme own = t.withColor(CustomTheme.SLOT_NUMBER, 0xFFC8F4E1).withColor(CustomTheme.SLOT_TOOLBAR, 0xFFE3D4FA);
        assertTrue(own.ownColor(CustomTheme.SLOT_NUMBER));
        assertEquals(0xFFC8F4E1, own.withColor(CustomTheme.SLOT_KEY, 0xFF000000).number);
        assertEquals(own, CustomTheme.fromValues(own.toValues()));
        assertEquals(own.hashCode(), CustomTheme.fromValues(own.toValues()).hashCode());
        assertNotEquals(t, own);
        // 다크 모드: 어두운 색으로 옮긴다
        assertTrue(CustomTheme.luminance(own.color(CustomTheme.SLOT_NUMBER, true)) < 0.2);
        assertTrue(own.forMode(true).ownColor(CustomTheme.SLOT_NUMBER));
        // 자동으로 되돌리면 다시 따른다
        CustomTheme back = own.withLinked(CustomTheme.SLOT_NUMBER, false).withLinked(CustomTheme.SLOT_TOOLBAR, false);
        assertEquals(t, back);
        CustomTheme dOwn = t.withDarkColor(CustomTheme.SLOT_TOOLBAR, 0xFF102030);
        assertEquals(0xFF102030, dOwn.color(CustomTheme.SLOT_TOOLBAR, true));
        assertTrue(dOwn.ownColor(CustomTheme.SLOT_TOOLBAR, true));
        assertFalse(dOwn.ownColor(CustomTheme.SLOT_TOOLBAR, false));
        assertEquals(t, dOwn.withLinked(CustomTheme.SLOT_TOOLBAR, true));
        assertEquals(dOwn, CustomTheme.fromValues(dOwn.toValues()));
    }

    @Test
    public void numberAndToolbarDrawColors() {
        CustomTheme filled = CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_TOOLBAR, 0xFF1A1A1A);
        assertTrue(filled.toolbarFace());
        // 어두운 버튼 면에서는 짙은 키 글자 대신 잘 보이는 색
        assertEquals(CustomTheme.onColor(0xFF1A1A1A), filled.toolbarIcon());
        assertEquals(filled.text, CustomTheme.DEFAULT.toolbarIcon());
        assertEquals(CustomTheme.DEFAULT.text, CustomTheme.DEFAULT.numberText());
        // 배경 없는 키: 따로 고른 색이 숫자 글자·도구 막대 아이콘 색
        CustomTheme outline = CustomTheme.DEFAULT.withFilled(false).withColor(CustomTheme.SLOT_NUMBER, 0xFF2EE6FF)
                .withColor(CustomTheme.SLOT_TOOLBAR, 0xFFFF2E9A);
        assertFalse(outline.toolbarFace());
        assertEquals(0xFF2EE6FF, outline.numberText());
        assertEquals(0xFFFF2E9A, outline.toolbarIcon());
        // 따로 고르지 않았으면 키 글자 색 그대로
        assertEquals(outline.text, CustomTheme.DEFAULT.withFilled(false).numberText());
        assertEquals(outline.text, CustomTheme.DEFAULT.withFilled(false).toolbarIcon());
        // 숫자 줄 면이 키 글자와 비슷하면 알린다
        assertTrue(CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_NUMBER, CustomTheme.DEFAULT.text).textContrast()
                < CustomTheme.LOW_CONTRAST);
    }

    @Test
    public void startersStayReadableWithOwnColors() {
        for (CustomTheme.Starter s : CustomTheme.starters()) {
            for (boolean dark : new boolean[]{false, true}) {
                CustomTheme m = s.theme.forMode(dark);
                assertTrue(s.en + (dark ? " dark" : ""), m.textContrast() >= CustomTheme.LOW_CONTRAST);
                int iconOn = m.toolbarFace() ? m.toolbar : m.background;
                assertTrue(s.en + " toolbar" + (dark ? " dark" : ""), CustomTheme.contrast(m.toolbarIcon(), iconOn) >= 2.5);
            }
        }
    }

    @Test
    public void paletteResetsLinkedSlots() {
        CustomTheme own = CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_NUMBER, 0xFFC8F4E1);
        CustomTheme h = own.withPalette(CustomTheme.harmonizedColors(0xFF13A08A, false), false);
        assertFalse(h.ownColor(CustomTheme.SLOT_NUMBER));
        assertEquals(h.key, h.number);
    }

    /** 편집 화면의 '색 하나로 전체 맞추기'처럼 라이트 모드 색을 색 하나로 맞춘 테마. */
    private static CustomTheme harmonized(CustomTheme t, int base, boolean dark) {
        return t.withPalette(CustomTheme.harmonizedColors(base, dark), false);
    }
}
