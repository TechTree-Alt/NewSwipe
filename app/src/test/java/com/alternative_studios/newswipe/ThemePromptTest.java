package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.KeyShape;

import org.junit.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 'AI로 테마 만들기': 프롬프트, 그리고 AI가 쓴 평문 테마 글을 가져오기. */
public class ThemePromptTest {

    @Test
    public void promptHasRequestOrAsksFirst() {
        String p = ThemePrompt.build("  비 오는 밤의 네온사인 ", true);
        assertTrue(p.contains("\n비 오는 밤의 네온사인\n"));
        assertTrue(p.contains(SharedTheme.HEADER));
        assertFalse(p.contains("{REQUEST}"));
        assertFalse(p.contains("{EXAMPLE}"));
        assertTrue(ThemePrompt.build("", true).contains("물어봐"));
        assertTrue(ThemePrompt.build(null, false).contains("ask me"));
        assertTrue(ThemePrompt.build("Neon", false).contains("\nNeon\n"));
        StringBuilder longer = new StringBuilder();
        for (int i = 0; i < 1000; i++) longer.append('가');
        assertFalse(ThemePrompt.build(longer.toString(), true).contains(longer.substring(0, ThemePrompt.MAX_REQUEST + 1)));
    }

    /** 프롬프트에 적은 값 이름은 모두 테마가 읽는 이름이다 (이름을 바꾸면 프롬프트도 함께 고친다). */
    @Test
    public void promptNamesAreThemeKeys() {
        java.util.Set<String> known = new java.util.HashSet<>(CustomTheme.DEFAULT.toValues().keySet());
        for (int slot = 0; slot < CustomTheme.SLOTS; slot++) {
            String dark = CustomTheme.darkKey(slot);
            known.add(dark);
            known.add(CustomTheme.PREFIX + dark.substring(CustomTheme.DARK_PREFIX.length()));
        }
        known.add(CustomTheme.DARK_SAME);
        for (boolean ko : new boolean[]{true, false}) {
            Matcher m = Pattern.compile("theme_c_[a-z_]+").matcher(ThemePrompt.build("x", ko));
            int n = 0;
            while (m.find()) {
                n++;
                String k = m.group();
                if (k.equals(CustomTheme.PREFIX) || k.equals(CustomTheme.DARK_PREFIX)) continue;   // "theme_c_ 뒤에 dark_를"
                assertTrue(k, known.contains(k));
            }
            assertTrue(n > 30);
        }
    }

    @Test
    public void exampleImports() {
        for (String example : new String[]{ThemePrompt.EXAMPLE_KO, ThemePrompt.EXAMPLE_EN}) {
            SharedTheme s = SharedTheme.fromCode(example);
            assertEquals("AI", s.author);
            CustomTheme t = s.theme;
            assertEquals(0xFFD5E0BC, t.background);
            assertEquals(0xFF55782A, t.accent);
            assertEquals(0xFFFFFFFF, t.accentText);
            assertEquals(0xFF4A6B22, t.toolbarText);
            assertEquals(KeyShape.SQUIRCLE, t.shape);
            assertEquals(12, t.radiusDp);
            assertEquals(20, t.shadow);
            assertTrue(t.filled);
            CustomTheme dark = t.forMode(true);
            assertEquals(0xFF12170D, dark.background);
            assertEquals(0xFFA3C46A, dark.accent);
            // 예시는 프롬프트의 기준을 지키는 테마여야 한다 (AI가 그대로 따라 한다)
            for (CustomTheme m : new CustomTheme[]{t, dark}) {
                assertTrue(CustomTheme.contrast(m.text, m.key) >= 4.5);
                assertTrue(CustomTheme.contrast(m.fnText, m.function) >= 4.5);
                assertTrue(CustomTheme.contrast(m.accentText, m.accent) >= 4.5);
                assertTrue(CustomTheme.contrast(m.toolbarText, m.toolbar) >= 3);
                // 바탕·기능키·엔터는 한 색상(주색)이고 밝기만 다르다 (산만하지 않게)
                float h = CustomTheme.toHsv(m.background)[0];
                for (int c : new int[]{m.function, m.accent, m.text}) {
                    float d = Math.abs(CustomTheme.toHsv(c)[0] - h);
                    assertTrue(Integer.toHexString(c), Math.min(d, 360 - d) < 25);
                }
                // 기능키는 글자 키와 밝기로 구분된다
                assertTrue(CustomTheme.contrast(m.key, m.function) >= 1.2);
            }
            // 바탕·기능키에 주색이 느껴진다 (밋밋하지 않게)
            assertTrue(CustomTheme.toHsv(t.background)[1] > 0.1f);
            assertTrue(CustomTheme.toHsv(t.function)[1] > 0.2f);
        }
        assertEquals("말차 라테", SharedTheme.fromCode(ThemePrompt.EXAMPLE_KO).name);
        assertEquals("Matcha latte", SharedTheme.fromCode(ThemePrompt.EXAMPLE_EN).name);
    }

    /** 프롬프트는 형식만이 아니라 색 짜는 법과 점검을 알린다 (밋밋하지도 산만하지도 않게). */
    @Test
    public void promptGuidesDesign() {
        String ko = ThemePrompt.build("바다", true), en = ThemePrompt.build("ocean", false);
        for (String w : new String[]{"밋밋함", "산만함", "색상은 둘까지", "넓은 면에 주색", "포인트는 아껴", "출력 전 점검", "디자인 메모"}) {
            assertTrue(w, ko.contains(w));
        }
        for (String w : new String[]{"Bland", "Chaotic", "Two hues at most", "main color on the large areas", "accent sparingly",
                "Check before answering", "Design notes"}) {
            assertTrue(w, en.contains(w));
        }
    }

    /** AI 답 전체를 복사해 붙여 넣은 경우: 앞의 설명, 코드 블록, 목록 기호, 띄어쓰기, 주석, 뒤의 설명. */
    @Test
    public void messyAiAnswer() {
        String answer = "좋아요! 벚꽃 테마를 만들었어요. 첫 줄은 " + SharedTheme.HEADER + " 입니다.\n\n"
                + "```text\r\n"
                + SharedTheme.HEADER + "\r\n"
                + "name = 봄밤 벚꽃 \r\n"
                + "  author=AI\n"
                + "description=\"밤하늘 아래 벚꽃\"\n"
                + "- theme_c_bg = #1A1423   # 바탕\n"
                + "theme_c_key=`#2C2238`\n"
                + "THEME_C_TEXT=#f7e1ec\n"
                + "theme_c_accent=#F48FB1,\n"
                + "theme_c_fill=TRUE\n"
                + "theme_c_border_q=6 (1.5dp)\n"
                + "theme_c_shape=1\n"
                + "theme_c_same_dark=true\n"
                + "```\n"
                + "바탕은 밤하늘, name=다른 이름 처럼 뒤에 적힌 글은 무시합니다. theme_c_radius=3\n";
        SharedTheme s = SharedTheme.fromCode(answer);
        assertEquals("봄밤 벚꽃", s.name);
        assertEquals("AI", s.author);
        assertEquals("밤하늘 아래 벚꽃", s.description);
        CustomTheme t = s.theme;
        assertEquals(0xFF1A1423, t.background);
        assertEquals(0xFF2C2238, t.key);
        assertEquals(0xFFF7E1EC, t.text);
        assertEquals(0xFFF48FB1, t.accent);
        assertEquals(6, t.borderQ);
        assertEquals(KeyShape.PILL, t.shape);
        assertTrue(t.darkSame);
        assertEquals(CustomTheme.DEFAULT.radiusDp, t.radiusDp);   // 코드 블록 뒤의 값은 읽지 않는다
        // 가져온 테마는 앱이 쓰는 코드로 다시 오간다
        assertEquals(t, SharedTheme.fromCode(s.toCode()).theme);
    }

    /** 메신저나 한 줄 입력창을 거쳐 줄바꿈이 띄어쓰기로 바뀐 글. */
    @Test
    public void linesJoinedBySpaces() {
        String text = SharedTheme.HEADER + " name=Ocean breeze author=AI theme_c_bg=#DDEEFF theme_c_key=#FFFFFF "
                + "theme_c_text=#102030 theme_c_bold=true";
        SharedTheme s = SharedTheme.fromCode(text);
        assertEquals("Ocean breeze", s.name);
        assertEquals(0xFFDDEEFF, s.theme.background);
        assertEquals(0xFF102030, s.theme.text);
        assertTrue(s.theme.bold);
    }

    @Test
    public void badColorsAreDropped() {
        SharedTheme s = SharedTheme.fromCode(SharedTheme.HEADER + "\nname=x\ntheme_c_bg=#12\ntheme_c_key=#GGGGGG\ntheme_c_text=#ABC\n");
        assertEquals(CustomTheme.DEFAULT.background, s.theme.background);
        assertEquals(CustomTheme.DEFAULT.key, s.theme.key);
        assertEquals(0xFFAABBCC, s.theme.text);
    }

    @Test
    public void headerWithoutValues() {
        assertNull(SharedTheme.plainText("아무 글"));
        try {
            SharedTheme.fromCode("이 테마는 " + SharedTheme.HEADER + "로 시작해요");
            fail();
        } catch (IllegalArgumentException expected) {
            // 코드에 테마가 없다
        }
        try {
            SharedTheme.fromCode("아무 글");
            fail();
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains(SharedTheme.HEADER));
        }
    }
}
