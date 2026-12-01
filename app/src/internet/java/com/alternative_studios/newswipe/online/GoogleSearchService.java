package com.alternative_studios.newswipe.online;

import android.annotation.SuppressLint;
import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.os.RemoteException;
import android.os.SystemClock;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONException;

/**
 * 구글 이미지 검색을 맡는 따로 된 프로세스(":imagesearch", 매니페스트). 구글은 스크립트를 실행하지 않는 요청에 결과를 주지 않아
 * WebView로 결과 페이지를 여는데, WebView(Chromium)는 한 번 쓰면 그 프로세스에 수십 MB가 계속 남는다. 그래서 키보드 프로세스가 아니라
 * 이 프로세스에서 열고, 키보드가 연결을 끊으면(검색창·결과 창을 닫으면) 프로세스째 끝내 메모리를 모두 돌려준다.
 *
 * <p>페이지를 한 번만 읽지 않는다: 처음 찾을 때 구글은 결과 전에 확인용 페이지를 거쳐 다시 이동하는 일이 많아(쿠키가 없을 때),
 * 결과 데이터가 나타날 때까지 짧은 간격으로 페이지 안에서 찾아보고 ({@link ImageRequests#GOOGLE_EXTRACT_JS}), 한동안 나오지 않으면
 * 한 번 다시 연다. 페이지의 이미지는 받지 않는다. 키보드와는 Messenger로 주고받는다 (검색 주소 → 결과 부분의 글).
 */
public final class GoogleSearchService extends Service {
    static final int MSG_SEARCH = 1, MSG_RESULT = 2;
    static final String KEY_URL = "url", KEY_TEXT = "text";

    private static final long POLL_MS = 350;
    /** 이만큼 지나도 아무것도 없으면 한 번 다시 연다. */
    private static final long RETRY_MS = 7_000;
    /** 이만큼 지나면 찾은 것(미리보기만이라도, 없으면 빈 결과)으로 끝낸다. 키보드 쪽 기다림(GoogleImages)보다 짧아야 한다. */
    private static final long TOTAL_MS = 17_000;
    /** 원본 쌍 없이 미리보기만 보일 때, 페이지를 다 읽고 이만큼 더 기다려도 쌍이 없으면 미리보기로 끝낸다. */
    private static final long THUMB_SETTLE_MS = 2_500;

    /** 살아 있는 서비스 수. 끝날 때 0이면 프로세스를 끝낸다 (그사이 다시 연결됐으면 두다). */
    private static int alive;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Messenger messenger = new Messenger(new Handler(Looper.getMainLooper(), this::onMessage));
    private WebView web;

    // 지금 맡은 검색 (화면 스레드에서만)
    private Messenger reply;
    private int id, token;
    private String url, thumbs;
    private long started, attemptStarted, lastFinished;
    private boolean retried;

    @Override
    public void onCreate() {
        super.onCreate();
        alive++;
        // 앱의 다른 화면(변경 사항 보기)이 쓰는 WebView 저장소와 나눈다. 이 프로세스에서 WebView를 처음 쓰기 전에 불러야 한다.
        try {
            WebView.setDataDirectorySuffix("imagesearch");
        } catch (RuntimeException ignored) {
            // 이미 정했다 (같은 프로세스에서 다시 만들어졌다)
        }
        // 검색창을 열 때 연결되므로, 사용자가 검색어를 치는 동안 WebView(Chromium)를 미리 띄워 둔다.
        main.post(this::ensureWeb);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return messenger.getBinder();
    }

    @Override
    public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        reply = null;
        if (web != null) {
            web.stopLoading();
            web.destroy();
            web = null;
        }
        super.onDestroy();
        alive--;
        // 이 프로세스는 이 서비스만 쓴다: 남은 Chromium 메모리까지 돌려주도록 끝낸다 (onDestroy가 끝난 뒤에).
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (alive == 0) Process.killProcess(Process.myPid());
        }, 100);
    }

    private boolean onMessage(Message m) {
        if (m.what != MSG_SEARCH) return false;
        Bundle b = m.getData();
        String u = b == null ? null : b.getString(KEY_URL);
        if (u == null || !u.startsWith("https://www.google.com/")) return true;
        if (reply != null) send(null);   // 지난 검색은 빈 결과로 끝낸다 (키보드는 이미 버렸다)
        reply = m.replyTo;
        id = m.arg1;
        url = u;
        thumbs = null;
        retried = false;
        started = SystemClock.uptimeMillis();
        if (ensureWeb() == null) {
            send(null);
            return true;
        }
        load();
        return true;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private WebView ensureWeb() {
        if (web != null) return web;
        try {
            web = new WebView(this);
        } catch (RuntimeException e) {   // WebView가 없거나 업데이트 중인 기기
            return null;
        }
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setBlockNetworkImage(true);          // 이미지는 받지 않는다 (주소만 읽는다)
        s.setLoadsImagesAutomatically(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setUserAgentString(ImageRequests.chromeUserAgent(s.getUserAgentString()));
        // 화면에 붙이지 않으므로 직접 크기를 준다 (페이지가 휴대폰 화면 너비로 그려지게).
        web.layout(0, 0, 1080, 2000);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;   // 구글 안의 이동(확인 페이지·리디렉션)은 그대로 따라간다
            }

            @Override
            public void onPageFinished(WebView view, String loaded) {
                lastFinished = SystemClock.uptimeMillis();
            }
        });
        web.loadUrl("about:blank");
        return web;
    }

    /** 검색 주소를 (다시) 열고 찾아보기를 시작한다. */
    private void load() {
        token++;
        attemptStarted = SystemClock.uptimeMillis();
        lastFinished = 0;
        web.stopLoading();
        web.loadUrl(url);
        schedulePoll(token);
    }

    private void schedulePoll(int t) {
        main.postDelayed(() -> poll(t), POLL_MS);
    }

    /** 페이지 안에서 결과를 찾아본다. 찾으면 보내고, 아니면 조금 뒤에 다시 (한동안 없으면 한 번 다시 연다). */
    private void poll(int t) {
        if (t != token || reply == null || web == null) return;
        web.evaluateJavascript(ImageRequests.GOOGLE_EXTRACT_JS, value -> {
            if (t != token || reply == null) return;
            String text = decode(value);
            long now = SystemClock.uptimeMillis();
            if (text != null && text.startsWith("P") && text.length() > 1) {
                send(text.substring(1));
                return;
            }
            if (text != null && text.startsWith("T") && text.length() > 1) thumbs = text.substring(1);
            if (now - started > TOTAL_MS) {
                send(thumbs);
            } else if (thumbs != null && lastFinished > 0 && now - lastFinished > THUMB_SETTLE_MS) {
                send(thumbs);
            } else if (!retried && thumbs == null && now - attemptStarted > RETRY_MS) {
                retried = true;   // 확인 페이지에 멈췄거나 응답이 없다: 한 번 다시 연다 (이제 쿠키가 있다)
                load();
            } else {
                schedulePoll(t);
            }
        });
    }

    /** 결과(없으면 null)를 키보드에 보내고 페이지를 비운다 (페이지가 붙잡은 메모리를 놓는다). */
    private void send(String text) {
        Messenger to = reply;
        reply = null;
        token++;
        if (web != null) {
            web.stopLoading();
            web.loadUrl("about:blank");
        }
        if (to == null) return;
        Message m = Message.obtain(null, MSG_RESULT, id, 0);
        Bundle b = new Bundle();
        b.putString(KEY_TEXT, text);
        m.setData(b);
        try {
            to.send(m);
        } catch (RemoteException ignored) {
            // 키보드가 끝났다
        }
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
}
