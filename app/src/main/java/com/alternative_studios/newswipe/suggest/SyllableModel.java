package com.alternative_studios.newswipe.suggest;

import java.util.Arrays;

/**
 * 사전 단어로 배운 음절 두 개짜리(바이그램) 언어 모형. 말이 한국어 낱말처럼 생겼는지를 로그 확률로 잰다 (자동 수정용).
 * 오타는 낯선 음절 이음을 만들기 쉽고(자댕, 사옹하세요), 사전에 없지만 맞는 말은 흔한 이음으로 되어 있다(혼수, 통학, 미역).
 * 단어마다 한 번씩 센다 (빈도로 무게를 주지 않는다: 사전에 없는 말은 드문 말이라 드문 단어의 모양을 닮는다).
 * 만든 뒤에는 읽기만 하므로 여러 스레드에서 써도 된다.
 */
final class SyllableModel {
    /** 기호: 음절 0~11171, 단어 시작, 단어 끝. */
    private static final int SYLL = 11172, START = SYLL, END = SYLL + 1, SYMBOLS = SYLL + 2;
    /** 앞 기호로 나온 횟수 (시작 기호 포함, 끝 기호 제외). */
    private final int[] left = new int[SYMBOLS];
    /** 바이그램 (앞 * SYMBOLS + 뒤) 을 정렬한 것과 그 횟수. */
    private final int[] keys, counts;
    private final double total, symbols;

    /** Count distinct pairs directly instead of sorting every occurrence.
     * The low word holds the key, the high word holds its positive count. */
    private static final class Pairs {
        private long[] entries;
        private int size;

        Pairs(int words) {
            int capacity = 256;
            while (capacity < words && capacity < (1 << 18)) capacity *= 2;
            entries = new long[capacity];
        }

        private int slot(int key) {
            int mask = entries.length - 1;
            int hash = key * 0x9e3779b9;
            int i = (hash ^ (hash >>> 16)) & mask;
            while (entries[i] != 0 && (int) entries[i] != key) i = (i + 1) & mask;
            return i;
        }

        void add(int key) {
            int i = slot(key);
            if (entries[i] == 0) {
                entries[i] = key;
                size++;
            }
            entries[i] += 1L << 32;
            if (size > entries.length * 2 / 3) {
                long[] previous = entries;
                entries = new long[previous.length * 2];
                for (long pair : previous) if (pair != 0) entries[slot((int) pair)] = pair;
            }
        }
    }

    SyllableModel(WordDictionary dict) {
        Pairs pairs = new Pairs(dict.size());
        boolean[] seen = new boolean[SYMBOLS];
        for (int id = 0; id < dict.size(); id++) {
            int prev = START;
            for (int k = dict.start(id), e = dict.end(id); k <= e; k++) {
                int cur = k == e ? END : sym(dict.at(k));
                if (cur < 0) break;   // 한글 음절이 아닌 말은 세지 않는다 (사전은 한글뿐이다)
                pairs.add(prev * SYMBOLS + cur);
                left[prev]++;
                seen[prev] = seen[cur] = true;
                prev = cur;
            }
        }
        keys = new int[pairs.size];
        counts = new int[pairs.size];
        int pos = 0;
        for (long pair : pairs.entries) if (pair != 0) keys[pos++] = (int) pair;
        Arrays.sort(keys);
        for (int i = 0; i < keys.length; i++) counts[i] = (int) (pairs.entries[pairs.slot(keys[i])] >>> 32);
        long sum = 0;
        for (int c : left) sum += c;
        total = sum;
        int v = 0;
        for (boolean b : seen) if (b) v++;
        symbols = v;
    }

    private static int sym(char c) {
        return c >= 0xAC00 && c <= 0xD7A3 ? c - 0xAC00 : -1;
    }

    /** 사전 단어에서 음절 a 뒤에 b가 나온 횟수 (b가 0이면 a로 끝난 횟수). */
    int pairCount(char a, char b) {
        int x = sym(a), y = b == 0 ? END : sym(b);
        if (x < 0 || y < 0) return 0;
        int at = Arrays.binarySearch(keys, x * SYMBOLS + y);
        return at >= 0 ? counts[at] : 0;
    }

    /** w에 사전 단어에서 한 번도 나오지 않은 음절 이음(시작·끝 포함)이 있는지. */
    boolean unseenPair(String w) {
        int prev = START;
        for (int i = 0; i <= w.length(); i++) {
            int cur = i == w.length() ? END : sym(w.charAt(i));
            if (cur < 0) return false;
            if (Arrays.binarySearch(keys, prev * SYMBOLS + cur) < 0) return true;
            prev = cur;
        }
        return false;
    }

    /**
     * 단어의 로그 확률 (시작·끝 포함). P(뒤|앞) = (c(앞,뒤) + 2·P(뒤)) / (c(앞) + 2), P(뒤) = (c(뒤) + 0.5) / (전체 + 0.5·기호 수).
     * 한글 음절이 아닌 글자가 있으면 아주 작은 값.
     */
    double logProb(String w) {
        double lp = 0;
        int prev = START;
        for (int i = 0; i <= w.length(); i++) {
            int cur = i == w.length() ? END : sym(w.charAt(i));
            if (cur < 0) return -1e3;
            lp += term(prev, cur);
            prev = cur;
        }
        return lp;
    }

    /** 사전 단어 id의 {@link #logProb(String)} (단어를 String으로 만들지 않는다). */
    double logProb(WordDictionary dict, int id) {
        double lp = 0;
        int prev = START;
        for (int k = dict.start(id), e = dict.end(id); k <= e; k++) {
            int cur = k == e ? END : sym(dict.at(k));
            if (cur < 0) return -1e3;
            lp += term(prev, cur);
            prev = cur;
        }
        return lp;
    }

    /** ln P(cur | prev). */
    private double term(int prev, int cur) {
        double pu = (left[cur] + 0.5) / (total + 0.5 * symbols);
        int at = Arrays.binarySearch(keys, prev * SYMBOLS + cur);
        return Math.log(((at >= 0 ? counts[at] : 0) + 2 * pu) / (left[prev] + 2));
    }
}
