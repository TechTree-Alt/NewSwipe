package com.alternative_studios.newswipe.keyboard;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * 키 형태({@link KeyShape})를 Path로 만들고 그린다: 키보드(KeyboardView), 도구 막대 버튼(KeyFaceDrawable), 작은 키보드 그림(ThemeArt)·
 * 편집 화면이 같은 모양을 쓴다.
 */
public final class KeyShapePath {
    private KeyShapePath() {
    }

    /**
     * path에 형태의 바깥 모양을 더한다 (rewind는 부르는 쪽이). radius는 모서리 곡률 (px): 알약은 쓰지 않는다.
     * 키캡은 바깥 모양만이고, 윗면은 {@link #addKeycapTop}으로 따로 그린다. 밑줄은 막대만이고, 막대 두께는 line (px),
     * 길이는 lineLen (키 너비에 대한 비율), lineRound면 막대 끝을 둥글린다 (다른 형태는 셋을 쓰지 않는다).
     */
    public static void add(Path path, int shape, float l, float t, float r, float b, float radius, float line, float lineLen,
                           boolean lineRound) {
        float w = r - l, h = b - t;
        if (w <= 0 || h <= 0) return;
        switch (shape) {
            case KeyShape.SQUIRCLE:
                squircle(path, l, t, r, b, KeyShape.squircleExtent(w, h, radius));
                return;
            case KeyShape.UNDERLINE: {
                float[] bar = KeyShape.underlineBar(w, h, line, lineLen);
                float end = lineRound ? (bar[3] - bar[1]) / 2f : 0f;
                path.addRoundRect(l + bar[0], t + bar[1], l + bar[2], t + bar[3], end, end, Path.Direction.CW);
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

    /**
     * 키 하나의 면과 테두리 (그림자는 부르는 쪽이): 면 색 face(알파가 0이면 면 없이), 키캡은 짙은 가장자리 위에 윗면, 테두리는 면 안쪽에
     * 두께 bw(0이면 없음)로. 면 없는 키캡은 윗면도 조금 가는 선으로 그린다. path는 그릴 때 쓰는 빈 Path (부르는 쪽이 들고 있다).
     * bar·barLen·barRound는 밑줄 막대의 두께(px)·길이(키 너비에 대한 비율)·끝 모양 ({@link #add}).
     */
    public static void drawKey(Canvas c, Path path, Paint fill, Paint line, int shape, float l, float t, float r, float b,
                               float radius, int face, float bw, int borderColor, float bar, float barLen, boolean barRound) {
        boolean filled = (face >>> 24) != 0;
        boolean keycap = shape == KeyShape.KEYCAP;
        if (filled) {
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(keycap ? keycapRim(face) : face);
            path.rewind();
            add(path, shape, l, t, r, b, radius, bar, barLen, barRound);
            c.drawPath(path, fill);
            if (keycap) {
                fill.setColor(face);
                path.rewind();
                addKeycapTop(path, l, t, r, b, radius);
                c.drawPath(path, fill);
            }
        }
        if (bw > 0) {
            float in = bw / 2f;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(bw);
            line.setColor(borderColor);
            path.rewind();
            add(path, shape, l + in, t + in, r - in, b - in, Math.max(0, radius - in), bar, barLen, barRound);
            c.drawPath(path, line);
            if (keycap && !filled) {
                line.setStrokeWidth(bw * 0.7f);
                path.rewind();
                addKeycapTop(path, l, t, r, b, radius);
                c.drawPath(path, line);
            }
        }
    }

    /** 눌린 키캡의 안쪽 그림자를 그리는 흐린 선: 처음 쓸 때 만들고, 흐림 값이 바뀔 때만 다시 맞춘다. */
    public static Paint sunkPaint(Paint p, float blur) {
        if (p == null) {
            p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
        }
        if (p.getStrokeWidth() != blur * 2) {
            p.setStrokeWidth(blur * 2);
            p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        }
        return p;
    }

    /**
     * 내려앉은 윗면(clip 안, 둥근 사각형 l·t·r·b·rr)의 음각: 윗면 바깥을 감싸는 굵은 흐린 선을 아래로 비켜 그려 위 가장자리 안쪽에
     * 그림자를, 위로 비켜 그려 아래 가장자리 안쪽에 옅은 빛을 넣는다 (Neumorphism의 눌린 키처럼). sunk는 {@link #sunkPaint}.
     */
    public static void drawSunkShade(Canvas c, Paint sunk, Path clip, float l, float t, float r, float b, float rr, float off,
                                     float blur, boolean dark) {
        c.save();
        c.clipPath(clip);
        sunk.setColor((dark ? 210 : 100) << 24);
        c.drawRoundRect(l - blur, t + off - blur, r + blur, b + off + blur, rr + blur, rr + blur, sunk);
        sunk.setColor(((dark ? 22 : 120) << 24) | 0xFFFFFF);
        c.drawRoundRect(l - blur, t - off - blur, r + blur, b - off + blur, rr + blur, rr + blur, sunk);
        c.restore();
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
