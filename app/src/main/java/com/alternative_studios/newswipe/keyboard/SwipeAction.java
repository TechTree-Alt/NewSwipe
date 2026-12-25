package com.alternative_studios.newswipe.keyboard;

import com.alternative_studios.newswipe.L;

/**
 * 기능 키(기호 키, 지구본 키, 스페이스바, 엔터 키, 지우기 키)를 밀었을 때 고를 수 있는 기능 목록.
 * 설정에는 ID 문자열로 저장하고, 화면에는 이름(label)을 보여 준다. 실제 동작은 키보드 서비스가 한다.
 */
public final class SwipeAction {
    public static final String NONE = "none";
    /** 스페이스바를 밀어 커서를 옮긴다 (손을 떼지 않고 계속 밀면 계속 움직인다). 스페이스바에서만 고를 수 있다. */
    public static final String CURSOR_MOVE = "cursor_move";
    /** 문자 키를 밀어 트랙패드처럼 커서를 옮긴다 ('문자 키를 밀어서 커서 이동'과 같다). 키보드 한 손가락 밀기에서만 고를 수 있다. */
    public static final String FREE_CURSOR = "free_cursor";
    /** 3×4 숫자 패드를 연다. 이미 숫자 패드면 글자 자판으로 돌아간다. */
    public static final String NUMBER_PAD = "number_pad";
    public static final String CLIPBOARD_OPEN = "clipboard_open";
    public static final String CLIPBOARD_PINNED = "clipboard_pinned";
    public static final String EMOJI_OPEN = "emoji_open";
    public static final String EMOJI_LATEST = "emoji_latest";
    public static final String EMOJI_PINNED = "emoji_pinned";
    /** 텍스트 편집 창을 연다. 이미 열려 있으면 닫고 자판으로 돌아간다. */
    public static final String TEXT_EDIT_OPEN = "text_edit_open";
    /** 번역 줄을 연다 (온라인 기능). 이미 열려 있으면 닫는다. */
    public static final String TRANSLATE_OPEN = "translate_open";
    /** 이미지 검색창을 연다 (온라인 기능). 이미 열려 있으면 닫는다. */
    public static final String IMAGE_SEARCH_OPEN = "image_search_open";
    /** 커서 앞의 단어(또는 선택한 한글)의 한자 후보를 띄운다 (한자 팩이 없으면 필요하다고 알린다). 이미 떠 있으면 닫는다. */
    public static final String HANJA = "hanja";
    public static final String LINE_START = "line_start";
    public static final String LINE_END = "line_end";
    public static final String TEXT_START = "text_start";
    public static final String TEXT_END = "text_end";
    public static final String CURSOR_LEFT = "cursor_left";
    public static final String CURSOR_RIGHT = "cursor_right";
    public static final String CURSOR_UP = "cursor_up";
    public static final String CURSOR_DOWN = "cursor_down";
    public static final String WORD_LEFT = "word_left";
    public static final String WORD_RIGHT = "word_right";
    /** 지우기 키를 누른 것과 같다 (한 글자 지우기). */
    public static final String BACKSPACE = "backspace";
    public static final String DELETE_WORD = "delete_word";
    public static final String DELETE_LINE_START = "delete_line_start";
    public static final String DELETE_LINE = "delete_line";
    public static final String UNDO = "undo";
    public static final String REDO = "redo";
    public static final String SELECT_ALL = "select_all";
    /** 입력란의 모든 내용을 선택하고 복사한다. */
    public static final String SELECT_ALL_COPY = "select_all_copy";
    public static final String COPY = "copy";
    public static final String CUT = "cut";
    public static final String PASTE = "paste";
    public static final String LANGUAGE = "language";
    /** 🌐︎ 전용(위로 밀기): 켜 둔 언어를 세로로 늘어놓은 말풍선을 띄우고, 손가락을 옮겨 고른 언어로 바꾼다. */
    public static final String LANGUAGE_PICK = "language_pick";
    /** 기호 자판을 연다. 이미 기호 자판이면 글자 자판으로 돌아간다 (기호 키와 같다). */
    public static final String SYMBOLS = "symbols";
    /** 엔터 키와 같다 (입력란에 따라 줄바꿈·보내기·검색 등). */
    public static final String ENTER = "enter";
    /** 스페이스바를 누른 것과 같다 (띄어쓰기). */
    public static final String SPACE = "space";
    public static final String IME_PICKER = "ime_picker";
    public static final String VOICE = "voice";
    public static final String HIDE_KEYBOARD = "hide_keyboard";
    public static final String SETTINGS = "settings";
    /** 왼쪽(오른쪽)으로 쏠린 한 손 모드를 켠다. 이미 그쪽 한 손 모드면 끈다. */
    public static final String ONE_HAND_LEFT = "one_hand_left";
    public static final String ONE_HAND_RIGHT = "one_hand_right";
    /** 떠 있는 키보드를 켠다. 이미 떠 있으면 원래대로 돌아간다. */
    public static final String FLOAT_KEYBOARD = "float_keyboard";
    /** 길게 누르기 전용: 누르고 있는 동안 계속 지우기. */
    public static final String DELETE_REPEAT = "delete_repeat";
    /** 길게 누르기 전용: 누르고 있는 동안 단어 단위로 계속 지우기. */
    public static final String DELETE_WORD_REPEAT = "delete_word_repeat";
    /** 스페이스바 길게 누르기 전용: 길게 누른 뒤 손을 떼지 않고 밀어 글자를 선택한다. */
    public static final String SPACE_SELECT = "space_select";
    /** 길게 누르기 전용: 영어 자판에서 Caps Lock(대문자 고정) 켜기. */
    public static final String CAPS_LOCK = "caps_lock";
    /**
     * 길게 누르기 방식 표시: 길게 누른 뒤 손을 떼지 않고 위·아래·왼쪽·오른쪽으로 밀어, 그 방향에 정한 기능을 실행한다.
     * 방향마다의 기능은 {@link LongSwipes}가 따로 저장한다. 기능 목록에는 보이지 않는다 (길게 누르기 방식 드롭다운에서 고른다).
     */
    public static final String LONG_SWIPE = "long_swipe";

    /** {ID, 목록에 보이는 이름, 편집 화면의 작은 칸에 보이는 짧은 이름}. 보이는 순서대로 적는다. */
    private static String[][] all() {
        return new String[][]{
            {NONE, L.t("없음", "None"), L.t("없음", "None")},
            {UNDO, L.t("실행 취소", "Undo"), L.t("실행 취소", "Undo")},
            {REDO, L.t("다시 실행", "Redo"), L.t("다시 실행", "Redo")},
            {SELECT_ALL, L.t("전체 선택", "Select all"), L.t("전체 선택", "Select all")},
            {SELECT_ALL_COPY, L.t("전체 선택 후 복사", "Select all and copy"), L.t("전체 복사", "Copy all")},
            {COPY, L.t("복사", "Copy"), L.t("복사", "Copy")},
            {CUT, L.t("잘라내기", "Cut"), L.t("잘라내기", "Cut")},
            {PASTE, L.t("붙여넣기 (지금 클립보드)", "Paste (current clipboard)"), L.t("붙여넣기", "Paste")},
            {CLIPBOARD_OPEN, L.t("클립보드 열기", "Open clipboard"), L.t("클립보드", "Clipboard")},
            {CLIPBOARD_PINNED, L.t("첫 번째 고정 클립보드 항목 붙여넣기", "Paste first pinned clipboard item"), L.t("고정 클립보드 붙여넣기", "Paste pinned clip")},
            {NUMBER_PAD, L.t("숫자 패드 열기", "Open number pad"), L.t("숫자 패드", "Number pad")},
            {EMOJI_OPEN, L.t("이모지 열기", "Open emoji"), L.t("이모지", "Emoji")},
            {EMOJI_LATEST, L.t("가장 최근 사용한 이모지 붙여넣기", "Paste most recent emoji"), L.t("최근 이모지", "Recent emoji")},
            {EMOJI_PINNED, L.t("첫 번째 고정 이모지 붙여넣기", "Paste first pinned emoji"), L.t("고정 이모지", "Pinned emoji")},
            {TEXT_EDIT_OPEN, L.t("텍스트 편집 창 열기", "Open text editing"), L.t("텍스트 편집", "Text editing")},
            {TRANSLATE_OPEN, L.t("번역 열기", "Open translation"), L.t("번역", "Translate")},
            {IMAGE_SEARCH_OPEN, L.t("이미지 검색 열기", "Open image search"), L.t("이미지 검색", "Image search")},
            {HANJA, L.t("한자 변환", "Convert to Hanja"), L.t("한자 변환", "Hanja")},
            {IME_PICKER, L.t("입력 방법 전환 창 열기", "Open input method picker"), L.t("입력기 선택", "Switch keyboard")},
            {LANGUAGE, L.t("언어 전환", "Switch language"), L.t("언어 전환", "Switch language")},
            {LANGUAGE_PICK, L.t("언어 고르기 (말풍선에서 골라 바꾸기)", "Pick language (choose from a popup)"), L.t("언어 고르기", "Pick language")},
            {SYMBOLS, L.t("기호 입력", "Type symbols"), L.t("기호 입력", "Type symbols")},
            {ENTER, L.t("엔터", "Enter"), L.t("엔터", "Enter")},
            {SPACE, L.t("띄어쓰기", "Space"), L.t("띄어쓰기", "Space")},
            {FREE_CURSOR, L.t("커서 자유 이동 (문자 키를 트랙패드처럼)", "Free cursor (letter keys as a trackpad)"), L.t("커서 자유 이동", "Free cursor")},
            {CURSOR_MOVE, L.t("커서 자유 이동", "Free cursor"), L.t("커서 자유 이동", "Free cursor")},
            {LINE_START, L.t("커서를 줄의 맨 앞으로 이동", "Move cursor to line start"), L.t("줄 맨 앞", "Line start")},
            {LINE_END, L.t("커서를 줄의 맨 뒤로 이동", "Move cursor to line end"), L.t("줄 맨 뒤", "Line end")},
            {TEXT_START, L.t("커서를 글 전체의 맨 앞으로 이동", "Move cursor to start of text"), L.t("글 맨 앞", "Text start")},
            {TEXT_END, L.t("커서를 글 전체의 맨 뒤로 이동", "Move cursor to end of text"), L.t("글 맨 뒤", "Text end")},
            {CURSOR_LEFT, L.t("커서를 한 글자 왼쪽으로 이동", "Move cursor one character left"), L.t("한 칸 왼쪽", "Left")},
            {CURSOR_RIGHT, L.t("커서를 한 글자 오른쪽으로 이동", "Move cursor one character right"), L.t("한 칸 오른쪽", "Right")},
            {CURSOR_UP, L.t("커서를 줄 한 칸 위로 이동", "Move cursor up one line"), L.t("한 줄 위", "Line up")},
            {CURSOR_DOWN, L.t("커서를 줄 한 칸 아래로 이동", "Move cursor down one line"), L.t("한 줄 아래", "Line down")},
            {WORD_LEFT, L.t("커서를 단어 단위로 왼쪽으로 이동", "Move cursor one word left"), L.t("단어 왼쪽", "Word left")},
            {WORD_RIGHT, L.t("커서를 단어 단위로 오른쪽으로 이동", "Move cursor one word right"), L.t("단어 오른쪽", "Word right")},
            {BACKSPACE, L.t("한 글자 지우기 (⌫)", "Delete character (⌫)"), L.t("한 글자 지우기", "Delete character")},
            {DELETE_WORD, L.t("단어 지우기", "Delete word"), L.t("단어 지우기", "Delete word")},
            {DELETE_LINE_START, L.t("줄에서 커서 왼쪽 모두 지우기", "Delete to line start"), L.t("왼쪽 모두 지우기", "Delete to line start")},
            {DELETE_LINE, L.t("줄 전체 지우기", "Delete whole line"), L.t("줄 지우기", "Delete line")},
            {VOICE, L.t("음성 입력", "Voice input"), L.t("음성 입력", "Voice input")},
            {HIDE_KEYBOARD, L.t("키보드 숨기기", "Hide keyboard"), L.t("키보드 숨기기", "Hide keyboard")},
            {ONE_HAND_LEFT, L.t("한 손 모드 (왼쪽)", "One-handed mode (left)"), L.t("한 손 왼쪽", "One-handed left")},
            {ONE_HAND_RIGHT, L.t("한 손 모드 (오른쪽)", "One-handed mode (right)"), L.t("한 손 오른쪽", "One-handed right")},
            {FLOAT_KEYBOARD, L.t("떠 있는 키보드", "Floating keyboard"), L.t("떠 있는 키보드", "Floating keyboard")},
            {SETTINGS, L.t("NewSwipe 설정 열기", "Open NewSwipe settings"), L.t("설정 열기", "Open settings")},
            {DELETE_REPEAT, L.t("계속 지우기 (누르고 있는 동안)", "Keep deleting (while held)"), L.t("계속 지우기", "Keep deleting")},
            {DELETE_WORD_REPEAT, L.t("단어 지우기 (누르고 있는 동안)", "Delete words (while held)"), L.t("계속 단어 지우기", "Keep deleting words")},
            {SPACE_SELECT, L.t("길게 누른 뒤 밀어서 글자 선택", "Long press, then swipe to select text"), L.t("밀어서 선택", "Swipe to select")},
            {CAPS_LOCK, L.t("Caps Lock 켜기 (영어 대문자 고정)", "Caps Lock on (lock English capitals)"), "Caps Lock"},
            {LONG_SWIPE, L.t("길게 누른 뒤 밀어 기능 실행", "Long press, then swipe to run an action"), L.t("밀어서 실행", "Swipe to run")},
    };
    }

    /**
     * 기능을 고르는 창에서 묶어 보여 주는 갈래: {갈래 이름, 그 갈래의 ID들...}. 갈래도, 갈래 안의 기능도
     * 적은 순서대로 보인다 (자주 쓰는 것·짝이 되는 것끼리 가까이).
     */
    private static String[][] categories() {
        return new String[][]{
            {L.t("기능 없음", "No action"), NONE},
            {L.t("커서 이동", "Cursor"), FREE_CURSOR, CURSOR_MOVE, LINE_START, LINE_END, TEXT_START, TEXT_END,
                    CURSOR_LEFT, CURSOR_RIGHT, CURSOR_UP, CURSOR_DOWN, WORD_LEFT, WORD_RIGHT},
            {L.t("선택·복사·붙여넣기", "Select · Copy · Paste"), SELECT_ALL, SELECT_ALL_COPY, COPY, CUT, PASTE,
                    CLIPBOARD_OPEN, CLIPBOARD_PINNED},
            {L.t("지우기·실행 취소", "Delete · Undo"), BACKSPACE, DELETE_WORD, DELETE_LINE_START, DELETE_LINE,
                    DELETE_REPEAT, DELETE_WORD_REPEAT, UNDO, REDO},
            {L.t("입력", "Input"), SPACE, ENTER, CAPS_LOCK, HANJA, EMOJI_LATEST, EMOJI_PINNED, VOICE},
            {L.t("자판·창 전환", "Keyboards & panels"), SYMBOLS, NUMBER_PAD, EMOJI_OPEN, TEXT_EDIT_OPEN, TRANSLATE_OPEN, IMAGE_SEARCH_OPEN, LANGUAGE, LANGUAGE_PICK, IME_PICKER},
            {L.t("키보드·설정", "Keyboard & settings"), HIDE_KEYBOARD, ONE_HAND_LEFT, ONE_HAND_RIGHT, FLOAT_KEYBOARD, SETTINGS},
    };
    }

    /** 갈래의 수. */
    public static int categoryCount() {
        return categories().length;
    }

    /** 갈래 이름 (커서 이동, 지우기·실행 취소 등). */
    public static String categoryName(int category) {
        return categories()[category][0];
    }

    /** 이 갈래에 든 기능 ID들 (보이는 순서). */
    public static String[] categoryIds(int category) {
        String[] c = categories()[category];
        return java.util.Arrays.copyOfRange(c, 1, c.length);
    }

    /** 이 기능이 든 갈래의 번호. 모르는 ID면 -1. */
    public static int category(String id) {
        if (id == null) return -1;
        String[][] cats = categories();
        for (int c = 0; c < cats.length; c++) {
            for (int i = 1; i < cats[c].length; i++) if (cats[c][i].equals(id)) return c;
        }
        return -1;
    }

    /**
     * 인터넷을 쓰는 기능 (번역·이미지 검색). {@link com.alternative_studios.newswipe.Edition#online}이 없으면(오프라인 판, 인터넷 연결을 끔)
     * 기능 목록에 보이지 않고, 이미 정해 두었어도 실행하지 않는다.
     */
    public static boolean isOnline(String id) {
        return TRANSLATE_OPEN.equals(id) || IMAGE_SEARCH_OPEN.equals(id);
    }

    /** 길게 누르기에서만 쓰는 기능 (밀기 목록에는 보이지 않는다). */
    private static boolean longPressOnly(String id) {
        return holdRepeat(id) || CAPS_LOCK.equals(id) || longPressMode(id);
    }

    /**
     * 기능이 아니라 길게 누르기 방식을 뜻하는 값: '길게 누른 뒤 밀어 글자 선택'·'길게 누른 뒤 밀어 기능 실행'.
     * 기능 목록에는 보이지 않고, 길게 누르기 칸마다 방식 드롭다운에서 고른다. 모든 길게 누르기 칸이 받아들인다.
     */
    public static boolean longPressMode(String id) {
        return SPACE_SELECT.equals(id) || LONG_SWIPE.equals(id);
    }

    /** 누르고 있는 동안 되풀이하는 길게 누르기 기능 (계속 지우기·단어 지우기). 지우는 속도를 따로 정한다. */
    public static boolean holdRepeat(String id) {
        return DELETE_REPEAT.equals(id) || DELETE_WORD_REPEAT.equals(id);
    }

    /** 🌐︎를 위로 밀 때만 쓰는 기능 (말풍선이 키 위로 펼쳐진다). */
    static boolean globeUpOnly(String id) {
        return LANGUAGE_PICK.equals(id);
    }

    /**
     * '길게 눌러 기능 실행'에서 고를 수 있는 ID들 (밀어야 하는 '커서 자유 이동'과 길게 누르기 방식 값은 뺀다).
     */
    public static String[] idsForLongPress() {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String[] a : all()) {
            if (!CURSOR_MOVE.equals(a[0]) && !FREE_CURSOR.equals(a[0]) && !globeUpOnly(a[0]) && !longPressMode(a[0])) {
                ids.add(a[0]);
            }
        }
        return ids.toArray(new String[0]);
    }

    /**
     * '길게 누른 뒤 밀어 기능 실행'의 방향마다 고를 수 있는 ID들: 길게 눌러 실행하는 목록에서 누르고 있는 동안 되풀이하는 지우기는 뺀다
     * (민 방향은 손을 뗄 때 한 번 실행한다).
     */
    public static String[] idsForLongSwipe() {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String id : idsForLongPress()) if (!holdRepeat(id)) ids.add(id);
        return ids.toArray(new String[0]);
    }

    private SwipeAction() {
    }

    /** 키 slot(FunctionSwipes.SPACE 등)·도구 막대·분리 키보드 가운데 공간에서 고를 수 있는 ID들. 화면에 보이는 순서. */
    public static String[] idsFor(int slot) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String[] a : all()) {
            if (FREE_CURSOR.equals(a[0]) || longPressOnly(a[0])) continue;
            if (globeUpOnly(a[0]) && slot != FunctionSwipes.GLOBE) continue;
            ids.add(a[0]);
        }
        return ids.toArray(new String[0]);
    }

    /** 키보드 밀기에서 고를 수 있는 ID들. '커서 자유 이동'은 한 손가락에서만 고를 수 있다. */
    public static String[] idsForKeyboard(boolean oneFinger) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String[] a : all()) {
            if (CURSOR_MOVE.equals(a[0]) || (!oneFinger && FREE_CURSOR.equals(a[0])) || longPressOnly(a[0])
                    || globeUpOnly(a[0])) continue;
            ids.add(a[0]);
        }
        return ids.toArray(new String[0]);
    }

    /** 도구 막대에서 고를 수 있는 ID들. */
    public static String[] idsForToolbar() {
        return idsFor(-1);
    }

    public static boolean isKnown(String id) {
        return find(id) != null;
    }

    /** 목록에 보이는 이름. 모르는 ID면 "없음". */
    public static String label(String id) {
        String[] a = find(id);
        return a == null ? all()[0][1] : a[1];
    }

    /** 편집 화면의 작은 칸에 보이는 짧은 이름. */
    public static String shortLabel(String id) {
        String[] a = find(id);
        return a == null ? all()[0][2] : a[2];
    }

    private static String[] find(String id) {
        if (id == null) return null;
        for (String[] a : all()) if (a[0].equals(id)) return a;
        return null;
    }
}
