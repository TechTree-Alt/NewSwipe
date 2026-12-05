package com.alternative_studios.newswipe.keyboard;

import android.graphics.Path;

/**
 * 키 형태({@link KeyShape})를 Path로 만든다: 키보드(KeyboardView)와 작은 키보드 그림(ThemeArt)·편집 화면이 같은 모양을 쓴다.
 */
public final class KeyShapePath {
    private KeyShapePath() {
    }

    /**
     * path에 형태를 더한다 (rewind는 부르는 쪽이). radius는 모서리 곡률 (px): 둥근 사각형·사다리꼴·육각형의 꼭짓점을 둥글리고,
     * 알약·타원은 쓰지 않는다.
     */
    public static void add(Path path, int shape, float l, float t, float r, float b, float radius) {
        float w = r - l, h = b - t;
        if (w <= 0 || h <= 0) return;
        switch (shape) {
            case KeyShape.OVAL:
                path.addOval(l, t, r, b, Path.Direction.CW);
                return;
            case KeyShape.TRAPEZOID:
            case KeyShape.HEXAGON:
                roundedPolygon(path, KeyShape.polygon(shape, l, t, r, b), KeyShape.polygonRadius(w, h, radius));
                return;
            default: {
                float rr = KeyShape.cornerRadius(shape, w, h, radius);
                path.addRoundRect(l, t, r, b, rr, rr, Path.Direction.CW);
            }
        }
    }

    /** 꼭짓점마다 곡률 rr만큼(변의 반까지) 떨어진 두 점을 이어 둥글린 다각형. */
    private static void roundedPolygon(Path path, float[] pts, float rr) {
        int n = pts.length / 2;
        for (int i = 0; i < n; i++) {
            int p = (i + n - 1) % n, q = (i + 1) % n;
            float vx = pts[i * 2], vy = pts[i * 2 + 1];
            float px = pts[p * 2], py = pts[p * 2 + 1], qx = pts[q * 2], qy = pts[q * 2 + 1];
            float lp = (float) Math.hypot(px - vx, py - vy), lq = (float) Math.hypot(qx - vx, qy - vy);
            float d = Math.min(rr, Math.min(lp, lq) / 2f);
            float ax = lp == 0 ? vx : vx + (px - vx) / lp * d, ay = lp == 0 ? vy : vy + (py - vy) / lp * d;
            float bx = lq == 0 ? vx : vx + (qx - vx) / lq * d, by = lq == 0 ? vy : vy + (qy - vy) / lq * d;
            if (i == 0) path.moveTo(ax, ay);
            else path.lineTo(ax, ay);
            if (d > 0) path.quadTo(vx, vy, bx, by);
        }
        path.close();
    }
}
