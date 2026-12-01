package com.alternative_studios.newswipe.translate;

import com.alternative_studios.newswipe.L;

import java.util.Locale;

/**
 * 번역에 쓰는 언어 (DeepL의 대상 언어 코드). 설정에 저장하는 값도 이 코드다.
 *
 * <p>대상 언어 코드는 영어·포르투갈어·중국어처럼 지역이나 글자 체계가 붙을 수 있다 (EN-US, PT-BR, ZH-HANS).
 * 원문 언어로 보낼 때와 DeepL이 감지한 원문 언어를 견줄 때는 앞부분만 쓴다 ({@link #base}).
 */
public final class TranslateLanguages {
    private TranslateLanguages() {
    }

    /** 기본 '내 언어'와 '번역할 언어'. */
    public static final String DEFAULT_MINE = "KO", DEFAULT_THEIRS = "EN-US";

    /** {코드, 한국어 이름, 영어 이름}. 목록에 보이는 차례다 (자주 쓰는 언어를 앞에). */
    private static final String[][] ALL = {
            {"KO", "한국어", "Korean"},
            {"EN-US", "영어 (미국)", "English (US)"},
            {"EN-GB", "영어 (영국)", "English (UK)"},
            {"JA", "일본어", "Japanese"},
            {"ZH-HANS", "중국어 (간체)", "Chinese (simplified)"},
            {"ZH-HANT", "중국어 (번체)", "Chinese (traditional)"},
            {"ES", "스페인어", "Spanish"},
            {"FR", "프랑스어", "French"},
            {"DE", "독일어", "German"},
            {"IT", "이탈리아어", "Italian"},
            {"PT-BR", "포르투갈어 (브라질)", "Portuguese (Brazil)"},
            {"PT-PT", "포르투갈어 (포르투갈)", "Portuguese (Portugal)"},
            {"RU", "러시아어", "Russian"},
            {"UK", "우크라이나어", "Ukrainian"},
            {"ID", "인도네시아어", "Indonesian"},
            {"TR", "튀르키예어", "Turkish"},
            {"AR", "아랍어", "Arabic"},
            {"NL", "네덜란드어", "Dutch"},
            {"PL", "폴란드어", "Polish"},
            {"SV", "스웨덴어", "Swedish"},
            {"DA", "덴마크어", "Danish"},
            {"NB", "노르웨이어 (보크몰)", "Norwegian (Bokmål)"},
            {"FI", "핀란드어", "Finnish"},
            {"CS", "체코어", "Czech"},
            {"SK", "슬로바키아어", "Slovak"},
            {"SL", "슬로베니아어", "Slovenian"},
            {"HU", "헝가리어", "Hungarian"},
            {"RO", "루마니아어", "Romanian"},
            {"BG", "불가리아어", "Bulgarian"},
            {"EL", "그리스어", "Greek"},
            {"ET", "에스토니아어", "Estonian"},
            {"LV", "라트비아어", "Latvian"},
            {"LT", "리투아니아어", "Lithuanian"},
    };

    /** 고를 수 있는 언어 코드 (목록 차례). */
    public static String[] codes() {
        String[] out = new String[ALL.length];
        for (int i = 0; i < ALL.length; i++) out[i] = ALL[i][0];
        return out;
    }

    /** 화면에 보이는 언어 이름 (모르는 코드는 코드 그대로). */
    public static String name(String code) {
        for (String[] l : ALL) if (l[0].equals(code)) return L.t(l[1], l[2]);
        return code;
    }

    /** 고를 수 있는 코드인지. */
    public static boolean isKnown(String code) {
        if (code == null) return false;
        for (String[] l : ALL) if (l[0].equals(code)) return true;
        return false;
    }

    /** 저장된 값이 모르는 코드(옛 값, 손상 등)면 fallback. */
    public static String orDefault(String code, String fallback) {
        return isKnown(code) ? code : fallback;
    }

    /** 지역·글자 체계를 뗀 언어 코드 (EN-US → EN, ZH-HANS → ZH). 원문 언어와 DeepL이 감지한 언어에 쓴다. */
    public static String base(String code) {
        if (code == null) return "";
        int dash = code.indexOf('-');
        return (dash < 0 ? code : code.substring(0, dash)).toUpperCase(Locale.ROOT);
    }

    /** 번역 줄에 보이는 짧은 이름 (KO, EN, ZH 등). */
    public static String shortName(String code) {
        return base(code);
    }
}
