package com.alternative_studios.newswipe.cjk;

import static com.alternative_studios.newswipe.suggest.PackFiles.check;
import static com.alternative_studios.newswipe.suggest.PackFiles.copyLimited;
import static com.alternative_studios.newswipe.suggest.PackFiles.deleteTree;
import static com.alternative_studios.newswipe.suggest.PackFiles.parseInt;
import static com.alternative_studios.newswipe.suggest.PackFiles.readProperties;
import static com.alternative_studios.newswipe.suggest.PackFiles.readText;
import static com.alternative_studios.newswipe.suggest.PackFiles.sha256;
import static com.alternative_studios.newswipe.suggest.PackFiles.size;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.suggest.PackFiles.InvalidPackException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 일본어·중국어 언어 팩과 한자 팩(변환 사전). 앱에는 엔진만 들어 있고, 사전은 사용자가 파일로 받아 실험실 '추가 언어 입력'에서 설치하거나, 온라인 판은 GitHub에서 바로 받는다.
 * 팩이 없으면 그 언어의 자판을 켤 수 없다. zip 하나에 다음을 담는다 (dict/build/build_cjk_pack.py가 만든다).
 * <ul>
 *   <li>{@code manifest.properties} (필수, UTF-8): format, lang=ja|zh|hanja, name, version, description, license,
 *       attribution, sha256.convert.bin</li>
 *   <li>{@code convert.bin} (필수): 변환 사전 ({@link ConversionDictionary})</li>
 *   <li>{@code LICENSE.txt} (선택): 데이터의 라이선스 전문</li>
 * </ul>
 * 남이 만든 파일을 읽으므로 이름이 정해진 항목만 꺼내고, 크기에 상한을 두고, 다 읽어 본 뒤에만 바꿔 넣는다.
 */
public final class CjkPack {
    public static final int FORMAT = 1;
    /** 한자 팩의 lang (한국어 자판에서 한글을 한자로 바꾸는 사전, {@link HanjaDictionary}). 따로 고르는 입력 언어가 아니다. */
    public static final String HANJA = "hanja";
    static final String MANIFEST = "manifest.properties", DICT = "convert.bin", LICENSE = "LICENSE.txt";
    static final long MAX_DICT = 48L << 20, MAX_TEXT = 256L << 10;

    /** 일본어·중국어·한자가 아닌 팩 (lang은 팩에 적힌 언어, 예: 한국어 사전 팩이면 "ko"). */
    public static final class OtherLanguageException extends InvalidPackException {
        public final String lang;

        OtherLanguageException(String lang, String message) {
            super(message);
            this.lang = lang;
        }
    }

    /** 설치된 팩의 정보. */
    public static final class Info {
        public final String lang, name, version, description, license, attribution, licenseText;
        public final int words;
        public final long bytes;

        Info(Properties p, String licenseText, long bytes) {
            lang = p.getProperty("lang", "");
            name = p.getProperty("name", L.t("이름 없는 사전", "Untitled dictionary"));
            version = p.getProperty("version", "");
            description = p.getProperty("description", "");
            license = p.getProperty("license", "");
            attribution = p.getProperty("attribution", "");
            this.licenseText = licenseText;
            words = parseInt(p.getProperty("words"));
            this.bytes = bytes;
        }
    }

    private static volatile int changes;
    private static final Object LOCK = new Object();

    private CjkPack() {
    }

    /** 설치·삭제할 때마다 오른다. 키보드가 사전을 다시 읽어야 하는지 아는 데 쓴다. */
    public static int changes() {
        return changes;
    }

    /** GitHub 릴리스에 올리는 그 언어 팩 파일 이름의 앞부분 (ja-standard-2026.11.1.zip의 ja-standard, cjk-pack.yml). */
    public static String releaseName(String lang) {
        return lang + "-standard";
    }

    /** 언어 이름 (화면용). */
    public static String languageName(String lang) {
        if (HANJA.equals(lang)) return L.t("한자", "Hanja");
        return CjkComposer.JA.equals(lang) ? L.t("일본어", "Japanese") : CjkComposer.ZH.equals(lang) ? L.t("중국어", "Chinese") : lang;
    }

    /** 팩 이름 (화면용): 일본어 언어 팩, 한자 팩. */
    public static String packName(String lang) {
        return HANJA.equals(lang) ? L.t("한자 팩", "Hanja pack") : languageName(lang) + L.t(" 언어 팩", " language pack");
    }

    static boolean supported(String lang) {
        return CjkComposer.JA.equals(lang) || CjkComposer.ZH.equals(lang) || HANJA.equals(lang);
    }

    static File dir(File filesDir, String lang) {
        return new File(filesDir, "cjkpack_" + lang);
    }

    /**
     * zip을 검사해 설치한다 (같은 언어의 팩이 있으면 바꾼다). expectLang이 null이 아니면 그 언어의 팩만 받는다.
     * 백그라운드 스레드에서 부른다.
     */
    public static Info install(InputStream zip, File filesDir, String expectLang) throws IOException {
        synchronized (LOCK) {
            File tmp = new File(filesDir, "cjkpack.tmp");
            deleteTree(tmp);
            if (!tmp.mkdirs()) throw new IOException(L.t("임시 폴더를 만들지 못했습니다", "Couldn't create a temporary folder"));
            try {
                Info info = unpackAndCheck(zip, tmp, expectLang);
                File dir = dir(filesDir, info.lang), old = new File(filesDir, "cjkpack.old");
                deleteTree(old);
                if (dir.exists() && !dir.renameTo(old)) throw new IOException(L.t("지금 사전을 옮기지 못했습니다", "Couldn't move the current dictionary"));
                if (!tmp.renameTo(dir)) {
                    old.renameTo(dir);
                    throw new IOException(L.t("사전을 설치하지 못했습니다", "Couldn't install the dictionary"));
                }
                deleteTree(old);
                changes++;
                return info;
            } finally {
                deleteTree(tmp);
            }
        }
    }

    private static Info unpackAndCheck(InputStream zip, File into, String expectLang) throws IOException {
        boolean manifest = false, dict = false, license = false;
        try (ZipInputStream z = new ZipInputStream(new java.io.BufferedInputStream(zip, 16 * 1024))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String name = e.getName();
                long max;
                switch (name) {   // 정해진 이름만 꺼낸다 (경로를 따라가지 않는다)
                    case MANIFEST: max = MAX_TEXT; manifest = check(manifest, name); break;
                    case DICT: max = MAX_DICT; dict = check(dict, name); break;
                    case LICENSE: max = MAX_TEXT; license = check(license, name); break;
                    default: continue;
                }
                copyLimited(z, new File(into, name), max);
            }
        } catch (java.util.zip.ZipException ex) {
            throw new InvalidPackException(L.t("언어 팩(zip) 파일이 아닙니다", "Not a language pack (zip) file"));
        }
        if (!manifest) throw new InvalidPackException(L.t("언어 팩 정보(" + MANIFEST + ")가 없습니다", "Missing pack info (" + MANIFEST + ")"));
        Properties p = readProperties(new File(into, MANIFEST), "언어 팩");
        // 언어를 먼저 본다: 다른 언어의 팩(한국어 사전 팩 등)은 담긴 파일이 달라, 부른 쪽이 알맞게 안내할 수 있게 언어를 알린다.
        String lang = p.getProperty("lang", "").trim();
        if (!supported(lang)) {
            throw new OtherLanguageException(lang, lang.isEmpty() ? L.t("팩의 언어가 적혀 있지 않습니다", "The pack doesn't say its language")
                    : L.t("지원하지 않는 언어(" + lang + ")의 팩입니다", "Unsupported language (" + lang + ")"));
        }
        if (!dict) throw new InvalidPackException(L.t("변환 사전(" + DICT + ")이 없습니다", "Missing conversion dictionary (" + DICT + ")"));
        int format = parseInt(p.getProperty("format"));
        if (format <= 0) throw new InvalidPackException(L.t("언어 팩 형식을 알 수 없습니다", "Unknown language pack format"));
        if (format > FORMAT) throw new InvalidPackException(L.t("이 버전의 앱이 읽을 수 없는 새 형식입니다. 앱을 업데이트해 주세요", "This format is too new for this version of the app. Please update the app"));
        if (expectLang != null && !expectLang.equals(lang)) {
            throw new InvalidPackException(L.t(packName(lang) + "입니다. " + packName(expectLang) + "을 골라 주세요",
                        "This is a " + packName(lang) + ". Please choose a " + packName(expectLang)));
        }
        String want = p.getProperty("sha256." + DICT, "").trim();
        if (!want.isEmpty() && !want.equalsIgnoreCase(sha256(new File(into, DICT)))) {
            throw new InvalidPackException(L.t(DICT + "이(가) 손상되었습니다 (해시가 다릅니다)", DICT + " is damaged (hash mismatch)"));
        }
        ConversionDictionary d;
        try (InputStream in = new FileInputStream(new File(into, DICT))) {
            d = ConversionDictionary.load(in);
        } catch (IOException | RuntimeException ex) {
            throw new InvalidPackException(L.t("변환 사전이 깨졌습니다", "The conversion dictionary is damaged"));
        }
        if (d.size() == 0) throw new InvalidPackException(L.t("변환 사전이 비어 있습니다", "The conversion dictionary is empty"));
        if (CjkComposer.ZH.equals(lang) && new PinyinConverter(d).syllableCount() < 300) {
            throw new InvalidPackException(L.t("병음 음절(글자 하나의 읽기)이 너무 적습니다", "Too few pinyin syllables (readings of single characters)"));
        }
        if (HANJA.equals(lang)) {
            try {
                if (!HanjaDictionary.open(new File(into, DICT)).contains("가")) throw new IOException();
            } catch (IOException ex) {
                throw new InvalidPackException(L.t("한글 읽기가 담긴 한자 사전이 아닙니다", "Not a Hanja dictionary with Korean readings"));
            }
        }
        p.setProperty("words", String.valueOf(d.size()));
        try (OutputStream out = new FileOutputStream(new File(into, MANIFEST))) {
            p.store(new java.io.OutputStreamWriter(out, StandardCharsets.UTF_8), null);
        }
        return new Info(p, license ? readText(new File(into, LICENSE)) : "", size(into));
    }

    /** 이 언어의 팩이 설치되어 있는지 (파일이 있는지만 본다. 키보드가 입력란마다 부른다). */
    public static boolean isInstalled(File filesDir, String lang) {
        File dir = dir(filesDir, lang);
        return new File(dir, MANIFEST).isFile() && new File(dir, DICT).isFile();
    }

    /** 설치된 팩의 정보. 없으면 null. 화면 스레드에서 불러도 된다 (사전은 읽지 않는다). */
    public static Info installed(File filesDir, String lang) {
        File dir = dir(filesDir, lang), m = new File(dir, MANIFEST);
        if (!m.isFile() || !new File(dir, DICT).isFile()) return null;
        try {
            File lic = new File(dir, LICENSE);
            Info info = new Info(readProperties(m, "언어 팩"), lic.isFile() ? readText(lic) : "", size(dir));
            return lang.equals(info.lang) ? info : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static void remove(File filesDir, String lang) {
        synchronized (LOCK) {
            deleteTree(dir(filesDir, lang));
            changes++;
        }
    }

    /** 설치된 한자 사전을 메모리 맵으로 연다 (파일 전체를 읽지 않으므로 화면 스레드에서 불러도 된다). 없거나 깨졌으면 null. */
    public static HanjaDictionary openHanja(File filesDir) {
        File f = new File(dir(filesDir, HANJA), DICT);
        if (!f.isFile()) return null;
        try {
            return HanjaDictionary.open(f);
        } catch (IOException e) {
            return null;
        }
    }

    /** 설치된 팩의 사전을 읽는다. 없거나 깨졌으면 null. 백그라운드 스레드에서 부른다. */
    public static ConversionDictionary load(File filesDir, String lang) {
        synchronized (LOCK) {
            File f = new File(dir(filesDir, lang), DICT);
            if (!f.isFile()) return null;
            try (InputStream in = new FileInputStream(f)) {
                return ConversionDictionary.load(in);
            } catch (IOException | RuntimeException e) {
                return null;
            }
        }
    }
}
