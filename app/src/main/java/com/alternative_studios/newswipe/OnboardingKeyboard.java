package com.alternative_studios.newswipe;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

import com.alternative_studios.newswipe.keyboard.Key;
import com.alternative_studios.newswipe.keyboard.KeyboardLayout;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.keyboard.KeyboardView;
import com.alternative_studios.newswipe.ui.Spring;

/**
 * 첫 시작 가이드의 '키보드 설정' 화면 그림: 실제 키보드와 같은 자판(보기 전용 {@link KeyboardPreview})이 튀어나온 뒤,
 * 그 위에서 '새로운 시작'(영어 입력이면 "new start")을 한 글자씩 눌러 보인다. 누르는 키는 실제 키 자리에 강조색을 얹어 보인다.
 */
final class OnboardingKeyboard extends FrameLayout {
    /** 한 글자를 누르는 데 걸리는 시간 (ms). */
    private static final long TAP_MS = 300;
    /** 다 치고 나서 쉬는 칸 수. */
    private static final int PAUSE = 4;
    /** 등장이 끝나고 타이핑을 시작하기까지 쉬는 시간 (ms). */
    private static final long TYPING_DELAY_MS = 300;
    private static final String KOREAN_TEXT = "ㅅㅐㄹㅗㅇㅜㄴ ㅅㅣㅈㅏㄱ", ENGLISH_TEXT = "new start";

    private final KeyboardPreview preview;
    private final Taps taps;
    private final int accent;
    private boolean korean;
    private ValueAnimator clock, intro;
    private float phase;
    /** 지금 그려 둔 누르기의 세기 (0이면 아무것도 얹지 않았다): 그대로 0이면 다시 그리지 않는다. */
    private float drawnLevel;
    /** 칠 글자마다의 키 (cachedFor 배열·cachedText 글에서 찾은 것). 배열이 바뀌면 다시 찾는다. */
    private KeyboardLayout cachedFor;
    private String cachedText;
    private Key[] cachedKeys;
    private boolean typing = true;
    private final Runnable startTyping = () -> {
        typing = true;
        restartClock();
    };

    OnboardingKeyboard(Context c, Prefs prefs, KeyboardTheme theme, int accent) {
        super(c);
        this.accent = accent;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        preview = KeyboardPreview.display(c, prefs, theme);
        addView(preview, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        clipToKeys(this, preview);
        taps = new Taps(c);
        addView(taps, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setKorean(prefs.inputKorean());
    }

    /**
     * frame(자판 미리보기 p를 담은 뷰)의 모서리를 키 곡률에 맞춰 둥글게 자른다: 왼쪽 위 키와 같은 중심을 갖도록, 키의 곡률에 자판
     * 가장자리에서 그 키까지의 거리를 더한 곡률로 (안쪽 키와 바깥 모서리가 나란한 곡선이 된다). 자판을 다시 그리면 다시 잰다.
     */
    static void clipToKeys(View frame, KeyboardPreview p) {
        frame.setClipToOutline(true);
        frame.setOutlineProvider(new ViewOutlineProvider() {
            private final RectF face = new RectF();

            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), cornerRadius(v, p, face));
            }
        });
        // 키 곡률·여백·배열이 바뀌면(설정을 바꿔 다시 그림) 키 자리도 바뀐다.
        p.keyView().addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> frame.invalidateOutline());
    }

    private static float cornerRadius(View frame, KeyboardPreview p, RectF face) {
        KeyboardView kv = p.keyView();
        KeyboardLayout l = kv.getLayout();
        Key first = null;
        if (l != null && l.rows.length > 0) {
            for (Key k : l.rows[0].keys) {
                if (k.type == Key.GAP || k.type == Key.SPACER) continue;
                first = k;
                break;
            }
        }
        if (first == null || first.rect.isEmpty()) return 0f;
        float r = kv.keyFace(first, face);
        float ox = 0, oy = 0;
        for (View v = kv; v != null && v != frame; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            ox += v.getLeft();
            oy += v.getTop();
        }
        float inset = Math.max(0f, Math.min(face.left + ox, face.top + oy));
        return r + inset;
    }

    /** 크기는 자판이 정한다. 위에 얹은 누르기 층은 그 크기를 그대로 따른다 (층이 높이를 키우지 않게). */
    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        measureChild(preview, widthMeasureSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int w = preview.getMeasuredWidth(), h = preview.getMeasuredHeight();
        taps.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        setMeasuredDimension(w, h);
    }

    /** 그릴 설정과 색을 바꾼다 (한글 자판 화면에서 배열을 바꾸고 돌아왔을 때 등). */
    void setDisplay(Prefs prefs, KeyboardTheme theme) {
        preview.setDisplay(prefs, theme);
        setKorean(prefs.inputKorean());
    }

    private void setKorean(boolean k) {
        korean = k;
        preview.setTab(k ? KeyboardPreview.TAB_KOREAN : KeyboardPreview.TAB_ENGLISH);
        taps.invalidate();
    }

    /** 자판이 살짝 커지며 나타나는 등장 애니메이션을 처음부터 다시 하고, 끝나면 첫 글자부터 친다. */
    void playIntro() {
        if (intro != null) intro.cancel();
        removeCallbacks(startTyping);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            preview.setAlpha(1f);
            preview.setScaleX(1f);
            preview.setScaleY(1f);
            typing = true;
            taps.invalidate();
            return;
        }
        typing = false;
        stopClock();
        taps.invalidate();
        intro = ValueAnimator.ofFloat(0f, 1f);
        intro.setDuration(700);
        intro.setInterpolator(new LinearInterpolator());
        intro.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float s = 0.92f + 0.08f * Spring.BOUNCY.getInterpolation(t);
            preview.setScaleX(s);
            preview.setScaleY(s);
            preview.setAlpha(Math.min(1f, t * 3f));
        });
        intro.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean canceled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                canceled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (canceled) return;
                postDelayed(startTyping, TYPING_DELAY_MS);
            }
        });
        preview.setAlpha(0f);
        intro.start();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (isVisible) startClock();
        else stopClock();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (intro != null) intro.cancel();
        removeCallbacks(startTyping);
        stopClock();
        super.onDetachedFromWindow();
    }

    private String text() {
        return korean ? KOREAN_TEXT : ENGLISH_TEXT;
    }

    private void restartClock() {
        stopClock();
        phase = 0f;
        if (isShown()) startClock();
        taps.invalidate();
    }

    private void startClock() {
        if (clock != null || !typing || !ValueAnimator.areAnimatorsEnabled()) return;
        clock = ValueAnimator.ofFloat(0f, 1f);
        clock.setDuration(TAP_MS * (text().length() + PAUSE));
        clock.setRepeatCount(ValueAnimator.INFINITE);
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            // 키를 누르는 동안(과 막 뗐을 때 한 번)만 다시 그린다: 키 사이·다 치고 쉬는 동안은 그릴 것이 없다.
            if (level() > 0f || drawnLevel > 0f) taps.invalidate();
        });
        clock.start();
    }

    private void stopClock() {
        if (clock != null) {
            clock.cancel();
            clock = null;
        }
    }

    /** 지금 몇 번째 글자를 누르는 중인지 (쉬는 칸이면 -1). */
    private int slot() {
        int n = text().length(), slots = n + PAUSE;
        int slot = Math.min(slots - 1, (int) (phase * slots));
        return slot < n ? slot : -1;
    }

    /** 지금 누르는 세기 (0~1): 빨리 눌렀다가 천천히 뗀다. 누르지 않으면 0. */
    private float level() {
        if (!typing || clock == null) return 0f;
        int slot = slot();
        if (slot < 0) return 0f;
        float t = phase * (text().length() + PAUSE) - slot;
        return t < 0.2f ? t / 0.2f : Math.max(0f, 1f - (t - 0.2f) / 0.6f);
    }

    /** 지금 자판에서 i번째 글자를 치는 키 (없으면 null). 배열이나 글이 바뀌었을 때만 다시 찾는다. */
    private Key keyAt(KeyboardLayout l, int i) {
        String s = text();
        if (l != cachedFor || !s.equals(cachedText)) {
            cachedFor = l;
            cachedText = s;
            cachedKeys = new Key[s.length()];
            for (int j = 0; j < s.length(); j++) cachedKeys[j] = keyFor(l, s.charAt(j));
        }
        return cachedKeys[i];
    }

    /** 자판에서 글자 ch(띄어쓰기면 스페이스바)를 입력하는 키. 없으면 null. */
    private static Key keyFor(KeyboardLayout l, char ch) {
        if (l == null) return null;
        for (KeyboardLayout.Row row : l.rows) {
            for (Key k : row.keys) {
                if (ch == ' ' ? k.type == Key.SPACE
                        : k.type == Key.CHAR && k.label != null && k.label.equalsIgnoreCase(String.valueOf(ch))) {
                    return k;
                }
            }
        }
        return null;
    }

    /** 누르는 키 자리에 강조색을 얹는 층. 자판 그림 위에 겹쳐 있고 누를 수 없다. */
    private final class Taps extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        Taps(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float level = level();
            drawnLevel = level;
            if (level <= 0f) return;
            KeyboardView kv = preview.keyView();
            Key k = keyAt(kv.getLayout(), slot());
            if (k == null) return;
            // 자판 뷰가 이 층 안에서 놓인 자리 (도구 막대 줄 등 위에 다른 줄이 있을 수 있다).
            float ox = 0, oy = 0;
            for (View v = kv; v != null && v != OnboardingKeyboard.this; v = (View) v.getParent()) {
                ox += v.getLeft() + v.getTranslationX();
                oy += v.getTop() + v.getTranslationY();
            }
            float r = kv.keyFace(k, rect);
            rect.offset(ox, oy);
            paint.setColor(accent);
            paint.setAlpha(Math.round(110 * level));
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }
}
