package com.alternative_studios.newswipe.keyboard;

import com.alternative_studios.newswipe.Prefs;
import com.alternative_studios.newswipe.hangul.Sebeol;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 자판 배열 정의.
 *
 * <p>한글은 커키 키보드의 '단모음' 자판과 같은 8열 배열이 기본이고, 설정에서 NewSwipe 단모음(7열)을 고를 수 있다.
 * 쌍자음·이중모음이 있는 키는 아래로 스와이프하면 그 글자가 입력된다.
 * NewSwipe 단모음은 Shift 키가 없고, ㅂ·ㅈ·ㄷ·ㄱ를 오른쪽으로 밀어 ㅍ·ㅊ·ㅌ·ㅋ을 입력한다.
 * 획을 더하는 방향이라 자연스러워 키에 ㅊ·ㅌ을 함께 적지는 않는다.
 * 겹받침의 앞 자음(ㄱ ㄴ ㄹ ㅂ)은 위·왼쪽·오른쪽으로 스와이프해 겹받침을 입력한다 ({@link FinalSwipes}).
 * 표준 두벌식(10열, 영어 자판과 같은 모양)도 고를 수 있다.
 * 세벌 그어 쓰기(9열: 초성 줄·모음 줄·받침 줄)는 글자마다 위에서 아래로 그어 쓰도록 만든 배열이다 ({@link Sebeol}).
 */
public final class KeyboardLayout {
    public static final int KOREAN = 0;
    public static final int ENGLISH = 1;
    public static final int SYMBOLS = 2;
    public static final int SYMBOLS_2 = 3;
    public static final int NUMBER = 4;
    /** 일본어 (12키 플릭 또는 로마자 QWERTY). 실험실에서 사전 팩을 가져와야 쓸 수 있다. */
    public static final int JAPANESE = 5;
    /** 중국어 병음 (QWERTY). 실험실에서 사전 팩을 가져와야 쓸 수 있다. */
    public static final int CHINESE = 6;

    public static final class Row {
        public final Key[] keys;
        /** 일반 줄 = 1.0 기준 상대 높이. */
        public final float height;

        Row(float height, Key... keys) {
            this.height = height;
            this.keys = keys;
        }
    }

    public final int kind;
    /** 한 줄에 들어가는 1.0 너비 키의 수. */
    public final int columns;
    public final Row[] rows;
    /**
     * 분리 키보드의 쿼티 모양 자판(영어·두벌식)인지: 글자 줄이 엇갈려(a~l 줄 들여쓰기, 1.5칸 Shift) g·v가 왼쪽 묶음 끝 밖으로
     * 나와 있다. 미리보기는 왼쪽 묶음 윤곽선의 오른쪽 가장자리를 t에 맞춘다.
     */
    public boolean staggeredSplit;
    /**
     * 두 묶음의 윤곽선을 쿼티 모양 분리 자판처럼 맨 윗 글자 줄에 맞추는지: 왼쪽 묶음 윤곽선의 오른쪽 가장자리는 맨 윗 글자 줄 왼쪽 반의
     * 끝(영어 t, 기호 자판 ^ 또는 5)에, 오른쪽 묶음은 그 줄 오른쪽 반의 시작(y, = 또는 6)에 맞춘다. 아래 줄에서 가운데로
     * 나온 키(g·v, 기호 자판의 :)는 윤곽선 밖에 남는다. 영어 자판의 분리 키보드·자·모음 균형 배열, 기호 자판의 분리 키보드·
     * 자·모음 균형 배열, 두벌식의 분리 키보드.
     */
    public boolean staggerOutline;
    /**
     * 기호 자판의 첫 줄이 숫자 줄(숫자 줄을 켠 5줄 배열)인지. 한글·영어 자판처럼 그 줄을 숫자 줄 영역으로 보고 숫자 줄 영역의
     * 여백을 둔다. 숫자 줄을 끈 기호 자판의 1~0 줄은 글자 키 영역이다.
     */
    public boolean numberRowOnTop;
    /**
     * 세벌 그어 쓰기 자판인지: 초성 줄 키에서 손가락을 아래(모음 줄·받침 줄)로 옮기면 곧바로 그어 쓰기로 들어간다
     * (다른 자판처럼 키 두 칸을 벗어날 때까지 기다리지 않는다). 초성은 맨 윗줄에만 있으므로 단어는 늘 맨 윗줄에서 시작한다.
     */
    public boolean syllableGlide;
    /** {@link #syllableGlide} 자판에서 글자를 왼쪽에서 오른쪽으로 긋는지 (세 묶음 배열). 아니면 위에서 아래로 (세 줄 배열). */
    public boolean syllableGlideAcross;
    /** 실험실 '그어 쓰기' 스위치와 상관없이 늘 그어 쓸 수 있는 자판인지 (그어 쓰기 배열). {@link #syllableGlide}면 늘 그렇다. */
    public boolean glideAlways;

    private KeyboardLayout(int kind, int columns, List<Row> rows) {
        this.kind = kind;
        this.columns = columns;
        this.rows = rows.toArray(new Row[0]);
    }

    /** 12키 플릭 자판인지 (스페이스바가 한 칸짜리 키라 ␣ 기호를 그린다). */
    public boolean flickSpace() {
        if (kind != JAPANESE) return false;
        for (Row r : rows) for (Key k : r.keys) if (k.flick) return true;
        return false;
    }

    public boolean isLetters() {
        return kind == KOREAN || kind == ENGLISH || kind == JAPANESE || kind == CHINESE;
    }

    public float totalHeight() {
        float h = 0;
        for (Row r : rows) h += r.height;
        return h;
    }

    // ---------------------------------------------------------------- 배열

    private static final String[][] KOREAN_ROWS = {
            {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅗ", "ㅐ", "ㅔ"},
            {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅓ", "ㅏ", "ㅣ"},
            {"ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅜ", "ㅡ"},
    };
    /** NewSwipe 단모음. 셋째 줄 끝에 ⌫가 오고, Shift 키는 없다 (쌍자음은 아래로, ㅊ·ㅌ은 ㅈ·ㄷ를 위로 밀기). */
    private static final String[][] D7_ROWS = {
            {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅗ", "ㅐ", "ㅔ"},
            {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅓ", "ㅏ", "ㅣ"},
            {"ㅍ", "ㅋ", "ㅎ", "ㅅ", "ㅜ", "ㅡ"},
    };
    private static final String[][][] D7_POPUPS = {
            {{"1"}, {"2"}, {"3"}, {"4"}, {"5"}, {"6"}, {"7"}},
            {{"@", "*", "★", "☆", "※"}, {"#", "&"}, {"₩", "$", "€", "£", "¥"}, {"%", "‰"}, {"8"}, {"9"}, {"0"}},
            {{"-", "–", "—", "·"}, {"_", "~"}, {"(", "[", "{", "<", "「", "『"},
                    {")", "]", "}", ">", "」", "』"}, {"!", "¡"}, {"?", "¿"}},
    };

    /** NewSwipe 배열에서 오른쪽으로 밀어 입력하는 자음: ㅂ→ㅍ, ㅈ→ㅊ, ㄷ→ㅌ, ㄱ→ㅋ. */
    private static final String NS_RIGHT_FROM = "ㅂㅈㄷㄱ", NS_RIGHT_TO = "ㅍㅊㅌㅋ";

    /** NewSwipe 배열에서 key를 오른쪽으로 밀었을 때 들어갈 자음 (ㅂ→ㅍ, ㅈ→ㅊ, ㄷ→ㅌ, ㄱ→ㅋ). 없으면 null. */
    public static String nsRight(String key) {
        int i = key == null || key.length() != 1 ? -1 : NS_RIGHT_FROM.indexOf(key.charAt(0));
        return i < 0 ? null : String.valueOf(NS_RIGHT_TO.charAt(i));
    }

    /** NewSwipe 배열(NewSwipe 단모음)인지: Shift 키가 없고, ㅂ·ㅈ·ㄷ·ㄱ를 오른쪽으로 밀어 ㅍ·ㅊ·ㅌ·ㅋ. */
    private static boolean newSwipe(Prefs prefs) {
        return prefs != null && prefs.koreanNewSwipe();
    }

    /**
     * 한글 배열이 표준 두벌식인지. 영어 자판과 같은 모양(10 · 9 · Shift+7+⌫)이고,
     * Shift는 ㅂㅈㄷㄱㅅ → 쌍자음, ㅐㅔ → ㅒㅖ만 바꾼다. 밀기(쌍자음·이중모음·겹받침)와 길게 누르기는 다른 배열처럼 쓴다.
     */
    public static boolean dubeolsik(Prefs prefs) {
        return prefs != null && prefs.koreanDubeolsik();
    }

    /** 두벌식 자판의 글자 줄 (쿼티 자리). */
    private static final String[][] DUBEOLSIK_ROWS = com.alternative_studios.newswipe.hangul.Dubeolsik.rows();
    /** 두벌식 자판의 길게 누르기 기본값: 첫 줄은 숫자, 둘째·셋째 줄은 단모음 자판의 기호를 같은 자리쯤에 둔다. */
    private static final String[][][] DUBEOLSIK_POPUPS = {
            {{"1"}, {"2"}, {"3"}, {"4"}, {"5"}, {"6"}, {"7"}, {"8"}, {"9"}, {"0"}},
            {{"@"}, {"#"}, {"₩", "$", "€", "£", "¥"}, {"%", "‰"}, {"&"}, {"*", "★", "☆", "※"},
                    {"-", "–", "—", "·"}, {"(", "[", "{", "<", "「", "『"}, {")", "]", "}", ">", "」", "』"}},
            {{"_", "~"}, {"\""}, {"'"}, {":"}, {";"}, {"!", "¡"}, {"?", "¿"}},
    };
    /**
     * 두벌식 자판 글자 줄의 시작 위치 (키 한 칸 단위): 둘째 줄은 반 칸 들어가고, 셋째 줄은 1.5칸 폭의 Shift 다음에 온다.
     * 자동 수정이 엇갈린 줄의 이웃 키를 알기 위해 쓴다 ({@link #koreanRowOffsets}).
     */
    private static final float[] DUBEOLSIK_OFFSETS = {0f, 0.5f, 1.5f};

    /**
     * 세벌 그어 쓰기 자판인지: 맨 윗줄은 초성 9개, 가운데 줄은 모음 8개와 ⌫, 맨 아랫줄은 받침 9개 (초성 줄과 같은 차례).
     * 거센소리·된소리·ㅎ, ㅣ계 이중모음은 키를 밀어 넣는다 (그어 쓸 때는 사전이 고른다). 배치는 {@link Sebeol}.
     */
    public static boolean sebeol(Prefs prefs) {
        return prefs != null && prefs.koreanSebeol();
    }

    /**
     * 세벌 그어 쓰기 자판의 글자 줄 (편집 화면·자동 수정용), 키 차례({@link Sebeol#ORDERS})마다: 초성 줄과 모음 줄.
     * 받침 줄은 초성 줄과 같은 글자라 넣지 않는다.
     */
    private static final String[][][] SEBEOL_ROWS = new String[Sebeol.ORDERS.length][][];

    static {
        for (int i = 0; i < Sebeol.ORDERS.length; i++) {
            SEBEOL_ROWS[i] = new String[][]{Sebeol.row(Sebeol.initials(Sebeol.ORDERS[i])), Sebeol.row(Sebeol.vowels(Sebeol.ORDERS[i]))};
        }
    }

    /**
     * 세벌 그어 쓰기 세 묶음 배열의 글자 줄 (편집 화면용), 키 차례마다: 줄마다 초성 3개와 모음 2개.
     * 받침 묶음은 초성 묶음과 같은 글자라 넣지 않는다.
     */
    private static final String[][][] SEBEOL_BLOCK_ROWS = new String[Sebeol.ORDERS.length][][];
    /** 세 묶음 배열의 글자 줄을 칸 위치대로 (자동 수정용): 줄마다 8칸, 받침 칸은 빈 문자열. */
    private static final String[][][] SEBEOL_BLOCK_GRID = new String[Sebeol.ORDERS.length][][];

    static {
        for (int i = 0; i < Sebeol.ORDERS.length; i++) {
            SEBEOL_ROWS[i] = new String[][]{Sebeol.row(Sebeol.initials(Sebeol.ORDERS[i])), Sebeol.row(Sebeol.vowels(Sebeol.ORDERS[i]))};
            String[] rows = Sebeol.blockRows(Sebeol.ORDERS[i]);
            SEBEOL_BLOCK_ROWS[i] = new String[3][];
            SEBEOL_BLOCK_GRID[i] = new String[3][];
            for (int r = 0; r < 3; r++) {
                SEBEOL_BLOCK_ROWS[i][r] = Sebeol.row(rows[r].substring(0, 5));
                SEBEOL_BLOCK_GRID[i][r] = new String[]{SEBEOL_BLOCK_ROWS[i][r][0], SEBEOL_BLOCK_ROWS[i][r][1],
                        SEBEOL_BLOCK_ROWS[i][r][2], SEBEOL_BLOCK_ROWS[i][r][3], SEBEOL_BLOCK_ROWS[i][r][4], "", "", ""};
            }
        }
    }

    /** 두 묶음 배열의 글자 줄 (편집 화면·자동 수정용), 키 차례마다: 줄마다 자음 3과 모음. */
    private static final String[][][] SEBEOL_MERGED_ROWS = new String[Sebeol.ORDERS.length][][];

    static {
        for (int i = 0; i < Sebeol.ORDERS.length; i++) {
            String[] rows = Sebeol.mergedRows(Sebeol.ORDERS[i]);
            SEBEOL_MERGED_ROWS[i] = new String[3][];
            for (int r = 0; r < 3; r++) SEBEOL_MERGED_ROWS[i][r] = Sebeol.row(rows[r]);
        }
    }

    /** 그어 쓰기의 두 묶음 배열(자음 묶음 3×3 + 단모음 자판 그대로의 모음, 6열)인지. */
    public static boolean sebeolMerged(Prefs prefs) {
        return prefs != null && prefs.koreanSebeolMerged();
    }

    /** 세벌 그어 쓰기의 세 묶음 배열(왼쪽 초성·가운데 모음·오른쪽 받침, 8열)인지. */
    public static boolean sebeolBlocks(Prefs prefs) {
        return prefs != null && prefs.koreanSebeolBlocks();
    }

    /** 설정한 키 차례·모양의 세벌 그어 쓰기 글자 줄 (고치지 않는다). */
    private static String[][] sebeolRows(Prefs prefs) {
        int i = Sebeol.orderIndex(prefs != null ? prefs.sebeolOrder() : null);
        if (sebeolMerged(prefs)) return SEBEOL_MERGED_ROWS[i];
        return sebeolBlocks(prefs) ? SEBEOL_BLOCK_ROWS[i] : SEBEOL_ROWS[i];
    }
    /** 세벌 그어 쓰기 자판의 길게 누르기 기본값: 초성 줄은 1~9, 모음 줄은 0과 기호 (받침 줄은 같은 자음의 초성 키와 같다). */
    private static final String[][][] SEBEOL_POPUPS = {
            {{"1"}, {"2"}, {"3"}, {"4"}, {"5"}, {"6"}, {"7"}, {"8"}, {"9"}},
            {{"0"}, {"@", "*", "★", "☆", "※"}, {"#", "&"}, {"₩", "$", "€", "£", "¥"}, {"%", "‰"},
                    {"-", "–", "—", "·"}, {"(", "[", "{", "<", "「", "『"}, {")", "]", "}", ">", "」", "』"}},
    };
    /** 세 묶음 배열의 길게 누르기 기본값 ({@link #SEBEOL_BLOCK_ROWS}처럼 줄마다 초성 3 · 모음 2): 초성은 1~9, 모음은 0과 기호. */
    private static final String[][][] SEBEOL_BLOCK_POPUPS = {
            {{"1"}, {"2"}, {"3"}, {"0"}, {"@", "*", "★", "☆", "※"}},
            {{"4"}, {"5"}, {"6"}, {"#", "&"}, {"₩", "$", "€", "£", "¥"}},
            {{"7"}, {"8"}, {"9"}, {"%", "‰"}, {"-", "–", "—", "·"}},
    };

    /** 두 묶음 배열의 길게 누르기 기본값: 자음은 1~9, 모음은 0과 기호. */
    private static final String[][][] SEBEOL_MERGED_POPUPS = {
            {{"1"}, {"2"}, {"3"}, {"0"}, {"@", "*", "★", "☆", "※"}, {"#", "&"}},
            {{"4"}, {"5"}, {"6"}, {"₩", "$", "€", "£", "¥"}, {"%", "‰"}, {"-", "–", "—", "·"}},
            {{"7"}, {"8"}, {"9"}, {"(", "[", "{", "<", "「", "『"}, {")", "]", "}", ">", "」", "』"}},
    };

    /** 설정한 한글 배열의 글자 줄 (Shift·⌫ 자리는 빼고, 글자만). */
    private static String[][] koreanRows(Prefs prefs) {
        if (sebeol(prefs)) return sebeolRows(prefs);
        return dubeolsik(prefs) ? DUBEOLSIK_ROWS : newSwipe(prefs) ? D7_ROWS : KOREAN_ROWS;
    }

    private static String[][][] koreanPopups(Prefs prefs) {
        if (sebeolMerged(prefs)) return SEBEOL_MERGED_POPUPS;
        if (sebeol(prefs)) return sebeolBlocks(prefs) ? SEBEOL_BLOCK_POPUPS : SEBEOL_POPUPS;
        return dubeolsik(prefs) ? DUBEOLSIK_POPUPS : newSwipe(prefs) ? D7_POPUPS : KOREAN_POPUPS;
    }

    /**
     * 8열 단모음의 글자 줄을 화면의 칸 위치대로 적은 것: 셋째 줄은 맨 왼쪽에 Shift 자리가 있어 ㅋ이 ㄴ 아래에 온다.
     * 빈 문자열은 글자가 아닌 칸이다.
     */
    private static final String[][] KOREAN_GRID = {KOREAN_ROWS[0], KOREAN_ROWS[1],
            {"", "ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅜ", "ㅡ"}};

    /**
     * 설정한 한글 배열의 글자 줄을 칸 위치대로 (자동 수정이 이웃한 키를 알기 위해 쓴다). 빈 문자열은 글자가 아닌 칸이다.
     * 고치지 않는다.
     */
    public static String[][] koreanLetterRows(Prefs prefs) {
        if (sebeolMerged(prefs)) return sebeolRows(prefs);   // 줄마다 자음 3 + 모음, 셋째 줄 끝 ⌫ 자리는 글자가 아니다
        if (sebeolBlocks(prefs)) return SEBEOL_BLOCK_GRID[Sebeol.orderIndex(prefs.sebeolOrder())];   // 받침 칸은 빈 칸으로
        if (sebeol(prefs)) return sebeolRows(prefs);   // 받침 줄은 초성 줄과 글자가 같아 넣지 않는다 (이웃은 초성 줄로 잰다)
        return dubeolsik(prefs) ? DUBEOLSIK_ROWS : newSwipe(prefs) ? D7_ROWS : KOREAN_GRID;
    }

    /**
     * {@link #koreanLetterRows}의 줄마다 첫 칸이 놓인 가로 위치 (키 한 칸 단위). 칸이 반듯한 격자인 배열(단모음)은 null이고,
     * 두벌식처럼 줄이 엇갈리면 그 위치를 준다 (균형 배열도 양쪽 안에서 엇갈림이 그대로다). 고치지 않는다.
     */
    public static float[] koreanRowOffsets(Prefs prefs) {
        return dubeolsik(prefs) ? DUBEOLSIK_OFFSETS : null;
    }

    /**
     * 설정한 한글 배열에 ㅑ·ㅕ·ㅛ·ㅠ 키가 따로 있는지 (두벌식). 있으면 자동 수정이 ㅏ와 ㅑ를 같은 키로 묶지 않고, 각자 자판의
     * 자리에서 이웃을 잰다.
     */
    public static boolean koreanIotizedKeys(Prefs prefs) {
        return dubeolsik(prefs);
    }

    /**
     * 설정한 한글 배열에서 ㅂ·ㅈ·ㄷ·ㄱ를 오른쪽으로 밀어 ㅍ·ㅊ·ㅌ·ㅋ을 넣는지 (자동 수정이 같은 키의 오타로 본다).
     * NewSwipe 단모음이고, 네 키의 오른쪽 밀기를 다른 글자로 바꾸지 않았을 때.
     */
    public static boolean koreanAspirateSwipe(Prefs prefs) {
        if (!newSwipe(prefs) && !sebeol(prefs)) return false;
        int dir = sebeolBlocks(prefs) || sebeolMerged(prefs) ? Key.SWIPE_UP : Key.SWIPE_RIGHT;   // 두 묶음·세 묶음 배열은 위로 밀어 거센소리
        for (int i = 0; i < NS_RIGHT_FROM.length(); i++) {
            String from = String.valueOf(NS_RIGHT_FROM.charAt(i));
            if (!nsRight(from).equals(SwipeCustom.get(prefs, true, from, dir))) return false;
        }
        return true;
    }

    /** 한글 자판 한 줄의 칸 수: NewSwipe 단모음은 7, 8열 단모음은 8, 그어 쓰기는 6 (세 줄은 9, 세 묶음은 8), 두벌식은 10. */
    public static int koreanColumns(Prefs prefs) {
        if (dubeolsik(prefs)) return 10;
        if (sebeolMerged(prefs)) return Sebeol.MERGED_COLUMNS;
        if (sebeolBlocks(prefs)) return Sebeol.BLOCK_COLUMNS;
        if (sebeol(prefs)) return Sebeol.COLUMNS;
        return newSwipe(prefs) ? 7 : 8;
    }

    /** NewSwipe 배열의 r번째 글자 줄. 셋째 줄 끝에는 ⌫(없애면 빈 칸)를 둔다. */
    private static Row nsRow(int r, Prefs prefs) {
        Key[] letters = letterKeys(D7_ROWS[r], D7_POPUPS[r], true, prefs);
        List<Key> keys = new ArrayList<>(java.util.Arrays.asList(letters));
        if (r == 2) keys.add(fn(deleteKey(prefs) ? Key.DELETE : Key.SPACER, "", 1f));
        return new Row(1f, keys.toArray(new Key[0]));
    }

    private static final String[][][] KOREAN_POPUPS = {
            {{"1"}, {"2"}, {"3"}, {"4"}, {"5"}, {"6"}, {"7"}, {"8"}},
            {{"@"}, {"#"}, {"₩", "$", "€", "£", "¥"}, {"%", "‰"}, {"&"},
                    {"*", "★", "☆", "※"}, {"9"}, {"0"}},
            {{"-", "–", "—", "·"}, {"_", "~"}, {"(", "[", "{", "<", "「", "『"},
                    {")", "]", "}", ">", "」", "』"}, {"!", "¡"}, {"?", "¿"}},
    };

    private static final String[][] ENGLISH_ROWS = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"z", "x", "c", "v", "b", "n", "m"},
    };
    private static final String[][][] ENGLISH_POPUPS = {
            {{"1"}, {"2"}, {"3", "é", "è", "ê", "ë", "ē"}, {"4"}, {"5", "þ"}, {"6", "ý", "ÿ"},
                    {"7", "ú", "ù", "û", "ü", "ū"}, {"8", "í", "ì", "î", "ï", "ī"},
                    {"9", "ó", "ò", "ô", "ö", "õ", "ø", "œ"}, {"0"}},
            {{"@", "à", "á", "â", "ä", "ã", "å", "æ"}, {"#", "ß", "ś", "š"}, {"$", "₩", "€", "£", "¥", "ð"},
                    {"%"}, {"&"}, {"-", "_"}, {"+", "="}, {"(", "[", "{", "<"}, {")", "]", "}", ">"}},
            {{"*", "ž", "ź"}, {"\""}, {"'", "ç", "ć", "č"}, {":"}, {";"}, {"!", "ñ", "ń"}, {"?"}},
    };

    private static final String[] COMMA_POPUP = {";", ":", "/", "'", "\""};
    /** 이메일·인터넷 주소 입력란에서 온점 키를 길게 누르면 나오는 도메인 (사용자가 정한 길게 누르기 문자 대신). */
    static final String[] DOMAIN_PERIOD_POPUP = {".com", ".net", ".org", ".co.kr", ".kr", ".ac.kr"};
    private static final String[] PERIOD_POPUP = {"?", "!", "…", "~", "·", "'", "\"", ":", ";"};

    /** 길게 누르기 문자 편집 화면에서 쓰는 키 묶음 이름. */
    public static final String GROUP_KO = "ko", GROUP_EN = "en", GROUP_SYM = "sym", GROUP_NUM = "num";

    /** 편집할 수 있는 키들(줄 단위). 마지막 줄은 쉼표/온점으로, 두 언어가 함께 쓴다. 한글은 설정한 배열을 따른다. */
    public static String[][] editableRows(boolean korean, Prefs prefs) {
        String[][] letters = korean ? koreanRows(prefs) : ENGLISH_ROWS;
        String[][] rows = new String[letters.length + 1][];
        System.arraycopy(letters, 0, rows, 0, letters.length);
        rows[letters.length] = new String[]{",", "."};
        return rows;
    }

    /**
     * 이메일·인터넷 주소 입력란용: 하단 온점 키(".")를 길게 누르면 사용자가 정한 문자 대신 .com·.net·.org·.co.kr 같은 도메인이 나온다.
     * 온점 키를 다른 글자로 바꿨으면 그 키는 건드리지 않는다. 숫자 자판에는 하단 온점 키가 없다.
     */
    public static void useDomainPeriodPopup(KeyboardLayout layout) {
        for (Row row : layout.rows) {
            for (Key k : row.keys) {
                if (k.type == Key.CHAR && ".".equals(k.slot()) && ".".equals(k.label)) {
                    k.popup = DOMAIN_PERIOD_POPUP;
                    k.noRepeat = true;
                }
            }
        }
    }

    public static String groupOf(boolean korean, String label) {
        if (isDigit(label)) return GROUP_NUM;   // 숫자 줄의 키는 한글·영어 자판이 함께 쓴다
        return isSymbol(label) ? GROUP_SYM : korean ? GROUP_KO : GROUP_EN;   // 기호 키(쉼표·온점 포함)는 모든 자판이 함께 쓴다
    }

    /** 숫자 줄의 키 이름들. */
    public static final String[] NUMBER_KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};

    /** 글자도 숫자도 아닌 한 글자(쉼표·온점·기호)인지. */
    static boolean isSymbol(String label) {
        if (label == null || label.isEmpty() || isDigit(label)) return false;
        int cp = label.codePointAt(0);
        return !Character.isLetter(cp) && !Character.isDigit(cp);
    }

    /** 숫자 한 글자인지. */
    public static boolean isDigit(String label) {
        return label != null && label.length() == 1 && label.charAt(0) >= '0' && label.charAt(0) <= '9';
    }

    /** 고치지 않았을 때의 길게 누르기 문자. */
    public static String[] defaultPopup(boolean korean, Prefs prefs, String label, boolean periodComma) {
        if (label.equals(",")) return COMMA_POPUP;
        if (label.equals(".")) return periodPopup(periodComma);
        if (isDigit(label)) return null;   // 숫자 줄의 키는 기본 문자가 없다
        if (isSymbol(label)) return symbolDefault(label);
        String[][] letters = korean ? koreanRows(prefs) : ENGLISH_ROWS;
        String[][][] popups = korean ? koreanPopups(prefs) : ENGLISH_POPUPS;
        for (int r = 0; r < letters.length; r++) {
            for (int i = 0; i < letters[r].length; i++) {
                if (letters[r][i].equals(label)) return popups[r][i];
            }
        }
        return null;
    }

    private static String[] periodPopup(boolean periodComma) {
        if (!periodComma) return PERIOD_POPUP;
        String[] p = new String[PERIOD_POPUP.length + 1];
        p[0] = ",";
        System.arraycopy(PERIOD_POPUP, 0, p, 1, PERIOD_POPUP.length);
        return p;
    }

    /** 사용자가 고친 값이 있으면 그것을, 없으면 기본값을 돌려준다. 빈 배열은 "없음"이라 null로 바꾼다. */
    private static String[] popupFor(Prefs prefs, boolean korean, String label, String[] def) {
        if (prefs == null) return def;
        String[] o = prefs.popupOverride(groupOf(korean, label), label);
        if (o == null) return def;
        return o.length == 0 ? null : o;
    }

    public static KeyboardLayout korean(Prefs prefs) {
        if (prefs != null) prefs = prefs.koreanView();   // 한글 자판의 상세 배열 (영어 자판과 따로 정한다)
        if (sebeolMerged(prefs)) return sebeolMergedLayout(prefs);
        if (sebeolBlocks(prefs)) return sebeolBlocksLayout(prefs);
        if (sebeol(prefs)) return sebeolLayout(prefs);   // 상세 배열(균형 배열·분리 키보드)은 쓰지 않는다: 세 줄의 위아래 짝이 배열의 뼈대다
        if (balanced(prefs)) return balancedLayout(prefs, prefs.numberRow());
        // 두벌식은 쿼티 모양 (분리 키보드에서는 영어 자판처럼 가운데에서 나눈다: Prefs.balancedLayout은 거기서 늘 false).
        if (dubeolsik(prefs)) return qwertyLayout(KOREAN, DUBEOLSIK_ROWS, DUBEOLSIK_POPUPS, true, prefs);
        if (newSwipe(prefs)) return nsLayout(prefs, prefs.numberRow());
        boolean numberRow = prefs != null && prefs.numberRow();
        int shift = koreanShiftSlot(prefs);
        List<Row> rows = new ArrayList<>();
        if (numberRow) rows.add(numberRow(prefs));
        rows.add(letterRow(KOREAN_ROWS[0], KOREAN_POPUPS[0], true, prefs));
        rows.add(letterRow(KOREAN_ROWS[1], KOREAN_POPUPS[1], true, prefs));
        rows.add(bottomLetterRow(letterKeys(KOREAN_ROWS[2], KOREAN_POPUPS[2], true, prefs), 1f, shift, deleteKey(prefs)));
        rows.add(spaceRow(Key.TO_SYMBOLS, "?123", prefs));
        return new KeyboardLayout(KOREAN, 8, rows);
    }

    private static boolean balanced(Prefs prefs) {
        return prefs != null && prefs.balancedLayout();
    }

    /** 자·모음 균형 배열의 전체 폭 (자음 쪽 반 + 모음 쪽 반). 맨 아래 줄의 폭(SPACE_ROW_UNITS)과 같다. */
    private static final int BALANCED_COLUMNS = 10;
    /** 반쪽의 폭: 자음 키들이 꼭 채운다. */
    private static final float BALANCED_HALF = BALANCED_COLUMNS / 2f;
    /** 오른쪽 절반의 모음 열 수. */
    private static final int BALANCED_VOWEL_COLUMNS = 3;

    /** 자·모음 균형 배열에서 한 줄의 자음 수: 8열 단모음·두벌식은 5개 (셋째 줄은 Shift 자리 포함), NewSwipe 배열은 4개. */
    private static int balancedConsonants(Prefs prefs) {
        return newSwipe(prefs) ? 4 : 5;
    }

    /** '모음 키 폭'의 최댓값: 100%면 모음 키들이 오른쪽 절반을 꽉 채운다. */
    public static int balancedWidthMax(Prefs prefs) {
        return prefs.balancedWidthMax();
    }

    /**
     * 자·모음 균형 배열: 자판을 자·모음 경계(기본 가운데)에서 나눠 왼쪽에는 자음이 꽉 차게(8열 단모음은 5열,
     * NewSwipe 배열은 4열), 오른쪽에는 모음 열(3열)을 놓는다. 모음 키 폭은 자음 키 폭의 '모음 폭'%이고
     * (기본 같은 폭), 오른쪽 절반의 남는 폭 안에서 '모음 위치'에 따라 놓인다 (기본 가운데).
     * 자음도 '자음 폭'·'자음 위치'로 왼쪽 절반 안에서 폭과 위치를 바꿀 수 있다.
     */
    private static KeyboardLayout balancedLayout(Prefs prefs, boolean numberRow) {
        List<Row> rows = new ArrayList<>();
        List<Row> letters = new ArrayList<>();
        for (int r = 0; r < 3; r++) letters.add(balancedRow(r, prefs));
        // 분리 키보드의 숫자 줄과 맨 아래 줄은 한글·영어·기호 자판이 같은 양 끝을 쓴다.
        if (numberRow) rows.add(splitView(prefs) ? splitNumberRow(prefs) : numberRow(prefs));
        rows.addAll(letters);
        rows.add(splitBottom(prefs));
        KeyboardLayout layout = new KeyboardLayout(KOREAN, BALANCED_COLUMNS, rows);
        layout.staggerOutline = dubeolsik(prefs);   // 두벌식은 쿼티 모양이라 윤곽선을 영어 자판처럼 맨 윗 글자 줄에 맞춘다
        return layout;
    }

    /**
     * 자·모음 균형 배열의 r번째 글자 줄. 고른 배열의 같은 줄을 자음(왼쪽 절반)과 모음(오른쪽 절반)으로 나눈다.
     * ⌫는 셋째 줄의 모음 쪽 끝에 온다. 8열 단모음의 셋째 줄은 왼쪽 끝에 Shift 자리가 온다 (NewSwipe 단모음에는 없다).
     * 자음과 모음 사이·모음 오른쪽의 빈틈은 누르면 가까운 키가 눌린다.
     */
    private static Row balancedRow(int r, Prefs prefs) {
        if (dubeolsik(prefs)) return qwertyBalancedRow(r, DUBEOLSIK_ROWS, DUBEOLSIK_POPUPS, true, prefs);
        boolean ns = newSwipe(prefs);
        String[][] rows = ns ? D7_ROWS : KOREAN_ROWS;
        String[][][] popups = ns ? D7_POPUPS : KOREAN_POPUPS;
        Key[] letters = letterKeys(rows[r], popups[r], true, prefs);
        boolean deleteHere = r == 2;
        List<Key> consonants = new ArrayList<>(), vowels = new ArrayList<>();
        if (!ns && r == 2) {
            int shift = koreanShiftSlot(prefs);
            consonants.add(fn(shift, shift == Key.FUNCTION ? "Fn" : "", 1f));
        }
        for (Key k : letters) {
            boolean vowel = com.alternative_studios.newswipe.hangul.HangulComposer.isVowel(k.label.charAt(0));
            (vowel ? vowels : consonants).add(k);
        }
        if (deleteHere) vowels.add(fn(deleteKey(prefs) ? Key.DELETE : Key.SPACER, "", 1f));
        if (splitView(prefs)) {
            int leftColumns = balancedConsonants(prefs), rightColumns = BALANCED_VOWEL_COLUMNS;
            if (prefs.splitReachColumn()) {
                // 좌·우 균형 배열: 양쪽 묶음을 4열씩으로 맞춘다.
                if (ns) {
                    // NewSwipe 단모음: 자음의 맨 오른쪽 줄(ㄱ·ㄹ·ㅅ)은 그대로 두고, 같은 키를 하나 더 만들어 모음 앞에 놓는다.
                    String last = consonants.get(consonants.size() - 1).label;
                    for (Key k : letterKeys(rows[r], popups[r], true, prefs)) {
                        if (k.label.equals(last)) vowels.add(0, k);
                    }
                } else {
                    // 8열 단모음: 자음의 맨 오른쪽 줄(ㅅ·ㅎ·ㅍ)을 오른쪽 묶음의 모음 앞으로 옮긴다.
                    vowels.add(0, consonants.remove(consonants.size() - 1));
                    leftColumns--;
                }
                rightColumns++;
            }
            Row row = blockRow(consonants, vowels, 1f, leftColumns, rightColumns, prefs);
            if (prefs.splitReachColumn() && !ns) {
                // 8열 단모음: 왼쪽 묶음 오른쪽의 키 하나 폭 빈 자리를 누르면 오른쪽 묶음의 맨 왼쪽 키(옮겨 간 ㅅ·ㅎ·ㅍ)가 눌린다.
                row = withHiddenKey(row, consonants.get(consonants.size() - 1), hiddenCopyOf(vowels.get(0)), true);
            }
            return row;
        }
        return splitRow(consonants, vowels, 1f, prefs);
    }

    /**
     * 쿼티 모양 자판(두벌식, 영어)의 자·모음 균형 배열 r번째 줄 (세로 모드만: 분리 키보드는 {@link #splitNormal}로 나눈다).
     * 기호 자판처럼 일반 자판의 줄을 그대로 만들어 가운데에서 자르고, 각 쪽을 묶음 폭만큼 줄이거나 늘린다.
     * 가운데에 걸친 ㅎ·ㅍ(g·v)는 왼쪽(자음) 묶음으로 간다. 두 묶음이 100%면 일반 자판과 키 하나하나의 자리가 같다.
     */
    private static Row qwertyBalancedRow(int r, String[][] rows, String[][][] popups, boolean korean, Prefs prefs) {
        // 기호 자판의 균형 배열처럼 일반 자판의 줄(a~l 줄 반 칸 들여쓰기, 1.5칸 Shift·⌫, 격자 정렬 포함)을 그대로 만들어
        // 가운데에서 자른다: 두 묶음을 100%로 두면 일반 자판처럼 빈틈 없이 붙는다. 두 묶음 사이 빈틈은 누르면 가까운 키가 눌린다.
        Key[] letters = letterKeys(rows[r], popups[r], korean, prefs);
        int shift = qwertyShiftSlot(korean, prefs);
        Row normal = r < 2 ? new Row(1f, letters)
                : prefs.gridLayout() ? gridBottomLetterRow(letters, shift, deleteKey(prefs), prefs)
                : bottomLetterRow(letters, 1.5f, shift, deleteKey(prefs));
        return splitNormal(normal, prefs, false);
    }

    /** 쿼티 모양 자판의 자·모음 균형 배열 (두벌식, 두벌식 균형 배열을 따르는 영어 자판). */
    private static KeyboardLayout balancedQwerty(int kind, String[][] rows, String[][][] popups, boolean korean, Prefs prefs) {
        List<Row> out = new ArrayList<>();
        if (prefs.numberRow()) out.add(numberRow(prefs));
        for (int r = 0; r < 3; r++) out.add(qwertyBalancedRow(r, rows, popups, korean, prefs));
        out.add(splitBottom(prefs));
        KeyboardLayout layout = new KeyboardLayout(kind, BALANCED_COLUMNS, out);
        layout.staggerOutline = true;   // 윤곽선은 분리 키보드처럼 t·y에 맞춘다
        return layout;
    }

    /**
     * 가운데에서 나뉜 한 줄: 왼쪽(자음 쪽)에 consonants, 오른쪽(모음 쪽)에 vowels를 놓는다.
     * 자음 키는 왼쪽 절반을 꽉 채우는 폭의 '자음 폭'%이고 '자음 위치'에 따라 놓인다. 모음도 오른쪽 절반에서 같다.
     * 폭·위치가 다른 쪽 절반으로 넘어갈 수도 있다 ({@link Prefs#balancedExtents}).
     * 키끼리의 폭 비율(키의 weight, 예: 두벌식의 1.5칸 ⌫·반 칸 빈틈)은 지킨다.
     * 세로 모드의 균형 배열에서 쓴다 (분리 키보드는 {@link #blockRow}).
     */
    private static Row splitRow(List<Key> consonants, List<Key> vowels, float height, Prefs prefs) {
        // 두 쪽의 자리 {자음 시작, 자음 폭, 모음 시작, 모음 폭} (칸). 폭이 100%를 넘거나 다른 쪽 절반으로 옮겨도 겹치지 않는다.
        float[] b = prefs == null ? new float[]{0f, BALANCED_HALF, BALANCED_HALF, BALANCED_HALF} : prefs.balancedExtents();
        float cunits = width(consonants), vunits = width(vowels);
        float cw = consonants.isEmpty() ? 0f : b[1] / cunits;
        float v = vowels.isEmpty() ? 0f : b[3] / vunits;
        // 키가 없는 쪽은 폭을 차지하지 않는다 (그 자리는 빈틈이 된다).
        float cTotal = consonants.isEmpty() ? 0f : b[1], vTotal = vowels.isEmpty() ? 0f : b[3];
        float cgapLeft = b[0];
        // 두 쪽 사이의 빈틈은 가운데(절반)에서 나눠 둔다 (두 쪽이 자기 절반 안에 있을 때 예전과 같은 모양).
        float middle = Math.max(0f, b[2] - (b[0] + cTotal));
        float cgapRight = Math.max(0f, Math.min(middle, BALANCED_HALF - (b[0] + cTotal)));
        float gapLeft = middle - cgapRight;
        float gapRight = Math.max(0f, BALANCED_COLUMNS - (b[2] + vTotal));
        List<Key> keys = new ArrayList<>();
        if (cgapLeft > 0.001f) keys.add(fn(Key.GAP, "", cgapLeft));
        for (Key k : consonants) {
            k.weight *= cw;
            keys.add(k);
        }
        if (cgapRight > 0.001f) keys.add(fn(Key.GAP, "", cgapRight));
        if (gapLeft > 0.001f) keys.add(fn(Key.GAP, "", gapLeft));
        for (Key k : vowels) {
            k.weight *= v;
            k.rightBlock = true;
            keys.add(k);
        }
        if (gapRight > 0.001f) keys.add(fn(Key.GAP, "", gapRight));
        return new Row(height, keys.toArray(new Key[0]));
    }

    /**
     * 가로 모드 분리 키보드의 영어 자판: 줄마다 왼쪽 절반(자음 설정)과 오른쪽 절반(모음 설정)으로 나눈다.
     * 왼쪽은 q w e r t / a s d f g / Shift z x c v, 오른쪽은 y u i o p / h j k l / b n m ⌫이다.
     */
    private static KeyboardLayout splitQwerty(int kind, String[][] letterRows, String[][][] popups, boolean korean,
                                              Prefs prefs) {
        List<Row> rows = new ArrayList<>(qwertySplitRows(letterRows, popups, korean, prefs));
        if (prefs.numberRow()) rows.add(0, splitNumberRow(prefs));
        rows.add(splitBottom(prefs));
        KeyboardLayout layout = new KeyboardLayout(kind, BALANCED_COLUMNS, rows);
        layout.staggeredSplit = true;
        layout.staggerOutline = true;
        return layout;
    }

    /**
     * 분리 키보드 영어·두벌식 자판의 글자 줄 세 개. 일반 자판의 줄(격자 정렬 포함)을 그대로 만들어 가운데에서 나눈다
     * ({@link #splitNormal}). 그래서 a~l 줄의 들여쓰기, 셋째 줄의 Shift·⌫ 폭과 여백이 일반 자판과 같다.
     * 두벌식은 쿼티와 자리가 같아 자음(ㅂ~ㅅ, ㅁ~ㅎ, ㅋ~ㅍ)이 왼쪽, 모음이 오른쪽 묶음으로 간다.
     */
    private static List<Row> qwertySplitRows(String[][] rows, String[][][] popups, boolean korean, Prefs prefs) {
        List<Row> letterRows = new ArrayList<>();
        int[] leftCount = {5, 5, 4};   // 줄마다 왼쪽 묶음으로 가는 글자 수 (q~t, a~g, z~v)
        for (int r = 0; r < 3; r++) {
            Key[] letters = letterKeys(rows[r], popups[r], korean, prefs);
            // 일반 자판과 똑같은 줄을 만든 뒤 가운데에서 나눈다.
            int shift = qwertyShiftSlot(korean, prefs);
            Row normal = r < 2 ? new Row(1f, letters)
                    : prefs.gridLayout() ? gridBottomLetterRow(letters, shift, deleteKey(prefs), prefs)
                    : bottomLetterRow(letters, 1.5f, shift, deleteKey(prefs));
            Row row = splitNormal(normal, prefs);
            // h 왼쪽의 빈 자리를 누르면 g가, b 왼쪽의 빈 자리를 누르면 v가, t 오른쪽의 빈 자리(키 하나 폭)를 누르면 y가
            // 입력된다 (왼손·오른손 모두 치기 쉽게). 키를 더 그리는 것이 아니라서 줄의 폭과 열은 그대로다.
            if (r > 0) row = withHiddenKey(row, letters[leftCount[r]], hiddenCopyOf(letters[leftCount[r] - 1]));
            else row = withHiddenKey(row, letters[leftCount[r] - 1], hiddenCopyOf(letters[leftCount[r]]), true);
            letterRows.add(row);
        }
        return letterRows;
    }

    /** 같은 글자·길게 누르기·밀기를 가지고 그리지는 않는 키. 설정은 글자 이름으로 저장되어 원래 키와 함께 따른다. */
    private static Key hiddenCopyOf(Key k) {
        Key c = new Key(k.type, k.label, k.output, k.shifted, k.swipeDown, k.popup, k.weight);
        c.swipeUp = k.swipeUp;
        c.swipeLeft = k.swipeLeft;
        c.swipeRight = k.swipeRight;
        c.grayStyle = k.grayStyle;
        c.slot = k.slot;
        c.hidden = true;
        return c;
    }

    /**
     * host 키 바로 왼쪽의 빈 자리(이어진 빈틈) 안에 hidden 키를 놓는다: 폭은 host 키 하나 폭이고, 빈 자리가 그보다 좁으면
     * 그 폭만큼이다. 빈 자리가 없으면 줄을 그대로 돌려준다. 줄 전체의 폭과 다른 키의 위치는 바뀌지 않는다.
     */
    private static Row withHiddenKey(Row row, Key host, Key hidden) {
        return withHiddenKey(row, host, hidden, false);
    }

    /** {@link #withHiddenKey(Row, Key, Key)}와 같되, after면 host 키 바로 오른쪽의 빈 자리에 놓는다. */
    private static Row withHiddenKey(Row row, Key host, Key hidden, boolean after) {
        int at = -1;
        for (int i = 0; i < row.keys.length; i++) if (row.keys[i] == host) at = i;
        if (at < 0) return row;
        int step = after ? 1 : -1, end = at;   // end: host에서 가장 먼 빈틈
        float gap = 0f;
        while (end + step >= 0 && end + step < row.keys.length
                && (row.keys[end + step].type == Key.GAP || row.keys[end + step].type == Key.SPACER)) {
            end += step;
            gap += row.keys[end].weight;
        }
        float w = Math.min(gap, host.weight);
        if (w < 0.05f) return row;
        // 남는 빈 자리는 원래 성질(가운데 빈 자리는 눌러도 반응하지 않음)을 지킨다.
        Key rest = null;
        if (gap - w > 0.001f) {
            rest = fn(row.keys[end].type, "", gap - w);
            rest.dragCursor = row.keys[end].dragCursor;
        }
        hidden.weight = w;
        List<Key> keys = new ArrayList<>();
        int from = Math.min(at, end), to = Math.max(at, end);   // from~to: host와 빈틈들
        for (int i = 0; i < from; i++) keys.add(row.keys[i]);
        if (after) {
            keys.add(host);
            keys.add(hidden);
            if (rest != null) keys.add(rest);
        } else {
            if (rest != null) keys.add(rest);
            keys.add(hidden);
            keys.add(host);
        }
        for (int i = to + 1; i < row.keys.length; i++) keys.add(row.keys[i]);
        return new Row(row.height, keys.toArray(new Key[0]));
    }

    /**
     * NewSwipe 배열 (NewSwipe 단모음 7열): Shift 키 없음 (쌍자음은 아래로 밀기).
     * 셋째 줄 끝에 ⌫가 오고, ⌫를 없애면 그 자리는 빈 칸으로 남는다.
     */
    /**
     * 세벌 그어 쓰기 자판 (9열): 초성 9 · 모음 8 + ⌫ · 받침 9. 받침 키는 초성 키와 같은 글자를 같은 차례로 둔다 (같은 열).
     * 받침 키의 밀기는 같은 자음의 초성 키와 같다 (설정은 글자로 저장한다). 길게 누르기 문자(숫자)는 초성 줄에만 두고,
     * 받침 줄은 '길게 눌러 쌍자음'을 쓸 때만 길게 누를 수 있다.
     */
    private static KeyboardLayout sebeolLayout(Prefs prefs) {
        List<Row> rows = new ArrayList<>();
        if (prefs != null && prefs.numberRow()) rows.add(numberRow(prefs));
        String[][] letters = sebeolRows(prefs);
        Key[] initials = letterKeys(letters[0], SEBEOL_POPUPS[0], true, prefs);
        for (Key k : initials) k.jamoRole = com.alternative_studios.newswipe.hangul.HangulComposer.ROLE_INITIAL;
        rows.add(new Row(1f, initials));
        List<Key> middle = new ArrayList<>(java.util.Arrays.asList(letterKeys(letters[1], SEBEOL_POPUPS[1], true, prefs)));
        middle.add(fn(deleteKey(prefs) ? Key.DELETE : Key.SPACER, "", 1f));
        rows.add(new Row(1f, middle.toArray(new Key[0])));
        String[] finalLabels = letters[0];   // 받침 줄은 초성 줄과 같은 차례
        Key[] finals = letterKeys(finalLabels, new String[finalLabels.length][], true, prefs);
        for (Key k : finals) {
            k.jamoRole = com.alternative_studios.newswipe.hangul.HangulComposer.ROLE_FINAL;
            String doubled = prefs != null ? prefs.longPressDoubled(k.label) : null;
            k.popup = doubled != null ? new String[]{doubled} : null;
        }
        rows.add(new Row(1f, finals));
        rows.add(spaceRow(Key.TO_SYMBOLS, "?123", prefs));
        KeyboardLayout layout = new KeyboardLayout(KOREAN, Sebeol.COLUMNS, rows);
        layout.syllableGlide = true;
        return layout;
    }

    /**
     * 세벌 그어 쓰기의 세 묶음 배열 (8열 × 3줄): 줄마다 초성 3 · 모음 2 · 받침 3 ({@link Sebeol#blockRows}).
     * 글자마다 왼쪽에서 오른쪽으로 긋는다. 모음은 ㅏㅓㅗㅜㅡㅣ 여섯이라 ㅐ·ㅔ는 ㅏ·ㅓ 다음에 ㅣ를 지나거나 친다.
     * 글자 줄에 ⌫ 자리가 없어 ⌫는 맨 아래 줄 스페이스바 오른쪽에 둔다.
     */
    private static KeyboardLayout sebeolBlocksLayout(Prefs prefs) {
        List<Row> rows = new ArrayList<>();
        if (prefs != null && prefs.numberRow()) rows.add(numberRow(prefs));
        String[][] letters = sebeolRows(prefs);
        for (int r = 0; r < 3; r++) {
            Key[] front = letterKeys(letters[r], SEBEOL_BLOCK_POPUPS[r], true, prefs);
            for (int i = 0; i < 3; i++) front[i].jamoRole = com.alternative_studios.newswipe.hangul.HangulComposer.ROLE_INITIAL;
            String[] finalLabels = {letters[r][0], letters[r][1], letters[r][2]};
            Key[] finals = letterKeys(finalLabels, new String[3][], true, prefs);
            for (Key k : finals) {
                k.jamoRole = com.alternative_studios.newswipe.hangul.HangulComposer.ROLE_FINAL;
                String doubled = prefs != null ? prefs.longPressDoubled(k.label) : null;
                k.popup = doubled != null ? new String[]{doubled} : null;
            }
            Key[] keys = new Key[8];
            System.arraycopy(front, 0, keys, 0, 5);
            System.arraycopy(finals, 0, keys, 5, 3);
            rows.add(new Row(1f, keys));
        }
        rows.add(blocksSpaceRow(prefs));
        KeyboardLayout layout = new KeyboardLayout(KOREAN, Sebeol.BLOCK_COLUMNS, rows);
        layout.syllableGlide = true;
        layout.syllableGlideAcross = true;
        return layout;
    }

    /**
     * 그어 쓰기의 두 묶음 배열 (6열 × 3줄): 줄마다 자음 3 (키 차례를 따른다) · 모음 (단모음 자판 그대로 ㅗㅐㅔ / ㅓㅏㅣ / ㅜㅡ),
     * 셋째 줄 끝에 ⌫. 초성·받침이 같은 키라 탭은 두벌식처럼 조합하고, 그어 쓰기도 보통 자판처럼 긋는다 (실험실 스위치 없이).
     */
    private static KeyboardLayout sebeolMergedLayout(Prefs prefs) {
        List<Row> rows = new ArrayList<>();
        if (prefs != null && prefs.numberRow()) rows.add(numberRow(prefs));
        String[][] letters = sebeolRows(prefs);
        for (int r = 0; r < 3; r++) {
            List<Key> keys = new ArrayList<>(java.util.Arrays.asList(letterKeys(letters[r], SEBEOL_MERGED_POPUPS[r], true, prefs)));
            if (r == 2) keys.add(fn(deleteKey(prefs) ? Key.DELETE : Key.SPACER, "", 1f));
            rows.add(new Row(1f, keys.toArray(new Key[0])));
        }
        rows.add(spaceRow(Key.TO_SYMBOLS, "?123", prefs));
        KeyboardLayout layout = new KeyboardLayout(KOREAN, Sebeol.MERGED_COLUMNS, rows);
        layout.glideAlways = true;
        return layout;
    }

    /** 세 묶음 배열의 맨 아래 줄: 기능키 순서대로 놓고 스페이스바 바로 오른쪽에 ⌫를 더한다 (⌫를 없앴으면 더하지 않는다). */
    private static Row blocksSpaceRow(Prefs prefs) {
        List<Key> keys = new ArrayList<>();
        int spaceAt = bottomKeys(Key.TO_SYMBOLS, "?123", prefs, false, keys);
        if (deleteKey(prefs)) keys.add(spaceAt >= 0 ? spaceAt : keys.size(), fn(Key.DELETE, "", 1.5f));
        fillSpan(keys, SPACE_ROW_UNITS, spaceAt);
        return new Row(fnRowHeight(prefs), keys.toArray(new Key[0]));
    }

    private static KeyboardLayout nsLayout(Prefs prefs, boolean numberRow) {
        List<Row> rows = new ArrayList<>();
        if (numberRow) rows.add(numberRow(prefs));
        rows.add(nsRow(0, prefs));
        rows.add(nsRow(1, prefs));
        rows.add(nsRow(2, prefs));
        rows.add(spaceRow(Key.TO_SYMBOLS, "?123", prefs));
        return new KeyboardLayout(KOREAN, koreanColumns(prefs), rows);
    }

    public static KeyboardLayout english(Prefs prefs) {
        // 영어 자판의 상세 배열(자·모음 균형 배열·분리 키보드, 묶음 폭·위치)은 한글 자판과 따로 정한다 (한글 자판 따라가기면 한글 자판의 것).
        return qwertyLayout(ENGLISH, ENGLISH_ROWS, ENGLISH_POPUPS, false, prefs == null ? null : prefs.englishView());
    }

    /** 쿼티 모양 자판 왼쪽 아래 키: 영어는 늘 Shift, 한글(두벌식)은 한글 Shift 설정을 따른다 (없앴으면 빈 칸 또는 Fn). */
    private static int qwertyShiftSlot(boolean korean, Prefs prefs) {
        return korean ? koreanShiftSlot(prefs) : Key.SHIFT;
    }

    /**
     * 쿼티 모양의 자판 (영어, 두벌식): 10 · 9(반 칸 들여쓰기) · Shift+7+⌫ 줄. Shift 키는 늘 있다 (두벌식의 쌍자음·ㅒ·ㅖ).
     * 가로 모드·폴더블 내부 화면의 분리 키보드에서는 가운데에서 나눈다.
     */
    private static KeyboardLayout qwertyLayout(int kind, String[][] letterRows, String[][][] popups, boolean korean,
                                               Prefs prefs) {
        if (prefs != null && prefs.splitView()) return splitQwerty(kind, letterRows, popups, korean, prefs);   // 가로 모드 분리 키보드
        if (!korean && prefs != null && prefs.boardBalanced()) return balancedQwerty(kind, letterRows, popups, false, prefs);
        boolean numberRow = prefs != null && prefs.numberRow();
        List<Row> rows = new ArrayList<>();
        if (numberRow) rows.add(numberRow(prefs));
        rows.add(letterRow(letterRows[0], popups[0], korean, prefs));
        rows.add(letterRow(letterRows[1], popups[1], korean, prefs));
        Key[] bottomLetters = letterKeys(letterRows[2], popups[2], korean, prefs);
        int shift = qwertyShiftSlot(korean, prefs);
        rows.add(prefs != null && prefs.gridLayout() ? gridBottomLetterRow(bottomLetters, shift, deleteKey(prefs), prefs)
                : bottomLetterRow(bottomLetters, 1.5f, shift, deleteKey(prefs)));
        rows.add(spaceRow(Key.TO_SYMBOLS, "?123", prefs));
        return new KeyboardLayout(kind, 10, rows);
    }

    public static KeyboardLayout symbols(boolean korean, Prefs prefs) {
        return symbols(korean ? "가" : "ABC", prefs);
    }

    /** back: 글자 자판으로 돌아가는 키의 이름 (가, ABC, あ, 中). */
    public static KeyboardLayout symbols(String back, Prefs prefs) {
        // 기호 자판의 상세 배열은 한글·영어 자판과 따로 정한다 (한글 자판 따라가기면 한글 자판의 것).
        if (prefs != null) prefs = prefs.symbolsView();
        return symbols(back, prefs, prefs != null && prefs.numberRow());
    }

    private static KeyboardLayout symbols(boolean korean, Prefs prefs, boolean five) {
        return symbols(korean ? "가" : "ABC", prefs, five);
    }

    /** five: 숫자 줄을 켠 5줄 배열인지 (기본값을 찾을 때는 prefs 없이 두 배열을 모두 만든다). */
    private static KeyboardLayout symbols(String back, Prefs prefs, boolean five) {
        List<Row> rows = new ArrayList<>();
        // 숫자 줄을 켜면 한글/영어 자판과 같은 5줄(첫 줄은 숫자 줄 높이)로 맞추고, 둘째 줄에 기호 줄을 더 넣는다.
        rows.add(charRow(new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
                new String[][]{{"¹", "½", "⅓", "¼"}, {"²", "⅔"}, {"³", "¾"}, {"⁴"}, null, null, null, null,
                        null, {"ⁿ", "∅"}}, five ? numberRowHeight(prefs) : 1f));
        if (five) {
            rows.add(charRow(new String[]{"~", "`", "$", "%", "^", "=", "[", "]", "{", "}"},
                    new String[][]{{"∼"}, null, {"€", "£", "¥", "¢", "₹"}, {"‰"}, {"ˆ"}, {"≠", "≈", "≤", "≥"},
                            {"〈", "「", "《"}, {"〉", "」", "》"}, {"〔", "『"}, {"〕", "』"}}));
        }
        rows.add(charRow(new String[]{"@", "#", "₩", "_", "&", "-", "+", "(", ")", "/"},
                new String[][]{null, {"№"}, {"$", "€", "£", "¥", "¢", "₹"}, null, null, {"–", "—", "·"},
                        {"±"}, {"<", "[", "{"}, {">", "]", "}"}, {"\\", "|"}}));
        List<Key> r3 = new ArrayList<>();
        r3.add(fn(Key.SYMBOL_PAGE, "=\\<", 1.5f));
        String[] s3 = {"*", "\"", "'", ":", ";", "!", "?"};
        String[][] p3 = {{"★", "†", "‡"}, {"“", "”", "«", "»"}, {"‘", "’", "‚"}, null, null, {"¡"}, {"¿"}};
        for (int i = 0; i < s3.length; i++) r3.add(ch(s3[i], p3[i]));
        r3.add(fn(deleteKey(prefs) ? Key.DELETE : Key.SPACER, "", 1.5f));
        rows.add(gridSides(r3, prefs));
        applySymbolPopups(rows, prefs);
        finishSymbols(rows, back, prefs);
        KeyboardLayout layout = symbolsLayout(SYMBOLS, rows, prefs);
        layout.numberRowOnTop = five;
        return layout;
    }

    public static KeyboardLayout symbols2(boolean korean, Prefs prefs) {
        return symbols2(korean ? "가" : "ABC", prefs);
    }

    public static KeyboardLayout symbols2(String back, Prefs prefs) {
        if (prefs != null) prefs = prefs.symbolsView();   // 기호 자판의 상세 배열 (symbols와 같다)
        return symbols2(back, prefs, prefs != null && prefs.numberRow());
    }

    private static KeyboardLayout symbols2(boolean korean, Prefs prefs, boolean five) {
        return symbols2(korean ? "가" : "ABC", prefs, five);
    }

    private static KeyboardLayout symbols2(String back, Prefs prefs, boolean five) {
        List<Row> rows = new ArrayList<>();
        List<Key> r3 = new ArrayList<>();
        r3.add(fn(Key.SYMBOL_PAGE, "?123", 1.5f));
        if (five) {
            // 숫자 줄을 켠 5줄 배열: 첫 줄은 1쪽과 같은 숫자 줄로 고정하고, 나머지는 1쪽과 겹치지 않는 기호로 채운다.
            rows.add(charRow(new String[]{"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
                    new String[][]{{"¹", "½", "⅓", "¼"}, {"²", "⅔"}, {"³", "¾"}, {"⁴"}, null, null, null, null,
                            null, {"ⁿ", "∅"}}, numberRowHeight(prefs)));
            rows.add(charRow(new String[]{"<", ">", "|", "\\", "×", "÷", "±", "≠", "≈", "°"},
                    new String[][]{{"〈", "《", "≤", "«"}, {"〉", "》", "≥", "»"}, {"¦"}, null, null, null, {"∓"},
                            {"≒"}, {"∼", "≅"}, {"℃", "℉", "′", "″"}}));
            rows.add(charRow(new String[]{"※", "★", "☆", "○", "●", "◎", "♡", "♪", "←", "→"},
                    new String[][]{{"‡"}, {"✦"}, {"✧"}, {"◇", "□", "△", "▽"}, {"◆", "■", "▲", "▼"}, {"◉"},
                            {"♥", "❤"}, {"♬", "♫"}, {"↑", "↓", "↔"}, {"⇒", "⇐", "⇔"}}));
            String[] s3 = {"€", "£", "¥", "©", "®", "™", "…"};
            String[][] p3 = {{"₿"}, {"₤"}, {"元", "円"}, {"℗"}, {"℠"}, null, {"·", "⋯", "¶", "§"}};
            for (int i = 0; i < s3.length; i++) r3.add(ch(s3[i], p3[i]));
        } else {
            rows.add(charRow(new String[]{"~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆"},
                    new String[][]{{"∼"}, null, {"¦"}, {"·", "…", "°"}, {"∞", "≈", "≠"}, {"Ω", "μ", "∑"},
                            null, null, {"§"}, null}));
            rows.add(charRow(new String[]{"※", "♡", "☆", "○", "^", "°", "=", "{", "}", "\\"},
                    new String[][]{{"♪", "♬", "☎"}, {"♥", "❤"}, {"★"},
                            {"●", "◎", "◇", "◆", "□", "■", "△", "▲", "▽", "▼"},
                            {"↑", "→", "←", "↓", "↔"}, {"℃", "℉"}, {"≠", "≈", "≤", "≥"}, null, null, null}));
            String[] s3 = {"%", "©", "®", "™", "✓", "[", "]"};
            String[][] p3 = {{"‰"}, null, null, {"℠"}, {"✔", "✗", "✘"}, {"<", "〈", "《"}, {">", "〉", "》"}};
            for (int i = 0; i < s3.length; i++) r3.add(ch(s3[i], p3[i]));
        }
        r3.add(fn(deleteKey(prefs) ? Key.DELETE : Key.SPACER, "", 1.5f));
        rows.add(gridSides(r3, prefs));
        applySymbolPopups(rows, prefs);
        finishSymbols(rows, back, prefs);
        KeyboardLayout layout = symbolsLayout(SYMBOLS_2, rows, prefs);
        layout.numberRowOnTop = five;
        return layout;
    }

    /**
     * 기호 자판의 글자 키(숫자 줄 제외)에 사용자가 정한 누르면 입력할 글자·길게 누르기 문자·네 방향 밀기를 적용한다.
     * 같은 글자는 1쪽·2쪽과 쉼표·온점 키가 같은 설정을 쓴다. 입력할 글자를 바꾼 키는 label이 바뀐 글자이고,
     * 설정은 원래 기호(slot)에 저장되어 있다.
     */
    private static void applySymbolPopups(List<Row> rows, Prefs prefs) {
        if (prefs == null) return;
        for (Row row : rows) {
            for (int i = 0; i < row.keys.length; i++) {
                Key k = row.keys[i];
                if (k.type != Key.CHAR || k.grayStyle || isDigit(k.label)) continue;
                String slot = k.label;
                String[] popup = popupFor(prefs, true, slot, k.popup);
                String c = prefs.keyChar(slot);
                if (!c.equals(slot)) {
                    k = new Key(Key.CHAR, c, c, c, null, popup, k.weight);
                    k.slot = slot;
                    row.keys[i] = k;
                } else {
                    k.popup = popup;
                }
                applyCustomSwipes(k, prefs, true, slot);
            }
        }
    }

    /** 기호 자판에서 label 키의 기본 길게 누르기 문자 (1쪽을 먼저, 숫자 줄을 켠 배열과 끈 배열 모두 찾는다). 없으면 null. */
    private static String[] symbolDefault(String label) {
        for (boolean five : new boolean[]{true, false}) {
            for (KeyboardLayout l : new KeyboardLayout[]{symbols(true, null, five), symbols2(true, null, five)}) {
                for (Row row : l.rows) {
                    for (Key k : row.keys) {
                        if (k.type == Key.CHAR && !k.grayStyle && label.equals(k.label)) return k.popup;
                    }
                }
            }
        }
        return null;
    }

    /**
     * 길게 누르기 문자 편집 화면의 기호 탭에 놓을 키들: 지금 설정의 기호 자판 1쪽·2쪽을 그대로 줄 단위로 돌려준다
     * (숫자 줄과 맨 아래 줄은 빼고, 글자 키가 아닌 칸은 {@code null}로 폭만 남긴다). 각 칸은 {이름, 폭} 쌍이다.
     */
    public static List<List<Object[]>> editableSymbolRows(boolean page2, Prefs prefs) {
        KeyboardLayout l = page2 ? symbols2(true, prefs) : symbols(true, prefs);
        List<List<Object[]>> out = new ArrayList<>();
        for (int r = 1; r < l.rows.length - 1; r++) {
            List<Object[]> line = new ArrayList<>();
            for (Key k : l.rows[r].keys) {
                if (k.type == Key.GAP) continue;
                boolean editable = k.type == Key.CHAR && !k.grayStyle && !isDigit(k.label);
                line.add(new Object[]{editable ? k.slot() : null, k.weight});
            }
            out.add(line);
        }
        return out;
    }

    // ---------------------------------------------------------------- 일본어·중국어 (실험실)

    /**
     * 12키 플릭 자판의 가나 키: {탭, 왼쪽, 위, 오른쪽, 아래}. Gboard처럼 가운데 3열에 가나를 두고 양옆에 기능키를 둔다.
     * 같은 가나 키를 이어 탭하면 그 글자가 연속으로 들어가고(ああ), ↶ 키는 앞 글자를 같은 키 차례에서 거꾸로 돌린다
     * (あ→ぉ→ぇ…, 돌릴 글자가 없으면 흐리게 보인다). ↶ 키를 밀면 괄호·가운뎃점·물결표가 들어간다.
     * 🌐 키는 글자를 조합하는 동안 Gboard처럼 ゛゜小 키가 되어 앞 글자의 탁점·반탁점·작은 글자를 돌린다
     * (NewSwipeIME·KeyboardView가 조합 상태를 보고 바꾼다).
     * <pre>
     *  ↶   あ  か  さ  ⌫
     *  ◀   た  な  は  ▶
     *  ☺   ま  や  ら  ␣
     *  ?123 🌐 わ  、  ↵      (조합 중: 🌐 → ゛゜小)
     * </pre>
     */
    private static final String[][][] FLICK_ROWS = {
            {{"あ", "い", "う", "え", "お"}, {"か", "き", "く", "け", "こ"}, {"さ", "し", "す", "せ", "そ"}},
            {{"た", "ち", "つ", "て", "と"}, {"な", "に", "ぬ", "ね", "の"}, {"は", "ひ", "ふ", "へ", "ほ"}},
            {{"ま", "み", "む", "め", "も"}, {"や", "（", "ゆ", "）", "よ"}, {"ら", "り", "る", "れ", "ろ"}},
            {null, {"わ", "を", "ん", "ー", null}, {"、", "。", "？", "！", "…"}},
    };
    private static final String[] FLICK_MARK_KEY = {"↶", "「", "・", "」", "～"};

    /** 일본어 자판. qwerty면 로마자로 치는 QWERTY, 아니면 12키 플릭(5열, 스페이스바 줄 없음). */
    public static KeyboardLayout japanese(Prefs prefs, boolean qwerty) {
        if (qwerty) return cjkPunctuation(relabel(english(prefs), JAPANESE), "、", "。");
        List<Row> rows = new ArrayList<>();
        if (prefs != null && prefs.numberRow()) rows.add(numberRow(prefs));
        // 기능키 4개(↶·이모지·?123·🌐)는 설정에서 고른 자리에 둔다: 왼쪽 위, 왼쪽 셋째 줄, 왼쪽 아래, 아래 둘째 칸.
        String order = prefs != null ? prefs.jaFnOrder() : Prefs.JA_FN_ORDER_DEFAULT;
        Key[] left = {flickFnKey(order.charAt(0)), fn(Key.CURSOR_LEFT, "◀", 1f), flickFnKey(order.charAt(1)),
                flickFnKey(order.charAt(2))};
        Key[] right = {fn(deleteKey(prefs) ? Key.DELETE : Key.SPACER, "", 1f), fn(Key.CURSOR_RIGHT, "▶", 1f),
                spaceKey(1f), fn(Key.ENTER, "", 1f)};
        for (int r = 0; r < FLICK_ROWS.length; r++) {
            String[][] kana = FLICK_ROWS[r];
            Key[] keys = new Key[5];
            keys[0] = left[r];
            for (int i = 0; i < kana.length; i++) {
                keys[i + 1] = kana[i] == null ? flickFnKey(order.charAt(3)) : flickKey(kana[i], kana[i][0].equals("、"));
            }
            keys[4] = right[r];
            if (r == FLICK_ROWS.length - 1) {
                // 격자 정렬: ま·ら 아래 칸(기능키, 、 키)은 위 가나 키와 같은 글자 키 색으로 그린다.
                keys[1].gridLetterColor = true;
                keys[3].gridLetterColor = true;
            }
            rows.add(new Row(1f, keys));
        }
        return new KeyboardLayout(JAPANESE, 5, rows);
    }

    /** 12키 플릭 자판의 기능키: Prefs.CJK_JA_FN_ORDER의 한 글자 (U·E·S·L). */
    private static Key flickFnKey(char c) {
        switch (c) {
            case 'E': return fn(Key.EMOJI_KEY, "", 1f);
            case 'S': return fn(Key.TO_SYMBOLS, "?123", 1f);
            case 'L': return fn(Key.LANGUAGE, "", 1f);
            default: return flickKey(FLICK_MARK_KEY, true);
        }
    }

    private static Key flickKey(String[] f, boolean gray) {
        Key k = gray ? fnChar(f[0], null) : ch(f[0], null);
        k.swipeLeft = f[1];
        k.swipeUp = f[2];
        k.swipeRight = f[3];
        k.swipeDown = f[4];
        k.flick = true;
        return k;
    }

    /** 중국어 병음 자판: 영어 QWERTY와 같고, 쉼표·온점 키는 ，。로 바뀐다. */
    public static KeyboardLayout chinese(Prefs prefs) {
        return cjkPunctuation(relabel(english(prefs), CHINESE), "，", "。");
    }

    private static KeyboardLayout relabel(KeyboardLayout l, int kind) {
        return new KeyboardLayout(kind, l.columns, java.util.Arrays.asList(l.rows));
    }

    /**
     * 맨 아래 줄의 쉼표·온점 키를 전각 문장 부호로 바꾼다. 설정(길게 누르기 등)은 원래 자리 이름(",", ".")을 따른다.
     * 사용자가 쉼표·온점 키를 다른 글자로 바꿨으면 그대로 둔다.
     */
    private static KeyboardLayout cjkPunctuation(KeyboardLayout l, String comma, String period) {
        for (Row row : l.rows) {
            for (int i = 0; i < row.keys.length; i++) {
                Key k = row.keys[i];
                if (k.type != Key.CHAR || !k.grayStyle) continue;
                String to = ",".equals(k.label) ? comma : ".".equals(k.label) ? period : null;
                if (to == null) continue;
                Key c = new Key(Key.CHAR, to, to, to, ",".equals(k.swipeDown) ? comma : k.swipeDown, k.popup, k.weight);
                c.swipeUp = ",".equals(k.swipeUp) ? comma : k.swipeUp;
                c.swipeLeft = k.swipeLeft;
                c.swipeRight = k.swipeRight;
                c.grayStyle = true;
                c.slot = k.slot();
                row.keys[i] = c;
            }
        }
        return l;
    }

    /** 숫자 패드에서 기호 자판(1쪽)으로 가는 키의 글자. */
    public static final String NUMBER_PAD_SYMBOLS_LABEL = "?!@";

    /**
     * 3×4 숫자 패드. 숫자 입력란(전화번호, 숫자, 날짜)에서 뜨고, '기호 자판 대신 숫자 패드 사용'을 켜면 기호 키로도 연다.
     * 왼쪽 줄에는 위에서부터 +, 쉼표, 온점을 두고, 맨 아래 칸은 반으로 나눠 글자 자판으로 가는 키(lettersLabel: 가·ABC 등)와
     * 기호 자판으로 가는 키(symbolsLabel)를 둔다.
     * <pre>
     *  +      1  2  3  -
     *  ,      4  5  6  ␣
     *  .      7  8  9  ⌫
     *  가 ?!@  *  0  #  ↵
     * </pre>
     * 아래 줄의 * 키와 # 키는 전화번호 입력에 쓴다.
     */
    public static KeyboardLayout numberPad(String symbolsLabel, String lettersLabel) {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(1f, fnChar("+", null), ch("1", null), ch("2", null), ch("3", null),
                fnChar("-", new String[]{"+", "*", "/", "#", "(", ")", "=", "N", ";"})));
        rows.add(new Row(1f, fnChar(",", COMMA_POPUP), ch("4", null), ch("5", null), ch("6", null),
                fn(Key.SPACE, "", 1f)));
        rows.add(new Row(1f, fnChar(".", PERIOD_POPUP), ch("7", null), ch("8", null), ch("9", null),
                fn(Key.DELETE, "", 1f)));
        // 맨 아래 왼쪽 칸은 세로로 반씩 나눠 왼쪽에 글자(가/ABC) 키, 오른쪽에 기호 키를 둔다
        rows.add(new Row(1f, fn(Key.TO_LETTERS, lettersLabel, 0.5f), fn(Key.TO_SYMBOLS, symbolsLabel, 0.5f),
                fnChar("*", new String[]{"+", "/", "=", "(", ")", ";"}),
                ch("0", new String[]{"+"}), fnChar("#", new String[]{".", ",", ":", "/", "+", "*"}), fn(Key.ENTER, "", 1f)));
        return new KeyboardLayout(NUMBER, 5, rows);
    }

    // ---------------------------------------------------------------- 도우미

    private static Row numberRow(Prefs prefs) {
        Key[] keys = new Key[NUMBER_KEYS.length];
        for (int i = 0; i < keys.length; i++) keys[i] = numberKey(NUMBER_KEYS[i], prefs);
        return new Row(numberRowHeight(prefs), keys);
    }

    /** 숫자 줄의 높이 (일반 줄 = 1). '숫자 줄 높이' 설정을 따른다. */
    public static float numberRowHeight(Prefs prefs) {
        return (prefs == null ? Prefs.NUMBER_ROW_HEIGHT_DEFAULT : prefs.numberRowHeight()) / 100f;
    }

    /** 기능키 줄(맨 아래 줄)의 높이 (일반 줄 = 1). '기능키 높이' 설정을 따른다. */
    public static float fnRowHeight(Prefs prefs) {
        return (prefs == null ? Prefs.FN_ROW_HEIGHT_DEFAULT : prefs.fnRowHeight()) / 100f;
    }

    /** 키보드 전체 높이의 줄 수 (일반 줄 = 1): 글자 3줄 + 기능키 줄 + 숫자 줄. 모든 자판이 이 높이를 함께 쓴다. */
    public static float rowUnits(Prefs prefs) {
        return 3 + fnRowHeight(prefs) + (prefs != null && prefs.numberRow() ? numberRowHeight(prefs) : 0f);
    }

    /** 숫자 줄의 키. 길게 누르기 문자는 사용자가 정한 것만 있다 (정하지 않았으면 없다). */
    private static Key numberKey(String n, Prefs prefs) {
        return ch(n, popupFor(prefs, true, n, null));
    }

    private static Key[] letterKeys(String[] labels, String[][] popups, boolean korean, Prefs prefs) {
        Key[] keys = new Key[labels.length];
        for (int i = 0; i < labels.length; i++) {
            String l = labels[i];
            String shifted;
            char c0 = l.charAt(0);
            if (korean) {
                char d = com.alternative_studios.newswipe.hangul.HangulComposer.doubled(c0);
                // 두벌식의 Shift는 표준대로 ㅂㅈㄷㄱㅅ·ㅐㅔ만 바꾼다 (ㅗ는 Shift를 눌러도 ㅗ: ㅛ 키가 따로 있다).
                shifted = dubeolsik(prefs)
                        ? String.valueOf(com.alternative_studios.newswipe.hangul.Dubeolsik.shifted(c0))
                        : d != 0 ? String.valueOf(d) : l;
            } else {
                shifted = l.toUpperCase(Locale.ROOT);
            }
            String[] popup = popupFor(prefs, korean, l, popups[i]);
            String longDoubled = korean && prefs != null ? prefs.longPressDoubled(l) : null;
            if (longDoubled != null) popup = withFirst(longDoubled, popup);
            keys[i] = new Key(Key.CHAR, l, l, shifted, null, popup, 1f);
            // 길게 눌러 쌍자음·이중모음을 입력하면 이 키의 길게 누르기는 늘 '문자 입력'이다 (연속 입력 안 함).
            if (longDoubled != null) keys[i].noRepeat = true;
            // 네 방향 밀기는 키마다 정한 글자 (정하지 않은 방향은 기본 배치: 쌍자음·겹받침·이중모음, NewSwipe 단모음의 거센소리).
            applyCustomSwipes(keys[i], prefs, korean, l);
        }
        return keys;
    }

    /**
     * 길게 눌러 고를 문자의 맨 앞에 first를 놓는다 (쌍자음·이중모음 길게 누르기). 원래 문자들은 한 칸씩 뒤로 밀리고,
     * 이미 들어 있던 같은 글자는 뺀다.
     */
    public static String[] withFirst(String first, String[] popup) {
        List<String> out = new ArrayList<>();
        out.add(first);
        if (popup != null) for (String p : popup) if (!first.equals(p)) out.add(p);
        return out.toArray(new String[0]);
    }

    /** 글자 키 밀기: 네 방향 모두 키마다 정한 글자(없으면 기본 배치)를 따른다. */
    private static void applyCustomSwipes(Key k, Prefs prefs, boolean korean, String label) {
        k.swipeDown = SwipeCustom.get(prefs, korean, label, Key.SWIPE_DOWN);
        k.swipeUp = SwipeCustom.get(prefs, korean, label, Key.SWIPE_UP);
        k.swipeLeft = SwipeCustom.get(prefs, korean, label, Key.SWIPE_LEFT);
        k.swipeRight = SwipeCustom.get(prefs, korean, label, Key.SWIPE_RIGHT);
    }

    private static Row letterRow(String[] labels, String[][] popups, boolean korean, Prefs prefs) {
        return new Row(1f, letterKeys(labels, popups, korean, prefs));
    }

    /** ⌫를 보이는지 (기능키 순서·유무 사용자화). 숫자 자판의 ⌫는 늘 보인다. */
    private static boolean deleteKey(Prefs prefs) {
        return prefs == null || !prefs.deleteKeyHidden();
    }

    /**
     * 한글 자판 Shift 자리의 키: Shift 키, (Shift 키를 끄고 Fn 키를 켰으면) Fn 키, 아니면 빈 칸.
     * 두벌식은 Shift가 기본으로 보이고 (쌍자음·ㅒ·ㅖ), 원하면 없앨 수 있다.
     */
    private static int koreanShiftSlot(Prefs prefs) {
        if (prefs == null || !prefs.koreanShiftHidden()) return Key.SHIFT;
        return prefs.koreanShiftFn() ? Key.FUNCTION : Key.SPACER;
    }

    /** 맨 아래 글자 줄. 왼쪽 끝 키(leftType)·⌫가 없어도 그 자리는 빈 칸으로 남겨 배치가 바뀌지 않게 한다. */
    private static Row bottomLetterRow(Key[] letters, float sideWeight, int leftType, boolean delete) {
        Key[] keys = new Key[letters.length + 2];
        keys[0] = fn(leftType, leftType == Key.FUNCTION ? "Fn" : "", sideWeight);
        System.arraycopy(letters, 0, keys, 1, letters.length);
        keys[keys.length - 1] = fn(delete ? Key.DELETE : Key.SPACER, "", sideWeight);
        return new Row(1f, keys);
    }

    /**
     * 격자 정렬일 때 쿼티 모양 자판(영어·두벌식)의 맨 아래 글자 줄: Shift·지우기 키를 아래 줄 기능키와 같은 폭으로 맞춘다.
     * 글자 키는 일반 자판과 같은 자리다 ({@link #gridSides}).
     */
    private static Row gridBottomLetterRow(Key[] letters, int leftType, boolean delete, Prefs prefs) {
        List<Key> keys = new ArrayList<>();
        keys.add(fn(leftType, leftType == Key.FUNCTION ? "Fn" : "", 1.5f));
        for (Key k : letters) keys.add(k);
        keys.add(fn(delete ? Key.DELETE : Key.SPACER, "", 1.5f));
        return gridSides(keys, prefs, true);
    }

    /** 격자 정렬을 켰으면 줄 양 끝의 기능키(Shift·기호 쪽 넘김·지우기)를 아래 줄 기능키와 같은 폭으로 맞춘다. */
    private static Row gridSides(List<Key> keys, Prefs prefs) {
        return gridSides(keys, prefs, prefs != null && prefs.gridLayout());
    }

    /**
     * 양 끝 키(Shift·기호 쪽 넘김, ⌫)를 격자 폭으로 맞춘다: 왼쪽 끝 키는 아래 줄의 스페이스바 왼쪽 기능키, 오른쪽 끝 키는
     * 스페이스바 오른쪽 기능키와 같은 폭이라 양 끝에서 세로로 줄을 맞춘다.
     * 쿼티 모양 자판(두벌식·영어·기호)의 글자 키는 격자 정렬로 자리가 바뀌면 안 된다 (z~m은 늘 s~k 바로 아래).
     * 그래서 양 끝 키의 폭은 일반 자판에서의 폭(keys에 들어온 폭, 1.5칸)이 최대이고, 줄어든 만큼은 양 끝 키와
     * 글자 키 사이의 빈 칸으로 둔다.
     * 이 줄을 나중에 가운데에서 나눠 묶음 폭만큼 늘이거나 줄이면({@link #splitNormal}), 그만큼 미리 거꾸로 맞춰 둬서
     * 나눈 뒤의 양 끝 키 폭이 아래 줄 기능키와 같게 한다 (최대 폭도 같은 비율로 준다).
     */
    private static Row gridSides(List<Key> keys, Prefs prefs, boolean grid) {
        if (!grid || keys.size() < 2) return new Row(1f, keys.toArray(new Key[0]));
        Key first = keys.get(0), last = keys.get(keys.size() - 1);
        List<Key> middle = keys.subList(1, keys.size() - 1);
        float maxFirst = first.weight, maxLast = last.weight;   // 일반 자판의 폭: 글자 키를 밀지 않는 최대 폭
        float[] g = gridKeys(prefs);
        float firstW = g[0], lastW = g[1];
        if (splitsRows(prefs)) {
            float[] b = blocks(prefs);
            if (b[1] > 0.001f) firstW = g[0] * BALANCED_HALF / b[1];
            if (b[3] > 0.001f) lastW = g[1] * BALANCED_HALF / b[3];
        }
        firstW = Math.min(firstW, maxFirst);
        lastW = Math.min(lastW, maxLast);
        first.weight = firstW;
        last.weight = lastW;
        List<Key> out = new ArrayList<>();
        out.add(first);
        if (maxFirst - firstW > 0.0001f) out.add(fn(Key.SPACER, "", maxFirst - firstW));
        out.addAll(middle);
        if (maxLast - lastW > 0.0001f) out.add(fn(Key.SPACER, "", maxLast - lastW));
        out.add(last);
        return new Row(1f, out.toArray(new Key[0]));
    }

    private static Row charRow(String[] labels, String[][] popups) {
        return charRow(labels, popups, 1f);
    }

    private static Row charRow(String[] labels, String[][] popups, float height) {
        Key[] keys = new Key[labels.length];
        for (int i = 0; i < labels.length; i++) keys[i] = ch(labels[i], popups[i]);
        return new Row(height, keys);
    }

    /** 기능키 순서·유무 편집 화면의 미리보기용: 한글 자판의 아래 두 줄 (Shift·⌫가 있는 줄과 맨 아래 줄). */
    public static KeyboardLayout bottomRowPreview(Prefs prefs) {
        List<Row> rows = new ArrayList<>();
        if (dubeolsik(prefs)) {
            // 두벌식: 실제 자판의 Shift·⌫ 줄과 맨 아래 줄 (분리 키보드면 나뉜 줄 그대로).
            KeyboardLayout full = korean(prefs);
            rows.add(full.rows[full.rows.length - 2]);
            rows.add(full.rows[full.rows.length - 1]);
            return new KeyboardLayout(KOREAN, full.columns, rows);
        }
        int shift = koreanShiftSlot(prefs);
        if (balanced(prefs)) {
            List<Row> letters = new ArrayList<>();
            for (int r = 0; r < 3; r++) letters.add(balancedRow(r, prefs));
            rows.add(letters.get(2));
            rows.add(splitBottom(prefs));
            return new KeyboardLayout(KOREAN, BALANCED_COLUMNS, rows);
        }
        if (newSwipe(prefs)) {
            // NewSwipe 배열: 셋째 줄에는 Shift 키가 없다.
            rows.add(nsRow(2, prefs));
            rows.add(spaceRow(Key.TO_SYMBOLS, "?123", prefs));
            return new KeyboardLayout(KOREAN, koreanColumns(prefs), rows);
        }
        rows.add(bottomLetterRow(letterKeys(KOREAN_ROWS[2], KOREAN_POPUPS[2], true, prefs), 1f, shift, deleteKey(prefs)));
        rows.add(spaceRow(Key.TO_SYMBOLS, "?123", prefs));
        return new KeyboardLayout(KOREAN, 8, rows);
    }

    /** 맨 아래 줄: [?123] [,] [지구본] [스페이스] [.] [엔터]. 쉼표 키는 설정에 따라 빠진다. */
    private static Row spaceRow(int modeType, String modeLabel, Prefs prefs) {
        return spaceRow(modeType, modeLabel, prefs, false);
    }

    /**
     * 맨 아래 줄의 전체 너비. 영어·기호 자판(10열)에는 그대로 맞고, 한글 자판(8열)에서는 같은 비율로 줄어들어
     * 어느 자판에서나 아래 줄 키들의 실제 폭이 같다.
     */
    private static final float SPACE_ROW_UNITS = 10f;
    // ---------------------------------------------------------------- 격자 정렬
    //
    // 격자 정렬을 켜면 기능키(스페이스바와 단모음 자판의 ⌫ 제외)의 폭을 한글 자판의 글자 키 한 칸에 맞춘다.
    // - 기본: 모든 기능키가 자음(왼쪽) 키 한 칸. 상세 배열(균형 배열·분리 키보드)이면 나뉜 자음 키 한 칸이라
    //   자음 폭을 바꾸면 함께 바뀐다.
    // - '상세 배열 폭에 맞추기'를 켜면 상세 배열에서 스페이스바 오른쪽 기능키와 ⌫는 모음(오른쪽) 키 한 칸이다.
    // - 폭은 화면에 그려지는 실제 폭이라, 분리 키보드에서도 묶음 폭·'하단 기능키 폭'으로 다시 늘이거나 줄이지 않는다.
    // - 쿼티 모양 자판(두벌식·영어·기호)의 글자 키 자리는 바뀌지 않는다 ({@link #gridSides}).

    /**
     * 격자 정렬에서 기능키 하나의 실제 폭 {스페이스바 왼쪽, 스페이스바 오른쪽} (줄 전체 10칸 기준).
     * 영어·기호 자판도 한글 자판의 키 한 칸에 맞춘다: 한글 자판의 상세 배열로 잰다.
     */
    private static float[] gridKeys(Prefs prefs) {
        boolean detail = prefs != null && prefs.gridDetail();
        if (prefs != null) prefs = prefs.koreanView();
        if (balanced(prefs) || splitView(prefs)) {
            float[] w = blockKeyWidths(prefs);
            return detail ? w : new float[]{w[0], w[0]};
        }
        float w = SPACE_ROW_UNITS / koreanColumns(prefs);   // 상세 배열이 없으면 글자 키 한 칸
        return new float[]{w, w};
    }

    /** 자·모음 균형 배열·분리 키보드 한글 자판에서 {왼쪽(자음), 오른쪽(모음)} 묶음 키 한 칸의 실제 폭 (줄 전체 10칸 기준). */
    private static float[] blockKeyWidths(Prefs prefs) {
        float[] b = blocks(prefs);
        // 두벌식은 일반 자판의 줄(10열)을 그대로 가운데에서 잘라 각 절반을 묶음 폭만큼 늘이거나 줄인다 ({@link #splitNormal}).
        if (dubeolsik(prefs)) {
            float unit = SPACE_ROW_UNITS / koreanColumns(prefs) / BALANCED_HALF;
            return new float[]{unit * b[1], unit * b[3]};
        }
        // 단모음: 자음 키들이 왼쪽 묶음, 모음 키들(3열)이 오른쪽 묶음을 꽉 채운다
        // (8열은 5열, NewSwipe는 4열이고, 분리 키보드의 좌·우 균형 배열은 양쪽 4열).
        int left = balancedConsonants(prefs), right = BALANCED_VOWEL_COLUMNS;
        if (splitView(prefs) && prefs.splitReachColumn()) {
            if (!newSwipe(prefs)) left--;
            right++;
        }
        return new float[]{b[1] / left, b[3] / right};
    }

    /**
     * 쿼티 모양 글자 줄·기호 자판 줄을 일반 자판처럼 만든 뒤 가운데에서 나눠 묶음 폭만큼 늘이거나 줄이는지
     * ({@link #splitNormal}: 분리 키보드, 또는 영어·두벌식·기호 자판의 자·모음 균형 배열).
     */
    private static boolean splitsRows(Prefs prefs) {
        return prefs != null && (prefs.splitView() || prefs.boardBalanced());
    }

    /**
     * 기능키 순서·유무 사용자화에서 정한 순서·표시 여부대로 맨 아래 줄을 만든다.
     * 기호 키·엔터 키는 1.5칸, 나머지는 1칸이고 (격자 정렬이면 {@link #gridKeys}), 스페이스바는 남는 폭을 모두 쓴다.
     * 스페이스바를 없앴으면 남은 키들이 같은 비율로 늘어나 줄을 채운다.
     *
     * @param emojiKey 지구본 자리에 이모지 키를 둔다 (기호 자판). 지구본 키를 없애면 이모지 키도 함께 없어진다.
     */
    private static Row spaceRow(int modeType, String modeLabel, Prefs prefs, boolean emojiKey) {
        return spaceRow(modeType, modeLabel, prefs, emojiKey, 0f, SPACE_ROW_UNITS);
    }

    private static boolean splitView(Prefs prefs) {
        return prefs != null && prefs.splitView();
    }

    /** 기호 자판(1·2쪽): 분리 키보드·자·모음 균형 배열이면 두 묶음의 윤곽선을 쿼티 자판처럼 맨 윗 글자 줄에 맞춘다. */
    private static KeyboardLayout symbolsLayout(int kind, List<Row> rows, Prefs prefs) {
        KeyboardLayout layout = new KeyboardLayout(kind, 10, rows);
        layout.staggerOutline = splitView(prefs) || (prefs != null && prefs.boardBalanced());
        return layout;
    }

    /**
     * 기호 자판의 맨 아래 줄 위쪽 줄들을 마무리한다. 분리 키보드에서는 숫자 줄을 포함한 모든 줄을 일반 자판과 같은 모양 그대로
     * 가운데에서 나눠 왼쪽·오른쪽 묶음에 놓는다 ({@link #splitNormal}). 자·모음 균형 배열도 같은 자리에서 나누되 맨 아래 줄은
     * 전체 폭을 쓰고, 두 묶음 사이의 빈틈은 누르면 가까운 키가 눌린다 (한글·영어 자판의 균형 배열과 같다).
     */
    private static void finishSymbols(List<Row> rows, String back, Prefs prefs) {
        if (splitView(prefs)) {
            for (int i = 0; i < rows.size(); i++) rows.set(i, splitNormal(rows.get(i), prefs));
            rows.add(blockSpaceRow(prefs, Key.TO_LETTERS, back, true));
        } else if (prefs != null && prefs.boardBalanced()) {
            // 숫자 줄을 켠 5줄 배열의 첫 줄(숫자 줄)은 한글·영어 자판의 균형 배열처럼 나누지 않고 전체 폭으로 둔다.
            for (int i = prefs.numberRow() ? 1 : 0; i < rows.size(); i++) rows.set(i, splitNormal(rows.get(i), prefs, false));
            rows.add(spaceRow(Key.TO_LETTERS, back, prefs, true));
        } else {
            rows.add(spaceRow(Key.TO_LETTERS, back, prefs, true));
        }
    }

    /**
     * 자·모음 균형 배열과 분리 키보드의 맨 아래 줄. 분리 키보드(가로 모드·폴더블 내부 화면)는 스페이스바가 둘로 나뉘어
     * 왼쪽·오른쪽 묶음에 하나씩 들어가고, 세로 모드의 균형 배열은 늘 전체 폭을 쓴다.
     */
    private static Row splitBottom(Prefs prefs) {
        if (splitView(prefs)) return blockSpaceRow(prefs, Key.TO_SYMBOLS, "?123", false);
        return spaceRow(Key.TO_SYMBOLS, "?123", prefs);
    }

    /**
     * 맨 아래 줄의 키들을 기능키 순서·유무 사용자화의 순서·표시 여부대로 keys에 담는다 (스페이스바 제외).
     * 기호 키·엔터 키는 1.5칸, 나머지는 1칸이다 (격자 정렬이면 {@link #gridKeys}의 폭).
     *
     * @return 스페이스바가 들어갈 자리 (keys 안의 번호). 스페이스바를 없앴으면 -1.
     */
    private static int bottomKeys(int modeType, String modeLabel, Prefs prefs, boolean emojiKey, List<Key> keys) {
        boolean periodComma = prefs == null || prefs.periodComma();
        float wideW = 1.5f, narrowW = 1f;
        String[] order = prefs == null ? BottomKeys.DEFAULT_ORDER : prefs.bottomKeyOrder();
        int spaceAt = -1, placed = 0;
        for (String id : order) {
            boolean shown = prefs == null ? BottomKeys.shownByDefault(id) : prefs.bottomKeyShown(id);
            if (!shown) continue;
            // 켤 수 있는 키는 MAX_SHOWN개까지다 (가져온 설정 등으로 더 켜져 있으면 순서상 앞의 키만 놓는다).
            if (placed++ >= BottomKeys.MAX_SHOWN) continue;
            Key k;
            switch (id) {
                case BottomKeys.MODE:
                    k = fn(modeType, modeLabel, wideW);
                    break;
                case BottomKeys.COMMA:
                    k = slotChar(",", prefs, popupFor(prefs, true, ",", COMMA_POPUP), narrowW);
                    break;
                case BottomKeys.GLOBE:
                    k = fn(emojiKey ? symbolGlobeType(prefs) : Key.LANGUAGE, "", narrowW);
                    break;
                case BottomKeys.PERIOD:
                    k = slotChar(".", prefs, popupFor(prefs, true, ".", periodPopup(periodComma)), narrowW);
                    break;
                case BottomKeys.ENTER:
                    k = fn(Key.ENTER, "", wideW);
                    break;
                case BottomKeys.EMOJI:
                    k = fn(Key.EMOJI_KEY, "", narrowW);
                    break;
                case BottomKeys.CLIPBOARD:
                    k = fn(Key.CLIPBOARD, "", narrowW);
                    break;
                case BottomKeys.CURSOR:
                    k = fn(Key.CURSOR_PAD, "", narrowW);
                    float joy = prefs == null ? 0f : BottomKeys.joystickRadius(prefs.cursorKeyMode());
                    if (joy > 0f) {
                        // 조이스틱 모드: 폭 없이 앞뒤 키 사이에 끼운다 (자판 뷰가 경계 위에 동그랗게 그린다).
                        k.weight = 0f;
                        k.joystick = true;
                        k.joystickRadius = joy;
                    }
                    break;
                case BottomKeys.VOICE:
                    k = fn(Key.VOICE, "", narrowW);
                    break;
                default:   // 스페이스바: 폭은 다른 키를 다 놓은 뒤에 정한다
                    spaceAt = keys.size();
                    continue;
            }
            keys.add(k);
        }
        if (prefs != null && prefs.gridLayout()) {
            // 격자 정렬: 스페이스바 왼쪽 키와 오른쪽 키에 각각의 격자 폭을 준다.
            // 스페이스바를 없앴으면 분리 키보드처럼 앞쪽 절반(홀수 개면 한 개 더)을 왼쪽으로 친다.
            float[] g = gridKeys(prefs);
            int cut = spaceAt >= 0 ? spaceAt : halfCut(keys);
            for (int i = 0; i < keys.size(); i++) {
                if (!keys.get(i).joystick) keys.get(i).weight = i < cut ? g[0] : g[1];
            }
        }
        return spaceAt;
    }

    /**
     * 스페이스바가 없는 맨 아래 줄을 두 쪽으로 나눌 자리: 앞쪽 절반(홀수 개면 한 개 더)의 키 다음.
     * 폭이 없는 조이스틱은 세지 않는다.
     */
    private static int halfCut(List<Key> keys) {
        int real = 0;
        for (Key k : keys) if (!k.joystick) real++;
        int want = (real + 1) / 2, seen = 0;
        for (int i = 0; i < keys.size(); i++) {
            if (seen == want) return i;
            if (!keys.get(i).joystick) seen++;
        }
        return keys.size();
    }

    /**
     * 기호 자판에서 언어 전환 키 자리에 놓을 키 종류 (기능키 순서·유무 사용자화의 '기호 자판에서는').
     * 기본은 이모지 키다. 바뀐 키는 동작·길게 누르기·밀기·진동 모두 그 키(맨 아래 줄에 더하는 이모지 키 등)와 같다.
     */
    private static int symbolGlobeType(Prefs prefs) {
        switch (prefs == null ? BottomKeys.EMOJI : prefs.symbolGlobeKey()) {
            case BottomKeys.CLIPBOARD: return Key.CLIPBOARD;
            case BottomKeys.CURSOR: return Key.CURSOR_PAD;
            case BottomKeys.VOICE: return Key.VOICE;
            case BottomKeys.GLOBE: return Key.LANGUAGE;
            default: return Key.EMOJI_KEY;
        }
    }

    private static Key spaceKey(float weight) {
        return new Key(Key.SPACE, "", " ", " ", null, null, weight);
    }

    /** from~to(칸 단위) 사이를 채우는 맨 아래 줄. 양옆은 빈틈으로 둔다. */
    private static Row spaceRow(int modeType, String modeLabel, Prefs prefs, boolean emojiKey, float from, float to) {
        float span = to - from;
        List<Key> keys = new ArrayList<>();
        int spaceAt = bottomKeys(modeType, modeLabel, prefs, emojiKey, keys);
        fillSpan(keys, span, spaceAt);
        if (from > 0.001f) keys.add(0, fn(Key.GAP, "", from));
        if (SPACE_ROW_UNITS - to > 0.001f) keys.add(fn(Key.GAP, "", SPACE_ROW_UNITS - to));
        return new Row(fnRowHeight(prefs), keys.toArray(new Key[0]));
    }

    /**
     * keys가 span 폭을 꼭 채우게 한다. spaceAt이 0 이상이면 그 자리에 남는 폭을 모두 가진 스페이스바를 넣고
     * (키들만으로 span보다 넓으면 같은 비율로 줄여 맞춘다), 스페이스바가 없으면 키들을 같은 비율로 늘려(줄여) 채운다.
     */
    private static void fillSpan(List<Key> keys, float span, int spaceAt) {
        float used = 0;
        for (Key k : keys) used += k.weight;
        if (spaceAt >= 0) {
            keys.add(spaceAt, spaceKey(Math.max(0f, span - used)));
            if (used > span && used > 0) {
                float scale = span / used;
                for (Key k : keys) if (k.type != Key.SPACE) k.weight *= scale;
            }
        } else if (used > 0 && used != span) {
            float scale = span / used;
            for (Key k : keys) k.weight *= scale;
        }
    }

    // ---------------------------------------------------------------- 분리 키보드 (가로 모드·폴더블 내부 화면)
    //
    // 자판을 왼쪽 묶음(자음, 숫자 1~5, 맨 아래 줄의 스페이스바 왼쪽 키와 왼쪽 스페이스바)과
    // 오른쪽 묶음(모음, 숫자 6~0, 오른쪽 스페이스바와 그 오른쪽 키)으로 나눈다. 묶음의 폭은 각각 자기 절반의
    // '자음 키 폭'%·'모음 키 폭'%이고(100%면 절반을 꽉 채운다), 절반 안에서 '가로 위치'에 따라 놓인다.
    // 묶음 안의 줄은 묶음 폭을 고르게 나눠 가지므로, 폭을 바꾸면 묶음 전체가 함께 줄고 는다.

    /** 분리 키보드의 두 묶음 {왼쪽 시작, 왼쪽 폭, 오른쪽 시작, 오른쪽 폭} (칸 단위, 줄 전체는 10칸). */
    private static float[] blocks(Prefs prefs) {
        return prefs.balancedExtents();
    }

    /**
     * keys를 width 폭의 묶음에 넣는다: 키 한 칸(weight 1)은 width / columns이고 키끼리의 폭 비율(예: 1.5칸 기능키)은 지킨다.
     * 다 들어가지 않으면 같은 비율로 줄인다. 키들이 차지한 폭을 돌려준다.
     */
    private static float fitBlock(List<Key> keys, float width, int columns) {
        float nominal = 0f;
        for (Key k : keys) nominal += k.weight;
        if (nominal <= 0f) return 0f;
        float unit = Math.min(width / columns, width / nominal);
        for (Key k : keys) k.weight *= unit;
        return nominal * unit;
    }

    /**
     * 분리 키보드 한글 자판·숫자 줄의 한 줄: left는 왼쪽 묶음(한 줄 leftColumns 칸), right는 오른쪽 묶음을 채운다.
     * 키가 묶음보다 적으면 묶음 가운데에 놓는다.
     */
    private static Row blockRow(List<Key> left, List<Key> right, float height, int leftColumns, int rightColumns,
                                Prefs prefs) {
        float[] b = blocks(prefs);
        float lw = fitBlock(left, b[1], leftColumns), rw = fitBlock(right, b[3], rightColumns);
        float ls = b[0] + (b[1] - lw) / 2f, rs = b[2] + (b[3] - rw) / 2f;
        return blockLine(left, ls, lw, right, rs, rw, height);
    }

    /**
     * 일반 자판의 한 줄(10칸 기준, 키 사이 빈 칸 포함)을 가운데에서 나눠 분리 키보드의 줄로 만든다.
     * 가운데(5칸)보다 왼쪽에 중심이 있는 키(가운데에 걸친 g·v·: 등 포함)는 왼쪽 묶음으로, 나머지는 오른쪽 묶음으로 가고,
     * 일반 자판에서의 위치와 폭을 묶음 폭의 비율(묶음 폭 / 5)만큼 줄이거나 늘려 그대로 옮긴다.
     * 그래서 묶음이 절반을 꽉 채우면(기본) 일반 자판과 키 하나하나의 자리가 똑같다.
     * 두 묶음의 폭이 달라 가운데에서 겹치면, 묶음 안의 남는 폭만큼 바깥쪽으로 옮기고 그래도 겹치면 같은 비율로 줄인다.
     */
    private static Row splitNormal(Row row, Prefs prefs) {
        return splitNormal(row, prefs, true);
    }

    /** dragMiddle: 두 묶음 사이를 분리 키보드처럼 누르지 않는 가운데 공간(밀어서 커서 이동)으로 둘지 (아니면 균형 배열의 빈틈). */
    private static Row splitNormal(Row row, Prefs prefs, boolean dragMiddle) {
        float total = 0f;
        for (Key k : row.keys) total += k.weight;
        float scale = total > SPACE_ROW_UNITS ? SPACE_ROW_UNITS / total : 1f;
        float x = (SPACE_ROW_UNITS - total * scale) / 2f;   // 일반 자판처럼 짧은 줄은 가운데에 놓는다
        List<Key> left = new ArrayList<>(), right = new ArrayList<>();
        float leftFrom = -1f, leftTo = 0f, rightFrom = -1f, rightTo = 0f;
        for (Key k : row.keys) {
            float w = k.weight * scale;
            if (x + w / 2f < BALANCED_HALF + 0.001f) {
                if (leftFrom < 0f) leftFrom = x;
                leftTo = x + w;
                left.add(k);
            } else {
                if (rightFrom < 0f) rightFrom = x;
                rightTo = x + w;
                right.add(k);
            }
            k.weight = w;
            x += w;
        }
        float[] b = blocks(prefs);
        float sL = b[1] / BALANCED_HALF, sR = b[3] / BALANCED_HALF;
        for (Key k : left) k.weight *= sL;
        for (Key k : right) k.weight *= sR;
        float ls = left.isEmpty() ? b[0] : b[0] + leftFrom * sL, lw = left.isEmpty() ? 0f : (leftTo - leftFrom) * sL;
        float rs = right.isEmpty() ? b[2] + b[3] : b[2] + (rightFrom - BALANCED_HALF) * sR;
        float rw = right.isEmpty() ? 0f : (rightTo - rightFrom) * sR;
        float overlap = ls + lw - rs;
        if (overlap > 0.0001f) {
            float d = Math.min(overlap, ls - b[0]);   // 왼쪽 키들을 묶음 안에서 왼쪽으로
            ls -= d;
            overlap -= d;
            d = Math.min(overlap, b[2] + b[3] - rs - rw);   // 오른쪽 키들을 묶음 안에서 오른쪽으로
            rs += d;
            overlap -= d;
            if (overlap > 0.0001f) {
                float end = rs + rw, f = (end - ls) / (lw + rw);
                for (Key k : left) k.weight *= f;
                for (Key k : right) k.weight *= f;
                lw *= f;
                rw *= f;
                rs = end - rw;
            }
        }
        return blockLine(left, ls, lw, right, rs, rw, row.height, dragMiddle);
    }

    /**
     * 왼쪽 키들(ls부터 lw 폭)과 오른쪽 키들(rs부터 rw 폭)을 잇고, 앞·가운데·뒤를 빈 자리로 채워 10칸 줄을 만든다.
     * 가운데 빈 자리는 눌러도 반응하지 않는다(SPACER). 양 바깥의 빈틈은 누르면 가까운 키가 눌린다(GAP).
     */
    private static Row blockLine(List<Key> left, float ls, float lw, List<Key> right, float rs, float rw, float height) {
        return blockLine(left, ls, lw, right, rs, rw, height, true);
    }

    /** dragMiddle이 false면 가운데 빈 자리도 양 바깥처럼 누르면 가까운 키가 눌리는 빈틈(GAP)이다 (자·모음 균형 배열). */
    private static Row blockLine(List<Key> left, float ls, float lw, List<Key> right, float rs, float rw, float height,
                                 boolean dragMiddle) {
        List<Key> keys = new ArrayList<>();
        if (ls > 0.001f) keys.add(fn(Key.GAP, "", ls));
        keys.addAll(left);
        if (rs - ls - lw > 0.001f) {
            Key middle = fn(dragMiddle ? Key.SPACER : Key.GAP, "", rs - ls - lw);
            middle.dragCursor = dragMiddle;
            keys.add(middle);
        }
        for (Key k : right) k.rightBlock = true;   // 묶음이 가운데를 넘어 옮겨 가도 오른쪽 묶음 키임을 알 수 있게
        keys.addAll(right);
        if (SPACE_ROW_UNITS - rs - rw > 0.001f) keys.add(fn(Key.GAP, "", SPACE_ROW_UNITS - rs - rw));
        return new Row(height, keys.toArray(new Key[0]));
    }

    /** 분리 키보드의 숫자 줄: 1~5는 왼쪽 묶음, 6~0은 오른쪽 묶음을 고르게 채운다. */
    private static Row splitNumberRow(Prefs prefs) {
        List<Key> left = new ArrayList<>(), right = new ArrayList<>();
        for (int i = 0; i < NUMBER_KEYS.length; i++) (i < 5 ? left : right).add(numberKey(NUMBER_KEYS[i], prefs));
        return blockRow(left, right, numberRowHeight(prefs), 5, 5, prefs);
    }

    /**
     * 분리 키보드의 맨 아래 줄. 스페이스바를 둘로 나눠, 하단 키 순서에서 스페이스바 왼쪽에 있는 키들과 왼쪽 스페이스바는
     * 왼쪽 묶음을, 오른쪽 스페이스바와 그 오른쪽 키들은 오른쪽 묶음을 채운다. 기능키 폭은 묶음 폭에 비례하고
     * (묶음이 절반을 꽉 채울 때 보통 폭, 격자 정렬이면 격자 폭), 스페이스바가 남는 폭을 모두 쓴다.
     * 스페이스바를 없앴으면 키들을 앞쪽 절반(홀수 개면 한 개 더)과 나머지로 나눠 각 묶음을 같은 비율로 채운다.
     * 기능키의 '묶음 좌우 따라가기'를 끄면 묶음의 자리·폭과 상관없이 두 절반을 꽉 채운다 (키보드 전체 폭, 기능키는 보통 폭).
     */
    private static Row blockSpaceRow(Prefs prefs, int modeType, String modeLabel, boolean emojiKey) {
        float[] b = prefs.fnFollowBlocks() ? blocks(prefs) : new float[]{0f, BALANCED_HALF, BALANCED_HALF, BALANCED_HALF};
        List<Key> keys = new ArrayList<>();
        int spaceAt = bottomKeys(modeType, modeLabel, prefs, emojiKey, keys);
        int cut = spaceAt >= 0 ? spaceAt : halfCut(keys);
        List<Key> left = new ArrayList<>(keys.subList(0, cut)), right = new ArrayList<>(keys.subList(cut, keys.size()));
        if (spaceAt >= 0 && prefs.splitSpaceJoin()) return joinedSpaceRow(left, right, b, prefs);
        scaleToBlocks(left, right, b, 1f, prefs);
        fillSpan(left, b[1], spaceAt >= 0 ? left.size() : -1);
        fillSpan(right, b[3], spaceAt >= 0 ? 0 : -1);
        dropEmptySpace(left);
        dropEmptySpace(right);
        return blockLine(left, b[0], width(left), right, b[2], width(right), fnRowHeight(prefs));
    }

    /**
     * 스페이스바를 이은 맨 아래 줄: 왼쪽 키들은 왼쪽 묶음의 왼쪽 끝에, 오른쪽 키들은 오른쪽 묶음의 오른쪽 끝에 놓고
     * 그 사이를 가운데를 가로지르는 스페이스바 하나가 채운다. 기능키 폭은 묶음 폭에 비례하고 '하단 기능키 폭'만큼 늘이거나 줄인다
     * (격자 정렬이면 격자 폭). 키들만으로 줄보다 넓어지면 같은 비율로 줄인다.
     */
    private static Row joinedSpaceRow(List<Key> left, List<Key> right, float[] b, Prefs prefs) {
        scaleToBlocks(left, right, b, prefs.splitFnWidth() / 100f, prefs);
        float span = b[2] + b[3] - b[0], lw = width(left), rw = width(right);
        if (lw + rw > span) {
            float f = span / (lw + rw);
            for (Key k : left) k.weight *= f;
            for (Key k : right) k.weight *= f;
            lw *= f;
            rw *= f;
        }
        float space = Math.max(0f, span - lw - rw);
        left.add(spaceKey(space));
        return blockLine(left, b[0], lw + space, right, b[0] + lw + space, rw, fnRowHeight(prefs));
    }

    /**
     * 분리 키보드 맨 아래 줄의 기능키 폭을 묶음 폭에 비례하게(묶음이 절반을 꽉 채울 때 보통 폭) 하고 factor만큼 더 늘이거나 줄인다.
     * 격자 정렬이면 기능키가 이미 실제 폭({@link #gridKeys})이라 그대로 둔다.
     */
    private static void scaleToBlocks(List<Key> left, List<Key> right, float[] b, float factor, Prefs prefs) {
        if (prefs.gridLayout()) return;
        for (Key k : left) k.weight *= b[1] / BALANCED_HALF * factor;
        for (Key k : right) k.weight *= b[3] / BALANCED_HALF * factor;
    }

    /** 폭이 거의 없는 스페이스바는 빼 둔다 (기능키만으로 묶음이 찬 경우). */
    private static void dropEmptySpace(List<Key> keys) {
        for (int i = keys.size() - 1; i >= 0; i--) {
            if (keys.get(i).type == Key.SPACE && keys.get(i).weight < 0.01f) keys.remove(i);
        }
    }

    private static float width(List<Key> keys) {
        float w = 0f;
        for (Key k : keys) w += k.weight;
        return w;
    }

    private static Key customSwipes(Key k, Prefs prefs, boolean korean) {
        applyCustomSwipes(k, prefs, korean, k.slot());
        return k;
    }

    /** 키에 쓰는 글자: 하단 쉼표·온점 키를 다른 글자로 바꿨으면 그 글자 (설정에는 원래 자리 이름 slot으로 저장된다). */
    public static String displayLabel(Prefs prefs, String slot) {
        return prefs == null ? slot : prefs.keyChar(slot);
    }

    /** 하단 쉼표(",")·온점(".") 자리의 키. 사용자가 다른 글자로 바꿨으면 그 글자를 입력한다. */
    private static Key slotChar(String slot, Prefs prefs, String[] popup, float weight) {
        String c = displayLabel(prefs, slot);
        Key k = fnChar(c, popup, weight);
        k.slot = slot;
        return customSwipes(k, prefs, true);
    }

    private static Key ch(String label, String[] popup) {
        return new Key(Key.CHAR, label, label, label, null, popup, 1f);
    }

    /** 글자를 입력하지만 기능키 색으로 그리는 키 (쉼표, 마침표). */
    private static Key fnChar(String label, String[] popup) {
        return fnChar(label, popup, 1f);
    }

    private static Key fnChar(String label, String[] popup, float weight) {
        Key k = new Key(Key.CHAR, label, label, label, null, popup, weight);
        k.grayStyle = true;
        return k;
    }

    private static Key fn(int type, String label, float weight) {
        return new Key(type, label, null, null, null, null, weight);
    }
}
