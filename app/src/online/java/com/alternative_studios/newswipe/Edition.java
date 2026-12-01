package com.alternative_studios.newswipe;

import com.alternative_studios.newswipe.online.GitHubOnline;

/**
 * NewSwipe (온라인 판): 인터넷 권한이 있어 업데이트와 팩을 GitHub에서 직접 받는다. 같은 이름의 클래스가 오프라인 판용으로 src/offline에 있다.
 */
public final class Edition {
    private Edition() {
    }

    /** 온라인 판(인터넷 권한이 있는 NewSwipe)인지. */
    public static final boolean ONLINE = true;

    /**
     * 온라인 기능(인터넷 기능)의 유일한 관문. 정보 화면의 '인터넷 연결 권한'을 껐으면 null: 오프라인 판과 똑같이
     * 온라인 기능은 숨기고, 업데이트·팩은 웹 브라우저로 릴리스 페이지를 연다 ({@link Online}).
     */
    public static Online online(Prefs prefs) {
        return prefs.internet() ? GitHubOnline.INSTANCE : null;
    }
}
