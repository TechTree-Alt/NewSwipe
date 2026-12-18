package com.alternative_studios.newswipe;

import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 잠금을 처음 풀기 전(BFU)의 설정: 꾸민 값은 기기 보호 저장소의 사본으로 따르고, 사용자 정보가 들어갈 수 있는 기능은 모두 꺼져 있고,
 * 바꾼 값은 메모리에만 남는다.
 */
public class DirectBootPrefsTest {

    private static Map<String, Object> userSettings() {
        Map<String, Object> m = new HashMap<>();
        m.put(Prefs.KEYBOARD_HEIGHT, 120);
        m.put(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_8);
        m.put(Prefs.THEME_MODE, Prefs.THEME_DARK);
        m.put(Prefs.VIBRATE_MS, 25);
        m.put(Prefs.LEARN_WORDS, true);
        m.put(Prefs.SUGGEST_WORDS, true);
        m.put(Prefs.SHORTCUT_PREFIX + "ㅈㅅ", "죄송합니다. 지금은 통화할 수 없어요.");
        m.put(Prefs.RECENT_EMOJI, "😀,🙏");
        m.put(Prefs.PINNED_EMOJI, "❤️");
        m.put(ThemeLibrary.IDS, "a1");
        m.put(ThemeLibrary.ENTRY_PREFIX + "a1", "내 이름 테마");
        m.put(Prefs.TRANSLATE_ENGINE, "deepl");
        m.put(Prefs.TRANSLATE_TARGETS, "ja,en");
        m.put(Prefs.MEMORY_LOG, true);
        m.put(Prefs.LAST_UPDATE_CHECK_DAY, 20000L);
        return m;
    }

    @Test
    public void customizationsFollowTheMirrorButPersonalValuesDoNot() {
        Prefs p = Prefs.lockedForTest(userSettings());
        assertEquals(Prefs.KOREAN_LAYOUT_8, p.raw().getString(Prefs.KOREAN_LAYOUT, null));
        assertEquals(120, p.raw().getInt(Prefs.KEYBOARD_HEIGHT, 0));
        assertEquals(Prefs.THEME_DARK, p.raw().getString(Prefs.THEME_MODE, null));
        assertEquals(25, p.raw().getInt(Prefs.VIBRATE_MS, 0));
        assertTrue(p.shortcuts().isEmpty());
        assertFalse(p.raw().contains(Prefs.RECENT_EMOJI));
        assertFalse(p.raw().contains(Prefs.PINNED_EMOJI));
        assertFalse(p.raw().contains(ThemeLibrary.IDS));
        assertFalse(p.raw().contains(Prefs.TRANSLATE_TARGETS));
        assertFalse(p.memoryLog());
        // 켜 두었어도 잠금을 풀기 전에는 학습·추천을 쓰지 않는다
        assertFalse(p.learnWords());
        assertFalse(p.suggestWords());
    }

    @Test
    public void mirrorCopiesOnlyCustomizationsAndFollowsChanges() {
        MapPrefs settings = new MapPrefs(userSettings());
        MapPrefs copy = new MapPrefs(Collections.singletonMap(Prefs.RECENT_EMOJI, "🙂"));   // 예전 사본에 남은 값도 지운다
        assertTrue(DirectBoot.copyAll(settings, copy));
        Map<String, ?> got = copy.getAll();
        assertEquals(120, got.get(Prefs.KEYBOARD_HEIGHT));
        assertEquals(Prefs.KOREAN_LAYOUT_8, got.get(Prefs.KOREAN_LAYOUT));
        for (String k : got.keySet()) assertTrue(k, DirectBoot.mirrored(k));
        assertFalse(got.containsKey(Prefs.SHORTCUT_PREFIX + "ㅈㅅ"));
        assertFalse(got.containsKey(Prefs.RECENT_EMOJI));
        assertFalse(got.containsKey(ThemeLibrary.ENTRY_PREFIX + "a1"));
        assertFalse(DirectBoot.copyAll(settings, copy));   // 이미 같으면 쓰지 않는다

        settings.edit().putInt(Prefs.KEYBOARD_HEIGHT, 90).putString(Prefs.SHORTCUT_PREFIX + "ㄱㅅ", "감사합니다").apply();
        DirectBoot.copyKey(settings, copy, Prefs.KEYBOARD_HEIGHT);
        DirectBoot.copyKey(settings, copy, Prefs.SHORTCUT_PREFIX + "ㄱㅅ");
        assertEquals(90, copy.getAll().get(Prefs.KEYBOARD_HEIGHT));
        assertFalse(copy.contains(Prefs.SHORTCUT_PREFIX + "ㄱㅅ"));
        settings.edit().remove(Prefs.KOREAN_LAYOUT).apply();
        DirectBoot.copyKey(settings, copy, Prefs.KOREAN_LAYOUT);
        assertFalse(copy.contains(Prefs.KOREAN_LAYOUT));
    }

    @Test
    public void personalFeaturesAreOff() {
        Prefs p = Prefs.lockedForTest(Collections.emptyMap());
        assertTrue(p.locked());
        assertFalse(p.suggestWords());
        assertFalse(p.autoCorrect());
        assertFalse(p.predictNext());
        assertFalse(p.learnWords());
        assertFalse(p.emojiSuggest());
        assertFalse(p.shortcutsEnabled());
        assertFalse(p.clipboardHistory());
        assertFalse(p.clipboardChip());
        assertFalse(p.autofillInline());
        assertFalse(p.cjkEnabled("ja"));
        assertFalse(p.memoryLog());
        assertFalse(p.internet());
        assertNull(Edition.online(p));   // 온라인 기능(번역·이미지 검색)도 없다
    }

    @Test
    public void personalFeaturesStayOffEvenIfSetDuringBfu() {
        Prefs p = Prefs.lockedForTest(Collections.emptyMap());
        p.raw().edit().putBoolean(Prefs.LEARN_WORDS, true).putBoolean(Prefs.SUGGEST_WORDS, true).apply();
        assertFalse(p.learnWords());
        assertFalse(p.suggestWords());
        p.raw().edit().remove(Prefs.LEARN_WORDS).remove(Prefs.SUGGEST_WORDS).apply();
    }

    @Test
    public void toolbarHidesClipboardVoiceSettingsAndOnline() {
        Prefs p = Prefs.lockedForTest(Collections.emptyMap());
        assertFalse(p.toolAvailable(ToolbarButtons.CLIPBOARD));
        assertFalse(p.toolAvailable(ToolbarButtons.VOICE));
        assertFalse(p.toolAvailable(ToolbarButtons.SETTINGS));
        assertFalse(p.toolAvailable(ToolbarButtons.TRANSLATE));
        assertFalse(p.toolAvailable(ToolbarButtons.IMAGE_SEARCH));
        assertTrue(p.toolAvailable(ToolbarButtons.EMOJI));
        assertTrue(p.toolAvailable(ToolbarButtons.UNDO));
        assertTrue(p.toolAvailable(ToolbarButtons.TEXT_EDIT));
        assertTrue(p.toolAvailable(ToolbarButtons.ONE_HAND));
        assertTrue(p.toolAvailable(ToolbarButtons.HIDE));
    }

    @Test
    public void keyFunctions() {
        assertFalse(DirectBoot.actionAllowed(SwipeAction.CLIPBOARD_OPEN));
        assertFalse(DirectBoot.actionAllowed(SwipeAction.CLIPBOARD_PINNED));
        assertFalse(DirectBoot.actionAllowed(SwipeAction.VOICE));
        assertFalse(DirectBoot.actionAllowed(SwipeAction.SETTINGS));
        assertFalse(DirectBoot.actionAllowed(SwipeAction.TRANSLATE_OPEN));
        assertFalse(DirectBoot.actionAllowed(SwipeAction.IMAGE_SEARCH_OPEN));
        assertTrue(DirectBoot.actionAllowed(SwipeAction.CURSOR_MOVE));
        assertTrue(DirectBoot.actionAllowed(SwipeAction.LANGUAGE));
        assertTrue(DirectBoot.actionAllowed(SwipeAction.EMOJI_OPEN));
        assertTrue(DirectBoot.actionAllowed(SwipeAction.PASTE));
    }

    @Test
    public void detachedAndNormalPrefsAreNotLocked() {
        Prefs.lockedForTest(Collections.emptyMap());   // 잠긴 설정을 만든 뒤에도 다른 설정은 잠긴 것으로 보지 않는다
        Prefs d = Prefs.detached(java.util.Collections.singletonMap(Prefs.LEARN_WORDS, true));
        assertFalse(d.locked());
        assertTrue(d.learnWords());
    }
}
