package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.translate.Translator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * DeepL API로 번역한다 ({@link Translator}). 사용자가 설정에 넣은 자기 API 키를 쓰며, 보내는 것은 번역할 글과 언어,
 * 키와 앱 이름(User-Agent)뿐이다. HttpURLConnection과 기본 내장 org.json만 써서 앱에 라이브러리를 더하지 않는다.
 * 같은 서버로 가는 연결은 HttpURLConnection이 이어 쓰므로(keep-alive) 연달아 번역해도 연결을 새로 맺지 않는다.
 */
final class DeepL implements Translator {
    /** 키보드에서 기다리는 시간이라 짧게 둔다. */
    private static final int CONNECT_TIMEOUT_MS = 6_000, READ_TIMEOUT_MS = 10_000;
    /** 응답의 최대 크기. 원문 길이를 제한하므로 이보다 커질 일이 없다. */
    private static final int MAX_RESPONSE = 256 * 1024;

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

    @Override
    public Usage usage() throws Failure {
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

    /** body가 있으면 POST(JSON), 없으면 GET. 응답 본문을 돌려준다. */
    private String call(String path, String body) throws Failure {
        if (!DeepLRequests.isValidKey(key)) throw DeepLRequests.failure(403);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(DeepLRequests.base(key) + path).openConnection();
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setUseCaches(false);
            c.setRequestProperty("Authorization", "DeepL-Auth-Key " + key);
            c.setRequestProperty("User-Agent", "NewSwipe");
            c.setRequestProperty("Accept", "application/json");
            if (body != null) {
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream out = c.getOutputStream()) {
                    out.write(bytes);
                }
            }
            int code = c.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                drain(c);   // 오류 본문을 읽어 비워야 연결을 다시 쓸 수 있다
                throw DeepLRequests.failure(code);
            }
            try (InputStream in = c.getInputStream()) {
                return read(in);
            }
        } catch (Failure f) {
            throw f;
        } catch (IOException | RuntimeException e) {
            // RuntimeException: 머리글에 넣을 수 없는 글자 등 (키는 저장할 때 거르지만 만일을 위해)
            throw DeepLRequests.offline(e);
        } finally {
            // disconnect는 연결을 닫아 이어 쓰지 못하게 하므로 부르지 않는다: 본문을 다 읽으면 연결이 풀에 돌아간다.
            if (c != null && Thread.currentThread().isInterrupted()) c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8 * 1024];
        for (int n; (n = in.read(buf)) > 0; ) {
            out.write(buf, 0, n);
            if (out.size() > MAX_RESPONSE) throw new IOException("response too large");
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void drain(HttpURLConnection c) {
        try (InputStream err = c.getErrorStream()) {
            if (err == null) return;
            byte[] buf = new byte[1024];
            int total = 0;
            for (int n; (n = err.read(buf)) > 0 && total < MAX_RESPONSE; ) total += n;
        } catch (IOException ignored) {
            // 오류 본문은 쓰지 않는다
        }
    }
}
