package com.alternative_studios.newswipe.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.KeyShape;
import com.alternative_studios.newswipe.keyboard.KeyShapePath;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

/**
 * 내 테마의 키 면 하나: 키와 같은 형태·채우기·테두리·곡률·그림자. 도구 막대 버튼과 칩(복사한 내용, 선택 편집, 번역, 검색창 등)의
 * 바탕으로 써서 키와 같은 모양이 된다 ({@link #background}, {@link IconButton#setToolbarStyle}, {@link Neu#apply}).
 * mask면 물결이 퍼질 자리(같은 모양, 꽉 찬 흰색)만 그린다.
 *
 * <p>키캡이면 키 글자처럼 버튼 안의 아이콘·글자도 윗면 가운데로 조금 올린다 ({@link #lift}, {@link #liftContent}).
 */
final class KeyFaceDrawable extends Drawable {
    /** {@link #liftContent}가 뷰에 남기는 표시 (맞추는 일). */
    private static final int R_LIFT = com.alternative_studios.newswipe.R.id.key_face_lift;
    private final CustomTheme t;
    private final int color;
    private final boolean forceFill, mask;
    private final float density;
    /** {@link #background}가 둔 여백 (뷰 가장자리에서 면까지, px): 뷰 크기만으로 키캡 윗면을 셀 때. */
    private int insetH, insetV;
    /** 밑줄 형태에서 막대를 그리지 않는다 (도구 막대 버튼: 아이콘만, 누르면 물결). */
    private boolean noLine;
    /** 밑줄 형태의 막대 색 (0이면 면 색): 키보드의 밑줄처럼 칩의 글자 색을 따른다. */
    private int lineColor;
    /** 테두리 색 (영역마다 다르다: 도구 막대 버튼은 도구 막대 버튼 테두리). */
    private int borderColor;
    /** 눌린 동안 (키캡은 윗면이 눌려 들어간다). */
    private boolean pressed;
    /** 눌림이 바뀔 때 (글자를 스스로 그리지 않는 칩이 글자 자리를 다시 맞춘다). */
    private Runnable onPressChange;
    private Paint sunkPaint;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    /** {@link #setAlpha} (그릴 때 색을 매번 다시 정하므로 Paint가 아니라 여기에 둔다). */
    private int alpha = 255;

    /**
     * @param theme     그릴 모드의 키보드 색 (custom이 있어야 한다)
     * @param color     면 색
     * @param forceFill 키 배경을 칠하지 않는 테마여도 면을 칠할지 (고정한 핀처럼 따로 칠한 버튼)
     */
    KeyFaceDrawable(KeyboardTheme theme, int color, boolean forceFill, boolean mask, float density) {
        this.t = theme.custom;
        this.color = color;
        this.forceFill = forceFill;
        this.mask = mask;
        this.density = density;
        this.borderColor = t.borderColor;
    }

    /**
     * 키 면 바탕. 누르면 pressColor 물결이 같은 모양 안에서 퍼지고, 키캡은 물결 대신 키처럼 윗면이 눌려 들어간다 (음각).
     * @param forceFill 키 배경을 칠하지 않는 테마여도 면을 칠할지 (따로 칠한 버튼)
     */
    static Drawable background(KeyboardTheme theme, int fill, boolean forceFill, int pressColor, int insetH, int insetV,
                               float density) {
        return background(theme, fill, forceFill, pressColor, insetH, insetV, density, false);
    }

    /** noLine: 밑줄 형태에서 막대 없이 (도구 막대 버튼). */
    static Drawable background(KeyboardTheme theme, int fill, boolean forceFill, int pressColor, int insetH, int insetV,
                               float density, boolean noLine) {
        return background(theme, fill, forceFill, pressColor, insetH, insetV, density, noLine, 0);
    }

    /** lineColor: 밑줄 형태의 막대 색 (0이면 면 색). */
    static Drawable background(KeyboardTheme theme, int fill, boolean forceFill, int pressColor, int insetH, int insetV,
                               float density, boolean noLine, int lineColor) {
        return background(theme, fill, forceFill, pressColor, insetH, insetV, density, noLine, lineColor, theme.border);
    }

    /** borderColor: 테두리 색 (그 버튼이 속한 영역의 테두리). */
    static Drawable background(KeyboardTheme theme, int fill, boolean forceFill, int pressColor, int insetH, int insetV,
                               float density, boolean noLine, int lineColor, int borderColor) {
        KeyFaceDrawable face = new KeyFaceDrawable(theme, fill, forceFill, false, density);
        face.insetH = insetH;
        face.insetV = insetV;
        face.noLine = noLine;
        face.lineColor = lineColor;
        face.borderColor = borderColor;
        InsetDrawable content = new InsetDrawable(face, insetH, insetV, insetH, insetV);
        if (theme.custom.shape == KeyShape.KEYCAP) return content;
        InsetDrawable mask = new InsetDrawable(new KeyFaceDrawable(theme, fill, true, true, density),
                insetH, insetV, insetH, insetV);
        return new RippleDrawable(ColorStateList.valueOf(pressColor), content, mask);
    }

    private static KeyFaceDrawable of(View v) {
        Drawable d = v.getBackground();
        if (d instanceof RippleDrawable && ((RippleDrawable) d).getNumberOfLayers() > 0) d = ((RippleDrawable) d).getDrawable(0);
        if (d instanceof InsetDrawable) d = ((InsetDrawable) d).getDrawable();
        return d instanceof KeyFaceDrawable ? (KeyFaceDrawable) d : null;
    }

    /**
     * 키캡 면이면 안의 아이콘·글자를 올릴 만큼 (px, 눌린 동안은 내려앉은 윗면 가운데로 조금 내린 음수), 아니면 0.
     * 바탕이 {@link #background}로 만든 것일 때만 센다. 그리기 전에도 셀 수 있게 면 크기는 뷰 크기에서 여백을 빼서 센다.
     */
    static float lift(View v) {
        KeyFaceDrawable f = of(v);
        if (f == null || f.t.shape != KeyShape.KEYCAP) return 0f;
        if (f.pressed) return -0.5f * f.density;
        float w = v.getWidth() - 2f * f.insetH, h = v.getHeight() - 2f * f.insetV;
        if (w <= 0 || h <= 0) return 0f;
        return KeyShape.keycapLift(w, h);
    }

    /**
     * 글자를 스스로 그리지 않는 칩(TextView, 검색창 줄 등)의 안쪽을 키캡 윗면 가운데로 올린다: 위아래 여백을 올릴 만큼 옮긴다.
     * 크기가 바뀌거나 눌릴 때마다 다시 맞춘다. 같은 뷰에 다시 불러도 (바탕을 새로 입혀도) 맞추는 일은 하나만 둔다.
     */
    static void liftContent(View v) {
        if (!(v instanceof TextView) && !(v instanceof ViewGroup)) return;
        Object tag = v.getTag(R_LIFT);
        if (tag instanceof Runnable) {
            // 이미 맞추고 있다: 새 바탕에 눌림 알림만 잇고 다시 맞춘다 (리스너를 겹쳐 달거나 옮긴 여백을 원래 여백으로 잡지 않게)
            KeyFaceDrawable f = of(v);
            if (f != null) f.onPressChange = (Runnable) tag;
            ((Runnable) tag).run();
            return;
        }
        final int baseTop = v.getPaddingTop(), baseBottom = v.getPaddingBottom();
        Runnable fit = () -> {
            int shift = Math.round(2 * lift(v));
            int top = baseTop + Math.max(0, -shift), bottom = baseBottom + Math.max(0, shift);
            if (v.getPaddingTop() != top || v.getPaddingBottom() != bottom) {
                v.setPadding(v.getPaddingLeft(), top, v.getPaddingRight(), bottom);
            }
        };
        v.setTag(R_LIFT, fit);
        KeyFaceDrawable f = of(v);
        if (f != null) f.onPressChange = fit;
        // 레이아웃 중에 여백을 바꾸면 그 레이아웃 요청이 버려진다 (View.layout이 끝에서 지운다): 레이아웃이 끝난 뒤에 맞춘다.
        v.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) view.post(fit);
        });
        fit.run();
    }

    @Override
    public boolean isStateful() {
        return t.shape == KeyShape.KEYCAP && !mask;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean p = false;
        for (int s : state) if (s == android.R.attr.state_pressed) p = true;
        if (p == pressed) return false;
        pressed = p;
        invalidateSelf();
        if (onPressChange != null) onPressChange.run();
        return true;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        if (noLine && !mask && t.shape == KeyShape.UNDERLINE) return;
        if (alpha < 255) c.saveLayerAlpha(b.left, b.top, b.right, b.bottom + insetV, alpha);   // 밑줄은 아래 여백까지 그린다
        float l = b.left, top = b.top, r = b.right, bt = b.bottom;
        float radius = Math.min(t.radiusDp * density, Math.min(r - l, bt - top) / 2f);
        int shape = t.shape;
        boolean face = forceFill || t.filled;
        float bw = t.borderQ > 0 ? Math.min(t.borderDp() * density, Math.min(r - l, bt - top) / 4f) : 0;
        paint.setStyle(Paint.Style.FILL);
        if (mask) {
            paint.setColor(0xFFFFFFFF);
            // 밑줄은 막대만 그리지만 누르면 물결은 키 전체(둥근 사각형)에 퍼진다
            outline(c, shape == KeyShape.UNDERLINE ? KeyShape.ROUNDED : shape, l, top, r, bt, radius);
        } else if (pressed && shape == KeyShape.KEYCAP) {
            drawSunk(c, l, top, r, bt, radius, face, bw);
        } else {
            // 밑줄: 칩은 높이에 비해 글자가 커서 막대가 붙어 보인다. 아래 여백(insetV)으로 조금 내려 그린다.
            if (shape == KeyShape.UNDERLINE) bt += insetV * 0.8f;
            if (face && t.shadow > 0) {
                int max = t.dark() ? 190 : 130;
                paint.setColor(Math.round(max * t.shadow / 100f * 0.7f) << 24);
                float dy = 1.3f * density;
                outline(c, shape, l + 0.8f * density, top + dy, r - 0.8f * density, bt + dy, radius);
            }
            int fillColor = shape == KeyShape.UNDERLINE && lineColor != 0 ? lineColor : color;
            KeyShapePath.drawKey(c, path, paint, paint, shape, l, top, r, bt, radius, face ? fillColor : 0, bw, borderColor,
                    t.lineDp() * density, t.lineFraction(), t.lineRound);
        }
        if (alpha < 255) c.restore();
    }

    /** 눌린 키캡 (음각): 짙은 가장자리 안으로 윗면이 내려앉고, 그 안쪽 위에 그림자, 아래에 옅은 빛 (키보드의 눌린 키캡과 같다). */
    private void drawSunk(Canvas c, float l, float top, float r, float bt, float radius, boolean face, float bw) {
        int sunkFace = face ? color : (color & 0x00FFFFFF) | 0x66000000;
        paint.setColor(KeyShapePath.keycapRim(KeyShapePath.keycapRim(sunkFace)));
        outline(c, KeyShape.KEYCAP, l, top, r, bt, radius);
        float w = r - l, h = bt - top;
        float[] in = KeyShape.keycapPressedInsets(w, h);
        float tl = l + in[0], tt = top + in[1], tr = r - in[2], tb = bt - in[3];
        float rr = KeyShape.keycapTopRadius(w, h, radius);
        path.rewind();
        path.addRoundRect(tl, tt, tr, tb, rr, rr, Path.Direction.CW);
        paint.setColor(sunkFace);
        c.drawPath(path, paint);
        float off = Math.max(density, Math.min(2f * density, Math.min(w, h) * 0.03f)), blur = off * 1.4f;
        sunkPaint = KeyShapePath.sunkPaint(sunkPaint, blur);
        KeyShapePath.drawSunkShade(c, sunkPaint, path, tl, tt, tr, tb, rr, off, blur, t.dark());
        if (bw > 0) {
            float half = bw / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(bw);
            paint.setColor(borderColor);
            if (!face) {
                paint.setStrokeWidth(bw * 0.7f);
                c.drawPath(path, paint);   // 배경 없는 키캡: 내려앉은 윗면도 선으로
                paint.setStrokeWidth(bw);
            }
            outline(c, KeyShape.KEYCAP, l + half, top + half, r - half, bt - half, Math.max(0, radius - half));
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void outline(Canvas c, int shape, float l, float t, float r, float b, float radius) {
        path.rewind();
        KeyShapePath.add(path, shape, l, t, r, b, radius, this.t.lineDp() * density, this.t.lineFraction(),
                this.t.lineRound);
        c.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        if (this.alpha == alpha) return;
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        paint.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
