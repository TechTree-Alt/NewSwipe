package com.alternative_studios.newswipe.keyboard;

/**
 * 글자 키에서 시작한 움직임이 밀기가 아니라 '그어 쓰기'임이 긋기 민감도(거리)와 상관없이 분명한지 본다.
 * <ul>
 *   <li>{@link #free}: 그쪽으로 밀어서 할 일이 없는 방향이다 (밀 글자도, 정한 기능도 없다).</li>
 *   <li>{@link #bent}: 길이 도중에 꺾였다. 밀기는 한 방향으로 곧게 움직이고, 꺾이는 것은 다음 글자로 가는 긋기뿐이다.</li>
 * </ul>
 * 둘 다 아니면(밀기가 있는 방향으로 곧게 움직임) 거리로 가르고 (설정 '긋기 민감도'), 거리에 못 미쳐 손을 뗐으면 떼는 순간의
 * 빠르기로 한 번 더 가른다 ({@link #slowed}).
 */
final class GlideStart {
    /** 밀기가 없는 방향에서 긋기로 보는 거리 (글자 키 한 칸 단위). 누르다 옆 키로 조금 미끄러진 것은 긋기가 아니다. */
    static final float FREE_DISTANCE = 0.7f;
    /**
     * 밀기가 있는 방향의 축에서 이 비율 안(세로가 가로의 0.6배, 축에서 약 59도)이면 그 밀기일 수도 있다고 본다.
     * 아래로 밀다 옆으로 쏠린 손가락을 '왼쪽에는 밀기가 없으니 긋기'로 잘못 보지 않게, 대각선은 여기서 정하지 않는다.
     */
    private static final float NEAR_AXIS = 0.6f;
    /** 꺾인 자리의 앞뒤로 움직여야 하는 거리 (글자 키 한 칸 단위). 손을 뗄 때 살짝 휘는 것보다 길다. */
    private static final float LEG = 0.6f;
    /** 꺾인 각의 코사인: 50도보다 크게 꺾여야 하고(엄지로 밀 때의 휘어짐 제외), 150도 넘게 되돌아온 것은 밀기를 취소하는 움직임이다. */
    private static final float COS_TURN = 0.643f, COS_BACK = -0.866f;

    /** 손을 떼기 직전으로 보는 시간 (ms). */
    private static final int LIFT_MS = 50;
    /** 떼기 직전의 빠르기가 이보다 느리고(글자 키 칸/ms), 가장 빨랐을 때의 이 비율보다 느리면 멈추며 뗀 것이다. */
    private static final float SLOW = 0.0025f, SLOW_RATIO = 0.4f;

    private GlideStart() {
    }

    /** taken에 넣을 방향의 비트 (dir: Key.SWIPE_*). */
    static int bit(int dir) {
        return 1 << dir;
    }

    /**
     * (dx, dy)로 민 것이 어느 밀기도 아닌지.
     *
     * @param dir   지금 밀기 판정이 고른 방향 ({@link SwipeDirection})
     * @param taken 이 키에서 밀어서 할 일이 있는 방향들 ({@link #bit})
     */
    static boolean free(float dx, float dy, int dir, int taken) {
        if ((taken & bit(dir)) != 0) return false;
        return !near(taken, Key.SWIPE_DOWN, dy, dx) && !near(taken, Key.SWIPE_UP, -dy, dx)
                && !near(taken, Key.SWIPE_LEFT, -dx, dy) && !near(taken, Key.SWIPE_RIGHT, dx, dy);
    }

    /** dir에 할 일이 있고, 그쪽으로 간 거리(along)가 옆으로 간 거리(across)에 견주어 적지 않은지. */
    private static boolean near(int taken, int dir, float along, float across) {
        return (taken & bit(dir)) != 0 && along > 0 && along >= Math.abs(across) * NEAR_AXIS;
    }

    /**
     * 목표 글자에서 속도를 줄이며 손을 뗐는지. 밀기는 빠르게 튕기며 떼고, 긋기는 마지막 글자에 맞춰 멈추며 뗀다.
     * 처음부터 끝까지 같은 빠르기로 천천히 민 것은 어느 쪽인지 알 수 없어 멈춘 것으로 보지 않는다.
     *
     * @param ts 자취의 점마다의 시각 (ms). 손가락이 멈춰 있는 동안에는 점이 없을 수 있다.
     * @param up 손을 뗀 시각
     */
    static boolean slowed(float[] xs, float[] ys, long[] ts, int n, long up, float unitX, float unitY) {
        if (n < 2) return false;
        float peak = 0;
        for (int i = 1, j = 0; i < n; i++) {
            while (j + 1 < i && ts[j + 1] <= ts[i] - LIFT_MS) j++;
            peak = Math.max(peak, speed(xs, ys, j, i, ts[i] - ts[j], unitX, unitY));
        }
        int j = n - 1;
        while (j > 0 && ts[j] > up - LIFT_MS) j--;
        float end = speed(xs, ys, j, n - 1, up - ts[j], unitX, unitY);
        return end <= SLOW && end <= peak * SLOW_RATIO;
    }

    /** 점 a에서 b까지 ms 동안 움직인 빠르기 (글자 키 칸/ms). 아주 짧은 사이는 LIFT_MS로 고르게 해 튀지 않게 한다. */
    private static float speed(float[] xs, float[] ys, int a, int b, long ms, float unitX, float unitY) {
        return (float) Math.hypot((xs[b] - xs[a]) / unitX, (ys[b] - ys[a]) / unitY) / Math.max(LIFT_MS, ms);
    }

    /**
     * 자취가 도중에 뚜렷하게 꺾였는지: 처음과 끝을 이은 선에서 가장 멀리 벗어난 점을 꺾인 자리로 보고, 그 앞뒤의 길이와 각을 잰다.
     *
     * @param unitX,unitY 글자 키 한 칸의 폭·높이 (xs·ys와 같은 단위)
     */
    static boolean bent(float[] xs, float[] ys, int n, float unitX, float unitY) {
        if (n < 3) return false;
        float ex = (xs[n - 1] - xs[0]) / unitX, ey = (ys[n - 1] - ys[0]) / unitY;
        float len2 = ex * ex + ey * ey;
        float cx = 0, cy = 0, best = 0;
        for (int i = 1; i < n - 1; i++) {
            float px = (xs[i] - xs[0]) / unitX, py = (ys[i] - ys[0]) / unitY;
            float t = len2 > 0 ? Math.max(0, Math.min(1, (px * ex + py * ey) / len2)) : 0;
            float ox = px - t * ex, oy = py - t * ey;
            float d2 = ox * ox + oy * oy;
            if (d2 > best) {
                best = d2;
                cx = px;
                cy = py;
            }
        }
        float bx = ex - cx, by = ey - cy;
        float a = (float) Math.hypot(cx, cy), b = (float) Math.hypot(bx, by);
        if (a < LEG || b < LEG) return false;
        float cos = (cx * bx + cy * by) / (a * b);
        return cos < COS_TURN && cos > COS_BACK;
    }
}
