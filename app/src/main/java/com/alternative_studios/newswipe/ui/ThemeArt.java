package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.KeyShape;
import com.alternative_studios.newswipe.keyboard.KeyShapePath;

/**
 * 내 테마({@link CustomTheme})의 작은 키보드 그림: 바탕 위에 글자 키 세 줄과 맨 아래 줄(기능키·스페이스바·강조색 엔터)을 그 테마의
 * 색·키 배경·형태·테두리·곡률·그림자·굵은 글자로 줄여 그린다. 보관함 카드, 추천 스타일, 테마 모드 줄, 가져오기 확인 창이 쓴다.
 * 색은 앱의 라이트/다크 모드 쪽이다 (편집 화면은 {@link #setDark}로 편집 중인 모드를 고른다).
 *
 * <p>진짜 키보드 뷰를 여러 장 만들지 않고 캔버스로 바로 그려 목록이 가볍다. 그릴 때 객체를 새로 만들지 않는다.
 */
public final class ThemeArt extends View {
    /** 실제 키 한 줄의 높이 어림값 (dp): 곡률·테두리·그림자를 그림의 키 크기에 맞게 줄인다. */
    private static final float REAL_KEY_DP = 46f;

    private CustomTheme theme = CustomTheme.DEFAULT;
    /** 그릴 모드의 색 (theme.forMode(dark)). */
    private CustomTheme shown = CustomTheme.DEFAULT;
    private boolean dark;
    private String letters = "";
    private boolean selected;
    private int ringColor;
    private final float dp;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path clip = new Path();
    private final Path shape = new Path();
    private final Paint.FontMetrics fm = new Paint.FontMetrics();

    public ThemeArt(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // 담은 줄·카드가 이름을 읽어 준다
        dark = com.alternative_studios.newswipe.AppTheme.isDark(c, new com.alternative_studios.newswipe.Prefs(c));
    }

    /** 라이트·다크 가운데 어느 모드의 색으로 그릴지 (처음에는 앱의 모드). */
    public void setDark(boolean dark) {
        if (this.dark == dark) return;
        this.dark = dark;
        shown = theme.forMode(dark);
        invalidate();
    }

    /**
     * @param letters  맨 윗줄 키에 쓸 글자 (한 글자씩, 남으면 버린다. 비우면 글자 없이)
     * @param selected 고른 테마면 둘레에 ringColor 테두리와 ✓
     */
    public void set(CustomTheme t, String letters, boolean selected, int ringColor) {
        this.theme = t;
        this.shown = t.forMode(dark);
        this.letters = letters == null ? "" : letters;
        this.selected = selected;
        this.ringColor = ringColor;
        invalidate();
    }

    public CustomTheme theme() {
        return theme;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        CustomTheme t = shown;
        float ring = 3 * dp;   // 고른 테두리 자리 (고르지 않아도 비워 두어 크기가 같다)
        float corner = 12 * dp;
        float l = ring, top = ring, rt = w - ring, b = h - ring;
        // 바탕 (둥근 판)
        c.save();
        clip.rewind();
        clip.addRoundRect(l, top, rt, b, corner - ring / 2, corner - ring / 2, Path.Direction.CW);
        c.clipPath(clip);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(t.background);
        c.drawRect(l, top, rt, b, fill);

        float pad = Math.max(3 * dp, (rt - l) * 0.045f);
        float gap = Math.max(1.5f * dp, (rt - l) * 0.018f);
        float areaL = l + pad, areaR = rt - pad, areaT = top + pad, areaB = b - pad;
        float keyH = (areaB - areaT - gap * 3) / 4f;
        float unit = (areaR - areaL + gap) / 7f;   // 한 줄에 키 일곱 칸
        float scale = keyH / (REAL_KEY_DP * dp);
        float radius = Math.min(keyH / 2f, t.radiusDp * dp * scale * 1.25f);
        float bw = t.borderQ > 0 ? Math.max(0.5f * dp, t.borderDp() * dp * scale * 1.3f) : 0;
        int alpha = t.faceAlpha();
        text.setTextSize(keyH * 0.5f);
        text.setColor(t.text);
        text.setTypeface(t.bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);

        // 줄 0: 글자 키 7개
        for (int i = 0; i < 7; i++) {
            float x = areaL + i * unit;
            key(c, x, areaT, x + unit - gap, areaT + keyH, t.key, alpha, radius, bw, scale,
                    i < letters.length() ? String.valueOf(letters.charAt(i)) : null);
        }
        // 줄 1: 글자 키 6개 (반 칸 들여)
        float y1 = areaT + keyH + gap;
        for (int i = 0; i < 6; i++) {
            float x = areaL + unit / 2f + i * unit;
            key(c, x, y1, x + unit - gap, y1 + keyH, t.key, alpha, radius, bw, scale, null);
        }
        // 줄 2: 기능키 + 글자 키 4개 + 기능키
        float y2 = y1 + keyH + gap;
        float fnW = unit * 1.5f;
        key(c, areaL, y2, areaL + fnW - gap, y2 + keyH, t.function, alpha, radius, bw, scale, null);
        for (int i = 0; i < 4; i++) {
            float x = areaL + fnW + i * unit;
            key(c, x, y2, x + unit - gap, y2 + keyH, t.key, alpha, radius, bw, scale, null);
        }
        key(c, areaR + gap - fnW, y2, areaR, y2 + keyH, t.function, alpha, radius, bw, scale, null);
        // 줄 3: 기능키 + 스페이스바 + 엔터 (강조색)
        float y3 = y2 + keyH + gap;
        key(c, areaL, y3, areaL + fnW - gap, y3 + keyH, t.function, alpha, radius, bw, scale, null);
        key(c, areaL + fnW, y3, areaR + gap - fnW - gap, y3 + keyH, t.key, alpha, radius, bw, scale, null);
        float el = areaR + gap - fnW;
        key(c, el, y3, areaR, y3 + keyH, t.accent, alpha, radius, bw, scale, null);
        // 엔터 표시: 꺾인 화살표 (배경이 거의 없으면 강조색으로)
        enterMark(c, (el + areaR) / 2f, y3 + keyH / 2f - keycapLift(t.shape, areaR - el, keyH), Math.min(keyH, areaR - el) * 0.42f,
                alpha < 0x80 ? t.accent : t.onAccent());
        c.restore();

        if (selected) {
            line.setStrokeWidth(2 * dp);
            line.setColor(ringColor);
            float in = dp;
            c.drawRoundRect(in, in, w - in, h - in, corner, corner, line);
            // ✓ 배지 (오른쪽 위): 테두리와 겹치지 않게 판의 둥근 모서리 안쪽에
            float br = Math.max(7 * dp, Math.min(w, h) * 0.11f);
            float inset = ring + Math.max(corner * 0.3f, 2 * dp) + br;
            float bx = w - inset, by = inset;
            fill.setColor(t.background);   // 배지 둘레를 바탕색으로 띄운다
            c.drawCircle(bx, by, br + 1.5f * dp, fill);
            fill.setColor(ringColor);
            c.drawCircle(bx, by, br, fill);
            line.setStrokeWidth(Math.max(1.4f * dp, br * 0.22f));
            line.setColor(CustomTheme.onColor(ringColor));
            c.drawLine(bx - br * 0.42f, by + br * 0.02f, bx - br * 0.1f, by + br * 0.34f, line);
            c.drawLine(bx - br * 0.1f, by + br * 0.34f, bx + br * 0.44f, by - br * 0.3f, line);
        }
    }

    private void key(Canvas c, float l, float t, float rt, float b, int color, int alpha, float radius, float bw,
                     float scale, String label) {
        if (rt <= l || b <= t) return;
        CustomTheme th = shown;
        float rr = Math.min(radius, Math.min(rt - l, b - t) / 2f);
        int form = th.shape;
        if (th.shadow > 0 && alpha > 0) {
            int max = th.dark() ? 190 : 130;
            fill.setColor(Math.round(max * th.shadow / 100f * 0.8f) << 24);
            float dy = Math.max(0.6f * dp, 1.3f * dp * scale * 1.4f);
            face(c, form, l, t + dy, rt, b + dy, rr, fill);
        }
        if (alpha > 0) {
            int col = (color & 0x00FFFFFF) | (alpha << 24);
            fill.setColor(form == KeyShape.KEYCAP ? KeyShapePath.keycapRim(col) : col);
            face(c, form, l, t, rt, b, rr, fill);
            if (form == KeyShape.KEYCAP) {
                fill.setColor(col);
                shape.rewind();
                KeyShapePath.addKeycapTop(shape, l, t, rt, b, rr);
                c.drawPath(shape, fill);
            }
        }
        if (bw > 0) {
            float in = bw / 2f;
            line.setStrokeWidth(bw);
            line.setColor(th.borderColor);
            face(c, form, l + in, t + in, rt - in, b - in, Math.max(0, rr - in), line);
            if (form == KeyShape.KEYCAP && alpha == 0) {
                // 배경 없는 키캡: 윗면도 선으로
                line.setStrokeWidth(bw * 0.7f);
                shape.rewind();
                KeyShapePath.addKeycapTop(shape, l, t, rt, b, rr);
                c.drawPath(shape, line);
            }
        }
        if (label != null && b - t >= 12 * dp) {
            text.getFontMetrics(fm);
            float cy = (t + b) / 2f - keycapLift(form, rt - l, b - t);
            c.drawText(label, (l + rt) / 2f, cy - (fm.ascent + fm.descent) / 2f, text);
        }
    }

    private void face(Canvas c, int form, float l, float t, float rt, float b, float rr, Paint p) {
        if (form == KeyShape.ROUNDED || form == KeyShape.KEYCAP) {
            c.drawRoundRect(l, t, rt, b, rr, rr, p);
            return;
        }
        shape.rewind();
        KeyShapePath.add(shape, form, l, t, rt, b, rr);
        c.drawPath(shape, p);
    }

    /** 키캡은 글자를 윗면 가운데로 (조금 위로) 올린다. */
    static float keycapLift(int form, float w, float h) {
        if (form != KeyShape.KEYCAP) return 0f;
        float[] in = KeyShape.keycapInsets(w, h);
        return (in[3] - in[1]) / 2f;
    }

    private void enterMark(Canvas c, float cx, float cy, float s, int color) {
        line.setStrokeWidth(Math.max(dp, s * 0.16f));
        line.setColor(color);
        float rx = cx + s * 0.45f, top = cy - s * 0.4f, by = cy + s * 0.2f, lx = cx - s * 0.45f;
        c.drawLine(rx, top, rx, by, line);
        c.drawLine(rx, by, lx, by, line);
        c.drawLine(lx, by, lx + s * 0.28f, by - s * 0.26f, line);
        c.drawLine(lx, by, lx + s * 0.28f, by + s * 0.26f, line);
    }
}
