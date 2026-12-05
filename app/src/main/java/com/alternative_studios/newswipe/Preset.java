package com.alternative_studios.newswipe;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 프리셋: 다른 사람과 나눌 수 있는 설정 묶음 (자판 배열·크기, 키 동작, 테마 가운데 몇 부분: {@link PresetParts}).
 * 개인적인 값(단축어, 학습한 단어, 클립보드, 번역 키 등)은 담지 않는다.
 *
 * <p>한 줄 글자({@link PresetCode})로 주고받는다. 그 안의 JSON은 아래 형식이고, 갤러리(GitHub의 presets 브랜치의 gallery.json)에도
 * 같은 형식으로 실린다.
 * <pre>
 * {
 *   "app": "newswipe-preset", "version": 1,
 *   "name": "…", "author": "…", "description": "…",
 *   "created": "2026-12-04", "app_version": "1.2.3",
 *   "parts": ["layout", "keys", "theme"],
 *   "settings": { "key_radius": {"type": "int", "value": 12}, … }
 * }
 * </pre>
 * 갤러리의 프리셋에는 "id"(이슈 번호)와 "github"(올린 사람의 GitHub 아이디)가 더 붙는다.
 * 모르는 부분(더 새 버전이 더한 부분)과 그 부분의 값, 어느 부분에도 들지 않는 값은 읽을 때 버린다.
 */
final class Preset {
    static final String APP = "newswipe-preset";
    static final String GALLERY_APP = "newswipe-gallery";
    static final int VERSION = 1;

    static final int MAX_NAME = 60, MAX_AUTHOR = 40, MAX_DESCRIPTION = 2000;
    private static final int MAX_KEYS = 4000, MAX_STRING = 4000;

    /** 갤러리의 id (코드로 받은 프리셋은 ""). */
    final String id;
    final String name, author, description;
    /** 만든 날 (yyyy-MM-dd, 모르면 ""). */
    final String created;
    /** 만든 앱의 버전 (모르면 ""). */
    final String appVersion;
    /** 갤러리: 올린 사람의 GitHub 아이디 (없으면 ""). */
    final String github;
    /** 담은 부분 (PresetParts.ALL의 차례, 이 앱이 아는 것만). */
    final List<String> parts;
    /** 담은 값: 키 → Boolean·Integer·Long·Float·String. 모두 parts 가운데 한 부분에 든다. */
    final Map<String, Object> settings;

    private Preset(String id, String name, String author, String description, String created, String appVersion,
                   String github, List<String> parts, Map<String, Object> settings) {
        this.id = id;
        this.name = name;
        this.author = author;
        this.description = description;
        this.created = created;
        this.appVersion = appVersion;
        this.github = github;
        this.parts = Collections.unmodifiableList(parts);
        this.settings = Collections.unmodifiableMap(settings);
    }

    /** 부분 part에 든 값의 수. */
    int count(String part) {
        int n = 0;
        for (String k : settings.keySet()) if (part.equals(PresetParts.partOf(k))) n++;
        return n;
    }

    /** 보이는 제작자: 적은 이름, 없으면 GitHub 아이디. 이름과 아이디가 다르면 함께 (예: "홍길동 (@gildong)"). */
    String byline() {
        if (author.isEmpty()) return github.isEmpty() ? L.t("알 수 없음", "Unknown") : "@" + github;
        if (github.isEmpty() || author.equalsIgnoreCase(github)) return author;
        return author + " (@" + github + ")";
    }

    // ---------------------------------------------------------------- 읽기

    /**
     * 사용자가 붙여 넣은 글에서 프리셋 코드({@link PresetCode})를 찾아 읽는다.
     *
     * @throws IllegalArgumentException 코드가 없거나 깨졌을 때 (메시지는 화면에 보인다)
     */
    static Preset fromCode(String text) {
        String json = PresetCode.decode(text);
        if (json == null) {
            throw new IllegalArgumentException(L.t("프리셋 코드를 찾지 못했습니다. " + PresetCode.PREFIX + "로 시작하는 글 전체를 붙여 넣어 주세요",
                    "No preset code found. Paste the whole text starting with " + PresetCode.PREFIX));
        }
        try {
            return parse(new JSONObject(json));
        } catch (JSONException e) {
            throw new IllegalArgumentException(L.t("NewSwipe 프리셋이 아닙니다", "Not a NewSwipe preset"));
        }
    }

    /** 앱 안에서 넘긴 JSON ({@link #toJson}). 읽지 못하면 null. */
    static Preset fromJson(String json) {
        try {
            return json == null ? null : parse(new JSONObject(json));
        } catch (JSONException e) {
            return null;
        }
    }

    /** JSON 하나를 읽는다. 담긴 값은 PresetParts로 거르고 타입·길이를 확인한다. */
    static Preset parse(JSONObject o) throws JSONException {
        if (!APP.equals(o.optString("app")) || o.optInt("version", 0) < 1) throw new JSONException("not a preset");
        List<String> parts = new ArrayList<>();
        JSONArray pa = o.optJSONArray("parts");
        if (pa != null) {
            for (String p : PresetParts.ALL) {
                for (int i = 0; i < pa.length(); i++) {
                    if (p.equals(pa.optString(i))) {
                        parts.add(p);
                        break;
                    }
                }
            }
        }
        JSONObject s = o.optJSONObject("settings");
        if (s == null) throw new JSONException("no settings");
        if (s.length() > MAX_KEYS) throw new JSONException("too many settings");
        Map<String, Object> settings = new LinkedHashMap<>();
        java.util.Iterator<String> it = s.keys();
        while (it.hasNext()) {
            String key = it.next();
            if (key.length() > 100) continue;
            String part = PresetParts.partOf(key);
            if (part == null || !parts.contains(part)) continue;
            JSONObject item = s.optJSONObject(key);
            if (item == null) continue;
            Object v = typed(item);
            if (v != null) settings.put(key, v);
        }
        if (parts.isEmpty()) throw new JSONException("no parts");
        return new Preset(clip(o.optString("id", ""), 40), clip(o.optString("name", "").trim(), MAX_NAME),
                clip(o.optString("author", "").trim(), MAX_AUTHOR), clip(o.optString("description", "").trim(), MAX_DESCRIPTION),
                clip(o.optString("created", ""), 10), clip(o.optString("app_version", ""), 30),
                clip(o.optString("github", ""), 40), parts, settings);
    }

    /** {"type", "value"}를 값으로. 모르는 타입이나 너무 긴 글이면 null. */
    private static Object typed(JSONObject item) {
        Object raw = item.opt("value");
        if (raw == null || raw == JSONObject.NULL) return null;
        switch (item.optString("type")) {
            case "bool": return raw instanceof Boolean ? raw : null;
            case "int": return raw instanceof Number ? ((Number) raw).intValue() : null;
            case "long": return raw instanceof Number ? ((Number) raw).longValue() : null;
            case "float": return raw instanceof Number ? ((Number) raw).floatValue() : null;
            case "string":
                String str = raw.toString();
                return str.length() <= MAX_STRING ? str : null;
            default: return null;
        }
    }

    private static String clip(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** 받은 갤러리: 프리셋들(새 것부터)과 갤러리를 마지막으로 고친 날 (yyyy-MM-dd, 모르면 ""). */
    static final class Gallery {
        final List<Preset> presets;
        final String updated;

        Gallery(List<Preset> presets, String updated) {
            this.presets = Collections.unmodifiableList(presets);
            this.updated = updated;
        }
    }

    /** 갤러리 파일(gallery.json)을 읽는다. 읽지 못하는 프리셋(더 새 버전만 읽는 것 등)은 건너뛴다. */
    static Gallery parseGallery(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        if (!GALLERY_APP.equals(root.optString("app"))) throw new JSONException("not a gallery");
        JSONArray a = root.optJSONArray("presets");
        List<Preset> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            try {
                out.add(parse(o));
            } catch (JSONException ignored) {
                // 건너뛴다
            }
        }
        String updated = root.optString("updated", "");
        return new Gallery(out, updated.matches("\\d{4}-\\d{2}-\\d{2}.*") ? updated.substring(0, 10) : "");
    }

    // ---------------------------------------------------------------- 만들기

    /** 지금 설정에서 부분 parts의 값을 담은 프리셋. */
    static Preset fromCurrent(Context context, String name, String author, String description, Set<String> parts) {
        List<String> ordered = new ArrayList<>();
        for (String p : PresetParts.ALL) if (parts.contains(p)) ordered.add(p);
        Map<String, Object> settings = new LinkedHashMap<>();
        Map<String, ?> all = new java.util.TreeMap<>(new Prefs(context).raw().getAll());
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String part = PresetParts.partOf(e.getKey());
            Object v = e.getValue();
            if (part == null || !parts.contains(part)) continue;
            if (v instanceof Boolean || v instanceof Integer || v instanceof Long || v instanceof Float
                    || (v instanceof String && ((String) v).length() <= MAX_STRING)) {
                settings.put(e.getKey(), v);
            }
        }
        String created = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
        return new Preset("", clip(name.trim(), MAX_NAME), clip(author.trim(), MAX_AUTHOR), clip(description.trim(), MAX_DESCRIPTION),
                created, appVersion(context), "", ordered, settings);
    }

    /** 테마 부분만 담은 프리셋 (내 테마 내보내기: ThemeLibrary). settings 가운데 테마 부분이 아닌 값은 버린다. */
    static Preset ofTheme(Context context, String name, Map<String, Object> settings) {
        return ofTheme(context, name, "", "", settings);
    }

    /** {@link #ofTheme}와 같되 만든 사람·설명을 담는다 (테마 갤러리에 올릴 때). */
    static Preset ofTheme(Context context, String name, String author, String description, Map<String, Object> settings) {
        List<String> parts = new ArrayList<>();
        parts.add(PresetParts.THEME);
        Map<String, Object> values = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : settings.entrySet()) {
            if (PresetParts.THEME.equals(PresetParts.partOf(e.getKey()))) values.put(e.getKey(), e.getValue());
        }
        String created = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
        return new Preset("", clip(name.trim(), MAX_NAME), clip(author.trim(), MAX_AUTHOR), clip(description.trim(), MAX_DESCRIPTION),
                created, appVersion(context), "", parts, values);
    }

    private static String appVersion(Context context) {
        try {
            String v = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * JSON. gallery가 false면(코드로 내보낼 때) 갤러리에서만 쓰는 값(id·GitHub 아이디)은 넣지 않고,
     * true면(앱 안에서 자세히 보기 화면에 넘길 때) 함께 넣는다.
     */
    String toJson(boolean gallery) {
        try {
            JSONObject o = new JSONObject();
            o.put("app", APP);
            o.put("version", VERSION);
            if (gallery) {
                o.put("id", id);
                o.put("github", github);
            }
            o.put("name", name);
            o.put("author", author);
            o.put("description", description);
            o.put("created", created);
            o.put("app_version", appVersion);
            JSONArray pa = new JSONArray();
            for (String p : parts) pa.put(p);
            o.put("parts", pa);
            JSONObject s = new JSONObject();
            for (Map.Entry<String, Object> e : settings.entrySet()) {
                Object v = e.getValue();
                JSONObject item = new JSONObject();
                item.put("type", v instanceof Boolean ? "bool" : v instanceof Integer ? "int" : v instanceof Long ? "long"
                        : v instanceof Float ? "float" : "string");
                item.put("value", v instanceof Float ? (double) (Float) v : v);
                s.put(e.getKey(), item);
            }
            o.put("settings", s);
            return o.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 한 줄 글자 ({@link PresetCode}). */
    String toCode() {
        return PresetCode.encode(toJson(false));
    }

    // ---------------------------------------------------------------- 적용

    /**
     * 부분 chosen을 적용하면 될 설정: current에서 그 부분의 값을 모두 빼고(기본값으로) 이 프리셋의 그 부분 값을 넣는다.
     * 프리셋을 만든 사람의 그 부분과 똑같아진다. 다른 부분과 프리셋에 담기지 않는 값은 current 그대로다.
     */
    Map<String, Object> merged(Map<String, ?> current, Set<String> chosen) {
        return PresetParts.merge(current, settings, parts, chosen);
    }

    /** 부분 chosen을 적용했을 때의 설정 보기 (미리보기). 저장된 설정은 바꾸지 않는다. */
    Prefs previewPrefs(Context context, Set<String> chosen) {
        return Prefs.detached(merged(new Prefs(context).raw().getAll(), chosen));
    }

    /**
     * 부분 chosen(이 프리셋이 담은 것만)을 적용한다. 적용하기 전의 그 부분 값은 되돌리기 파일에 남긴다 ({@link #undo}).
     *
     * @return 적용한 부분
     */
    List<String> apply(Context context, Set<String> chosen) {
        List<String> applied = new ArrayList<>();
        for (String p : parts) if (chosen.contains(p)) applied.add(p);
        if (applied.isEmpty()) return applied;
        Prefs prefs = new Prefs(context);
        saveUndo(context, fromCurrent(context, "", "", "", new java.util.HashSet<>(applied)));
        write(prefs.raw(), merged(prefs.raw().getAll(), new java.util.HashSet<>(applied)));
        new Prefs(context);   // 예전 설정을 옮기는 일(마이그레이션)이 필요하면 지금 한다
        return applied;
    }

    /** 저장된 설정을 values와 똑같이 맞춘다 (프리셋에 담기지 않는 값은 values에 그대로 들어 있다). */
    private static void write(SharedPreferences sp, Map<String, Object> values) {
        SharedPreferences.Editor ed = sp.edit();
        for (String old : sp.getAll().keySet()) if (!values.containsKey(old)) ed.remove(old);
        for (Map.Entry<String, Object> e : values.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
            else if (v instanceof Integer) ed.putInt(k, (Integer) v);
            else if (v instanceof Long) ed.putLong(k, (Long) v);
            else if (v instanceof Float) ed.putFloat(k, (Float) v);
            else if (v instanceof String) ed.putString(k, (String) v);
            else if (v instanceof Set) {
                @SuppressWarnings("unchecked") Set<String> set = (Set<String>) v;
                ed.putStringSet(k, set);
            }
        }
        ed.apply();
    }

    // ---------------------------------------------------------------- 되돌리기

    /** 마지막으로 프리셋을 적용하기 전의 그 부분 값 (앱 전용 저장소. 백업에는 담기지 않는다). */
    private static File undoFile(Context context) {
        return new File(context.getFilesDir(), "preset_undo.json");
    }

    private static void saveUndo(Context context, Preset before) {
        try (OutputStream out = new FileOutputStream(undoFile(context))) {
            out.write(before.toJson(false).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // 되돌리기만 못 한다
        }
    }

    static boolean canUndo(Context context) {
        return undoFile(context).isFile();
    }

    /** 마지막으로 적용한 프리셋을 되돌린다 (적용하기 전의 값으로). 되돌릴 것이 없으면 false. */
    static boolean undo(Context context) {
        File f = undoFile(context);
        if (!f.isFile()) return false;
        try (InputStream in = new FileInputStream(f)) {
            byte[] data = new byte[(int) Math.min(f.length(), PresetCode.MAX_JSON)];
            int n = 0;
            for (int r; n < data.length && (r = in.read(data, n, data.length - n)) > 0; ) n += r;
            Preset before = parse(new JSONObject(new String(data, 0, n, StandardCharsets.UTF_8)));
            Prefs prefs = new Prefs(context);
            write(prefs.raw(), before.merged(prefs.raw().getAll(), new java.util.HashSet<>(before.parts)));
            new Prefs(context);
            return true;
        } catch (IOException | JSONException e) {
            return false;
        } finally {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }
}
