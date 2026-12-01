package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.translate.Translator;

/**
 * DeepL API 요청을 만들고 응답 코드를 오류로 바꾸는 부분 (네트워크·org.json 없이 시험할 수 있게 {@link DeepL}에서 떼어 냈다).
 *
 * <p>DeepL API Free 키는 끝이 ":fx"이고 api-free.deepl.com을, 그 밖의 키(Pro)는 api.deepl.com을 쓴다.
 * 키는 Authorization 머리글로만 보낸다 (주소·본문에 넣는 옛 방식은 DeepL이 더는 받지 않는다).
 */
final class DeepLRequests {
    private DeepLRequests() {
    }

    static final String FREE_HOST = "api-free.deepl.com", PRO_HOST = "api.deepl.com";

    /** 이 키로 부를 서버 주소 (끝의 / 없이). */
    static String base(String key) {
        return "https://" + (isFreeKey(key) ? FREE_HOST : PRO_HOST);
    }

    static boolean isFreeKey(String key) {
        return key != null && key.trim().endsWith(":fx");
    }

    /** 붙여 넣은 키를 다듬는다: 앞뒤 공백과 따옴표, 잘못 붙은 "DeepL-Auth-Key " 앞말을 뗀다. */
    static String clean(String key) {
        if (key == null) return "";
        String k = key.trim();
        if (k.regionMatches(true, 0, "DeepL-Auth-Key", 0, 14)) k = k.substring(14).trim();
        if (k.length() >= 2 && (k.charAt(0) == '"' || k.charAt(0) == '\'') && k.charAt(k.length() - 1) == k.charAt(0)) {
            k = k.substring(1, k.length() - 1).trim();
        }
        return k;
    }

    /**
     * 머리글에 넣을 수 있는 키인지: 공백·제어 문자·한글 등이 없는 ASCII. 머리글에 줄바꿈이 들어가면 다른 머리글을 끼워 넣을 수 있고
     * HttpURLConnection도 예외를 던지므로 저장하기 전에 거른다.
     */
    static boolean isValidKey(String key) {
        if (key == null || key.length() < 8 || key.length() > 200) return false;
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (c <= ' ' || c >= 0x7F) return false;
        }
        return true;
    }

    /** /v2/translate 요청 본문 (JSON). source가 null이면 DeepL이 원문 언어를 감지한다. */
    static String translateBody(String text, String source, String target) {
        StringBuilder b = new StringBuilder(text.length() + 64);
        b.append("{\"text\":[");
        quote(b, text);
        b.append("],\"target_lang\":");
        quote(b, target);
        if (source != null && !source.isEmpty()) {
            b.append(",\"source_lang\":");
            quote(b, source);
        }
        b.append('}');
        return b.toString();
    }

    /** JSON 문자열로 감싼다 (따옴표·역슬래시·제어 문자를 이스케이프). */
    static void quote(StringBuilder b, String s) {
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                case '\b': b.append("\\b"); break;
                case '\f': b.append("\\f"); break;
                default:
                    if (c < 0x20 || c == ' ' || c == ' ') {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        b.append('"');
    }

    /** HTTP 응답 코드를 화면에 보일 오류로 바꾼다. */
    static Translator.Failure failure(int code) {
        switch (code) {
            case 401:
            case 403:
                return new Translator.Failure(Translator.Failure.AUTH,
                        L.t("DeepL API 키가 맞지 않습니다. 설정에서 키를 확인해 주세요",
                                "The DeepL API key isn't valid. Check the key in settings"));
            case 456:
                return new Translator.Failure(Translator.Failure.QUOTA,
                        L.t("이번 달 DeepL 번역 한도를 모두 썼습니다", "You've used up this month's DeepL translation quota"));
            case 429:
                return new Translator.Failure(Translator.Failure.RATE,
                        L.t("DeepL에 너무 자주 요청했습니다. 잠시 뒤에 다시 해 주세요",
                                "Too many requests to DeepL. Please try again in a moment"));
            case 413:
            case 414:
                return new Translator.Failure(Translator.Failure.OTHER,
                        L.t("번역할 글이 너무 깁니다", "The text is too long to translate"));
            case 400:
                return new Translator.Failure(Translator.Failure.OTHER,
                        L.t("DeepL이 요청을 받지 않았습니다 (지원하지 않는 언어일 수 있습니다)",
                                "DeepL rejected the request (the language may not be supported)"));
            default:
                if (code >= 500) {
                    return new Translator.Failure(Translator.Failure.OTHER,
                            L.t("DeepL 서버가 바쁩니다. 잠시 뒤에 다시 해 주세요", "DeepL's servers are busy. Please try again later"));
                }
                return new Translator.Failure(Translator.Failure.OTHER,
                        L.t("DeepL 응답 오류 (HTTP " + code + ")", "DeepL error (HTTP " + code + ")"));
        }
    }

    /** 연결하지 못했을 때의 오류. */
    static Translator.Failure offline(Throwable cause) {
        return new Translator.Failure(Translator.Failure.NETWORK,
                L.t("DeepL에 연결하지 못했습니다. 인터넷 연결을 확인해 주세요",
                        "Couldn't connect to DeepL. Check your internet connection"), cause);
    }
}
