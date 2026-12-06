package com.alternative_studios.newswipe.keyboard;

import android.content.Context;

import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.Prefs;

/** 키보드 색상. 기기의 다크 모드 설정을 따른다. */
public final class KeyboardTheme {
    public final boolean dark;
    public final int background;
    public final int key;
    public final int keyPressed;
    public final int functionKey;
    public final int accent;
    public final int onAccent;
    public final int text;
    public final int hint;
    public final int popup;
    public final int popupSelected;
    public final int divider;
    /** 숫자 줄 키 면과 그 글자 색: 내 테마에서 따로 고를 수 있고, 그 밖에는 글자 키 색·키 글자 색. */
    public final int numberKey, numberText;
    /** 도구 막대 버튼 면과 아이콘 색: 내 테마에서 따로 고를 수 있고, 그 밖에는 기능키 색·키 글자 색. */
    public final int toolbar, toolbarIcon;
    /** 기능키 글자·아이콘: 내 테마에서 따로 고를 수 있고, 그 밖에는 키 글자 색. */
    public final int functionText;
    /** 강조색 키(엔터·Shift 고정)의 글자·아이콘: 내 테마에서 따로 고를 수 있고, 그 밖에는 onAccent. */
    public final int accentText;
    /**
     * 면을 '밝게' 할 때 섞는 색. 라이트 모드는 키 면보다 밝은 바탕색, 다크 모드는 바탕색이 키 면보다 어두워서
     * 그쪽으로 섞으면 오히려 어두워지므로 흰색이다.
     */
    public final int lift;
    /** Neumorphism 모드: 키·버튼이 바탕에서 솟아오르고 누르면 안으로 들어간다 (ui.Neu). Metro 모드에서는 늘 꺼져 있다. */
    public final boolean neu;
    /**
     * Metro UI 모드 (실험적): Windows Phone 키보드처럼 모서리 없는 네모 키, 짙은 회색 글자 키와 더 밝은 회색 기능키,
     * 누른 키는 강조색으로 빛난다 (keyPressed가 강조색이다).
     */
    public final boolean metro;
    /**
     * Nothing 모드: OLED 검정(다크)·회백색(라이트) 바탕에 그림자 없는 면, 글자 키는 한 단계 밝은 면, 기능키는 바탕에 가까운 면.
     * 누른 키는 밝아지고(테두리 색), 강조색 키(엔터)는 신호 빨강 하나다 (accent가 빨강). Shift 고정은 빨강 대신 제목색으로 뒤집는다.
     */
    public final boolean nothing;
    /** Nothing: 제목색(다크 흰색·라이트 검정)과 그 위의 글자색 (Shift 고정·고른 말풍선 칸). */
    public final int display, onDisplay;
    /**
     * 켜짐·고름을 나타내는 색과 그 위의 글자색 (고정한 핀, 켜진 탭, 선택 모드 키, 설정 화면 미리보기의 편집 표시).
     * 보통은 강조색이고, Nothing은 빨강을 엔터·되돌릴 수 없는 동작에만 쓰므로 제목색이다.
     */
    public final int active, onActive;
    /**
     * 글자 키(라이트 모드는 흰색)·기능키(회색) 면 그라데이션을 맞추는 값 (% 단위, 인덱스는 T_*).
     * 모드마다 고정이다 ({@link #LIGHT_TUNE}, {@link #DARK_TUNE}).
     */
    public final int[] neuTune;
    public static final int T_KEY_START = 0, T_KEY_END = 1, T_FN_SHIFT = 2, T_FN_START = 3, T_FN_END_TINT = 4,
            T_FN_END = 5;
    /** 라이트 모드 값: 글자 키 면(왼쪽 위 0%, 끝 50%), 기능키 면(5%, 5%, 0%, 50%). */
    private static final int[] LIGHT_TUNE = {0, 50, 5, 5, 0, 50};
    /** 다크 모드 값: 글자 키 면(왼쪽 위 20%, 끝 100%), 기능키 면(-30%, 20%, 0%, 100%). */
    private static final int[] DARK_TUNE = {20, 100, -30, 20, 0, 100};
    /**
     * 그림자 강도 % — {흰색(글자) 키 밝은·어두운, 회색 키 밝은·어두운, 강조색 키 밝은·어두운,
     * 눌린 강조색 키 안쪽 흰 그림자, 눌린 강조색 키 안쪽 어두운 그림자}.
     */
    public final int[] neuShadow;
    /** 긴 항목(스페이스바, 칩 등) 윗변·왼쪽 변 안쪽 띠의 폭 (dp). 라이트 모드의 흰색 긴 항목은 따로 정해져 있다 (Neu). */
    public final int neuEdgeDp;
    private static final int EDGE_DP = 20;
    /** 긴 흰색 항목(회색·강조색 면 제외)의 밝은 그림자 강도, 그 면의 원래 값에 대한 % (100 = 그대로). */
    public final int neuLongLight;
    private static final int LONG_LIGHT_LIGHT = 200, LONG_LIGHT_DARK = 130;
    private static final int[] LIGHT_SHADOW = {100, 45, 75, 55, 100, 75, 60, 40};
    /** 다크 모드의 강조색 면은 아주 밝아 밝은 그림자가 눌려 작아 보이므로 다른 키의 두 배쯤이다. */
    private static final int[] DARK_SHADOW = {13, 80, 13, 80, 27, 80, 40, 70};

    /** neuTune의 i번째 값을 0~1 비율(회색 면 색은 -1~1)로. */
    public float tune(int i) {
        return neuTune[i] / 100f;
    }
    /** Neumorphism 그림자: 왼쪽 위 밝은 그림자, 오른쪽 아래 어두운 그림자. 흰색(글자) 키 값이고 눌린 면 안쪽에도 쓴다. */
    public final int neuLight;
    public final int neuDark;
    /** 회색 기능키 면의 그림자. */
    public final int neuLightFunction, neuDarkFunction;
    /** 눌려 들어간 강조색 면의 안쪽 밝은 그림자. */
    public final int neuPressedAccent, neuPressedAccentDark;
    /** 강조색 키 면의 그림자. */
    public final int neuLightAccent, neuDarkAccent;

    /**
     * 내 테마 ({@link CustomTheme})로 그리면 그 테마, 아니면 null. 내 테마는 기본 모드의 평평한 키 위에 키 배경 채우기·형태·테두리·
     * 굵은 글자를 더해 그린다 (Neumorphism·Metro·Nothing은 늘 꺼져 있다).
     */
    public final CustomTheme custom;
    /** 키 면의 알파: 내 테마에서 키 배경을 칠하지 않으면 0, 그 밖에는 늘 255. */
    public final int faceAlpha;
    /** 키 테두리 두께 (dp, 0이면 없음): 내 테마만. */
    public final float borderDp;
    /** 키 테두리 색 (글자 키): 내 테마만. */
    public final int border;
    /** 기능키·숫자 줄 키·도구 막대 버튼·강조색 키의 테두리 색: 내 테마만. */
    public final int functionBorder, numberBorder, toolbarBorder, accentBorder;
    /** 키 형태 ({@link KeyShape}): 내 테마만 고르고, 다른 모드는 늘 둥근 사각형. */
    public final int shape;
    /** 키 글자를 굵게: 내 테마만. */
    public final boolean bold;

    private KeyboardTheme(boolean dark, int accentColor, int onAccentColor, boolean neu, boolean metro, boolean nothing,
                          int[] tune, int[] shadows) {
        this.dark = dark;
        this.nothing = nothing && !metro;
        this.neu = neu && !metro && !this.nothing;
        this.metro = metro;
        custom = null;
        faceAlpha = 255;
        borderDp = 0;
        border = 0;
        functionBorder = numberBorder = toolbarBorder = accentBorder = 0;
        shape = KeyShape.ROUNDED;
        bold = false;
        display = dark ? 0xFFFFFFFF : 0xFF000000;
        onDisplay = dark ? 0xFF000000 : 0xFFFFFFFF;
        neuTune = tune;
        neuShadow = shadows;
        neuEdgeDp = EDGE_DP;
        neuLongLight = dark ? LONG_LIGHT_DARK : LONG_LIGHT_LIGHT;
        // 밝은 그림자는 흰색, 어두운 그림자는 다크 모드는 검은색이고 라이트 모드는 푸른 회색 (회색 키는 더 어두운 회색).
        int lo = dark ? 0 : 0xA0A8B6, loFn = dark ? 0 : 0x808A9A;
        neuLight = alpha(shadows[0]) | 0xFFFFFF;
        neuDark = alpha(shadows[1]) | lo;
        neuLightFunction = alpha(shadows[2]) | 0xFFFFFF;
        neuDarkFunction = alpha(shadows[3]) | loFn;
        neuLightAccent = alpha(shadows[4]) | 0xFFFFFF;
        neuPressedAccent = alpha(shadows[6]) | 0xFFFFFF;
        neuPressedAccentDark = alpha(shadows[7]);   // 눌린 강조색 면의 안쪽 그림자는 모드와 상관없이 검은색
        neuDarkAccent = alpha(shadows[5]) | lo;
        if (this.nothing && dark) {
            // Nothing (다크, 어두운 방의 계기판): OLED 검정 바탕, 글자 키 #2C2C2C(검정과 1.5 : 1), 기능키 #1C1C1C(1.24 : 1, 글자 키와
            // 1.2 : 1), 누르면 #484848로 밝아진다. 말풍선은 글자 키 면에 밝은 테두리.
            background = 0xFF000000;
            key = 0xFF2C2C2C;
            keyPressed = 0xFF484848;
            functionKey = 0xFF1C1C1C;
            text = 0xFFE8E8E8;
            hint = 0xFF999999;
            popup = 0xFF2C2C2C;
            divider = 0xFF484848;
            lift = 0xFFFFFFFF;
        } else if (this.nothing) {
            // Nothing (라이트, 인쇄된 설명서): 옅은 회색 종이 바탕, 흰 글자 키, 바탕보다 한 단계 짙은 기능키, 검은 잉크 글자.
            // 바탕은 지침의 종이색 #F5F5F5 대신 한 단계 짙은 #EEEEEE: #F5F5F5는 흰 키와의 대비가 1.09 : 1뿐이라 키가 바탕에
            // 묻혔다. 흰 키 : 바탕 1.16 : 1, 바탕 : 기능키(#E0E0E0) 1.14 : 1, 흰 키 : 기능키 1.32 : 1.
            background = 0xFFEEEEEE;
            key = 0xFFFFFFFF;
            keyPressed = 0xFFCCCCCC;
            functionKey = 0xFFE0E0E0;
            text = 0xFF1A1A1A;
            hint = 0xFF666666;
            popup = 0xFFFFFFFF;
            divider = 0xFFCCCCCC;
            lift = 0xFFEEEEEE;
        } else if (metro && dark) {
            // Windows Phone 키보드 (다크): 크롬 색 바탕, 짙은 회색 글자 키, 밝은 회색 기능키(Shift·⌫·&123·엔터).
            background = 0xFF1F1F1F;
            key = 0xFF333333;
            keyPressed = accentColor;
            functionKey = 0xFF525252;
            text = 0xFFFFFFFF;
            hint = 0xFFA0A0A0;
            popup = 0xFF2B2B2B;
            divider = 0xFFFFFFFF;   // 말풍선 테두리
            lift = 0xFFFFFFFF;
        } else if (metro) {
            // 라이트: 옅은 회색 바탕, 흰 글자 키, 회색 기능키, 검정 글자.
            background = 0xFFD9D9D9;
            key = 0xFFFFFFFF;
            keyPressed = accentColor;
            functionKey = 0xFFB8B8B8;
            text = 0xFF000000;
            hint = 0xFF707070;
            popup = 0xFFFFFFFF;
            divider = 0xFF000000;
            lift = 0xFFD9D9D9;
        } else if (dark) {
            background = 0xFF1B1C1F;
            key = 0xFF3A3B40;
            keyPressed = 0xFF55575D;
            functionKey = 0xFF2A2B2F;
            text = 0xFFECECEF;
            hint = 0xFF9A9CA3;
            popup = 0xFF4A4C52;
            divider = 0xFF33343A;
            lift = 0xFFFFFFFF;
        } else {
            background = 0xFFE6E8EC;
            key = 0xFFFFFFFF;
            keyPressed = 0xFFD2D6DC;
            functionKey = 0xFFCDD1D8;
            text = 0xFF1D1E21;
            hint = 0xFF7D828B;
            popup = 0xFFFFFFFF;
            divider = 0xFFD5D8DE;
            lift = 0xFFE6E8EC;
        }
        accent = accentColor;
        onAccent = onAccentColor;
        numberKey = key;
        numberText = text;
        toolbar = functionKey;
        toolbarIcon = text;
        functionText = text;
        accentText = onAccentColor;
        popupSelected = this.nothing ? display : accentColor;   // Nothing: 고른 칸은 빨강이 아니라 뒤집힌 제목색
        active = this.nothing ? display : accentColor;
        onActive = this.nothing ? onDisplay : onAccentColor;
    }

    /** 내 테마의 키보드 색: 고른 색에 눌린 키·힌트·말풍선처럼 고르지 않는 색을 만들어 더한다. */
    private KeyboardTheme(CustomTheme t) {
        dark = t.dark();
        custom = t;
        neu = false;
        metro = false;
        nothing = false;
        display = dark ? 0xFFFFFFFF : 0xFF000000;
        onDisplay = dark ? 0xFF000000 : 0xFFFFFFFF;
        neuTune = dark ? DARK_TUNE : LIGHT_TUNE;
        neuShadow = dark ? DARK_SHADOW : LIGHT_SHADOW;
        neuEdgeDp = EDGE_DP;
        neuLongLight = dark ? LONG_LIGHT_DARK : LONG_LIGHT_LIGHT;
        int lo = dark ? 0 : 0xA0A8B6, loFn = dark ? 0 : 0x808A9A;
        neuLight = alpha(neuShadow[0]) | 0xFFFFFF;
        neuDark = alpha(neuShadow[1]) | lo;
        neuLightFunction = alpha(neuShadow[2]) | 0xFFFFFF;
        neuDarkFunction = alpha(neuShadow[3]) | loFn;
        neuLightAccent = alpha(neuShadow[4]) | 0xFFFFFF;
        neuPressedAccent = alpha(neuShadow[6]) | 0xFFFFFF;
        neuPressedAccentDark = alpha(neuShadow[7]);
        neuDarkAccent = alpha(neuShadow[5]) | lo;
        background = t.background;
        key = t.key;
        keyPressed = t.keyPressed();
        functionKey = t.function;
        text = t.text;
        hint = t.hint();
        popup = t.popup();
        divider = t.divider();
        lift = dark ? 0xFFFFFFFF : t.background;
        accent = t.accent;
        onAccent = t.onAccent();
        popupSelected = accent;
        active = accent;
        onActive = onAccent;
        faceAlpha = t.faceAlpha();
        borderDp = t.borderDp();
        border = t.borderColor;
        functionBorder = t.fnBorder;
        numberBorder = t.numberBorder;
        toolbarBorder = t.toolbarBorder;
        accentBorder = t.accentBorder;
        shape = t.shape;
        bold = t.bold;
        numberKey = t.number;
        numberText = t.numberText;
        toolbar = t.toolbar;
        toolbarIcon = t.toolbarText;
        functionText = t.fnText;
        accentText = t.accentText;
    }

    /** 내 테마 t의 키보드 색 (미리보기·키보드). t는 그릴 모드의 색이어야 한다 ({@link CustomTheme#forMode}). 캐시하지 않는다. */
    public static KeyboardTheme custom(CustomTheme t) {
        return new KeyboardTheme(t);
    }

    /**
     * 이 키보드 색으로 시작하는 내 테마 (새 테마를 '지금 키보드'에서 시작할 때).
     * 내 테마면 그 테마 그대로. Neumorphism의 그라데이션·Metro의 네모 키처럼 내 테마로 옮길 수 없는 모양은 가장 가까운 평평한 키로.
     *
     * @param radiusDp 키 곡률 (Metro는 0으로 둔다)
     * @param shadow   키 그림자 세기 % (0이면 없음. Neumorphism·Metro·Nothing은 0으로 둔다)
     */
    public CustomTheme toCustom(int radiusDp, int shadow) {
        if (custom != null) return custom;
        return new CustomTheme(background, key, functionKey, text, accent, CustomTheme.blend(key, text, 0.35f), true, 0,
                metro ? 0 : radiusDp, neu || metro || nothing ? 0 : shadow, false);
    }

    /** 키 면 색 c (내 테마에서 키 배경을 칠하지 않으면 투명). */
    public int face(int c) {
        return faceAlpha >= 255 ? c : (c & 0x00FFFFFF) | (faceAlpha << 24);
    }

    /**
     * 도구 막대 자리의 강조색 칩(지우기·확인 버튼, 켠 버튼) 위의 글자·아이콘 색. 내 테마의 밑줄 형태는 칩 면 대신 강조색 막대만
     * 그리므로 글자는 바탕 위에 놓인다: 바탕에 맞춘 흰색·짙은 회색. 아니면 on (강조색 위의 색) 그대로.
     */
    public int onAccentChip(int on) {
        return custom != null && shape == KeyShape.UNDERLINE ? CustomTheme.onColor(background) : on;
    }

    /** popupSelected 위의 글자색. */
    public int onPopupSelected() {
        return nothing ? onDisplay : onAccent;
    }

    /** 강도 %를 색의 알파(맨 앞 바이트)로. */
    private static int alpha(int percent) {
        return Math.round(percent * 2.55f) << 24;
    }

    private static KeyboardTheme cached;

    /**
     * 설정 화면의 모드 미리보기용: 지금 모드와 상관없이 고른 모드(neu·metro·nothing, 모두 false면 기본)의 키보드 색을 만든다.
     * Nothing의 강조색 키는 늘 신호 빨강이다. 캐시하지 않는다.
     */
    public static KeyboardTheme preview(boolean dark, int accent, int onAccent, boolean neu, boolean metro, boolean nothing) {
        if (nothing && !metro) {
            accent = com.alternative_studios.newswipe.ui.Nothing.RED;
            onAccent = 0xFFFFFFFF;
        }
        return new KeyboardTheme(dark, accent, onAccent, neu, metro, nothing, dark ? DARK_TUNE : LIGHT_TUNE,
                dark ? DARK_SHADOW : LIGHT_SHADOW);
    }

    /** 설정(화면 모드, 강조 색, Neumorphism·Metro 모드, 내 테마)이 바뀌지 않았다면 같은 객체를 돌려준다. */
    public static synchronized KeyboardTheme of(Context context) {
        AppTheme t = AppTheme.of(context);
        Prefs prefs = new Prefs(context);
        CustomTheme mine = prefs.customTheme();
        if (mine != null) {
            mine = mine.forMode(t.dark);   // 내 테마도 라이트/다크 모드를 따른다 (모드마다 색이 따로 있다)
            if (cached == null || !mine.equals(cached.custom)) cached = new KeyboardTheme(mine);
            return cached;
        }
        boolean neu = prefs.neumorphism();
        boolean metro = t.metro;
        boolean nothing = t.nothing;
        int[] tune = t.dark ? DARK_TUNE : LIGHT_TUNE;
        int[] shadows = t.dark ? DARK_SHADOW : LIGHT_SHADOW;
        // 키보드의 강조색 키는 설정 화면용으로 보정한 색이 아니라 고른 색 그대로 쓴다.
        if (cached == null || cached.custom != null || cached.dark != t.dark || cached.accent != t.keyAccent || cached.onAccent != t.keyOnAccent
                || cached.neu != (neu && !metro && !nothing) || cached.metro != metro || cached.nothing != nothing
                || !java.util.Arrays.equals(cached.neuTune, tune)
                || !java.util.Arrays.equals(cached.neuShadow, shadows)) {
            cached = new KeyboardTheme(t.dark, t.keyAccent, t.keyOnAccent, neu, metro, nothing, tune, shadows);
        }
        return cached;
    }
}
