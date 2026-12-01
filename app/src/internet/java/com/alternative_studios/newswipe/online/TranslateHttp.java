package com.alternative_studios.newswipe.online;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 번역 엔진들이 함께 쓰는 HTTP 호출. HttpURLConnection만 써서 앱에 라이브러리를 더하지 않는다.
 * 같은 서버로 가는 연결은 HttpURLConnection이 이어 쓰므로(keep-alive), 본문을 끝까지 읽고 disconnect는 부르지 않는다.
 * 백그라운드 스레드에서 부른다.
 */
final class TranslateHttp {
    private TranslateHttp() {
    }

    /** 키보드에서 기다리는 시간이라 짧게 둔다. */
    private static final int CONNECT_TIMEOUT_MS = 6_000, READ_TIMEOUT_MS = 10_000;
    /** 응답의 최대 크기. 원문 길이를 제한하므로 이보다 커질 일이 없다. */
    private static final int MAX_RESPONSE = 256 * 1024;

    /** 응답 코드와 본문 (오류면 오류 본문). */
    static final class Response {
        final int code;
        final String body;

        Response(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    /**
     * 머리글에 넣을 수 있는 값인지: 공백·제어 문자·ASCII 밖의 글자가 없다. 머리글에 줄바꿈이 들어가면 다른 머리글을 끼워 넣을 수 있고
     * HttpURLConnection도 예외를 던지므로 키는 저장하기 전에 거른다.
     */
    static boolean isHeaderSafe(String v, int minLength, int maxLength) {
        if (v == null || v.length() < minLength || v.length() > maxLength) return false;
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c <= ' ' || c >= 0x7F) return false;
        }
        return true;
    }

    /**
     * body가 있으면 POST(JSON), 없으면 GET. 연결하지 못하면 IOException (머리글에 넣을 수 없는 글자 등은 IllegalArgumentException).
     */
    static Response call(String url, Map<String, String> headers, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "NewSwipe");
            c.setRequestProperty("Accept", "application/json");
            for (Map.Entry<String, String> h : headers.entrySet()) c.setRequestProperty(h.getKey(), h.getValue());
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
            InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            if (in == null) return new Response(code, "");
            try (InputStream s = in) {
                // 오류 본문도 끝까지 읽어야 연결을 다시 쓸 수 있다
                return new Response(code, read(s));
            }
        } catch (IOException | RuntimeException e) {
            c.disconnect();   // 실패한 연결은 이어 쓰지 않는다
            throw e;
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
}
