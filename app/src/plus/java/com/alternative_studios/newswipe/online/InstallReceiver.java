package com.alternative_studios.newswipe.online;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.widget.Toast;

import com.alternative_studios.newswipe.L;

/**
 * 업데이트 설치 세션의 결과를 받는다 ({@link ApkInstaller}). 시스템이 사용자 확인을 요구하면 그 확인 창을 띄운다.
 * 설치에 성공하면 앱이 새 버전으로 바뀌며 이 프로세스는 끝난다.
 */
public final class InstallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION: {
                Intent confirm = Build.VERSION.SDK_INT >= 33
                        ? intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class)
                        : legacyIntent(intent);
                if (confirm == null) break;
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirm);
                } catch (RuntimeException e) {
                    Toast.makeText(context, L.t("설치 확인 창을 열지 못했습니다", "Couldn't open the install prompt"), Toast.LENGTH_LONG).show();
                }
                break;
            }
            case PackageInstaller.STATUS_SUCCESS:
                break;
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                Toast.makeText(context, L.t("업데이트 설치를 취소했습니다", "Update install cancelled"), Toast.LENGTH_SHORT).show();
                break;
            default: {
                String m = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Toast.makeText(context, L.t("업데이트를 설치하지 못했습니다", "Couldn't install the update")
                        + (m == null || m.isEmpty() ? "" : ": " + m), Toast.LENGTH_LONG).show();
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static Intent legacyIntent(Intent intent) {
        return intent.getParcelableExtra(Intent.EXTRA_INTENT);
    }
}
