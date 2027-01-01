package com.alternative_studios.newswipe.cjk;

import com.alternative_studios.newswipe.L;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.channels.FileChannel;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 일본어·중국어 변환 사전: 읽기(중국어는 병음 음절을 '로 이은 것 "ni'hao", 일본어는 히라가나 "きょう")마다
 * 바꿔 쓸 글자들과 그 비용(작을수록 자주 쓴다)을 담는다. dict/build/build_cjk_pack.py가 만든다.
 *
 * <p>형식 (빅 엔디언):
 * <pre>
 *   "NSC1"  u32 키 수 N  u32 키 영역 길이  u32 값 영역 길이
 *   i32[N+1] 키 시작 위치   i32[N+1] 값 시작 위치
 *   키 영역: 읽기(UTF-8)를 바이트 순서로 정렬해 이어 붙인 것
 *   값 영역: 키마다 {u8 비용, u8 길이, 글자(UTF-8)}를 비용이 작은 순서로
 * </pre>
 * 설치된 파일은 읽기 전용으로 매핑하고 절대 위치로 읽어 여러 조회가 위치를 공유하지 않는다.
 */
public final class ConversionDictionary {
    static final int MAGIC = 0x4E534331;   // "NSC1"
    /** 받아들이는 크기 상한 (팩 하나는 수 MB이므로 넉넉하다). */
    static final int MAX_KEYS = 4_000_000, MAX_BLOB = 64 << 20;

    private final IntBuffer keyOff, valOff;
    private final ByteBuffer keys, vals;

    /** 글자 하나와 그 비용. */
    public static final class Entry {
        public final String text;
        public final int cost;

        Entry(String text, int cost) {
            this.text = text;
            this.cost = cost;
        }
    }

    private ConversionDictionary(IntBuffer keyOff, IntBuffer valOff, ByteBuffer keys, ByteBuffer vals) {
        this.keyOff = keyOff;
        this.valOff = valOff;
        this.keys = keys;
        this.vals = vals;
    }

    static ConversionDictionary open(File file) throws IOException {
        try (FileInputStream stream = new FileInputStream(file)) {
            FileChannel channel = stream.getChannel();
            long size = channel.size();
            if (size < 24 || size > CjkPack.MAX_DICT) throw damaged();
            return parse(channel.map(FileChannel.MapMode.READ_ONLY, 0, size));
        }
    }

    /** Test and tooling streams have no reliable length. Never allocate from header counts. */
    public static ConversionDictionary load(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] block = new byte[8192];
        for (int count; (count = in.read(block)) != -1;) {
            if (out.size() + count > CjkPack.MAX_DICT) throw damaged();
            out.write(block, 0, count);
        }
        return parse(ByteBuffer.wrap(out.toByteArray()));
    }

    private static IOException damaged() {
        return new IOException(L.t("변환 사전이 깨졌습니다", "The conversion dictionary is damaged"));
    }

    private static ByteBuffer section(ByteBuffer data, int length) {
        ByteBuffer view = data.slice();
        view.limit(length);
        data.position(data.position() + length);
        return view;
    }

    private static ConversionDictionary parse(ByteBuffer d) throws IOException {
        if (d.remaining() < 24 || d.getInt() != MAGIC) throw damaged();
        int n = d.getInt(), kl = d.getInt(), vl = d.getInt();
        if (n < 0 || n > MAX_KEYS || kl < 0 || kl > MAX_BLOB || vl < 0 || vl > MAX_BLOB) {
            throw new IOException(L.t("변환 사전의 크기가 잘못되었습니다", "The conversion dictionary size is invalid"));
        }
        if (8L * (n + 1) + kl + vl != d.remaining()) throw damaged();
        IntBuffer ko = section(d, 4 * (n + 1)).asIntBuffer();
        IntBuffer vo = section(d, 4 * (n + 1)).asIntBuffer();
        ByteBuffer keys = section(d, kl), vals = section(d, vl);
        if (ko.get(0) != 0 || vo.get(0) != 0 || ko.get(n) != kl || vo.get(n) != vl) throw damaged();
        for (int i = 0; i < n; i++) {
            if (ko.get(i) > ko.get(i + 1) || vo.get(i) > vo.get(i + 1)) throw damaged();
        }
        ConversionDictionary dict = new ConversionDictionary(ko, vo, keys, vals);
        for (int i = 0; i + 1 < n; i++) {
            if (dict.compareKeys(i, i + 1) >= 0) throw new IOException(L.t("변환 사전의 순서가 맞지 않습니다", "The conversion dictionary is out of order"));
        }
        for (int i = 0; i < n; i++) dict.checkValues(i);
        return dict;
    }

    private void checkValues(int i) throws IOException {
        int p = valOff.get(i), end = valOff.get(i + 1);
        while (p < end) {
            if (p + 2 > end) throw new IOException(L.t("변환 사전이 깨졌습니다", "The conversion dictionary is damaged"));
            int len = vals.get(p + 1) & 0xFF;
            p += 2 + len;
            if (len == 0 || p > end) throw new IOException(L.t("변환 사전이 깨졌습니다", "The conversion dictionary is damaged"));
        }
    }

    public int size() {
        return keyOff.limit() - 1;
    }

    /** 사전이 쓰는 메모리 (바이트, 대략). */
    public long bytes() {
        return keys.limit() + vals.limit() + 8L * keyOff.limit();
    }

    static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    /** i번째 키와 q를 바이트 순서로 비교한다 (q가 i번째 키의 앞부분이면 음수). */
    private int compare(int i, byte[] q) {
        int a = keyOff.get(i), al = keyOff.get(i + 1) - a;
        int n = Math.min(al, q.length);
        for (int j = 0; j < n; j++) {
            int c = (keys.get(a + j) & 0xFF) - (q[j] & 0xFF);
            if (c != 0) return c;
        }
        return al - q.length;
    }

    private int compareKeys(int i, int j) {
        int a = keyOff.get(i), al = keyOff.get(i + 1) - a, b = keyOff.get(j), bl = keyOff.get(j + 1) - b;
        int n = Math.min(al, bl);
        for (int k = 0; k < n; k++) {
            int c = (keys.get(a + k) & 0xFF) - (keys.get(b + k) & 0xFF);
            if (c != 0) return c;
        }
        return al - bl;
    }

    /** q 이상인 첫 키의 번호 (없으면 size()). */
    public int lowerBound(byte[] q) {
        int lo = 0, hi = size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (compare(mid, q) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    /** q와 똑같은 키의 번호. 없으면 -1. */
    public int find(byte[] q) {
        int i = lowerBound(q);
        return i < size() && compare(i, q) == 0 ? i : -1;
    }

    /** i번째 키가 q로 시작하는지. */
    public boolean startsWith(int i, byte[] q) {
        if (i < 0 || i >= size()) return false;
        int a = keyOff.get(i);
        if (keyOff.get(i + 1) - a < q.length) return false;
        for (int j = 0; j < q.length; j++) if (keys.get(a + j) != q[j]) return false;
        return true;
    }

    /** i번째 키가 q로 시작하고, 그 뒤가 비었거나 sep 바이트인지 (병음 음절 경계). */
    public boolean startsWithUnit(int i, byte[] q, byte sep) {
        if (!startsWith(i, q)) return false;
        int len = keyOff.get(i + 1) - keyOff.get(i);
        return len == q.length || keys.get(keyOff.get(i) + q.length) == sep;
    }

    /** i번째 키가 q와 똑같은지 (문자열로 바꾸지 않고 비교한다). */
    public boolean isKey(int i, byte[] q) {
        return startsWith(i, q) && keyOff.get(i + 1) - keyOff.get(i) == q.length;
    }

    /** q로 시작하는 키가 하나라도 있는지. */
    public boolean hasPrefix(byte[] q) {
        return startsWith(lowerBound(q), q);
    }

    /** i번째 키의 길이 (UTF-8 바이트). 문자열을 만들지 않고 키 길이를 견줄 때 쓴다. */
    public int keyByteLength(int i) {
        return keyOff.get(i + 1) - keyOff.get(i);
    }

    /** i번째 키의 읽기. */
    public String key(int i) {
        return text(keys, keyOff.get(i), keyOff.get(i + 1) - keyOff.get(i));
    }

    /** i번째 키의 가장 작은 비용. */
    public int bestCost(int i) {
        return valOff.get(i) < valOff.get(i + 1) ? vals.get(valOff.get(i)) & 0xFF : 255;
    }

    /** i번째 키의 글자들을 비용 순서로 out에 더한다 (max개까지). */
    public void entries(int i, List<Entry> out, int max) {
        int p = valOff.get(i), end = valOff.get(i + 1), n = 0;
        while (p < end && n < max) {
            int cost = vals.get(p) & 0xFF, len = vals.get(p + 1) & 0xFF;
            out.add(new Entry(text(vals, p + 2, len), cost));
            p += 2 + len;
            n++;
        }
    }

    /** i번째 키의 첫(가장 자주 쓰는) 글자. */
    public String firstText(int i) {
        int p = valOff.get(i);
        return text(vals, p + 2, vals.get(p + 1) & 0xFF);
    }

    private static String text(ByteBuffer data, int start, int length) {
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) bytes[i] = data.get(start + i);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    // ---------------------------------------------------------------- 만들기 (테스트·도구용)

    /** 정렬된 키와 값으로 사전 파일을 만든다 (단위 테스트에서 쓴다). 키는 서로 달라야 한다. */
    static byte[] build(java.util.Map<String, List<Entry>> data) {
        List<byte[]> ks = new java.util.ArrayList<>();
        for (String k : data.keySet()) ks.add(utf8(k));
        ks.sort((x, y) -> {
            int n = Math.min(x.length, y.length);
            for (int i = 0; i < n; i++) {
                int c = (x[i] & 0xFF) - (y[i] & 0xFF);
                if (c != 0) return c;
            }
            return x.length - y.length;
        });
        java.io.ByteArrayOutputStream kb = new java.io.ByteArrayOutputStream(), vb = new java.io.ByteArrayOutputStream();
        int[] ko = new int[ks.size() + 1], vo = new int[ks.size() + 1];
        for (int i = 0; i < ks.size(); i++) {
            byte[] k = ks.get(i);
            kb.write(k, 0, k.length);
            List<Entry> es = new java.util.ArrayList<>(data.get(new String(k, StandardCharsets.UTF_8)));
            es.sort((a, b) -> a.cost - b.cost);
            for (Entry e : es) {
                byte[] t = utf8(e.text);
                vb.write(Math.max(0, Math.min(255, e.cost)));
                vb.write(t.length);
                vb.write(t, 0, t.length);
            }
            ko[i + 1] = kb.size();
            vo[i + 1] = vb.size();
        }
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream d = new java.io.DataOutputStream(out)) {
            d.writeInt(MAGIC);
            d.writeInt(ks.size());
            d.writeInt(kb.size());
            d.writeInt(vb.size());
            for (int v : ko) d.writeInt(v);
            for (int v : vo) d.writeInt(v);
            kb.writeTo(d);
            vb.writeTo(d);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.toByteArray();
    }

    static Entry entry(String text, int cost) {
        return new Entry(text, cost);
    }
}
