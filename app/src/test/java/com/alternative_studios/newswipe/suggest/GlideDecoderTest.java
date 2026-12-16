package com.alternative_studios.newswipe.suggest;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** 실험실 '그어 쓰기': 글자 → 키 차례({@link GlideKeys})와 자취 인식({@link GlideDecoder}). */
public class GlideDecoderTest {
    static final String[][] QWERTY = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"z", "x", "c", "v", "b", "n", "m"},
    };
    static final float[] QWERTY_OFFSETS = {0f, 0.5f, 1.5f};
    /** 8열 단모음 (셋째 줄 맨 앞은 Shift 자리). */
    static final String[][] DAN8 = {
            {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅗ", "ㅐ", "ㅔ"},
            {"ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅓ", "ㅏ", "ㅣ"},
            {"", "ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅜ", "ㅡ"},
    };

    static WordDictionary en, ko;
    static NextWords koNext;

    @BeforeClass
    public static void load() throws IOException {
        File dir = new File("src/main/assets");
        if (!dir.isDirectory()) dir = new File("app/src/main/assets");
        try (InputStream in = new FileInputStream(new File(dir, "dict_en.bin"))) {
            en = WordDictionary.load(in);
        }
        try (InputStream in = new FileInputStream(new File(dir, "dict_ko.bin"))) {
            ko = WordDictionary.load(in);
        }
        try (InputStream in = new FileInputStream(new File(dir, "dict_ko_next.bin"))) {
            koNext = NextWords.load(in, ko.size());
        }
    }

    private static int[] keys(GlideKeys k, String word) {
        int[] out = new int[64];
        int n = k.keys(word, out);
        return n < 0 ? null : Arrays.copyOf(out, n);
    }

    private static int[] keysOf(GlideKeys k, String jamo) {
        int[] out = new int[jamo.length()];
        int n = 0;
        for (int i = 0; i < jamo.length(); i++) {
            int key = k.key(jamo.charAt(i));
            if (n == 0 || out[n - 1] != key) out[n++] = key;
        }
        return Arrays.copyOf(out, n);
    }

    @Test
    public void hangulSplitsCompoundsAndMergesRepeats() {
        GlideKeys k = GlideKeys.grid(DAN8, null);
        // 겹모음은 두 키로 (ㅙ = ㅗ ㅐ), 겹받침도 두 키로 (ㄶ = ㄴ ㅎ)
        assertArrayEquals(keysOf(k, "ㄱㅗㅐㄴㅊㅏㄴㅎㅇㅏ"), keys(k, "괜찮아"));
        // 같은 키가 잇달아 나오면 한 번만 지난다 (안녕의 ㄴㄴ), ㅕ는 ㅓ 키다 (아래로 밀어 넣는 글자)
        assertArrayEquals(keysOf(k, "ㅇㅏㄴㅓㅇ"), keys(k, "안녕"));
        // 된소리는 예사소리 키에서 (ㄲ → ㄱ), 겹받침 ㄺ = ㄹ ㄱ
        assertArrayEquals(keysOf(k, "ㄱㅗㅊ"), keys(k, "꽃"));
        assertArrayEquals(keysOf(k, "ㅇㅣㄹㄱㄷㅏ"), keys(k, "읽다"));
        assertEquals(k.key('ㄱ'), k.key('ㄲ'));
        assertEquals(k.key('ㅏ'), k.key('ㅑ'));
        // 8열 단모음은 ㅋ이 따로 있다
        assertFalse(k.key('ㄱ') == k.key('ㅋ'));
    }

    /** 세벌 그어 쓰기 자판 (앱의 KeyboardLayout처럼 받침 줄 키는 받침 키, 키를 밀어 넣는 자모는 그 키가 맡는다). */
    static GlideKeys sebeol() {
        return sebeol(com.alternative_studios.newswipe.hangul.Sebeol.ORDERS[0]);
    }

    /** 키 차례 order의 세벌 그어 쓰기 자판. */
    static GlideKeys sebeol(String order) {
        GlideKeys.Builder b = new GlideKeys.Builder();
        String[] rows = com.alternative_studios.newswipe.hangul.Sebeol.rows(order);
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                char ch = rows[r].charAt(c);
                b.addKey(c + 0.5f, r + 0.5f, new String[]{String.valueOf(ch)},
                        com.alternative_studios.newswipe.hangul.Sebeol.row(com.alternative_studios.newswipe.hangul.Sebeol.variants(ch)), r == 2);
            }
        }
        return b.build();
    }

    @Test
    public void sebeolFinalsUseTheFinalRow() {
        GlideKeys k = sebeol();
        assertTrue(k.hasFinalKeys());
        assertFalse(GlideKeys.grid(DAN8, null).hasFinalKeys());
        int choG = k.key('ㄱ'), finG = k.finalKey('ㄱ'), a = k.key('ㅏ');
        assertTrue(choG != finG);
        assertEquals(0.5f, k.keyY(choG), 1e-6f);
        assertEquals(2.5f, k.keyY(finG), 1e-6f);
        // 받침은 받침 줄, 다음 글자의 첫소리는 초성 줄: 각 ≠ 가가
        assertArrayEquals(new int[]{choG, a, finG}, keys(k, "각"));
        assertArrayEquals(new int[]{choG, a, choG, a}, keys(k, "가가"));
        // 받침 ㄴ과 다음 초성 ㄴ은 다른 키라 둘 다 지난다 (두벌식 자판에서는 한 번만 지난다)
        int choN = k.key('ㄴ'), finN = k.finalKey('ㄴ'), choO = k.key('ㅇ'), finO = k.finalKey('ㅇ'), eo = k.key('ㅓ');
        assertArrayEquals(new int[]{choO, a, finN, choN, eo, finO}, keys(k, "안녕"));
        // 묶음: ㅎ은 ㅇ 키, ㅍ은 ㅂ 키, ㅛ는 ㅗ 키 (받침 ㅎ은 받침 줄 ㅇ 키)
        assertEquals(choO, k.key('ㅎ'));
        assertEquals(finO, k.finalKey('ㅎ'));
        assertEquals(k.key('ㅂ'), k.key('ㅍ'));
        assertEquals(k.key('ㅗ'), k.key('ㅛ'));
        assertArrayEquals(new int[]{k.key('ㅈ'), k.key('ㅗ'), finO, choO, a}, keys(k, "좋아"));
        // 겹받침은 받침 줄의 두 키 (ㄺ = ㄹ ㄱ), 겹모음은 모음 줄의 두 키
        assertArrayEquals(new int[]{choO, k.key('ㅣ'), k.finalKey('ㄹ'), finG, k.key('ㄷ'), a}, keys(k, "읽다"));
        assertArrayEquals(new int[]{choG, k.key('ㅗ'), a}, keys(k, "과"));
        // 끝 글자의 마지막 키: 받침이 있으면 받침 키
        assertEquals(finG, k.lastKey('각'));
        assertEquals(a, k.lastKey('가'));
        // 낱자는 초성 키
        assertArrayEquals(new int[]{choG}, keys(k, "ㅋㅋ"));
        // 받침 줄이 있는 자판은 없는 자판과 다르다 (색인을 따로 쓴다)
        String[] rows = com.alternative_studios.newswipe.hangul.Sebeol.rows(com.alternative_studios.newswipe.hangul.Sebeol.ORDERS[0]);
        assertFalse(k.sameAs(GlideKeys.grid(new String[][]{
                com.alternative_studios.newswipe.hangul.Sebeol.row(rows[0]),
                com.alternative_studios.newswipe.hangul.Sebeol.row(rows[1]),
                com.alternative_studios.newswipe.hangul.Sebeol.row(rows[2])}, null)));
        assertTrue(k.sameAs(sebeol()));
        // 키 차례가 다르면 다른 자판이다
        assertFalse(k.sameAs(sebeol(com.alternative_studios.newswipe.hangul.Sebeol.ORDER_SHORTEST)));
    }

    @Test
    public void exactSebeolTracesAreRecognized() {
        for (String order : com.alternative_studios.newswipe.hangul.Sebeol.ORDERS) {
            GlideKeys k = sebeol(order);
            GlideDecoder d = new GlideDecoder();
            d.configure(k, true);
            d.setNextWords(koNext);
            for (String w : new String[]{"안녕하세요", "감사합니다", "오늘", "사랑해", "괜찮아", "읽다", "같이", "학교", "없어"}) {
                assertTrue(order + " " + w, decode(d, k, ko, trace(k, w, 0, 0), null).contains(w));
            }
            // 키의 1/4쯤 비껴 그어도 찾는다
            assertTrue(order, decode(d, k, ko, trace(k, "키보드", 0.2f, 0.15f), null).contains("키보드"));
        }
    }

    /** 키 차례 order의 세벌 그어 쓰기 세 묶음 배열 (초성 3×3 · 모음 3×2 · 받침 3×3, 8열). */
    static GlideKeys sebeolBlocks(String order) {
        GlideKeys.Builder b = new GlideKeys.Builder();
        String c = com.alternative_studios.newswipe.hangul.Sebeol.blockInitials(order);
        String[] blocks = {c, com.alternative_studios.newswipe.hangul.Sebeol.blockVowels(order), c};
        for (int blk = 0; blk < 3; blk++) {
            int col0 = com.alternative_studios.newswipe.hangul.Sebeol.BLOCK_START[blk];
            int w = com.alternative_studios.newswipe.hangul.Sebeol.BLOCK_WIDTH[blk];
            for (int i = 0; i < blocks[blk].length(); i++) {
                char ch = blocks[blk].charAt(i);
                b.addKey(col0 + i % w + 0.5f, i / w + 0.5f, new String[]{String.valueOf(ch)},
                        com.alternative_studios.newswipe.hangul.Sebeol.row(com.alternative_studios.newswipe.hangul.Sebeol.variants(ch)), blk == 2);
            }
        }
        return b.build();
    }

    /** 키 차례 order의 그어 쓰기 두 묶음 배열 (자음 3×3, 모음 단모음 그대로, 6열). */
    static GlideKeys sebeolMerged(String order) {
        GlideKeys.Builder b = new GlideKeys.Builder();
        String[] rows = com.alternative_studios.newswipe.hangul.Sebeol.mergedRows(order);
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                char ch = rows[r].charAt(c);
                b.addKey(c + 0.5f, r + 0.5f, new String[]{String.valueOf(ch)},
                        com.alternative_studios.newswipe.hangul.Sebeol.row(com.alternative_studios.newswipe.hangul.Sebeol.variants(ch)));
            }
        }
        return b.build();
    }

    @Test
    public void exactSebeolMergedTracesAreRecognized() {
        for (String order : com.alternative_studios.newswipe.hangul.Sebeol.ORDERS) {
            GlideKeys k = sebeolMerged(order);
            assertFalse(k.hasFinalKeys());
            assertEquals(k.key('ㄱ'), k.key('ㅋ'));
            // 받침은 초성과 같은 키
            assertArrayEquals(new int[]{k.key('ㄱ'), k.key('ㅏ'), k.key('ㄱ')}, keys(k, "각"));
            GlideDecoder d = new GlideDecoder();
            d.configure(k, true);
            d.setNextWords(koNext);
            for (String w : new String[]{"안녕하세요", "감사합니다", "오늘", "사랑해", "괜찮아", "읽다", "같이", "학교", "없어", "세상", "새로"}) {
                assertTrue(order + " " + w, decode(d, k, ko, trace(k, w, 0, 0), null).contains(w));
            }
        }
    }

    @Test
    public void foldsCountLettersSwipedOntoAKey() {
        GlideKeys k = sebeol();
        assertEquals(0, k.folds("거"));
        assertEquals(1, k.folds("꺼"));
        assertEquals(2, k.folds("켜"));   // ㅋ(ㄱ 키), ㅕ(ㅓ 키)
        assertEquals(0, k.folds("안"));
        assertEquals(1, k.folds("한"));
        assertEquals(2, k.folds("했어"));   // ㅎ, 받침 ㅆ(받침 ㅅ 키)
        assertEquals(0, k.folds("hello"));
        // 8열 단모음은 ㅋ·ㅎ이 따로 있다
        GlideKeys d8 = GlideKeys.grid(DAN8, null);
        assertEquals(0, d8.folds("커"));
        assertEquals(1, d8.folds("꺼"));
        assertEquals(1, d8.folds("켜"));
    }

    @Test
    public void foldedTiesPreferTheLetterOnTheKey() {
        // 거·꺼·커·켜는 자취가 같다: 기본 사전은 꺼·커(활용형 목록)를 거보다 높게 보지만, 키에 적힌 글자 쪽을 고른다
        GlideKeys k = sebeol();
        GlideDecoder d = new GlideDecoder();
        d.configure(k, true);
        d.setNextWords(koNext);
        assertEquals("거", decode(d, k, ko, trace(k, "거", 0, 0), null).get(0));
        assertEquals("안", decode(d, k, ko, trace(k, "안", 0, 0), null).get(0));
    }

    @Test
    public void sebeolBlocksSpellAeAndEWithTwoKeys() {
        GlideKeys k = sebeolBlocks(com.alternative_studios.newswipe.hangul.Sebeol.ORDERS[0]);
        assertTrue(k.composedAeE());
        assertFalse(sebeol().composedAeE());
        int g = k.key('ㄱ'), a = k.key('ㅏ'), i = k.key('ㅣ'), eo = k.key('ㅓ'), o = k.key('ㅗ');
        assertArrayEquals(new int[]{g, a, i}, keys(k, "개"));
        assertArrayEquals(new int[]{k.key('ㅅ'), eo, i}, keys(k, "세"));
        assertArrayEquals(new int[]{k.key('ㅇ'), a, i}, keys(k, "얘"));
        assertArrayEquals(new int[]{k.key('ㅇ'), o, a, i}, keys(k, "왜"));
        assertArrayEquals(new int[]{g, a, i, k.finalKey('ㅇ')}, keys(k, "갱"));
        // 받침 묶음은 초성 묶음 오른쪽 (같은 줄, 다섯 칸 오른쪽)
        assertEquals(k.keyX(g) + 5f, k.keyX(k.finalKey('ㄱ')), 1e-6f);
        assertEquals(k.keyY(g), k.keyY(k.finalKey('ㄱ')), 1e-6f);
    }

    @Test
    public void exactSebeolBlocksTracesAreRecognized() {
        for (String order : com.alternative_studios.newswipe.hangul.Sebeol.ORDERS) {
            GlideKeys k = sebeolBlocks(order);
            GlideDecoder d = new GlideDecoder();
            d.configure(k, true);
            d.setNextWords(koNext);
            for (String w : new String[]{"안녕하세요", "감사합니다", "오늘", "사랑해", "괜찮아", "읽다", "같이", "학교", "없어", "세상", "새로"}) {
                assertTrue(order + " " + w, decode(d, k, ko, trace(k, w, 0, 0), null).contains(w));
            }
        }
    }

    @Test
    public void sebeolOrdersHoldTheSameKeys() {
        // 어느 키 차례든 초성·받침 줄은 같은 차례의 같은 9자음, 모음 줄은 같은 8모음이다
        String[] base = com.alternative_studios.newswipe.hangul.Sebeol.rows(com.alternative_studios.newswipe.hangul.Sebeol.ORDERS[0]);
        for (String order : com.alternative_studios.newswipe.hangul.Sebeol.ORDERS) {
            String[] rows = com.alternative_studios.newswipe.hangul.Sebeol.rows(order);
            assertEquals(order, rows[0], rows[2]);
            assertEquals(order, sorted(base[0]), sorted(rows[0]));
            assertEquals(order, sorted(base[1]), sorted(rows[1]));
        }
        // 세 묶음 배열도 같은 9자음 · ㅐ·ㅔ를 뺀 6모음
        for (String order : com.alternative_studios.newswipe.hangul.Sebeol.ORDERS) {
            assertEquals(order, sorted(base[0]), sorted(com.alternative_studios.newswipe.hangul.Sebeol.blockInitials(order)));
            assertEquals(order, sorted(base[1].replace("ㅐ", "").replace("ㅔ", "")),
                    sorted(com.alternative_studios.newswipe.hangul.Sebeol.blockVowels(order)));
        }
        // 모르는 값은 기본 차례
        assertEquals(base[0], com.alternative_studios.newswipe.hangul.Sebeol.initials(null));
        assertEquals(base[0], com.alternative_studios.newswipe.hangul.Sebeol.initials("?"));
    }

    private static String sorted(String s) {
        char[] c = s.toCharArray();
        java.util.Arrays.sort(c);
        return new String(c);
    }

    @Test
    public void englishSkipsApostropheAndIgnoresCase() {
        GlideKeys k = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        assertArrayEquals(keys(k, "dont"), keys(k, "don't"));
        assertArrayEquals(keys(k, "hello"), keys(k, "Hello"));
        assertArrayEquals(keysOf(k, "helo"), keys(k, "hello"));
        assertEquals(null, keys(k, "café"));
        assertFalse(k.typeable("안녕"));
    }

    @Test
    public void tappedLetterWinsOverSwipedLetter() {
        // ㄱ 키를 밀어 ㅋ을 넣지만 ㅋ 키도 따로 있으면 탭으로 넣는 ㅋ 키가 그 글자의 자리다
        GlideKeys k = new GlideKeys.Builder()
                .addKey(0.5f, 0.5f, new String[]{"ㄱ"}, new String[]{"ㄲ", "ㅋ"})
                .addKey(3.5f, 0.5f, new String[]{"ㅋ"}, null)
                .addKey(5.5f, 0.5f, new String[]{"ㅏ"}, null)
                .build();
        assertEquals(1, k.key('ㅋ'));
        assertEquals(0, k.key('ㄲ'));
        // 따로 넣지 않은 ㅑ는 ㅏ 키에서
        assertEquals(2, k.key('ㅑ'));
    }

    /** 단어의 키 가운데를 잇는 자취 (점을 촘촘히 찍는다), 자취 전체를 (ox, oy)만큼 옮긴다. */
    private static float[][] trace(GlideKeys k, String word, float ox, float oy) {
        int[] seq = keys(k, word);
        List<float[]> pts = new ArrayList<>();
        for (int i = 0; i + 1 < seq.length; i++) {
            for (int s = 0; s < 8; s++) {
                float t = s / 8f;
                pts.add(new float[]{k.keyX(seq[i]) + t * (k.keyX(seq[i + 1]) - k.keyX(seq[i])) + ox,
                        k.keyY(seq[i]) + t * (k.keyY(seq[i + 1]) - k.keyY(seq[i])) + oy});
            }
        }
        int last = seq[seq.length - 1];
        pts.add(new float[]{k.keyX(last) + ox, k.keyY(last) + oy});
        float[] xs = new float[pts.size()], ys = new float[pts.size()];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = pts.get(i)[0];
            ys[i] = pts.get(i)[1];
        }
        return new float[][]{xs, ys};
    }

    private static List<String> decode(GlideDecoder d, GlideKeys k, WordDictionary dict, float[][] g, String prev) {
        List<String> out = new ArrayList<>();
        for (GlideDecoder.Candidate c : d.decode(g[0], g[1], g[0].length, k, dict, null, prev, 3)) out.add(c.word);
        return out;
    }

    @Test
    public void exactEnglishTracesAreRecognized() {
        GlideKeys k = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        GlideDecoder d = new GlideDecoder();
        d.configure(false);
        for (String w : new String[]{"hello", "there", "the", "here", "he", "keyboard", "people", "think", "about", "would"}) {
            assertEquals(w, w, decode(d, k, en, trace(k, w, 0, 0), null).get(0));
        }
        // 조금 비껴 그어도 (키의 1/4) 찾는다
        assertEquals("keyboard", decode(d, k, en, trace(k, "keyboard", 0.25f, -0.2f), null).get(0));
    }

    @Test
    public void exactKoreanTracesAreRecognized() {
        GlideKeys k = GlideKeys.grid(DAN8, null);
        GlideDecoder d = new GlideDecoder();
        d.configure(true);
        d.setNextWords(koNext);
        for (String w : new String[]{"안녕하세요", "감사합니다", "오늘", "사랑해", "괜찮아"}) {
            assertTrue(w, decode(d, k, ko, trace(k, w, 0, 0), null).contains(w));
        }
    }

    @Test
    public void userWordsAreCandidates() {
        GlideKeys k = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        GlideDecoder d = new GlideDecoder();
        d.configure(false);
        String mine = "newswipe";
        assertFalse(en.contains(mine));
        float[][] g = trace(k, mine, 0, 0);
        List<String> out = new ArrayList<>();
        for (GlideDecoder.Candidate c : d.decode(g[0], g[1], g[0].length, k, en, Arrays.asList(mine), null, 3)) out.add(c.word);
        assertEquals(mine, out.get(0));
    }

    /** 키 차례가 같은 말(거·꺼)은 빈도로 가리는데, 기본 사전이 기사 말뭉치라 '거'가 낮다: 내가 자주 쓴 말이 앞선다. */
    @Test
    public void wordsIUseWinSameKeyTies() {
        GlideKeys k = GlideKeys.grid(DAN8, null);
        assertArrayEquals(keys(k, "거"), keys(k, "꺼"));
        GlideDecoder d = new GlideDecoder();
        d.configure(true);
        d.setNextWords(koNext);
        float[][] g = trace(k, "거", 0, 0);
        // 쓴 기록이 없으면 키에 적힌 글자 쪽 (기본 사전은 꺼를 더 높게 보지만 접은 글자 비용이 있다)
        assertEquals("거", decode(d, k, ko, g, null).get(0));
        int id = ko.indexOf("꺼");
        d.setMine(new int[]{id}, new int[]{20}, 1, 400);
        assertEquals("꺼", decode(d, k, ko, g, null).get(0));
        d.setMine(new int[0], new int[0], 0, 0);
        assertEquals("거", decode(d, k, ko, g, null).get(0));
    }

    /** 자판을 다시 그려 새로 만든 글자 자리도 같으면 같은 색인을 쓴다 (한·영 자판을 오갈 때 다시 만들지 않는다). */
    @Test
    public void sameLayoutSharesIndex() {
        GlideKeys a = GlideKeys.grid(DAN8, null), b = GlideKeys.grid(DAN8, null), q = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        assertTrue(a.sameAs(b));
        assertFalse(a.sameAs(q));
        assertFalse(q.sameAs(GlideKeys.grid(QWERTY, new float[]{0f, 0.25f, 1.5f})));
        GlideDecoder.forgetIndexes();
        assertTrue(GlideDecoder.index(ko, a) == GlideDecoder.index(ko, b));
        assertTrue(GlideDecoder.index(ko, a) != GlideDecoder.index(en, q));
        assertTrue(GlideDecoder.index(ko, a) == GlideDecoder.index(ko, b));   // 영어 색인을 만든 뒤에도 남아 있다
        GlideDecoder.forgetIndexes();
    }

    /** 그은 영어 단어를 문장 첫머리에서 대문자로 쓸지. */
    @Test
    public void sentenceStartFromText() {
        assertTrue(WordSuggester.sentenceStart(""));
        assertTrue(WordSuggester.sentenceStart("   "));
        assertTrue(WordSuggester.sentenceStart("Hello."));
        assertTrue(WordSuggester.sentenceStart("Hello. "));
        assertTrue(WordSuggester.sentenceStart("Really?! "));
        assertTrue(WordSuggester.sentenceStart("He said \"stop.\" "));
        assertTrue(WordSuggester.sentenceStart("first line\n"));
        assertFalse(WordSuggester.sentenceStart("Hello"));
        assertFalse(WordSuggester.sentenceStart("Hello "));
        assertFalse(WordSuggester.sentenceStart("Hello, "));
        assertFalse(WordSuggester.sentenceStart("Well... "));
    }

    @Test
    public void tooShortTraceFindsNothing() {
        GlideKeys k = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        GlideDecoder d = new GlideDecoder();
        assertTrue(d.decode(new float[]{1f, 1f}, new float[]{1f, 1f}, 2, k, en, null, null, 3).isEmpty());
    }

    @Test
    public void commonWordsMostlyRecognizedWithNoise() {
        // 흔한 영어 단어를 키 가운데에서 조금씩 벗어나게 그어도 대부분 첫 후보로 찾는다 (인식이 크게 나빠지지 않았는지 지킨다)
        GlideKeys k = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        GlideDecoder d = new GlideDecoder();
        d.configure(false);
        String[] words = ("people would there their about which could other these first water after where right think "
                + "three years place sound great again still every small found those never under might while house world "
                + "below asked going large until along shall being often earth began since study night light above paper").split(" ");
        Random rnd = new Random(3);
        int ok = 0;
        for (String w : words) {
            float[][] g = trace(k, w, (float) rnd.nextGaussian() * 0.15f, (float) rnd.nextGaussian() * 0.15f);
            if (w.equals(decode(d, k, en, g, null).get(0))) ok++;
        }
        assertTrue("recognized " + ok + "/" + words.length, ok >= words.length * 0.85);
    }
}
