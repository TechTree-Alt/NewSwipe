package com.alternative_studios.newswipe.translate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 번역 줄 하나의 상태 (Android API 없이 시험할 수 있게 키보드에서 떼어 냈다). 스레드는 키보드가 맡고, 이 클래스는 무엇을 보낼지,
 * 온 결과가 아직 쓸모 있는지만 정한다. 화면 스레드에서만 부른다.
 *
 * <ul>
 *   <li>엔터를 누를 때마다 {@link #prepare}가 번호를 올린다. 원문이 바뀌면 {@link #cancel}이 번호를 올려, 늦게 온 이전 요청의
 *       결과는 번호가 달라 버린다 ({@link #accept}).</li>
 *   <li>앞뒤 공백을 떼고 보낸다 (DeepL·Microsoft는 보낸 글자 수만큼 한도를 쓴다). 끝의 공백·줄바꿈은 번역문 뒤에 그대로 붙인다.</li>
 *   <li>최근 결과 몇십 개를 메모리에만 둔다. 되돌렸다가 다시 번역하는 글은 다시 보내지 않는다.</li>
 * </ul>
 */
public final class TranslateSession {
    /** 한 번에 옮기는 글의 최대 길이 (글자). 넘으면 보내지 않고 알린다 (한도를 지키려고). */
    public static final int MAX_CHARS = 1500;
    private static final int CACHE_SIZE = 48;

    /** 보낼 요청. 원문 언어는 보내지 않는다 (엔진이 감지한다). */
    public static final class Request {
        public final int seq;
        /** 앞뒤 공백을 뗀 원문. */
        public final String text;
        public final String target;

        Request(int seq, String text, String target) {
            this.seq = seq;
            this.text = text;
            this.target = target;
        }

        String key() {
            return target + '\u0000' + text;
        }
    }

    private String target = TranslateLanguages.DEFAULT_THEIRS;
    private int seq;
    private final LinkedHashMap<String, Translator.Result> cache = new LinkedHashMap<String, Translator.Result>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Translator.Result> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    /** 옮길 언어를 정한다 (번역 줄을 열 때, 언어 버튼을 누를 때). */
    public void configure(String target) {
        this.target = target;
    }

    /** 번역 엔진이 바뀌었다: 다른 엔진의 결과는 쓰지 않는다. */
    public void clearCache() {
        cache.clear();
    }

    public String target() {
        return target;
    }

    /** 원문(번역 줄에 친 글 전체)을 보낼 요청. 번호를 올려 진행 중인 요청을 지난 것으로 만든다. 글자가 없으면(공백뿐) null. */
    public Request prepare(String source) {
        seq++;
        String text = source.strip();
        if (text.isEmpty()) return null;
        return new Request(seq, text, target);
    }

    /** 진행 중인 요청을 버린다 (원문이 바뀌었거나 번역 줄을 비웠다). 그 결과가 오더라도 {@link #accept}가 null을 돌려준다. */
    public void cancel() {
        seq++;
    }

    /** 너무 길어 보내지 않을 글인지. */
    public static boolean tooLong(Request r) {
        return r.text.codePointCount(0, r.text.length()) > MAX_CHARS;
    }

    /** 이미 옮겨 본 글이면 그 결과. */
    public Translator.Result cached(Request r) {
        return cache.get(r.key());
    }

    /** 이 요청이 아직 지금 원문의 요청인지. */
    public boolean isCurrent(Request r) {
        return r.seq == seq;
    }

    /** 요청 r의 결과가 왔다. 결과는 늘 기억해 두고, 지금 원문의 요청이면 넣을 번역문, 지난 요청이면 null. */
    public String accept(Request r, Translator.Result result) {
        cache.put(r.key(), result);
        return isCurrent(r) ? result.text : null;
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
