package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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
        HttpURLConnection c = open(url, referer, maxBytes);
        try (InputStream in = c.getInputStream()) {
            long length = c.getContentLengthLong();
            ByteArrayOutputStream out = new ByteArrayOutputStream(length > 0 ? (int) length : 32 * 1024);
            copy(in, out, maxBytes, length, null);
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            c.disconnect();
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        }
    }

    /** 응답 본문을 읽는 쪽 (본문을 메모리에 통째로 두지 않고 흘려 읽는다). */
    interface BodyReader<T> {
        T read(InputStream in) throws IOException;
    }

    /** 성공한 응답의 본문을 reader로 흘려 읽는다. maxBytes를 넘게 읽으면 IOException. */
    static <T> T read(String url, String referer, long maxBytes, BodyReader<T> reader) throws IOException {
        HttpURLConnection c = open(url, referer, maxBytes);
        try (InputStream in = new Limited(c.getInputStream(), maxBytes)) {
            return reader.read(in);
        } catch (IOException | RuntimeException e) {
            c.disconnect();
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        }
    }

    /** 응답 본문을 파일로 받는다 (메모리에 통째로 두지 않는다). 실패하거나 멈추면 파일을 지우고 IOException. */
    static void download(String url, File dest, long maxBytes, ImageSearch.Progress progress) throws IOException {
        // 원본은 사이트마다 한 번 받고 말아, 연결을 남겨 두어도(keep-alive) 다시 쓰지 않고 소켓·버퍼만 붙잡는다.
        HttpURLConnection c = open(url, null, maxBytes, true);
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(dest)) {
            copy(in, out, maxBytes, c.getContentLengthLong(), progress);
        } catch (IOException | RuntimeException e) {
            c.disconnect();
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        }
    }

    private static HttpURLConnection open(String url, String referer, long maxBytes) throws IOException {
        return open(url, referer, maxBytes, false);
    }

    private static HttpURLConnection open(String url, String referer, long maxBytes, boolean close) throws IOException {
        if (!ImageRequests.isWeb(url)) throw new IOException("bad url");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Accept", "*/*");
            if (referer != null) c.setRequestProperty("Referer", referer);
            if (close) c.setRequestProperty("Connection", "close");
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            if (c.getContentLengthLong() > maxBytes) throw new IOException("too large");
            return c;
        } catch (IOException | RuntimeException e) {
            c.disconnect();
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        }
    }

    private static void copy(InputStream in, OutputStream out, long maxBytes, long total, ImageSearch.Progress progress) throws IOException {
        byte[] buf = new byte[16 * 1024];
        long read = 0;
        for (int n; (n = in.read(buf)) > 0; ) {
            out.write(buf, 0, n);
            read += n;
            if (read > maxBytes) throw new IOException("too large");
            if (progress != null && !progress.update(read, total)) throw new IOException("cancelled");
        }
    }

    /** maxBytes를 넘게 읽으면 IOException을 던지는 스트림. */
    private static final class Limited extends java.io.FilterInputStream {
        private long left;

        Limited(InputStream in, long max) {
            super(in);
            left = max;
        }

        private void count(long n) throws IOException {
            if (n > 0 && (left -= n) < 0) throw new IOException("too large");
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) count(1);
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            count(n);
            return n;
        }
    }
}
