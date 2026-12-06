package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UndoHistoryTest {
    @Test
    public void undoesInReverseOrder() {
        UndoHistory<String> h = new UndoHistory<>(10);
        assertFalse(h.canUndo());
        h.record("a");
        h.record("b");
        assertTrue(h.canUndo());
        assertEquals("b", h.undo());
        assertEquals("a", h.undo());
        assertNull(h.undo());
    }

    @Test
    public void oneTouchIsOneStep() {
        UndoHistory<String> h = new UndoHistory<>(10);
        h.record("start");
        h.touchDown();   // 슬라이더를 끄는 동안 여러 번 바뀐다
        h.record("v1");
        h.record("v2");
        h.record("v3");
        h.touchUp();
        h.record("dialog");   // 터치 밖(창)에서 바뀐 것은 새 단계
        assertEquals("dialog", h.undo());
        assertEquals("v1", h.undo());   // 끌기 전 모습
        assertEquals("start", h.undo());
    }

    @Test
    public void undoStartsNewStepWithinTouch() {
        UndoHistory<String> h = new UndoHistory<>(10);
        h.touchDown();
        h.record("a");
        assertEquals("a", h.undo());
        h.record("b");
        assertTrue(h.canUndo());
    }

    @Test
    public void keepsOnlyNewestSteps() {
        UndoHistory<Integer> h = new UndoHistory<>(3);
        for (int i = 0; i < 5; i++) h.record(i);
        assertEquals(Integer.valueOf(4), h.undo());
        assertEquals(Integer.valueOf(3), h.undo());
        assertEquals(Integer.valueOf(2), h.undo());
        assertNull(h.undo());
    }
}
