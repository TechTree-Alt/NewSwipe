package com.alternative_studios.newswipe;

import android.content.SharedPreferences;

import com.alternative_studios.newswipe.keyboard.CustomTheme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 내 테마 보관함: 사용자가 만들거나 가져온 테마({@link CustomTheme})들과 이름.
 *
 * <p>설정 파일에 테마마다 한 값({@link #ENTRY_PREFIX} + id)과 차례({@link #IDS})로 저장한다. 그래서 설정 백업에 함께 담기고(값마다
 * 길이 한도 안), 프리셋에는 담기지 않는다 (이름이 "theme_"로 시작하지 않아 PresetParts의 어느 부분에도 들지 않는다: 프리셋을
 * 적용해도 보관함은 그대로다). 쓰고 있는 테마는 보관함과 따로 {@link Prefs#THEME_CUSTOM}·{@link CustomTheme#PREFIX} 값에 있어,
 * 키보드는 보관함을 읽지 않는다.
 *
 * <p>테마를 다른 사람과 주고받을 때는 프리셋 코드({@link PresetCode})를 쓴다: 테마 부분만 담은 프리셋이다 ({@link #exportPreset},
 * {@link #themeOf}).
 *
 * <p>설정을 읽고 쓰는 SharedPreferences만 쓰므로 MapPrefs로 순수 JUnit에서 시험한다.
 */
final class ThemeLibrary {
    static final String IDS = "user_theme_ids";
    static final String ENTRY_PREFIX = "user_theme_";
    /** 보관함에 둘 수 있는 테마 수. */
    static final int MAX = 60;
    static final int MAX_NAME = 30;
    private static final String HEADER = "newswipe-theme 1";

    /** 보관함의 테마 하나. */
    static final class Entry {
        final String id, name;
        final CustomTheme theme;

        Entry(String id, String name, CustomTheme theme) {
            this.id = id;
            this.name = name;
            this.theme = theme;
        }
    }

    /** 보관함이나 쓰고 있는 테마를 바꾼 횟수 (프로세스 안). 테마 화면이 돌아왔을 때 다시 그릴지 정한다. */
    static int changes;

    private final SharedPreferences sp;

    ThemeLibrary(SharedPreferences sp) {
        this.sp = sp;
    }

    // ---------------------------------------------------------------- 읽기

    /** 보관함의 테마들 (보이는 차례). 읽지 못하는 것은 건너뛴다. */
    List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        for (String id : ids()) {
            Entry e = get(id);
            if (e != null) out.add(e);
        }
        return out;
    }

    Entry get(String id) {
        if (id == null || id.isEmpty()) return null;
        return decode(id, sp.getString(ENTRY_PREFIX + id, null));
    }

    int size() {
        return list().size();
    }

    boolean full() {
        return size() >= MAX;
    }

    private List<String> ids() {
        String s = sp.getString(IDS, "");
        List<String> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String id : s.split(",")) if (validId(id) && !out.contains(id)) out.add(id);
        return out;
    }

    private static boolean validId(String id) {
        if (id.isEmpty() || id.length() > 24) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9'))) return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- 쓰기

    /** 새 테마를 맨 앞에 더한다. 보관함이 가득 찼으면 null. */
    Entry add(String name, CustomTheme theme) {
        if (full()) return null;
        String id = newId();
        Entry e = new Entry(id, cleanName(name), theme);
        List<String> ids = ids();
        ids.add(0, id);
        sp.edit().putString(ENTRY_PREFIX + id, encode(e)).putString(IDS, String.join(",", ids)).apply();
        changes++;
        return e;
    }

    /** 있는 테마의 이름·모양을 바꾼다. 없으면 false. */
    boolean update(String id, String name, CustomTheme theme) {
        if (get(id) == null) return false;
        sp.edit().putString(ENTRY_PREFIX + id, encode(new Entry(id, cleanName(name), theme))).apply();
        changes++;
        return true;
    }

    /** 테마를 지운다. 쓰고 있던 테마면 내 테마를 끈다 (키보드는 고른 디자인 모드로 돌아간다). */
    void remove(String id) {
        List<String> ids = ids();
        ids.remove(id);
        SharedPreferences.Editor ed = sp.edit().remove(ENTRY_PREFIX + id).putString(IDS, String.join(",", ids));
        if (id.equals(sp.getString(Prefs.THEME_CUSTOM_ID, ""))) {
            ed.putBoolean(Prefs.THEME_CUSTOM, false).remove(Prefs.THEME_CUSTOM_ID);
        }
        ed.apply();
        changes++;
    }

    /** 테마를 복제해 원래 테마 바로 뒤에 둔다. 없거나 가득 찼으면 null. */
    Entry duplicate(String id, String copyName) {
        Entry src = get(id);
        if (src == null || full()) return null;
        String nid = newId();
        Entry e = new Entry(nid, cleanName(copyName), src.theme);
        List<String> ids = ids();
        int at = ids.indexOf(id);
        ids.add(at < 0 ? 0 : at + 1, nid);
        sp.edit().putString(ENTRY_PREFIX + nid, encode(e)).putString(IDS, String.join(",", ids)).apply();
        changes++;
        return e;
    }

    // ---------------------------------------------------------------- 쓰고 있는 테마

    /** 테마를 키보드에 적용한다: 내 테마를 켜고 그 테마의 값을 쓰고 있는 테마 자리에 쓴다. */
    void apply(Entry e) {
        SharedPreferences.Editor ed = sp.edit().putBoolean(Prefs.THEME_CUSTOM, true).putString(Prefs.THEME_CUSTOM_ID, e.id);
        for (String k : sp.getAll().keySet()) if (CustomTheme.isKey(k)) ed.remove(k);
        for (Map.Entry<String, Object> v : e.theme.toValues().entrySet()) {
            Object o = v.getValue();
            if (o instanceof Integer) ed.putInt(v.getKey(), (Integer) o);
            else if (o instanceof Boolean) ed.putBoolean(v.getKey(), (Boolean) o);
        }
        ed.apply();
        changes++;
    }

    /** 내 테마를 끈다 (값과 보관함은 그대로 두어 다시 켜면 돌아온다). */
    void turnOff() {
        sp.edit().putBoolean(Prefs.THEME_CUSTOM, false).apply();
        changes++;
    }

    /** 쓰고 있는 테마의 보관함 항목 (내 테마를 쓰지 않거나 보관함에 없으면 null). */
    Entry active() {
        if (!sp.getBoolean(Prefs.THEME_CUSTOM, false)) return null;
        return get(sp.getString(Prefs.THEME_CUSTOM_ID, ""));
    }

    /**
     * 내 테마를 쓰고 있는데 보관함에 그 모양이 없으면(프리셋·백업으로 테마 값만 들어왔거나, 이어진 항목을 그 뒤에 고쳐 모양이 다를 때) 그
     * 테마를 name으로 보관함에 더하고 쓰고 있는 테마로 잇는다. 더했으면 그 항목, 아니면 null.
     */
    Entry adoptActive(String name) {
        if (!sp.getBoolean(Prefs.THEME_CUSTOM, false) || full()) return null;
        CustomTheme now = CustomTheme.fromValues(sp.getAll());
        Entry linked = active();
        if (linked != null && linked.theme.equals(now)) return null;
        Entry e = add(name, now);
        if (e != null) sp.edit().putString(Prefs.THEME_CUSTOM_ID, e.id).apply();
        return e;
    }

    // ---------------------------------------------------------------- 이름

    /** "내 테마 1", "내 테마 2"처럼 보관함에 아직 없는 이름. */
    String nextName(String base) {
        java.util.Set<String> used = new java.util.HashSet<>();
        for (Entry e : list()) used.add(e.name);
        for (int i = 1; ; i++) {
            String n = base + " " + i;
            if (!used.contains(n)) return n;
        }
    }

    /** 복제본 이름: "이름 (2)"처럼 보관함에 없는 이름. */
    String copyName(String name) {
        java.util.Set<String> used = new java.util.HashSet<>();
        for (Entry e : list()) used.add(e.name);
        String base = name.replaceFirst(" \\(\\d+\\)$", "");
        for (int i = 2; ; i++) {
            String n = base + " (" + i + ")";
            if (n.length() > MAX_NAME) n = base.substring(0, Math.max(0, MAX_NAME - 5)) + " (" + i + ")";
            if (!used.contains(n)) return n;
        }
    }

    static String cleanName(String name) {
        String n = name == null ? "" : name.replaceAll("[\\r\\n\\t]+", " ").trim();
        if (n.length() > MAX_NAME) n = n.substring(0, MAX_NAME).trim();
        return n.isEmpty() ? L.t("내 테마", "My theme") : n;
    }

    private static int idCounter;

    /** 짧은 id (시각과 차례를 36진수로): 다른 기기에서 만든 테마의 id와 겹치기 어렵다. */
    private static synchronized String newId() {
        idCounter = (idCounter + 1) % 1296;
        long t = System.currentTimeMillis();
        return Long.toString(t, 36) + Integer.toString(idCounter + 1296, 36).substring(1)
                + Integer.toString((int) (Math.random() * 1296) + 1296, 36).substring(1);
    }

    // ---------------------------------------------------------------- 저장 형식

    /**
     * 한 테마를 글로: 첫 줄 머리, 다음 줄부터 "이름=값" (이름은 name, 값은 CustomTheme의 값 이름). 이름 안의 줄바꿈·\는 \n·\\로.
     */
    static String encode(Entry e) {
        StringBuilder b = new StringBuilder(HEADER).append('\n');
        b.append("name=").append(escape(e.name)).append('\n');
        for (Map.Entry<String, Object> v : e.theme.toValues().entrySet()) {
            b.append(v.getKey()).append('=').append(v.getValue()).append('\n');
        }
        return b.toString();
    }

    /** {@link #encode}의 반대. 머리가 다르거나 읽지 못하면 null. 모르는 값은 버리고, 없는 값은 기본값이다. */
    static Entry decode(String id, String s) {
        if (s == null || !s.startsWith(HEADER + "\n")) return null;
        String name = "";
        Map<String, Object> values = new HashMap<>();
        for (String line : s.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq), v = line.substring(eq + 1);
            if ("name".equals(k)) {
                name = unescape(v);
            } else if (CustomTheme.isKey(k)) {
                if ("true".equals(v) || "false".equals(v)) {
                    values.put(k, Boolean.parseBoolean(v));
                } else {
                    try {
                        values.put(k, Integer.parseInt(v));
                    } catch (NumberFormatException ignored) {
                        // 버린다
                    }
                }
            }
        }
        return new Entry(id, cleanName(name), CustomTheme.fromValues(values));
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\n", "\\n");
    }

    private static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                b.append(n == 'n' ? '\n' : n);
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- 주고받기 (프리셋 코드)

    /** 프리셋에 담을 값: 내 테마를 켜는 값과 테마의 값 (테마 부분만). */
    static Map<String, Object> presetValues(CustomTheme t) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put(Prefs.THEME_CUSTOM, true);
        m.putAll(t.toValues());
        return m;
    }

    /** 테마를 내보낼 프리셋 (테마 부분만, 이름은 테마 이름). */
    static Preset exportPreset(android.content.Context context, Entry e) {
        return Preset.ofTheme(context, e.name, presetValues(e.theme));
    }

    /**
     * 프리셋에 담긴 내 테마 (테마 부분의 값). 내 테마를 담지 않았으면 null: 그런 프리셋의 테마(기본·Metro 등 모드와 강조 색)는
     * 부르는 쪽이 키보드 색으로 풀어 내 테마로 바꾼다.
     */
    static CustomTheme themeOf(Map<String, ?> presetSettings) {
        if (!Boolean.TRUE.equals(presetSettings.get(Prefs.THEME_CUSTOM))) return null;
        return CustomTheme.fromValues(presetSettings);
    }

    /** 보관함의 테마들의 이름 (가져올 때 이름이 겹치지 않게 하는 데 쓴다). */
    List<String> names() {
        List<String> out = new ArrayList<>();
        for (Entry e : list()) out.add(e.name);
        return Collections.unmodifiableList(out);
    }
}
