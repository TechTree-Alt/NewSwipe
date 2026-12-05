package com.alternative_studios.newswipe.keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 사용자가 직접 꾸미는 키보드 테마 (내 테마). 색 여섯 가지(바탕, 글자 키, 기능키, 키 글자, 강조, 테두리)와 키 모양(키 형태
 * {@link KeyShape}, 키 배경 진하기, 테두리 두께, 모서리 곡률, 그림자, 굵은 글자)을 담는다. 눌린 키·힌트·말풍선 색처럼 고르지 않는 색은 고른 색에서 알아서 만든다
 * ({@link KeyboardTheme}가 쓴다).
 *
 * <p>쓰고 있는 내 테마는 설정에 {@link #PREFIX}로 시작하는 값으로 저장한다. 이 앞말은 프리셋의 테마 부분(PresetParts.THEME_PREFIX
 * "theme_")으로 시작하므로 프리셋 코드에 그대로 담기고 적용된다. 값을 읽을 때는 타입과 범위를 확인하고, 없거나 잘못된 값은
 * 기본값({@link #DEFAULT})으로 둔다.
 *
 * <p>Android API를 쓰지 않아 순수 JUnit으로 시험한다 (색 계산도 직접 한다).
 */
public final class CustomTheme {
    /** 설정 값 이름의 앞말. */
    public static final String PREFIX = "theme_c_";
    public static final String BACKGROUND = PREFIX + "bg", KEY = PREFIX + "key", FUNCTION = PREFIX + "fn",
            TEXT = PREFIX + "text", ACCENT = PREFIX + "accent", BORDER_COLOR = PREFIX + "border_color",
            KEY_ALPHA = PREFIX + "key_alpha", BORDER = PREFIX + "border_q", RADIUS = PREFIX + "radius",
            SHADOW = PREFIX + "shadow", BOLD = PREFIX + "bold", SHAPE = PREFIX + "shape";
    /** 예전 테두리 두께 (dp 단위). 읽을 때만 쓴다: {@link #BORDER}(0.25dp 단위)가 없으면 이 값의 네 배. */
    static final String BORDER_DP_OLD = PREFIX + "border";

    /** 색 칸 (편집 화면의 차례). */
    public static final int SLOT_BACKGROUND = 0, SLOT_KEY = 1, SLOT_FUNCTION = 2, SLOT_TEXT = 3, SLOT_ACCENT = 4,
            SLOT_BORDER = 5;
    public static final int SLOTS = 6;
    private static final String[] SLOT_KEYS = {BACKGROUND, KEY, FUNCTION, TEXT, ACCENT, BORDER_COLOR};

    /** 범위. */
    public static final int MAX_BORDER = 4, MAX_RADIUS = 24, MIN_SHADOW_ON = 10;
    /** 테두리 두께의 단위 수: 0.25dp씩, 최대 {@link #MAX_BORDER}dp. */
    public static final int BORDER_STEPS_PER_DP = 4, MAX_BORDER_Q = MAX_BORDER * BORDER_STEPS_PER_DP;

    /** 키보드 바탕. */
    public final int background;
    /** 글자 키 면. */
    public final int key;
    /** 기능키 면 (Shift·⌫·기호·스페이스바 등). */
    public final int function;
    /** 키 글자·아이콘. */
    public final int text;
    /** 강조색 키 (엔터, Shift 고정). */
    public final int accent;
    /** 키 테두리 (두께가 0이면 쓰지 않는다). */
    public final int borderColor;
    /** 키 배경 진하기 % (0 = 배경 없이 글자만, 100 = 꽉 찬 면). */
    public final int keyAlpha;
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

    /** 테두리 두께를 dp로 주는 짧은 꼴 (형태는 둥근 사각형): 추천 스타일과 시험에서 쓴다. */
    public CustomTheme(int background, int key, int function, int text, int accent, int borderColor, int keyAlpha,
                       int borderDp, int radiusDp, int shadow, boolean bold) {
        this(background, key, function, text, accent, borderColor, keyAlpha, borderDp * BORDER_STEPS_PER_DP, radiusDp, shadow,
                bold, KeyShape.ROUNDED);
    }

    /** @param borderQ 테두리 두께 (0.25dp 단위) */
    public CustomTheme(int background, int key, int function, int text, int accent, int borderColor, int keyAlpha,
                       int borderQ, int radiusDp, int shadow, boolean bold, int shape) {
        this.background = opaque(background);
        this.key = opaque(key);
        this.function = opaque(function);
        this.text = opaque(text);
        this.accent = opaque(accent);
        this.borderColor = opaque(borderColor);
        this.keyAlpha = clamp(keyAlpha, 0, 100);
        this.borderQ = clamp(borderQ, 0, MAX_BORDER_Q);
        this.radiusDp = clamp(radiusDp, 0, MAX_RADIUS);
        int s = clamp(shadow, 0, 100);
        this.shadow = s == 0 ? 0 : Math.max(MIN_SHADOW_ON, s);
        this.bold = bold;
        this.shape = KeyShape.valid(shape) ? shape : KeyShape.ROUNDED;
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

    /** 모든 값을 정해 새 테마 (바꾸기 메서드가 쓴다). */
    private CustomTheme copy(int bg, int k, int fn, int tx, int ac, int bc, int alpha, int bq, int rad, int sh, boolean b, int shp) {
        return new CustomTheme(bg, k, fn, tx, ac, bc, alpha, bq, rad, sh, b, shp);
    }

    /** 처음 만드는 테마의 기본 모양: NewSwipe 기본 모드(라이트)와 같은 색, 꽉 찬 키, 테두리 없음. */
    public static final CustomTheme DEFAULT = new CustomTheme(0xFFE6E8EC, 0xFFFFFFFF, 0xFFCDD1D8, 0xFF1D1E21, 0xFF2F62E8,
            0xFFB4BAC4, 100, 0, 7, 0, false);

    // ---------------------------------------------------------------- 바꾸기 (새 객체)

    public int color(int slot) {
        switch (slot) {
            case SLOT_BACKGROUND: return background;
            case SLOT_KEY: return key;
            case SLOT_FUNCTION: return function;
            case SLOT_TEXT: return text;
            case SLOT_ACCENT: return accent;
            case SLOT_BORDER: return borderColor;
            default: throw new IllegalArgumentException("slot " + slot);
        }
    }

    public CustomTheme withColor(int slot, int c) {
        return copy(slot == SLOT_BACKGROUND ? c : background, slot == SLOT_KEY ? c : key,
                slot == SLOT_FUNCTION ? c : function, slot == SLOT_TEXT ? c : text, slot == SLOT_ACCENT ? c : accent,
                slot == SLOT_BORDER ? c : borderColor, keyAlpha, borderQ, radiusDp, shadow, bold, shape);
    }

    public CustomTheme withKeyAlpha(int v) {
        return copy(background, key, function, text, accent, borderColor, v, borderQ, radiusDp, shadow, bold, shape);
    }

    /** 테두리 두께를 dp로. */
    public CustomTheme withBorder(int dp) {
        return withBorderQ(dp * BORDER_STEPS_PER_DP);
    }

    /** 테두리 두께를 0.25dp 단위로. */
    public CustomTheme withBorderQ(int q) {
        return copy(background, key, function, text, accent, borderColor, keyAlpha, q, radiusDp, shadow, bold, shape);
    }

    public CustomTheme withRadius(int dp) {
        return copy(background, key, function, text, accent, borderColor, keyAlpha, borderQ, dp, shadow, bold, shape);
    }

    public CustomTheme withShadow(int v) {
        return copy(background, key, function, text, accent, borderColor, keyAlpha, borderQ, radiusDp, v, bold, shape);
    }

    public CustomTheme withBold(boolean b) {
        return copy(background, key, function, text, accent, borderColor, keyAlpha, borderQ, radiusDp, shadow, b, shape);
    }

    public CustomTheme withShape(int s) {
        return copy(background, key, function, text, accent, borderColor, keyAlpha, borderQ, radiusDp, shadow, bold, s);
    }

    /** 키 모양 (편집 화면의 네 가지 고르기): 꽉 찬 면, 면 + 테두리, 테두리만, 글자만. */
    public static final int STYLE_FILLED = 0, STYLE_FILLED_BORDER = 1, STYLE_OUTLINE = 2, STYLE_TEXT_ONLY = 3;

    /** 지금 값이 어느 키 모양에 드는지. */
    public int style() {
        if (keyAlpha > 0) return borderQ > 0 ? STYLE_FILLED_BORDER : STYLE_FILLED;
        return borderQ > 0 ? STYLE_OUTLINE : STYLE_TEXT_ONLY;
    }

    /**
     * 키 모양을 바꾼다. 이미 그 모양에 드는 세부 값(진하기·두께)은 그대로 두고, 맞지 않는 값만 그 모양의 보통 값으로 바꾼다.
     * 테두리를 처음 켜면 테두리 색이 바탕·키에 묻히지 않게 글자 색 쪽으로 정한다.
     */
    public CustomTheme withStyle(int style) {
        boolean face = style == STYLE_FILLED || style == STYLE_FILLED_BORDER;
        boolean line = style == STYLE_FILLED_BORDER || style == STYLE_OUTLINE;
        int alpha = face ? (keyAlpha > 0 ? keyAlpha : 100) : 0;
        int border = line ? (borderQ > 0 ? borderQ : BORDER_STEPS_PER_DP) : 0;
        int bc = borderColor;
        if (line && borderQ == 0 && (contrast(bc, background) < 1.6 || (face && contrast(bc, key) < 1.3))) {
            bc = blend(text, face ? key : background, face ? 0.55f : 0.25f);
        }
        return copy(background, key, function, text, accent, bc, alpha, border, radiusDp, face ? shadow : 0, bold, shape);
    }

    // ---------------------------------------------------------------- 만들어 쓰는 색

    /** 어두운 테마인지 (바탕이 어두우면): 다크 모드처럼 그림자를 짙게, 패널을 어두운 모양으로 그린다. */
    public boolean dark() {
        return luminance(background) < 0.2;
    }

    /** 키 배경 진하기를 색의 알파(0~255)로. */
    public int faceAlpha() {
        return Math.round(keyAlpha * 2.55f);
    }

    /** 바탕 위에 진하기만큼 얹은 글자 키 면이 실제로 보이는 색 (불투명). */
    public int keyOnBackground() {
        return blend(background, key, keyAlpha / 100f);
    }

    /** 눌린 키 면: 키 면을 글자 색 쪽으로 조금 (밝은 면은 어둡게, 어두운 면은 밝게 보인다). */
    public int keyPressed() {
        return blend(key, text, 0.18f);
    }

    /** 힌트 글자: 글자 색과 키 면의 가운데쯤. */
    public int hint() {
        return blend(text, keyOnBackground(), 0.42f);
    }

    /** 누름 말풍선·길게 누르기 창의 면 (늘 불투명). 키 배경이 없거나 옅어 바탕과 구분되지 않으면 글자 색 쪽으로 조금 띄운다. */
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

    /** 키 글자가 키 면(진하기를 넣어 바탕에 얹은 색)에서 잘 보이는지: 대비가 이보다 낮으면 편집 화면이 알린다. */
    public static final double LOW_CONTRAST = 2.2;

    public double textContrast() {
        return Math.min(contrast(text, keyOnBackground()), contrast(text, blend(background, function, keyAlpha / 100f)));
    }

    // ---------------------------------------------------------------- 색 하나로 맞추기

    /**
     * 색 하나로 테마 전체의 색을 맞춘다. dark면 어두운 바탕, 아니면 밝은 바탕에 그 색의 기운을 옅게 깔고, 강조색 키는 그 색 그대로
     * (어두운 바탕에서 너무 어두우면 조금 밝게) 쓴다. 키 모양은 그대로 둔다.
     */
    public CustomTheme harmonized(int base, boolean dark) {
        base = opaque(base);
        float[] hsv = toHsv(base);
        float h = hsv[0], s = Math.min(hsv[1], 1f);
        int bg, k, fn, tx, ac, bc;
        if (dark) {
            bg = fromHsv(h, s * 0.35f, 0.11f);
            k = fromHsv(h, s * 0.28f, 0.22f);
            fn = fromHsv(h, s * 0.32f, 0.16f);
            tx = fromHsv(h, s * 0.06f, 0.95f);
            ac = luminance(base) < 0.12 ? blend(base, 0xFFFFFFFF, 0.35f) : base;
            bc = fromHsv(h, s * 0.3f, 0.36f);
        } else {
            bg = fromHsv(h, s * 0.12f, 0.93f);
            k = fromHsv(h, s * 0.03f, 1f);
            fn = fromHsv(h, s * 0.2f, 0.84f);
            tx = fromHsv(h, s * 0.35f, 0.14f);
            ac = luminance(base) > 0.75 ? blend(base, 0xFF000000, 0.3f) : base;
            bc = fromHsv(h, s * 0.25f, 0.72f);
        }
        return copy(bg, k, fn, tx, ac, bc, keyAlpha, borderQ, radiusDp, shadow, bold, shape);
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
                0xFF55575D, 100, 0, 7, 0, false)));
        s.add(new Starter("블랙 라인", "Black outline", new CustomTheme(0xFF000000, 0xFF000000, 0xFF000000, 0xFFF2F2F2,
                0xFFFFFFFF, 0xFF5C5C5C, 0, 1, 10, 0, false)));
        s.add(new Starter("화이트 라인", "White outline", new CustomTheme(0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF202124,
                0xFF202124, 0xFFBDC1C6, 0, 1, 10, 0, false)));
        s.add(new Starter("글자만", "Text only", new CustomTheme(0xFFF6F4EF, 0xFFF6F4EF, 0xFFF6F4EF, 0xFF2B2A28,
                0xFFE0663D, 0xFFCFCAC0, 0, 0, 8, 0, true)));
        s.add(new Starter("벚꽃", "Cherry blossom", new CustomTheme(0xFFFCE4EC, 0xFFFFFFFF, 0xFFF8BBD0, 0xFF5D2A3A,
                0xFFE05A87, 0xFFF48FB1, 100, 0, 14, 30, false)));
        s.add(new Starter("민트", "Mint", new CustomTheme(0xFFE0F2EF, 0xFFFFFFFF, 0xFFB2DFD8, 0xFF1E3D38, 0xFF13A08A,
                0xFF80CBC0, 100, 0, 12, 30, false)));
        s.add(new Starter("하늘", "Sky", new CustomTheme(0xFFDDEBFA, 0xFFF7FBFF, 0xFFB9D4F2, 0xFF1A3350, 0xFF2F7AE5,
                0xFF8DB4E2, 100, 0, 18, 0, false)));
        s.add(new Starter("라벤더", "Lavender", new CustomTheme(0xFFEDE7F6, 0xFFFBF9FF, 0xFFD1C4E9, 0xFF35294F, 0xFF7E57C2,
                0xFFB39DDB, 100, 1, 12, 0, false)));
        s.add(new Starter("밤바다", "Midnight", new CustomTheme(0xFF0E1A2B, 0xFF1C2E47, 0xFF15243A, 0xFFE3ECF7, 0xFF4FC3F7,
                0xFF2E4A6E, 100, 0, 10, 40, false)));
        s.add(new Starter("네온", "Neon", new CustomTheme(0xFF0A0A0F, 0xFF0A0A0F, 0xFF0A0A0F, 0xFF39FF88, 0xFFFF2E9A,
                0xFF39FF88, 0, 1, 6, 0, true)));
        s.add(new Starter("숲", "Forest", new CustomTheme(0xFF1E2A22, 0xFF2E3F33, 0xFF25332A, 0xFFE6EFE4, 0xFF8BC34A,
                0xFF44594A, 100, 0, 8, 30, false)));
        s.add(new Starter("레트로", "Retro", new CustomTheme(0xFFE8DCC4, 0xFFF7F0E1, 0xFFD3C2A1, 0xFF3E2F1C, 0xFFD2603A,
                0xFF8C7351, 100, 2, 4, 0, true)));
        s.add(new Starter("코랄", "Coral", new CustomTheme(0xFFFFE9E3, 0xFFFFFFFF, 0xFFFFCCBC, 0xFF4A2219, 0xFFFF6F4F,
                0xFFFFAB91, 100, 0, 24, 20, false)));
        s.add(new Starter("모노", "Mono", new CustomTheme(0xFF2B2B2B, 0xFF2B2B2B, 0xFF2B2B2B, 0xFFFFFFFF, 0xFFFFFFFF,
                0xFFFFFFFF, 12, 1, 0, 0, false)));
        s.add(new Starter("캔디", "Candy", new CustomTheme(0xFFFFF3B0, 0xFFFFFFFF, 0xFFFFD6E8, 0xFF3D2C5C, 0xFF9B5DE5,
                0xFF3D2C5C, 100, 2, 16, 0, true)));
        STARTERS = Collections.unmodifiableList(s);
    }

    public static List<Starter> starters() {
        return STARTERS;
    }

    // ---------------------------------------------------------------- 설정 값

    /** 설정에 저장할 값 (이름 → Integer·Boolean). */
    public Map<String, Object> toValues() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < SLOTS; i++) m.put(SLOT_KEYS[i], color(i));
        m.put(KEY_ALPHA, keyAlpha);
        m.put(BORDER, borderQ);
        m.put(RADIUS, radiusDp);
        m.put(SHADOW, shadow);
        m.put(BOLD, bold);
        m.put(SHAPE, shape);
        return m;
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
        return new CustomTheme(intOf(src, BACKGROUND, d.background), intOf(src, KEY, d.key), intOf(src, FUNCTION, d.function),
                intOf(src, TEXT, d.text), intOf(src, ACCENT, d.accent), intOf(src, BORDER_COLOR, d.borderColor),
                intOf(src, KEY_ALPHA, d.keyAlpha), bq, intOf(src, RADIUS, d.radiusDp), intOf(src, SHADOW, d.shadow),
                boolOf(src, BOLD, d.bold), intOf(src, SHAPE, d.shape));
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
                && accent == t.accent && borderColor == t.borderColor && keyAlpha == t.keyAlpha && borderQ == t.borderQ
                && radiusDp == t.radiusDp && shadow == t.shadow && bold == t.bold && shape == t.shape;
    }

    @Override
    public int hashCode() {
        int h = background;
        h = h * 31 + key;
        h = h * 31 + function;
        h = h * 31 + text;
        h = h * 31 + accent;
        h = h * 31 + borderColor;
        h = h * 31 + keyAlpha;
        h = h * 31 + borderQ;
        h = h * 31 + radiusDp;
        h = h * 31 + shadow;
        h = h * 31 + shape;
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
