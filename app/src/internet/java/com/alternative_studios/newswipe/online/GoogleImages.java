package com.alternative_studios.newswipe.online;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * 구글 이미지 검색. 구글은 스크립트를 실행하지 않는 요청에 결과를 주지 않으므로, 화면에 붙이지 않은 WebView로 결과 페이지를 열고
 * 다 그려지면 페이지 내용을 읽어 이미지 주소를 뽑는다 ({@link ImageRequests#googleResults}). 페이지의 이미지는 받지 않는다.
 * WebView는 검색할 때만 만들고 결과를 읽으면 바로 없앤다 (메모리를 붙잡지 않는다).
 * 미리보기·원본은 WebView 없이 받는다 ({@link ImageHttp}).
 */
final class GoogleImages implements ImageSearch {
    private static final long TIMEOUT_MS = 15_000;
    /** 페이지를 다 읽은 뒤 스크립트가 결과를 채울 때까지 잠깐 기다린다. */
    private static final long SETTLE_MS = 400;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    /** 화면 스레드에서만 만지는 지금의 WebView. */
    private WebView web;
    private volatile boolean closed;

    GoogleImages(Context context) {
        this.context = context;
    }

    @Override
    public List<Result> search(String query) throws IOException {
        CountDownLatch done = new CountDownLatch(1);
        String[] html = new String[1];
        main.post(() -> open(ImageRequests.googleUrl(query, L.ko()), page -> {
            html[0] = page;
            done.countDown();
        }));
        try {
            if (!done.await(TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                main.post(this::destroy);
                throw new IOException(L.t("구글이 응답하지 않습니다", "Google didn't respond"));
            }
        } catch (InterruptedException e) {
            main.post(this::destroy);
            throw new IOException(L.t("검색을 멈췄습니다", "Search stopped"));
        }
        if (closed) return java.util.Collections.emptyList();
        List<Result> out = ImageRequests.googleResults(html[0]);
        if (out.isEmpty()) {
            throw new IOException(L.t("구글에서 결과를 받지 못했습니다. 덕덕고로 검색해 보세요.", "Couldn't get results from Google. Try DuckDuckGo."));
        }
        return out;
    }

    /** 결과 페이지를 열고, 다 그려지면 페이지 HTML(못 읽으면 null)로 done을 부른다. 화면 스레드. */
    @SuppressLint("SetJavaScriptEnabled")
    private void open(String url, java.util.function.Consumer<String> done) {
        destroy();
        if (closed) {
            done.accept(null);
            return;
        }
        WebView w;
        try {
            w = new WebView(context);
        } catch (RuntimeException e) {   // WebView가 없거나 업데이트 중인 기기
            done.accept(null);
            return;
        }
        web = w;
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setBlockNetworkImage(true);          // 이미지는 받지 않는다 (주소만 읽는다)
        s.setLoadsImagesAutomatically(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        // 화면에 붙이지 않으므로 직접 크기를 준다 (페이지가 휴대폰 화면 너비로 그려지게).
        w.layout(0, 0, 1080, 2000);
        boolean[] finished = new boolean[1];
        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;   // 구글 안의 이동(동의·리디렉션)만 일어난다
            }

            @Override
            public void onPageFinished(WebView view, String loaded) {
                if (finished[0] || view != web) return;
                finished[0] = true;
                main.postDelayed(() -> {
                    if (view != web) {
                        done.accept(null);
                        return;
                    }
                    view.evaluateJavascript("document.documentElement.outerHTML", value -> {
                        destroy();
                        done.accept(decode(value));
                    });
                }, SETTLE_MS);
            }
        });
        w.loadUrl(url);
    }

    /** evaluateJavascript가 돌려준 JSON 문자열을 푼다. */
    private static String decode(String json) {
        if (json == null || json.length() < 2 || json.charAt(0) != '"') return null;
        try {
            return new JSONArray("[" + json + "]").getString(0);
        } catch (JSONException e) {
            return null;
        }
    }

    private void destroy() {
        WebView w = web;
        web = null;
        if (w == null) return;
        w.stopLoading();
        w.setWebViewClient(new WebViewClient());
        w.destroy();
    }

    @Override
    public byte[] fetch(String url, int maxBytes) throws IOException {
        return ImageHttp.get(url, null, maxBytes);
    }

    @Override
    public void close() {
        closed = true;
        main.post(this::destroy);
    }
}
