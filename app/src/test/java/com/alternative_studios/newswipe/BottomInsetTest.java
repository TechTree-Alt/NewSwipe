package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 하단 바에 가려진 키보드만 띄우고(#250), 맞게 놓인 키보드 아래에는 빈 띠를 만들지 않는지. */
public class BottomInsetTest {
    private static final int SCREEN = 2448;
    private static final int NAV = 120;

    @Test
    public void coveredKeyboardIsRaisedByTheBar() {
        assertEquals(NAV, BottomInset.orCovered(0, NAV, false, SCREEN, SCREEN));
    }

    /** 창이 받은 값이 있으면 창 관리자 값이 더 커도 그대로 쓴다 (작업 표시줄이 있는 기기의 빈 띠). */
    @Test
    public void windowValueWinsOverLargerServerValue() {
        assertEquals(48, BottomInset.orCovered(48, 150, false, SCREEN, SCREEN));
        assertEquals(NAV, BottomInset.orCovered(NAV, NAV, false, SCREEN, SCREEN));
    }

    /** 시스템이 창을 하단 바 위에 놓았으면 더 띄우지 않는다. */
    @Test
    public void windowAboveTheBarIsNotRaised() {
        assertEquals(0, BottomInset.orCovered(0, NAV, false, SCREEN - NAV, SCREEN));
        assertEquals(0, BottomInset.orCovered(0, NAV, false, SCREEN - NAV - 300, SCREEN));
    }

    @Test
    public void partlyCoveredWindowIsRaisedByTheCoveredPart() {
        assertEquals(40, BottomInset.orCovered(0, NAV, false, SCREEN - 80, SCREEN));
    }

    @Test
    public void neverRaisedAboveTheBar() {
        assertEquals(NAV, BottomInset.orCovered(0, NAV, false, SCREEN + 500, SCREEN));
    }

    /** 제스처 탐색, 숨은 하단 바(몰입 모드·가로 모드의 옆쪽 바), 모르는 값(Android 9~10)에서는 그대로 둔다. */
    @Test
    public void leftAloneWithoutVisibleButtons() {
        assertEquals(0, BottomInset.orCovered(0, NAV, true, SCREEN, SCREEN));
        assertEquals(0, BottomInset.orCovered(0, 0, false, SCREEN, SCREEN));
        assertEquals(0, BottomInset.orCovered(0, -1, false, SCREEN, SCREEN));
    }
}
