package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.translate.Translator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

/**
 * DeepL API로 번역한다 ({@link Translator}). 사용자가 설정에 넣은 자기 API 키를 쓰며, 보내는 것은 번역할 글과 언어,
 * 키와 앱 이름(User-Agent)뿐이다. 기본 내장 org.json만 쓴다.
 */
final class DeepL implements Translator {
    private final String key;

    DeepL(String key) {
        this.key = DeepLRequests.clean(key);
    }

    @Override
    public Result translate(String text, String sourceLang, String targetLang) throws Failure {
        String json = call("/v2/translate", DeepLRequests.translateBody(text, sourceLang, targetLang));
        try {
            JSONArray a = new JSONObject(json).getJSONArray("translations");
            JSONObject t = a.getJSONObject(0);
            return new Result(t.getString("text"), t.optString("detected_source_language", ""));
        } catch (JSONException e) {
            throw unreadable(e);
        }
    }

    /** 이번 달 사용량 (/v2/usage). 키가 틀리면 AUTH 실패. */
    @Override
    public Usage check() throws Failure {
        String json = call("/v2/usage", null);
        try {
            JSONObject o = new JSONObject(json);
            return new Usage(o.optLong("character_count", 0), o.optLong("character_limit", 0));
        } catch (JSONException e) {
            throw unreadable(e);
        }
    }

    private static Failure unreadable(Throwable cause) {
        return new Failure(Failure.OTHER, L.t("DeepL 응답을 읽지 못했습니다", "Couldn't read DeepL's response"), cause);
    }

    /** body가 있으면 POST(JSON), 없으면 GET. 성공한 응답의 본문을 돌려준다. */
    private String call(String path, String body) throws Failure {
        if (!DeepLRequests.isValidKey(key)) throw DeepLRequests.failure(403);
        // 키는 Authorization 머리글로만 보낸다 (주소·본문에 넣지 않는다).
        Map<String, String> headers = Collections.singletonMap("Authorization", "DeepL-Auth-Key " + key);
        TranslateHttp.Response r;
        try {
            r = TranslateHttp.call(DeepLRequests.base(key) + path, headers, body);
        } catch (IOException | RuntimeException e) {
            throw DeepLRequests.offline(e);
        }
        if (r.code != 200) throw DeepLRequests.failure(r.code);
        return r.body;
    }
}
