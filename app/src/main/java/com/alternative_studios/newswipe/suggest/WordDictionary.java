package com.alternative_studios.newswipe.suggest;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

/**
 * 단어 사전 (dict/build/build_*_dict.py가 만든 NSD1 파일).
 * 단어는 유니코드 순으로 정렬되어 있어 접두사에 맞는 단어가 한 구간에 모인다.
 * 메모리에는 글자 배열 하나, 시작 위치 배열, 점수 배열만 둔다.
 */
public final class WordDictionary {
    private final char[] chars;
    private final int[] offsets;   // 단어 i = chars[offsets[i] .. offsets[i+1])
    private final byte[] scores;
    private final int count;
    /** correct()가 살펴볼 단어 (점수가 min 이상인 것, 사전 순서 그대로). 처음 쓸 때 만든다. */
    private static final class Strong {
        final int min;
        final int[] words;

        Strong(int min, int[] words) {
            this.min = min;
            this.words = words;
        }
    }

    private volatile Strong strong;

    /** 글자 수별로 모은, 점수가 min 이상인 단어 번호 (오름차순). 자동 수정이 사전 전체를 훑지 않게 한다. */
    private static final class ByLength {
        final int min;
        final int[][] ids;   // ids[글자 수]

        ByLength(int min, int[][] ids) {
            this.min = min;
            this.ids = ids;
        }
    }

    private volatile ByLength byLength;

    /** 글자 수가 MAX_LEN_INDEX 이하인 단어만 담는다 (자동 수정은 24글자 넘는 말을 보지 않는다). */
    static final int MAX_LEN_INDEX = 24;

    /**
     * 점수가 minScore 이상인 단어 번호를 글자 수별로 (오름차순). ids[n] = n글자 단어. 처음 쓸 때 만든다 (사전 팩 41만 개 중
     * 9만 개쯤, 0.4MB).
     */
    int[][] idsByLength(int minScore) {
        ByLength b = byLength;
        if (b != null && b.min == minScore) return b.ids;
        int[] n = new int[MAX_LEN_INDEX + 1];
        for (int i = 0; i < count; i++) {
            int len = offsets[i + 1] - offsets[i];
            if ((scores[i] & 0xFF) >= minScore && len <= MAX_LEN_INDEX) n[len]++;
        }
        int[][] ids = new int[MAX_LEN_INDEX + 1][];
        for (int len = 0; len <= MAX_LEN_INDEX; len++) ids[len] = new int[n[len]];
        int[] at = new int[MAX_LEN_INDEX + 1];
        for (int i = 0; i < count; i++) {
            int len = offsets[i + 1] - offsets[i];
            if ((scores[i] & 0xFF) >= minScore && len <= MAX_LEN_INDEX) ids[len][at[len]++] = i;
        }
        byLength = new ByLength(minScore, ids);
        return ids;
    }

    private WordDictionary(char[] chars, int[] offsets, byte[] scores) {
        this.chars = chars;
        this.offsets = offsets;
        this.scores = scores;
        this.count = scores.length;
    }

    /**
     * 사전 파일을 읽을 스트림. 앱에 든 사전·이모지 목록은 dict/build/pack_assets.py가 zlib으로 미리 압축해 두었으므로, zlib
     * 머리로 시작하면 풀어 읽는다 (사전 팩의 파일은 압축되어 있지 않다). 예전에 APK가 압축해 두었을 때 AssetManager가 하던
     * 풀기를 여기서 한다.
     */
    public static InputStream open(InputStream in) throws IOException {
        InputStream b = new BufferedInputStream(in, 16 * 1024);
        b.mark(2);
        int c0 = b.read(), c1 = b.read();
        b.reset();
        if (c0 == 0x78 && c1 >= 0 && ((c0 << 8) | c1) % 31 == 0) return new BufferedInputStream(new Inflating(b), 16 * 1024);
        return b;
    }

    /** 입력을 16KB씩 읽는 풀기 (기본은 512바이트씩). 닫을 때 Inflater의 네이티브 메모리를 바로 놓는다. */
    private static final class Inflating extends InflaterInputStream {
        Inflating(InputStream in) {
            super(in, new Inflater(), 16 * 1024);
        }

        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                inf.end();
            }
        }
    }

    /**
     * NSD1 (dict/build/build_*_dict.py, 사전 팩): "NSD1" | u32 단어 수 | u32 본문 크기 | 단어마다 (u8 앞 단어와 같은 접두사
     * 길이, u8 꼬리 길이, u8 점수, 꼬리 글자 UTF-16LE).
     * NSD2 (dict/build/pack_assets.py, 앱에 든 사전): "NSD2" | u32 단어 수 n | u32 꼬리 글자 수 c | u8 글자 배치 |
     * 접두사 길이 ×n | 꼬리 길이 ×n | 점수 ×n | 꼬리 글자 (배치 0: UTF-16LE, 1: 낮은 바이트 c개 다음 높은 바이트 c개,
     * 2: u16 글자 종류 m | u8 k (0이면 256) | 글자 ×m (UTF-16LE, 많이 나오는 차례) | u32 부호 바이트 수 | 글자마다 번호 r:
     * r &lt; k면 한 바이트 r, 아니면 두 바이트 k + (r-k)/256, (r-k)%256).
     * 배치에 0x80이 더해져 있으면 접두사 길이 ×n | 꼬리 길이 ×n 대신 u8 짝 수 p (0이면 256) | (접두사 길이, 꼬리 길이) ×p |
     * 짝 번호 ×n 이다.
     * 같은 값을 열마다 모아 더 잘 압축된다. 한글은 배치 2로 음절 대부분이 한 바이트가 된다.
     */
    public static WordDictionary load(InputStream in) throws IOException {
        try (DataInputStream d = new DataInputStream(open(in))) {
            return readDictionary(d);
        }
    }

    private static WordDictionary readDictionary(DataInputStream d) throws IOException {
        byte[] magic = new byte[4];
        d.readFully(magic);
        if (magic[0] != 'N' || magic[1] != 'S' || magic[2] != 'D' || (magic[3] != '1' && magic[3] != '2')) {
            throw new IOException("bad dictionary");
        }
        int n = Integer.reverseBytes(d.readInt());
        int size = Integer.reverseBytes(d.readInt());   // NSD1: 본문 바이트, NSD2: 꼬리 글자 수
        return magic[3] == '1' ? loadNsd1(d, n, size) : loadNsd2(d, n, size);
    }

    private static WordDictionary loadNsd1(DataInputStream d, int n, int blob) throws IOException {
        if (n < 0 || blob < 0 || blob > (16 << 20) || n > blob / 3) throw new IOException("bad dictionary");
        byte[] raw = new byte[blob];
        d.readFully(raw);

        // 먼저 풀어 쓴 전체 길이를 세어 딱 맞는 배열을 한 번만 잡는다 (늘리고 다시 자르는 복사가 없다).
        long total = 0;
        for (int i = 0, q = 0; i < n; i++) {
            if (q + 3 > blob) throw new IOException("bad dictionary");
            int tail = raw[q + 1] & 0xFF;
            total += (raw[q] & 0xFF) + tail;
            q += 3 + 2 * tail;
            if (q > blob) throw new IOException("bad dictionary");
        }
        if (total > (32 << 20)) throw new IOException("bad dictionary");
        char[] buf = new char[(int) total];
        int[] offs = new int[n + 1];
        byte[] sc = new byte[n];
        int len = 0, p = 0, prevStart = 0, prevLen = 0;
        for (int i = 0; i < n; i++) {
            int common = raw[p++] & 0xFF;
            int tail = raw[p++] & 0xFF;
            sc[i] = raw[p++];
            if (common > prevLen) throw new IOException("bad dictionary");
            offs[i] = len;
            System.arraycopy(buf, prevStart, buf, len, common);
            len += common;
            for (int k = 0; k < tail; k++, p += 2) {
                buf[len++] = (char) ((raw[p] & 0xFF) | ((raw[p + 1] & 0xFF) << 8));
            }
            prevStart = offs[i];
            prevLen = len - offs[i];
        }
        offs[n] = len;
        return new WordDictionary(buf, offs, sc);
    }

    private static WordDictionary loadNsd2(DataInputStream d, int n, int chars) throws IOException {
        int layout = d.readUnsignedByte();
        boolean paired = layout >= 0x80;
        layout &= 0x7F;
        if (n < 0 || chars < 0 || chars > (8 << 20) || n > (16 << 20) / 3 || layout > 2) throw new IOException("bad dictionary");
        byte[] common = new byte[n], tail = new byte[n], sc = new byte[n];
        if (paired) {   // 짝 번호를 common에 읽어 두고 그 자리에서 두 길이로 푼다
            int p = d.readUnsignedByte();
            if (p == 0) p = 256;
            byte[] pairs = new byte[2 * p];
            d.readFully(pairs);
            d.readFully(common);
            for (int i = 0; i < n; i++) {
                int at = 2 * (common[i] & 0xFF);
                if (at >= pairs.length) throw new IOException("bad dictionary");
                common[i] = pairs[at];
                tail[i] = pairs[at + 1];
            }
        } else {
            d.readFully(common);
            d.readFully(tail);
        }
        d.readFully(sc);
        char[] table = null;   // 배치 2: 번호 → 글자
        int k = 0;
        if (layout == 2) {
            int m = Short.reverseBytes(d.readShort()) & 0xFFFF;
            k = d.readUnsignedByte();
            if (k == 0) k = 256;
            table = new char[m];
            for (int i = 0; i < m; i++) table[i] = Character.reverseBytes(d.readChar());
        }
        int size = layout == 2 ? Integer.reverseBytes(d.readInt()) : 2 * chars;
        if (size < 0 || size > 2 * chars) throw new IOException("bad dictionary");
        byte[] text = new byte[size];
        d.readFully(text);
        long total = 0, tails = 0;
        for (int i = 0; i < n; i++) {
            total += (common[i] & 0xFF) + (tail[i] & 0xFF);
            tails += tail[i] & 0xFF;
        }
        if (total > (32 << 20) || tails != chars) throw new IOException("bad dictionary");
        // 글자 c의 낮은·높은 바이트: 배치 0은 text[2c]·text[2c+1], 배치 1은 text[c]·text[chars+c]. 배치 2에서 c는 부호 바이트 위치다.
        int loStep = layout == 0 ? 2 : 1, hiAt = layout == 0 ? 1 : chars;
        char[] buf = new char[(int) total];
        int[] offs = new int[n + 1];
        int len = 0, c = 0, prevStart = 0, prevLen = 0;
        for (int i = 0; i < n; i++) {
            int same = common[i] & 0xFF;
            if (same > prevLen) throw new IOException("bad dictionary");
            offs[i] = len;
            System.arraycopy(buf, prevStart, buf, len, same);
            len += same;
            if (table != null) {
                for (int t = tail[i] & 0xFF; t > 0; t--) {
                    if (c >= size) throw new IOException("bad dictionary");
                    int r = text[c++] & 0xFF;
                    if (r >= k) {
                        if (c >= size) throw new IOException("bad dictionary");
                        r = k + ((r - k) << 8) + (text[c++] & 0xFF);
                    }
                    if (r >= table.length) throw new IOException("bad dictionary");
                    buf[len++] = table[r];
                }
            } else {
                for (int t = tail[i] & 0xFF; t > 0; t--, c++) {
                    int at = c * loStep;
                    buf[len++] = (char) ((text[at] & 0xFF) | ((text[at + hiAt] & 0xFF) << 8));
                }
            }
            prevStart = offs[i];
            prevLen = len - offs[i];
        }
        if (table != null && c != size) throw new IOException("bad dictionary");
        offs[n] = len;
        return new WordDictionary(buf, offs, sc);
    }

    public int size() { return count; }

    public String word(int i) { return new String(chars, offsets[i], offsets[i + 1] - offsets[i]); }

    /**
     * 단어 i를 풀지 않고, 자모열 p(자모 종류 비트 pMask, 길이 pn)와 짝이 없는 자모 수의 아래 한계를 어림한다: 한쪽에만 있는
     * 자모 종류의 수와 자모 수의 차이 중 큰 것 (KoreanCorrect.jamoDiff 이하).
     */
    int jamoDiffBound(int i, long pMask, int pn) {
        long m = 0;
        int n = 0;
        for (int k = offsets[i], e = offsets[i + 1]; k < e; k++) {
            char c = chars[k];
            m |= TypoModel.syllableMask(c);
            n += TypoModel.syllableLength(c);
        }
        return Math.max(Long.bitCount(m & ~pMask) + Long.bitCount(pMask & ~m), Math.abs(n - pn));
    }

    /**
     * fuzzyPrefix에서 단어 i(chars[s..e))의 앞 cl자모만 보고 비용이 넘쳤을 때: 그 자모를 담는 앞 음절들로 시작하는 단어는 모두
     * 같은 앞 자모라 같은 비용이므로, 그 덩어리(사전 순서로 이어져 있다)의 마지막 단어 위치를 돌려준다 (to 앞까지).
     */
    private int skipBlock(int i, int s, int e, int cl, int to) {
        int k = 0, nj = 0;
        while (s + k < e && nj < cl) nj += TypoModel.syllableLength(chars[s + k++]);
        if (nj < cl || k == 0) return i;
        // 이 음절들로 시작하는 말 바로 뒤: 열쇠는 chars[s .. s+k)의 마지막 글자를 하나 올린 것 (배열로 옮기지 않고 그 자리에서 비교한다,
        // 추천 한 번에 수십 번 불린다)
        char last = (char) (chars[s + k - 1] + 1);
        int lo = 0, hi = count;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (compareBlock(mid, s, k, last) < 0) lo = mid + 1;
            else hi = mid;
        }
        return Math.max(i, Math.min(lo, to) - 1);
    }

    /** {@link #compare}와 같되 열쇠는 chars[ks .. ks+kl-1) 다음에 last. */
    private int compareBlock(int i, int ks, int kl, char last) {
        int s = offsets[i], e = offsets[i + 1];
        int n = Math.min(e - s, kl);
        for (int k = 0; k < n; k++) {
            int c = chars[s + k] - (k == kl - 1 ? last : chars[ks + k]);
            if (c != 0) return c;
        }
        return (e - s) - kl;
    }

    /** 단어 i를 자모로 풀어 out에 쓰고 길이를 돌려준다 (TypoModel.letters, 글자열을 만들지 않는다). */
    int letters(int i, char[] out) {
        return TypoModel.letters(chars, offsets[i], offsets[i + 1], out);
    }

    public int score(int i) { return scores[i] & 0xFF; }

    /** key보다 작지 않은 첫 단어의 위치. */
    private int lowerBound(char[] key, int keyLen) {
        int lo = 0, hi = count;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (compare(mid, key, keyLen) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    private int compare(int i, String key) {
        int s = offsets[i], e = offsets[i + 1], keyLen = key.length();
        int n = Math.min(e - s, keyLen);
        for (int k = 0; k < n; k++) {
            int c = chars[s + k] - key.charAt(k);
            if (c != 0) return c;
        }
        return (e - s) - keyLen;
    }

    private int compare(int i, char[] key, int keyLen) {
        int s = offsets[i], e = offsets[i + 1];
        int n = Math.min(e - s, keyLen);
        for (int k = 0; k < n; k++) {
            int c = chars[s + k] - key[k];
            if (c != 0) return c;
        }
        return (e - s) - keyLen;
    }

    /**
     * prefix로 시작하는 단어 중 점수가 높은 것을 최대 max개 돌려준다 (점수 내림차순, 같으면 짧은 것 먼저).
     * 한글은 마지막 글자가 덜 만들어진 상태(자음 하나, 받침 없는 음절 등)도 맞춘다.
     * prefix와 똑같은 단어는 뺀다.
     */
    public String[] lookup(String prefix, int max) {
        int[] ids = lookupIds(prefix, max);
        String[] out = new String[ids.length];
        for (int i = 0; i < ids.length; i++) out[i] = word(ids[i]);
        return out;
    }

    /**
     * lookup()과 같지만 단어 번호를 돌려준다. 마지막 글자의 받침이 다음 글자의 첫소리일 수 있으면
     * ('안녕핫'은 '안녕하세요'를 치는 중일 수 있다) 그렇게 읽은 단어도 함께 찾는다.
     */
    public int[] lookupIds(String prefix, int max) {
        int n = prefix.length();
        if (n == 0 || max <= 0) return new int[0];
        // 첫 키(ㄱ, 가 ...)는 구간이 커서(수천 단어) 매번 훑으면 아깝다. 한 글자 입력의 결과는 기억해 둔다.
        if (n == 1) {
            String key = max + ":" + prefix;
            int[] hit;
            synchronized (firstKey) {
                hit = firstKey.get(key);
            }
            if (hit == null) {
                hit = scanIds(prefix, max);
                synchronized (firstKey) {
                    if (firstKey.size() > 512) firstKey.clear();
                    firstKey.put(key, hit);
                }
            }
            return hit.clone();
        }
        return scanIds(prefix, max);
    }

    /** 한 글자 입력의 lookupIds 결과 ("max:글자" → 단어 번호). */
    private final java.util.Map<String, int[]> firstKey = new java.util.HashMap<>();

    private int[] scanIds(String prefix, int max) {
        int n = prefix.length();
        int[] rg = new int[4];
        int nr = ranges(prefix, rg);
        int[] best = new int[max];
        int found = 0;
        for (int r = 0; r < nr; r++) {
            for (int i = rg[2 * r]; i < rg[2 * r + 1]; i++) {
                int len = offsets[i + 1] - offsets[i];
                if (len == n && equalsPrefix(i, prefix)) continue;
                // 삽입 정렬로 상위 max개만 유지
                int sc = scores[i] & 0xFF;
                int pos = found;
                while (pos > 0 && better(i, sc, best[pos - 1])) pos--;
                if (pos >= max) continue;
                int upper = Math.min(found, max - 1);
                for (int k = upper; k > pos; k--) best[k] = best[k - 1];
                best[pos] = i;
                if (found < max) found++;
            }
        }
        return found == max ? best : java.util.Arrays.copyOf(best, found);
    }

    /**
     * prefix로 시작할 수 있는 단어들의 번호 구간을 out에 {처음, 끝(제외)} 쌍으로 넣고 구간 수(0~2)를 돌려준다.
     * 마지막 글자가 덜 만들어진 상태도 맞추고, 받침이 다음 글자 첫소리일 수 있거나 모음을 한 번 더 탭해 이중모음이 될 수 있는
     * 구간도 넣는다 ({@link HangulRange#alternate}). out은 4칸 이상.
     */
    public int ranges(String prefix, int[] out) {
        int nr = 0;
        if (range(prefix, out, 0)) nr++;
        String moved = HangulRange.alternate(prefix);
        if (moved != null && range(moved, out, 2 * nr)) nr++;
        return nr;
    }

    private boolean range(String prefix, int[] out, int at) {
        int n = prefix.length();
        char last = prefix.charAt(n - 1);
        char lo = last, hiEx = (char) (last + 1);
        int[] r = HangulRange.of(last);
        if (r != null) {
            lo = (char) r[0];
            hiEx = (char) (r[1] + 1);
        } else if (last >= 'ㄱ' && last <= 'ㅣ') {
            return false;   // 모음만 있거나 맞출 수 없는 자모
        }
        char[] a = prefix.toCharArray();
        a[n - 1] = lo;
        char[] b = prefix.toCharArray();
        b[n - 1] = hiEx;
        int from = lowerBound(a, n), to = lowerBound(b, n);
        if (from >= to) return false;
        out[at] = from;
        out[at + 1] = to;
        return true;
    }

    /** prefix로 (글자 그대로) 시작하는 단어들의 번호 구간 {처음, 끝(제외)}. prefix와 같은 단어도 들어간다. */
    public int[] prefixRange(String prefix) {
        char[] a = prefix.toCharArray();
        char[] b = java.util.Arrays.copyOf(a, a.length + 1);
        b[a.length] = '\uFFFF';
        return new int[]{lowerBound(a, a.length), lowerBound(b, b.length)};
    }

    /** 단어 i와 w의 글자 수가 같으면 서로 다른 글자 자리의 수, 다르면 -1. */
    int syllablesOff(int i, String w) {
        int from = offsets[i], n = offsets[i + 1] - from;
        if (n != w.length()) return -1;
        int off = 0;
        for (int j = 0; j < n; j++) if (chars[from + j] != w.charAt(j)) off++;
        return off;
    }

    public boolean contains(String word) {
        return indexOf(word) >= 0;
    }

    /** 단어의 번호. 없으면 -1. */
    public int indexOf(String word) {
        if (word.isEmpty()) return -1;
        // 글자를 배열로 옮기지 않고 찾는다 (글자를 칠 때마다 여러 번 불린다)
        int lo = 0, hi = count;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (compare(mid, word) < 0) lo = mid + 1;
            else hi = mid;
        }
        return lo < count && compare(lo, word) == 0 ? lo : -1;
    }

    /** 단어 i의 길이 (UTF-16 단위). */
    public int length(int i) {
        return offsets[i + 1] - offsets[i];
    }

    /** 단어 i의 마지막 글자. */
    public char lastChar(int i) {
        return chars[offsets[i + 1] - 1];
    }

    /**
     * 단어를 글자열로 만들지 않고 읽기: 단어 i는 at(start(i)) .. at(end(i) - 1). 사전 전체를 훑는 모형을 만들 때 단어마다
     * String을 만들면 7만 개(수 MB)의 쓰레기가 생긴다.
     */
    int start(int i) {
        return offsets[i];
    }

    int end(int i) {
        return offsets[i + 1];
    }

    char at(int k) {
        return chars[k];
    }

    /** 단어 하나를 글자열로 만들지 않고 보는 창. {@link #of}로 다른 단어로 옮겨 가며 쓴다 (한 스레드에서만). */
    final class WordView implements CharSequence {
        private int s, e;

        WordView of(int i) {
            s = offsets[i];
            e = offsets[i + 1];
            return this;
        }

        @Override
        public int length() {
            return e - s;
        }

        @Override
        public char charAt(int k) {
            return chars[s + k];
        }

        @Override
        public CharSequence subSequence(int from, int to) {
            return new String(chars, s + from, to - from);
        }

        @Override
        public String toString() {
            return new String(chars, s, e - s);
        }
    }

    /** 단어 i가 prefix로 시작하는지 (word(i).startsWith(prefix)와 같고 글자열을 만들지 않는다). */
    boolean startsWith(int i, String prefix) {
        int s = offsets[i], n = prefix.length();
        if (offsets[i + 1] - s < n) return false;
        for (int k = 0; k < n; k++) if (chars[s + k] != prefix.charAt(k)) return false;
        return true;
    }

    /** 모든 단어의 글자 수를 더한 것. */
    int textLength() {
        return offsets[count];
    }

    // ---------------------------------------------------------------- 초성 검색

    /**
     * 초성 순(초성 8개를 5비트씩 이은 열쇠, 같으면 단어 번호 순)으로 정렬한 단어 번호. 처음 쓸 때(백그라운드의 warmUpChosung)
     * 만든다. 열쇠는 찾을 때 단어에서 다시 계산해 담지 않는다 (사전 팩 41만 개에서 3.3MB 대신 1.6MB).
     */
    private volatile int[] chosung;
    private static final int CHO_SLOTS = 8, ID_BITS = 22;

    /** 초성 검색 색인을 만들어 둔다 (두 글자 이상인 한글 단어만). 백그라운드 스레드에서 부른다. */
    public void warmUpChosung() {
        if (chosung != null || count >= (1 << ID_BITS)) return;
        // Stable radix passes over dictionary IDs. Preserve dictionary order
        // for equal initials without building a separate long key per word.
        int[] scratch = new int[count];
        int k = 0;
        words: for (int i = 0; i < count; i++) {
            int start = offsets[i], end = offsets[i + 1];
            if (end - start < 2) continue;
            for (int j = start; j < Math.min(end, start + CHO_SLOTS); j++) {
                if (chars[j] < 0xAC00 || chars[j] > 0xD7A3) continue words;
            }
            scratch[k++] = i;
        }
        int[] idx = java.util.Arrays.copyOf(scratch, k);
        int[] buckets = new int[20];
        for (int pos = CHO_SLOTS - 1; pos >= 0; pos--) {
            java.util.Arrays.fill(buckets, 0);
            for (int id : idx) buckets[initialAt(id, pos)]++;
            if (buckets[0] == k) continue;
            int start = 0;
            for (int j = 0; j < buckets.length; j++) {
                int size = buckets[j];
                buckets[j] = start;
                start += size;
            }
            for (int id : idx) scratch[buckets[initialAt(id, pos)]++] = id;
            System.arraycopy(scratch, 0, idx, 0, k);
        }
        chosung = idx;
    }

    private int initialAt(int id, int pos) {
        int at = offsets[id] + pos;
        return at < offsets[id + 1] ? (chars[at] - 0xAC00) / 588 + 1 : 0;
    }

    /** 단어 i의 초성 열쇠 (warmUpChosung과 같은 계산; 한글 음절만으로 된 단어에만 쓴다). */
    private long chosungKey(int i) {
        int s = offsets[i], e = offsets[i + 1];
        long key = 0;
        for (int j = 0; j < CHO_SLOTS; j++) key = (key << 5) | (s + j < e ? (chars[s + j] - 0xAC00) / 588 + 1 : 0);
        return key;
    }

    /** idx에서 열쇠가 key 이상인 첫 자리. */
    private int lowerBoundKey(int[] idx, long key) {
        int lo = 0, hi = idx.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (chosungKey(idx[mid]) < key) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    /** 초성 색인을 놓아 준다 (단어 추천을 껐을 때). 다시 쓰려면 warmUpChosung. */
    public void releaseChosung() {
        chosung = null;
    }

    public boolean hasChosung() {
        return chosung != null;
    }

    /** 초성 색인을 만들었거나 만들 수 없는지 (단어가 너무 많다). */
    public boolean chosungSettled() {
        return chosung != null || count >= (1 << ID_BITS);
    }

    /**
     * 초성만 친 말(ㅅㄱㅎㅅㅇ)로 시작하는 단어의 번호. 초성 수와 글자 수가 같은 단어를 먼저, 그다음 긴 단어를 점수순으로.
     * 색인이 없거나 초성이 아닌 글자가 있으면 빈 배열.
     */
    public int[] chosungIds(String initials, int max) {
        int[] idx = chosung;
        int n = initials.length();
        if (idx == null || n == 0 || n > CHO_SLOTS || max <= 0) return new int[0];
        long key = 0;
        for (int j = 0; j < CHO_SLOTS; j++) {
            int code = 0;
            if (j < n) {
                int[] r = HangulRange.of(initials.charAt(j));
                char c = initials.charAt(j);
                if (r == null || c < 0x3131 || c >= 0x3164) return new int[0];
                code = (r[0] - 0xAC00) / 588 + 1;
            }
            key = (key << 5) | code;
        }
        int from = lowerBoundKey(idx, key), to = lowerBoundKey(idx, key + (1L << (5 * (CHO_SLOTS - n))));
        int[] best = new int[max];
        int[] rank = new int[max];
        int found = 0;
        for (int p = from; p < to; p++) {
            int i = idx[p];
            // 글자 수가 초성 수와 같으면 점수에 256을 더해 먼저 보인다.
            int sc = (scores[i] & 0xFF) + (length(i) == n ? 256 : 0);
            int pos = found;
            while (pos > 0 && sc > rank[pos - 1]) pos--;
            if (pos >= max) continue;
            int upper = Math.min(found, max - 1);
            for (int q = upper; q > pos; q--) {
                best[q] = best[q - 1];
                rank[q] = rank[q - 1];
            }
            best[pos] = i;
            rank[pos] = sc;
            if (found < max) found++;
        }
        return found == max ? best : java.util.Arrays.copyOf(best, found);
    }

    // ---------------------------------------------------------------- 오타가 섞인 접두사

    /**
     * 앞부분에 오타가 하나쯤 있는 접두사로 찾는다 ('안녕하새' → 안녕하세요). 첫 자음은 맞게 쳤다고 보고,
     * 그 자음으로 시작하는 단어 중 점수가 minScore 이상인 것의 앞부분과 typo 비용으로 견준다.
     * out에 단어 번호를, cost에 고친 비용을 넣고 찾은 수를 돌려준다 (비용이 maxCost 이하인 것, 점수순 상위 max개).
     */
    /** 오타가 섞인 접두사를 찾을 때 앞 단어와 같은 자모만큼 계산을 다시 쓸지 (끄면 예전처럼 단어마다 잰다: 평가용). */
    static boolean FAST_FUZZY = true;

    /**
     * 첫 초성을 잘못 친 말(체주도 → 제주도)도 찾을지, 그때 첫 초성 바꾸기의 최대 비용(옆 키, 같은 키의 다른 동작), 같은 초성에서
     * 이만큼 못 찾았을 때만 찾는다 (늘 찾으면 초성 묶음을 여럿 훑어 느리다). dev에서 치는 중에 보이는 비율 +3~5%p.
     */
    static boolean FUZZY_FIRST = true;

    static float FIRST_MAX = 0.6f;

    static int FIRST_NEED = 3;

    public int fuzzyPrefix(String prefix, TypoModel typo, float maxCost, int minScore, int max, int[] out, float[] cost) {
        if (prefix.length() < 2 || max <= 0) return 0;
        char first = prefix.charAt(0);
        if (first < 0xAC00 || first > 0xD7A3) return 0;
        int l = (first - 0xAC00) / 588;
        char[] p = TypoModel.letters(prefix);
        char[] t = new char[64];
        TypoModel.PrefixScan scan = FAST_FUZZY ? typo.prefixScan(p, p.length, maxCost) : null;
        int need = TypoModel.prefixLetters(p.length);
        int found = 0;
        int[] rank = new int[max];
        for (int step = 0; step < 20; step++) {
          // 먼저 첫 초성이 같은 말, 그것으로 FIRST_NEED개가 안 되면 첫 초성을 잘못 쳤을 만한 말(옆 키, 같은 키의 다른 동작)도
          int l2 = step == 0 ? l : step - 1;
          if (step > 0 && (l2 == l || !FUZZY_FIRST || found >= FIRST_NEED
                  || typo.substitute(p[0], TypoModel.letters(String.valueOf((char) (0xAC00 + l2 * 588)))[0]) > FIRST_MAX)) continue;
          char[] a = {(char) (0xAC00 + l2 * 588)}, b = {(char) (0xAC00 + (l2 + 1) * 588)};
          int from = lowerBound(a, 1), to = lowerBound(b, 1);
          for (int i = from; i < to; i++) {
            int sc = scores[i] & 0xFF;
            if (sc < minScore) continue;
            if (found == max && sc <= rank[max - 1]) continue;
            int s = offsets[i], e = offsets[i + 1];
            if (e - s > 21) continue;
            int tn = TypoModel.lettersUpTo(chars, s, e, t, need);   // 앞부분만 푼다 (뒤는 비용에 들지 않는다)
            float c = scan != null ? scan.cost(t, tn) : typo.prefixDistance(p, p.length, t, tn, maxCost);
            if (c > maxCost || c <= 0f) {   // 0이면 이미 맞는 접두사다 (lookup이 찾는다)
                int cl = c > maxCost && scan != null ? scan.lastCut() : -1;
                if (cl > 0) i = skipBlock(i, s, e, cl, to);
                continue;
            }
            int pos = found;
            while (pos > 0 && sc > rank[pos - 1]) pos--;
            if (pos >= max) continue;
            int upper = Math.min(found, max - 1);
            for (int q = upper; q > pos; q--) {
                out[q] = out[q - 1];
                rank[q] = rank[q - 1];
                cost[q] = cost[q - 1];
            }
            out[pos] = i;
            rank[pos] = sc;
            cost[pos] = c;
            if (found < max) found++;
          }
        }
        return found;
    }

    /**
     * 사전에 없는 word를 한 글자(한글은 자모 하나) 고쳐서 만들 수 있는 가장 흔한 단어를 찾는다.
     * 바꾸기·빠뜨리기·더하기·이웃한 두 글자 맞바꾸기를 한 번으로 센다. 점수가 minScore 미만인 단어는 쓰지 않는다.
     * 없으면 null.
     */
    public String correct(String word, int minScore) {
        int[] target = new int[word.length() * 3];
        int tn = decompose(word.toCharArray(), 0, word.length(), target);
        int[] cand = new int[64 * 3];
        int bestIdx = -1, bestScore = 0;
        // 점수가 minScore 이상인 단어는 전체의 2% 남짓이라, 그 목록만 훑는다 (순서가 같아 결과도 같다).
        int[] idx = strongWords(minScore);
        for (int i : idx) {
            int sc = scores[i] & 0xFF;
            if (sc < minScore || sc < bestScore) continue;
            int s = offsets[i], e = offsets[i + 1];
            int diff = (e - s) - word.length();
            if (diff > 1 || diff < -1) continue;
            if (cand.length < (e - s) * 3) cand = new int[(e - s) * 3];
            int cn = decompose(chars, s, e, cand);
            if (!withinOne(target, tn, cand, cn)) continue;
            if (sc > bestScore || (sc == bestScore && bestIdx >= 0 && e - s < offsets[bestIdx + 1] - offsets[bestIdx])) {
                bestIdx = i;
                bestScore = sc;
            }
        }
        return bestIdx < 0 ? null : word(bestIdx);
    }

    int[] strongWords(int minScore) {
        Strong s = strong;   // 기준과 목록을 한 객체로 묶어, 다른 스레드가 만들어 넣어도 어긋나지 않는다
        if (s != null && s.min == minScore) return s.words;
        int n = 0;
        for (int i = 0; i < count; i++) if ((scores[i] & 0xFF) >= minScore) n++;
        int[] words = new int[n];
        for (int i = 0, k = 0; i < count; i++) if ((scores[i] & 0xFF) >= minScore) words[k++] = i;
        strong = new Strong(minScore, words);
        return words;
    }

    /** 음절을 초성·중성·종성으로 풀어 쓴다 (한글이 아닌 글자는 그대로). */
    static int decompose(char[] src, int from, int to, int[] out) {
        int n = 0;
        for (int i = from; i < to; i++) {
            char c = src[i];
            if (c >= 0xAC00 && c <= 0xD7A3) {
                int s = c - 0xAC00;
                out[n++] = 0x1100 + s / 588;
                out[n++] = 0x1161 + (s / 28) % 21;
                if (s % 28 != 0) out[n++] = 0x11A7 + s % 28;
            } else {
                out[n++] = c;
            }
        }
        return n;
    }

    /** a와 b가 정확히 한 번의 편집(바꾸기·빠뜨리기·더하기·맞바꾸기)으로 같아지는지. 같은 것은 false. */
    static boolean withinOne(int[] a, int an, int[] b, int bn) {
        if (an - bn > 1 || bn - an > 1) return false;
        int p = 0;
        int min = Math.min(an, bn);
        while (p < min && a[p] == b[p]) p++;
        if (p == an && p == bn) return false;
        if (an == bn) {
            if (tailEquals(a, p + 1, an, b, p + 1, bn)) return true;   // 바꾸기
            return p + 1 < an && a[p] == b[p + 1] && a[p + 1] == b[p] && tailEquals(a, p + 2, an, b, p + 2, bn);
        }
        if (an > bn) return tailEquals(a, p + 1, an, b, p, bn);
        return tailEquals(a, p, an, b, p + 1, bn);
    }

    private static boolean tailEquals(int[] a, int ai, int an, int[] b, int bi, int bn) {
        if (an - ai != bn - bi) return false;
        for (; ai < an; ai++, bi++) if (a[ai] != b[bi]) return false;
        return true;
    }

    private boolean equalsPrefix(int i, String prefix) {
        int s = offsets[i];
        for (int k = 0; k < prefix.length(); k++) if (chars[s + k] != prefix.charAt(k)) return false;
        return true;
    }

    private boolean better(int i, int sc, int j) {
        int sj = scores[j] & 0xFF;
        if (sc != sj) return sc > sj;
        return (offsets[i + 1] - offsets[i]) < (offsets[j + 1] - offsets[j]);
    }
}
