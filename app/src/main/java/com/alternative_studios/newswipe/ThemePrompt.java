package com.alternative_studios.newswipe;

/**
 * 'AI로 테마 만들기'의 프롬프트: 사용자가 복사해 ChatGPT·Gemini·Claude 같은 AI 채팅에 붙여 넣으면, AI가 원하는 주제의 테마 글을 써 준다.
 * 그 글을 '테마 가져오기'에 붙여 넣으면 미리보기 화면에서 보고 더한다.
 *
 * <p>AI는 압축(zlib)과 Base64를 손으로 셈하지 못하므로 테마 코드({@link ThemeCode}) 대신 그 안에 담기는 글({@link SharedTheme#toText})을
 * 쓰게 한다. 색은 사람이 읽는 "#RRGGBB"로 쓴다. 이런 글은 {@link SharedTheme#fromCode}가 코드와 함께 받아들인다
 * ({@link SharedTheme#plainText}: 코드 블록·앞뒤의 설명·값 뒤의 주석이 붙어 있어도 된다).
 *
 * <p>강조색(엔터)은 따로 안내한다: 바탕·키와 같은 계열의 조금 진한 색은 묻히므로, 테마 안의 포인트 색이나 주색의 보색 언저리에서
 * 테마의 온도·채도 분위기에 맞춰 고르고, 엔터 한두 곳에만 쓰게 한다.
 *
 * <p>프롬프트가 알리는 값 이름과 범위는 {@link com.alternative_studios.newswipe.keyboard.CustomTheme}의 것과 같아야 한다
 * (ThemePromptTest가 예시 테마를 읽어 맞는지 본다).
 *
 * <p>Android API를 쓰지 않아 순수 JUnit으로 시험한다.
 */
final class ThemePrompt {
    private ThemePrompt() {
    }

    /** 원하는 테마를 적는 칸의 최대 글자 수. */
    static final int MAX_REQUEST = 300;

    /** 앱 언어로 쓴 프롬프트. */
    static String build(String request) {
        return build(request, L.ko());
    }

    /**
     * 프롬프트. request는 사용자가 적은 원하는 테마(주제·분위기·색 등). 비었으면 AI가 먼저 원하는 테마를 묻게 한다.
     */
    static String build(String request, boolean ko) {
        String r = request == null ? "" : request.trim();
        if (r.length() > MAX_REQUEST) r = r.substring(0, MAX_REQUEST).trim();
        return (ko ? KO : EN).replace("{REQUEST}", r.isEmpty() ? (ko ? ASK_KO : ASK_EN) : r)
                .replace("{EXAMPLE}", ko ? EXAMPLE_KO : EXAMPLE_EN);
    }

    private static final String ASK_KO = "(아직 정하지 않음) 먼저 내가 원하는 테마의 주제나 분위기를 한 번만 물어봐 줘. 내가 답하면 그걸로 만들어 줘.";
    private static final String ASK_EN = "(Not decided yet.) First ask me once what theme or mood I want, then make it from my answer.";

    /** 예시 테마의 값 (두 언어 같음). */
    private static final String EXAMPLE_VALUES = "theme_c_bg=#F3E9DC\n"
            + "theme_c_key=#FFFBF5\n"
            + "theme_c_fn=#E6D3BC\n"
            + "theme_c_text=#3B2618\n"
            + "theme_c_accent=#C8502D\n"
            + "theme_c_border_color=#D9C2A5\n"
            + "theme_c_accent_text=#FFFFFF\n"
            + "theme_c_toolbar=#F3E9DC\n"
            + "theme_c_toolbar_text=#A0441F\n"
            + "theme_c_dark_bg=#1C1612\n"
            + "theme_c_dark_key=#3A2E25\n"
            + "theme_c_dark_fn=#2B221B\n"
            + "theme_c_dark_text=#F3E6D8\n"
            + "theme_c_dark_accent=#E0703F\n"
            + "theme_c_dark_border_color=#4A3B30\n"
            + "theme_c_dark_accent_text=#1C1612\n"
            + "theme_c_dark_toolbar=#1C1612\n"
            + "theme_c_dark_toolbar_text=#E89A6C\n"
            + "theme_c_shape=5\n"
            + "theme_c_fill=true\n"
            + "theme_c_border_q=0\n"
            + "theme_c_radius=12\n"
            + "theme_c_shadow=30\n"
                + "theme_c_bold=false\n";

    /** 예시 테마 (ThemePromptTest가 읽어 본다). */
    static final String EXAMPLE_KO = SharedTheme.HEADER + "\n"
            + "name=가을 단풍\n"
            + "author=AI\n"
            + "description=붉게 물든 단풍과 따뜻한 베이지 바탕의 차분한 가을 키보드\n"
            + EXAMPLE_VALUES;
    static final String EXAMPLE_EN = SharedTheme.HEADER + "\n"
            + "name=Autumn maple\n"
            + "author=AI\n"
            + "description=A calm autumn keyboard with red maple leaves on warm beige\n"
            + EXAMPLE_VALUES;

    private static final String KO = ""
            + "너는 Android 키보드 앱 NewSwipe의 테마 디자이너야. 아래 규칙대로 NewSwipe 테마 글을 만들어 줘.\n"
            + "\n"
            + "## 원하는 테마\n"
            + "{REQUEST}\n"
            + "\n"
            + "## 키보드의 부분\n"
            + "- 바탕: 키보드 전체의 배경.\n"
            + "- 글자 키: ㄱ·ㅏ·a처럼 글자를 치는 키. 키보드에서 가장 넓은 면이다.\n"
            + "- 기능키: Shift, ⌫(지우기), ?123(기호), 언어 전환, 스페이스바 등.\n"
            + "- 강조색 키: 엔터 키, 그리고 대문자 고정(Shift 고정)일 때의 Shift.\n"
            + "- 숫자 줄: 맨 위의 1~0 줄.\n"
            + "- 도구 막대: 키보드 맨 위에 있는 작은 아이콘 버튼 줄(클립보드·이모지·설정 등).\n"
            + "\n"
            + "## 출력 형식 (꼭 지킬 것)\n"
            + "- 테마 글 하나를 코드 블록(```) 하나에 넣어 줘. 첫 줄은 정확히 `" + SharedTheme.HEADER + "`.\n"
            + "- 그다음부터 한 줄에 하나씩 `이름=값`. 아래에 없는 이름은 쓰지 말고, 코드 블록 안에는 주석이나 빈 줄을 넣지 마.\n"
            + "- 색은 모두 `#RRGGBB`(16진수 6자리, 투명도 없음). 켜고 끄는 값은 `true`/`false`, 나머지는 정수.\n"
            + "- 코드 블록 뒤에 테마의 콘셉트와 색 조합(강조색을 고른 까닭 포함)을 두세 줄로 설명해 줘.\n"
            + "\n"
            + "## 값\n"
            + "정보:\n"
            + "- name: 테마 이름 (30자 이내, 내가 쓰는 언어로)\n"
            + "- author: 만든 사람 (AI)\n"
            + "- description: 한두 문장 설명\n"
            + "\n"
            + "라이트 모드 색 (앞의 여섯 개는 꼭 적기):\n"
            + "- theme_c_bg: 바탕\n"
            + "- theme_c_key: 글자 키 면\n"
            + "- theme_c_fn: 기능키 면\n"
            + "- theme_c_text: 글자 키 글자\n"
            + "- theme_c_accent: 강조색 키 면 (엔터)\n"
            + "- theme_c_border_color: 글자 키 테두리 (theme_c_border_q가 0보다 클 때만 보인다)\n"
            + "- theme_c_fn_text: 기능키 글자·아이콘 (적지 않으면 theme_c_text)\n"
            + "- theme_c_accent_text: 강조색 키 글자·아이콘 (적지 않으면 강조색 위에서 잘 보이는 흰색이나 짙은 회색)\n"
            + "- theme_c_num, theme_c_num_text: 숫자 줄 키 면과 글자 (적지 않으면 글자 키와 같음)\n"
            + "- theme_c_toolbar, theme_c_toolbar_text: 도구 막대 버튼 면과 아이콘 (적지 않으면 기능키 면, theme_c_text). "
            + "버튼 면을 바탕과 같은 색으로 하면 바탕 없이 아이콘만 있는 것처럼 보인다.\n"
            + "- theme_c_fn_border, theme_c_num_border, theme_c_toolbar_border, theme_c_accent_border: 영역마다 테두리 "
            + "(적지 않으면 theme_c_border_color, 강조색 키는 theme_c_fn_border)\n"
            + "\n"
            + "다크 모드 색 (휴대폰이 다크 모드일 때 쓰는 색):\n"
            + "- 위의 색 이름에서 `theme_c_` 뒤에 `dark_`를 넣는다. 예: theme_c_dark_bg, theme_c_dark_text, theme_c_dark_toolbar_text.\n"
            + "- 적지 않은 색은 앱이 라이트 모드 색을 알아서 어둡게 바꾼다. 다크 모드 색을 직접 정할 때는 적어도 "
            + "theme_c_dark_bg·dark_key·dark_fn·dark_text·dark_accent·dark_border_color 여섯 개를 함께 적어 줘.\n"
            + "- 테마가 원래 어두운 색이라 다크 모드에서도 똑같이 쓰려면 다크 색 대신 `theme_c_same_dark=true` 한 줄만 적는다.\n"
            + "\n"
            + "키 모양:\n"
            + "- theme_c_shape: 키 형태. 0 둥근 사각형, 5 스쿼클(부드러운 둥근 사각형), 1 알약, 7 키캡(기계식 키보드처럼 윗면이 있음), "
            + "8 밑줄(키 면 없이 글자 아래 짧은 막대만, 막대 색은 그 키의 면 색)\n"
            + "- theme_c_fill: 키 면을 칠하면 true, 테두리나 글자만 두려면 false (false면 글자가 바탕 위에 놓인다)\n"
            + "- theme_c_border_q: 테두리 두께, 0.25dp 단위 0~16 (0 없음, 4 = 1dp, 6 = 1.5dp)\n"
            + "- theme_c_radius: 모서리 곡률 dp 0~24 (둥근 사각형·스쿼클·키캡)\n"
            + "- theme_c_shadow: 키 그림자 세기 0 또는 10~100 (0 없음)\n"
            + "- theme_c_bold: 키 글자를 굵게 true/false\n"
            + "- 밑줄(8) 형태만: theme_c_line_q 막대 두께 0.25dp 단위 4~24 (기본 8), theme_c_line_len 막대 길이 키 너비의 % 20~100 "
            + "(기본 55), theme_c_line_round 막대 끝을 둥글게 true/false\n"
            + "\n"
            + "## 디자인 기준\n"
            + "- 원하는 테마의 분위기가 바로 느껴지게 색 3~5가지로 조화롭게 짜 줘.\n"
            + "- 강조색(엔터)은 키보드의 포인트다. 바탕·키와 같은 계열을 조금 진하게 한 색은 묻혀서 밋밋하니, 테마 색과 어느 정도 대비되면서도 "
            + "매력적이고 조화로운 색으로 골라:\n"
            + "  - 테마 안에 실제로 있는 포인트 색에서 고르면 가장 자연스럽다 (예: 숲의 빨간 열매, 바다의 산호, 밤하늘의 별빛 노랑, 가을 베이지의 단풍 빨강).\n"
            + "  - 색상으로는 테마 주색의 보색이나 그 언저리(색상환에서 대략 120~180° 떨어진 색)가 좋고, 같은 계열이라면 채도를 확 높여 차이를 분명히 해.\n"
            + "  - 한눈에 띄게: 엔터 면이 바탕·글자 키와 밝기나 채도에서 뚜렷이 달라야 한다.\n"
            + "  - 조화롭게: 테마의 온도(따뜻함·차가움)와 채도 분위기를 맞춘다. 파스텔 테마면 맑고 부드러운 강조색, 차분한 테마면 깊고 차분한 강조색, "
            + "선명한 테마면 선명한 강조색. 형광처럼 혼자 튀는 색은 피해.\n"
            + "  - 포인트로 남게 강조색은 엔터에만 쓰고, 더 쓴다면 도구 막대 아이콘 정도까지. 여러 곳에 퍼뜨리지 마.\n"
            + "  - 다크 모드 강조색은 같은 색을 어두운 바탕에서 빛나게 조금 밝힌다.\n"
            + "- 읽기 쉬워야 한다: 글자와 그 아래 면(theme_c_fill=false이거나 밑줄 형태면 바탕)의 명도 대비는 4.5:1 이상, "
            + "강조색 키 글자와 강조색도 4.5:1 이상.\n"
            + "- 글자 키·기능키·바탕은 서로 구분되게 밝기를 조금씩 다르게 하고, 글자 키가 가장 눈에 띄게.\n"
            + "- 다크 모드는 바탕을 아주 어둡게, 글자 키는 바탕보다 조금 밝게, 글자는 밝게 하되 테마의 색감은 살려 줘.\n"
            + "- 출력하기 전에 위 형식과 대비를 스스로 점검해 줘.\n"
            + "- 내가 나중에 고쳐 달라고 하면 바뀐 테마 글 전체를 같은 형식으로 다시 줘.\n"
            + "\n"
            + "## 예시 (형식만 참고하고, 색은 원하는 테마에 맞게 새로 정해 줘)\n"
            + "```\n"
            + "{EXAMPLE}"
            + "```\n";

    private static final String EN = ""
            + "You are a theme designer for NewSwipe, an Android keyboard app. Make a NewSwipe theme text following the rules below.\n"
            + "\n"
            + "## The theme I want\n"
            + "{REQUEST}\n"
            + "\n"
            + "## Parts of the keyboard\n"
            + "- Background: behind the whole keyboard.\n"
            + "- Letter keys: the keys that type letters such as a, b, c. The largest area of the keyboard.\n"
            + "- Function keys: Shift, ⌫ (delete), ?123 (symbols), language switch, space bar and so on.\n"
            + "- Accent key: the Enter key, and Shift when caps lock is on.\n"
            + "- Number row: the 1–0 row at the top.\n"
            + "- Toolbar: the row of small icon buttons above the keys (clipboard, emoji, settings and so on).\n"
            + "\n"
            + "## Output format (follow exactly)\n"
            + "- Put one theme text in a single code block (```). The first line must be exactly `" + SharedTheme.HEADER + "`.\n"
            + "- Then one `name=value` per line. Don't use names not listed below, and don't put comments or blank lines inside the code block.\n"
            + "- Every color is `#RRGGBB` (6 hex digits, no alpha). On/off values are `true`/`false`; the rest are integers.\n"
            + "- After the code block, explain the concept and the color scheme (including why you chose the accent) in two or three lines.\n"
            + "\n"
            + "## Values\n"
            + "Info:\n"
            + "- name: theme name (up to 30 characters, in my language)\n"
            + "- author: who made it (AI)\n"
            + "- description: one or two sentences\n"
            + "\n"
            + "Light mode colors (always include the first six):\n"
            + "- theme_c_bg: background\n"
            + "- theme_c_key: letter key face\n"
            + "- theme_c_fn: function key face\n"
            + "- theme_c_text: letter key text\n"
            + "- theme_c_accent: accent key face (Enter)\n"
            + "- theme_c_border_color: letter key border (visible only when theme_c_border_q is above 0)\n"
            + "- theme_c_fn_text: function key text and icons (default: theme_c_text)\n"
            + "- theme_c_accent_text: accent key text and icons (default: white or dark gray, whichever reads better on the accent)\n"
            + "- theme_c_num, theme_c_num_text: number row key face and text (default: same as letter keys)\n"
            + "- theme_c_toolbar, theme_c_toolbar_text: toolbar button face and icons (default: function key face, theme_c_text). "
            + "Making the button face the same color as the background looks like icons without buttons.\n"
            + "- theme_c_fn_border, theme_c_num_border, theme_c_toolbar_border, theme_c_accent_border: borders for each area "
            + "(default: theme_c_border_color; the accent key uses theme_c_fn_border)\n"
            + "\n"
            + "Dark mode colors (used when the phone is in dark mode):\n"
            + "- Insert `dark_` after `theme_c_` in the color names above. E.g. theme_c_dark_bg, theme_c_dark_text, theme_c_dark_toolbar_text.\n"
            + "- Colors you leave out are darkened from the light mode colors by the app. If you set dark mode colors yourself, include at least "
            + "these six together: theme_c_dark_bg, dark_key, dark_fn, dark_text, dark_accent, dark_border_color.\n"
            + "- If the theme is already dark and should look the same in dark mode, write the single line `theme_c_same_dark=true` instead of dark colors.\n"
            + "\n"
            + "Key shape:\n"
            + "- theme_c_shape: 0 rounded rectangle, 5 squircle (smooth rounded rectangle), 1 pill, 7 keycap (raised top like a mechanical keyboard), "
            + "8 underline (no key face, just a short bar under the letter; the bar uses the key's face color)\n"
            + "- theme_c_fill: true to paint key faces, false for borders or text only (then the text sits on the background)\n"
            + "- theme_c_border_q: border width in 0.25dp steps, 0–16 (0 none, 4 = 1dp, 6 = 1.5dp)\n"
            + "- theme_c_radius: corner radius in dp, 0–24 (rounded rectangle, squircle, keycap)\n"
            + "- theme_c_shadow: key shadow strength, 0 or 10–100 (0 none)\n"
            + "- theme_c_bold: bold key text, true/false\n"
            + "- Underline (8) only: theme_c_line_q bar thickness in 0.25dp steps 4–24 (default 8), theme_c_line_len bar length as % of "
            + "the key width 20–100 (default 55), theme_c_line_round rounded bar ends true/false\n"
            + "\n"
            + "## Design rules\n"
            + "- Use a harmonious palette of 3–5 colors that instantly evokes the theme.\n"
            + "- The accent (Enter) is the keyboard's focal point. A slightly deeper shade of the background or key color gets lost and looks flat, "
            + "so choose an accent that contrasts with the theme colors to some degree while being attractive and harmonious:\n"
            + "  - The most natural choice is an accent that really exists in the theme (e.g. red berries in a forest, coral in the sea, starlight "
            + "yellow in a night sky, maple red on autumn beige).\n"
            + "  - In hue, the complement of the theme's main color or near it (about 120–180° away on the color wheel) works well; if you stay in "
            + "the same hue family, raise the saturation a lot so the difference is clear.\n"
            + "  - Make it stand out at a glance: the Enter face must differ clearly from the background and letter keys in lightness or saturation.\n"
            + "  - Keep it harmonious: match the theme's temperature (warm or cool) and saturation mood. A pastel theme gets a clear, soft accent, "
            + "a calm theme a deep, calm accent, a vivid theme a vivid accent. Avoid neon-like colors that stick out alone.\n"
            + "  - Keep it a focal point: use the accent only on Enter, and at most also on the toolbar icons. Don't spread it around.\n"
            + "  - In dark mode, lighten the same accent a little so it glows on the dark background.\n"
            + "- Keep it readable: text vs. the face under it (the background if theme_c_fill=false or the underline shape) at least 4.5:1 "
            + "contrast, and accent key text vs. the accent at least 4.5:1.\n"
            + "- Letter keys, function keys and background should differ slightly in lightness, with letter keys standing out most.\n"
            + "- In dark mode, make the background very dark, letter keys a bit lighter than it and the text light, while keeping the theme's hue.\n"
            + "- Check the format and the contrast yourself before answering.\n"
            + "- If I later ask for changes, give the whole updated theme text again in the same format.\n"
            + "\n"
            + "## Example (copy only the format; choose new colors for the theme I want)\n"
            + "```\n"
            + "{EXAMPLE}"
            + "```\n";
}
