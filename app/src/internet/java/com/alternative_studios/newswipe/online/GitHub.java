package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * GitHub 릴리스 API와 파일 받기. 로그인 없이 공개 API만 쓰며, 보내는 것은 요청 주소와 앱 이름(User-Agent)뿐이다.
 * 모든 메서드는 네트워크를 쓰므로 백그라운드 스레드에서 부른다. HTTPS의 메모리가 키보드 프로세스에 남지 않게, 인터넷 프로세스
 * ({@link NetService}: 사전·언어 팩, 앱 업데이트)에서만 부른다.
 */
final class GitHub {
    private GitHub() {
    }

    static final String REPO = "TechTree-Alt/NewSwipe";
    static final String PAGE = "https://github.com/" + REPO;
    private static final String API = "https://api.github.com/repos/" + REPO;
    /**
     * 프리셋 갤러리: presets 브랜치의 gallery.json (승인된 프리셋 제출 이슈를 .github/workflows/presets.yml이 모아 둔다).
     * raw.githubusercontent.com은 API가 아니라 시간당 요청 한도가 없다.
     */
    static final String PRESET_GALLERY = "https://raw.githubusercontent.com/" + REPO + "/presets/gallery.json";
    /** 테마 갤러리: themes 브랜치의 themes.json (승인된 테마 제출 이슈를 .github/workflows/themes.yml이 모아 둔다). */
    static final String THEME_GALLERY = "https://raw.githubusercontent.com/" + REPO + "/themes/themes.json";
    private static final int CONNECT_TIMEOUT_MS = 15_000, READ_TIMEOUT_MS = 30_000;
    /** API 응답(릴리스 목록)의 최대 크기. 설명이 긴 릴리스가 많아도 이만큼이면 충분하다. */
    private static final int MAX_JSON = 4 * 1024 * 1024;

    /** 'Latest'로 표시된 앱 릴리스 (사전·언어 팩 릴리스는 Latest로 표시하지 않는다). */
    static Releases.Release latestApp() throws IOException {
        try {
            return release(new JSONObject(getText(API + "/releases/latest", "application/vnd.github+json")));
        } catch (JSONException e) {
            throw new IOException(L.t("GitHub 응답을 읽지 못했습니다", "Couldn't read GitHub's response"), e);
        }
    }

    /** 최근 릴리스 목록 (팩 릴리스를 찾는 데 쓴다). */
    static List<Releases.Release> recent() throws IOException {
        try {
            JSONArray a = new JSONArray(getText(API + "/releases?per_page=50", "application/vnd.github+json"));
            List<Releases.Release> out = new ArrayList<>(a.length());
            for (int i = 0; i < a.length(); i++) {
                JSONObject r = a.getJSONObject(i);
                if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue;
                out.add(release(r));
            }
            return out;
        } catch (JSONException e) {
            throw new IOException(L.t("GitHub 응답을 읽지 못했습니다", "Couldn't read GitHub's response"), e);
        }
    }

    private static Releases.Release release(JSONObject r) {
        List<Releases.Asset> assets = new ArrayList<>();
        JSONArray a = r.optJSONArray("assets");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String url = o.optString("browser_download_url", "");
                if (!url.startsWith("https://")) continue;
                assets.add(new Releases.Asset(o.optString("name", ""), url, o.optLong("size", -1)));
            }
        }
        return new Releases.Release(r.optString("tag_name", ""), r.optString("name", ""), r.optString("body", ""),
                r.optString("html_url", ""), r.optString("published_at", ""), assets);
    }

    private static String getText(String url, String accept) throws IOException {
        HttpURLConnection c = open(url, accept);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > MAX_JSON) throw new IOException(L.t("GitHub 응답이 너무 큽니다", "GitHub's response is too large"));
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }

    /** 파일 내려받기. 다 읽거나 닫으면 연결을 끊는다. */
    static Download download(Releases.Asset asset) throws IOException {
        HttpURLConnection c = open(asset.url, "application/octet-stream");
        long length = c.getContentLengthLong();
        return new Download(c, length > 0 ? length : asset.size);
    }

    /**
     * 파일을 dest로 받는다 (인터넷 프로세스에서 사전·언어 팩을 받을 때). maxBytes를 넘으면 IOException, progress가 false를 돌려주면
     * {@link Cancelled}. 실패하면 받던 파일을 지운다.
     */
    static void downloadTo(String url, File dest, long maxBytes, ImageSearch.Progress progress) throws IOException {
        try (Download in = download(new Releases.Asset("", url, -1)); OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[64 * 1024];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (in.bytesRead() > maxBytes) throw new IOException(L.t("파일이 너무 큽니다", "The file is too large"));
                if (progress != null && !progress.update(in.bytesRead(), in.total)) throw new Cancelled();
            }
        } catch (IOException | RuntimeException e) {
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            throw e;
        }
    }

    /** 연결을 열고 응답 코드를 확인한다. 받는 파일은 objects.githubusercontent.com으로 넘겨지며 HttpURLConnection이 따라간다. */
    private static HttpURLConnection open(String url, String accept) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(CONNECT_TIMEOUT_MS);
        c.setReadTimeout(READ_TIMEOUT_MS);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("Accept", accept);
        c.setRequestProperty("User-Agent", "NewSwipe");
        int code;
        try {
            code = c.getResponseCode();
        } catch (IOException e) {
            c.disconnect();
            throw new IOException(L.t("GitHub에 연결하지 못했습니다. 인터넷 연결을 확인해 주세요",
                    "Couldn't connect to GitHub. Check your internet connection"), e);
        }
        if (code == HttpURLConnection.HTTP_OK) return c;
        c.disconnect();
        if (code == 403 || code == 429) {
            // 로그인하지 않은 요청은 IP마다 시간당 60번으로 제한된다.
            throw new IOException(L.t("GitHub 요청 한도를 넘었습니다. 잠시 뒤에 다시 해 주세요",
                    "GitHub's request limit was reached. Please try again later"));
        }
        if (code == HttpURLConnection.HTTP_NOT_FOUND) throw new IOException(L.t("GitHub에서 찾지 못했습니다", "Not found on GitHub"));
        throw new IOException(L.t("GitHub 응답 오류 (HTTP " + code + ")", "GitHub error (HTTP " + code + ")"));
    }

    /** 받는 중인 파일. 읽은 양을 세고, 취소하면 다음 읽기에서 {@link Cancelled}를 던진다. */
    static final class Download extends FilterInputStream implements ProgressBox.Transfer {
        private final HttpURLConnection connection;
        /** 전체 크기 (모르면 -1). */
        final long total;
        private volatile long read;
        private volatile boolean cancelled;

        Download(HttpURLConnection c, long total) throws IOException {
            super(c.getInputStream());
            connection = c;
            this.total = total;
        }

        @Override
        public long bytesRead() {
            return read;
        }

        @Override
        public long total() {
            return total;
        }

        @Override
        public void cancel() {
            cancelled = true;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (cancelled) throw new Cancelled();
            int n = super.read(b, off, len);
            if (n > 0) read += n;
            return n;
        }

        @Override
        public int read() throws IOException {
            if (cancelled) throw new Cancelled();
            int c = super.read();
            if (c >= 0) read++;
            return c;
        }

        @Override
        public long skip(long n) throws IOException {
            long s = super.skip(n);
            if (s > 0) read += s;
            return s;
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                connection.disconnect();
            }
        }
    }

    /** 사용자가 받기를 취소했다. */
    static final class Cancelled extends IOException {
        Cancelled() {
            super(L.t("취소했습니다", "Cancelled"));
        }
    }
}
