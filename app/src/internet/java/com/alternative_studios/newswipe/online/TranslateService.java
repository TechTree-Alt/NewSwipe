package com.alternative_studios.newswipe.online;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Process;
import android.os.RemoteException;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.translate.Translator;

/**
 * 번역 엔진에 HTTPS로 묻는 일을 키보드·설정 화면과 따로 떨어진 프로세스(":translate", 매니페스트)에서 한다.
 *
 * <p>HTTPS를 한 번이라도 쓰면 그 프로세스에 TLS(Conscrypt·BoringSSL)와 인증서 저장소, 연결 풀(keep-alive), 그 코드의 JIT 결과,
 * 커진 Java 힙이 프로세스가 끝날 때까지 남는다 (돌려줄 방법이 없다). 키보드 프로세스에서 번역하면 번역을 한 번만 써도 키보드가 내려갈
 * 때까지 메모리가 20MB 가까이 늘어 있었다. 그래서 번역은 이 프로세스에서 하고, 잠시 쓰지 않으면 ({@link TranslateLink}가 연결을 끊으면)
 * 프로세스를 끝내 그 메모리를 모두 돌려준다. 번역을 쓰지 않으면 이 프로세스는 만들어지지도 않는다.
 *
 * <p>내보내지 않은 서비스라 이 앱만 묶을 수 있다. 요청은 동기 Binder 호출이며 ({@link TranslateLink}), 호출한 쪽의 백그라운드 스레드가
 * 응답을 기다린다.
 */
public final class TranslateService extends Service {
    static final String DESCRIPTOR = "com.alternative_studios.newswipe.online.TranslateService";
    /** 요청: 엔진·키·지역 다음에 원문·원문 언어(null 가능)·대상 언어. 응답: OK, 번역문, 감지한 언어. */
    static final int TRANSLATE = IBinder.FIRST_CALL_TRANSACTION;
    /** 요청: 엔진·키·지역. 응답: OK, 사용량이 있는지(1/0), 쓴 양, 한도. */
    static final int CHECK = IBinder.FIRST_CALL_TRANSACTION + 1;
    /** 응답의 첫 값. FAILED면 다음에 실패 종류(Translator.Failure.kind)와 메시지. */
    static final int OK = 0, FAILED = 1;

    private final Binder binder = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code != TRANSLATE && code != CHECK) return super.onTransact(code, data, reply, flags);
            data.enforceInterface(DESCRIPTOR);
            if (Binder.getCallingUid() != Process.myUid()) throw new SecurityException("not this app");
            String engine = data.readString(), key = data.readString(), region = data.readString();
            L.init(TranslateService.this);   // 실패 메시지를 앱 언어로
            try {
                Translator t = NetOnline.translatorFor(engine, key, region);
                if (t == null) {
                    throw new Translator.Failure(Translator.Failure.AUTH,
                            L.t("API 키 형식이 맞지 않습니다", "The API key isn't in the right format"));
                }
                if (code == TRANSLATE) {
                    String text = data.readString(), source = data.readString(), target = data.readString();
                    Translator.Result r = t.translate(text, source, target);
                    reply.writeInt(OK);
                    reply.writeString(r.text);
                    reply.writeString(r.detectedSource);
                } else {
                    Translator.Usage u = t.check();
                    reply.writeInt(OK);
                    reply.writeInt(u != null ? 1 : 0);
                    reply.writeLong(u != null ? u.count : 0);
                    reply.writeLong(u != null ? u.limit : 0);
                }
            } catch (Translator.Failure f) {
                writeFailure(reply, f.kind, f.getMessage());
            } catch (RuntimeException e) {
                writeFailure(reply, Translator.Failure.OTHER, L.t("번역하지 못했습니다", "Couldn't translate"));
            }
            return true;
        }
    };

    private static void writeFailure(Parcel reply, int kind, String message) {
        reply.writeInt(FAILED);
        reply.writeInt(kind);
        reply.writeString(message);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    /**
     * 묶은 곳이 모두 풀렸다 (번역을 잠시 쓰지 않았거나, 키보드·설정 화면의 프로세스가 끝났다). 프로세스를 바로 끝낸다:
     * 시스템이 캐시해 둔 채 남겨 두면 TLS 등이 쥔 메모리가 그대로 앱의 메모리로 잡힌다. 그사이 다시 묶으면 시스템이 새 프로세스에서
     * 서비스를 다시 만든다 ({@link TranslateLink}가 끊긴 연결을 한 번 다시 맺는다).
     */
    @Override
    public void onDestroy() {
        super.onDestroy();
        Process.killProcess(Process.myPid());
    }
}
