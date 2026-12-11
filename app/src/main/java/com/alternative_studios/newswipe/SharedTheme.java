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
    /** 갤러리에서 읽는 테마의 최대 수 (갤러리 파일이 아무리 커도 읽는 시간과 메모리가 이 안에 든다). */
    static final int MAX_GALLERY_THEMES = 1000;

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

    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August",
            "September", "October", "November", "December"};

    /** 보이는 만든 날: "2026년 12월 5일" / "December 5, 2026". 날짜 꼴이 아니면 받은 그대로, 없으면 "". */
    static String displayDate(String created, boolean ko) {
        if (created == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})").matcher(created);
        if (!m.matches()) return created;
        int y = Integer.parseInt(m.group(1)), mo = Integer.parseInt(m.group(2)), d = Integer.parseInt(m.group(3));
        if (mo < 1 || mo > 12 || d < 1 || d > 31) return created;
        return ko ? y + "년 " + mo + "월 " + d + "일" : MONTHS[mo - 1] + " " + d + ", " + y;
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
        ThemeLibrary.appendValues(b, theme);
        return b.toString();
    }

    private static void line(StringBuilder b, String k, String v) {
        b.append(k).append('=').append(ThemeLibrary.escape(v)).append('\n');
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
            if (!ThemeLibrary.readValue(values, k, v)) meta.put(k, ThemeLibrary.unescape(v));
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
        if (inner == null) inner = plainText(text);
        if (inner == null) {
            throw new IllegalArgumentException(L.t("테마 코드를 찾지 못했습니다. " + ThemeCode.PREFIX + "(또는 AI가 만든 테마는 " + HEADER
                            + ")로 시작하는 글 전체를 붙여 넣어 주세요",
                    "No theme code found. Paste the whole text starting with " + ThemeCode.PREFIX + " (or " + HEADER
                            + " for a theme made by AI)"));
        }
        return parse(inner);
    }

    /** 평문 테마 글에서 줄이 붙어 버렸을 때 나눌 자리: 값 이름 앞의 띄어쓰기. */
    private static final java.util.regex.Pattern PLAIN_SPLIT = java.util.regex.Pattern.compile(
            "\\R|[ \\t]+(?=(?:theme_c_[A-Za-z0-9_]+|name|author|description|created|app_version)[ \\t]*=)");
    /** 평문 테마 글의 줄 앞에 붙는 목록 기호·인용 표시. */
    private static final java.util.regex.Pattern PLAIN_BULLET = java.util.regex.Pattern.compile("^(?:[-*•>]+\\s*)+");

    /**
     * 사람이나 AI가 쓴 평문 테마 글({@link #HEADER}로 시작하는 {@link #toText}의 꼴, 'AI로 테마 만들기' {@link ThemePrompt})을
     * {@link #parse}가 읽는 글로 정리한다. 머리가 없으면 null (값이 없으면 {@link #parse}가 알린다).
     * <ul>
     *   <li>머리 앞의 글(AI의 설명)과 머리 뒤에 닫는 코드 블록(```) 뒤의 글은 버린다.</li>
     *   <li>줄 앞뒤 띄어쓰기, 목록 기호(-·*), 값을 감싼 `·따옴표, "이름 = 값"의 띄어쓰기는 지운다.</li>
     *   <li>테마 값은 첫 낱말만 쓴다 (값 뒤에 붙은 "# 바탕" 같은 주석을 버린다). 색은 "#RRGGBB"로 써도 된다 ({@link ThemeLibrary#readValue}).</li>
     *   <li>메신저나 한 줄 입력창을 거치며 줄바꿈이 띄어쓰기로 바뀌어도 값 이름 앞에서 다시 나눈다.</li>
     * </ul>
     */
    static String plainText(String text) {
        if (text == null) return null;
        // 머리가 여럿이면 (AI가 설명 글에서 머리를 말했으면) 테마 값이 뒤따르는 첫 머리
        String first = null;
        for (int at = text.indexOf(HEADER); at >= 0; at = text.indexOf(HEADER, at + HEADER.length())) {
            String t = plainTextAt(text, at);
            if (t.contains("\n" + CustomTheme.PREFIX)) return t;
            if (first == null) first = t;
        }
        return first;
    }

    private static String plainTextAt(String text, int at) {
        String body = text.substring(at + HEADER.length(), (int) Math.min(text.length(), at + HEADER.length() + (long) ThemeCode.MAX_TEXT));
        StringBuilder b = new StringBuilder(HEADER).append('\n');
        for (String raw : PLAIN_SPLIT.split(body)) {
            String line = raw.trim();
            if (line.startsWith("```")) break;   // 코드 블록이 끝났다
            line = PLAIN_BULLET.matcher(line).replaceFirst("");
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = unquote(line.substring(0, eq).trim()), v = line.substring(eq + 1).trim();
            if (CustomTheme.isKey(k.toLowerCase(java.util.Locale.ROOT))) {
                k = k.toLowerCase(java.util.Locale.ROOT);
                String[] words = v.split("[\\s,;]+", 2);
                v = unquote(words.length == 0 ? "" : words[0]);
            } else {
                v = unquote(v);
            }
            if (k.isEmpty() || k.indexOf(' ') >= 0) continue;
            b.append(k).append('=').append(v.replace("\n", " ")).append('\n');
        }
        return b.toString();
    }

    /** 앞뒤를 감싼 `·"·'를 벗긴다. */
    private static String unquote(String s) {
        while (s.length() >= 2) {
            char f = s.charAt(0), l = s.charAt(s.length() - 1);
            if (f == l && (f == '`' || f == '"' || f == '\'')) s = s.substring(1, s.length() - 1).trim();
            else break;
        }
        return s;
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
     * 읽지 못하는 테마는 건너뛰고, {@link #MAX_GALLERY_THEMES}개까지만 읽는다. 테마마다 코드를 풀므로 백그라운드에서 부른다.
     */
    static Gallery parseGallery(String json) throws org.json.JSONException {
        org.json.JSONObject root = new org.json.JSONObject(json);
        if (!GALLERY_APP.equals(root.optString("app"))) throw new org.json.JSONException("not a theme gallery");
        org.json.JSONArray a = root.optJSONArray("themes");
        List<SharedTheme> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length() && out.size() < MAX_GALLERY_THEMES; i++) {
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
}
