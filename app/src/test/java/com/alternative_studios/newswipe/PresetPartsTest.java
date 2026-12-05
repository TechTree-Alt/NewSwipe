package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 프리셋에 담기는 값의 부분 나누기: 개인적인 값은 담지 않고, 키보드 사용자화의 값은 자판·키 동작으로, 테마는 테마로. */
public class PresetPartsTest {

    @Test
    public void layoutValues() {
        for (String k : new String[]{Prefs.KOREAN_LAYOUT, Prefs.KEYBOARD_HEIGHT, Prefs.PAD_LEFT, Prefs.KEY_GAP_X, Prefs.NUMBER_ROW,
                Prefs.TOOLBAR_HEIGHT, Prefs.BOTTOM_KEY_ORDER, Prefs.LANDSCAPE_SPLIT, Prefs.KEYBOARD_HEIGHT_LAND}) {
            assertEquals(k, PresetParts.LAYOUT, PresetParts.partOf(k));
        }
        assertEquals(PresetParts.LAYOUT, PresetParts.partOf(Prefs.BALANCED_LAYOUT + "_" + Prefs.KOREAN_LAYOUT_8));
    }

    @Test
    public void keyActions() {
        assertEquals(PresetParts.KEYS, PresetParts.partOf("popup_ko_ㄱ"));
        assertEquals(PresetParts.KEYS, PresetParts.partOf("swipe_custom_ko_ㄱ_up"));
        assertEquals(PresetParts.KEYS, PresetParts.partOf(Prefs.SYMBOL_CHAR_PREFIX + "1"));
        assertEquals(PresetParts.KEYS, PresetParts.partOf(Prefs.CURSOR_STICK));
    }

    @Test
    public void themeValues() {
        for (String k : new String[]{Prefs.THEME_MODE, Prefs.ACCENT_MODE, Prefs.ACCENT_COLOR, Prefs.NEUMORPHISM, Prefs.METRO,
                Prefs.NOTHING, Prefs.GRID_COLORS, Prefs.KEY_RADIUS, Prefs.KEY_SHADOW, Prefs.KEY_SHADOW_STRENGTH}) {
            assertEquals(k, PresetParts.THEME, PresetParts.partOf(k));
        }
        // 앞말만 맞으면 테마에 든다.
        assertEquals(PresetParts.THEME, PresetParts.partOf(PresetParts.THEME_PREFIX + "custom_key_color"));
    }

    @Test
    public void customThemeValues() {
        // 쓰고 있는 내 테마는 테마 부분에 든다
        assertEquals(PresetParts.THEME, PresetParts.partOf(Prefs.THEME_CUSTOM));
        for (String k : com.alternative_studios.newswipe.keyboard.CustomTheme.DEFAULT.toValues().keySet()) {
            assertEquals(k, PresetParts.THEME, PresetParts.partOf(k));
        }
        // 보관함과, 쓰고 있는 테마가 보관함의 어느 항목인지는 그 기기의 것이라 담지 않는다
        assertNull(PresetParts.partOf(Prefs.THEME_CUSTOM_ID));
        assertNull(PresetParts.partOf(ThemeLibrary.IDS));
        assertNull(PresetParts.partOf(ThemeLibrary.ENTRY_PREFIX + "abc123"));
    }

    @Test
    public void personalAndDeviceValuesAreNeverIncluded() {
        for (String k : new String[]{Prefs.SHORTCUT_PREFIX + "ㅈㄱㅈ", Prefs.SHORTCUTS_ENABLED, Prefs.LEARN_WORDS, Prefs.CLIPBOARD_HISTORY,
                Prefs.TRANSLATE_ENGINE, Prefs.TRANSLATE_MINE, Prefs.INTERNET, Prefs.RECENT_EMOJI, Prefs.PINNED_EMOJI, Prefs.LANGUAGE,
                Prefs.LANGUAGE_ORDER, Prefs.LARGE_SCREEN_DP, Prefs.VIBRATE, Prefs.SOUND_STYLE, Prefs.SUGGEST_WORDS,
                Prefs.ONBOARDING_DONE, Prefs.SETUP_DONE, Prefs.ONE_HAND, Prefs.FLOAT_POS_PREFIX + "x", Prefs.HW_TOAST,
                Prefs.MEMORY_LOG, "", "unknown_future_value"}) {
            assertNull(k, PresetParts.partOf(k));
        }
        assertNull(PresetParts.partOf(null));
    }

    @Test
    public void mergeReplacesOnlyChosenParts() {
        java.util.Map<String, Object> current = new java.util.HashMap<>();
        current.put(Prefs.KEYBOARD_HEIGHT, 120);          // 자판: 프리셋에 없으면 기본값으로 돌아간다
        current.put(Prefs.KEY_GAP_X, 4);                  // 자판: 프리셋 값으로 바뀐다
        current.put(Prefs.THEME_MODE, Prefs.THEME_DARK);  // 테마: 고르지 않았으니 그대로
        current.put(Prefs.SHORTCUT_PREFIX + "ㅈㄱㅈ", "지금 가는 중");   // 프리셋에 담기지 않는 값: 그대로
        current.put("popup_ko_ㄱ", "!");                   // 키 동작: 프리셋이 담지 않은 부분이라 그대로
        java.util.Map<String, Object> preset = new java.util.HashMap<>();
        preset.put(Prefs.KEY_GAP_X, 8);
        preset.put(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_DUBEOLSIK);
        preset.put(Prefs.THEME_MODE, Prefs.THEME_LIGHT);
        java.util.Set<String> chosen = new java.util.HashSet<>(java.util.Arrays.asList(PresetParts.LAYOUT, PresetParts.KEYS));
        java.util.Map<String, Object> out = PresetParts.merge(current, preset,
                java.util.Arrays.asList(PresetParts.LAYOUT, PresetParts.THEME), chosen);
        assertNull(out.get(Prefs.KEYBOARD_HEIGHT));
        assertEquals(8, out.get(Prefs.KEY_GAP_X));
        assertEquals(Prefs.KOREAN_LAYOUT_DUBEOLSIK, out.get(Prefs.KOREAN_LAYOUT));
        assertEquals(Prefs.THEME_DARK, out.get(Prefs.THEME_MODE));
        assertEquals("지금 가는 중", out.get(Prefs.SHORTCUT_PREFIX + "ㅈㄱㅈ"));
        assertEquals("!", out.get("popup_ko_ㄱ"));
    }

    @Test
    public void partsAreKnown() {
        for (String p : PresetParts.ALL) assertTrue(PresetParts.known(p));
        assertTrue(!PresetParts.known("sound"));
    }
}
