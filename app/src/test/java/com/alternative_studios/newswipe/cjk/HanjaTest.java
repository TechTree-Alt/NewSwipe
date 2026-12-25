package com.alternative_studios.newswipe.cjk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.alternative_studios.newswipe.suggest.PackFiles;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class HanjaTest {
    @Rule
    public final TemporaryFolder tmp = new TemporaryFolder();

    private static final String[] DATA = {
            "의사=醫師:0,意思:1,義士:2", "가=可\t옳을 가:0,家\t집 가:1", "나=那\t어찌 나:0", "이=二\t두 이:0", "의=義\t옳을 의:0",
            "감사=感謝:0,監査:1", "한국=韓國:0", "문화=文化:0", "화가=畵家:0", "정치=政治:0", "정치가=政治家:0", "회의=會議:0",
            "가족=家族:0", "족회=族會:0", "역사적=歷史的:0", "역사=歷史:0", "선생=先生:0", "대한민국=大韓民國:0", "은행=銀行:0",
            "사필귀정=事必歸正:0", "외국=外國:0", "외국인=外國人:0", "책=冊\t책 책:0",
    };

    private static HanjaDictionary dict() {
        try {
            return new HanjaDictionary(ByteBuffer.wrap(CjkTestData.bytes(DATA)));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static List<String> texts(List<HanjaDictionary.Entry> l) {
        List<String> out = new ArrayList<>();
        for (HanjaDictionary.Entry e : l) out.add(e.text);
        return out;
    }

    /** 커서(|)가 있는 글을 첫 후보로 바꾼 결과. 바꿀 곳이 없으면 null. */
    private static String convert(String s) {
        HanjaDictionary d = dict();
        int c = s.indexOf('|');
        String before = s.substring(0, c), after = s.substring(c + 1);
        HanjaTarget t = HanjaTarget.find(HanjaTarget.headOf(before), HanjaTarget.tailOf(after), d::contains);
        if (t == null) return null;
        return before.substring(0, before.length() - t.before) + d.lookup(t.reading).get(0).text + t.kept + "|" + after.substring(t.after);
    }

    // ---------------------------------------------------------------- 사전

    @Test
    public void looksUpInDictionaryOrderWithMeanings() {
        HanjaDictionary d = dict();
        assertEquals(Arrays.asList("醫師", "意思", "義士"), texts(d.lookup("의사")));
        assertEquals("", d.lookup("의사").get(0).meaning);
        assertEquals("可", d.lookup("가").get(0).text);
        assertEquals("옳을 가", d.lookup("가").get(0).meaning);
        for (String line : DATA) assertTrue(line, d.contains(line.substring(0, line.indexOf('='))));
    }

    @Test
    public void unknownReadingsAreEmpty() {
        HanjaDictionary d = dict();
        for (String s : new String[]{"", "없음", "힣", "ㄱ", "a", "의사의사의사", null}) {
            assertFalse(String.valueOf(s), d.contains(s));
            assertTrue(d.lookup(s).isEmpty());
        }
    }

    @Test
    public void rejectsWrongSize() {
        byte[] ok = CjkTestData.bytes(DATA);
        for (byte[] bad : new byte[][]{new byte[0], new byte[40], Arrays.copyOf(ok, ok.length - 1), Arrays.copyOf(ok, ok.length + 1)}) {
            try {
                new HanjaDictionary(ByteBuffer.wrap(bad));
                fail();
            } catch (IOException expected) {
                // 깨진 파일은 열지 않는다
            }
        }
    }

    @Test
    public void damagedOffsetsDoNotThrow() throws IOException {
        byte[] b = CjkTestData.bytes(DATA);
        for (int i = 16; i < 16 + 8 * (DATA.length + 1); i++) b[i] = 0x7F;
        HanjaDictionary d = new HanjaDictionary(ByteBuffer.wrap(b));
        assertTrue(d.lookup("의사").isEmpty());
    }

    @Test
    public void pickedComeFirst() {
        CjkLearning learn = new CjkLearning(null);
        List<HanjaDictionary.Entry> all = dict().lookup("의사");
        assertEquals(all, HanjaDictionary.pickedFirst(all, learn.picked("의사")));
        learn.record("의사", "義士");
        learn.record("의사", "없는글자");
        learn.record("의사가", "醫師");   // 다른 읽기의 기록은 섞지 않는다
        assertEquals(Arrays.asList("義士", "醫師", "意思"), texts(HanjaDictionary.pickedFirst(all, learn.picked("의사"))));
        assertEquals(Collections.emptyList(), learn.picked("의"));
    }

    // ---------------------------------------------------------------- 바꿀 곳

    @Test
    public void wholeWord() {
        assertEquals("그 醫師|", convert("그 의사|"));
        assertEquals("大韓民國| 만세", convert("대한|민국 만세"));
        assertEquals("可|", convert("가|"));
    }

    @Test
    public void particlesAndEndingsStay() {
        assertEquals("醫師가|", convert("의사가|"));
        assertEquals("醫師|가", convert("의사|가"));
        assertEquals("醫師에서|는", convert("의사에서|는"));
        assertEquals("感謝합니다|", convert("감사합니다|"));
        assertEquals("歷史的인|", convert("역사적인|"));
        assertEquals("外國人이|", convert("외국인이|"));
        assertEquals("先生님께|", convert("선생님께|"));
        assertEquals("冊은|", convert("책은|"));
    }

    @Test
    public void joinedWordsConvertTheLastOne() {
        assertEquals("한국文化|", convert("한국문화|"));
        assertEquals("한국文化가|", convert("한국문화가|"));
        assertEquals("가족會議|", convert("가족회의|"));
        assertEquals("한국政治家|", convert("한국정치가|"));
        assertEquals("우리銀行은|", convert("우리은행은|"));
        assertEquals("한국인醫師|", convert("한국인의사|"));   // '인의사'는 어미가 아니다
        assertEquals("선생님會議|", convert("선생님회의|"));
        assertNull(convert("의사가많이|"));
    }

    @Test
    public void lastSyllableOtherwise() {
        assertEquals("많二|", convert("많이|"));
        assertNull(convert("없음|"));
        assertNull(convert("|의사"));
        assertNull(convert("의사 |"));
        assertNull(convert("abc|"));
        assertNull(convert("의ㅅ|"));
    }

    @Test
    public void readsOnlyNearbySyllables() {
        String longWord = String.join("", Collections.nCopies(10, "없음")) + "의사";
        assertEquals(HanjaTarget.REACH, HanjaTarget.headOf(longWord).length());
        assertEquals(longWord.replace("의사", "醫師") + "|", convert(longWord + "|"));
        assertEquals("", HanjaTarget.tailOf(null));
        assertEquals("가", HanjaTarget.tailOf("가 나"));
    }

    // ---------------------------------------------------------------- 팩

    private static byte[] zip(String lang, byte[] dict) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            z.putNextEntry(new ZipEntry("manifest.properties"));
            z.write(("format=1\nlang=" + lang + "\nname=x\nversion=1\n").getBytes(StandardCharsets.UTF_8));
            z.putNextEntry(new ZipEntry("convert.bin"));
            z.write(dict);
        }
        return out.toByteArray();
    }

    @Test
    public void installsAndOpensPack() throws IOException {
        File dir = tmp.newFolder();
        assertNull(CjkPack.openHanja(dir));
        CjkPack.install(new ByteArrayInputStream(zip("hanja", CjkTestData.bytes(DATA))), dir, CjkPack.HANJA);
        assertTrue(CjkPack.isInstalled(dir, CjkPack.HANJA));
        HanjaDictionary d = CjkPack.openHanja(dir);
        assertEquals(3, d.lookup("의사").size());
        CjkPack.remove(dir, CjkPack.HANJA);
        assertFalse(CjkPack.isInstalled(dir, CjkPack.HANJA));
        assertNull(CjkPack.openHanja(dir));
    }

    @Test
    public void rejectsOtherPacks() throws IOException {
        File dir = tmp.newFolder();
        byte[][] bad = {zip("ja", CjkTestData.bytes(CjkTestData.JA)), zip("hanja", CjkTestData.bytes(CjkTestData.JA))};
        for (byte[] z : bad) {
            try {
                CjkPack.install(new ByteArrayInputStream(z), dir, CjkPack.HANJA);
                fail();
            } catch (PackFiles.InvalidPackException expected) {
                assertFalse(CjkPack.isInstalled(dir, CjkPack.HANJA));
            }
        }
    }

    /** 저장소의 팩(dict/packs/hanja-standard.zip)이 앱에서 설치되고, 자주 쓰는 낱말이 맨 앞에 나온다. */
    @Test
    public void standardPack() throws IOException {
        File pack = new File("../dict/packs/hanja-standard.zip");
        if (!pack.isFile()) pack = new File("dict/packs/hanja-standard.zip");
        File dir = tmp.newFolder();
        CjkPack.Info info = CjkPack.install(Files.newInputStream(pack.toPath()), dir, CjkPack.HANJA);
        assertFalse(info.licenseText.isEmpty());
        HanjaDictionary d = CjkPack.openHanja(dir);
        String[][] want = {{"의사", "醫師"}, {"역사", "歷史"}, {"여자", "女子"}, {"학교", "學校"}, {"근조", "謹弔"}, {"축결혼", "祝結婚"},
                {"사필귀정", "事必歸正"}, {"대한민국", "大韓民國"}, {"이유", "理由"},
                {"한국", "韓國"}, {"미국", "美國"}, {"연락", "連絡"}, {"안동", "安東"}};
        for (String[] w : want) assertEquals(w[1], d.lookup(w[0]).get(0).text);
        assertEquals("옳을 가", d.lookup("가").get(0).meaning);
        String[][] joined = {{"의사가", "醫師가"}, {"한국문화가", "한국文化가"}, {"회사에서회의", "회사에서會議"}, {"대학생인데공부", "대학생인데工夫"},
                {"시험합격", "시험合格"}, {"한국인의사", "한국인醫師"}, {"감사합니다", "感謝합니다"}, {"공부하세요", "工夫하세요"}, {"공부하기도", "工夫하기도"},
                {"시작하겠습니다", "始作하겠습니다"}, {"자연스러운", "自然스러운"}, {"부모님께", "父母님께"}, {"경찰이다", "警察이다"}, {"학생들이", "學生들이"},
                {"전문가", "專門家"}, {"가능한시간", "가능한時間"}, {"결혼한친구", "결혼한親舊"}, {"시간이없어", null}, {"문제가있다", null}, {"연락하는사람", null}};
        for (String[] w : joined) {
            HanjaTarget t = HanjaTarget.find(w[0], "", d::contains);
            assertEquals(w[0], w[1], t == null ? null
                    : w[0].substring(0, w[0].length() - t.before) + d.lookup(t.reading).get(0).text + t.kept);
        }
        for (char c = '가'; c <= '힣'; c++) {
            for (HanjaDictionary.Entry e : d.lookup(String.valueOf(c))) assertEquals(1, e.text.codePointCount(0, e.text.length()));
            boolean none = false;   // 뜻이 없는 한자는 뒤에 모여 있다
            for (HanjaDictionary.Entry e : d.lookup(String.valueOf(c))) {
                assertFalse(e.text, none && !e.meaning.isEmpty());
                none |= e.meaning.isEmpty();
            }
        }
    }
}
