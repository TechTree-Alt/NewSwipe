package com.alternative_studios.newswipe;

import android.content.Context;
import android.content.SharedPreferences;

import com.alternative_studios.newswipe.clipboard.ClipboardHistory;
import com.alternative_studios.newswipe.keyboard.CustomTheme;
import java.io.File;

/** 설정값. 키보드 서비스와 설정 화면이 함께 쓴다. */
public final class Prefs {
    public static final String FILE = "settings";

    public static final String KEYBOARD_HEIGHT = "keyboard_height";   // %, 70~140
    public static final String KEY_TEXT_SIZE = "key_text_size";       // %, 70~140
    public static final String EMOJI_SIZE = "emoji_size";             // 이모지 창 크기: 0 기본, 1 크게, 2 더 크게
    public static final String LONG_PRESS_MS = "long_press_ms";       // 100~800
    public static final String SWIPE_THRESHOLD = "swipe_threshold";   // 밀어서 글자 입력의 미는 거리, dp, 12~48
    public static final String FN_SWIPE_THRESHOLD = "fn_swipe_threshold";   // 밀어서 기능의 미는 거리, dp, 12~48
    public static final String VIBRATE = "vibrate";                  // 키 진동 (끄면 설정의 키 진동이 '진동 없음')
    public static final String VIBRATE_MS = "vibrate_ms";             // 1~40
    public static final String VIBRATE_STYLE = "vibrate_style";       // 0 틱, 1 클릭, 2 강한 클릭, 3 사용자 설정, 4 시스템 기본
    public static final String VIBRATE_AMP = "vibrate_amp";           // 사용자 설정의 세기 %, 10~100 (100 = 기기 기본)
    public static final String VIBRATE_PRIMITIVE = "vibrate_primitive"; // 사용자 설정의 primitive: 0 틱, 1 클릭 (기본)
    public static final String VIBRATE_PER_KEY = "vibrate_per_key";   // 키 종류별로 다르게
    // 키 종류별 진동: 예전에는 1 약하게(틱), 2 기본(클릭), 3 강하게(강한 클릭). 이제 키마다 이 키에 붙인
    // _style(키 진동과 같은 방식 값, -1 진동 없음)·_primitive·_amp에 저장하고, 이 값은 _style이 없을 때만 읽는다.
    public static final String VIBRATE_DELETE = "vibrate_delete";
    public static final String VIBRATE_SPACE = "vibrate_space";
    public static final String VIBRATE_ENTER = "vibrate_enter";
    public static final String VIBRATE_SHIFT = "vibrate_shift";
    public static final String VIBRATE_SYMBOL = "vibrate_symbol";     // 기호 키 (?123·가/ABC·기호 1/2쪽)
    public static final String VIBRATE_LANGUAGE = "vibrate_language"; // 언어 전환 키 (지구본·이모지 열기)
    public static final String VIBRATE_TOOLBAR = "vibrate_toolbar";   // 도구 막대 버튼
    public static final String VIBRATE_GESTURE_ON = "vibrate_gesture_on";       // 밀기·길게 누르기 진동 (기본 켬, 끄면 '진동 없음')
    public static final String VIBRATE_GESTURE_LEVEL = "vibrate_gesture_level"; // 예전 1~3 단계: 진동 방식을 정하지 않았을 때만 읽는다
    public static final String VIBRATE_GESTURE_STYLE = "vibrate_gesture_style"; // 키 진동과 같은 방식 값
    public static final String VIBRATE_GESTURE_PRIMITIVE = "vibrate_gesture_primitive"; // 사용자 설정의 primitive: 0 틱, 1 클릭 (기본)
    public static final String VIBRATE_GESTURE_AMP = "vibrate_gesture_amp";     // 사용자 설정의 세기 %, 10~100
    public static final String VIBRATE_REPEAT_ON = "vibrate_repeat_on";         // 반복 입력·연속 지우기 진동 (기본 켬, 끄면 '진동 없음')
    public static final String VIBRATE_REPEAT_STYLE = "vibrate_repeat_style";   // 키 진동과 같은 방식 값 (기본 틱)
    public static final String VIBRATE_REPEAT_PRIMITIVE = "vibrate_repeat_primitive"; // 사용자 설정의 primitive: 0 틱 (기본), 1 클릭
    public static final String VIBRATE_REPEAT_AMP = "vibrate_repeat_amp";       // 사용자 설정의 세기 %, 10~100
    public static final String SOUND = "sound";   // 예전 '키 소리' 스위치. 이제 SOUND_STYLE을 고르지 않았을 때만 읽는다
    public static final String SOUND_STYLE = "sound_style";           // 키 소리 종류 (SOUND_STYLE_*)
    /**
     * 키 소리 종류: 없음, 디자인 모드 따라가기 (Metro·Neumorphism·Nothing 모드면 그 소리, 기본 모드면 NewSwipe), NewSwipe (시스템 키음),
     * Metro (Windows Phone 키음), Neumorphism (부드럽게 눌리는 키음), Nothing (짧고 단단한 기계식 틱).
     */
    public static final int SOUND_STYLE_NONE = 0, SOUND_STYLE_FOLLOW = 1, SOUND_STYLE_NEWSWIPE = 2, SOUND_STYLE_METRO = 3,
            SOUND_STYLE_NEU = 4, SOUND_STYLE_NOTHING = 5;
    public static final String SOUND_VOLUME = "sound_volume";         // %, 0~100
    public static final String KEY_PREVIEW = "key_preview";
    public static final String NUMBER_ROW = "number_row";
    public static final String NUMBER_ROW_HEIGHT = "number_row_height";   // 숫자 줄 높이: 일반 키 높이의 %, 50~100 (세로 모드, 가로 모드·폴더블 내부 화면은 numberRowHeightKey)
    public static final int NUMBER_ROW_HEIGHT_MIN = 50, NUMBER_ROW_HEIGHT_MAX = 100, NUMBER_ROW_HEIGHT_DEFAULT = 80;
    public static final String FN_ROW_HEIGHT = "fn_row_height";   // 기능키 줄(맨 아래 줄) 높이: 일반 키 높이의 %, 70~130
    public static final int FN_ROW_HEIGHT_MIN = 70, FN_ROW_HEIGHT_MAX = 130, FN_ROW_HEIGHT_DEFAULT = 100;
    // (예전 '길게 눌러 문자 입력'·'길게 눌러 연속 입력' 스위치는 없앴다: LegacySwipeSettings가 옮긴다)   // 키를 길게 눌러 문자 입력
    public static final String AUTO_CAP = "auto_cap";
    public static final String DOUBLE_SPACE_PERIOD = "double_space_period";
    public static final String VOICE_KEY = "voice_key";
    public static final String DOUBLE_TAP_VOWEL = "double_tap_vowel";
    public static final String DOUBLE_TAP_CONSONANT = "double_tap_consonant";       // 자음 두 번 탭 → 쌍자음
    /** 자음 키를 아래로 밀어 쌍자음 (기본 켬). 끄면 키마다 따로 정하지 않은 자음의 아래로 밀기는 아무것도 입력하지 않는다. */
    public static final String SWIPE_DOWN_CONSONANT = "swipe_down_consonant";
    /** 모음 키를 아래로 밀어 ㅣ계 이중모음 (기본 켬). 끄면 키마다 따로 정하지 않은 모음의 아래로 밀기는 아무것도 입력하지 않는다. */
    public static final String SWIPE_DOWN_VOWEL = "swipe_down_vowel";
    /** 자음 키를 길게 눌러 쌍자음 (기본 끔). 켜면 길게 눌러 고를 문자의 첫 번째가 쌍자음이 된다. */
    public static final String LONG_PRESS_CONSONANT = "long_press_consonant";
    /** 모음 키를 길게 눌러 ㅣ계 이중모음 (기본 끔). */
    public static final String LONG_PRESS_VOWEL = "long_press_vowel";
    /** 쌍자음·이중모음 입력 방식 (consonantInputModes·vowelInputModes): 여럿을 함께 고를 수 있는 비트. */
    public static final int INPUT_SWIPE = 1, INPUT_TAP = 2, INPUT_LONG = 4;
    public static final String DOUBLE_TAP_CONSONANT_MS = "double_tap_consonant_ms"; // 80~500
    public static final String CLIPBOARD_HISTORY = "clipboard_history";
    public static final String CLIPBOARD_IMAGES = "clipboard_images";
    public static final String CLIPBOARD_SENSITIVE = "clipboard_sensitive";   // 민감한 정보로 표시되었거나 비밀번호를 복사한 것도 기록에 저장
    public static final String CLIPBOARD_SPLIT_PINNED = "clipboard_split_pinned";   // 고정 항목을 오른쪽 따로 된 페이지에 모으기
    public static final String CLIPBOARD_CLOSE_ON_USE = "clipboard_close_on_use";   // 클립보드 항목을 입력하면 클립보드 창을 닫기
    public static final String CLIPBOARD_CHIP = "clipboard_chip";     // 방금 복사한 내용을 도구 막대에 칩으로
    public static final String DELETE_UNDO_CHIP = "delete_undo_chip";   // 한 번에 많이 지우면 도구 막대에 되돌리기 칩
    // 클립보드 고급 설정: 보관 항목 수, 이미지 수, 지우는 시간(시간), 고정 항목 수.
    public static final String CLIPBOARD_MAX_ITEMS = "clipboard_max_items";
    public static final String CLIPBOARD_MAX_IMAGES = "clipboard_max_images";
    public static final String CLIPBOARD_EXPIRE_HOURS = "clipboard_expire_hours";
    public static final String CLIPBOARD_MAX_PINNED = "clipboard_max_pinned";
    public static final String ENGLISH_FIELDS = "english_fields";     // 이메일 입력란 등에서 영어 자판으로 시작
    /**
     * 입력 언어: 한국어·영어 자판을 쓰는지 (기본 둘 다 켜짐). 첫 시작 가이드와 '입력 언어' 화면에서 고르며, 둘 중 하나는 늘 켜져 있다.
     * 일본어·중국어는 실험실에서 켠다 ({@link #CJK_PREFIX}).
     */
    public static final String INPUT_KO = "input_ko", INPUT_EN = "input_en";
    public static final String LANGUAGE = "language";                 // "ko" | "en" | "ja" | "zh" (예전 앱은 en이 아니면 한글로 읽는다)
    /** 실험실 '일본어·중국어 자판'의 값은 모두 이 말로 시작한다. 그 언어의 사전 팩을 가져와야 켤 수 있다. */
    public static final String CJK_PREFIX = "cjk_";
    /** 일본어 자판 배열: "flick"(12키, 밀어서 입력) | "qwerty"(로마자). */
    public static final String CJK_JA_LAYOUT = "cjk_ja_layout";
    /** 일본어 자판의 높이: 다른 자판 높이의 %, 70~150 (100이면 같다). 일본어로 입력하는 동안의 글자·기호 자판에만 쓴다. */
    public static final String CJK_JA_HEIGHT = "cjk_ja_height";
    public static final int CJK_JA_HEIGHT_MIN = 70, CJK_JA_HEIGHT_MAX = 150, CJK_JA_HEIGHT_DEFAULT = 100;
    public static final String JA_FLICK = "flick", JA_QWERTY = "qwerty";
    /** 일본어 자판에서 스페이스로 반각 공백을 넣는다. 끄면(기본) Gboard처럼 일본어 입력 중에는 전각 공백(　)을 넣는다. */
    public static final String CJK_JA_HALF_SPACE = "cjk_ja_half_space";
    /**
     * 12키 플릭 자판의 기능키 4개를 둘 자리: 네 글자가 차례로 왼쪽 위, 왼쪽 셋째 줄, 왼쪽 아래, 아래 둘째 칸에 둘 키다.
     * U = ↶(되돌리기), E = 이모지, S = ?123(기호), L = 🌐(언어 전환).
     */
    public static final String CJK_JA_FN_ORDER = "cjk_ja_fn_order";
    public static final String JA_FN_ORDER_DEFAULT = "UESL";
    public static final String PAD_LEFT = "pad_left";                 // dp, 0~100
    public static final String PAD_RIGHT = "pad_right";               // dp, 0~100
    public static final String PAD_TOP = "pad_top";                   // dp, 0~100
    /**
     * 영역별 여백 (dp, 0~32): "area_pad_" + 영역 이름 + "_" + 방향(l·t·r·b). 키보드 전체 여백 안쪽에 더한다.
     * 영역 차례는 미리보기의 영역 번호와 같다 (도구 막대·숫자 줄·글자 키·기능키). 도구 막대의 위·아래 여백은 막대 자리에 더한다.
     */
    public static final String AREA_PAD_PREFIX = "area_pad_";
    public static final String[] PAD_AREAS = {"toolbar", "number", "letters", "fn"};
    public static final int AREA_PAD_MAX = 32;
    /** 영역 여백의 방향 번호. */
    public static final int SIDE_LEFT = 0, SIDE_TOP = 1, SIDE_RIGHT = 2, SIDE_BOTTOM = 3;
    public static final String KEY_GAP_X = "key_gap_x";               // 키 사이 좌우 간격 dp, 0~12
    public static final String KEY_GAP_Y = "key_gap_y";               // 키 사이 상하 간격 dp, 0~20
    public static final String PAD_BOTTOM = "pad_bottom";             // dp, 0~100 (가로 모드·폴더블 내부 화면은 padBottomMax)
    public static final String COMMA_CHAR = "bottom_comma_char";           // 하단 쉼표 키가 입력하는 한 글자 (기본 ",")
    public static final String PERIOD_CHAR = "bottom_period_char";         // 하단 온점 키가 입력하는 한 글자 (기본 ".")
    /** 기호 자판의 기호 키가 입력하는 한 글자: "symbol_char_<원래 기호>" (바꾸지 않았으면 없다). */
    public static final String SYMBOL_CHAR_PREFIX = "symbol_char_";
    public static final String SHORTCUTS_ENABLED = "shortcuts_enabled";   // 단축어 사용
    public static final String SHORTCUT_PREFIX = "shortcut_";              // 단축어 하나는 "shortcut_<줄임말>" = 문장
    public static final String PERIOD_COMMA = "period_comma";         // 쉼표 키 대신 온점 길게 누르기
    /** 한글 자판의 Shift 키를 없앤다 (켜짐 = Shift 키 없음, 그 자리는 빈칸). */
    public static final String KOREAN_SHIFT_HIDDEN = "korean_shift_hidden";
    /** 두벌식에서 Shift 키 없애기 (기본: 보인다. 다른 배열은 KOREAN_SHIFT_HIDDEN, 기본 없앰). */
    public static final String DUBEOLSIK_SHIFT_HIDDEN = "dubeolsik_shift_hidden";
    /** 영어 자판의 글자 키를 아래로 밀면 그 키의 대문자를 입력 (켜면 키마다 정한 아래로 밀기는 쓰지 않는다). */
    public static final String ENGLISH_SWIPE_UPPER = "english_swipe_upper";
    /** 두벌식에서 자·모음 균형 배열을 켰을 때 영어 자판도 같은 모양으로 나눈다. */
    /** 영어 자판의 상세 배열이 자·모음 균형 배열인지 (예전 '영어 자판도 균형 배열'의 키). 키보드마다 따로: ownKey로 앞말을 붙인다. */
    public static final String ENGLISH_BALANCED = "english_balanced";
    /**
     * 영어·기호 자판의 상세 배열 (DETAIL_*): 한글 자판 따라가기(기본)·사용 안 함·자·모음 균형 배열·분리 키보드.
     * 키보드마다 따로: ownKey로 앞말을 붙인다.
     */
    public static final String ENGLISH_DETAIL = "english_detail", SYMBOLS_DETAIL = "symbols_detail";
    /** 상세 배열을 따로 정하는 자판: 한글·영어·기호. */
    public static final int BOARD_KOREAN = 0, BOARD_ENGLISH = 1, BOARD_SYMBOLS = 2;
    /**
     * 상세 배열의 종류. DETAIL_FOLLOW는 영어·기호 자판에만 있고, 상세 배열의 종류와 묶음 폭·가로 위치를 모두 한글 자판의 것으로 쓴다.
     */
    public static final int DETAIL_FOLLOW = -1, DETAIL_NONE = 0, DETAIL_BALANCED = 1, DETAIL_SPLIT = 2;
    public static final String KOREAN_SHIFT_FN = "korean_shift_fn";           // Shift 키를 껐을 때 그 자리에 Fn 키 놓기
    public static final String PERIOD_KEY_HIDDEN = "period_key_hidden";       // 글자·기호 자판 아래 줄의 온점 키 없애기
    /** 기호 자판 대신 숫자 패드 사용: 글자 자판의 기호 키(?123)를 누르면 기호 자판 대신 3×4 숫자 패드가 열린다 (기본 꺼짐). */
    public static final String NUMBER_PAD_SYMBOLS = "number_pad_symbols";
    /** 한글 자판 배열: "dubeolsik", "danmoeum8"(기본), "danmoeum7". 없앤 배열의 값이 남아 있으면 기본 배열로 본다. */
    public static final String KOREAN_LAYOUT = "korean_layout";
    public static final String KOREAN_LAYOUT_DUBEOLSIK = "dubeolsik"; // 표준 두벌식 (10열, Shift 있음)
    public static final String KOREAN_LAYOUT_8 = "danmoeum8";       // 단모음 (8열)
    public static final String KOREAN_LAYOUT_D7 = "danmoeum7";      // NewSwipe 단모음 (7열)
    /**
     * 예전 실험실 '두벌식 자판' 스위치. 켜 두었으면 한글 배열을 두벌식으로 옮기고 지운다 ({@link #migrateLabDubeolsik}).
     * 옮기기 전(예: 예전 백업을 가져온 직후)에도 켜져 있으면 두벌식으로 본다.
     */
    public static final String LAB_DUBEOLSIK = "lab_dubeolsik";
    public static final String GRID_COLORS = "grid_colors";   // 색 정렬 (테마): Shift·⌫는 글자 키 색, 스페이스바는 기능키 색
    public static final String GRID_LAYOUT = "grid_layout";                   // 아래 줄 기능키를 한글 키 폭에 맞춰 격자로 정렬
    public static final String GRID_DETAIL = "grid_detail";                   // 격자 정렬의 상세 배열 폭에 맞추기: 스페이스바 오른쪽 기능키·⌫를 모음 키 폭으로
    /** 자·모음 균형 배열. 한글 배열마다 따로 저장한다: 이 이름 + "_" + 배열 값 (예: balanced_layout_danmoeum7). */
    public static final String BALANCED_LAYOUT = "balanced_layout";
    /** 가로 모드 분리 키보드: 가로 모드에서 자·모음 균형 배열로 자판을 나눈다. 한글 배열마다 따로 저장한다: 이 이름 + "_" + 배열 값. */
    public static final String LANDSCAPE_SPLIT = "landscape_split";
    /**
     * 세로 모드 분리 키보드 ('한글 글자 키 설정'의 '상세 배열'). 세로 모드의 분리 키보드 세부 값
     * (묶음 폭·위치, 스페이스바 잇기 등)은 모두 이 이름으로 시작하는 키에 따로 저장한다 (PORTRAIT_PREFIX).
     */
    public static final String PORTRAIT_SPLIT = "portrait_split";
    private static final String PORTRAIT_PREFIX = "portrait_";
    public static final String LANDSCAPE_SIZE = "landscape_size";                  // 가로 모드 분리 키보드: 키보드 높이·글자 크기를 따로 정하기
    /** 키보드 사용자화 '폴더블 내부 화면 별도 키보드': 폴더블 내부 화면에서는 가로·세로 키보드를 따로 정한 값으로 쓴다. */
    public static final String LARGE_LAYOUT = "large_layout";
    /** 폴더블 내부 화면 판정 기준 (키보드 사용자화의 '폴더블 설정'): 화면의 짧은 쪽 폭(dp)이 이 값 이상이면 폴더블 내부 화면. 400~1000. */
    public static final String LARGE_SCREEN_DP = "large_screen_dp";
    public static final int LARGE_SCREEN_DP_DEFAULT = 600, LARGE_SCREEN_DP_MIN = 400, LARGE_SCREEN_DP_MAX = 1000;
    /** 폴더블 내부 화면 키보드의 값은 모두 이 말로 시작한다 (예: large_split_port_danmoeum7, large_balanced_vowel_width_land_danmoeum7). */
    private static final String LARGE_PREFIX = "large_";
    /** 실험실 '외장 키보드'(블루투스·USB 키보드)의 값은 모두 이 말로 시작한다. */
    public static final String HW_PREFIX = "hw_";
    /** 한·영 전환 키 바꾸기 (기본 꺼짐). 끄면 아래 값과 상관없이 한·영 키, Shift+Space, 오른쪽 Alt로 바꾼다. */
    public static final String HW_LANG_CUSTOM = "hw_lang_custom";
    public static final String HW_LANG_KEY = "hw_lang_key";             // 한·영 전환: 한·영 키(언어 전환 키) (기본 켜짐)
    public static final String HW_SHIFT_SPACE = "hw_shift_space";       // 한·영 전환: Shift+Space (기본 켜짐)
    public static final String HW_RIGHT_ALT = "hw_right_alt";           // 한·영 전환: 오른쪽 Alt만 눌렀다 떼기 (기본 켜짐)
    public static final String HW_CTRL_SPACE = "hw_ctrl_space";         // 한·영 전환: Ctrl+Space (기본 꺼짐)
    /** 한·영 전환: 사용자가 직접 지정한 키의 키 코드 (KeyEvent.KEYCODE_*). 0이면 없음. */
    public static final String HW_CUSTOM_KEY = "hw_custom_key";
    /** 직접 지정한 키가 안드로이드 키 코드가 없는 키(KEYCODE_UNKNOWN)면 그 스캔 코드. 0이면 없음. */
    public static final String HW_CUSTOM_SCAN = "hw_custom_scan";
    public static final String HW_TOAST = "hw_toast";                   // 자판이 안 보일 때 바뀐 언어 알림 (기본 켜짐)
    /** 외장 키보드를 연결해 화면 자판이 감춰질 때도 도구 막대만 보이기 (기본 꺼짐). */
    public static final String HW_TOOLBAR = "hw_toolbar";
    /** 떠 있는 키보드의 값은 모두 이 말로 시작한다 (폴더블 내부 화면 값은 large_ + 이 말). */
    public static final String FLOAT_PREFIX = "float_";
    /**
     * 예전 실험실 '상태를 방향마다 기억' 스위치. 이제 늘 켜져 있다: 떠 있는 키보드가 켜져 있는지와 크기·자리를 화면(세로·가로,
     * 폴더블 내부 화면 세로·가로)마다 따로 기억한다 ({@link #FLOAT_ON_PREFIX}). 남은 값은 {@link #migrateFloatPerScreen}이 지운다.
     */
    static final String FLOAT_PER_SCREEN = "float_per_screen";
    /** 떠 있는 키보드 상태를 기억하는 화면 ({@link #floatScreen}이 돌려주는 값). */
    static final String[] FLOAT_SCREENS = {"port", "land", "large_port", "large_land"};
    /**
     * 정보 '인터넷 연결 권한' (온라인 판에만 보임, 기본 켜짐). 끄면 온라인 판도 오프라인 판과 똑같이 동작한다: 온라인 기능은
     * 모두 숨고 인터넷을 쓰지 않으며, 업데이트·팩은 웹 브라우저로 릴리스 페이지를 연다. 직접 읽지 말고 {@link Edition#online}으로 묻는다.
     */
    public static final String INTERNET = "internet";
    /**
     * 정보 '메모리 사용량'의 '기록 켜기' (기본 꺼짐). 켜면 키보드를 내리고 1분이 지날 때마다 메모리를 재어 남긴다 ({@link MemoryReport}).
     * 재는 데 /proc를 읽어 시간이 걸리므로 사용자가 켰을 때만 잰다. 설정 내보내기에 담지 않는다.
     */
    public static final String MEMORY_LOG = "memory_log";
    /** 화면마다 떠 있는 키보드를 켰는지: 이 말 + {@link #floatScreen}. */
    public static final String FLOAT_ON_PREFIX = "float_on_";
    /** 예전 실험실 '떠 있는 키보드' 스위치. 이제 쓰지 않는다 (남은 값은 {@link #migrateFloatPerScreen}이 지운다). */
    public static final String FLOAT_KEYBOARD = "float_keyboard";
    /** 도구 막대의 떠 있는 키보드 버튼 (기본 감춤). */
    public static final String TOOL_FLOAT = "tool_float";
    public static final String TOOL_TEXT_EDIT = "tool_text_edit";   // 도구 막대의 텍스트 편집 버튼
    /** 도구 막대의 번역 버튼 (온라인 기능. 기본 감춤: 번역 엔진의 API 키를 처음 저장할 때 켠다). */
    public static final String TOOL_TRANSLATE = "tool_translate";
    /** 도구 막대의 이미지 검색 버튼 (온라인 기능). */
    public static final String TOOL_IMAGE_SEARCH = "tool_image_search";
    /** 도구 막대의 한자 버튼 (기본 감춤: 한자 팩을 처음 설치할 때 켠다. 팩 없이 누르면 팩이 필요하다고 알린다). */
    public static final String TOOL_HANJA = "tool_hanja";
    /** 번역 (온라인 기능): 번역 엔진 (TranslateEngines: Microsoft Translator 기본, DeepL). 키는 엔진마다 TranslateKey에 둔다. */
    public static final String TRANSLATE_ENGINE = "translate_engine";
    /** 번역 (온라인 기능): 즐겨찾는 번역 언어 (TranslateLanguages의 코드를 쉼표로 이은 것, TranslateTargets). */
    public static final String TRANSLATE_TARGETS = "translate_targets";
    /** 번역 줄에서 지금 옮기는 언어. 번역 줄의 언어 버튼으로 마지막에 고른 것을 기억한다. */
    public static final String TRANSLATE_TARGET = "translate_target";
    /**
     * 예전 판의 번역 설정: 내 언어·번역할 언어와 번역 줄의 방향 (0 자동, 1 내 언어에서, 2 번역할 언어에서).
     * 새 설정(TRANSLATE_TARGETS·TRANSLATE_TARGET)이 없을 때 옮겨 담는 데만 읽는다.
     */
    static final String TRANSLATE_MINE = "translate_mine", TRANSLATE_THEIRS = "translate_theirs", TRANSLATE_MODE = "translate_mode";
    /** 번역 (온라인 기능): 글자를 선택하면 도구 막대에 '선택한 내용 번역' 칩을 띄운다 ('선택하면 편집 버튼 보이기'가 켜져 있으면 편집 칩 옆에 '번역' 칩). */
    public static final String TRANSLATE_SELECTION_CHIP = "translate_selection_chip";
    /** 떠 있는 키보드의 자리: 손잡이로 옮길 때마다 저장한다. 프로필(세로·가로·폴더블 내부 화면)마다 따로 둔다. */
    public static final String FLOAT_POS_PREFIX = "float_pos_";
    /** 가로 자리: 좌우 빈 곳 가운데 왼쪽에 둔 몫 (‰, 0 = 왼쪽 끝, 1000 = 오른쪽 끝). */
    public static final String FLOAT_POS_X = FLOAT_POS_PREFIX + "x";
    /** 세로 자리: 화면 아래에서 띄운 높이 (dp). 키보드 창이 화면을 넘지 않게 쓸 때 다시 줄인다. */
    public static final String FLOAT_POS_LIFT = FLOAT_POS_PREFIX + "lift";
    public static final int FLOAT_POS_X_DEFAULT = 500, FLOAT_POS_LIFT_DEFAULT = 48, FLOAT_POS_LIFT_MAX = 4000;
    /** 떠 있는 키보드만의 자판 폭 (화면 폭의 %). 정하기 전에는 한 손 모드 자판 폭을 따른다. */
    public static final String FLOAT_POS_WIDTH = FLOAT_POS_PREFIX + "width";
    /** 떠 있는 키보드만의 키 높이 (보통 키 높이의 %). 정하기 전에는 한 손 모드 키 높이를 따른다. */
    public static final String FLOAT_POS_HEIGHT = FLOAT_POS_PREFIX + "height";
    /**
     * 예전에 '상태를 방향마다 기억'을 끄고 정한, 모든 화면이 함께 쓰던 크기: 자판 폭(dp)과 키 한 줄 높이(dp). 이제 새로 적지 않고,
     * 그 화면에서 크기를 정하기 전에만 따른다 (업데이트 전과 같은 크기로 보이게).
     */
    public static final String FLOAT_WIDTH_DP = FLOAT_POS_PREFIX + "width_dp", FLOAT_ROW_DP = FLOAT_POS_PREFIX + "row_dp";
    public static final int FLOAT_WIDTH_MIN = 20, FLOAT_WIDTH_MAX = 100, FLOAT_HEIGHT_MIN = 50, FLOAT_HEIGHT_MAX = 130;
    /**
     * 키보드 모습의 묶음(프로필). 키보드 사용자화는 그 화면에서 쓰는 프로필({@link #profileFor})을 편집한다.
     * 화면마다 따로 정하는 값(분리 키보드 사용 유무·묶음 폭·위치·스페이스바 잇기·하단 기능키 폭, 키 글자 크기, 높이, 여백)만
     * 프로필마다 다르고, 나머지는 네 프로필이 함께 쓴다. 따로 정하는 크기·여백은 정하기 전에는 세로 모드 값을 따른다
     * (가로 모드는 높이가 낮아 줄여 둔 값이라, 높이가 넉넉한 폴더블 내부 화면 가로는 가로 모드 값을 따르지 않는다).
     */
    public static final String PROFILE_PORTRAIT = "", PROFILE_LANDSCAPE = "land",
            PROFILE_LARGE_PORTRAIT = "large_port", PROFILE_LARGE_LANDSCAPE = "large_land";
    public static final String KEYBOARD_HEIGHT_LAND = "keyboard_height_land";      // 가로 모드의 키보드 높이 %, 70~140
    public static final String KEY_TEXT_SIZE_LAND = "key_text_size_land";          // 가로 모드의 키 글자 크기 %, 70~140
    public static final String BALANCED_VOWEL_WIDTH = "balanced_vowel_width";   // 모음 키 폭: 오른쪽 절반을 꽉 채우는 폭의 %
    /** 예전 모음(오른쪽) 묶음 가로 위치: 오른쪽 절반의 남는 폭에서 왼쪽 0 ~ 오른쪽 100. 새 값(BALANCED_VOWEL_EDGE)이 없을 때만 옮겨 읽는다. */
    public static final String BALANCED_VOWEL_POS = "balanced_vowel_pos";
    public static final String BALANCED_CONSONANT_WIDTH = "balanced_consonant_width";   // 자음 키 폭: 기본 폭의 %
    /** 예전 자음(왼쪽) 묶음 가로 위치: 왼쪽 절반의 남는 폭에서 왼쪽 0 ~ 오른쪽 100. 새 값(BALANCED_CONSONANT_EDGE)이 없을 때만 옮겨 읽는다. */
    public static final String BALANCED_CONSONANT_POS = "balanced_consonant_pos";
    /**
     * 묶음 가로 위치: 줄 가운데를 0, 왼쪽 끝을 -100, 오른쪽 끝을 100으로 한 자리. 왼쪽(자음) 묶음은 오른쪽 경계의 자리,
     * 오른쪽(모음) 묶음은 왼쪽 경계의 자리다 (두 묶음이 마주 보는 안쪽 경계). 폭을 바꾸면 이 경계는 그대로 두고 바깥쪽으로 줄고 는다.
     */
    public static final String BALANCED_CONSONANT_EDGE = "balanced_consonant_edge", BALANCED_VOWEL_EDGE = "balanced_vowel_edge";
    /** 예전 '자·모음 경계 위치' 설정의 키 (이제는 없앴고 늘 가운데에서 나눈다). 기본값으로 되돌릴 때 함께 지운다. */
    public static final String BALANCED_BOUNDARY = "balanced_boundary";
    /** 가로 모드의 값은 위 이름 뒤에 이 말을 붙여 따로 저장한다 (예: balanced_vowel_width_land_danmoeum7). */
    private static final String LANDSCAPE_SUFFIX = "_land";
    /** 가로 모드 보기에서 따로 정하는 여백 키의 앞부분 (폴더블 내부 화면은 large_pad_로 시작한다). */
    private static final String LANDSCAPE_PAD_PREFIX = "land_pad_";
    /**
     * 자·모음 균형 배열·분리 키보드 묶음 폭의 최솟값 (%): 화면이 큰 기기(태블릿·폴더블 내부 화면)에서 묶음을 좁게 쓸 수 있게
     * 모든 키보드가 10%까지 줄일 수 있다 (예전에는 균형 배열 60%, 분리 키보드 30%).
     */
    public static final int BALANCED_WIDTH_MIN = 10;
    /**
     * 두 묶음의 기본 모양: 모든 한글 배열의 자·모음 균형 배열과 분리 키보드(세로 모드·가로 모드·폴더블 내부 화면)가 같다.
     * 왼쪽(자음) 묶음은 폭 90%에 가로 위치 -10, 오른쪽(모음) 묶음은 폭 90%에 가로 위치 10
     * (두 묶음이 바깥쪽 끝에 붙고 가운데에 한 칸 남짓 틈이 난다).
     */
    public static final int BLOCK_WIDTH_DEFAULT = 90, LEFT_BLOCK_POS_DEFAULT = -10, RIGHT_BLOCK_POS_DEFAULT = 10;
    /** 예전 기본 가로 위치 (예전 방식, 절반 안의 남는 폭에서 0~100). 예전 방식의 값을 옮겨 읽을 때 배열별로 나누기 전의 값이 없을 때만 쓴다. */
    private static final int DUBEOLSIK_CONSONANT_POS_DEFAULT = 0, DUBEOLSIK_VOWEL_POS_DEFAULT = 100,
            SPLIT_LEFT_POS_DEFAULT = 20, SPLIT_RIGHT_POS_DEFAULT = 80;
    /** 묶음 가로 위치의 범위 (줄 왼쪽 끝 -100 ~ 가운데 0 ~ 오른쪽 끝 100). */
    public static final int BALANCED_POS_MIN = -100, BALANCED_POS_MAX = 100;
    // (예전 '스페이스바를 길게 누른 뒤 밀어서 선택' 스위치 "space_select"는 스페이스바 길게 누르기 기능으로 옮겼다: LegacySwipeSettings)
    /** 길게 눌러 계속 지우기의 속도 (초당 글자 수)와 단어 지우기의 속도 (초당 단어 수). */
    public static final String DELETE_REPEAT_RATE = "delete_repeat_rate", DELETE_WORD_REPEAT_RATE = "delete_word_repeat_rate";
    public static final int DELETE_REPEAT_RATE_MIN = 5, DELETE_REPEAT_RATE_MAX = 40, DELETE_REPEAT_RATE_DEFAULT = 20;
    public static final int DELETE_WORD_REPEAT_RATE_MIN = 1, DELETE_WORD_REPEAT_RATE_MAX = 15, DELETE_WORD_REPEAT_RATE_DEFAULT = 5;
    public static final String SELECTION_CHIPS = "selection_chips";           // 글자를 선택하면 도구 막대에 편집 칩
    public static final String SWIPE_PICK_SUGGESTION = "swipe_pick_suggestion"; // (예전) 켜면 글자 키 위로 밀기. SWIPE_PICK_MODE가 없을 때만 읽는다
    public static final String SWIPE_PICK_MODE = "swipe_pick_mode"; // 위로 밀어서 추천 단어 입력: PICK_*
    /** 위로 밀어서 추천 단어 입력: 없음, 글자 키(자판 왼쪽·가운데·오른쪽) 위로 밀기, 스페이스바(왼쪽·가운데·오른쪽) 위로 밀기. */
    public static final int PICK_NONE = com.alternative_studios.newswipe.keyboard.KeyboardView.PICK_NONE,
            PICK_LETTER = com.alternative_studios.newswipe.keyboard.KeyboardView.PICK_LETTER,
            PICK_SPACE = com.alternative_studios.newswipe.keyboard.KeyboardView.PICK_SPACE;
    /** 🌐︎를 위로 밀었을 때 말풍선의 언어 차례 (위에서 아래, "ko,en,ja,zh"). 일본어·중국어는 켰을 때만 보인다. */
    public static final String LANGUAGE_ORDER = "language_order";
    /** 언어 ID: 한국어, 영어, 일본어, 중국어 (기본 차례). */
    public static final String[] LANGUAGES = {"ko", "en", "ja", "zh"};
    /** 글자 자판의 스페이스바에 지금 언어 이름(한국어·English·日本語·中文)을 띄운다 (기본 꺼짐). */
    public static final String SPACE_LANG_LABEL = "space_lang_label";
    public static final String NUMBER_HINT_HIDDEN = "number_hint_hidden";     // 숫자 키만 길게 눌러 입력할 문자 힌트 없애기
    /**
     * 글자 키의 길게 누르기 힌트 없애기 (설정 화면에는 '길게 누르기 힌트 표시'로 뒤집어 보인다). 이제는 자판마다 따로 저장하고
     * (popupHintHiddenKey), 이 키는 예전에 세 자판이 함께 쓰던 값이다 (migrateHintsPerLayout이 자판마다 옮긴다).
     */
    public static final String POPUP_HINT_HIDDEN = "popup_hint_hidden";
    /** 길게 누르기·밀기 힌트를 따로 정하는 자판: 한글, 영어, 기호 (HINT_LAYOUT_SUFFIX의 차례). */
    public static final int HINT_LAYOUT_KOREAN = 0, HINT_LAYOUT_ENGLISH = 1, HINT_LAYOUT_SYMBOLS = 2;
    static final String[] HINT_LAYOUT_SUFFIX = {"_ko", "_en", "_sym"};
    /** 자판(HINT_LAYOUT_*)의 길게 누르기 힌트 없애기 키. */
    public static String popupHintHiddenKey(int layout) { return POPUP_HINT_HIDDEN + HINT_LAYOUT_SUFFIX[layout]; }
    /** 자판(HINT_LAYOUT_*)의 밀기 힌트 표시 키. */
    public static String swipeHintKey(int layout) { return SWIPE_HINT + HINT_LAYOUT_SUFFIX[layout]; }
    /** 키보드 자판 종류(KeyboardLayout.KOREAN 등)가 따르는 힌트 자판: 기호 자판 둘은 기호, 한글은 한글, 나머지 글자 자판은 영어. */
    public static int hintLayoutOf(int keyboardKind) {
        if (keyboardKind == com.alternative_studios.newswipe.keyboard.KeyboardLayout.KOREAN) return HINT_LAYOUT_KOREAN;
        if (keyboardKind == com.alternative_studios.newswipe.keyboard.KeyboardLayout.SYMBOLS
                || keyboardKind == com.alternative_studios.newswipe.keyboard.KeyboardLayout.SYMBOLS_2) return HINT_LAYOUT_SYMBOLS;
        return HINT_LAYOUT_ENGLISH;
    }
    /** 길게 누르기 힌트의 자리: 키의 왼쪽 위부터 시계 방향으로 여덟 곳 (HINT_POS_*). */
    public static final String POPUP_HINT_POSITION = "popup_hint_position";
    /** 길게 누르기 힌트를 흐린 힌트 색 대신 그 키의 글자 색으로 그린다. */
    public static final String POPUP_HINT_KEY_COLOR = "popup_hint_key_color";
    /** 길게 누르기 힌트를 더 크게 그린다. */
    public static final String POPUP_HINT_LARGE = "popup_hint_large";
    /**
     * 글자 키를 위·아래·왼쪽·오른쪽으로 밀었을 때 입력되는 글자를 키의 네 변 가운데에 작게 그린다 (기본 켜짐). 켜면 다른 힌트는 꼭짓점에만 둔다.
     * 이제는 자판마다 따로 저장하고(swipeHintKey), 이 키는 예전에 세 자판이 함께 쓰던 값이다.
     */
    public static final String SWIPE_HINT = "swipe_hint";
    /** 밀어서 기호 입력: 글자 키를 위·아래로 밀면 그 키의 길게 누르기 첫 번째 기호를 입력한다 (SWIPE_SYMBOL_*). */
    public static final String SWIPE_SYMBOL = "swipe_symbol";
    public static final int SWIPE_SYMBOL_OFF = 0, SWIPE_SYMBOL_UP = 1, SWIPE_SYMBOL_DOWN = 2;
    /** 밀기 힌트를 흐린 힌트 색 대신 그 키의 글자 색으로 그린다 (길게 누르기 힌트의 같은 설정과 따로). */
    public static final String SWIPE_HINT_KEY_COLOR = "swipe_hint_key_color";
    /** 밀기 힌트를 더 크게 그린다 (길게 누르기 힌트의 같은 설정과 따로). */
    public static final String SWIPE_HINT_LARGE = "swipe_hint_large";
    public static final int HINT_POS_TOP_LEFT = 0, HINT_POS_TOP = 1, HINT_POS_TOP_RIGHT = 2, HINT_POS_RIGHT = 3,
            HINT_POS_BOTTOM_RIGHT = 4, HINT_POS_BOTTOM = 5, HINT_POS_BOTTOM_LEFT = 6, HINT_POS_LEFT = 7;
    /** 힌트 자리의 이름 (HINT_POS_* 차례). */
    public static String[] hintPositionNames() {
        return new String[]{L.t("왼쪽 위", "Top left"), L.t("위쪽 가운데", "Top center"), L.t("오른쪽 위", "Top right"), L.t("오른쪽 중간", "Middle right"),
            L.t("오른쪽 아래", "Bottom right"), L.t("아래 가운데", "Bottom center"), L.t("왼쪽 아래", "Bottom left"), L.t("왼쪽 중간", "Middle left")};
    }
    /** 영어 글자 키에 두벌식 자판의 같은 자리 자모(q → ㅂ)를 작게 표시한다 (기본 꺼짐). */
    public static final String DUBEOLSIK_HINT = "dubeolsik_hint";
    /** 두벌식 자모 힌트를 흐린 힌트 색 대신 그 키의 글자 색으로 그린다 (길게 누르기 힌트의 같은 설정과 따로). */
    public static final String DUBEOLSIK_HINT_KEY_COLOR = "dubeolsik_hint_key_color";
    /** 두벌식 자모 힌트를 더 크게 그린다 (길게 누르기 힌트의 같은 설정과 따로). */
    public static final String DUBEOLSIK_HINT_LARGE = "dubeolsik_hint_large";
    /** 두벌식 자모 힌트의 자리 (HINT_POS_*, 기본 왼쪽 아래). 길게 눌러 입력할 문자 힌트와 같은 자리에는 두지 않는다. */
    public static final String DUBEOLSIK_HINT_POSITION = "dubeolsik_hint_position";
    // 커서 이동 속도 (%, 100 = 기본). 스페이스바·문자 키, 좌우·상하 따로.
    public static final String SPLIT_SPACE_JOIN = "split_space_join";   // 분리 키보드: 나뉜 스페이스바를 하나로 잇기
    public static final String SPLIT_FN_WIDTH = "split_fn_width";       // 분리 키보드(스페이스바를 이었을 때): 하단 기능키 폭(%)
    public static final String SPLIT_GAP_SPEED = "split_gap_speed";     // 분리 키보드 가운데 빈 공간 커서 이동 속도(%)
    public static final String SPLIT_GAP_CURSOR = "split_gap_cursor";   // 분리 키보드 가운데 빈 공간을 밀어 커서 이동
    public static final String AUTOFILL_INLINE = "autofill_inline";               // 자동 완성 제안을 도구 막대에 칩으로 (Android 11+)
    public static final String TOOLBAR_FOLLOW_BLOCKS = "toolbar_follow_blocks";   // 분리 키보드: 도구 막대 양 끝이 묶음의 바깥 끝을 따라감
    public static final String FN_FOLLOW_BLOCKS = "fn_follow_blocks";   // 분리 키보드: 기능키 줄이 두 묶음의 자리·폭을 따라감
    public static final String SPLIT_REACH_COLUMN = "split_reach_column";   // 분리 키보드: 좌·우 균형 배열
    /** 가로 모드·폴더블 내부 화면에서 따로 정하는 키보드 높이·키 글자 크기(%)의 최솟값 (세로 모드는 70). */
    public static final int PROFILE_HEIGHT_MIN = 30;
    public static final String SPACE_CURSOR_SPEED_H = "space_cursor_speed_h";
    public static final String SPACE_CURSOR_SPEED_V = "space_cursor_speed_v";
    /**
     * 커서 이동 키를 밀 때의 커서 이동 방식: 터치패드(밀어 간 거리만큼 움직인다, 기본)·조이스틱(민 쪽으로 계속 움직이고,
     * 처음 닿은 자리에서 멀수록 빠르다). 키 모드·조이스틱 모드 어느 쪽이든 쓴다.
     */
    public static final String CURSOR_STICK = "cursor_stick";
    /** 커서 이동 키 터치패드 방식의 커서 이동 속도 (%, 100 = 기본, 좌우·상하): 스페이스바·글자 키와 따로 정한다. */
    public static final String CURSOR_KEY_SPEED_H = "cursor_key_speed_h", CURSOR_KEY_SPEED_V = "cursor_key_speed_v";
    /** 조이스틱 방식의 민감도 (%, 50~300, 기본 100): 클수록 조금만 밀어도 빨라진다. */
    public static final String CURSOR_STICK_SENSITIVITY = "cursor_stick_sensitivity";
    public static final int CURSOR_STICK_SENSITIVITY_MIN = 50, CURSOR_STICK_SENSITIVITY_MAX = 300;
    /** 조이스틱 방식의 데드존 (dp, 0~40, 기본 10): 처음 누른 자리에서 이 거리 안이면 손가락이 움직이지 않은 것으로 보고 멈춘다. */
    public static final String CURSOR_STICK_DEADZONE = "cursor_stick_deadzone";
    public static final int CURSOR_STICK_DEADZONE_MIN = 0, CURSOR_STICK_DEADZONE_MAX = 40, CURSOR_STICK_DEADZONE_DEFAULT = 10;
    public static final String DELETE_KEY_HIDDEN = "delete_key_hidden";       // 글자·기호 자판의 ⌫ 없애기 (빈칸으로 남김)
    public static final String SPACE_KEY_HIDDEN = "space_key_hidden";         // 스페이스바 없애기 (기능키 사용자화)
    public static final String BOTTOM_KEY_ORDER = "bottom_key_order";         // 맨 아래 줄 기능키 순서 (BottomKeys)
    /** 맨 아래 줄에 더할 수 있는 키를 보이는지 (기능키 사용자화, 기본 꺼짐). */
    public static final String BOTTOM_EMOJI_KEY = "bottom_emoji_key", BOTTOM_CLIPBOARD_KEY = "bottom_clipboard_key",
            BOTTOM_CURSOR_KEY = "bottom_cursor_key", BOTTOM_VOICE_KEY = "bottom_voice_key", BOTTOM_HANJA_KEY = "bottom_hanja_key";
    /**
     * 커서 이동 키의 모드 (BottomKeys.CURSOR_MODE_*): 키 · 조이스틱 · 작은 조이스틱. 조이스틱은 맨 아래 줄에 자리를 차지하지 않고,
     * 순서상 앞뒤 두 키 사이 위에 동그랗게 끼워 넣는다.
     */
    public static final String CURSOR_KEY_MODE = "cursor_key_mode";
    /**
     * 기호 자판에서 언어 전환 키 자리에 놓을 키 (BottomKeys의 키 ID). 기본은 이모지 키(BottomKeys.EMOJI)이고,
     * BottomKeys.GLOBE면 기호 자판에서도 언어 전환 키 그대로 둔다 (BottomKeys.SYMBOL_GLOBE_CHOICES).
     */
    public static final String SYMBOL_GLOBE_KEY = "symbol_globe_key";
    public static final String ENTER_KEY_HIDDEN = "enter_key_hidden";         // 글자·기호 자판 아래 줄의 엔터 키 없애기
    public static final String MODE_KEY_HIDDEN = "mode_key_hidden";           // 글자 자판·기호 자판의 기호 키(?123·가·ABC) 없애기
    public static final String LANGUAGE_KEY_HIDDEN = "language_key_hidden";   // 글자 자판의 지구본(언어 전환) 키 없애기
    public static final String KEY_RADIUS = "key_radius";   // 키 모서리 곡률 dp, 0~24 (기본 7)
    public static final String KEY_SHADOW = "key_shadow";
    public static final String KEY_SHADOW_STRENGTH = "key_shadow_strength";   // %, 10~100
    public static final String NEUMORPHISM = "neumorphism";   // 키·버튼을 바탕에서 솟아오른 모양으로 그리고, 누르면 안으로 들어가게
    public static final String METRO = "metro_ui";   // 앱 전체를 Windows Phone의 Metro UI처럼 (실험적, Neumorphism 대신 쓰인다)
    public static final String METRO_TILES = "metro_tiles";   // Metro UI: 메인 화면의 메뉴를 목록 대신 라이브 타일로
    public static final String NOTHING = "nothing_ui";   // 앱 전체를 Nothing의 디자인 언어처럼: 단색, 타이포그래피, 점 행렬, 빨간 신호색
    public static final String TOOLBAR = "toolbar";
    public static final String TOOLBAR_BOTTOM = "toolbar_bottom";   // 도구 막대를 자판 아래에 둔다
    public static final String TOOLBAR_HEIGHT = "toolbar_height";   // %, 70~150 (100 = 40dp)
    public static final String TOOL_BUTTON_SIZE = "tool_button_size";   // %, 70~150 (100 = 가로 40dp, 아이콘 22dp)
    public static final String TOOL_CLIPBOARD = "tool_clipboard";
    public static final String TOOL_EMOJI = "tool_emoji";
    public static final String TOOL_SETTINGS = "tool_settings";
    public static final String TOOL_HIDE = "tool_hide";
    public static final String TOOL_ORDER = "tool_order";   // 도구 막대 버튼 순서와 붙는 쪽 (ToolbarButtons)
    public static final String TOOL_UNDO = "tool_undo";   // 도구 막대의 실행 취소 버튼
    public static final String TOOL_ONE_HAND = "tool_one_hand";   // 도구 막대의 한 손 모드 버튼

    /** 한 손 모드 상태: "off" | "left" | "right". 키보드에서 켜고 끄는 상태라 설정 내보내기에서는 뺀다. */
    public static final String ONE_HAND = "one_hand";
    public static final String ONE_HAND_OFF = "off", ONE_HAND_LEFT = "left", ONE_HAND_RIGHT = "right";
    /** 한 손 모드의 세 번째 상태: 떠 있는 키보드 (도구 막대의 떠 있는 키보드 버튼·기능으로 켠다). */
    public static final String ONE_HAND_FLOAT = "float";
    /** 한 손 모드 버튼을 눌러 켤 때 쓰는 쪽 (마지막으로 쓴 쪽). */
    public static final String ONE_HAND_LAST = "one_hand_last";
    public static final String ONE_HAND_WIDTH = "one_hand_width";     // 자판 폭: 화면 폭의 %, 10~90
    public static final String ONE_HAND_HEIGHT = "one_hand_height";   // 키 높이: 보통 키 높이의 %, 60~100
    public static final String ONE_HAND_LIFT = "one_hand_lift";       // 아래쪽 여백(dp), 0~208 (예전 이름: 세로 위치)
    public static final String ONE_HAND_WIDTH_LAND = "one_hand_width_land";   // 가로 모드의 자판 폭: 화면 폭의 %, 10~90
    public static final int ONE_HAND_WIDTH_LAND_DEFAULT = 50;
    /**
     * 폴더블 내부 화면의 한 손 모드 자판 폭 기본값 (%): 넓은 화면이라 세로 휴대폰의 한 손 자판과 비슷한 폭이 되게
     * (세로는 짧은 쪽도 600dp 이상, 가로는 그보다 더 넓다).
     */
    public static final int ONE_HAND_WIDTH_LARGE_PORT_DEFAULT = 40, ONE_HAND_WIDTH_LARGE_LAND_DEFAULT = 35;
    public static final int ONE_HAND_WIDTH_DEFAULT = 80, ONE_HAND_HEIGHT_DEFAULT = 90, ONE_HAND_LIFT_DEFAULT = 0;
    public static final String THEME_MODE = "theme_mode";
    public static final String ACCENT_MODE = "accent_mode";
    public static final String ACCENT_COLOR = "accent_color";
    /** 내 테마를 쓰는지 (CustomTheme). 테마의 값은 CustomTheme.PREFIX로 시작하는 이름에 있다. */
    public static final String THEME_CUSTOM = "theme_custom";
    /** 쓰고 있는 내 테마의 보관함 id (ThemeLibrary). */
    public static final String THEME_CUSTOM_ID = "theme_custom_id";
    public static final String THEME_SYSTEM = "system", THEME_LIGHT = "light", THEME_DARK = "dark";
    public static final String ACCENT_SYSTEM = "system", ACCENT_CUSTOM = "custom";
    public static final String DELETE_PRESS_MS = "delete_press_ms";       // 기능키 길게 누르기 시간 200~800 (옛 이름 그대로 저장)
    /** 실험실 '스와이프 방향 판정': 세로 움직임이 가로 움직임의 몇 %를 넘어야 아래·위로 치는지 (100~300). */
    public static final String SWIPE_DOWN_RATIO = "swipe_down_ratio", SWIPE_UP_RATIO = "swipe_up_ratio";
    /** 메인 메뉴 '그어 쓰기': 손가락을 떼지 않고 글자 키 위를 그어 단어 입력 (기본 꺼짐), 그은 자취 보이기 (기본 켜짐). */
    public static final String GLIDE_TYPING = "glide_typing", GLIDE_TRAIL = "glide_trail";
    /**
     * 그어 쓰기: 긋기 민감도 (%, 50~200, 기본 100). 밀기가 있는 방향으로 곧게 움직일 때 긋기로 볼 거리를 정한다
     * ({@link #glideDistancePct(int)}). 높을수록 짧게 그어도 긋기로 본다. 밀기가 없는 방향이거나 도중에 꺾이면 이 값과 상관없이
     * 긋기다 (keyboard.GlideStart). (뜻이 바뀌어 저장 키는 glide_sense)
     */
    public static final String GLIDE_SENSITIVITY = "glide_sense";
    public static final int GLIDE_SENSITIVITY_MIN = 50, GLIDE_SENSITIVITY_MAX = 200, GLIDE_SENSITIVITY_DEFAULT = 100;
    /** 예전 '영어 자판에서만 쓰기' 스위치. '사용할 자판'을 고르기 전에는 이 값을 따른다 (켜 두었으면 영어). */
    public static final String GLIDE_ENGLISH_ONLY = "glide_english_only";
    /** 그어 쓰기 '사용할 자판': GLIDE_BOARDS_KOREAN·ENGLISH·BOTH (기본 둘 다). 값은 드롭다운의 차례와 같다. */
    public static final String GLIDE_BOARDS = "glide_boards";
    public static final int GLIDE_BOARDS_KOREAN = 0, GLIDE_BOARDS_ENGLISH = 1, GLIDE_BOARDS_BOTH = 2;
    /** 그어 쓰기: 그은 단어 뒤에 글자를 치면 먼저 띄어 쓴다 (기본 꺼짐: 조사를 붙여 칠 수 있게). 다음 단어를 그으면 늘 띄운다. */
    public static final String GLIDE_SPACE_AFTER = "glide_space_after";
    /** 그어 쓰기: ⌫ 한 번으로 그은 단어를 통째로 지운다 (기본 켜짐). */
    public static final String GLIDE_DELETE_WORD = "glide_delete_word";
    static final String GLIDE_PREFIX = "glide_";
    /**
     * '적응형 인식 범위': 오타를 고친 기록으로 키마다 실제로 누르는 자리를 배워 글자 키의 인식 범위를 조금씩 옮긴다
     * (기본 꺼짐). 켜면 밀기 방향 판정 비율과 미는 거리도 함께 배운다 (따로 정할 값이 없다).
     */
    public static final String TOUCH_ADAPT = "touch_adapt";
    public static final int SWIPE_DOWN_RATIO_DEFAULT = 150, SWIPE_UP_RATIO_DEFAULT = 120,
            SWIPE_RATIO_MIN = 100, SWIPE_RATIO_MAX = 300;
    public static final String DELETE_HIT_SHRINK = "delete_hit_shrink";           // ⌫의 위·왼쪽 터치 인식 범위 좁히기
    public static final String DELETE_HIT_SHRINK_PCT = "delete_hit_shrink_pct";   // %, 5~50
    public static final String SPACE_HIT_SHRINK = "space_hit_shrink";             // 스페이스바의 위쪽 터치 인식 범위 좁히기
    public static final String SPACE_HIT_SHRINK_PCT = "space_hit_shrink_pct";     // %, 5~50
    public static final String SHIFT_HIT_SHRINK = "shift_hit_shrink";             // Shift(Fn)의 위·오른쪽·아래 터치 인식 범위 좁히기
    public static final String SHIFT_HIT_SHRINK_PCT = "shift_hit_shrink_pct";     // %, 5~50
    /** 하단 기능키(BottomKeys ID, 스페이스바 제외)마다 위쪽 터치 인식 범위 좁히기: hit_shrink_<ID>, 줄이는 정도(%) hit_shrink_pct_<ID>. */
    public static final String HIT_SHRINK_PREFIX = "hit_shrink_";
    public static final String SETUP_DONE = "setup_done";   // 시작하기를 한 번 마쳤는지 (그전까지 설정 메뉴를 막는다)
    public static final String ONBOARDING_DONE = "onboarding_done";   // 첫 시작 가이드를 끝까지 봤는지
    public static final String LAST_VERSION_CODE = "last_version_code";   // 마지막으로 앱을 연 버전 (versionCode, long). '업데이트 완료' 창
    public static final String DAILY_UPDATE_CHECK = "daily_update_check";   // 하루에 한 번 앱을 처음 열 때 업데이트 확인 (온라인 판, '이미 최신 버전입니다' 창의 체크 상자)
    public static final String LAST_UPDATE_CHECK_DAY = "last_update_check_day";   // 마지막으로 하루 한 번 업데이트를 확인한 날 (LocalDate.toEpochDay, long)
    public static final String EMOJI_SUGGEST = "emoji_suggest";           // 이모지 창을 열 때 입력한 글에 맞는 이모지 추천
    public static final String SUGGEST_WORDS = "suggest_words";           // 입력 중인 단어에 맞는 추천 단어
    public static final String SUGGEST_FULL_BAR = "suggest_full_bar";     // 추천이 뜨는 동안 도구 막대 전체를 추천에 쓴다
    public static final String AUTO_CORRECT = "auto_correct";             // 스페이스를 누를 때 오타를 고침
    public static final String SUGGEST_SPACE = "suggest_space";           // 추천 단어를 누르면 뒤에 공백을 붙인다 (한글·영어 모두)
    public static final String PREDICT_NEXT = "predict_next";             // 띄어 쓴 뒤 다음에 올 단어를 추천 (한글)
    public static final String LEARN_WORDS = "learn_words";               // 입력한 단어를 기억해 추천에 쓴다
    public static final String CONFIRM_LEARNED_DELETE = "confirm_learned_delete";   // 학습한 단어를 지울 때 묻기
    public static final String RECENT_EMOJI = "recent_emoji";
    public static final String PINNED_EMOJI = "pinned_emoji";   // 최근 이모지 맨 앞에 고정한 이모지

    private final SharedPreferences sp;
    /** 한 손 모드용 보기: 자·모음 균형 배열을 끈 것으로 본다 (가운데 빈틈 없이 한쪽으로 모은다). */
    private final boolean oneHandView;
    /** 이 보기가 읽는 프로필 (PROFILE_*). 세로 모드가 아니면 그 프로필의 분리 키보드·키 폭·위치·크기 값을 읽는다. */
    private final String profile;
    /** 설정 화면에서 프로필 값을 고칠 때 쓰는 보기: 그 프로필의 분리 키보드가 켜진 것으로 본다. */
    private final boolean profileEdit;

    /** 앱의 파일 폴더 (앱 안에서 하나뿐이라 함께 쓴다). 한자 팩이 있는지 볼 때 쓴다. */
    private static volatile File filesDir;

    public Prefs(Context context) {
        this(new SafePrefs(context.getSharedPreferences(FILE, Context.MODE_PRIVATE)), false, PROFILE_PORTRAIT, false);
        filesDir = context.getFilesDir();
        LegacySwipeSettings.migrateIfNeeded(this);   // 예전 밀기 규칙 스위치를 키마다 정한 값으로 한 번 옮긴다 (프로필 나누기도 함께)
        migrateLabDubeolsik();
        migrateVibrateOff();
        migrateSwipeHint();
        migrateHintsPerLayout();
        migrateFloatPerScreen();
    }

    /**
     * '상태를 방향마다 기억'은 이제 모든 사용자에게 켜져 있다. 끈 채로 떠 있는 키보드를 쓰던 사용자는 한 손 모드 상태(ONE_HAND)에
     * 떠 있음이 적혀 있으므로, 모든 화면에서 떠 있게 옮겨 업데이트 뒤에도 키보드가 그대로 떠 있게 한다. 예전 스위치 값은 지운다.
     * 함께 쓰던 크기(dp)와 자리는 그대로 두고, 화면마다 정하기 전에는 그 값을 따른다.
     */
    void migrateFloatPerScreen() {
        boolean floating = ONE_HAND_FLOAT.equals(sp.getString(ONE_HAND, null));
        if (!floating && !sp.contains(FLOAT_PER_SCREEN) && !sp.contains(FLOAT_KEYBOARD)) return;
        SharedPreferences.Editor e = sp.edit().remove(FLOAT_PER_SCREEN).remove(FLOAT_KEYBOARD);
        if (floating) {
            for (String screen : FLOAT_SCREENS) e.putBoolean(FLOAT_ON_PREFIX + screen, true);
            e.putString(ONE_HAND, ONE_HAND_OFF);
        }
        e.apply();
    }

    /** 잠시 쓰였던 표시: 이 표시를 남긴 빌드는 기존 사용자의 밀기 힌트를 꺼 두었다 (migrateSwipeHint가 되돌린다). */
    static final String SWIPE_HINT_DEFAULT_DONE = "swipe_hint_default_v1";

    /**
     * 밀기 힌트는 모든 사용자에게 기본으로 켜져 있다. 한때 기존 사용자의 밀기 힌트를 꺼 두던 빌드가 있었으므로,
     * 그 빌드가 남긴 표시가 있으면 적어 둔 값을 지워 기본값(켜짐)을 따르게 한다 (한 번만).
     */
    void migrateSwipeHint() {
        if (!sp.contains(SWIPE_HINT_DEFAULT_DONE)) return;
        sp.edit().remove(SWIPE_HINT_DEFAULT_DONE).remove(SWIPE_HINT).apply();
    }

    /**
     * 길게 누르기·밀기 힌트 표시는 한글·영어·기호 자판이 따로 정한다. 예전에 함께 쓰던 값이 있으면 아직 따로 정하지 않은 자판에
     * 그 값을 적고 예전 값은 지운다 (가져온 예전 설정도 다음에 Prefs를 만들 때 옮긴다).
     */
    void migrateHintsPerLayout() {
        boolean popup = sp.contains(POPUP_HINT_HIDDEN), swipe = sp.contains(SWIPE_HINT);
        if (!popup && !swipe) return;
        SharedPreferences.Editor e = sp.edit();
        for (int l = 0; l < HINT_LAYOUT_SUFFIX.length; l++) {
            if (popup && !sp.contains(popupHintHiddenKey(l))) e.putBoolean(popupHintHiddenKey(l), sp.getBoolean(POPUP_HINT_HIDDEN, false));
            if (swipe && !sp.contains(swipeHintKey(l))) e.putBoolean(swipeHintKey(l), sp.getBoolean(SWIPE_HINT, true));
        }
        e.remove(POPUP_HINT_HIDDEN).remove(SWIPE_HINT).apply();
    }

    /** 폴더블 내부 화면 세로·가로를 나누고, 한 손 모드가 가로 모드 값을 따르지 않게 바꾼 것을 옮겼다는 표시. */
    static final String PROFILE_SIDES_DONE = "profile_sides_v1";

    /**
     * 업데이트 전과 같은 모습을 지키려고 한 번 옮긴다 ({@link LegacySwipeSettings#migrateIfNeeded}가 부르므로 예전 버전에서 내보낸
     * 설정을 가져온 뒤에도 다시 돈다).
     * <ul>
     *   <li>폴더블 내부 화면 세로·가로가 함께 쓰던 분리 키보드 켜기·스페이스바 잇기·하단 기능키 폭(세로 쪽 키 이름)을 이제 따로 쓴다:
     *       함께 쓰던 값을 가로 쪽 키에도 적어 둔다 (가로 쪽 값이 이미 있으면 그대로).</li>
     *   <li>상세 배열(자·모음 균형 배열 켜기, 영어 자판도 균형 배열, 균형 배열의 묶음 폭·위치, 분리 키보드의 좌·우 균형 배열)을
     *       이제 키보드마다 따로 쓴다: 함께 쓰던 세로 모드 값을 가로 모드·폴더블 내부 화면 세로·가로에도 적어 둔다.</li>
     *   <li>영어·기호 자판의 상세 배열을 한글 자판과 따로 쓴다 (기본은 한글 자판 따라가기): 따라가기로는 예전 모습과 달라질 때만
     *       '사용 안 함'을 적어 둔다.</li>
     *   <li>한 손 모드: 폴더블 내부 화면 가로는 이제 정하기 전에 가로 모드 값을 따르지 않는다. 가로 모드에서 정해 둔 값이 있으면
     *       폴더블 내부 화면 가로에도 적어 둔다. 폴더블 내부 화면 세로의 자판 폭도 세로 모드 값 대신 기본값(40%)을 쓰므로,
     *       세로 모드에서 정해 둔 자판 폭이 있으면 적어 둔다.</li>
     * </ul>
     */
    void migrateProfileSides() {
        if (sp.getBoolean(PROFILE_SIDES_DONE, false)) return;
        java.util.Map<String, ?> all = sp.getAll();   // 아래에서 중간에 한 번 저장한 뒤 다시 읽는다
        SharedPreferences.Editor e = sp.edit();
        String[][] pairs = {
                {LARGE_PREFIX + "split_port", LARGE_PREFIX + "split_land"},   // 켜기와 예전에 배열마다 저장하던 켜기(+ "_" + 배열)
                {LARGE_PREFIX + SPLIT_SPACE_JOIN + "_port", LARGE_PREFIX + SPLIT_SPACE_JOIN + "_land"},
                {LARGE_PREFIX + SPLIT_FN_WIDTH + "_port", LARGE_PREFIX + SPLIT_FN_WIDTH + "_land"}};
        for (java.util.Map.Entry<String, ?> en : all.entrySet()) {
            String k = en.getKey();
            for (String[] pair : pairs) {
                boolean exact = k.equals(pair[0]);
                boolean perLayout = pair[0].equals(LARGE_PREFIX + "split_port") && k.startsWith(pair[0] + "_");
                if (!exact && !perLayout) continue;
                String to = pair[1] + k.substring(pair[0].length());
                if (all.containsKey(to)) continue;
                Object v = en.getValue();
                if (v instanceof Boolean) e.putBoolean(to, (Boolean) v);
                else if (v instanceof Integer) e.putInt(to, (Integer) v);
            }
        }
        // 상세 배열: 예전에는 모든 키보드가 세로 모드의 자·모음 균형 배열 켜기·영어 자판도 균형 배열·균형 배열의 묶음 폭·위치와
        // 분리 키보드의 좌·우 균형 배열을 함께 썼다. 이제 키보드마다 따로 쓰므로 세로 모드 값을 다른 키보드에도 적어 둔다.
        java.util.Map<String, Object> shared = new java.util.LinkedHashMap<>();   // 세로 모드 키 이름(앞말 없이) → 값
        String reach = PORTRAIT_PREFIX + SPLIT_REACH_COLUMN;
        for (java.util.Map.Entry<String, ?> en : all.entrySet()) {
            String k = en.getKey();
            if (k.equals(BALANCED_LAYOUT) || k.startsWith(BALANCED_LAYOUT + "_") || k.equals(ENGLISH_BALANCED)) shared.put(k, en.getValue());
            else if (k.equals(reach) || k.startsWith(reach + "_")) shared.put(SPLIT_REACH_COLUMN + k.substring(reach.length()), en.getValue());
        }
        for (String layout : new String[]{KOREAN_LAYOUT_DUBEOLSIK, KOREAN_LAYOUT_8, KOREAN_LAYOUT_D7}) {
            for (String base : new String[]{BALANCED_VOWEL_WIDTH, BALANCED_VOWEL_EDGE, BALANCED_VOWEL_POS, BALANCED_CONSONANT_WIDTH,
                    BALANCED_CONSONANT_EDGE, BALANCED_CONSONANT_POS, BALANCED_BOUNDARY}) {
                String pk = base + "_" + layout;
                Object v = all.get(pk);
                // 배열별로 나누기 전의 값(8열 단모음만 이어 쓰던 폭·예전 가로 위치)
                boolean legacy = KOREAN_LAYOUT_8.equals(layout) && (base.equals(BALANCED_VOWEL_WIDTH) || base.equals(BALANCED_CONSONANT_WIDTH)
                        || base.equals(BALANCED_VOWEL_POS) || base.equals(BALANCED_CONSONANT_POS));
                if (v == null && legacy) v = all.get(base);
                if (v != null) shared.put(pk, v);
            }
        }
        for (String profile : new String[]{PROFILE_LANDSCAPE, PROFILE_LARGE_PORTRAIT, PROFILE_LARGE_LANDSCAPE}) {
            for (java.util.Map.Entry<String, Object> en : shared.entrySet()) {
                String to = ownTagOf(profile) + "_" + en.getKey();
                if (all.containsKey(to)) continue;
                Object v = en.getValue();
                if (v instanceof Boolean) e.putBoolean(to, (Boolean) v);
                else if (v instanceof Integer) e.putInt(to, (Integer) v);
            }
        }
        // 영어·기호 자판의 상세 배열: 기본은 '한글 자판 따라가기'다. 예전에는 분리 키보드를 켜면 영어·기호 자판도 함께 나뉘었고(따라가기와 같다),
        // 영어 자판은 '영어 자판도 균형 배열'을 켜고 두벌식에서 한글 자판이 균형 배열일 때만 나뉘었다. 기호 자판은 균형 배열이 없었다.
        // 따라가기로는 예전 모습과 달라지는 경우(한글 자판만 균형 배열)에 '사용 안 함'을 적어 둔다 (위에서 키보드마다 옮겨 적은 값을 보고 정한다).
        e.apply();
        all = sp.getAll();
        e = sp.edit();
        for (String profile : new String[]{PROFILE_PORTRAIT, PROFILE_LANDSCAPE, PROFILE_LARGE_PORTRAIT, PROFILE_LARGE_LANDSCAPE}) {
            Prefs ko = new Prefs(sp, false, profile, false);
            if (ko.profileSplit() || !ko.balancedLayoutSetting()) continue;   // 따라가기가 예전과 같다
            boolean englishWas = sp.getBoolean(ko.englishBalancedKey(), false) && ko.koreanDubeolsik();
            if (!englishWas && !all.containsKey(ko.detailKeyOf(BOARD_ENGLISH))) e.putInt(ko.detailKeyOf(BOARD_ENGLISH), DETAIL_NONE);
            if (!all.containsKey(ko.detailKeyOf(BOARD_SYMBOLS))) e.putInt(ko.detailKeyOf(BOARD_SYMBOLS), DETAIL_NONE);
        }
        // 한 손 모드: 예전에는 폴더블 내부 화면 가로가 정하기 전에 가로 모드 값을 따랐다. 가로 모드에서 정해 둔 값이 있으면
        // 폴더블 내부 화면 가로에도 적어 두어 예전 모습을 지킨다 (정하지 않은 값은 새 규칙: 세로 모드 값, 자판 폭은 35%).
        Prefs largeLand = new Prefs(sp, false, PROFILE_LARGE_LANDSCAPE, false);
        for (String base : new String[]{ONE_HAND_WIDTH, ONE_HAND_HEIGHT, ONE_HAND_LIFT}) {
            String landKey = base + LANDSCAPE_SUFFIX, largeKey = largeLand.oneHandKey(base);
            Object v = all.get(landKey);
            if (v instanceof Integer && !all.containsKey(largeKey)) e.putInt(largeKey, (Integer) v);
        }
        // 자판 폭: 예전에는 폴더블 내부 화면 세로가 세로 모드 값을 따랐다 (이제 기본값 40%). 세로 모드에서 정해 두었으면 적어 둔다.
        String largePortWidth = new Prefs(sp, false, PROFILE_LARGE_PORTRAIT, false).oneHandKey(ONE_HAND_WIDTH);
        Object portWidth = all.get(ONE_HAND_WIDTH);
        if (portWidth instanceof Integer && !all.containsKey(largePortWidth)) e.putInt(largePortWidth, (Integer) portWidth);
        e.putBoolean(PROFILE_SIDES_DONE, true).apply();
    }

    /**
     * 예전에는 키 진동을 끄면 밀기·길게 누르기 진동과 반복 입력 진동도 함께 꺼졌다. 이제 따로 켜고 끄므로,
     * 키 진동을 꺼 둔 사용자는 둘 다 꺼 둔 것으로 한 번 옮긴다 (반복 입력 진동 값이 아직 없을 때만).
     */
    private void migrateVibrateOff() {
        if (sp.contains(VIBRATE_REPEAT_ON) || sp.getBoolean(VIBRATE, true)) return;
        sp.edit().putBoolean(VIBRATE_REPEAT_ON, false).putBoolean(VIBRATE_GESTURE_ON, false).apply();
    }

    /** 예전 실험실 '두벌식 자판' 스위치를 한글 배열 값으로 옮긴다: 켜 두었으면 배열을 두벌식으로 하고, 스위치는 지운다. */
    public void migrateLabDubeolsik() {
        if (!sp.contains(LAB_DUBEOLSIK)) return;
        SharedPreferences.Editor e = sp.edit();
        if (sp.getBoolean(LAB_DUBEOLSIK, false)) e.putString(KOREAN_LAYOUT, KOREAN_LAYOUT_DUBEOLSIK);
        e.remove(LAB_DUBEOLSIK).apply();
    }

    /** 고른 한글 배열 값 (KOREAN_LAYOUT_*). 예전 실험실 두벌식 스위치가 아직 남아 켜져 있으면 두벌식. */
    private String koreanLayoutValue() {
        if (sp.getBoolean(LAB_DUBEOLSIK, false)) return KOREAN_LAYOUT_DUBEOLSIK;
        return sp.getString(KOREAN_LAYOUT, null);
    }

    /** 한글 배열을 고른다 (KOREAN_LAYOUT_*). 예전 실험실 두벌식 스위치가 남아 있으면 함께 지운다. */
    public void setKoreanLayout(String layout) {
        sp.edit().putString(KOREAN_LAYOUT, layout).remove(LAB_DUBEOLSIK).apply();
    }

    private Prefs(SharedPreferences sp, boolean oneHandView, String profile, boolean profileEdit) {
        this(sp, oneHandView, profile, profileEdit, BOARD_KOREAN);
    }

    private Prefs(SharedPreferences sp, boolean oneHandView, String profile, boolean profileEdit, int board) {
        this.sp = sp;
        this.oneHandView = oneHandView;
        this.profile = profile;
        this.profileEdit = profileEdit;
        this.board = board;
    }

    /**
     * 이 보기가 상세 배열(자·모음 균형 배열·분리 키보드 켜기, 묶음 폭·위치)을 읽는 자판 (BOARD_*). 한글·영어·기호 자판이 따로 정한다
     * (키보드마다도 따로). 그 밖의 값은 같다.
     */
    private final int board;

    /**
     * 자판 b(BOARD_*)의 상세 배열을 읽는 보기. 영어·기호 자판이 '한글 자판 따라가기'(DETAIL_FOLLOW)면 한글 자판의 보기다
     * (상세 배열의 종류와 묶음 폭·가로 위치를 모두 한글 자판의 것으로 쓴다).
     */
    public Prefs boardView(int b) {
        if (b != BOARD_KOREAN && detailModeOf(b) == DETAIL_FOLLOW) b = BOARD_KOREAN;
        return board == b ? this : new Prefs(sp, oneHandView, profile, profileEdit, b);
    }

    /** 영어 자판의 상세 배열을 읽는 보기 (한글 자판 따라가기면 한글 자판의 보기). */
    public Prefs englishView() { return boardView(BOARD_ENGLISH); }

    /** 기호 자판의 상세 배열을 읽는 보기 (한글 자판 따라가기면 한글 자판의 보기). */
    public Prefs symbolsView() { return boardView(BOARD_SYMBOLS); }

    /** 한글 자판의 상세 배열을 읽는 보기. */
    public Prefs koreanView() { return boardView(BOARD_KOREAN); }

    /** 이 보기가 상세 배열을 읽는 자판 (BOARD_*). 따라가기인 영어·기호 자판의 보기는 BOARD_KOREAN이다. */
    public int board() { return board; }

    /** 영어·기호 자판의 상세 배열 키 (이 키보드의 것). */
    public String detailKeyOf(int b) { return ownKey(b == BOARD_ENGLISH ? ENGLISH_DETAIL : SYMBOLS_DETAIL); }

    /**
     * 이 키보드에서 자판 b의 상세 배열 (DETAIL_*). 영어·기호 자판은 정하기 전에는 DETAIL_FOLLOW, 한글 자판은
     * 분리 키보드·자·모음 균형 배열 설정에서 읽는다.
     */
    public int detailModeOf(int b) {
        if (b == BOARD_KOREAN) {
            Prefs ko = board == BOARD_KOREAN ? this : new Prefs(sp, oneHandView, profile, profileEdit, BOARD_KOREAN);
            return ko.profileSplit() ? DETAIL_SPLIT : ko.balancedLayoutSetting() ? DETAIL_BALANCED : DETAIL_NONE;
        }
        int v = sp.getInt(detailKeyOf(b), DETAIL_FOLLOW);
        return v >= DETAIL_FOLLOW && v <= DETAIL_SPLIT ? v : DETAIL_FOLLOW;
    }

    /** 이 키보드에서 자판 b의 상세 배열을 mode(DETAIL_*)로 정한다. 한글 자판에는 DETAIL_FOLLOW가 없다. */
    public void setDetailMode(int b, int mode) {
        SharedPreferences.Editor e = sp.edit();
        if (b == BOARD_KOREAN) {
            Prefs ko = board == BOARD_KOREAN ? this : new Prefs(sp, oneHandView, profile, profileEdit, BOARD_KOREAN);
            e.putBoolean(ko.splitKey(), mode == DETAIL_SPLIT);
            if (mode != DETAIL_SPLIT) e.putBoolean(ko.balancedLayoutKey(), mode == DETAIL_BALANCED);
        } else {
            e.putInt(detailKeyOf(b), mode);
        }
        e.apply();
    }

    /** 이 프로필(PROFILE_*)의 키 폭·위치·크기를 읽는 설정 보기. 값은 같다. */
    public Prefs profileView(String profile) {
        return this.profile.equals(profile) && !profileEdit ? this : new Prefs(sp, oneHandView, profile, false, board);
    }

    /** 설정 화면에서 이 프로필의 값(분리 키보드의 키 폭·위치, 키보드 높이·글자 크기)을 고치고 미리보는 설정 보기. */
    public Prefs profileEditView(String profile) {
        return profileEdit && this.profile.equals(profile) ? this : new Prefs(sp, false, profile, true, board);
    }

    /** 이 보기의 프로필. */
    public String profile() { return profile; }

    /**
     * 한 손 모드의 자판을 만들 때 쓰는 설정 보기. 값은 같고, 자·모음 균형 배열만 꺼진 것으로 본다
     * (설정 화면의 균형 배열 스위치는 그대로다).
     */
    public Prefs oneHandView() {
        return oneHandView ? this : new Prefs(sp, true, profile, profileEdit, board);
    }

    /** 저장된 한 손 모드 상태 (ONE_HAND_OFF·LEFT·RIGHT·FLOAT). 화면에서 실제로 쓰는 상태는 {@link #oneHand(String)}. */
    public String oneHand() {
        String v = sp.getString(ONE_HAND, ONE_HAND_OFF);
        return ONE_HAND_LEFT.equals(v) || ONE_HAND_RIGHT.equals(v) || ONE_HAND_FLOAT.equals(v) ? v : ONE_HAND_OFF;
    }

    /**
     * 이 화면({@link #floatScreen})에서 쓰는 한 손 모드 상태. 떠 있는 키보드인지는 화면마다 따로 기억한 값을 따르고,
     * 그 화면에서 꺼져 있으면 저장된 한 손 모드(왼쪽·오른쪽·끔)를 쓴다.
     */
    public String oneHand(String screen) {
        if (sp.getBoolean(FLOAT_ON_PREFIX + screen, false)) return ONE_HAND_FLOAT;
        String v = oneHand();
        return ONE_HAND_FLOAT.equals(v) ? ONE_HAND_OFF : v;
    }

    /** 이 화면의 한 손 모드 상태를 바꾼다. 떠 있는 키보드인지는 이 화면에만 저장한다. */
    public void setOneHand(String screen, String side) {
        SharedPreferences.Editor e = sp.edit().putBoolean(FLOAT_ON_PREFIX + screen, ONE_HAND_FLOAT.equals(side));
        if (!ONE_HAND_FLOAT.equals(side)) {
            e.putString(ONE_HAND, side);
            if (!ONE_HAND_OFF.equals(side)) e.putString(ONE_HAND_LAST, side);
        }
        e.apply();
    }

    /** 정보 '인터넷 연결 권한' (온라인 판). */
    public boolean internet() { return sp.getBoolean(INTERNET, true); }

    /** 정보 › 메모리 사용량의 '기록 켜기'. */
    public boolean memoryLog() { return sp.getBoolean(MEMORY_LOG, false); }

    /**
     * 떠 있는 키보드 상태를 기억하는 화면: 세로·가로와, 화면의 짧은 쪽 폭이 '폴더블 내부 화면 판정 기준' 이상이면 내부 화면.
     * '폴더블 내부 화면 별도 키보드'를 켜지 않아도 폴더블의 내부·외부 화면을 나눈다.
     */
    public String floatScreen(Context c) {
        android.content.res.Configuration cfg = c.getResources().getConfiguration();
        boolean land = cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        boolean large = cfg.smallestScreenWidthDp >= largeScreenDp();
        return (large ? "large_" : "") + (land ? "land" : "port");
    }

    // 떠 있는 키보드의 자리(가로 비율·띄운 높이)와 크기(자판 폭·키 높이). 화면({@link #floatScreen})마다 따로(이름 뒤에 _ + 화면) 둔다.
    // 화면마다 정하기 전에는 예전에 모든 화면이 함께 쓰던 값(이름 그대로)을 따른다.

    private static String floatKey(String base, String screen) {
        return base + "_" + screen;
    }

    /** 이 화면에서 쓸 값: 화면마다 따로 정한 값, 없으면 함께 쓰는 값, 그것도 없으면 def. */
    private int floatValue(String base, String screen, int def) {
        String key = floatKey(base, screen);
        return sp.contains(key) ? sp.getInt(key, def) : sp.getInt(base, def);
    }

    /** 떠 있는 키보드 가로 자리 (‰). */
    public int floatX(String screen) { return clamp(floatValue(FLOAT_POS_X, screen, FLOAT_POS_X_DEFAULT), 0, 1000); }

    /** 떠 있는 키보드 띄운 높이 (dp). */
    public int floatLiftDp(String screen) {
        return clamp(floatValue(FLOAT_POS_LIFT, screen, FLOAT_POS_LIFT_DEFAULT), 0, FLOAT_POS_LIFT_MAX);
    }

    /** 떠 있는 키보드 자판 폭 (%). 손잡이 오른쪽 모서리로 정하기 전에는 이 프로필의 한 손 모드 자판 폭. */
    public int floatWidth(String screen) {
        return clamp(floatValue(FLOAT_POS_WIDTH, screen, oneHandWidthForProfile()), FLOAT_WIDTH_MIN, FLOAT_WIDTH_MAX);
    }

    /** 떠 있는 키보드 키 높이 (%). 정하기 전에는 이 프로필의 한 손 모드 키 높이. */
    public int floatHeight(String screen) {
        return clamp(floatValue(FLOAT_POS_HEIGHT, screen, oneHandHeightForProfile()), FLOAT_HEIGHT_MIN, FLOAT_HEIGHT_MAX);
    }

    /** 떠 있는 키보드 크기와 자리를 한 번에 저장한다 (크기를 바꾸면 자리도 함께 바뀐다). */
    public void setFloatGeometry(String screen, int widthPct, int heightPct, int xPermille, int liftDp) {
        sp.edit().putInt(floatKey(FLOAT_POS_WIDTH, screen), clamp(widthPct, FLOAT_WIDTH_MIN, FLOAT_WIDTH_MAX))
                .putInt(floatKey(FLOAT_POS_HEIGHT, screen), clamp(heightPct, FLOAT_HEIGHT_MIN, FLOAT_HEIGHT_MAX))
                .putInt(floatKey(FLOAT_POS_X, screen), clamp(xPermille, 0, 1000))
                .putInt(floatKey(FLOAT_POS_LIFT, screen), clamp(liftDp, 0, FLOAT_POS_LIFT_MAX)).apply();
    }

    /** 이 화면에서 떠 있는 키보드 크기를 정했는지. 정하기 전에는 예전에 함께 쓰던 크기(dp)를 따른다. */
    public boolean floatSizeSet(String screen) {
        return sp.contains(floatKey(FLOAT_POS_WIDTH, screen)) || sp.contains(floatKey(FLOAT_POS_HEIGHT, screen));
    }

    /** 예전에 모든 화면이 함께 쓰던 자판 폭 (dp). 정하지 않았으면 -1. */
    public int floatWidthDp() { return sp.getInt(FLOAT_WIDTH_DP, -1); }

    /** 예전에 모든 화면이 함께 쓰던 키 한 줄 높이 (dp). 정하지 않았으면 -1. */
    public int floatRowDp() { return sp.getInt(FLOAT_ROW_DP, -1); }

    /** 떠 있는 키보드 자리를 저장한다. */
    public void setFloatPos(String screen, int xPermille, int liftDp) {
        sp.edit().putInt(floatKey(FLOAT_POS_X, screen), clamp(xPermille, 0, 1000))
                .putInt(floatKey(FLOAT_POS_LIFT, screen), clamp(liftDp, 0, FLOAT_POS_LIFT_MAX)).apply();
    }

    /** 버튼으로 켤 때 쓰는 쪽. 처음에는 오른쪽. */
    public String oneHandLast() {
        return ONE_HAND_LEFT.equals(sp.getString(ONE_HAND_LAST, ONE_HAND_RIGHT)) ? ONE_HAND_LEFT : ONE_HAND_RIGHT;
    }

    /** 한 손 모드를 켜거나(left·right) 끈다(off). 켜면 그 쪽을 다음에 버튼으로 켤 쪽으로 기억한다. */
    public void setOneHand(String side) {
        SharedPreferences.Editor e = sp.edit().putString(ONE_HAND, side);
        if (ONE_HAND_LEFT.equals(side) || ONE_HAND_RIGHT.equals(side)) e.putString(ONE_HAND_LAST, side);
        e.apply();
    }

    // 한 손 모드의 자판 폭·키 높이·아래쪽 여백: 이 보기의 프로필(세로 모드·가로 모드·폴더블 내부 화면 세로·가로)마다 따로 정한다.
    // 세로 모드는 예전 키를, 가로 모드는 이름 뒤에 _land를, 폴더블 내부 화면은 large_ + 이름 + _port·_land를 쓴다.
    // 정하기 전에는 세로 모드의 값을 따른다. 자판 폭만은 가로 모드(기본값 50%)와 폴더블 내부 화면 세로·가로(기본값 40%·35%)가 따로 기본값을 쓴다:
    // 화면 폭에 대한 비율이라 아주 넓은 화면에서 세로 모드 값(80%)을 따르면 자판이 너무 넓다.
    // (예전에는 폴더블 내부 화면 가로가 가로 모드 값을 따랐다: 가로 모드는 높이가 낮아 줄여 둔 값이라 따르지 않게 바꾸었다.
    //  가로 모드에서 정해 둔 값은 migrateProfileSides가 폴더블 내부 화면 가로에 한 번 옮겨 적는다.)

    /** 한 손 모드 자판 폭의 범위 (%): 화면이 큰 기기에서도 좁게 쓸 수 있게 모든 키보드가 10%까지 줄일 수 있다 (예전에는 세로 60, 가로 30). */
    public static final int ONE_HAND_WIDTH_MIN = 10, ONE_HAND_WIDTH_MAX = 90;
    /** 한 손 모드 아래쪽 여백의 최댓값 (dp): 예전 세로 위치(최대 160)에 예전 키보드 아래쪽 여백(최대 48)을 더해 옮겨 받는다. */
    public static final int ONE_HAND_HEIGHT_MIN = 60, ONE_HAND_HEIGHT_MAX = 100, ONE_HAND_LIFT_MAX = 160 + 48;

    /** 이 프로필의 한 손 모드 값(base: ONE_HAND_WIDTH·ONE_HAND_HEIGHT·ONE_HAND_LIFT) 저장 키. */
    private String oneHandKey(String base) {
        if (portrait()) return base;
        return large() ? LARGE_PREFIX + base + "_" + largeSide() : base + LANDSCAPE_SUFFIX;
    }

    /**
     * 이 프로필의 한 손 모드 값. 정하기 전에는 세로 모드 값을 따르되, ownDef가 0 이상이면 세로 모드가 아닌 프로필은 그 기본값을 쓴다
     * (자판 폭: 가로 모드는 landDef, 폴더블 내부 화면 세로는 largePortDef, 폴더블 내부 화면 가로는 largeLandDef).
     */
    private int oneHandValue(String base, int def, int landDef, int largePortDef, int largeLandDef, int min, int max) {
        int fallback = sp.getInt(base, def);
        if (PROFILE_LANDSCAPE.equals(profile) && landDef >= 0) fallback = landDef;
        else if (PROFILE_LARGE_PORTRAIT.equals(profile) && largePortDef >= 0) fallback = largePortDef;
        else if (PROFILE_LARGE_LANDSCAPE.equals(profile) && largeLandDef >= 0) fallback = largeLandDef;
        return clamp(sp.getInt(oneHandKey(base), fallback), min, max);
    }

    public String oneHandWidthKey() { return oneHandKey(ONE_HAND_WIDTH); }
    public String oneHandHeightKey() { return oneHandKey(ONE_HAND_HEIGHT); }
    public String oneHandBottomKey() { return oneHandKey(ONE_HAND_LIFT); }

    /** 한 손 모드 자판 폭 최솟값 (%): 모든 키보드가 10. */
    public int oneHandWidthMin() { return ONE_HAND_WIDTH_MIN; }

    /** 이 프로필의 한 손 모드 자판 폭 (화면 폭의 %). */
    public int oneHandWidthForProfile() {
        return oneHandValue(ONE_HAND_WIDTH, ONE_HAND_WIDTH_DEFAULT, ONE_HAND_WIDTH_LAND_DEFAULT, ONE_HAND_WIDTH_LARGE_PORT_DEFAULT,
                ONE_HAND_WIDTH_LARGE_LAND_DEFAULT,
                oneHandWidthMin(), ONE_HAND_WIDTH_MAX);
    }

    /** 이 프로필의 한 손 모드 키 높이 (보통 키 높이의 %). */
    public int oneHandHeightForProfile() {
        return oneHandValue(ONE_HAND_HEIGHT, ONE_HAND_HEIGHT_DEFAULT, -1, -1, -1, ONE_HAND_HEIGHT_MIN, ONE_HAND_HEIGHT_MAX);
    }

    /** 이 프로필의 한 손 모드 아래쪽 여백 (dp). 한 손 모드에서는 키보드 전체의 상하좌우 여백 대신 이 값만 쓴다. */
    public int oneHandBottomForProfile() {
        return oneHandValue(ONE_HAND_LIFT, ONE_HAND_LIFT_DEFAULT, -1, -1, -1, 0, ONE_HAND_LIFT_MAX);
    }

    /** 글자 키를 밀 때 아래로 치는 데 필요한 (세로 ÷ 가로) 비율. */
    public float swipeDownRatio() {
        return clamp(sp.getInt(SWIPE_DOWN_RATIO, SWIPE_DOWN_RATIO_DEFAULT), SWIPE_RATIO_MIN, SWIPE_RATIO_MAX) / 100f;
    }
    /** 위로 치는 데 필요한 같은 비율. */
    public float swipeUpRatio() {
        return clamp(sp.getInt(SWIPE_UP_RATIO, SWIPE_UP_RATIO_DEFAULT), SWIPE_RATIO_MIN, SWIPE_RATIO_MAX) / 100f;
    }
    public int swipeDownRatioPct() { return Math.round(swipeDownRatio() * 100); }
    /** '적응형 인식 범위'. */
    public boolean touchAdapt() { return sp.getBoolean(TOUCH_ADAPT, false); }
    /** 메인 메뉴 '그어 쓰기'. */
    public boolean glideTyping() { return sp.getBoolean(GLIDE_TYPING, false); }
    public boolean glideTrail() { return sp.getBoolean(GLIDE_TRAIL, true); }
    public int glideSensitivity() {
        return clamp(sp.getInt(GLIDE_SENSITIVITY, GLIDE_SENSITIVITY_DEFAULT), GLIDE_SENSITIVITY_MIN, GLIDE_SENSITIVITY_MAX);
    }

    /** 긋기로 볼 거리 (글자 키 한 칸의 %). glideDistancePct(긋기 민감도)를 보라. */
    public int glideDistancePct() { return glideDistancePct(glideSensitivity()); }

    /**
     * 긋기 민감도(%)를 긋기로 볼 거리(글자 키 한 칸의 %)로 바꾼다. 높을수록 짧게 그어도 긋기로 본다:
     * 50% = 키 세 칸, 100% = 두 칸(기본), 150% = 한 칸, 200% = 반 칸 (150% 위로는 기울기를 반으로 줄인다).
     */
    public static int glideDistancePct(int sensitivity) {
        return sensitivity <= 150 ? 400 - 2 * sensitivity : 100 - (sensitivity - 150);
    }
    public boolean glideSpaceAfter() { return sp.getBoolean(GLIDE_SPACE_AFTER, false); }
    public boolean glideDeleteWord() { return sp.getBoolean(GLIDE_DELETE_WORD, true); }
    /** 그어 쓰기 '사용할 자판' (GLIDE_BOARDS_*). 고르기 전에는 예전 '영어 자판에서만 쓰기' 스위치를 따른다. */
    public int glideBoards() {
        if (!sp.contains(GLIDE_BOARDS)) return sp.getBoolean(GLIDE_ENGLISH_ONLY, false) ? GLIDE_BOARDS_ENGLISH : GLIDE_BOARDS_BOTH;
        int v = sp.getInt(GLIDE_BOARDS, GLIDE_BOARDS_BOTH);
        return v == GLIDE_BOARDS_KOREAN || v == GLIDE_BOARDS_ENGLISH ? v : GLIDE_BOARDS_BOTH;
    }

    /** 그어 쓰기 '사용할 자판'을 고른다. 예전 스위치 값은 지운다. */
    public void setGlideBoards(int boards) {
        sp.edit().putInt(GLIDE_BOARDS, boards).remove(GLIDE_ENGLISH_ONLY).apply();
    }

    /** 한글 자판에서 그어 쓰기를 받는지. */
    public boolean glideKorean() { return glideBoards() != GLIDE_BOARDS_ENGLISH; }

    /** 영어 자판에서 그어 쓰기를 받는지. */
    public boolean glideEnglish() { return glideBoards() != GLIDE_BOARDS_KOREAN; }
    public int swipeUpRatioPct() { return Math.round(swipeUpRatio() * 100); }

    /** 실험실 '폴더블 내부 화면 별도 키보드' (기본 꺼짐). */
    public boolean largeLayout() { return sp.getBoolean(LARGE_LAYOUT, false); }
    public boolean hwLangCustom() { return sp.getBoolean(HW_LANG_CUSTOM, false); }
    public boolean hwLangKey() { return sp.getBoolean(HW_LANG_KEY, true); }
    public boolean hwShiftSpace() { return sp.getBoolean(HW_SHIFT_SPACE, true); }
    public boolean hwRightAlt() { return sp.getBoolean(HW_RIGHT_ALT, true); }
    public boolean hwCtrlSpace() { return sp.getBoolean(HW_CTRL_SPACE, false); }
    public int hwCustomKey() { return Math.max(0, sp.getInt(HW_CUSTOM_KEY, 0)); }
    public int hwCustomScan() { return Math.max(0, sp.getInt(HW_CUSTOM_SCAN, 0)); }
    public boolean hwToast() { return sp.getBoolean(HW_TOAST, true); }
    public boolean hwToolbar() { return sp.getBoolean(HW_TOOLBAR, false); }
    public int largeScreenDp() {
        return clamp(sp.getInt(LARGE_SCREEN_DP, LARGE_SCREEN_DP_DEFAULT), LARGE_SCREEN_DP_MIN, LARGE_SCREEN_DP_MAX);
    }

    /**
     * 지금 화면에서 쓸 프로필. '폴더블 내부 화면 별도 키보드'이 켜져 있고 화면의 짧은 쪽 폭이 기준 이상이면 폴더블 내부 화면 세로·가로,
     * 아니면 세로·가로 모드. 짧은 쪽 폭으로 재므로 같은 화면을 돌려도 폴더블 내부 화면인지는 바뀌지 않는다.
     */
    public String profileFor(Context c) {
        android.content.res.Configuration cfg = c.getResources().getConfiguration();
        boolean land = cfg.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        if (largeLayout() && cfg.smallestScreenWidthDp >= largeScreenDp()) {
            return land ? PROFILE_LARGE_LANDSCAPE : PROFILE_LARGE_PORTRAIT;
        }
        return land ? PROFILE_LANDSCAPE : PROFILE_PORTRAIT;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    // ---------------------------------------------------------------- 메뉴별 기본값으로 되돌리기

    private static String[] keys(String... k) { return k; }

    /** 키 종류별 진동의 키들 (Feedback.CH_DELETE부터의 차례).
     * 아래 static 블록(MENU_PREFIXES)이 vibrateKeyPrefixes로 읽으므로 그보다 앞에 선언해야 한다 (뒤에 두면 null). */
    public static final String[] VIBRATE_KEYS = {VIBRATE_DELETE, VIBRATE_SPACE, VIBRATE_ENTER, VIBRATE_SHIFT,
            VIBRATE_SYMBOL, VIBRATE_LANGUAGE, VIBRATE_TOOLBAR};
    /** 메뉴(SettingsActivity의 하위 메뉴 id)별로 그 메뉴가 저장하는 값의 키. 키보드 사용자화의 값은 EDITOR_SCOPES에 따로 있다. */
    private static final java.util.Map<String, String[]> MENU_KEYS = new java.util.HashMap<>();
    /** 메뉴별로 키 앞부분이 같은 값들 (배열·방향·칸마다 따로 저장하는 값). */
    private static final java.util.Map<String, String[]> MENU_PREFIXES = new java.util.HashMap<>();
    static {
        // 내 테마는 끄기만 한다 (보관함의 테마는 지우지 않는다: ThemeLibrary의 값은 테마 메뉴의 값이 아니다).
        MENU_KEYS.put("theme", keys(THEME_MODE, ACCENT_MODE, ACCENT_COLOR, GRID_COLORS, NEUMORPHISM, METRO, METRO_TILES, NOTHING,
                THEME_CUSTOM, THEME_CUSTOM_ID));
        MENU_PREFIXES.put("theme", keys(CustomTheme.PREFIX));
        MENU_KEYS.put("feedback", keys(VIBRATE, VIBRATE_MS, VIBRATE_STYLE, VIBRATE_AMP, VIBRATE_PRIMITIVE, VIBRATE_PER_KEY,
                VIBRATE_DELETE, VIBRATE_SPACE, VIBRATE_ENTER, VIBRATE_SHIFT, VIBRATE_SYMBOL, VIBRATE_LANGUAGE, VIBRATE_TOOLBAR,
                VIBRATE_GESTURE_ON, VIBRATE_GESTURE_LEVEL, VIBRATE_GESTURE_STYLE, VIBRATE_GESTURE_PRIMITIVE, VIBRATE_GESTURE_AMP,
                VIBRATE_REPEAT_ON, VIBRATE_REPEAT_STYLE, VIBRATE_REPEAT_PRIMITIVE, VIBRATE_REPEAT_AMP, SOUND, SOUND_STYLE, SOUND_VOLUME));
        MENU_PREFIXES.put("feedback", vibrateKeyPrefixes());
        // 클립보드 및 이모지: 메인 화면의 따로 된 메뉴.
        MENU_KEYS.put("clipemoji", keys(CLIPBOARD_HISTORY, CLIPBOARD_IMAGES, CLIPBOARD_SENSITIVE, CLIPBOARD_CLOSE_ON_USE, CLIPBOARD_SPLIT_PINNED, CLIPBOARD_CHIP,
                CLIPBOARD_MAX_ITEMS, CLIPBOARD_MAX_IMAGES, CLIPBOARD_EXPIRE_HOURS, CLIPBOARD_MAX_PINNED,
                SELECTION_CHIPS, DELETE_UNDO_CHIP, EMOJI_SIZE, EMOJI_SUGGEST));
        // 번역 (온라인 기능): 메인 화면의 따로 된 메뉴. API 키는 설정 파일 밖(TranslateKey)이라 되돌리지 않는다.
        MENU_KEYS.put("translate", keys(TRANSLATE_ENGINE, TRANSLATE_TARGETS, TRANSLATE_TARGET,
                TRANSLATE_MINE, TRANSLATE_THEIRS, TRANSLATE_MODE, TRANSLATE_SELECTION_CHIP));
        MENU_KEYS.put("words", keys(SHORTCUTS_ENABLED, SUGGEST_WORDS, SUGGEST_FULL_BAR, SUGGEST_SPACE, PREDICT_NEXT, AUTO_CORRECT, LEARN_WORDS,
                CONFIRM_LEARNED_DELETE, TOUCH_ADAPT, AUTOFILL_INLINE));
        // 실험실: 폴더블 내부 화면 별도 키보드(large_)와 판정 기준은 키보드 사용자화의 '폴더블 설정'으로 옮겼다.
        // 떠 있는 키보드 섹션은 없앴으므로 그 값(켜짐 상태·크기·자리)은 되돌리지 않는다. 그어 쓰기는 메인 메뉴로 옮겼다.
        MENU_KEYS.put("lab", keys(SWIPE_DOWN_RATIO, SWIPE_UP_RATIO));
        MENU_PREFIXES.put("lab", keys(HW_PREFIX, CJK_PREFIX));
        MENU_PREFIXES.put("glide", keys(GLIDE_PREFIX));
        MENU_KEYS.put("onehand", keys(ONE_HAND_WIDTH, ONE_HAND_WIDTH_LAND, ONE_HAND_HEIGHT, ONE_HAND_HEIGHT + LANDSCAPE_SUFFIX,
                ONE_HAND_LIFT, ONE_HAND_LIFT + LANDSCAPE_SUFFIX));
        MENU_PREFIXES.put("onehand", keys(LARGE_PREFIX + "one_hand_"));
    }

    // ---------------------------------------------------------------- 키보드 사용자화의 값 묶음
    //
    // 키보드 사용자화가 다루는 값을 창(설정 범위)마다 한곳에 적어 둔다. 영역·여백 창의 '기본값으로 되돌리기', 목록의 '기본값으로
    // 되돌리기'에서 고르는 묶음, 되돌리기 기록(isEditorKey)이 모두 이 표를 쓴다. 새 설정을 더할 때는 여기에만 더하면 된다.

    /** 빈 목록 (키 앞부분이 없는 범위 등). 아래 표보다 먼저 만들어져야 한다. */
    private static final String[] NONE = {};

    /** 기능키 사용자화 화면의 값. */
    private static final String[] BOTTOM_KEY_VALUES = {BOTTOM_KEY_ORDER, COMMA_CHAR, PERIOD_CHAR, MODE_KEY_HIDDEN, PERIOD_COMMA,
            LANGUAGE_KEY_HIDDEN, SPACE_KEY_HIDDEN, PERIOD_KEY_HIDDEN, ENTER_KEY_HIDDEN, DELETE_KEY_HIDDEN, KOREAN_SHIFT_HIDDEN,
            DUBEOLSIK_SHIFT_HIDDEN, KOREAN_SHIFT_FN, BOTTOM_EMOJI_KEY, BOTTOM_CLIPBOARD_KEY, BOTTOM_CURSOR_KEY, BOTTOM_VOICE_KEY, BOTTOM_HANJA_KEY,
            SYMBOL_GLOBE_KEY, CURSOR_KEY_MODE};
    /** 도구 막대 버튼 사용자화 화면의 값. */
    private static final String[] TOOL_BUTTON_VALUES = {TOOL_ORDER, TOOL_CLIPBOARD, TOOL_EMOJI, VOICE_KEY, TOOL_UNDO,
            TOOL_SETTINGS, TOOL_ONE_HAND, TOOL_FLOAT, TOOL_TEXT_EDIT, TOOL_TRANSLATE, TOOL_IMAGE_SEARCH, TOOL_HANJA, TOOL_HIDE};

    /** 키보드 사용자화의 한 설정 범위: 목록의 되돌리기에 보이는 이름(null이면 보이지 않음)과 그 범위의 값 키·키 앞부분. */
    private static final class EditorScope {
        final String id, label;
        final String[] keys, prefixes;

        EditorScope(String id, String label, String[] keys, String[] prefixes) {
            this.id = id;
            this.label = label;
            this.keys = keys;
            this.prefixes = prefixes;
        }
    }

    private static String[] concat(String[] a, String... b) {
        String[] out = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    /** 영역(미리보기의 영역 번호 차례)마다의 범위 id. */
    public static final String[] AREA_SCOPES = {"area_toolbar", "area_number", "area_letters", "area_fn"};
    public static final String SCOPE_BOARD = "board";
    /** 세로 모드 분리 키보드의 가운데 공간 창 (밀어서 커서 이동·속도). */
    public static final String SCOPE_MIDDLE = "area_middle";
    /** 글자 키 창에서 한글·영어 자판에만 있는 값의 범위 id (나머지는 AREA_SCOPES[글자 키]가 함께 쓴다). */
    public static final String SCOPE_LETTERS_KO = "letters_ko", SCOPE_LETTERS_EN = "letters_en", SCOPE_LETTERS_SYM = "letters_sym";

    private static EditorScope[] editorScopes() {

        return new EditorScope[]{
            // 키보드 사용자화 목록의 키 모양·키보드 여백.
            new EditorScope(SCOPE_BOARD, L.t("키 모양·키보드 여백", "Key look · keyboard padding"), keys(PAD_LEFT, PAD_RIGHT, PAD_TOP,
                    PAD_BOTTOM, KEY_TEXT_SIZE, KEY_RADIUS, KEY_GAP_X, KEY_GAP_Y, KEY_SHADOW,
                    KEY_SHADOW_STRENGTH, KEY_PREVIEW), NONE),
            new EditorScope(AREA_SCOPES[0], L.t("도구 막대", "Toolbar"), concat(TOOL_BUTTON_VALUES, TOOLBAR, TOOLBAR_BOTTOM, TOOLBAR_HEIGHT,
                    TOOL_BUTTON_SIZE, PORTRAIT_PREFIX + TOOLBAR_FOLLOW_BLOCKS), keys(AREA_PAD_PREFIX + PAD_AREAS[0] + "_", "swipe_toolbar_bar_")),
            new EditorScope(AREA_SCOPES[1], L.t("숫자 줄", "Number row"), keys(NUMBER_ROW, NUMBER_ROW_HEIGHT, NUMBER_HINT_HIDDEN),
                    keys(AREA_PAD_PREFIX + PAD_AREAS[1] + "_")),
            // 글자 키: 세 자판이 함께 쓰는 값(높이·길게 누르기·밀기·여백)과 한글·영어 글자 키에만 있는 값.
            new EditorScope(AREA_SCOPES[2], L.t("글자 키 공통 (높이·길게 누르기·밀기·여백)", "Letter keys, common (height · long press · swipe · padding)"), keys(KEYBOARD_HEIGHT, LONG_PRESS_MS,
                    POPUP_HINT_HIDDEN, POPUP_HINT_POSITION, POPUP_HINT_KEY_COLOR, POPUP_HINT_LARGE, SWIPE_HINT, SWIPE_HINT_KEY_COLOR,
                    SWIPE_HINT_LARGE, SWIPE_THRESHOLD, SWIPE_SYMBOL, PORTRAIT_PREFIX + SPLIT_REACH_COLUMN),
                    keys(AREA_PAD_PREFIX + PAD_AREAS[2] + "_", "swipe_kb_", PORTRAIT_PREFIX + "balanced_",
                            PORTRAIT_PREFIX + SPLIT_REACH_COLUMN + "_")),
            new EditorScope(SCOPE_LETTERS_KO, L.t("한글 글자 키 (자판 배열·상세 배열·쌍자음·이중모음 입력·힌트 표시)", "Korean letter keys (layout · advanced layout · double consonant and Y-vowel input · hints)"), keys(KOREAN_LAYOUT,
                    popupHintHiddenKey(HINT_LAYOUT_KOREAN), swipeHintKey(HINT_LAYOUT_KOREAN),
                    DOUBLE_TAP_VOWEL, DOUBLE_TAP_CONSONANT, DOUBLE_TAP_CONSONANT_MS, SWIPE_DOWN_CONSONANT, SWIPE_DOWN_VOWEL,
                    LONG_PRESS_CONSONANT, LONG_PRESS_VOWEL,
                    PORTRAIT_SPLIT),
                    keys(BALANCED_LAYOUT)),
            new EditorScope(SCOPE_LETTERS_EN, L.t("영어 글자 키 (상세 배열·자동 대문자·대문자 밀기·이메일 입력란·힌트 표시·두벌식 자모 힌트)", "English letter keys (advanced layout · auto-capitalize · swipe for capitals · email fields · hints · Dubeolsik hints)"), keys(AUTO_CAP,
                    popupHintHiddenKey(HINT_LAYOUT_ENGLISH), swipeHintKey(HINT_LAYOUT_ENGLISH),
                    ENGLISH_FIELDS, ENGLISH_SWIPE_UPPER, DUBEOLSIK_HINT, DUBEOLSIK_HINT_POSITION, DUBEOLSIK_HINT_KEY_COLOR, DUBEOLSIK_HINT_LARGE, ENGLISH_BALANCED, ENGLISH_DETAIL), NONE),
            new EditorScope(SCOPE_LETTERS_SYM, L.t("기호 글자 키 (상세 배열·힌트 표시)", "Symbol keys (advanced layout · hints)"), keys(SYMBOLS_DETAIL,
                    popupHintHiddenKey(HINT_LAYOUT_SYMBOLS), swipeHintKey(HINT_LAYOUT_SYMBOLS)), NONE),
            new EditorScope(AREA_SCOPES[3], L.t("기능키", "Function keys"), concat(BOTTOM_KEY_VALUES, FN_ROW_HEIGHT, GRID_LAYOUT, GRID_DETAIL, DELETE_PRESS_MS,
                    FN_SWIPE_THRESHOLD, PORTRAIT_PREFIX + SPLIT_SPACE_JOIN, PORTRAIT_PREFIX + SPLIT_FN_WIDTH,
                    PORTRAIT_PREFIX + FN_FOLLOW_BLOCKS),
                    keys(AREA_PAD_PREFIX + PAD_AREAS[3] + "_")),
            new EditorScope(SCOPE_MIDDLE, L.t("가운데 공간 (분리 키보드)", "Center gap (split keyboard)"), keys(PORTRAIT_PREFIX + SPLIT_GAP_CURSOR,
                    PORTRAIT_PREFIX + SPLIT_GAP_SPEED), keys("swipe_gap_portrait_")),
            // 목록의 '폴더블 내부 화면 별도 키보드' 스위치 (폴더블 내부 화면의 값은 아래 landscape 범위에 있다).
            new EditorScope("large", L.t("폴더블 내부 화면 별도 키보드·판정 기준", "Separate inner screen keyboard · threshold"), keys(LARGE_LAYOUT, LARGE_SCREEN_DP), NONE),
            new EditorScope(SCOPE_KEYS, L.t("키마다 정한 설정 (길게 누르기·밀기·키 창의 누르기 항목)", "Per-key settings (long press · swipe · tap options in key panels)"), keys(NUMBER_PAD_SYMBOLS,
                    DOUBLE_SPACE_PERIOD, SPACE_HIT_SHRINK, SPACE_HIT_SHRINK_PCT, SPACE_LANG_LABEL, SPACE_CURSOR_SPEED_H,
                    SPACE_CURSOR_SPEED_V, CURSOR_STICK, CURSOR_STICK_SENSITIVITY, CURSOR_STICK_DEADZONE, CURSOR_KEY_SPEED_H, CURSOR_KEY_SPEED_V, DELETE_HIT_SHRINK, DELETE_HIT_SHRINK_PCT, SHIFT_HIT_SHRINK, SHIFT_HIT_SHRINK_PCT, DELETE_REPEAT_RATE, DELETE_WORD_REPEAT_RATE,
                    LANGUAGE_ORDER), keys("popup_", "popupkept_", "repeat_", "swipe_custom_", SYMBOL_CHAR_PREFIX, "swipe_final_", "swipe_vowel_",
                    "swipe_lp_", "swipe_fn_", "swipe_fk_", "swipe_toolbar_", HIT_SHRINK_PREFIX)),
            // 가로 모드·폴더블 내부 화면이 따로 정하는 값과 자·모음 균형 배열의 키 폭·위치: 목록의 되돌리기에는 보이지 않지만
            // (가로 키보드 사용자화의 되돌리기는 resetEditorScopeInView가 위 범위를 가로 모드의 키로 바꿔 지운다),
            // 키보드 사용자화를 연 채 바꾸면 되돌리기 기록에는 남는다.
            new EditorScope("landscape", null, keys(LANDSCAPE_SPLIT, LANDSCAPE_SIZE, KEYBOARD_HEIGHT_LAND, KEY_TEXT_SIZE_LAND,
                    SPLIT_GAP_CURSOR, SPLIT_GAP_SPEED, SPLIT_SPACE_JOIN, SPLIT_FN_WIDTH, SPLIT_REACH_COLUMN,
                    FN_ROW_HEIGHT + LANDSCAPE_SUFFIX, NUMBER_ROW_HEIGHT + LANDSCAPE_SUFFIX, TOOLBAR_HEIGHT + LANDSCAPE_SUFFIX, TOOLBAR_FOLLOW_BLOCKS + LANDSCAPE_SUFFIX,
                    FN_FOLLOW_BLOCKS + LANDSCAPE_SUFFIX), keys(LANDSCAPE_SPLIT + "_", "balanced_", "swipe_gap_landscape_", "swipe_gap_large_", LANDSCAPE_PAD_PREFIX,
                            SPLIT_REACH_COLUMN + "_",
                            // 폴더블 내부 화면(세로·가로)이 따로 정하는 값 (실험실의 다른 large_ 값은 넣지 않는다).
                            LARGE_PREFIX + "pad_", LARGE_PREFIX + "size_", LARGE_PREFIX + "split_",
                            LARGE_PREFIX + KEYBOARD_HEIGHT + "_", LARGE_PREFIX + KEY_TEXT_SIZE + "_",
                            LARGE_PREFIX + FN_ROW_HEIGHT + "_", LARGE_PREFIX + NUMBER_ROW_HEIGHT + "_", LARGE_PREFIX + TOOLBAR_HEIGHT + "_",
                            LARGE_PREFIX + TOOLBAR_FOLLOW_BLOCKS + "_", LARGE_PREFIX + FN_FOLLOW_BLOCKS + "_",
                            LARGE_PREFIX + SPLIT_SPACE_JOIN + "_", LARGE_PREFIX + SPLIT_FN_WIDTH + "_",
                            LARGE_PREFIX + SPLIT_REACH_COLUMN + "_", LARGE_PREFIX + SPLIT_GAP_CURSOR + "_",
                            LARGE_PREFIX + SPLIT_GAP_SPEED + "_", LARGE_PREFIX + "balanced_",
                            // 키보드마다 따로 정하는 상세 배열 (ownTagOf + "_" + 이름)
                            PROFILE_LANDSCAPE + "_balanced_", PROFILE_LANDSCAPE + "_" + ENGLISH_BALANCED, PROFILE_LANDSCAPE + "_" + ENGLISH_DETAIL,
                            PROFILE_LANDSCAPE + "_" + SYMBOLS_DETAIL,
                            PROFILE_LANDSCAPE + "_" + SPLIT_REACH_COLUMN,
                            LARGE_PREFIX + "port_", LARGE_PREFIX + "land_")),
    };

    }

    private static EditorScope scope(String id) {
        for (EditorScope sc : editorScopes()) if (sc.id.equals(id)) return sc;
        throw new IllegalArgumentException(id);
    }

    /** 목록의 '기본값으로 되돌리기'에서 고를 수 있는 범위들 ({id, 이름}, 보이는 차례). */
    public static String[][] editorResetChoices() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (EditorScope sc : editorScopes()) if (sc.label != null) out.add(new String[]{sc.id, sc.label});
        return out.toArray(new String[0][]);
    }

    /** 키보드 사용자화가 다루는 값인지: 키보드 사용자화의 '되돌리기'가 이 값들의 변경을 기억한다. */
    /** 키보드 사용자화의 '키마다 정한 설정' 범위 id. */
    public static final String SCOPE_KEYS = "keys";

    /**
     * 저장된 설정 대신 values만 읽는 보기 (테마 편집 화면의 미리보기처럼 아직 적용하지 않은 설정을 그려 볼 때). 쓰면 이 보기 안에만 남는다.
     * 예전 설정을 옮기는 일(마이그레이션)은 하지 않는다.
     */
    static Prefs detached(java.util.Map<String, ?> values) {
        return new Prefs(new SafePrefs(new MapPrefs(values)), false, PROFILE_PORTRAIT, false);
    }

    /** base를 그대로 읽되 values의 값만 바꿔 보이는 읽기 전용 설정 ({@link OverlayPrefs}: 파일을 복사하지 않는다). */
    static Prefs overlay(SharedPreferences base, java.util.Map<String, ?> values) {
        return new Prefs(new SafePrefs(new OverlayPrefs(base, values)), false, PROFILE_PORTRAIT, false);
    }

    public static boolean isEditorKey(String key) {
        for (EditorScope sc : editorScopes()) {
            for (String k : sc.keys) if (k.equals(key)) return true;
            for (String p : sc.prefixes) if (key.startsWith(p)) return true;
        }
        return false;
    }

    /** 키보드 사용자화의 한 범위를 기본값으로 되돌린다. */
    public void resetEditorScope(String id) {
        EditorScope sc = scope(id);
        // 자·모음 균형 배열의 키 폭·위치는 배열마다 따로 저장되므로 지금 배열의 것을 지운다 (배열 값을 지우기 전에).
        if (SCOPE_LETTERS_KO.equals(id)) koreanView().resetBalancedKeys();
        if (SCOPE_LETTERS_EN.equals(id)) resetBoardLayout(BOARD_ENGLISH);
        if (SCOPE_LETTERS_SYM.equals(id)) resetBoardLayout(BOARD_SYMBOLS);
        removeKeys(sc.keys, sc.prefixes);
    }

    /** 이 키보드에서 영어·기호 자판 b의 상세 배열과 그 자판의 묶음 폭·위치를 기본값(한글 자판 따라가기)으로 되돌린다. */
    private void resetBoardLayout(int b) {
        java.util.List<String> keys = new java.util.ArrayList<>(java.util.Collections.singletonList(detailKeyOf(b)));
        for (boolean split : new boolean[]{false, true}) {
            for (String base : BLOCK_BASES) keys.add(balancedKeyFor(base, profile, split, blockIdOf(b)));
        }
        removeKeys(keys.toArray(new String[0]), NONE);
    }

    /** 두 묶음의 폭·위치 값의 이름들 (예전 방식의 가로 위치·경계 포함). */
    private static final String[] BLOCK_BASES = {BALANCED_VOWEL_WIDTH, BALANCED_VOWEL_EDGE, BALANCED_VOWEL_POS,
            BALANCED_CONSONANT_WIDTH, BALANCED_CONSONANT_EDGE, BALANCED_CONSONANT_POS, BALANCED_BOUNDARY};

    /**
     * 이 보기(세로 모드 또는 가로 모드)의 키보드 사용자화에서 그 범위를 기본값으로 되돌린다. 세로 모드는 {@link #resetEditorScope}와 같다.
     * 가로 모드는 세로·가로가 함께 쓰는 값은 그대로 지우고, 세로·가로가 따로 정하는 값은 세로 모드의 값 대신 이 보기(가로 모드)의 값을 지운다.
     */
    public void resetEditorScopeInView(String id) {
        if (portrait()) {
            resetEditorScope(id);
            return;
        }
        EditorScope sc = scope(id);
        // 세로 모드 키 → 이 보기의 키 (화면마다 따로 정하는 값). 묶음 좌우 따라가기·가운데 공간은 네 화면이 함께 쓰므로 그대로 지운다.
        java.util.Map<String, String> own = new java.util.HashMap<>();
        own.put(PAD_LEFT, padKey(SIDE_LEFT));
        own.put(PAD_RIGHT, padKey(SIDE_RIGHT));
        own.put(PAD_TOP, padKey(SIDE_TOP));
        own.put(PAD_BOTTOM, padKey(SIDE_BOTTOM));
        own.put(KEY_TEXT_SIZE, textSizeKey());
        own.put(KEYBOARD_HEIGHT, heightKey());
        own.put(TOOLBAR_HEIGHT, toolbarHeightKey());
        own.put(FN_ROW_HEIGHT, fnRowHeightKey());
        own.put(NUMBER_ROW_HEIGHT, numberRowHeightKey());
        own.put(PORTRAIT_SPLIT, splitKey());
        own.put(BALANCED_LAYOUT, balancedLayoutKey());
        own.put(ENGLISH_BALANCED, englishBalancedKey());
        own.put(ENGLISH_DETAIL, detailKeyOf(BOARD_ENGLISH));
        own.put(SYMBOLS_DETAIL, detailKeyOf(BOARD_SYMBOLS));
        own.put(PORTRAIT_PREFIX + SPLIT_REACH_COLUMN, splitReachColumnBaseKey());
        own.put(PORTRAIT_PREFIX + SPLIT_SPACE_JOIN, splitSpaceJoinKey());
        own.put(PORTRAIT_PREFIX + SPLIT_FN_WIDTH, splitFnWidthKey());
        java.util.Map<String, String> ownPrefix = new java.util.HashMap<>();
        for (int a = 0; a < PAD_AREAS.length; a++) ownPrefix.put(AREA_PAD_PREFIX + PAD_AREAS[a] + "_", profilePadKey("a" + a));
        ownPrefix.put(BALANCED_LAYOUT, balancedLayoutKey());   // 켜기와 예전에 배열마다 저장하던 켜기(+ "_" + 배열)
        ownPrefix.put(PORTRAIT_PREFIX + SPLIT_REACH_COLUMN + "_", splitReachColumnBaseKey() + "_");
        java.util.List<String> exact = new java.util.ArrayList<>();
        java.util.List<String> prefixes = new java.util.ArrayList<>();
        for (String k : sc.keys) {
            exact.add(own.containsKey(k) ? own.get(k) : k);
            if (PORTRAIT_SPLIT.equals(k)) prefixes.add(splitKey() + "_");   // 예전에 배열마다 저장하던 분리 키보드 값도 함께
        }
        boolean splitBlocks = false;
        for (String p : sc.prefixes) {
            if ((PORTRAIT_PREFIX + "balanced_").equals(p)) {
                splitBlocks = true;   // 세로 모드 분리 키보드의 묶음 폭·위치 → 이 보기의 분리 키보드 묶음 폭·위치 (아래)
                continue;
            }
            prefixes.add(ownPrefix.containsKey(p) ? ownPrefix.get(p) : p);
        }
        if (splitBlocks) {
            for (String layout : new String[]{KOREAN_LAYOUT_DUBEOLSIK, KOREAN_LAYOUT_8, KOREAN_LAYOUT_D7}) {
                for (String base : new String[]{BALANCED_VOWEL_WIDTH, BALANCED_VOWEL_EDGE, BALANCED_VOWEL_POS,
                        BALANCED_CONSONANT_WIDTH, BALANCED_CONSONANT_EDGE, BALANCED_CONSONANT_POS, BALANCED_BOUNDARY}) {
                    exact.add(balancedKeyFor(base, profile, true, layout));
                }
            }
        }
        // 자·모음 균형 배열의 키 폭·위치는 배열마다 따로 저장되므로 지금 배열의 것을 지운다 (배열 값을 지우기 전에).
        if (SCOPE_LETTERS_KO.equals(id)) koreanView().resetBalancedKeys();
        if (SCOPE_LETTERS_EN.equals(id)) resetBoardLayout(BOARD_ENGLISH);
        if (SCOPE_LETTERS_SYM.equals(id)) resetBoardLayout(BOARD_SYMBOLS);
        removeKeys(exact.toArray(new String[0]), prefixes.toArray(new String[0]));
    }

    /** 이 메뉴가 저장한 모든 값을 지워 기본값으로 되돌린다 (학습한 단어·클립보드 기록 같은 사용 기록과 한 손 모드의 켜짐 상태는 그대로). */
    public void resetSection(String menu) {
        java.util.Set<String> exact = new java.util.HashSet<>(java.util.Arrays.asList(
                MENU_KEYS.containsKey(menu) ? MENU_KEYS.get(menu) : new String[0]));
        String[] prefixes = MENU_PREFIXES.containsKey(menu) ? MENU_PREFIXES.get(menu) : new String[0];
        SharedPreferences.Editor e = sp.edit();
        for (String key : sp.getAll().keySet()) {
            boolean hit = exact.contains(key);
            for (String p : prefixes) if (key.startsWith(p)) hit = true;
            if (hit) e.remove(key);
        }
        e.apply();
    }

    // ---------------------------------------------------------------- 하위 화면별 기본값으로 되돌리기

    private void removeKeys(String[] exact, String[] prefixes, String... except) {
        java.util.Set<String> keep = new java.util.HashSet<>(java.util.Arrays.asList(except));
        java.util.Set<String> drop = new java.util.HashSet<>(java.util.Arrays.asList(exact));
        SharedPreferences.Editor e = sp.edit();
        for (String key : sp.getAll().keySet()) {
            boolean hit = drop.contains(key);
            for (String p : prefixes) if (key.startsWith(p)) hit = true;
            if (hit && !keep.contains(key)) e.remove(key);
        }
        e.apply();
    }


    /** 이 보기(세로 또는 가로)에서 지금 한글 배열의 자음·모음 키 폭·가로 위치를 기본값으로 되돌린다. */
    public void resetBalancedKeys() {
        java.util.List<String> keys = new java.util.ArrayList<>(java.util.Arrays.asList(balancedVowelWidthKey(),
                balancedVowelPosKey(), balancedConsonantWidthKey(), balancedConsonantPosKey(), balancedBoundaryKey(),
                legacyVowelPosKey(), legacyConsonantPosKey()));
        // 배열별로 나누기 전의 값(세로 모드의 8열 단모음)이 이어지지 않게 그 값도 지운다.
        if (!profileValues() && portrait() && board == BOARD_KOREAN && KOREAN_LAYOUT_8.equals(koreanLayoutId())) {
            keys.addAll(java.util.Arrays.asList(BALANCED_VOWEL_WIDTH, BALANCED_VOWEL_POS, BALANCED_CONSONANT_WIDTH,
                    BALANCED_CONSONANT_POS));
        }
        removeKeys(keys.toArray(new String[0]), NONE);
    }

    /** '기능키 사용자화' 화면의 값. */
    public void resetBottomKeys() {
        removeKeys(BOTTOM_KEY_VALUES, NONE);
    }

    /** '도구 막대 버튼 사용자화' 화면의 값. */
    public void resetToolButtons() {
        removeKeys(TOOL_BUTTON_VALUES, NONE);
    }

    /** 기능 배치(기능키·도구 막대·키보드 밀기·길게 누르기·Fn 키) 하나의 값. */
    public void resetSwipeActions(String group) {
        removeKeys(NONE, new String[]{"swipe_" + group + "_"});
    }

    public SharedPreferences raw() {
        return sp;
    }

    /** 키보드 높이 (%). 가로 모드·폴더블 내부 화면 보기에서 따로 정했으면 그 값 (30~140, 정하기 전에는 세로 모드 값). */
    public int keyboardHeight() {
        int v = sp.getInt(KEYBOARD_HEIGHT, 100);
        return profileSize() ? clamp(sp.getInt(heightKey(), v), PROFILE_HEIGHT_MIN, 140) : v;
    }
    /** 키 글자 크기 (%). 가로 모드·폴더블 내부 화면 보기에서 따로 정했으면 그 값 (30~140, 정하기 전에는 세로 모드 값). */
    public int keyTextSize() {
        int v = sp.getInt(KEY_TEXT_SIZE, 100);
        return profileSize() ? clamp(sp.getInt(textSizeKey(), v), PROFILE_HEIGHT_MIN, 140) : v;
    }
    public int longPressMs() { return sp.getInt(LONG_PRESS_MS, 340); }   // 설정 단위(20ms)에 맞춘 기본값
    public int swipeThresholdDp() { return sp.getInt(SWIPE_THRESHOLD, 22); }
    /** '기능키 미는 거리'. 따로 정한 적이 없으면 (나누기 전처럼) 글자 입력의 미는 거리를 따른다. */
    public int fnSwipeThresholdDp() { return sp.getInt(FN_SWIPE_THRESHOLD, swipeThresholdDp()); }
    public int emojiSize() { return Math.max(0, Math.min(2, sp.getInt(EMOJI_SIZE, 0))); }
    public boolean vibrate() { return sp.getBoolean(VIBRATE, true); }
    public int vibrateMs() { return sp.getInt(VIBRATE_MS, 12); }
    public int vibrateStyle() { return sp.getInt(VIBRATE_STYLE, 1); }
    public int vibrateAmp() { return sp.getInt(VIBRATE_AMP, 100); }
    public int vibratePrimitive() { return sp.getInt(VIBRATE_PRIMITIVE, 1); }
    public boolean vibratePerKey() { return sp.getBoolean(VIBRATE_PER_KEY, false); }

    private static String[] vibrateKeyPrefixes() {
        String[] out = new String[VIBRATE_KEYS.length];
        for (int i = 0; i < out.length; i++) out[i] = VIBRATE_KEYS[i] + "_";
        return out;
    }

    /** 키 종류별 진동 방식 (base = VIBRATE_KEYS 중 하나). 아직 고르지 않았으면 예전 단계에서 옮긴다 (약하게·기본·강하게 = 틱·클릭·강한 클릭). */
    public int vibrateKeyStyle(String base) {
        return sp.getInt(base + "_style", Math.max(1, Math.min(3, sp.getInt(base, 2))) - 1);
    }
    public int vibrateKeyPrimitive(String base) { return sp.getInt(base + "_primitive", 1); }
    public int vibrateKeyAmp(String base) { return sp.getInt(base + "_amp", 100); }
    public boolean vibrateGestureOn() { return sp.getBoolean(VIBRATE_GESTURE_ON, true); }
    /** 밀기·길게 누르기 진동 방식. 아직 고르지 않았으면 예전 단계에서 옮긴다 (약하게·기본·강하게 = 틱·클릭·강한 클릭). */
    public int vibrateGestureStyle() {
        return sp.getInt(VIBRATE_GESTURE_STYLE, Math.max(1, Math.min(3, sp.getInt(VIBRATE_GESTURE_LEVEL, 2))) - 1);
    }
    public int vibrateGesturePrimitive() { return sp.getInt(VIBRATE_GESTURE_PRIMITIVE, 1); }
    public int vibrateGestureAmp() { return sp.getInt(VIBRATE_GESTURE_AMP, 100); }
    public boolean vibrateRepeatOn() { return sp.getBoolean(VIBRATE_REPEAT_ON, true); }
    public int vibrateRepeatStyle() { return sp.getInt(VIBRATE_REPEAT_STYLE, 0); }
    public int vibrateRepeatPrimitive() { return sp.getInt(VIBRATE_REPEAT_PRIMITIVE, 0); }
    public int vibrateRepeatAmp() { return sp.getInt(VIBRATE_REPEAT_AMP, 100); }
    /**
     * 키 소리 종류 (SOUND_STYLE_*). 아직 고르지 않았으면 예전 '키 소리' 스위치에서 옮긴다:
     * 켜 두었으면 예전처럼 모드를 따라가고 (Metro 모드에서 Metro 소리), 꺼 두었으면 없음.
     * 스위치를 한 번도 건드리지 않았으면 (새 사용자) 모드 따라가기.
     */
    public int soundStyle() {
        int fallback = !sp.contains(SOUND) || sp.getBoolean(SOUND, false) ? SOUND_STYLE_FOLLOW : SOUND_STYLE_NONE;
        int s = sp.getInt(SOUND_STYLE, fallback);
        return s >= SOUND_STYLE_NONE && s <= SOUND_STYLE_NOTHING ? s : fallback;
    }
    public int soundVolume() { return sp.getInt(SOUND_VOLUME, 50); }
    public boolean keyPreview() { return sp.getBoolean(KEY_PREVIEW, true); }
    public boolean numberRow() { return sp.getBoolean(NUMBER_ROW, false); }
    /** 숫자 줄 높이: 일반 키 높이의 % (50~100, 기본 80). 세로·가로·폴더블 내부 화면 세로·가로가 따로 정한다. */
    public int numberRowHeight() {
        int v = clamp(sp.getInt(NUMBER_ROW_HEIGHT, NUMBER_ROW_HEIGHT_DEFAULT), NUMBER_ROW_HEIGHT_MIN, NUMBER_ROW_HEIGHT_MAX);
        // 가로 모드·폴더블 내부 화면 보기에서 따로 정했으면 그 값 (정하기 전에는 세로 모드 값).
        return profileSize() ? clamp(sp.getInt(numberRowHeightKey(), v), NUMBER_ROW_HEIGHT_MIN, NUMBER_ROW_HEIGHT_MAX) : v;
    }
    /** 기능키 줄(맨 아래 줄) 높이: 일반 키 높이의 % (70~130, 기본 100). */
    public int fnRowHeight() {
        int v = clamp(sp.getInt(FN_ROW_HEIGHT, FN_ROW_HEIGHT_DEFAULT), FN_ROW_HEIGHT_MIN, FN_ROW_HEIGHT_MAX);
        // 가로 모드·폴더블 내부 화면 보기에서 따로 정했으면 그 값 (정하기 전에는 세로 모드 값).
        return profileSize() ? clamp(sp.getInt(fnRowHeightKey(), v),
                FN_ROW_HEIGHT_MIN, FN_ROW_HEIGHT_MAX) : v;
    }
    public boolean autoCap() { return sp.getBoolean(AUTO_CAP, true); }
    public boolean doubleSpacePeriod() { return sp.getBoolean(DOUBLE_SPACE_PERIOD, true); }
    public boolean doubleTapVowel() { return sp.getBoolean(DOUBLE_TAP_VOWEL, true); }
    /** 기본은 꺼짐: 쌍자음은 밀어서 입력하므로 '학교→하꾜' 문제가 없다. 켜면 예전 단모음처럼 두 번 탭으로도 입력. */
    public boolean doubleTapConsonant() { return sp.getBoolean(DOUBLE_TAP_CONSONANT, false); }
    public int doubleTapConsonantMs() { return sp.getInt(DOUBLE_TAP_CONSONANT_MS, 300); }
    public boolean swipeDownConsonant() { return sp.getBoolean(SWIPE_DOWN_CONSONANT, true); }
    public boolean swipeDownVowel() { return sp.getBoolean(SWIPE_DOWN_VOWEL, true); }

    public boolean longPressConsonant() { return sp.getBoolean(LONG_PRESS_CONSONANT, false); }
    public boolean longPressVowel() { return sp.getBoolean(LONG_PRESS_VOWEL, false); }

    /** 쌍자음 입력 방식 (INPUT_* 비트): 아래로 밀기·두 번 누르기·길게 누르기. 모두 꺼진 값이 남아 있으면 아래로 밀기로 본다. */
    public int consonantInputModes() { return inputModes(swipeDownConsonant(), doubleTapConsonant(), longPressConsonant()); }
    /** ㅣ계 이중모음(ㅑ·ㅕ·ㅛ·ㅠ·ㅒ·ㅖ) 입력 방식 (INPUT_* 비트). */
    public int vowelInputModes() { return inputModes(swipeDownVowel(), doubleTapVowel(), longPressVowel()); }

    private static int inputModes(boolean swipe, boolean tap, boolean longPress) {
        int m = (swipe ? INPUT_SWIPE : 0) | (tap ? INPUT_TAP : 0) | (longPress ? INPUT_LONG : 0);
        return m == 0 ? INPUT_SWIPE : m;
    }

    /** 쌍자음 입력 방식을 정한다 (INPUT_* 비트, 0이면 아래로 밀기). */
    public void setConsonantInputModes(int modes) {
        setInputModes(false, modes, SWIPE_DOWN_CONSONANT, DOUBLE_TAP_CONSONANT, LONG_PRESS_CONSONANT);
    }

    /** ㅣ계 이중모음 입력 방식을 정한다 (INPUT_* 비트, 0이면 아래로 밀기). */
    public void setVowelInputModes(int modes) {
        setInputModes(true, modes, SWIPE_DOWN_VOWEL, DOUBLE_TAP_VOWEL, LONG_PRESS_VOWEL);
    }

    private void setInputModes(boolean vowel, int modes, String swipeKey, String tapKey, String longKey) {
        if (modes == 0) modes = INPUT_SWIPE;
        boolean longPress = (modes & INPUT_LONG) != 0;
        sp.edit().putBoolean(swipeKey, (modes & INPUT_SWIPE) != 0).putBoolean(tapKey, (modes & INPUT_TAP) != 0)
                .putBoolean(longKey, longPress).apply();
        if (!longPress) return;
        // 길게 누르기로 쌍자음·이중모음을 입력하면 그 키들의 길게 누르기는 '문자 입력'이어야 한다:
        // '연속 입력'은 끄고, '없음'으로 꺼 둔 문자는 되살린다 (쌍자음·이중모음이 그 앞에 붙는다).
        String g = com.alternative_studios.newswipe.keyboard.KeyboardLayout.GROUP_KO;
        for (char c : com.alternative_studios.newswipe.hangul.HangulComposer.doubleSources(vowel).toCharArray()) {
            String l = String.valueOf(c);
            setRepeatChar(g, l, false);
            String[] o = popupOverride(g, l);
            if (o != null && o.length == 0) turnOnPopup(g, l);
        }
    }

    /**
     * 한글 키 label을 길게 눌렀을 때 맨 앞에 올 쌍자음·이중모음 ('쌍자음 입력'·'이중모음 입력'에서 길게 누르기를 골랐을 때).
     * 그렇지 않거나 쌍자음·이중모음이 없는 키(ㅁ·ㅇ·ㅑ …)면 null.
     */
    public String longPressDoubled(String label) {
        if (label == null || label.length() != 1) return null;
        char c = label.charAt(0);
        char d = com.alternative_studios.newswipe.hangul.HangulComposer.doubled(c);
        if (d == 0) return null;
        boolean on = com.alternative_studios.newswipe.hangul.HangulComposer.isVowel(c) ? longPressVowel() : longPressConsonant();
        return on ? String.valueOf(d) : null;
    }
    /** 이 프로필의 '스페이스바 잇기'와 '하단 기능키 폭' 설정 키. */
    public String splitSpaceJoinKey() { return portrait() ? PORTRAIT_PREFIX + SPLIT_SPACE_JOIN : large() ? LARGE_PREFIX + SPLIT_SPACE_JOIN + "_" + largeSide() : SPLIT_SPACE_JOIN; }
    public String splitFnWidthKey() { return portrait() ? PORTRAIT_PREFIX + SPLIT_FN_WIDTH : large() ? LARGE_PREFIX + SPLIT_FN_WIDTH + "_" + largeSide() : SPLIT_FN_WIDTH; }

    /** 분리 키보드에서 나뉜 스페이스바를 가운데로 이어 하나로 쓰는지 (기본은 꺼짐: 양쪽 묶음에 하나씩). */
    public boolean splitSpaceJoin() { return profileValues() && sp.getBoolean(splitSpaceJoinKey(), false); }

    /**
     * 스페이스바를 이었을 때 스페이스바·Shift·⌫를 뺀 하단 기능키(기호 키·쉼표·지구본·온점·엔터)의 폭 (보통 폭의 %, 50~200).
     * 스페이스바를 잇지 않았으면 늘 100이다 (나뉜 스페이스바는 묶음의 남는 폭을 모두 쓴다).
     */
    public int splitFnWidth() { return splitSpaceJoin() ? splitFnWidthSetting() : 100; }

    /** 저장된 '하단 기능키 폭' 값 (스페이스바를 잇지 않아도 설정 화면이 보여 주도록). */
    public int splitFnWidthSetting() { return Math.max(50, Math.min(200, sp.getInt(splitFnWidthKey(), 100))); }

    /**
     * '좌·우 균형 배열'(양쪽 묶음 4열 맞춤) 저장 키. 한글 배열마다 따로 저장한다.
     * 단모음(8열)에서는 설정 화면의 '자·모음 분리 배열'이 이 값을 뒤집어 보여 준다.
     * 가로 모드·폴더블 내부 화면은 따로 정하지 않고 세로 모드('한글 글자 키 설정'의 상세 배열) 값을 따라간다.
     */
    public String splitReachColumnKey() { return splitReachColumnBaseKey() + "_" + koreanLayoutId(); }

    /**
     * 한글 배열마다 따로 저장하기 전의 '좌·우 균형 배열' 키 (단모음의 '자·모음 분리 배열'과 NewSwipe 단모음의 '좌·우 균형 배열'이
     * 이 값 하나를 함께 썼다). 배열별 값을 정하기 전까지 그 배열이 이어 쓴다.
     */
    private String splitReachColumnBaseKey() {
        return profile.isEmpty() ? PORTRAIT_PREFIX + SPLIT_REACH_COLUMN : ownKey(SPLIT_REACH_COLUMN);   // 키보드마다 따로
    }


    /** 지금 한글 배열의 좌·우 균형 배열 저장 값: 배열별 값, 없으면 배열별로 나누기 전의 값, 그것도 없으면 기본값. */
    private boolean reachValue() {
        String key = splitReachColumnKey();
        if (sp.contains(key)) return sp.getBoolean(key, reachDefault());
        return sp.getBoolean(splitReachColumnBaseKey(), reachDefault());
    }

    /**
     * 분리 키보드 한글 자판의 좌·우 균형 배열을 쓰는지: 양쪽 묶음을 4열씩으로 맞춘다.
     * 단모음(8열)은 기본이 켜짐이고 설정 화면에서 '자·모음 분리 배열'로 보인다 (켜면 이 값이 꺼지고, 자음은 왼쪽 묶음·
     * 모음은 오른쪽 묶음으로 깔끔하게 나뉜다). NewSwipe 단모음은 기본이 꺼짐이고 '좌·우 균형 배열'로 보인다.
     * 8열 단모음은 자음의 맨 오른쪽 줄(ㅅ·ㅎ·ㅍ)을 오른쪽 묶음의 모음 앞으로 옮기고, NewSwipe 단모음은 맨 오른쪽 줄
     * (ㄱ·ㄹ·ㅅ)을 왼쪽에 그대로 둔 채 오른쪽 묶음의 모음 앞에도 하나씩 더 놓는다.
     * 8열 단모음에서는 왼쪽 묶음 바로 오른쪽의 키 하나 폭 빈 자리를 누르면 옮겨 간 키가 눌린다.
     */
    public boolean splitReachColumn() { return board == BOARD_KOREAN && profileValues() && reachValue(); }

    /** 값이 없을 때의 좌·우 균형 배열: 단모음(8열)은 켜짐, NewSwipe 단모음은 꺼짐 (두벌식은 쓰지 않는다). */
    private boolean reachDefault() { return !koreanD7(); }

    /** 단모음(8열)의 설정 화면 '자·모음 분리 배열' 켜짐 여부 (좌·우 균형 배열의 반대). */
    public boolean splitSeparateJamo() { return !reachValue(); }

    /**
     * '가운데 빈 공간을 밀어서 커서 이동'(예전 스위치) 설정 키. 네 화면이 함께 쓴다 (세로 모드 키).
     * 예전 가로 모드·폴더블 내부 화면 키는 이제 읽지 않는다.
     */
    public String splitGapCursorKey() { return PORTRAIT_PREFIX + SPLIT_GAP_CURSOR; }

    /**
     * 분리 키보드의 가운데 빈 공간을 밀어서 커서를 옮기는지. 가로 모드와 폴더블 내부 화면 세로·가로가 각각 따로 정한다
     * (그 프로필의 설정 보기에서 부른다). 좌우·상하로 모두 움직이고, 속도는 {@link #splitGapSpeed}로 따로 정한다.
     */
    public boolean splitGapCursor() { return sp.getBoolean(splitGapCursorKey(), true); }

    /**
     * 가운데 공간 밀기 칸 번호 (GapSwipes.SLOTS 차례). 네 화면이 세로 모드 칸(0)을 함께 쓴다
     * (예전 가로 모드·폴더블 내부 화면 칸 1~3은 이제 쓰지 않는다).
     */
    public int gapSlot() { return 0; }

    /** 이 프로필의 가운데 공간 밀기 배치. 예전 '밀어서 커서 이동' 스위치가 꺼져 있었으면 정하지 않은 방향은 없음. */
    public com.alternative_studios.newswipe.keyboard.GapSwipes gapSwipes() {
        return com.alternative_studios.newswipe.keyboard.GapSwipes.load(this, gapSlot(), !splitGapCursor());
    }

    /** '밀어서 커서 이동' 속도 설정 키. 네 화면이 함께 쓴다 (세로 모드 키). */
    public String splitGapSpeedKey() { return PORTRAIT_PREFIX + SPLIT_GAP_SPEED; }

    /** 분리 키보드 가운데 빈 공간 커서 이동 속도 (%, 50~300, 기본 100). 스페이스바 설정과 따로 정한다. */
    public int splitGapSpeed() { return clamp(sp.getInt(splitGapSpeedKey(), 100), 50, 300); }
    /** 자동 완성 서비스의 제안을 도구 막대 자리에 칩으로 보여 주는지 (Android 11 이상, 기본 켬). */
    public boolean autofillInline() { return sp.getBoolean(AUTOFILL_INLINE, true); }

    public boolean clipboardHistory() { return sp.getBoolean(CLIPBOARD_HISTORY, true); }
    public boolean clipboardImages() { return sp.getBoolean(CLIPBOARD_IMAGES, true); }
    /** 방금 복사한 텍스트를 도구 막대에 칩으로 보여 누르면 붙여 넣는지 (기본 켬). 클립보드 기록 저장과 따로 정한다. */
    /** 민감한 정보로 표시된 복사와 비밀번호 입력란에서 한 복사도 클립보드 기록에 저장하는지 (기본 꺼짐). */
    public boolean clipboardSensitive() { return sp.getBoolean(CLIPBOARD_SENSITIVE, false); }
    public boolean clipboardSplitPinned() { return sp.getBoolean(CLIPBOARD_SPLIT_PINNED, false); }
    public boolean clipboardCloseOnUse() { return sp.getBoolean(CLIPBOARD_CLOSE_ON_USE, false); }
    public boolean clipboardChip() { return sp.getBoolean(CLIPBOARD_CHIP, true); }
    /** 한 번에 10자 이상 지우면 도구 막대에 되돌리기 칩을 띄우는지 (기본 켬). */
    public boolean deleteUndoChip() { return sp.getBoolean(DELETE_UNDO_CHIP, true); }
    /** 클립보드에 보관할 항목 수 (기본 30개, 5개 단위, 최대 100개). */
    public int clipboardMaxItems() {
        return stepped(sp.getInt(CLIPBOARD_MAX_ITEMS, ClipboardHistory.MAX_ITEMS), ClipboardHistory.ITEMS_LIMIT, ClipboardHistory.COUNT_STEP);
    }
    /** 그중 이미지 수 (기본 5개, 5개 단위, 최대 30개). */
    public int clipboardMaxImages() {
        return stepped(sp.getInt(CLIPBOARD_MAX_IMAGES, ClipboardHistory.MAX_IMAGES), ClipboardHistory.IMAGES_LIMIT, ClipboardHistory.COUNT_STEP);
    }
    /** 고정하지 않은 항목을 지우기까지의 시간 (기본 24시간, 12시간 단위, 최대 120시간). */
    public int clipboardExpireHours() {
        return stepped(sp.getInt(CLIPBOARD_EXPIRE_HOURS, ClipboardHistory.EXPIRE_HOURS), ClipboardHistory.EXPIRE_HOURS_LIMIT, ClipboardHistory.HOURS_STEP);
    }
    /** 고정할 수 있는 항목 수 (기본 10개, 5개 단위, 최대 30개). */
    public int clipboardMaxPinned() {
        return stepped(sp.getInt(CLIPBOARD_MAX_PINNED, ClipboardHistory.MAX_PINNED), ClipboardHistory.PINNED_LIMIT, ClipboardHistory.COUNT_STEP);
    }
    /** 저장된 값을 단위(step)에 맞춰 가장 가까운 칸으로 옮기고 [step, max] 안에 둔다. */
    private static int stepped(int v, int max, int step) {
        return clamp(Math.round(v / (float) step) * step, step, max);
    }
    /** 클립보드 고급 설정의 한도를 기록에 적용한다. */
    public ClipboardHistory applyClipboardLimits(ClipboardHistory h) {
        h.setLimits(clipboardMaxItems(), clipboardMaxImages(), clipboardExpireHours(), clipboardMaxPinned());
        return h;
    }
    /** 클립보드 고급 설정 값인지 (바뀌면 기록의 한도를 다시 정한다). */
    public static boolean isClipboardLimitKey(String key) {
        return CLIPBOARD_MAX_ITEMS.equals(key) || CLIPBOARD_MAX_IMAGES.equals(key)
                || CLIPBOARD_EXPIRE_HOURS.equals(key) || CLIPBOARD_MAX_PINNED.equals(key);
    }
    /** 이메일 입력란이나 앱이 영어 입력을 요청한 칸에서 영어 자판으로 시작하는지 (기본 켬). */
    public boolean englishFields() { return sp.getBoolean(ENGLISH_FIELDS, true); }
    public int keyGapXDp() { return clamp(sp.getInt(KEY_GAP_X, 5), 0, 12); }
    public int keyGapYDp() { return clamp(sp.getInt(KEY_GAP_Y, 9), 0, 20); }
    /** 키보드 전체의 상하좌우 여백의 최댓값 (dp). */
    public static final int PAD_MAX = 100;
    /**
     * 키보드 전체의 상하좌우 여백 (dp). 가로 모드·폴더블 내부 화면 보기에서 따로 정했으면 그 값 (정하기 전에는 세로 모드 값).
     */
    public int padLeftDp() { return padValue(SIDE_LEFT, sp.getInt(PAD_LEFT, 3), PAD_MAX); }
    public int padRightDp() { return padValue(SIDE_RIGHT, sp.getInt(PAD_RIGHT, 3), PAD_MAX); }
    public int padTopDp() { return padValue(SIDE_TOP, sp.getInt(PAD_TOP, 0), PAD_MAX); }

    private int padValue(int side, int portraitValue, int max) {
        if (oneHandView) return 0;   // 한 손 모드는 키보드 전체 여백을 쓰지 않는다 (아래쪽 여백은 한 손 모드의 값만)
        if (!profileSize()) return portraitValue;
        return clamp(sp.getInt(padKey(side), portraitValue), 0, max);
    }

    /**
     * 키보드 전체 여백(side: SIDE_*)의 설정 키. 세로 모드는 예전 이름을, 가로 모드·폴더블 내부 화면(세로·가로 각각)은
     * 따로 정하는 키를 쓴다 (정하기 전에는 세로 모드 값).
     */
    public String padKey(int side) {
        String base = side == SIDE_LEFT ? PAD_LEFT : side == SIDE_RIGHT ? PAD_RIGHT : side == SIDE_TOP ? PAD_TOP : PAD_BOTTOM;
        return profileSize() ? profilePadKey("" + "ltrb".charAt(side)) : base;
    }

    /** 가로 모드·폴더블 내부 화면 보기의 여백 키 (name: 키보드는 l·t·r·b, 영역은 영역 번호 + l·t·r·b). 세로·가로가 각각 따로 쓴다. */
    private String profilePadKey(String name) {
        return profilePadKeyFor(profile, name);
    }

    /** 가로 모드·폴더블 내부 화면 프로필(PROFILE_*)의 여백 키 ({@link #profilePadKey}와 같은 규칙). */
    static String profilePadKeyFor(String profile, String name) {
        return profile.startsWith(LARGE_PREFIX) ? LARGE_PREFIX + "pad_" + largeSideOf(profile) + "_" + name
                : LANDSCAPE_PAD_PREFIX + name;
    }

    /** 영역 area(0 도구 막대·1 숫자 줄·2 글자 키·3 기능키)의 side(SIDE_*) 여백 설정 키. */
    /**
     * 분리 키보드에서 도구 막대의 양 끝이 왼쪽·오른쪽 묶음의 바깥 끝을 따라가는지의 설정 키 (기본 켬).
     * 네 화면(세로·가로·폴더블 내부 화면 세로·가로)이 함께 쓴다.
     */
    public String toolbarFollowKey() {
        // 예전 가로 모드·폴더블 내부 화면 키(TOOLBAR_FOLLOW_BLOCKS + _land, large_..._port)는 이제 읽지 않는다.
        return PORTRAIT_PREFIX + TOOLBAR_FOLLOW_BLOCKS;
    }

    /** '묶음 좌우 따라가기' 설정값 (기본 켬). 분리 키보드를 켰는지와는 상관없이 저장된 값이다. */
    public boolean getRawFollow() {
        return sp.getBoolean(toolbarFollowKey(), true);
    }

    /**
     * 분리 키보드에서 기능키 줄(맨 아래 줄)이 두 묶음의 자리·폭을 따라가는지의 설정 키 (기본 켬). 네 화면이 함께 쓴다.
     */
    public String fnFollowKey() {
        // 예전 가로 모드·폴더블 내부 화면 키(FN_FOLLOW_BLOCKS + _land, large_..._port)는 이제 읽지 않는다.
        return PORTRAIT_PREFIX + FN_FOLLOW_BLOCKS;
    }

    /** 기능키의 '묶음 좌우 따라가기' 설정값 (기본 켬). 분리 키보드를 켰는지와는 상관없이 저장된 값이다. */
    public boolean getRawFnFollow() {
        return sp.getBoolean(fnFollowKey(), true);
    }

    /** 기능키 줄이 두 묶음을 따라가는지: 분리 키보드가 아니거나 끄면 false (그때 분리 키보드의 기능키 줄은 키보드 전체 폭을 쓴다). */
    public boolean fnFollowBlocks() {
        return profileValues() && getRawFnFollow();
    }

    /** 분리 키보드를 켰고 도구 막대가 묶음의 바깥 끝을 따라가게 정했는지. */
    public boolean toolbarFollowBlocks() {
        return profileValues() && sp.getBoolean(toolbarFollowKey(), true);
    }

    public static String areaPadKey(int area, int side) {
        return AREA_PAD_PREFIX + PAD_AREAS[area] + "_" + "ltrb".charAt(side);
    }

    /**
     * 영역별 여백 (dp, 0~32). 가로 모드·폴더블 내부 화면 보기에서는 모든 영역이 따로 정한 값을 쓴다
     * (정하기 전에는 세로 모드 값).
     */
    public int areaPadDp(int area, int side) {
        return areaPadSeparate(area) ? profileAreaPadDp(area, side) : portraitAreaPadDp(area, side);
    }

    private int portraitAreaPadDp(int area, int side) {
        return clamp(sp.getInt(areaPadKey(area, side), 0), 0, AREA_PAD_MAX);
    }

    /** 이 보기에서 영역 여백을 세로 모드와 따로 쓰는지: 가로 모드·폴더블 내부 화면은 모든 영역 (키보드 모양은 화면마다 따로). */
    public boolean areaPadSeparate(int area) {
        return profileSize();
    }

    /** 가로 모드·폴더블 내부 화면 보기에서 따로 정한 영역 여백 (정하기 전에는 세로 모드 값). */
    public int profileAreaPadDp(int area, int side) {
        return clamp(sp.getInt(profileAreaPadKey(area, side), portraitAreaPadDp(area, side)), 0, AREA_PAD_MAX);
    }

    /** 가로 모드·폴더블 내부 화면 보기의 영역 여백 설정 키. */
    public String profileAreaPadKey(int area, int side) {
        return profilePadKey("a" + area + "ltrb".charAt(side));
    }

    /** 영역별 위·아래 여백의 합 (dp): 키보드 높이에 더한다. 숫자 줄은 켰을 때만. */
    public int areaPadVerticalDp() {
        int sum = 0;
        for (int a = 1; a < PAD_AREAS.length; a++) {
            if (a == 1 && !numberRow()) continue;
            sum += areaPadDp(a, SIDE_TOP) + areaPadDp(a, SIDE_BOTTOM);
        }
        return sum;
    }
    public int padBottomDp() { return padValue(SIDE_BOTTOM, sp.getInt(PAD_BOTTOM, 4), padBottomMax()); }

    /**
     * 아래쪽 여백의 최댓값 (dp). 세로 모드는 PAD_MAX. 가로 모드·폴더블 내부 화면은 예전 '세로 위치'(키보드를 화면 아래에서 띄우는
     * 높이, 최대 160dp)를 예전 아래쪽 여백(최대 48dp)에 더해 옮겨 받으므로 그 합까지다 (LegacyLayoutSettings).
     */
    public int padBottomMax() { return profileSize() ? ONE_HAND_LIFT_MAX : PAD_MAX; }
    /** 예전 가로 모드·폴더블 내부 화면 '세로 위치'의 최댓값 (dp). */
    static final int LEGACY_LIFT_MAX = 160;
    public boolean periodComma() { return sp.getBoolean(PERIOD_COMMA, true); }

    public boolean shortcutsEnabled() { return sp.getBoolean(SHORTCUTS_ENABLED, true); }

    /** 정해 둔 단축어 (줄임말 → 문장), 줄임말 순. 단축어마다 키를 따로 저장해 설정 내보내기의 값 길이 제한에 걸리지 않는다. */
    public java.util.Map<String, String> shortcuts() {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (e.getKey().startsWith(SHORTCUT_PREFIX) && e.getValue() instanceof String) {
                out.put(e.getKey().substring(SHORTCUT_PREFIX.length()), (String) e.getValue());
            }
        }
        return out;
    }

    public void setShortcut(String key, String phrase) {
        sp.edit().putString(SHORTCUT_PREFIX + com.alternative_studios.newswipe.suggest.Shortcuts.normalize(key),
                com.alternative_studios.newswipe.suggest.Shortcuts.cleanPhrase(phrase)).apply();
    }

    public void removeShortcut(String key) {
        sp.edit().remove(SHORTCUT_PREFIX + key).apply();
    }

    public void clearShortcuts() {
        removeKeys(NONE, new String[]{SHORTCUT_PREFIX});
    }

    /**
     * 하단 쉼표(",")·온점(".") 키가 입력하는 글자. 다른 글자로 바꾸지 않았으면 그대로 돌려준다.
     * 길게 누르기·밀기·연속 입력 설정은 바뀐 글자가 아니라 원래 자리(",", ".")에 저장되어 있다.
     */
    public String keyChar(String label) {
        if (",".equals(label)) return sp.getString(COMMA_CHAR, ",");
        if (".".equals(label)) return sp.getString(PERIOD_CHAR, ".");
        String key = symbolCharKey(label);
        return key == null ? label : sp.getString(key, label);
    }

    /**
     * 쉼표·온점 키, 기호 자판의 기호 키가 입력할 글자를 정한다. 한 글자가 아니거나 원래 글자면 기본값으로 돌린다.
     * 쉼표·온점은 코드 포인트 하나, 기호 키는 눈에 보이는 한 글자(❤️처럼 여러 코드 포인트로 된 이모지도 된다)다.
     */
    public void setKeyChar(String label, String c) {
        boolean bottom = ",".equals(label) || ".".equals(label);
        String key = ",".equals(label) ? COMMA_CHAR : ".".equals(label) ? PERIOD_CHAR : symbolCharKey(label);
        if (key == null) return;
        boolean ok = bottom ? isSingleCodePoint(c) : isSingleChar(c);
        if (!ok || c.equals(label)) sp.edit().remove(key).apply();
        else sp.edit().putString(key, c).apply();
    }

    /** 기호 자판의 기호 키가 입력할 글자를 저장하는 키 (원래 기호마다, 1쪽·2쪽이 함께 쓴다). 기호 키가 아니면 null. */
    private static String symbolCharKey(String label) {
        if (label == null || ",".equals(label) || ".".equals(label)
                || !com.alternative_studios.newswipe.keyboard.KeyboardLayout.GROUP_SYM.equals(
                        com.alternative_studios.newswipe.keyboard.KeyboardLayout.groupOf(true, label))) return null;
        return SYMBOL_CHAR_PREFIX + label;
    }

    /** 공백이 아닌 코드 포인트 하나인지. */
    public static boolean isSingleCodePoint(String c) {
        return c != null && !c.isEmpty() && c.codePointCount(0, c.length()) == 1 && !Character.isWhitespace(c.codePointAt(0));
    }

    /** 공백이 아닌, 눈에 보이는 한 글자(문자 경계 하나)인지. */
    public static boolean isSingleChar(String c) {
        if (c == null || c.isEmpty() || Character.isWhitespace(c.codePointAt(0))) return false;
        if (isSingleCodePoint(c)) return true;
        java.text.BreakIterator it = java.text.BreakIterator.getCharacterInstance();
        it.setText(c);
        return it.next() == c.length();
    }
    public boolean periodKeyHidden() { return sp.getBoolean(PERIOD_KEY_HIDDEN, false); }
    /** 길게 눌러 계속 지우기: 초당 지우는 글자 수 (5~40, 기본 20). */
    public int deleteRepeatRate() {
        return clamp(sp.getInt(DELETE_REPEAT_RATE, DELETE_REPEAT_RATE_DEFAULT), DELETE_REPEAT_RATE_MIN, DELETE_REPEAT_RATE_MAX);
    }
    /** 길게 눌러 단어 지우기: 초당 지우는 단어 수 (1~15, 기본 5). */
    public int deleteWordRepeatRate() {
        return clamp(sp.getInt(DELETE_WORD_REPEAT_RATE, DELETE_WORD_REPEAT_RATE_DEFAULT), DELETE_WORD_REPEAT_RATE_MIN,
                DELETE_WORD_REPEAT_RATE_MAX);
    }
    public boolean selectionChips() { return sp.getBoolean(SELECTION_CHIPS, true); }
    public boolean translateSelectionChip() { return sp.getBoolean(TRANSLATE_SELECTION_CHIP, false); }
    /** 위로 밀어서 추천 단어 입력 (PICK_*). 예전 토글을 켜 두었으면 글자 키 위로 밀기. */
    public int swipePickMode() {
        if (sp.contains(SWIPE_PICK_MODE)) return clamp(sp.getInt(SWIPE_PICK_MODE, PICK_NONE), PICK_NONE, PICK_SPACE);
        return sp.getBoolean(SWIPE_PICK_SUGGESTION, false) ? PICK_LETTER : PICK_NONE;
    }

    /** 자판(HINT_LAYOUT_*)의 길게 누르기 힌트를 숨기는지. 따로 정하지 않았으면 예전에 함께 쓰던 값을 따른다. */
    public boolean popupHintHidden(int layout) {
        return sp.getBoolean(popupHintHiddenKey(layout), sp.getBoolean(POPUP_HINT_HIDDEN, false));
    }
    /** 저장된 길게 누르기 힌트의 자리 (밀기 힌트 때문에 꼭짓점으로 옮기기 전의 값). */
    public int popupHintPositionRaw() { return clamp(sp.getInt(POPUP_HINT_POSITION, HINT_POS_TOP_RIGHT), 0, 7); }
    /**
     * 자판(HINT_LAYOUT_*)에서 길게 누르기 힌트를 실제로 그릴 자리 (HINT_POS_*, 기본 오른쪽 위). 그 자판의 밀기 힌트가 네 변 가운데를 쓰면 꼭짓점으로 옮긴다
     * (저장된 값은 그대로 두어 밀기 힌트를 끄면 원래 자리로 돌아간다).
     */
    public int popupHintPosition(int layout) {
        int p = popupHintPositionRaw();
        return swipeHint(layout) ? cornerHintPosition(p) : p;
    }
    /** 키의 네 변 가운데 자리(위·오른쪽·아래·왼쪽)를 시계 방향으로 바로 다음 꼭짓점으로 옮긴다. 꼭짓점은 그대로. */
    public static int cornerHintPosition(int p) { return p % 2 == 0 ? p : (p + 1) % 8; }
    /** 꼭짓점 자리인지 (왼쪽 위·오른쪽 위·오른쪽 아래·왼쪽 아래). */
    public static boolean isCornerHintPosition(int p) { return p % 2 == 0; }
    /** 자판(HINT_LAYOUT_*)의 밀기 힌트를 그리는지. 따로 정하지 않았으면 예전에 함께 쓰던 값을 따른다. */
    public boolean swipeHint(int layout) { return sp.getBoolean(swipeHintKey(layout), sp.getBoolean(SWIPE_HINT, true)); }
    /** 밀어서 기호 입력 (SWIPE_SYMBOL_OFF·UP·DOWN, 기본 사용 안 함). */
    public int swipeSymbolMode() { return clamp(sp.getInt(SWIPE_SYMBOL, SWIPE_SYMBOL_OFF), SWIPE_SYMBOL_OFF, SWIPE_SYMBOL_DOWN); }
    /** 밀어서 기호 입력이 쓰는 방향 (Key.SWIPE_UP·SWIPE_DOWN). 사용 안 함이면 -1. */
    public int swipeSymbolDir() {
        int m = swipeSymbolMode();
        return m == SWIPE_SYMBOL_UP ? com.alternative_studios.newswipe.keyboard.Key.SWIPE_UP
                : m == SWIPE_SYMBOL_DOWN ? com.alternative_studios.newswipe.keyboard.Key.SWIPE_DOWN : -1;
    }
    public boolean swipeHintKeyColor() { return sp.getBoolean(SWIPE_HINT_KEY_COLOR, false); }
    public boolean swipeHintLarge() { return sp.getBoolean(SWIPE_HINT_LARGE, false); }
    public boolean popupHintKeyColor() { return sp.getBoolean(POPUP_HINT_KEY_COLOR, false); }
    public boolean popupHintLarge() { return sp.getBoolean(POPUP_HINT_LARGE, false); }
    public boolean dubeolsikHint() { return sp.getBoolean(DUBEOLSIK_HINT, false); }
    public boolean dubeolsikHintKeyColor() { return sp.getBoolean(DUBEOLSIK_HINT_KEY_COLOR, false); }
    public boolean dubeolsikHintLarge() { return sp.getBoolean(DUBEOLSIK_HINT_LARGE, false); }
    /** 저장된 두벌식 자모 힌트 자리 (길게 누르기 힌트와 겹치는지 따지지 않은 값). */
    public int dubeolsikHintPositionRaw() { return clamp(sp.getInt(DUBEOLSIK_HINT_POSITION, HINT_POS_BOTTOM_LEFT), 0, 7); }
    /**
     * 두벌식 자모 힌트를 실제로 그릴 자리. 길게 누르기 힌트가 보이고 저장된 자리가 그 자리와 같으면(가져온 설정 등) 맞은편에 둔다.
     * 밀기 힌트가 켜져 있으면 꼭짓점에만 둔다 (꼭짓점의 맞은편도 꼭짓점이다). 두벌식 자모 힌트는 영어 자판에만 있어 영어 자판의 힌트 설정을 본다.
     */
    public int dubeolsikHintPosition() {
        int p = dubeolsikHintPositionBase();
        return !popupHintHidden(HINT_LAYOUT_ENGLISH) && p == popupHintPosition(HINT_LAYOUT_ENGLISH) ? (p + 4) % 8 : p;
    }
    /** 두벌식 자모 힌트의 자리를 밀기 힌트에 맞춘 값: 밀기 힌트가 켜져 있으면 꼭짓점으로 옮긴다 (길게 누르기 힌트와 겹치는지는 따지지 않는다). */
    public int dubeolsikHintPositionBase() {
        int p = dubeolsikHintPositionRaw();
        return swipeHint(HINT_LAYOUT_ENGLISH) ? cornerHintPosition(p) : p;
    }
    /** 키보드에 넘길 두벌식 자모 힌트 자리: 꺼져 있으면 -1. */
    public int dubeolsikHintShown() { return dubeolsikHint() ? dubeolsikHintPosition() : -1; }
    /** 숫자 키(1~0)에만 길게 눌러 입력할 문자 힌트를 보이지 않게 하는지. */
    public boolean numberHintHidden() { return sp.getBoolean(NUMBER_HINT_HIDDEN, false); }
    public boolean spaceLangLabel() { return sp.getBoolean(SPACE_LANG_LABEL, false); }
    public boolean deleteHitShrink() { return sp.getBoolean(DELETE_HIT_SHRINK, false); }
    public int deleteHitShrinkPct() { return sp.getInt(DELETE_HIT_SHRINK_PCT, 10); }
    public boolean spaceHitShrink() { return sp.getBoolean(SPACE_HIT_SHRINK, false); }
    public int spaceHitShrinkPct() { return sp.getInt(SPACE_HIT_SHRINK_PCT, 10); }
    public boolean shiftHitShrink() { return sp.getBoolean(SHIFT_HIT_SHRINK, false); }
    public int shiftHitShrinkPct() { return sp.getInt(SHIFT_HIT_SHRINK_PCT, 10); }
    public static String hitShrinkKey(String bottomKeyId) { return HIT_SHRINK_PREFIX + bottomKeyId; }
    public static String hitShrinkPctKey(String bottomKeyId) { return HIT_SHRINK_PREFIX + "pct_" + bottomKeyId; }
    public boolean hitShrink(String bottomKeyId) { return sp.getBoolean(hitShrinkKey(bottomKeyId), false); }
    public int hitShrinkPct(String bottomKeyId) { return sp.getInt(hitShrinkPctKey(bottomKeyId), 10); }

    /** 하단 기능키마다 위쪽 터치 인식 범위에서 뺄 비율 (켠 키만, BottomKeys ID → 0~1). */
    public java.util.Map<String, Float> bottomHitShrinks() {
        java.util.Map<String, Float> m = new java.util.HashMap<>();
        for (String id : com.alternative_studios.newswipe.keyboard.BottomKeys.DEFAULT_ORDER) {
            if (!com.alternative_studios.newswipe.keyboard.BottomKeys.SPACE.equals(id) && hitShrink(id)) m.put(id, hitShrinkPct(id) / 100f);
        }
        return m;
    }
    public boolean setupDone() { return sp.getBoolean(SETUP_DONE, false); }
    /**
     * 첫 시작 가이드를 마쳤는지. 가이드가 생기기 전부터 쓰던 사람(값이 없고 시작하기를 이미 마침)은 가이드를 띄우지 않는다.
     * 가이드는 시작할 때 이 값을 false로 적어 두므로, 가이드 도중 키보드를 고른 뒤 앱을 닫아도 다음에 다시 이어 본다.
     */
    public boolean onboardingDone() {
        return sp.contains(ONBOARDING_DONE) ? sp.getBoolean(ONBOARDING_DONE, false) : setupDone();
    }
    public int spaceCursorSpeedH() { return sp.getInt(SPACE_CURSOR_SPEED_H, 100); }
    public int spaceCursorSpeedV() { return sp.getInt(SPACE_CURSOR_SPEED_V, 100); }
    public int cursorKeySpeedH() { return sp.getInt(CURSOR_KEY_SPEED_H, 100); }
    public int cursorKeySpeedV() { return sp.getInt(CURSOR_KEY_SPEED_V, 100); }
    /**
     * 커서 이동 키가 조이스틱 방식으로 커서를 옮기는지. 직접 고르지 않았으면 커서 이동 키 모드를 따른다:
     * 조이스틱·작은 조이스틱이면 조이스틱 방식, 키면 터치패드 방식. 직접 고른 뒤에는 모드를 바꿔도 고른 대로다.
     */
    public boolean cursorStick() {
        if (sp.contains(CURSOR_STICK)) return sp.getBoolean(CURSOR_STICK, false);
        return !com.alternative_studios.newswipe.keyboard.BottomKeys.CURSOR_MODE_KEY.equals(cursorKeyMode());
    }
    public int cursorStickDeadzoneDp() {
        return clamp(sp.getInt(CURSOR_STICK_DEADZONE, CURSOR_STICK_DEADZONE_DEFAULT), CURSOR_STICK_DEADZONE_MIN, CURSOR_STICK_DEADZONE_MAX);
    }

    public int cursorStickSensitivity() {
        return clamp(sp.getInt(CURSOR_STICK_SENSITIVITY, 100), CURSOR_STICK_SENSITIVITY_MIN, CURSOR_STICK_SENSITIVITY_MAX);
    }
    public boolean deleteKeyHidden() { return sp.getBoolean(DELETE_KEY_HIDDEN, false); }
    public boolean spaceKeyHidden() { return sp.getBoolean(SPACE_KEY_HIDDEN, false); }

    /** 하단 키 순서. 저장된 적이 없거나 일부가 빠졌으면 기본 순서로 채운다. */
    public String[] bottomKeyOrder() {
        return com.alternative_studios.newswipe.keyboard.BottomKeys.order(sp.getString(BOTTOM_KEY_ORDER, null));
    }

    public void setBottomKeyOrder(String[] order) {
        sp.edit().putString(BOTTOM_KEY_ORDER, com.alternative_studios.newswipe.keyboard.BottomKeys.join(order)).apply();
    }

    /**
     * 맨 아래 줄 기능키를 보이는지. 키마다 따로 저장한 '없애기' 설정을 쓴다.
     * 쉼표는 '쉼표 키 대신 온점 길게 누르기'(PERIOD_COMMA)가 꺼져 있을 때 보인다.
     */
    public boolean bottomKeyShown(String id) {
        switch (id) {
            case com.alternative_studios.newswipe.keyboard.BottomKeys.MODE: return !modeKeyHidden();
            case com.alternative_studios.newswipe.keyboard.BottomKeys.COMMA: return !periodComma();
            case com.alternative_studios.newswipe.keyboard.BottomKeys.GLOBE: return !languageKeyHidden();
            case com.alternative_studios.newswipe.keyboard.BottomKeys.SPACE: return !spaceKeyHidden();
            case com.alternative_studios.newswipe.keyboard.BottomKeys.PERIOD: return !periodKeyHidden();
            case com.alternative_studios.newswipe.keyboard.BottomKeys.ENTER: return !enterKeyHidden();
            case com.alternative_studios.newswipe.keyboard.BottomKeys.EMOJI: return sp.getBoolean(BOTTOM_EMOJI_KEY, false);
            case com.alternative_studios.newswipe.keyboard.BottomKeys.CLIPBOARD: return sp.getBoolean(BOTTOM_CLIPBOARD_KEY, false);
            case com.alternative_studios.newswipe.keyboard.BottomKeys.CURSOR: return sp.getBoolean(BOTTOM_CURSOR_KEY, false);
            case com.alternative_studios.newswipe.keyboard.BottomKeys.VOICE: return sp.getBoolean(BOTTOM_VOICE_KEY, false);
            case com.alternative_studios.newswipe.keyboard.BottomKeys.HANJA: return sp.getBoolean(BOTTOM_HANJA_KEY, false);
            default: return false;
        }
    }

    public void setBottomKeyShown(String id, boolean shown) {
        String key;
        boolean value = !shown;
        switch (id) {
            case com.alternative_studios.newswipe.keyboard.BottomKeys.MODE: key = MODE_KEY_HIDDEN; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.COMMA: key = PERIOD_COMMA; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.GLOBE: key = LANGUAGE_KEY_HIDDEN; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.SPACE: key = SPACE_KEY_HIDDEN; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.PERIOD: key = PERIOD_KEY_HIDDEN; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.ENTER: key = ENTER_KEY_HIDDEN; break;
            // 더할 수 있는 키는 '보이기'로 저장한다 (기본 꺼짐).
            case com.alternative_studios.newswipe.keyboard.BottomKeys.EMOJI: key = BOTTOM_EMOJI_KEY; value = shown; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.CLIPBOARD: key = BOTTOM_CLIPBOARD_KEY; value = shown; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.CURSOR: key = BOTTOM_CURSOR_KEY; value = shown; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.VOICE: key = BOTTOM_VOICE_KEY; value = shown; break;
            case com.alternative_studios.newswipe.keyboard.BottomKeys.HANJA: key = BOTTOM_HANJA_KEY; value = shown; break;
            default: return;
        }
        sp.edit().putBoolean(key, value).apply();
    }

    /** 커서 이동 키의 모드 (BottomKeys.CURSOR_MODE_*, 기본 키). 모르는 값은 기본값으로 본다. */
    public String cursorKeyMode() {
        return com.alternative_studios.newswipe.keyboard.BottomKeys.cursorMode(sp.getString(CURSOR_KEY_MODE, null));
    }

    public void setCursorKeyMode(String mode) {
        if (com.alternative_studios.newswipe.keyboard.BottomKeys.CURSOR_MODE_KEY.equals(mode)) sp.edit().remove(CURSOR_KEY_MODE).apply();
        else sp.edit().putString(CURSOR_KEY_MODE, mode).apply();
    }

    /** 기호 자판에서 언어 전환 키 자리에 놓을 키 (BottomKeys의 키 ID, 기본 이모지 키). 모르는 값은 기본값으로 본다. */
    public String symbolGlobeKey() {
        return com.alternative_studios.newswipe.keyboard.BottomKeys.symbolGlobeKey(sp.getString(SYMBOL_GLOBE_KEY, null));
    }

    public void setSymbolGlobeKey(String id) {
        if (com.alternative_studios.newswipe.keyboard.BottomKeys.EMOJI.equals(id)) sp.edit().remove(SYMBOL_GLOBE_KEY).apply();
        else sp.edit().putString(SYMBOL_GLOBE_KEY, id).apply();
    }

    /** 격자 정렬: 기능키(스페이스바 제외) 폭을 한글 자판의 자음(왼쪽) 키 한 칸에 맞춘다. 상세 배열이면 나뉜 자음 키 폭이다. */
    public boolean gridLayout() { return sp.getBoolean(GRID_LAYOUT, false); }
    /**
     * 격자 정렬의 '상세 배열 폭에 맞추기': 자·모음 균형 배열·분리 키보드에서 기능키를 스페이스바 왼쪽은 자음 키,
     * 오른쪽은 모음 키 한 칸 폭에 맞춘다. 끄면 모든 기능키가 자음 키 한 칸 폭이다.
     */
    public boolean gridDetail() { return sp.getBoolean(GRID_DETAIL, false); }
    /** 영어 자판의 묶음 폭·위치 키에 한글 배열 이름 대신 붙는 말. */
    public static final String ENGLISH_BLOCKS = "english";
    /** 기호 자판의 묶음 폭·위치 키에 한글 배열 이름 대신 붙는 말. */
    public static final String SYMBOLS_BLOCKS = "symbols";

    /** 묶음 폭·위치 키에 붙는 배열 이름: 한글 자판은 지금 한글 배열, 영어·기호 자판은 "english"·"symbols" (배열이 하나다). */
    private String blockLayoutId() { return board == BOARD_KOREAN ? koreanLayoutId() : blockIdOf(board); }

    /** 영어·기호 자판의 묶음 폭·위치 키에 붙는 말. */
    private static String blockIdOf(int b) { return b == BOARD_ENGLISH ? ENGLISH_BLOCKS : SYMBOLS_BLOCKS; }

    /** 지금 한글 배열의 이름 ("dubeolsik", "danmoeum8", "danmoeum7"). 배열별 값의 키에 붙는다. */
    public String koreanLayoutId() {
        if (koreanDubeolsik()) return KOREAN_LAYOUT_DUBEOLSIK;
        return koreanD7() ? KOREAN_LAYOUT_D7 : KOREAN_LAYOUT_8;
    }

    /** 자·모음 균형 배열 설정 키. 모든 한글 배열이 함께 쓰고, 키보드(세로·가로·폴더블 내부 화면 세로·가로)마다 따로 정한다. */
    public String balancedLayoutKey() { return ownKey(BALANCED_LAYOUT); }

    /**
     * 상세 배열(자·모음 균형 배열 켜기, 영어 자판도 균형 배열, 균형 배열의 묶음 폭·위치, 분리 키보드의 좌·우 균형 배열)을
     * 세로 모드 말고 다른 키보드가 따로 저장할 때 키 앞에 붙이는 말: "land", "large_port", "large_land" (세로 모드는 "").
     */
    static String ownTagOf(String profile) {
        if (profile.isEmpty()) return "";
        return profile.startsWith(LARGE_PREFIX) ? LARGE_PREFIX + largeSideOf(profile) : PROFILE_LANDSCAPE;
    }

    /** 이 키보드의 상세 배열 값 키: 세로 모드는 base 그대로, 그 밖은 ownTagOf + "_" + base. */
    private String ownKey(String base) {
        return profile.isEmpty() ? base : ownTagOf(profile) + "_" + base;
    }

    /** '영어 자판도 균형 배열' 설정 키 (키보드마다 따로). */
    public String englishBalancedKey() { return ownKey(ENGLISH_BALANCED); }

    /**
     * 지금 한글 배열에서 자·모음 균형 배열을 쓰는지. 배열마다 따로 기억한다.
     * 배열별로 나누기 전의 설정(이름 뒤에 배열이 없는 값)은 8열 단모음의 값으로 이어 쓴다.
     */
    public boolean balancedLayout() {
        if (oneHandView) return false;
        // 가로 모드·폴더블 내부 화면 분리 키보드는 세로 모드의 균형 배열과 상관없이 나눈다.
        // 두벌식은 쿼티와 자리가 같아, 분리 키보드에서는 영어 자판처럼 일반 배열을 가운데에서 나눈다 (자음이 왼쪽, 모음이 오른쪽).
        if (profileValues()) return board != BOARD_KOREAN || !koreanDubeolsik();
        return balancedLayoutSetting();
    }

    /**
     * 분리 키보드 사용 여부와 상관없이, 사용자가 지금 한글 배열에 정해 둔 '자·모음 균형 배열' 값.
     * 분리 키보드를 쓰는 동안 설정 화면의 토글(비활성)이 원래 값을 보이게 할 때 쓴다.
     */
    public boolean balancedLayoutSetting() {
        if (board != BOARD_KOREAN) return detailModeOf(board) == DETAIL_BALANCED;
        String key = balancedLayoutKey();
        if (sp.contains(key)) return sp.getBoolean(key, false);
        // 모든 배열이 함께 쓰기 전에 배열마다 따로 저장하던 값(이 이름 + "_" + 배열)은 정하기 전까지 그 배열이 이어 쓴다.
        return sp.getBoolean(key + "_" + koreanLayoutId(), false);
    }
    private boolean large() { return profile.startsWith(LARGE_PREFIX); }

    /** 세로 모드(폴더블 내부 화면이 아닌) 보기인지. */
    private boolean portrait() { return profile.isEmpty(); }

    /** 세로 모드에서 분리 키보드를 쓰는지 ('한글 글자 키 설정'의 '상세 배열', 기본 꺼짐). 모든 한글 배열이 함께 쓴다. */
    public boolean portraitSplit() { return sp.getBoolean(PORTRAIT_SPLIT, false); }



    /** 폴더블 내부 화면 프로필의 방향 이름 ("port", "land"). */
    private String largeSide() { return largeSideOf(profile); }

    private static String largeSideOf(String profile) { return PROFILE_LARGE_PORTRAIT.equals(profile) ? "port" : "land"; }

    /**
     * 이 프로필의 '분리 키보드' 켜짐 설정 키. 어떤 한글 배열을 골랐든 같은 값이고, 네 화면(세로·가로·폴더블 내부 화면 세로·가로)이 따로 정한다.
     * (예전에는 배열마다 따로 저장했다: 이 키 + "_" + 배열. 새 값이 없으면 그 값을 이어 쓴다.)
     */
    public String splitKey() {
        if (portrait()) return PORTRAIT_SPLIT;
        return large() ? LARGE_PREFIX + "split_" + largeSide() : LANDSCAPE_SPLIT;
    }

    /** 예전에 배열마다 따로 저장하던 '분리 키보드' 설정 키 (두벌식은 그때 배열이 아니었으므로 8열 단모음의 값). */
    private String legacySplitKey() { return splitKey() + "_" + (koreanD7() ? KOREAN_LAYOUT_D7 : KOREAN_LAYOUT_8); }

    /** 이 프로필의 키보드 높이 값의 키. */
    public String heightKey() { return large() ? LARGE_PREFIX + KEYBOARD_HEIGHT + "_" + largeSide() : KEYBOARD_HEIGHT_LAND; }
    /** 이 프로필(가로 모드·폴더블 내부 화면 세로·가로)의 도구 막대 높이 설정 키. 세로 모드는 예전 키를 그대로 쓴다. */
    public String toolbarHeightKey() {
        if (portrait()) return TOOLBAR_HEIGHT;
        return large() ? LARGE_PREFIX + TOOLBAR_HEIGHT + "_" + largeSide() : TOOLBAR_HEIGHT + LANDSCAPE_SUFFIX;
    }
    /** 이 프로필(가로 모드·폴더블 내부 화면 세로·가로)의 기능키 높이 설정 키. */
    public String fnRowHeightKey() { return large() ? LARGE_PREFIX + FN_ROW_HEIGHT + "_" + largeSide() : FN_ROW_HEIGHT + LANDSCAPE_SUFFIX; }
    /** 이 프로필(가로 모드·폴더블 내부 화면 세로·가로)의 숫자 줄 높이 설정 키. */
    public String numberRowHeightKey() {
        return large() ? LARGE_PREFIX + NUMBER_ROW_HEIGHT + "_" + largeSide() : NUMBER_ROW_HEIGHT + LANDSCAPE_SUFFIX;
    }
    public String textSizeKey() { return large() ? LARGE_PREFIX + KEY_TEXT_SIZE + "_" + largeSide() : KEY_TEXT_SIZE_LAND; }

    /** 이 프로필에서 자판을 자음(왼쪽)·모음(오른쪽)으로 나누는지. 한글 배열과 상관없이 켜고 끈 상태가 유지된다. 세로 모드는 늘 false. */
    public boolean profileSplit() {
        if (board != BOARD_KOREAN) return detailModeOf(board) == DETAIL_SPLIT;
        if (portrait()) return portraitSplit();
        return sp.contains(splitKey()) ? sp.getBoolean(splitKey(), false) : sp.getBoolean(legacySplitKey(), false);
    }

    /** 이 프로필의 키보드 높이·글자 크기를 따로 쓰는지: 가로 모드·폴더블 내부 화면은 늘 따로 쓴다 (정하기 전에는 세로 모드 값). */
    public boolean profileSize() { return !profile.isEmpty(); }

    /** 분리 키보드를 쓰는 보기인지: 숫자 줄과 영어 자판도 왼쪽·오른쪽으로 나눈다. */
    public boolean splitView() { return profileValues(); }

    /** 이 보기에서 분리 키보드가 켜져 있어 그 프로필의 키 폭·위치를 쓰는지 (한 손 모드에서는 쓰지 않아 한쪽으로 빈틈 없이 모인다). */
    private boolean profileValues() { return !oneHandView && (profileEdit || profileSplit()); }

    /** 지금 한글 배열(과 프로필)의 키 폭·위치 설정 키. 세로 모드는 예전 이름을, 가로 모드는 _land를 붙인 이름을 그대로 쓴다. */
    private String balancedKey(String base) {
        return balancedKeyFor(base, profile, profileValues(), blockLayoutId());
    }

    /**
     * 프로필(PROFILE_*)·한글 배열(layout)의 묶음 폭·위치 키. split이 false면 세로 모드 균형 배열의 키다.
     * {@link #balancedKey}와 같은 규칙이며, 예전 설정을 옮길 때 지금 고른 배열이 아닌 배열의 키도 만든다 (LegacyLayoutSettings).
     */
    public static String balancedKeyFor(String base, String profile, boolean split, String layout) {
        // 자·모음 균형 배열(분리 키보드가 아닐 때)도 키보드마다 따로: 세로 모드는 예전 이름, 그 밖은 ownTagOf를 앞에 붙인다.
        if (!split) return profile.isEmpty() ? base + "_" + layout : ownTagOf(profile) + "_" + base + "_" + layout;
        if (profile.isEmpty()) return PORTRAIT_PREFIX + base + "_" + layout;
        return profile.startsWith(LARGE_PREFIX) ? LARGE_PREFIX + base + "_" + largeSideOf(profile) + "_" + layout
                : base + LANDSCAPE_SUFFIX + "_" + layout;
    }
    public String balancedVowelWidthKey() { return balancedKey(BALANCED_VOWEL_WIDTH); }
    public String balancedVowelPosKey() { return balancedKey(BALANCED_VOWEL_EDGE); }
    public String balancedConsonantWidthKey() { return balancedKey(BALANCED_CONSONANT_WIDTH); }
    public String balancedConsonantPosKey() { return balancedKey(BALANCED_CONSONANT_EDGE); }
    /** 예전 방식(절반 안의 남는 폭에서의 위치)으로 저장하던 가로 위치의 키. 새 값이 없으면 이 값을 옮겨 읽는다. */
    public String legacyVowelPosKey() { return balancedKey(BALANCED_VOWEL_POS); }
    public String legacyConsonantPosKey() { return balancedKey(BALANCED_CONSONANT_POS); }

    /** 폭 키(widthKey)와 짝인 가로 위치 키. 묶음 폭 키가 아니면 null. */
    public String pairedPosKey(String widthKey) {
        if (widthKey.equals(balancedConsonantWidthKey())) return balancedConsonantPosKey();
        if (widthKey.equals(balancedVowelWidthKey())) return balancedVowelPosKey();
        return null;
    }
    public String balancedBoundaryKey() { return balancedKey(BALANCED_BOUNDARY); }

    /** 배열별 값이 있으면 그것을, 없으면 배열별로 나누기 전의 값(세로 모드의 8열 단모음만)을, 그것도 없으면 기본값을 쓴다. */
    private int perLayoutInt(String key, String legacyKey, int def) {
        if (sp.contains(key)) return sp.getInt(key, def);
        return !KOREAN_LAYOUT_8.equals(koreanLayoutId()) || profileValues() || !portrait() || board != BOARD_KOREAN ? def : sp.getInt(legacyKey, def);
    }

    /** 묶음 폭의 최솟값 (%): 자·모음 균형 배열·분리 키보드 모두 10. */
    public int balancedWidthMin() { return BALANCED_WIDTH_MIN; }

    /** 묶음 폭 기본값 (%): 모든 한글 배열·균형 배열·분리 키보드가 90. */
    private int widthDefault() {
        return BLOCK_WIDTH_DEFAULT;
    }

    /** 예전 방식의 가로 위치가 저장되어 있는지 (배열별 값, 또는 배열별로 나누기 전의 세로 모드 8열 단모음 값). */
    private boolean hasLegacyPos(String key, String base) {
        return sp.contains(key) || (!profileValues() && portrait() && board == BOARD_KOREAN && KOREAN_LAYOUT_8.equals(koreanLayoutId()) && sp.contains(base));
    }

    /**
     * 묶음 폭의 최댓값 (%): 다른 묶음을 가장 좁게(balancedWidthMin) 줄였을 때 남는 자리까지 넓힐 수 있다 (100 넘으면 다른 쪽 절반으로 넘어간다).
     * 실제로는 다른 묶음이 지금 차지한 자리를 넘지 않게 {@link #balancedExtents}가 줄인다.
     */
    public int balancedWidthMax() { return 200 - balancedWidthMin(); }

    /** 한 줄 전체 칸 수와 그 절반 (자·모음 균형 배열·분리 키보드의 두 묶음은 각자 절반을 기준으로 폭·위치를 정한다). */
    private static final float ROW_UNITS = 10f, HALF_UNITS = ROW_UNITS / 2f;

    /** 예전 왼쪽 묶음 가로 위치(0~100: 절반 안의 남는 폭에서의 위치, 넘으면 절반 폭의 %만큼 더)에서의 시작 (칸). 옮겨 읽을 때만 쓴다. */
    static float legacyLeftStart(float width, int pos) {
        float free = Math.max(0f, HALF_UNITS - width);
        return free * Math.min(pos, 100) / 100f + Math.max(0, pos - 100) / 100f * HALF_UNITS;
    }

    /** 예전 오른쪽 묶음 가로 위치에서의 시작 (칸). 옮겨 읽을 때만 쓴다. */
    static float legacyRightStart(float width, int pos) {
        float free = Math.max(0f, HALF_UNITS - width);
        return HALF_UNITS + free * Math.max(pos, 0) / 100f + Math.min(0, pos) / 100f * HALF_UNITS;
    }

    /** 가로 위치(-100~100)의 줄 위 자리 (칸, 0~10). */
    static float posToUnits(int pos) {
        return HALF_UNITS + pos / 100f * HALF_UNITS;
    }

    /** 왼쪽 묶음 오른쪽 경계(칸)의 가로 위치: 내림해 그 자리를 넘지 않게. */
    static int leftPosOf(float end) {
        return (int) Math.floor((end - HALF_UNITS) / HALF_UNITS * 100f + 1e-3f);
    }

    /** 오른쪽 묶음 왼쪽 경계(칸)의 가로 위치: 올림해 그 자리보다 왼쪽으로 가지 않게. */
    static int rightPosOf(float start) {
        return (int) Math.ceil((start - HALF_UNITS) / HALF_UNITS * 100f - 1e-3f);
    }

    private int rawConsonantWidth() {
        return clamp(perLayoutInt(balancedConsonantWidthKey(), BALANCED_CONSONANT_WIDTH, widthDefault()),
                balancedWidthMin(), balancedWidthMax());
    }
    private int rawVowelWidth() {
        return clamp(perLayoutInt(balancedVowelWidthKey(), BALANCED_VOWEL_WIDTH, widthDefault()),
                balancedWidthMin(), balancedWidthMax());
    }
    /**
     * 왼쪽 묶음 가로 위치(오른쪽 경계, -100~100). 새 값이 없으면 예전 방식의 값을 지금 폭으로 옮겨 읽고(예전과 같은 자리에 놓인다),
     * 그것도 없으면 기본값(-10).
     */
    private int rawConsonantPos() {
        if (sp.contains(balancedConsonantPosKey())) {
            return clamp(sp.getInt(balancedConsonantPosKey(), 0), BALANCED_POS_MIN, BALANCED_POS_MAX);
        }
        if (!hasLegacyPos(legacyConsonantPosKey(), BALANCED_CONSONANT_POS)) return LEFT_BLOCK_POS_DEFAULT;
        int old = perLayoutInt(legacyConsonantPosKey(), BALANCED_CONSONANT_POS,
                profileValues() ? SPLIT_LEFT_POS_DEFAULT : koreanDubeolsik() ? DUBEOLSIK_CONSONANT_POS_DEFAULT : 50);
        float lw = Math.min(ROW_UNITS, HALF_UNITS * rawConsonantWidth() / 100f);
        float end = Math.min(ROW_UNITS, legacyLeftStart(lw, clamp(old, 0, 200)) + lw);
        return clamp(Math.round((end - HALF_UNITS) / HALF_UNITS * 100f), BALANCED_POS_MIN, BALANCED_POS_MAX);
    }
    /** 오른쪽 묶음 가로 위치(왼쪽 경계, -100~100). 새 값이 없으면 예전 방식의 값을 옮겨 읽고, 그것도 없으면 기본값(10). */
    private int rawVowelPos() {
        if (sp.contains(balancedVowelPosKey())) {
            return clamp(sp.getInt(balancedVowelPosKey(), 0), BALANCED_POS_MIN, BALANCED_POS_MAX);
        }
        if (!hasLegacyPos(legacyVowelPosKey(), BALANCED_VOWEL_POS)) return RIGHT_BLOCK_POS_DEFAULT;
        int old = perLayoutInt(legacyVowelPosKey(), BALANCED_VOWEL_POS,
                profileValues() ? SPLIT_RIGHT_POS_DEFAULT : koreanDubeolsik() ? DUBEOLSIK_VOWEL_POS_DEFAULT : 50);
        float rw = Math.min(ROW_UNITS, HALF_UNITS * rawVowelWidth() / 100f);
        float start = legacyRightStart(rw, clamp(old, -100, 100));
        return clamp(Math.round((start - HALF_UNITS) / HALF_UNITS * 100f), BALANCED_POS_MIN, BALANCED_POS_MAX);
    }

    /**
     * 자·모음 균형 배열·분리 키보드의 두 묶음 {왼쪽 시작, 왼쪽 폭, 오른쪽 시작, 오른쪽 폭} (칸 단위, 줄 전체 10칸).
     * 폭은 자기 절반의 %라 100을 넘으면 다른 쪽 절반으로 넘어가고, 가로 위치도 왼쪽 묶음은 100 넘게·오른쪽 묶음은 0 아래로
     * 다른 쪽 절반으로 옮길 수 있다. 다만 두 묶음이 겹치지 않게, 각 묶음은 다른 묶음이 자기 절반 안에서 차지한 자리까지만 쓴다
     * (넘으면 먼저 그 자리까지로 옮기고, 그래도 안 되면 폭을 줄인다). 줄 밖으로도 나가지 않는다.
     */
    public float[] balancedExtents() {
        float lw = Math.min(ROW_UNITS, HALF_UNITS * rawConsonantWidth() / 100f);
        float rw = Math.min(ROW_UNITS, HALF_UNITS * rawVowelWidth() / 100f);
        float ls = Math.max(0f, Math.min(ROW_UNITS - lw, posToUnits(rawConsonantPos()) - lw));
        float rs = Math.max(0f, Math.min(ROW_UNITS - rw, posToUnits(rawVowelPos())));
        // 다른 묶음이 자기 절반 안에서 차지한 자리: 왼쪽 묶음은 그 앞까지, 오른쪽 묶음은 그 뒤부터만 쓸 수 있다.
        float leftHalfEnd = Math.min(HALF_UNITS, ls + lw), rightHalfStart = Math.max(HALF_UNITS, rs);
        lw = Math.min(lw, rightHalfStart);
        ls = Math.max(0f, Math.min(ls, rightHalfStart - lw));
        rw = Math.min(rw, ROW_UNITS - leftHalfEnd);
        rs = Math.min(Math.max(rs, leftHalfEnd), ROW_UNITS - rw);
        return new float[]{ls, lw, rs, rw};
    }

    /** 폭·위치 값으로 두 묶음의 자리 {왼쪽 시작, 왼쪽 폭, 오른쪽 시작, 오른쪽 폭}: 줄 안으로만 맞추고 서로는 보지 않는다. */
    private static float[] rowFitExtents(int cw, int cp, int vw, int vp) {
        float lw = Math.min(ROW_UNITS, HALF_UNITS * cw / 100f), rw = Math.min(ROW_UNITS, HALF_UNITS * vw / 100f);
        float ls = Math.max(0f, Math.min(ROW_UNITS - lw, posToUnits(cp) - lw));
        float rs = Math.max(0f, Math.min(ROW_UNITS - rw, posToUnits(vp)));
        return new float[]{ls, lw, rs, rw};
    }

    /**
     * 묶음 하나의 폭이나 가로 위치(key)를 from에서 to로 바꾸려 할 때 실제로 줄 값: 다른 묶음은 지금 자리 그대로 두고,
     * 두 묶음 사이의 빈 자리 안에서 to에 가장 가까운 값 (from 쪽으로 물러서며 찾는다). 다른 묶음은 밀려나지 않는다.
     * 묶음 값이 아니면 to를 그대로 돌려준다.
     */
    public int fitBlockValue(String key, int from, int to) {
        int which = key.equals(balancedConsonantWidthKey()) ? 0 : key.equals(balancedConsonantPosKey()) ? 1
                : key.equals(balancedVowelWidthKey()) ? 2 : key.equals(balancedVowelPosKey()) ? 3 : -1;
        if (which < 0) return to;
        // 지금 보이는 자리에서 출발한다 (예전에 겹치게 저장된 값이 남아 있어도 보이는 자리는 겹치지 않는다).
        int[] v = {balancedConsonantWidth(), balancedConsonantPos(), balancedVowelWidth(), balancedVowelPos()};
        int step = to >= from ? -1 : 1;
        for (int t = to; ; t += step) {
            v[which] = t;
            float[] e = rowFitExtents(v[0], v[1], v[2], v[3]);
            if (e[0] + e[1] <= e[2] + 1e-4f) return t;
            if (t == from) return from;
        }
    }

    /** 오른쪽(모음) 묶음의 폭: 오른쪽 절반을 꽉 채우는 폭의 % (100이면 꽉 참, 넘으면 왼쪽 절반으로 넘어간다). 다른 묶음에 막히면 줄인 값. */
    public int balancedVowelWidth() {
        int raw = rawVowelWidth();
        float w = balancedExtents()[3];
        return Math.abs(w - HALF_UNITS * raw / 100f) < 1e-4f ? raw : (int) Math.floor(w / HALF_UNITS * 100f + 1e-3f);
    }
    /** 오른쪽(모음) 묶음의 가로 위치 (0 = 오른쪽 절반의 왼쪽 끝, 50 = 가운데, 100 = 오른쪽 끝, 0 아래면 왼쪽 절반으로). 막히면 옮긴 값. */
    public int balancedVowelPos() {
        int raw = rawVowelPos();
        float[] e = balancedExtents();
        return Math.abs(e[2] - posToUnits(raw)) < 1e-4f ? raw : rightPosOf(e[2]);
    }
    /** 왼쪽(자음) 묶음의 폭: 왼쪽 절반을 꽉 채우는 폭의 % (넘으면 오른쪽 절반으로 넘어간다). 다른 묶음에 막히면 줄인 값. */
    public int balancedConsonantWidth() {
        int raw = rawConsonantWidth();
        float w = balancedExtents()[1];
        return Math.abs(w - HALF_UNITS * raw / 100f) < 1e-4f ? raw : (int) Math.floor(w / HALF_UNITS * 100f + 1e-3f);
    }
    /** 왼쪽(자음) 묶음의 가로 위치 (0 = 왼쪽 끝, 50 = 가운데, 100 = 가운데 선 쪽 끝, 100 넘으면 오른쪽 절반으로). 막히면 옮긴 값. */
    public int balancedConsonantPos() {
        int raw = rawConsonantPos();
        float[] e = balancedExtents();
        return Math.abs(e[0] + e[1] - posToUnits(raw)) < 1e-4f ? raw : leftPosOf(e[0] + e[1]);
    }
    /** 색 정렬: Shift·⌫·기호 쪽 넘김 키는 글자 키 색, 스페이스바는 기능키 색 (격자 정렬과 상관없이). */
    public boolean gridColors() { return sp.getBoolean(GRID_COLORS, false); }
    /** 한글 자판이 NewSwipe 단모음인지. */
    public boolean koreanD7() { return KOREAN_LAYOUT_D7.equals(koreanLayoutValue()); }
    /** 한글 자판이 NewSwipe 배열(NewSwipe 단모음)인지: Shift 자리가 없고, ㅂ·ㅈ·ㄷ·ㄱ를 오른쪽으로 밀어 ㅍ·ㅊ·ㅌ·ㅋ을 입력한다. */
    public boolean koreanNewSwipe() { return koreanD7(); }
    /** 한글 자판이 표준 두벌식(ㅂㅈㄷㄱㅅㅛㅕㅑㅐㅔ …, Shift 있음)인지. */
    public boolean koreanDubeolsik() { return KOREAN_LAYOUT_DUBEOLSIK.equals(koreanLayoutValue()); }
    public boolean enterKeyHidden() { return sp.getBoolean(ENTER_KEY_HIDDEN, false); }
    public boolean modeKeyHidden() { return sp.getBoolean(MODE_KEY_HIDDEN, false); }
    public boolean languageKeyHidden() { return sp.getBoolean(LANGUAGE_KEY_HIDDEN, false); }
    public boolean koreanShiftHidden() {
        // 두벌식은 쌍자음·ㅒ·ㅖ에 Shift를 쓰므로 기본으로 보이고, 원하면 없앨 수 있다.
        return koreanDubeolsik() ? sp.getBoolean(DUBEOLSIK_SHIFT_HIDDEN, false) : sp.getBoolean(KOREAN_SHIFT_HIDDEN, true);
    }
    /** 영어 자판의 글자 키를 아래로 밀면 대문자를 입력하는지. */
    public boolean englishSwipeUpper() { return sp.getBoolean(ENGLISH_SWIPE_UPPER, false); }
    /**
     * 이 보기의 자판을 자·모음 균형 배열로 가운데에서 나누는지 (분리 키보드가 아니고, 한 손 모드가 아닐 때).
     * 영어·기호 자판은 따라가기면 한글 자판의 균형 배열을 따른다 (boardView).
     */
    public boolean boardBalanced() {
        return !oneHandView && !profileValues() && balancedLayoutSetting();
    }

    /** 영어 자판을 자·모음 균형 배열로 가운데에서 나누는지 (영어 자판의 상세 배열, 따라가기면 한글 자판의 것). */
    public boolean englishBalanced() { return englishView().boardBalanced(); }
    /** 한글 자판에서 Shift 키를 껐을 때 그 자리에 Fn 키를 놓는지. */
    public boolean koreanShiftFn() { return sp.getBoolean(KOREAN_SHIFT_FN, false); }
    /** 글자 자판의 기호 키로 기호 자판 대신 3×4 숫자 패드를 여는지. */
    public boolean numberPadForSymbols() { return sp.getBoolean(NUMBER_PAD_SYMBOLS, false); }

    // 길게 누르기 문자 편집. 값은 글자들을 줄바꿈으로 이은 문자열이며, 빈 문자열은 "없음"이다.
    private static String popupKey(String group, String label) { return "popup_" + group + "_" + label; }

    /** 사용자가 고친 길게 누르기 문자. 고친 적이 없으면 null. */
    public String[] popupOverride(String group, String label) {
        String v = sp.getString(popupKey(group, label), null);
        if (v == null) return null;
        return v.isEmpty() ? new String[0] : v.split("\n");
    }

    public void setPopupOverride(String group, String label, String[] items) {
        // 새로 정했으면 '없음'으로 바꿀 때 넣어 둔 문자는 더 쓰지 않는다.
        sp.edit().putString(popupKey(group, label), String.join("\n", items)).remove(keptPopupKey(group, label)).apply();
    }

    // 길게 눌러 연속 입력할 글자. 키는 "repeat_<자판>_<글자>"이고, 켠 글자만 true로 저장한다.
    private static String repeatKey(String group, String label) { return "repeat_" + group + "_" + label; }

    public boolean repeatChar(String group, String label) { return sp.getBoolean(repeatKey(group, label), false); }

    public void setRepeatChar(String group, String label, boolean on) {
        if (on) sp.edit().putBoolean(repeatKey(group, label), true).apply();
        else sp.edit().remove(repeatKey(group, label)).apply();
    }

    /** 연속 입력으로 정한 글자들("<자판>_<글자>"). */
    public java.util.Set<String> repeatChars() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet()) {
            if (e.getKey().startsWith("repeat_") && Boolean.TRUE.equals(e.getValue())) out.add(e.getKey().substring(7));
        }
        return out;
    }

    public void resetPopupOverride(String group, String label) {
        sp.edit().remove(popupKey(group, label)).remove(keptPopupKey(group, label)).apply();
    }

    // 길게 누르기를 '없음'으로 바꾸기 전에 정해 두었던 문자. 다시 '문자 입력'을 고르면 되살린다.
    private static String keptPopupKey(String group, String label) { return "popupkept_" + group + "_" + label; }

    /** 길게 누르기를 끄면서 넣어 둔 문자 (없으면 null). */
    public String[] keptPopup(String group, String label) {
        String v = sp.getString(keptPopupKey(group, label), null);
        return v == null || v.isEmpty() ? null : v.split("\n");
    }

    /** 길게 누르기를 '없음'으로 바꾼다. 정해 둔 문자가 있으면 넣어 두었다가 '문자 입력'으로 돌아올 때 되살린다. */
    public void turnOffPopup(String group, String label) {
        String[] now = popupOverride(group, label);
        SharedPreferences.Editor e = sp.edit();
        if (now != null && now.length > 0) e.putString(keptPopupKey(group, label), String.join("\n", now));
        e.putString(popupKey(group, label), "").apply();
    }

    /** '없음'으로 꺼 둔 길게 누르기를 되살린다: 넣어 둔 문자가 있으면 그것, 없으면 기본 문자. */
    public void turnOnPopup(String group, String label) {
        String[] kept = keptPopup(group, label);
        SharedPreferences.Editor e = sp.edit().remove(keptPopupKey(group, label));
        if (kept != null) e.putString(popupKey(group, label), String.join("\n", kept));
        else e.remove(popupKey(group, label));
        e.apply();
    }

    /** 키 그림자. 내 테마를 쓰면 그 테마의 그림자 (키보드 사용자화의 값은 그대로 남는다). */
    public boolean keyShadow() {
        return customThemeOn() ? customShadow() > 0 : sp.getBoolean(KEY_SHADOW, false);
    }
    /** 키 모서리 곡률 dp. 내 테마를 쓰면 그 테마의 곡률. */
    public int keyRadiusDp() {
        if (customThemeOn()) {
            Integer r = themeInt(CustomTheme.RADIUS);
            return CustomTheme.cleanRadius(r != null ? r : CustomTheme.DEFAULT.radiusDp);
        }
        return clamp(sp.getInt(KEY_RADIUS, 7), 0, 24);
    }
    /** 키 그림자 세기 %. 내 테마를 쓰면 그 테마의 세기. */
    public int keyShadowStrength() {
        int s = customThemeOn() ? customShadow() : 0;
        return s > 0 ? s : sp.getInt(KEY_SHADOW_STRENGTH, 50);
    }
    /** 쓰고 있는 내 테마의 그림자 세기 ({@link CustomTheme#shadow}와 같은 값): 곡률·그림자만 볼 때 테마 전체를 풀지 않는다. */
    private int customShadow() {
        Integer s = themeInt(CustomTheme.SHADOW);
        return CustomTheme.cleanShadow(s != null ? s : CustomTheme.DEFAULT.shadow);
    }
    /**
     * 내 테마({@link CustomTheme})를 쓰는지. 쓰면 디자인 모드는 기본(NewSwipe)으로 보고 Neumorphism·Metro·Nothing은 꺼진 것으로 읽는다
     * (저장된 모드 값은 그대로 두어 내 테마를 끄면 돌아온다).
     */
    public boolean customThemeOn() { return sp.getBoolean(THEME_CUSTOM, false); }
    /** 쓰고 있는 내 테마의 보관함 id (ThemeLibrary, 없으면 ""). */
    public String customThemeId() { return sp.getString(THEME_CUSTOM_ID, ""); }
    /** 쓰고 있는 내 테마. 쓰지 않으면 null. 없거나 잘못된 값은 기본값으로 읽는다. */
    public CustomTheme customTheme() {
        if (!customThemeOn()) return null;
        // 설정 파일 전체를 복사하지 않고 값 이름마다 읽는다 (키보드가 자주 부른다). 타입이 다르면 없는 것으로 (기본값).
        return CustomTheme.from(new CustomTheme.Source() {
            @Override
            public Integer intValue(String k) {
                return themeInt(k);
            }

            @Override
            public Boolean boolValue(String k) {
                if (!sp.contains(k)) return null;
                boolean a = sp.getBoolean(k, false), b = sp.getBoolean(k, true);
                return a == b ? a : null;   // 기본값에 따라 달라지면 Boolean이 아니다
            }
        });
    }
    /** 내 테마의 정수 값 하나. 없거나 타입이 다르면 null. */
    private Integer themeInt(String k) {
        if (!sp.contains(k)) return null;
        // SafePrefs는 타입이 다르면 기본값을 돌려준다: 저장되지 않는 값(색은 늘 불투명)을 기본값으로 주어 가려낸다.
        int v = sp.getInt(k, Integer.MIN_VALUE);
        return v == Integer.MIN_VALUE ? null : v;
    }
    /** Neumorphism 모드. Nothing 모드나 내 테마가 켜져 있으면 쓰이지 않는다 (Metro가 켜져 있을 때는 부르는 쪽이 따로 거른다). */
    public boolean neumorphism() { return sp.getBoolean(NEUMORPHISM, false) && !nothing() && !customThemeOn(); }
    /** Metro UI 모드 (실험적). 켜져 있으면 Neumorphism·키 그림자·키 곡률은 쓰이지 않는다. 내 테마를 쓰면 꺼진 것으로 읽는다. */
    public boolean metro() { return sp.getBoolean(METRO, false) && !customThemeOn(); }
    /** Metro UI에서 메인 화면의 메뉴를 Windows Phone 시작 화면처럼 타일로 보이는지 (Metro가 꺼져 있으면 쓰이지 않는다). */
    public boolean metroTiles() { return sp.getBoolean(METRO_TILES, false); }
    /**
     * Nothing 모드: 단색 바탕과 글자, Space Grotesk·Space Mono·Doto 글꼴, 점 행렬, 빨간 신호색 하나 (ui.Nothing).
     * 모드는 하나만 켜지지만, 예전 백업 등으로 함께 켜져 있으면 Metro가 먼저다. 켜져 있으면 Neumorphism·키 그림자는 쓰이지 않는다.
     */
    public boolean nothing() { return sp.getBoolean(NOTHING, false) && !metro() && !customThemeOn(); }
    public boolean suggestWords() { return sp.getBoolean(SUGGEST_WORDS, false); }
    /** 이모지 창을 열 때 커서 앞의 글에 맞는 이모지를 최근 탭 맨 위에 추천하는지. */
    public boolean emojiSuggest() { return sp.getBoolean(EMOJI_SUGGEST, true); }
    public boolean suggestFullBar() { return sp.getBoolean(SUGGEST_FULL_BAR, false); }
    public boolean suggestSpace() { return sp.getBoolean(SUGGEST_SPACE, true); }
    public boolean predictNext() { return sp.getBoolean(PREDICT_NEXT, true); }
    public boolean autoCorrect() { return sp.getBoolean(AUTO_CORRECT, false); }
    public boolean learnWords() { return sp.getBoolean(LEARN_WORDS, true); }
    public boolean confirmLearnedDelete() { return sp.getBoolean(CONFIRM_LEARNED_DELETE, true); }
    public boolean toolbar() { return sp.getBoolean(TOOLBAR, true); }
    public boolean toolbarBottom() { return sp.getBoolean(TOOLBAR_BOTTOM, false); }
    /** 도구 막대 높이 (%). 가로 모드·폴더블 내부 화면 보기에서 따로 정했으면 그 값 (정하기 전에는 세로 모드 값). */
    public int toolbarHeight() {
        int v = clamp(sp.getInt(TOOLBAR_HEIGHT, 100), 70, 150);
        return profileSize() ? clamp(sp.getInt(toolbarHeightKey(), v), 70, 150) : v;
    }
    public int toolButtonSize() { return clamp(sp.getInt(TOOL_BUTTON_SIZE, 100), 70, 150); }

    /** 도구 막대 버튼 배치 {왼쪽, 오른쪽} (ToolbarButtons). */
    public String[][] toolOrder() {
        return com.alternative_studios.newswipe.keyboard.ToolbarButtons.order(sp.getString(TOOL_ORDER, null));
    }

    public void setToolOrder(String[] left, String[] right) {
        sp.edit().putString(TOOL_ORDER, com.alternative_studios.newswipe.keyboard.ToolbarButtons.join(left, right)).apply();
    }

    /** 도구 막대 버튼의 표시 여부를 저장하는 키. */
    public static String toolShownKey(String id) {
        switch (id) {
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.CLIPBOARD: return TOOL_CLIPBOARD;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.EMOJI: return TOOL_EMOJI;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.VOICE: return VOICE_KEY;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.UNDO: return TOOL_UNDO;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.SETTINGS: return TOOL_SETTINGS;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.ONE_HAND: return TOOL_ONE_HAND;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.FLOAT: return TOOL_FLOAT;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.TEXT_EDIT: return TOOL_TEXT_EDIT;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.TRANSLATE: return TOOL_TRANSLATE;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.IMAGE_SEARCH: return TOOL_IMAGE_SEARCH;
            case com.alternative_studios.newswipe.keyboard.ToolbarButtons.HANJA: return TOOL_HANJA;
            default: return TOOL_HIDE;
        }
    }

    public boolean toolShown(String id) {
        if (!toolAvailable(id)) return false;
        // 떠 있는 키보드·텍스트 편집·번역·이미지 검색·한자 버튼은 나중에 생겨, 켜야 보인다.
        return sp.getBoolean(toolShownKey(id), !com.alternative_studios.newswipe.keyboard.ToolbarButtons.FLOAT.equals(id)
                && !com.alternative_studios.newswipe.keyboard.ToolbarButtons.TEXT_EDIT.equals(id)
                && !com.alternative_studios.newswipe.keyboard.ToolbarButtons.TRANSLATE.equals(id)
                && !com.alternative_studios.newswipe.keyboard.ToolbarButtons.IMAGE_SEARCH.equals(id)
                && !com.alternative_studios.newswipe.keyboard.ToolbarButtons.HANJA.equals(id));
    }

    /**
     * 이 판·설정에서 쓸 수 있는 버튼인지. 번역·이미지 검색 버튼은 온라인 기능이라 {@link Edition#online}이 null이면(오프라인 판, 인터넷 연결을 끔)
     * 도구 막대에도, 도구 막대 버튼 사용자화 목록에도 없다.
     */
    public boolean toolAvailable(String id) {
        return !com.alternative_studios.newswipe.keyboard.ToolbarButtons.isOnline(id) || Edition.online(this) != null;
    }

    /** 밀기·길게 누르기의 기능(SwipeAction ID)을 지금 쓸 수 있는지 ({@link #toolAvailable}과 같은 기준). */
    public boolean actionAvailable(String id) {
        return !com.alternative_studios.newswipe.keyboard.SwipeAction.isOnline(id) || Edition.online(this) != null;
    }

    /** 한자 팩을 설치해 두었는지. 없으면 한자 버튼·한자 키는 팩이 필요하다고 알린다. */
    public boolean hanjaInstalled() {
        File dir = filesDir;
        return dir != null && com.alternative_studios.newswipe.cjk.CjkPack.isInstalled(dir, com.alternative_studios.newswipe.cjk.CjkPack.HANJA);
    }

    /** 한자 팩을 설치했다: 도구 막대의 한자 버튼을 켜고 끈 적이 없으면 보인다. */
    public void onHanjaInstalled() {
        if (!sp.contains(TOOL_HANJA)) setToolShown(com.alternative_studios.newswipe.keyboard.ToolbarButtons.HANJA, true);
    }

    /** 한자 팩을 지웠다: 도구 막대의 한자 버튼을 처음처럼 감춘다. */
    public void onHanjaRemoved() {
        sp.edit().remove(TOOL_HANJA).apply();
    }

    /** 번역 엔진 (모르는 값이면 기본 엔진). */
    public String translateEngine() {
        return com.alternative_studios.newswipe.translate.TranslateEngines.orDefault(sp.getString(TRANSLATE_ENGINE, null));
    }

    /** 번역 버튼을 한 번도 켜고 끈 적이 없는지 (번역 엔진의 API 키를 처음 저장할 때 저절로 켜 줄지 정할 때). */
    public boolean translateButtonUntouched() {
        return !sp.contains(TOOL_TRANSLATE);
    }

    /** 즐겨찾는 번역 언어 (늘 하나 이상). 고른 적이 없으면 예전 판의 번역할 언어·내 언어. */
    public java.util.List<String> translateTargets() {
        return com.alternative_studios.newswipe.translate.TranslateTargets.parse(sp.getString(TRANSLATE_TARGETS, null),
                sp.getString(TRANSLATE_MINE, null), sp.getString(TRANSLATE_THEIRS, null));
    }

    public void setTranslateTargets(java.util.List<String> favorites) {
        sp.edit().putString(TRANSLATE_TARGETS, com.alternative_studios.newswipe.translate.TranslateTargets.join(favorites)).apply();
    }

    /** 번역 줄에서 지금 옮기는 언어 (즐겨찾는 언어 가운데 하나). 예전 판에서 방향을 '번역할 언어에서'로 두었으면 내 언어. */
    public String translateTarget() {
        String stored = sp.getString(TRANSLATE_TARGET, null);
        if (stored == null && sp.getInt(TRANSLATE_MODE, 0) == 2) stored = sp.getString(TRANSLATE_MINE, null);
        return com.alternative_studios.newswipe.translate.TranslateTargets.current(stored, translateTargets());
    }

    public void setTranslateTarget(String code) { sp.edit().putString(TRANSLATE_TARGET, code).apply(); }

    public void setToolShown(String id, boolean shown) { sp.edit().putBoolean(toolShownKey(id), shown).apply(); }


    public String themeMode() { return sp.getString(THEME_MODE, THEME_SYSTEM); }
    public String accentMode() { return sp.getString(ACCENT_MODE, ACCENT_CUSTOM); }
    public int accentColor() { return sp.getInt(ACCENT_COLOR, AppTheme.DEFAULT_ACCENT); }


    /** 말풍선의 언어 차례: 네 언어가 모두 한 번씩 든다 (저장된 값에 없거나 모르는 언어는 기본 차례로 채운다). */
    public String[] languageOrder() {
        java.util.List<String> out = new java.util.ArrayList<>();
        String saved = sp.getString(LANGUAGE_ORDER, null);
        if (saved != null) {
            for (String id : saved.split(",")) {
                if (java.util.Arrays.asList(LANGUAGES).contains(id) && !out.contains(id)) out.add(id);
            }
        }
        for (String id : LANGUAGES) if (!out.contains(id)) out.add(id);
        return out.toArray(new String[0]);
    }

    public void setLanguageOrder(String[] order) {
        sp.edit().putString(LANGUAGE_ORDER, String.join(",", order)).apply();
    }

    /** '언어 순서 사용자화' 화면의 값. */
    public void resetLanguageOrder() { sp.edit().remove(LANGUAGE_ORDER).apply(); }
    public int deletePressMs() { return sp.getInt(DELETE_PRESS_MS, 350); }







    // 키·버튼마다 정한 밀기·길게 누르기 기능 (기능키 "fn"·도구 막대 "toolbar"·키보드 밀기 "kb" 등, SwipeSpec).
    // 값은 기능 ID(SwipeAction)이며, 정한 적이 없으면 null이다.
    private static String swipeActionKey(String group, String slot, String dir) {
        return "swipe_" + group + "_" + slot + "_" + dir;
    }

    public String swipeActionOverride(String group, String slot, String dir) {
        return sp.getString(swipeActionKey(group, slot, dir), null);
    }

    public void setSwipeActionOverride(String group, String slot, String dir, String actionId) {
        sp.edit().putString(swipeActionKey(group, slot, dir), actionId).apply();
    }

    public void resetSwipeActionOverride(String group, String slot, String dir) {
        sp.edit().remove(swipeActionKey(group, slot, dir)).apply();
    }


    // 글자 키를 밀어 입력할 글자 (키·방향마다). 값은 입력할 글자이며, 빈 문자열은 "없음"이다.
    private static String swipeCustomKey(String group, String label, String dir) {
        return "swipe_custom_" + group + "_" + label + "_" + dir;
    }

    /** 사용자가 정한 스와이프 글자. 정한 적이 없으면 null, "없음"이면 빈 문자열. */
    public String swipeCustomOverride(String group, String label, String dir) {
        return sp.getString(swipeCustomKey(group, label, dir), null);
    }

    public void setSwipeCustomOverride(String group, String label, String dir, String value) {
        sp.edit().putString(swipeCustomKey(group, label, dir), value).apply();
    }

    public void resetSwipeCustomOverride(String group, String label, String dir) {
        sp.edit().remove(swipeCustomKey(group, label, dir)).apply();
    }

    // 겹받침 스와이프 편집. 값은 겹받침 한 글자이며, 빈 문자열은 "없음"이다.
    private static String swipeFinalKey(char consonant, String dir) {
        return "swipe_final_" + consonant + "_" + dir;
    }

    /** 예전 '겹받침 편집'에서 고른 값 (예전 설정을 옮길 때만 읽는다, LegacySwipeSettings). 없으면 null, "없음"이면 빈 문자열. */
    public String swipeFinalOverride(char consonant, String dir) {
        return sp.getString(swipeFinalKey(consonant, dir), null);
    }

    // 조합형 이중모음 밀어서 입력 편집. 값은 이중모음 한 글자이며, 빈 문자열은 "없음"이다.
    private static String swipeVowelKey(char vowel, String dir) {
        return "swipe_vowel_" + vowel + "_" + dir;
    }

    /** 예전 '조합형 이중모음 편집'에서 고른 값 (예전 설정을 옮길 때만 읽는다). 없으면 null, "없음"이면 빈 문자열. */
    public String swipeVowelOverride(char vowel, String dir) {
        return sp.getString(swipeVowelKey(vowel, dir), null);
    }

    public boolean korean() { return !"en".equals(sp.getString(LANGUAGE, "ko")); }

    /** 마지막으로 쓴 언어: "ko" | "en" | "ja" | "zh". */
    /** 한국어 자판을 쓰는지. 저장된 값이 둘 다 꺼져 있으면(잘못 가져온 설정 등) 둘 다 켠 것으로 본다. */
    public boolean inputKorean() {
        return sp.getBoolean(INPUT_KO, true) || !sp.getBoolean(INPUT_EN, true);
    }

    /** 영어 자판을 쓰는지. */
    public boolean inputEnglish() {
        return sp.getBoolean(INPUT_EN, true) || !sp.getBoolean(INPUT_KO, true);
    }

    /** 한국어·영어 자판을 켜고 끈다. 둘 다 끌 수는 없다 (둘 다 false면 바꾸지 않는다). */
    public void setInputLanguages(boolean korean, boolean english) {
        if (!korean && !english) return;
        sp.edit().putBoolean(INPUT_KO, korean).putBoolean(INPUT_EN, english).apply();
    }

    /** 이 언어("ko"·"en"·"ja"·"zh")를 켰는지. 일본어·중국어는 실험실 스위치만 보며, 사전 팩이 있는지는 따로 본다. */
    public boolean languageOn(String id) {
        if ("ko".equals(id)) return inputKorean();
        if ("en".equals(id)) return inputEnglish();
        return cjkEnabled(id);
    }

    /** 켠 언어가 하나뿐인지. */
    public boolean singleLanguage() {
        int n = 0;
        for (String id : LANGUAGES) if (languageOn(id)) n++;
        return n <= 1;
    }

    /**
     * 첫 시작 가이드에서 입력 언어를 고른 뒤 맨 아래 줄 기능키의 기본값을 맞춘다. 언어가 하나뿐이면 지구본 키 대신
     * 그 자리에 이모지 키를 놓고, 둘 이상이면 처음 기본값(지구본 키)으로 둔다. 가이드에서만 부른다 (사용자가 바꾼 값을 덮으므로).
     */
    public void applyLanguageKeyDefault() {
        SharedPreferences.Editor e = sp.edit();
        if (singleLanguage()) {
            String[] order = com.alternative_studios.newswipe.keyboard.BottomKeys.DEFAULT_ORDER.clone();
            int globe = java.util.Arrays.asList(order).indexOf(com.alternative_studios.newswipe.keyboard.BottomKeys.GLOBE);
            int emoji = java.util.Arrays.asList(order).indexOf(com.alternative_studios.newswipe.keyboard.BottomKeys.EMOJI);
            order[globe] = com.alternative_studios.newswipe.keyboard.BottomKeys.EMOJI;
            order[emoji] = com.alternative_studios.newswipe.keyboard.BottomKeys.GLOBE;
            e.putString(BOTTOM_KEY_ORDER, com.alternative_studios.newswipe.keyboard.BottomKeys.join(order))
                    .putBoolean(LANGUAGE_KEY_HIDDEN, true).putBoolean(BOTTOM_EMOJI_KEY, true);
        } else {
            e.remove(BOTTOM_KEY_ORDER).remove(LANGUAGE_KEY_HIDDEN).remove(BOTTOM_EMOJI_KEY);
        }
        e.apply();
    }

    public String language() {
        String l = sp.getString(LANGUAGE, "ko");
        return "en".equals(l) || "ja".equals(l) || "zh".equals(l) ? l : "ko";
    }

    public void setLanguage(String lang) {
        sp.edit().putString(LANGUAGE, lang).apply();
    }

    /** 실험실에서 이 언어(ja·zh)의 자판을 켰는지. 사전 팩이 있는지는 따로 본다. */
    public boolean cjkEnabled(String lang) { return sp.getBoolean(CJK_PREFIX + lang, false); }

    public void setCjkEnabled(String lang, boolean on) { sp.edit().putBoolean(CJK_PREFIX + lang, on).apply(); }

    public boolean jaHalfSpace() { return sp.getBoolean(CJK_JA_HALF_SPACE, false); }

    public int jaHeight() {
        return clamp(sp.getInt(CJK_JA_HEIGHT, CJK_JA_HEIGHT_DEFAULT), CJK_JA_HEIGHT_MIN, CJK_JA_HEIGHT_MAX);
    }

    /** 12키 플릭 기능키 자리 (CJK_JA_FN_ORDER). 값이 U·E·S·L을 한 번씩 담지 않으면 기본값을 쓴다. */
    public String jaFnOrder() { return validJaFnOrder(sp.getString(CJK_JA_FN_ORDER, JA_FN_ORDER_DEFAULT)); }

    public static String validJaFnOrder(String v) {
        if (v == null || v.length() != 4) return JA_FN_ORDER_DEFAULT;
        for (char c : JA_FN_ORDER_DEFAULT.toCharArray()) if (v.indexOf(c) < 0) return JA_FN_ORDER_DEFAULT;
        return v;
    }

    public boolean jaQwerty() { return JA_QWERTY.equals(sp.getString(CJK_JA_LAYOUT, JA_FLICK)); }

    public String recentEmoji() { return sp.getString(RECENT_EMOJI, ""); }

    public void setRecentEmoji(String value) {
        sp.edit().putString(RECENT_EMOJI, value).apply();
    }

    public String pinnedEmoji() { return sp.getString(PINNED_EMOJI, ""); }

    public void setPinnedEmoji(String value) {
        sp.edit().putString(PINNED_EMOJI, value).apply();
    }
}
