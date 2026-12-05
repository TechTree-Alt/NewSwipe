package com.alternative_studios.newswipe.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.KeyShape;
import com.alternative_studios.newswipe.keyboard.KeyShapePath;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

/**
 * 내 테마의 키 면 하나: 키와 같은 형태·채우기·테두리·곡률·그림자. 도구 막대 버튼의 바탕으로 써서 버튼이 키와 같은 모양이 된다
 * ({@link IconButton#setToolbarStyle}). mask면 물결이 퍼질 자리(같은 모양, 꽉 찬 흰색)만 그린다.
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
