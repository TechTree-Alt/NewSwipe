package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;

import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

/** 코드로 그린 아이콘 하나를 보여 주는 버튼. */
public final class IconButton extends View {
    /** 칩 배경을 씌운 도구 버튼의 선 굵기 (24칸 그림 기준). 자판 기능키 아이콘(⌫, 🌐 등)과 같은 굵기로 보이게 줄인다. */
    private static final float CHIP_STROKE = 1.5f;
    private float stroke = 1.9f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int icon;
    private float iconSize;
    private boolean flipped;

    public IconButton(Context context, int icon, int color, int pressColor, String description) {
        super(context);
        this.icon = icon;
        this.iconSize = Ui.dp(context, 22);
        if (Nothing.on) stroke = 1.5f;   // Nothing: 가는 단선 아이콘
        paint.setColor(color);
        setClickable(true);
        setFocusable(true);
        setContentDescription(description);
        setBackground(Ui.keyPress(pressColor, null, Ui.dp(context, 20)));
    }

    /**
     * 배경을 칩으로 바꾼다: 버튼 영역에서 좌우 insetH, 위아래 insetV만큼 들어간 둥근 바탕(fill)이고, 누르면 pressed 색으로
     * 물결이 퍼진다. 터치 영역은 버튼 전체 그대로다.
     */
    public void setChip(int fill, int pressed, int insetH, int insetV, float radius) {
        // 도구 버튼 아이콘은 자판 기능키 아이콘보다 조금 크게 그려서, 같은 굵기(1.9)로는 더 굵어 보인다.
        stroke = CHIP_STROKE;
        invalidate();
        if (Metro.on) {
            // Metro: 둥근 칩 대신 네모, 물결 대신 누르는 동안 단색으로 덮는다.
            setBackground(new InsetDrawable(Ui.metroPressed(pressed, fill == 0 ? null : Ui.round(fill, 0)),
                    insetH, insetV, insetH, insetV));
            return;
        }
        if (Nothing.on) {
            // Nothing: 물결 없이 같은 모양으로 바로 덮는다.
            setBackground(new InsetDrawable(Nothing.pressed(pressed, fill == 0 ? null : Ui.round(fill, radius), radius),
                    insetH, insetV, insetH, insetV));
            return;
        }
        InsetDrawable content = new InsetDrawable(Ui.round(fill, radius), insetH, insetV, insetH, insetV);
        InsetDrawable mask = new InsetDrawable(Ui.round(0xFFFFFFFF, radius), insetH, insetV, insetH, insetV);
        setBackground(new RippleDrawable(ColorStateList.valueOf(pressed), content, mask));
    }

    /**
     * 도구 막대 버튼의 모양: 기능키 색 칩 바탕에 글자 색 아이콘. 키보드의 도구 막대와 설정 화면의 미리보기가 같이 쓴다.
     * @param barHeight 버튼이 놓이는 도구 막대 높이 (px). 칩은 여기서 위아래를 조금 뺀 높이다.
     */
    public void setToolbarStyle(KeyboardTheme theme, int barHeight) {
        setToolbarStyle(theme, barHeight, theme.functionKey, theme.text);
    }

    /** 바탕색과 아이콘 색을 정해서 (예: 고정한 핀은 강조 색 바탕에 강조 색 아이콘). */
    public void setToolbarStyle(KeyboardTheme theme, int barHeight, int fill, int iconColor) {
        Context c = getContext();
        setColor(iconColor);
        int insetV = Math.max(0, (barHeight - Ui.chipHeight(c, barHeight)) / 2);
        // 눌린 키 색은 밝은 테마의 기능키 색과 거의 같아서, 누를 때는 아이콘 색을 옅게 덮어 눌린 것이 보이게 한다.
        if (theme.metro) {
            // Windows Phone 키보드의 위쪽 줄처럼 바탕 없는 아이콘 (고정 핀처럼 따로 칠한 칩만 바탕을 남긴다).
            // 누르는 동안은 키처럼 강조색으로 빛난다.
            setChip(fill == theme.functionKey ? 0 : fill, theme.keyPressed, Ui.dp(c, 2), insetV, 0);
            return;
        }
        if (theme.nothing) {
            // Nothing: 덜어 낸다. 도구 막대 버튼은 바탕 없는 가는 아이콘이고 (고정 핀처럼 따로 칠한 칩만 바탕을 남긴다),
            // 누르는 동안 알약 모양으로 옅게 덮는다.
            setChip(fill == theme.functionKey ? 0 : fill, Ui.tint(iconColor), Ui.dp(c, 2), insetV, Ui.chipRadius(c));
            return;
        }
        setChip(fill, Ui.tint(iconColor), Ui.dp(c, 2), insetV, Ui.chipRadius(c));
        Neu.apply(this, theme, fill, Ui.chipRadius(c), Ui.dp(c, 2), insetV);
    }

    public void setIcon(int icon) {
        if (this.icon == icon) return;
        this.icon = icon;
        invalidate();
    }

    /** 아이콘만 180도 돌려 그린다 (칩 바탕은 그대로). */
    public void setFlipped(boolean flipped) {
        if (this.flipped == flipped) return;
        this.flipped = flipped;
        invalidate();
    }

    /** 아이콘 크기 (px). 도구 막대 높이에 맞춰 바꾼다. */
    public void setIconSize(float px) {
        if (iconSize == px) return;
        iconSize = px;
        invalidate();
    }

    public void setColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(iconSize, Math.min(getWidth(), getHeight()) * 0.7f);
        if (flipped) canvas.rotate(180, getWidth() / 2f, getHeight() / 2f);
        Icons.draw(canvas, icon, getWidth() / 2f, getHeight() / 2f, size, paint, stroke);
    }
}
