package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/** 밀기 힌트를 켜면 길게 누르기·두벌식 자모 힌트는 꼭짓점에만 놓인다 (네 변 가운데는 밀기 힌트 자리). */
public class SwipeHintPrefsTest {
    private static Prefs prefs(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return Prefs.detached(m);
    }

    @Test
    public void edgesMoveClockwiseToNextCorner() {
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, Prefs.cornerHintPosition(Prefs.HINT_POS_TOP));
        assertEquals(Prefs.HINT_POS_BOTTOM_RIGHT, Prefs.cornerHintPosition(Prefs.HINT_POS_RIGHT));
        assertEquals(Prefs.HINT_POS_BOTTOM_LEFT, Prefs.cornerHintPosition(Prefs.HINT_POS_BOTTOM));
        assertEquals(Prefs.HINT_POS_TOP_LEFT, Prefs.cornerHintPosition(Prefs.HINT_POS_LEFT));
        for (int p = 0; p < 8; p += 2) assertEquals(p, Prefs.cornerHintPosition(p));
    }

    @Test
    public void onByDefaultForEveryone() {
        for (int l = 0; l < 3; l++) assertTrue(prefs().swipeHint(l));
        Prefs existing = prefs(Prefs.SETUP_DONE, true, Prefs.ONBOARDING_DONE, true);
        existing.migrateSwipeHint();
        assertTrue(existing.swipeHint(Prefs.HINT_LAYOUT_KOREAN));
    }

    @Test
    public void undoesOffWrittenByEarlierBuildOnce() {
        Prefs p = prefs(Prefs.SETUP_DONE, true, Prefs.SWIPE_HINT, false, Prefs.SWIPE_HINT_DEFAULT_DONE, true);
        p.migrateSwipeHint();
        assertTrue(p.swipeHint(Prefs.HINT_LAYOUT_KOREAN));
        assertFalse(p.raw().contains(Prefs.SWIPE_HINT_DEFAULT_DONE));
        // 그 뒤에 직접 끈 값은 그대로
        p.raw().edit().putBoolean(Prefs.SWIPE_HINT, false).apply();
        p.migrateSwipeHint();
        assertFalse(p.swipeHint(Prefs.HINT_LAYOUT_KOREAN));
    }

    @Test
    public void offKeepsPositions() {
        Prefs p = prefs(Prefs.SWIPE_HINT, false, Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_LEFT);
        assertFalse(p.swipeHint(Prefs.HINT_LAYOUT_ENGLISH));
        assertEquals(Prefs.HINT_POS_TOP, p.popupHintPosition(Prefs.HINT_LAYOUT_ENGLISH));
        assertEquals(Prefs.HINT_POS_LEFT, p.dubeolsikHintPosition());
    }

    @Test
    public void swipeHintMovesHintsToCornersWithoutChangingSavedValue() {
        Prefs p = prefs(Prefs.SWIPE_HINT, true, Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_LEFT);
        assertTrue(p.swipeHint(Prefs.HINT_LAYOUT_ENGLISH));
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, p.popupHintPosition(Prefs.HINT_LAYOUT_ENGLISH));
        assertEquals(Prefs.HINT_POS_TOP, p.popupHintPositionRaw());
        assertEquals(Prefs.HINT_POS_TOP_LEFT, p.dubeolsikHintPosition());
        assertEquals(Prefs.HINT_POS_LEFT, p.dubeolsikHintPositionRaw());
    }

    @Test
    public void dubeolsikHintAvoidsLongPressCornerOnOppositeCorner() {
        // 위쪽 가운데 → 오른쪽 위, 오른쪽 중간 → 오른쪽 아래: 겹치지 않는다
        Prefs p = prefs(Prefs.SWIPE_HINT, true, Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_TOP_RIGHT);
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, p.popupHintPosition(Prefs.HINT_LAYOUT_ENGLISH));
        assertEquals(Prefs.HINT_POS_BOTTOM_LEFT, p.dubeolsikHintPosition());
        // 길게 누르기 힌트를 숨기면 그 자리를 써도 된다
        Prefs hidden = prefs(Prefs.SWIPE_HINT, true, Prefs.POPUP_HINT_HIDDEN, true,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_TOP);
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, hidden.dubeolsikHintPosition());
    }

    @Test
    public void hintsAreSetPerLayout() {
        Prefs p = prefs(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false, Prefs.popupHintHiddenKey(Prefs.HINT_LAYOUT_SYMBOLS), true,
                Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP);
        assertFalse(p.swipeHint(Prefs.HINT_LAYOUT_KOREAN));
        assertTrue(p.swipeHint(Prefs.HINT_LAYOUT_ENGLISH));
        assertTrue(p.swipeHint(Prefs.HINT_LAYOUT_SYMBOLS));
        assertFalse(p.popupHintHidden(Prefs.HINT_LAYOUT_KOREAN));
        assertFalse(p.popupHintHidden(Prefs.HINT_LAYOUT_ENGLISH));
        assertTrue(p.popupHintHidden(Prefs.HINT_LAYOUT_SYMBOLS));
        // 밀기 힌트를 끈 한글 자판만 위쪽 가운데에, 나머지는 꼭짓점으로
        assertEquals(Prefs.HINT_POS_TOP, p.popupHintPosition(Prefs.HINT_LAYOUT_KOREAN));
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, p.popupHintPosition(Prefs.HINT_LAYOUT_ENGLISH));
    }

    @Test
    public void sharedValuesMoveToEveryLayoutOnce() {
        Prefs p = prefs(Prefs.POPUP_HINT_HIDDEN, true, Prefs.SWIPE_HINT, false,
                Prefs.swipeHintKey(Prefs.HINT_LAYOUT_SYMBOLS), true);
        p.migrateHintsPerLayout();
        for (int l = 0; l < 3; l++) assertTrue(p.popupHintHidden(l));
        assertFalse(p.swipeHint(Prefs.HINT_LAYOUT_KOREAN));
        assertFalse(p.swipeHint(Prefs.HINT_LAYOUT_ENGLISH));
        assertTrue(p.swipeHint(Prefs.HINT_LAYOUT_SYMBOLS));   // 이미 따로 정한 값은 그대로
        assertFalse(p.raw().contains(Prefs.POPUP_HINT_HIDDEN));
        assertFalse(p.raw().contains(Prefs.SWIPE_HINT));
    }

    @Test
    public void keyboardKindsMapToHintLayouts() {
        assertEquals(Prefs.HINT_LAYOUT_KOREAN, Prefs.hintLayoutOf(com.alternative_studios.newswipe.keyboard.KeyboardLayout.KOREAN));
        assertEquals(Prefs.HINT_LAYOUT_ENGLISH, Prefs.hintLayoutOf(com.alternative_studios.newswipe.keyboard.KeyboardLayout.ENGLISH));
        assertEquals(Prefs.HINT_LAYOUT_SYMBOLS, Prefs.hintLayoutOf(com.alternative_studios.newswipe.keyboard.KeyboardLayout.SYMBOLS));
        assertEquals(Prefs.HINT_LAYOUT_SYMBOLS, Prefs.hintLayoutOf(com.alternative_studios.newswipe.keyboard.KeyboardLayout.SYMBOLS_2));
    }
}
