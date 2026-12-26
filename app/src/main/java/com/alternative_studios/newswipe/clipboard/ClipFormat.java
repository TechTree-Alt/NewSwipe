package com.alternative_studios.newswipe.clipboard;

/**
 * 클립보드 글에 지킬 서식이 있는지 가린다. 글자만 입력하면(commitText) 앱의 붙여넣기 처리를 거치지 않아 서식(HTML)이 빠지고,
 * 웹 편집기 등에서는 줄바꿈과 마크다운도 풀린다. 그런 글은 길게 누르면 뜨는 팝업에서 앱의 붙여넣기로 넣을 수 있게 한다.
 */
public final class ClipFormat {
    private ClipFormat() {}

    /** 지킬 서식이 있는 글인지: 서식(HTML)이 있거나, 줄바꿈·탭·마크다운 기호가 들어 있다. */
    public static boolean isFormatted(CharSequence text, String html) {
        if (html != null && !html.isEmpty()) return true;
        if (text == null) return false;
        for (int i = 0; i < text.length(); i++) {
            if ("\n\r\t*_`#[|~>".indexOf(text.charAt(i)) >= 0) return true;
        }
        return startsWithListMarker(text);
    }

    /** "- 항목", "+ 항목", "1. 항목"처럼 목록으로 시작하는지 (*로 시작하는 목록은 기호로 이미 가려진다). "2026. 1. 1" 같은 날짜는 아니다. */
    private static boolean startsWithListMarker(CharSequence text) {
        int n = text.length(), i = 0;
        while (i < n && text.charAt(i) == ' ') i++;
        int start = i;
        while (i < n && text.charAt(i) >= '0' && text.charAt(i) <= '9') i++;
        if (i >= n) return false;
        char mark = text.charAt(i);
        boolean marker = i > start ? i - start <= 3 && (mark == '.' || mark == ')') : mark == '-' || mark == '+';
        return marker && i + 1 < n && text.charAt(i + 1) == ' ';
    }
}
