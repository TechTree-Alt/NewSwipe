package com.alternative_studios.newswipe;

import com.alternative_studios.newswipe.keyboard.CustomTheme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 다른 사람과 나누는 테마: 내 테마({@link CustomTheme})와 이름·만든 사람·설명. 테마 코드({@link ThemeCode})로 주고받고, 테마 갤러리
 * (GitHub의 themes 브랜치의 themes.json)에도 같은 코드로 실린다.
 *
 * <p>코드 안의 글은 한 줄에 하나씩 "이름=값"이다 (첫 줄은 {@link #HEADER}). 이름·만든 사람·설명 안의 줄바꿈과 \는 \n·\\로 쓴다.
 * <pre>
 * newswipe-shared-theme 1
 * name=벚꽃
 * author=홍길동
 * description=분홍빛 키보드
 * created=2026-12-05
 * app_version=3.0.0
 * theme_c_bg=-990228
 * …
 * </pre>
 * 테마 값은 {@link CustomTheme#toValues}의 값이다. 모르는 값은 버리고, 없는 값은 기본값으로 읽는다 (더 새 버전이 더한 값이 있어도 읽는다).
 *
 * <p>갤러리에서 받은 테마는 id(이슈 번호)와 github(올린 사람의 GitHub 아이디)가 더 붙는다 ({@link #parseGallery}).
 *
 * <p>갤러리 파일(JSON)을 읽는 것 말고는 Android API를 쓰지 않아 순수 JUnit으로 시험한다.
 */
final class SharedTheme {
    static final String HEADER = "newswipe-shared-theme 1";
    static final String GALLERY_APP = "newswipe-theme-gallery";
    static final int MAX_NAME = ThemeLibrary.MAX_NAME, MAX_AUTHOR = 40, MAX_DESCRIPTION = 1000;

    /** 갤러리의 id (코드로 받은 테마는 ""). */
    final String id;
    /** 갤러리: 올린 사람의 GitHub 아이디 (없으면 ""). */
    final String github;
    final String name, author, description;
    /** 만든 날 (yyyy-MM-dd, 모르면 ""). */
    final String created;
    /** 만든 앱의 버전 (모르면 ""). */
    final String appVersion;
    final CustomTheme theme;

    SharedTheme(String id, String github, String name, String author, String description, String created, String appVersion,
                CustomTheme theme) {
        this.id = clip(id, 40);
        this.github = clip(github, 40);
        this.name = clip(oneLine(name), MAX_NAME);
        this.author = clip(oneLine(author), MAX_AUTHOR);
        this.description = clip(description == null ? "" : description.trim(), MAX_DESCRIPTION);
        this.created = clip(created, 10);
        this.appVersion = clip(appVersion, 30);
        this.theme = theme;
    }

    /** 내보낼 테마 (오늘 날짜). */
    static SharedTheme of(String name, String author, String description, String appVersion, CustomTheme theme) {
        String created = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
        return new SharedTheme("", "", name, author, description, created, appVersion, theme);
    }

    /** 갤러리의 id와 GitHub 아이디를 붙인 같은 테마. */
    SharedTheme inGallery(String id, String github) {
        return new SharedTheme(id, github, name, author, description, created, appVersion, theme);
    }

    /** 보이는 제작자: 적은 이름, 없으면 GitHub 아이디. 이름과 아이디가 다르면 함께 (예: "홍길동 (@gildong)"). 둘 다 없으면 "". */
    String byline() {
        if (author.isEmpty()) return github.isEmpty() ? "" : "@" + github;
        if (github.isEmpty() || author.equalsIgnoreCase(github)) return author;
        return author + " (@" + github + ")";
    }

    // ---------------------------------------------------------------- 글

    /** 코드 안에 담을 글. */
    String toText() {
        StringBuilder b = new StringBuilder(HEADER).append('\n');
        line(b, "name", name);
        if (!author.isEmpty()) line(b, "author", author);
        if (!description.isEmpty()) line(b, "description", description);
        if (!created.isEmpty()) line(b, "created", created);
        if (!appVersion.isEmpty()) line(b, "app_version", appVersion);
        for (Map.Entry<String, Object> v : theme.toValues().entrySet()) {
            b.append(v.getKey()).append('=').append(v.getValue()).append('\n');
        }
        return b.toString();
    }

    private static void line(StringBuilder b, String k, String v) {
        b.append(k).append('=').append(escape(v)).append('\n');
    }

    /** 한 줄 글자 ({@link ThemeCode}). */
    String toCode() {
        return ThemeCode.encode(toText());
    }

    /**
     * {@link #toText}로 쓴 글을 읽는다.
     *
     * @throws IllegalArgumentException 테마가 아닐 때 (메시지는 화면에 보인다)
     */
    static SharedTheme parse(String text) {
        if (text == null || !text.startsWith(HEADER + "\n")) {
            throw new IllegalArgumentException(L.t("NewSwipe 테마 코드가 아닙니다", "Not a NewSwipe theme code"));
        }
        Map<String, String> meta = new HashMap<>();
        Map<String, Object> values = new HashMap<>();
        String[] lines = text.split("\n");
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq), v = line.substring(eq + 1);
            if (CustomTheme.isKey(k)) {
                if ("true".equals(v) || "false".equals(v)) {
                    values.put(k, Boolean.parseBoolean(v));
                } else {
                    try {
                        values.put(k, Integer.parseInt(v));
                    } catch (NumberFormatException ignored) {
                        // 버린다
                    }
                }
            } else {
                meta.put(k, unescape(v));
            }
        }
        if (values.isEmpty()) throw new IllegalArgumentException(L.t("코드에 테마가 없습니다", "The code has no theme"));
        return new SharedTheme("", "", meta.getOrDefault("name", ""), meta.getOrDefault("author", ""),
                meta.getOrDefault("description", ""), meta.getOrDefault("created", ""), meta.getOrDefault("app_version", ""),
                CustomTheme.fromValues(values));
    }

    /**
     * 사용자가 붙여 넣은 글에서 테마 코드를 찾아 읽는다.
     *
     * @throws IllegalArgumentException 코드가 없거나 깨졌을 때 (메시지는 화면에 보인다)
     */
    static SharedTheme fromCode(String text) {
        String inner = ThemeCode.decode(text);
        if (inner == null) {
            throw new IllegalArgumentException(L.t("테마 코드를 찾지 못했습니다. " + ThemeCode.PREFIX + "로 시작하는 글 전체를 붙여 넣어 주세요",
                    "No theme code found. Paste the whole text starting with " + ThemeCode.PREFIX));
        }
        return parse(inner);
    }

    // ---------------------------------------------------------------- 갤러리

    /** 받은 갤러리: 테마들(새 것부터)과 갤러리를 마지막으로 고친 날 (yyyy-MM-dd, 모르면 ""). */
    static final class Gallery {
        final List<SharedTheme> themes;
        final String updated;

        Gallery(List<SharedTheme> themes, String updated) {
            this.themes = Collections.unmodifiableList(themes);
            this.updated = updated;
        }
    }

    /**
     * 갤러리 파일(themes.json)을 읽는다: {"app": "newswipe-theme-gallery", "updated": "…", "themes": [{"id", "github", "code"}, …]}.
     * 읽지 못하는 테마는 건너뛴다.
     */
    static Gallery parseGallery(String json) throws org.json.JSONException {
        org.json.JSONObject root = new org.json.JSONObject(json);
        if (!GALLERY_APP.equals(root.optString("app"))) throw new org.json.JSONException("not a theme gallery");
        org.json.JSONArray a = root.optJSONArray("themes");
        List<SharedTheme> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            org.json.JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            try {
                out.add(fromCode(o.optString("code")).inGallery(o.optString("id", ""), o.optString("github", "")));
            } catch (IllegalArgumentException ignored) {
                // 건너뛴다
            }
        }
        String updated = root.optString("updated", "");
        return new Gallery(out, updated.matches("\\d{4}-\\d{2}-\\d{2}.*") ? updated.substring(0, 10) : "");
    }

    // ---------------------------------------------------------------- 글자

    private static String clip(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String oneLine(String s) {
        return s == null ? "" : s.replace('\n', ' ').replace('\r', ' ').trim();
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\n", "\\n");
    }

    static String unescape(String s) {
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
}
