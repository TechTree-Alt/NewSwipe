package com.alternative_studios.newswipe.online;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.util.TypedValue;
import android.widget.CheckBox;
import android.widget.FrameLayout;

import com.alternative_studios.newswipe.AppDialog;
import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.DailyUpdateCheck;
import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.Prefs;
import com.alternative_studios.newswipe.ui.Ui;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * NewSwipe(GitHub에서 받는 온라인 판)의 인터넷 기능. 팩 받기·번역·이미지 검색은 {@link NetOnline}과 같고, 앱 업데이트는 GitHub
 * 릴리스에서 새 버전을 확인해 변경 사항과 함께 보이고 APK를 받아 시스템 설치 도구로 설치한다. 확인과 받기의 HTTPS는 다른 인터넷 기능처럼
 * 인터넷 프로세스에서 한다 (설정 화면은 키보드와 같은 프로세스라, 여기서 HTTPS를 쓰면 그 메모리가 키보드에 남는다).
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
        Context app = activity.getApplicationContext();
        background(() -> {
            try {
                Releases.Release r = latestApp(app);   // HTTPS는 인터넷 프로세스에서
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

    /**
     * 이미 최신 버전일 때: 확인 버튼과, 최신 릴리스의 변경 사항을 보여 주는 '변경사항' 버튼, '하루에 한 번 업데이트 확인하기' 체크 상자.
     * 체크 상자는 지금 설정 값으로 시작하고, 확인을 누를 때만 그 값을 저장한다.
     */
    private void showUpToDate(Activity activity, Releases.Release r, String current) {
        String app = activity.getString(com.alternative_studios.newswipe.R.string.app_name);
        SharedPreferences sp = new Prefs(activity).raw();
        Context dc = AppTheme.dialogContext(activity);
        CheckBox daily = new CheckBox(dc);
        daily.setText(L.t("하루에 한 번 업데이트 확인하기", "Check for updates once a day"));
        daily.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        daily.setChecked(sp.getBoolean(Prefs.DAILY_UPDATE_CHECK, false));
        FrameLayout box = new FrameLayout(dc);
        int pad = Ui.dp(activity, 20);
        box.setPadding(pad, Ui.dp(activity, 4), pad, 0);
        box.addView(daily);
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("이미 최신 버전입니다.", "You're up to date."))
                .setMessage(L.t("이미 최신 버전의 " + app + "를 사용 중입니다. (" + current + ")",
                        "You're already using the latest version of " + app + ". (" + current + ")"))
                .setView(box)
                .setPositiveButton(L.t("확인", "OK"), (d, w) -> {
                    SharedPreferences.Editor e = sp.edit().putBoolean(Prefs.DAILY_UPDATE_CHECK, daily.isChecked());
                    if (daily.isChecked()) e.putLong(Prefs.LAST_UPDATE_CHECK_DAY, DailyUpdateCheck.today());   // 오늘은 방금 확인했다
                    e.apply();
                })
                .setNeutralButton(L.t("변경 사항", "What's new"), (d, w) -> showNotes(activity, r))
                .show();
    }

    /** 하루 한 번 확인이 진행 중인지 (화면이 다시 보일 때 겹쳐 확인하지 않게). UI 스레드에서만 읽고 쓴다. */
    private boolean dailyRunning;

    /**
     * 하루 한 번 확인: 진행 창 없이 조용히 확인하고 새 버전이 있을 때만 업데이트 창을 띄운다. 연결이 실패했거나 결과가 왔을 때 화면이 이미
     * 닫혔으면 확인한 날을 적지 않아, 다음에 화면이 보일 때 다시 확인한다.
     */
    @Override
    public void dailyUpdateCheck(Activity activity, Prefs prefs) {
        SharedPreferences sp = prefs.raw();
        long today = DailyUpdateCheck.today();
        if (dailyRunning || !DailyUpdateCheck.due(sp.getBoolean(Prefs.DAILY_UPDATE_CHECK, false),
                sp.getLong(Prefs.LAST_UPDATE_CHECK_DAY, DailyUpdateCheck.NEVER), today)) return;
        dailyRunning = true;
        String current = versionName(activity);
        Context app = activity.getApplicationContext();
        background(() -> {
            Releases.Release r;
            try {
                r = latestApp(app);   // HTTPS는 인터넷 프로세스에서
            } catch (IOException e) {
                r = null;   // 조용히 넘긴다
            }
            Releases.Release found = r;
            activity.runOnUiThread(() -> {
                dailyRunning = false;
                if (found == null || activity.isFinishing() || activity.isDestroyed()) return;
                sp.edit().putLong(Prefs.LAST_UPDATE_CHECK_DAY, today).apply();
                if (Releases.isNewer(found.tag, current)) showUpdate(activity, found, current);
            });
        });
    }

    /** 새 버전 안내: 버전, 크기, 변경 사항과 다운로드 버튼. */
    private void showUpdate(Activity activity, Releases.Release r, String current) {
        Releases.Asset apk = Releases.onlineApk(r);
        String version = r.tag.startsWith("v") ? r.tag.substring(1) : r.tag;
        StringBuilder m = new StringBuilder(L.t("지금 버전 ", "Current version ")).append(current)
                .append(L.t(" → 새 버전 ", " → New version ")).append(version);
        if (apk != null && apk.size > 0) m.append(String.format(Locale.ROOT, " (%.1fMB)", apk.size / 1048576.0));
        if (apk == null) {
            m.append("\n").append(L.t("이 릴리스에는 NewSwipe 설치 파일이 없습니다. GitHub 페이지에서 받아 주세요.",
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

    /** APK는 이보다 클 수 없다 (받다가 넘으면 멈춘다). */
    private static final long MAX_APK = 200L * 1024 * 1024;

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
                githubFetch(app, apk.url, apk.size, MAX_APK, file, box);   // 인터넷 프로세스가 앱 캐시에 받는다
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

    private static String versionName(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
