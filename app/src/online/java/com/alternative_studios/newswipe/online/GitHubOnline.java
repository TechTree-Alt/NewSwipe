package com.alternative_studios.newswipe.online;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.webkit.WebView;
import android.widget.Toast;

import com.alternative_studios.newswipe.AppDialog;
import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.Online;
import com.alternative_studios.newswipe.translate.TranslateEngines;
import com.alternative_studios.newswipe.translate.Translator;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * NewSwipe(온라인 판)의 인터넷 기능: GitHub 릴리스에서 업데이트·사전 팩·언어 팩을 받고, Microsoft Translator·DeepL로 번역한다 ({@link Online}).
 * 네트워크는 백그라운드 스레드에서 쓰고, 결과는 그 화면이 아직 살아 있을 때만 보인다.
 */
public final class GitHubOnline implements Online {
    public static final GitHubOnline INSTANCE = new GitHubOnline();

    private GitHubOnline() {
    }

    // ---------------------------------------------------------------- 번역

    @Override
    public Translator translator(String engine, String apiKey, String region) {
        if (TranslateEngines.DEEPL.equals(engine)) {
            String key = DeepLRequests.clean(apiKey);
            return DeepLRequests.isValidKey(key) ? new DeepL(key) : null;
        }
        String key = apiKey == null ? "" : apiKey.trim();
        String r = TranslateEngines.cleanRegion(region);
        return MicrosoftRequests.isValidKey(key) && r != null ? new MicrosoftTranslator(key, r) : null;
    }

    // ---------------------------------------------------------------- 앱 업데이트

    @Override
    public void checkForUpdate(Activity activity) {
        ProgressBox box = new ProgressBox(activity, L.t("업데이트 확인하기", "Check for updates"),
                L.t("GitHub에서 최신 버전을 확인하는 중입니다…", "Checking GitHub for the latest version…"));
        String current = versionName(activity);
        background(() -> {
            try {
                Releases.Release r = GitHub.latestApp();
                activity.runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) return;
                    box.finish();
                    if (Releases.isNewer(r.tag, current)) {
                        showUpdate(activity, r, current);
                    } else {
                        showUpToDate(activity, r, current);
                    }
                });
            } catch (IOException e) {
                fail(activity, box, e);
            }
        });
    }

    /** 이미 최신 버전일 때: 확인 버튼과, 최신 릴리스의 변경 사항을 보여 주는 '변경사항' 버튼. */
    private void showUpToDate(Activity activity, Releases.Release r, String current) {
        String app = activity.getString(com.alternative_studios.newswipe.R.string.app_name);
        AppTheme.dialogBuilder(activity)
                .setTitle(L.t("이미 최신 버전입니다.", "You're up to date."))
                .setMessage(L.t("이미 최신 버전의 " + app + "를 사용 중입니다. (" + current + ")",
                        "You're already using the latest version of " + app + ". (" + current + ")"))
                .setPositiveButton(L.t("확인", "OK"), null)
                .setNeutralButton(L.t("변경사항", "What's new"), (d, w) -> showNotes(activity, r))
                .show();
    }

    /** 릴리스의 변경 사항 (위에서 GitHub에서 받아 온 최신 릴리스의 설명). */
    private void showNotes(Activity activity, Releases.Release r) {
        String version = r.tag.startsWith("v") ? r.tag.substring(1) : r.tag;
        notesDialog(activity, L.t("변경사항 (" + version + ")", "What's new (" + version + ")"), null, r)
                .setPositiveButton(L.t("확인", "OK"), null)
                .setNeutralButton(L.t("GitHub에서 보기", "View on GitHub"), (d, w) -> openPage(activity, r.pageUrl))
                .show();
    }

    /** 새 버전 안내: 버전, 크기, 변경 사항과 다운로드 버튼. */
    private void showUpdate(Activity activity, Releases.Release r, String current) {
        Releases.Asset apk = Releases.onlineApk(r);
        String version = r.tag.startsWith("v") ? r.tag.substring(1) : r.tag;
        StringBuilder m = new StringBuilder(L.t("지금 버전 ", "Current version ")).append(current)
                .append(L.t(" → 새 버전 ", " → New version ")).append(version);
        if (apk != null && apk.size > 0) m.append(String.format(Locale.ROOT, " (%.1fMB)", apk.size / 1048576.0));
        if (apk == null) {
            m.append("\n").append(L.t("이 릴리스에는 NewSwipe 설치 파일이 없어 GitHub 페이지에서 받아야 합니다.",
                    "This release has no NewSwipe install file, so get it from the GitHub page."));
        }
        AppDialog.Builder b = notesDialog(activity, L.t("새 버전이 있습니다", "Update available"), m.toString(), r)
                .setNegativeButton(L.t("나중에", "Later"), null);
        if (apk != null) {
            b.setPositiveButton(L.t("다운로드", "Download"), (d, w) -> downloadUpdate(activity, r, apk));
            b.setNeutralButton(L.t("GitHub에서 보기", "View on GitHub"), (d, w) -> openPage(activity, r.pageUrl));
        } else {
            b.setPositiveButton(L.t("GitHub에서 보기", "View on GitHub"), (d, w) -> openPage(activity, r.pageUrl));
        }
        b.show();
    }

    /**
     * 변경 사항을 담은 창: GitHub 웹에서처럼 WebView로 그린다 ({@link ReleaseNotesView}). WebView를 쓸 수 없거나 HTML이 없으면
     * 마크다운 문법을 걷어 낸 글로 보인다.
     *
     * @param header 노트 위에 둘 글 (없으면 null)
     */
    private static AppDialog.Builder notesDialog(Activity activity, String title, String header, Releases.Release r) {
        AppDialog.Builder b = AppTheme.dialogBuilder(activity).setTitle(title);
        String notes = Releases.notes(r.body);
        if (notes.isEmpty()) notes = L.t("변경 사항 설명이 없습니다.", "No release notes.");
        // 맨 위(첫 구분선까지)의 다운로드·의견 보내기 링크와 배지는 GitHub 웹에서 보는 사람을 위한 것이라 뗀다 (글로 보일 때도: notes).
        WebView web = ReleaseNotesView.create(activity, header, Releases.htmlAfterFirstRule(r.bodyHtml), notes);
        if (web != null) {
            return b.setView(ReleaseNotesView.framed(activity, web)).setOnDismissListener(d -> ReleaseNotesView.destroy(web));
        }
        return b.setMessage(header == null ? notes : header + "\n\n" + notes);
    }

    /** NewSwipe(온라인 판) APK를 앱 캐시에 받고 확인한 뒤 설치한다. */
    private void downloadUpdate(Activity activity, Releases.Release r, Releases.Asset apk) {
        ProgressBox box = new ProgressBox(activity, L.t("업데이트 받기", "Downloading update"), apk.name);
        box.status(apk.name);
        Context app = activity.getApplicationContext();
        background(() -> {
            File dir = new File(app.getCacheDir(), "update");
            File file = new File(dir, "NewSwipe.apk");
            try {
                deleteChildren(dir);
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException(L.t("임시 폴더를 만들지 못했습니다", "Couldn't create a temporary folder"));
                try (GitHub.Download in = GitHub.download(apk); OutputStream out = new FileOutputStream(file)) {
                    box.track(in);
                    byte[] buf = new byte[64 * 1024];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                }
                ApkInstaller.verify(app, file);
                activity.runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) return;
                    box.finish();
                    ApkInstaller.install(activity, file);
                });
            } catch (IOException e) {
                file.delete();
                fail(activity, box, e);
            }
        });
    }

    @Override
    public void onResume(Activity activity) {
        ApkInstaller.onResume(activity);
    }

    // ---------------------------------------------------------------- 사전·언어 팩

    @Override
    public <T> void getPack(Activity activity, String assetPrefix, String packName, String installedVersion,
                            Function<InputStream, T> install, Consumer<T> done) {
        String title = installedVersion == null ? L.t(packName + " 받기", "Get " + packName) : L.t(packName + " 업데이트 확인", "Check " + packName + " for updates");
        ProgressBox box = new ProgressBox(activity, title, L.t("GitHub에서 최신 팩을 찾는 중입니다…", "Looking for the latest pack on GitHub…"));
        background(() -> {
            try {
                Releases.Pick pick = Releases.latestPack(GitHub.recent(), assetPrefix);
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

    /** 팩을 받으면서 설치한다 (팩 검사에 실패하거나 취소하면 지금 팩은 그대로 남는다). */
    private <T> void downloadPack(Activity activity, Releases.Pick pick, String title,
                                  Function<InputStream, T> install, Consumer<T> done) {
        ProgressBox box = new ProgressBox(activity, title, pick.asset.name);
        box.status(pick.asset.name);
        background(() -> {
            try {
                T result;
                try (GitHub.Download in = GitHub.download(pick.asset)) {
                    box.track(in);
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
            }
        });
    }

    // ---------------------------------------------------------------- 공통

    private static void background(Runnable r) {
        new Thread(r, "NewSwipe-online").start();
    }

    /** 실패를 알린다 (사용자가 취소했으면 조용히 닫는다). */
    private static void fail(Activity activity, ProgressBox box, IOException e) {
        activity.runOnUiThread(() -> {
            if (!box.alive()) return;
            boolean cancelled = box.cancelled() || e instanceof GitHub.Cancelled;
            box.finish();
            if (cancelled) return;
            Toast.makeText(activity, e.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    private static void openPage(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url.isEmpty() ? GitHub.PAGE + "/releases/latest" : url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(activity, L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + url, Toast.LENGTH_LONG).show();
        }
    }

    private static String versionName(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private static void deleteChildren(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) f.delete();
    }
}
