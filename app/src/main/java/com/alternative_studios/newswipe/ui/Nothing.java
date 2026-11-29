package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.EditText;
import android.widget.TextView;

import com.alternative_studios.newswipe.R;

/**
 * Nothing 모드의 모양: Nothing의 디자인 언어(단색, 스위스 타이포그래피, 점 행렬, 빨간 신호색 하나)를 따른다.
 * 참고: dominikmartn/nothing-design-skill (MIT)의 원칙과 토큰. 자세한 것은 저장소의 docs/nothing-ui.md.
 *
 * <ul>
 *   <li>색: 다크는 OLED 검정 바탕에 흰 글자, 라이트는 따뜻한 회백색 종이(#F5F5F5)에 검은 잉크. 회색 단계가 곧 위계다
 *       (display 100% · primary 90% · secondary 60% · disabled 40%).</li>
 *   <li>빨강(#D71921)은 위계가 아니라 신호다: 키보드의 엔터 키, 되돌릴 수 없는 동작처럼 "지금 여기"에만 쓴다.</li>
 *   <li>글꼴: 본문·소제목 Space Grotesk, 화면 이름 Old Standard TT(NType 82 대신 쓰는 세리프), 숫자·라벨(대문자) Space Mono,
 *       Doto(점 행렬)는 설정에서 켰을 때 화면 제목에.
 *       글꼴에 없는 글자(한글 등)는 시스템 글꼴로 이어 쓴다.</li>
 *   <li>그림자·그라데이션·흐림·물결·스프링 없음. 움직임은 짧은 ease-out, 위치보다 불투명도.</li>
 * </ul>
 *
 * <p>상태는 {@link com.alternative_studios.newswipe.AppTheme#of}가 맞춘다 ({@link Metro}·{@link NeuUi}와 같은 방식).
 */
public final class Nothing {
    private Nothing() {
    }

    /** Nothing 모드인지 (Metro 모드가 아니고 Nothing을 골랐을 때). */
    public static volatile boolean on;
    /** 화면 제목을 모두 Doto로 쓰는지 (설정 › 테마 › 모드의 'Doto로 제목 쓰기'). 꺼져 있으면 제목은 {@link #serif}. */
    public static volatile boolean dotTitles;
    public static boolean dark = true;

    /** 신호 빨강: 강조·되돌릴 수 없는 동작·오류. 두 모드에서 같다. */
    public static final int RED = 0xFFD71921;

    // 다크 (계기판): OLED 검정 위에 빛나는 흰 데이터. 면 색은 지침(#111111·#1A1A1A·#222222·#333333)보다 한 단계씩 밝다:
    // 지침 값은 검정과의 대비가 1.1~1.2 : 1뿐이라 실제 화면에서 카드·키가 바탕과 거의 구분되지 않았다. 카드는 여기에 1dp 테두리를 더한다.
    public static final int DARK_BLACK = 0xFF000000, DARK_SURFACE = 0xFF1C1C1C, DARK_RAISED = 0xFF262626,
            DARK_BORDER = 0xFF2C2C2C, DARK_BORDER_VISIBLE = 0xFF404040, DARK_DISABLED = 0xFF666666,
            DARK_SECONDARY = 0xFF999999, DARK_PRIMARY = 0xFFE8E8E8, DARK_DISPLAY = 0xFFFFFFFF;
    // 라이트 (인쇄된 기술 설명서): 회백색 종이 위의 검은 잉크, 카드는 흰 종이.
    public static final int LIGHT_BLACK = 0xFFF5F5F5, LIGHT_SURFACE = 0xFFFFFFFF, LIGHT_RAISED = 0xFFF0F0F0,
            LIGHT_BORDER = 0xFFE8E8E8, LIGHT_BORDER_VISIBLE = 0xFFCCCCCC, LIGHT_DISABLED = 0xFF999999,
            LIGHT_SECONDARY = 0xFF666666, LIGHT_PRIMARY = 0xFF1A1A1A, LIGHT_DISPLAY = 0xFF000000;

    /** 지금 모드의 토큰 (바탕 · 카드 · 한 단계 위 · 구분선 · 보이는 테두리 · 흐린 글자 · 옅은 글자 · 본문 · 제목). */
    public static int black = DARK_BLACK, surface = DARK_SURFACE, raised = DARK_RAISED, border = DARK_BORDER,
            borderVisible = DARK_BORDER_VISIBLE, disabled = DARK_DISABLED, secondary = DARK_SECONDARY,
            primary = DARK_PRIMARY, display = DARK_DISPLAY;

    public static void set(boolean enabled, boolean isDark) {
        on = enabled;
        dark = isDark;
        black = isDark ? DARK_BLACK : LIGHT_BLACK;
        surface = isDark ? DARK_SURFACE : LIGHT_SURFACE;
        raised = isDark ? DARK_RAISED : LIGHT_RAISED;
        border = isDark ? DARK_BORDER : LIGHT_BORDER;
        borderVisible = isDark ? DARK_BORDER_VISIBLE : LIGHT_BORDER_VISIBLE;
        disabled = isDark ? DARK_DISABLED : LIGHT_DISABLED;
        secondary = isDark ? DARK_SECONDARY : LIGHT_SECONDARY;
        primary = isDark ? DARK_PRIMARY : LIGHT_PRIMARY;
        display = isDark ? DARK_DISPLAY : LIGHT_DISPLAY;
    }

    /** 제목색(display) 위에 얹는 글자색: 다크는 검정, 라이트는 흰색 (뒤집힌 칸·켜진 스위치 손잡이). */
    public static int onDisplay() {
        return dark ? 0xFF000000 : 0xFFFFFFFF;
    }

    /** 칸 막대의 빈 칸 색 (다크는 구분선 색, 라이트는 #E0E0E0). */
    public static int segmentEmpty() {
        return dark ? DARK_BORDER : 0xFFE0E0E0;
    }

    /** 누르는 동안 덮는 색: 글자색을 옅게 (스프링·물결 없이 바로). */
    public static int pressTint() {
        return (primary & 0x00FFFFFF) | (dark ? 0x1F000000 : 0x14000000);
    }

    // ---------------------------------------------------------------- 움직임

    /** cubic-bezier(0.25, 0.1, 0.25, 1): 가벼운 ease-out. 스프링·되튐은 쓰지 않는다. */
    public static final Interpolator EASE = new PathInterpolator(0.25f, 0.1f, 0.25f, 1f);
    /** 작은 움직임 (스위치·칸 고르기·누름)과 전환의 시간. */
    public static final int MICRO_MS = 200, TRANSITION_MS = 300;

    // ---------------------------------------------------------------- 글꼴

    private static Typeface grotesk, medium, mono, dot, serif;

    private static Typeface font(Context c, int id, Typeface fallback) {
        try {
            Typeface t = c.getResources().getFont(id);
            return t != null ? t : fallback;
        } catch (RuntimeException e) {   // 리소스가 없거나 읽지 못하면 시스템 글꼴
            return fallback;
        }
    }

    /** Space Grotesk Regular: 본문·항목 이름·제목. */
    public static Typeface grotesk(Context c) {
        if (grotesk == null) grotesk = font(c, R.font.nothing_grotesk, Typeface.DEFAULT);
        return grotesk;
    }

    /** Space Grotesk Medium: 굵은 글자 대신 (Nothing은 Bold를 거의 쓰지 않는다). */
    public static Typeface medium(Context c) {
        if (medium == null) medium = font(c, R.font.nothing_grotesk_medium, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return medium;
    }

    /** Space Mono Regular: 숫자·값·대문자 라벨·버튼. */
    public static Typeface mono(Context c) {
        if (mono == null) mono = font(c, R.font.nothing_mono, Typeface.MONOSPACE);
        return mono;
    }

    /** Doto (둥근 점, 700): 화면에 한 번뿐인 큰 제목. 대문자·숫자·몇 가지 기호만 담겨 있다. */
    public static Typeface dot(Context c) {
        if (dot == null) dot = font(c, R.font.nothing_dot, mono(c));
        return dot;
    }

    /**
     * Old Standard TT (획을 조금 굵게, 글자 사이를 좁게 고친 것, tools/generate_nothing_serif.py): 설정 화면의 이름 같은
     * 큰 제목. Nothing이 제목에 쓰는 NType 82(Century 계열 타자기 활자에서 온 세리프, 라이선스상 앱에 넣을 수 없다)와
     * 글자 모양이 가장 가까운 OFL 글꼴이다.
     */
    public static Typeface serif(Context c) {
        if (serif == null) serif = font(c, R.font.nothing_serif, grotesk(c));
        return serif;
    }

    /** 앱에 넣은 Doto에 담긴 기호 (대문자·숫자 말고). tools/generate_nothing_dot.py의 TEXT와 같아야 한다. */
    static final String DOT_SYMBOLS = " %+-./:[]_!\"#&'(),;?@*·–—‘’“”…";

    /** Doto 글꼴에 담긴 글자만으로 된 글인지 (아니면 점 행렬로 쓰지 않는다: 한글 등은 Doto에 없다). */
    public static boolean dotCovers(CharSequence s) {
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            boolean ok = (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9') || DOT_SYMBOLS.indexOf(ch) >= 0;
            if (!ok) return false;
        }
        return true;
    }

    /** 대문자 라벨의 자간 (em). */
    public static final float LABEL_TRACKING = 0.08f;

    /**
     * 글자의 크기·글꼴을 바꾸되, 설정 검색이 항목 이름·소제목을 글자 크기로 가려내므로 원래 크기(logicalSp)를 남겨 둔다
     * (Metro와 같은 태그를 쓰므로 검색은 {@link Metro#searchPx}로 읽는다).
     */
    public static void text(TextView t, float sp, Typeface face, float logicalSp) {
        t.setTag(R.id.metro_search_px, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, logicalSp,
                t.getResources().getDisplayMetrics()));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(face);
    }

    /**
     * 글자 크기·글꼴만 바꾸고, 바꾸기 전 크기를 설정 검색용으로 남긴다 (이미 남겨 둔 크기가 있으면 그대로 둔다).
     */
    public static void resize(TextView t, float sp, Typeface face) {
        if (!(t.getTag(R.id.metro_search_px) instanceof Float)) t.setTag(R.id.metro_search_px, t.getTextSize());
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (face != null) t.setTypeface(face);
    }

    /**
     * 계기판 라벨: Space Mono, 대문자(보이는 모양만 바꾼다: 글 자체는 그대로라 검색·접근성은 원래 글을 쓴다), 넓은 자간.
     * @param logicalSp 설정 검색이 볼 원래 크기 (0이면 남기지 않는다)
     */
    public static void label(TextView t, float sp, float logicalSp) {
        if (logicalSp > 0) {
            text(t, sp, mono(t.getContext()), logicalSp);
        } else {
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
            t.setTypeface(mono(t.getContext()));
        }
        t.setAllCaps(true);
        t.setLetterSpacing(LABEL_TRACKING);
    }

    // ---------------------------------------------------------------- 바탕

    /** 모서리 r(px)의 면. stroke가 0이면 테두리 없이. */
    public static GradientDrawable box(int fill, int stroke, float strokePx, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        if (strokePx > 0) g.setStroke(Math.max(1, Math.round(strokePx)), stroke);
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** 알약 모양 (버튼·칩). */
    public static GradientDrawable pill(int fill, int stroke, float strokePx) {
        return box(fill, stroke, strokePx, 999f * 4);
    }

    /**
     * 누르는 동안 content 위에 같은 모양(모서리 radiusPx)으로 pressColor를 덮는다. 물결 없이 바로 바뀌고 떼면 짧게 사라진다
     * ("click, not swoosh"). content가 null이면 평소에는 투명하다.
     */
    public static Drawable pressed(int pressColor, Drawable content, float radiusPx) {
        StateListDrawable s = new StateListDrawable();
        Drawable over = box(pressColor, 0, 0, radiusPx);
        Drawable normal = content != null ? content : new android.graphics.drawable.ColorDrawable(0);
        Drawable down = content != null
                ? new LayerDrawable(new Drawable[]{content.getConstantState() != null
                        ? content.getConstantState().newDrawable().mutate() : content, over})
                : over;
        s.addState(new int[]{android.R.attr.state_pressed}, down);
        s.addState(new int[0], normal);
        s.setExitFadeDuration(150);
        return s;
    }

    /**
     * 입력란: 밑줄 하나 (보이는 테두리 색), 입력 중에는 본문색. 바탕은 없다. 커서·선택 색도 본문색으로.
     */
    public static void textField(EditText e) {
        Context c = e.getContext();
        int line = Math.max(1, Ui.dp(c, 1));
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, underline(primary, line));
        s.addState(new int[0], underline(borderVisible, line));
        e.setBackground(s);
        e.setBackgroundTintList(null);
        e.setTextColor(primary);
        e.setHintTextColor(disabled);
        e.setTypeface(grotesk(c));
        e.setHighlightColor((primary & 0x00FFFFFF) | 0x40000000);
        e.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 10));
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            GradientDrawable cursor = new GradientDrawable();
            cursor.setColor(primary);
            cursor.setSize(Math.max(1, Ui.dp(c, 1.5f)), 1);
            e.setTextCursorDrawable(cursor);
        }
    }

    /** 아래쪽에만 굵기 px의 선을 긋는 바탕. */
    private static Drawable underline(int color, int px) {
        GradientDrawable lineD = new GradientDrawable();
        lineD.setColor(color);
        LayerDrawable l = new LayerDrawable(new Drawable[]{lineD});
        l.setLayerGravity(0, android.view.Gravity.BOTTOM | android.view.Gravity.FILL_HORIZONTAL);
        l.setLayerHeight(0, px);
        return l;
    }

    /**
     * 체크 상자(모서리 2dp 네모)·라디오(동그라미): 꺼지면 1.5dp 흐린 글자색 테두리만, 켜지면 제목색으로 채우고 체크는 바탕색 선, 라디오는 가운데 점.
     * 누르는 동안 테두리가 본문색으로 밝아진다 (모양은 바뀌지 않는다).
     */
    public static final class Check extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path mark = new android.graphics.Path();
        private final RectF r = new RectF();
        private final boolean radio;
        private final int size;
        private boolean checked, down, enabled = true;

        public Check(Context c, boolean radio) {
            this.radio = radio;
            size = Ui.dp(c, 20);
        }

        @Override
        public boolean isStateful() {
            return true;
        }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean ch = false, dn = false, en = false;
            for (int s : state) {
                if (s == android.R.attr.state_checked) ch = true;
                else if (s == android.R.attr.state_pressed) dn = true;
                else if (s == android.R.attr.state_enabled) en = true;
            }
            boolean changed = ch != checked || dn != down || en != enabled;
            checked = ch;
            down = dn;
            enabled = en;
            if (changed) invalidateSelf();
            return changed;
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float s = Math.min(b.width(), b.height()) * 0.8f;
            float cx = b.exactCenterX(), cy = b.exactCenterY();
            float stroke = s * 0.075f;
            r.set(cx - s / 2f + stroke / 2f, cy - s / 2f + stroke / 2f, cx + s / 2f - stroke / 2f, cy + s / 2f - stroke / 2f);
            float rad = radio ? r.width() / 2f : s * 0.12f;
            int a = enabled ? 255 : 102;   // 쓸 수 없는 상자는 40%로 흐리게
            if (checked && !radio) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(display);
                paint.setAlpha(a);
                c.drawRoundRect(r, rad, rad, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke * 1.3f);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(onDisplay());
                paint.setAlpha(a);
                mark.rewind();
                mark.moveTo(cx - s * 0.22f, cy + s * 0.01f);
                mark.lineTo(cx - s * 0.06f, cy + s * 0.17f);
                mark.lineTo(cx + s * 0.24f, cy - s * 0.15f);
                c.drawPath(mark, paint);
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setColor(checked ? display : down ? primary : disabled);   // 꺼진 테두리도 바탕과 3:1 넘게 대비
                paint.setAlpha(a);
                c.drawRoundRect(r, rad, rad, paint);
                if (checked) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(display);
                    paint.setAlpha(a);
                    c.drawCircle(cx, cy, s * 0.22f, paint);
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
