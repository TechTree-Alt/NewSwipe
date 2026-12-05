package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;

import com.alternative_studios.newswipe.keyboard.Icons;

/**
 * 글자를 선택했을 때 뜨는 편집 칩 하나: 둥근 바탕 한가운데에 아이콘과 이름(잘라내기·복사 등)을 나란히 그린다.
 * 칩이 좁아 이름이 다 들어가지 않으면 이름은 빼고 아이콘만 보인다 (이름은 접근성 설명으로 남는다).
 * 줄의 칩들은 함께 바뀐다: 한 칩이라도 이름이 들어가지 않으면 모두 아이콘만 보여 줄이 들쭉날쭉하지 않다.
 */
public final class EditChip extends View {
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final int icon, padH, iconSize, gap;
    private final String label;

    public EditChip(Context c, int icon, String label, int color, int fill, int pressed) {
        super(c);
        this.icon = icon;
        this.label = Nothing.on ? label.toUpperCase(java.util.Locale.ROOT) : label;   // Nothing: 대문자 라벨 (읽어 주는 이름은 그대로)
        iconPaint.setColor(color);
        textPaint.setColor(color);
        textPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14,
                c.getResources().getDisplayMetrics()));
        padH = Ui.dp(c, 6);
        iconSize = Ui.dp(c, 16);
        gap = Ui.dp(c, 4);
        float r = Ui.chipRadius(c);
        if (Metro.on) {
            // Metro: 도구 막대 버튼처럼 바탕 없이 글자·아이콘만, 누르는 동안 강조색으로 채운다 (pressed는 Metro에서 강조색).
            setBackground(Ui.metroPressed(pressed, null));
            textPaint.setTypeface(Metro.regular());
        } else if (Nothing.on) {
            // Nothing의 칩: 채우지 않은 1dp 테두리 알약, 누르는 동안 같은 모양으로 옅게 덮는다.
            textPaint.setTypeface(Nothing.mono(c));
            textPaint.setLetterSpacing(0.06f);
            textPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12, c.getResources().getDisplayMetrics()));
            setBackground(Nothing.pressed(pressed, Nothing.pill(0, Nothing.borderVisible, Ui.dp(c, 1)), r));
        } else {
            setBackground(Ui.ripple(pressed, Ui.round(fill, r), r));
        }
        setContentDescription(label);
        setClickable(true);
        setFocusable(true);
        colorNormal = color;
    }

    private int colorNormal;

    private int pressedInk;

    /** 누르는 동안(Metro: 강조색 바탕) 아이콘·글자 색. 정하지 않으면 평소 색 그대로다. */
    public void setPressedInk(int color) {
        pressedInk = color;
        invalidate();
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (pressedInk != 0) invalidate();
    }

    /** 지금 상태의 색: Metro에서 누르는 동안은 강조색 위의 글자 색. */
    private int inkNow(int normal) {
        return Metro.on && pressedInk != 0 && isPressed() ? pressedInk : normal;
    }

    /** 이름은 그리지 않고 아이콘만 보인다 (이름은 읽어 주는 이름으로만 쓴다). */
    private boolean iconOnly;

    public void setIconOnly(boolean on) {
        iconOnly = on;
        invalidate();
    }

    /** 아이콘과 이름이 다 들어가는 폭 (줄을 나눠 쓰지 않고 혼자 놓일 때): 양옆에 여백을 조금 더 둔다. 아이콘만이면 아이콘 둘레만. */
    public int wrapWidth() {
        if (iconOnly) return iconSize + Ui.dp(getContext(), 28);
        return (int) Math.ceil(2 * padH + iconSize + gap + textPaint.measureText(label)) + Ui.dp(getContext(), 12);
    }

    /** 이 칩의 폭에 아이콘과 이름이 다 들어가는지. */
    private boolean fits() {
        if (iconOnly) return true;   // 이름을 그리지 않으므로 같은 줄의 다른 칩에 영향을 주지 않는다
        return 2 * padH + iconSize + gap + textPaint.measureText(label) <= getWidth();
    }

    /** 같은 줄의 편집 칩이 모두 이름까지 들어가는지. */
    private boolean rowFits() {
        if (!(getParent() instanceof ViewGroup)) return fits();
        ViewGroup row = (ViewGroup) getParent();
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            if (v instanceof EditChip && v.getVisibility() == VISIBLE && !((EditChip) v).fits()) return false;
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cy = getHeight() / 2f - KeyFaceDrawable.lift(this);   // 키캡: 키 글자처럼 윗면 가운데로
        float textW = textPaint.measureText(label);
        boolean text = !iconOnly && rowFits();
        // 아이콘과 이름을 한 덩어리로 칩 가운데에 둔다. 이름이 들어가지 않으면 아이콘만 가운데에.
        float left = (getWidth() - (text ? iconSize + gap + textW : iconSize)) / 2f;
        iconPaint.setColor(inkNow(colorNormal));
        textPaint.setColor(inkNow(colorNormal));
        Icons.draw(canvas, icon, left + iconSize / 2f, cy, iconSize, iconPaint);
        if (text) {
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(label, left + iconSize + gap, baseline, textPaint);
        }
    }
}
