package com.alternative_studios.newswipe.suggest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 한국어 추천·다음 단어 예측의 순위를 한 확률 모형으로 매기고 후보를 모은다. 자동 수정은 {@link KoreanCorrect}, 사전에 없는
 * 꼴을 만드는 일(조사·의존 명사·어미 붙이기, 내가 쓴 어미)은 {@link KoreanForms}, 사전으로 낱말의 꼴을 알아보는 일(명사인지,
 * 용언 어간인지)은 {@link KoreanMorph}가 맡는다.
 *
 * <p>후보 단어 w의 점수 = P(w | 앞 단어)이며, 다음을 섞는다.
 * <ul>
 *   <li>기본 사전: λ·P(w|앞 단어) + (1-λ)·P(w). 앞 단어와의 관계는 다음 단어 사전({@link NextWords})에서 온다.</li>
 *   <li>내 기록({@link UsageHistory}, {@link UserDictionary}): 내가 그 단어를 쓴 비율(기록이 쌓일수록 더 믿는다, 최대
 *       USER_MAX)과 최근에 쓴 단어 위에, 내가 앞 단어의 끝 글자 다음에 쓴 비율과 그 앞 단어 다음에 쓴 비율을 차례로 보간한다
 *       (문맥마다 쓴 횟수만큼 믿는다, {@link Context#score}).</li>
 *   <li>내 어미 버릇: 같은 어간의 꼴 중 내가 다른 말에서 자주 쓴 어미를 앞세운다 ({@link #E_MAX}).</li>
 *   <li>입력란 종류: 검색 칸에서는 조사가 붙은 말을 뒤로 미룬다 (검색어에는 조사를 거의 붙이지 않는다).</li>
 * </ul>
 * 후보는 접두사가 맞는 사전 단어, 앞 단어 다음에 자주 오는 단어, 내가 쓴 단어, 명사에 조사를 붙인 말, 초성 검색,
 * 오타가 섞인 접두사에서 모은다. 화면 스레드에서 부른다 (사전은 이미 읽혀 있어야 한다).
 */
final class KoreanSuggest {
    /** 입력란 종류. */
    static final int FIELD_NORMAL = 0, FIELD_SEARCH = 1;

    // 순위 모형의 계수 (dict/eval/SuggestEval.java로 맞춘 값. 평가 도구가 다른 값을 넣어 볼 수 있게 final로 두지 않는다).
    /** 내 기록을 믿는 최대 비율과, 그 절반에 이르는 기록 수. */
    static double USER_MAX = 0.5, USER_HALF = 300;

    /**
     * 내 기록의 문맥 (앞 단어의 끝 글자, 앞 단어)을 믿는 정도: 그 문맥 다음에 쓴 횟수 n과 다른 단어 수 t로
     * λ = n / (n + K·t) (Witten-Bell). 한 번 이어 쓴 앞 단어도 바로 절반쯤 믿어 빨리 배운다. 끝 글자 문맥('-고' 다음에
     * 내가 쓰는 말)은 여러 앞 단어에 걸친 버릇이라 A_END보다 더 믿지 않는다. K가 0이면 그 문맥을 쓰지 않는다.
     */
    static double K_END = 2.0, A_END = 0.15, K_BI = 1.0;

    /**
     * 입력 상태(0 = 다음 단어 예측, 1 = 한 글자, 2 = 두 글자, 3 = 세 글자 이상 쳤을 때)마다 내 단어 비율(mu)·최근 단어(CACHE_W)·
     * 내 기록 문맥(앞 단어와 그 끝 글자)을 믿는 정도에 곱하는 값 (dev로 맞춘 값). 한 글자일 때는 최근 단어가 가장 쓸모 있고(끄면
     * -0.45%p), 두 글자부터는 내가 쓴 말을 더 믿고 최근 단어는 덜 믿는 편이, 예측은 내 문맥을 더 믿고 내 단어 비율은 덜 믿는
     * 편이 낫다. 곱한 값이 1을 넘지 않게 자른다 (내 단어 비율을 너무 믿으면 사전에 있는 말이 사라진다: 두 글자 ×3은 -1.6%p).
     */
    static final double[] USER_BY_STATE = {0.5, 1, 1.5, 0.5}, CACHE_BY_STATE = {1, 1, 0, 1}, CTX_BY_STATE = {1.5, 0.5, 1, 1};

    /** 입력 중인 word의 상태 (한글 글자·자모 수, 0이면 예측). */
    static int stateOf(String word) {
        if (word == null || word.isEmpty()) return 0;
        int n = 0;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c >= 0xAC00 && c <= 0xD7A3 || c >= 0x3131 && c <= 0x3163) n++;
        }
        return Math.max(1, Math.min(3, n));
    }

    /** 최근에 쓴 단어(UsageHistory.RECENT개)를 믿는 비율: 대화 안에서 되풀이되는 말(이름, 주제어)을 앞세운다. */
    static double CACHE_W = 0.03;

    /**
     * 어미 버릇 (내가 쓴 어미를 다른 어간에도): 후보를 {종류, 앞 꼴, 어미}로 나눠({@link KoreanForms#split}), 같은 앞 꼴 후보들의
     * 점수 합 × 내가 그 종류에서 그 어미를 쓴 비율 × ε를 더한다 (없어·싶어처럼 '-어'를 많이 쓰면 있다보다 있어를 앞세운다).
     * ε = E_MAX × N / (N + E_HALF) (N = 그 종류의 어미를 쓴 횟수). 후보 사이의 순서만 바꾸므로 어색한 꼴이 새로 생기지 않는다.
     */
    static double E_MAX = 0.5, E_HALF = 50;

    /**
     * 다음 단어 예측을 보여 줄 가장 높은 후보의 최소 점수 P(w|앞 단어) (사람이 쓴 글로 맞춘 값). 내 기록을 쌓으며 쳤을 때
     * 예전 기준(근거 조각 중 큰 것 ≥ 0.25)보다 예측이 두세 배 자주 보이고 맞힌 예측도 두 배쯤 많으며, 보인 예측의 세 칸 적중률은
     * 15~30%다 (기록이 없으면 10~25%). 더 내리면 틀린 예측이 도구 막대를 가리는 일이 늘어난다.
     */
    static double PREDICT_MIN = 0.08;

    /**
     * 예측을 보였지만 고르지 않고 다른 말을 친 횟수 g마다 그 예측 점수에 곱하는 값 (IGNORED_FACTOR^g). 앞 단어의 끝 글자
     * 문맥에서 고르지 않은 횟수는 IGNORED_END만큼만 센다. 그 말을 그 앞 단어 다음에 실제로 쓰면 기록을 지운다.
     */
    static double IGNORED_FACTOR = 0.5, IGNORED_END = 0;

    /**
     * 이만큼은 고르지 않아도 깎지 않는다: 한두 번 지나친 예측도 다음에는 맞기도 하므로 세 번째부터 깎는다 (dev에서 늘 깎는 것보다
     * 맞힌 예측을 덜 잃었다).
     */
    static double IGNORED_GRACE = 2;

    /** 내가 이어 쓴 기록에서 예측 후보로 쓸 최소 횟수 (한 번 이어 쓴 것만으로 예측하면 틀린 예측이 크게 는다). */
    static int PRED_USER_MIN = 2;

    /** 앞 단어 끝 글자 문맥의 키 (낱말에는 ~가 없다). UsageHistory의 단어 쌍에 앞 단어 대신 넣는다. */
    static String endKey(String prev) {
        return prev == null || prev.isEmpty() ? null : "~" + prev.charAt(prev.length() - 1);
    }

    /**
     * 입력 중인 마지막 모음을 한 번 더 탭해야(ㅓ+ㅓ → ㅕ) 맞는 후보에 곱하는 값 ({@link HangulRange#doubledVowel}). 1이면 연속 탭으로
     * 치는 사용자가 가장 많이 얻지만 밀어서 치는 사용자는 '너'에서도 '녀석' 같은 말이 끼어들어 손해라, 둘 다 지키는 값 (dev).
     */
    static double DOUBLED_FACTOR = 0.1;

    /** 오타 비용 1당 확률에 곱하는 값의 로그 (추천에서 오타가 섞인 접두사 후보, 자동 수정). */
    static double TYPO_PENALTY = 3.0;

    /**
     * 오타가 섞인 접두사를 찾을 때의 최대 비용과, 후보로 볼 최소 빈도(100만 어절당). 예전에는 85로 흔한 말만 찾아 제주도·챙길 같은
     * 말은 오타를 고쳐 보일 수 없었다. 0(모든 사전 단어)이면 조정에 쓰지 않은 16개 말뭉치에서 오타 섞인 단어가 치는 중에 보이는
     * 비율이 14% → 36%(첫 초성 오타 찾기 포함), 다 친 뒤까지 34% → 70%이고, 바르게 친 글의 키 절약률은 그대로다.
     */
    static float FUZZY_MAX = 1.0f;

    static double FUZZY_MIN_FREQ = 0;

    /** 접두사가 맞는 후보가 충분해도 오타가 섞인 접두사 후보를 찾을지, 그 후보의 오타 비용 1당 확률에 곱하는 값의 로그. */
    static boolean FUZZY_ALWAYS = false;

    static double FUZZY_PENALTY = 3.0;

    /** 오타가 섞인 접두사 후보를 몇 개까지 찾을지 (사전 점수가 높은 것부터). */
    static int FUZZY_N = 8;

    /** 검색 칸에서 사전 단어에 조사가 붙은 말에 곱하는 값. */
    static double SEARCH_PARTICLE = 0.45;

    /** 띄어 쓰지 않고 이어 친 말의 후보에 곱하는 값과, 접두사가 맞는 후보가 충분해도 늘 찾을지. */
    static double SPLIT_FACTOR = 1.0;

    /** 이어 붙일 근거로 볼 단어 쌍의 최소 P(뒷말|앞말). */
    static double SPLIT_MIN_P = 0.03;

    static boolean SPLIT_ALWAYS = false;

    /** 다음 단어 사전이 없을 때 단어 사전 점수를 확률로 되돌리는 기준 (build_ko_model.py로 만든 사전과 비슷하게). */
    private static final double FALLBACK_LN_TOP = 8.8, FALLBACK_LN_BOTTOM = 1.6;

    static final class Result {
        final String[] words;
        /** 스페이스를 누르면 이 칸의 단어로 고친다 (자동 수정 미리 보기). 없으면 -1. */
        final int correction;
        /** 입력 중인 단어 없이 앞 단어만 보고 예측한 다음 단어인지. */
        final boolean prediction;
        /** 예측일 때 맨 위 후보의 점수 (PREDICT_MIN과 견준다). */
        double confidence;

        Result(String[] words, int correction, boolean prediction) {
            this.words = words;
            this.correction = correction;
            this.prediction = prediction;
        }

        static final Result EMPTY = new Result(new String[0], -1, false);
    }

    /**
     * 앞 단어의 끝 글자(조사·어미)로 본 다음 단어 분포를 믿는 최대 비율과, 그 절반에 이르는 앞 단어 수
     * ({@link EndingContext}). 앞 단어의 단어 쌍이 없을 때(사전에 없거나 드문 꼴)도 '을' 뒤에는 용언이, '는' 뒤에는 의존 명사가
     * 오기 쉽다는 것을 쓴다. 0이면 쓰지 않는다.
     */
    static double ENDING_MAX = 0.3, ENDING_HALF = 20;

    /**
     * 사전에 없는 말을 내 기록에서 추천하려면 이만큼 써야 한다. 한 번만 쓴 말은 흔한 단어의 오타로 보이지 않을 때만
     * (자동 수정이 고치지 않을 말일 때만) 추천한다: 신조어·이름은 두 번째부터 추천하고, 한 번 친 오타는 끼어들지 않게.
     */
    static int LEARNED_MIN = 1;

    /**
     * 한 번만 쓴 말이 오타로 보이는지 (자동 수정 후보가 있는지). 학습할 때 백그라운드에서 재 두고({@link #noteLearned}),
     * 재 두지 않은 말(앱을 다시 켠 뒤 등)은 추천 한 번에 TYPO_CHECKS개까지만 화면 스레드에서 잰다.
     */
    private final Map<String, Boolean> typoLike = new java.util.concurrent.ConcurrentHashMap<>();

    private static final int TYPO_CHECKS = 4;

    private int typoBudget;

    private final WordDictionary dict;

    private final NextWords next;

    private final EndingContext ending;

    private final TypoModel typo;

    private final double[] uni = new double[256];
    private final KoreanMorph morph;
    private final KoreanForms forms;
    private final KoreanCorrect corrector;

    /** 다음 단어 사전 (없으면 null). */
    NextWords next() {
        return next;
    }

    KoreanSuggest(WordDictionary dict, NextWords next, TypoModel typo) {
        this.dict = dict;
        this.next = next;
        this.typo = typo;
        if (next == null) NextWords.fillUnigram(uni, FALLBACK_LN_TOP, FALLBACK_LN_BOTTOM);
        else for (int s = 0; s < 256; s++) uni[s] = next.unigram(s);
        ending = EndingContext.build(dict, next);
        morph = new KoreanMorph(dict, uni);
        forms = new KoreanForms(dict, morph);
        corrector = new KoreanCorrect(this, dict, morph, typo);
    }

    /** 앞 단어 정보 (자동 수정이 쓴다). */
    Context context(String prev, int field, UserDictionary user, UsageHistory usage) {
        return new Context(prev, field, user, usage);
    }

    /** 사전에 없는 word를 고칠 단어 ({@link KoreanCorrect#correct}). */
    String correct(String word, String prev, int field, UserDictionary user, UsageHistory usage) {
        if (BROKEN_JAMO && BrokenJamo.has(word)) return correctBroken(word, prev, field, user, usage);
        return corrector.correct(word, prev, field, user, usage);
    }

    /** 겹모음·겹받침이 깨진 말(고ㅔㄴ찮아요 → 괜찮아요, 엊ㅅ이 → 없이)도 추천·자동 수정할지 ({@link BrokenJamo}). */
    static boolean BROKEN_JAMO = true;

    /**
     * 겹모음·겹받침이 깨진 word의 자동 수정: 되살린 말을 싼 것부터 보아, 맞는 말이면 그것으로, 그대로는 틀린 말이면 그 말을 다시 고친
     * 것으로 고친다. 같은 비용으로 맞는 말이 둘 이상 나오면 (어느 쪽인지 모르니) 고치지 않는다.
     */
    private String correctBroken(String word, String prev, int field, UserDictionary user, UsageHistory usage) {
        String found = null;
        float foundCost = 0;
        for (BrokenJamo.Repair r : BrokenJamo.repairs(word, typo)) {
            if (found != null) {
                if (r.cost > foundCost + 1e-4f) break;
            }
            String w = null;
            if (KoreanMorph.hangulSyllables(r.word) == r.word.length()) {
                if (corrector.accepts(r.word)) {
                    w = r.word;
                } else {
                    w = corrector.correct(r.word, prev, field, user, usage);
                    // 사전에 없는 활용형(환장하겠네)은 고칠 것이 없어 null이 온다: 낱말로 그럴듯하면 되살린 말 그대로 쓴다
                    if (w == null && corrector.wordLike(r.word)) w = r.word;
                }
            }
            if (w == null || w.equals(found)) continue;
            if (found != null) return null;   // 같은 비용으로 맞는 말이 둘
            found = w;
            foundCost = r.cost;
        }
        return found;
    }

    /**
     * 앞 단어(cx) 다음에 오는 말의 조사 꼴(을·은·이 …, 받침 짝은 한 종류로)의 비율을 다음 단어 사전에서 모은다 (앞 단어 쌍이 없으면
     * 앞 단어의 끝 글자로 모은 분포). out[k] = 조사 종류 k의 확률 합, 모은 것이 없으면 모두 0. 종류는 {@link #particleClass}.
     */
    void particleClassesAfter(Context cx, double[] out) {
        Arrays.fill(out, 0);
        if (cx.group >= 0) {
            for (int i = next.from(cx.group); i < next.to(cx.group); i++) addClass(out, next.word(i), next.prob(i));
        }
        double sum = 0;
        for (double v : out) sum += v;
        if (sum > 0 || ending == null || cx.prev == null) return;
        int eg = ending.group(cx.prev);
        if (eg >= 0) for (int i = ending.from(eg); i < ending.to(eg); i++) addClass(out, ending.word(i), ending.prob(i));
    }

    private void addClass(double[] out, int id, double p) {
        String w = dict.word(id);
        int k = particleClass(w.substring(w.length() - 1));
        if (k < 0) return;
        String[] sp = WordSuggester.splitParticle(w);
        if (sp != null && sp[1].length() == 1) out[k] += p;
    }

    /** 한 글자 조사의 종류 (받침에 따라 바뀌는 짝은 같은 종류: 을·를, 은·는, 이·가, 와·과). 조사가 아니면 -1. */
    static int particleClass(String p) {
        int i = PARTICLE_CLASSES.indexOf(p);
        return p.length() != 1 || i < 0 ? -1 : PARTICLE_CLASS_OF[i];
    }

    static final String PARTICLE_CLASSES = "을를은는이가와과로에의도만랑";
    private static final int[] PARTICLE_CLASS_OF = {0, 0, 1, 1, 2, 2, 3, 3, 4, 5, 6, 7, 8, 9};
    static final int PARTICLE_CLASS_COUNT = 10;

    /** 자동 수정이 맞는 말로 알아볼 목록 ({@link KoreanCorrect#setKnown}). */
    void setKnownWords(KnownWords k) {
        corrector.setKnown(k);
    }

    /** 사전에 없는 word가 한국어 낱말로 그럴듯한지 ({@link KoreanCorrect#plausible}). */
    /** word를 마지막으로 자동 수정할 때 고친 단어와 겨룬 다음 후보 (추천란에 보인다). */
    String correctionAlternative(String word) {
        return corrector.alternativeFor(word);
    }

    /** 추천란에만 보일, 끝 글자의 어미를 잘못 친 말의 바른 꼴 ({@link KoreanCorrect#endingCandidates}). */
    List<String> endingCandidates(String word, int max) {
        return corrector.endingCandidates(word, max);
    }

    boolean plausible(String word) {
        return corrector.plausible(word);
    }

    /** 학습할 때 (백그라운드): 내가 쓴 어미를 기록한다 ({@link KoreanForms#learnEndings}). */
    void learnEndings(String w, UsageHistory usage, long now) {
        forms.learnEndings(w, usage, now);
    }

    /** 사전에 격조사를 붙인 말이 있는 명사인지 ({@link KoreanMorph#nounLike}). */
    boolean nounLike(String w) {
        return morph.nounLike(w);
    }

    WordDictionary dict() {
        return dict;
    }

    /** 빈도(100만 어절당)가 perMillion 이상인 가장 낮은 사전 점수. */
    int scoreFor(double perMillion) {
        for (int s = 1; s < 256; s++) if (uni[s] * 1e6 >= perMillion) return s;
        return 255;
    }

    /** 순위를 매기는 동안 쓰는 앞 단어 정보. */
    final class Context {
        final String prev;
        final int group;            // 다음 단어 사전의 묶음 (-1 = 없음)
        final double lambda;
        final UserDictionary user;
        final UsageHistory usage;
        final double mu;            // 내 단어 비율을 믿는 비율
        final long total;
        final int field;
        final int recentN;          // 최근 단어 수
        // 내 기록 문맥 (일반 → 구체 순: 앞 단어 끝 글자, 앞 단어)의 키, 쓴 횟수 합, 믿는 비율
        final String[] uKey = new String[2];
        final int[] uN = new int[2];
        int state = -1;   // 입력 상태 (stateOf, -1 = 따지지 않음: 자동 수정 등)
        String typed = "";   // 입력 중인 단어 (예측이면 빈 문자열)
        /** 후보가 처음 들어온 곳 (SRC_*, 재정렬의 특징). */
        final Map<String, Integer> src = new HashMap<>();

        /** pool에 새로 들어온 후보에 들어온 곳을 적는다. */
        void tag(Map<String, Double> pool, int source) {
            if (pool.size() == src.size()) return;
            for (String w : pool.keySet()) src.putIfAbsent(w, source);
        }
        final double[] uA = new double[2];
        int uK;
        final int endGroup;         // 앞 단어 끝 글자의 묶음 ({@link EndingContext}, -1 = 없음)
        final double nu;            // 끝 글자 분포를 믿는 비율
        final String[][] learnedEndings = new String[3][];   // 내가 쓴 어미를 더한 어미 목록 (종류마다, 처음 쓸 때 만든다)

        Context(String prev, int field, UserDictionary user, UsageHistory usage) {
            this.prev = prev;
            this.field = field;
            int pid = prev == null ? -1 : dict.indexOf(prev);
            group = pid >= 0 && next != null ? next.group(pid) : -1;
            lambda = group >= 0 ? next.lambda(group) : 0;
            endGroup = ending == null || ENDING_MAX <= 0 ? -1 : ending.group(prev);
            if (endGroup >= 0) {
                int h = ending.heads(endGroup);
                nu = ENDING_MAX * h / (h + ENDING_HALF);
            } else {
                nu = 0;
            }
            this.user = user;
            this.usage = usage;
            total = usage == null ? 0 : usage.totalIfLoaded();
            mu = total == 0 ? 0 : USER_MAX * total / (total + USER_HALF);
            recentN = usage == null || CACHE_W <= 0 ? 0 : usage.recentSize();
            if (total > 0 && prev != null) {
                addContext(endKey(prev), K_END, A_END);
                addContext(prev, K_BI, 1);
            }
        }

        private void addContext(String key, double k, double cap) {
            if (key == null || k <= 0) return;
            int[] st = usage.contextStatsIfLoaded(key);
            if (st[0] == 0) return;
            uKey[uK] = key;
            uN[uK] = st[0];
            uA[uK] = Math.min(cap, st[0] / (st[0] + k * st[1]));
            uK++;
        }

        /** 앞 단어와 id의 단어 쌍이 다음 단어 사전에 있는지. */
        boolean hasPair(int id) {
            return group >= 0 && next.find(group, id) >= 0;
        }

        /** 번호가 커지는 순서로 hasPair를 물을 때 쓴다 (자동 수정이 사전 전체를 훑을 때 단어마다 이진 탐색하지 않는다). */
        PairScan pairScan() {
            return new PairScan();
        }

        final class PairScan {
            private int at = group >= 0 ? next.lowerBound(group, 0) : 0;
            private final int end = group >= 0 ? next.groupEnd(group) : 0;

            /** hasPair(id)와 같다. id는 앞서 물은 것보다 작으면 안 된다. */
            boolean has(int id) {
                while (at < end && next.wordAt(at) < id) at++;
                return at < end && next.wordAt(at) == id;
            }
        }

        /** 기본 사전 모형의 P(w|앞 단어). id = 사전 번호 (-1이면 사전에 없는 말). */
        double model(int id) {
            if (id < 0) return 0;
            double pu = uni[dict.score(id)];
            if (endGroup >= 0) {   // 단어 쌍이 없을 때 물러설 곳: 끝 글자 분포와 단어 빈도를 섞는다
                int e = ending.find(endGroup, id);
                pu = (1 - nu) * pu + (e >= 0 ? nu * ending.prob(e) : 0);
            }
            if (group < 0) return pu;
            int k = next.find(group, id);
            return k >= 0 ? lambda * next.prob(k) + (1 - lambda) * pu : (1 - lambda) * pu;
        }

        /** 내가 w를 쓴 비율. */
        double mine(String w) {
            int c = usage.countIfLoaded(w);
            if (user != null) c = Math.max(c, user.knownCountIfLoaded(w));
            return c / (total + 30.0);
        }

        /** 입력 상태에 따른 배율 (상태를 따지지 않으면 1). */
        private double byState(double[] f) {
            return state < 0 ? 1 : f[state];
        }

        /**
         * P(w|앞 단어): 기본 사전 모형과 내 단어 비율, 최근 단어를 섞은 위에 내 기록 문맥을 일반 → 구체 순으로 보간한다
         * (p ← λ·c(문맥, w)/c(문맥) + (1-λ)·p).
         */
        double score(String w, int id) {
            double m = Math.min(1, mu * byState(USER_BY_STATE));
            double p = m == 0 ? model(id) : (1 - m) * model(id) + m * mine(w);
            double cw = Math.min(1, CACHE_W * byState(CACHE_BY_STATE));
            if (recentN > 0) p = (1 - cw) * p + cw * usage.recentCount(w) / recentN;
            double xs = byState(CTX_BY_STATE);
            for (int i = 0; i < uK; i++) {
                double a = Math.min(1, uA[i] * xs);
                p = a * usage.pairCountIfLoaded(uKey[i], w) / uN[i] + (1 - a) * p;
            }
            if (p <= 0 && user != null && user.knownCountIfLoaded(w) > 0) p = 1e-7;   // 기록을 아직 읽지 않았을 때
            return p * fieldFactor(w, field);
        }
    }

    /**
     * 입력란 종류에 따른 배율. 메시지 칸에서 대화체 어미를 앞세우는 것도 재 보았지만(dict/eval), 구어체 보완 목록이 이미
     * 대화체를 올려 두어서 오히려 키 절약률이 떨어졌다. 그래서 검색 칸만 따로 다룬다.
     */
    private double fieldFactor(String w, int field) {
        if (field == FIELD_SEARCH && WordSuggester.isDictWordWithParticle(dict, w)) return SEARCH_PARTICLE;
        return formal(w) ? FORMAL_FACTOR : written(w) ? WRITTEN_FACTOR : 1;
    }

    static double WRITTEN_FACTOR = 0.5;

    /** 기사체 서술(했다, 있었다, 한다, 먹는다). */
    static boolean written(String w) {
        int n = w.length();
        if (n < 2 || w.charAt(n - 1) != '다') return false;
        char c = w.charAt(n - 2);
        if (c < 0xAC00 || c > 0xD7A3) return false;
        int t = (c - 0xAC00) % 28;
        return t == 20 && c != '겠' || t == 4 && (c == '는' || (c - 0xAC00) % 588 / 28 == 0 && c != '안');   // 했다, 는다, 한다
    }

    /** 합쇼체 어미(-습니다, -ㅂ니다, -습니까): 사전 빈도는 뉴스·웹 글에서 와서 휴대폰으로 쓰는 글보다 높게 잡혀 있다. */
    static double FORMAL_FACTOR = 0.5;

    static boolean formal(String w) {
        int n = w.length();
        if (n < 3 || w.charAt(n - 2) != '니' || (w.charAt(n - 1) != '다' && w.charAt(n - 1) != '까')) return false;
        char c = w.charAt(n - 3);
        return c == '습' || c >= 0xAC00 && c <= 0xD7A3 && (c - 0xAC00) % 28 == 17;   // 받침 ㅂ (합니다, 갑니다)
    }

    /**
     * 입력 중인 word에 맞는 추천. fix(스페이스에서 고칠 단어, 없으면 null)가 있으면 맨 앞에 넣고 표시한다.
     */
    Result suggest(String word, String prev, int field, UserDictionary user, UsageHistory usage, String fix, int max) {
        if (word.isEmpty()) return predict(prev, field, user, usage, max);
        if (BROKEN_JAMO && BrokenJamo.has(word)) {
            Result r = suggestBroken(word, prev, field, user, usage, fix, max);
            if (r != null) return r;
        }
        return suggestPlain(word, prev, field, user, usage, fix, max);
    }

    /** suggest에서 깨진 겹모음을 되살리지 않고 word 그대로 찾는다. */
    private Result suggestPlain(String word, String prev, int field, UserDictionary user, UsageHistory usage, String fix, int max) {
        Context cx = new Context(prev, field, user, usage);
        cx.state = stateOf(word);
        cx.typed = word;
        Map<String, Double> pool = new HashMap<>();

        boolean initials = isInitials(word);
        if (initials) {
            for (int id : dict.chosungIds(word, 24)) add(pool, cx, dict.word(id), id, 1);
            if (usage != null) {
                // 내가 쓴 단어 중 초성이 맞는 것
                for (String w : chosungMatches(usage, word)) add(pool, cx, w, dict.indexOf(w), 1);
            }
            cx.tag(pool, SRC_INITIALS);
        } else {
            for (int id : dict.lookupIds(word, 12)) add(pool, cx, dict.word(id), id, 1);
            if (cx.group >= 0) addInRanges(pool, cx, word, next, cx.group);            // 앞 단어 다음에 자주 오는 말
            if (cx.endGroup >= 0) addInRanges(pool, cx, word, ending, cx.endGroup);   // 앞 단어 끝 글자 다음에 자주 오는 말
            cx.tag(pool, SRC_DICT);
            if (usage != null) {
                typoBudget = TYPO_CHECKS;
                for (String w : usage.prefixIfLoaded(word, 1)) {
                    int id = dict.indexOf(w);
                    // 사전에 없는 말은 두 번 이상 썼을 때만 (한 번 친 오타가 추천에 끼어들지 않게)
                    if (id >= 0 || learnedEnough(w, usage.countIfLoaded(w))) add(pool, cx, w, id, 1);
                }
            }
            if (user != null) {
                for (String w : user.lookupIfLoaded(word, true, 6)) add(pool, cx, w, dict.indexOf(w), 1);
            }
            cx.tag(pool, SRC_MINE);
            forms.addParticles(pool, cx, word);
            cx.tag(pool, SRC_PARTICLE);
            forms.addBound(pool, cx, word);
            cx.tag(pool, SRC_BOUND);
            // 만든 활용형은 사전 후보가 모자랄 때만 빈칸을 채운다 (사전에 있는 말을 밀어내면 손해가 크다)
            if (pool.size() < max) forms.addBelow(pool, cx, word);
            cx.tag(pool, SRC_ENDING);
            if ((SPLIT_ALWAYS || pool.size() < max) && KoreanMorph.hangulSyllables(word) >= 2) addSplits(pool, cx, word);
            cx.tag(pool, SRC_SPLIT);
            if ((FUZZY_ALWAYS || pool.size() < max) && KoreanMorph.hangulSyllables(word) >= 2) {
                int[] ids = new int[FUZZY_N];
                float[] cost = new float[FUZZY_N];
                int n = dict.fuzzyPrefix(word, typo, FUZZY_MAX, scoreFor(FUZZY_MIN_FREQ), FUZZY_N, ids, cost);
                for (int i = 0; i < n; i++) {
                    String candidate = dict.word(ids[i]);
                    if (pool.containsKey(candidate)) continue;
                    add(pool, cx, candidate, ids[i], Math.exp(-FUZZY_PENALTY * cost[i]));
                }
            }
            cx.tag(pool, SRC_TYPO);
        }
        pool.remove(word);
        if (DOUBLED_FACTOR != 1 && HangulRange.doubledVowel(word) != null) {
            // 모음을 한 번 더 탭해 이중모음이 되어야 맞는 말 ('안너' → 안녕하세요)은 그럴 수 있을 만큼만 믿는다
            for (Map.Entry<String, Double> e : pool.entrySet()) {
                if (HangulRange.onlyDoubled(e.getKey(), word)) e.setValue(e.getValue() * DOUBLED_FACTOR);
            }
        }
        List<String> ranked = rank(pool, cx);

        List<String> out = new ArrayList<>(max);
        if (fix != null) out.add(fix);
        for (String w : ranked) {
            if (out.size() >= max) break;
            if (!w.equals(fix)) out.add(w);
        }
        return new Result(out.toArray(new String[0]), fix != null ? 0 : -1, false);
    }

    /**
     * 겹모음·겹받침이 깨진 word의 추천 ({@link BrokenJamo}): 되살린 말마다 추천을 구해, 가장 싼 것의 추천을 앞에 두고 다른 것의 첫
     * 후보도 한 칸씩 보인다. 되살린 말이 그대로 맞는 말이면 (보통 추천에서는 친 말 자신을 빼므로) 그 말을 먼저 넣는다.
     * 되살릴 수 없으면 null.
     */
    private Result suggestBroken(String word, String prev, int field, UserDictionary user, UsageHistory usage, String fix, int max) {
        List<BrokenJamo.Repair> repairs = BrokenJamo.repairs(word, typo);
        if (repairs.isEmpty()) return null;
        List<List<String>> lists = new ArrayList<>();
        for (BrokenJamo.Repair r : repairs) {
            List<String> l = new ArrayList<>();
            boolean whole = KoreanMorph.hangulSyllables(r.word) == r.word.length();
            // 되살린 말이 그대로 맞는 말이면 앞에 둔다 (사전에 없는 활용형 환장하겠네도: 추천은 친 말 자신을 빼므로 따로 넣는다)
            if (whole && (corrector.accepts(r.word) || corrector.wordLike(r.word)
                    || user != null && user.isKnownIfLoaded(r.word, true))) l.add(r.word);
            for (String w : suggestPlain(r.word, prev, field, user, usage, null, max).words) if (!l.contains(w)) l.add(w);
            if (!l.isEmpty()) lists.add(l);
        }
        if (lists.isEmpty() && fix == null) return null;
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        if (fix != null) out.add(fix);
        // 다른 되살림의 첫 후보가 들어갈 자리를 남겨 두고 가장 싼 것의 추천을 채운다
        int others = 0;
        for (int k = 1; k < lists.size(); k++) if (!lists.get(0).contains(lists.get(k).get(0))) others++;
        int firstQuota = Math.max(1, max - Math.min(others, Math.max(0, max - 3)));
        if (!lists.isEmpty()) {
            for (String w : lists.get(0)) {
                if (out.size() >= firstQuota) break;
                out.add(w);
            }
        }
        for (int k = 1; k < lists.size() && out.size() < max; k++) out.add(lists.get(k).get(0));
        for (List<String> l : lists) {
            for (String w : l) {
                if (out.size() >= max) break;
                out.add(w);
            }
        }
        // 남은 칸은 친 말 그대로 찾은 추천으로 채운다 (안ㅁ아 → 안아: 되살린 말이 아닌 쪽이 맞을 수도 있다)
        if (out.size() < max) {
            for (String w : suggestPlain(word, prev, field, user, usage, null, max).words) {
                if (out.size() >= max) break;
                out.add(w);
            }
        }
        out.remove(word);
        return new Result(out.toArray(new String[0]), fix != null ? 0 : -1, false);
    }

    /** 사전에 없는 말 w를 c번 썼을 때 추천해도 되는지. */
    private boolean learnedEnough(String w, int c) {
        if (c >= 2) return true;
        if (c < LEARNED_MIN) return false;
        Boolean t = typoLike.get(w);
        if (t == null) {
            if (typoBudget <= 0) return false;
            typoBudget--;
            t = noteLearned(w);
        }
        return !t;
    }

    /** 사전에 없는 말을 학습했을 때 (백그라운드): 오타로 보이는지 재 둔다. 오타로 보이면 true. */
    boolean noteLearned(String w) {
        if (typoLike.size() > 4000) typoLike.clear();
        boolean t = !dict.contains(w) && corrector.correct(w, null, FIELD_NORMAL, null, null) != null;
        typoLike.put(w, t);
        return t;
    }

    /** 묶음 g(앞 단어나 그 끝 글자 다음에 자주 오는 말)의 단어 중 word로 시작할 수 있는 것을 후보에 넣는다. */
    private void addInRanges(Map<String, Double> pool, Context cx, String word, WordGroups src, int g) {
        int[] rg = new int[4];
        int nr = dict.ranges(word, rg);
        for (int r = 0; r < nr; r++) {
            for (int k = src.lowerBound(g, rg[2 * r]); k < src.to(g); k++) {
                int id = src.word(k);
                if (id >= rg[2 * r + 1]) break;
                String w = dict.word(id);
                if (!w.equals(word)) add(pool, cx, w, id, 1);
            }
        }
    }

    /** 묶음 g의 단어를 모두 후보에 넣는다 (다음 단어 예측). */
    private void addGroup(Map<String, Double> pool, Context cx, WordGroups src, int g) {
        for (int k = src.from(g); k < src.to(g); k++) {
            int id = src.word(k);
            add(pool, cx, dict.word(id), id, 1);
        }
    }

    /**
     * 띄어쓰기를 생략하고 치는 말 ('밥먹' → 밥먹었어): 앞부분이 단어이고, 그 단어 다음에 뒷부분으로 시작하는 말이 온다는 근거가
     * 있을 때만 이어 붙인 후보를 만든다. 근거는 다음 단어 사전의 단어 쌍(P(뒷말|앞말) ≥ SPLIT_MIN_P)이나 내가 두 번 이상
     * 이어 쓴 기록이다. 근거 없이 이어 붙이면 '그런가장', '사솔직히'처럼 말이 안 되는 후보가 빈칸을 채운다.
     * 확률은 P(앞말) × P(뒷말|앞말) × SPLIT_FACTOR. 긴 앞부분부터 두 가지만 본다.
     */
    private void addSplits(Map<String, Double> pool, Context cx, String word) {
        if (SPLIT_FACTOR <= 0) return;
        int n = word.length(), tried = 0;
        for (int k = n - 1; k >= 1 && tried < 2; k--) {
            String head = word.substring(0, k);
            if (KoreanMorph.hangulSyllables(head) != k) continue;
            int hid = dict.indexOf(head);
            if (hid < 0 && (cx.user == null || cx.user.knownCountIfLoaded(head) == 0)) continue;
            tried++;
            double ph = cx.score(head, hid);
            if (ph <= 0) continue;
            String tail = word.substring(k);
            Context ch = new Context(head, cx.field, cx.user, cx.usage);
            if (ch.group >= 0) {
                int[] rg = new int[4];
                int nr = dict.ranges(tail, rg);
                for (int r = 0; r < nr; r++) {
                    for (int i = next.lowerBound(ch.group, rg[2 * r]); i < next.to(ch.group); i++) {
                        int id = next.word(i);
                        if (id >= rg[2 * r + 1]) break;
                        if (next.prob(i) < SPLIT_MIN_P) continue;
                        String suffix = dict.word(id);
                        putSplit(pool, head + suffix, ph * ch.score(suffix, id) * SPLIT_FACTOR);
                    }
                }
            }
            if (cx.usage != null) {
                for (Map.Entry<String, Integer> e : cx.usage.nextIfLoaded(head)) {
                    String w = e.getKey();
                    if (e.getValue() < 2 || w.equals(tail) || !HangulRange.startsWith(w, tail)) continue;
                    putSplit(pool, head + w, ph * ch.score(w, dict.indexOf(w)) * SPLIT_FACTOR);
                }
            }
        }
    }

    private static void putSplit(Map<String, Double> pool, String cand, double sc) {
        if (sc <= 0) return;
        Double old = pool.get(cand);
        if (old == null || old < sc) pool.put(cand, sc);
    }

    /** 입력 중인 단어 없이, 앞 단어 다음에 올 단어를 예측한다. 자신이 없으면 빈 결과. */
    Result predict(String prev, int field, UserDictionary user, UsageHistory usage, int max) {
        if (prev == null || prev.isEmpty()) return Result.EMPTY;
        Context cx = new Context(prev, field, user, usage);
        cx.state = 0;
        Map<String, Double> pool = new HashMap<>();
        if (cx.group >= 0) addGroup(pool, cx, next, cx.group);
        if (cx.endGroup >= 0) addGroup(pool, cx, ending, cx.endGroup);
        for (int i = 0; i < cx.uK; i++) {   // 내가 앞 단어(와 그 끝 글자) 다음에 이어 쓴 말
            for (Map.Entry<String, Integer> e : usage.nextIfLoaded(cx.uKey[i], PRED_USER_MIN)) {
                add(pool, cx, e.getKey(), dict.indexOf(e.getKey()), 1);
            }
        }
        if (pool.isEmpty()) return Result.EMPTY;
        if (usage != null && IGNORED_FACTOR < 1) {
            String ek = endKey(prev);
            for (Map.Entry<String, Double> e : pool.entrySet()) {
                double g = usage.ignoredIfLoaded(prev, e.getKey());
                if (IGNORED_END > 0) g += IGNORED_END * usage.ignoredIfLoaded(ek, e.getKey());
                g -= IGNORED_GRACE;
                if (g > 0) e.setValue(e.getValue() * Math.pow(IGNORED_FACTOR, g));
            }
        }
        List<String> ranked = rank(pool, cx);
        double top = 0;   // 예측을 보일지는 (다시 정렬한 순서가 아니라) 가장 높은 점수로 정한다
        for (double v : pool.values()) top = Math.max(top, v);
        if (top < PREDICT_MIN) return Result.EMPTY;
        int n = Math.min(max, ranked.size());
        Result r = new Result(ranked.subList(0, n).toArray(new String[0]), -1, true);
        r.confidence = top;
        return r;
    }

    private static void add(Map<String, Double> pool, Context cx, String w, int id, double factor) {
        double s = cx.score(w, id) * factor;
        if (s <= 0) return;
        Double old = pool.get(w);
        if (old == null || old < s) pool.put(w, s);
    }

    private List<String> rank(Map<String, Double> pool, Context cx) {
        if (E_MAX > 0 && cx.usage != null) learnedEndings(pool, cx);
        List<Map.Entry<String, Double>> all = new ArrayList<>(pool.entrySet());
        all.sort((a, b) -> {
            int c = Double.compare(b.getValue(), a.getValue());
            if (c != 0) return c;
            c = Integer.compare(a.getKey().length(), b.getKey().length());
            return c != 0 ? c : a.getKey().compareTo(b.getKey());
        });
        List<String> out = new ArrayList<>(all.size());
        for (Map.Entry<String, Double> e : all) out.add(e.getKey());
        int st = cx.state;
        boolean rerank = st >= 0 && RERANK != null && RERANK[st] != null;
        if (rerank || sink != null) {
            int k = Math.min(RERANK_TOP, out.size());
            double[][] rows = null;
            if (sink != null) {
                rows = new double[k][];
                for (int i = 0; i < k; i++) rows[i] = features(cx, out.get(i), all.get(i).getValue());
                sink.accept(cx, out.subList(0, k), rows);
            }
            if (rerank) {
                double[] w = RERANK[st];
                Integer[] order = new Integer[k];
                double[] sc = new double[k];
                double[] row = rows == null ? new double[NF] : null;
                for (int i = 0; i < k; i++) {
                    order[i] = i;
                    if (rows != null) row = rows[i];
                    else {
                        Arrays.fill(row, 0);
                        fillFeatures(cx, out.get(i), all.get(i).getValue(), row);
                    }
                    for (int j = 0; j < NF; j++) sc[i] += w[j] * row[j];
                }
                Arrays.sort(order, (a, b) -> Double.compare(sc[b], sc[a]));   // 같으면 원래 순서
                List<String> top = new ArrayList<>(k);
                for (int i = 0; i < k; i++) top.add(out.get(order[i]));
                for (int i = 0; i < k; i++) out.set(i, top.get(i));
            }
        }
        return out;
    }

    /** 평가용: 순위를 매길 때마다 다시 정렬하기 전의 상위 후보와 특징을 받는다. */
    interface RankSink {
        void accept(Context cx, List<String> top, double[][] features);
    }

    static RankSink sink;

    /**
     * 학습한 재정렬: 점수가 높은 RERANK_TOP개 후보를 입력 상태(예측, 한/두/세 글자 이상)마다 가중치 · {@link #features}로 다시
     * 정렬한다. null이면 다시 정렬하지 않는다. 가중치는 dict/eval/train_rerank.py로 dev 말뭉치에서 맞췄다: 키마다 추천란을
     * 보는 사용자와 가끔 보는 사용자(q = 1, 0.5, 0.25)의 키 절약률 평균을 올리도록 (늘 보는 사용자만 맞추면 '앞에서 보였을 말을
     * 뒤에서 내리게' 되어 늦게 보는 사용자가 손해를 본다). 조정에 쓰지 않은 test 말뭉치에서 키 절약률 +0.28~+0.89%p,
     * 첫 칸만 보는 사용자 +0.5~+1.2%p, 학습을 꺼도 +0.4~+0.8%p. 특징을 바꾸면 다시 학습해야 한다 (dict/README.md).
     */
    static double[][] RERANK = {
            {0.946141, -0.08478, -0.117099, 1.18507, 1.24467, 0.430868, 0.187322, 7.37173, -2.40074, 16.6885, 0.768971, 0, 0, 0, 0, 0, -0.280157, 1.04076, 0.0416213, 0, -2.7555, 0, 0, 0},   // 예측,
            {1.03232, 0.00650861, 0, 0.296267, 1.46845, 0.890658, 0.0670486, 0.858725, 39.6366, 21.545, 0.255517, -4.04204, 0, 0, 0, -0.024893, 0.0749039, 0.171561, -3.51224, 0, -1.30624, 0, 0, 0},   // 한 글자,
            {1.06946, 0, 0, 0.0792111, -0.517832, 0, 0.451835, 21.4611, -9.70515, -1.26509, -0.205843, -6.20343, -1.64547, -6.81555, -16.2869, 0, 0, 2.08593, -0.557627, -0.909582, -0.993799, 0.626066, 5.24797, 0},   // 두 글자,
            {0.930264, 0.0726376, 0.109823, 0.597678, -2.13824, -0.724817, 0.373352, -15.9491, -12.4278, -21.7851, -0.00668426, -4.04204, -4.10294, -2.3257, -12.6935, 0, 0, 0, 0.283655, 0, -6.26873, -2.40411, 2.66955, 0},   // 세 글자 이상
    };

    static int RERANK_TOP = 12;

    /** 후보가 들어온 곳 (재정렬의 특징): 사전(앞 단어 묶음 포함), 내 기록, 조사를 붙인 꼴, 관형형 + 의존 명사, 만든 활용형, 이어 붙인 말, 오타를 고친 꼴, 초성. */
    static final int SRC_DICT = 0, SRC_MINE = 1, SRC_PARTICLE = 2, SRC_BOUND = 3, SRC_ENDING = 4, SRC_SPLIT = 5, SRC_TYPO = 6,
            SRC_INITIALS = 7;

    /** 특징 수 ({@link #features}). */
    static final int NF = 24;

    private static final double FLOOR = 1e-9;

    /**
     * 후보 w의 특징 (모두 화면 스레드에서 바로 셀 수 있는 것): 순위 점수와 그 조각들(사전 문맥 확률, 단어 빈도, 내 기록, 최근
     * 단어), 후보의 종류(사전 단어, 학습한 말, 만든 꼴, 오타를 고친 꼴), 남은 키 수.
     */
    double[] features(Context cx, String w, double score) {
        double[] f = new double[NF];
        fillFeatures(cx, w, score, f);
        return f;
    }

    private void fillFeatures(Context cx, String w, double score, double[] f) {
        int id = dict.indexOf(w);
        boolean inDict = id >= 0;
        f[0] = Math.log(Math.max(score, FLOOR));
        f[1] = inDict ? Math.log(Math.max(cx.model(id), FLOOR)) : Math.log(FLOOR);
        f[2] = inDict ? Math.log(uni[dict.score(id)]) : Math.log(FLOOR);
        f[3] = inDict ? 1 : 0;
        f[4] = inDict && cx.hasPair(id) ? 1 : 0;
        f[5] = inDict && cx.endGroup >= 0 && ending.find(cx.endGroup, id) >= 0 ? 1 : 0;
        UsageHistory u = cx.usage;
        double mine = cx.mu > 0 ? cx.mine(w) : 0;
        f[6] = Math.log(mine + 1e-6);
        for (int i = 0; i < cx.uK; i++) {
            double r = u.pairCountIfLoaded(cx.uKey[i], w) / (double) cx.uN[i];
            if (cx.uKey[i].startsWith("~")) f[8] = r;
            else f[7] = r;
        }
        f[9] = cx.recentN > 0 ? u.recentCount(w) / (double) cx.recentN : 0;
        boolean learned = !inDict && (u != null && u.countIfLoaded(w) > 0 || cx.user != null && cx.user.knownCountIfLoaded(w) > 0);
        f[10] = learned ? 1 : 0;
        // 사전에도 내 기록에도 없는 (만든) 말이 어디서 왔는지: 조사, 의존 명사, 활용형, 이어 붙인 말 (나머지는 오타를 고친 꼴 등)
        int src = cx.src.getOrDefault(w, -1);
        if (!inDict && !learned) {
            if (src == SRC_PARTICLE) f[11] = 1;
            else if (src == SRC_ENDING) f[12] = 1;
            else if (src == SRC_BOUND) f[13] = 1;
            else if (src == SRC_SPLIT) f[22] = 1;
        }
        String typed = cx.typed == null ? "" : cx.typed;
        f[14] = src == SRC_TYPO ? 1 : 0;
        f[23] = src == SRC_INITIALS ? 1 : 0;
        int rem = Math.max(0, keys(w) - keys(typed));
        f[15] = rem;
        f[16] = Math.log(1 + rem);
        f[17] = formal(w) ? 1 : 0;
        f[18] = written(w) ? 1 : 0;
        f[19] = w.length();
        f[20] = f[7] > 0 ? 1 : 0;
        f[21] = f[8] > 0 ? 1 : 0;
    }

    /** 자판에서 칠 키 수 (글자마다 초성·중성 + 받침, 자모 하나는 한 키). */
    static int keys(String w) {
        int n = 0;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            if (c >= 0xAC00 && c <= 0xD7A3) n += (c - 0xAC00) % 28 == 0 ? 2 : 3;
            else n++;
        }
        return n;
    }

    /** 어미 버릇을 볼 후보 수 (점수가 높은 것부터. 순위를 바꿀 수 있는 것만 나눠 본다). */
    private static final int ENDING_TOP = 16;

    /** 어미 버릇: 같은 앞 꼴 후보들 사이에서 내가 다른 말에서도 자주 쓴 어미를 앞세운다 ({@link #E_MAX}). */
    private void learnedEndings(Map<String, Double> pool, Context cx) {
        Map<String, Integer> tot = cx.usage.endingTotalsIfLoaded();
        if (tot == null || tot.isEmpty()) return;
        List<Map.Entry<String, Double>> top = new ArrayList<>(pool.entrySet());
        if (top.size() > ENDING_TOP) {
            top.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            top = top.subList(0, ENDING_TOP);
        }
        Map<String, String[]> parts = new HashMap<>();
        Map<String, Double> fam = new HashMap<>();   // "아/어 꼴인지:앞 꼴" → 그 앞 꼴 후보들의 점수 합
        for (Map.Entry<String, Double> e : top) {
            String[] sp = forms.split(e.getKey());
            if (sp == null) continue;
            parts.put(e.getKey(), sp);
            fam.merge(isAo(sp) + ":" + sp[1], e.getValue(), Double::sum);
        }
        for (Map.Entry<String, String[]> e : parts.entrySet()) {
            String[] sp = e.getValue();
            // 어간 뒤(있+어)와 과거·추측 글자 뒤(했+어)는 붙는 어미가 같아 버릇을 함께 센다 (있·했처럼 둘로 다 보이는 앞 꼴도 있다)
            int nk, c;
            if (isAo(sp)) {
                nk = count(tot, KoreanForms.END_AO + "");
                c = count(tot, KoreanForms.END_AO + ":" + sp[2]);
            } else {
                nk = count(tot, KoreanForms.END_STEM + "") + count(tot, KoreanForms.END_PAST + "");
                c = count(tot, KoreanForms.END_STEM + ":" + sp[2]) + count(tot, KoreanForms.END_PAST + ":" + sp[2]);
            }
            if (nk == 0 || c == 0) continue;
            double eps = E_MAX * nk / (nk + E_HALF);
            pool.put(e.getKey(), pool.get(e.getKey()) + eps * fam.get(isAo(sp) + ":" + sp[1]) * c / nk);
        }
    }

    private static boolean isAo(String[] split) {
        return split[0].equals(KoreanForms.END_AO + "");
    }

    private static int count(Map<String, Integer> m, String k) {
        Integer v = m.get(k);
        return v == null ? 0 : v;
    }

    static boolean isInitials(String word) {
        int n = word.length();
        if (n < 2) return false;
        boolean same = true;
        for (int i = 0; i < n; i++) {
            char c = word.charAt(i);
            int[] r = HangulRange.of(c);
            if (c < 0x3131 || c >= 0x3164 || r == null) return false;
            if (c != word.charAt(0)) same = false;
        }
        return !same;   // ㅋㅋ·ㅎㅎㅎ처럼 한 자음만 되풀이한 말은 초성 검색으로 보지 않는다
    }

    private static List<String> chosungMatches(UsageHistory usage, String initials) {
        List<String> out = new ArrayList<>();
        for (String w : usage.prefixIfLoaded(String.valueOf(initials.charAt(0)), 2)) {
            if (w.length() < initials.length()) continue;
            boolean ok = true;
            for (int i = 0; i < initials.length() && ok; i++) {
                char c = w.charAt(i);
                int[] r = HangulRange.of(initials.charAt(i));
                ok = r != null && c >= r[0] && c <= r[1];
            }
            if (ok) out.add(w);
        }
        return out;
    }
}
