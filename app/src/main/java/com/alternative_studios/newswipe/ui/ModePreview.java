package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

/**
 * 테마 '모드' 목록 줄 왼쪽의 작은 그림: 그 모드의 키 하나(키보드 바탕 위), 켜진 스위치 하나, 슬라이더 하나를 나란히 그린다.
 * 모드는 키보드와 설정 화면을 함께 바꾸므로 둘 다 보인다.
 *
 * <p>진짜 {@link ExpressiveSwitch}·{@link ExpressiveSlider}는 지금 모드(Metro.on 등 전역 상태)로만 그려지므로, 여기서는 각 모드의
 * 모양(크기 비율·색)을 그대로 옮겨 줄여 그린다. 그림 파일 없이 캔버스로 그리고 (앱 용량이 늘지 않는다), 그릴 때 객체를 새로 만들지 않는다.
 */
public final class ModePreview extends View {
    /** 키 줄 하나의 실제 높이(dp) 어림값: 사용자가 정한 키 모서리 곡률을 그림의 키 크기에 맞게 줄일 때 쓴다. */
    private static final float REAL_KEY_DP = 46f;
    /** 스위치·슬라이더를 실제 크기에서 줄이는 비율. */
    private static final float S = 0.62f;
    /** 슬라이더 값 (0~1). */
    private static final float VALUE = 0.6f;

    private final KeyboardTheme keys;
    private final AppTheme look;
    private final String label;
    private final float keyRadiusDp;
    private final int frameColor, selectedColor;
    private final boolean selected;
    private final float dp;
    /** 화면 바탕 (Metro는 카드가 없어 페이지 바탕, 나머지는 카드 면). */
    private final int surface;
    // Neumorphism (설정 화면과 같은 값: NeuUi.set)
    private final int neuLight, neuShade, neuWell, neuKnob;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow;   // Neumorphism 그림자 (흐림 필터)
    private final Paint innerGlow;
    private final Path path = new Path();
    private final RectF r = new RectF();

    /**
     * @param keys          그 모드의 키보드 색 ({@link KeyboardTheme#preview})
     * @param look          그 모드의 설정 화면 색 ({@link AppTheme#preview})
     * @param label         키에 쓸 글자
     * @param keyRadiusDp   사용자가 정한 키 모서리 곡률 (dp, Metro는 쓰지 않는다)
     * @param frameColor    그림 둘레의 가는 테두리 색
     * @param selectedColor 고른 모드일 때 테두리 색
     */
    public ModePreview(Context c, KeyboardTheme keys, AppTheme look, String label, float keyRadiusDp, int frameColor,
                       int selectedColor, boolean selected) {
        super(c);
        this.keys = keys;
        this.look = look;
        this.label = label;
        this.keyRadiusDp = keyRadiusDp;
        this.frameColor = frameColor;
        this.selectedColor = selectedColor;
        this.selected = selected;
        dp = c.getResources().getDisplayMetrics().density;
        surface = look.metro ? look.bg : look.card;
        boolean dark = look.dark;
        neuLight = dark ? 0x21FFFFFF : 0xFFFFFFFF;
        neuShade = dark ? 0xB3000000 : 0x73A0A8B6;
        neuWell = Neu.blend(look.bg, 0xFF000000, dark ? 0.3f : 0.035f);
        neuKnob = dark ? Neu.blend(look.bg, 0xFFFFFFFF, 0.22f) : 0xFFF8F9FB;

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(14 * dp);
        text.setColor(keys.text);
        text.setTypeface(look.nothing ? Nothing.grotesk(c) : look.metro ? Metro.regular() : Typeface.DEFAULT);
        if (look.neu) {
            glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setMaskFilter(new BlurMaskFilter(1.6f * dp, BlurMaskFilter.Blur.NORMAL));
            innerGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
            innerGlow.setStyle(Paint.Style.STROKE);
            innerGlow.setStrokeWidth(2.4f * dp);
            innerGlow.setMaskFilter(new BlurMaskFilter(1.2f * dp, BlurMaskFilter.Blur.NORMAL));
        } else {
            glow = innerGlow = null;
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);   // 줄이 모드 이름과 설명을 읽어 준다
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float frame = look.metro ? 0 : 12 * dp;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(surface);
        c.drawRoundRect(0, 0, w, h, frame, frame, fill);

        // 왼쪽: 키보드 바탕 위의 글자 키 하나 (Neumorphism은 바탕과 화면이 같은 색이라 키만 솟아오른다)
        float pad = 6 * dp;
        float panelR = pad + 32 * dp;
        if (!look.neu) {
            float pr = look.metro ? 0 : 7 * dp;
            fill.setColor(keys.background);
            c.drawRoundRect(pad, pad, panelR, h - pad, pr, pr, fill);
        }
        float kx = 5 * dp, kh = Math.min(h - pad * 2 - 12 * dp, 34 * dp);
        float kl = pad + kx, kr = panelR - kx, kt = (h - kh) / 2f, kb = kt + kh;
        float radius = look.metro ? 0 : Math.max(dp, Math.min((kr - kl) / 2f, keyRadiusDp * kh / REAL_KEY_DP * 1.4f));
        if (glow != null) {
            float o = 1.6f * dp;
            glow.setColor(keys.neuLight);
            c.drawRoundRect(kl - o, kt - o, kr - o, kb - o, radius, radius, glow);
            glow.setColor(keys.neuDark);
            c.drawRoundRect(kl + o, kt + o, kr + o, kb + o, radius, radius, glow);
        }
        fill.setColor(keys.key);
        c.drawRoundRect(kl, kt, kr, kb, radius, radius, fill);
        Paint.FontMetrics fm = text.getFontMetrics();
        c.drawText(label, (kl + kr) / 2f, (kt + kb) / 2f - (fm.ascent + fm.descent) / 2f, text);

        // 오른쪽: 위에 켜진 스위치, 아래에 슬라이더
        float left = panelR + 9 * dp, right = w - pad - 2 * dp;
        float top = h * 0.34f, bottom = h * 0.71f;
        // 스위치는 슬라이더와 가운데를 맞춘다.
        float mid = (left + right) / 2f;
        if (look.metro) {
            metroSwitch(c, mid, top);
            metroSlider(c, left, right, bottom);
        } else if (look.nothing) {
            nothingSwitch(c, mid, top);
            nothingSlider(c, left, right, bottom);
        } else if (look.neu) {
            neuSwitch(c, mid, top);
            neuSlider(c, left, right, bottom);
        } else {
            expressiveSwitch(c, mid, top);
            expressiveSlider(c, left, right, bottom);
        }

        // 테두리: 고른 모드는 굵은 강조색
        float sw = (selected ? 2f : 1f) * dp;
        stroke.setStrokeWidth(sw);
        stroke.setColor(selected ? selectedColor : frameColor);
        float in = sw / 2f, fr = Math.max(0, frame - in);
        c.drawRoundRect(in, in, w - in, h - in, fr, fr, stroke);
    }

    private float s(float dpValue) {
        return dpValue * dp * S;
    }

    // ------------------------------------------------------------------ 기본 (Material 3 Expressive)

    private void expressiveSwitch(Canvas c, float mid, float cy) {
        float sw = s(52), sh = s(32), knob = s(24), l = mid - sw / 2f;
        fill.setColor(look.accent);
        c.drawRoundRect(l, cy - sh / 2f, l + sw, cy + sh / 2f, sh / 2f, sh / 2f, fill);
        float cx = l + sw - sh / 2f;
        fill.setColor(look.onAccent);
        c.drawCircle(cx, cy, knob / 2f, fill);
        float k = knob * 0.5f;
        path.rewind();
        path.moveTo(cx - k * 0.42f, cy + k * 0.02f);
        path.lineTo(cx - k * 0.1f, cy + k * 0.34f);
        path.lineTo(cx + k * 0.44f, cy - k * 0.3f);
        stroke.setStrokeWidth(s(2.2f));
        stroke.setColor(look.accent);
        c.drawPath(path, stroke);
    }

    private void expressiveSlider(Canvas c, float l, float rt, float cy) {
        float th = s(10), hw = s(4), hh = s(28), gap = s(4), inner = s(2), rad = th / 2f;
        float hx = l + (rt - l) * VALUE;
        fill.setColor(look.accent);
        roundBar(c, l, cy - th / 2f, hx - hw / 2f - gap, cy + th / 2f, rad, inner);
        fill.setColor((look.accent & 0x00FFFFFF) | 0x3D000000);
        roundBar(c, hx + hw / 2f + gap, cy - th / 2f, rt, cy + th / 2f, inner, rad);
        fill.setColor(look.accent);
        c.drawRoundRect(hx - hw / 2f, cy - hh / 2f, hx + hw / 2f, cy + hh / 2f, hw / 2f, hw / 2f, fill);
    }

    /** 왼쪽 끝 반지름 lr, 오른쪽 끝 반지름 rr인 막대. */
    private final float[] radii = new float[8];

    private void roundBar(Canvas c, float l, float t, float rt, float b, float lr, float rr) {
        if (rt <= l) return;
        radii[0] = radii[1] = radii[6] = radii[7] = lr;
        radii[2] = radii[3] = radii[4] = radii[5] = rr;
        r.set(l, t, rt, b);
        path.rewind();
        path.addRoundRect(r, radii, Path.Direction.CW);
        c.drawPath(path, fill);
    }

    // ------------------------------------------------------------------ Neumorphism

    private void neuSwitch(Canvas c, float mid, float cy) {
        float sw = s(52), sh = s(32), l = mid - sw / 2f;
        r.set(l, cy - sh / 2f, l + sw, cy + sh / 2f);
        neuInset(c, r, sh / 2f, Neu.blend(neuWell, look.accent, 0.9f));
        float size = sh - s(8);
        neuKnob(c, l + sw - sh / 2f, cy, size / 2f);
    }

    private void neuSlider(Canvas c, float l, float rt, float cy) {
        float th = s(12), knob = s(22), in = s(3);
        l += knob / 2f;
        rt -= knob / 2f;
        r.set(l - th / 2f, cy - th / 2f, rt + th / 2f, cy + th / 2f);
        neuInset(c, r, th / 2f, look.bg);
        float hx = l + (rt - l) * VALUE;
        fill.setColor(look.accent);
        float fh = th - in * 2;
        c.drawRoundRect(l - th / 2f + in, cy - fh / 2f, hx, cy + fh / 2f, fh / 2f, fh / 2f, fill);
        neuKnob(c, hx, cy, knob / 2f);
        fill.setColor(look.accent);
        c.drawCircle(hx, cy, s(3.5f), fill);
    }

    /** 솟아오른 손잡이: 라이트 모드는 흰 그림자와 겹쳐 번지므로 어두운 그림자만 (설정 화면과 같다). */
    private void neuKnob(Canvas c, float cx, float cy, float rad) {
        float o = 1.2f * dp;
        if (look.dark) {
            glow.setColor(neuLight);
            c.drawCircle(cx - o, cy - o, rad, glow);
        }
        glow.setColor(neuShade);
        c.drawCircle(cx + o, cy + o, rad, glow);
        fill.setColor(neuKnob);
        c.drawCircle(cx, cy, rad, fill);
    }

    /** 안으로 들어간 홈: face로 칠하고 안쪽 왼쪽 위에 어두운 그림자, 오른쪽 아래에 밝은 그림자. */
    private void neuInset(Canvas c, RectF f, float rad, int face) {
        fill.setColor(face);
        c.drawRoundRect(f, rad, rad, fill);
        float o = 1.2f * dp;
        c.save();
        path.rewind();
        path.addRoundRect(f, rad, rad, Path.Direction.CW);
        c.clipPath(path);
        innerGlow.setColor(neuShade);
        c.drawRoundRect(f.left + o, f.top + o, f.right + o, f.bottom + o, rad, rad, innerGlow);
        innerGlow.setColor(neuLight);
        c.drawRoundRect(f.left - o, f.top - o, f.right - o, f.bottom - o, rad, rad, innerGlow);
        c.restore();
    }

    // ------------------------------------------------------------------ Metro (Windows Phone 8)

    /** WP의 px를 줄인 그림 크기로. */
    private float wp(float px) {
        return px * Metro.PX * dp * S;
    }

    /**
     * Metro 스위치는 실제로 다른 모드의 스위치보다 훨씬 넓어(89px ≈ 67dp) 그대로 줄이면 그림에서 혼자 커 보인다. 그래서 모양의 비율은
     * 그대로 두고 너비만 다른 모드의 스위치(52dp)에 맞춰 줄인다.
     */
    private static final float METRO_SWITCH = 52f / (89f * Metro.PX);

    private void metroSwitch(Canvas c, float mid, float cy) {
        float k = METRO_SWITCH;
        float sw = wp(89) * k, sh = wp(34) * k, st = Math.max(dp, wp(3) * k), gap = wp(4) * k, thumbW = wp(20) * k,
                thumbH = wp(38) * k, thumbGap = wp(4) * k;
        float l = mid - sw / 2f;
        float t = cy - sh / 2f, b = cy + sh / 2f, rt = l + sw;
        fill.setColor(look.text);
        c.drawRect(l, t, rt, b, fill);
        fill.setColor(look.bg);
        c.drawRect(l + st, t + st, rt - st, b - st, fill);
        float thumbL = rt - thumbW;
        fill.setColor(look.accent);
        c.drawRect(l + st + gap, t + st + gap, thumbL, b - st - gap, fill);
        fill.setColor(look.bg);
        c.drawRect(thumbL - thumbGap, cy - thumbH / 2f, rt + thumbGap, cy + thumbH / 2f, fill);
        fill.setColor(look.text);
        c.drawRect(thumbL, cy - thumbH / 2f, rt, cy + thumbH / 2f, fill);
    }

    private void metroSlider(Canvas c, float l, float rt, float cy) {
        float th = wp(12), hw = wp(12), hh = wp(24);
        float hx = l + (rt - l) * VALUE;
        fill.setColor(look.card);   // 크롬 색
        c.drawRect(l, cy - th / 2f, rt, cy + th / 2f, fill);
        fill.setColor(look.accent);
        c.drawRect(l, cy - th / 2f, hx, cy + th / 2f, fill);
        fill.setColor(look.text);
        c.drawRect(hx - hw / 2f, cy - hh / 2f, hx + hw / 2f, cy + hh / 2f, fill);
    }

    // ------------------------------------------------------------------ Nothing

    private void nothingSwitch(Canvas c, float mid, float cy) {
        float sw = s(48), sh = s(28), l = mid - sw / 2f;
        fill.setColor(look.accent);   // 제목색
        c.drawRoundRect(l, cy - sh / 2f, l + sw, cy + sh / 2f, sh / 2f, sh / 2f, fill);
        fill.setColor(look.onAccent);
        c.drawCircle(l + sw - sh / 2f, cy, sh / 2f - s(4), fill);
    }

    private void nothingSlider(Canvas c, float l, float rt, float cy) {
        float th = s(8), gap = Math.max(dp, s(2)), minSeg = s(3);
        float width = rt - l;
        int n = Math.max(1, Math.min(40, (int) ((width + gap) / (minSeg + gap))));
        float seg = (width - gap * (n - 1)) / n;
        int filled = Math.round(n * VALUE);
        int empty = look.dark ? Nothing.DARK_BORDER : 0xFFE0E0E0;
        for (int i = 0; i < n; i++) {
            float x = l + i * (seg + gap);
            fill.setColor(i < filled ? look.accent : empty);
            c.drawRect(x, cy - th / 2f, x + seg, cy + th / 2f, fill);
        }
        float hx = l + width * VALUE, hw = Math.max(dp, s(2)), hh = s(20), ring = Math.max(dp, s(2));
        fill.setColor(surface);
        c.drawRect(hx - hw / 2f - ring, cy - hh / 2f, hx + hw / 2f + ring, cy + hh / 2f, fill);
        fill.setColor(look.accent);
        c.drawRect(hx - hw / 2f, cy - hh / 2f, hx + hw / 2f, cy + hh / 2f, fill);
    }
}
