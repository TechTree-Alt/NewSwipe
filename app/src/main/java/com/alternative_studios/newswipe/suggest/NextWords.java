package com.alternative_studios.newswipe.suggest;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * 다음 단어 사전 (dict/build/build_ko_model.py가 만든 NSN1 파일): 앞 단어마다 그 뒤에 자주 오는 단어와 확률 P(다음|앞).
 * 단어는 단어 사전({@link WordDictionary})의 번호로 가리키므로, 같은 빌드에서 만든 단어 사전과 함께 써야 한다.
 * 단어 사전 점수를 확률로 되돌리는 기준도 담고 있다 ({@link #unigram}).
 */
public final class NextWords implements WordGroups {
    private final int[] prev;      // 앞 단어 번호 (오름차순)
    private final int[] start;     // 앞 단어 g의 다음 단어 = next[start[g] .. start[g+1])
    private final byte[] lambda;   // 앞 단어마다 다음 단어 사전을 믿는 정도 (Witten-Bell, ×255)
    private final int[] next;      // 다음 단어 번호 (앞 단어 안에서 오름차순)
    private final byte[] q;        // round(-ln P × 4)
    private final double[] uni = new double[256];   // 단어 사전 점수 → 단어 확률

    private NextWords(int[] prev, int[] start, byte[] lambda, int[] next, byte[] q, float lnTop, float lnBottom) {
        this.prev = prev;
        this.start = start;
        this.lambda = lambda;
        this.next = next;
        this.q = q;
        fillUnigram(uni, lnTop, lnBottom);
    }

    /** 단어 사전 점수(1~255)를 단어 확률로 되돌리는 표 (build_ko_dict.write_nsd1의 양자화를 거꾸로). */
    static void fillUnigram(double[] out, double lnTop, double lnBottom) {
        for (int s = 0; s < 256; s++) {
            double ln = lnBottom + (Math.max(s, 1) - 1) * (lnTop - lnBottom) / 254.0;
            out[s] = Math.max(Math.exp(ln) - 1, 0.01) / 1e6;
        }
    }

    /**
     * NSN1 (dict/build/build_ko_model.py)과 NSN2 (dict/build/pack_assets.py, 앱에 든 사전)를 읽는다. 머리는 같고, NSN2는 같은
     * 값을 열마다 모아 둔다: 앞 단어 번호 차이 ×묶음 | 다음 단어 수 ×묶음 | λ ×묶음 | 묶음마다 첫 다음 단어 번호 ×묶음 |
     * 나머지 다음 단어의 번호 차이 ×(쌍 - 묶음) | P ×쌍. NSN3는 NSN2와 같되 묶음마다 첫 번호를 u24로 바이트 자리마다 모으고
     * (낮은 바이트 ×묶음, 가운데 ×묶음, 높은 ×묶음), P를 묶음마다 첫 다음 단어의 P ×묶음 | 나머지의 P ×(쌍 - 묶음)으로 나눠 둔다.
     * 앱에 든 파일은 zlib으로 압축되어 있다 ({@link WordDictionary#open}).
     *
     * @param dictSize 함께 쓸 단어 사전의 단어 수. 파일이 다른 사전으로 만들어졌으면 IOException.
     */
    public static NextWords load(InputStream in, int dictSize) throws IOException {
        try (DataInputStream d = new DataInputStream(WordDictionary.open(in))) {
            return readNextWords(d, dictSize);
        }
    }

    private static NextWords readNextWords(DataInputStream d, int dictSize) throws IOException {
        byte[] magic = new byte[4];
        d.readFully(magic);
        if (magic[0] != 'N' || magic[1] != 'S' || magic[2] != 'N' || magic[3] < '1' || magic[3] > '3') {
            throw new IOException("bad next");
        }
        boolean columns = magic[3] != '1', planes = magic[3] == '3';
        int words = Integer.reverseBytes(d.readInt());
        float top = Float.intBitsToFloat(Integer.reverseBytes(d.readInt()));
        float bottom = Float.intBitsToFloat(Integer.reverseBytes(d.readInt()));
        int groups = Integer.reverseBytes(d.readInt());
        int pairs = Integer.reverseBytes(d.readInt());
        if (words != dictSize) throw new IOException("next: dictionary mismatch");
        if (groups < 0 || pairs < 0 || groups > words || pairs > (4 << 20) || !(top > bottom)) {
            throw new IOException("bad next");
        }
        int[] prev = new int[groups];
        int[] start = new int[groups + 1];
        byte[] lambda = new byte[groups];
        int[] next = new int[pairs];
        int h = 0, k = 0;
        for (int g = 0; g < groups; g++) {
            h += varint(d);
            if (h < 0 || h >= words || (g > 0 && h <= prev[g - 1])) throw new IOException("bad next");
            prev[g] = h;
            if (columns) continue;
            lambda[g] = d.readByte();
            k = readNext(d, next, k, varint(d), words, 0, false);
            start[g + 1] = k;
        }
        if (columns) {
            for (int g = 0; g < groups; g++) {
                int n = varint(d);
                if (n <= 0 || k + n > pairs) throw new IOException("bad next");
                k += n;
                start[g + 1] = k;
            }
            d.readFully(lambda);
            if (planes) {   // 묶음마다 첫 번호: 낮은 바이트들, 가운데 바이트들, 높은 바이트들
                for (int shift = 0; shift < 24; shift += 8) {
                    for (int g = 0; g < groups; g++) next[start[g]] |= d.readUnsignedByte() << shift;
                }
            }
            for (int g = 0; g < groups; g++) {   // 묶음마다 첫 번호
                int first = planes ? next[start[g]] : varint(d);
                if (first < 0 || first >= words) throw new IOException("bad next");
                next[start[g]] = first;
            }
            for (int g = 0; g < groups; g++) {   // 나머지는 첫 번호에서 이어지는 차이
                readNext(d, next, start[g] + 1, start[g + 1] - start[g] - 1, words, next[start[g]], true);
            }
        }
        if (k != pairs) throw new IOException("bad next");
        byte[] q = new byte[pairs];
        if (planes) {   // 묶음마다 첫 다음 단어의 P들, 그다음 나머지의 P들
            for (int g = 0; g < groups; g++) q[start[g]] = d.readByte();
            for (int g = 0; g < groups; g++) d.readFully(q, start[g] + 1, start[g + 1] - start[g] - 1);
        } else {
            d.readFully(q);
        }
        return new NextWords(prev, start, lambda, next, q, top, bottom);
    }

    /**
     * 다음 단어 n개를 번호 차이로 읽어 next[k..]에 쓰고 끝 위치를 돌려준다 (번호는 오름차순). w는 앞 번호: 묶음의 처음부터면 0
     * (afterFirst = false, n은 1 이상), 묶음의 첫 번호를 따로 읽었으면 그 번호 (afterFirst = true, n은 0일 수 있다).
     */
    private static int readNext(DataInputStream d, int[] next, int k, int n, int words, int w, boolean afterFirst)
            throws IOException {
        if (n < (afterFirst ? 0 : 1) || k + n > next.length) throw new IOException("bad next");
        for (int i = 0; i < n; i++) {
            int before = w;
            w += varint(d);
            if (w < 0 || w >= words || ((i > 0 || afterFirst) && w <= before)) throw new IOException("bad next");
            next[k++] = w;
        }
        return k;
    }

    private static int varint(DataInputStream d) throws IOException {
        int v = 0;
        for (int shift = 0; shift < 32; shift += 7) {
            int b = d.readUnsignedByte();
            v |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return v;
        }
        throw new IOException("bad next");
    }

    /** 단어 사전 점수의 단어 확률 P(w). */
    public double unigram(int score) {
        return uni[score & 0xFF];
    }

    /** 앞 단어의 묶음 번호. 다음 단어 정보가 없으면 -1. */
    public int group(int prevId) {
        int lo = 0, hi = prev.length - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (prev[mid] < prevId) lo = mid + 1;
            else if (prev[mid] > prevId) hi = mid - 1;
            else return mid;
        }
        return -1;
    }

    /** 앞 단어 묶음 수. */
    public int groups() {
        return prev.length;
    }

    /** 묶음 g의 앞 단어 번호. */
    public int head(int g) {
        return prev[g];
    }

    public double lambda(int g) {
        return (lambda[g] & 0xFF) / 255.0;
    }

    public int from(int g) {
        return start[g];
    }

    public int to(int g) {
        return start[g + 1];
    }

    public int word(int i) {
        return next[i];
    }

    /** 단어 쌍 i의 P(다음|앞). */
    public double prob(int i) {
        return Math.exp(-(q[i] & 0xFF) / 4.0);
    }

    /** 묶음 g 안에서 단어 w의 단어 쌍 번호. 없으면 -1. */
    public int find(int g, int w) {
        int lo = start[g], hi = start[g + 1] - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (next[mid] < w) lo = mid + 1;
            else if (next[mid] > w) hi = mid - 1;
            else return mid;
        }
        return -1;
    }

    /** 단어 쌍 k의 다음 단어 번호. */
    public int wordAt(int k) {
        return next[k];
    }

    /** 묶음 g의 단어 쌍 번호가 끝나는 곳 (이 번호 앞까지). */
    public int groupEnd(int g) {
        return start[g + 1];
    }

    /** 묶음 g 안에서 번호가 from 이상인 첫 단어 쌍 번호 (구간 [from, to)의 단어를 훑을 때). */
    public int lowerBound(int g, int w) {
        int lo = start[g], hi = start[g + 1];
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (next[mid] < w) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    public int pairs() {
        return next.length;
    }
}
