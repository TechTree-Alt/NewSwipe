package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.alternative_studios.newswipe.keyboard.CustomTheme;

import org.junit.Before;
import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 내 테마 보관함: 더하기·고치기·지우기·복제, 적용과 끄기, 저장 형식, 이름, 프리셋으로 주고받기. */
public class ThemeLibraryTest {
    private MapPrefs sp;
    private ThemeLibrary lib;

    private static final CustomTheme PINK = CustomTheme.DEFAULT.harmonized(0xFFE91E63, false).withBorder(2);
    private static final CustomTheme NIGHT = CustomTheme.DEFAULT.harmonized(0xFF2F62E8, true).withKeyAlpha(40);

    @Before
    public void setUp() {
        sp = new MapPrefs(new HashMap<>());
        lib = new ThemeLibrary(sp);
    }

    @Test
    public void addListGet() {
        assertTrue(lib.list().isEmpty());
        ThemeLibrary.Entry a = lib.add("분홍", PINK);
        ThemeLibrary.Entry b = lib.add("밤", NIGHT);
        assertNotEquals(a.id, b.id);
        List<ThemeLibrary.Entry> all = lib.list();
        assertEquals(2, all.size());
        assertEquals("새 테마가 맨 앞", b.id, all.get(0).id);
        assertEquals(a.id, all.get(1).id);
        assertEquals("분홍", lib.get(a.id).name);
        assertEquals(PINK, lib.get(a.id).theme);
        assertNull(lib.get("nope"));
        assertNull(lib.get(null));
        assertNull(lib.get(""));
        // 보관함의 값은 프리셋에 담기지 않는다
        for (String k : sp.getAll().keySet()) assertNull(k, PresetParts.partOf(k));
    }

    @Test
    public void updateAndRemove() {
        ThemeLibrary.Entry a = lib.add("분홍", PINK);
        assertTrue(lib.update(a.id, "진분홍", PINK.withBold(true)));
        assertEquals("진분홍", lib.get(a.id).name);
        assertTrue(lib.get(a.id).theme.bold);
        assertFalse(lib.update("missing", "x", PINK));
        lib.remove(a.id);
        assertNull(lib.get(a.id));
        assertEquals(0, lib.size());
        assertFalse(sp.getAll().containsKey(ThemeLibrary.ENTRY_PREFIX + a.id));
    }

    @Test
    public void applyAndRemoveActive() {
        ThemeLibrary.Entry a = lib.add("분홍", PINK);
        ThemeLibrary.Entry b = lib.add("밤", NIGHT);
        lib.apply(a);
        assertTrue(sp.getBoolean(Prefs.THEME_CUSTOM, false));
        assertEquals(a.id, lib.active().id);
        assertEquals(PINK, CustomTheme.fromValues(sp.getAll()));
        // 다른 테마를 적용하면 앞 테마의 값이 남지 않는다
        lib.apply(b);
        assertEquals(NIGHT, CustomTheme.fromValues(sp.getAll()));
        assertEquals(b.id, lib.active().id);

        // 쓰지 않는 테마를 지우면 그대로
        lib.remove(a.id);
        assertTrue(sp.getBoolean(Prefs.THEME_CUSTOM, false));
        // 쓰고 있는 테마를 지우면 내 테마가 꺼진다
        lib.remove(b.id);
        assertFalse(sp.getBoolean(Prefs.THEME_CUSTOM, false));
        assertNull(lib.active());
    }

    @Test
    public void turnOffKeepsValues() {
        ThemeLibrary.Entry a = lib.add("분홍", PINK);
        lib.apply(a);
        lib.turnOff();
        assertNull(lib.active());
        assertFalse(sp.getBoolean(Prefs.THEME_CUSTOM, false));
        assertEquals(PINK, CustomTheme.fromValues(sp.getAll()));
        assertEquals(a.id, sp.getString(Prefs.THEME_CUSTOM_ID, ""));
    }

    @Test
    public void duplicateGoesRightAfter() {
        ThemeLibrary.Entry a = lib.add("A", PINK);
        ThemeLibrary.Entry b = lib.add("B", NIGHT);   // 차례: B, A
        ThemeLibrary.Entry c = lib.duplicate(b.id, lib.copyName(b.name));
        assertNotNull(c);
        List<ThemeLibrary.Entry> all = lib.list();
        assertEquals(b.id, all.get(0).id);
        assertEquals(c.id, all.get(1).id);
        assertEquals(a.id, all.get(2).id);
        assertEquals("B (2)", c.name);
        assertEquals(NIGHT, c.theme);
        assertNull(lib.duplicate("missing", "x"));
    }

    @Test
    public void fullLibraryRefusesMore() {
        for (int i = 0; i < ThemeLibrary.MAX; i++) assertNotNull(lib.add("t" + i, PINK));
        assertTrue(lib.full());
        assertNull(lib.add("one more", PINK));
        assertNull(lib.duplicate(lib.list().get(0).id, "copy"));
        assertEquals(ThemeLibrary.MAX, lib.size());
    }

    @Test
    public void encodeDecode() {
        ThemeLibrary.Entry e = new ThemeLibrary.Entry("x", "줄\n바꿈 \\ 이름=값", NIGHT.withBold(true));
        ThemeLibrary.Entry d = ThemeLibrary.decode("x", ThemeLibrary.encode(e));
        assertNotNull(d);
        assertEquals("줄 바꿈 \\ 이름=값", d.name);   // 이름의 줄바꿈은 띄어쓰기로 (cleanName)
        assertEquals(e.theme, d.theme);
        assertNull(ThemeLibrary.decode("x", "something else"));
        assertNull(ThemeLibrary.decode("x", null));
        // 모르는 줄·잘못된 값은 버리고 없는 값은 기본값
        ThemeLibrary.Entry partial = ThemeLibrary.decode("y", "newswipe-theme 1\nname=부분\n" + CustomTheme.RADIUS + "=abc\nfoo=1\n"
                + CustomTheme.BOLD + "=true\n");
        assertNotNull(partial);
        assertEquals("부분", partial.name);
        assertEquals(CustomTheme.DEFAULT.radiusDp, partial.theme.radiusDp);
        assertTrue(partial.theme.bold);
    }

    @Test
    public void corruptEntriesAreSkipped() {
        ThemeLibrary.Entry a = lib.add("A", PINK);
        sp.edit().putString(ThemeLibrary.IDS, "BAD-ID," + a.id + ",ghost," + a.id).apply();
        List<ThemeLibrary.Entry> all = lib.list();
        assertEquals(1, all.size());
        assertEquals(a.id, all.get(0).id);
    }

    @Test
    public void adoptActive() {
        assertNull("내 테마를 쓰지 않으면 더하지 않는다", lib.adoptActive("가져온 테마"));
        // 프리셋·백업으로 테마 값만 들어왔다
        Map<String, Object> values = ThemeLibrary.presetValues(PINK);
        SharedEditor.putAll(sp, values);
        ThemeLibrary.Entry e = lib.adoptActive("가져온 테마");
        assertNotNull(e);
        assertEquals(PINK, e.theme);
        assertEquals(e.id, lib.active().id);
        assertNull("한 번만", lib.adoptActive("가져온 테마"));

        // 이어진 항목과 모양이 다르면(그 뒤에 다른 테마 값이 들어왔다) 새로 더한다
        SharedEditor.putAll(sp, NIGHT.toValues());
        ThemeLibrary.Entry f = lib.adoptActive("가져온 테마 2");
        assertNotNull(f);
        assertEquals(NIGHT, f.theme);
        assertEquals(PINK, lib.get(e.id).theme);
        assertEquals(f.id, lib.active().id);
    }

    @Test
    public void names() {
        assertEquals("내 테마 1", lib.nextName("내 테마"));
        lib.add("내 테마 1", PINK);
        lib.add("내 테마 2", PINK);
        assertEquals("내 테마 3", lib.nextName("내 테마"));
        assertEquals("내 테마 1 (2)", lib.copyName("내 테마 1"));
        lib.add("내 테마 1 (2)", PINK);
        assertEquals("내 테마 1 (3)", lib.copyName("내 테마 1 (2)"));
        String longName = "가나다라마바사아자차카타파하가나다라마바사아자차카타파하가나";
        assertEquals(ThemeLibrary.MAX_NAME, ThemeLibrary.cleanName(longName).length());
        assertTrue(lib.copyName(ThemeLibrary.cleanName(longName)).length() <= ThemeLibrary.MAX_NAME);
        assertFalse(ThemeLibrary.cleanName("   ").isEmpty());
        assertEquals("a b", ThemeLibrary.cleanName(" a\n\tb "));
    }

    @Test
    public void presetValuesAreThemePart() {
        Map<String, Object> v = ThemeLibrary.presetValues(NIGHT);
        for (String k : v.keySet()) assertEquals(k, PresetParts.THEME, PresetParts.partOf(k));
        assertEquals(NIGHT, ThemeLibrary.themeOf(v));
        // 내 테마를 켜지 않은 테마 부분은 내 테마가 아니다
        Map<String, Object> plain = new HashMap<>();
        plain.put(Prefs.THEME_MODE, Prefs.THEME_DARK);
        assertNull(ThemeLibrary.themeOf(plain));
    }

    /** 값 묶음을 설정에 쓴다 (Integer·Boolean). */
    private static final class SharedEditor {
        static void putAll(MapPrefs sp, Map<String, Object> values) {
            android.content.SharedPreferences.Editor ed = sp.edit();
            for (Map.Entry<String, Object> e : values.entrySet()) {
                if (e.getValue() instanceof Integer) ed.putInt(e.getKey(), (Integer) e.getValue());
                else if (e.getValue() instanceof Boolean) ed.putBoolean(e.getKey(), (Boolean) e.getValue());
            }
            ed.apply();
        }
    }
}
