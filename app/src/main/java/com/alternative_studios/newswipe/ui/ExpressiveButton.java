package com.alternative_studios.newswipe.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

/**
 * Material 3 Expressive 스타일의 채운 버튼 (첫 시작 가이드의 '시작하기'·'다음으로' 등).
 * 평소에는 알약 모양이고, 누르는 동안 모서리가 각진 둥근 네모로 바뀌며 살짝 작아졌다가, 놓으면 스프링으로 되튀며 알약으로 돌아온다.
 */
public final class ExpressiveButton extends TextView {
    private static final long PRESS_IN_MS = 90, PRESS_OUT_MS = 480;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int fill, ink;
    /** Nothing: 테두리만 있는 보조 버튼인지 (채운 색이 제목색이 아닌 버튼). */
    private final boolean outlined;
    private final float pressedRadius;
    private float press;   // 0 = 놓음, 1 = 누름 (스프링으로 0 아래로 조금 내려갈 수 있다)
    private ValueAnimator pressAnim;
    private boolean down;
    /** 글자 앞에 그리는 아이콘 (Icons.*, 0이면 없음)과 그 크기·글자와의 간격. */

    /**
     * @param fill 버튼 면 색 (강조색)
     * @param ink  글자색 (강조색 위의 글자색)
     */
    public ExpressiveButton(Context c, String label, int fill, int ink) {
        super(c);
        this.outlined = Nothing.on && fill != Nothing.display;
        // Nothing: 주 버튼은 제목색 알약에 뒤집힌 글자, 보조 버튼은 투명한 알약에 1dp 보이는 테두리와 본문색 글자.
        this.fill = Nothing.on ? (outlined ? 0 : Nothing.display) : fill;
        this.ink = Nothing.on ? (outlined ? Nothing.primary : Nothing.onDisplay()) : ink;
        this.pressedRadius = Ui.dp(c, 12);
        setText(label);
        setTextColor(this.ink);
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        setGravity(Gravity.CENTER);
        setMinHeight(Ui.dp(c, 64));
        setMinWidth(Ui.dp(c, 168));
        setPadding(Ui.dp(c, 36), Ui.dp(c, 18), Ui.dp(c, 36), Ui.dp(c, 18));
        if (Metro.on) setTypeface(Metro.regular());
        if (Nothing.on) {   // 버튼 글자: Space Mono 대문자, 넓은 자간
            setTypeface(Nothing.mono(c));
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            setAllCaps(true);
            setLetterSpacing(0.06f);
            setMinHeight(Ui.dp(c, 56));
        }
        setClickable(true);
        setFocusable(true);
        if (NeuUi.on) NeuUi.unclip(this, NeuUi.SMALL);   // 솟아오른 그림자가 잘리지 않게
        // 그림자(elevation)를 줄 때 그림자도 눌린 모양을 따라가게 한다.
        setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(android.view.View view, android.graphics.Outline outline) {
                float p = Math.max(-0.3f, Math.min(1f, press));
                float w = view.getWidth(), h = view.getHeight();
                float inset = Math.min(w, h) * 0.04f * p;
                outline.setRoundRect(Math.round(inset), Math.round(inset), Math.round(w - inset), Math.round(h - inset),
                        radius(h, p));
            }
        });
    }

    private float radius(float h, float p) {
        if (Metro.on) return 0f;   // Metro: 모서리 없는 네모 (강조색 타일)
        if (Nothing.on) return h / 2f;   // Nothing: 늘 알약
        float full = h / 2f;
        return Math.max(0f, Math.min(full, full + (pressedRadius - full) * p));
    }

    /**
     * Neumorphism: 강조색 면이 바탕에서 솟아오르고, 누르는 동안 안으로 들어간다 (알약 모양 그대로).
     */
    private void drawNeu(Canvas canvas) {
        float sx = getScrollX(), sy = getScrollY();
        float w = getWidth(), h = getHeight();
        rect.set(sx, sy, sx + w, sy + h);
        float r = h / 2f;
        if (press > 0.5f) {
            com.alternative_studios.newswipe.ui.NeuUi.drawInset(getContext(), canvas, rect, r,
                    Neu.blend(fill, 0xFF000000, 0.08f), paint);
        } else {
            com.alternative_studios.newswipe.ui.NeuUi.drawRaised(getContext(), canvas, rect, r, com.alternative_studios.newswipe.ui.NeuUi.SMALL);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
            canvas.drawRoundRect(rect, r, r, paint);
        }
        super.onDraw(canvas);
    }

    /** Nothing: 알약 면과 테두리 (글자는 onDraw가 그 위에). 누르는 동안 같은 모양으로 글자색을 옅게 덮는다 (작아지거나 되튀지 않는다). */
    private void drawNothing(Canvas canvas) {
        float sx = getScrollX(), sy = getScrollY();
        float w = getWidth(), h = getHeight();
        float r = h / 2f;
        float stroke = Math.max(1f, Ui.dp(getContext(), 1));
        rect.set(sx, sy, sx + w, sy + h);
        paint.setStyle(Paint.Style.FILL);
        if (!outlined) {
            paint.setColor(isEnabled() ? fill : Nothing.border);
            canvas.drawRoundRect(rect, r, r, paint);
        }
        float p = Math.max(0f, Math.min(1f, press));
        if (p > 0.01f) {
            int tint = outlined ? Nothing.pressTint() : (Nothing.onDisplay() & 0x00FFFFFF) | 0x29000000;
            paint.setColor((tint & 0x00FFFFFF) | (Math.round((tint >>> 24) * p) << 24));
            canvas.drawRoundRect(rect, r, r, paint);
        }
        if (outlined) {
            rect.inset(stroke / 2f, stroke / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(isEnabled() ? Nothing.borderVisible : Nothing.border);
            canvas.drawRoundRect(rect, r - stroke / 2f, r - stroke / 2f, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (Nothing.on) {
            drawNothing(canvas);   // 알약 면·테두리
            super.onDraw(canvas);
            return;
        }
        if (com.alternative_studios.newswipe.ui.NeuUi.on) {
            drawNeu(canvas);
            return;
        }
        // 캔버스는 TextView의 스크롤만큼 옮겨져 있다. 면·아이콘은 그만큼 더해 뷰 자리에 그린다 (글자는 super.onDraw가 맞춰 그린다).
        float sx = getScrollX(), sy = getScrollY();
        float w = getWidth(), h = getHeight();
        float p = Math.max(-0.3f, Math.min(1f, press));
        float radius = radius(h, p);
        // 누르면 모양이 가운데로 살짝 줄어든다 (놓을 때는 스프링으로 원래 크기를 조금 넘었다 돌아온다).
        // Metro에서는 모양은 그대로 두고 뷰 전체가 기울어진다 (틸트).
        float inset = Metro.on ? 0f : Math.min(w, h) * 0.04f * p;
        rect.set(sx + inset, sy + inset, sx + w - inset, sy + h - inset);
        paint.setColor(fill);
        canvas.drawRoundRect(rect, radius, radius, paint);
        if (p > 0.01f) {   // 누른 느낌: 면 위에 글자색을 옅게 얹는다
            paint.setColor((ink & 0x00FFFFFF) | (Math.round(0x29 * Math.min(1f, p)) << 24));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        canvas.save();
        float textScale = Metro.on ? 1f : 1f - 0.04f * Math.max(0f, p);
        canvas.scale(textScale, textScale, sx + w / 2f, sy + h / 2f);
        super.onDraw(canvas);
        canvas.restore();
    }

    private void animatePress(boolean toDown) {
        if (pressAnim != null) pressAnim.cancel();
        pressAnim = ValueAnimator.ofFloat(press, toDown ? 1f : 0f);
        pressAnim.setDuration(toDown ? PRESS_IN_MS : Metro.on ? 100 : Nothing.on ? 150 : PRESS_OUT_MS);
        pressAnim.setInterpolator(toDown ? new DecelerateInterpolator() : Metro.on ? Metro.LOG
                : Nothing.on ? Nothing.EASE : Spring.BOUNCY);
        pressAnim.addUpdateListener(a -> {
            press = (float) a.getAnimatedValue();
            invalidate();
            invalidateOutline();
        });
        pressAnim.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled() || !isClickable()) return super.onTouchEvent(e);
        Metro.onTiltTouch(this, e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = true;
                animatePress(true);
                performHapticFeedback(android.os.Build.VERSION.SDK_INT >= 34
                        ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK : HapticFeedbackConstants.CLOCK_TICK);
                break;
            case MotionEvent.ACTION_MOVE:
                if (down && (e.getX() < 0 || e.getX() > getWidth() || e.getY() < 0 || e.getY() > getHeight())) {
                    down = false;
                    animatePress(false);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (down) {
                    down = false;
                    animatePress(false);
                }
                break;
            default:
                break;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled && down) {
            down = false;
            animatePress(false);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (pressAnim != null) pressAnim.cancel();
        super.onDetachedFromWindow();
    }
}
