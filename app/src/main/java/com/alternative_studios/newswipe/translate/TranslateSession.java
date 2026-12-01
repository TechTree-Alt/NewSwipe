package com.alternative_studios.newswipe.translate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 번역 줄 하나의 상태 (Android API 없이 시험할 수 있게 키보드에서 떼어 냈다). 스레드·타이머는 키보드가 맡고,
 * 이 클래스는 무엇을 보낼지, 온 결과가 아직 쓸모 있는지, 무엇을 보일지만 정한다. 화면 스레드에서만 부른다.
 *
 * <ul>
 *   <li>글을 칠 때마다 {@link #prepare}가 번호를 올린다. 늦게 온 이전 요청의 결과는 번호가 달라 버린다 ({@link #accept}).</li>
 *   <li>앞뒤 공백만 바뀌었으면 다시 보내지 않는다 (DeepL은 보낸 글자 수만큼 한도를 쓴다). 끝의 공백·줄바꿈은 번역문 뒤에 그대로 붙인다.</li>
 *   <li>최근 결과 몇십 개를 메모리에만 둔다. 지웠다가 다시 친 글은 다시 보내지 않는다.</li>
 * </ul>
 */
public final class TranslateSession {
    /** 한 번에 옮기는 글의 최대 길이 (글자). 넘으면 보내지 않고 알린다 (한도를 지키려고). */
    public static final int MAX_CHARS = 1500;
    private static final int CACHE_SIZE = 48;

    /** 보낼 요청. */
    public static final class Request {
        public final int seq;
        /** 앞뒤 공백을 뗀 원문. */
        public final String text;
        /** 원문 언어 (null이면 감지). */
        public final String source;
        public final String target;
        /** 자동 방향에서 감지 결과를 보고 다시 보내는 요청인지 (한 번만 다시 보낸다). */
        public final boolean retry;

        Request(int seq, String text, String source, String target, boolean retry) {
            this.seq = seq;
            this.text = text;
            this.source = source;
            this.target = target;
            this.retry = retry;
        }

        String key() {
            return target + '\u0000' + (source == null ? "" : source) + '\u0000' + text;
        }
    }

    private String mine = TranslateLanguages.DEFAULT_MINE, theirs = TranslateLanguages.DEFAULT_THEIRS;
    private int mode = TranslateDirection.AUTO;
    private int seq;
    /** 지금 입력란에 넣어 둔 번역의 요청 열쇠와 번역문 (없으면 null). */
    private String shownKey, shownText;
    private final LinkedHashMap<String, Translator.Result> cache = new LinkedHashMap<String, Translator.Result>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Translator.Result> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    /** 번역 엔진이 바뀌었다: 다른 엔진의 결과는 쓰지 않는다. */
    public void clearCache() {
        cache.clear();
        shownKey = null;
        shownText = null;
    }

    /** 언어와 방향을 정한다. 바뀌었으면 보이던 번역은 지난 것이 되어 다음 {@link #prepare}가 다시 보낸다. */
    public void configure(String mine, String theirs, int mode) {
        if (mine.equals(this.mine) && theirs.equals(this.theirs) && mode == this.mode) return;
        this.mine = mine;
        this.theirs = theirs;
        this.mode = mode;
        shownKey = null;
    }

    public String mine() {
        return mine;
    }

    public String theirs() {
        return theirs;
    }

    public int mode() {
        return mode;
    }

    /**
     * 원문(번역 줄에 친 글 전체)이 바뀌었다. 번호를 올려 진행 중인 요청을 지난 것으로 만들고, 보낼 요청을 돌려준다.
     * 글자가 하나도 없으면(공백뿐) null.
     */
    public Request prepare(String source) {
        seq++;
        String text = source.strip();
        if (text.isEmpty()) return null;
        String target = TranslateDirection.target(text, mine, theirs, mode);
        return new Request(seq, text, TranslateDirection.source(target, mine, theirs, mode), target, false);
    }

    /** 너무 길어 보내지 않을 글인지. */
    public static boolean tooLong(Request r) {
        return r.text.codePointCount(0, r.text.length()) > MAX_CHARS;
    }

    /** 이 요청이 지금 보이는 번역과 같은지 (앞뒤 공백만 바뀌었다): 보내지 않고 보이던 번역을 그대로 쓴다. */
    public boolean isShown(Request r) {
        return r.key().equals(shownKey);
    }

    /** 지금 보이는 번역문 (없으면 null). */
    public String shownText() {
        return shownText;
    }

    /** 이미 옮겨 본 글이면 그 결과. */
    public Translator.Result cached(Request r) {
        return cache.get(r.key());
    }

    /** 이 요청이 아직 지금 글의 요청인지 (그사이 글을 더 쳤거나 지웠으면 false). */
    public boolean isCurrent(Request r) {
        return r.seq == seq;
    }

    /** 처리할 결과. */
    public static final class Outcome {
        /** 다시 보낼 요청 (자동 방향에서 감지한 원문 언어가 대상 언어였다). null이면 text를 보인다. */
        public final Request retry;
        /** 보일 번역문. */
        public final String text;

        Outcome(Request retry, String text) {
            this.retry = retry;
            this.text = text;
        }
    }

    /**
     * 요청 r의 결과가 왔다. 지난 요청이면 결과만 기억해 두고 null. 다시 보내야 하면 retry가 든 Outcome,
     * 아니면 보일 번역문이 든 Outcome (이것이 이제 보이는 번역이 된다).
     */
    public Outcome accept(Request r, Translator.Result result) {
        cache.put(r.key(), result);
        if (!isCurrent(r)) return null;
        if (!r.retry) {
            String other = TranslateDirection.retryTarget(result.detectedSource, r.target, mine, theirs, mode);
            if (other != null) {
                return new Outcome(new Request(r.seq, r.text, r.target, other, true), null);
            }
        }
        shownKey = r.key();
        shownText = result.text;
        // 다시 보낸 요청이면 처음 요청의 결과도 기억해 두었으므로, 같은 글을 다시 치면 두 결과 모두 기억에서 꺼내 보내지 않는다.
        return new Outcome(null, result.text);
    }

    /** 보이던 번역을 잊는다 (입력란에 확정했거나, 번역 줄을 비웠다). 번호도 올려 진행 중인 요청을 버린다. */
    public void clearShown() {
        seq++;
        shownKey = null;
        shownText = null;
    }

    /**
     * 입력란에 넣을 글: 번역문 뒤에 원문 끝의 공백·줄바꿈을 그대로 붙인다 (단어를 끝내고 스페이스를 치면 번역문 뒤에도 띄어 둔다).
     */
    public static String output(String source, String translated) {
        int end = source.length();
        while (end > 0 && Character.isWhitespace(source.charAt(end - 1))) end--;
        if (end == 0) return "";
        return translated + source.substring(end);
    }
}
