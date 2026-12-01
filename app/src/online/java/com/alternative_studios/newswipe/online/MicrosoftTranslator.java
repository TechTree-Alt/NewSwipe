package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.translate.Translator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Microsoft Translator(Azure AI Translator)로 번역한다 ({@link Translator}). 사용자가 설정에 넣은 자기 Azure 키와 지역을 쓰며,
 * 보내는 것은 번역할 글과 언어, 키·지역과 앱 이름(User-Agent)뿐이다. 기본 내장 org.json만 쓴다.
 * Microsoft는 텍스트 번역으로 받은 글을 저장하지 않는다고 밝힌다 (No Trace).
 */
final class MicrosoftTranslator implements Translator {
    private final String key, region;

    MicrosoftTranslator(String key, String region) {
        this.key = key;
        this.region = region == null ? "" : region;
    }

    @Override
    public Result translate(String text, String sourceLang, String targetLang) throws Failure {
        String json = call(MicrosoftRequests.translateUrl(sourceLang, targetLang), MicrosoftRequests.translateBody(text));
        try {
            JSONObject item = new JSONArray(json).getJSONObject(0);
            String translated = item.getJSONArray("translations").getJSONObject(0).getString("text");
            JSONObject detected = item.optJSONObject("detectedLanguage");
            // 원문 언어를 정해 보냈으면 감지 결과가 없다: 보낸 언어를 그대로 감지 결과로 본다.
            String from = detected != null ? detected.optString("language", "") : sourceLang;
            return new Result(translated, from);
        } catch (JSONException e) {
            throw new Failure(Failure.OTHER,
                    L.t("Microsoft Translator 응답을 읽지 못했습니다", "Couldn't read Microsoft Translator's response"), e);
        }
    }

    /** 사용량 API가 없으므로 짧은 글을 한 번 옮겨 키와 지역이 맞는지만 본다 (한도에서 몇 글자를 쓴다). */
    @Override
    public Usage check() throws Failure {
        translate("Hi", "EN-US", "KO");
        return null;
    }

    private String call(String url, String body) throws Failure {
        if (!MicrosoftRequests.isValidKey(key)) throw MicrosoftRequests.failure(401, 0);
        Map<String, String> headers = new HashMap<>();
        headers.put("Ocp-Apim-Subscription-Key", key);
        if (MicrosoftRequests.sendsRegion(region)) headers.put("Ocp-Apim-Subscription-Region", region);
        TranslateHttp.Response r;
        try {
            r = TranslateHttp.call(url, headers, body);
        } catch (IOException | RuntimeException e) {
            throw MicrosoftRequests.offline(e);
        }
        if (r.code != 200) throw MicrosoftRequests.failure(r.code, MicrosoftRequests.errorCode(r.body));
        return r.body;
    }
}
