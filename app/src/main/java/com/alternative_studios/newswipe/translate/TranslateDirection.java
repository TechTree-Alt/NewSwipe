package com.alternative_studios.newswipe.translate;

/**
 * 번역 방향 정하기. 사용자는 '내 언어'와 '번역할 언어' 두 개를 정해 두고, 번역 줄의 방향 버튼으로 세 가지를 오간다:
 * <ul>
 *   <li>{@link #AUTO}: 친 글의 글자(한글·가나·한자·키릴 문자 등)를 보고 정한다. 번역할 언어로 쓴 글이면 내 언어로,
 *       그 밖에는 번역할 언어로 옮긴다. 글자만으로 가릴 수 없으면(둘 다 라틴 문자 등) 번역할 언어로 옮겨 보고, DeepL이
 *       원문을 번역할 언어로 감지했으면 내 언어로 한 번 더 옮긴다 ({@link #retryTarget}).</li>
 *   <li>{@link #FORWARD}: 언제나 내 언어 → 번역할 언어.</li>
 *   <li>{@link #REVERSE}: 언제나 번역할 언어 → 내 언어.</li>
 * </ul>
 * 글자 판정은 모델 없이 문자의 유니코드 범위만 본다 (가볍고 빠르다).
 */
public final class TranslateDirection {
    private TranslateDirection() {
    }

    public static final int AUTO = 0, FORWARD = 1, REVERSE = 2;

    /** 방향 버튼을 누를 때마다: 자동 → 내 언어에서 → 번역할 언어에서 → 자동. */
    public static int next(int mode) {
        return mode == AUTO ? FORWARD : mode == FORWARD ? REVERSE : AUTO;
    }

    /** 글자 체계. */
    static final int NONE = 0, LATIN = 1, HANGUL = 2, KANA = 3, HAN = 4, CYRILLIC = 5, GREEK = 6, ARABIC = 7, OTHER = 8;

    /**
     * 글의 주된 글자 체계. 가나가 한 글자라도 있으면 일본어(한자를 섞어 쓴다), 그 밖에는 가장 많이 쓴 글자다.
     * 한글 음절·한자는 한 글자가 라틴 문자 두세 글자만큼의 말을 담으므로 세 글자로 센다 ("오늘 meeting 있어요"는 한국어).
     * 글자가 없으면(숫자·기호·이모지만) NONE.
     */
    static int script(CharSequence text) {
        int[] count = new int[OTHER + 1];
        for (int i = 0; i < text.length(); ) {
            int cp = Character.codePointAt(text, i);
            i += Character.charCount(cp);
            if (!Character.isLetter(cp)) continue;
            int sc = scriptOf(cp);
            count[sc] += sc == HANGUL || sc == HAN ? 3 : 1;
        }
        if (count[KANA] > 0) return KANA;
        int best = NONE, max = 0;
        for (int s = LATIN; s <= OTHER; s++) {
            if (count[s] > max) {
                max = count[s];
                best = s;
            }
        }
        return best;
    }

    private static int scriptOf(int cp) {
        Character.UnicodeScript s;
        try {
            s = Character.UnicodeScript.of(cp);
        } catch (IllegalArgumentException e) {
            return OTHER;
        }
        switch (s) {
            case LATIN: return LATIN;
            case HANGUL: return HANGUL;
            case HIRAGANA: case KATAKANA: return KANA;
            case HAN: return HAN;
            case CYRILLIC: return CYRILLIC;
            case GREEK: return GREEK;
            case ARABIC: return ARABIC;
            default: return OTHER;
        }
    }

    /** 이 언어를 이 글자 체계로 쓰는지. */
    static boolean writes(String code, int script) {
        switch (TranslateLanguages.base(code)) {
            case "KO": return script == HANGUL;
            case "JA": return script == KANA || script == HAN;
            case "ZH": return script == HAN;
            case "RU": case "UK": case "BG": return script == CYRILLIC;
            case "EL": return script == GREEK;
            case "AR": return script == ARABIC;
            default: return script == LATIN;
        }
    }

    /** 이 글을 어느 언어로 옮길지 (대상 언어 코드). */
    public static String target(CharSequence text, String mine, String theirs, int mode) {
        if (mode == FORWARD) return theirs;
        if (mode == REVERSE) return mine;
        int s = script(text);
        if (s != NONE && writes(theirs, s) && !writes(mine, s)) return mine;
        return theirs;
    }

    /**
     * 원문 언어로 보낼 코드 ({@link TranslateLanguages}의 코드). 방향을 정해 두었으면 그 언어, 자동이면 null (엔진이 감지한다).
     * 원문 언어를 알려 주면 짧은 글(한두 단어)도 잘못 감지하지 않는다. 엔진마다 받는 꼴로는 엔진 구현이 바꾼다.
     */
    public static String source(String target, String mine, String theirs, int mode) {
        if (mode == AUTO) return null;
        return target.equals(theirs) ? mine : theirs;
    }

    /**
     * 자동일 때 DeepL이 감지한 원문 언어가 대상 언어와 같으면 (예: 번역할 언어가 영어인데 영어로 쳤다) 다른 쪽 언어로
     * 다시 옮길 대상. 다시 옮길 필요가 없으면 null.
     */
    public static String retryTarget(String detected, String target, String mine, String theirs, int mode) {
        if (mode != AUTO || detected == null || detected.isEmpty()) return null;
        if (!TranslateLanguages.base(detected).equals(TranslateLanguages.base(target))) return null;
        String other = target.equals(theirs) ? mine : theirs;
        if (TranslateLanguages.base(other).equals(TranslateLanguages.base(target))) return null;   // 두 언어가 같다 (영국·미국 영어)
        return other;
    }

    /** 방향 버튼의 글: 자동은 "KO ⇄ EN", 정해 두었으면 "KO → EN" 꼴. */
    public static String label(String mine, String theirs, int mode) {
        String a = TranslateLanguages.shortName(mine), b = TranslateLanguages.shortName(theirs);
        if (mode == FORWARD) return a + " → " + b;
        if (mode == REVERSE) return b + " → " + a;
        return a + " ⇄ " + b;
    }
}
