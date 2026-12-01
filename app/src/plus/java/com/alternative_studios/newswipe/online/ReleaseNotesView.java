package com.alternative_studios.newswipe.online;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.L;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * 릴리스 노트를 GitHub 웹에서처럼 보이는 창 속 WebView. GitHub가 마크다운을 바꿔 준 HTML(body_html, GitHub가 위험한 태그를 이미 걸러 냄)을
 * 앱 테마 색의 CSS로 감싸 그린다. 받은 HTML을 믿지 않고 다음처럼 가둔다.
 * <ul>
 *   <li>JavaScript·파일·콘텐츠 접근·DOM 저장소를 끄고, 앱 코드를 페이지에 이어 주지 않는다 (addJavascriptInterface 없음).</li>
 *   <li>페이지가 불러오는 모든 것을 {@link #shouldInterceptRequest}에서 가로챈다: GitHub(github.com, *.githubusercontent.com)의 https 이미지만
 *       앱이 직접 받아 넘기고(크기 제한, 이미지가 아니면 버림), 나머지는 막는다. CSP도 이미지와 인라인 스타일만 허용한다.</li>
 *   <li>링크는 WebView 안에서 열지 않고 웹 브라우저로 연다 (http·https만).</li>
 * </ul>
 * WebView를 쓸 수 없는 기기면 {@link #create}가 null을 주고, 부르는 쪽은 글로 된 변경 사항을 보인다.
 */
final class ReleaseNotesView {
    private ReleaseNotesView() {
    }

    /** 상대 주소(/TechTree-Alt/NewSwipe/raw/...)를 GitHub 웹에서처럼 푼다. */
    private static final String BASE_URL = "https://github.com/";
    private static final int MAX_IMAGE = 15 * 1024 * 1024;
    private static final int TIMEOUT_MS = 15_000;

    /** 창 안에서 노트가 차지하는 높이 (화면 높이에 대한 비율). 창은 이보다 작은 화면에서 알아서 줄인다 (AppDialog.Column). */
    private static final float HEIGHT_RATIO = 0.6f;

    /**
     * WebView를 높이가 정해진 틀에 담는다. WebView의 높이를 내용에 맞추면(WRAP_CONTENT) 페이지가 그려지기 전에 0으로 재어져
     * 창이 그 크기로 굳고, 다른 앱에 갔다 돌아와 창을 다시 그릴 때까지 내용이 보이지 않는다. 처음부터 높이를 정해 그 문제를 없앤다.
     */
    static View framed(Activity activity, WebView web) {
        android.widget.FrameLayout box = new android.widget.FrameLayout(activity);
        int height = Math.round(activity.getResources().getDisplayMetrics().heightPixels * HEIGHT_RATIO);
        box.addView(web, new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, height));
        return box;
    }

    /**
     * 변경 사항을 그린 WebView. {@link #framed}로 담아 창에 넣고, 창을 닫을 때 {@link #destroy}를 부른다.
     *
     * @param header    노트 위에 둘 글 (예: "지금 버전 2.6.0 → 새 버전 2.7.0"). 없으면 null
     * @param plainText 페이지를 그리지 못했을 때 대신 보일 글 (마크다운을 걷어 낸 변경 사항)
     * @return WebView를 쓸 수 없거나 HTML이 없으면 null
     */
    static WebView create(Activity activity, String header, String bodyHtml, String plainText) {
        if (TextUtils.isEmpty(bodyHtml)) return null;
        WebView web;
        try {
            web = new WebView(activity);
        } catch (RuntimeException e) {
            return null;   // WebView 앱이 없거나 꺼져 있다 (MissingWebViewPackageException 등)
        }
        lockDown(web.getSettings());
        web.setBackgroundColor(0);   // 창의 바탕이 그대로 보이게
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        AppTheme t = AppTheme.of(activity);
        String fallback = page(t.text, t.hint, t.accent, header,
                "<p style=\"white-space:pre-line\">" + escape(plainText == null ? "" : plainText) + "</p>");
        web.setWebViewClient(new Client(activity, fallback));
        web.loadDataWithBaseURL(BASE_URL, page(t.text, t.hint, t.accent, header, bodyHtml), "text/html", "utf-8", null);
        return web;
    }

    static void destroy(WebView web) {
        if (web == null) return;
        web.stopLoading();
        web.destroy();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private static void lockDown(WebSettings s) {
        s.setJavaScriptEnabled(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setDomStorageEnabled(false);
        s.setDatabaseEnabled(false);
        s.setGeolocationEnabled(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setSafeBrowsingEnabled(true);
    }

    // ---------------------------------------------------------------- 페이지

    private static String css(int color) {
        return String.format(Locale.ROOT, "rgba(%d,%d,%d,%.3f)",
                (color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, ((color >>> 24) & 0xFF) / 255.0);
    }

    /** GitHub의 마크다운 모양(markdown-body)을 앱의 글자색·흐린 글자색·강조색으로 따라 한다. CSS px는 dp와 같다 (viewport). */
    static String page(int textColor, int hintColor, int accentColor, String header, String bodyHtml) {
        String text = css(textColor), hint = css(hintColor), accent = css(accentColor);
        String line = css((hintColor & 0x00FFFFFF) | 0x40000000), soft = css((hintColor & 0x00FFFFFF) | 0x1A000000);
        StringBuilder b = new StringBuilder(bodyHtml.length() + 4096);
        b.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; img-src https: data:; style-src 'unsafe-inline'\">")
                .append("<style>")
                .append("html{-webkit-text-size-adjust:100%}")
                .append("body{margin:0;padding:0 24px 8px;color:").append(text)
                .append(";font:15px/1.55 sans-serif;word-wrap:break-word;overflow-wrap:anywhere}")
                .append(".header{color:").append(hint).append(";margin:0 0 12px;white-space:pre-line}")
                .append("a{color:").append(accent).append(";text-decoration:none}")
                .append("h1,h2,h3,h4,h5,h6{margin:20px 0 8px;font-weight:600;line-height:1.3}")
                .append("h1{font-size:1.6em}h2{font-size:1.35em;padding-bottom:.25em;border-bottom:1px solid ").append(line).append("}")
                .append("h3{font-size:1.15em}h4,h5,h6{font-size:1em}")
                .append("p,ul,ol,blockquote,pre,table{margin:0 0 12px}")
                .append("ul,ol{padding-left:1.6em}li+li{margin-top:.25em}")
                .append("hr{border:0;height:1px;background:").append(line).append(";margin:20px 0}")
                .append("img{max-width:100%;height:auto;border-radius:8px;vertical-align:middle}")
                .append("blockquote{padding:0 1em;color:").append(hint).append(";border-left:3px solid ").append(line).append("}")
                .append("code{font-family:monospace;font-size:.88em;padding:.15em .35em;border-radius:5px;background:").append(soft).append("}")
                .append("pre{padding:12px;overflow:auto;border-radius:8px;background:").append(soft).append("}")
                .append("pre code{padding:0;background:none}")
                .append("table{border-collapse:collapse;display:block;overflow:auto}")
                .append("th,td{padding:6px 12px;border:1px solid ").append(line).append("}")
                .append("details summary{cursor:pointer}")
                .append("</style></head><body>");
        if (header != null && !header.isEmpty()) b.append("<p class=\"header\">").append(escape(header)).append("</p>");
        b.append(bodyHtml).append("</body></html>");
        return b.toString();
    }

    /** HTML 글자로 넣을 수 있게 바꾼다 (머리글은 앱이 만든 글이지만 버전 이름이 GitHub에서 온다). */
    static String escape(String s) {
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '&': b.append("&amp;"); break;
                case '"': b.append("&quot;"); break;
                case '\'': b.append("&#39;"); break;
                default: b.append(c);
            }
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- 네트워크 가두기

    private static final class Client extends WebViewClient {
        private final Activity activity;
        private final String fallback;
        private boolean fellBack;

        Client(Activity activity, String fallback) {
            this.activity = activity;
            this.fallback = fallback;
        }

        /** 페이지가 화면에 그려질 준비가 되면 창을 다시 그리게 한다 (대화상자 창이 첫 그림을 놓치지 않게). */
        @Override
        public void onPageCommitVisible(WebView view, String url) {
            view.requestLayout();
            view.invalidate();
        }

        /** 페이지 자체를 그리지 못하면 (WebView의 오류 화면 대신) 글로 된 변경 사항을 한 번 그린다. */
        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
            if (!request.isForMainFrame() || fellBack) return;
            fellBack = true;
            view.loadDataWithBaseURL(null, fallback, "text/html", "utf-8", null);
        }

        @Override
        public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
            onReceivedError(view, request, null);
        }

        /** 링크는 웹 브라우저로 연다. WebView는 처음 그린 페이지 밖으로 나가지 않는다. */
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            String scheme = uri.getScheme();
            if ("https".equals(scheme) || "http".equals(scheme)) {
                try {
                    activity.startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (android.content.ActivityNotFoundException e) {
                    Toast.makeText(activity, L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + uri, Toast.LENGTH_LONG).show();
                }
            }
            return true;
        }

        /**
         * 페이지가 불러오는 모든 것: GitHub의 https 이미지만 앱이 받아 넘기고 나머지는 막는다 (WebView의 백그라운드 스레드).
         * loadDataWithBaseURL로 넣은 페이지 자체도 data: 주소로 여기를 지나므로 data:는 그대로 둔다 (네트워크를 쓰지 않는다).
         */
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if ("data".equals(uri.getScheme())) return null;
            if (!"GET".equalsIgnoreCase(request.getMethod()) || !allowedImageHost(uri)) return blocked();
            try {
                return fetchImage(uri.toString());
            } catch (IOException | RuntimeException e) {
                return blocked();
            }
        }
    }

    /** 노트의 이미지가 오는 곳: github.com(저장소 파일·첨부)과 *.githubusercontent.com(첨부 이미지, 외부 이미지 프록시 camo). */
    static boolean allowedImageHost(Uri uri) {
        if (!"https".equals(uri.getScheme())) return false;
        String host = uri.getHost();
        if (host == null) return false;
        host = host.toLowerCase(Locale.ROOT);
        return host.equals("github.com") || host.endsWith(".githubusercontent.com");
    }

    /** 이미지를 받는다. GitHub가 넘겨주는 곳(raw·S3 등)으로의 https 이동은 따라가며, 이미지가 아니거나 너무 크면 버린다. */
    private static WebResourceResponse fetchImage(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("Accept", "image/*");
            c.setRequestProperty("User-Agent", "NewSwipe");
            if (c.getResponseCode() != HttpURLConnection.HTTP_OK || !"https".equals(c.getURL().getProtocol())) return blocked();
            String mime = imageType(c.getContentType(), c.getURL().getPath());
            if (mime == null) return blocked();
            if (c.getContentLengthLong() > MAX_IMAGE) return blocked();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[32 * 1024];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_IMAGE) return blocked();
                }
            }
            return new WebResourceResponse(mime, null, new ByteArrayInputStream(out.toByteArray()));
        } finally {
            c.disconnect();
        }
    }

    /**
     * 이미지의 MIME 형식. 서버가 이미지라고 하면 그대로, raw.githubusercontent.com처럼 text/plain·octet-stream으로 주면 확장자로 정한다.
     * 이미지가 아니면 null.
     */
    static String imageType(String contentType, String path) {
        String mime = contentType == null ? "" : contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        if (mime.startsWith("image/")) return mime;
        if (!mime.isEmpty() && !mime.equals("text/plain") && !mime.equals("application/octet-stream")) return null;
        String p = path == null ? "" : path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".gif")) return "image/gif";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".svg")) return "image/svg+xml";   // <img>로 그리는 SVG는 스크립트를 실행하지 않는다
        return null;
    }

    private static WebResourceResponse blocked() {
        return new WebResourceResponse("text/plain", "utf-8", 403, "Blocked", null, new ByteArrayInputStream(new byte[0]));
    }
}
