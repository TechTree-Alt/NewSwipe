package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.translate.Translator;

import java.util.Locale;

/**
 * Microsoft Translator(Azure AI Translator, Text Translation v3) 요청을 만들고 응답 코드를 오류로 바꾸는 부분
 * (네트워크·org.json 없이 시험할 수 있게 {@link MicrosoftTranslator}에서 떼어 냈다).
 *
 * <p>전역 주소(api.cognitive.microsofttranslator.com)로 보내고, 키는 Ocp-Apim-Subscription-Key 머리글로,
 * 지역 리소스면 그 지역을 Ocp-Apim-Subscription-Region 머리글로 보낸다. 지역을 빼면 지역 리소스의 키는 401로 거절된다.
 */
final class MicrosoftRequests {
    private MicrosoftRequests() {
    }

    static final String HOST = "api.cognitive.microsofttranslator.com";

    /** 머리글에 넣을 수 있는 키인지 (Azure 키는 32자 또는 그보다 긴 영숫자). */
    static boolean isValidKey(String key) {
        return TranslateHttp.isHeaderSafe(key, 16, 200);
    }

    /** 지역 머리글을 보낼지: 비었거나 "global"이면 보내지 않는다. */
    static boolean sendsRegion(String region) {
        return region != null && !region.isEmpty() && !"global".equals(region);
    }

    /** NewSwipe의 언어 코드(DeepL 꼴, TranslateLanguages)를 Microsoft Translator의 코드로. */
    static String code(String lang) {
        switch (lang) {
            case "EN-US": case "EN-GB": return "en";
            case "ZH-HANS": return "zh-Hans";
            case "ZH-HANT": return "zh-Hant";
            case "PT-BR": return "pt";
            case "PT-PT": return "pt-pt";
            default: return lang.toLowerCase(Locale.ROOT);
        }
    }

    /** /translate 주소. source가 null이면 Microsoft Translator가 원문 언어를 감지한다. */
    static String translateUrl(String source, String target) {
        StringBuilder b = new StringBuilder("https://").append(HOST).append("/translate?api-version=3.0&to=").append(code(target));
        if (source != null && !source.isEmpty()) b.append("&from=").append(code(source));
        return b.toString();
    }

    /** 요청 본문: [{"Text": "..."}]. */
    static String translateBody(String text) {
        StringBuilder b = new StringBuilder(text.length() + 16);
        b.append("[{\"Text\":");
        TranslateHttp.quote(b, text);
        b.append("}]");
        return b.toString();
    }

    /** 오류 본문 {"error":{"code":403001,"message":"..."}}의 code (없으면 0). org.json 없이 숫자만 찾는다. */
    static int errorCode(String body) {
        if (body == null) return 0;
        int at = body.indexOf("\"code\"");
        if (at < 0) return 0;
        int i = body.indexOf(':', at);
        if (i < 0) return 0;
        i++;
        while (i < body.length() && (body.charAt(i) == ' ' || body.charAt(i) == '"')) i++;
        int start = i;
        while (i < body.length() && Character.isDigit(body.charAt(i))) i++;
        if (i == start || i - start > 9) return 0;
        return Integer.parseInt(body.substring(start, i));
    }

    /** HTTP 응답 코드와 오류 본문의 code를 화면에 보일 오류로 바꾼다. */
    static Translator.Failure failure(int http, int code) {
        switch (http) {
            case 401:
                return new Translator.Failure(Translator.Failure.AUTH,
                        L.t("Microsoft Translator 키나 지역이 맞지 않습니다. 설정에서 확인해 주세요",
                                "The Microsoft Translator key or region isn't valid. Check them in settings"));
            case 403:
                if (code == 403001) {
                    return new Translator.Failure(Translator.Failure.QUOTA,
                            L.t("Microsoft Translator 무료 한도를 모두 썼습니다", "You've used up the Microsoft Translator free quota"));
                }
                return new Translator.Failure(Translator.Failure.AUTH,
                        L.t("Microsoft Translator가 요청을 허락하지 않았습니다. Azure 리소스 설정을 확인해 주세요",
                                "Microsoft Translator didn't allow the request. Check your Azure resource"));
            case 429:
                return new Translator.Failure(Translator.Failure.RATE,
                        L.t("Microsoft Translator에 너무 자주 요청했습니다. 잠시 뒤에 다시 해 주세요",
                                "Too many requests to Microsoft Translator. Please try again in a moment"));
            case 400:
                if (code == 400035 || code == 400036) {
                    return new Translator.Failure(Translator.Failure.OTHER,
                            L.t("Microsoft Translator가 지원하지 않는 언어입니다", "Microsoft Translator doesn't support this language"));
                }
                if (code == 400050 || code == 400077) {
                    return new Translator.Failure(Translator.Failure.OTHER,
                            L.t("번역할 글이 너무 깁니다", "The text is too long to translate"));
                }
                return new Translator.Failure(Translator.Failure.OTHER,
                        L.t("Microsoft Translator가 요청을 받지 않았습니다 (" + code + ")",
                                "Microsoft Translator rejected the request (" + code + ")"));
            default:
                if (http == 408 || http >= 500) {
                    return new Translator.Failure(Translator.Failure.OTHER,
                            L.t("Microsoft Translator 서버가 바쁩니다. 잠시 뒤에 다시 해 주세요",
                                    "Microsoft Translator's servers are busy. Please try again later"));
                }
                return new Translator.Failure(Translator.Failure.OTHER,
                        L.t("Microsoft Translator 응답 오류 (HTTP " + http + ")", "Microsoft Translator error (HTTP " + http + ")"));
        }
    }

    static Translator.Failure offline(Throwable cause) {
        return new Translator.Failure(Translator.Failure.NETWORK,
                L.t("Microsoft Translator에 연결하지 못했습니다. 인터넷 연결을 확인해 주세요",
                        "Couldn't connect to Microsoft Translator. Check your internet connection"), cause);
    }
}
