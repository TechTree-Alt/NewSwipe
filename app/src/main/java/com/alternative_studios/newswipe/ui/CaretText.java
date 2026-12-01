package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.widget.TextView;

/**
 * 키보드 안의 입력 칸(번역 원문·이모지 검색창)에 쓰는 한 줄 글자: 입력을 받는 동안 글 끝(비었으면 안내 글 앞)에 입력란의 커서처럼
 * 깜빡이는 강조색 세로 막대를 그린다. 실제 입력란이 아니라 키보드가 글을 대신 받아 보여 주는 칸이라 커서를 직접 그린다.
 * 깜빡임은 이 뷰가 스스로 하고, 화면에서 떨어지면 멈춘다.
 */
public final class CaretText extends TextView {
    private static final long BLINK_MS = 500;
    private final Paint paint = new Paint();
    private boolean active, visible, empty = true;
    private final Runnable blink = new Runnable() {
        @Override
        public void run() {
            visible = !visible;
            invalidate();
            postDelayed(this, BLINK_MS);
        }
    };

    public CaretText(Context c, int caretColor) {
        super(c);
        paint.setColor(caretColor);
    }

    /** 입력을 받는지 (false면 커서를 그리지 않는다). 켜면 커서를 보이고 깜빡임을 처음부터 한다. */
    public void setCaretActive(boolean on) {
        active = on;
        restartCaret();
    }

    /** 글이 비어 안내 글을 보이는 중인지 (커서를 안내 글 앞에 그린다). */
    public void setEmpty(boolean empty) {
        this.empty = empty;
    }

    /** 글이 바뀌었다: 커서를 보인 채로 깜빡임을 처음부터 (입력란의 커서처럼). */
    public void restartCaret() {
        removeCallbacks(blink);
        visible = active;
        if (active && isAttachedToWindow()) postDelayed(blink, BLINK_MS);
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        restartCaret();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(blink);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (!active || !visible) return;
        Layout l = getLayout();
        float x = getTotalPaddingLeft() + (empty || l == null ? 0 : l.getLineRight(0));
        x = Math.min(x, getWidth() - getTotalPaddingRight() - Ui.dp(getContext(), 2));
        float h = getTextSize() * 1.25f, cy = getHeight() / 2f;
        c.drawRect(x, cy - h / 2f, x + Ui.dp(getContext(), 2), cy + h / 2f, paint);
    }
}
