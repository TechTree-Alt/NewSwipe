package com.alternative_studios.newswipe.ui;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

/**
 * Neumorphism 모양: 바탕에서 부드럽게 솟아오른 면(왼쪽 위 밝은 그림자, 오른쪽 아래 어두운 그림자)과
 * 누르면 안으로 들어간 면(테두리 안쪽 그림자). 자판 키, 도구 막대 버튼, 클립보드·이모지 창의 버튼이 같이 쓴다.
 *
 * <p>흐린 그림자는 그리기 비싸다. 솟아오른 그림자는 크기마다 한 번만 절반 해상도 비트맵으로 구워 두고(모든 뷰가 함께 쓴다)
 * 다시 그릴 때는 비트맵 하나만 늘려 붙인다. 화면에 나오는 크기는 몇 가지뿐이라 비트맵 몇 장(한 장에 수십 KB)이면 된다.
 * 흐림을 그때그때 그리는 것은 눌린 것(보통 한두 개)뿐이다. 모두 메인 스레드에서만 부른다.
 */
public final class Neu {
    private Neu() {
    }

    private static final int CACHE = 24;
    private static final int FIELDS = 6;
    private static final float SCALE = 0.5f;
    private static final Bitmap[] bitmaps = new Bitmap[CACHE];
    private static final int[] keys = new int[CACHE * FIELDS];
    private static int next;
    private static final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final Paint insetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path path = new Path();
    private static final RectF rect = new RectF();

    static {
        insetPaint.setStyle(Paint.Style.STROKE);
    }

    private static final int SHADERS = 24;   // 키·칩 크기 × 흰색·회색. 모자라면 그릴 때마다 새로 만들게 되므로 넉넉히
    private static final LinearGradient[] shaders = new LinearGradient[SHADERS];
    private static final int[] shaderKeys = new int[SHADERS * 5];
    private static int nextShader;

    /**
     * 면의 한 변이 이 길이(dp)를 넘으면 긴 항목이다 (키는 44~61dp, 편집 칩은 약 91dp, 스페이스바·클립보드 카드는 약 190dp).
     */
    private static final float LONG_DP = 72f;

    /** 라이트 모드 흰색 긴 항목의 윗변·왼쪽 변 안쪽 띠 폭 (dp). */
    private static final int LIGHT_WHITE_EDGE_DP = 13;

    /**
     * 솟아오른 면. 글자 키 같은 보통 크기의 면은 왼쪽 위에서 오른쪽 아래로 가는 대각선 그라데이션이라 살짝 오목하게 들어간
     * 느낌이 든다 (면의 왼쪽 위가 밝은 그림자보다 어두워져 윤곽이 번지지 않는다).
     * <ul>
     *   <li>글자 키: 왼쪽 위 바탕색 → 오른쪽 아래 키 색</li>
     *   <li>기능키(회색): 왼쪽 위 기능키 색보다 조금 어둡게 → 오른쪽 아래 기능키 색 (모드마다 정한 값)</li>
     * </ul>
     * 그라데이션 길이가 면 크기에 비례해서 긴 항목에서는 그라데이션이 넓게 늘어나 어색하므로, 라이트·다크 모드 모두 긴 항목(스페이스바, 칩,
     * 클립보드 카드 등)은 면을 한 가지 색으로 두고 윗변·왼쪽 변 안쪽 {@link KeyboardTheme#neuEdgeDp}dp 폭에만 그라데이션의
     * 왼쪽 위 색을 옅게 깐다 ({@link #drawEdgeShade}). 띠 폭은 크기와 상관없다. 강조색 키의 면은 한 가지 색이다.
     */
    public static void drawFace(Canvas c, RectF r, float radius, int face, KeyboardTheme t, Paint fill) {
        if (face != t.key && face != t.functionKey) {
            fill.setColor(face);
            c.drawRoundRect(r, radius, radius, fill);
            return;
        }
        int w = Math.max(1, Math.round(r.width())), h = Math.max(1, Math.round(r.height()));
        int start, end;
        float endAt;
        if (face == t.key) {
            start = blend(t.background, face, t.tune(KeyboardTheme.T_KEY_START));
            end = face;
            endAt = t.tune(KeyboardTheme.T_KEY_END);
        } else {
            // 회색 면: 면 색을 밝은 쪽(+, t.lift)이나 검정 쪽(-)으로 옮긴 뒤, 왼쪽 위는 검정 쪽으로, 오른쪽 아래는 밝은 쪽으로 조금 옮긴다.
            // 밝은 쪽을 바탕색으로 두면 다크 모드(바탕색이 면보다 어두워서)에서 '밝게'가 어두워진다.
            float shift = t.tune(KeyboardTheme.T_FN_SHIFT);
            int base = shift >= 0 ? blend(face, t.lift, shift) : blend(face, 0xFF000000, -shift);
            start = blend(base, 0xFF000000, t.tune(KeyboardTheme.T_FN_START));
            end = blend(base, t.lift, t.tune(KeyboardTheme.T_FN_END_TINT));
            endAt = t.tune(KeyboardTheme.T_FN_END);
        }
        float density = android.content.res.Resources.getSystem().getDisplayMetrics().density;
        if (isLong(r.width(), r.height())) {
            fill.setColor(end);
            c.drawRoundRect(r, radius, radius, fill);
            // 라이트 모드의 흰색(글자 키 색) 긴 항목은 띠 폭이 따로 정해져 있다. 나머지는 슬라이더 값이다.
            drawEdgeShade(c, r, radius, start, !t.dark && face == t.key ? LIGHT_WHITE_EDGE_DP : t.neuEdgeDp, fill);
            return;
        }
        fill.setColor(0xFF000000);
        fill.setShader(concave(w, h, start, end, endAt));
        c.save();
        c.translate(r.left, r.top);
        c.drawRoundRect(0, 0, r.width(), r.height(), radius, radius, fill);
        c.restore();
        fill.setShader(null);
    }

    /** 띠의 맨 가장자리에서 시작 색이 깔리는 정도. 두 띠가 겹치는 왼쪽 위 모서리는 더 진하다. */
    private static final float EDGE_ALPHA = 0.85f;
    /** 띠 그라데이션 캐시: 면 색(흰색·회색)마다 한 쌍, 폭이 바뀌면 다시 만든다. */
    private static final int EDGE_CACHE = 4;
    private static final LinearGradient[] edgeTops = new LinearGradient[EDGE_CACHE];
    private static final LinearGradient[] edgeLefts = new LinearGradient[EDGE_CACHE];
    private static final int[] edgeColors = new int[EDGE_CACHE], edgePxs = new int[EDGE_CACHE];
    private static int nextEdge;

    /**
     * 면 위에 윗변·왼쪽 변 안쪽으로 color가 점점 옅어지는 띠 두 개를 덮는다 (바깥에서 안으로 제곱으로 옅어진다).
     * 띠는 면 전체를 덮는 둥근 사각형에 그라데이션을 입혀 그리므로 모서리가 매끈하고 면 크기와 상관없다.
     * 그라데이션은 면의 왼쪽 위를 원점으로 한 같은 두 개를 같은 색의 면이 함께 쓴다.
     */
    private static void drawEdgeShade(Canvas c, RectF r, float radius, int color, int edgeDp, Paint fill) {
        int px = Math.round(edgeDp * android.content.res.Resources.getSystem().getDisplayMetrics().density);
        if (px <= 0) return;
        int i = 0;
        while (i < EDGE_CACHE && !(edgeTops[i] != null && edgeColors[i] == color && edgePxs[i] == px)) i++;
        if (i == EDGE_CACHE) {
            i = nextEdge;
            nextEdge = (nextEdge + 1) % EDGE_CACHE;
            int[] colors = new int[5];
            float[] pos = {0f, 0.25f, 0.5f, 0.75f, 1f};
            for (int k = 0; k < 5; k++) {
                float a = EDGE_ALPHA * (1 - pos[k]) * (1 - pos[k]);
                colors[k] = (Math.round(a * 255) << 24) | (color & 0xFFFFFF);
            }
            edgeTops[i] = new LinearGradient(0, 0, 0, px, colors, pos, Shader.TileMode.CLAMP);
            edgeLefts[i] = new LinearGradient(0, 0, px, 0, colors, pos, Shader.TileMode.CLAMP);
            edgeColors[i] = color;
            edgePxs[i] = px;
        }
        c.save();
        c.translate(r.left, r.top);
        fill.setColor(0xFF000000);
        fill.setShader(edgeTops[i]);
        c.drawRoundRect(0, 0, r.width(), r.height(), radius, radius, fill);
        fill.setShader(edgeLefts[i]);
        c.drawRoundRect(0, 0, r.width(), r.height(), radius, radius, fill);
        c.restore();
        fill.setShader(null);
    }

    /** 파인 가장자리 띠의 셰이더 캐시 (조이스틱 자리 하나에 하나: 보통 한두 개). */
    private static final int NOTCH_CACHE = 4;
    private static final Shader[] notchShaders = new Shader[NOTCH_CACHE];
    private static final int[] notchKeys = new int[NOTCH_CACHE * 5];
    private static int nextNotch;

    /**
     * 흰색(글자 키 색) 긴 면이 원 (cx, cy, holeR)에 둥글게 파였을 때, 파인 가장자리 안쪽에도 긴 면의 변 띠
     * ({@link #drawEdgeShade})와 같은 띠를 붙인다. 면을 그린 뒤 같은 자리(r, radius)에 부른다. 파인 자리는 부르는 쪽이 오려 둔다.
     * 띠의 진하기는 가장자리가 향하는 쪽을 따른다: 윗변·왼쪽 변처럼 위나 왼쪽을 향하면 진하고, 아래·오른쪽을 향하면 없다 (그 사이는 부드럽게).
     * 그 밖의 면(짧은 면, 회색·강조색 면)에는 아무것도 하지 않는다.
     */
    public static void drawNotchEdgeShade(Canvas c, RectF r, float radius, int face, KeyboardTheme t,
                                          float cx, float cy, float holeR, Paint fill) {
        if (face != t.key || !isLong(r.width(), r.height())) return;
        int color = blend(t.background, face, t.tune(KeyboardTheme.T_KEY_START));   // drawFace의 긴 흰색 면과 같은 색
        int edgeDp = !t.dark ? LIGHT_WHITE_EDGE_DP : t.neuEdgeDp;
        int px = Math.round(edgeDp * android.content.res.Resources.getSystem().getDisplayMetrics().density);
        if (px <= 0 || holeR <= 0) return;
        int qx = Math.round(cx * 4), qy = Math.round(cy * 4), qr = Math.round(holeR * 4);
        int i = 0;
        while (i < NOTCH_CACHE && !(notchShaders[i] != null && notchKeys[i * 5] == qx && notchKeys[i * 5 + 1] == qy
                && notchKeys[i * 5 + 2] == qr && notchKeys[i * 5 + 3] == px && notchKeys[i * 5 + 4] == color)) i++;
        if (i == NOTCH_CACHE) {
            i = nextNotch;
            nextNotch = (nextNotch + 1) % NOTCH_CACHE;
            // 원 둘레에서 바깥(면 안쪽)으로 px만큼 옅어지는 띠: drawEdgeShade와 같은 다섯 단계.
            float outer = holeR + px, inner = holeR / outer;
            int[] colors = new int[6];
            float[] pos = new float[6];
            colors[0] = (Math.round(EDGE_ALPHA * 255) << 24) | (color & 0xFFFFFF);
            pos[0] = 0f;
            for (int k = 0; k < 5; k++) {
                float f = k / 4f, a = EDGE_ALPHA * (1 - f) * (1 - f);
                colors[k + 1] = (Math.round(a * 255) << 24) | (color & 0xFFFFFF);
                pos[k + 1] = inner + (1 - inner) * f;
            }
            Shader band = new android.graphics.RadialGradient(cx, cy, outer, colors, pos, Shader.TileMode.CLAMP);
            // 가장자리가 향하는 쪽: 원 중심에서 본 각도 θ의 점에서 면의 바깥쪽(원 중심 쪽)은 -(cosθ, sinθ)이다.
            // 위(0, -1)·왼쪽(-1, 0)을 향하는 정도 max(0, cosθ, sinθ)를 진하기로 한다 (θ는 화면에서 시계 방향).
            int steps = 32;
            int[] weights = new int[steps + 1];
            for (int k = 0; k <= steps; k++) {
                double th = 2 * Math.PI * k / steps;
                float w = (float) Math.max(0, Math.max(Math.cos(th), Math.sin(th)));
                weights[k] = Math.round(w * 255) << 24;
            }
            Shader facing = new android.graphics.SweepGradient(cx, cy, weights, null);
            notchShaders[i] = new android.graphics.ComposeShader(band, facing, android.graphics.PorterDuff.Mode.DST_IN);
            notchKeys[i * 5] = qx;
            notchKeys[i * 5 + 1] = qy;
            notchKeys[i * 5 + 2] = qr;
            notchKeys[i * 5 + 3] = px;
            notchKeys[i * 5 + 4] = color;
        }
        fill.setColor(0xFF000000);
        fill.setShader(notchShaders[i]);
        c.drawRoundRect(r, radius, radius, fill);
        fill.setShader(null);
    }

    /**
     * w×h 면의 왼쪽 위(dark)에서 오른쪽 아래(lit)로 가는 그라데이션. 대각선의 end 지점에서 lit이 되고 그 뒤는 lit이다.
     * 크기·색마다 한 번만 만든다.
     */
    private static LinearGradient concave(int w, int h, int dark, int lit, float end) {
        int e = Math.round(end * 100);
        for (int i = 0; i < SHADERS; i++) {
            int k = i * 5;
            if (shaders[i] != null && shaderKeys[k] == w && shaderKeys[k + 1] == h && shaderKeys[k + 2] == dark
                    && shaderKeys[k + 3] == lit && shaderKeys[k + 4] == e) {
                return shaders[i];
            }
        }
        int i = nextShader;
        nextShader = (nextShader + 1) % SHADERS;
        shaders[i] = new LinearGradient(0, 0, w * end, h * end, dark, lit, Shader.TileMode.CLAMP);
        int k = i * 5;
        shaderKeys[k] = w;
        shaderKeys[k + 1] = h;
        shaderKeys[k + 2] = dark;
        shaderKeys[k + 3] = lit;
        shaderKeys[k + 4] = e;
        return shaders[i];
    }

    /**
     * 솟아오른 면의 밝은 그림자 색. 흰색(글자) 키·회색 키·강조색 키가 따로 정한다 (KeyboardTheme.neuShadow).
     * 다크 모드의 강조색 면은 아주 밝아서 같은 값이면 그림자가 면에 눌려 작아 보이므로 두 배쯤 진하다.
     */
    public static int raisedLight(KeyboardTheme t, int face, float w, float h) {
        if (face == t.accent) return t.neuLightAccent;
        int light = face == t.functionKey ? t.neuLightFunction : t.neuLight;
        if (face != t.key || !isLong(w, h)) return light;
        // 긴 흰색 항목(회색 면은 제외)의 밝은 그림자 강도 (원래 값에 대한 %)
        int alpha = Math.min(255, Math.round((light >>> 24) * t.neuLongLight / 100f));
        return alpha << 24 | (light & 0xFFFFFF);
    }

    /** 면의 한 변(px)이 {@link #LONG_DP}를 넘으면 긴 항목이다. */
    private static boolean isLong(float w, float h) {
        return Math.max(w, h) > LONG_DP * android.content.res.Resources.getSystem().getDisplayMetrics().density;
    }

    /**
     * 눌려 들어간 면의 안쪽 밝은 그림자(오른쪽·아래 가장자리). 강조색 면은 채도가 높아 순백색 그림자가 하얀 띠로
     * 보이므로 따로 정한다 (KeyboardTheme.neuPressedAccent). 다른 면은 밝은 그림자 그대로다.
     */
    public static int pressedLight(KeyboardTheme t, int face) {
        return face == t.accent ? t.neuPressedAccent : t.neuLight;
    }

    /** 눌려 들어간 면의 안쪽 어두운 그림자(왼쪽·위 가장자리). 강조색 면은 따로 정한다 (KeyboardTheme.neuPressedAccentDark). */
    public static int pressedDark(KeyboardTheme t, int face) {
        return face == t.accent ? t.neuPressedAccentDark : t.neuDark;
    }

    /**
     * 솟아오른 면의 어두운 그림자 색. 흰색(글자) 키·회색 키·강조색 키가 따로 정한다 (KeyboardTheme.neuShadow).
     * 라이트 모드의 회색 면은 면 색이 보통 그림자와 거의 같아 면이 그림자로 번져 보이므로 흰색 키보다 진하다.
     */
    public static int darkShadow(KeyboardTheme t, int face) {
        if (face == t.accent) return t.neuDarkAccent;
        return face == t.functionKey ? t.neuDarkFunction : t.neuDark;
    }

    /**
     * 솟아오른 면의 그림자 흐림. 회색 면은 진한 그림자를 쓰므로, 흐림까지 같으면 가려지지 않는 아래쪽(맨 아래 줄·도구 막대)에서
     * 그림자가 넓게 고여 오른쪽보다 크고 진해 보인다. 그래서 회색 면의 그림자는 덜 번지게(60%) 해 면에 붙어 보이게 한다.
     */
    public static float shadowBlur(KeyboardTheme t, int face, float blur) {
        return face == t.functionKey && !t.dark ? blur * 0.6f : blur;
    }

    /** 그림자가 면 밖으로 번지는 너비: 이만큼 둘레를 비워 두면 그림자가 잘리지 않는다. */
    public static float spread(float offset, float blur) {
        return offset + blur * 2;
    }

    /**
     * 솟아오른 면의 그림자를 (l, t, r, b) 면 둘레에 그린다. 면은 그리지 않는다 (그림자를 모두 깐 뒤 면을 그려야
     * 이웃의 그림자가 면을 덮지 않는다).
     */
    public static void drawRaised(Canvas c, float l, float t, float r, float b, float radius,
                                  float offset, float blur, int light, int dark) {
        int w = Math.round(r - l), h = Math.round(b - t);
        if (w <= 0 || h <= 0) return;
        Bitmap bm = shadow(w, h, radius, offset, blur, light, dark);
        float pad = spread(offset, blur);
        rect.set(l - pad, t - pad, r + pad, b + pad);
        c.drawBitmap(bm, null, rect, bitmapPaint);
    }

    /**
     * 네모가 아닌 모양 shape(면의 왼쪽 위가 (0, 0), 크기 w×h)의 솟아오른 그림자를 구워 돌려준다. 캐시하지 않으므로 부르는 쪽이
     * 들고 있다가 {@link #drawShadowBitmap}으로 그린다 (조이스틱에 둥글게 파인 키처럼 모양이 키마다 다른 것).
     */
    public static Bitmap bakeShadow(Path shape, int w, int h, float offset, float blur, int light, int dark) {
        float s = SCALE, o = offset * s, bl = blur * s, pad = spread(offset, blur) * s;
        Bitmap bm = Bitmap.createBitmap((int) Math.ceil(w * s + pad * 2), (int) Math.ceil(h * s + pad * 2),
                Bitmap.Config.ARGB_8888);
        Canvas bc = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (bl > 0) p.setMaskFilter(new BlurMaskFilter(bl, BlurMaskFilter.Blur.NORMAL));
        // 흐림 반지름이 캔버스 배율을 따르는지에 기대지 않도록, 캔버스 대신 모양을 줄여 옮긴다 (shadow()와 같은 크기의 흐림).
        Path scaled = new Path();
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(s, s);
        m.postTranslate(pad - o, pad - o);
        shape.transform(m, scaled);
        p.setColor(light);   // 빛은 왼쪽 위에서: 왼쪽 위로 밝은 그림자, 오른쪽 아래로 어두운 그림자
        bc.drawPath(scaled, p);
        scaled.offset(o * 2, o * 2);
        p.setColor(dark);
        bc.drawPath(scaled, p);
        return bm;
    }

    /** {@link #bakeShadow}로 구운 그림자를 (l, t, r, b) 면 둘레에 그린다. */
    public static void drawShadowBitmap(Canvas c, Bitmap bm, float l, float t, float r, float b, float offset, float blur) {
        float pad = spread(offset, blur);
        rect.set(l - pad, t - pad, r + pad, b + pad);
        c.drawBitmap(bm, null, rect, bitmapPaint);
    }

    private static Bitmap shadow(int w, int h, float radius, float offset, float blur, int light, int dark) {
        int rq = Math.round(radius * 4), oq = Math.round(offset * 16) << 16 | Math.round(blur * 16);
        for (int i = 0; i < CACHE; i++) {
            int k = i * FIELDS;
            if (bitmaps[i] != null && keys[k] == w && keys[k + 1] == h && keys[k + 2] == rq && keys[k + 3] == oq
                    && keys[k + 4] == light && keys[k + 5] == dark) {
                return bitmaps[i];
            }
        }
        float s = SCALE, o = offset * s, bl = blur * s, pad = spread(offset, blur) * s, rr = radius * s;
        Bitmap bm = Bitmap.createBitmap((int) Math.ceil(w * s + pad * 2), (int) Math.ceil(h * s + pad * 2),
                Bitmap.Config.ARGB_8888);
        Canvas bc = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (bl > 0) p.setMaskFilter(new BlurMaskFilter(bl, BlurMaskFilter.Blur.NORMAL));
        // 빛은 왼쪽 위에서: 왼쪽 위로 밝은 그림자, 오른쪽 아래로 어두운 그림자.
        p.setColor(light);
        bc.drawRoundRect(pad - o, pad - o, pad - o + w * s, pad - o + h * s, rr, rr, p);
        p.setColor(dark);
        bc.drawRoundRect(pad + o, pad + o, pad + o + w * s, pad + o + h * s, rr, rr, p);
        int i = next;
        next = (next + 1) % CACHE;
        int k = i * FIELDS;
        bitmaps[i] = bm;
        keys[k] = w;
        keys[k + 1] = h;
        keys[k + 2] = rq;
        keys[k + 3] = oq;
        keys[k + 4] = light;
        keys[k + 5] = dark;
        return bm;
    }

    /**
     * 구워 둔 그림자 비트맵과 그라데이션을 놓아 준다 (키보드를 한동안 내려 두었거나 메모리가 부족할 때).
     * 다음에 그릴 때 필요한 크기만 다시 굽는다. 화면이 아직 그 비트맵을 쓰고 있을 수 있으므로 recycle()은 하지 않고
     * 참조만 끊는다. 메인 스레드에서만 부른다.
     */
    public static void trimCache() {
        java.util.Arrays.fill(bitmaps, null);
        java.util.Arrays.fill(keys, 0);
        next = 0;
        java.util.Arrays.fill(shaders, null);
        java.util.Arrays.fill(shaderKeys, 0);
        nextShader = 0;
        java.util.Arrays.fill(edgeTops, null);
        java.util.Arrays.fill(edgeLefts, null);
        java.util.Arrays.fill(edgeColors, 0);
        java.util.Arrays.fill(edgePxs, 0);
        nextEdge = 0;
        java.util.Arrays.fill(notchShaders, null);
        java.util.Arrays.fill(notchKeys, 0);
        nextNotch = 0;
    }

    /** 눌린 면: face로 칠하고 테두리 안쪽에 그림자를 넣어 오목하게 들어간 모양을 만든다. */
    public static void drawInset(Canvas c, RectF r, float radius, float offset, float blur, int face, int light, int dark,
                                 Paint fill) {
        fill.setColor(face);
        c.drawRoundRect(r, radius, radius, fill);
        if (insetPaint.getStrokeWidth() != blur * 2) {   // 흐림 필터는 크기가 바뀔 때만 새로 만든다
            insetPaint.setMaskFilter(blur > 0 ? new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) : null);
            insetPaint.setStrokeWidth(blur * 2);
        }
        path.reset();
        path.addRoundRect(r, radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(path);
        // 테두리 바깥을 감싸는 굵은 선을 비켜 그리면, 선의 흐린 안쪽 가장자리만 면 안으로 들어와 안쪽 그림자가 된다.
        insetPaint.setColor(dark);
        rect.set(r);
        rect.offset(offset, offset);
        rect.inset(-blur, -blur);
        c.drawRoundRect(rect, radius + blur, radius + blur, insetPaint);
        insetPaint.setColor(light);
        rect.offset(-offset * 2, -offset * 2);
        c.drawRoundRect(rect, radius + blur, radius + blur, insetPaint);
        c.restore();
    }

    /**
     * Neumorphism 모드면 v의 바탕을 fill 색 면으로, 내 테마면 키와 같은 모양의 면으로 바꾼다 (그 밖에는 그대로 둔다).
     * 도구 막대 자리의 칩(복사한 내용, 선택 편집, 번역, 검색창, 취소·확인 등)이 함께 쓴다.
     */
    public static void apply(View v, KeyboardTheme t, int fill, float radius) {
        apply(v, t, fill, radius, 0, 0);
    }

    /**
     * insetH·insetV: 면을 뷰 가장자리에서 들여 그리는 거리. 면은 원래 바탕과 같은 크기이고 그림자만 뷰 밖으로 번지므로,
     * 그림자가 잘리지 않게 붙은 뒤 부모 두 단계의 자식 자르기를 끈다.
     */
    public static void apply(View v, KeyboardTheme t, int fill, float radius, int insetH, int insetV) {
        if (t.custom != null) {
            // 내 테마: 칩도 키와 같은 형태·채우기·테두리·곡률·그림자 (그림자가 잘리지 않게 부모의 자르기를 끈다)
            boolean own = fill == t.accent;   // 강조색 칩(확인 버튼 등)은 배경 없는 테마에서도 면을 칠한다
            // 밑줄 형태: 키보드처럼 막대는 칩 글자 색 (강조색 칩은 강조색 막대). 테두리는 칩 면이 속한 영역의 테두리.
            int border = own || fill == t.functionKey ? t.functionBorder : fill == t.toolbar ? t.toolbarBorder : t.border;
            v.setBackground(KeyFaceDrawable.background(t, fill, own, Ui.tint(t.text), insetH, insetV,
                    v.getResources().getDisplayMetrics().density, false, own ? 0 : fill == t.functionKey ? t.functionText : t.text,
                    border));
            if (t.custom.shape == com.alternative_studios.newswipe.keyboard.KeyShape.KEYCAP) KeyFaceDrawable.liftContent(v);
            unclipParents(v);
            return;
        }
        if (!t.neu) return;
        v.setBackground(new Chip(t, fill, radius, insetH, insetV));
        unclipParents(v);
    }

    /** v의 그림자가 뷰 밖으로 번져도 잘리지 않도록 바로 위 부모(버튼이 놓인 줄)의 자식 자르기를 끈다 (붙어 있지 않으면 붙을 때). */
    public static void unclipParents(View v) {
        if (v.getParent() != null) {
            unclip(v);
            return;
        }
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View view) {
                view.removeOnAttachStateChangeListener(this);
                unclip(view);
            }

            @Override
            public void onViewDetachedFromWindow(View view) {
            }
        });
    }

    /**
     * 바로 위 부모만 끈다. 그림자를 쓰는 버튼은 모두 제 줄 안에 그림자가 들어갈 여유가 있다. 그 위(클립보드·이모지 창 전체)까지
     * 끄면 창이 스크롤 목록·넘기는 격자를 제 영역으로 잘라 주지 않아, 스크롤한 항목이 머리 줄 위로 그려진다.
     */
    private static void unclip(View v) {
        android.view.ViewParent p = v.getParent();
        if (!(p instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) p;
        // 스크롤하는 틀이나 그것을 담은 줄은 자르기를 끄면 스크롤한 내용이 틀 밖까지 그려지므로 건드리지 않는다.
        if (scrolls(g)) return;
        for (int i = 0; i < g.getChildCount(); i++) if (scrolls(g.getChildAt(i))) return;
        g.setClipChildren(false);
    }

    private static boolean scrolls(View v) {
        return v instanceof android.widget.ScrollView || v instanceof android.widget.HorizontalScrollView
                || v instanceof android.widget.AbsListView;
    }

    /** 늘 안으로 들어가 있는 바탕 (고른 탭처럼 '켜진' 것을 나타낸다). */
    public static Drawable sunken(View v, KeyboardTheme t, int fill, float radius) {
        unclipParents(v);
        Chip c = new Chip(t, fill, radius, 0, 0);
        c.sunken = true;
        return c;
    }

    /** 버튼·칩 바탕: 평소에는 솟아오르고, 누르고 있는 동안 안으로 들어간다. */
    public static final class Chip extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF face = new RectF();
        private final KeyboardTheme theme;
        private final int color, pressedColor, light, dark;
        private final float radius, offset, blur;
        private final int insetH, insetV;
        private boolean pressed, sunken;

        Chip(KeyboardTheme t, int color, float radius, int insetH, int insetV) {
            boolean accent = color == t.accent;
            theme = t;
            this.color = color;
            pressedColor = accent ? blend(t.accent, t.text, 0.12f) : t.keyPressed;
            light = pressedLight(t, color);
            dark = darkShadow(t, color);
            this.radius = radius;
            this.insetH = insetH;
            this.insetV = insetV;
            float density = android.content.res.Resources.getSystem().getDisplayMetrics().density;
            offset = 1.5f * density;
            blur = 2f * density;
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            face.set(b.left + insetH, b.top + insetV, b.right - insetH, b.bottom - insetV);
            if (face.width() <= 0 || face.height() <= 0) return;
            float r = Math.min(radius, Math.min(face.width(), face.height()) / 2);
            if (pressed || sunken) {
                drawInset(c, face, r, offset, blur, sunken ? color : pressedColor, light, pressedDark(theme, color), fill);
            } else {
                drawRaised(c, face.left, face.top, face.right, face.bottom, r, offset, shadowBlur(theme, color, blur),
                        raisedLight(theme, color, face.width(), face.height()), dark);
                drawFace(c, face, r, color, theme, fill);
            }
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean p = false;
            for (int s : state) if (s == android.R.attr.state_pressed) p = true;
            if (p == pressed) return false;
            pressed = p;
            invalidateSelf();
            return true;
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    public static int blend(int a, int b, float t) {
        return blendRaw(a, b, t);
    }

    private static int blendRaw(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8)
                | (int) (ab + (bb - ab) * t);
    }
}
