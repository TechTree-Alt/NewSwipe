package com.alternative_studios.newswipe;

/**
 * 프리셋에 담기는 설정을 세 부분으로 나눈다. 프리셋은 이 가운데 몇 부분을 담고, 받는 사람은 그중 원하는 부분만 적용할 수 있다.
 * <ul>
 *   <li>{@link #LAYOUT} 자판 배열·크기: 키보드 사용자화에서 정하는 배열·상세 배열·높이·여백·도구 막대·기능키 등.</li>
 *   <li>{@link #KEYS} 키 동작: 키마다 정한 길게 누르기·밀기·누르기 항목 (키보드 사용자화의 '키마다 정한 설정').</li>
 *   <li>{@link #THEME} 테마: 라이트·다크 모드, 강조 색, 모드(Neumorphism·Metro·Nothing), 색 정렬, 키 곡률·그림자, 그리고 쓰고 있는
 *       내 테마({@link Prefs#THEME_CUSTOM}과 {@link com.alternative_studios.newswipe.keyboard.CustomTheme#PREFIX} 값).
 *       이름이 {@link #THEME_PREFIX}로 시작하는 값은 따로 손대지 않아도 프리셋에 담기고 적용된다. 내 테마 보관함
 *       ({@link ThemeLibrary})과 쓰고 있는 테마가 보관함의 어느 항목인지({@link Prefs#THEME_CUSTOM_ID})는 그 기기의 것이라 담지 않는다.</li>
 * </ul>
 * 어느 부분에도 들지 않는 값(소리·진동, 단어 추천·학습, 클립보드, 단축어, 번역, 실험실, 기기마다 다른 값 등)은 프리셋에 담지 않는다:
 * 개인적이거나 그 기기에서만 맞는 값이기 때문이다. 키보드 사용자화에 새 값을 더하면 Prefs의 범위(EditorScope)에 넣는 것만으로
 * 자판 배열·크기나 키 동작에 함께 든다.
 *
 * <p>Android API를 쓰지 않아 순수 JUnit으로 시험한다.
 */
final class PresetParts {
    private PresetParts() {
    }

    static final String LAYOUT = "layout", KEYS = "keys", THEME = "theme";

    /** 보이는 차례. */
    static final String[] ALL = {LAYOUT, KEYS, THEME};

    /**
     * 테마 값 이름의 앞말. 이것으로 시작하는 값은 모두 테마 부분이다 (라이트·다크 모드 {@link Prefs#THEME_MODE}, 내 테마의 값 등).
     * {@link Prefs#THEME_CUSTOM_ID}만 뺀다.
     */
    static final String THEME_PREFIX = "theme_";

    /** 테마 부분의 값 (앞말 {@link #THEME_PREFIX} 말고). */
    private static final String[] THEME_KEYS = {Prefs.THEME_MODE, Prefs.ACCENT_MODE, Prefs.ACCENT_COLOR, Prefs.NEUMORPHISM,
            Prefs.METRO, Prefs.METRO_TILES, Prefs.NOTHING, Prefs.GRID_COLORS, Prefs.KEY_RADIUS, Prefs.KEY_SHADOW,
            Prefs.KEY_SHADOW_STRENGTH};

    /**
     * 프리셋에 담지 않는 것: 설치한 언어 팩에 따라 다른 입력 언어 순서, 기기 화면에 맞춘 폴더블 내부 화면 판정 기준, 내 테마 보관함의 항목 id.
     */
    private static final String[] EXCLUDED = {Prefs.LANGUAGE_ORDER, Prefs.LARGE_SCREEN_DP, Prefs.THEME_CUSTOM_ID};

    /** 값 key가 드는 부분 ({@link #LAYOUT}·{@link #KEYS}·{@link #THEME}). 프리셋에 담지 않는 값이면 null. */
    static String partOf(String key) {
        if (key == null || key.isEmpty()) return null;
        for (String k : EXCLUDED) if (k.equals(key)) return null;
        if (key.startsWith(THEME_PREFIX)) return THEME;
        for (String k : THEME_KEYS) if (k.equals(key)) return THEME;
        String scope = Prefs.editorScopeOf(key);
        if (scope == null) return null;
        return Prefs.SCOPE_KEYS.equals(scope) ? KEYS : LAYOUT;
    }

    /**
     * 프리셋을 적용한 뒤의 설정: current에서 적용할 부분(chosen 가운데 프리셋이 담은 것)의 값을 모두 빼고(기본값으로) 프리셋의 그 부분 값을
     * 넣는다. 그 부분은 프리셋을 만든 사람과 똑같아지고, 다른 부분과 프리셋에 담기지 않는 값은 current 그대로다.
     *
     * @param presetValues 프리셋에 담긴 값 (모두 presetParts 가운데 한 부분에 든다)
     */
    static java.util.Map<String, Object> merge(java.util.Map<String, ?> current, java.util.Map<String, ?> presetValues,
                                               java.util.Collection<String> presetParts, java.util.Set<String> chosen) {
        java.util.Set<String> applied = new java.util.HashSet<>();
        for (String p : presetParts) if (chosen.contains(p)) applied.add(p);
        java.util.Map<String, Object> out = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, ?> e : current.entrySet()) {
            String part = partOf(e.getKey());
            if (part == null || !applied.contains(part)) out.put(e.getKey(), e.getValue());
        }
        for (java.util.Map.Entry<String, ?> e : presetValues.entrySet()) {
            if (applied.contains(partOf(e.getKey()))) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** 부분 id가 이 앱이 아는 것인지 (모르는 부분은 더 새 버전의 프리셋이 담은 것이라 건너뛴다). */
    static boolean known(String part) {
        for (String p : ALL) if (p.equals(part)) return true;
        return false;
    }

    /** 부분의 이름 (화면에 보인다). */
    static String label(String part) {
        switch (part) {
            case LAYOUT: return L.t("자판 배열·크기", "Layout & size");
            case KEYS: return L.t("키 동작 (길게 누르기·밀기)", "Key actions (long press & swipe)");
            case THEME: return L.t("테마 (색·모드·키 모양)", "Theme (colors, mode & key shape)");
            default: return part;
        }
    }

    /** 부분의 짧은 이름 (목록의 꼬리표). */
    static String shortLabel(String part) {
        switch (part) {
            case LAYOUT: return L.t("자판", "Layout");
            case KEYS: return L.t("키 동작", "Keys");
            case THEME: return L.t("테마", "Theme");
            default: return part;
        }
    }
}
