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
        setChip(fill, pressed, insetH, insetV, radius, Metro.on, Nothing.on);
    }

    /**
     * metro·nothing: 칩을 그릴 디자인 모드. 보통은 앱의 모드(Metro.on·Nothing.on)이고, 도구 막대 버튼은 키보드 테마의 모드를 따른다
     * (테마 편집 화면의 미리보기처럼 앱과 다른 모드의 키보드를 그릴 때도 키와 같은 모양이 되게).
     */
    private void setChip(int fill, int pressed, int insetH, int insetV, float radius, boolean metro, boolean nothing) {
        // 도구 버튼 아이콘은 자판 기능키 아이콘보다 조금 크게 그려서, 같은 굵기(1.9)로는 더 굵어 보인다.
        stroke = CHIP_STROKE;
        invalidate();
        if (metro) {
            // Metro: 둥근 칩 대신 네모, 물결 대신 누르는 동안 단색으로 덮는다.
            setBackground(new InsetDrawable(Ui.metroPressed(pressed, fill == 0 ? null : Ui.round(fill, 0)),
                    insetH, insetV, insetH, insetV));
            return;
        }
        // Ui.round는 앱이 Metro면 모서리를 없애므로, Metro가 아닌 칩은 모서리를 직접 둥글린다.
        if (nothing) {
            // Nothing: 물결 없이 같은 모양으로 바로 덮는다.
            setBackground(new InsetDrawable(Nothing.pressed(pressed, fill == 0 ? null : rounded(fill, radius), radius),
                    insetH, insetV, insetH, insetV));
            return;
        }
        InsetDrawable content = new InsetDrawable(rounded(fill, radius), insetH, insetV, insetH, insetV);
        InsetDrawable mask = new InsetDrawable(rounded(0xFFFFFFFF, radius), insetH, insetV, insetH, insetV);
        setBackground(new RippleDrawable(ColorStateList.valueOf(pressed), content, mask));
    }

    private static android.graphics.drawable.GradientDrawable rounded(int color, float radius) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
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
        float radius = Ui.dp(c, 16);   // Ui.chipRadius와 같다 (그것은 앱이 Metro면 0이라, 키보드 테마의 모드를 따르려고 직접 쓴다)
        // 눌린 키 색은 밝은 테마의 기능키 색과 거의 같아서, 누를 때는 아이콘 색을 옅게 덮어 눌린 것이 보이게 한다.
        if (theme.metro) {
            // Windows Phone 키보드의 위쪽 줄처럼 바탕 없는 아이콘 (고정 핀처럼 따로 칠한 칩만 바탕을 남긴다).
            // 누르는 동안은 키처럼 강조색으로 빛난다.
            setChip(fill == theme.functionKey ? 0 : fill, theme.keyPressed, Ui.dp(c, 2), insetV, 0, true, false);
            return;
        }
        if (theme.nothing) {
            // Nothing: 덜어 낸다. 도구 막대 버튼은 바탕 없는 가는 아이콘이고 (고정 핀처럼 따로 칠한 칩만 바탕을 남긴다),
            // 누르는 동안 알약 모양으로 옅게 덮는다.
            setChip(fill == theme.functionKey ? 0 : fill, Ui.tint(iconColor), Ui.dp(c, 2), insetV, radius, false, true);
            return;
        }
        if (theme.custom != null) {
            // 내 테마: 버튼도 키와 같은 형태·채우기·테두리·곡률·그림자 (배경 없는 키면 버튼도 테두리·아이콘만).
            // 따로 칠한 버튼(고정한 핀 등)은 배경 없는 테마에서도 면을 칠한다.
            stroke = CHIP_STROKE;
            invalidate();
            float d = c.getResources().getDisplayMetrics().density;
            boolean own = fill != theme.functionKey;
            int insetH = Ui.dp(c, 2);
            InsetDrawable content = new InsetDrawable(new KeyFaceDrawable(theme, fill, own, false, d), insetH, insetV, insetH, insetV);
            InsetDrawable mask = new InsetDrawable(new KeyFaceDrawable(theme, fill, true, true, d), insetH, insetV, insetH, insetV);
            setBackground(new RippleDrawable(ColorStateList.valueOf(Ui.tint(iconColor)), content, mask));
            return;
        }
        setChip(fill, Ui.tint(iconColor), Ui.dp(c, 2), insetV, radius, false, false);
        Neu.apply(this, theme, fill, radius, Ui.dp(c, 2), insetV);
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
