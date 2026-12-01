package com.alternative_studios.newswipe.imagesearch;

import com.alternative_studios.newswipe.L;

/** 이미지 검색 엔진. 설정에는 엔진 ID를 저장한다 (Prefs.IMAGE_SEARCH_ENGINE). */
public final class ImageSearchEngines {
    private ImageSearchEngines() {
    }

    /** 덕덕고: 결과를 JSON으로 바로 받는다 (가볍다). 기본. */
    public static final String DUCKDUCKGO = "duckduckgo";
    /** 구글: 결과 페이지가 스크립트로 그려져, 보이지 않는 WebView로 열어 이미지 주소를 읽는다. */
    public static final String GOOGLE = "google";
    public static final String DEFAULT = DUCKDUCKGO;
    public static final String[] ALL = {DUCKDUCKGO, GOOGLE};

    public static String orDefault(String id) {
        return GOOGLE.equals(id) ? GOOGLE : DEFAULT;
    }

    public static String name(String id) {
        return GOOGLE.equals(id) ? L.t("구글", "Google") : L.t("덕덕고", "DuckDuckGo");
    }

    /** 다른 엔진 (검색창의 엔진 칩을 누르면 바꾼다). */
    public static String other(String id) {
        return GOOGLE.equals(id) ? DUCKDUCKGO : GOOGLE;
    }
}
