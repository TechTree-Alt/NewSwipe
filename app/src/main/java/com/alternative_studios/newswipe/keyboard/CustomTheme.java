package com.alternative_studios.newswipe.keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 사용자가 직접 꾸미는 키보드 테마 (내 테마). 색 열여섯 가지(바탕, 강조색 키와 그 글자·테두리, 그리고 글자 키·기능키·숫자 줄·도구 막대
 * 버튼마다 면, 그 위의 글자·아이콘, 테두리)를 라이트·다크 모드마다 하나씩, 키 모양(형태 {@link KeyShape}, 키 배경 채우기, 테두리 두께, 모서리 곡률, 그림자,
 * 굵은 글자)을 하나 담는다. 눌린 키·힌트·말풍선 색처럼 고르지 않는 색은 고른 색에서 알아서 만든다 ({@link KeyboardTheme}가 쓴다).
 *
 * <p>색 칸마다 정하는 방법({@link #MODE_OWN} 등)이 있다: 직접 고른 색, 다른 칸과 같게({@link #MODE_LINK}: 숫자 줄 면 → 글자 키 면,
 * 도구 막대 버튼 면 → 기능키 면, 글자·아이콘 → 글자 키 글자, 테두리 → 글자 키 테두리), 키 색에 알맞게({@link #MODE_AUTO}, 글자·아이콘 칸만: 그 면 위에서 잘
 * 보이는 흰색·짙은 회색). 따로 정하지 않은 칸은 {@link #defaultMode}이고, 예전 테마는 전과 똑같이 그려진다.
 *
 * <p>라이트 모드 색이 기본이다. 다크 모드는 칸마다 따로 정하지 않으면({@link #MODE_UNSET}) 라이트 모드를 따른다: 라이트에서 고른 색은
 * 어둡게 옮긴 색({@link #autoDark}), 같게·알맞게는 다크 모드의 색으로 다시 맞춘다. 바탕이 이미 어두운 테마는 다크 모드에서도 같은
 * 색이다. 키보드는 앱의 라이트/다크 모드를 따라 {@link #forMode}로 고른 쪽의 색을 쓴다.
 *
 * <p>쓰고 있는 내 테마는 설정에 {@link #PREFIX}로 시작하는 값으로 저장한다. 고른 색은 칸 이름, 기본과 다른 방법은 칸 이름 + "_mode"로
 * 저장하고, 다크 모드는 따로 정한 칸만 저장한다. 값을 읽을 때는 타입과 범위를 확인하고, 없거나 잘못된 값은 기본값({@link #DEFAULT})으로
 * 둔다.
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
            LINE = PREFIX + "line_q", LINE_LEN = PREFIX + "line_len", LINE_ROUND = PREFIX + "line_round",
            NUMBER = PREFIX + "num", TOOLBAR = PREFIX + "toolbar", FN_TEXT = PREFIX + "fn_text",
            ACCENT_TEXT = PREFIX + "accent_text", NUMBER_TEXT = PREFIX + "num_text", TOOLBAR_TEXT = PREFIX + "toolbar_text",
            FN_BORDER = PREFIX + "fn_border", NUMBER_BORDER = PREFIX + "num_border", TOOLBAR_BORDER = PREFIX + "toolbar_border",
            ACCENT_BORDER = PREFIX + "accent_border";
    /** 다크 모드 색 이름의 앞말 (따로 고른 색만 저장한다): 예 "theme_c_dark_bg". */
    public static final String DARK_PREFIX = PREFIX + "dark_";
    /** 다크 모드에서도 라이트 모드 색을 쓰는지 ({@link #darkSame}). 켰을 때만 저장한다. */
    public static final String DARK_SAME = PREFIX + "same_dark";
    /** 칸을 정하는 방법을 저장하는 이름의 끝말: 예 "theme_c_num_mode". */
    public static final String MODE_SUFFIX = "_mode";
    /** 예전 테두리 두께 (dp 단위). 읽을 때만 쓴다: {@link #BORDER}(0.25dp 단위)가 없으면 이 값의 네 배. */
    static final String BORDER_DP_OLD = PREFIX + "border";
    /** 예전 밑줄 두께 (0.5dp 단위). 읽을 때만 쓴다: {@link #LINE}(0.25dp 단위)가 없으면 이 값의 두 배. */
    static final String LINE_HALF_OLD = PREFIX + "line";
    /** 예전 키 배경 진하기 (%). 읽을 때만 쓴다: {@link #FILL}이 없고 이 값이 0이면 배경 없는 키. */
    static final String KEY_ALPHA_OLD = PREFIX + "key_alpha";

    /** 색 칸. 편집 화면의 차례는 {@link #EDITOR_ORDER}. */
    public static final int SLOT_BACKGROUND = 0, SLOT_KEY = 1, SLOT_FUNCTION = 2, SLOT_TEXT = 3, SLOT_ACCENT = 4,
            SLOT_BORDER = 5, SLOT_NUMBER = 6, SLOT_TOOLBAR = 7, SLOT_FN_TEXT = 8, SLOT_ACCENT_TEXT = 9,
            SLOT_NUMBER_TEXT = 10, SLOT_TOOLBAR_TEXT = 11, SLOT_FN_BORDER = 12, SLOT_NUMBER_BORDER = 13,
            SLOT_TOOLBAR_BORDER = 14, SLOT_ACCENT_BORDER = 15;
    public static final int SLOTS = 16;
    /** 편집 화면에서 어느 영역에도 들지 않고 따로 보이는 색: 바탕, 강조색 키와 그 글자·테두리. */
    public static final int[] EDITOR_SHARED = {SLOT_BACKGROUND, SLOT_ACCENT, SLOT_ACCENT_TEXT, SLOT_ACCENT_BORDER};
    /** 편집 화면의 영역(글자 키·기능키·숫자 줄·도구 막대)마다 {면, 글자·아이콘, 테두리}. */
    public static final int[][] EDITOR_AREAS = {
            {SLOT_KEY, SLOT_TEXT, SLOT_BORDER},
            {SLOT_FUNCTION, SLOT_FN_TEXT, SLOT_FN_BORDER},
            {SLOT_NUMBER, SLOT_NUMBER_TEXT, SLOT_NUMBER_BORDER},
            {SLOT_TOOLBAR, SLOT_TOOLBAR_TEXT, SLOT_TOOLBAR_BORDER}};
    private static final String[] SLOT_KEYS = {BACKGROUND, KEY, FUNCTION, TEXT, ACCENT, BORDER_COLOR, NUMBER, TOOLBAR,
            FN_TEXT, ACCENT_TEXT, NUMBER_TEXT, TOOLBAR_TEXT, FN_BORDER, NUMBER_BORDER, TOOLBAR_BORDER, ACCENT_BORDER};

    /** 칸을 정하는 방법: 직접 고른 색, 다른 칸과 같게 ({@link #linkOf}), 키 색에 알맞게 (글자·아이콘 칸만). */
    public static final int MODE_OWN = 0, MODE_LINK = 1, MODE_AUTO = 2;
    /** 다크 모드에서 따로 정하지 않음 (라이트 모드를 따른다). */
    public static final int MODE_UNSET = -1;

    /** 범위. */
    public static final int MAX_BORDER = 4, MAX_RADIUS = 24, MIN_SHADOW_ON = 10;
    /** 테두리 두께의 단위 수: 0.25dp씩, 최대 {@link #MAX_BORDER}dp. */
    public static final int BORDER_STEPS_PER_DP = 4, MAX_BORDER_Q = MAX_BORDER * BORDER_STEPS_PER_DP;
    /** 밑줄 형태의 막대 두께: 0.25dp 단위로 1dp~6dp, 기본 2dp. */
    public static final int LINE_STEPS_PER_DP = 4, MIN_LINE_Q = 4, MAX_LINE_Q = 24, DEFAULT_LINE_Q = 8;
    /** 밑줄 형태의 막대 길이: 키 너비의 %, 5%씩 20%~100%, 기본 55%. */
    public static final int MIN_LINE_LEN = 20, MAX_LINE_LEN = 100, DEFAULT_LINE_LEN = 55;

    /** 키보드 바탕 (라이트 모드, 아래 색도 모두 라이트 모드). */
    public final int background;
    /** 글자 키 면. */
    public final int key;
    /** 기능키 면 (Shift·⌫·기호·스페이스바 등). */
    public final int function;
    /** 글자 키 글자 (다른 글자·아이콘 칸이 '글자 키와 같게'면 따르는 색, 힌트·말풍선 색도 이것으로 만든다). */
    public final int text;
    /** 강조색 키 (엔터, Shift 고정). */
    public final int accent;
    /** 글자 키 테두리 (두께가 0이면 쓰지 않는다). 다른 영역의 테두리가 '글자 키와 같게'면 따르는 색. */
    public final int borderColor;
    /** 기능키·숫자 줄 키·도구 막대 버튼·강조색 키 테두리. */
    public final int fnBorder, numberBorder, toolbarBorder, accentBorder;
    /** 숫자 줄 키 면. */
    public final int number;
    /** 도구 막대 버튼 면. */
    public final int toolbar;
    /** 기능키 글자·아이콘. */
    public final int fnText;
    /** 강조색 키의 글자·아이콘. */
    public final int accentText;
    /** 숫자 줄 글자. */
    public final int numberText;
    /** 도구 막대 아이콘. */
    public final int toolbarText;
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
    /** 밑줄 형태의 막대 두께, 0.25dp 단위 ({@link #lineDp()}). 다른 형태는 쓰지 않는다. */
    public final int lineQ;
    /** 밑줄 형태의 막대 길이, 키 너비의 % ({@link #lineFraction()}). */
    public final int lineLen;
    /** 밑줄 형태의 막대 끝을 둥글리는지 (아니면 네모난 막대). */
    public final boolean lineRound;
    /** 다크 모드에서도 라이트 모드와 같은 색을 쓰는지 ('라이트 모드와 동일하게'). */
    public final boolean darkSame;
    /** 라이트 모드: 칸마다 방법과 고른 색 (고른 색이 아닌 칸은 0). */
    private final int[] lightMode, lightRaw;
    /** 다크 모드: 칸마다 방법({@link #MODE_UNSET}이면 라이트를 따른다)과 고른 색 (고른 색이 아닌 칸은 0). */
    private final int[] darkMode, darkRaw;
    /** 실제로 쓰는 색. */
    private final int[] lightRes, darkRes;

    /** 테두리 두께를 dp로 주는 짧은 꼴 (형태는 둥근 사각형): 추천 스타일과 시험에서 쓴다. */
    public CustomTheme(int background, int key, int function, int text, int accent, int borderColor, boolean filled,
                       int borderDp, int radiusDp, int shadow, boolean bold) {
        this(background, key, function, text, accent, borderColor, filled, borderDp * BORDER_STEPS_PER_DP, radiusDp, shadow,
                bold, KeyShape.ROUNDED);
    }

    /** @param borderQ 테두리 두께 (0.25dp 단위) */
    public CustomTheme(int background, int key, int function, int text, int accent, int borderColor, boolean filled,
                       int borderQ, int radiusDp, int shadow, boolean bold, int shape) {
        this(defaultModes(), rawOf(background, key, function, text, accent, borderColor), unsetModes(), new int[SLOTS],
                filled, borderQ, radiusDp, shadow, bold, shape, DEFAULT_LINE_Q, DEFAULT_LINE_LEN, true, false);
    }

    private static int[] rawOf(int bg, int k, int fn, int tx, int ac, int bc) {
        int[] r = new int[SLOTS];
        r[SLOT_BACKGROUND] = bg;
        r[SLOT_KEY] = k;
        r[SLOT_FUNCTION] = fn;
        r[SLOT_TEXT] = tx;
        r[SLOT_ACCENT] = ac;
        r[SLOT_BORDER] = bc;
        return r;
    }

    private static int[] defaultModes() {
        int[] m = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) m[i] = defaultMode(i);
        return m;
    }

    private static int[] unsetModes() {
        int[] m = new int[SLOTS];
        Arrays.fill(m, MODE_UNSET);
        return m;
    }

    private CustomTheme(int[] lMode, int[] lRaw, int[] dMode, int[] dRaw, boolean filled, int borderQ, int radiusDp,
                        int shadow, boolean bold, int shape, int lineQ, int lineLen, boolean lineRound, boolean darkSame) {
        this.darkSame = darkSame;
        this.filled = filled;
        this.borderQ = clamp(borderQ, 0, MAX_BORDER_Q);
        this.radiusDp = cleanRadius(radiusDp);
        this.shadow = cleanShadow(shadow);
        this.bold = bold;
        this.shape = KeyShape.valid(shape) ? shape : KeyShape.ROUNDED;
        this.lineQ = clamp(lineQ, MIN_LINE_Q, MAX_LINE_Q);
        this.lineLen = clamp(lineLen, MIN_LINE_LEN, MAX_LINE_LEN);
        this.lineRound = lineRound;
        lightMode = new int[SLOTS];
        lightRaw = new int[SLOTS];
        darkMode = new int[SLOTS];
        darkRaw = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            lightMode[i] = valid(i, lMode[i]) ? lMode[i] : defaultMode(i);
            lightRaw[i] = lightMode[i] == MODE_OWN ? opaque(lRaw[i]) : 0;
            darkMode[i] = dMode[i] == MODE_UNSET || valid(i, dMode[i]) ? dMode[i] : MODE_UNSET;
            darkRaw[i] = darkMode[i] == MODE_OWN ? opaque(dRaw[i]) : 0;
        }
        lightRes = new int[SLOTS];
        resolveLight();
        darkRes = new int[SLOTS];
        resolveDark();
        // '라이트 모드와 동일하게': 다크 모드에서도 라이트 모드 색을 그대로 쓴다. 따로 정해 둔 다크 색은 지우지 않고 남겨 두어,
        // 끄면 다시 그 색으로 돌아온다.
        if (darkSame) System.arraycopy(lightRes, 0, darkRes, 0, SLOTS);
        background = lightRes[SLOT_BACKGROUND];
        key = lightRes[SLOT_KEY];
        function = lightRes[SLOT_FUNCTION];
        text = lightRes[SLOT_TEXT];
        accent = lightRes[SLOT_ACCENT];
        borderColor = lightRes[SLOT_BORDER];
        number = lightRes[SLOT_NUMBER];
        toolbar = lightRes[SLOT_TOOLBAR];
        fnText = lightRes[SLOT_FN_TEXT];
        accentText = lightRes[SLOT_ACCENT_TEXT];
        numberText = lightRes[SLOT_NUMBER_TEXT];
        toolbarText = lightRes[SLOT_TOOLBAR_TEXT];
        fnBorder = lightRes[SLOT_FN_BORDER];
        numberBorder = lightRes[SLOT_NUMBER_BORDER];
        toolbarBorder = lightRes[SLOT_TOOLBAR_BORDER];
        accentBorder = lightRes[SLOT_ACCENT_BORDER];
    }

    /** 칸을 고르는 차례: 면 → 따르는 면 → 글자 키 글자 → 다른 글자·아이콘 → 다른 테두리 (뒤의 칸이 앞의 칸을 읽는다). */
    private static final int[] RESOLVE_ORDER = {SLOT_BACKGROUND, SLOT_KEY, SLOT_FUNCTION, SLOT_ACCENT, SLOT_BORDER,
            SLOT_NUMBER, SLOT_TOOLBAR, SLOT_TEXT, SLOT_FN_TEXT, SLOT_ACCENT_TEXT, SLOT_NUMBER_TEXT, SLOT_TOOLBAR_TEXT,
            SLOT_FN_BORDER, SLOT_NUMBER_BORDER, SLOT_TOOLBAR_BORDER, SLOT_ACCENT_BORDER};

    private void resolveLight() {
        for (int i : RESOLVE_ORDER) {
            switch (lightMode[i]) {
                case MODE_LINK: lightRes[i] = lightRes[linkOf(i)]; break;
                case MODE_AUTO: lightRes[i] = autoText(i, lightRes); break;
                default: lightRes[i] = lightRaw[i];
            }
        }
    }

    private void resolveDark() {
        // 바탕~테두리의 자동 다크 색 (라이트에서 실제로 쓰는 색으로)
        int[] auto = autoDark(Arrays.copyOf(lightRes, SLOT_NUMBER));
        for (int i : RESOLVE_ORDER) {
            int m = darkMode[i];
            if (m == MODE_UNSET) {
                // 라이트를 따른다: 같게·알맞게는 다크 색으로 다시 맞추고, 고른 색은 어둡게 옮긴다
                if (lightMode[i] != MODE_OWN) {
                    m = lightMode[i];
                } else {
                    darkRes[i] = i < SLOT_NUMBER ? auto[i] : text(i) ? darkText(i) : border(i) ? darkBorder(i) : darkFace(i);
                    continue;
                }
            }
            switch (m) {
                case MODE_LINK: darkRes[i] = darkRes[linkOf(i)]; break;
                case MODE_AUTO: darkRes[i] = autoText(i, darkRes); break;
                default: darkRes[i] = darkRaw[i];
            }
        }
    }

    /**
     * 라이트에서 고른 숫자 줄·도구 막대 면의 다크 색: 다른 칸과 똑같은 색이던 칸은 그 칸의 다크 색, 또렷한 색은 어두운 바탕에서 잘
     * 보이게 살려 두고, 나머지는 글자 키·기능키와의 밝기 차례를 지키며 어둡게 옮긴다. 바탕이 이미 어두우면 그대로.
     */
    private int darkFace(int i) {
        int c = lightRes[i];
        if (luminance(lightRes[SLOT_BACKGROUND]) < 0.2) return c;
        for (int j : new int[]{SLOT_KEY, SLOT_FUNCTION, SLOT_BACKGROUND, SLOT_ACCENT, SLOT_TEXT, SLOT_BORDER}) {
            if (c == lightRes[j]) return darkRes[j];
        }
        float[] hsv = toHsv(c);
        if (hsv[1] > 0.35f && hsv[2] > 0.45f) return darkAccent(c, darkRes[SLOT_BACKGROUND]);   // 또렷한 색은 살려 둔다
        double lk = luminance(key()), lf = luminance(lightRes[SLOT_FUNCTION]), lc = luminance(c);
        float t = Math.abs(lk - lf) < 0.01 ? (i == SLOT_NUMBER ? 0f : 1f)
                : (float) Math.max(-0.5, Math.min(1.5, (lk - lc) / (lk - lf)));
        return darkSurface(c, 0.25f + (0.184f - 0.25f) * t);
    }

    /**
     * 라이트에서 고른 기능키·숫자 줄·도구 막대 테두리의 다크 색: 다른 칸과 똑같은 색이던 칸은 그 칸의 다크 색, 또렷한 색은 살려 두고,
     * 나머지는 글자 키 테두리처럼 어둡게 옮긴다. 바탕이 이미 어두우면 그대로.
     */
    private int darkBorder(int i) {
        int c = lightRes[i];
        if (luminance(lightRes[SLOT_BACKGROUND]) < 0.2) return c;
        for (int j : new int[]{SLOT_TEXT, SLOT_BACKGROUND, SLOT_KEY, SLOT_FUNCTION, SLOT_ACCENT, SLOT_BORDER, SLOT_NUMBER,
                SLOT_TOOLBAR, SLOT_FN_TEXT, SLOT_NUMBER_TEXT, SLOT_TOOLBAR_TEXT}) {
            if (c == lightRes[j]) return darkRes[j];
        }
        float[] hsv = toHsv(c);
        if (hsv[1] > 0.35f && hsv[2] > 0.45f) return darkAccent(c, darkRes[SLOT_BACKGROUND]);
        return darkSurface(c, 0.36f);
    }

    private int key() {
        return lightRes[SLOT_KEY];
    }

    /**
     * 라이트에서 고른 글자·아이콘 색의 다크 색: 글자 키 글자나 강조색과 똑같은 색이던 칸은 그 칸의 다크 색, 아니면 다크 모드에서 그
     * 글자가 놓이는 면(면이 없으면 바탕) 위에서 잘 보이게 옮긴다 (면 색과 같던 글자는 면처럼 어두워지면 안 되므로 따르지 않는다).
     */
    private int darkText(int i) {
        int c = lightRes[i];
        for (int j : new int[]{SLOT_TEXT, SLOT_ACCENT}) {
            if (j != i && c == lightRes[j]) return readableOn(darkRes[j], surfaceOf(i, darkRes));
        }
        return readableOn(c, surfaceOf(i, darkRes));
    }

    /** 글자·아이콘 칸 i가 놓이는 면: 면을 칠하면 그 면, 아니면 바탕. */
    private int surfaceOf(int i, int[] res) {
        return faceShown() ? res[faceOf(i)] : res[SLOT_BACKGROUND];
    }

    /**
     * '키 색에 알맞게': 면을 칠하면 그 면 위의 흰색·짙은 회색, 면이 없으면 바탕 위의 흰색·짙은 회색. 다만 면이 없는 강조색 키는 예전처럼
     * 강조색 글자다 (그 키만 강조색으로 보인다).
     */
    private int autoText(int i, int[] res) {
        if (!faceShown() && i == SLOT_ACCENT_TEXT) return res[SLOT_ACCENT];
        return onColor(surfaceOf(i, res));
    }

    /** 바탕 bg 위의 글자로 쓸 색: 대비가 낮으면 흰색(어두운 바탕)이나 검정(밝은 바탕) 쪽으로 옮긴다. */
    private static int readableOn(int c, int bg) {
        int toward = luminance(bg) < 0.2 ? 0xFFFFFFFF : 0xFF000000;
        int out = c;
        for (int i = 1; i <= 10 && contrast(out, bg) < 3.5; i++) out = blend(c, toward, i * 0.1f);
        return out;
    }

    // ---------------------------------------------------------------- 칸

    /** 글자·아이콘 칸인지. */
    public static boolean text(int slot) {
        return slot == SLOT_TEXT || slot == SLOT_FN_TEXT || slot == SLOT_ACCENT_TEXT || slot == SLOT_NUMBER_TEXT
                || slot == SLOT_TOOLBAR_TEXT;
    }

    /** 글자 키가 아닌 영역의 테두리 칸인지. */
    public static boolean border(int slot) {
        return slot == SLOT_FN_BORDER || slot == SLOT_NUMBER_BORDER || slot == SLOT_TOOLBAR_BORDER
                || slot == SLOT_ACCENT_BORDER;
    }

    /** 테두리 칸인지 (글자 키 테두리 포함). */
    public static boolean anyBorder(int slot) {
        return slot == SLOT_BORDER || border(slot);
    }

    /** '다른 칸과 같게'를 고를 수 있는 칸 (숫자 줄·도구 막대 면, 글자 키 글자가 아닌 글자·아이콘, 글자 키가 아닌 테두리). */
    public static boolean canLink(int slot) {
        return slot >= SLOT_NUMBER && slot < SLOTS;
    }

    /** '키 색에 알맞게'를 고를 수 있는 칸 (글자·아이콘). */
    public static boolean canAuto(int slot) {
        return text(slot);
    }

    /** 따르는 칸: 숫자 줄 → 글자 키, 도구 막대 버튼 → 기능키, 글자·아이콘 → 글자 키 글자, 테두리 → 글자 키 테두리. 따르지 않는 칸은 그대로. */
    public static int linkOf(int slot) {
        switch (slot) {
            case SLOT_NUMBER: return SLOT_KEY;
            case SLOT_TOOLBAR: return SLOT_FUNCTION;
            case SLOT_FN_TEXT: case SLOT_ACCENT_TEXT: case SLOT_NUMBER_TEXT: case SLOT_TOOLBAR_TEXT: return SLOT_TEXT;
            case SLOT_FN_BORDER: case SLOT_NUMBER_BORDER: case SLOT_TOOLBAR_BORDER: return SLOT_BORDER;
            case SLOT_ACCENT_BORDER: return SLOT_FN_BORDER;   // 강조색 키는 예전처럼 기능키 테두리
            default: return slot;
        }
    }

    /** 글자·아이콘 칸이 놓이는 면 칸 (글자 키 글자 → 글자 키 등). 면 칸은 그대로. */
    public static int faceOf(int slot) {
        switch (slot) {
            case SLOT_TEXT: return SLOT_KEY;
            case SLOT_FN_TEXT: return SLOT_FUNCTION;
            case SLOT_ACCENT_TEXT: return SLOT_ACCENT;
            case SLOT_NUMBER_TEXT: return SLOT_NUMBER;
            case SLOT_TOOLBAR_TEXT: return SLOT_TOOLBAR;
            default: return slot;
        }
    }

    /** 따로 정하지 않은 칸의 방법: 숫자 줄·도구 막대 면, 글자·아이콘, 다른 영역 테두리는 같게, 강조 키 글자는 알맞게, 나머지는 고른 색. */
    public static int defaultMode(int slot) {
        if (slot == SLOT_ACCENT_TEXT) return MODE_AUTO;
        return canLink(slot) ? MODE_LINK : MODE_OWN;
    }

    private static boolean valid(int slot, int mode) {
        return mode == MODE_OWN || (mode == MODE_LINK && canLink(slot)) || (mode == MODE_AUTO && canAuto(slot));
    }

    /** 글자·아이콘이 면 위에 놓이는지: 키 배경을 칠하고 밑줄 형태가 아닐 때 (아니면 바탕 위). 밑줄 형태는 면 대신 막대를 칠한다. */
    public boolean faceShown() {
        return filled && shape != KeyShape.UNDERLINE;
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

    /** 모양 값만 바꾼 새 테마 (색 정하는 방법은 그대로). */
    private CustomTheme look(boolean fill, int bq, int rad, int sh, boolean b, int shp) {
        return new CustomTheme(lightMode, lightRaw, darkMode, darkRaw, fill, bq, rad, sh, b, shp, lineQ, lineLen, lineRound, darkSame);
    }

    /** 색만 바꾼 새 테마 (모양은 그대로). */
    private CustomTheme colors(int[] lMode, int[] lRaw, int[] dMode, int[] dRaw) {
        return new CustomTheme(lMode, lRaw, dMode, dRaw, filled, borderQ, radiusDp, shadow, bold, shape, lineQ, lineLen, lineRound, darkSame);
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
        check(slot);
        return lightRes[slot];
    }

    /** dark면 다크 모드 색, 아니면 라이트 모드 색. */
    public int color(int slot, boolean dark) {
        check(slot);
        return dark ? darkRes[slot] : lightRes[slot];
    }

    private static void check(int slot) {
        if (slot < 0 || slot >= SLOTS) throw new IllegalArgumentException("slot " + slot);
    }

    /** 라이트 모드에서 이 칸을 정하는 방법 ({@link #MODE_OWN} 등). */
    public int mode(int slot) {
        check(slot);
        return lightMode[slot];
    }

    /**
     * dark면 다크 모드에서 실제로 쓰는 방법 (따로 정하지 않았으면 라이트의 방법. 라이트에서 고른 색을 어둡게 옮긴 칸은
     * {@link #MODE_OWN}이고 {@link #darkCustom}이 false), 아니면 라이트 모드의 방법.
     */
    public int mode(int slot, boolean dark) {
        check(slot);
        if (!dark || darkSame || darkMode[slot] == MODE_UNSET) return lightMode[slot];
        return darkMode[slot];
    }

    /** 라이트 모드에서 이 칸의 색을 직접 골랐는지. */
    public boolean ownColor(int slot) {
        return mode(slot) == MODE_OWN;
    }

    /** dark면 다크 모드에서 이 칸이 고른 색인지 (다크에서 고른 색이거나 라이트에서 고른 색을 옮긴 것). */
    public boolean ownColor(int slot, boolean dark) {
        return mode(slot, dark) == MODE_OWN;
    }

    /** 다크 모드에서 이 칸을 따로 정했는지 (아니면 라이트를 따라 자동). */
    public boolean darkCustom(int slot) {
        check(slot);
        return darkMode[slot] != MODE_UNSET;
    }

    /** 다크 모드 칸을 하나라도 따로 정했는지. */
    public boolean hasDarkColors() {
        for (int m : darkMode) if (m != MODE_UNSET) return true;
        return false;
    }

    /** 라이트 모드 색을 고른다 (따르는 칸과 자동인 다크 모드 색은 따라 바뀐다). */
    public CustomTheme withColor(int slot, int c) {
        check(slot);
        int[] m = lightMode.clone(), r = lightRaw.clone();
        m[slot] = MODE_OWN;
        r[slot] = c;
        return colors(m, r, darkMode, darkRaw);
    }

    /** 다크 모드 색을 따로 고른다. */
    public CustomTheme withDarkColor(int slot, int c) {
        check(slot);
        int[] m = darkMode.clone(), r = darkRaw.clone();
        m[slot] = MODE_OWN;
        r[slot] = c;
        return colors(lightMode, lightRaw, m, r);
    }

    /** dark면 {@link #withDarkColor}, 아니면 {@link #withColor}. */
    public CustomTheme withColor(int slot, int c, boolean dark) {
        return dark ? withDarkColor(slot, c) : withColor(slot, c);
    }

    /** 칸을 정하는 방법을 '같게'({@link #MODE_LINK})나 '알맞게'({@link #MODE_AUTO})로 (dark면 다크 모드만). */
    public CustomTheme withMode(int slot, int mode, boolean dark) {
        check(slot);
        if (mode == MODE_OWN || !valid(slot, mode)) throw new IllegalArgumentException("slot " + slot + " mode " + mode);
        if (dark) {
            int[] m = darkMode.clone();
            m[slot] = mode;
            return colors(lightMode, lightRaw, m, darkRaw);
        }
        int[] m = lightMode.clone();
        m[slot] = mode;
        return colors(m, lightRaw, darkMode, darkRaw);
    }

    /** '라이트 모드와 동일하게'를 켜거나 끈다 (따로 정해 둔 다크 모드 색은 그대로 남는다). */
    public CustomTheme withDarkSame(boolean same) {
        if (same == darkSame) return this;
        return new CustomTheme(lightMode, lightRaw, darkMode, darkRaw, filled, borderQ, radiusDp, shadow, bold, shape, lineQ,
                lineLen, lineRound, same);
    }

    /** 다크 모드 칸을 모두 라이트를 따르는 자동으로 되돌린다. */
    public CustomTheme withDarkAuto() {
        return colors(lightMode, lightRaw, unsetModes(), new int[SLOTS]);
    }

    /**
     * 한 모드의 색 여섯 가지(바탕·글자 키·기능키·글자 키 글자·강조·테두리, 칸 차례)를 한꺼번에 고른다. 그 모드의 다른 칸(숫자 줄·도구
     * 막대 면, 다른 글자·아이콘)은 기본 방법으로 되돌려 새 색을 따르게 한다 (다크 모드면 모두 따로 정한 칸이 된다).
     */
    public CustomTheme withPalette(int[] palette, boolean dark) {
        int[] m = defaultModes(), r = new int[SLOTS];
        System.arraycopy(palette, 0, r, 0, SLOT_NUMBER);
        if (!dark) return colors(m, r, darkMode, darkRaw);
        return colors(lightMode, lightRaw, m, r);
    }

    /**
     * 키보드가 쓸 테마: dark면 다크 모드 색을 라이트 자리에 넣은 테마(그 테마의 다크 모드는 자동), 아니면 그대로.
     * 그리는 쪽(KeyboardTheme, ThemeArt)은 늘 라이트 자리의 색을 읽는다. 칸을 정하는 방법은 다크 모드에서 실제로 쓰는 방법이다.
     */
    public CustomTheme forMode(boolean dark) {
        if (!dark || darkSame) return this;
        int[] m = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) m[i] = mode(i, true);
        return colors(m, darkRes, unsetModes(), new int[SLOTS]);
    }

    /**
     * 라이트 모드 색 여섯 가지(칸 차례)로 만드는 다크 모드 색. 바탕이 이미 어두우면 그대로 쓴다. 아니면 색상(빛깔)은 두고 밝기를
     * NewSwipe 다크 모드처럼 바꾼다: 바탕은 아주 어둡게, 글자 키는 바탕보다 밝게, 기능키는 그 사이, 글자는 밝게. 같은 색이던 칸(글자만
     * 있는 키처럼 키 면과 바탕이 같은 색)은 다크에서도 같은 색이다. 강조색은 어두운 바탕에서 잘 보이면 그대로, 아니면 밝게.
     */
    public static int[] autoDark(int[] light) {
        int bg = opaque(light[0]), k = opaque(light[1]), fn = opaque(light[2]), tx = opaque(light[3]),
                ac = opaque(light[4]), bc = opaque(light[5]);
        if (luminance(bg) < 0.2) return new int[]{bg, k, fn, tx, ac, bc};
        int[] dl = DEFAULT_LIGHT;
        if (bg == dl[0] && k == dl[1] && fn == dl[2] && tx == dl[3] && bc == dl[5]) {
            // 기본 색이면 NewSwipe 기본 모드(다크)와 똑같이
            int[] out = DEFAULT_DARK.clone();
            if (ac != dl[4]) out[4] = darkAccent(ac, out[0]);
            return out;
        }
        int bg2 = darkSurface(bg, 0.122f);
        int k2 = same(k, bg) ? bg2 : darkSurface(k, 0.25f);
        int fn2 = same(fn, bg) ? bg2 : same(fn, k) ? k2 : darkSurface(fn, 0.184f);
        int tx2 = luminance(tx) < 0.3 ? fromHsv(toHsv(tx)[0], toHsv(tx)[1] * 0.3f, 0.93f) : tx;
        int bc2 = same(bc, tx) ? tx2 : same(bc, bg) ? bg2 : same(bc, k) ? k2 : darkSurface(bc, 0.36f);
        return new int[]{bg2, k2, fn2, tx2, darkAccent(ac, bg2), bc2};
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

    /** 밑줄 막대 두께 (0.25dp 단위). */
    public CustomTheme withLineQ(int q) {
        return new CustomTheme(lightMode, lightRaw, darkMode, darkRaw, filled, borderQ, radiusDp, shadow, bold, shape, q, lineLen, lineRound, darkSame);
    }

    /** 밑줄 막대 길이 (키 너비의 %). */
    public CustomTheme withLineLen(int percent) {
        return new CustomTheme(lightMode, lightRaw, darkMode, darkRaw, filled, borderQ, radiusDp, shadow, bold, shape, lineQ, percent,
                lineRound, darkSame);
    }

    /** 밑줄 막대 길이 (키 너비에 대한 비율, 0.2~1). */
    public float lineFraction() {
        return lineLen / 100f;
    }

    /** 밑줄 막대 끝을 둥글릴지. */
    public CustomTheme withLineRound(boolean round) {
        return new CustomTheme(lightMode, lightRaw, darkMode, darkRaw, filled, borderQ, radiusDp, shadow, bold, shape, lineQ, lineLen, round, darkSame);
    }

    /** 밑줄 막대 두께 (dp). */
    public float lineDp() {
        return lineQ / (float) LINE_STEPS_PER_DP;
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
        int[] lr = lightRaw.clone(), dr = darkRaw.clone();
        if (line && borderQ == 0) {
            lr[SLOT_BORDER] = visibleBorder(lightRes, face);
            if (darkMode[SLOT_BORDER] == MODE_OWN) dr[SLOT_BORDER] = visibleBorder(darkRes, face);
        }
        return new CustomTheme(lightMode, lr, darkMode, dr, face, border, radiusDp, face ? shadow : 0, bold, shape, lineQ,
                lineLen, lineRound, darkSame);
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

    /** 강조색 위의 글자: 흰색과 짙은 회색 가운데 대비가 큰 쪽 (키보드 밖의 강조색 칩·고른 칸이 쓴다). */
    public int onAccent() {
        return onColor(accent);
    }

    /** 색 c 위에 쓸 글자 색 (흰색 또는 짙은 회색). */
    public static int onColor(int c) {
        return contrast(c, 0xFFFFFFFF) >= contrast(c, 0xFF1D1E21) ? 0xFFFFFFFF : 0xFF1D1E21;
    }

    /** 키 글자가 키 면에서 잘 보이는지: 대비가 이보다 낮으면 편집 화면이 알린다. */
    public static final double LOW_CONTRAST = 2.2;

    /**
     * 라이트 모드에서 영역마다 글자·아이콘과 그것이 놓이는 면(면이 없으면 바탕)의 대비 가운데 가장 낮은 것. '키 색에 알맞게'인 칸은
     * 이미 고를 수 있는 가장 잘 보이는 색이므로 빼고 센다 (모두 그러면 글자 키 글자로).
     */
    public double textContrast() {
        double c = Double.MAX_VALUE;
        for (int i : new int[]{SLOT_TEXT, SLOT_FN_TEXT, SLOT_ACCENT_TEXT, SLOT_NUMBER_TEXT, SLOT_TOOLBAR_TEXT}) {
            if (lightMode[i] == MODE_AUTO) continue;
            c = Math.min(c, contrast(lightRes[i], surfaceOf(i, lightRes)));
        }
        return c == Double.MAX_VALUE ? contrast(text, surfaceOf(SLOT_TEXT, lightRes)) : c;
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
        s.add(new Starter("기본", "Default", DEFAULT));
        s.add(new Starter("다크", "Dark", new CustomTheme(0xFF1B1C1F, 0xFF3A3B40, 0xFF2A2B2F, 0xFFECECEF, 0xFF7FA6FF,
                0xFF55575D, true, 0, 7, 0, false)));
        // Metro 모드의 키보드 (Windows Phone): 모서리 없는 네모 키, 그림자 없음, 강조색은 Metro 파랑(코발트),
        // 도구 막대 버튼은 바탕 없는 아이콘 (바탕과 같은 색). 다크 모드도 Metro 다크 그대로.
        s.add(new Starter("Metro", "Metro", new CustomTheme(0xFFD9D9D9, 0xFFFFFFFF, 0xFFB8B8B8, 0xFF000000, 0xFF1BA1E2,
                0xFFB8B8B8, true, 0, 0, 0, false)
                .withColor(SLOT_TOOLBAR, 0xFFD9D9D9)
                .withDarkColor(SLOT_BACKGROUND, 0xFF1F1F1F).withDarkColor(SLOT_KEY, 0xFF333333)
                .withDarkColor(SLOT_FUNCTION, 0xFF525252).withDarkColor(SLOT_TEXT, 0xFFFFFFFF)
                .withDarkColor(SLOT_ACCENT, 0xFF1BA1E2).withDarkColor(SLOT_BORDER, 0xFF525252)));
        // Nothing 모드의 키보드: 옅은 회색 종이 바탕에 흰 글자 키(다크는 OLED 검정에 짙은 회색), 빨간 엔터, 그림자 없음,
        // 도구 막대 버튼은 바탕 없는 아이콘.
        s.add(new Starter("Nothing", "Nothing", new CustomTheme(0xFFEEEEEE, 0xFFFFFFFF, 0xFFE0E0E0, 0xFF1A1A1A, 0xFFD71921,
                0xFFCCCCCC, true, 0, 7, 0, false)
                .withColor(SLOT_TOOLBAR, 0xFFEEEEEE)
                .withDarkColor(SLOT_BACKGROUND, 0xFF000000).withDarkColor(SLOT_KEY, 0xFF2C2C2C)
                .withDarkColor(SLOT_FUNCTION, 0xFF1C1C1C).withDarkColor(SLOT_TEXT, 0xFFE8E8E8)
                .withDarkColor(SLOT_ACCENT, 0xFFD71921).withDarkColor(SLOT_BORDER, 0xFF484848)));
        s.add(new Starter("화이트 라인", "White outline", new CustomTheme(0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF202124,
                0xFF202124, 0xFFBDC1C6, false, 1, 10, 0, false)
                .withColor(SLOT_FN_BORDER, 0xFFDADCE0)));   // 기능키는 한 단계 옅은 테두리
        s.add(new Starter("블랙 라인", "Black outline", new CustomTheme(0xFF000000, 0xFF000000, 0xFF000000, 0xFFF2F2F2,
                0xFFFFFFFF, 0xFF5C5C5C, false, 1, 10, 0, false)
                .withColor(SLOT_FN_BORDER, 0xFF3A3A3A)));   // 기능키는 한 단계 옅은 테두리
        s.add(new Starter("글자만", "Text only", new CustomTheme(0xFFF6F4EF, 0xFFF6F4EF, 0xFFF6F4EF, 0xFF2B2A28,
                0xFFE0663D, 0xFFCFCAC0, false, 0, 8, 0, true)
                // 숫자는 한 단계 옅은 갈색, 도구 막대는 강조색 아이콘
                .withColor(SLOT_NUMBER_TEXT, 0xFF8A8174).withColor(SLOT_TOOLBAR_TEXT, 0xFFE0663D)));
        s.add(new Starter("벚꽃", "Cherry blossom", new CustomTheme(0xFFFCE4EC, 0xFFFFFFFF, 0xFFF8BBD0, 0xFF5D2A3A,
                0xFFE05A87, 0xFFF48FB1, true, 0, 14, 30, false).withColor(SLOT_TOOLBAR, 0xFFF48FB1)));
        s.add(new Starter("민트", "Mint", new CustomTheme(0xFFE0F2EF, 0xFFFFFFFF, 0xFFB2DFD8, 0xFF1E3D38, 0xFF13A08A,
                0xFF80CBC0, true, 0, 12, 30, false)));
        s.add(new Starter("하늘", "Sky", new CustomTheme(0xFFDDEBFA, 0xFFF7FBFF, 0xFFB9D4F2, 0xFF1A3350, 0xFF2F7AE5,
                0xFF8DB4E2, true, 0, 18, 0, false)));
        s.add(new Starter("라벤더", "Lavender", new CustomTheme(0xFFEDE7F6, 0xFFFBF9FF, 0xFFD1C4E9, 0xFF35294F, 0xFF7E57C2,
                0xFFB39DDB, true, 1, 12, 0, false)));
        s.add(new Starter("코랄", "Coral", new CustomTheme(0xFFFFE9E3, 0xFFFFFFFF, 0xFFFFCCBC, 0xFF4A2219, 0xFFFF6F4F,
                0xFFFFAB91, true, 0, 24, 20, false)));
        s.add(new Starter("밤바다", "Midnight", new CustomTheme(0xFF0E1A2B, 0xFF1C2E47, 0xFF15243A, 0xFFE3ECF7, 0xFF4FC3F7,
                0xFF2E4A6E, true, 0, 10, 40, false)
                // 숫자 줄은 한 단계 깊게, 도구 막대는 바다빛 칩에 하늘색 아이콘
                .withColor(SLOT_NUMBER, 0xFF15243A).withColor(SLOT_TOOLBAR, 0xFF183A5A)
                .withColor(SLOT_TOOLBAR_TEXT, 0xFF9ADCF9)));
        s.add(new Starter("숲", "Forest", new CustomTheme(0xFF1E2A22, 0xFF2E3F33, 0xFF25332A, 0xFFE6EFE4, 0xFF8BC34A,
                0xFF44594A, true, 0, 8, 30, false)
                .withColor(SLOT_NUMBER, 0xFF25332A).withColor(SLOT_TOOLBAR, 0xFF3E5A36)
                .withColor(SLOT_TOOLBAR_TEXT, 0xFFC5E1A5)));
        s.add(new Starter("레트로", "Retro", new CustomTheme(0xFFE8DCC4, 0xFFF7F0E1, 0xFFD3C2A1, 0xFF3E2F1C, 0xFFD2603A,
                0xFF8C7351, true, 2, 4, 0, true).withBorderQ(6)   // 테두리 1.5dp
                // 도구 막대는 짙은 주황 테두리의 주황 칩에 크림색 아이콘
                .withColor(SLOT_NUMBER, 0xFFD3C2A1).withColor(SLOT_TOOLBAR, 0xFFD2603A)
                .withColor(SLOT_TOOLBAR_TEXT, 0xFFF7F0E1).withColor(SLOT_TOOLBAR_BORDER, 0xFF9C4127)));
        // 레트로와 같은 키 모양(굵은 글자, 1.5dp 테두리, 작은 곡률)에 이름난 기계식 키보드 키캡 색을 입힌 두 가지.
        // 차콜: 짙은 회색 글자 키·한 단계 더 짙은 기능키에 흰 각인, 빨간 엔터 (Dolch 계열 키캡). 바탕이 어두워 다크 모드도 같다.
        s.add(new Starter("차콜", "Charcoal", new CustomTheme(0xFF1F2023, 0xFF4B4E54, 0xFF35373B, 0xFFEEEAE2, 0xFFC8282E,
                0xFF17181A, true, 2, 4, 0, true).withBorderQ(6)
                // 엔터·도구 막대는 짙은 빨강 테두리의 빨간 칩에 흰 글자·아이콘
                .withColor(SLOT_ACCENT_TEXT, 0xFFF6F2EA).withColor(SLOT_ACCENT_BORDER, 0xFF8A1A1F)
                .withColor(SLOT_TOOLBAR, 0xFFC8282E).withColor(SLOT_TOOLBAR_TEXT, 0xFFF6F2EA)
                .withColor(SLOT_TOOLBAR_BORDER, 0xFF8A1A1F)));
        // 로즈: 미색 글자 키·분홍 기능키에 검정 각인, 검정 엔터에 분홍 각인 (Olivia 계열 키캡). 다크 모드는 검정 키에 분홍 각인,
        // 분홍 엔터로 그 키캡의 다크 판을 따른다.
        s.add(new Starter("로즈", "Rose", new CustomTheme(0xFFECE5DF, 0xFFF6F1EC, 0xFFE8B4AE, 0xFF2A2A2C, 0xFF2A2A2C,
                0xFFAE8E88, true, 2, 4, 0, true).withBorderQ(6)
                .withColor(SLOT_ACCENT_TEXT, 0xFFE8B4AE).withColor(SLOT_ACCENT_BORDER, 0xFF111112)
                // 도구 막대는 검정 칩에 분홍 아이콘
                .withColor(SLOT_TOOLBAR, 0xFF2A2A2C).withColor(SLOT_TOOLBAR_TEXT, 0xFFE8B4AE)
                .withColor(SLOT_TOOLBAR_BORDER, 0xFF111112)
                .withDarkColor(SLOT_BACKGROUND, 0xFF141415).withDarkColor(SLOT_KEY, 0xFF2A2A2C)
                .withDarkColor(SLOT_FUNCTION, 0xFF1E1E20).withDarkColor(SLOT_TEXT, 0xFFE8B4AE)
                .withDarkColor(SLOT_ACCENT, 0xFFE8B4AE).withDarkColor(SLOT_BORDER, 0xFF0A0A0B)
                .withDarkColor(SLOT_ACCENT_TEXT, 0xFF2A2A2C).withDarkColor(SLOT_ACCENT_BORDER, 0xFFA87E78)
                .withDarkColor(SLOT_TOOLBAR, 0xFFE8B4AE).withDarkColor(SLOT_TOOLBAR_TEXT, 0xFF2A2A2C)
                .withDarkColor(SLOT_TOOLBAR_BORDER, 0xFFA87E78)));
        // 민트 크림: 크림색 글자 키·따뜻한 회색 기능키에 짙은 회색 각인, 민트 엔터와 연어색 도구 막대 (9009 계열 키캡).
        s.add(new Starter("민트 크림", "Mint cream", new CustomTheme(0xFFD9D4C6, 0xFFEFEADC, 0xFFB5B2A7, 0xFF3A3936,
                0xFF8FCAB8, 0xFF8E8A7D, true, 2, 4, 0, true).withBorderQ(6)
                .withColor(SLOT_ACCENT_TEXT, 0xFF24453B).withColor(SLOT_ACCENT_BORDER, 0xFF5D9584)
                // 도구 막대는 짙은 연어색 테두리의 연어색 칩에 짙은 갈색 아이콘
                .withColor(SLOT_TOOLBAR, 0xFFE59C90).withColor(SLOT_TOOLBAR_TEXT, 0xFF3E2824)
                .withColor(SLOT_TOOLBAR_BORDER, 0xFFB46A5E)));
        s.add(new Starter("네온", "Neon", new CustomTheme(0xFF0A0A0F, 0xFF0A0A0F, 0xFF0A0A0F, 0xFF39FF88, 0xFFFF2E9A,
                0xFF39FF88, false, 1, 6, 0, true)
                // 숫자는 청록 네온, 도구 막대·엔터는 분홍 네온 (글자와 테두리를 같은 빛으로)
                .withColor(SLOT_NUMBER_TEXT, 0xFF2EE6FF).withColor(SLOT_NUMBER_BORDER, 0xFF2EE6FF)
                .withColor(SLOT_TOOLBAR_TEXT, 0xFFFF2E9A).withColor(SLOT_TOOLBAR_BORDER, 0xFFFF2E9A)
                .withColor(SLOT_ACCENT_BORDER, 0xFFFF2E9A)));
        s.add(new Starter("캔디", "Candy", new CustomTheme(0xFFFFF3B0, 0xFFFFFFFF, 0xFFFFD6E8, 0xFF3D2C5C, 0xFF9B5DE5,
                0xFF3D2C5C, true, 2, 16, 0, true)
                .withColor(SLOT_NUMBER, 0xFFC8F4E1).withColor(SLOT_TOOLBAR, 0xFFE3D4FA)
                .withColor(SLOT_NUMBER_TEXT, 0xFF1E5E48)));
        // 밑줄 형태: 막대는 영역마다 고른 키 색이다
        s.add(new Starter("노트", "Notebook", new CustomTheme(0xFFF7F3EA, 0xFFCFC4B0, 0xFFB3A68E, 0xFF2B2A28, 0xFFD2603A,
                0xFF8C7351, true, 0, 7, 0, false).withShape(KeyShape.UNDERLINE).withLineQ(6)
                // 기능키·도구 막대는 갈색, 숫자 줄은 공책 여백선 같은 붉은 주황 (글자와 밑줄 모두)
                .withColor(SLOT_FN_TEXT, 0xFF8C7351).withColor(SLOT_NUMBER, 0xFFC4553A).withColor(SLOT_NUMBER_TEXT, 0xFFC4553A)
                .withColor(SLOT_TOOLBAR_TEXT, 0xFF8C7351)));
        s.add(new Starter("그래파이트", "Graphite", new CustomTheme(0xFF121417, 0xFF454B54, 0xFF30353C, 0xFFEDEFF2, 0xFF5BE3C4,
                0xFF6B727C, true, 0, 7, 0, true).withShape(KeyShape.UNDERLINE).withLineQ(12).withLineLen(70)
                .withLineRound(false)
                // 기능키는 차분한 회색, 숫자 줄(글자와 밑줄)·도구 막대는 민트
                .withColor(SLOT_FN_TEXT, 0xFF8E96A1).withColor(SLOT_NUMBER, 0xFF5BE3C4).withColor(SLOT_NUMBER_TEXT, 0xFF5BE3C4)
                .withColor(SLOT_TOOLBAR_TEXT, 0xFF5BE3C4)));
        // 고대비 (접근성): 검정 바탕에 굵은 흰 글자와 두꺼운 흰 테두리, 노란 엔터에 검정 글자. 기능키·도구 막대는 노란 아이콘으로
        // 글자 키와 구분하고, 다크 모드도 같다 (바탕이 이미 어둡다).
        s.add(new Starter("고대비", "High contrast", new CustomTheme(0xFF000000, 0xFF000000, 0xFF000000, 0xFFFFFFFF,
                0xFFFFE000, 0xFFFFFFFF, true, 2, 6, 0, true)
                .withColor(SLOT_FN_TEXT, 0xFFFFE000).withColor(SLOT_TOOLBAR_TEXT, 0xFFFFE000)
                .withColor(SLOT_ACCENT_TEXT, 0xFF000000)));
        STARTERS = Collections.unmodifiableList(s);
    }

    public static List<Starter> starters() {
        return STARTERS;
    }

    // ---------------------------------------------------------------- 설정 값

    /**
     * 설정에 저장할 값 (이름 → Integer·Boolean). 고른 색은 칸 이름에, 기본과 다른 방법은 칸 이름 + {@link #MODE_SUFFIX}에.
     * 다크 모드는 따로 정한 칸만.
     */
    public Map<String, Object> toValues() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < SLOTS; i++) {
            if (lightMode[i] == MODE_OWN) m.put(SLOT_KEYS[i], lightRaw[i]);
            else if (lightMode[i] != defaultMode(i)) m.put(SLOT_KEYS[i] + MODE_SUFFIX, lightMode[i]);
        }
        for (int i = 0; i < SLOTS; i++) {
            if (darkMode[i] == MODE_OWN) m.put(darkKey(i), darkRaw[i]);
            else if (darkMode[i] != MODE_UNSET) m.put(darkKey(i) + MODE_SUFFIX, darkMode[i]);
        }
        m.put(FILL, filled);
        m.put(BORDER, borderQ);
        m.put(RADIUS, radiusDp);
        m.put(SHADOW, shadow);
        m.put(BOLD, bold);
        m.put(SHAPE, shape);
        m.put(LINE, lineQ);
        m.put(LINE_LEN, lineLen);
        m.put(LINE_ROUND, lineRound);
        if (darkSame) m.put(DARK_SAME, true);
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
        int[] lm = new int[SLOTS], lr = new int[SLOTS], dm = new int[SLOTS], dr = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            Integer mode = src.intValue(SLOT_KEYS[i] + MODE_SUFFIX), c = src.intValue(SLOT_KEYS[i]);
            if (mode != null && mode != MODE_OWN && valid(i, mode)) {
                lm[i] = mode;
            } else if (c != null) {
                lm[i] = MODE_OWN;
                lr[i] = c;
            } else {
                lm[i] = defaultMode(i);
                lr[i] = d.lightRaw[i];   // 바탕~테두리는 기본 색
            }
            Integer dMode = src.intValue(darkKey(i) + MODE_SUFFIX), dc = src.intValue(darkKey(i));
            if (dMode != null && dMode != MODE_OWN && valid(i, dMode)) {
                dm[i] = dMode;
            } else if (dc != null) {
                dm[i] = MODE_OWN;
                dr[i] = dc;
            } else {
                dm[i] = MODE_UNSET;
            }
        }
        Integer lq = src.intValue(LINE);
        if (lq == null) {
            Integer old = src.intValue(LINE_HALF_OLD);
            lq = old != null ? old * 2 : d.lineQ;
        }
        return new CustomTheme(lm, lr, dm, dr, fill, bq, intOf(src, RADIUS, d.radiusDp), intOf(src, SHADOW, d.shadow),
                boolOf(src, BOLD, d.bold), intOf(src, SHAPE, d.shape), lq,
                intOf(src, LINE_LEN, d.lineLen), boolOf(src, LINE_ROUND, d.lineRound), boolOf(src, DARK_SAME, false));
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
        return filled == t.filled && borderQ == t.borderQ && radiusDp == t.radiusDp && shadow == t.shadow
                && bold == t.bold && shape == t.shape && lineQ == t.lineQ && lineLen == t.lineLen && lineRound == t.lineRound
                && darkSame == t.darkSame
                && Arrays.equals(lightMode, t.lightMode) && Arrays.equals(lightRaw, t.lightRaw)
                && Arrays.equals(darkMode, t.darkMode) && Arrays.equals(darkRaw, t.darkRaw);
    }

    @Override
    public int hashCode() {
        int h = Arrays.hashCode(lightMode);
        h = h * 31 + Arrays.hashCode(lightRaw);
        h = h * 31 + Arrays.hashCode(darkMode);
        h = h * 31 + Arrays.hashCode(darkRaw);
        h = h * 31 + (filled ? 1 : 0);
        h = h * 31 + borderQ;
        h = h * 31 + radiusDp;
        h = h * 31 + shadow;
        h = h * 31 + shape;
        h = h * 31 + lineQ;
        h = h * 31 + lineLen;
        h = h * 31 + (lineRound ? 1 : 0);
        h = h * 31 + (darkSame ? 1 : 0);
        return h * 31 + (bold ? 1 : 0);
    }

    // ---------------------------------------------------------------- 색 계산

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /** 저장된 모서리 곡률을 쓸 수 있는 값으로 (0~{@link #MAX_RADIUS}dp). */
    public static int cleanRadius(int dp) {
        return clamp(dp, 0, MAX_RADIUS);
    }

    /** 저장된 그림자 세기를 쓸 수 있는 값으로 (0 = 없음, 아니면 {@link #MIN_SHADOW_ON}~100). */
    public static int cleanShadow(int v) {
        int s = clamp(v, 0, 100);
        return s == 0 ? 0 : Math.max(MIN_SHADOW_ON, s);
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
