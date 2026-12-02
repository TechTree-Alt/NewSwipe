package com.alternative_studios.newswipe.online;

import android.app.Activity;

/**
 * NewSwipe(GitHub에서 받는 온라인 판)의 인터넷 기능. 팩 받기·번역·이미지 검색은 {@link NetOnline}과 같고, 앱 업데이트는 따로 떨어진
 * 업데이트 화면({@link UpdateActivity})이 GitHub 릴리스에서 새 버전을 확인해 변경 사항과 함께 보이고 APK를 받아 시스템 설치 도구로 설치한다.
 */
public final class GitHubOnline extends NetOnline {
    public static final GitHubOnline INSTANCE = new GitHubOnline();

    private GitHubOnline() {
    }

    @Override
    public void checkForUpdate(Activity activity) {
        UpdateActivity.open(activity);
    }
}
