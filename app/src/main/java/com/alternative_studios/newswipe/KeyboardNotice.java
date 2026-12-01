package com.alternative_studios.newswipe;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * 키보드가 띄우는 짧은 알림 (시스템 토스트 대신). 키보드의 모든 안내(이미지를 붙여 넣지 못함, 저장함 등)와 외장 키보드로 한·영을
 * 바꿨을 때의 '한글'·'English'를 키보드 바로 위에 잠깐 띄운다.
 *
 * <p>토스트는 쓰지 않는다: 안드로이드는 알림 권한이 없는 앱이 앞에 나와 있지 않으면 토스트를 보이지 않는데,
 * 키보드는 앞에 나온 앱으로 치지 않아 (NewSwipe 앱 화면을 띄워 두지 않으면) 다른 앱에서 타자를 칠 때 알림이 대부분 사라진다.
 *
 * <p>두 가지로 띄운다.
 * <ul>
 *   <li>자판이 보이면 ({@link #showOver}): 키보드 창 안에 직접 그린다. 키보드 창은 떠 있는 키보드를 위해 화면 높이 전체에 놓여 있고
 *       자판 위쪽은 투명하다 (터치는 뒤의 앱으로 지나간다). 창의 맨 위 뷰(decor)의 오버레이에 그리므로 레이아웃·터치에 끼어들지 않고,
 *       따로 창을 붙이지 않아 기기·버전의 창 정책에 막히지 않는다. 자판 위에 자리가 없으면 자판 맨 위 안쪽에 그린다.</li>
 *   <li>자판이 감춰졌으면 ({@link #showWindow}): 키보드 창의 토큰으로 키보드 전용 대화 창(TYPE_INPUT_METHOD_DIALOG)을 붙인다
 *       (외장 키보드로 타자를 칠 때). 터치와 포커스는 받지 않는다.</li>
 * </ul>
 */
final class KeyboardNotice {
    /** 한·영 전환 알림처럼 아주 짧은 것. */
    static final long SHORT_MS = 1200;
    /** 시스템 토스트의 짧은 시간과 같다 (알림은 짧은 글만 띄운다). */
    static final long TOAST_MS = 2000;
    private static final long FADE_MS = 150;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable hideRunnable = this::fadeOut;

    /** 키보드 창 안(오버레이)에 그린 알림과 그 창의 맨 위 뷰. */
    private TextView overView;
    private ViewGroup overHost;
    /** 따로 붙인 창의 알림. */
    private WindowManager wm;
    private TextView windowView;

    KeyboardNotice(Context context) {
        this.context = context;
    }

    /**
     * 키보드 창 안에 알림을 그린다 (자판이 보일 때).
     *
     * @param host        키보드 창의 맨 위 뷰 (decor). 화면 높이 전체를 덮는다.
     * @param keyboardTop host 안에서 보이는 키보드 묶음의 윗변 (px). 알림은 그 바로 위에 뜬다.
     * @param showMs      보이는 시간 (SHORT_MS, TOAST_MS)
     * @param speak       화면 읽기(TalkBack)가 읽어 줄지 (토스트처럼). 한·영 전환처럼 바로 들리는 것은 false.
     * @return 그렸으면 true (host가 아직 배치되지 않았으면 false)
     */
    boolean showOver(ViewGroup host, int keyboardTop, CharSequence text, long showMs, boolean speak) {
        if (host == null || host.getWidth() <= 0 || host.getHeight() <= 0) return false;
        dismiss();
        TextView tv = bubble(text);
        int w = host.getWidth(), h = host.getHeight();
        tv.measure(View.MeasureSpec.makeMeasureSpec(w - dp(48), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST));
        int mw = tv.getMeasuredWidth(), mh = tv.getMeasuredHeight();
        int top = keyboardTop - dp(12) - mh;
        // 자판 위에 자리가 없으면 (창이 키보드 높이뿐인 기기) 자판 맨 위 안쪽에 그린다.
        if (top < dp(24)) top = Math.min(keyboardTop + dp(10), h - mh);
        int left = (w - mw) / 2;
        tv.layout(left, top, left + mw, top + mh);
        tv.setAlpha(0f);
        host.getOverlay().add(tv);
        overHost = host;
        overView = tv;
        fade(tv, 1f, null);
        if (speak) speak(text);
        main.postDelayed(hideRunnable, showMs);
        return true;
    }

    /**
     * 키보드 전용 대화 창으로 알림을 띄운다 (자판이 감춰졌을 때). 이미 떠 있으면 글자만 바꾸고 시간을 새로 센다.
     *
     * @param token   키보드 창의 토큰 (없으면 띄울 수 없다)
     * @param bottomY 화면 아래 끝에서 알림 아래 끝까지의 거리 (px)
     * @return 띄웠으면 true. 창을 붙이지 못했으면 false (호출한 쪽이 다른 방법으로 알린다)
     */
    boolean showWindow(WindowManager windowManager, IBinder token, CharSequence text, int bottomY, long showMs, boolean speak) {
        if (windowManager == null || token == null) return false;
        main.removeCallbacks(hideRunnable);
        if (windowView != null && wm == windowManager) {
            windowView.setText(text);
            windowView.animate().cancel();
            windowView.setAlpha(1f);
            WindowManager.LayoutParams lp = (WindowManager.LayoutParams) windowView.getLayoutParams();
            if (lp != null && lp.y != bottomY) {
                lp.y = bottomY;
                try {
                    wm.updateViewLayout(windowView, lp);
                } catch (RuntimeException ignored) {
                    // 자리만 못 옮겼다
                }
            }
            if (speak) speak(text);
            main.postDelayed(hideRunnable, showMs);
            return true;
        }
        dismiss();

        TextView tv = bubble(text);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_INPUT_METHOD_DIALOG,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.token = token;
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.y = bottomY;
        lp.windowAnimations = android.R.style.Animation_Toast;
        lp.setTitle("NewSwipe notice");
        try {
            windowManager.addView(tv, lp);
        } catch (RuntimeException e) {
            // 토큰이 이미 사라졌거나 기기가 창을 받아 주지 않았다
            return false;
        }
        wm = windowManager;
        windowView = tv;
        if (speak) speak(text);
        main.postDelayed(hideRunnable, showMs);
        return true;
    }

    /** 알림 말풍선: 어두운 반투명 바탕의 흰 글 (토스트처럼). 긴 글은 줄을 바꾼다. */
    private TextView bubble(CharSequence text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxWidth(context.getResources().getDisplayMetrics().widthPixels - dp(48));
        int padH = dp(20), padV = dp(10);
        tv.setPadding(padH, padV, padH, padV);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE6323232);
        bg.setCornerRadius(com.alternative_studios.newswipe.ui.Metro.on ? 0 : dp(24));
        tv.setBackground(bg);
        tv.setElevation(dp(6));
        tv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return tv;
    }

    /** 화면 읽기가 켜져 있으면 토스트처럼 읽어 준다 (알림 말풍선은 화면 읽기의 대상이 아니다). */
    private void speak(CharSequence text) {
        android.view.accessibility.AccessibilityManager am =
                (android.view.accessibility.AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null || !am.isEnabled()) return;
        android.view.accessibility.AccessibilityEvent e = new android.view.accessibility.AccessibilityEvent(
                android.view.accessibility.AccessibilityEvent.TYPE_ANNOUNCEMENT);
        e.setPackageName(context.getPackageName());
        e.getText().add(text);
        try {
            am.sendAccessibilityEvent(e);
        } catch (IllegalStateException ignored) {
            // 그사이 화면 읽기가 꺼졌다
        }
    }

    /**
     * 투명도를 바꾼다. 오버레이에 놓은 뷰는 부모가 다시 그리라는 요청을 받지 못할 수 있어, 단계마다 host를 직접 다시 그리게 한다.
     */
    private void fade(TextView v, float to, Runnable end) {
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(v.getAlpha(), to);
        a.setDuration(FADE_MS);
        a.addUpdateListener(an -> {
            v.setAlpha((float) an.getAnimatedValue());
            if (overHost != null) overHost.invalidate();
        });
        if (end != null) {
            a.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    end.run();
                }
            });
        }
        v.setTag(a);
        a.start();
    }

    private void fadeOut() {
        TextView o = overView;
        if (o != null) {
            fade(o, 0f, () -> {
                if (overView == o) dismiss();
            });
            return;
        }
        TextView v = windowView;
        if (v == null) return;
        v.animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> {
            if (windowView == v) dismiss();
        }).start();
    }

    /** 떠 있는 알림을 곧바로 내린다. 키보드가 끝나거나 화면을 다시 만들 때 부른다. */
    void dismiss() {
        main.removeCallbacks(hideRunnable);
        TextView o = overView;
        ViewGroup host = overHost;
        overView = null;
        overHost = null;
        if (o != null && host != null) {
            if (o.getTag() instanceof android.animation.Animator) ((android.animation.Animator) o.getTag()).cancel();
            host.getOverlay().remove(o);
            host.invalidate();
        }
        TextView v = windowView;
        WindowManager w = wm;
        windowView = null;
        wm = null;
        if (v == null || w == null) return;
        v.animate().cancel();
        try {
            w.removeViewImmediate(v);
        } catch (RuntimeException ignored) {
            // 이미 떨어졌다
        }
    }

    private int dp(int v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }
}
