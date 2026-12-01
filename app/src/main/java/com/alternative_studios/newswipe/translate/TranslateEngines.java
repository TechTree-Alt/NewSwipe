package com.alternative_studios.newswipe.translate;

import com.alternative_studios.newswipe.L;

/**
 * 고를 수 있는 번역 엔진. 엔진의 구현은 온라인 판에만 있다 (src/online, {@code Online.translator}).
 * 설정에는 엔진 ID를 저장한다 (Prefs.TRANSLATE_ENGINE).
 */
public final class TranslateEngines {
    private TranslateEngines() {
    }

    /** Microsoft Translator (Azure AI Translator). 무료 등급(F0)은 매달 200만 자. 키와 함께 리소스의 지역을 쓴다. */
    public static final String MICROSOFT = "microsoft";
    /** DeepL API. 무료 Developer 요금제는 100만 자를 한 번만 준다. */
    public static final String DEEPL = "deepl";

    /** 목록에 보이는 차례 (기본 엔진이 먼저). */
    public static final String[] ALL = {MICROSOFT, DEEPL};
    public static final String DEFAULT = MICROSOFT;

    public static String name(String engine) {
        return DEEPL.equals(engine) ? "DeepL" : "Microsoft Translator";
    }

    /** 저장된 값이 모르는 엔진이면 기본 엔진. */
    public static String orDefault(String engine) {
        for (String e : ALL) if (e.equals(engine)) return e;
        return DEFAULT;
    }

    /** 키(와 지역)를 받을 곳. Microsoft는 Azure 포털에서 키를 받는 과정을 설명한 블로그 가이드. */
    public static String signupUrl(String engine) {
        return DEEPL.equals(engine) ? "https://www.deepl.com/pro-api"
                : "https://techtree.tistory.com/283";
    }

    /** 지역(Azure 리소스의 위치)을 쓰는 엔진인지. */
    public static boolean usesRegion(String engine) {
        return MICROSOFT.equals(engine);
    }

    /**
     * 사용자가 적은 지역을 다듬는다: 소문자로, 공백을 빼고 ("Korea Central" → "koreacentral"). 글자·숫자 말고 다른 것이 있으면 null.
     * 빈 글은 "" (전역 리소스: 지역 머리글을 보내지 않는다).
     */
    public static String cleanRegion(String region) {
        if (region == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < region.length(); i++) {
            char c = Character.toLowerCase(region.charAt(i));
            if (Character.isWhitespace(c)) continue;
            if ((c < 'a' || c > 'z') && (c < '0' || c > '9')) return null;
            b.append(c);
        }
        return b.length() > 40 ? null : b.toString();
    }

    /** 무료로 쓸 수 있는 양의 안내. */
    public static String freeNote(String engine) {
        if (DEEPL.equals(engine)) {
            return L.t("DeepL API의 무료 요금제(Developer)는 100만 자를 한 번만 주고 다시 채우지 않습니다. 다 쓰면 유료 요금제가 필요합니다.",
                    "DeepL API's free plan (Developer) gives 1,000,000 characters once and doesn't refill them. After that you need a paid plan.");
        }
        return L.t("Azure 포털에서 Translator 리소스를 만들고 가격 책정 계층을 F0(무료)으로 고르면 매달 200만 자까지 무료입니다. "
                        + "리소스의 '키 및 엔드포인트'에서 키와 위치/지역을 복사해 넣어 주세요.",
                "Create a Translator resource in the Azure portal and choose the F0 (free) pricing tier for up to 2,000,000 characters "
                        + "a month for free. Copy the key and the location/region from the resource's 'Keys and Endpoint' page.");
    }
}
