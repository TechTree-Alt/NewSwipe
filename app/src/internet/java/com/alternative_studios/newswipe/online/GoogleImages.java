package com.alternative_studios.newswipe.online;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.os.SystemClock;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * 구글 이미지 검색 (키보드 쪽). 결과 페이지는 따로 된 프로세스의 {@link GoogleSearchService}가 WebView로 읽고,
 * 여기서는 그 결과 부분의 글만 받아 {@link ImageRequests#googleResults}로 읽는다. 만들 때 그 프로세스에 연결해
 * 미리 띄워 두고 (검색어를 치는 동안 WebView가 준비된다), {@link #close}에서 연결을 끊으면 그 프로세스는 끝난다.
 * 미리보기·원본은 WebView 없이 받는다 ({@link ImageHttp}).
 */
final class GoogleImages implements ImageSearch, ServiceConnection {
    /** 검색 프로세스가 뜨기를 기다리는 시간. */
    private static final long CONNECT_MS = 8_000;
    /** 검색 결과를 기다리는 시간 (검색 프로세스가 스스로 끝내는 시간보다 조금 길다). */
    private static final long RESULT_MS = 20_000;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Messenger replies = new Messenger(new Handler(Looper.getMainLooper(), this::onReply));
    private final Object lock = new Object();
    private Messenger service;
    private boolean bound, closed, ready;
    private int seq, waiting;
    private String result;

    /** 화면 스레드에서 만든다. */
    GoogleImages(Context context) {
        this.context = context;
        try {
            bound = context.bindService(new Intent(context, GoogleSearchService.class), this, Context.BIND_AUTO_CREATE);
        } catch (RuntimeException e) {
            bound = false;
        }
    }

    @Override
    public List<Result> search(String query) throws IOException {
        String text;
        synchronized (lock) {
            long connectBy = SystemClock.uptimeMillis() + CONNECT_MS;
            while (service == null && !closed && bound && SystemClock.uptimeMillis() < connectBy) await(connectBy);
            if (closed) return Collections.emptyList();
            if (service == null) throw new IOException(L.t("구글 검색을 시작하지 못했습니다. 다시 시도해 보세요.", "Couldn't start Google search. Try again."));
            int id = ++seq;
            waiting = id;
            ready = false;
            result = null;
            Message m = Message.obtain(null, GoogleSearchService.MSG_SEARCH, id, 0);
            m.replyTo = replies;
            Bundle b = new Bundle();
            b.putString(GoogleSearchService.KEY_URL, ImageRequests.googleUrl(query, L.ko()));
            m.setData(b);
            try {
                service.send(m);
            } catch (RemoteException e) {
                throw new IOException(L.t("구글 검색이 멈췄습니다. 다시 시도해 보세요.", "Google search stopped. Try again."));
            }
            long by = SystemClock.uptimeMillis() + RESULT_MS;
            while (!ready && !closed && service != null && waiting == id && SystemClock.uptimeMillis() < by) await(by);
            if (closed || waiting != id) return Collections.emptyList();   // 닫았거나 새 검색이 이어받았다
            if (!ready) {
                throw new IOException(service == null ? L.t("구글 검색이 멈췄습니다. 다시 시도해 보세요.", "Google search stopped. Try again.")
                        : L.t("구글이 응답하지 않습니다", "Google didn't respond"));
            }
            text = result;
        }
        List<Result> out = ImageRequests.googleResults(text);
        if (out.isEmpty()) {
            throw new IOException(L.t("구글에서 결과를 받지 못했습니다. 다시 시도하거나 덕덕고로 검색해 보세요.",
                    "Couldn't get results from Google. Try again or use DuckDuckGo."));
        }
        return out;
    }

    private void await(long until) {
        long left = until - SystemClock.uptimeMillis();
        if (left <= 0) return;
        try {
            lock.wait(left);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            closed = true;
        }
    }

    private boolean onReply(Message m) {
        if (m.what != GoogleSearchService.MSG_RESULT) return false;
        synchronized (lock) {
            if (m.arg1 == waiting) {
                Bundle b = m.getData();
                result = b == null ? null : b.getString(GoogleSearchService.KEY_TEXT);
                ready = true;
                lock.notifyAll();
            }
        }
        return true;
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder binder) {
        synchronized (lock) {
            service = new Messenger(binder);
            lock.notifyAll();
        }
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        synchronized (lock) {
            service = null;   // 기다리던 검색은 실패로 끝난다. 시스템이 다시 띄우면 onServiceConnected가 다시 온다.
            lock.notifyAll();
        }
    }

    @Override
    public byte[] fetch(String url, int maxBytes) throws IOException {
        return ImageHttp.get(url, null, maxBytes);
    }

    @Override
    public void download(String url, File dest, long maxBytes, Progress progress) throws IOException {
        ImageHttp.download(url, dest, maxBytes, progress);
    }

    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            lock.notifyAll();
        }
        main.post(() -> {
            if (!bound) return;
            bound = false;
            try {
                context.unbindService(this);   // 검색 프로세스가 끝난다 (GoogleSearchService.onDestroy)
            } catch (RuntimeException ignored) {
                // 이미 끊겼다
            }
        });
    }
}
