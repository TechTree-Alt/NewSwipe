package com.alternative_studios.newswipe.online;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebView;
import android.widget.Toast;

import com.alternative_studios.newswipe.AppDialog;
import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.L;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/**
 * 앱 업데이트 (온라인 판): GitHub 릴리스에서 새 버전을 확인해 변경 사항과 함께 보이고, APK를 받아 시스템 설치 도구로 설치한다.
 *
 * <p>설정 화면 위에 투명하게 떠서 창(대화상자)만 보이는 화면이고, 키보드·설정 화면과 따로 떨어진 프로세스(":update", 매니페스트)에서 돈다.
 * 설정 화면은 키보드와 같은 프로세스라, 거기서 업데이트를 확인하면 HTTPS(TLS)와 변경 사항을 그리는 WebView(Chromium)가 키보드
 * 프로세스에 한 번 올라온 뒤 끝까지 남아 키보드의 메모리로 잡혔다. 이 화면이 닫히면 그 프로세스는 시스템이 거둬 간다.
 *
 * <p>마지막 창이 닫히면(취소, 나중에, 설치를 넘겨줌) 화면도 닫는다: 창이 없는데 투명한 화면이 남아 손가락을 받지 않게.
 */
public final class UpdateActivity extends Activity {

    /** 업데이트 확인 화면을 연다 (설정 화면의 '업데이트 확인하기'). */
    static void open(Activity from) {
        from.startActivity(new Intent(from, UpdateActivity.class));
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppTheme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            // 시스템이 이 프로세스를 끝냈다가 화면만 되살렸다: 하던 확인·받기는 이어 갈 수 없으니 닫는다.
            finish();
            return;
        }
        Context app = getApplicationContext();
        NetOnline.background(() -> ApkInstaller.sweep(app));   // 예전에 받아 두고 남은 APK
        check();
    }

    @Override
    protected void onResume() {
        super.onResume();
        ApkInstaller.onResume(this);   // 시스템 설정에서 앱 설치를 허용하고 돌아왔으면 받아 둔 업데이트를 설치한다
    }

    // ---------------------------------------------------------------- 확인

    private void check() {
        ProgressBox box = new ProgressBox(this, L.t("업데이트 확인하기", "Check for updates"),
                L.t("GitHub에서 최신 버전을 확인하는 중입니다…", "Checking GitHub for the latest version…"));
        box.onCancel(this::finish);
        String current = versionName(this);
        NetOnline.background(() -> {
            try {
                Releases.Release r = GitHub.latestApp();
                runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) return;
                    box.finish();
                    if (Releases.isNewer(r.tag, current)) {
                        showUpdate(r, current);
                    } else {
                        showUpToDate(r, current);
                    }
                });
            } catch (IOException e) {
                fail(box, e);
            }
        });
    }

    /** 이미 최신 버전일 때: 확인 버튼과, 최신 릴리스의 변경 사항을 보여 주는 '변경사항' 버튼. */
    private void showUpToDate(Releases.Release r, String current) {
        String app = getString(com.alternative_studios.newswipe.R.string.app_name);
        boolean[] next = {false};
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("이미 최신 버전입니다.", "You're up to date."))
                .setMessage(L.t("이미 최신 버전의 " + app + "를 사용 중입니다. (" + current + ")",
                        "You're already using the latest version of " + app + ". (" + current + ")"))
                .setPositiveButton(L.t("확인", "OK"), null)
                .setNeutralButton(L.t("변경사항", "What's new"), (d, w) -> {
                    next[0] = true;
                    showNotes(r);
                })
                .setOnDismissListener(d -> {
                    if (!next[0]) finish();
                })
                .show();
    }

    /** 릴리스의 변경 사항 (위에서 GitHub에서 받아 온 최신 릴리스의 설명). */
    private void showNotes(Releases.Release r) {
        String version = r.tag.startsWith("v") ? r.tag.substring(1) : r.tag;
        notesDialog(L.t("변경사항 (" + version + ")", "What's new (" + version + ")"), null, r, null)
                .setPositiveButton(L.t("확인", "OK"), null)
                .setNeutralButton(L.t("GitHub에서 보기", "View on GitHub"), (d, w) -> openPage(r.pageUrl))
                .show();
    }

    /** 새 버전 안내: 버전, 크기, 변경 사항과 다운로드 버튼. */
    private void showUpdate(Releases.Release r, String current) {
        Releases.Asset apk = Releases.onlineApk(r);
        String version = r.tag.startsWith("v") ? r.tag.substring(1) : r.tag;
        StringBuilder m = new StringBuilder(L.t("지금 버전 ", "Current version ")).append(current)
                .append(L.t(" → 새 버전 ", " → New version ")).append(version);
        if (apk != null && apk.size > 0) m.append(String.format(Locale.ROOT, " (%.1fMB)", apk.size / 1048576.0));
        if (apk == null) {
            m.append("\n").append(L.t("이 릴리스에는 NewSwipe 설치 파일이 없어 GitHub 페이지에서 받아야 합니다.",
                    "This release has no NewSwipe install file, so get it from the GitHub page."));
        }
        boolean[] next = {false};
        AppDialog.Builder b = notesDialog(L.t("새 버전이 있습니다", "Update available"), m.toString(), r, next)
                .setNegativeButton(L.t("나중에", "Later"), null);
        if (apk != null) {
            b.setPositiveButton(L.t("다운로드", "Download"), (d, w) -> {
                next[0] = true;
                downloadUpdate(apk);
            });
            b.setNeutralButton(L.t("GitHub에서 보기", "View on GitHub"), (d, w) -> openPage(r.pageUrl));
        } else {
            b.setPositiveButton(L.t("GitHub에서 보기", "View on GitHub"), (d, w) -> openPage(r.pageUrl));
        }
        b.show();
    }

    /**
     * 변경 사항을 담은 창: GitHub 웹에서처럼 WebView로 그린다 ({@link ReleaseNotesView}). WebView를 쓸 수 없거나 HTML이 없으면
     * 마크다운 문법을 걷어 낸 글로 보인다. 창이 닫히면 WebView를 놓고, next[0]이 켜져 있지 않으면 이 화면도 닫는다.
     *
     * @param header 노트 위에 둘 글 (없으면 null)
     * @param next   다음 창으로 이어 가는지 (버튼이 켠다, null이면 늘 닫는다)
     */
    private AppDialog.Builder notesDialog(String title, String header, Releases.Release r, boolean[] next) {
        AppDialog.Builder b = AppTheme.dialogBuilder(this).setTitle(title);
        String notes = Releases.notes(r.body);
        if (notes.isEmpty()) notes = L.t("변경 사항 설명이 없습니다.", "No release notes.");
        // 맨 위(첫 구분선까지)의 다운로드·의견 보내기 링크와 배지는 GitHub 웹에서 보는 사람을 위한 것이라 뗀다 (글로 보일 때도: notes).
        WebView web = ReleaseNotesView.create(this, header, Releases.htmlAfterFirstRule(r.bodyHtml), notes);
        b.setOnDismissListener(d -> {
            ReleaseNotesView.destroy(web);
            if (next == null || !next[0]) finish();
        });
        if (web != null) return b.setView(ReleaseNotesView.framed(this, web));
        return b.setMessage(header == null ? notes : header + "\n\n" + notes);
    }

    // ---------------------------------------------------------------- 받기·설치

    /** NewSwipe(온라인 판) APK를 앱 캐시에 받고 확인한 뒤 설치한다. */
    private void downloadUpdate(Releases.Asset apk) {
        ProgressBox box = new ProgressBox(this, L.t("업데이트 받기", "Downloading update"), apk.name);
        box.status(apk.name);
        box.onCancel(this::finish);
        Context app = getApplicationContext();
        File file = ApkInstaller.begin(app);
        NetOnline.background(() -> {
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
                runOnUiThread(() -> {
                    if (box.cancelled() || !box.alive()) {
                        ApkInstaller.discard(file);
                        return;
                    }
                    box.finish();
                    ApkInstaller.install(this, file, this::finish);
                });
            } catch (IOException e) {
                runOnUiThread(() -> ApkInstaller.discard(file));
                fail(box, e);
            }
        });
    }

    // ---------------------------------------------------------------- 공통

    /** 실패를 알리고 닫는다 (사용자가 취소했으면 조용히 닫는다). */
    private void fail(ProgressBox box, IOException e) {
        runOnUiThread(() -> {
            boolean cancelled = box.cancelled() || e instanceof GitHub.Cancelled;
            box.finish();
            if (!cancelled) Toast.makeText(getApplicationContext(), e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        });
    }

    private void openPage(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url.isEmpty() ? GitHub.PAGE + "/releases/latest" : url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(getApplicationContext(), L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + url, Toast.LENGTH_LONG).show();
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
