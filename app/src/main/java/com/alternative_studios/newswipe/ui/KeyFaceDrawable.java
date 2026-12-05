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
    private final CustomTheme t;
    private final int color;
    private final boolean forceFill, mask;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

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
    }

    /**
     * 키 면 바탕 (누르면 pressColor 물결이 같은 모양 안에서 퍼진다).
     * @param forceFill 키 배경을 칠하지 않는 테마여도 면을 칠할지 (따로 칠한 버튼)
     */
    static Drawable background(KeyboardTheme theme, int fill, boolean forceFill, int pressColor, int insetH, int insetV,
                               float density) {
        InsetDrawable content = new InsetDrawable(new KeyFaceDrawable(theme, fill, forceFill, false, density),
                insetH, insetV, insetH, insetV);
        InsetDrawable mask = new InsetDrawable(new KeyFaceDrawable(theme, fill, true, true, density),
                insetH, insetV, insetH, insetV);
        return new RippleDrawable(ColorStateList.valueOf(pressColor), content, mask);
    }

    /** 키캡 면이면 안의 아이콘·글자를 올릴 만큼 (px), 아니면 0. 바탕이 {@link #background}로 만든 것일 때만 센다. */
    static float lift(View v) {
        Drawable d = v.getBackground();
        if (d instanceof RippleDrawable && ((RippleDrawable) d).getNumberOfLayers() > 0) d = ((RippleDrawable) d).getDrawable(0);
        if (d instanceof InsetDrawable) d = ((InsetDrawable) d).getDrawable();
        if (!(d instanceof KeyFaceDrawable)) return 0f;
        KeyFaceDrawable f = (KeyFaceDrawable) d;
        if (f.t.shape != KeyShape.KEYCAP) return 0f;
        Rect b = f.getBounds();
        if (b.width() <= 0 || b.height() <= 0) return 0f;
        float[] in = KeyShape.keycapInsets(b.width(), b.height());
        return (in[3] - in[1]) / 2f;
    }

    /**
     * 글자를 스스로 그리지 않는 칩(TextView, 검색창 줄 등)의 안쪽을 키캡 윗면 가운데로 올린다: 아래 여백을 올릴 만큼의 두 배 더한다.
     * 크기가 바뀔 때마다 다시 맞춘다.
     */
    static void liftContent(View v) {
        if (!(v instanceof TextView) && !(v instanceof ViewGroup)) return;
        final int base = v.getPaddingBottom();
        v.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            int want = base + Math.round(2 * lift(view));
            if (view.getPaddingBottom() != want) {
                view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(), want);
            }
        });
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        float l = b.left, top = b.top, r = b.right, bt = b.bottom;
        float radius = Math.min(t.radiusDp * density, Math.min(r - l, bt - top) / 2f);
        int shape = t.shape;
        boolean face = forceFill || t.filled;
        paint.setStyle(Paint.Style.FILL);
        if (mask) {
            paint.setColor(0xFFFFFFFF);
            outline(c, shape, l, top, r, bt, radius);
            return;
        }
        if (face && t.shadow > 0) {
            int max = t.dark() ? 190 : 130;
            paint.setColor(Math.round(max * t.shadow / 100f * 0.7f) << 24);
            float dy = 1.3f * density;
            outline(c, shape, l + 0.8f * density, top + dy, r - 0.8f * density, bt + dy, radius);
        }
        if (face) {
            paint.setColor(shape == KeyShape.KEYCAP ? KeyShapePath.keycapRim(color) : color);
            outline(c, shape, l, top, r, bt, radius);
            if (shape == KeyShape.KEYCAP) {
                paint.setColor(color);
                path.rewind();
                KeyShapePath.addKeycapTop(path, l, top, r, bt, radius);
                c.drawPath(path, paint);
            }
        }
        if (t.borderQ > 0) {
            float bw = Math.min(t.borderDp() * density, Math.min(r - l, bt - top) / 4f);
            float in = bw / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(bw);
            paint.setColor(t.borderColor);
            outline(c, shape, l + in, top + in, r - in, bt - in, Math.max(0, radius - in));
            if (shape == KeyShape.KEYCAP && !face) {
                paint.setStrokeWidth(bw * 0.7f);
                path.rewind();
                KeyShapePath.addKeycapTop(path, l, top, r, bt, radius);
                c.drawPath(path, paint);
            }
        }
    }

    private void outline(Canvas c, int shape, float l, float t, float r, float b, float radius) {
        path.rewind();
        KeyShapePath.add(path, shape, l, t, r, b, radius);
        c.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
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
