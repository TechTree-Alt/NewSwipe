package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 키 형태의 셈: 안에 드는지, 모서리 크기, 키캡 윗면, 모서리 쪽 힌트를 옮길 만큼. */
public class KeyShapeTest {
    private static final float W = 100, H = 140;

    @Test
    public void centerIsAlwaysInside() {
        for (int s : KeyShape.ALL) assertTrue("shape " + s, KeyShape.inside(s, W, H, 20, W / 2, H / 2, 2));
    }

    @Test
    public void validShapes() {
        for (int s : KeyShape.ALL) assertTrue(KeyShape.valid(s));
        // 예전 형태(타원·사다리꼴·육각형)는 더 쓰지 않는다
        for (int s = 2; s <= 4; s++) assertFalse(KeyShape.valid(s));
        assertFalse(KeyShape.valid(-1));
        assertFalse(KeyShape.valid(99));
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
        // 스쿼클: 곡률이 0이어도 모서리가 둥글다
        assertFalse(KeyShape.inside(KeyShape.SQUIRCLE, W, H, 0, 3, 3, 1));
        assertTrue(KeyShape.inside(KeyShape.SQUIRCLE, W, H, 0, 3, H / 2, 1));
        // 밑줄: 곡률과 상관없이 키 전체가 면이되, 아래 가운데 막대 자리는 비운다
        // (밑줄은 radius 자리에 막대 두께를 준다)
        assertTrue(KeyShape.inside(KeyShape.UNDERLINE, W, H, 6, 3, 3, 1));
        assertTrue(KeyShape.inside(KeyShape.UNDERLINE, W, H, 6, 3, H - 3, 1));
        float[] bar = KeyShape.underlineBar(W, H, 6, 0.5f);
        assertEquals(6f, bar[3] - bar[1], 0.001f);
        assertEquals("길이는 키 너비의 비율, 가운데에", W * 0.5f, bar[2] - bar[0], 0.001f);
        assertEquals(W - bar[2], bar[0], 0.001f);
        // 막대가 키 너비 전체면 아래 왼쪽 모서리도 막대 자리라 밖, 짧으면 안
        assertFalse(KeyShape.inside(KeyShape.UNDERLINE, W, H, 6, 1f, 3, (bar[1] + bar[3]) / 2, 1));
        assertTrue(KeyShape.inside(KeyShape.UNDERLINE, W, H, 6, 0.3f, 3, (bar[1] + bar[3]) / 2, 1));
        assertFalse("막대 위는 밖", KeyShape.inside(KeyShape.UNDERLINE, W, H, 6, W / 2, (bar[1] + bar[3]) / 2, 1));
        assertTrue("막대 위쪽은 안", KeyShape.inside(KeyShape.UNDERLINE, W, H, 6, W / 2, bar[1] - 4, 1));
        assertEquals("아주 두꺼워도 키 높이의 30%까지", H * 0.3f, KeyShape.underlineBar(W, H, 500, 0.5f)[3] - KeyShape.underlineBar(W, H, 500, 0.5f)[1], 0.001f);
        // 키캡: 글자는 윗면 안에 놓인다 (아래 가장자리는 윗면 밖)
        assertFalse(KeyShape.inside(KeyShape.KEYCAP, W, H, 6, W / 2, H - 4, 1));
        assertTrue(KeyShape.inside(KeyShape.ROUNDED, W, H, 6, W / 2, H - 4, 1));
        assertFalse(KeyShape.inside(KeyShape.ROUNDED, 0, H, 0, 0, 0, 0));
    }

    @Test
    public void keycapTop() {
        float[] in = KeyShape.keycapInsets(W, H);
        assertEquals(4, in.length);
        assertEquals(in[0], in[2], 0f);
        assertTrue("아래 가장자리가 위보다 넓다 (윗면이 올라와 보인다)", in[3] > in[1]);
        // 넓은 키(스페이스바)도 높이에 맞춰 같은 만큼 남긴다
        assertEquals(in[1], KeyShape.keycapInsets(600, H)[1] * (Math.min(W, H) / Math.min(600, H)), 0.001f);
        // 눌리면 윗면이 가운데로 내려앉는다: 위아래 여백이 같고, 좌우와 위아래 여백의 합은 그대로
        float[] sunk = KeyShape.keycapPressedInsets(W, H);
        assertEquals(sunk[1], sunk[3], 0f);
        assertEquals(in[1] + in[3], sunk[1] + sunk[3], 0.001f);
        assertEquals(in[0], sunk[0], 0f);
        assertTrue("눌린 윗면은 평소보다 아래에 있다", sunk[1] > in[1]);
        assertTrue(KeyShape.keycapTopRadius(W, H, 20) < 20);
        assertTrue(KeyShape.keycapTopRadius(W, H, 0) >= 0);
        // 글자를 올리는 만큼은 윗면 위아래 여백 차이의 반 (윗면 가운데)
        assertEquals((in[3] - in[1]) / 2f, KeyShape.keycapLift(W, H), 0.001f);
        assertEquals((in[3] - in[1]) / 2f, KeyShape.keycapLift(H, W), 0.001f);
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
        assertTrue(KeyShape.hintShift(KeyShape.SQUIRCLE, W, H, 0, l, t, r, b, tx, ty, 1, 0.6f) > 0);
        assertTrue(KeyShape.hintShift(KeyShape.KEYCAP, W, H, 0, l, t, r, b, tx, ty, 1, 0.6f) > 0);
        // 밑줄의 모서리는 네모라 그대로
        assertEquals(0f, KeyShape.hintShift(KeyShape.UNDERLINE, W, H, 6, l, t, r, b, tx, ty, 1, 0.6f), 0f);
        // 아래 가운데 힌트는 막대에 겹치지 않게 위로 옮긴다
        float bl = W / 2 - 5, bb = H - 3, bt = bb - 12;
        float up = KeyShape.hintShift(KeyShape.UNDERLINE, W, H, 6, bl, bt, bl + 10, bb, 0, H / 2 - (bt + bb) / 2, 1, 0.6f);
        assertTrue(up > 0 && up < 0.6f);
    }

    @Test
    public void radiusUse() {
        assertTrue(KeyShape.usesRadius(KeyShape.ROUNDED));
        assertTrue(KeyShape.usesRadius(KeyShape.SQUIRCLE));
        assertFalse("밑줄은 곡률 대신 막대 두께", KeyShape.usesRadius(KeyShape.UNDERLINE));
        assertFalse("예전 잎새는 둥근 사각형으로 읽는다", KeyShape.valid(6));
        assertTrue(KeyShape.usesRadius(KeyShape.KEYCAP));
        assertFalse(KeyShape.usesRadius(KeyShape.PILL));
        assertFalse(KeyShape.usesRadius(3));
        assertEquals(50f, KeyShape.cornerRadius(KeyShape.PILL, W, H, 3), 0f);
        assertEquals(50f, KeyShape.cornerRadius(KeyShape.ROUNDED, W, H, 99), 0f);
        assertEquals(7f, KeyShape.cornerRadius(KeyShape.ROUNDED, W, H, 7), 0f);
        assertTrue(KeyShape.squircleExtent(W, H, 0) > 0);
        assertTrue(KeyShape.squircleExtent(W, H, 99) <= 50f);
    }

    @Test
    public void keycapRimIsDarkerOnDarkFaces() {
        // 밝은 면은 조금만, 어두운 면(다크 모드)은 더 짙게 해야 윗면과 가장자리가 구분된다
        assertEquals(0.13f, KeyShape.keycapRimAmount(0xFFFFFFFF), 0f);
        assertEquals(0.13f, KeyShape.keycapRimAmount(0xFFCDD1D8), 0f);
        float dark = KeyShape.keycapRimAmount(0xFF3A3B40);
        assertTrue(dark > 0.3f && dark <= 0.36f);
        assertTrue(KeyShape.keycapRimAmount(0xFF000000) <= 0.36f + 1e-6f);
        assertTrue(KeyShape.keycapRimAmount(0xFF2A2B2F) >= dark);
    }
}
