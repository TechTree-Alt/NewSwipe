package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

/**
 * 업데이트한 뒤 앱을 처음 열 때 띄우는 '업데이트 완료' 창. 마지막으로 연 버전({@link Prefs#LAST_VERSION_CODE})보다 지금
 * 버전이 새로우면 띄운다. 온라인 기능이 켜져 있으면({@link Edition#online}) '변경사항 보기'로 최신 릴리스의 변경 사항을 보인다.
 */
final class UpdateNotice {
    private UpdateNotice() {
    }

    /**
     * 창을 띄울지.
     *
     * @param stored        마지막으로 앱을 연 버전 (적어 둔 적이 없으면 -1)
     * @param current       지금 버전
     * @param updatedBefore 처음 설치한 뒤 업데이트한 적이 있는지 (설치 시각과 마지막 업데이트 시각이 다르다). 이 기능이 생기기 전 버전에서
     *                      업데이트해 아직 적어 둔 버전이 없을 때만 본다: 새로 설치했으면 띄우지 않는다.
     */
    static boolean shouldShow(long stored, long current, boolean updatedBefore) {
        if (stored < 0) return updatedBefore;
        return current > stored;
    }

    /** 필요하면 창을 띄우고, 지금 버전을 적어 둔다. 설정 첫 화면을 처음 만들 때 부른다. */
    static void maybeShow(Activity activity, Prefs prefs) {
        PackageInfo info;
        try {
            info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException e) {
            return;
        }
        long current = info.getLongVersionCode();
        long stored = prefs.raw().getLong(Prefs.LAST_VERSION_CODE, -1);
        if (stored == current) return;
        prefs.raw().edit().putLong(Prefs.LAST_VERSION_CODE, current).apply();
        if (!shouldShow(stored, current, info.firstInstallTime != info.lastUpdateTime)) return;
        String app = activity.getString(R.string.app_name);
        String version = info.versionName == null ? "" : info.versionName;
        AppDialog.Builder b = AppTheme.dialogBuilder(activity)
                .setTitle(L.t("업데이트 완료", "Update complete"))
                .setMessage(L.t(app + "가 " + version + " 버전으로 업데이트되었습니다.",
                        app + " has been updated to version " + version + "."))
                .setPositiveButton(L.t("확인", "OK"), null);
        Online online = Edition.online(prefs);
        if (online != null) b.setNeutralButton(L.t("변경 사항 보기", "What's new"), (d, w) -> online.showReleaseNotes(activity));
        b.show();
    }
}
