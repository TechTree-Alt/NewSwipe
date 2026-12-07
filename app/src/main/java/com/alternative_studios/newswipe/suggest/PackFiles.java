package com.alternative_studios.newswipe.suggest;

import com.alternative_studios.newswipe.L;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Properties;

/** 사전 팩({@link DictionaryPack})과 일본어·중국어 언어 팩(cjk.CjkPack)이 함께 쓰는 파일 도우미. */
public final class PackFiles {
    private PackFiles() {
    }

    /** 팩을 가져올 수 없는 이유 (사용자에게 그대로 보여 준다). */
    public static class InvalidPackException extends IOException {
        public InvalidPackException(String message) {
            super(message);
        }
    }

    /** zip 안에 같은 이름의 파일이 두 번 나오면 받지 않는다. 처음이면 true. */
    public static boolean check(boolean seen, String name) throws InvalidPackException {
        if (seen) throw new InvalidPackException(L.t(name + "이(가) 두 번 들어 있습니다", name + " appears twice"));
        return true;
    }

    /** in을 to에 쓴다. max 바이트를 넘으면 멈추고 InvalidPackException을 던진다. */
    public static void copyLimited(InputStream in, File to, long max) throws IOException {
        byte[] buf = new byte[16 * 1024];
        long total = 0;
        try (OutputStream out = new FileOutputStream(to)) {
            for (int n; (n = in.read(buf)) > 0; ) {
                total += n;
                if (total > max) throw new InvalidPackException(L.t(to.getName() + "이(가) 너무 큽니다", to.getName() + " is too large"));
                out.write(buf, 0, n);
            }
        }
    }

    /** 파일의 SHA-256 (소문자 16진수). */
    public static String sha256(File f) throws IOException {
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[16 * 1024];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder(64);
        for (byte b : md.digest()) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        return sb.toString();
    }

    /** UTF-8 properties 파일을 읽는다. what = 깨졌을 때 보일 팩 이름 ("사전 팩"·"언어 팩"). */
    public static Properties readProperties(File f, String what) throws IOException {
        Properties p = new Properties();
        try (InputStreamReader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IllegalArgumentException e) {
            throw new InvalidPackException(L.t(what + " 정보(" + f.getName() + ")를 읽지 못했습니다",
                    "Couldn't read the pack info (" + f.getName() + ")"));
        }
        return p;
    }

    public static String readText(File f) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
        }
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    /** 숫자가 아니거나 없으면 0. */
    public static int parseInt(String s) {
        try {
            return s == null ? 0 : Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 폴더 안 파일들의 크기 합 (하위 폴더는 세지 않는다). */
    public static long size(File dir) {
        long n = 0;
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) n += f.length();
        return n;
    }

    public static void deleteTree(File f) {
        File[] fs = f.listFiles();
        if (fs != null) for (File c : fs) deleteTree(c);
        f.delete();
    }
}
