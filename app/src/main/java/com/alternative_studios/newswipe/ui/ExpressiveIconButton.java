package com.alternative_studios.newswipe.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.alternative_studios.newswipe.keyboard.Icons;

/**
 * Material 3 Expressive 스타일의 동그란 아이콘 버튼 (ExpressiveButton의 아이콘 버튼판).
 * 평소에는 동그라미이고, 누르는 동안 모서리가 각진 둥근 네모로 바뀌며 살짝 작아졌다가, 놓으면 스프링으로 되튀며 동그라미로 돌아온다.
 * 누르는 순간 짧은 진동이 울린다. setActive(true)면 옅은 바탕에 강조색 아이콘의 모서리가 둥근 네모로 스프링과 함께 바뀌어
 * '켜짐'을 나타내고, 끄면 다시 동그라미로 돌아온다.
 */
public final class ExpressiveIconButton extends View {
    private static final long PRESS_IN_MS = 90, PRESS_OUT_MS = 480;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int icon;
    private final int accent, onAccent;
    private final float pressedRadius, activeRadius, activePressedRadius;
    private boolean active;
    /** 기본 모드에서 켜짐·꺼짐 모양을 뒤바꾼다: 꺼짐이 옅은 네모, 켜짐이 강조색 동그라미 (setInvertedLook). */
    private boolean inverted;
    private float shape;   // 0 = 동그라미, 1 = 모서리가 둥근 네모 (켜짐). 스프링으로 오가므로 조금 넘을 수 있다
    private ValueAnimator shapeAnim;
    private float press;   // 0 = 놓음, 1 = 누름 (스프링으로 0 아래로 조금 내려갈 수 있다)
    private ValueAnimator pressAnim;
    private boolean down;

    /**
     * @param accent   버튼 면 색 (강조색)
     * @param onAccent 강조색 위의 아이콘 색
     */
    public ExpressiveIconButton(Context c, int icon, int accent, int onAccent, String description) {
        super(c);
        this.icon = icon;
        this.accent = accent;
        this.onAccent = onAccent;
        this.pressedRadius = Ui.dp(c, 12);
        this.activeRadius = Ui.dp(c, 14);
        this.activePressedRadius = Ui.dp(c, 8);
        setContentDescription(description);
        setClickable(true);
        setFocusable(true);
        if (NeuUi.on) NeuUi.unclip(this, NeuUi.SMALL);   // 솟아오른 그림자가 잘리지 않게
    }

    /** 아이콘을 바꾼다. */
    public void setIcon(int icon) {
        if (this.icon == icon) return;
        this.icon = icon;
        invalidate();
    }

    /**
     * 기본 모드(Metro·Neumorphism·Nothing이 아닐 때)에서 켜짐·꺼짐의 모양을 뒤바꾼다: 꺼짐은 옅은 바탕의 둥근 네모,
     * 켜짐은 강조색 동그라미. 검색·키보드 열기처럼 '켜면 무언가가 펼쳐지는' 버튼에 쓴다. 다른 모드는 그대로다.
     */
    public void setInvertedLook(boolean on) {
        if (inverted == on) return;
        inverted = on;
        if (shapeAnim != null) shapeAnim.cancel();
        shape = look() ? 1f : 0f;
        invalidate();
    }

    /** 기본 모드에서 옅은 둥근 네모로 그릴지 (켜짐, 뒤바꾼 버튼은 꺼짐). */
    private boolean look() {
        return active != inverted;
    }

    /** 켜짐 상태: 옅은 바탕에 강조색 아이콘 (setInvertedLook이면 기본 모드에서는 강조색 동그라미). */
    public void setActive(boolean on) {
        if (active == on) return;
        active = on;
        if (shapeAnim != null) shapeAnim.cancel();
        shapeAnim = ValueAnimator.ofFloat(shape, look() ? 1f : 0f);
        shapeAnim.setDuration(PRESS_OUT_MS);
        shapeAnim.setInterpolator(Spring.BOUNCY);
        shapeAnim.addUpdateListener(a -> {
            shape = (float) a.getAnimatedValue();
            invalidate();
        });
        shapeAnim.start();
        invalidate();
    }

    /**
     * Metro UI 모드: Windows Phone 앱 바의 동그란 버튼. 평소에는 글자 색의 가는 동그라미 안에 글자 색 아이콘,
     * 누르는 동안(WP8)과 켜짐은 동그라미를 강조색으로 채우고 아이콘은 강조색 위의 색이 된다.
     */
    private void drawMetro(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float dp = Ui.dp(getContext(), 1);
        float r = Math.min(w, h) / 2f - 2 * dp;
        float p = Math.max(0f, Math.min(1f, press));
        boolean down = p > 0.5f;
        paint.setStyle(Paint.Style.FILL);
        int ink;
        if (down) {   // WP8: 누르는 동안 동그라미가 강조색으로 찬다 (WP7은 글자 색)
            paint.setColor(accent);
            canvas.drawCircle(w / 2f, h / 2f, r, paint);
            ink = onAccent;
        } else if (active) {
            paint.setColor(accent);
            canvas.drawCircle(w / 2f, h / 2f, r, paint);
            ink = onAccent;
        } else {
            ink = Metro.fg;
        }
        if (!down && !active) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * dp);
            paint.setColor(Metro.fg);
            canvas.drawCircle(w / 2f, h / 2f, r - dp, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(ink);
        // 공식 지침: 48×48px 동그라미 안의 그림은 가운데 26×26px.
        Icons.draw(canvas, icon, w / 2f, h / 2f, Math.min(Math.min(w, h) * 0.54f, Metro.px(getContext(), 26)), paint);
    }

    /**
     * Neumorphism: 바탕색 동그라미가 솟아오르고 강조색 아이콘. 켜짐(setActive)과 누르는 동안은 안으로 들어간다.
     * 강조색 면을 쓰지 않으므로 바탕과 같은 색에서 그림자로만 드러난다.
     */
    private void drawNeu(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float d = Math.min(w, h) - 2 * NeuUi.spread(getContext(), NeuUi.SMALL) * 0.5f;
        float cx = w / 2f, cy = h / 2f;
        rect.set(cx - d / 2f, cy - d / 2f, cx + d / 2f, cy + d / 2f);
        boolean in = active || press > 0.5f;
        if (in) {
            NeuUi.drawInset(getContext(), canvas, rect, d / 2f, NeuUi.surface, paint);
        } else {
            NeuUi.drawRaised(getContext(), canvas, rect, d / 2f, NeuUi.SMALL);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(NeuUi.surface);
            canvas.drawCircle(cx, cy, d / 2f, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(accent);
        Icons.draw(canvas, icon, cx, cy, Math.min(d * 0.5f, Ui.dp(getContext(), 22)), paint);
    }

    /**
     * Nothing: 동그란 버튼. 평소에는 1dp 보이는 테두리의 동그라미에 본문색 아이콘, 켜지면(검색창·입력 시험 창이 열림, 보조 버튼)
     * 안을 한 단계 위 면으로 채우고 아이콘을 제목색으로 밝힌다 (보조 버튼이 주 버튼보다 튀지 않게 뒤집지는 않는다).
     * 누르는 동안 안을 글자색으로 옅게 덮는다.
     */
    private void drawNothing(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float stroke = Math.max(1f, Ui.dp(getContext(), 1));
        float r = Math.min(w, h) / 2f - Ui.dp(getContext(), 2);
        float cx = w / 2f, cy = h / 2f;
        float p = Math.max(0f, Math.min(1f, press));
        paint.setStyle(Paint.Style.FILL);
        int ink = active ? Nothing.display : Nothing.primary;
        if (active) {
            paint.setColor(Nothing.raised);
            canvas.drawCircle(cx, cy, r, paint);
        }
        if (p > 0.01f) {
            int tint = Nothing.pressTint();
            paint.setColor((tint & 0x00FFFFFF) | (Math.round((tint >>> 24) * p) << 24));
            canvas.drawCircle(cx, cy, r, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(active ? Nothing.primary : Nothing.borderVisible);   // 켜지면 테두리가 밝아진다
        canvas.drawCircle(cx, cy, r - stroke / 2f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ink);
        Icons.draw(canvas, icon, cx, cy, Math.min(r * 1.0f, Ui.dp(getContext(), 20)), paint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (Metro.on) {
            drawMetro(canvas);
            return;
        }
        if (Nothing.on) {
            drawNothing(canvas);
            return;
        }
        if (NeuUi.on) {
            drawNeu(canvas);
            return;
        }
        float w = getWidth(), h = getHeight();
        float full = Math.min(w, h) / 2f;
        float p = Math.max(-0.3f, Math.min(1f, press));
        float sh = Math.max(-0.2f, Math.min(1.2f, shape));
        float rest = full + (activeRadius - full) * sh;                           // 동그라미 ↔ 켜짐의 둥근 네모
        float pressed = pressedRadius + (activePressedRadius - pressedRadius) * sh;
        float radius = Math.max(0f, Math.min(full, rest + (pressed - rest) * p));
        // 누르면 모양이 가운데로 살짝 줄어든다 (놓을 때는 스프링으로 원래 크기를 조금 넘었다 돌아온다).
        float inset = Math.min(w, h) * 0.06f * p;
        rect.set(inset, inset, w - inset, h - inset);
        boolean light = look();
        int ink = light ? accent : onAccent;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(light ? (accent & 0x00FFFFFF) | 0x33000000 : accent);
        canvas.drawRoundRect(rect, radius, radius, paint);
        if (p > 0.01f) {   // 누른 느낌: 면 위에 아이콘 색을 옅게 얹는다
            paint.setColor((ink & 0x00FFFFFF) | (Math.round(0x29 * Math.min(1f, p)) << 24));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        paint.setColor(ink);
        float iconSize = Math.min(Math.min(w, h) * 0.5f, Ui.dp(getContext(), 24)) * (1f - 0.06f * Math.max(0f, p));
        Icons.draw(canvas, icon, w / 2f, h / 2f, iconSize, paint);
    }

    private void animatePress(boolean toDown) {
        if (pressAnim != null) pressAnim.cancel();
        pressAnim = ValueAnimator.ofFloat(press, toDown ? 1f : 0f);
        pressAnim.setDuration(toDown ? PRESS_IN_MS : Nothing.on ? 150 : PRESS_OUT_MS);
        pressAnim.setInterpolator(toDown ? new DecelerateInterpolator() : Nothing.on ? Nothing.EASE : Spring.BOUNCY);
        pressAnim.addUpdateListener(a -> {
            press = (float) a.getAnimatedValue();
            invalidate();
        });
        pressAnim.start();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled() || !isClickable()) return super.onTouchEvent(e);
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
    protected void onDetachedFromWindow() {
        if (pressAnim != null) pressAnim.cancel();
        if (shapeAnim != null) shapeAnim.cancel();
        super.onDetachedFromWindow();
    }
}
