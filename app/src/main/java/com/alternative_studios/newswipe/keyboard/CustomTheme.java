package com.alternative_studios.newswipe.keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 사용자가 직접 꾸미는 키보드 테마 (내 테마). 색 여덟 가지(바탕, 글자 키, 기능키, 키 글자, 강조, 테두리, 숫자 줄, 도구 막대 버튼)를
 * 라이트·다크 모드마다 하나씩,
 * 키 모양(형태 {@link KeyShape}, 키 배경 채우기, 테두리 두께, 모서리 곡률, 그림자, 굵은 글자)을 하나 담는다. 눌린 키·힌트·말풍선 색처럼
 * 고르지 않는 색은 고른 색에서 알아서 만든다 ({@link KeyboardTheme}가 쓴다).
 *
 * <p>라이트 모드 색이 기본이다. 다크 모드 색은 따로 고르지 않으면 라이트 색을 어둡게 옮긴 색({@link #autoDark})이고, 색마다 따로 고를 수
 * 있다 ({@link #withDarkColor}). 바탕이 이미 어두운 테마는 다크 모드에서도 같은 색이다. 키보드는 앱의 라이트/다크 모드를 따라
 * {@link #forMode}로 고른 쪽의 색을 쓴다.
 *
 * <p>쓰고 있는 내 테마는 설정에 {@link #PREFIX}로 시작하는 값으로 저장한다. 값을 읽을 때는 타입과 범위를 확인하고, 없거나 잘못된 값은
 * 기본값({@link #DEFAULT})으로 둔다. 다크 모드 색은 따로 고른 색만 저장한다.
 *
 * <p>숫자 줄과 도구 막대 버튼 색은 따로 고르지 않으면 각각 글자 키·기능키 색을 따른다 ({@link #ownColor}). 따로 고른 색만 저장하므로
 * 예전에 저장한 테마는 전과 똑같이 그려진다. 키 배경을 칠하지 않는 테마에서는 면이 없으므로 따로 고른 색을 숫자 줄 글자·도구 막대
 * 아이콘 색으로 쓴다 ({@link KeyboardTheme}).
 *
 * <p>Android API를 쓰지 않아 순수 JUnit으로 시험한다 (색 계산도 직접 한다).
 */
public final class CustomTheme {
    /** 설정 값 이름의 앞말. */
    public static final String PREFIX = "theme_c_";
    public static final String BACKGROUND = PREFIX + "bg", KEY = PREFIX + "key", FUNCTION = PREFIX + "fn",
            TEXT = PREFIX + "text", ACCENT = PREFIX + "accent", BORDER_COLOR = PREFIX + "border_color",
            FILL = PREFIX + "fill", BORDER = PREFIX + "border_q", RADIUS = PREFIX + "radius",
            SHADOW = PREFIX + "shadow", BOLD = PREFIX + "bold", SHAPE = PREFIX + "shape",
            LINE = PREFIX + "line", LINE_LEN = PREFIX + "line_len", LINE_ROUND = PREFIX + "line_round",
            NUMBER = PREFIX + "num", TOOLBAR = PREFIX + "toolbar";
    /** 다크 모드 색 이름의 앞말 (따로 고른 색만 저장한다): 예 "theme_c_dark_bg". */
    public static final String DARK_PREFIX = PREFIX + "dark_";
    /** 예전 테두리 두께 (dp 단위). 읽을 때만 쓴다: {@link #BORDER}(0.25dp 단위)가 없으면 이 값의 네 배. */
    static final String BORDER_DP_OLD = PREFIX + "border";
    /** 예전 키 배경 진하기 (%). 읽을 때만 쓴다: {@link #FILL}이 없고 이 값이 0이면 배경 없는 키. */
    static final String KEY_ALPHA_OLD = PREFIX + "key_alpha";

    /** 색 칸 (편집 화면의 차례). */
    public static final int SLOT_BACKGROUND = 0, SLOT_KEY = 1, SLOT_FUNCTION = 2, SLOT_TEXT = 3, SLOT_ACCENT = 4,
            SLOT_BORDER = 5, SLOT_NUMBER = 6, SLOT_TOOLBAR = 7;
    public static final int SLOTS = 8;
    /** 따로 고르지 않으면 다른 칸을 따르는 칸 (숫자 줄 → 글자 키, 도구 막대 버튼 → 기능키). */
    private static final int LINKED_MASK = (1 << SLOT_NUMBER) | (1 << SLOT_TOOLBAR);
    private static final String[] SLOT_KEYS = {BACKGROUND, KEY, FUNCTION, TEXT, ACCENT, BORDER_COLOR, NUMBER, TOOLBAR};

    /** 범위. */
    public static final int MAX_BORDER = 4, MAX_RADIUS = 24, MIN_SHADOW_ON = 10;
    /** 테두리 두께의 단위 수: 0.25dp씩, 최대 {@link #MAX_BORDER}dp. */
    public static final int BORDER_STEPS_PER_DP = 4, MAX_BORDER_Q = MAX_BORDER * BORDER_STEPS_PER_DP;
    /** 밑줄 형태의 막대 두께: 0.5dp 단위로 1dp~6dp, 기본 2dp. */
    public static final int LINE_STEPS_PER_DP = 2, MIN_LINE_Q = 2, MAX_LINE_Q = 12, DEFAULT_LINE_Q = 4;
    /** 밑줄 형태의 막대 길이: 키 너비의 %, 5%씩 20%~100%, 기본 55%. */
    public static final int MIN_LINE_LEN = 20, MAX_LINE_LEN = 100, DEFAULT_LINE_LEN = 55;

    /** 키보드 바탕 (라이트 모드). */
    public final int background;
    /** 글자 키 면 (라이트 모드). */
    public final int key;
    /** 기능키 면 (Shift·⌫·기호·스페이스바 등, 라이트 모드). */
    public final int function;
    /** 키 글자·아이콘 (라이트 모드). */
    public final int text;
    /** 강조색 키 (엔터, Shift 고정, 라이트 모드). */
    public final int accent;
    /** 키 테두리 (두께가 0이면 쓰지 않는다, 라이트 모드). */
    public final int borderColor;
    /** 숫자 줄 키 면 (라이트 모드, 따로 고르지 않으면 글자 키 색). */
    public final int number;
    /** 도구 막대 버튼 면 (라이트 모드, 따로 고르지 않으면 기능키 색). */
    public final int toolbar;
    /** 라이트 모드에서 따로 고른 숫자 줄·도구 막대 색 (칸마다, ownMask의 그 비트가 켜진 칸만 쓴다. 나머지는 0). */
    private final int[] own;
    private final int ownMask;
    /** 키 배경을 칠하는지 (false면 테두리·글자만). */
    public final boolean filled;
    /** 키 테두리 두께, 0.25dp 단위 (0 = 없음, 4 = 1dp). dp로는 {@link #borderDp()}. */
    public final int borderQ;
    /** 키 모서리 곡률 dp. */
    public final int radiusDp;
    /** 키 그림자 세기 % (0 = 없음, 아니면 10~100). */
    public final int shadow;
    /** 키 글자를 굵게. */
    public final boolean bold;
    /** 키 형태 ({@link KeyShape#ROUNDED} 등). */
    public final int shape;
    /** 밑줄 형태의 막대 두께, 0.5dp 단위 ({@link #lineDp()}). 다른 형태는 쓰지 않는다. */
    public final int lineQ;
    /** 밑줄 형태의 막대 길이, 키 너비의 % ({@link #lineFraction()}). */
    public final int lineLen;
    /** 밑줄 형태의 막대 끝을 둥글리는지 (아니면 네모난 막대). */
    public final boolean lineRound;
    /** 다크 모드에 따로 고른 색 (칸마다, darkMask의 그 비트가 켜진 칸만 쓴다). */
    private final int[] darkColors;
    private final int darkMask;
    /** 다크 모드 색 (따로 고른 색, 아니면 자동). */
    private final int[] darkResolved;

    /** 테두리 두께를 dp로 주는 짧은 꼴 (형태는 둥근 사각형): 추천 스타일과 시험에서 쓴다. */
    public CustomTheme(int background, int key, int function, int text, int accent, int borderColor, boolean filled,
                       int borderDp, int radiusDp, int shadow, boolean bold) {
        this(background, key, function, text, accent, borderColor, filled, borderDp * BORDER_STEPS_PER_DP, radiusDp, shadow,
                bold, KeyShape.ROUNDED);
    }

    /** @param borderQ 테두리 두께 (0.25dp 단위) */
    public CustomTheme(int background, int key, int function, int text, int accent, int borderColor, boolean filled,
                       int borderQ, int radiusDp, int shadow, boolean bold, int shape) {
        this(new int[]{background, key, function, text, accent, borderColor, 0, 0}, 0, new int[SLOTS], 0, filled, borderQ,
                radiusDp, shadow, bold, shape, DEFAULT_LINE_Q, DEFAULT_LINE_LEN, true);
    }

    /**
     * @param light    라이트 모드 색 (칸 차례, 여섯 칸이면 숫자 줄·도구 막대는 따른다)
     * @param ownMask  light의 숫자 줄·도구 막대 칸을 따로 골랐는지 (비트)
     */
    private CustomTheme(int[] light, int ownMask, int[] dark, int darkMask, boolean filled, int borderQ, int radiusDp,
                        int shadow, boolean bold, int shape, int lineQ, int lineLen, boolean lineRound) {
        this.background = opaque(light[0]);
        this.key = opaque(light[1]);
        this.function = opaque(light[2]);
        this.text = opaque(light[3]);
        this.accent = opaque(light[4]);
        this.borderColor = opaque(light[5]);
        this.ownMask = light.length >= SLOTS ? ownMask & LINKED_MASK : 0;
        this.own = new int[SLOTS];
        for (int i = SLOT_NUMBER; i < SLOTS; i++) if ((this.ownMask & (1 << i)) != 0) own[i] = opaque(light[i]);
        this.number = ownColor(SLOT_NUMBER) ? own[SLOT_NUMBER] : key;
        this.toolbar = ownColor(SLOT_TOOLBAR) ? own[SLOT_TOOLBAR] : function;
        this.filled = filled;
        this.borderQ = clamp(borderQ, 0, MAX_BORDER_Q);
        this.radiusDp = clamp(radiusDp, 0, MAX_RADIUS);
        int s = clamp(shadow, 0, 100);
        this.shadow = s == 0 ? 0 : Math.max(MIN_SHADOW_ON, s);
        this.bold = bold;
        this.shape = KeyShape.valid(shape) ? shape : KeyShape.ROUNDED;
        this.lineQ = clamp(lineQ, MIN_LINE_Q, MAX_LINE_Q);
        this.lineLen = clamp(lineLen, MIN_LINE_LEN, MAX_LINE_LEN);
        this.lineRound = lineRound;
        this.darkMask = darkMask & ((1 << SLOTS) - 1);
        this.darkColors = new int[SLOTS];
        int[] auto = autoDark(lightColors());
        this.darkResolved = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            boolean mine = (this.darkMask & (1 << i)) != 0;
            darkColors[i] = mine ? opaque(dark[i]) : 0;
            // 숫자 줄·도구 막대: 라이트에서도 따로 고르지 않았으면 다크 모드의 글자 키·기능키 색을 따른다
            darkResolved[i] = mine ? darkColors[i] : linked(i) && !ownColor(i) ? darkResolved[linkOf(i)] : auto[i];
            // 면이 없으면(숫자 줄: 키 배경 없음, 도구 막대: 키 배경 없음·밑줄 형태) 따로 고른 색은 글자·아이콘 색이므로 어두운
            // 바탕에서 잘 보이게 옮긴다
            boolean noFace = !filled || (i == SLOT_TOOLBAR && this.shape == KeyShape.UNDERLINE);
            if (!mine && linked(i) && ownColor(i) && noFace) darkResolved[i] = readableOn(own[i], darkResolved[SLOT_BACKGROUND]);
        }
    }

    /** 바탕 bg 위의 글자로 쓸 색: 대비가 낮으면 흰색(어두운 바탕)이나 검정(밝은 바탕) 쪽으로 옮긴다. */
    private static int readableOn(int c, int bg) {
        int toward = luminance(bg) < 0.2 ? 0xFFFFFFFF : 0xFF000000;
        int out = c;
        for (int i = 1; i <= 10 && contrast(out, bg) < 3.5; i++) out = blend(c, toward, i * 0.1f);
        return out;
    }

    /** 따로 고르지 않으면 다른 칸을 따르는 칸인지 (숫자 줄·도구 막대 버튼). */
    public static boolean linked(int slot) {
        return (LINKED_MASK & (1 << slot)) != 0;
    }

    /** 따르는 칸 (숫자 줄 → 글자 키, 도구 막대 버튼 → 기능키). 따르지 않는 칸은 그대로. */
    public static int linkOf(int slot) {
        return slot == SLOT_NUMBER ? SLOT_KEY : slot == SLOT_TOOLBAR ? SLOT_FUNCTION : slot;
    }

    /** 라이트 모드에서 숫자 줄·도구 막대 칸의 색을 따로 골랐는지 (아니면 글자 키·기능키를 따른다). 다른 칸은 늘 true. */
    public boolean ownColor(int slot) {
        return !linked(slot) || (ownMask & (1 << slot)) != 0;
    }

    /** dark면 다크 모드에서 이 칸이 따로 정한 색인지 (따로 고른 다크 색이거나 라이트에서 따로 고른 색을 옮긴 것). */
    public boolean ownColor(int slot, boolean dark) {
        return ownColor(slot) || (dark && darkCustom(slot));
    }

    /** 0.25dp 단위 두께를 "1.25dp"처럼 (끝의 0은 뺀다). */
    public static String borderText(int q) {
        int whole = q / BORDER_STEPS_PER_DP, frac = q % BORDER_STEPS_PER_DP * (100 / BORDER_STEPS_PER_DP);
        String f = frac == 0 ? "" : frac % 10 == 0 ? "." + frac / 10 : "." + frac;
        return whole + f + "dp";
    }

    /** 테두리 두께 dp (0 = 없음). */
    public float borderDp() {
        return borderQ / (float) BORDER_STEPS_PER_DP;
    }

    /** 라이트 모드 색 (칸 차례, 숫자 줄·도구 막대는 따르는 색까지 푼 색). */
    private int[] lightColors() {
        return new int[]{background, key, function, text, accent, borderColor, number, toolbar};
    }

    /** 저장된 라이트 모드 색 (따로 고르지 않은 숫자 줄·도구 막대 칸은 0). */
    private int[] rawLight() {
        return new int[]{background, key, function, text, accent, borderColor, own[SLOT_NUMBER], own[SLOT_TOOLBAR]};
    }

    /** 모양 값만 바꾼 새 테마 (색은 그대로). */
    private CustomTheme look(boolean fill, int bq, int rad, int sh, boolean b, int shp) {
        return new CustomTheme(rawLight(), ownMask, darkColors, darkMask, fill, bq, rad, sh, b, shp, lineQ, lineLen, lineRound);
    }

    /** 색만 바꾼 새 테마 (모양은 그대로). */
    private CustomTheme colors(int[] light, int lightOwn, int[] dark, int dMask) {
        return new CustomTheme(light, lightOwn, dark, dMask, filled, borderQ, radiusDp, shadow, bold, shape, lineQ, lineLen, lineRound);
    }

    /** NewSwipe 기본 모드의 라이트·다크 색 (칸 차례). DEFAULT보다 먼저 정해야 한다 (DEFAULT를 만들 때 autoDark가 읽는다). */
    private static final int[] DEFAULT_LIGHT = {0xFFE6E8EC, 0xFFFFFFFF, 0xFFCDD1D8, 0xFF1D1E21, 0xFF2F62E8, 0xFFB4BAC4};
    private static final int[] DEFAULT_DARK = {0xFF1B1C1F, 0xFF3A3B40, 0xFF2A2B2F, 0xFFECECEF, 0xFF7FA6FF, 0xFF55575D};
    /** 처음 만드는 테마의 기본 모양: NewSwipe 기본 모드와 같은 색 (다크 모드도), 꽉 찬 키, 테두리 없음. */
    public static final CustomTheme DEFAULT = new CustomTheme(DEFAULT_LIGHT[0], DEFAULT_LIGHT[1], DEFAULT_LIGHT[2],
            DEFAULT_LIGHT[3], DEFAULT_LIGHT[4], DEFAULT_LIGHT[5], true, 0, 7, 0, false);

    // ---------------------------------------------------------------- 색

    /** 라이트 모드 색. */
    public int color(int slot) {
        switch (slot) {
            case SLOT_BACKGROUND: return background;
            case SLOT_KEY: return key;
            case SLOT_FUNCTION: return function;
            case SLOT_TEXT: return text;
            case SLOT_ACCENT: return accent;
            case SLOT_BORDER: return borderColor;
            case SLOT_NUMBER: return number;
            case SLOT_TOOLBAR: return toolbar;
            default: throw new IllegalArgumentException("slot " + slot);
        }
    }

    /** dark면 다크 모드 색(따로 고른 색, 아니면 라이트 색을 옮긴 자동 색), 아니면 라이트 모드 색. */
    public int color(int slot, boolean dark) {
        if (!dark) return color(slot);
        if (slot < 0 || slot >= SLOTS) throw new IllegalArgumentException("slot " + slot);
        return darkResolved[slot];
    }

    /** 다크 모드에서 이 칸의 색을 따로 골랐는지 (아니면 자동). */
    public boolean darkCustom(int slot) {
        return (darkMask & (1 << slot)) != 0;
    }

    /** 다크 모드 색을 하나라도 따로 골랐는지. */
    public boolean hasDarkColors() {
        return darkMask != 0;
    }

    /** 라이트 모드 색을 바꾼다 (자동인 다크 모드 색, 따르는 숫자 줄·도구 막대 색은 따라 바뀐다). */
    public CustomTheme withColor(int slot, int c) {
        if (slot < 0 || slot >= SLOTS) throw new IllegalArgumentException("slot " + slot);
        int[] light = rawLight();
        light[slot] = c;
        return colors(light, linked(slot) ? ownMask | (1 << slot) : ownMask, darkColors, darkMask);
    }

    /** 다크 모드 색을 따로 고른다. */
    public CustomTheme withDarkColor(int slot, int c) {
        if (slot < 0 || slot >= SLOTS) throw new IllegalArgumentException("slot " + slot);
        int[] dark = darkColors.clone();
        dark[slot] = c;
        return colors(rawLight(), ownMask, dark, darkMask | (1 << slot));
    }

    /**
     * 숫자 줄·도구 막대 칸을 따로 고르지 않은 상태로 되돌린다: 라이트 모드면 글자 키·기능키 색을 따르고, 다크 모드면 자동 (라이트에서
     * 따로 골랐으면 그 색을 옮긴 색, 아니면 다크 모드의 글자 키·기능키 색).
     */
    public CustomTheme withLinked(int slot, boolean dark) {
        if (!linked(slot)) throw new IllegalArgumentException("slot " + slot);
        if (dark) {
            int[] d = darkColors.clone();
            d[slot] = 0;
            return colors(rawLight(), ownMask, d, darkMask & ~(1 << slot));
        }
        int[] light = rawLight();
        light[slot] = 0;
        return colors(light, ownMask & ~(1 << slot), darkColors, darkMask);
    }

    /** dark면 {@link #withDarkColor}, 아니면 {@link #withColor}. */
    public CustomTheme withColor(int slot, int c, boolean dark) {
        return dark ? withDarkColor(slot, c) : withColor(slot, c);
    }

    /** 다크 모드 색을 모두 자동으로 되돌린다. */
    public CustomTheme withDarkAuto() {
        return colors(rawLight(), ownMask, new int[SLOTS], 0);
    }

    /**
     * 한 모드의 색 여섯 가지(바탕~테두리)를 한꺼번에 (다크 모드면 모두 따로 고른 색이 된다). 숫자 줄·도구 막대는 그 모드에서 따로
     * 고르지 않은 상태로 되돌려 새 글자 키·기능키 색을 따르게 한다.
     */
    public CustomTheme withPalette(int[] palette, boolean dark) {
        int[] p = new int[SLOTS];
        System.arraycopy(palette, 0, p, 0, SLOT_NUMBER);
        if (!dark) {
            int[] d = darkColors.clone();
            int dMask = darkMask;
            return colors(p, 0, d, dMask);
        }
        int[] d = p.clone();
        int dMask = (1 << SLOT_NUMBER) - 1;
        // 라이트에서 따로 고른 숫자 줄·도구 막대 색이 있으면 다크에서는 새 글자 키·기능키 색으로 정한다
        for (int i = SLOT_NUMBER; i < SLOTS; i++) {
            if (ownColor(i)) {
                d[i] = p[linkOf(i)];
                dMask |= 1 << i;
            }
        }
        return colors(rawLight(), ownMask, d, dMask);
    }

    /**
     * 키보드가 쓸 테마: dark면 다크 모드 색을 라이트 자리에 넣은 테마(그 테마의 다크 모드 색은 자동), 아니면 그대로.
     * 그리는 쪽(KeyboardTheme, ThemeArt)은 늘 라이트 자리의 색을 읽는다.
     */
    public CustomTheme forMode(boolean dark) {
        if (!dark) return this;
        int mine = 0;   // 다크 모드에서 따로 정한 숫자 줄·도구 막대 색이면 그 칸도 따로 고른 색으로 옮긴다
        for (int i = SLOT_NUMBER; i < SLOTS; i++) if (ownColor(i, true)) mine |= 1 << i;
        return colors(darkResolved, mine, new int[SLOTS], 0);
    }

    /**
     * 라이트 모드 색으로 만드는 다크 모드 색. 바탕이 이미 어두우면 그대로 쓴다. 아니면 색상(빛깔)은 두고 밝기를 NewSwipe 다크 모드처럼
     * 바꾼다: 바탕은 아주 어둡게, 글자 키는 바탕보다 밝게, 기능키는 그 사이, 글자는 밝게. 같은 색이던 칸(글자만 있는 키처럼 키 면과
     * 바탕이 같은 색)은 다크에서도 같은 색이다. 강조색은 어두운 바탕에서 잘 보이면 그대로, 아니면 밝게.
     */
    public static int[] autoDark(int[] light) {
        int bg = opaque(light[0]), k = opaque(light[1]), fn = opaque(light[2]), tx = opaque(light[3]),
                ac = opaque(light[4]), bc = opaque(light[5]);
        if (luminance(bg) < 0.2) {
            return light.length < SLOTS ? new int[]{bg, k, fn, tx, ac, bc}
                    : new int[]{bg, k, fn, tx, ac, bc, opaque(light[SLOT_NUMBER]), opaque(light[SLOT_TOOLBAR])};
        }
        int[] dl = DEFAULT_LIGHT;
        if (bg == dl[0] && k == dl[1] && fn == dl[2] && tx == dl[3] && bc == dl[5]) {
            // 기본 색이면 NewSwipe 기본 모드(다크)와 똑같이
            int[] out = DEFAULT_DARK.clone();
            if (ac != dl[4]) out[4] = darkAccent(ac, out[0]);
            return withExtras(light, out);
        }
        int bg2 = darkSurface(bg, 0.122f);
        int k2 = same(k, bg) ? bg2 : darkSurface(k, 0.25f);
        int fn2 = same(fn, bg) ? bg2 : same(fn, k) ? k2 : darkSurface(fn, 0.184f);
        int tx2 = luminance(tx) < 0.3 ? fromHsv(toHsv(tx)[0], toHsv(tx)[1] * 0.3f, 0.93f) : tx;
        int bc2 = same(bc, tx) ? tx2 : same(bc, bg) ? bg2 : same(bc, k) ? k2 : darkSurface(bc, 0.36f);
        int ac2 = darkAccent(ac, bg2);
        int[] out = {bg2, k2, fn2, tx2, ac2, bc2};
        return withExtras(light, out);
    }

    /**
     * 라이트 모드 색이 여덟 칸이면 숫자 줄·도구 막대의 다크 색을 더한다: 다른 칸과 똑같은 색이던 칸은 그 칸의 다크 색, 또렷한 색은
     * 어두운 바탕에서 잘 보이게 살려 두고, 나머지는 글자 키·기능키와의 밝기 차례를 지키며 어둡게 옮긴다 (글자 키보다 어두웠으면 다크
     * 에서도 기능키 쪽으로 더 어둡게). 여섯 칸이면 out 그대로.
     */
    private static int[] withExtras(int[] light, int[] out) {
        if (light.length < SLOTS) return out;
        int[] full = java.util.Arrays.copyOf(out, SLOTS);
        int k = opaque(light[SLOT_KEY]), fn = opaque(light[SLOT_FUNCTION]);
        for (int i = SLOT_NUMBER; i < SLOTS; i++) {
            int c = opaque(light[i]);
            int found = -1;
            for (int j : new int[]{SLOT_KEY, SLOT_FUNCTION, SLOT_BACKGROUND, SLOT_ACCENT, SLOT_TEXT, SLOT_BORDER}) {
                if (c == opaque(light[j])) {
                    found = j;
                    break;
                }
            }
            float[] hsv = toHsv(c);
            if (found >= 0) {
                full[i] = out[found];
            } else if (hsv[1] > 0.35f && hsv[2] > 0.45f) {
                full[i] = darkAccent(c, out[SLOT_BACKGROUND]);   // 또렷한 색은 살려 둔다
            } else {
                double lk = luminance(k), lf = luminance(fn), lc = luminance(c);
                float t = Math.abs(lk - lf) < 0.01 ? (i == SLOT_NUMBER ? 0f : 1f)
                        : (float) Math.max(-0.5, Math.min(1.5, (lk - lc) / (lk - lf)));
                full[i] = darkSurface(c, 0.25f + (0.184f - 0.25f) * t);
            }
        }
        return full;
    }

    /** 어두운 면: 색상은 그대로, 채도는 조금 낮추고 명도는 v로. */
    private static int darkSurface(int c, float v) {
        float[] hsv = toHsv(c);
        return fromHsv(hsv[0], Math.min(hsv[1] * 0.9f, 0.5f), v);
    }

    /** 어두운 바탕 bg에서 잘 보이는 강조색: 대비가 낮으면 흰색 쪽으로 밝힌다. */
    private static int darkAccent(int ac, int bg) {
        int c = ac;
        for (int i = 1; i <= 10 && contrast(c, bg) < 3.0; i++) c = blend(ac, 0xFFFFFFFF, i * 0.1f);
        return c;
    }

    private static boolean same(int a, int b) {
        return contrast(a, b) < 1.08;
    }

    // ---------------------------------------------------------------- 모양

    /** 키 배경을 칠하는지 (테두리는 그대로: 편집 화면은 테두리까지 함께 맞추는 {@link #withStyle}을 쓴다). */
    public CustomTheme withFilled(boolean f) {
        return look(f, borderQ, radiusDp, shadow, bold, shape);
    }

    /** 테두리 두께를 dp로. */
    public CustomTheme withBorder(int dp) {
        return withBorderQ(dp * BORDER_STEPS_PER_DP);
    }

    /** 테두리 두께를 0.25dp 단위로. */
    public CustomTheme withBorderQ(int q) {
        return look(filled, q, radiusDp, shadow, bold, shape);
    }

    public CustomTheme withRadius(int dp) {
        return look(filled, borderQ, dp, shadow, bold, shape);
    }

    public CustomTheme withShadow(int v) {
        return look(filled, borderQ, radiusDp, v, bold, shape);
    }

    public CustomTheme withBold(boolean b) {
        return look(filled, borderQ, radiusDp, shadow, b, shape);
    }

    public CustomTheme withShape(int s) {
        return look(filled, borderQ, radiusDp, shadow, bold, s);
    }

    /** 밑줄 막대 두께 (0.5dp 단위). */
    public CustomTheme withLineQ(int q) {
        return new CustomTheme(rawLight(), ownMask, darkColors, darkMask, filled, borderQ, radiusDp, shadow, bold, shape, q, lineLen, lineRound);
    }

    /** 밑줄 막대 길이 (키 너비의 %). */
    public CustomTheme withLineLen(int percent) {
        return new CustomTheme(rawLight(), ownMask, darkColors, darkMask, filled, borderQ, radiusDp, shadow, bold, shape, lineQ, percent,
                lineRound);
    }

    /** 밑줄 막대 길이 (키 너비에 대한 비율, 0.2~1). */
    public float lineFraction() {
        return lineLen / 100f;
    }

    /** 밑줄 막대 끝을 둥글릴지. */
    public CustomTheme withLineRound(boolean round) {
        return new CustomTheme(rawLight(), ownMask, darkColors, darkMask, filled, borderQ, radiusDp, shadow, bold, shape, lineQ, lineLen, round);
    }

    /** 밑줄 막대 두께 (dp). */
    public float lineDp() {
        return lineQ / (float) LINE_STEPS_PER_DP;
    }

    /** 0.5dp 단위 두께를 "2dp"·"2.5dp"처럼. */
    public static String lineText(int q) {
        return q % LINE_STEPS_PER_DP == 0 ? q / LINE_STEPS_PER_DP + "dp" : (q / (float) LINE_STEPS_PER_DP) + "dp";
    }

    /** 키 모양 (편집 화면의 네 가지 고르기): 꽉 찬 면, 면 + 테두리, 테두리만, 글자만. */
    public static final int STYLE_FILLED = 0, STYLE_FILLED_BORDER = 1, STYLE_OUTLINE = 2, STYLE_TEXT_ONLY = 3;

    /** 지금 값이 어느 키 모양에 드는지. */
    public int style() {
        if (filled) return borderQ > 0 ? STYLE_FILLED_BORDER : STYLE_FILLED;
        return borderQ > 0 ? STYLE_OUTLINE : STYLE_TEXT_ONLY;
    }

    /**
     * 키 모양을 바꾼다. 이미 그 모양에 드는 세부 값(두께)은 그대로 두고, 맞지 않는 값만 그 모양의 보통 값으로 바꾼다.
     * 테두리를 처음 켜면 테두리 색이 바탕·키에 묻히지 않게 글자 색 쪽으로 정한다 (두 모드 모두).
     */
    public CustomTheme withStyle(int style) {
        boolean face = style == STYLE_FILLED || style == STYLE_FILLED_BORDER;
        boolean line = style == STYLE_FILLED_BORDER || style == STYLE_OUTLINE;
        int border = line ? (borderQ > 0 ? borderQ : BORDER_STEPS_PER_DP) : 0;
        int[] light = rawLight();
        int[] dark = darkColors.clone();
        if (line && borderQ == 0) {
            light[SLOT_BORDER] = visibleBorder(lightColors(), face);
            if (darkCustom(SLOT_BORDER)) dark[SLOT_BORDER] = visibleBorder(darkResolved, face);
        }
        return new CustomTheme(light, ownMask, dark, darkMask, face, border, radiusDp, face ? shadow : 0, bold, shape, lineQ,
                lineLen, lineRound);
    }

    /** 테두리를 처음 켤 때의 테두리 색: 지금 색이 바탕·키에 묻히면 글자 색 쪽으로. */
    private static int visibleBorder(int[] p, boolean face) {
        int bc = p[SLOT_BORDER];
        if (contrast(bc, p[SLOT_BACKGROUND]) < 1.6 || (face && contrast(bc, p[SLOT_KEY]) < 1.3)) {
            bc = blend(p[SLOT_TEXT], face ? p[SLOT_KEY] : p[SLOT_BACKGROUND], face ? 0.55f : 0.25f);
        }
        return bc;
    }

    // ---------------------------------------------------------------- 만들어 쓰는 색 (라이트 자리의 색으로: forMode 뒤에 쓴다)

    /** 어두운 테마인지 (바탕이 어두우면): 다크 모드처럼 그림자를 짙게, 패널을 어두운 모양으로 그린다. */
    public boolean dark() {
        return luminance(background) < 0.2;
    }

    /** 키 면의 알파 (0~255): 배경을 칠하면 255, 아니면 0. */
    public int faceAlpha() {
        return filled ? 255 : 0;
    }

    /** 글자 키 면이 실제로 보이는 색: 배경이 없으면 바탕. */
    public int keyOnBackground() {
        return filled ? key : background;
    }

    /** 눌린 키 면: 키 면을 글자 색 쪽으로 조금 (밝은 면은 어둡게, 어두운 면은 밝게 보인다). */
    public int keyPressed() {
        return blend(key, text, 0.18f);
    }

    /** 힌트 글자: 글자 색과 키 면의 가운데쯤. */
    public int hint() {
        return blend(text, keyOnBackground(), 0.42f);
    }

    /** 누름 말풍선·길게 누르기 창의 면 (늘 불투명). 키 배경이 없거나 바탕과 구분되지 않으면 글자 색 쪽으로 조금 띄운다. */
    public int popup() {
        int p = keyOnBackground();
        if (contrast(p, background) < 1.15) p = blend(p, text, 0.12f);
        return p;
    }

    /** 말풍선 테두리·구분선. 키 테두리가 있으면 그 색, 없으면 바탕과 글자 사이의 옅은 색. */
    public int divider() {
        return borderQ > 0 ? borderColor : blend(background, text, 0.18f);
    }

    /** 강조색 위의 글자: 흰색과 짙은 회색 가운데 대비가 큰 쪽. */
    public int onAccent() {
        return onColor(accent);
    }

    /** 색 c 위에 쓸 글자 색 (흰색 또는 짙은 회색). */
    public static int onColor(int c) {
        return contrast(c, 0xFFFFFFFF) >= contrast(c, 0xFF1D1E21) ? 0xFFFFFFFF : 0xFF1D1E21;
    }

    /** 키 글자가 키 면에서 잘 보이는지: 대비가 이보다 낮으면 편집 화면이 알린다. */
    public static final double LOW_CONTRAST = 2.2;

    /** 라이트 모드에서 키 글자와 키 면(배경이 없으면 바탕)의 대비 (글자 키·기능키·숫자 줄 가운데 낮은 쪽). */
    public double textContrast() {
        double c = Math.min(contrast(text, keyOnBackground()), contrast(text, filled ? function : background));
        if (filled && shape != KeyShape.UNDERLINE) c = Math.min(c, contrast(text, number));   // 밑줄: 숫자는 막대가 아니라 바탕 위
        if (!filled && ownColor(SLOT_NUMBER)) c = Math.min(c, contrast(number, background));   // 배경 없는 키: 숫자 줄 글자 색
        return c;
    }

    /**
     * 도구 막대 버튼에 면을 칠하는지: 키 배경을 칠하고 밑줄 형태가 아닐 때. 아니면 버튼은 아이콘만이고, 따로 고른 도구 막대 색은
     * 아이콘 색이 된다 ({@link #toolbarIcon}).
     */
    public boolean toolbarFace() {
        return filled && shape != KeyShape.UNDERLINE;
    }

    /**
     * 도구 막대 아이콘 색: 버튼 면이 있으면 키 글자 색 (면에서 잘 보이지 않으면 흰색·짙은 회색), 면이 없으면 따로 고른 도구 막대 색,
     * 아니면 키 글자 색.
     */
    public int toolbarIcon() {
        if (toolbarFace()) return contrast(text, toolbar) >= LOW_CONTRAST ? text : onColor(toolbar);
        return ownColor(SLOT_TOOLBAR) ? toolbar : text;
    }

    /** 숫자 줄 키 글자 색: 키 배경이 없으면 따로 고른 숫자 줄 색 (아니면 키 글자 색), 배경이 있으면 키 글자 색. */
    public int numberText() {
        return !filled && ownColor(SLOT_NUMBER) ? number : text;
    }

    /** dark면 다크 모드의 {@link #textContrast}. */
    public double textContrast(boolean dark) {
        return forMode(dark).textContrast();
    }

    // ---------------------------------------------------------------- 색 하나로 맞추기

    /**
     * 색 하나로 만든 색 여섯 가지 (칸 차례). dark면 어두운 바탕, 아니면 밝은 바탕에 그 색의 기운을 옅게 깔고, 강조색 키는 그 색 그대로
     * (어두운 바탕에서 너무 어두우면 조금 밝게) 쓴다.
     */
    public static int[] harmonizedColors(int base, boolean dark) {
        base = opaque(base);
        float[] hsv = toHsv(base);
        float h = hsv[0], s = Math.min(hsv[1], 1f);
        if (dark) {
            return new int[]{fromHsv(h, s * 0.35f, 0.11f), fromHsv(h, s * 0.28f, 0.22f), fromHsv(h, s * 0.32f, 0.16f),
                    fromHsv(h, s * 0.06f, 0.95f), luminance(base) < 0.12 ? blend(base, 0xFFFFFFFF, 0.35f) : base,
                    fromHsv(h, s * 0.3f, 0.36f)};
        }
        return new int[]{fromHsv(h, s * 0.12f, 0.93f), fromHsv(h, s * 0.03f, 1f), fromHsv(h, s * 0.2f, 0.84f),
                fromHsv(h, s * 0.35f, 0.14f), luminance(base) > 0.75 ? blend(base, 0xFF000000, 0.3f) : base,
                fromHsv(h, s * 0.25f, 0.72f)};
    }

    // ---------------------------------------------------------------- 추천 스타일

    /** 새 테마를 시작할 때 고르는 추천 스타일: 이름(한국어·영어)과 테마. */
    public static final class Starter {
        public final String ko, en;
        public final CustomTheme theme;

        Starter(String ko, String en, CustomTheme theme) {
            this.ko = ko;
            this.en = en;
            this.theme = theme;
        }
    }

    private static final List<Starter> STARTERS;

    static {
        List<Starter> s = new ArrayList<>();
        s.add(new Starter("라이트", "Light", DEFAULT));
        s.add(new Starter("다크", "Dark", new CustomTheme(0xFF1B1C1F, 0xFF3A3B40, 0xFF2A2B2F, 0xFFECECEF, 0xFF7FA6FF,
                0xFF55575D, true, 0, 7, 0, false)));
        s.add(new Starter("블랙 라인", "Black outline", new CustomTheme(0xFF000000, 0xFF000000, 0xFF000000, 0xFFF2F2F2,
                0xFFFFFFFF, 0xFF5C5C5C, false, 1, 10, 0, false)));
        s.add(new Starter("화이트 라인", "White outline", new CustomTheme(0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF202124,
                0xFF202124, 0xFFBDC1C6, false, 1, 10, 0, false)));
        s.add(new Starter("글자만", "Text only", new CustomTheme(0xFFF6F4EF, 0xFFF6F4EF, 0xFFF6F4EF, 0xFF2B2A28,
                0xFFE0663D, 0xFFCFCAC0, false, 0, 8, 0, true)
                // 배경 없는 키: 숫자는 한 단계 옅은 갈색 글자, 도구 막대는 강조색 아이콘
                .withColor(SLOT_NUMBER, 0xFF8A8174).withColor(SLOT_TOOLBAR, 0xFFE0663D)));
        s.add(new Starter("벚꽃", "Cherry blossom", new CustomTheme(0xFFFCE4EC, 0xFFFFFFFF, 0xFFF8BBD0, 0xFF5D2A3A,
                0xFFE05A87, 0xFFF48FB1, true, 0, 14, 30, false).withColor(SLOT_TOOLBAR, 0xFFF48FB1)));
        s.add(new Starter("민트", "Mint", new CustomTheme(0xFFE0F2EF, 0xFFFFFFFF, 0xFFB2DFD8, 0xFF1E3D38, 0xFF13A08A,
                0xFF80CBC0, true, 0, 12, 30, false)));
        s.add(new Starter("하늘", "Sky", new CustomTheme(0xFFDDEBFA, 0xFFF7FBFF, 0xFFB9D4F2, 0xFF1A3350, 0xFF2F7AE5,
                0xFF8DB4E2, true, 0, 18, 0, false)));
        s.add(new Starter("라벤더", "Lavender", new CustomTheme(0xFFEDE7F6, 0xFFFBF9FF, 0xFFD1C4E9, 0xFF35294F, 0xFF7E57C2,
                0xFFB39DDB, true, 1, 12, 0, false)));
        s.add(new Starter("밤바다", "Midnight", new CustomTheme(0xFF0E1A2B, 0xFF1C2E47, 0xFF15243A, 0xFFE3ECF7, 0xFF4FC3F7,
                0xFF2E4A6E, true, 0, 10, 40, false)
                .withColor(SLOT_NUMBER, 0xFF15243A).withColor(SLOT_TOOLBAR, 0xFF183A5A)));
        s.add(new Starter("네온", "Neon", new CustomTheme(0xFF0A0A0F, 0xFF0A0A0F, 0xFF0A0A0F, 0xFF39FF88, 0xFFFF2E9A,
                0xFF39FF88, false, 1, 6, 0, true)
                // 배경 없는 키: 숫자는 청록 네온 글자, 도구 막대는 분홍 네온 아이콘
                .withColor(SLOT_NUMBER, 0xFF2EE6FF).withColor(SLOT_TOOLBAR, 0xFFFF2E9A)));
        s.add(new Starter("숲", "Forest", new CustomTheme(0xFF1E2A22, 0xFF2E3F33, 0xFF25332A, 0xFFE6EFE4, 0xFF8BC34A,
                0xFF44594A, true, 0, 8, 30, false)
                .withColor(SLOT_NUMBER, 0xFF25332A).withColor(SLOT_TOOLBAR, 0xFF3E5A36)));
        s.add(new Starter("레트로", "Retro", new CustomTheme(0xFFE8DCC4, 0xFFF7F0E1, 0xFFD3C2A1, 0xFF3E2F1C, 0xFFD2603A,
                0xFF8C7351, true, 2, 4, 0, true)
                .withColor(SLOT_NUMBER, 0xFFD3C2A1).withColor(SLOT_TOOLBAR, 0xFFD2603A)));
        s.add(new Starter("코랄", "Coral", new CustomTheme(0xFFFFE9E3, 0xFFFFFFFF, 0xFFFFCCBC, 0xFF4A2219, 0xFFFF6F4F,
                0xFFFFAB91, true, 0, 24, 20, false)));
        s.add(new Starter("모노", "Mono", new CustomTheme(0xFF2B2B2B, 0xFF2B2B2B, 0xFF2B2B2B, 0xFFFFFFFF, 0xFFFFFFFF,
                0xFFFFFFFF, false, 1, 0, 0, false)));
        s.add(new Starter("캔디", "Candy", new CustomTheme(0xFFFFF3B0, 0xFFFFFFFF, 0xFFFFD6E8, 0xFF3D2C5C, 0xFF9B5DE5,
                0xFF3D2C5C, true, 2, 16, 0, true)
                .withColor(SLOT_NUMBER, 0xFFC8F4E1).withColor(SLOT_TOOLBAR, 0xFFE3D4FA)));
        // 밑줄 형태: 키 색이 막대 색이다
        s.add(new Starter("노트", "Notebook", new CustomTheme(0xFFF7F3EA, 0xFFCFC4B0, 0xFFB3A68E, 0xFF2B2A28, 0xFFD2603A,
                0xFF8C7351, true, 0, 7, 0, false).withShape(KeyShape.UNDERLINE).withLineQ(3)
                // 밑줄 형태: 숫자 줄 막대는 공책 여백선 같은 붉은 주황, 도구 막대(막대 없는 아이콘)는 갈색
                .withColor(SLOT_NUMBER, 0xFFE59A7E).withColor(SLOT_TOOLBAR, 0xFF8C7351)));
        s.add(new Starter("그래파이트", "Graphite", new CustomTheme(0xFF121417, 0xFF454B54, 0xFF30353C, 0xFFEDEFF2, 0xFF5BE3C4,
                0xFF6B727C, true, 0, 7, 0, true).withShape(KeyShape.UNDERLINE).withLineQ(6).withLineLen(70)
                .withLineRound(false).withColor(SLOT_NUMBER, 0xFF2E8C78).withColor(SLOT_TOOLBAR, 0xFF5BE3C4)));
        STARTERS = Collections.unmodifiableList(s);
    }

    public static List<Starter> starters() {
        return STARTERS;
    }

    // ---------------------------------------------------------------- 설정 값

    /** 설정에 저장할 값 (이름 → Integer·Boolean). 다크 모드 색과 숫자 줄·도구 막대 색은 따로 고른 것만. */
    public Map<String, Object> toValues() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < SLOTS; i++) if (ownColor(i)) m.put(SLOT_KEYS[i], color(i));
        for (int i = 0; i < SLOTS; i++) if (darkCustom(i)) m.put(darkKey(i), darkColors[i]);
        m.put(FILL, filled);
        m.put(BORDER, borderQ);
        m.put(RADIUS, radiusDp);
        m.put(SHADOW, shadow);
        m.put(BOLD, bold);
        m.put(SHAPE, shape);
        m.put(LINE, lineQ);
        m.put(LINE_LEN, lineLen);
        m.put(LINE_ROUND, lineRound);
        return m;
    }

    /** 칸 slot의 다크 모드 색 이름 (예 "theme_c_dark_bg"). */
    public static String darkKey(int slot) {
        return DARK_PREFIX + SLOT_KEYS[slot].substring(PREFIX.length());
    }

    /** 값을 읽어 오는 곳 (설정 파일이나 값 묶음). 없거나 타입이 다르면 null. */
    public interface Source {
        Integer intValue(String key);

        Boolean boolValue(String key);
    }

    /** 설정 값에서 읽는다. 없거나 타입이 다른 값은 기본값, 범위를 벗어난 값은 가장 가까운 값으로. */
    public static CustomTheme fromValues(Map<String, ?> m) {
        return from(new Source() {
            @Override
            public Integer intValue(String k) {
                Object v = m.get(k);
                if (v instanceof Integer) return (Integer) v;
                if (v instanceof Long) return (int) (long) (Long) v;
                return null;
            }

            @Override
            public Boolean boolValue(String k) {
                Object v = m.get(k);
                return v instanceof Boolean ? (Boolean) v : null;
            }
        });
    }

    /** {@link #fromValues}와 같되 어디서든 값을 읽는다 (Prefs는 설정 파일 전체를 복사하지 않고 읽는다). */
    public static CustomTheme from(Source src) {
        CustomTheme d = DEFAULT;
        Integer bq = src.intValue(BORDER);
        if (bq == null) {
            Integer old = src.intValue(BORDER_DP_OLD);
            bq = old != null ? old * BORDER_STEPS_PER_DP : d.borderQ;
        }
        Boolean fill = src.boolValue(FILL);
        if (fill == null) {
            Integer alpha = src.intValue(KEY_ALPHA_OLD);
            fill = alpha == null || alpha > 0;
        }
        int[] light = new int[SLOTS], dark = new int[SLOTS];
        int mask = 0, lightOwn = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (linked(i)) {
                Integer lc = src.intValue(SLOT_KEYS[i]);
                if (lc != null) {
                    light[i] = lc;
                    lightOwn |= 1 << i;
                }
            } else {
                light[i] = intOf(src, SLOT_KEYS[i], d.color(i));
            }
            Integer dc = src.intValue(darkKey(i));
            if (dc != null) {
                dark[i] = dc;
                mask |= 1 << i;
            }
        }
        return new CustomTheme(light, lightOwn, dark, mask, fill, bq, intOf(src, RADIUS, d.radiusDp), intOf(src, SHADOW, d.shadow),
                boolOf(src, BOLD, d.bold), intOf(src, SHAPE, d.shape), intOf(src, LINE, d.lineQ),
                intOf(src, LINE_LEN, d.lineLen), boolOf(src, LINE_ROUND, d.lineRound));
    }

    /** 이 테마가 쓰는 값 이름인지. */
    public static boolean isKey(String k) {
        return k != null && k.startsWith(PREFIX);
    }

    private static int intOf(Source s, String k, int def) {
        Integer v = s.intValue(k);
        return v != null ? v : def;
    }

    private static boolean boolOf(Source s, String k, boolean def) {
        Boolean v = s.boolValue(k);
        return v != null ? v : def;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof CustomTheme)) return false;
        CustomTheme t = (CustomTheme) o;
        return background == t.background && key == t.key && function == t.function && text == t.text
                && accent == t.accent && borderColor == t.borderColor && filled == t.filled && borderQ == t.borderQ
                && radiusDp == t.radiusDp && shadow == t.shadow && bold == t.bold && shape == t.shape
                && lineQ == t.lineQ && lineLen == t.lineLen && lineRound == t.lineRound
                && darkMask == t.darkMask && java.util.Arrays.equals(darkColors, t.darkColors)
                && ownMask == t.ownMask && java.util.Arrays.equals(own, t.own);
    }

    @Override
    public int hashCode() {
        int h = background;
        h = h * 31 + key;
        h = h * 31 + function;
        h = h * 31 + text;
        h = h * 31 + accent;
        h = h * 31 + borderColor;
        h = h * 31 + (filled ? 1 : 0);
        h = h * 31 + borderQ;
        h = h * 31 + radiusDp;
        h = h * 31 + shadow;
        h = h * 31 + shape;
        h = h * 31 + lineQ;
        h = h * 31 + lineLen;
        h = h * 31 + (lineRound ? 1 : 0);
        h = h * 31 + darkMask;
        h = h * 31 + java.util.Arrays.hashCode(darkColors);
        h = h * 31 + ownMask;
        h = h * 31 + java.util.Arrays.hashCode(own);
        return h * 31 + (bold ? 1 : 0);
    }

    // ---------------------------------------------------------------- 색 계산

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    public static int opaque(int c) {
        return c | 0xFF000000;
    }

    /** a에서 b로 t만큼 섞은 불투명한 색. */
    public static int blend(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** WCAG 상대 휘도. */
    public static double luminance(int c) {
        return 0.2126 * channel((c >> 16) & 0xFF) + 0.7152 * channel((c >> 8) & 0xFF) + 0.0722 * channel(c & 0xFF);
    }

    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    /** WCAG 대비 (1~21). */
    public static double contrast(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** 색을 {색상 0~360, 채도 0~1, 명도 0~1}로 (android.graphics.Color.colorToHSV와 같은 식). */
    public static float[] toHsv(int c) {
        float r = ((c >> 16) & 0xFF) / 255f, g = ((c >> 8) & 0xFF) / 255f, b = (c & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h;
        if (d == 0) h = 0;
        else if (max == r) h = 60f * (((g - b) / d) % 6f);
        else if (max == g) h = 60f * (((b - r) / d) + 2f);
        else h = 60f * (((r - g) / d) + 4f);
        if (h < 0) h += 360f;
        return new float[]{h, max == 0 ? 0 : d / max, max};
    }

    /** {@link #toHsv}의 반대 (불투명한 색). */
    public static int fromHsv(float h, float s, float v) {
        h = ((h % 360f) + 360f) % 360f;
        s = Math.max(0f, Math.min(1f, s));
        v = Math.max(0f, Math.min(1f, v));
        float c = v * s, x = c * (1 - Math.abs((h / 60f) % 2f - 1)), m = v - c;
        float r, g, b;
        if (h < 60) { r = c; g = x; b = 0; }
        else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; }
        else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return 0xFF000000 | (Math.round((r + m) * 255) << 16) | (Math.round((g + m) * 255) << 8) | Math.round((b + m) * 255);
    }

    /** "#RRGGBB". */
    public static String hex(int c) {
        return String.format(java.util.Locale.ROOT, "#%06X", c & 0xFFFFFF);
    }

    /**
     * 사용자가 적은 색 코드를 읽는다: "#RRGGBB", "RRGGBB", "#RGB", "RGB" (앞뒤 띄어쓰기, 소문자 괜찮음). 읽지 못하면 null.
     */
    public static Integer parseHex(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() == 3) s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        if (s.length() != 6) return null;
        for (int i = 0; i < 6; i++) if (Character.digit(s.charAt(i), 16) < 0) return null;
        return 0xFF000000 | Integer.parseInt(s, 16);
    }
}
