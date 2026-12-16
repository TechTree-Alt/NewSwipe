package com.alternative_studios.newswipe.hangul;

/**
 * 세벌 그어 쓰기 자판의 배치: 맨 윗줄은 초성, 가운데 줄은 모음, 맨 아랫줄은 받침.
 *
 * <p>글자 하나를 위에서 아래로 긋는다 (초성 → 모음 → 받침), 다음 글자는 다시 윗줄에서 시작한다. 그래서 그은 자취가 글자마다
 * 위아래로 출렁이고, 받침과 다음 글자의 초성이 다른 줄이라 '안녕'의 ㄴㄴ도 두 키로 지난다.
 *
 * <p>키 하나가 여러 자모를 맡는다 ({@link #variants}): ㅂ(ㅃㅍ), ㅈ(ㅉㅊ), ㄷ(ㄸㅌ), ㄱ(ㄲㅋ), ㅅ(ㅆ), ㅇ(ㅎ),
 * ㅏ(ㅑ), ㅓ(ㅕ), ㅗ(ㅛ), ㅜ(ㅠ), ㅐ(ㅒ), ㅔ(ㅖ). 그어 쓸 때는 사전이 고르고 (묶어서 키 차례가 똑같아지는 단어는 빈도로 1.5%뿐),
 * 탭할 때는 키를 좌우로 밀어 넣는다. 겹모음(ㅘ = ㅗ ㅏ)·겹받침(ㄺ = ㄹ ㄱ)은 같은 줄의 두 키를 차례로 지난다.
 * 받침 줄은 언제나 초성 줄과 같은 차례다 (같은 자음은 같은 열): 따로 맞추면 그을 길이가 5%쯤 짧지만 두 줄을 따로 외워야 한다.
 *
 * <p>줄 안의 차례는 셋 중에서 고른다 ({@link #ORDERS}). 견준 값은 dict/eval/GlideEval로 쟀다 (docs/sebeol-glide.md).
 * <ul>
 *   <li>{@link #ORDER_KEYBOARD} 자판 자리 (기본): 단모음 자판의 열을 왼쪽부터, 열 안은 위에서 아래로 읽은 차례
 *       (ㅂ/ㅁ, ㅈ/ㄴ, ㄷ/ㅇ, ㄱ/ㄹ, ㅅ · ㅗ/ㅓ/ㅜ, ㅐ/ㅏ/ㅡ, ㅔ/ㅣ). 자음은 두벌식과도 열이 같아 손이 아는 좌우 자리가
 *       그대로다. 가장 짧은 차례보다 그을 길이가 13%, 긋는 시간이 4% 길고, 인식률은 1%p 안쪽으로 비슷하다.</li>
 *   <li>{@link #ORDER_SHORTEST} 가장 짧게: 사전 단어의 빈도로 센 자모 잇기의 거리 합을 줄이고, 한 자모만 달라 다른 말이
 *       되는 짝(받침 ㄴ/ㄹ, 모음 ㅏ/ㅔ, ㅏ/ㅗ, 초성 ㄷ/ㅇ, ㄱ/ㅈ ...)은 이웃하지 않게 놓은 뒤 (모의 담금질), 실제 인식기로
 *       흉내 낸 자취를 인식시키며 이웃 키를 바꿔 보는 국소 탐색으로 다듬었다. 흔한 초성 ㅇ이 가운데, 흔한 받침 ㄴ·ㄹ이 그 양옆,
 *       흔한 모음 ㅏ·ㅣ·ㅓ가 ㅇ 아래 가운데다. 외울 것이 가장 많다.</li>
 *   <li>{@link #ORDER_ALPHABET} 가나다: 자음·모음을 사전 차례로 놓아 외울 것이 없다. 그을 길이 31%, 긋는 시간 9% 길고,
 *       서둘러 그을 때 인식률이 몇 %p 낮다.</li>
 * </ul>
 */
public final class Sebeol {
    /** 키 차례: 자판 자리 (단모음·두벌식의 좌우 자리를 따름, 기본). */
    public static final String ORDER_KEYBOARD = "keyboard";
    /** 키 차례: 가장 짧게 (그을 길이를 줄이도록 찾은 차례). */
    public static final String ORDER_SHORTEST = "shortest";
    /** 키 차례: 가나다. */
    public static final String ORDER_ALPHABET = "alphabet";
    /** 고를 수 있는 키 차례 (설정 화면의 차례). 첫째가 기본값이다. */
    public static final String[] ORDERS = {ORDER_KEYBOARD, ORDER_SHORTEST, ORDER_ALPHABET};
    /** {@link #ORDERS}마다 초성 줄 9개 (받침 줄도 같다). */
    private static final String[] ORDER_INITIALS = {"ㅂㅁㅈㄴㄷㅇㄱㄹㅅ", "ㄷㅂㄱㄴㅇㄹㅅㅈㅁ", "ㄱㄴㄷㄹㅁㅂㅅㅇㅈ"};
    /** {@link #ORDERS}마다 모음 줄 8개 (오른쪽 끝에 ⌫). */
    private static final String[] ORDER_VOWELS = {"ㅗㅓㅜㅐㅏㅡㅔㅣ", "ㅔㅗㅡㅏㅣㅓㅐㅜ", "ㅏㅓㅗㅜㅡㅣㅐㅔ"};

    /** 한 줄의 칸 수. */
    public static final int COLUMNS = 9;

    // ---------------------------------------------------------------- 세 묶음 (왼→오) 배열
    //
    // 세 줄 배열을 90도 돌린 모양: 3줄 × 8칸에 왼쪽 3칸은 초성, 가운데 2칸은 모음, 오른쪽 3칸은 받침이다. 글자마다 왼쪽에서
    // 오른쪽으로 긋는다 (초성 → 모음 → 받침). 모음은 ㅏㅓㅗㅜㅡㅣ 여섯뿐이라 ㅐ = ㅏ ㅣ, ㅔ = ㅓ ㅣ로 두 키를 지나고 (탭도 같다,
    // HangulComposer#setVowelIJoin), ⌫는 맨 아래 줄 스페이스바 오른쪽에 둔다. 단모음·두벌식처럼 자음이 왼쪽에 모여 있다.

    /**
     * 키 모양: 두 묶음 (기본). 초성·받침을 한 자음 묶음(3×3, 키 차례를 따른다)으로 합치고, 모음은 단모음 자판 그대로
     * (ㅗㅐㅔ / ㅓㅏㅣ / ㅜㅡ⌫) 둔 6열 배열. 자음이 초성인지 받침인지는 두벌식처럼 오토마타가 가르고, 그어 쓰기도 보통 자판처럼 긋는다.
     */
    public static final String SHAPE_MERGED = "merged";
    /** 키 모양: 세 줄 (위→아래로 긋는다). */
    public static final String SHAPE_ROWS = "rows";
    /** 키 모양: 세 묶음 (왼→오로 긋는다). */
    public static final String SHAPE_BLOCKS = "blocks";
    /** 세 묶음 배열의 칸 수. */
    public static final int BLOCK_COLUMNS = 8;
    /** 세 묶음 배열에서 묶음마다 첫 칸과 폭: 초성 0~2칸, 모음 3~4칸, 받침 5~7칸. */
    public static final int[] BLOCK_START = {0, 3, 5}, BLOCK_WIDTH = {3, 2, 3};
    /**
     * {@link #ORDERS}마다 세 묶음 배열의 초성 묶음 (3×3, 줄 차례로 적음, 받침 묶음도 같다).
     * 자판 자리: 단모음 자판 왼쪽 세 열(ㅂㅈㄷ / ㅁㄴㅇ) 그대로에 남은 ㄱㄹㅅ을 아래 줄에.
     * 가장 짧게: 그을 길이·헷갈림을 줄이도록 찾은 차례. 가나다: 사전 차례.
     */
    private static final String[] BLOCK_INITIALS = {"ㅂㅈㄷㅁㄴㅇㄱㄹㅅ", "ㅅㄹㄱㅂㅁㅇㄴㄷㅈ", "ㄱㄴㄷㄹㅁㅂㅅㅇㅈ"};
    /**
     * {@link #ORDERS}마다 세 묶음 배열의 모음 묶음 (3줄 × 2칸, 줄 차례로 적음).
     * 자판 자리: 단모음 자판의 모음 두 열(ㅗ/ㅓ/ㅜ, ㅣ자리/ㅏ/ㅡ)을 좌우만 바꿔 ㅗㅓㅜ 열이 받침 쪽에 오게 했다
     * (단모음 그대로 놓은 것보다 서둘러 그을 때 바로 맞음이 1~3%p 높다).
     */
    private static final String[] BLOCK_VOWELS = {"ㅣㅗㅏㅓㅡㅜ", "ㅓㅗㅣㅡㅏㅜ", "ㅏㅓㅗㅜㅡㅣ"};

    /** 고를 수 있는 키 모양 (설정 화면의 차례). 첫째가 기본값이다. */
    public static final String[] SHAPES = {SHAPE_MERGED, SHAPE_ROWS, SHAPE_BLOCKS};

    /** 키 모양 값 정리: 모르는 값(null 포함)은 두 묶음. */
    public static String shape(String shape) {
        return SHAPE_BLOCKS.equals(shape) || SHAPE_ROWS.equals(shape) ? shape : SHAPE_MERGED;
    }

    /** 두 묶음 배열의 칸 수: 자음 3 + 모음 3. */
    public static final int MERGED_COLUMNS = 6;
    /** 두 묶음 배열의 모음 묶음: 단모음 자판의 모음 자리 그대로 (셋째 줄 끝은 ⌫). */
    public static final String[] MERGED_VOWELS = {"ㅗㅐㅔ", "ㅓㅏㅣ", "ㅜㅡ"};

    /** 키 차례 order의 두 묶음 배열을 화면의 줄로: 줄마다 자음 3과 모음 (3, 3, 2). */
    public static String[] mergedRows(String order) {
        String c = blockInitials(order);
        String[] rows = new String[3];
        for (int r = 0; r < 3; r++) rows[r] = c.substring(r * 3, r * 3 + 3) + MERGED_VOWELS[r];
        return rows;
    }

    /** 키 차례 order의 세 묶음 배열 초성 묶음 9자 (줄 차례). 받침 묶음도 같다. */
    public static String blockInitials(String order) {
        return BLOCK_INITIALS[orderIndex(order)];
    }

    /** 키 차례 order의 세 묶음 배열 모음 묶음 6자 (줄 차례). */
    public static String blockVowels(String order) {
        return BLOCK_VOWELS[orderIndex(order)];
    }

    /**
     * 키 차례 order의 세 묶음 배열을 화면의 줄로: 줄마다 8칸 (초성 3, 모음 2, 받침 3).
     */
    public static String[] blockRows(String order) {
        String c = blockInitials(order), v = blockVowels(order);
        String[] rows = new String[3];
        for (int r = 0; r < 3; r++) rows[r] = c.substring(r * 3, r * 3 + 3) + v.substring(r * 2, r * 2 + 2) + c.substring(r * 3, r * 3 + 3);
        return rows;
    }

    /** 키가 함께 맡는 자모: 키를 밀어 넣는 글자 (그어 쓸 때는 사전이 고른다). 앞 글자열의 i번째 키가 뒤 배열의 i번째 묶음을 맡는다. */
    private static final String VARIANT_KEYS = "ㅂㅈㄷㄱㅅㅇㅏㅓㅗㅜㅐㅔ";
    private static final String[] VARIANTS = {"ㅃㅍ", "ㅉㅊ", "ㄸㅌ", "ㄲㅋ", "ㅆ", "ㅎ", "ㅑ", "ㅕ", "ㅛ", "ㅠ", "ㅒ", "ㅖ"};

    private Sebeol() {
    }

    /** 키 차례의 번호 ({@link #ORDERS} 안). 모르는 값(null 포함)은 기본값 0. */
    public static int orderIndex(String order) {
        for (int i = 0; i < ORDERS.length; i++) if (ORDERS[i].equals(order)) return i;
        return 0;
    }

    /** 키 차례 order의 초성 줄 (받침 줄도 같다). */
    public static String initials(String order) {
        return ORDER_INITIALS[orderIndex(order)];
    }

    /** 키 차례 order의 모음 줄. */
    public static String vowels(String order) {
        return ORDER_VOWELS[orderIndex(order)];
    }

    /** 키 차례 order의 세 줄: 초성, 모음, 받침 (평가 도구·시험이 쓴다). */
    public static String[] rows(String order) {
        return new String[]{initials(order), vowels(order), initials(order)};
    }

    /** 키 key가 함께 맡는 자모 (ㅂ → "ㅃㅍ", ㅇ → "ㅎ", ㅏ → "ㅑ"). 없으면 빈 문자열. */
    public static String variants(char key) {
        int i = VARIANT_KEYS.indexOf(key);
        return i < 0 ? "" : VARIANTS[i];
    }

    /** 줄 글자열을 키 이름 배열로. */
    public static String[] row(String s) {
        String[] out = new String[s.length()];
        for (int i = 0; i < out.length; i++) out[i] = String.valueOf(s.charAt(i));
        return out;
    }
}
