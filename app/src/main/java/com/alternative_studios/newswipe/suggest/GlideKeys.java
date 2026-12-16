package com.alternative_studios.newswipe.suggest;

import java.util.Arrays;

/**
 * 밀어 쓰기(키 위를 그어 단어 입력)에 쓰는 자판 모양: 글자마다 그 글자를 넣는 키의 가운데 자리.
 * 자리는 키 단위다 (x는 키 폭, y는 키 높이로 나눈 값). 사람의 손 떨림이 키 크기에 비례하므로 이렇게 재면 가로·세로를 같은 잣대로 본다.
 *
 * <p>단어를 그을 때 지나가는 키의 차례({@link #keys})로 바꾼다.
 * <ul>
 *   <li>영어는 a~z만 본다 (아포스트로피 등은 건너뛴다).</li>
 *   <li>한글은 음절을 자모로 풀고, 겹모음·겹받침은 늘 두 자모로 나눈다 (ㅘ → ㅗ ㅏ, ㄺ → ㄹ ㄱ):
 *       키 위를 긋는 사람은 그 두 키를 차례로 지나간다. 밀기로 넣는 겹받침 자판이어도 마찬가지다.</li>
 *   <li>된소리·거센소리·ㅑ계 모음처럼 키에 따로 없는 자모는 그것을 밀거나 Shift로 넣는 키의 자리로 본다
 *       ({@link Builder#addKey}의 variants, 없으면 기본 짝 ㄲ→ㄱ, ㅋ→ㄱ, ㅑ→ㅏ ...). 어느 것인지는 사전이 고른다.</li>
 *   <li>같은 키가 잇달아 나오면(안녕의 ㄴㄴ, ㄱ과 ㄲ) 한 번만 지나간다.</li>
 *   <li>받침 키가 따로 있는 자판(세벌 그어 쓰기: 초성 줄·모음 줄·받침 줄)에서는 받침 자모를 받침 키로 본다
 *       ({@link Builder#addKey(float, float, String[], String[], boolean)}). 낱자(ㅋㅋ)는 초성 키로 본다.</li>
 * </ul>
 */
public final class GlideKeys {
    /** 키 가운데 자리 (키 단위). */
    final float[] x, y;
    final int count;
    /** 글자 → 키 번호 (-1: 없음). 'a'..'z', 호환 자모 ㄱ(0x3131)..ㅣ(0x3163). */
    private final int[] latin, jamo;
    /** 받침 자모 → 받침 키 번호 (받침 키가 따로 없는 자판은 null: 받침도 jamo로 본다). */
    private final int[] fin;
    /**
     * 자모가 키에 적힌 글자가 아니라 그 키를 밀어 넣는 글자인지 (ㅋ·ㄲ이 ㄱ 키를, ㅕ가 ㅓ 키를 지난다). fold는 jamo, finFold는 fin에
     * 맞춘다 (fin이 null이면 null). 자취로는 접은 글자와 키의 글자를 가를 수 없어 인식기가 빈도와 함께 본다.
     */
    private final boolean[] fold, finFold;
    private final char[][] jungParts;
    /** ㅐ·ㅔ를 두 키(ㅏ ㅣ, ㅓ ㅣ)로 지나는 자판인지 (그어 쓰기의 세 묶음 배열). */
    private final boolean composedAeE;
    /** 줄 수 (평가·그리기에 쓴다). */
    public final float width, height;

    private GlideKeys(float[] x, float[] y, int count, int[] latin, int[] jamo, int[] fin, boolean[] fold, boolean[] finFold) {
        this.x = x;
        this.y = y;
        this.count = count;
        this.latin = latin;
        this.jamo = jamo;
        this.fin = fin;
        this.fold = fold;
        this.finFold = finFold;
        // ㅐ·ㅔ 키가 없는 자판 (그어 쓰기의 세 묶음 배열): ㅐ = ㅏ ㅣ, ㅔ = ㅓ ㅣ로 두 키를 지난다
        char[][] jp = JUNG_PARTS.clone();
        if (jamo['ㅐ' - JAMO_BASE] < 0 && jamo['ㅏ' - JAMO_BASE] >= 0 && jamo['ㅣ' - JAMO_BASE] >= 0) {
            String[] alt = {"ㅐ:ㅏㅣ", "ㅒ:ㅑㅣ", "ㅔ:ㅓㅣ", "ㅖ:ㅕㅣ", "ㅙ:ㅗㅏㅣ", "ㅞ:ㅜㅓㅣ"};
            for (String a : alt) jp[JUNG.indexOf(a.charAt(0))] = a.substring(2).toCharArray();
        }
        jungParts = jp;
        composedAeE = jp[JUNG.indexOf('ㅐ')].length == 2;
        float w = 0, h = 0;
        for (int i = 0; i < count; i++) {
            w = Math.max(w, x[i] + 0.5f);
            h = Math.max(h, y[i] + 0.5f);
        }
        width = w;
        height = h;
    }

    /** ㅐ·ㅔ 키가 없어 ㅏ ㅣ, ㅓ ㅣ 두 키로 지나는 자판인지 (그어 쓰기의 세 묶음 배열). */
    public boolean composedAeE() {
        return composedAeE;
    }

    public int size() {
        return count;
    }

    /** 같은 자판인지 (키 자리와 글자 → 키가 같다). 자판을 다시 그려 새로 만든 글자 자리도 같으면 색인을 그대로 쓴다. */
    public boolean sameAs(GlideKeys o) {
        if (o == this) return true;
        if (o == null || o.count != count || !Arrays.equals(o.latin, latin) || !Arrays.equals(o.jamo, jamo)
                || !Arrays.equals(o.fin, fin) || !Arrays.equals(o.fold, fold) || !Arrays.equals(o.finFold, finFold)) return false;
        for (int i = 0; i < count; i++) {
            if (Math.abs(o.x[i] - x[i]) > 1e-3f || Math.abs(o.y[i] - y[i]) > 1e-3f) return false;
        }
        return true;
    }

    public float keyX(int k) {
        return x[k];
    }

    public float keyY(int k) {
        return y[k];
    }

    private static final int JAMO_BASE = 0x3131, JAMO_END = 0x3164;

    /** 글자 c를 넣는 키 번호. 없으면 -1. 대문자는 소문자로 본다. */
    public int key(char c) {
        if (c >= 'A' && c <= 'Z') c = (char) (c + 32);
        if (c >= 'a' && c <= 'z') return latin[c - 'a'];
        if (c >= JAMO_BASE && c < JAMO_END) return jamo[c - JAMO_BASE];
        return -1;
    }

    /** 받침 자모 c(홑자모)를 넣는 키 번호: 받침 키가 따로 있으면 그 키, 없으면 {@link #key}와 같다. */
    public int finalKey(char c) {
        if (fin != null && c >= JAMO_BASE && c < JAMO_END && fin[c - JAMO_BASE] >= 0) return fin[c - JAMO_BASE];
        return key(c);
    }

    /** 받침 키가 따로 있는 자판인지 (세벌 그어 쓰기). */
    public boolean hasFinalKeys() {
        return fin != null;
    }

    /** 건너뛰는 글자 (영어의 아포스트로피·붙임표). */
    private static boolean skipped(char c) {
        return c == '\'' || c == '’' || c == '-';
    }

    // ---------------------------------------------------------------- 한글

    static final String CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
    static final String JUNG = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
    static final String JONG = "\0ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";
    /** 겹모음·겹받침을 두 자모로 (첫째, 둘째). 홑자모는 둘째가 0. */
    private static final char[][] JUNG_PARTS = new char[21][], JONG_PARTS = new char[28][];

    static {
        String[] jung = {"ㅏ", "ㅐ", "ㅑ", "ㅒ", "ㅓ", "ㅔ", "ㅕ", "ㅖ", "ㅗ", "ㅗㅏ", "ㅗㅐ", "ㅗㅣ", "ㅛ", "ㅜ", "ㅜㅓ", "ㅜㅔ",
                "ㅜㅣ", "ㅠ", "ㅡ", "ㅡㅣ", "ㅣ"};
        String[] jong = {"", "ㄱ", "ㄲ", "ㄱㅅ", "ㄴ", "ㄴㅈ", "ㄴㅎ", "ㄷ", "ㄹ", "ㄹㄱ", "ㄹㅁ", "ㄹㅂ", "ㄹㅅ", "ㄹㅌ", "ㄹㅍ",
                "ㄹㅎ", "ㅁ", "ㅂ", "ㅂㅅ", "ㅅ", "ㅆ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ"};
        for (int i = 0; i < 21; i++) JUNG_PARTS[i] = jung[i].toCharArray();
        for (int i = 0; i < 28; i++) JONG_PARTS[i] = jong[i].toCharArray();
    }

    /** 호환 자모 하나를 키로 넣는 홑자모로 푼다 (ㅘ → ㅗㅏ). 홑자모면 그대로. */
    static char[] parts(char c) {
        int v = JUNG.indexOf(c);
        if (v >= 0) return JUNG_PARTS[v];
        int t = JONG.indexOf(c);
        if (t > 0) return JONG_PARTS[t];
        return new char[]{c};
    }

    /** 한글 음절이면 첫 자모의 키, 아니면 글자의 키. */
    int firstKey(char c) {
        if (c >= 0xAC00 && c <= 0xD7A3) return jamo[CHO.charAt((c - 0xAC00) / 588) - JAMO_BASE];
        return key(c);
    }

    /** 한글 음절이면 마지막 자모(받침의 끝 자모, 받침이 없으면 모음의 끝 자모)의 키, 아니면 글자의 키. */
    int lastKey(char c) {
        if (c >= 0xAC00 && c <= 0xD7A3) {
            int s = c - 0xAC00, t = s % 28;
            if (t != 0) return finalKey(JONG_PARTS[t][JONG_PARTS[t].length - 1]);
            char[] p = jungParts[(s / 28) % 21];
            return jamo[p[p.length - 1] - JAMO_BASE];
        }
        return key(c);
    }

    /**
     * 단어를 그을 때 지나가는 키의 차례를 out에 쓰고 그 수를 돌려준다. 넣을 수 없는 글자가 있으면 -1.
     * 같은 키가 잇달아 나오면 하나로 줄인다. out이 모자라면 -1.
     */
    public int keys(CharSequence word, int[] out) {
        int n = 0;
        for (int i = 0; i < word.length(); i++) {
            n = append(word.charAt(i), out, n);
            if (n < 0) return -1;
        }
        return n;
    }

    /** 사전의 글자 배열 src[from..to)를 키 차례로 ({@link #keys}와 같다, 글자열을 만들지 않는다). */
    int keys(WordDictionary d, int i, int[] out) {
        int n = 0;
        for (int k = d.start(i), e = d.end(i); k < e; k++) {
            n = append(d.at(k), out, n);
            if (n < 0) return -1;
        }
        return n;
    }

    private int append(char c, int[] out, int n) {
        if (c >= 0xAC00 && c <= 0xD7A3) {
            int s = c - 0xAC00;
            n = push(jamo[CHO.charAt(s / 588) - JAMO_BASE], out, n);
            for (char p : jungParts[(s / 28) % 21]) n = push(jamo[p - JAMO_BASE], out, n);
            int t = s % 28;
            if (t != 0) for (char p : JONG_PARTS[t]) n = push(finalKey(p), out, n);
            return n;
        }
        if (c >= JAMO_BASE && c < JAMO_END) {
            for (char p : parts(c)) n = push(jamo[p - JAMO_BASE], out, n);
            return n;
        }
        if (skipped(c)) return n;
        return push(key(c), out, n);
    }

    /**
     * 단어를 그을 때 접은 글자(키를 밀어 넣는 글자: 된소리·거센소리·ㅎ·ㅑ계 모음 등)를 몇 번 지나는지. 키에 적힌 글자만으로 된
     * 말은 0. 한글 음절이 아닌 글자는 세지 않는다.
     */
    public int folds(CharSequence word) {
        int n = 0;
        for (int i = 0; i < word.length(); i++) n += folds(word.charAt(i));
        return n;
    }

    /** 사전 단어 i의 {@link #folds(CharSequence)}. */
    int folds(WordDictionary d, int i) {
        int n = 0;
        for (int k = d.start(i), e = d.end(i); k < e; k++) n += folds(d.at(k));
        return n;
    }

    private int folds(char c) {
        if (c < 0xAC00 || c > 0xD7A3) return 0;
        int s = c - 0xAC00, n = 0;
        if (fold[CHO.charAt(s / 588) - JAMO_BASE]) n++;
        for (char p : jungParts[(s / 28) % 21]) if (fold[p - JAMO_BASE]) n++;
        int t = s % 28;
        if (t != 0) {
            for (char p : JONG_PARTS[t]) {
                int i = p - JAMO_BASE;
                if (finFold != null && fin[i] >= 0 ? finFold[i] : fold[i]) n++;
            }
        }
        return n;
    }

    private static int push(int k, int[] out, int n) {
        if (n < 0 || k < 0 || n >= out.length) return -1;
        if (n > 0 && out[n - 1] == k) return n;
        out[n++] = k;
        return n;
    }

    /** 키 위를 그어 넣을 수 있는 글자로만 된 단어인지. */
    public boolean typeable(CharSequence word) {
        int[] buf = new int[word.length() * 5 + 1];
        return keys(word, buf) > 0;
    }

    // ---------------------------------------------------------------- 만들기

    /** 키에 따로 없는 자모 → 그 자모를 넣는 기본 키의 자모 (된소리·거센소리·ㅑ계 모음). */
    private static final String VARIANT = "ㄲㄸㅃㅆㅉㅋㅌㅊㅍㅑㅕㅛㅠㅒㅖ", VARIANT_BASE = "ㄱㄷㅂㅅㅈㄱㄷㅈㅂㅏㅓㅗㅜㅐㅔ";

    public static final class Builder {
        private float[] x = new float[48], y = new float[48];
        private int count;
        private final int[] latin = new int[26], jamo = new int[JAMO_END - JAMO_BASE];
        /** 글자가 키를 탭해 넣는 글자인지 (밀기·Shift로 넣는 글자보다 먼저다). */
        private final boolean[] latinTap = new boolean[26], jamoTap = new boolean[JAMO_END - JAMO_BASE];
        /** 받침 키의 자모 (받침 키를 하나라도 더하면 쓴다). */
        private final int[] fin = new int[JAMO_END - JAMO_BASE];
        private final boolean[] finTap = new boolean[JAMO_END - JAMO_BASE];
        private boolean hasFinal;

        public Builder() {
            Arrays.fill(latin, -1);
            Arrays.fill(jamo, -1);
            Arrays.fill(fin, -1);
        }

        /**
         * 키 하나를 더한다. outputs = 탭으로 넣는 글자, variants = 그 키를 밀거나 Shift를 눌러 넣는 글자 (없으면 null).
         * 겹모음·겹받침, 두 글자 넘는 문자열은 무시한다.
         */
        public Builder addKey(float cx, float cy, String[] outputs, String[] variants) {
            return addKey(cx, cy, outputs, variants, false);
        }

        /**
         * {@link #addKey(float, float, String[], String[])}와 같되, finalKey면 받침 키다 (세벌 그어 쓰기의 받침 줄):
         * 그 자모가 받침일 때만 이 키를 지나간다. 받침 키는 자음만 받는다.
         */
        public Builder addKey(float cx, float cy, String[] outputs, String[] variants, boolean finalKey) {
            if (count == x.length) {
                x = Arrays.copyOf(x, count * 2);
                y = Arrays.copyOf(y, count * 2);
            }
            int k = count;
            boolean used = false;
            if (finalKey) {
                if (outputs != null) for (String s : outputs) used |= assignFinal(s, k, true);
                if (variants != null) for (String s : variants) used |= assignFinal(s, k, false);
                hasFinal |= used;
            } else {
                if (outputs != null) for (String s : outputs) used |= assign(s, k, true);
                if (variants != null) for (String s : variants) used |= assign(s, k, false);
            }
            if (!used) return this;
            x[k] = cx;
            y[k] = cy;
            count++;
            return this;
        }

        public Builder addKey(float cx, float cy, String output) {
            return addKey(cx, cy, new String[]{output}, null);
        }

        private boolean assign(String s, int k, boolean tap) {
            if (s == null || s.length() != 1) return false;
            char c = s.charAt(0);
            if (c >= 'A' && c <= 'Z') c = (char) (c + 32);
            int[] table;
            boolean[] taps;
            int i;
            if (c >= 'a' && c <= 'z') {
                table = latin;
                taps = latinTap;
                i = c - 'a';
            } else if (c >= JAMO_BASE && c < JAMO_END) {
                if (parts(c).length > 1) return false;   // 겹자모는 두 키로 긋는다
                table = jamo;
                taps = jamoTap;
                i = c - JAMO_BASE;
            } else {
                return false;
            }
            if (table[i] >= 0 && (taps[i] || !tap)) return false;
            table[i] = k;
            taps[i] = tap;
            return true;
        }

        /** 받침 키에 자음 s를 매긴다 (모음·겹받침은 받지 않는다). */
        private boolean assignFinal(String s, int k, boolean tap) {
            if (s == null || s.length() != 1) return false;
            char c = s.charAt(0);
            if (c < 'ㄱ' || c > 'ㅎ' || parts(c).length > 1) return false;
            int i = c - JAMO_BASE;
            if (fin[i] >= 0 && (finTap[i] || !tap)) return false;
            fin[i] = k;
            finTap[i] = tap;
            return true;
        }

        public GlideKeys build() {
            int[] j = jamo.clone();
            int[] f = hasFinal ? fin.clone() : null;
            for (int i = 0; i < VARIANT.length(); i++) {
                int v = VARIANT.charAt(i) - JAMO_BASE, b = VARIANT_BASE.charAt(i) - JAMO_BASE;
                if (j[v] < 0) j[v] = j[b];
                if (f != null && f[v] < 0) f[v] = f[b];
            }
            // 탭으로 넣는 글자가 아닌 것(밀기로 넣거나 위에서 기본 키에 묶은 것)은 접은 글자다
            boolean[] fo = new boolean[j.length], ffo = f == null ? null : new boolean[f.length];
            for (int i = 0; i < j.length; i++) {
                fo[i] = j[i] >= 0 && !(jamo[i] >= 0 && jamoTap[i]);
                if (f != null) ffo[i] = f[i] >= 0 && !(fin[i] >= 0 && finTap[i]);
            }
            return new GlideKeys(Arrays.copyOf(x, count), Arrays.copyOf(y, count), count, latin.clone(), j, f, fo, ffo);
        }
    }

    /**
     * 줄마다 글자를 늘어놓은 자판 (평가·시험용): 줄 r의 c번째 키는 (offsets[r] + c + 0.5, r + 0.5).
     * 빈 문자열은 빈 자리다.
     */
    public static GlideKeys grid(String[][] rows, float[] offsets) {
        Builder b = new Builder();
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length; c++) {
                String s = rows[r][c];
                if (s == null || s.isEmpty()) continue;
                b.addKey((offsets == null ? 0 : offsets[r]) + c + 0.5f, r + 0.5f, s);
            }
        }
        return b.build();
    }

    public boolean korean() {
        return jamo['ㅏ' - JAMO_BASE] >= 0;
    }
}
