package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.Selection;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.EditText;

import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.suggest.DeleteUndo;
import com.alternative_studios.newswipe.ui.ClipChip;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;

import java.lang.reflect.Field;
import java.time.Duration;

/** '삭제 취소' 칩: 실제 키보드 서비스에 흉내 낸 입력란을 붙여 지우기 → 칩 → 되돌리기를 확인한다. */
@RunWith(RobolectricTestRunner.class)
public class DeleteUndoImeTest {
    private static final long LAG_MS = 20;   // 입력란의 커서 소식이 늦게 오는 만큼

    private ServiceController<NewSwipeIME> controller;
    private NewSwipeIME ime;
    private InputConnection ic;
    private EditText field;
    private int lastStart, lastEnd;
    private int deleteKeys, deleteRequests;   // 입력란이 받은 지우기 키와 deleteSurroundingText의 수
    private int emptyChecks;   // 비었는지 보려고 커서 앞 한 글자를 물은 수

    @Before
    public void setUp() {
        controller = Robolectric.buildService(NewSwipeIME.class).create();
        ime = controller.get();
        field = new EditText(RuntimeEnvironment.getApplication());
    }

    @After
    public void tearDown() {
        controller.destroy();
    }

    private void start(String text, int selStart, int selEnd, int inputType) {
        field.setText(text);
        if (selStart >= 0) Selection.setSelection(field.getText(), selStart, selEnd);
        lastStart = selStart;
        lastEnd = selEnd;
        ic = new BaseInputConnection(field, true) {
            @Override
            public android.text.Editable getEditable() {
                return field.getText();
            }

            @Override
            public CharSequence getTextBeforeCursor(int n, int flags) {
                if (n == 1) emptyChecks++;
                return super.getTextBeforeCursor(n, flags);
            }

            @Override
            public boolean sendKeyEvent(KeyEvent e) {   // Ctrl+Z는 모르고 지우기 키만 아는 앱
                if (e.getAction() != KeyEvent.ACTION_DOWN || e.getKeyCode() != KeyEvent.KEYCODE_DEL) return true;
                deleteKeys++;
                int at = Selection.getSelectionStart(getEditable());
                if (at > 0) getEditable().delete(Character.offsetByCodePoints(getEditable(), at, -1), at);
                tell();
                return true;
            }

            @Override
            public boolean commitText(CharSequence t, int c) {
                boolean ok = super.commitText(t, c);
                tell();
                return ok;
            }

            @Override
            public boolean setComposingText(CharSequence t, int c) {
                boolean ok = super.setComposingText(t, c);
                tell();
                return ok;
            }

            @Override
            public boolean deleteSurroundingText(int b, int a) {
                deleteRequests++;
                boolean ok = super.deleteSurroundingText(b, a);
                tell();
                return ok;
            }

            @Override
            public boolean setSelection(int s, int e) {
                boolean ok = super.setSelection(s, e);
                tell();
                return ok;
            }
        };
        EditorInfo info = new EditorInfo();
        info.packageName = "test";
        info.inputType = inputType;
        info.initialSelStart = selStart;
        info.initialSelEnd = selEnd;
        set("mStartedInputConnection", ic);
        set("mInputEditorInfo", info);
        ime.setInputView(ime.onCreateInputView());
        ime.onStartInput(info, false);
        ime.onStartInputView(info, false);
        idle(50);
    }

    /** 앱이 커서 위치를 조금 늦게 알려 온다. */
    private void tell() {
        int s = Selection.getSelectionStart(field.getText()), e = Selection.getSelectionEnd(field.getText());
        int c = BaseInputConnection.getComposingSpanStart(field.getText()), d = BaseInputConnection.getComposingSpanEnd(field.getText());
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (s == lastStart && e == lastEnd) return;
            int os = lastStart, oe = lastEnd;
            lastStart = s;
            lastEnd = e;
            ime.onUpdateSelection(os, oe, s, e, c, d);
        }, LAG_MS);
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private void startText(String text) {
        start(text, text.length(), text.length(), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    }

    /** 시스템이 정해 주는 입력 연결을 흉내 낸 것으로 바꾼다. */
    private void set(String name, Object value) {
        try {
            Field f = android.inputmethodservice.InputMethodService.class.getDeclaredField(name);
            f.setAccessible(true);
            f.set(ime, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Object get(Object o, Class<?> c, String name) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private DeleteUndo undo() {
        return (DeleteUndo) get(ime, NewSwipeIME.class, "deleteUndo");
    }

    private boolean chipShown() {
        View slot = (View) get(ime, NewSwipeIME.class, "clipChipSlot");
        View suggest = (View) get(ime, NewSwipeIME.class, "suggestBar");
        boolean shown = slot.getVisibility() == View.VISIBLE && undo().active();
        if (shown) assertEquals("추천 단어보다 먼저 보인다", View.GONE, suggest.getVisibility());
        return shown;
    }

    private void tapChip() {
        ((ClipChip) get(ime, NewSwipeIME.class, "clipChip")).performClick();
        idle(100);
    }

    /** ⌫를 길게 눌러 n번 되풀이한다. */
    private void hold(int n, boolean word) {
        press();
        for (int i = 0; i < n; i++) {
            ime.onDeleteRepeat(word);
            idle(50);
        }
    }

    /** ⌫를 새로 눌렀다. */
    private void press() {
        ime.onKeyPress(deleteKey());
    }

    private com.alternative_studios.newswipe.keyboard.Key deleteKey() {
        com.alternative_studios.newswipe.keyboard.KeyboardLayout l =
                com.alternative_studios.newswipe.keyboard.KeyboardLayout.korean(new Prefs(RuntimeEnvironment.getApplication()));
        for (com.alternative_studios.newswipe.keyboard.KeyboardLayout.Row r : l.rows) {
            for (com.alternative_studios.newswipe.keyboard.Key k : r.keys) {
                if (k.type == com.alternative_studios.newswipe.keyboard.Key.DELETE) return k;
            }
        }
        throw new AssertionError();
    }

    /** 지운 글을 붙잡고 있는 곳이 하나도 없는지. */
    private void assertNothingKept() {
        assertFalse(undo().active());
        assertNull(get(undo(), DeleteUndo.class, "before"));
        assertNull(get(undo(), DeleteUndo.class, "after"));
        assertNull(get(undo(), DeleteUndo.class, "holdText"));
        assertEquals(0, get(undo(), DeleteUndo.class, "runLength"));
        assertTrue(((java.util.Collection<?>) get(undo(), DeleteUndo.class, "runParts")).isEmpty());
    }

    @Test
    public void swipeToLineStart() {
        String text = "첫 줄\n오늘은 날씨가 아주 좋습니다";
        startText(text);
        press();
        ime.onKeyFunction(null, SwipeAction.DELETE_LINE_START);
        idle(50);
        assertEquals("첫 줄\n", field.getText().toString());
        assertTrue(chipShown());
        idle(5000);
        assertTrue(chipShown());
        tapChip();
        assertEquals(text, field.getText().toString());
        assertEquals(text.length(), Selection.getSelectionEnd(field.getText()));
        assertFalse(chipShown());
        assertNothingKept();
    }

    @Test
    public void selectionAndMinimumLength() {
        start("0123456789abcde", 2, 12, InputType.TYPE_CLASS_TEXT);
        press();
        ime.onKeyFunction(null, SwipeAction.BACKSPACE);
        idle(600);
        assertEquals("01cde", field.getText().toString());
        assertTrue(chipShown());
        tapChip();
        assertEquals("0123456789abcde", field.getText().toString());
        assertEquals(12, Selection.getSelectionEnd(field.getText()));

        start("0123456789abcde", 2, 11, InputType.TYPE_CLASS_TEXT);   // 9자
        press();
        ime.onKeyFunction(null, SwipeAction.BACKSPACE);
        idle(600);
        assertFalse(chipShown());
        assertNothingKept();
    }

    @Test
    public void deleteLineKeepsCursorPlace() {
        start("앞줄\n0123456789abcde\n뒷줄", 8, 8, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        press();
        ime.onKeyFunction(null, SwipeAction.DELETE_LINE);
        idle(50);
        assertEquals("앞줄\n\n뒷줄", field.getText().toString());
        assertTrue(chipShown());
        tapChip();
        assertEquals("앞줄\n0123456789abcde\n뒷줄", field.getText().toString());
        assertEquals(8, Selection.getSelectionEnd(field.getText()));
    }

    @Test
    public void holdingBackspace() {
        String text = "가나다라마바사 아자차카😀타파하";
        startText(text);
        hold(9, false);
        assertFalse(chipShown());
        hold(9, false);   // 손을 떼었다 다시 누르면 새로 센다
        assertFalse(chipShown());
        startText(text);
        hold(12, false);
        assertTrue(chipShown());
        assertEquals(12, text.codePointCount(0, text.length()) - field.getText().toString().codePointCount(0, field.length()));
        idle(600);
        assertNull("손을 떼면 읽어 둔 글은 놓는다", get(undo(), DeleteUndo.class, "holdText"));
        assertTrue(chipShown());
        tapChip();
        assertEquals(text, field.getText().toString());
        assertNothingKept();
    }

    @Test
    public void holdingBackspaceWithSelection() {
        start("0123456789abcdefghij", 14, 18, InputType.TYPE_CLASS_TEXT);
        hold(8, false);   // 선택한 4자 + 7자
        assertEquals("0123456ij", field.getText().toString());
        assertTrue(chipShown());
        tapChip();
        assertEquals("0123456789abcdefghij", field.getText().toString());
    }

    @Test
    public void holdingBackspaceWhileComposing() {
        startText("일이삼사오육칠팔구십");
        ime.onKeySwipe(null, "ㅎ");
        ime.onKeySwipe(null, "ㅏ");
        ime.onKeySwipe(null, "ㄴ");
        idle(50);
        assertEquals("일이삼사오육칠팔구십한", field.getText().toString());
        hold(13, false);
        assertEquals("", field.getText().toString());
        assertTrue(chipShown());
        tapChip();
        assertEquals("일이삼사오육칠팔구십한", field.getText().toString());
    }

    @Test
    public void holdingDeletesWords() {
        startText("one two three four");
        hold(3, true);
        assertTrue(chipShown());
        String left = field.getText().toString();
        idle(2000);
        assertEquals(0, get(undo(), DeleteUndo.class, "runLength"));
        assertTrue(((java.util.Collection<?>) get(undo(), DeleteUndo.class, "runParts")).isEmpty());
        assertTrue(left.length() <= 8);
        tapChip();
        assertEquals("one two three four", field.getText().toString());
    }

    @Test
    public void undoWhileStillHoldingDoesNotDuplicate() {
        startText("one two three four");
        hold(3, true);
        tapChip();
        ime.onDeleteRepeat(true);   // 손을 떼지 않았다
        idle(50);
        assertFalse(chipShown());
        assertEquals("one two three ".trim(), field.getText().toString().trim());
    }

    @Test
    public void typingAndMovingTheCursorDismiss() {
        startText("0123456789abcde");
        press();
        ime.onKeyFunction(null, SwipeAction.DELETE_LINE_START);
        idle(50);
        assertTrue(chipShown());
        ime.onKeySwipe(null, "a");
        assertFalse(chipShown());
        assertNothingKept();

        startText("앞줄\n0123456789abcde");
        press();
        ime.onKeyFunction(null, SwipeAction.DELETE_LINE_START);
        idle(50);
        assertTrue(chipShown());
        ic.setSelection(1, 1);   // 입력란을 눌러 커서를 옮겼다
        idle(50);
        assertFalse(chipShown());
        assertNothingKept();
    }

    @Test
    public void nothingIsKeptAfterLeaving() {
        startText("0123456789abcde");
        hold(12, false);
        assertTrue(chipShown());
        ime.onFinishInputView(false);
        assertNothingKept();
        startText("0123456789abcde");
        hold(12, false);
        ime.onFinishInput();
        assertNothingKept();
        startText("0123456789abcde");
        hold(5, false);   // 칩이 뜨지 않은 채 손을 떼었다
        idle(600);
        assertNothingKept();
    }

    @Test
    public void passwordsAndSwitchedOff() {
        start("0123456789abcde", 15, 15, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        hold(12, false);
        assertNothingKept();

        startText("0123456789abcde");
        hold(12, false);
        assertTrue(chipShown());
        new Prefs(RuntimeEnvironment.getApplication()).raw().edit().putBoolean(Prefs.DELETE_UNDO_CHIP, false).commit();
        idle(100);
        assertNothingKept();
        startText("0123456789abcde");
        hold(12, false);
        assertNothingKept();
    }

    @Test
    public void deletedTextIsNeverStored() {
        startText("절대남으면안되는글자들입니다");
        hold(12, false);
        assertTrue(chipShown());
        assertFalse(new Prefs(RuntimeEnvironment.getApplication()).raw().getAll().toString().contains("남으면안되는"));
    }

    private static final String REPLACE = "helo 0123456789abc 끝";   // 5~18이 선택 영역
    private static final int TEXT = InputType.TYPE_CLASS_TEXT;

    private void assertReplacedAndRestored(String replacedWith) {
        idle(600);
        assertEquals("helo " + replacedWith + " 끝", field.getText().toString());
        assertTrue(chipShown());
        tapChip();
        assertEquals(REPLACE, field.getText().toString());
        assertEquals(18, Selection.getSelectionEnd(field.getText()));
        assertEquals("조합 영역이 남지 않는다", -1, BaseInputConnection.getComposingSpanStart(field.getText()));
        assertNothingKept();
        ime.onKeySwipe(null, "ㅏ");   // 되돌린 뒤의 입력은 앞 글자와 섞이지 않는다
        idle(50);
        assertEquals("helo 0123456789abcㅏ 끝", field.getText().toString());
    }

    @Test
    public void replacingSelectionByTyping() {
        start(REPLACE, 5, 18, TEXT);
        ime.onKeySwipe(null, "ㅎ");   // 조합 중인 한글
        assertReplacedAndRestored("ㅎ");
        start(REPLACE, 18, 5, TEXT);   // 거꾸로 선택했다
        ime.onKeySwipe(null, "a");
        assertReplacedAndRestored("a");
        start(REPLACE, 5, 18, TEXT);
        ime.onKeySwipe(null, ".");
        assertReplacedAndRestored(".");
    }

    @Test
    public void replacingSelectionBySpace() {
        start(REPLACE, 5, 18, TEXT);
        ime.onKeyFunction(null, SwipeAction.SPACE);
        assertReplacedAndRestored(" ");
    }

    @Test
    public void replaceChipGoesAwayWhenTypingGoesOn() {
        start(REPLACE, 5, 18, TEXT);
        ime.onKeySwipe(null, "ㅎ");
        assertTrue(chipShown());
        ime.onKeySwipe(null, "ㅏ");
        assertFalse(chipShown());
        assertNothingKept();
        idle(600);
        assertEquals("helo 하 끝", field.getText().toString());

        start(REPLACE, 5, 18, TEXT);
        ime.onKeySwipe(null, "ㅎ");
        press();
        ime.onKeyFunction(null, SwipeAction.BACKSPACE);
        assertFalse(chipShown());
        assertNothingKept();
    }

    @Test
    public void shortOrHiddenSelectionIsNotOffered() {
        start(REPLACE, 5, 14, TEXT);   // 9자
        ime.onKeySwipe(null, "a");
        idle(600);
        assertNothingKept();
        start(REPLACE, 5, 18, TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ime.onKeySwipe(null, "a");
        idle(600);
        assertNothingKept();
    }

    @Test
    public void replaceUndoLeavesChangedFieldAlone() {
        start(REPLACE, 5, 18, TEXT);
        ime.onKeySwipe(null, "a");
        idle(600);
        field.getText().replace(5, 6, "X");   // 커서는 그대로인 채 앱이 글자를 바꿨다
        Selection.setSelection(field.getText(), 6);
        tapChip();
        assertEquals("helo X 끝", field.getText().toString());
        assertNothingKept();
    }

    private void backspace() {
        press();
        ime.onKeyFunction(null, SwipeAction.BACKSPACE);
        idle(50);
    }

    /** 빈 입력란에 지우기 키를 보내면 포커스가 풀리는 앱이 있다: 키 대신 지우기 요청만 보낸다. */
    @Test
    public void emptyFieldGetsNoDeleteKey() {
        start("", 0, 0, TEXT);
        backspace();
        hold(3, false);
        assertEquals(0, deleteKeys);
        assertEquals(4, deleteRequests);

        start("가나", 2, 2, TEXT);
        hold(5, false);   // 지우다가 비게 된 뒤로는 키를 보내지 않는다
        assertEquals("", field.getText().toString());
        assertEquals(2, deleteKeys);

        start("가나", 0, 2, TEXT);
        hold(3, false);   // 전체 선택을 지워 비게 된 뒤에도
        assertEquals("", field.getText().toString());
        assertEquals(2, deleteKeys);
    }

    /** ⌫를 누르고 있는 동안 글자가 넉넉히 남아 있으면 비었는지 앱에 묻지 않는다. */
    @Test
    public void holdingDoesNotAskTheAppEveryTime() {
        start("가".repeat(60), 60, 60, TEXT);
        hold(30, false);
        assertEquals(30, deleteKeys);
        assertTrue("처음 한 번만 묻는다: " + emptyChecks, emptyChecks <= 1);
        hold(35, false);   // 얼마 남지 않으면 묻고, 비었으면 키를 보내지 않는다
        assertEquals("", field.getText().toString());
        assertEquals(60, deleteKeys);
    }

    /** 글이나 커서 위치를 알려 주지 않는 입력란은 비었는지 알 수 없으므로 예전처럼 지우기 키를 보낸다. */
    @Test
    public void unknownFieldStillGetsDeleteKey() {
        start("", 0, 0, InputType.TYPE_NULL);
        backspace();
        assertEquals(1, deleteKeys);
        start("", -1, -1, TEXT);
        backspace();
        assertEquals(2, deleteKeys);
        assertEquals(0, deleteRequests);
    }

    /** 문단마다 입력란이 따로인 편집기(노션 등)는 문단 맨 앞에서 지우기 키를 받아 윗문단과 합친다. */
    @Test
    public void paragraphStartStillGetsDeleteKey() {
        start("문단", 0, 0, TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        backspace();
        assertEquals(1, deleteKeys);
        start("", 0, 0, TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT);
        backspace();   // 웹 편집기의 빈 문단
        assertEquals(2, deleteKeys);
        assertEquals(0, deleteRequests);

        start("", 0, 0, TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        backspace();   // 웹이 아닌 여러 줄 입력란(채팅 등)과 웹의 한 줄 입력란은 비었으면 키를 보내지 않는다
        start("", 0, 0, TEXT | InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT);
        backspace();
        assertEquals(2, deleteKeys);
        assertEquals(2, deleteRequests);
    }
}
