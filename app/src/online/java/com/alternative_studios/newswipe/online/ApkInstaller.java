package com.alternative_studios.newswipe.online;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.L;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * 받은 NewSwipe(온라인 판) APK를 시스템 설치 도구(PackageInstaller 세션)로 설치한다. 설치 확인 창은 시스템이 띄운다 ({@link InstallReceiver}).
 * 이 앱에 '알 수 없는 앱 설치'가 허용되지 않았으면 먼저 시스템 설정을 열고, 돌아오면({@link #onResume}) 이어서 설치한다.
 */
final class ApkInstaller {
    private ApkInstaller() {
    }

    /** 설치 허용을 기다리는 APK (설정 화면에서 돌아오면 설치한다). */
    private static File pending;

    /** 받은 파일이 이 앱의 더 새 버전인지 확인한다 (다른 앱이거나 같은·낮은 버전이면 IOException). 백그라운드에서 부른다. */
    static void verify(Context context, File apk) throws IOException {
        PackageManager pm = context.getPackageManager();
        PackageInfo got = pm.getPackageArchiveInfo(apk.getAbsolutePath(), 0);
        if (got == null) throw new IOException(L.t("받은 파일이 올바른 APK가 아닙니다", "The downloaded file isn't a valid APK"));
        if (!context.getPackageName().equals(got.packageName)) {
            throw new IOException(L.t("받은 파일이 NewSwipe가 아닙니다", "The downloaded file isn't NewSwipe"));
        }
        try {
            PackageInfo now = pm.getPackageInfo(context.getPackageName(), 0);
            if (got.getLongVersionCode() <= now.getLongVersionCode()) {
                throw new IOException(L.t("받은 파일이 지금 버전보다 새롭지 않습니다", "The downloaded file isn't newer than this version"));
            }
        } catch (PackageManager.NameNotFoundException ignored) {
            // 자기 자신은 늘 있다
        }
    }

    /** 설치를 시작한다. UI 스레드에서 부른다. */
    static void install(Activity activity, File apk) {
        if (activity.getPackageManager().canRequestPackageInstalls()) {
            commit(activity, apk);
            return;
        }
        AppTheme.dialogBuilder(activity)
                .setTitle(L.t("앱 설치 허용", "Allow app installs"))
                .setMessage(L.t("업데이트를 설치하려면 시스템 설정에서 NewSwipe의 '알 수 없는 앱 설치'를 허용해야 합니다. "
                                + "허용한 뒤 돌아오면 이어서 설치합니다.",
                        "To install the update, allow NewSwipe to 'Install unknown apps' in system settings. "
                                + "Come back after allowing it and the install continues."))
                .setPositiveButton(L.t("설정 열기", "Open settings"), (d, w) -> {
                    pending = apk;
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.getPackageName())));
                    } catch (android.content.ActivityNotFoundException e) {
                        pending = null;
                        Toast.makeText(activity, L.t("설정을 열 수 없습니다", "Can't open settings"), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    /** 설정 화면에서 돌아왔을 때: 설치를 허용했으면 기다리던 APK를 설치한다. */
    static void onResume(Activity activity) {
        File apk = pending;
        if (apk == null) return;
        pending = null;
        if (!apk.isFile()) return;
        if (activity.getPackageManager().canRequestPackageInstalls()) {
            commit(activity, apk);
        } else {
            Toast.makeText(activity, L.t("앱 설치를 허용하지 않아 업데이트를 설치하지 못했습니다",
                    "The update wasn't installed because app installs aren't allowed"), Toast.LENGTH_LONG).show();
        }
    }

    /** APK를 설치 세션에 써서 넘긴다. 확인 창과 결과는 {@link InstallReceiver}가 받는다. */
    private static void commit(Activity activity, File apk) {
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            try {
                PackageInstaller installer = app.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(app.getPackageName());
                params.setSize(apk.length());
                int id = installer.createSession(params);
                try (PackageInstaller.Session session = installer.openSession(id)) {
                    try (InputStream in = new FileInputStream(apk);
                         OutputStream out = session.openWrite("base.apk", 0, apk.length())) {
                        byte[] buf = new byte[64 * 1024];
                        for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                        session.fsync(out);
                    }
                    // 시스템이 결과(상태·확인 창 인텐트)를 채워 넣으므로 변경 가능한 PendingIntent여야 한다 (명시적 인텐트라 안전하다).
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    PendingIntent result = PendingIntent.getBroadcast(app, id, new Intent(app, InstallReceiver.class), flags);
                    session.commit(result.getIntentSender());
                }
            } catch (IOException | RuntimeException e) {
                String m = L.t("업데이트를 설치하지 못했습니다: ", "Couldn't install the update: ") + e.getMessage();
                activity.runOnUiThread(() -> Toast.makeText(app, m, Toast.LENGTH_LONG).show());
            }
        }, "NewSwipe-install").start();
    }
}
