package com.alternative_studios.newswipe.suggest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import org.junit.Test;

/**
 * 앱에 든 사전의 압축 형식: dict/build/pack_assets.py가 NSD1·NSN1을 열마다 모은 NSD2·NSN2로 바꾸고 zlib으로 압축한 파일을
 * 예전 형식과 똑같은 내용으로 읽는지. 아래 파일은 모두 pack_assets.py로 만든 것이다.
 */
public class PackedAssetsTest {
    /** 감사(200) 감사합니다(255) 안녕(200) 안녕하세요(250) 안녕히(100). */
    static final String NSD1 = "4e53443105000000250000000002c810acacc00203ff69d5c8b2e4b20002c848c555b10203fa58d538c194c602016488d7";
    static final String NSD2_ZLIB = "78daf30b763162656060e06600012606262626662666c613ff4ffc4a1158b3e640e6d5139b9e6cf2381aba31e2aac5c129c73aae030033c4128e";
    /** 같은 사전, 글자 배치 1 (낮은 바이트들 다음 높은 바이트들). */
    static final String NSD2_SPLIT_ZLIB = "78daf30b763162656060e0066246062606262626662666c613ff4ffc4a11589379e289476884c5948e3507ae6eda7474e3d583c7ae030024d4128f";
    /** 같은 사전, 글자 배치 2 (많이 나오는 차례의 번호, pack_assets.rank_chars). */
    static final String NSD2_RANK_ZLIB = "78daf30b763162656060e0066226106462626662663cf1ffc4af14a098c09ad08d27363dd9b4e680c5418fa3538e455ccdbcda711da49881859389998d9183959d0b005aac12dd";
    /** 같은 사전, 글자 배치 2에 두 길이를 짝 번호로 모은 것 (0x82). */
    static final String NSD2_RANK_PAIRS_ZLIB = "78daf30b763162656060e006e226660626266626460620643af1ffc4af14a0a8c09ad08d27363dd9b4e680c5418fa3538e455ccdbcda711da49c81859389998d9183959d0b007a2f135d";
    /** 감사 → 안녕(P=e^-0.75), 안녕하세요(e^-1.5), λ=128/255; 안녕 → 안녕하세요(e^-0.75), λ=64/255. */
    static final String NSN1 = "4e534e3105000000000000410000803f0200000003000000008002020102400103030603";
    static final String NSN2_ZLIB = "78daf30bf63362650003470686067b26208319c46362626c70606266646663060044e90303";

    /** 같은 다음 단어 사전, NSN3 (첫 번호를 바이트 자리마다, P를 첫 다음 단어와 나머지로 나눔). */
    static final String NSN3_ZLIB = "78daf30bf63366650003470686067b26208319c46362626c70600233199999d90050e30304";

    private static WordDictionary dict(String hex) throws IOException {
        return WordDictionary.load(new ByteArrayInputStream(KnownWordsTest.hex(hex)));
    }

    @Test
    public void packedDictionaryHasSameWords() throws IOException {
        WordDictionary a = dict(NSD1);
        for (String packed : new String[]{NSD2_ZLIB, NSD2_SPLIT_ZLIB, NSD2_RANK_ZLIB, NSD2_RANK_PAIRS_ZLIB}) {
            WordDictionary b = dict(packed);
            assertEquals(5, b.size());
            for (int i = 0; i < a.size(); i++) {
                assertEquals(a.word(i), b.word(i));
                assertEquals(a.score(i), b.score(i));
            }
            assertEquals("안녕하세요", b.word(3));
            assertEquals(250, b.score(3));
        }
    }

    @Test
    public void packedNextWordsHaveSamePairs() throws IOException {
        NextWords a = NextWords.load(new ByteArrayInputStream(KnownWordsTest.hex(NSN1)), 5);
        for (String packed : new String[]{NSN2_ZLIB, NSN3_ZLIB}) {
            NextWords b = NextWords.load(new ByteArrayInputStream(KnownWordsTest.hex(packed)), 5);
            assertEquals(2, b.groups());
            assertEquals(3, b.pairs());
            for (int g = 0; g < a.groups(); g++) {
                assertEquals(a.head(g), b.head(g));
                assertEquals(a.lambda(g), b.lambda(g), 0);
                assertEquals(a.from(g), b.from(g));
                assertEquals(a.to(g), b.to(g));
            }
            for (int i = 0; i < a.pairs(); i++) {
                assertEquals(a.word(i), b.word(i));
                assertEquals(a.prob(i), b.prob(i), 0);
            }
            assertEquals(3, b.word(b.find(b.group(2), 3)));
        }
    }

    /** 앱에 든 사전 파일을 그대로 읽는다: 단어 수가 맞고, 사전 순서이고, 다음 단어 사전과 짝이 맞는다. */
    @Test
    public void bundledDictionariesLoad() throws IOException {
        java.io.File dir = new java.io.File("src/main/assets");
        if (!dir.isDirectory()) dir = new java.io.File("app/src/main/assets");
        WordDictionary ko, en;
        try (java.io.InputStream in = new java.io.FileInputStream(new java.io.File(dir, "dict_ko.bin"))) {
            ko = WordDictionary.load(in);
        }
        try (java.io.InputStream in = new java.io.FileInputStream(new java.io.File(dir, "dict_en.bin"))) {
            en = WordDictionary.load(in);
        }
        assertEquals(70000, ko.size());
        assertEquals(20000, en.size());
        for (WordDictionary d : new WordDictionary[]{ko, en}) {
            for (int i = 1; i < d.size(); i++) {
                if (d.word(i - 1).compareTo(d.word(i)) >= 0) fail("사전 순서가 아니다: " + d.word(i - 1) + " " + d.word(i));
            }
        }
        try (java.io.InputStream in = new java.io.FileInputStream(new java.io.File(dir, "dict_ko_next.bin"))) {
            NextWords.load(in, ko.size());
        }
    }

    @Test
    public void rejectsBrokenPackedFiles() {
        byte[] cut = java.util.Arrays.copyOf(KnownWordsTest.hex(NSD2_ZLIB), 20);   // 압축이 중간에 끝남
        byte[] mismatch = KnownWordsTest.hex(NSN2_ZLIB);
        try {
            WordDictionary.load(new ByteArrayInputStream(cut));
            fail("받아들이면 안 된다");
        } catch (IOException expected) {
            // 깨진 압축
        }
        try {
            NextWords.load(new ByteArrayInputStream(mismatch), 6);   // 다른 단어 사전
            fail("받아들이면 안 된다");
        } catch (IOException expected) {
            // 단어 수가 다르다
        }
    }
}
