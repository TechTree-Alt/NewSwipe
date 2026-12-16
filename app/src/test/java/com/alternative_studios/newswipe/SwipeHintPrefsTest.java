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
    public void onByDefaultForNewUsers() {
        Prefs p = prefs();
        p.migrateSwipeHint();
        assertTrue(p.swipeHint());
        assertFalse(p.raw().contains(Prefs.SWIPE_HINT));   // 값을 적지 않아 기본값(켜짐)을 따른다
    }

    @Test
    public void existingUsersKeepItOffOnce() {
        Prefs p = prefs(Prefs.SETUP_DONE, true);
        p.migrateSwipeHint();
        assertFalse(p.swipeHint());
        // 옮긴 뒤 기본값으로 되돌리면(값을 지우면) 켜진다: 다시 옮기지 않는다
        p.raw().edit().remove(Prefs.SWIPE_HINT).apply();
        p.migrateSwipeHint();
        assertTrue(p.swipeHint());
        // 이미 켜 둔 사람은 그대로
        Prefs on = prefs(Prefs.SETUP_DONE, true, Prefs.SWIPE_HINT, true);
        on.migrateSwipeHint();
        assertTrue(on.swipeHint());
    }

    @Test
    public void offKeepsPositions() {
        Prefs p = prefs(Prefs.SWIPE_HINT, false, Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_LEFT);
        assertFalse(p.swipeHint());
        assertEquals(Prefs.HINT_POS_TOP, p.popupHintPosition());
        assertEquals(Prefs.HINT_POS_LEFT, p.dubeolsikHintPosition());
    }

    @Test
    public void swipeHintMovesHintsToCornersWithoutChangingSavedValue() {
        Prefs p = prefs(Prefs.SWIPE_HINT, true, Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_LEFT);
        assertTrue(p.swipeHint());
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, p.popupHintPosition());
        assertEquals(Prefs.HINT_POS_TOP, p.popupHintPositionRaw());
        assertEquals(Prefs.HINT_POS_TOP_LEFT, p.dubeolsikHintPosition());
        assertEquals(Prefs.HINT_POS_LEFT, p.dubeolsikHintPositionRaw());
    }

    @Test
    public void dubeolsikHintAvoidsLongPressCornerOnOppositeCorner() {
        // 위쪽 가운데 → 오른쪽 위, 오른쪽 중간 → 오른쪽 아래: 겹치지 않는다
        Prefs p = prefs(Prefs.SWIPE_HINT, true, Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_TOP_RIGHT);
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, p.popupHintPosition());
        assertEquals(Prefs.HINT_POS_BOTTOM_LEFT, p.dubeolsikHintPosition());
        // 길게 누르기 힌트를 숨기면 그 자리를 써도 된다
        Prefs hidden = prefs(Prefs.SWIPE_HINT, true, Prefs.POPUP_HINT_HIDDEN, true,
                Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_TOP);
        assertEquals(Prefs.HINT_POS_TOP_RIGHT, hidden.dubeolsikHintPosition());
    }
}
