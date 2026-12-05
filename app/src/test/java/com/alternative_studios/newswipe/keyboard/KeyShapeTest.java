package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 키 형태의 셈: 안에 드는지, 다각형 꼭짓점, 모서리 쪽 힌트를 옮길 만큼. */
public class KeyShapeTest {
    private static final float W = 100, H = 140;

    @Test
    public void centerIsAlwaysInside() {
        for (int s : KeyShape.ALL) assertTrue("shape " + s, KeyShape.inside(s, W, H, 20, W / 2, H / 2, 2));
    }

    @Test
    public void corners() {
        // 곡률 0인 사각형은 모서리 가까이도 안 (margin만 지키면)
        assertTrue(KeyShape.inside(KeyShape.ROUNDED, W, H, 0, 3, 3, 2));
        assertFalse("margin 밖", KeyShape.inside(KeyShape.ROUNDED, W, H, 0, 1, 1, 2));
        // 곡률이 크면 모서리 근처는 밖
        assertFalse(KeyShape.inside(KeyShape.ROUNDED, W, H, 30, 4, 4, 1));
        assertTrue("곧은 변 가운데는 안", KeyShape.inside(KeyShape.ROUNDED, W, H, 30, 3, H / 2, 1));
        // 알약: 짧은 변의 반이 곡률 (곡률 값은 무시)
        assertFalse(KeyShape.inside(KeyShape.PILL, W, H, 0, 10, 10, 1));
        assertTrue(KeyShape.inside(KeyShape.PILL, W, H, 0, 2, H / 2, 1));
        // 타원
        assertFalse(KeyShape.inside(KeyShape.OVAL, W, H, 0, 12, 12, 1));
        assertTrue(KeyShape.inside(KeyShape.OVAL, W, H, 0, W / 2, 3, 1));
        // 사다리꼴: 윗변 양끝이 깎이고 아랫변 양끝은 남는다
        assertFalse(KeyShape.inside(KeyShape.TRAPEZOID, W, H, 0, 3, 3, 1));
        assertTrue(KeyShape.inside(KeyShape.TRAPEZOID, W, H, 0, 3, H - 3, 1));
        assertFalse(KeyShape.inside(KeyShape.TRAPEZOID, W, H, 0, W - 3, 3, 1));
        // 육각형: 왼쪽·오른쪽 가운데는 꼭짓점, 네 귀퉁이는 밖
        assertTrue(KeyShape.inside(KeyShape.HEXAGON, W, H, 0, 4, H / 2, 1));
        assertFalse(KeyShape.inside(KeyShape.HEXAGON, W, H, 0, 3, 3, 1));
        assertFalse(KeyShape.inside(KeyShape.HEXAGON, W, H, 0, W - 3, H - 3, 1));
        assertFalse(KeyShape.inside(KeyShape.ROUNDED, 0, H, 0, 0, 0, 0));
    }

    @Test
    public void polygons() {
        assertNull(KeyShape.polygon(KeyShape.ROUNDED, 0, 0, W, H));
        assertNull(KeyShape.polygon(KeyShape.PILL, 0, 0, W, H));
        assertNull(KeyShape.polygon(KeyShape.OVAL, 0, 0, W, H));
        float[] trap = KeyShape.polygon(KeyShape.TRAPEZOID, 10, 20, 10 + W, 20 + H);
        assertEquals(8, trap.length);
        assertTrue("윗변이 아랫변보다 좁다", trap[2] - trap[0] < trap[4] - trap[6]);
        float[] hex = KeyShape.polygon(KeyShape.HEXAGON, 0, 0, W, H);
        assertEquals(12, hex.length);
        // 넓은 키(스페이스바)도 높이에 맞춰 조금만 깎는다
        float[] wide = KeyShape.polygon(KeyShape.TRAPEZOID, 0, 0, 600, H);
        assertTrue(wide[0] <= H * 0.2f);
    }

    @Test
    public void hintShift() {
        // 오른쪽 위 모서리의 작은 힌트 상자 (키 가운데 쪽으로 옮긴다)
        float l = W - 16, t = 3, r = W - 6, b = 15;
        float tx = W / 2 - (l + r) / 2, ty = H / 2 - (t + b) / 2;
        assertEquals("곡률 0이면 그대로", 0f, KeyShape.hintShift(KeyShape.ROUNDED, W, H, 0, l, t, r, b, tx, ty, 1, 0.6f), 0f);
        float big = KeyShape.hintShift(KeyShape.ROUNDED, W, H, 40, l, t, r, b, tx, ty, 1, 0.6f);
        assertTrue(big > 0 && big < 0.6f);
        float dx = tx * big, dy = ty * big;
        assertTrue("옮기면 다 들어온다", KeyShape.inside(KeyShape.ROUNDED, W, H, 40, r + dx, t + dy, 1));
        float small = KeyShape.hintShift(KeyShape.ROUNDED, W, H, 20, l, t, r, b, tx, ty, 1, 0.6f);
        assertTrue("곡률이 클수록 더 옮긴다", small < big);
        assertTrue(KeyShape.hintShift(KeyShape.TRAPEZOID, W, H, 0, l, t, r, b, tx, ty, 1, 0.6f) > 0);
        assertTrue(KeyShape.hintShift(KeyShape.OVAL, W, H, 0, l, t, r, b, tx, ty, 1, 0.6f) > 0);
        // 가운데 줄의 힌트(육각형 꼭짓점 쪽)는 그대로 들어간다
        float ml = W - 30, mr = W - 20, mt = H / 2 - 6, mb = H / 2 + 6;
        assertEquals(0f, KeyShape.hintShift(KeyShape.HEXAGON, W, H, 0, ml, mt, mr, mb, -20, 0, 1, 0.6f), 0f);
    }

    @Test
    public void radiusUse() {
        assertTrue(KeyShape.usesRadius(KeyShape.ROUNDED));
        assertTrue(KeyShape.usesRadius(KeyShape.TRAPEZOID));
        assertFalse(KeyShape.usesRadius(KeyShape.PILL));
        assertFalse(KeyShape.usesRadius(KeyShape.OVAL));
        assertEquals(50f, KeyShape.cornerRadius(KeyShape.PILL, W, H, 3), 0f);
        assertEquals(50f, KeyShape.cornerRadius(KeyShape.ROUNDED, W, H, 99), 0f);
        assertEquals(7f, KeyShape.cornerRadius(KeyShape.ROUNDED, W, H, 7), 0f);
        // 다각형은 곡률이 커도 형태가 남게 짧은 변의 15%까지만 둥글린다
        assertEquals(15f, KeyShape.polygonRadius(W, H, 99), 0.001f);
        assertEquals(7f, KeyShape.polygonRadius(W, H, 7), 0f);
    }
}
