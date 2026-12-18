package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.alternative_studios.newswipe.keyboard.Key;
import com.alternative_studios.newswipe.keyboard.KeyboardLayout;
import com.alternative_studios.newswipe.keyboard.SwipeCustom;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** 밀어서 기호 입력: 글자 키를 위·아래로 밀면 길게 누르기의 첫 번째 기호. 같은 방향의 다른 기능보다 먼저다. */
public class SwipeSymbolTest {
    private Locale saved;

    @Before
    public void korean() {
        saved = Locale.getDefault();
        Locale.setDefault(Locale.KOREAN);
    }

    @After
    public void restore() {
        Locale.setDefault(saved);
    }

    private static Prefs prefs(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return Prefs.detached(m);
    }

    private static Key find(KeyboardLayout layout, String label) {
        for (KeyboardLayout.Row row : layout.rows) for (Key k : row.keys) if (label.equals(k.slot())) return k;
        throw new AssertionError("no key " + label);
    }

    @Test
    public void offKeepsEverySwipe() {
        Prefs p = prefs();
        p.setPopupOverride(KeyboardLayout.GROUP_KO, "ㄱ", new String[]{"!", "?"});
        assertEquals(-1, p.swipeSymbolDir());
        assertEquals("ㄲ", SwipeCustom.get(p, true, "ㄱ", Key.SWIPE_DOWN));
    }

    @Test
    public void downTypesFirstSymbolBeforeDoubleConsonant() {
        Prefs p = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_DOWN);
        p.setPopupOverride(KeyboardLayout.GROUP_KO, "ㄱ", new String[]{"!", "?"});
        assertEquals("!", SwipeCustom.get(p, true, "ㄱ", Key.SWIPE_DOWN));
        assertFalse(SwipeCustom.hangulDownLocked(p, true, "ㄱ", Key.SWIPE_DOWN));   // 쌍자음 고정보다 기호가 먼저
        assertEquals(SwipeCustom.get(prefs(), true, "ㄱ", Key.SWIPE_UP), SwipeCustom.get(p, true, "ㄱ", Key.SWIPE_UP));   // 위쪽은 그대로
        assertEquals("!", find(KeyboardLayout.korean(p), "ㄱ").swipeText(Key.SWIPE_DOWN));
    }

    @Test
    public void upReplacesCustomSwipeUp() {
        Prefs p = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_UP);
        p.setPopupOverride(KeyboardLayout.GROUP_KO, "ㄹ", new String[]{"@"});
        assertEquals("@", SwipeCustom.get(p, true, "ㄹ", Key.SWIPE_UP));   // 기본 겹받침(ㄺ) 대신
        assertEquals("@", find(KeyboardLayout.korean(p), "ㄹ").swipeText(Key.SWIPE_UP));
        assertEquals("ㄲ", SwipeCustom.get(p, true, "ㄱ", Key.SWIPE_DOWN));   // 아래쪽 쌍자음은 그대로
    }

    @Test
    public void englishDownBeatsCapitals() {
        Prefs p = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_DOWN, Prefs.ENGLISH_SWIPE_UPPER, true);
        String first = KeyboardLayout.userPopup(p, false, "e")[0];
        assertEquals(first, SwipeCustom.get(p, false, "e", Key.SWIPE_DOWN));
        assertFalse(SwipeCustom.englishUpperSwipe(p, false, "e", Key.SWIPE_DOWN));
        assertEquals(first, find(KeyboardLayout.english(p), "e").swipeText(Key.SWIPE_DOWN));
        // 위로 밀기를 고르면 대문자 밀기는 그대로
        Prefs up = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_UP, Prefs.ENGLISH_SWIPE_UPPER, true);
        assertEquals("E", SwipeCustom.get(up, false, "e", Key.SWIPE_DOWN));
        assertEquals(first, SwipeCustom.get(up, false, "e", Key.SWIPE_UP));
    }

    @Test
    public void repeatOrNoneStillTypesSavedSymbol() {
        Prefs p = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_DOWN);
        p.setPopupOverride(KeyboardLayout.GROUP_KO, "ㄱ", new String[]{"!", "?"});
        p.setRepeatChar(KeyboardLayout.GROUP_KO, "ㄱ", true);
        assertEquals("!", SwipeCustom.get(p, true, "ㄱ", Key.SWIPE_DOWN));   // 연속 입력이어도 정해 둔 기호
        assertEquals("!", find(KeyboardLayout.korean(p), "ㄱ").swipeText(Key.SWIPE_DOWN));
        p.setRepeatChar(KeyboardLayout.GROUP_KO, "ㄱ", false);
        p.turnOffPopup(KeyboardLayout.GROUP_KO, "ㄱ");
        assertEquals("!", SwipeCustom.get(p, true, "ㄱ", Key.SWIPE_DOWN));   // 없음이어도 넣어 둔 기호
        assertEquals("!", find(KeyboardLayout.korean(p), "ㄱ").swipeText(Key.SWIPE_DOWN));
        assertFalse(SwipeCustom.hangulDownLocked(p, true, "ㄱ", Key.SWIPE_DOWN));
        // 기호를 고치지 않은 채 없음으로 끄면 기본 기호
        Prefs d = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_DOWN);
        String def = KeyboardLayout.userPopup(d, true, "ㄱ")[0];
        d.turnOffPopup(KeyboardLayout.GROUP_KO, "ㄱ");
        assertEquals(def, SwipeCustom.get(d, true, "ㄱ", Key.SWIPE_DOWN));
    }

    @Test
    public void longPressDoubledUsesOwnFirstSymbol() {
        Prefs p = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_DOWN, Prefs.LONG_PRESS_CONSONANT, true,
                Prefs.SWIPE_DOWN_CONSONANT, false);
        p.setPopupOverride(KeyboardLayout.GROUP_KO, "ㄱ", new String[]{"!", "?"});
        Key k = find(KeyboardLayout.korean(p), "ㄱ");
        assertEquals("ㄲ", k.popup[0]);   // 길게 누르기 맨 앞은 쌍자음
        assertEquals("!", k.swipeText(Key.SWIPE_DOWN));   // 밀면 정해 둔 첫 번째 기호
    }

    @Test
    public void commaPeriodAndDigitsAreNotLetterKeys() {
        Prefs p = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_UP);
        assertEquals(",", SwipeCustom.get(p, true, ".", Key.SWIPE_UP));   // 온점 키 위로 밀기 = 쉼표 그대로
        p.setPopupOverride(KeyboardLayout.GROUP_NUM, "1", new String[]{"!"});
        assertEquals(null, SwipeCustom.symbolSwipe(p, true, "1", Key.SWIPE_UP, null));
    }

    @Test
    public void symbolKeysUseTheirFirstSymbol() {
        Prefs p = prefs(Prefs.SWIPE_SYMBOL, Prefs.SWIPE_SYMBOL_UP);
        KeyboardLayout sym = KeyboardLayout.symbols(true, p);
        for (KeyboardLayout.Row row : sym.rows) {
            for (Key k : row.keys) {
                if (k.type != Key.CHAR || k.popup == null || k.popup.length == 0 || ",".equals(k.slot()) || ".".equals(k.slot())
                        || KeyboardLayout.isDigit(k.slot())) continue;
                assertEquals(k.slot(), k.popup[0], k.swipeText(Key.SWIPE_UP));
                return;
            }
        }
        throw new AssertionError("no symbol key with long-press symbols");
    }

    @Test
    public void noteExplainsConflicts() {
        assertEquals("", SwipeSymbolNote.text(prefs(), Prefs.SWIPE_SYMBOL_OFF));
        String down = SwipeSymbolNote.text(prefs(Prefs.ENGLISH_SWIPE_UPPER, true), Prefs.SWIPE_SYMBOL_DOWN);
        assertTrue(down, down.contains("쌍자음/이중모음 입력을 두 번 누르기 또는 길게 누르기로 변경해 주세요."));
        assertTrue(down, down.contains("'위로 밀기'로 변경해 주세요"));
        String consonantOnly = SwipeSymbolNote.text(prefs(Prefs.SWIPE_DOWN_VOWEL, false), Prefs.SWIPE_SYMBOL_DOWN);
        assertTrue(consonantOnly, consonantOnly.contains("쌍자음 입력을 두 번 누르기 또는 길게 누르기로 변경해 주세요."));
        assertFalse(consonantOnly, consonantOnly.contains("이중모음"));
        String up = SwipeSymbolNote.text(prefs(Prefs.SWIPE_PICK_MODE, Prefs.PICK_LETTER), Prefs.SWIPE_SYMBOL_UP);
        assertFalse(up, up.contains("추천 단어"));   // 추천 단어 밀기와 겹쳐도 따로 안내하지 않는다
        String oneFinger = SwipeSymbolNote.text(prefs("swipe_kb_one_down", "undo"), Prefs.SWIPE_SYMBOL_DOWN);
        assertFalse(oneFinger, oneFinger.contains("한 손가락"));
        assertFalse(up, up.contains("쌍자음"));
        assertNotNull(SwipeSymbolNote.modes()[Prefs.SWIPE_SYMBOL_DOWN]);
    }
}
