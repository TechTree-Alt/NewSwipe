package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;

/** 화면 단위·배경 도우미. */
public final class Ui {
    private Ui() {
    }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    /** 둥근 네모 바탕. Metro 모드에서는 모서리가 없는 네모다 (Windows Phone에는 둥근 모서리가 없다). */
    public static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(Metro.on ? 0f : radiusPx);
        return g;
    }

    /**
     * 도구 막대에 놓는 칩(자동 완성 칩, 도구 버튼, 방금 복사한 내용 칩, 선택 편집 칩)의 높이 (px).
     * 도구 막대 높이에서 위아래 4dp씩 남긴다 (기본 막대 40dp면 32dp). 막대가 낮으면 24dp까지는 위아래 여백을 줄여 지키되,
     * 위아래 2dp씩은 늘 남긴다 (칩이 막대보다 커져 잘리지 않게).
     */
    public static int chipHeight(Context c, int barHeight) {
        // 막대가 아주 낮아도(한 손 모드·떠 있는 키보드에서 키 높이를 크게 줄였을 때) 칩이 막대보다 커져 위아래가 잘리지 않게,
        // 위아래로 늘 2dp씩은 남긴다 (Neumorphism 그림자 자리).
        return Math.max(0, Math.max(barHeight - dp(c, 8), Math.min(dp(c, 24), barHeight - dp(c, 4))));
    }

    /** 색을 옅게 깐 바탕색: 설정 메뉴 아이콘의 바탕처럼 같은 색을 반투명(약 12%)으로 쓴다. */
    public static int tint(int color) {
        return (color & 0x00FFFFFF) | 0x1F000000;
    }

    /**
     * 도구 막대 자리에 놓는 글자 버튼(취소, 지우기, 모두 지우기 등)을 칩 모양으로 만든다. 칩 높이는 {@link #chipHeight}이고,
     * LinearLayout에 그대로 addView하면 된다 (좌우 2dp씩 띄운 레이아웃 인자가 들어 있다).
     * @param fill    칩 바탕색. 눌렀을 때는 글자 색을 옅게 덮는다.
     * @param barHeight 버튼이 놓이는 줄의 높이 (px)
     */
    public static android.widget.TextView chipButton(Context c, CharSequence label, int textColor, int fill, int barHeight) {
        android.widget.TextView b = new android.widget.TextView(c);
        b.setText(label);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setGravity(android.view.Gravity.CENTER);
        b.setSingleLine(true);
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        float r = chipRadius(c);
        b.setBackground(keyPress(tint(textColor), round(fill, r), r));
        if (Metro.on) b.setTypeface(Metro.regular());
        if (Nothing.on) {   // Nothing: 버튼 글자는 Space Mono 대문자
            b.setTypeface(Nothing.mono(c));
            b.setAllCaps(true);
            b.setLetterSpacing(0.06f);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        }
        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, chipHeight(c, barHeight));
        lp.leftMargin = dp(c, 2);
        lp.rightMargin = dp(c, 2);
        b.setLayoutParams(lp);
        return b;
    }

    /**
     * Metro UI: 칩 버튼의 바탕을 없앤다 (도구 막대 버튼처럼 글자만, 누르는 동안 pressColor로 채운다).
     * 강조색으로 칠한 확인 버튼처럼 눈에 띄어야 하는 버튼에는 쓰지 않는다. Metro가 아니면 아무것도 하지 않는다.
     */
    public static void metroBare(android.view.View chip, int pressColor) {
        if (Metro.on) chip.setBackground(metroPressed(pressColor, null));
    }

    /** 굵은 글자: 보통은 시스템 굵은 글꼴, Nothing에서는 Space Grotesk Medium (Nothing은 Bold를 거의 쓰지 않는다). */
    public static android.graphics.Typeface bold(Context c) {
        return Nothing.on ? Nothing.medium(c) : android.graphics.Typeface.DEFAULT_BOLD;
    }

    /** 보통 글자: 보통은 시스템 글꼴, Nothing에서는 Space Grotesk. */
    public static android.graphics.Typeface regular(Context c) {
        return Nothing.on ? Nothing.grotesk(c) : android.graphics.Typeface.DEFAULT;
    }

    /** 삭제처럼 되돌릴 수 없는 동작에 쓰는 붉은색 (어두운 테마에서는 배경에 묻히지 않게 밝게). */
    public static int danger(boolean dark) {
        if (Nothing.on) return Nothing.RED;   // Nothing: 오류·되돌릴 수 없는 동작은 신호 빨강 하나
        return dark ? 0xFFF28B82 : 0xFFD93025;
    }

    /** 도구 막대 칩의 모서리 반지름 (px). */
    public static float chipRadius(Context c) {
        return Metro.on ? 0f : dp(c, 16);
    }

    /**
     * 눌렀을 때 물결 효과가 있는 배경. content가 null이면 투명 배경.
     * Metro 모드에서는 눌림 색이 없다: Windows Phone(Toolkit의 목록·메뉴 항목 템플릿)에는 Pressed 상태가 없고 누르면 틸트로만
     * 반응하므로 content만 돌려준다. 틸트는 각 뷰가 Metro.tilt로 건다.
     */
    public static Drawable ripple(int pressColor, Drawable content, float radiusPx) {
        if (Metro.on) return content;
        if (Nothing.on) return Nothing.pressed(pressColor, content, radiusPx);   // 물결 없이 같은 모양으로 바로 덮는다
        GradientDrawable mask = round(0xFFFFFFFF, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(pressColor), content, mask);
    }

    /**
     * 키보드(키·도구 막대·이모지·클립보드 창 등)의 누르는 바탕. 보통은 {@link #ripple}과 같고, Metro에서는 누르는 동안 네모 바탕 전체를
     * pressColor(Metro 키보드에서는 강조색)로 바로 덮는다: WP8의 키보드와 앱 바 버튼은 누르는 동안 강조색으로 채워진다.
     */
    public static Drawable keyPress(int pressColor, Drawable content, float radiusPx) {
        if (Metro.on) return metroPressed(pressColor, content);
        if (Nothing.on) return Nothing.pressed(pressColor, content, radiusPx);
        return ripple(pressColor, content, radiusPx);
    }

    /** 누르는 동안 content 위에 pressColor를 덮는 바탕 (content가 null이면 평소에는 투명하다). */
    public static Drawable metroPressed(int pressColor, Drawable content) {
        android.graphics.drawable.StateListDrawable s = new android.graphics.drawable.StateListDrawable();
        Drawable over = new android.graphics.drawable.ColorDrawable(pressColor);
        Drawable normal = content != null ? content : new android.graphics.drawable.ColorDrawable(0);
        Drawable pressed = content != null
                ? new android.graphics.drawable.LayerDrawable(new Drawable[]{content.getConstantState() != null
                        ? content.getConstantState().newDrawable().mutate() : content, over})
                : over;
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[0], normal);
        s.setExitFadeDuration(100);
        return s;
    }

    /**
     * 선택 버튼 줄 (테마 설정, 길게 누르기 문자 편집의 한글/영어 탭 등이 같이 쓴다).
     * Material 3 Expressive의 연결된 버튼 그룹으로, 고른 칸은 강조색 알약이고 나머지는 옅은 회색이다.
     */
    public static android.widget.LinearLayout choiceRow(Context c, String[] labels, int selected,
                                                        int accent, int onAccent, int text, int hint,
                                                        java.util.function.IntConsumer onSelect) {
        return choiceRow(c, labels, selected, accent, onAccent, text, hint, 380, onSelect);
    }

    /**
     * @param delayMs 고른 뒤 onSelect를 부르기까지 기다리는 시간. 화면을 다시 만드는 곳은 스프링이 자리 잡을 때까지(380) 기다리고,
     *                그 자리에서 화면을 갱신하는 곳은 0으로 바로 알려 움직임이 끊기지 않게 한다.
     */
    public static android.widget.LinearLayout choiceRow(Context c, String[] labels, int selected,
                                                        int accent, int onAccent, int text, int hint, long delayMs,
                                                        java.util.function.IntConsumer onSelect) {
        return choiceRow(c, labels, selected, accent, onAccent, text, hint, delayMs, onSelect, null);
    }

    /** @param onReselect 이미 고른 칸을 다시 눌렀을 때 그 칸의 번호로 부른다 (없으면 null: 아무 일도 없다). */
    public static android.widget.LinearLayout choiceRow(Context c, String[] labels, int selected,
                                                        int accent, int onAccent, int text, int hint, long delayMs,
                                                        java.util.function.IntConsumer onSelect,
                                                        java.util.function.IntConsumer onReselect) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(c);
        android.widget.LinearLayout.LayoutParams rlp = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(c, NeuUi.on ? 10 : Nothing.on ? 8 : 6);   // Neumorphism: 칸의 그림자 자리
        rlp.bottomMargin = dp(c, NeuUi.on ? 10 : Nothing.on ? 8 : 4);
        row.setLayoutParams(rlp);
        row.setBaselineAligned(false);   // 칸마다 글자 줄 수가 달라도 위아래로 어긋나지 않게
        row.setClipChildren(false);   // 눌렀을 때 옆 칸 쪽으로 늘어난 모양이 잘리지 않게
        // Material 3 Expressive '연결된 버튼 그룹': 칸 사이는 2dp, 고른 칸은 알약 (ExpressiveChoiceButton).
        // 고르는 즉시 모양이 스프링으로 바뀌고, 그 모습이 보이도록 알림은 잠깐 뒤에 보낸다 (알림을 받으면 화면을 다시 만드는 곳이 많다).
        final ExpressiveChoiceButton[] cells = new ExpressiveChoiceButton[labels.length];
        final int[] chosen = {selected};
        final boolean[] pending = {false};
        final Runnable[] send = {null};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            ExpressiveChoiceButton t = new ExpressiveChoiceButton(c, labels[i], i == selected, i == 0,
                    i == labels.length - 1, accent, onAccent, text, hint);
            cells[i] = t;
            t.setOnClickListener(v -> {
                if (pending[0]) return;
                if (index == chosen[0]) {
                    if (onReselect != null) onReselect.accept(index);
                    return;
                }
                chosen[0] = index;
                for (int k = 0; k < cells.length; k++) cells[k].setChosen(k == index, true);
                if (v.isHapticFeedbackEnabled()) {
                    v.performHapticFeedback(android.os.Build.VERSION.SDK_INT >= 30
                            ? android.view.HapticFeedbackConstants.CONFIRM
                            : android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                }
                if (delayMs <= 0) {
                    onSelect.accept(index);
                    return;
                }
                pending[0] = true;
                send[0] = () -> {
                    pending[0] = false;
                    onSelect.accept(index);
                };
                row.postDelayed(send[0], delayMs);   // 스프링이 거의 자리 잡은 뒤에 알린다 (그전에 화면을 다시 만들면 움직임이 끊겨 보인다)
            });
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    0, android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1f);   // 한 칸이 두 줄이어도 높이를 맞춘다
            // Metro: 타일처럼 칸 사이를 조금 더 띄운다.
            // Nothing: 칸들이 한 테두리 안의 분할 컨트롤이 되도록 붙인다 (칸이 테두리를 나눠 그린다).
            int gap = NeuUi.on ? 5 : Metro.on ? 2 : Nothing.on ? 0 : 1;   // Neumorphism은 칸마다 그림자가 있어 더 띄운다
            lp.setMargins(dp(c, gap), 0, dp(c, gap), 0);
            row.addView(t, lp);
        }
        for (int i = 0; i < cells.length; i++) {
            cells[i].setNeighbors(i > 0 ? cells[i - 1] : null, i + 1 < cells.length ? cells[i + 1] : null);
        }
        row.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(android.view.View v) { }
            @Override public void onViewDetachedFromWindow(android.view.View v) {
                if (send[0] != null) row.removeCallbacks(send[0]);   // 화면이 닫혔으면 알리지 않는다
            }
        });
        return row;
    }

    /**
     * 화면(액티비티 창)을 상태 표시줄·하단 바 뒤까지 그린다. Android 15부터는 시스템이 이렇게 강제하므로,
     * 그 전 버전(Android 9~14)에서도 같은 모습이 되게 맞춘다. 바는 테마에서 투명이고, 바 뒤에는 padForSystemBars로
     * 안쪽 여백을 준 root의 배경이 보인다. 앱 화면 모드(dark)가 시스템과 달라도 바 아이콘이 배경과 구분되게 아이콘 밝기를 정한다.
     * Android 15에서 지원 중단된 Window.setStatusBarColor·setNavigationBarColor는 쓰지 않는다 (색은 테마에서 투명으로 둔다).
     * setContentView 전에 부른다.
     */
    @SuppressWarnings("deprecation")   // Android 9~10에는 setDecorFitsSystemWindows·WindowInsetsController가 없다
    public static void edgeToEdge(android.view.Window w, boolean dark) {
        android.view.View decor = w.getDecorView();
        // 창을 카메라 구멍(잘린 화면) 자리까지 놓아 바탕이 그 자리까지 칠해지게 한다 (키보드 창과 같은 값).
        // 글자·버튼은 padForSystemBars가 잘린 화면만큼 안쪽에 둔다. Android 15 이상(targetSdk 35+)은 시스템이 이미 이렇게 한다.
        android.view.WindowManager.LayoutParams wlp = w.getAttributes();
        int cutoutMode = android.os.Build.VERSION.SDK_INT >= 30
                ? android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                : android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        if (wlp.layoutInDisplayCutoutMode != cutoutMode) {
            wlp.layoutInDisplayCutoutMode = cutoutMode;
            w.setAttributes(wlp);
        }
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            android.view.WindowInsetsController c = w.getInsetsController();
            int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (c != null) c.setSystemBarsAppearance(dark ? 0 : light, light);
        }
        if (android.os.Build.VERSION.SDK_INT < 31) {
            // Android 9~10: 창 배치 플래그로 바 뒤까지 그린다. Android 11은 창이 붙기 전 아이콘 밝기가 테마 값으로
            // 되돌아가는 일이 있어 예전 플래그로도 한 번 더 지정한다.
            int f = decor.getSystemUiVisibility();
            if (android.os.Build.VERSION.SDK_INT < 30) {
                f |= android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
            }
            int light = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            f = dark ? f & ~light : f | light;
            decor.setSystemUiVisibility(f);
        }
    }

    /** 화면이 시스템 바 뒤까지 그려지므로(edgeToEdge) 시스템 바·키보드·노치만큼 안쪽 여백을 준다. */
    public static void padForSystemBars(android.view.View v) {
        padForSystemBars(v, true);
    }

    /** ime가 false면 키보드는 피하지 않는다: 키보드가 화면 아래를 그대로 덮는다. */
    @SuppressWarnings("deprecation")   // Android 9~10에는 WindowInsets.Type이 없다
    public static void padForSystemBars(android.view.View v, boolean ime) {
        v.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | (ime ? android.view.WindowInsets.Type.ime() : 0) | android.view.WindowInsets.Type.displayCutout());
                view.setPadding(i.left, i.top, i.right, i.bottom);
                return android.view.WindowInsets.CONSUMED;
            }
            // Android 9~10: 시스템 창 인셋에는 화면을 줄이는 키보드(adjustResize)까지 들어 있다.
            // 키보드를 피하지 않을 때는 바 높이만 담긴 안정 인셋을 쓴다.
            int l = ime ? insets.getSystemWindowInsetLeft() : insets.getStableInsetLeft();
            int t = ime ? insets.getSystemWindowInsetTop() : insets.getStableInsetTop();
            int r = ime ? insets.getSystemWindowInsetRight() : insets.getStableInsetRight();
            int b = ime ? insets.getSystemWindowInsetBottom() : insets.getStableInsetBottom();
            android.view.DisplayCutout cut = insets.getDisplayCutout();
            if (cut != null) {
                l = Math.max(l, cut.getSafeInsetLeft());
                t = Math.max(t, cut.getSafeInsetTop());
                r = Math.max(r, cut.getSafeInsetRight());
                b = Math.max(b, cut.getSafeInsetBottom());
            }
            view.setPadding(l, t, r, b);
            return insets.consumeSystemWindowInsets().consumeStableInsets().consumeDisplayCutout();
        });
    }

    private static final java.util.WeakHashMap<android.view.View, android.animation.ValueAnimator> RUNNING =
            new java.util.WeakHashMap<>();

    /**
     * 뷰를 높이와 투명도 애니메이션으로 펼치거나 접는다 (하위 설정, 입력창 등).
     * 아직 화면에 배치되기 전이면 애니메이션 없이 바로 바꾼다.
     */
    /** v가 setVisibleAnimated로 펼치거나 접히는 중인지. */
    public static boolean isAnimating(android.view.View v) {
        return RUNNING.containsKey(v);
    }

    /** 펼치고 접는 중인 뷰가 얼마나 펼쳐졌는지 (0 숨음 ~ 1 다 보임). */
    private static final java.util.WeakHashMap<android.view.View, Float> SHOWN = new java.util.WeakHashMap<>();

    /**
     * v가 얼마나 보이는지: 펼치거나 접는 중이면 그 진행(0~1), 아니면 보이면 1·숨었으면 0. 이웃 줄의 여백을 이것에 맞춰 함께 움직이면
     * 펼치기 시작이나 접기 끝에 여백이 한 번에 튀지 않는다 (Metro 하위 묶음).
     */
    public static float shownFraction(android.view.View v) {
        Float f = SHOWN.get(v);
        if (f != null) return f;
        return v.getVisibility() == android.view.View.GONE ? 0f : 1f;
    }

    /** 펼치고 접는 중인 뷰의, 따로 정해 두지 않은 위·아래 바깥 여백의 보일 때 값. */
    private static final java.util.WeakHashMap<android.view.View, int[]> AUTO_MARGINS = new java.util.WeakHashMap<>();
    /** Neumorphism: 펼치고 접는 동안 겹쳐 그리기를 끈 뷰의 원래 값 (도중에 뒤집혀도 처음 값을 지킨다). */
    private static final java.util.WeakHashMap<android.view.View, Boolean> OVERLAP = new java.util.WeakHashMap<>();

    /** 펼치고 접는 동안 바꿔 둔 겹쳐 그리기와 그림자 모양을 원래대로 돌린다. */
    private static void restoreOverlap(android.view.View v) {
        Boolean overlap = OVERLAP.remove(v);
        if (overlap == null) return;
        v.forceHasOverlappingRendering(overlap);
        NeuUi.carveShadows(v, false);
    }

    /**
     * LinearLayout 맨 아래에 붙은 p를 화면 아래로 밀어 내거나(hide) 아래에서 올린다. 내리는 동안 아래 여백을 음수로 키워 위 목록이
     * 함께 자라게 하고, 다 내리면 없앤다(GONE). 올릴 때는 없앴던 p를 화면 아래에 숨긴 채 되살려 올린다. 끝까지 움직이면 onEnd를
     * 부른다 (취소되면 부르지 않는다). 돌려준 애니메이터는 부른 쪽이 받아 둔 뒤 시작한다 (애니메이션을 끈 기기에서는 start 안에서
     * 바로 끝나 onEnd가 불린다). p가 LinearLayout 안에 있지 않으면 움직이지 않고 바로 보이거나 없앤 뒤 null을 돌려준다.
     */
    public static android.animation.ValueAnimator slideFromBottom(final android.view.View p, final boolean hide, final Runnable onEnd) {
        if (!(p.getLayoutParams() instanceof android.widget.LinearLayout.LayoutParams)) {
            p.setVisibility(hide ? android.view.View.GONE : android.view.View.VISIBLE);
            return null;
        }
        final android.widget.LinearLayout.LayoutParams lp = (android.widget.LinearLayout.LayoutParams) p.getLayoutParams();
        if (!hide && p.getVisibility() != android.view.View.VISIBLE) {
            // 먼저 높이를 재어 그만큼 아래로 밀어 둔다.
            p.setAlpha(0f);
            p.setVisibility(android.view.View.VISIBLE);
            p.measure(android.view.View.MeasureSpec.makeMeasureSpec(Math.max(1, ((android.view.View) p.getParent()).getWidth()),
                            android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
            lp.bottomMargin = -p.getMeasuredHeight();
            p.setLayoutParams(lp);
        }
        int h = p.getVisibility() == android.view.View.VISIBLE && p.getHeight() > 0 ? p.getHeight() : p.getMeasuredHeight();
        float from = h > 0 ? Math.min(1f, -lp.bottomMargin / (float) h) : (hide ? 0f : 1f);
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(from, hide ? 1f : 0f);
        a.setDuration(hide ? 300 : 250);
        a.setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f));
        a.addUpdateListener(an -> {
            float t = (float) an.getAnimatedValue();
            int height = p.getHeight() > 0 ? p.getHeight() : p.getMeasuredHeight();
            lp.bottomMargin = -Math.round(height * t);
            p.setLayoutParams(lp);
            p.setAlpha(1f - t);
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (cancelled) return;
                if (hide) p.setVisibility(android.view.View.GONE);   // 목록이 화면 맨 아래까지 온전히 쓴다
                lp.bottomMargin = 0;
                p.setLayoutParams(lp);
                p.setAlpha(1f);
                onEnd.run();
            }
        });
        return a;
    }

    public static void setVisibleAnimated(final android.view.View v, final boolean show) {
        setVisibleAnimated(v, show, null);
    }

    /** @param onEnd 애니메이션이 끝났을 때(또는 애니메이션 없이 바로 바꿨을 때) 부를 작업. 없으면 null. */
    public static void setVisibleAnimated(final android.view.View v, final boolean show, final Runnable onEnd) {
        android.animation.ValueAnimator old = RUNNING.remove(v);
        if (old != null) old.cancel();
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        android.view.ViewParent parent = v.getParent();
        boolean visible = v.getVisibility() == android.view.View.VISIBLE;
        if (!(parent instanceof android.view.View) || ((android.view.View) parent).getWidth() == 0 || lp == null) {
            restoreOverlap(v);
            v.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
            if (onEnd != null) v.post(onEnd);
            return;
        }
        // 진행 중이던 애니메이션이 없고 이미 원하는 상태면 할 일이 없다.
        if (show == visible && lp.height == android.view.ViewGroup.LayoutParams.WRAP_CONTENT && v.getAlpha() == 1f) {
            restoreOverlap(v);
            if (onEnd != null) v.post(onEnd);
            return;
        }
        final int from = visible ? v.getHeight() : 0;
        final float fromAlpha = visible ? v.getAlpha() : 0f;
        // 보일 때만 쓰는 위·아래 바깥 여백(하위 묶음이 위 줄 쪽으로 당겨 붙는 음수 여백 등)도 숨은 상태의 0에서/으로 함께 움직인다.
        // 함께 움직이지 않으면 펼치기 시작이나 접기 끝에 여백만큼 아래 줄들이 한 번에 튄다.
        final Object shownTag = v.getTag(com.alternative_studios.newswipe.R.id.shown_margins);
        int[] shownMargins = shownTag instanceof int[] && lp instanceof android.view.ViewGroup.MarginLayoutParams ? (int[]) shownTag : null;
        if (shownMargins == null && lp instanceof android.view.ViewGroup.MarginLayoutParams) {
            // 따로 정해 두지 않은 뷰도 위·아래 바깥 여백(카드 사이 여백 등)이 있으면 함께 움직인다. 보일 때의 값은 이 움직임이 끝날
            // 때까지 기억해 둔다 (도중에 뒤집혀도 같은 값으로 이어받는다). 움직이는 중이 아닐 때는 레이아웃 값이 곧 보일 때의 값이다.
            int[] auto = old != null ? AUTO_MARGINS.get(v) : null;
            if (auto == null) {
                android.view.ViewGroup.MarginLayoutParams m = (android.view.ViewGroup.MarginLayoutParams) lp;
                if (m.topMargin != 0 || m.bottomMargin != 0) auto = new int[]{m.topMargin, m.bottomMargin};
            }
            if (auto != null) AUTO_MARGINS.put(v, auto);
            else AUTO_MARGINS.remove(v);
            shownMargins = auto;
        } else {
            AUTO_MARGINS.remove(v);
        }
        final int[] shown = shownMargins;
        final int fromTop, fromBottom;
        if (shown != null) {
            android.view.ViewGroup.MarginLayoutParams m = (android.view.ViewGroup.MarginLayoutParams) lp;
            fromTop = visible ? m.topMargin : 0;
            fromBottom = visible ? m.bottomMargin : 0;
        } else {
            fromTop = fromBottom = 0;
        }
        final int to;
        if (show) {
            android.view.View pv = (android.view.View) parent;
            int margins = 0;
            if (lp instanceof android.view.ViewGroup.MarginLayoutParams) {
                margins = ((android.view.ViewGroup.MarginLayoutParams) lp).leftMargin
                        + ((android.view.ViewGroup.MarginLayoutParams) lp).rightMargin;
            }
            int width = pv.getWidth() - pv.getPaddingLeft() - pv.getPaddingRight() - margins;
            lp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
            v.measure(android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
            to = v.getMeasuredHeight();
            lp.height = from;
            if (shown != null) {   // 숨어 있던 뷰는 여백도 0에서 시작한다
                ((android.view.ViewGroup.MarginLayoutParams) lp).topMargin = fromTop;
                ((android.view.ViewGroup.MarginLayoutParams) lp).bottomMargin = fromBottom;
            }
            v.setAlpha(fromAlpha);
            v.setVisibility(android.view.View.VISIBLE);
            v.setLayoutParams(lp);
        } else {
            to = 0;
        }
        final float toAlpha = show ? 1f : 0f;
        final android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
        // Metro: Windows Phone처럼 빠르게 펼쳐져 부드럽게 멈춘다 (ExponentialEase EaseOut).
        a.setDuration(Metro.on ? 250 : Nothing.on ? 250 : 200);
        a.setInterpolator(Metro.on ? Metro.EASE_OUT : Nothing.on ? Nothing.EASE
                : new android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f));
        // 펼치고 접는 동안은 이 뷰 자신을 지금 높이로 자른다: Neumorphism에서는 그림자 때문에 부모들의 자르기를 꺼 두어,
        // 자르지 않으면 접히는 내용이 아래 줄 위로 삐져나온다.
        final android.graphics.Rect clip = new android.graphics.Rect();
        // Neumorphism: 투명도가 1보다 작은 뷰는 렌더러(HWUI)가 뷰 크기만 한 화면 밖 층에 따로 그린 뒤 합친다
        // (겹쳐 그리는 뷰의 기본 동작). 그 층은 뷰 경계 밖을 담지 못해, 뷰 밖으로 번지는 카드 그림자가 투명도가 바뀌는 동안
        // 내내 잘렸다가 1이 되는 순간 다 보인다 (펼칠 때는 잘린 채 나타났다가 끝에 바뀌고, 접을 때는 잘린 뒤 사라진다).
        // 움직이는 동안은 층 없이 그리는 것마다 투명도를 곱해 그리게 하고, 끝나면 원래대로 돌린다. 층 없이 그리면 면 아래에 깔린
        // 그림자가 반투명한 면 사이로 비치므로, 그동안은 그림자를 면 밖에만 그린다.
        if (NeuUi.on && !OVERLAP.containsKey(v)) {
            OVERLAP.put(v, v.getHasOverlappingRendering());
            v.forceHasOverlappingRendering(false);
            NeuUi.carveShadows(v, true);
        }
        // Neumorphism: 카드 그림자는 뷰 밖으로 번진다. 뷰 경계에서 자르면 접기 시작하자마자 그림자가 잘려 보이므로,
        // 좌우·위는 그림자만큼 넓혀 자르고, 아래는 보이는 정도(투명도)만큼만 그림자 자리를 남긴다 (다 보일 때는 그림자 전체,
        // 거의 사라질 때는 접히는 내용이 아래 줄 위로 삐져나오지 않게 경계 그대로).
        final int shadow = NeuUi.on ? Math.round(NeuUi.spread(v.getContext(), NeuUi.LARGE)) : 0;
        a.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            SHOWN.put(v, show ? f : 1f - f);
            android.view.ViewGroup.LayoutParams l = v.getLayoutParams();
            l.height = Math.round(from + (to - from) * f);
            if (shown != null) {
                android.view.ViewGroup.MarginLayoutParams m = (android.view.ViewGroup.MarginLayoutParams) l;
                m.topMargin = Math.round(fromTop + ((show ? shown[0] : 0) - fromTop) * f);
                m.bottomMargin = Math.round(fromBottom + ((show ? shown[1] : 0) - fromBottom) * f);
            }
            v.setLayoutParams(l);
            float alpha = fromAlpha + (toAlpha - fromAlpha) * f;
            v.setAlpha(alpha);
            clip.set(-shadow, -shadow, Math.max(v.getWidth(), 1) + shadow, l.height + Math.round(shadow * alpha));
            v.setClipBounds(clip);
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean canceled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                canceled = true;   // 새 애니메이션이 지금 상태에서 이어받는다
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (canceled) return;
                RUNNING.remove(v);
                SHOWN.remove(v);
                AUTO_MARGINS.remove(v);
                v.setClipBounds(null);
                restoreOverlap(v);
                android.view.ViewGroup.LayoutParams l = v.getLayoutParams();
                l.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                if (shown != null) {
                    // 숨기면 여백은 쓰이지 않으므로 보일 때의 값으로 돌려 둔다 (다음에 바로 보일 때 그대로).
                    ((android.view.ViewGroup.MarginLayoutParams) l).topMargin = shown[0];
                    ((android.view.ViewGroup.MarginLayoutParams) l).bottomMargin = shown[1];
                }
                v.setLayoutParams(l);
                v.setAlpha(1f);
                if (!show) v.setVisibility(android.view.View.GONE);
                if (onEnd != null) onEnd.run();
            }
        });
        RUNNING.put(v, a);
        a.start();
    }
}
