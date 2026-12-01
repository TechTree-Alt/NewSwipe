package com.alternative_studios.newswipe;

/**
 * NewSwipe (오프라인) (오프라인 판): 인터넷 권한이 없다. 같은 이름의 클래스가 온라인 판(NewSwipe)용으로 src/online에 있다.
 */
public final class Edition {
    private Edition() {
    }

    /** 온라인 판(인터넷 권한이 있는 NewSwipe)인지. */
    public static final boolean ONLINE = false;

    /** 온라인 기능(인터넷 기능). 오프라인 판에는 없다: 그런 기능은 숨기고, 업데이트·팩은 웹 브라우저로 릴리스 페이지를 연다. */
    public static Online online(Prefs prefs) {
        return null;
    }
}
