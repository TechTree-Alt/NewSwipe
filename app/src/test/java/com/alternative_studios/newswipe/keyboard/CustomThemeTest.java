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
        CustomTheme u = CustomTheme.DEFAULT.withShape(KeyShape.UNDERLINE).withLineQ(13).withLineLen(80).withLineRound(false);
        assertEquals(u, CustomTheme.fromValues(u.toValues()));
        assertNotEquals(u, u.withLineRound(true));
        assertNotEquals(u, u.withLineLen(60));
        assertEquals(0.8f, u.lineFraction(), 0.0001f);
        assertEquals(CustomTheme.MAX_LINE_LEN, u.withLineLen(500).lineLen);
        assertEquals(CustomTheme.MIN_LINE_LEN, u.withLineLen(0).lineLen);
        assertEquals(CustomTheme.MAX_LINE_Q, u.withLineQ(99).lineQ);
        assertEquals(CustomTheme.MIN_LINE_Q, u.withLineQ(0).lineQ);
        assertEquals(3.25f, u.lineDp(), 0f);
        assertEquals("3.25dp", CustomTheme.borderText(13));
        assertEquals("2.5dp", CustomTheme.borderText(10));
        assertEquals("2dp", CustomTheme.borderText(8));
        // 예전 0.5dp 단위 값은 두께 그대로 읽는다 (3 → 1.5dp)
        java.util.Map<String, Object> half = u.toValues();
        half.remove(CustomTheme.LINE);
        half.put("theme_c_line", 3);
        assertEquals(1.5f, CustomTheme.fromValues(half).lineDp(), 0f);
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
                if (j == i || dependsOn(j, i)) continue;
                assertEquals(i + "→" + j, t.color(j), n.color(j));
            }
            seen.add(CustomTheme.hex(n.color(i)));
        }
        assertEquals(CustomTheme.SLOTS, seen.size());
    }

    /** 칸 j가 기본 방법에서 칸 i를 따르거나 i의 색에 맞춰지는지 (같게: 숫자 줄 → 글자 키 등, 알맞게: 강조 키 글자 → 강조). */
    private static boolean dependsOn(int j, int i) {
        int m = CustomTheme.defaultMode(j);
        if (m == CustomTheme.MODE_LINK) return CustomTheme.linkOf(j) == i || dependsOn(CustomTheme.linkOf(j), i);
        if (m == CustomTheme.MODE_AUTO) return CustomTheme.faceOf(j) == i;
        return false;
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
    public void linkedSlotsFollowUnlessSet() {
        CustomTheme t = CustomTheme.DEFAULT;
        for (int i : new int[]{CustomTheme.SLOT_NUMBER, CustomTheme.SLOT_TOOLBAR, CustomTheme.SLOT_FN_TEXT,
                CustomTheme.SLOT_NUMBER_TEXT, CustomTheme.SLOT_TOOLBAR_TEXT}) {
            assertEquals(CustomTheme.MODE_LINK, t.mode(i));
            assertEquals(t.color(CustomTheme.linkOf(i)), t.color(i));
        }
        // 기본 강조 키 글자는 예전 onAccent와 같다
        assertEquals(CustomTheme.MODE_AUTO, t.mode(CustomTheme.SLOT_ACCENT_TEXT));
        assertEquals(t.onAccent(), t.accentText);
        // 기본 방법인 칸은 저장하지 않는다 (예전 테마와 같은 값)
        for (String k : t.toValues().keySet()) {
            assertFalse(k, k.endsWith(CustomTheme.MODE_SUFFIX));
            assertFalse(k, k.equals(CustomTheme.NUMBER) || k.equals(CustomTheme.FN_TEXT) || k.equals(CustomTheme.ACCENT_TEXT));
        }
        // 따르는 칸은 바꾼 색을 따라간다 (다크 모드도)
        CustomTheme k = t.withColor(CustomTheme.SLOT_KEY, 0xFFFFF0F5).withColor(CustomTheme.SLOT_TEXT, 0xFF223344);
        assertEquals(0xFFFFF0F5, k.number);
        assertEquals(0xFF223344, k.fnText);
        assertEquals(0xFF223344, k.numberText);
        assertEquals(k.color(CustomTheme.SLOT_TEXT, true), k.color(CustomTheme.SLOT_FN_TEXT, true));
        assertEquals(k.color(CustomTheme.SLOT_KEY, true), k.color(CustomTheme.SLOT_NUMBER, true));
        CustomTheme dk = t.withDarkColor(CustomTheme.SLOT_KEY, 0xFF223344);
        assertEquals(0xFF223344, dk.color(CustomTheme.SLOT_NUMBER, true));
        assertEquals(0xFF223344, dk.forMode(true).number);
    }

    @Test
    public void ownAndAutoModesRoundTrip() {
        CustomTheme t = CustomTheme.DEFAULT;
        CustomTheme own = t.withColor(CustomTheme.SLOT_NUMBER, 0xFFC8F4E1).withColor(CustomTheme.SLOT_FN_TEXT, 0xFF8C7351)
                .withMode(CustomTheme.SLOT_TOOLBAR_TEXT, CustomTheme.MODE_AUTO, false)
                .withMode(CustomTheme.SLOT_ACCENT_TEXT, CustomTheme.MODE_LINK, false)
                .withMode(CustomTheme.SLOT_TEXT, CustomTheme.MODE_AUTO, false)
                .withMode(CustomTheme.SLOT_NUMBER_TEXT, CustomTheme.MODE_AUTO, true)
                .withDarkColor(CustomTheme.SLOT_TOOLBAR, 0xFF102030);
        assertTrue(own.ownColor(CustomTheme.SLOT_NUMBER));
        assertEquals(0xFFC8F4E1, own.withColor(CustomTheme.SLOT_KEY, 0xFF000000).number);   // 고른 색은 그대로
        assertEquals(CustomTheme.onColor(own.toolbar), own.toolbarText);
        assertEquals(own.text, own.accentText);
        assertEquals(CustomTheme.onColor(own.key), own.text);
        assertEquals(CustomTheme.onColor(own.color(CustomTheme.SLOT_NUMBER, true)), own.color(CustomTheme.SLOT_NUMBER_TEXT, true));
        assertEquals(0xFF102030, own.color(CustomTheme.SLOT_TOOLBAR, true));
        CustomTheme back = CustomTheme.fromValues(own.toValues());
        assertEquals(own, back);
        assertEquals(own.hashCode(), back.hashCode());
        // 다크 모드: 라이트에서 고른 면은 어둡게, 고른 글자는 어두운 면에서 잘 보이게
        assertTrue(CustomTheme.luminance(own.color(CustomTheme.SLOT_NUMBER, true)) < 0.2);
        assertTrue(CustomTheme.contrast(own.color(CustomTheme.SLOT_FN_TEXT, true), own.color(CustomTheme.SLOT_FUNCTION, true)) >= 3.4);
        assertTrue(own.forMode(true).ownColor(CustomTheme.SLOT_NUMBER));
        assertEquals(CustomTheme.MODE_AUTO, own.forMode(true).mode(CustomTheme.SLOT_NUMBER_TEXT));
        // 다크에서만 같게로 정할 수 있다
        CustomTheme dl = own.withMode(CustomTheme.SLOT_NUMBER, CustomTheme.MODE_LINK, true);
        assertEquals(dl.color(CustomTheme.SLOT_KEY, true), dl.color(CustomTheme.SLOT_NUMBER, true));
        assertEquals(0xFFC8F4E1, dl.number);
        assertEquals(dl, CustomTheme.fromValues(dl.toValues()));
        // 같게로 되돌리면 기본과 같다
        CustomTheme reset = t.withColor(CustomTheme.SLOT_NUMBER, 0xFFC8F4E1).withMode(CustomTheme.SLOT_NUMBER, CustomTheme.MODE_LINK, false);
        assertEquals(t, reset);
        assertEquals(t, own.withDarkAuto().withPalette(new int[]{t.background, t.key, t.function, t.text, t.accent, t.borderColor}, false));
    }

    @Test(expected = IllegalArgumentException.class)
    public void letterLabelsCannotLink() {
        CustomTheme.DEFAULT.withMode(CustomTheme.SLOT_TEXT, CustomTheme.MODE_LINK, false);
    }

    @Test
    public void autoLabelsWithoutFace() {
        // 면이 없으면 '알맞게'는 바탕 위의 색, 강조 키는 예전처럼 강조색 글자
        CustomTheme outline = CustomTheme.DEFAULT.withFilled(false).withMode(CustomTheme.SLOT_FN_TEXT, CustomTheme.MODE_AUTO, false);
        assertFalse(outline.faceShown());
        assertEquals(outline.accent, outline.accentText);
        assertEquals(CustomTheme.onColor(outline.background), outline.fnText);
        CustomTheme underline = CustomTheme.DEFAULT.withShape(KeyShape.UNDERLINE);
        assertTrue(underline.filled);
        assertFalse(underline.faceShown());
        assertEquals(underline.accent, underline.accentText);
        // 글자가 놓이는 면과 비슷하면 알린다
        assertTrue(CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_NUMBER_TEXT, CustomTheme.DEFAULT.key).textContrast()
                < CustomTheme.LOW_CONTRAST);
        assertTrue(CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_TOOLBAR, CustomTheme.DEFAULT.text).textContrast()
                < CustomTheme.LOW_CONTRAST);
    }

    @Test
    public void startersStayReadable() {
        for (CustomTheme.Starter s : CustomTheme.starters()) {
            for (boolean dark : new boolean[]{false, true}) {
                assertTrue(s.en + (dark ? " dark " : " ") + s.theme.textContrast(dark), s.theme.textContrast(dark) >= 3.0);
            }
        }
    }

    @Test
    public void paletteResetsLinkedSlots() {
        CustomTheme own = CustomTheme.DEFAULT.withColor(CustomTheme.SLOT_NUMBER, 0xFFC8F4E1).withColor(CustomTheme.SLOT_FN_TEXT, 0xFF8C7351);
        CustomTheme h = own.withPalette(CustomTheme.harmonizedColors(0xFF13A08A, false), false);
        assertFalse(h.ownColor(CustomTheme.SLOT_NUMBER));
        assertEquals(h.key, h.number);
        assertEquals(h.text, h.fnText);
        CustomTheme d = own.withPalette(CustomTheme.harmonizedColors(0xFF13A08A, true), true);
        assertEquals(d.color(CustomTheme.SLOT_TEXT, true), d.color(CustomTheme.SLOT_FN_TEXT, true));
        assertEquals(0xFF8C7351, d.fnText);   // 라이트는 그대로
    }

    @Test
    public void areaBordersFollowLetterBorderUnlessSet() {
        CustomTheme t = CustomTheme.DEFAULT.withBorder(1);
        assertEquals(t.borderColor, t.fnBorder);
        assertEquals(t.borderColor, t.numberBorder);
        assertEquals(t.borderColor, t.toolbarBorder);
        assertEquals(CustomTheme.MODE_LINK, t.mode(CustomTheme.SLOT_TOOLBAR_BORDER));
        // 강조 키 테두리는 기능키 테두리를 따른다 (그것이 글자 키 테두리를 따르면 그것까지)
        assertEquals(t.borderColor, t.accentBorder);
        CustomTheme fn = t.withColor(CustomTheme.SLOT_FN_BORDER, 0xFF445566);
        assertEquals(0xFF445566, fn.accentBorder);
        assertEquals(0xFFFF2E9A, fn.withColor(CustomTheme.SLOT_ACCENT_BORDER, 0xFFFF2E9A).accentBorder);
        assertEquals(0xFF445566, fn.withColor(CustomTheme.SLOT_ACCENT_BORDER, 0xFFFF2E9A).fnBorder);
        // 글자 키 테두리를 바꾸면 따르는 테두리도 함께, 따로 고른 테두리는 그대로
        CustomTheme n = t.withColor(CustomTheme.SLOT_TOOLBAR_BORDER, 0xFFFF2E9A).withColor(CustomTheme.SLOT_BORDER, 0xFF336699);
        assertEquals(0xFF336699, n.fnBorder);
        assertEquals(0xFF336699, n.numberBorder);
        assertEquals(0xFFFF2E9A, n.toolbarBorder);
        // 저장했다 읽어도 같다 (따로 고르지 않은 테두리는 값을 남기지 않는다)
        Map<String, Object> v = n.toValues();
        assertEquals(0xFFFF2E9A, v.get(CustomTheme.TOOLBAR_BORDER));
        assertFalse(v.containsKey(CustomTheme.FN_BORDER));
        assertEquals(n, CustomTheme.fromValues(v));
        // '글자 키와 같게'로 되돌릴 수 있다
        assertEquals(0xFF336699, n.withMode(CustomTheme.SLOT_TOOLBAR_BORDER, CustomTheme.MODE_LINK, false).toolbarBorder);
        // 다크 모드: 따르는 테두리는 다크 글자 키 테두리를, 라이트에서 고른 또렷한 색은 어두운 바탕에서 보이게
        CustomTheme d = n.forMode(true);
        assertEquals(d.borderColor, d.fnBorder);
        assertTrue(contrastOf(d.toolbarBorder, d.background) >= 3.0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void bordersCannotMatchKeyColor() {
        CustomTheme.DEFAULT.withMode(CustomTheme.SLOT_FN_BORDER, CustomTheme.MODE_AUTO, false);
    }

    private static double contrastOf(int a, int b) {
        double la = lum(a), lb = lum(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double lum(int c) {
        double[] ch = {(c >> 16 & 0xFF) / 255.0, (c >> 8 & 0xFF) / 255.0, (c & 0xFF) / 255.0};
        for (int i = 0; i < 3; i++) ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
    }

    /** '라이트 모드와 동일하게': 다크 모드도 라이트 색을 쓰고, 저장했다 읽어도 남고, 끄면 따로 고른 다크 색이 돌아온다. */
    @Test
    public void darkSameUsesLightColors() {
        CustomTheme t = CustomTheme.DEFAULT.withDarkColor(CustomTheme.SLOT_KEY, 0xFF102030);
        CustomTheme same = t.withDarkSame(true);
        for (int i = 0; i < CustomTheme.SLOTS; i++) {
            assertEquals("slot " + i, same.color(i, false), same.color(i, true));
            assertEquals(same.mode(i, false), same.mode(i, true));
        }
        assertEquals(same.color(CustomTheme.SLOT_BACKGROUND), same.forMode(true).color(CustomTheme.SLOT_BACKGROUND));
        assertNotEquals(t, same);
        CustomTheme read = CustomTheme.fromValues(same.toValues());
        assertEquals(same, read);
        assertTrue(read.darkSame);
        assertEquals(0xFF102030, read.withDarkSame(false).color(CustomTheme.SLOT_KEY, true));
        assertFalse("끈 동안은 저장하지 않는다", t.toValues().containsKey(CustomTheme.DARK_SAME));
        // 다른 값을 바꿔도 그대로 남는다
        assertTrue(same.withColor(CustomTheme.SLOT_ACCENT, 0xFFFF0000).withRadius(3).darkSame);
    }

    /** 편집 화면의 '색 하나로 전체 맞추기'처럼 라이트 모드 색을 색 하나로 맞춘 테마. */
    private static CustomTheme harmonized(CustomTheme t, int base, boolean dark) {
        return t.withPalette(CustomTheme.harmonizedColors(base, dark), false);
    }
}
