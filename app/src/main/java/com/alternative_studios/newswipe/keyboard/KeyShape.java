package com.alternative_studios.newswipe.keyboard;

/**
 * 키 형태: 둥근 사각형(곡률), 알약, 타원, 사다리꼴, 육각형. 내 테마({@link CustomTheme#shape})가 고르고, 다른 모드는 늘 둥근 사각형이다.
 *
 * <p>여기는 모양의 셈만 한다 (Android API 없이, 순수 JUnit으로 시험한다):
 * <ul>
 *   <li>{@link #polygon}: 다각형 형태의 꼭짓점. 그리는 쪽(KeyShapePath)이 꼭짓점을 곡률만큼 둥글려 Path로 만든다.</li>
 *   <li>{@link #inside}: 점이 키 면 안에 드는지.</li>
 *   <li>{@link #hintShift}: 키 모서리 근처에 그리는 작은 힌트 글자가 면 밖으로 나가면(곡률이 크거나 모서리가 깎인 형태) 키 가운데 쪽으로
 *       얼마나 옮겨야 다 들어오는지.</li>
 * </ul>
 */
public final class KeyShape {
    private KeyShape() {
    }

    public static final int ROUNDED = 0, PILL = 1, OVAL = 2, TRAPEZOID = 3, HEXAGON = 4;
    /** 편집 화면에 보이는 차례. */
    public static final int[] ALL = {ROUNDED, PILL, OVAL, TRAPEZOID, HEXAGON};

    public static boolean valid(int shape) {
        return shape >= ROUNDED && shape <= HEXAGON;
    }

    /** 모서리 곡률을 쓰는 형태인지 (알약·타원은 형태가 곡선을 정한다). */
    public static boolean usesRadius(int shape) {
        return shape == ROUNDED || shape == TRAPEZOID || shape == HEXAGON;
    }

    /** 실제로 쓰는 모서리 반지름: 알약은 짧은 변의 반, 그 밖에는 radius를 짧은 변의 반까지. */
    public static float cornerRadius(int shape, float w, float h, float radius) {
        float half = Math.min(w, h) / 2f;
        return shape == PILL ? half : Math.max(0, Math.min(radius, half));
    }

    /** 다각형(사다리꼴·육각형)의 꼭짓점 곡률: 곡률이 커도 형태를 알아볼 수 있게 짧은 변의 15%까지만. */
    public static float polygonRadius(float w, float h, float radius) {
        return Math.max(0, Math.min(radius, Math.min(w, h) * 0.15f));
    }

    /** 사다리꼴: 윗변 양쪽을 깎는 너비. 넓은 키(스페이스바)도 키 높이에 맞춰 같은 기울기로. */
    static float trapezoidInset(float w, float h) {
        return Math.min(h * 0.16f, w * 0.14f);
    }

    /** 육각형: 왼쪽·오른쪽 꼭짓점이 튀어나온 만큼. */
    static float hexagonInset(float w, float h) {
        return Math.min(h * 0.25f, w * 0.22f);
    }

    /**
     * 다각형 형태의 꼭짓점 (x, y 차례로, 시계 방향). 다각형이 아닌 형태(둥근 사각형·알약·타원)면 null.
     */
    public static float[] polygon(int shape, float l, float t, float r, float b) {
        float w = r - l, h = b - t;
        if (shape == TRAPEZOID) {
            float in = trapezoidInset(w, h);
            return new float[]{l + in, t, r - in, t, r, b, l, b};
        }
        if (shape == HEXAGON) {
            float in = hexagonInset(w, h), my = (t + b) / 2f;
            return new float[]{l + in, t, r - in, t, r, my, r - in, b, l + in, b, l, my};
        }
        return null;
    }

    /**
     * 점 (x, y)가 키 면 안에 드는지. 좌표는 키의 왼쪽 위가 (0, 0), 크기 w×h. margin만큼 안쪽이어야 든 것으로 본다.
     * 다각형의 둥근 꼭짓점은 같은 곡률의 둥근 사각형 안에도 들어야 하는 것으로 어림한다.
     */
    public static boolean inside(int shape, float w, float h, float radius, float x, float y, float margin) {
        if (w <= 0 || h <= 0) return false;
        if (x < margin || y < margin || x > w - margin || y > h - margin) return false;
        switch (shape) {
            case OVAL: {
                float rx = w / 2f - margin, ry = h / 2f - margin;
                if (rx <= 0 || ry <= 0) return false;
                float dx = (x - w / 2f) / rx, dy = (y - h / 2f) / ry;
                return dx * dx + dy * dy <= 1f;
            }
            case TRAPEZOID: {
                float in = trapezoidInset(w, h);
                // 빗변 (시계 방향): 오른쪽 (w-in, 0) → (w, h), 왼쪽 (0, h) → (in, 0). 빗변까지의 거리가 margin 이상이어야 한다.
                if (!rightOfEdge(w - in, 0, w, h, x, y, margin) || !rightOfEdge(0, h, in, 0, x, y, margin)) return false;
                return insideRounded(w, h, polygonRadius(w, h, radius), x, y, margin);
            }
            case HEXAGON: {
                float in = hexagonInset(w, h), my = h / 2f;
                if (!rightOfEdge(w - in, 0, w, my, x, y, margin) || !rightOfEdge(w, my, w - in, h, x, y, margin)
                        || !rightOfEdge(in, h, 0, my, x, y, margin) || !rightOfEdge(0, my, in, 0, x, y, margin)) {
                    return false;
                }
                return insideRounded(w, h, polygonRadius(w, h, radius), x, y, margin);
            }
            default:
                return insideRounded(w, h, cornerRadius(shape, w, h, radius), x, y, margin);
        }
    }

    /** 둥근 사각형 안 (네 모서리의 원 밖이면 밖). */
    private static boolean insideRounded(float w, float h, float rr, float x, float y, float margin) {
        if (rr <= margin) return true;   // 곧은 변은 위에서 이미 확인했다
        float cx = x < rr ? rr : x > w - rr ? w - rr : x;
        float cy = y < rr ? rr : y > h - rr ? h - rr : y;
        if (cx == x || cy == y) return true;
        float dx = x - cx, dy = y - cy;
        float lim = rr - margin;
        return dx * dx + dy * dy <= lim * lim;
    }

    /**
     * 점이 (ax, ay) → (bx, by) 변의 안쪽에 margin 이상 떨어져 있는지. 변은 화면 좌표(y가 아래로)에서 시계 방향으로 돈다
     * (윗변은 왼쪽에서 오른쪽으로): 안쪽은 진행 방향의 오른쪽이다.
     */
    private static boolean rightOfEdge(float ax, float ay, float bx, float by, float x, float y, float margin) {
        float ex = bx - ax, ey = by - ay;
        float len = (float) Math.hypot(ex, ey);
        if (len == 0) return true;
        // 진행 방향의 오른쪽 법선은 (-ey, ex): 윗변 (1, 0)이면 (0, 1), 곧 아래(안쪽)
        float d = ((x - ax) * -ey + (y - ay) * ex) / len;
        return d >= margin;
    }

    /**
     * 힌트 글자 상자(키 왼쪽 위 기준 좌표 left·top·right·bottom)가 면 안에 다 들어오게 키 가운데 쪽으로 옮길 비율 (0~maxShift).
     * 상자를 (towardX, towardY) × 비율만큼 옮긴다 (보통 힌트 자리에서 키 가운데까지의 거리). 이미 다 들어오면 0, maxShift까지 옮겨도
     * 안 되면 maxShift.
     */
    public static float hintShift(int shape, float w, float h, float radius, float left, float top, float right, float bottom,
                                  float towardX, float towardY, float margin, float maxShift) {
        if (boxInside(shape, w, h, radius, left, top, right, bottom, margin)) return 0f;
        float dx = towardX * maxShift, dy = towardY * maxShift;
        if (!boxInside(shape, w, h, radius, left + dx, top + dy, right + dx, bottom + dy, margin)) return maxShift;
        float lo = 0f, hi = maxShift;
        for (int i = 0; i < 12; i++) {
            float mid = (lo + hi) / 2f;
            float mx = towardX * mid, my = towardY * mid;
            if (boxInside(shape, w, h, radius, left + mx, top + my, right + mx, bottom + my, margin)) hi = mid;
            else lo = mid;
        }
        return hi;
    }

    private static boolean boxInside(int shape, float w, float h, float radius, float l, float t, float r, float b, float m) {
        return inside(shape, w, h, radius, l, t, m) && inside(shape, w, h, radius, r, t, m)
                && inside(shape, w, h, radius, l, b, m) && inside(shape, w, h, radius, r, b, m);
    }
}
