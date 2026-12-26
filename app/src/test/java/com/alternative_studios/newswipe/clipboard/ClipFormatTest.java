package com.alternative_studios.newswipe.clipboard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClipFormatTest {
    @Test
    public void detectsFormattedText() {
        assertTrue(ClipFormat.isFormatted("굵게", "<b>굵게</b>"));
        for (String s : new String[]{"첫 줄\n둘째 줄", "a\r\nb", "a\tb", "# 제목", "**굵게**", "`code`", "[링크](https://a.b)",
                "> 인용", "- 항목", "+ 항목", "  - 항목", "1. 항목", "12) 항목", "~~취소~~", "| a | b |"}) {
            assertTrue(s, ClipFormat.isFormatted(s, null));
        }
    }

    @Test
    public void plainTextIsNotFormatted() {
        for (String s : new String[]{"", "안녕하세요", "010-1234-5678", "-5", "3.14", "1.", "-", "https://example.com/a?b=1", "2026. 12. 26"}) {
            assertFalse(s, ClipFormat.isFormatted(s, null));
        }
        assertFalse(ClipFormat.isFormatted(null, null));
        assertFalse(ClipFormat.isFormatted("a", ""));
    }
}
