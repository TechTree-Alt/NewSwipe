package com.alternative_studios.newswipe.suggest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DeleteUndoTest {
    private final DeleteUndo u = new DeleteUndo();

    @Test
    public void remembersFromTenCharacters() {
        u.deleted("123456789", "", 0, 0);
        assertFalse(u.active());
        u.deleted("가나다라마바사아자차", "", 0, 0);
        assertTrue(u.active());
        u.deleted("12345", "67890", 0, 0);
        assertEquals("12345", u.before());
        assertEquals("67890", u.after());
        u.deleted("짧다", "", 0, 0);   // 이어서 조금 지우면 앞서 지운 것도 버린다
        assertFalse(u.active());
    }

    @Test
    public void countsEmojiAsOneCharacter() {
        u.deleted("😀😀😀😀😀😀😀😀😀", "", 0, 0);   // UTF-16으로는 18칸
        assertFalse(u.active());
    }

    @Test
    public void ignoresTooLongText() {
        u.deleted("a".repeat(DeleteUndo.MAX_LENGTH + 1), "", 0, 0);
        assertFalse(u.active());
    }

    @Test
    public void cursorLeavingDismisses() {
        u.deleted("1234567890", "", 5, 0);
        assertFalse(u.onSelection(5, 5, 10));
        assertFalse(u.onSelection(5, 5, 20));
        assertTrue(u.onSelection(6, 6, 30));   // 소식이 온 뒤에는 바로 거둔다
        assertFalse(u.active());
    }

    @Test
    public void selectingTextDismisses() {
        u.deleted("1234567890", "", 5, 0);
        u.onSelection(5, 5, 10);
        assertTrue(u.onSelection(5, 8, 20));
    }

    @Test
    public void lateNewsRightAfterDeletingIsTolerated() {
        u.deleted("1234567890", "", 5, 0);
        assertFalse(u.onSelection(5, 15, 10));   // 지우기 전의 선택 영역 소식이 늦게 왔다
        assertFalse(u.onSelection(5, 5, 20));
        assertFalse(u.settle());
        assertTrue(u.active());
    }

    @Test
    public void cursorMovedWhileWaitingIsDismissedOnSettle() {
        u.deleted("1234567890", "", 5, 0);
        assertFalse(u.onSelection(2, 2, 10));
        assertTrue(u.settle());
        assertFalse(u.active());
    }

    @Test
    public void unknownPositionAdoptsFirstNews() {
        u.deleted("1234567890", "", -1, 0);
        assertFalse(u.onSelection(-1, -1, 5));
        assertFalse(u.onSelection(7, 7, 10));
        assertTrue(u.onSelection(8, 8, 20));
    }

    @Test
    public void holdingCollectsWords() {
        u.startRun();
        u.deletedInRun("world", 6, 0);
        assertFalse(u.active());
        u.deletedInRun("hello ", 6, 50);   // 커서 소식이 늦어 위치가 옛것이어도 앞 단어에서 센다
        assertEquals("hello world", u.before());
        assertFalse(u.onSelection(6, 6, 60));
        assertFalse(u.onSelection(0, 0, 70));
        assertFalse(u.settle());
        u.startRun();
        u.deletedInRun("next", 0, 1000);
        assertFalse(u.active());
    }
}
