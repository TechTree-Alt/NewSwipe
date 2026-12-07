package com.alternative_studios.newswipe.online;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Process;
import android.os.RemoteException;
import android.os.SystemClock;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;
import com.alternative_studios.newswipe.translate.Translator;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * 인터넷 프로세스: 앱이 HTTPS로 하는 일(번역, 이미지 검색, 사전·언어 팩 받기, 앱 업데이트 확인·받기)을 키보드·설정 화면과 따로 떨어진 프로세스(":net",
 * 매니페스트)에서 한다.
 *
 * <p>HTTPS를 한 번이라도 쓰면 그 프로세스에 TLS(Conscrypt·BoringSSL)와 인증서 저장소, 연결 풀(keep-alive), 그 코드의 JIT 결과,
 * 커진 Java·네이티브 힙이 프로세스가 끝날 때까지 남는다 (돌려줄 방법이 없다). 키보드 프로세스는 키보드를 쓰는 동안 끝나지 않으므로,
 * 번역이나 이미지 검색을 한 번만 써도 그 메모리가 계속 키보드의 몫으로 잡혔다. 그래서 HTTPS는 모두 이 프로세스에서 하고, 잠시 쓰지
 * 않으면 ({@link NetLink}가 연결을 끊으면) 프로세스를 끝내 그 메모리를 모두 돌려준다. 인터넷을 쓰지 않으면 이 프로세스는 만들어지지도 않는다.
 *
 * <p>내보내지 않은 서비스라 이 앱만 묶을 수 있고, 부른 쪽이 이 앱인지도 확인한다. 요청은 동기 Binder 호출이며 ({@link NetLink}),
 * 호출한 쪽의 백그라운드 스레드가 응답을 기다린다. 응답은 {@link #OK} 다음에 결과, 또는 {@link #FAILED} 다음에 실패 종류와 메시지.
 * 받는 파일은 부른 쪽이 정한 앱 캐시 폴더 안의 파일에 쓴다 (크기 제한이 있는 Binder로 내용을 넘기지 않는다).
 */
public final class NetService extends Service {
    static final String DESCRIPTOR = "com.alternative_studios.newswipe.online.NetService";
    /** 번역. 요청: 엔진·키·지역·원문·원문 언어(null 가능)·대상 언어. 응답: 번역문, 감지한 언어. */
    static final int TRANSLATE = IBinder.FIRST_CALL_TRANSACTION;
    /** 번역 엔진 키 확인. 요청: 엔진·키·지역. 응답: 사용량이 있는지(1/0), 쓴 양, 한도. */
    static final int CHECK = IBinder.FIRST_CALL_TRANSACTION + 1;
    /** 이미지 검색 (DuckDuckGo). 요청: 검색어, 한국어인지(1/0). 응답: 결과 수, 결과마다 미리보기·원본·제목·너비·높이. */
    static final int IMAGE_SEARCH = IBinder.FIRST_CALL_TRANSACTION + 2;
    /** 이미지 받기 (검색 결과의 미리보기·원본). 요청: 주소, 최대 크기, 받을 파일, 진행(IBinder, null 가능). */
    static final int IMAGE_FETCH = IBinder.FIRST_CALL_TRANSACTION + 3;
    /** 최신 팩 찾기 (GitHub 릴리스). 요청: 팩 이름 앞부분. 응답: 찾았는지(1/0), 릴리스 태그, 파일 이름, 주소, 크기. */
    static final int PACK_FIND = IBinder.FIRST_CALL_TRANSACTION + 4;
    /** GitHub 릴리스 파일 받기. 요청: 주소, 최대 크기, 받을 파일, 진행(IBinder, null 가능). */
    static final int GITHUB_FETCH = IBinder.FIRST_CALL_TRANSACTION + 5;
    /** 최신 앱 릴리스 (온라인 판의 업데이트 확인). 요청: 없음. 응답: 태그, 이름, 설명(마크다운), 페이지, 게시 시각, 파일 수, 파일마다 이름·주소·크기. */
    static final int APP_LATEST = IBinder.FIRST_CALL_TRANSACTION + 6;
    /** 진행 알림 (인터넷 프로세스 → 부른 쪽의 {@link NetLink.ProgressBinder}). 요청: 받은 양, 전체 크기. 응답: 계속할지(1/0). */
    static final int PROGRESS = IBinder.FIRST_CALL_TRANSACTION + 7;

    static final int OK = 0, FAILED = 1;
    /** 실패 종류: 번역은 Translator.Failure의 종류를 그대로 쓰고, 그 밖의 실패는 OTHER, 사용자가 취소했으면 CANCELLED. */
    static final int OTHER = Translator.Failure.OTHER, CANCELLED = 100;
    /** 검색 결과 하나의 주소·제목 최대 길이 (Binder 응답을 작게 둔다). */
    private static final int MAX_FIELD = 4096;

    private final Binder binder = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code < TRANSLATE || code > APP_LATEST) return super.onTransact(code, data, reply, flags);
            data.enforceInterface(DESCRIPTOR);
            if (Binder.getCallingUid() != Process.myUid()) throw new SecurityException("not this app");
            L.init(NetService.this);   // 실패 메시지를 앱 언어로
            try {
                switch (code) {
                    case TRANSLATE:
                    case CHECK:
                        translate(code, data, reply);
                        break;
                    case IMAGE_SEARCH:
                        imageSearch(data, reply);
                        break;
                    case PACK_FIND:
                        packFind(data, reply);
                        break;
                    case APP_LATEST:
                        appLatest(reply);
                        break;
                    default:
                        fetch(code, data, reply);
                        break;
                }
            } catch (Translator.Failure f) {
                writeFailure(reply, f.kind, f.getMessage());
            } catch (GitHub.Cancelled e) {
                writeFailure(reply, CANCELLED, e.getMessage());
            } catch (IOException e) {
                writeFailure(reply, OTHER, e.getMessage() != null ? e.getMessage()
                        : L.t("인터넷에 연결하지 못했습니다", "Couldn't connect to the internet"));
            } catch (RuntimeException e) {
                writeFailure(reply, OTHER, code <= CHECK ? L.t("번역하지 못했습니다", "Couldn't translate")
                        : L.t("인터넷에 연결하지 못했습니다", "Couldn't connect to the internet"));
            }
            return true;
        }
    };

    private static void translate(int code, Parcel data, Parcel reply) throws Translator.Failure {
        String engine = data.readString(), key = data.readString(), region = data.readString();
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
    }

    private static void imageSearch(Parcel data, Parcel reply) throws IOException {
        String query = data.readString();
        boolean korean = data.readInt() != 0;
        List<ImageSearch.Result> found = DuckDuckGoImages.search(query == null ? "" : query, korean);
        int n = 0;
        for (ImageSearch.Result r : found) if (fits(r)) n++;
        reply.writeInt(OK);
        reply.writeInt(n);
        for (ImageSearch.Result r : found) {
            if (!fits(r)) continue;
            reply.writeString(r.thumb);
            reply.writeString(r.image);
            reply.writeString(r.title);
            reply.writeInt(r.width);
            reply.writeInt(r.height);
        }
    }

    private static boolean fits(ImageSearch.Result r) {
        return r.thumb.length() < MAX_FIELD && r.image.length() < MAX_FIELD && r.title.length() < MAX_FIELD;
    }

    private static void packFind(Parcel data, Parcel reply) throws IOException {
        String prefix = data.readString();
        Releases.Pick pick = Releases.latestPack(GitHub.recent(), prefix == null ? "" : prefix);
        reply.writeInt(OK);
        reply.writeInt(pick != null ? 1 : 0);
        if (pick == null) return;
        reply.writeString(pick.release.tag);
        reply.writeString(pick.asset.name);
        reply.writeString(pick.asset.url);
        reply.writeLong(pick.asset.size);
    }

    /** 릴리스 설명의 최대 길이 (Binder 응답을 작게 둔다. 실제 릴리스 노트는 몇 KB다). */
    private static final int MAX_BODY = 200_000;

    private static void appLatest(Parcel reply) throws IOException {
        Releases.Release r = GitHub.latestApp();
        reply.writeInt(OK);
        reply.writeString(r.tag);
        reply.writeString(r.name);
        reply.writeString(r.body.length() > MAX_BODY ? r.body.substring(0, MAX_BODY) : r.body);
        reply.writeString(r.pageUrl);
        reply.writeString(r.publishedAt);
        int n = 0;
        for (Releases.Asset a : r.assets) if (a.url.length() < MAX_FIELD && a.name.length() < MAX_FIELD) n++;
        reply.writeInt(n);
        for (Releases.Asset a : r.assets) {
            if (a.url.length() >= MAX_FIELD || a.name.length() >= MAX_FIELD) continue;
            reply.writeString(a.name);
            reply.writeString(a.url);
            reply.writeLong(a.size);
        }
    }

    /** 주소의 내용을 부른 쪽이 정한 파일로 받는다. 파일은 이 앱의 캐시 폴더 안이어야 한다. */
    private void fetch(int code, Parcel data, Parcel reply) throws IOException {
        String url = data.readString();
        long max = data.readLong();
        String path = data.readString();
        IBinder progress = data.readStrongBinder();
        File dest = path == null ? null : new File(path);
        if (dest == null || !inCache(dest)) throw new IOException("bad file");
        if (url == null || !url.startsWith("https://")) throw new IOException("bad url");
        ImageSearch.Progress p = progress != null ? new RemoteProgress(progress) : null;
        if (code == IMAGE_FETCH) ImageHttp.download(url, dest, max, p);
        else GitHub.downloadTo(url, dest, max, p);
        reply.writeInt(OK);
    }

    private boolean inCache(File f) {
        try {
            String cache = getCacheDir().getCanonicalPath() + File.separator;
            return f.getCanonicalPath().startsWith(cache);
        } catch (IOException e) {
            return false;
        }
    }

    /** 부른 쪽에 진행을 알린다 (너무 자주 부르지 않게 0.1초나 256KB마다). 부른 쪽이 취소했거나 끝났으면 false. */
    private static final class RemoteProgress implements ImageSearch.Progress {
        private final IBinder target;
        private long lastAt, lastRead;
        private boolean go = true;

        RemoteProgress(IBinder target) {
            this.target = target;
        }

        @Override
        public boolean update(long read, long total) {
            long now = SystemClock.uptimeMillis();
            if (read - lastRead < 256 * 1024 && now - lastAt < 100 && read != total) return go;
            lastAt = now;
            lastRead = read;
            Parcel d = Parcel.obtain(), r = Parcel.obtain();
            try {
                d.writeLong(read);
                d.writeLong(total);
                target.transact(PROGRESS, d, r, 0);
                go = r.readInt() != 0;
            } catch (RemoteException | RuntimeException e) {
                go = false;   // 부른 쪽이 끝났다
            } finally {
                d.recycle();
                r.recycle();
            }
            return go;
        }
    }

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
     * 묶은 곳이 모두 풀렸다 (잠시 쓰지 않았거나, 키보드·설정 화면의 프로세스가 끝났다). 프로세스를 바로 끝낸다:
     * 시스템이 캐시해 둔 채 남겨 두면 TLS 등이 쥔 메모리가 그대로 앱의 메모리로 잡힌다. 그사이 다시 묶으면 시스템이 새 프로세스에서
     * 서비스를 다시 만든다 ({@link NetLink}가 끊긴 연결을 한 번 다시 맺는다).
     */
    @Override
    public void onDestroy() {
        super.onDestroy();
        Process.killProcess(Process.myPid());
    }
}
