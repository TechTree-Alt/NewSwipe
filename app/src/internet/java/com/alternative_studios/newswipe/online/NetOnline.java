package com.alternative_studios.newswipe.online;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Parcel;
import android.widget.Toast;

import com.alternative_studios.newswipe.AppDialog;
import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.Online;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;
import com.alternative_studios.newswipe.translate.TranslateEngines;
import com.alternative_studios.newswipe.translate.Translator;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 인터넷 권한이 있는 판(NewSwipe, NewSwipe의 Google Play 판)이 함께 쓰는 인터넷 기능 ({@link Online}): GitHub 릴리스에서
 * 사전·언어 팩을 받고, Microsoft Translator·DeepL로 번역하고, 덕덕고에서 이미지를 찾는다. 앱 업데이트는 판마다 다르다 ({@link #checkForUpdate}:
 * GitHub 판은 APK를 받아 설치하고, Play 판은 Play 스토어를 연다).
 * HTTPS는 모두 인터넷 프로세스({@link NetService})에서 한다: 설정 화면은 키보드와 같은 프로세스라, 여기서 HTTPS를 쓰면 TLS 등의
 * 메모리가 키보드의 몫으로 계속 남는다. 결과는 그 화면이 아직 살아 있을 때만 보인다.
 */
public abstract class NetOnline implements Online {

    // ---------------------------------------------------------------- 번역

    /**
     * 키·지역의 형식만 여기서 보고, 실제 호출은 인터넷 프로세스에 맡긴다 ({@link RemoteTranslator}, {@link NetService}):
     * HTTPS를 한 번 쓰면 그 프로세스에 TLS·연결 풀 등의 메모리가 계속 남으므로 키보드 프로세스에서는 쓰지 않는다.
     */
    @Override
    public final Translator translator(Context context, String engine, String apiKey, String region) {
        return translatorFor(engine, apiKey, region) != null ? new RemoteTranslator(context, engine, apiKey, region) : null;
    }

    /** 엔진과 키로 (이 프로세스에서 HTTPS를 쓰는) 번역 엔진을 만든다. 키(나 지역)가 비었거나 형식이 맞지 않으면 null. 인터넷 프로세스에서 쓴다. */
    static Translator translatorFor(String engine, String apiKey, String region) {
        if (TranslateEngines.DEEPL.equals(engine)) {
            String key = DeepLRequests.clean(apiKey);
            return DeepLRequests.isValidKey(key) ? new DeepL(key) : null;
        }
        String key = apiKey == null ? "" : apiKey.trim();
        String r = TranslateEngines.cleanRegion(region);
        return MicrosoftRequests.isValidKey(key) && r != null ? new MicrosoftTranslator(key, r) : null;
    }

    // ---------------------------------------------------------------- 이미지 검색

    @Override
    public final ImageSearch imageSearch(Context context) {
        return new RemoteImageSearch(context);
    }

    // ---------------------------------------------------------------- 사전·언어 팩

    @Override
    public <T> void getPack(Activity activity, String assetPrefix, String packName, String installedVersion,
                            Function<InputStream, T> install, Consumer<T> done) {
        String title = installedVersion == null ? L.t(packName + " 받기", "Get " + packName) : L.t(packName + " 업데이트 확인", "Check " + packName + " for updates");
        ProgressBox box = new ProgressBox(activity, title, L.t("GitHub에서 최신 팩을 찾는 중입니다…", "Looking for the latest pack on GitHub…"));
        Context app = activity.getApplicationContext();
        background(() -> {
            try {
                Releases.Pick pick = findPack(app, assetPrefix);
                if (pick == null) throw new IOException(L.t("GitHub 릴리스에서 팩을 찾지 못했습니다", "No pack found in the GitHub releases"));
                activity.runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) return;
                    box.finish();
                    confirmPack(activity, pick, assetPrefix, packName, installedVersion, title, install, done);
                });
            } catch (IOException e) {
                fail(activity, box, e);
            }
        });
    }

    /** 찾은 팩을 받을지 묻는다. 설치한 팩이 이미 최신이면 그렇다고 알린다. */
    private <T> void confirmPack(Activity activity, Releases.Pick pick, String assetPrefix, String packName, String installedVersion,
                                 String title, Function<InputStream, T> install, Consumer<T> done) {
        String version = Releases.packVersion(pick.asset.name, assetPrefix);
        String size = pick.asset.size > 0 ? String.format(Locale.ROOT, "%.1fMB", pick.asset.size / 1048576.0) : "";
        if (installedVersion != null && !installedVersion.isEmpty() && Releases.compareVersions(version, installedVersion) <= 0) {
            AppTheme.dialogBuilder(activity)
                    .setTitle(L.t("이미 최신 버전입니다.", "You're up to date."))
                    .setMessage(L.t("이미 최신 버전의 " + packName + "을 사용 중입니다. (" + installedVersion + ")",
                            "You're already using the latest " + packName + ". (" + installedVersion + ")"))
                    .setPositiveButton(L.t("확인", "OK"), null)
                    .show();
            return;
        }
        String sizeNote = size.isEmpty() ? "" : " (" + size + ")";
        String message;
        String action;
        if (installedVersion != null) {
            message = L.t(packName + "에 업데이트가 있습니다." + sizeNote + " 업데이트하시겠습니까?",
                    "An update is available for the " + packName + "." + sizeNote + " Update now?")
                    + "\n\n" + L.t("지금 버전 ", "Current version ") + (installedVersion.isEmpty() ? "?" : installedVersion)
                    + L.t(" → 새 버전 ", " → New version ") + version;
            action = L.t("업데이트", "Update");
        } else {
            message = L.t("버전 ", "Version ") + version + sizeNote + "\n\n"
                    + L.t(packName + "을 받아서 설치하시겠습니까?", "Download and install the " + packName + "?");
            action = L.t("받기", "Download");
        }
        AppTheme.dialogBuilder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(action, (d, w) -> downloadPack(activity, pick, title, install, done))
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    /** 인터넷 프로세스에서 GitHub 릴리스 중 가장 최근의 팩을 찾는다. 없으면 null. */
    private static Releases.Pick findPack(Context app, String assetPrefix) throws IOException {
        return NetLink.run(app, NetService.PACK_FIND, new NetLink.Call<Releases.Pick>() {
            @Override
            public void write(Parcel data) {
                data.writeString(assetPrefix);
            }

            @Override
            public Releases.Pick read(Parcel reply) {
                if (reply.readInt() == 0) return null;
                String tag = reply.readString(), name = reply.readString(), url = reply.readString();
                long size = reply.readLong();
                Releases.Asset asset = new Releases.Asset(name, url, size);
                return new Releases.Pick(new Releases.Release(tag, null, null, null, null,
                        java.util.Collections.singletonList(asset)), asset);
            }
        });
    }

    /** 팩은 이보다 클 수 없다 (받다가 넘으면 멈춘다). */
    private static final long MAX_PACK = 256L * 1024 * 1024;

    /**
     * 팩을 인터넷 프로세스에서 앱 캐시의 임시 파일로 받은 뒤 그 파일로 설치한다 (팩 검사에 실패하거나 취소하면 지금 팩은 그대로 남는다).
     * 임시 파일은 설치가 끝나면 지운다.
     */
    private <T> void downloadPack(Activity activity, Releases.Pick pick, String title,
                                  Function<InputStream, T> install, Consumer<T> done) {
        ProgressBox box = new ProgressBox(activity, title, pick.asset.name);
        box.status(pick.asset.name);
        Context app = activity.getApplicationContext();
        background(() -> {
            File tmp = new File(app.getCacheDir(), "pack-" + System.nanoTime() + ".zip");
            try {
                githubFetch(app, pick.asset.url, pick.asset.size, MAX_PACK, tmp, box);
                T result;
                try (InputStream in = new FileInputStream(tmp)) {
                    result = install.apply(in);
                }
                activity.runOnUiThread(() -> {
                    if (box.cancelled()) {
                        if (box.alive()) Toast.makeText(activity, L.t("받기를 취소했습니다", "Download cancelled"), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    box.finish();
                    done.accept(result);
                });
            } catch (IOException e) {
                fail(activity, box, e);
            } finally {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        });
    }

    /**
     * 인터넷 프로세스에서 GitHub 릴리스 파일을 dest(앱 캐시 폴더 안)로 받는다. 진행을 box에 그리고, box를 닫으면 멈춘다
     * ({@link GitHub.Cancelled}). 실패하면 dest는 인터넷 프로세스가 지운다. 백그라운드에서 부른다.
     */
    static void githubFetch(Context app, String url, long size, long max, File dest, ProgressBox box) throws IOException {
        RemoteTransfer transfer = new RemoteTransfer(size);
        box.track(transfer);
        NetLink.run(app, NetService.GITHUB_FETCH, new NetLink.Call<Void>() {
            @Override
            public void write(Parcel data) {
                data.writeString(url);
                data.writeLong(max);
                data.writeString(dest.getAbsolutePath());
                data.writeStrongBinder(new NetLink.ProgressBinder(transfer));
            }

            @Override
            public Void read(Parcel reply) {
                return null;
            }
        });
        if (box.cancelled()) throw new GitHub.Cancelled();
    }

    /** 인터넷 프로세스에서 'Latest'로 표시된 앱 릴리스를 받아 온다 (온라인 판의 업데이트 확인). 백그라운드에서 부른다. */
    static Releases.Release latestApp(Context app) throws IOException {
        return NetLink.run(app, NetService.APP_LATEST, new NetLink.Call<Releases.Release>() {
            @Override
            public void write(Parcel data) {
            }

            @Override
            public Releases.Release read(Parcel reply) {
                String tag = reply.readString(), name = reply.readString(), body = reply.readString(),
                        page = reply.readString(), published = reply.readString();
                int n = reply.readInt();
                java.util.List<Releases.Asset> assets = new java.util.ArrayList<>();
                for (int i = 0; i < n; i++) assets.add(new Releases.Asset(reply.readString(), reply.readString(), reply.readLong()));
                return new Releases.Release(tag, name, body, page, published, assets);
            }
        });
    }

    /** 인터넷 프로세스가 받는 파일의 진행 (ProgressBox가 그리고, 창을 닫으면 인터넷 프로세스에 멈추라고 답한다). */
    private static final class RemoteTransfer implements ProgressBox.Transfer, ImageSearch.Progress {
        private volatile long read, total;
        private volatile boolean cancelled;

        RemoteTransfer(long size) {
            total = size > 0 ? size : -1;
        }

        @Override
        public boolean update(long read, long total) {
            this.read = read;
            if (total > 0) this.total = total;
            return !cancelled;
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
    }

    // ---------------------------------------------------------------- 프리셋 갤러리

    /** 갤러리 파일은 이보다 클 수 없다. */
    private static final long MAX_GALLERY = 8L * 1024 * 1024;

    /** 갤러리 파일을 인터넷 프로세스에서 앱 캐시의 임시 파일로 받아 읽는다. 임시 파일은 읽은 뒤 지운다. */
    @Override
    public void getPresetGallery(Activity activity, Consumer<String> done) {
        getGallery(activity, GitHub.PRESET_GALLERY, L.t("프리셋 갤러리", "Preset gallery"),
                L.t("GitHub에서 프리셋 목록을 받는 중입니다…", "Getting the preset list from GitHub…"), done);
    }

    @Override
    public void getThemeGallery(Activity activity, Consumer<String> done) {
        getGallery(activity, GitHub.THEME_GALLERY, L.t("테마 갤러리", "Theme gallery"),
                L.t("GitHub에서 테마 목록을 받는 중입니다…", "Getting the theme list from GitHub…"), done);
    }

    private void getGallery(Activity activity, String url, String title, String message, Consumer<String> done) {
        ProgressBox box = new ProgressBox(activity, title, message);
        Context app = activity.getApplicationContext();
        background(() -> {
            File tmp = new File(app.getCacheDir(), "gallery-" + System.nanoTime() + ".json");
            try {
                githubFetch(app, url, -1, MAX_GALLERY, tmp, box);
                String text;
                try (InputStream in = new FileInputStream(tmp)) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[16 * 1024];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                    text = new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
                }
                activity.runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) return;
                    box.finish();
                    done.accept(text);
                });
            } catch (IOException e) {
                fail(activity, box, e);
            } finally {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        });
    }

    // ---------------------------------------------------------------- 앱 변경 사항

    /** 'Latest' 앱 릴리스를 GitHub에서 받아 와 그 변경 사항을 보인다 (업데이트 확인의 '변경사항'과 같은 창). */
    @Override
    public void showReleaseNotes(Activity activity) {
        ProgressBox box = new ProgressBox(activity, L.t("변경사항", "What's new"),
                L.t("GitHub에서 최신 변경사항을 가져오는 중입니다…", "Getting the latest release notes from GitHub…"));
        Context app = activity.getApplicationContext();
        background(() -> {
            try {
                Releases.Release r = latestApp(app);   // HTTPS는 인터넷 프로세스에서
                activity.runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) return;
                    box.finish();
                    showNotes(activity, r);
                });
            } catch (IOException e) {
                fail(activity, box, e);
            }
        });
    }

    /** 릴리스의 변경 사항 (GitHub에서 받아 온 릴리스의 설명). */
    static void showNotes(Activity activity, Releases.Release r) {
        String version = r.tag.startsWith("v") ? r.tag.substring(1) : r.tag;
        notesDialog(activity, L.t("변경사항 (" + version + ")", "What's new (" + version + ")"), null, r)
                .setPositiveButton(L.t("확인", "OK"), null)
                .setNeutralButton(L.t("GitHub에서 보기", "View on GitHub"), (d, w) -> openPage(activity, r.pageUrl))
                .show();
    }

    /** 변경 사항을 담은 창: 릴리스 노트를 간단히 꾸민 글로 보인다 ({@link ReleaseNotesText}). header는 노트 위에 둘 글 (없으면 null). */
    static AppDialog.Builder notesDialog(Activity activity, String title, String header, Releases.Release r) {
        return AppTheme.dialogBuilder(activity).setTitle(title).setMessage(ReleaseNotesText.build(activity, header, r.body));
    }

    static void openPage(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url == null || url.isEmpty() ? GitHub.PAGE + "/releases/latest" : url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(activity, L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + url, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- 공통

    static void background(Runnable r) {
        new Thread(r, "NewSwipe-online").start();
    }

    /** 실패를 알린다 (사용자가 취소했으면 조용히 닫는다). */
    static void fail(Activity activity, ProgressBox box, IOException e) {
        activity.runOnUiThread(() -> {
            if (!box.alive()) return;
            boolean cancelled = box.cancelled() || e instanceof GitHub.Cancelled
                    || (e instanceof NetLink.Failed && ((NetLink.Failed) e).kind == NetService.CANCELLED);
            box.finish();
            if (cancelled) return;
            Toast.makeText(activity, e.getMessage(), Toast.LENGTH_LONG).show();
        });
    }
}
