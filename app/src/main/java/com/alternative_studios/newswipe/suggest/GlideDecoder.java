package com.alternative_studios.newswipe.suggest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 밀어 쓰기 인식: 손가락이 그은 자취를 보고 사전에서 가장 그럴듯한 단어를 고른다.
 *
 * <p>단어마다 그 글자들의 키 가운데를 잇는 꺾은선(본보기)을 만들고, 자취와 얼마나 맞는지를 잰다.
 * <ol>
 *   <li>자취를 길이로 고르게 {@link #M}개 점으로 다시 찍는다 (빠르기와 상관없게).</li>
 *   <li>시작한 곳 근처의 키로 시작하고 끝난 곳 근처의 키로 끝나는 단어만 본다 (사전을 한 번 훑으며 첫·끝 글자만 본다).</li>
 *   <li>본보기의 꼭짓점(글자 키)마다 자취의 한 점을 차례를 지켜 짝짓고, 꼭짓점 사이의 자취 점은 그 사이 선분에 짝짓는다.
 *       짝지은 점과의 거리 제곱의 합이 가장 작은 짝짓기를 동적 계획법으로 찾는다 (꼭짓점 K개 × 점 M개).
 *       글자 키를 지나지 않았으면 꼭짓점 비용이, 본보기에 없는 곳으로 돌아 나갔으면 선분 비용이 커진다.</li>
 *   <li>비용에서 단어 빈도(사전 점수)만큼 뺀다.</li>
 * </ol>
 * 좌표는 모두 키 단위다 ({@link GlideKeys}). 한 스레드에서만 쓴다 (계산용 버퍼를 다시 쓴다).
 */
public final class GlideDecoder {
    /** 자취를 다시 찍는 점의 수. */
    public static final int M = 40;
    /** 본보기 꼭짓점의 최대 수 (이보다 긴 단어는 보지 않는다). */
    static final int MAX_KEYS = 40;

    /** 꼭짓점 하나가 짝지은 점에서 벗어난 거리 제곱에 곱하는 값. */
    float vertexWeight = 1f;
    /** 자취 점이 선분에서 벗어난 거리 제곱의 합에 곱하는 값 (점 M개를 모두 더해 이만큼). */
    float pathWeight = 3f;
    /**
     * 자취와 본보기를 같은 수의 점으로 고르게 찍어 차례대로 견준 거리 제곱의 평균에 곱하는 값. 짝짓기는 늘었다 줄었다 하며
     * 맞추므로 왔던 길을 되돌아간 자취(there)와 짧은 본보기(the)를 가리지 못한다: 이것이 그 차이를 본다.
     */
    float propWeight = 1f;
    /**
     * propWeight와 같되 두 점열의 무게중심을 맞춘 뒤 잰다 (자취 전체가 한쪽으로 치우쳐도 모양이 같으면 작다).
     * 둘을 함께 쓰면 치우침은 propWeight만, 모양은 propWeight + shapeWeight만큼 본다.
     */
    float shapeWeight = 0f;
    /**
     * 선분에 짝지은 자취가 선분 방향을 거슬러 간 길이(키 단위)에 곱하는 값. 거리만 보면 the의 h→e 선분 위에서 e→r→e로
     * 갔다 오는 자취(there)도 싸다: 되돌아간 만큼 비싸게 해 둘을 가린다.
     */
    float backWeight = 0f;
    /** 첫 글자와 마지막 글자 키에서 벗어난 거리 제곱에 더 곱하는 값 (손가락을 대고 떼는 자리는 다른 글자보다 정확하다). */
    float endsWeight = 0f;
    /** 사전 점수 1점(0~254)당 깎는 비용. */
    float priorWeight = 0.035f;
    /**
     * 접은 글자(키를 밀어 넣는 글자: ㄱ 키의 ㄲ, ㅓ 키의 ㅕ 등) 하나마다 더하는 비용. 접은 글자끼리는 자취가 똑같아
     * 사전 빈도만으로 고르는데, 기본 사전은 기사·웹 글로 세고 활용형 목록으로 채운 빈도라 대화에 흔한 키 글자 쪽(거)보다
     * 접은 쪽(꺼: 활용형 목록이 100만 어절당 160으로 채운다)을 높게 볼 때가 있다. 내 말버릇(mineMax)을 배울수록 빈도가 대화에 맞아 가므로 그만큼 줄인다
     * (쓴 단어가 {@link #MINE_HALF}개면 절반).
     */
    float foldWeight = 0f;
    /** 이번 인식에서 접은 글자 하나의 비용 (foldWeight를 쓴 기록만큼 줄인 값). */
    private float foldNow;
    /** 시작·끝 점에서 첫·끝 글자 키까지 허락하는 거리 (키 단위). */
    float startRadius = 1.1f, endRadius = 1.3f;
    /** 사용자 사전 단어의 점수 (사전 점수와 같은 잣대). */
    int userScore = 200;
    /** 앞 단어와의 관계(다음 단어 사전)로 그럴듯함이 e배 바뀔 때 깎는 비용. */
    float contextWeight = 1f;
    /**
     * 내가 쓴 단어의 비율을 기본 사전 확률에 섞는 정도의 상한 (추천의 KoreanSuggest.USER_MAX와 같은 꼴). 쓴 단어가 늘수록
     * 상한에 다가간다: mineMax × 합 / (합 + {@link #MINE_HALF}).
     */
    float mineMax = 0f;
    static final double MINE_HALF = 300;
    /** 다음 단어 사전 (한국어). null이면 앞 단어를 보지 않는다. */
    private NextWords next;
    /** 내가 쓴 사전 단어: 사전 번호(오름차순)와 쓴 횟수, 모든 단어를 쓴 횟수의 합. */
    private int[] mineIds = new int[0], mineCounts = new int[0];
    private int mineN;
    private long mineTotal;
    /** 이번 인식에서 내 단어 비율을 섞는 정도 (0이면 섞지 않는다). */
    private double mineShare;

    /** 언어에 맞춘 계수를 쓴다 (dict/eval/GlideEval의 --tune으로 dev 문장에서 맞춘 값). */
    public void configure(boolean korean) {
        if (korean) {
            vertexWeight = 1.95f;
            pathWeight = 86.8f;
            propWeight = 14.7f;
            shapeWeight = 0.196f;
            endsWeight = 5.67f;
            backWeight = 10f;
            priorWeight = 0.049f;
            contextWeight = 1.4f;
            mineMax = 0.5f;
            // 거(점수 104)가 꺼(143)를 이기는 값(점수 39 × 0.049 = 1.91)보다 조금 크게: chat_q_dev에서 가장 낫다 (8열 단모음
            // 0.287 → 0.275초, NewSwipe 단모음 0.227 → 0.217초). 2.5를 넘기면 접은 글자가 맞는 말(썼는데·뜨는)을 눌러 나빠진다
            foldWeight = 2.1f;
            // 반지름을 넓히면 (1.54, 1.82) dev에서는 조금 낫지만 test에서 맞음은 같고 인식 시간이 두 배라 좁게 둔다
            startRadius = 1.1f;
            endRadius = 1.3f;
        } else {
            vertexWeight = 1.39f;
            pathWeight = 22.6f;
            propWeight = 5.36f;
            shapeWeight = 0f;
            endsWeight = 0.753f;
            backWeight = 1.96f;
            priorWeight = 0.049f;
            contextWeight = 1f;
            mineMax = 0f;   // 영어는 쓴 기록을 남기지 않는다
            foldWeight = 0f;
            startRadius = 1.5f;
            endRadius = 1.8f;
        }
    }

    /** 앞 단어를 볼 다음 단어 사전 (사전과 같은 빌드). null이면 보지 않는다. */
    public void setNextWords(NextWords next) {
        this.next = next;
    }

    /**
     * 내가 쓴 사전 단어 (사전 번호 오름차순 ids[0..n), 쓴 횟수 counts)와 모든 단어를 쓴 횟수의 합. 배열은 그대로 들고 있으니
     * 바꾸지 않는다. n = 0이면 보지 않는다. 다음 단어 사전이 있을 때만 쓴다 (단어 확률을 거기서 얻는다).
     */
    public void setMine(int[] ids, int[] counts, int n, long total) {
        if (ids != mineIds || n != mineN) {
            int words = n == 0 ? 0 : (ids[n - 1] >> 6) + 1;
            if (mineBits.length < words) mineBits = new long[words];
            else Arrays.fill(mineBits, 0);
            for (int i = 0; i < n; i++) mineBits[ids[i] >> 6] |= 1L << ids[i];
        }
        mineIds = ids;
        mineCounts = counts;
        mineN = n;
        mineTotal = total;
    }

    /** mineIds를 빨리 걸러 보는 비트 (대부분의 사전 단어는 내가 쓴 적이 없다). */
    private long[] mineBits = new long[0];

    private int mineCount(int id) {
        int w = id >> 6;
        if (w >= mineBits.length || (mineBits[w] & (1L << id)) == 0) return 0;
        int lo = 0, hi = mineN - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int v = mineIds[mid];
            if (v < id) lo = mid + 1;
            else if (v > id) hi = mid - 1;
            else return mineCounts[mid];
        }
        return 0;
    }

    public static final class Candidate {
        public final String word;
        public final float cost;

        Candidate(String word, float cost) {
            this.word = word;
            this.cost = cost;
        }

        @Override
        public String toString() {
            return word + String.format(java.util.Locale.ROOT, "(%.2f)", cost);
        }
    }

    // 자취
    private final float[] gx = new float[M], gy = new float[M];
    private float gestureLength;
    // 계산용
    private final int[] seq = new int[MAX_KEYS];
    private final float[] prev = new float[M], cur = new float[M];
    private boolean[] startOk = new boolean[0], endOk = new boolean[0];
    /** 자취의 시작·끝 점에서 키까지의 거리 제곱. */
    private float[] startD = new float[0], endD = new float[0];
    // 가장 좋은 후보 (비용 오름차순)
    private int found, limit;
    private final float[] bestCost = new float[16];
    private final String[] bestWord = new String[16];
    private final int[] bestId = new int[16];

    /** 이번 인식에서 비용을 잰 단어 수 (평가용). */
    int scored;

    /**
     * xs·ys[0..n)의 자취(키 단위)를 인식한다. dict와 extra(사전에 없는 사용자 사전 단어, null이면 없음)에서 비용이 작은 차례로 최대 max개.
     * 자취가 너무 짧으면 빈 목록.
     */
    public List<Candidate> decode(float[] xs, float[] ys, int n, GlideKeys keys, WordDictionary dict, List<String> extra,
                                  String prev, int max) {
        List<Candidate> out = new ArrayList<>();
        if (n < 2 || keys.size() == 0 || !resample(xs, ys, n)) return out;
        limit = Math.min(max, bestCost.length);
        found = 0;
        scored = 0;
        if (startOk.length < keys.size()) {
            startOk = new boolean[keys.size()];
            endOk = new boolean[keys.size()];
        }
        if (startD.length < keys.size()) {
            startD = new float[keys.size()];
            endD = new float[keys.size()];
        }
        for (int k = 0; k < keys.size(); k++) {
            float sx = keys.x[k] - gx[0], sy = keys.y[k] - gy[0], ex = keys.x[k] - gx[M - 1], ey = keys.y[k] - gy[M - 1];
            startD[k] = sx * sx + sy * sy;
            endD[k] = ex * ex + ey * ey;
            startOk[k] = startD[k] <= startRadius * startRadius;
            endOk[k] = endD[k] <= endRadius * endRadius;
        }
        group = -1;
        mineShare = next != null && mineN > 0 && mineTotal > 0 ? mineMax * mineTotal / (mineTotal + MINE_HALF) : 0;
        foldNow = mineMax > 0 ? (float) (foldWeight * (1 - mineShare / mineMax)) : foldWeight;
        if (next != null && dict != null && prev != null) {
            int pid = dict.indexOf(prev);
            if (pid >= 0) group = next.group(pid);
        }
        if (dict != null) {
            Index ix = index(dict, keys);
            // 본보기 길이가 자취와 너무 다르면 보지 않는다 (색인의 길이는 1/64키로 반올림했으니 그만큼 넉넉히)
            float lo = (gestureLength - 1.5f) / 1.6f, hi = gestureLength * 1.6f + 1.5f;
            int loQ = (int) Math.floor(lo * Index.LEN_SCALE) - 1, hiQ = (int) Math.ceil(hi * Index.LEN_SCALE) + 1;
            for (int k = 0; k < keys.size(); k++) {
                if (!startOk[k]) continue;
                for (int at = ix.from[k], to = ix.from[k + 1]; at < to; at++) {
                    int lk = ix.last[at] & 0xFF;
                    if (!endOk[lk]) continue;
                    int lq = ix.len[at];
                    if (lq > hiQ || lq < loQ) continue;   // 키 차례를 만들기 전에 거른다
                    int i = ix.word[at];
                    int score = dict.score(i);
                    float prior = priorWeight * (255 - score) + foldNow * (ix.folds[at] & 0xFF) + contextCost(i, score);
                    // 빈도·문맥과 시작·끝 키 비용만으로도 지금 후보들보다 비싸면 키 차례를 만들지 않는다
                    if (found == limit && prior + endsWeight * (startD[k] + endD[lk]) >= bestCost[limit - 1]) continue;
                    int kn = keys.keys(dict, i, seq);
                    float len = 0;
                    for (int j = 1; j < kn; j++) len += dist(keys, seq[j - 1], seq[j]);
                    if (len > hi || len < lo) continue;
                    consider(keys, kn, len, prior, null, i);
                }
            }
        }
        if (extra != null) {
            for (String w : extra) {
                if (w.isEmpty()) continue;   // 사전 단어는 부르는 쪽이 미리 뺀다 (긋는 순간 사전을 찾지 않게)
                int fk = keys.firstKey(w.charAt(0)), lk = keys.lastKey(w.charAt(w.length() - 1));
                if (fk < 0 || lk < 0 || !startOk[fk] || !endOk[lk]) continue;
                int kn = keys.keys(w, seq);
                if (kn < 2) continue;
                float len = 0;
                for (int j = 1; j < kn; j++) len += dist(keys, seq[j - 1], seq[j]);
                if (len > gestureLength * 1.6f + 1.5f || gestureLength > len * 1.6f + 1.5f) continue;
                consider(keys, kn, len, priorWeight * (255 - userScore) + foldNow * keys.folds(w), w, -1);
            }
        }
        for (int i = 0; i < found; i++) {
            out.add(new Candidate(bestWord[i] != null ? bestWord[i] : dict.word(bestId[i]), bestCost[i]));
        }
        return out;
    }

    /**
     * 사전 단어를 첫 키별로 모은 것 (자판·사전마다 한 번 만든다). 자취의 시작점 가까운 키로 시작하는 단어만 보고, 끝 키와 본보기
     * 길이로 키 차례를 만들기 전에 거른다. 사전 팩(40만 단어)에서 단어마다 글자를 풀어 보던 것이 인식 시간의 대부분이었다.
     */
    static final class Index {
        final WordDictionary dict;
        final GlideKeys keys;
        /** 첫 키 k로 시작하는 단어는 word[from[k] .. from[k+1]). */
        final int[] from, word;
        /** 같은 차례의 끝 키 (자판의 키는 77개를 넘지 않는다: 영문자 26 + 자모 51)와 본보기 길이 (키 단위 × 64, 거르기에만 쓴다). */
        final byte[] last;
        final char[] len;
        /** 단어가 지나는 접은 글자 수 ({@link GlideKeys#folds}, 255까지). */
        final byte[] folds;
        static final float LEN_SCALE = 64f;

        long bytes() {
            return 4L * (from.length + word.length) + last.length + 2L * len.length + folds.length;
        }

        Index(WordDictionary dict, GlideKeys keys) {
            this.dict = dict;
            this.keys = keys;
            int n = dict.size(), kc = keys.size();
            int[] seq = new int[MAX_KEYS];
            byte[] first = new byte[n];   // 첫 키 + 1 (0: 키가 하나뿐이거나 그을 수 없는 말이라 뺀다)
            int[] count = new int[kc + 1];
            for (int i = 0; i < n; i++) {
                int kn = keys.keys(dict, i, seq);
                if (kn < 2) continue;
                first[i] = (byte) (seq[0] + 1);
                count[seq[0] + 1]++;
            }
            from = new int[kc + 1];
            for (int k = 0; k < kc; k++) from[k + 1] = from[k] + count[k + 1];
            int total = from[kc];
            word = new int[total];
            last = new byte[total];
            len = new char[total];
            folds = new byte[total];
            int[] fill = Arrays.copyOf(from, kc);
            // 묶음 안은 흔한 말부터 (좋은 후보를 일찍 찾아 뒤의 말을 빨리 거른다): 점수로 세어 나누기
            int[] byScore = new int[257];
            for (int i = 0; i < n; i++) byScore[256 - (dict.score(i) & 0xFF)]++;
            for (int b = 1; b < 257; b++) byScore[b] += byScore[b - 1];
            int[] order = new int[n];
            for (int i = 0; i < n; i++) order[byScore[255 - (dict.score(i) & 0xFF)]++] = i;
            for (int i : order) {
                if (first[i] == 0) continue;
                int kn = keys.keys(dict, i, seq);
                int at = fill[(first[i] & 0xFF) - 1]++;
                word[at] = i;
                last[at] = (byte) seq[kn - 1];
                float l = 0;
                for (int j = 1; j < kn; j++) l += dist(keys, seq[j - 1], seq[j]);
                len[at] = (char) Math.min(Character.MAX_VALUE, Math.round(l * LEN_SCALE));
                folds[at] = (byte) Math.min(255, keys.folds(dict, i));
            }
        }
    }

    /**
     * 최근에 쓴 색인 (한국어·영어 자판을 오가도 다시 만들지 않게 몇 개 둔다). 사전 팩의 색인은 4MB쯤이고 만드는 데 휴대폰에서
     * 수백 ms가 걸리므로, 키보드가 글자 키를 처음 누를 때 백그라운드에서 미리 만든다 ({@link #prepare}).
     */
    private static final List<Index> INDEXES = new ArrayList<>();
    private static final int MAX_INDEXES = 3;
    private static final int INDEX_BUDGET = 4 * 1024 * 1024;
    /** 다 만든 색인들 (INDEXES의 사본). 색인을 만드는 동안 기다리지 않고 볼 때 쓴다 ({@link #straightWord}). */
    private static volatile Index[] built = new Index[0];

    /** dict와 keys의 색인 (없으면 만든다). 다른 스레드가 만드는 중이면 기다린다. */
    static Index index(WordDictionary dict, GlideKeys keys) {
        return index(dict, keys, () -> true);
    }

    private static synchronized Index index(WordDictionary dict, GlideKeys keys, java.util.function.BooleanSupplier current) {
        synchronized (INDEXES) {
            for (int i = 0; i < INDEXES.size(); i++) {
                Index ix = INDEXES.get(i);
                if (ix.dict == dict && ix.keys.sameAs(keys)) {
                    if (i > 0) INDEXES.add(0, INDEXES.remove(i));   // 최근에 쓴 것을 앞에
                    return ix;
                }
            }
        }
        // Building a large index must not block release on the UI thread.
        Index ix = new Index(dict, keys);
        synchronized (INDEXES) {
            if (!current.getAsBoolean()) return ix;
            INDEXES.add(0, ix);
            // Always retain the current layout, even for an unusually large pack.
            long bytes = ix.bytes();
            for (int i = 1; i < INDEXES.size();) {
                long extra = INDEXES.get(i).bytes();
                if (i >= MAX_INDEXES || bytes + extra > INDEX_BUDGET) INDEXES.remove(i);
                else {
                    bytes += extra;
                    i++;
                }
            }
            built = INDEXES.toArray(new Index[0]);
            return ix;
        }
    }

    /** 색인을 미리 만든다 (백그라운드 스레드에서 부른다). */
    public static void prepare(WordDictionary dict, GlideKeys keys) {
        prepare(dict, keys, () -> true);
    }

    static void prepare(WordDictionary dict, GlideKeys keys, java.util.function.BooleanSupplier current) {
        if (dict != null && keys != null && keys.size() > 0) index(dict, keys, current);
    }

    /** a·b가 아닌 사전의 색인을 버린다 (사전 팩을 바꿨을 때 예전 사전을 붙들고 있지 않게). */
    public static void keepIndexes(WordDictionary a, WordDictionary b) {
        synchronized (INDEXES) {
            if (INDEXES.removeIf(ix -> ix.dict != a && ix.dict != b)) built = INDEXES.toArray(new Index[0]);
        }
    }

    static long cachedBytes() {
        long total = 0;
        for (Index index : built) total += index.bytes();
        return total;
    }

    /** 사전을 놓을 때 색인도 버린다. */
    public static void forgetIndexes() {
        synchronized (INDEXES) {
            INDEXES.clear();
            built = new Index[0];
        }
    }

    /** 곧게 긋는 단어로 볼 사전 점수의 하한 (err·fcc·bbc 같은 말은 뺀다). */
    private static final int STRAIGHT_SCORE = 50;
    /** 곧은 길의 몇 배까지 곧다고 보는지 (사이의 글자 키를 조금 비껴 지나는 것). */
    private static final float STRAIGHT_LENGTH = 1.15f;

    /**
     * (x0, y0)의 키에서 (x1, y1)의 키까지 (키 가운데, 키 단위) 곧게 그어 넣는 단어가 사전에 있는지: we, as, 새, 써 등.
     * 밀기와 구분할 때 화면 스레드에서 부르므로 색인을 아직 만들지 않았으면 기다리지 않고 false.
     */
    static boolean straightWord(WordDictionary dict, GlideKeys keys, float x0, float y0, float x1, float y1) {
        int from = keys.at(x0, y0), to = keys.at(x1, y1);
        if (dict == null || from < 0 || to < 0 || from == to) return false;
        for (Index ix : built) {
            if (ix.dict != dict || !ix.keys.sameAs(keys)) continue;
            float max = dist(keys, from, to) * STRAIGHT_LENGTH * Index.LEN_SCALE;
            for (int at = ix.from[from]; at < ix.from[from + 1]; at++) {
                if (dict.score(ix.word[at]) < STRAIGHT_SCORE) return false;   // 흔한 말부터 늘어놓았다
                if (ix.last[at] == to && ix.len[at] <= max) return true;
            }
            return false;
        }
        return false;
    }

    /** 앞 단어의 다음 단어 묶음 (없으면 -1). */
    private int group;

    /**
     * 앞 단어와 내 말버릇을 보고 단어 id의 비용을 얼마나 바꿀지: -ln(P / P(id)) × contextWeight.
     * P = (1 - s)·P(id|앞) + s·(내가 id를 쓴 비율) (P(id|앞)은 다음 단어 사전으로 보간한 확률, s = mineShare).
     * 기본 사전은 기사·웹 글로 세어 대화에 흔한 짧은 말(거, 넌)이 낮다: 내가 자주 쓰면 올라온다.
     */
    private float contextCost(int id, int score) {
        if (id < 0 || (group < 0 && mineShare == 0)) return 0;
        double lift = 1;
        if (group >= 0) {
            double lambda = next.lambda(group);
            int k = next.find(group, id);
            lift = (k >= 0 ? lambda * next.prob(k) / next.unigram(score) : 0) + (1 - lambda);
        }
        if (mineShare > 0) {
            int c = mineCount(id);
            lift = (1 - mineShare) * lift + mineShare * (c / (mineTotal + 30.0)) / next.unigram(score);
        }
        return (float) (-Math.log(lift) * contextWeight);
    }

    /**
     * 본보기 seq[0..kn) (길이 len, 빈도·문맥 비용 prior)의 비용을 재어 후보에 넣는다. 부르는 쪽이 본보기 길이가 자취와 너무 다른
     * 말은 미리 거른다 (모서리를 깎아 자취가 짧아지고, 떨림·지나침으로 길어지는 것은 봐준다: ×1.6 + 1.5 키).
     */
    private void consider(GlideKeys keys, int kn, float len, float prior, String word, int id) {
        float bound = found == limit ? bestCost[limit - 1] - prior : Float.MAX_VALUE;
        if (bound <= 0) return;
        float c = proportional(keys, kn, len, bound);
        if (c >= bound) return;
        c += align(keys, kn, bound - c);
        scored++;
        if (c >= bound) return;
        insert(c + prior, word, id);
    }

    private static float dist(GlideKeys keys, int a, int b) {
        float dx = keys.x[a] - keys.x[b], dy = keys.y[a] - keys.y[b];
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private void insert(float c, String word, int id) {
        int at = found < limit ? found++ : limit - 1;
        while (at > 0 && bestCost[at - 1] > c) {
            bestCost[at] = bestCost[at - 1];
            bestWord[at] = bestWord[at - 1];
            bestId[at] = bestId[at - 1];
            at--;
        }
        bestCost[at] = c;
        bestWord[at] = word;
        bestId[at] = id;
    }

    /**
     * 본보기 seq[0..kn)와 자취의 짝짓기 비용. 모든 줄의 최솟값이 bound를 넘으면 그만 잰다 (bound보다 큰 값을 돌려준다).
     * D[j][m] = 꼭짓점 j를 자취 점 m에 짝지었을 때까지의 비용 = 꼭짓점 비용 + 선분 j-1에 짝지은 점 (m'..m]의 비용 + D[j-1][m'].
     */
    private float align(GlideKeys keys, int kn, float bound) {
        float w = pathWeight / M, a = vertexWeight, bw = backWeight;
        // 첫 꼭짓점: 그 앞의 점은 첫 키에 짝짓는다
        float vx = keys.x[seq[0]], vy = keys.y[seq[0]];
        float pre = 0;
        for (int m = 0; m < M; m++) {
            float dx = gx[m] - vx, dy = gy[m] - vy, d = dx * dx + dy * dy;
            prev[m] = a * d + w * pre;
            pre += d;
        }
        for (int j = 1; j < kn; j++) {
            float ax = keys.x[seq[j - 1]], ay = keys.y[seq[j - 1]];
            float bx = keys.x[seq[j]], by = keys.y[seq[j]];
            float sx = bx - ax, sy = by - ay, ss = sx * sx + sy * sy;
            float inv = ss > 0 ? (float) (1 / Math.sqrt(ss)) : 0;
            // p: 선분에서 벗어난 거리 제곱의 누적, back: 선분 방향을 거슬러 간 길이의 누적 (점 m-1 → m)
            float p = 0, back = 0, along = 0, best = Float.MAX_VALUE, rowMin = Float.MAX_VALUE;
            for (int m = 0; m < M; m++) {
                // 점 m과 선분 (a, b)의 거리 제곱
                float px = gx[m] - ax, py = gy[m] - ay;
                float dot = px * sx + py * sy;
                float u = dot * inv;
                if (m > 0 && u < along) back += along - u;
                along = u;
                float t = ss > 0 ? dot / ss : 0;
                if (t < 0) t = 0;
                else if (t > 1) t = 1;
                float qx = px - t * sx, qy = py - t * sy;
                p += qx * qx + qy * qy;
                float cost = w * p + bw * back;
                float cand = prev[m] - cost;
                if (cand < best) best = cand;
                float dx = gx[m] - bx, dy = gy[m] - by;
                float v = a * (dx * dx + dy * dy) + cost + best;
                cur[m] = v;
                if (v < rowMin) rowMin = v;
            }
            if (rowMin >= bound) return rowMin;
            System.arraycopy(cur, 0, prev, 0, M);
        }
        // 마지막 꼭짓점 뒤의 점은 마지막 키에 짝짓는다
        float lx = keys.x[seq[kn - 1]], ly = keys.y[seq[kn - 1]];
        float post = 0, best = Float.MAX_VALUE;
        for (int m = M - 1; m >= 0; m--) {
            float v = prev[m] + w * post;
            if (v < best) best = v;
            float dx = gx[m] - lx, dy = gy[m] - ly;
            post += dx * dx + dy * dy;
        }
        return best;
    }

    /** 본보기를 자취처럼 길이로 고르게 M개 점으로 찍어, 같은 차례의 자취 점과의 거리 제곱 평균 × propWeight. */
    private float proportional(GlideKeys keys, int kn, float len, float bound) {
        float ends = 0;
        if (endsWeight > 0) {
            float ex = gx[0] - keys.x[seq[0]], ey = gy[0] - keys.y[seq[0]];
            float fx = gx[M - 1] - keys.x[seq[kn - 1]], fy = gy[M - 1] - keys.y[seq[kn - 1]];
            ends = endsWeight * (ex * ex + ey * ey + fx * fx + fy * fy);
        }
        // 무게중심을 맞춘 거리 제곱 합은 0보다 작지 않으므로, 더하는 도중 propWeight × 합만으로 bound를 넘으면 그만 잰다
        float stop = propWeight > 0 ? (bound - ends) * M / propWeight : Float.MAX_VALUE;
        float step = len / (M - 1), sum = 0, sdx = 0, sdy = 0;
        int j = 0;
        float ax = keys.x[seq[0]], ay = keys.y[seq[0]];
        float segLen = dist(keys, seq[0], seq[Math.min(1, kn - 1)]), done = 0;
        for (int m = 0; m < M; m++) {
            float at = m * step;
            while (j < kn - 2 && at > done + segLen) {
                done += segLen;
                j++;
                ax = keys.x[seq[j]];
                ay = keys.y[seq[j]];
                segLen = dist(keys, seq[j], seq[j + 1]);
            }
            float t = segLen > 0 ? Math.min(1f, (at - done) / segLen) : 0;
            float px = ax + t * (keys.x[seq[j + 1]] - ax), py = ay + t * (keys.y[seq[j + 1]] - ay);
            float dx = gx[m] - px, dy = gy[m] - py;
            sum += dx * dx + dy * dy;
            if (sum >= stop) return bound;
            sdx += dx;
            sdy += dy;
        }
        float centered = sum - (sdx * sdx + sdy * sdy) / M;
        return (propWeight * sum + shapeWeight * centered) / M + ends;
    }

    /** 자취를 길이로 고르게 M개 점으로 다시 찍는다. 움직인 거리가 없으면 false. */
    private boolean resample(float[] xs, float[] ys, int n) {
        float total = 0;
        for (int i = 1; i < n; i++) total += (float) Math.hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]);
        gestureLength = total;
        if (total <= 1e-4f) return false;
        float step = total / (M - 1);
        gx[0] = xs[0];
        gy[0] = ys[0];
        int out = 1;
        float acc = 0;
        float px = xs[0], py = ys[0];
        for (int i = 1; i < n && out < M; i++) {
            float qx = xs[i], qy = ys[i];
            float d = (float) Math.hypot(qx - px, qy - py);
            while (d > 0 && acc + d >= step && out < M) {
                float t = (step - acc) / d;
                px = px + t * (qx - px);
                py = py + t * (qy - py);
                gx[out] = px;
                gy[out] = py;
                out++;
                d = (float) Math.hypot(qx - px, qy - py);
                acc = 0;
            }
            acc += d;
            px = qx;
            py = qy;
        }
        while (out < M) {
            gx[out] = xs[n - 1];
            gy[out] = ys[n - 1];
            out++;
        }
        return true;
    }
}
