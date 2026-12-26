package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Looper;
import android.os.PersistableBundle;
import android.text.InputType;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import com.alternative_studios.newswipe.clipboard.ClipSwap;
import com.alternative_studios.newswipe.clipboard.ClipboardHistory;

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

/** 서식을 지키며 붙여넣기: 앱에는 고른 항목이 들어가고, 시스템 클립보드는 잠시 뒤 원래 내용으로 돌아온다. */
@RunWith(RobolectricTestRunner.class)
public class ClipSwapImeTest {
    private ServiceController<NewSwipeIME> controller;
    private NewSwipeIME ime;
    private ClipboardManager clipboard;
    /** 앱이 붙여넣기를 받았을 때 읽은 클립보드. */
    private ClipData.Item pasted;
    private int pastes;

    @Before
    public void setUp() {
        controller = Robolectric.buildService(NewSwipeIME.class).create();
        ime = controller.get();
        clipboard = (ClipboardManager) RuntimeEnvironment.getApplication().getSystemService(Context.CLIPBOARD_SERVICE);
        EditText field = new EditText(RuntimeEnvironment.getApplication());
        EditorInfo info = new EditorInfo();
        info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        BaseInputConnection ic = new BaseInputConnection(field, true) {
            @Override
            public boolean performContextMenuAction(int id) {
                if (id != android.R.id.paste) return false;
                pasted = clipboard.getPrimaryClip().getItemAt(0);
                pastes++;
                return true;
            }
        };
        info.packageName = "test";
        set("mStartedInputConnection", ic);
        set("mInputEditorInfo", info);
        idle(0);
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

    @After
    public void tearDown() {
        controller.destroy();
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private void userCopies(ClipData clip) {
        clipboard.setPrimaryClip(clip);
        idle(0);
    }

    private String current() {
        ClipData c = clipboard.getPrimaryClip();
        return c == null ? null : String.valueOf(c.getItemAt(0).getText());
    }

    @Test
    public void restoresPreviousClipAfterPaste() {
        ClipData before = ClipData.newHtmlText("x", "원래", "<b>원래</b>");
        PersistableBundle extras = new PersistableBundle();
        extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
        before.getDescription().setExtras(extras);
        userCopies(before);
        ime.onClipPasteFormatted("제목\n글", "<h1>제목</h1>글");
        assertEquals("<h1>제목</h1>글", pasted.getHtmlText());
        idle(ClipSwap.RESTORE_MS - 1);
        assertEquals("제목\n글", current());   // 앱이 늦게 읽어도 고른 항목이 나온다
        idle(1);
        assertEquals("원래", current());
        assertEquals("<b>원래</b>", clipboard.getPrimaryClip().getItemAt(0).getHtmlText());
        assertTrue(clipboard.getPrimaryClip().getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE"));
    }

    @Test
    public void pastingTwiceQuicklyRestoresTheOriginal() {
        userCopies(ClipData.newPlainText("x", "원래"));
        ime.onClipPasteFormatted("a\nb", null);
        idle(ClipSwap.RESTORE_MS - 100);
        ime.onClipPasteFormatted("c\nd", null);
        assertEquals("c\nd", pasted.getText().toString());
        idle(ClipSwap.RESTORE_MS - 100);
        assertEquals("c\nd", current());
        ime.onClipPasteFormatted("c\nd", null);   // 이미 담긴 글을 또 붙여 넣으면 되돌리는 때만 미룬다
        assertEquals(3, pastes);
        idle(ClipSwap.RESTORE_MS);
        assertEquals("원래", current());
    }

    @Test
    public void newCopyWins() {
        userCopies(ClipData.newPlainText("x", "원래"));
        ime.onClipPasteFormatted("a\nb", null);
        userCopies(ClipData.newPlainText("x", "새 글"));
        idle(ClipSwap.RESTORE_MS * 2);
        assertEquals("새 글", current());
    }

    @Test
    public void copyBeforeNextPasteIsWhatComesBack() {
        userCopies(ClipData.newPlainText("x", "원래"));
        ime.onClipPasteFormatted("a\nb", null);
        clipboard.setPrimaryClip(ClipData.newPlainText("x", "새 글"));   // 소식이 키보드에 닿기 전에
        ime.onClipPasteFormatted("c\nd", null);
        idle(ClipSwap.RESTORE_MS);
        assertEquals("새 글", current());
    }

    @Test
    public void emptyClipboardBecomesEmptyAgain() {
        clipboard.clearPrimaryClip();
        idle(0);
        ime.onClipPasteFormatted("a\nb", null);
        assertEquals("a\nb", pasted.getText().toString());
        idle(ClipSwap.RESTORE_MS);
        assertFalse(clipboard.hasPrimaryClip());
    }

    @Test
    public void currentClipIsPastedWithoutTouchingIt() {
        userCopies(ClipData.newPlainText("x", "a\nb"));
        ime.onClipPasteFormatted("a\nb", null);
        assertEquals(1, pastes);
        assertFalse(ClipSwap.isOwn(clipboard.getPrimaryClip()));
        idle(ClipSwap.RESTORE_MS);
        assertEquals("a\nb", current());
    }

    @Test
    public void imageComesBack() {
        Uri uri = Uri.parse("content://other.app/pic");
        userCopies(ClipData.newRawUri("x", uri));
        ime.onClipPasteFormatted("a\nb", null);
        idle(ClipSwap.RESTORE_MS);
        assertEquals(uri, clipboard.getPrimaryClip().getItemAt(0).getUri());
    }

    @Test
    public void closingKeyboardServiceRestoresAtOnce() {
        userCopies(ClipData.newPlainText("x", "원래"));
        ime.onClipPasteFormatted("a\nb", null);
        ime.onDestroy();
        assertEquals("원래", current());
        controller = Robolectric.buildService(NewSwipeIME.class).create();
    }

    @Test
    public void tapStillTypesTextOnly() {
        userCopies(ClipData.newPlainText("x", "원래"));
        ime.onClipPaste("a\nb");
        assertEquals(0, pastes);
        assertNull(pasted);
        assertEquals("원래", current());
    }

    private Object field(Object o, String name) {
        try {
            Field f = NewSwipeIME.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** 복사한 것이 기록에 들어갈 때까지 기다린 뒤 맨 앞 항목. */
    private ClipboardHistory.Item firstInHistory() throws Exception {
        ((java.util.concurrent.ExecutorService) field(ime, "io")).submit(() -> { }).get();
        return ((ClipboardHistory) field(ime, "clipHistory")).items(System.currentTimeMillis()).get(0);
    }

    /** 잘라 저장하는 긴 글에 자르기 전의 서식이 붙어 있으면, 붙여 넣을 때 보이는 것과 다른 글이 나온다. */
    @Test
    public void historyDropsFormattingOfTruncatedText() throws Exception {
        String fits = "a".repeat(ClipboardHistory.MAX_LENGTH);
        userCopies(ClipData.newHtmlText("x", fits, "<b>" + fits + "</b>"));
        assertEquals("<b>" + fits + "</b>", firstInHistory().html);
        String longer = "b".repeat(ClipboardHistory.MAX_LENGTH + 1);
        userCopies(ClipData.newHtmlText("x", longer, "<b>" + longer + "</b>"));
        assertEquals(ClipboardHistory.MAX_LENGTH, firstInHistory().text.length());
        assertNull(firstInHistory().html);
    }

    /** 기록과 칩을 모두 꺼도, 서식을 지키며 붙여 넣는 동안 새로 복사한 것은 지켜진다. */
    @Test
    public void newCopyWinsWithHistoryAndChipOff() {
        new Prefs(RuntimeEnvironment.getApplication()).raw().edit()
                .putBoolean(Prefs.CLIPBOARD_HISTORY, false).putBoolean(Prefs.CLIPBOARD_CHIP, false).commit();
        newCopyWins();
        restoresPreviousClipAfterPaste();
    }
}
