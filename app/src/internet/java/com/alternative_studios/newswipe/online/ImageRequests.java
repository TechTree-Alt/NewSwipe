package com.alternative_studios.newswipe.online;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DuckDuckGo 이미지 검색의 요청 주소를 만들고 요청 토큰을 읽는 부분 (네트워크·org.json 없이 시험할 수 있게 떼어 냈다).
 * 검색 페이지에서 요청 토큰(vqd)을 읽고, 그 토큰으로 이미지 결과(JSON, i.js)를 받는다. 세이프서치를 켠다.
 */
final class ImageRequests {
    private ImageRequests() {
    }

    /** 결과를 이만큼까지만 쓴다. */
    static final int MAX_RESULTS = 100;

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, StandardCharsets.UTF_8.name());
        } catch (java.io.UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    /** DuckDuckGo의 지역 코드: 한국어로 쓰면 한국 결과를 앞세운다. */
    static String ddgRegion(boolean korean) {
        return korean ? "kr-kr" : "wt-wt";
    }

    static String ddgPageUrl(String query) {
        return "https://duckduckgo.com/?q=" + enc(query) + "&iax=images&ia=images";
    }

    private static final Pattern VQD = Pattern.compile("vqd\\\\?[\"']?\\s*[=:]\\s*\\\\?[\"']?([0-9][0-9-]{4,})");

    /** 검색 페이지에서 요청 토큰을 읽는다 (vqd="4-…", vqd=4-…, "vqd":"4-…"). 없으면 null. */
    static String ddgVqd(String html) {
        if (html == null) return null;
        Matcher m = VQD.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    /** 이미지 결과 주소. p=1: 세이프서치 (보통). */
    static String ddgApiUrl(String query, String vqd, String region) {
        return "https://duckduckgo.com/i.js?l=" + region + "&o=json&q=" + enc(query) + "&vqd=" + enc(vqd) + "&f=,,,,,&p=1";
    }

    /**
     * 받아도 되는 주소인지: https만 (결과는 남의 서버가 준 것이라 file: 등은 받지 않는다). http는 시스템도 막지만(평문 통신 금지),
     * 그 설정에 기대지 않고 여기서 거른다. 원본이 http면 미리보기(https)를 원본 대신 쓴다.
     */
    static boolean isWeb(String url) {
        return url != null && url.startsWith("https://") && url.length() < 4096;
    }
}
