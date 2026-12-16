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
 *
 * <p>줄 안의 차례는 dict/eval/GlideEval로 정했다 (docs/sebeol-glide.md):
 * <ul>
 *   <li>사전 단어의 빈도로 센 자모 잇기(초성→모음, 모음→받침, 받침→다음 초성 ...)의 거리 합을 줄이고, 한 자모만 달라 다른 말이
 *       되는 짝(받침 ㄴ/ㄹ: 안/알, 모음 ㅏ/ㅔ, ㅏ/ㅗ, 초성 ㄷ/ㅇ, ㄱ/ㅈ ...)은 이웃하지 않게 놓았다 (모의 담금질).</li>
 *   <li>그 배치에서 실제 인식기로 흉내 낸 자취를 인식시키며 이웃 키를 바꿔 보는 국소 탐색으로 다듬었다.</li>
 *   <li>가장 흔한 초성 ㅇ(ㅎ 포함 36%)이 가운데, 흔한 받침 ㄴ·ㄹ(합쳐 47%)이 그 양옆이다. 흔한 모음 ㅏ·ㅣ·ㅓ가 ㅇ 아래 가운데다.</li>
 *   <li>받침 줄은 초성 줄과 같은 차례다 (같은 자음은 같은 열): 따로 맞추면 그을 길이가 5%쯤 짧지만 두 줄을 따로 외워야 한다.</li>
 * </ul>
 */
public final class Sebeol {
    /** 맨 윗줄: 초성 9개. */
    public static final String INITIALS = "ㄷㅂㄱㄴㅇㄹㅅㅈㅁ";
    /** 가운데 줄: 모음 8개 (오른쪽 끝에 ⌫). */
    public static final String VOWELS = "ㅔㅗㅡㅏㅣㅓㅐㅜ";
    /** 맨 아랫줄: 받침 9개 (초성 줄과 같은 차례). */
    public static final String FINALS = INITIALS;
    /** 한 줄의 칸 수. */
    public static final int COLUMNS = 9;
    /** 세 줄 (평가 도구·시험이 쓴다). */
    public static final String[] ROWS = {INITIALS, VOWELS, FINALS};

    /** 키가 함께 맡는 자모: 키를 밀어 넣는 글자 (그어 쓸 때는 사전이 고른다). 앞 글자열의 i번째 키가 뒤 배열의 i번째 묶음을 맡는다. */
    private static final String VARIANT_KEYS = "ㅂㅈㄷㄱㅅㅇㅏㅓㅗㅜㅐㅔ";
    private static final String[] VARIANTS = {"ㅃㅍ", "ㅉㅊ", "ㄸㅌ", "ㄲㅋ", "ㅆ", "ㅎ", "ㅑ", "ㅕ", "ㅛ", "ㅠ", "ㅒ", "ㅖ"};

    private Sebeol() {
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
