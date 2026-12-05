package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.KeyShape;

import org.junit.Test;

/** 나누는 테마: 코드로 오가기(다크 모드 색까지), 이름·설명, 만든 사람 표시, 잘못된 코드. */
public class SharedThemeTest {
    private static final CustomTheme THEME = CustomTheme.DEFAULT.withPalette(CustomTheme.harmonizedColors(0xFFE91E63, false), false).withBorderQ(5)
            .withShape(KeyShape.SQUIRCLE).withDarkColor(CustomTheme.SLOT_ACCENT, 0xFFFF80AB).withFilled(false);

    @Test
    public void codeRoundTrip() {
        SharedTheme s = new SharedTheme("", "", "벚꽃 = 봄", "홍길동", "첫 줄\n둘째 줄 \\ 끝", "2026-12-05", "3.0.0", THEME);
        String code = s.toCode();
        assertTrue(code.startsWith(ThemeCode.PREFIX));
        SharedTheme back = SharedTheme.fromCode("이 테마 써 봐\n" + code + "\n고마워");
        assertEquals("벚꽃 = 봄", back.name);
        assertEquals("홍길동", back.author);
        assertEquals("첫 줄\n둘째 줄 \\ 끝", back.description);
        assertEquals("2026-12-05", back.created);
        assertEquals("3.0.0", back.appVersion);
        assertEquals(THEME, back.theme);
        assertTrue(back.theme.darkCustom(CustomTheme.SLOT_ACCENT));
        assertEquals("", back.id);
    }

    @Test
    public void namesAreOneLineAndClipped() {
        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 100; i++) longName.append('가');
        SharedTheme s = new SharedTheme("", "", "줄\n바꿈" + longName, " 이름 ", null, null, null, THEME);
        assertTrue(s.name.length() <= SharedTheme.MAX_NAME);
        assertTrue(s.name.indexOf('\n') < 0);
        assertEquals("이름", s.author);
        assertEquals("", s.description);
        SharedTheme back = SharedTheme.parse(s.toText());
        assertEquals(s.name, back.name);
    }

    @Test
    public void byline() {
        SharedTheme s = new SharedTheme("", "", "a", "", "", "", "", THEME);
        assertEquals("", s.byline());
        assertEquals("@gildong", s.inGallery("12", "gildong").byline());
        SharedTheme named = new SharedTheme("", "", "a", "홍길동", "", "", "", THEME);
        assertEquals("홍길동", named.byline());
        assertEquals("홍길동 (@gildong)", named.inGallery("12", "gildong").byline());
        assertEquals("Gildong", new SharedTheme("", "", "a", "Gildong", "", "", "", THEME).inGallery("1", "gildong").byline());
        assertEquals("12", named.inGallery("12", "gildong").id);
    }

    @Test
    public void unknownValuesAreIgnoredAndMissingOnesDefault() {
        SharedTheme s = SharedTheme.parse(SharedTheme.HEADER + "\nname=x\nfuture=1\ntheme_c_radius=12\ntheme_c_bold=true\n"
                + "theme_c_shape=oops\nnot a line\n");
        assertEquals(12, s.theme.radiusDp);
        assertTrue(s.theme.bold);
        assertEquals(KeyShape.ROUNDED, s.theme.shape);
        assertEquals(CustomTheme.DEFAULT.background, s.theme.background);
    }

    @Test
    public void badCodesAreReported() {
        expectBad(null);
        expectBad("그냥 글");
        expectBad(SharedTheme.HEADER + "\nname=값 없음\n");
        expectBad("newswipe-theme 1\nname=x\ntheme_c_radius=3\n");   // 보관함 형식이지 나누는 형식이 아니다
        try {
            SharedTheme.fromCode("아무 코드도 없다");
            fail();
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains(ThemeCode.PREFIX));
        }
    }

    private static void expectBad(String text) {
        try {
            SharedTheme.parse(text);
            fail("accepted: " + text);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().length() > 0);
        }
    }

    @Test
    public void displayDate() {
        assertEquals("2026년 12월 5일", SharedTheme.displayDate("2026-12-05", true));
        assertEquals("December 5, 2026", SharedTheme.displayDate("2026-12-05", false));
        assertEquals("", SharedTheme.displayDate("", true));
        assertEquals("", SharedTheme.displayDate(null, false));
        assertEquals("어제", SharedTheme.displayDate("어제", true));
        assertEquals("2026-13-01", SharedTheme.displayDate("2026-13-01", false));
    }
}
