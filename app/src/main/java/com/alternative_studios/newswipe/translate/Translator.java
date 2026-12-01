package com.alternative_studios.newswipe.translate;

import java.io.IOException;

/**
 * 번역 엔진. 구현(DeepL)은 온라인 판에만 있다 (src/online). 키보드와 설정 화면은 {@code Edition.online(prefs).translator(key)}로만 얻는다.
 * 모든 메서드는 네트워크를 쓰므로 백그라운드 스레드에서 부른다.
 */
public interface Translator {

    /**
     * text를 targetLang으로 옮긴다.
     *
     * @param sourceLang 원문 언어 (지역을 뗀 코드, 예: "KO"). null이면 엔진이 감지한다.
     * @param targetLang 대상 언어 ({@link TranslateLanguages}의 코드)
     */
    Result translate(String text, String sourceLang, String targetLang) throws Failure;

    /** 이번 달 사용량 (API 키가 맞는지 확인할 때도 쓴다). */
    Usage usage() throws Failure;

    /** 번역 결과. */
    final class Result {
        public final String text;
        /** 엔진이 감지한(또는 받은) 원문 언어 코드. 모르면 "". */
        public final String detectedSource;

        public Result(String text, String detectedSource) {
            this.text = text;
            this.detectedSource = detectedSource == null ? "" : detectedSource;
        }
    }

    /** 사용량 (글자 수). 한도를 모르면 limit은 0. */
    final class Usage {
        public final long count, limit;

        public Usage(long count, long limit) {
            this.count = count;
            this.limit = limit;
        }
    }

    /** 번역 실패. message는 화면에 그대로 보일 수 있는 글이다. */
    final class Failure extends IOException {
        /** API 키가 틀렸다. */
        public static final int AUTH = 1;
        /** 이번 달 한도를 다 썼다. */
        public static final int QUOTA = 2;
        /** 너무 자주 요청했다 (잠시 뒤 다시). */
        public static final int RATE = 3;
        /** 연결하지 못했다 (인터넷 끊김, 시간 초과). */
        public static final int NETWORK = 4;
        /** 그 밖의 오류 (서버 오류, 글이 너무 김 등). */
        public static final int OTHER = 5;

        public final int kind;

        public Failure(int kind, String message) {
            super(message);
            this.kind = kind;
        }

        public Failure(int kind, String message, Throwable cause) {
            super(message, cause);
            this.kind = kind;
        }
    }
}
