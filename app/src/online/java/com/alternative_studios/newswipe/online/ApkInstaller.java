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
 *
 * <p>APK는 앱 캐시(cache/update)에 받는다. 설치 세션에 옮겨 쓰고 나면 시스템이 그 사본으로 설치하므로 바로 지우고, 받기에 실패하거나
 * 설치를 그만두어도 지운다 ({@link #discard}). 그 밖에 남은 것(예전 판이 남긴 APK 등)은 업데이트 화면을 열 때 지운다 ({@link #sweep}).
 *
 * <p>업데이트 화면({@link UpdateActivity})과 같은 ":update" 프로세스에서만 쓴다.
 */
final class ApkInstaller {
    private ApkInstaller() {
    }

    /** 받는 중이거나 설치를 기다리는 APK ({@link #sweep}이 지우지 않는다). 없으면 null. */
    private static volatile File inUse;
    /** 설치 허용을 기다리는 APK (설정 화면에서 돌아오면 설치한다). */
    private static File pending;
    /** {@link #pending}을 처리한 뒤 부를 것. */
    private static Runnable pendingDone;

    private static File dir(Context context) {
        return new File(context.getCacheDir(), "update");
    }

    /** 새로 받을 APK 파일. 다 쓰고 나면 {@link #discard}로 지운다. UI 스레드에서 부른다. */
    static File begin(Context context) {
        File f = new File(dir(context), "NewSwipe.apk");
        inUse = f;
        return f;
    }

    /** 다 쓴(설치 세션에 넘겼거나, 받기·설치를 그만둔) APK를 지운다. 폴더가 비면 폴더도 지운다. */
    static void discard(File apk) {
        if (apk == null) return;
        if (inUse == apk) inUse = null;
        if (pending == apk) {
            pending = null;
            pendingDone = null;
        }
        //noinspection ResultOfMethodCallIgnored
        apk.delete();
        File dir = apk.getParentFile();
        String[] left = dir != null ? dir.list() : null;
        //noinspection ResultOfMethodCallIgnored
        if (left != null && left.length == 0) dir.delete();
    }

    /** 받는 중이거나 설치를 기다리는 것 말고는 모두 지운다 (설치한 뒤 남은 APK 등). */
    static void sweep(Context context) {
        File dir = dir(context);
        File[] files = dir.listFiles();
        if (files == null) return;
        File keep = inUse;
        for (File f : files) {
            //noinspection ResultOfMethodCallIgnored
            if (!f.equals(keep)) f.delete();
        }
        String[] left = dir.list();
        //noinspection ResultOfMethodCallIgnored
        if (left != null && left.length == 0) dir.delete();
    }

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

    /**
     * 설치를 시작한다. UI 스레드에서 부른다.
     *
     * @param done 이 앱이 할 일이 끝나면(설치 세션에 넘겼거나, 설치를 그만두었거나) 부른다
     */
    static void install(Activity activity, File apk, Runnable done) {
        if (activity.getPackageManager().canRequestPackageInstalls()) {
            commit(activity, apk);
            done.run();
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
                    pendingDone = done;
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.getPackageName())));
                    } catch (android.content.ActivityNotFoundException e) {
                        pending = null;
                        pendingDone = null;
                        Toast.makeText(activity.getApplicationContext(), L.t("설정을 열 수 없습니다", "Can't open settings"), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                // 설정을 열러 가지 않았으면(취소, 창 밖을 누름) 받은 파일은 쓸 일이 없다
                .setOnDismissListener(d -> {
                    if (pending != apk) {
                        discard(apk);
                        done.run();
                    }
                })
                .show();
    }

    /** 설정 화면에서 돌아왔을 때: 설치를 허용했으면 기다리던 APK를 설치한다. */
    static void onResume(Activity activity) {
        File apk = pending;
        if (apk == null) return;
        Runnable done = pendingDone;
        pending = null;
        pendingDone = null;
        if (!apk.isFile()) {
            discard(apk);
        } else if (activity.getPackageManager().canRequestPackageInstalls()) {
            commit(activity, apk);
        } else {
            discard(apk);
            Toast.makeText(activity.getApplicationContext(), L.t("앱 설치를 허용하지 않아 업데이트를 설치하지 못했습니다",
                    "The update wasn't installed because app installs aren't allowed"), Toast.LENGTH_LONG).show();
        }
        if (done != null) done.run();
    }

    /** APK를 설치 세션에 써서 넘긴다. 확인 창과 결과는 {@link InstallReceiver}가 받는다. */
    private static void commit(Activity activity, File apk) {
        Context app = activity.getApplicationContext();
        android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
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
                main.post(() -> Toast.makeText(app, m, Toast.LENGTH_LONG).show());
            } finally {
                // 설치 세션에 옮겨 썼으면 시스템이 그 사본으로 설치한다. 실패했으면 다시 받아야 한다. 어느 쪽이든 받은 파일은 필요 없다.
                main.post(() -> discard(apk));
            }
        }, "NewSwipe-install").start();
    }
}
