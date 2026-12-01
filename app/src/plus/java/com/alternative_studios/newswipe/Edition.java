package com.alternative_studios.newswipe;

import com.alternative_studios.newswipe.online.GitHubOnline;

/**
 * NewSwipe+ (plus 판): 인터넷 권한이 있어 업데이트와 팩을 GitHub에서 직접 받는다. 같은 이름의 클래스가 NewSwipe용으로 src/standard에 있다.
 */
public final class Edition {
    private Edition() {
    }

    /** NewSwipe+인지. */
    public static final boolean PLUS = true;

    /**
     * NewSwipe+ 전용 기능(인터넷 기능)의 유일한 관문. 정보 화면의 '인터넷 연결 권한'을 껐으면 null: NewSwipe와 똑같이
     * NewSwipe+ 전용 기능은 숨기고, 업데이트·팩은 웹 브라우저로 릴리스 페이지를 연다 ({@link Online}).
     */
    public static Online online(Prefs prefs) {
        return prefs.internet() ? GitHubOnline.INSTANCE : null;
    }
}
