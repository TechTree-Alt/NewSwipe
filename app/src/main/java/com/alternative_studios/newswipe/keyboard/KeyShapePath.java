package com.alternative_studios.newswipe.keyboard;

import android.graphics.Path;

/**
 * 키 형태({@link KeyShape})를 Path로 만든다: 키보드(KeyboardView), 도구 막대 버튼, 작은 키보드 그림(ThemeArt)·편집 화면이 같은 모양을 쓴다.
 */
public final class KeyShapePath {
    private KeyShapePath() {
    }

    /**
     * path에 형태의 바깥 모양을 더한다 (rewind는 부르는 쪽이). radius는 모서리 곡률 (px): 알약은 쓰지 않는다.
     * 키캡은 바깥 모양만이고, 윗면은 {@link #addKeycapTop}으로 따로 그린다.
     */
    public static void add(Path path, int shape, float l, float t, float r, float b, float radius) {
        float w = r - l, h = b - t;
        if (w <= 0 || h <= 0) return;
        switch (shape) {
            case KeyShape.SQUIRCLE:
                squircle(path, l, t, r, b, KeyShape.squircleExtent(w, h, radius));
                return;
            case KeyShape.LEAF: {
                float big = KeyShape.leafBig(w, h, radius), small = KeyShape.leafSmall(w, h, radius);
                path.addRoundRect(l, t, r, b, new float[]{big, big, small, small, big, big, small, small}, Path.Direction.CW);
                return;
            }
            default: {
                float rr = KeyShape.cornerRadius(shape, w, h, radius);
                path.addRoundRect(l, t, r, b, rr, rr, Path.Direction.CW);
            }
        }
    }

    /** 키캡의 윗면 (바깥 모양 안쪽). */
    public static void addKeycapTop(Path path, float l, float t, float r, float b, float radius) {
        float w = r - l, h = b - t;
        if (w <= 0 || h <= 0) return;
        float[] in = KeyShape.keycapInsets(w, h);
        float rr = KeyShape.keycapTopRadius(w, h, radius);
        path.addRoundRect(l + in[0], t + in[1], r - in[2], b - in[3], rr, rr, Path.Direction.CW);
    }

    /**
     * 눌린 키캡의 윗면: 위로 올라와 있던 윗면이 가운데로 내려앉아 (위아래 여백이 같아져) 가장자리 안에 묻힌다.
     * 그 안쪽 위 가장자리에 그림자를 넣어 오목하게 보이게 한다 (KeyboardView).
     */
    public static void addKeycapPressedTop(Path path, float l, float t, float r, float b, float radius) {
        float w = r - l, h = b - t;
        if (w <= 0 || h <= 0) return;
        float[] in = KeyShape.keycapPressedInsets(w, h);
        float rr = KeyShape.keycapTopRadius(w, h, radius);
        path.addRoundRect(l + in[0], t + in[1], r - in[2], b - in[3], rr, rr, Path.Direction.CW);
    }

    /**
     * 키캡 가장자리 색: 면 색을 짙게 (알파는 그대로). 어두운 면은 같은 비율로 짙게 해도 차이가 거의 보이지 않아, 면이 어두울수록
     * 더 짙게 한다 ({@link KeyShape#keycapRimAmount}).
     */
    public static int keycapRim(int face) {
        return (face & 0xFF000000) | (CustomTheme.blend(face, 0xFF000000, KeyShape.keycapRimAmount(face)) & 0x00FFFFFF);
    }


    /** 모서리마다 길이 e의 부드러운 곡선(삼차 베지어, 조절점이 꼭짓점 가까이)으로 이은 사각형. */
    private static void squircle(Path p, float l, float t, float r, float b, float e) {
        float k = e * KeyShape.SQUIRCLE_HANDLE;
        p.moveTo(l + e, t);
        p.lineTo(r - e, t);
        p.cubicTo(r - k, t, r, t + k, r, t + e);
        p.lineTo(r, b - e);
        p.cubicTo(r, b - k, r - k, b, r - e, b);
        p.lineTo(l + e, b);
        p.cubicTo(l + k, b, l, b - k, l, b - e);
        p.lineTo(l, t + e);
        p.cubicTo(l, t + k, l + k, t, l + e, t);
        p.close();
    }
}
