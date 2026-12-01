package com.alternative_studios.newswipe.online;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 이미지 검색이 쓰는 HTTP GET. HttpURLConnection만 쓴다. 검색 사이트와 이미지 서버가 앱의 요청을 막지 않도록
 * 휴대폰 브라우저처럼 보이는 User-Agent를 쓴다 (쿠키·기기 정보는 보내지 않는다). 백그라운드 스레드에서 부른다.
 */
final class ImageHttp {
    private ImageHttp() {
    }

    private static final int CONNECT_TIMEOUT_MS = 6_000, READ_TIMEOUT_MS = 12_000;
    static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36";

    /** 성공한 응답의 본문. 2xx가 아니거나 maxBytes를 넘으면 IOException. */
    static byte[] get(String url, String referer, int maxBytes) throws IOException {
        if (!ImageRequests.isWeb(url)) throw new IOException("bad url");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Accept", "*/*");
            if (referer != null) c.setRequestProperty("Referer", referer);
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            long length = c.getContentLengthLong();
            if (length > maxBytes) throw new IOException("too large");
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream(length > 0 ? (int) length : 64 * 1024);
                byte[] buf = new byte[16 * 1024];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > maxBytes) throw new IOException("too large");
                }
                return out.toByteArray();
            }
        } catch (IOException | RuntimeException e) {
            c.disconnect();
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        }
    }
}
