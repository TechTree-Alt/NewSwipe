package com.alternative_studios.newswipe;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * 프리셋을 한 줄 글자로 바꾸고 되돌린다: 메신저·메모·GitHub 이슈에 붙여 넣어 주고받을 수 있게.
 *
 * <p>형식: {@link #PREFIX} 다음에 프리셋 JSON(UTF-8)을 zlib으로 압축해 URL-safe Base64(채움 문자 없이)로 쓴 것.
 * 예: {@code NewSwipe-Preset:eJyrVkrOz...}. 읽을 때는 앞뒤에 다른 글이 있거나, 메신저가 줄을 바꿔 넣거나 띄어 써도 된다.
 * GitHub의 프리셋 워크플로(tools/presets.py)도 같은 형식을 읽는다.
 *
 * <p>Android API를 쓰지 않아 순수 JUnit으로 시험한다.
 */
final class PresetCode {
    private PresetCode() {
    }

    static final String PREFIX = "NewSwipe-Preset:";
    /** 풀었을 때 이보다 크면 읽지 않는다 (프리셋은 보통 몇 KB다). */
    static final int MAX_JSON = 1 << 20;

    /** JSON을 한 줄 글자로. */
    static String encode(String json) {
        byte[] in = json.getBytes(StandardCharsets.UTF_8);
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            d.setInput(in);
            d.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(in.length / 3 + 16);
            byte[] buf = new byte[4096];
            while (!d.finished()) out.write(buf, 0, d.deflate(buf));
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
        } finally {
            d.end();
        }
    }

    /** 글에 프리셋 코드가 들어 있는지. */
    static boolean contains(String text) {
        return text != null && text.contains(PREFIX);
    }

    /**
     * 글에서 프리셋 코드를 찾아 JSON으로 되돌린다. 코드가 없으면 null.
     * 코드 안에 줄바꿈·띄어쓰기가 끼어 있어도 되고, 코드 뒤에 다른 글(다음 줄의 영어 낱말 등)이 이어져도 된다: 띄어 쓴 조각을 하나씩
     * 이어 붙여 보며 압축이 온전히 끝나는 데까지만 쓴다.
     *
     * @throws IllegalArgumentException 코드가 깨졌거나 너무 클 때 (메시지는 화면에 보인다)
     */
    static String decode(String text) {
        if (text == null) return null;
        int at = text.indexOf(PREFIX);
        if (at < 0) return null;
        java.util.List<String> pieces = new java.util.ArrayList<>();
        StringBuilder piece = new StringBuilder();
        for (int i = at + PREFIX.length(); i < text.length() && pieces.size() < MAX_PIECES; i++) {
            char c = text.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') {
                piece.append(c);
            } else if (c == '+' || c == '/') {
                piece.append(c == '+' ? '-' : '_');   // 일반 Base64로 바뀌어 왔어도 읽는다
            } else if (c == '=') {
                // 채움 문자: 건너뛴다
            } else if (Character.isWhitespace(c)) {
                if (piece.length() > 0) pieces.add(piece.toString());
                piece.setLength(0);
            } else {
                break;   // 코드가 끝났다 (뒤에 다른 글)
            }
        }
        if (piece.length() > 0) pieces.add(piece.toString());
        StringBuilder b64 = new StringBuilder();
        for (String p : pieces) {
            b64.append(p);
            String json = inflate(b64);
            if (json != null) return json;
        }
        throw new IllegalArgumentException(broken());
    }

    /** 이어 붙일 조각의 최대 수 (코드 뒤에 긴 글이 이어져도 오래 걸리지 않게). */
    private static final int MAX_PIECES = 200;

    /** b64를 풀어 압축이 온전히 끝나면 그 글, 아직 덜 왔거나 깨졌으면 null. 너무 크면 IllegalArgumentException. */
    private static String inflate(CharSequence b64) {
        if (b64.length() % 4 == 1) return null;
        byte[] packed;
        try {
            packed = Base64.getUrlDecoder().decode(b64.toString());
        } catch (IllegalArgumentException e) {
            return null;
        }
        Inflater inf = new Inflater();
        try {
            inf.setInput(packed);
            ByteArrayOutputStream out = new ByteArrayOutputStream(packed.length * 4);
            byte[] buf = new byte[8192];
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) return null;
                out.write(buf, 0, n);
                if (out.size() > MAX_JSON) throw new IllegalArgumentException(L.t("프리셋이 너무 큽니다", "The preset is too large"));
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (DataFormatException e) {
            return null;
        } finally {
            inf.end();
        }
    }

    private static String broken() {
        return L.t("프리셋 코드가 손상되었습니다. 처음부터 끝까지 빠짐없이 복사했는지 확인해 주세요",
                "The preset code is damaged. Make sure you copied all of it");
    }
}
