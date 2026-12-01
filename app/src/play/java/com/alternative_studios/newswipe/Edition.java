package com.alternative_studios.newswipe;

import com.alternative_studios.newswipe.online.PlayOnline;

/**
 * NewSwipe Google Play 판 (play flavor): 온라인 판처럼 인터넷 권한이 있어 팩을 GitHub에서 받고 번역을 쓰지만, 앱 업데이트는
 * Play 스토어가 한다 (앱 안 업데이트 설치 기능과 REQUEST_INSTALL_PACKAGES 권한이 없다). 같은 이름의 클래스가 src/online·src/offline에 있다.
 */
public final class Edition {
    private Edition() {
    }

    /** 인터넷 권한이 있는 판인지 ('인터넷 연결 권한' 섹션을 보인다). */
    public static final boolean ONLINE = true;

    /**
     * 온라인 기능(인터넷 기능)의 유일한 관문. 정보 화면의 '인터넷 연결 권한'을 껐으면 null: 오프라인 판과 똑같이
     * 온라인 기능은 숨기고, 팩은 웹 브라우저로 릴리스 페이지를 연다 ({@link Online}).
     */
    public static Online online(Prefs prefs) {
        return prefs.internet() ? PlayOnline.INSTANCE : null;
    }
}
