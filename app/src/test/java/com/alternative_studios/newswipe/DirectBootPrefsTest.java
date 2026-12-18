package com.alternative_studios.newswipe;

import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 잠금을 처음 풀기 전(BFU)의 설정: 사용자 정보가 들어갈 수 있는 기능은 모두 꺼져 있고, 바꾼 값은 메모리에만 남는다. */
public class DirectBootPrefsTest {

    @Test
    public void personalFeaturesAreOff() {
        Prefs p = Prefs.lockedForTest();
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
        Prefs p = Prefs.lockedForTest();
        p.raw().edit().putBoolean(Prefs.LEARN_WORDS, true).putBoolean(Prefs.SUGGEST_WORDS, true).apply();
        assertFalse(p.learnWords());
        assertFalse(p.suggestWords());
        p.raw().edit().remove(Prefs.LEARN_WORDS).remove(Prefs.SUGGEST_WORDS).apply();
    }

    @Test
    public void toolbarHidesClipboardVoiceSettingsAndOnline() {
        Prefs p = Prefs.lockedForTest();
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
        Prefs.lockedForTest();   // 잠긴 설정을 만든 뒤에도 다른 설정은 잠긴 것으로 보지 않는다
        Prefs d = Prefs.detached(java.util.Collections.singletonMap(Prefs.LEARN_WORDS, true));
        assertFalse(d.locked());
        assertTrue(d.learnWords());
    }

    @Test
    public void valuesSetDuringBfuAreSharedInMemory() {
        Prefs a = Prefs.lockedForTest(), b = Prefs.lockedForTest();
        a.raw().edit().putString("bfu_test_key", "x").apply();
        assertEquals("x", b.raw().getString("bfu_test_key", null));
        a.raw().edit().remove("bfu_test_key").apply();
    }
}
