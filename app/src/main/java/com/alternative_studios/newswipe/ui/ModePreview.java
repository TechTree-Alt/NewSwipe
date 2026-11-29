package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

/**
 * 테마 '모드' 목록 줄 왼쪽의 작은 키보드 그림: 그 모드의 키보드 색({@link KeyboardTheme#preview})으로 추천 단어 줄과 세 줄의 키를 그린다.
 * 그림 파일 없이 캔버스로 그리고 (앱 용량이 늘지 않는다), 그릴 때 객체를 새로 만들지 않는다.
 *
 * <ul>
 *   <li>기본: 둥근 키, 강조색 엔터.</li>
 *   <li>Neumorphism: 키마다 왼쪽 위 밝은 그림자·오른쪽 아래 어두운 그림자로 솟아오른 면.</li>
 *   <li>Metro: 모서리 없는 네모 키와 네모 틀, 엔터는 다른 기능키와 같은 회색이고 누른 키 하나가 강조색으로 빛난다.</li>
 *   <li>Nothing: 그림자 없는 단색 면, 추천 단어는 점 행렬, 엔터만 신호 빨강.</li>
 * </ul>
 */
public final class ModePreview extends View {
    /** 키 줄 하나의 실제 높이(dp) 어림값: 사용자가 정한 키 모서리 곡률을 그림 크기에 맞게 줄일 때 쓴다. */
    private static final float REAL_ROW_DP = 46f;

    private final KeyboardTheme t;
    private final float keyRadiusDp;
    private final int frameColor, selectedColor;
    private final boolean selected;
    private final float dp;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow;   // Neumorphism 그림자 (흐림 필터)
    private final Path glyph = new Path();
    private final RectF r = new RectF();

    /**
     * @param keyRadiusDp   사용자가 정한 키 모서리 곡률 (dp, Metro는 쓰지 않는다)
     * @param frameColor    그림 둘레의 가는 테두리 색
     * @param selectedColor 고른 모드일 때 테두리 색
     */
    public ModePreview(Context c, KeyboardTheme theme, float keyRadiusDp, int frameColor, int selectedColor, boolean selected) {
        super(c);
        t = theme;
        this.keyRadiusDp = keyRadiusDp;
        this.frameColor = frameColor;
        this.selectedColor = selectedColor;
        this.selected = selected;
        dp = c.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        if (t.neu) {
            glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setMaskFilter(new BlurMaskFilter(1.6f * dp, BlurMaskFilter.Blur.NORMAL));
        } else {
            glow = null;
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // 줄이 모드 이름과 설명을 읽어 준다
    }

    private static final int LETTER = 0, FUNCTION = 1, ACCENT = 2;

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float frame = t.metro ? 0 : 10 * dp;

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(t.background);
        c.drawRoundRect(0, 0, w, h, frame, frame, fill);

        // 안쪽 여백은 Neumorphism 그림자가 틀 밖으로 번지지 않을 만큼 둔다 (잘라 내기 없이 그린다).
        float pad = (t.neu ? 6 : 5) * dp, gap = (t.neu ? 3.2f : 2f) * dp;
        float left = pad, right = w - pad, top = pad, bottom = h - pad;
        float stripH = (h - pad * 2) * 0.2f;
        drawStrip(c, left, top, right, top + stripH);

        float keysTop = top + stripH + gap;
        float rowH = (bottom - keysTop - gap * 2) / 3f;
        float unit = (right - left + gap) / 6f;   // 키 하나 + 간격 (한 줄에 여섯 칸)
        float kr = t.metro ? 0 : Math.max(dp, Math.min(rowH / 2f, keyRadiusDp * rowH / REAL_ROW_DP));

        // 첫째 줄: 글자 키 여섯 (Metro는 셋째 키를 누른 모습: 강조색으로 빛난다)
        float y = keysTop;
        for (int i = 0; i < 6; i++) {
            float x = left + i * unit;
            key(c, x, y, x + unit - gap, y + rowH, kr, t.metro && i == 2 ? t.keyPressed : t.key, LETTER);
        }
        // 둘째 줄: 반 칸씩 들여 글자 키 다섯
        y += rowH + gap;
        for (int i = 0; i < 5; i++) {
            float x = left + unit / 2f + i * unit;
            key(c, x, y, x + unit - gap, y + rowH, kr, t.key, LETTER);
        }
        // 셋째 줄: 기능키 · 스페이스바 · 엔터 (Windows Phone의 엔터는 다른 기능키와 같은 회색)
        y += rowH + gap;
        key(c, left, y, left + unit * 1.5f - gap, y + rowH, kr, t.functionKey, FUNCTION);
        key(c, left + unit * 1.5f, y, left + unit * 4.5f - gap, y + rowH, kr, t.key, LETTER);
        float ex = left + unit * 4.5f;
        key(c, ex, y, right, y + rowH, kr, t.metro ? t.functionKey : t.accent, t.metro ? FUNCTION : ACCENT);
        drawEnterGlyph(c, ex, y, right, y + rowH, t.metro ? t.text : t.onAccent);

        // 테두리: 고른 모드는 굵은 강조색
        float sw = (selected ? 2f : 1f) * dp;
        stroke.setStrokeWidth(sw);
        stroke.setColor(selected ? selectedColor : frameColor);
        float in = sw / 2f, fr = Math.max(0, frame - in);
        c.drawRoundRect(in, in, w - in, h - in, fr, fr, stroke);
    }

    private void key(Canvas c, float l, float tp, float rt, float b, float radius, int color, int kind) {
        if (glow != null) {
            float o = 1.5f * dp;
            glow.setColor(kind == ACCENT ? t.neuLightAccent : kind == FUNCTION ? t.neuLightFunction : t.neuLight);
            c.drawRoundRect(l - o, tp - o, rt - o, b - o, radius, radius, glow);
            glow.setColor(kind == ACCENT ? t.neuDarkAccent : kind == FUNCTION ? t.neuDarkFunction : t.neuDark);
            c.drawRoundRect(l + o, tp + o, rt + o, b + o, radius, radius, glow);
        }
        fill.setColor(color);
        if (radius <= 0) c.drawRect(l, tp, rt, b, fill);
        else c.drawRoundRect(l, tp, rt, b, radius, radius, fill);
    }

    /** 추천 단어 줄: 단어 셋을 막대로 (가운데가 짙다). Nothing은 점 행렬, Metro는 네모 막대. */
    private void drawStrip(Canvas c, float l, float tp, float rt, float b) {
        float third = (rt - l) / 3f, cy = (tp + b) / 2f;
        float th = 2.4f * dp;
        for (int i = 0; i < 3; i++) {
            float bw = third * (i == 1 ? 0.62f : i == 0 ? 0.48f : 0.42f);
            float cx = l + third * (i + 0.5f);
            fill.setColor(i == 1 ? t.text : t.hint);
            if (t.nothing) {
                // 점 행렬 글자: 세 줄의 점, 다섯 칸마다 한 칸 띄워 낱자처럼 보이게 한다.
                float pitch = 1.8f * dp, dot = 0.7f * dp;
                int cols = Math.max(1, (int) (bw / pitch));
                float x0 = cx - (cols - 1) * pitch / 2f;
                for (int col = 0; col < cols; col++) {
                    if (col % 4 == 3) continue;
                    for (int row = -1; row <= 1; row++) {
                        if ((col * 5 + row * 3 + i + 7) % 4 == 0) continue;
                        c.drawCircle(x0 + col * pitch, cy + row * pitch, dot, fill);
                    }
                }
            } else if (t.metro) {
                c.drawRect(cx - bw / 2f, cy - th / 2f, cx + bw / 2f, cy + th / 2f, fill);
            } else {
                c.drawRoundRect(cx - bw / 2f, cy - th / 2f, cx + bw / 2f, cy + th / 2f, th / 2f, th / 2f, fill);
            }
        }
    }

    /** 엔터 키의 ↵ 모양. */
    private void drawEnterGlyph(Canvas c, float l, float tp, float rt, float b, int color) {
        float s = Math.min(rt - l, b - tp) * 0.62f, cx = (l + rt) / 2f, cy = (tp + b) / 2f;
        glyph.rewind();
        glyph.moveTo(cx + s * 0.38f, cy - s * 0.34f);
        glyph.lineTo(cx + s * 0.38f, cy + s * 0.12f);
        glyph.lineTo(cx - s * 0.38f, cy + s * 0.12f);
        glyph.moveTo(cx - s * 0.14f, cy - s * 0.12f);
        glyph.lineTo(cx - s * 0.38f, cy + s * 0.12f);
        glyph.lineTo(cx - s * 0.14f, cy + s * 0.36f);
        stroke.setStrokeWidth(Math.max(1f, 0.9f * dp));
        stroke.setColor(color);
        c.drawPath(glyph, stroke);
    }
}
