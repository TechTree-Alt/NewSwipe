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
 * NewSwipe(GitHub에서 받는 온라인 판)의 인터넷 기능. 팩 받기·번역은 {@link NetOnline}과 같고, 앱 업데이트는 GitHub 릴리스에서
 * 새 버전을 확인해 변경 사항과 함께 보이고 APK를 받아 시스템 설치 도구로 설치한다.
 */
public final class GitHubOnline extends NetOnline {
    public static final GitHubOnline INSTANCE = new GitHubOnline();

    private GitHubOnline() {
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
        File file = ApkInstaller.begin(app);
        background(() -> {
            File dir = file.getParentFile();
            try {
                ApkInstaller.sweep(app);   // 예전에 받아 둔 것
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException(L.t("임시 폴더를 만들지 못했습니다", "Couldn't create a temporary folder"));
                try (GitHub.Download in = GitHub.download(apk); OutputStream out = new FileOutputStream(file)) {
                    box.track(in);
                    byte[] buf = new byte[64 * 1024];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                }
                ApkInstaller.verify(app, file);
                activity.runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) {
                        ApkInstaller.discard(file);
                        return;
                    }
                    box.finish();
                    ApkInstaller.install(activity, file);
                });
            } catch (IOException e) {
                activity.runOnUiThread(() -> ApkInstaller.discard(file));
                fail(activity, box, e);
            }
        });
    }

    @Override
    public void onResume(Activity activity) {
        ApkInstaller.onResume(activity);
        Context app = activity.getApplicationContext();
        background(() -> ApkInstaller.sweep(app));   // 설치하고 남은 APK 등 (받는 중·설치를 기다리는 것은 남긴다)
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
}
