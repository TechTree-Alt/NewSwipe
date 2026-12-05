package com.alternative_studios.newswipe.keyboard;

/**
 * 키 형태: 둥근 사각형(곡률), 스쿼클, 알약, 밑줄, 키캡. 내 테마({@link CustomTheme#shape})가 고르고, 다른 모드는 늘 둥근 사각형이다.
 *
 * <ul>
 *   <li>스쿼클: 모서리가 원이 아니라 곡률이 서서히 변하는 곡선이라 같은 크기의 둥근 사각형보다 부드럽게 보인다.</li>
 *   <li>밑줄: 키 면 대신 글자 아래에 짧은 막대 하나만 그린다 ({@link #underlineBar}). 두께와 끝을 둥글릴지는 내 테마가 정하고
 *   ({@link CustomTheme#lineQ}·{@link CustomTheme#lineRound}), 모서리 곡률은 누름 말풍선에만 쓴다.</li>
 *   <li>키캡: 기계식 키보드의 키처럼 둥근 사각형 안에 조금 위로 올라온 윗면이 있다 (가장자리는 면보다 조금 짙게).</li>
 * </ul>
 *
 * <p>여기는 모양의 셈만 한다 (Android API 없이, 순수 JUnit으로 시험한다). 그리기는 {@link KeyShapePath}가 한다.
 * {@link #hintShift}는 키 모서리 근처에 그리는 작은 힌트 글자가 면 밖으로 나가면(곡률이 크거나 모서리가 큰 형태) 키 가운데 쪽으로
 * 얼마나 옮겨야 다 들어오는지 센다.
 *
 * <p>값은 설정에 저장되므로 바꾸지 않는다 (2~4·6은 예전에 쓰던 형태로 (6은 잎새), 읽으면 둥근 사각형이 된다).
 */
public final class KeyShape {
    private KeyShape() {
    }

    public static final int ROUNDED = 0, PILL = 1, SQUIRCLE = 5, KEYCAP = 7, UNDERLINE = 8;
    /** 편집 화면에 보이는 차례. */
    public static final int[] ALL = {ROUNDED, SQUIRCLE, PILL, UNDERLINE, KEYCAP};

    public static boolean valid(int shape) {
        for (int s : ALL) if (s == shape) return true;
        return false;
    }

    /** 모서리 곡률을 쓰는 형태인지 (알약은 형태가 곡선을 정하고, 밑줄은 곡률 대신 막대 두께를 고른다). */
    public static boolean usesRadius(int shape) {
        return valid(shape) && shape != PILL && shape != UNDERLINE;
    }

    /** 둥근 사각형·키캡의 모서리 반지름: 알약은 짧은 변의 반, 그 밖에는 radius를 짧은 변의 반까지. */
    public static float cornerRadius(int shape, float w, float h, float radius) {
        float half = Math.min(w, h) / 2f;
        return shape == PILL ? half : Math.max(0, Math.min(radius, half));
    }

    /** 스쿼클 모서리 곡선이 차지하는 길이: 곡률이 0이어도 스쿼클로 보이게 짧은 변의 20%부터. */
    public static float squircleExtent(float w, float h, float radius) {
        float m = Math.min(w, h);
        return Math.min(Math.max(radius, m * 0.2f) * 1.8f, m / 2f);
    }

    /** 스쿼클 모서리의 베지어 조절점이 모서리 꼭짓점에서 떨어진 비율 (작을수록 모서리가 꽉 찬다). */
    public static final float SQUIRCLE_HANDLE = 0.12f;

    /** 밑줄 막대의 기본 길이 (키 너비에 대한 비율, {@link CustomTheme#DEFAULT_LINE_LEN}). */
    public static final float DEFAULT_BAR_LEN = CustomTheme.DEFAULT_LINE_LEN / 100f;

    /**
     * 밑줄 막대: 키 왼쪽 위 기준 {왼쪽, 위, 오른쪽, 아래}. 가로 가운데에 키 너비의 len (비율, 0~1), 두께 line (px, 1px부터 키 높이의
     * 30%까지), 글자·아이콘에서 넉넉히 떨어지게 아랫변 가까이 (키 높이의 4% 위).
     */
    public static float[] underlineBar(float w, float h, float line, float len) {
        float th = Math.max(1f, Math.min(line, h * 0.3f));
        float half = w * Math.max(0f, Math.min(1f, len)) / 2f;
        float bottom = h * 0.96f;
        return new float[]{w / 2f - half, bottom - th, w / 2f + half, bottom};
    }

    /**
     * 키캡 윗면: 키 왼쪽 위 기준 {왼쪽, 위, 오른쪽, 아래} 안쪽 여백. 아래쪽 가장자리를 넓게 남겨 윗면이 올라와 보이게 한다.
     */
    public static float[] keycapInsets(float w, float h) {
        float side = keycapSide(w, h);
        return new float[]{side, side * 0.55f, side, side * 1.9f};
    }

    /** 눌린 키캡의 윗면 여백: 위아래가 같다 (올라와 있던 윗면이 내려앉는다). 글자는 키 가운데에 놓인다. */
    public static float[] keycapPressedInsets(float w, float h) {
        float[] in = keycapInsets(w, h);
        float v = (in[1] + in[3]) / 2f;
        return new float[]{in[0], v, in[2], v};
    }

    /**
     * 키캡 가장자리 색이 면 색을 검정 쪽으로 섞는 비율: 밝은 면은 13%, 면이 어두울수록 더 짙게 (아주 어두운 면 36%).
     * 다크 모드의 어두운 키는 조금만 짙게 하면 윗면과 가장자리가 구분되지 않는다.
     */
    public static float keycapRimAmount(int face) {
        double l = CustomTheme.luminance(face | 0xFF000000);
        if (l >= 0.4) return 0.13f;
        return (float) (0.13 + (0.4 - l) / 0.4 * 0.23);
    }

    /** 키캡 윗면의 모서리 반지름: 바깥 곡률에서 여백만큼 줄이되 윗면이 너무 각지지 않게. */
    public static float keycapTopRadius(float w, float h, float radius) {
        float side = keycapSide(w, h);
        return Math.max(Math.min(radius, Math.min(w, h) / 2f) - side, Math.min(radius, side));
    }

    /** 키캡 윗면의 옆 여백 ({@link #keycapInsets}의 왼쪽·오른쪽). */
    private static float keycapSide(float w, float h) {
        return Math.min(w, h) * 0.075f;
    }

    /** 키캡의 글자·아이콘을 윗면 가운데로 올릴 만큼: 윗면의 위아래 여백 차이의 반. */
    public static float keycapLift(float w, float h) {
        return keycapSide(w, h) * (1.9f - 0.55f) / 2f;
    }

    /**
     * 점 (x, y)가 키 면 안에 드는지. 좌표는 키의 왼쪽 위가 (0, 0), 크기 w×h. margin만큼 안쪽이어야 든 것으로 본다.
     * 키캡은 윗면 안에 들어야 한다 (글자는 윗면에 놓인다). 밑줄은 곡률을 쓰지 않으므로 radius 자리에 막대 두께(px)를 준다.
     * 키를 그릴 때마다 힌트 자리를 셀 때 불리므로 객체를 만들지 않는다.
     */
    public static boolean inside(int shape, float w, float h, float radius, float x, float y, float margin) {
        return inside(shape, w, h, radius, DEFAULT_BAR_LEN, x, y, margin);
    }

    /** {@link #inside}와 같되 밑줄 막대 길이 barLen (키 너비에 대한 비율)을 준다. */
    public static boolean inside(int shape, float w, float h, float radius, float barLen, float x, float y, float margin) {
        if (w <= 0 || h <= 0) return false;
        if (shape == KEYCAP) {
            float side = keycapSide(w, h);
            float r = keycapTopRadius(w, h, radius);
            return insideCorners(w - 2 * side, h - side * (0.55f + 1.9f), r, r, x - side, y - side * 0.55f, margin);
        }
        switch (shape) {
            case SQUIRCLE: {
                // 스쿼클은 같은 길이의 원보다 모서리를 더 채우므로 그에 맞는 원(길이의 60%)으로 어림한다
                float r = squircleExtent(w, h, radius) * 0.6f;
                return insideCorners(w, h, r, r, x, y, margin);
            }
            case UNDERLINE: {   // 면은 키 전체 (네모)이되 막대와 그 위 margin만큼은 비운다 (아래 가운데 힌트가 막대에 겹치지 않게)
                if (!insideCorners(w, h, 0, 0, x, y, margin)) return false;
                float[] bar = underlineBar(w, h, radius, barLen);
                return x < bar[0] - margin || x > bar[2] + margin || y < bar[1] - margin;
            }
            default: {
                float r = cornerRadius(shape, w, h, radius);
                return insideCorners(w, h, r, r, x, y, margin);
            }
        }
    }

    /**
     * 모서리를 원으로 깎은 사각형 안인지. main은 왼쪽 위·오른쪽 아래, cross는 오른쪽 위·왼쪽 아래 모서리의 반지름.
     */
    private static boolean insideCorners(float w, float h, float main, float cross, float x, float y, float margin) {
        if (w <= 0 || h <= 0) return false;
        if (x < margin || y < margin || x > w - margin || y > h - margin) return false;
        boolean left = x < w / 2f, top = y < h / 2f;
        float r = Math.min(left == top ? main : cross, Math.min(w, h) / 2f);
        if (r <= margin) return true;   // 곧은 변은 위에서 이미 확인했다
        float cx = left ? r : w - r, cy = top ? r : h - r;
        boolean inCorner = (left ? x < cx : x > cx) && (top ? y < cy : y > cy);
        if (!inCorner) return true;
        float dx = x - cx, dy = y - cy, lim = r - margin;
        return dx * dx + dy * dy <= lim * lim;
    }

    /**
     * 힌트 글자 상자(키 왼쪽 위 기준 좌표 left·top·right·bottom)가 면 안에 다 들어오게 키 가운데 쪽으로 옮길 비율 (0~maxShift).
     * 상자를 (towardX, towardY) × 비율만큼 옮긴다 (보통 힌트 자리에서 키 가운데까지의 거리). 이미 다 들어오면 0, maxShift까지 옮겨도
     * 안 되면 maxShift.
     */
    public static float hintShift(int shape, float w, float h, float radius, float left, float top, float right, float bottom,
                                  float towardX, float towardY, float margin, float maxShift) {
        return hintShift(shape, w, h, radius, DEFAULT_BAR_LEN, left, top, right, bottom, towardX, towardY, margin, maxShift);
    }

    /** {@link #hintShift}와 같되 밑줄 막대 길이 barLen (키 너비에 대한 비율)을 준다. */
    public static float hintShift(int shape, float w, float h, float radius, float barLen, float left, float top, float right,
                                  float bottom, float towardX, float towardY, float margin, float maxShift) {
        if (boxInside(shape, w, h, radius, barLen, left, top, right, bottom, margin)) return 0f;
        float dx = towardX * maxShift, dy = towardY * maxShift;
        if (!boxInside(shape, w, h, radius, barLen, left + dx, top + dy, right + dx, bottom + dy, margin)) return maxShift;
        float lo = 0f, hi = maxShift;
        for (int i = 0; i < 12; i++) {
            float mid = (lo + hi) / 2f;
            float mx = towardX * mid, my = towardY * mid;
            if (boxInside(shape, w, h, radius, barLen, left + mx, top + my, right + mx, bottom + my, margin)) hi = mid;
            else lo = mid;
        }
        return hi;
    }

    private static boolean boxInside(int shape, float w, float h, float radius, float len, float l, float t, float r, float b,
                                     float m) {
        return inside(shape, w, h, radius, len, l, t, m) && inside(shape, w, h, radius, len, r, t, m)
                && inside(shape, w, h, radius, len, l, b, m) && inside(shape, w, h, radius, len, r, b, m);
    }
}
