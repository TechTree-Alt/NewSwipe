package com.alternative_studios.newswipe.online;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.DeadObjectException;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.translate.Translator;

/**
 * 번역 프로세스({@link TranslateService})와의 연결. 앱 안에서 하나만 둔다 (키보드와 설정 화면이 함께 쓴다).
 *
 * <ul>
 *   <li>처음 번역할 때 서비스를 묶고 (그때 번역 프로세스가 만들어진다), 연결이 될 때까지 기다린다.</li>
 *   <li>마지막 요청이 끝나고 {@link #IDLE_MS} 동안 다음 요청이 없으면 연결을 끊는다. 그러면 서비스가 프로세스를 끝내
 *       HTTPS가 쥔 메모리를 모두 돌려준다. 그 안에 다시 번역하면 같은 프로세스와 같은 HTTPS 연결(keep-alive)을 이어 쓴다.</li>
 *   <li>번역 프로세스가 끝나 있었으면 (끊는 때와 겹쳤거나 시스템이 메모리가 모자라 끝냈으면) 한 번 다시 묶는다.</li>
 * </ul>
 * 네트워크를 기다리므로 백그라운드 스레드에서만 부른다 (연결 소식이 화면 스레드로 오므로 화면 스레드에서 부르면 기다릴 수 없다).
 */
final class TranslateLink {
    private TranslateLink() {
    }

    /** 이만큼 번역하지 않으면 번역 프로세스를 끝낸다. 이어서 몇 번 번역하는 동안은 프로세스와 HTTPS 연결을 이어 쓴다. */
    static final long IDLE_MS = 45_000;
    /** 번역 프로세스가 뜨기를 기다리는 시간. */
    private static final long CONNECT_MS = 5_000;

    /** 묶은 서비스에 보낼 요청과 응답 읽기. */
    interface Call<T> {
        void write(Parcel data);

        /** 응답에서 OK 다음을 읽는다. */
        T read(Parcel reply);
    }

    private static final Object LOCK = new Object();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable UNBIND = TranslateLink::unbindIfIdle;

    // LOCK으로 지킨다.
    private static Context app;
    private static Conn conn;
    private static IBinder binder;
    /** 응답을 기다리는 요청 수. 0이 되면 IDLE_MS 뒤에 연결을 끊는다. */
    private static int users;

    private static final class Conn implements ServiceConnection {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            synchronized (LOCK) {
                if (conn != this) return;
                binder = service;
                LOCK.notifyAll();
            }
        }

        /** 번역 프로세스가 끝났다. 묶어 둔 동안이면 시스템이 다시 띄워 onServiceConnected가 다시 온다. */
        @Override
        public void onServiceDisconnected(ComponentName name) {
            synchronized (LOCK) {
                if (conn == this) binder = null;
            }
        }

        /** 이 연결로는 다시 이어지지 않는다: 버리고 다음 요청 때 새로 묶는다. */
        @Override
        public void onBindingDied(ComponentName name) {
            synchronized (LOCK) {
                if (conn != this) return;
                drop();
                LOCK.notifyAll();
            }
        }
    }

    /** 요청 하나를 번역 프로세스에서 한다. 번역 프로세스가 끝나 있었으면 한 번 다시 묶어 보낸다. */
    static <T> T run(Context context, int code, String engine, String key, String region, Call<T> call)
            throws Translator.Failure {
        if (Looper.myLooper() == Looper.getMainLooper()) throw new IllegalStateException("translate off the main thread");
        synchronized (LOCK) {
            users++;
            MAIN.removeCallbacks(UNBIND);
        }
        try {
            for (int attempt = 0; ; attempt++) {
                IBinder b = connect(context);
                Parcel data = Parcel.obtain(), reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(TranslateService.DESCRIPTOR);
                    data.writeString(engine);
                    data.writeString(key);
                    data.writeString(region);
                    call.write(data);
                    b.transact(code, data, reply, 0);
                    if (reply.readInt() == TranslateService.OK) return call.read(reply);
                    int kind = reply.readInt();
                    throw new Translator.Failure(kind, reply.readString());
                } catch (DeadObjectException e) {
                    synchronized (LOCK) {
                        if (binder == b) drop();   // 끝난 프로세스의 연결: 버리고 새로 묶는다
                    }
                    if (attempt >= 1) throw unavailable(e);
                } catch (RemoteException | RuntimeException e) {
                    throw unavailable(e);
                } finally {
                    data.recycle();
                    reply.recycle();
                }
            }
        } finally {
            synchronized (LOCK) {
                if (--users == 0) MAIN.postDelayed(UNBIND, IDLE_MS);
            }
        }
    }

    /** 묶여 있지 않으면 묶고, 연결될 때까지 기다린다. */
    private static IBinder connect(Context context) throws Translator.Failure {
        synchronized (LOCK) {
            long end = SystemClock.uptimeMillis() + CONNECT_MS;
            while (binder == null) {
                if (conn == null) {
                    Context a = context.getApplicationContext();
                    Conn c = new Conn();
                    boolean bound;
                    try {
                        bound = a.bindService(new Intent(a, TranslateService.class), c, Context.BIND_AUTO_CREATE);
                    } catch (RuntimeException e) {
                        throw unavailable(e);
                    }
                    if (!bound) {
                        a.unbindService(c);
                        throw unavailable(null);
                    }
                    app = a;
                    conn = c;
                }
                long left = end - SystemClock.uptimeMillis();
                if (left <= 0) throw unavailable(null);
                try {
                    LOCK.wait(left);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw unavailable(e);
                }
            }
            return binder;
        }
    }

    /** 쉬는 동안: 연결을 끊는다 (서비스가 번역 프로세스를 끝낸다). */
    private static void unbindIfIdle() {
        synchronized (LOCK) {
            if (users == 0) drop();
        }
    }

    /** 연결을 끊고 잊는다 (LOCK을 쥐고 부른다). */
    private static void drop() {
        Conn c = conn;
        conn = null;
        binder = null;
        if (c != null) {
            try {
                app.unbindService(c);
            } catch (IllegalArgumentException ignored) {
                // 이미 풀렸다
            }
        }
    }

    private static Translator.Failure unavailable(Throwable cause) {
        return new Translator.Failure(Translator.Failure.OTHER,
                L.t("번역 서비스를 시작하지 못했습니다. 잠시 뒤 다시 해 주세요", "Couldn't start the translation service. Try again in a moment"),
                cause);
    }
}
