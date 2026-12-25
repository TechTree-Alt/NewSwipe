package com.alternative_studios.newswipe.cjk;

import com.alternative_studios.newswipe.suggest.WordSuggester;
import java.util.function.Predicate;

/**
 * 한자로 바꿀 곳을 정한다: 선택한 글이나 커서가 있는 단어에서 사전에 있는 읽기를 찾는다.
 * <ol>
 *   <li>단어 전체 (의사 → 醫師)</li>
 *   <li>조사나 '하다' 같은 뒷말을 뺀 앞부분 (의사가 → 醫師가, 감사합니다 → 感謝합니다)</li>
 *   <li>커서 바로 앞에서 끝나는 가장 긴 낱말 (한국문화가 → 한국文化가)</li>
 *   <li>커서 앞 한 글자 (앞쪽이 한자어면 찾지 않는다)</li>
 * </ol>
 */
public final class HanjaTarget {
    /** 한 단어로 볼 글자 수의 상한 (커서 앞과 뒤 각각). 이보다 긴 단어는 커서 가까운 쪽만 본다. */
    public static final int REACH = 16;

    /** 바꿀 읽기. */
    public final String reading;
    /** 커서(또는 선택 영역의 끝) 앞과 뒤에서 지울 글자 수. */
    public final int before, after;
    /** 지운 자리에서 읽기 뒤에 다시 넣을 글자 (조사 등). */
    public final String kept;

    private HanjaTarget(String reading, int before, int after, String kept) {
        this.reading = reading;
        this.before = before;
        this.after = after;
        this.kept = kept;
    }

    /**
     * 조사가 아니면서 한자어 뒤에 붙는 말의 첫머리: 합니다, 했다, 되는, 시키고, 스러운, 인, 들이, 님께.
     * 두 글자 이상인 낱말 뒤에서만 뗀다.
     */
    private static final String[] TAILS = {"하", "한", "할", "함", "합", "해", "했", "되", "된", "될", "됨", "됩", "돼", "됐",
            "당하", "당한", "당했", "시키", "시킨", "시켰", "스러", "스런", "스럽", "이다", "이었", "이던", "인", "임", "였", "들", "님", "씨"};
    /**
     * 위의 말 뒤로 이어지는 어미·조사에 쓰이는 글자. 다른 글자가 있으면 뒤에 다른 낱말이 붙은 것이다
     * (한국인의사, 대학생인데공부, 시험합격: 앞 낱말이 아니라 뒤쪽 낱말을 바꾼다).
     */
    private static final String ENDINGS = "하한할함합해했되된될됨됩돼됐당시키킨킬킴킵켜켰스러런럽럼웠운울움이었였던인일임입들님씨"
            + "은는을를가의에서도로만과와나고까지라랑며면요죠다니냐네군구거겠게께자데든듯려길기세셔셨신실십습어여으음았뿐";

    /**
     * @param head 커서 앞에서 이어지는 한글 (선택한 글이면 그 전체)
     * @param tail 커서 뒤로 이어지는 한글 (선택한 글이면 빈 문자열)
     * @param known 이 읽기의 한자가 사전에 있는지
     * @return 바꿀 곳. 없으면 null.
     */
    public static HanjaTarget find(String head, String tail, Predicate<String> known) {
        int c = head.length();
        if (c == 0) return null;
        String word = head + tail;
        if (has(word, known)) return at(word, 0, word.length(), c);
        for (int k = Math.min(word.length() - 1, HanjaDictionary.MAX_SYLLABLES); k >= 1; k--) {
            if (detachable(word.substring(k), k) && has(word.substring(0, k), known)) return at(word, 0, k, c);
        }
        // 붙여 쓴 말(한국문화가): 뒤쪽 낱말만 바꾼다. 조사를 뗀 쪽과 떼지 않은 쪽(한국문화가 → 화가) 가운데 더 긴 낱말을, 길이가 같으면
        // 그 앞에 남는 말도 낱말(+ 조사)인 쪽을 고른다. 그래도 같으면 둘 다 그럴 때는 커서에 가까운 쪽(회사에서회의 → 회의), 아니면 조사를 뗀 쪽이다.
        int bestStart = -1, bestEnd = -1, best = 0;
        for (int end = 2; end <= c; end++) {
            if (end < c && !detachable(head.substring(end), end)) continue;
            for (int len = Math.min(HanjaDictionary.MAX_SYLLABLES, end); len >= 2; len--) {
                int start = end - len;
                if (!has(head.substring(start, end), known)) continue;
                boolean clean = start >= 2 && startsWithWord(head.substring(0, start), true, known);
                int score = 2 * len + (clean ? 1 : 0);
                if (score > best || (score == best && clean)) {
                    best = score;
                    bestStart = start;
                    bestEnd = end;
                }
                break;
            }
        }
        if (best > 0) return at(word, bestStart, bestEnd, c);
        // 한자어로 시작하는 긴 말(시간이없어, 연락하는사람)의 끝 글자는 우리말일 때가 많다: 엉뚱한 글자(어 → 魚)를 내놓지 않는다.
        if (startsWithWord(head, false, known)) return null;
        return has(head.substring(c - 1), known) ? at(word, c - 1, c, c) : null;
    }

    /** s가 두 글자 이상인 낱말로 시작하는지. whole이면 그 뒤에 아무것도 없거나 뗄 수 있는 말만 있어야 한다. */
    private static boolean startsWithWord(String s, boolean whole, Predicate<String> known) {
        for (int k = Math.min(s.length(), HanjaDictionary.MAX_SYLLABLES); k >= 2; k--) {
            if (has(s.substring(0, k), known) && (!whole || k == s.length() || detachable(s.substring(k), k))) return true;
        }
        return false;
    }

    /** word의 [start, end)를 바꾼다. 커서는 word의 c번째 글자 앞에 있다. */
    private static HanjaTarget at(String word, int start, int end, int c) {
        return new HanjaTarget(word.substring(start, end), c - start, Math.max(0, end - c), end < c ? word.substring(end, c) : "");
    }

    private static boolean has(String s, Predicate<String> known) {
        return s.length() <= HanjaDictionary.MAX_SYLLABLES && known.test(s);
    }

    /** 앞의 n글자 낱말 뒤에서 뗄 수 있는 말인지. */
    private static boolean detachable(String rest, int n) {
        if (WordSuggester.isParticle(rest)) return true;
        if (n < 2) return false;
        for (int i = 0; i < rest.length(); i++) if (ENDINGS.indexOf(rest.charAt(i)) < 0) return false;
        for (String t : TAILS) if (rest.startsWith(t)) return true;
        return false;
    }

    /** 커서 앞 글에서 커서까지 이어지는 한글 (완성된 글자만). */
    public static String headOf(CharSequence before) {
        if (before == null) return "";
        int n = before.length(), i = n;
        while (i > 0 && n - i < REACH && syllable(before.charAt(i - 1))) i--;
        return before.subSequence(i, n).toString();
    }

    /** 커서 뒤 글에서 커서부터 이어지는 한글. */
    public static String tailOf(CharSequence after) {
        if (after == null) return "";
        int i = 0;
        while (i < after.length() && i < REACH && syllable(after.charAt(i))) i++;
        return after.subSequence(0, i).toString();
    }

    private static boolean syllable(char c) {
        return c >= '가' && c <= '힣';
    }
}
