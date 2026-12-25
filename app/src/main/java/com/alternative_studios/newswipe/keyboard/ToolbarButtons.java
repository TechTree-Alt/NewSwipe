package com.alternative_studios.newswipe.keyboard;

import com.alternative_studios.newswipe.L;
import java.util.ArrayList;
import java.util.List;

/**
 * 도구 막대 버튼의 순서와 붙는 쪽(왼쪽·오른쪽). 표시 여부는 버튼마다 따로 저장한다 (Prefs).
 * 순서는 "왼쪽 버튼들|오른쪽 버튼들" 꼴로, 각 쪽은 버튼 ID를 쉼표로 이어 저장한다.
 * 추천 단어는 왼쪽 버튼들 오른쪽에 뜨고, 추천이 떠 있는 동안 오른쪽 버튼들은 접힌다.
 */
public final class ToolbarButtons {
    public static final String CLIPBOARD = "clipboard", EMOJI = "emoji", VOICE = "voice", UNDO = "undo",
            SETTINGS = "settings", HIDE = "hide", ONE_HAND = "onehand", FLOAT = "float", TEXT_EDIT = "textedit",
            TRANSLATE = "translate", IMAGE_SEARCH = "imagesearch", HANJA = "hanja";
    /** 기본 배치. */
    public static final String[] DEFAULT_LEFT = {CLIPBOARD, EMOJI, VOICE, UNDO, TEXT_EDIT, TRANSLATE, IMAGE_SEARCH, HANJA};
    public static final String[] DEFAULT_RIGHT = {ONE_HAND, FLOAT, SETTINGS, HIDE};
    /** 모든 버튼. 번역·이미지 검색 버튼은 온라인 기능이라 판·설정에 따라 쓸 수 없을 수 있고, 한자 버튼은 한자 팩이 있어야 한다 (Prefs.toolAvailable). */
    public static final String[] ALL = {CLIPBOARD, EMOJI, VOICE, UNDO, TEXT_EDIT, TRANSLATE, IMAGE_SEARCH, HANJA, ONE_HAND, FLOAT, SETTINGS, HIDE};

    private ToolbarButtons() {
    }

    /** 편집 화면에 보이는 이름. */
    public static String label(String id) {
        switch (id) {
            case CLIPBOARD: return L.t("클립보드 버튼", "Clipboard button");
            case EMOJI: return L.t("이모지 버튼", "Emoji button");
            case VOICE: return L.t("음성 입력 버튼", "Voice input button");
            case UNDO: return L.t("실행 취소 버튼", "Undo button");
            case SETTINGS: return L.t("설정 버튼", "Settings button");
            case HIDE: return L.t("키보드 숨기기 버튼", "Hide keyboard button");
            case ONE_HAND: return L.t("한 손 모드 버튼", "One-handed mode button");
            case FLOAT: return L.t("떠 있는 키보드 버튼", "Floating keyboard button");
            case TEXT_EDIT: return L.t("텍스트 편집 버튼", "Text editing button");
            case TRANSLATE: return L.t("번역 버튼", "Translate button");
            case IMAGE_SEARCH: return L.t("이미지 검색 버튼", "Image search button");
            case HANJA: return L.t("한자 버튼", "Hanja button");
            default: return id;
        }
    }

    /** 편집 화면에 보이는 작은 설명. 없으면 null. */
    public static String hint(String id) {
        switch (id) {
            case VOICE: return L.t("기기의 음성 입력(예: Google 음성 입력)을 사용합니다.", "Uses your device's voice input (e.g. Google voice typing).");
            case UNDO: return L.t("입력란에 Ctrl+Z를 보냅니다. 앱이 지원하면 방금 한 입력이나 지우기를 되돌립니다.", "Sends Ctrl+Z to the field. If the app supports it, undoes what you just typed or deleted.");
            case HIDE: return L.t("외장 키보드 연결로 도구 막대만 보일 때는 '키보드 보이기' 버튼으로 바뀌어 자판 전체를 엽니다.", "When a physical keyboard is connected and only the toolbar is shown, it flips into a 'Show keyboard' button. Tap it to show the whole keyboard.");
            case ONE_HAND: return L.t("누르면 한 손 모드를 켜고 끕니다. 왼쪽·오른쪽으로 밀면 그쪽 한 손 모드가 됩니다.", "Tap to turn one-handed mode on or off. Swipe left or right to shift it to that side.");
            case FLOAT: return L.t("누르면 키보드를 화면 위에 띄우고, 다시 누르면 원래대로 돌아옵니다.", "Tap to float the keyboard over the screen; tap again to dock it.");
            case TEXT_EDIT: return L.t("커서 이동·선택·복사·붙여넣기 버튼이 모인 텍스트 편집 창을 엽니다.", "Opens the text editing panel with buttons to move the cursor, select, copy and paste.");
            case TRANSLATE: return L.t("번역 줄을 엽니다. 입력한 글을 번역해 입력란에 넣습니다 (Microsoft Translator 또는 DeepL API 키 필요).", "Opens the translation bar. What you type is translated and put into the field (needs a Microsoft Translator or DeepL API key).");
            case IMAGE_SEARCH: return L.t("도구 막대에 이미지 검색창을 엽니다 (DuckDuckGo). 이미지를 누르면 붙여 넣고, 길게 누르면 기기에 저장합니다.", "Opens an image search box in place of the toolbar. Type a search and press Enter to see results in place of the keys; tap an image to paste it into the field, or long-press it to save the original to your device (DuckDuckGo).");
            case HANJA: return L.t("커서 앞의 단어나 선택한 한글을 한자로 바꿉니다.", "Converts the word before the cursor, or the selected Korean text, to Hanja.");
            default: return null;
        }
    }

    public static int icon(String id) {
        switch (id) {
            case CLIPBOARD: return Icons.CLIPBOARD;
            case EMOJI: return Icons.EMOJI;
            case VOICE: return Icons.MIC;
            case UNDO: return Icons.UNDO;
            case SETTINGS: return Icons.SETTINGS;
            case ONE_HAND: return Icons.ONE_HAND;
            case FLOAT: return Icons.FLOAT;
            case TEXT_EDIT: return Icons.TEXT_EDIT;
            case TRANSLATE: return Icons.TRANSLATE;
            case IMAGE_SEARCH: return Icons.IMAGE_SEARCH;
            case HANJA: return Icons.HANJA;
            default: return Icons.HIDE;
        }
    }

    /**
     * 저장된 배치(없으면 null)를 {왼쪽, 오른쪽}으로 풀어낸다. 모르는 ID와 중복은 버리고,
     * 빠진 버튼은 기본으로 붙던 쪽 끝에 붙인다. 그래서 결과에는 언제나 모든 버튼이 한 번씩 들어 있다.
     */
    public static String[][] order(String stored) {
        List<String> left = new ArrayList<>(), right = new ArrayList<>();
        if (stored != null) {
            String[] sides = stored.split("\\|", -1);
            for (int s = 0; s < Math.min(2, sides.length); s++) {
                for (String id : sides[s].split(",")) {
                    id = id.trim();
                    if (isKnown(id) && !left.contains(id) && !right.contains(id)) (s == 0 ? left : right).add(id);
                }
            }
        }
        for (String id : DEFAULT_LEFT) if (!left.contains(id) && !right.contains(id)) left.add(id);
        for (String id : DEFAULT_RIGHT) if (!left.contains(id) && !right.contains(id)) right.add(id);
        return new String[][]{left.toArray(new String[0]), right.toArray(new String[0])};
    }

    public static String join(String[] left, String[] right) {
        return String.join(",", left) + "|" + String.join(",", right);
    }

    /** 인터넷을 쓰는 버튼인지 ({@link com.alternative_studios.newswipe.Edition#online}이 없으면 쓸 수 없다). */
    public static boolean isOnline(String id) {
        return TRANSLATE.equals(id) || IMAGE_SEARCH.equals(id);
    }

    public static boolean isKnown(String id) {
        for (String k : ALL) if (k.equals(id)) return true;
        return false;
    }
}
