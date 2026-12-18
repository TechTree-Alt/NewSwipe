package com.alternative_studios.newswipe.online;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.DeadObjectException;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import java.io.IOException;

/**
 * 인터넷 프로세스({@link NetService})와의 연결. 앱 안에서 하나만 둔다 (키보드와 설정 화면이 함께 쓴다).
 *
 * <ul>
 *   <li>처음 요청할 때 서비스를 묶고 (그때 인터넷 프로세스가 만들어진다), 연결이 될 때까지 기다린다.</li>
 *   <li>마지막 요청이 끝나고 {@link #IDLE_MS} 동안 다음 요청이 없으면 연결을 끊는다. 그러면 서비스가 프로세스를 끝내
 *       HTTPS가 쥔 메모리를 모두 돌려준다. 그 안에 다시 요청하면 같은 프로세스와 같은 HTTPS 연결(keep-alive)을 이어 쓴다.</li>
 *   <li>인터넷 프로세스가 끝나 있었으면 (끊는 때와 겹쳤거나 시스템이 메모리가 모자라 끝냈으면) 한 번 다시 묶는다.</li>
 * </ul>
 * 네트워크를 기다리므로 백그라운드 스레드에서만 부른다 (연결 소식이 화면 스레드로 오므로 화면 스레드에서 부르면 기다릴 수 없다).
 */
final class NetLink {
    private NetLink() {
    }

    /** 이만큼 요청이 없으면 인터넷 프로세스를 끝낸다. 이어서 몇 번 쓰는 동안은 프로세스와 HTTPS 연결을 이어 쓴다. */
    static final long IDLE_MS = 45_000;
    /** 인터넷 프로세스가 뜨기를 기다리는 시간. */
    private static final long CONNECT_MS = 5_000;

    /** 묶은 서비스에 보낼 요청과 응답 읽기. */
    interface Call<T> {
        void write(Parcel data);

        /** 응답에서 OK 다음을 읽는다. */
        T read(Parcel reply);
    }

    /**
     * 요청이 실패했다. kind는 번역이면 Translator.Failure의 종류, 그 밖에는 {@link NetService#OTHER}나
     * {@link NetService#CANCELLED}. 메시지는 사용자에게 그대로 보인다 (인터넷 프로세스가 앱 언어로 만든다).
     */
    static final class Failed extends IOException {
        final int kind;

        Failed(int kind, String message, Throwable cause) {
            super(message, cause);
            this.kind = kind;
        }
    }

    private static final Object LOCK = new Object();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable UNBIND = NetLink::unbindIfIdle;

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

        /** 인터넷 프로세스가 끝났다. 묶어 둔 동안이면 시스템이 다시 띄워 onServiceConnected가 다시 온다. */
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

    /** 요청 하나를 인터넷 프로세스에서 한다. 인터넷 프로세스가 끝나 있었으면 한 번 다시 묶어 보낸다. */
    static <T> T run(Context context, int code, Call<T> call) throws Failed {
        if (Looper.myLooper() == Looper.getMainLooper()) throw new IllegalStateException("network off the main thread");
        synchronized (LOCK) {
            users++;
            MAIN.removeCallbacks(UNBIND);
        }
        try {
            for (int attempt = 0; ; attempt++) {
                IBinder b = connect(context);
                Parcel data = Parcel.obtain(), reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(NetService.DESCRIPTOR);
                    call.write(data);
                    b.transact(code, data, reply, 0);
                    if (reply.readInt() == NetService.OK) return call.read(reply);
                    int kind = reply.readInt();
                    throw new Failed(kind, reply.readString(), null);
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
    private static IBinder connect(Context context) throws Failed {
        synchronized (LOCK) {
            long end = SystemClock.uptimeMillis() + CONNECT_MS;
            while (binder == null) {
                if (conn == null) {
                    Context a = context.getApplicationContext();
                    Conn c = new Conn();
                    boolean bound;
                    try {
                        bound = a.bindService(new Intent(a, NetService.class), c, Context.BIND_AUTO_CREATE);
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

    /** 쉬는 동안: 연결을 끊는다 (서비스가 인터넷 프로세스를 끝낸다). */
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

    private static Failed unavailable(Throwable cause) {
        return new Failed(NetService.OTHER,
                L.t("인터넷 기능을 시작하지 못했습니다. 잠시 뒤에 다시 시도해 주세요", "Couldn't start the internet service. Try again in a moment"),
                cause);
    }

    /**
     * 인터넷 프로세스가 파일을 받는 동안 알려 오는 진행 (받은 양, 전체 크기). 받는 쪽의 {@link ImageSearch.Progress}에 넘기고,
     * 그것이 false를 돌려주면(취소) 인터넷 프로세스에 멈추라고 답한다. 요청에 {@link Parcel#writeStrongBinder}로 함께 보낸다.
     */
    static final class ProgressBinder extends Binder {
        private final ImageSearch.Progress progress;

        ProgressBinder(ImageSearch.Progress progress) {
            this.progress = progress;
        }

        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code != NetService.PROGRESS) return super.onTransact(code, data, reply, flags);
            if (Binder.getCallingUid() != android.os.Process.myUid()) throw new SecurityException("not this app");
            long read = data.readLong(), total = data.readLong();
            boolean go;
            try {
                go = progress.update(read, total);
            } catch (RuntimeException e) {
                go = false;
            }
            if (reply != null) reply.writeInt(go ? 1 : 0);
            return true;
        }
    }
}
