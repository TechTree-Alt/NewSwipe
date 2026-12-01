package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;

/** Google Play 스토어: 그곳에서 설치한 앱인지 알고, 스토어의 NewSwipe 페이지를 연다 (인터넷 코드 없이 다른 앱을 연다). */
public final class PlayStore {
    private PlayStore() {
    }

    private static final String PACKAGE = "com.android.vending";

    /** Google Play 스토어에서 설치한 앱인지 (설치한 앱이 Play 스토어). 알 수 없으면 false. */
    @SuppressWarnings("deprecation")   // Android 10 이하에는 getInstallSourceInfo가 없다
    public static boolean installedFrom(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            String installer = Build.VERSION.SDK_INT >= 30
                    ? pm.getInstallSourceInfo(c.getPackageName()).getInstallingPackageName()
                    : pm.getInstallerPackageName(c.getPackageName());
            return PACKAGE.equals(installer);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return false;
        }
    }

    /** Play 스토어 앱에서 NewSwipe 페이지를 연다. Play 스토어 앱이 없으면 웹 브라우저로 Play 웹 페이지를 연다. */
    public static void open(Activity a) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + a.getPackageName()))
                    .setPackage(PACKAGE));
            return;
        } catch (ActivityNotFoundException ignored) {
            // Play 스토어 앱이 없다: 웹 페이지로
        }
        String url = "https://play.google.com/store/apps/details?id=" + a.getPackageName();
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(a, L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + url, Toast.LENGTH_LONG).show();
        }
    }
}
