package com.alternative_studios.newswipe.online;

import android.app.Activity;

import com.alternative_studios.newswipe.PlayStore;

/**
 * NewSwipe Google Play 판의 인터넷 기능. 팩 받기·번역은 {@link NetOnline}과 같고, 앱 업데이트는 Play 스토어가 하므로
 * '업데이트 확인하기'는 Play 스토어의 NewSwipe 페이지를 연다 (앱 안에서 APK를 받아 설치하는 기능과 그 권한이 없다).
 */
public final class PlayOnline extends NetOnline {
    public static final PlayOnline INSTANCE = new PlayOnline();

    private PlayOnline() {
    }

    @Override
    public void checkForUpdate(Activity activity) {
        PlayStore.open(activity);
    }
}
