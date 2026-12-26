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

    /** 커서 100에서 시작해 한 글자씩 n번 지운다 (50ms마다, 소식은 10ms 뒤). */
    private void hold(int n) {
        u.endRun();
        u.startHold("0123456789abcdefghij", 100);
        for (int i = 0; i < n; i++) {
            u.holdTick(i * 50);
            u.onSelection(99 - i, 99 - i, i * 50 + 10);
        }
    }

    @Test
    public void holdingBackspaceCollectsCharacters() {
        hold(9);
        assertFalse(u.active());
        hold(12);
        assertEquals("89abcdefghij", u.before());
        assertFalse(u.onSelection(88, 88, 5000));
        assertTrue(u.onSelection(50, 50, 5010));   // 손을 뗀 뒤 커서를 앞으로 옮긴 것은 지운 것이 아니다
        assertFalse(u.active());
    }

    @Test
    public void holdingToleratesMergedAndLateNews() {
        u.startHold("0123456789abcdefghij", 100);
        u.holdTick(0);
        u.onSelection(95, 100, 5);   // 지우기 전의 선택 영역
        u.onSelection(95, 95, 10);   // 첫 번에 선택 영역을 지웠다
        u.holdTick(300);
        u.onSelection(89, 89, 350);   // 여러 번 지운 결과가 한 번에 왔다
        assertEquals("9abcdefghij", u.before());
    }

    @Test
    public void holdingBeyondWhatWasReadIsDropped() {
        hold(21);
        assertFalse(u.active());
        assertFalse(u.holding());
    }

    @Test
    public void typingWhileHoldingIsDropped() {
        hold(12);
        u.onSelection(89, 89, 600);
        assertFalse(u.active());
    }

    @Test
    public void holdingCollectsWords() {
        u.endRun();
        u.deletedInRun("world", 6, 0);
        assertFalse(u.active());
        u.deletedInRun("hello ", 6, 50);   // 커서 소식이 늦어 위치가 옛것이어도 앞 단어에서 센다
        assertEquals("hello world", u.before());
        assertFalse(u.onSelection(6, 6, 60));
        assertFalse(u.onSelection(0, 0, 70));
        assertFalse(u.settle());
        u.endRun();
        u.deletedInRun("next", 0, 1000);
        assertFalse(u.active());
    }

    @Test
    public void nothingIsKeptAfterHolding() {
        hold(12);
        assertTrue(u.holdsRun());
        assertFalse(u.settle());
        assertFalse(u.holdsRun());   // 읽어 둔 글은 놓고
        assertTrue(u.active());      // 칩의 글만 남는다
        assertTrue(u.onSelection(10, 10, 5000));
        assertFalse(u.active());
        assertFalse(u.holdsRun());
    }

    @Test
    public void selectingRightAfterHoldingIsDismissedOnSettle() {
        hold(12);
        u.onSelection(80, 88, 600);
        assertTrue(u.settle());
        assertFalse(u.active());
    }

    @Test
    public void clickAfterHoldingIsNotCountedAsDeleting() {
        hold(12);
        u.endRun();   // 입력란을 눌렀다
        assertTrue(u.onSelection(80, 80, 600));
        assertFalse(u.active());
    }

    @Test
    public void wordsAtDifferentPlacesAreNotJoined() {
        u.deletedInRun("0123456789", 20, 0);
        assertFalse(u.onSelection(20, 20, 10));
        assertTrue(u.onSelection(5, 5, 20));
        u.deletedInRun("word", 1, 200);
        assertFalse(u.active());
        assertFalse(u.onSelection(1, 1, 210));
    }

    @Test
    public void endingTheRunKeepsTheChip() {
        u.deletedInRun("0123456789", 20, 0);
        u.endRun();
        assertTrue(u.active());
        assertFalse(u.holdsRun());
    }

    @Test
    public void replacedSelectionRemembersWhatTookItsPlace() {
        u.replaced("123456789", "a", 6, 0);
        assertFalse(u.active());
        assertEquals("", u.inserted());
        u.replaced("0123456789", "a", 6, 0);
        assertEquals("a", u.inserted());
        assertFalse(u.onSelection(5, 15, 5));
        assertFalse(u.onSelection(6, 6, 10));
        assertTrue(u.onSelection(7, 7, 20));   // 이어서 입력했다
        assertEquals("", u.inserted());
        u.replaced("0123456789", "a", 6, 0);
        u.deleted("abcdefghij", "", 3, 0);   // 그 뒤에 지우기만 한 것과 섞이지 않는다
        assertEquals("", u.inserted());
    }

    @Test
    public void longRunIsJoinedInOrderAndSurvivesTheEnd() {
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < 500; i++) {
            String word = "w" + i + " ";
            all.insert(0, word);
            u.deletedInRun(word, 100_000, i);
        }
        assertTrue(u.active());
        u.endRun();
        assertFalse(u.holdsRun());
        assertEquals(all.toString(), u.before());
        u.deletedInRun("다음", 5, 10_000);   // 앞서 이어 지운 글과 섞이지 않는다
        assertFalse(u.active());
    }

    @Test
    public void tooLongRunIsDroppedAndStaysDropped() {
        String half = "a".repeat(DeleteUndo.MAX_LENGTH / 2);
        u.deletedInRun(half, 0, 0);
        u.deletedInRun(half, 0, 1);
        assertEquals(DeleteUndo.MAX_LENGTH, u.before().length());
        u.deletedInRun("b", 0, 2);
        assertFalse(u.active());
        u.deletedInRun("0123456789", 0, 3);   // 앞부분만 되돌리지 않는다
        assertFalse(u.active());
        u.endRun();
        u.deletedInRun("0123456789", 0, 4);
        assertEquals("0123456789", u.before());
    }

    @Test
    public void newDeletionAfterRunReplacesIt() {
        u.deletedInRun("0123456789 0123456789", 50, 0);
        u.deleted("abcdefghij", "", 40, 10);
        u.endRun();
        assertEquals("abcdefghij", u.before());
    }
}
