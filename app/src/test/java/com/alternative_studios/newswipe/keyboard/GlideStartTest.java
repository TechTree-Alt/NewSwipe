package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 긋기 민감도와 상관없이 긋기로 보는 움직임: 밀기가 없는 방향, 도중에 꺾인 길. */
public class GlideStartTest {
    private static final int DOWN = GlideStart.bit(Key.SWIPE_DOWN), UP = GlideStart.bit(Key.SWIPE_UP),
            LEFT = GlideStart.bit(Key.SWIPE_LEFT), RIGHT = GlideStart.bit(Key.SWIPE_RIGHT);

    private static boolean free(float dx, float dy, int taken) {
        return GlideStart.free(dx, dy, SwipeDirection.of(dx, dy), taken);
    }

    /** x, y를 번갈아 적은 꼭짓점 사이를 잘게 나눈 자취 (키 한 칸 = 1). */
    private static boolean bent(float... corners) {
        int steps = 10, n = 0;
        float[] xs = new float[corners.length * steps], ys = new float[xs.length];
        for (int c = 0; c + 3 < corners.length; c += 2) {
            for (int i = 0; i < steps; i++, n++) {
                xs[n] = corners[c] + (corners[c + 2] - corners[c]) * i / steps;
                ys[n] = corners[c + 1] + (corners[c + 3] - corners[c + 1]) * i / steps;
            }
        }
        xs[n] = corners[corners.length - 2];
        ys[n++] = corners[corners.length - 1];
        return GlideStart.bent(xs, ys, n, 1f, 1f);
    }

    @Test
    public void directionWithoutSwipeIsFree() {
        assertTrue(free(-30, 0, DOWN | UP | RIGHT));
        assertTrue(free(30, 0, DOWN));
        assertTrue(free(30, 10, DOWN));   // 조금 처진 좌우
        assertTrue(free(0, -30, DOWN));
        assertTrue(free(20, 20, 0));      // 밀기가 하나도 없는 키는 어느 쪽이든
    }

    @Test
    public void directionWithSwipeIsNotFree() {
        assertFalse(free(-30, 0, LEFT));
        assertFalse(free(0, 30, DOWN));
        assertFalse(free(30, 5, RIGHT | DOWN));
    }

    @Test
    public void slantedSwipeIsNotMistakenForFreeDirection() {
        // 좌우로 판정되지만 아래로 밀다 쏠린 것일 수 있다
        assertFalse(free(-24, 30, DOWN));
        assertFalse(free(30, 24, DOWN));
        // 아래로 판정되지만 오른쪽으로 밀다 처진 것일 수 있다
        assertFalse(free(19, 30, RIGHT));
        // 반대쪽에 있는 밀기와는 상관없다
        assertTrue(free(24, -30, DOWN));
    }

    @Test
    public void straightPathIsNotBent() {
        assertFalse(bent(0, 0, 1.8f, 0));
        assertFalse(bent(0, 0, 0, 1.5f));
        assertFalse(bent(0, 0, 0.1f, 0.6f, 0.4f, 1.2f, 0.9f, 1.7f));   // 엄지로 밀며 휜 길
        assertFalse(bent(0, 0, 0, 1f, 0.3f, 1f));                      // 손을 떼며 살짝 튄 끝
    }

    @Test
    public void turnTowardAnotherKeyIsBent() {
        assertTrue(bent(0, 0, 1, 0, 1, 1));
        assertTrue(bent(0, 0, -0.5f, 1, 0.5f, 1));   // was: w → a → s (누른 키에서 두 칸을 벗어나지 않는다)
    }

    @Test
    public void goingBackToCancelIsNotBent() {
        assertFalse(bent(0, 0, 1.8f, 0, 0.9f, 0));
        assertFalse(bent(0, 0, 1.8f, 0, 0.9f, 0.1f));
    }

    @Test
    public void unitsScaleThePath() {
        float[] xs = {0, 20, 40, 40, 40}, ys = {0, 0, 0, 30, 60};
        assertTrue(GlideStart.bent(xs, ys, 5, 40, 60));
        assertFalse(GlideStart.bent(xs, ys, 5, 80, 60));   // 키가 넓으면 반 칸만 간 뒤 꺾인 것
    }
}
