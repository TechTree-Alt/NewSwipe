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

/** '그어 쓰기': 글자 → 키 차례({@link GlideKeys})와 자취 인식({@link GlideDecoder}). */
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

    @Test
    public void foldsCountLettersSwipedOntoAKey() {
        GlideKeys k = GlideKeys.grid(DAN8, null);
        assertEquals(0, k.folds("거"));
        assertEquals(1, k.folds("꺼"));
        assertEquals(0, k.folds("커"));   // 8열 단모음은 ㅋ 키가 따로 있다
        assertEquals(1, k.folds("켜"));   // ㅕ는 ㅓ 키
        assertEquals(1, k.folds("했어"));   // 받침 ㅆ
        assertEquals(0, k.folds("hello"));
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

    private static boolean straight(WordDictionary d, GlideKeys k, char from, char to) {
        int a = k.key(from), b = k.key(to);
        return GlideDecoder.straightWord(d, k, k.keyX(a), k.keyY(a), k.keyX(b), k.keyY(b));
    }

    @Test
    public void straightWordsBetweenNearbyKeys() {
        GlideKeys k = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        GlideDecoder.prepare(en, k);
        assertTrue(straight(en, k, 'w', 'e'));   // we
        assertTrue(straight(en, k, 'a', 's'));   // as
        assertFalse(straight(en, k, 'f', 'g'));
        assertFalse(straight(en, k, 'e', 'r'));  // err는 드물다
        assertFalse(straight(en, k, 'w', 'a'));  // was는 꺾인다
        assertFalse(GlideDecoder.straightWord(en, k, 0.5f, -1f, 1.5f, 0.5f));   // 글자 키가 아닌 자리
    }

    /** 자음 키를 아래로 밀어 쌍자음을 넣을 때 닿는 키와는 곧은 단어가 없다: 천천히 밀어도 긋기가 되지 않는다. */
    @Test
    public void noStraightWordBelowConsonants() {
        GlideKeys k = GlideKeys.grid(DAN8, null);
        GlideDecoder.prepare(ko, k);
        assertTrue(straight(ko, k, 'ㅅ', 'ㅓ'));   // 써
        for (String pair : new String[]{"ㅂㅁ", "ㅈㄴ", "ㄷㅇ", "ㄱㄹ", "ㅅㅎ", "ㅁㅋ", "ㄴㅋ", "ㅇㅌ", "ㄹㅊ", "ㅎㅍ"}) {
            assertFalse(pair, straight(ko, k, pair.charAt(0), pair.charAt(1)));
        }
    }

    @Test
    public void straightWordDoesNotBuildAnIndex() {
        GlideDecoder.forgetIndexes();
        GlideKeys k = GlideKeys.grid(QWERTY, QWERTY_OFFSETS);
        assertFalse(straight(en, k, 'w', 'e'));
    }

    @Test
    public void cancelledPreparationCannotRepublishAnIndex() {
        GlideKeys keys = GlideKeys.grid(DAN8, null);
        GlideDecoder.forgetIndexes();
        GlideDecoder.prepare(ko, keys, () -> false);
        assertEquals(0, GlideDecoder.cachedBytes());
        GlideDecoder.prepare(ko, keys);
        assertTrue(GlideDecoder.cachedBytes() > 0);
        GlideDecoder.forgetIndexes();
        assertEquals(0, GlideDecoder.cachedBytes());
    }

    @Test
    public void twoLargeLayoutsEvictTheInactiveIndex() throws IOException {
        File pack = new File("../dict/packs/ko-standard.zip");
        if (!pack.isFile()) pack = new File("dict/packs/ko-standard.zip");
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(pack);
                InputStream in = zip.getInputStream(zip.getEntry("dict_ko.bin"))) {
            WordDictionary large = WordDictionary.load(in);
            GlideDecoder.forgetIndexes();
            GlideKeys a = GlideKeys.grid(DAN8, null);
            GlideKeys b = GlideKeys.grid(DAN8, new float[]{0, 0.5f, 0});
            GlideDecoder.Index first = GlideDecoder.index(large, a);
            GlideDecoder.Index second = GlideDecoder.index(large, b);
            assertTrue(first.bytes() + second.bytes() > 4L * 1024 * 1024);
            assertEquals(second.bytes(), GlideDecoder.cachedBytes());
            assertTrue(second == GlideDecoder.index(large, b));
        } finally {
            GlideDecoder.forgetIndexes();
        }
    }
}
