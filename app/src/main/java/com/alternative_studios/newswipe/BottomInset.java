package com.alternative_studios.newswipe;

/**
 * 키보드 아래에 비울 높이를 고른다 (NewSwipeIME.applySystemInsets). Android API 없이 계산만 한다.
 * 모든 값은 px이다.
 */
final class BottomInset {
    private BottomInset() {}

    /**
     * 키보드 창이 받은 값이 0인데 누르는 하단 바(버튼 탐색)가 창을 덮고 있으면 덮인 만큼, 아니면 창이 받은 값 그대로 (#250).
     * 두 값 중 큰 쪽을 쓰거나 더하지 않는다: 창 관리자 값은 다른 창 기준이라, 작업 표시줄이 있는 폴더블·태블릿처럼 시스템이
     * 키보드 창에만 낮은 높이를 주는 기기에서 키 아래에 빈 띠가 생긴다. 제스처 탐색에서는 0이 맞을 수 있어 건드리지 않는다.
     *
     * @param window        키보드 창이 받은 높이 (키보드 내비게이션 바까지 본 값)
     * @param serverNav     창 관리자가 지금 계산한, 보이는 하단 바의 높이 (-1 = 모른다)
     * @param serverGesture 창 관리자가 본 탐색 방법이 제스처인지
     * @param windowBottom  키보드 창의 아래 끝 (화면 좌표)
     * @param screenBottom  화면의 아래 끝 (화면 좌표)
     */
    static int orCovered(int window, int serverNav, boolean serverGesture, int windowBottom, int screenBottom) {
        if (window > 0 || serverNav <= 0 || serverGesture) return window;
        // 시스템이 창을 하단 바 위에 놓았으면 덮인 곳이 없어 0이다.
        int covered = windowBottom - (screenBottom - serverNav);
        return Math.max(0, Math.min(serverNav, covered));
    }
}
