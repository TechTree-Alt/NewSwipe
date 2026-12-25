package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Intent;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.hangul.HangulComposer;
import com.alternative_studios.newswipe.keyboard.BottomKeys;
import com.alternative_studios.newswipe.keyboard.FinalSwipes;
import com.alternative_studios.newswipe.keyboard.FnKeyActions;
import com.alternative_studios.newswipe.keyboard.FunctionSwipes;
import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.Key;
import com.alternative_studios.newswipe.keyboard.KeyboardLayout;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.keyboard.LongPressActions;
import com.alternative_studios.newswipe.keyboard.LongSwipes;
import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.keyboard.SwipeCustom;
import com.alternative_studios.newswipe.keyboard.SwipeSpec;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;
import com.alternative_studios.newswipe.keyboard.ToolbarSwipes;
import com.alternative_studios.newswipe.keyboard.VowelSwipes;
import com.alternative_studios.newswipe.ui.NeuUi;
import com.alternative_studios.newswipe.ui.ExpressiveChoiceButton;
import com.alternative_studios.newswipe.ui.IconButton;
import com.alternative_studios.newswipe.ui.Ui;

/**
 * '키보드 사용자화'에서 미리보기의 키·도구 막대 버튼·도구 막대를 눌렀을 때 그 위에 뜨는 편집 칸.
 * 고른 것 하나의 누르기·길게 누르기·위아래 왼쪽 오른쪽 밀기·길게 눌러 연속 입력을 한곳에서 바꾼다.
 * <p>
 * 모든 방향의 글자·기능을 키마다 직접 정한다 (정하지 않은 칸은 기본 배치). 칸에 보이는 값은 실제 자판을 만들어 읽은 값이라
 * 키보드에서 일어나는 일과 같다.
 */
final class KeyEditPanel {

    interface Host {
        /** 설정을 다시 읽어 미리보기를 바로 그리고, 고른 키를 새 자판에서 다시 찾아 돌려준다 (없으면 null). */
        Key refreshNow();

        /** 편집 창을 닫는다 (고른 키가 사라지게 바꾼 경우 등). */
        void close();

        /** 크기 설정(prefKey)이 이 칸에서 바뀌었다. */
        void onSizeChanged(String prefKey);
    }

    /** 맨 위 헤더 가운데에 보일 이름 (show()에서 정한다). */
    private String title = "";

    String title() {
        return title;
    }

    private static final int[] DIRS = SwipeCustom.DIRS;   // 위, 아래, 왼쪽, 오른쪽
    private static final int MAX_SWIPE_LENGTH = 8;

    private final Activity a;
    private final Prefs prefs;
    private final Host host;
    private final KeyboardTheme kt;
    private final int textColor, hintColor, accentColor, onAccentColor;
    /** 칸을 이루는 뷰들. */
    private final LinearLayout root;
    /** 설정 화면과 같은 모양의 공통 조각. */
    private final SettingsWidgets widgets;
    /** 손잡이로 바뀔 수 있는 크기 슬라이더: 설정 키 → 값을 다시 읽어 맞추는 일. */
    private final java.util.Map<String, Runnable> sizeSync = new java.util.HashMap<>();

    private KeyboardPreview.Selection sel;
    private Key key;
    /** 고른 키의 자판이 한글인지 (길게 누르기·밀기 설정의 묶음 이름을 정한다). */
    private boolean korean;

    KeyEditPanel(Activity a, Prefs prefs, Host host) {
        this.a = a;
        this.prefs = prefs;
        this.host = host;
        kt = KeyboardTheme.of(a);
        AppTheme colors = AppTheme.of(a);
        textColor = colors.text;
        hintColor = colors.hint;
        accentColor = colors.accent;
        onAccentColor = colors.onAccent;
        // 설정 화면 안에 놓이면 항목 줄을 알려 준다 (설정 검색 결과로 들어왔을 때 이름 글자만이 아니라 줄 전체를 깜빡이게).
        widgets = new SettingsWidgets(a, colors, a instanceof SettingsActivity ? ((SettingsActivity) a)::markItem : null);
        root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
    }

    View view() {
        return root;
    }

    /** 고른 것을 편집하는 칸을 새로 만든다. */
    void show(KeyboardPreview.Selection s, Key k) {
        sel = s;
        key = k;
        korean = s.tab == KeyboardPreview.TAB_KOREAN || s.tab == KeyboardPreview.TAB_SYMBOLS;
        root.removeAllViews();
        sizeSync.clear();
        if (s.kind == KeyboardPreview.SEL_TOOLBAR) buildToolbar();
        else if (s.kind == KeyboardPreview.SEL_TOOL_BUTTON) buildToolButton(s.toolId);
        else if (k.type == Key.CHAR) buildCharKey();
        else buildFunctionKey();
    }

    /** 미리보기 손잡이로 크기가 바뀌었을 때, 이 칸에 같은 값의 슬라이더가 있으면 맞춘다. */
    void syncSize(String prefKey) {
        Runnable r = sizeSync.get(prefKey);
        if (r != null) r.run();
    }

    // ================================================================ 글자 키

    private String slot() {
        return key.slot();
    }

    private String group() {
        return KeyboardLayout.groupOf(korean, slot());
    }

    /** 한글 자판의 한글 자음·모음 키인지. */
    private boolean hangul() {
        return sel.tab == KeyboardPreview.TAB_KOREAN && KeyboardLayout.GROUP_KO.equals(group()) && slot().length() == 1;
    }

    private boolean vowel() {
        return hangul() && HangulComposer.isVowel(slot().charAt(0));
    }

    /** 밀어서 글자 입력을 정할 수 있는 키: 한글·영어 글자 키, 기호 자판의 기호 키, 쉼표·온점 키 (숫자 줄은 밀어서 입력하지 않는다). */
    private boolean swipeEditable() {
        String s = slot();
        if (",".equals(s) || ".".equals(s)) return true;
        String g = group();
        return (KeyboardLayout.GROUP_KO.equals(g) && sel.tab == KeyboardPreview.TAB_KOREAN)
                || (KeyboardLayout.GROUP_EN.equals(g) && sel.tab == KeyboardPreview.TAB_ENGLISH)
                || symbolKey();
    }

    /** 기호 자판의 기호 키인지 (쉼표·온점·숫자 제외): 누르면 입력할 글자를 바꿀 수 있다. */
    private boolean symbolKey() {
        String s = slot();
        return sel.tab == KeyboardPreview.TAB_SYMBOLS && KeyboardLayout.GROUP_SYM.equals(group())
                && !",".equals(s) && !".".equals(s);
    }

    /** 누르면 입력할 글자를 바꿀 수 있는 키: 쉼표·온점 자리의 키와 기호 자판의 기호 키. */
    private boolean tapCharEditable() {
        return ",".equals(slot()) || ".".equals(slot()) || symbolKey();
    }

    private void buildCharKey() {
        String shown = key.label;
        String kind;
        String g = group();
        if (",".equals(slot())) kind = L.t("쉼표 자리의 키 · 모든 자판이 함께 씁니다", "Key in the comma spot · Shared by all keyboards");
        else if (".".equals(slot())) kind = L.t("온점 자리의 키 · 모든 자판이 함께 씁니다", "Key in the period spot · Shared by all keyboards");
        else if (KeyboardLayout.GROUP_NUM.equals(g)) kind = L.t("숫자 줄 · 한글·영어 자판이 함께 씁니다", "Number row · Shared by the Korean and English keyboards");
        else if (KeyboardLayout.GROUP_SYM.equals(g)) kind = L.t("기호 · 같은 기호는 모든 자판이 함께 씁니다", "Symbol · The same symbol is shared by all keyboards");
        else if (vowel()) kind = L.t("한글 모음", "Korean vowel");
        else if (hangul()) kind = L.t("한글 자음", "Korean consonant");
        else kind = L.t("영어 글자", "English letter");
        header(shown, L.t("'" + shown + "' 키", "'" + shown + "' key"), kind);

        // ---- 누르기 (자음·모음 연속 탭처럼 모든 글자 키에 걸리는 설정은 '글자 키' 영역에 있다)
        if (tapCharEditable()) {
            LinearLayout press = section(L.t("누르기", "Tap"));
            press.addView(valueRow(L.t("입력할 글자", "Character to type"), prefs.keyChar(slot()), v -> editSlotChar(slot())));
            if (symbolKey() && !slot().equals(prefs.keyChar(slot()))) {
                press.addView(note(L.t("원래 기호는 '" + slot() + "'입니다. 길게 누르기·밀기 설정은 원래 기호 자리에 저장됩니다.",
                        "The original symbol is '" + slot() + "'. Long-press and swipe settings are saved for the original symbol.")));
            }
            String bottomId = BottomKeys.idOf(key);   // 쉼표·온점 자리의 키
            if (bottomId != null) addBottomHitShrink(press, bottomId);
        }

        // ---- 길게 누르기 (기호 입력 · 연속 입력 · 없음)
        LinearLayout lp = section(L.t("길게 누르기", "Long press"));
        LinearLayout lpBody = new LinearLayout(a);
        lpBody.setOrientation(LinearLayout.VERTICAL);
        LinearLayout modes = Ui.choiceRow(a, new String[]{L.t("기호 입력", "Pick a symbol"), L.t("연속 입력", "Repeat"), L.t("없음", "None")}, longPressMode(), accentColor, onAccentColor,
                textColor, hintColor, 0, i -> {
                    setLongPressMode(i);
                    fillLongPress(lpBody);
                    if (swipePad != null) fillCharPad();   // '밀어서 기호 입력'은 길게 누르기 기호를 쓴다
                });
        if (longDoubled() != null) {
            // 쌍자음·이중모음을 길게 눌러 입력하면 '기호 입력'만 쓸 수 있다: '연속 입력'·'없음'은 흐리게 두고 누르면 이유를 알린다.
            for (int i = 1; i < modes.getChildCount(); i++) {
                View cell = modes.getChildAt(i);
                cell.setAlpha(0.38f);
                cell.setOnClickListener(v -> Toast.makeText(a, vowel()
                        ? L.t("'이중모음 입력'이 길게 누르기로 설정되어 있어 쓸 수 없습니다.", "Unavailable because Y-vowel input is set to long press.")
                        : L.t("'쌍자음 입력'이 길게 누르기로 설정되어 있어 쓸 수 없습니다.", "Unavailable because double consonant input is set to long press."),
                        Toast.LENGTH_SHORT).show());
            }
        }
        lp.addView(modes);
        lp.addView(lpBody);
        fillLongPress(lpBody);

        // ---- 밀기
        if (swipeEditable()) buildCharSwipe();

        resetRow(L.t("'" + shown + "' 키 설정", "'" + shown + "' key settings"), this::resetCharKey);
    }

    /** 쌍자음·이중모음 입력에서 길게 누르기를 골라 이 키를 길게 누르면 맨 앞에 오는 글자 (ㄲ, ㅑ …). 아니면 null. */
    private String longDoubled() {
        return hangul() && KeyboardLayout.GROUP_KO.equals(group()) ? prefs.longPressDoubled(slot()) : null;
    }

    /** 0 = 기호 입력, 1 = 연속 입력, 2 = 없음. */
    private int longPressMode() {
        if (longDoubled() != null) return 0;   // 쌍자음·이중모음 길게 누르기는 늘 '기호 입력'
        if (prefs.repeatChar(group(), slot())) return 1;
        String[] items = currentPopup();
        return items.length == 0 ? 2 : 0;
    }

    /** 길게 눌러 입력할 문자 (고친 것이 있으면 그것, 없으면 기본값). */
    private String[] currentPopup() {
        String[] o = prefs.popupOverride(group(), slot());
        if (o != null) return o;
        String[] d = KeyboardLayout.defaultPopup(korean, prefs, slot(), prefs.periodComma());
        return d == null ? new String[0] : d;
    }

    private void setLongPressMode(int mode) {
        String g = group(), s = slot();
        if (mode == 1) {
            prefs.setRepeatChar(g, s, true);
            refreshKey();
            return;
        }
        prefs.setRepeatChar(g, s, false);
        if (mode == 2) {
            prefs.turnOffPopup(g, s);   // 정해 둔 문자는 넣어 두었다가 '기호 입력'으로 돌아오면 되살린다
        } else {
            String[] o = prefs.popupOverride(g, s);
            if (o != null && o.length == 0) prefs.turnOnPopup(g, s);   // '없음'에서 돌아오면 그전 문자로
            if (currentPopup().length == 0) editPopup();   // 기본 문자가 없는 키(숫자 등)는 바로 적게 한다
        }
        refreshKey();
    }

    /** 미리보기를 지금 설정으로 다시 그리고 고른 키를 새 자판에서 다시 잡는다. */
    private void refreshKey() {
        Key k = host.refreshNow();
        if (k != null) key = k;
    }

    private void fillLongPress(LinearLayout body) {
        body.removeAllViews();
        int mode = longPressMode();
        if (mode == 0) {
            String doubled = longDoubled();
            String[] items = currentPopup();
            if (doubled != null) items = KeyboardLayout.withFirst(doubled, items);
            body.addView(valueRow(L.t("입력할 기호", "Symbols to type"), items.length == 0 ? L.t("없음", "None") : joinItems(items), v -> editPopup()));
            if (doubled != null) {
                body.addView(note(vowel()
                        ? L.t("'이중모음 입력'이 '길게 누르기'를 쓰고 있어 첫 번째 문자는 " + doubled + "(으)로 고정되고, 정한 문자는 그 뒤에 옵니다. 글자 키 설정에서 바꿀 수 있습니다.",
                                "'Y-vowel input' uses 'Long press', so the first character is fixed to " + doubled + " and your characters follow it. You can change this in the letter key settings.")
                        : L.t("'쌍자음 입력'이 '길게 누르기'를 쓰고 있어 첫 번째 문자는 " + doubled + "(으)로 고정되고, 정한 문자는 그 뒤에 옵니다. 글자 키 설정에서 바꿀 수 있습니다.",
                                "'Double consonant input' uses 'Long press', so the first character is fixed to " + doubled + " and your characters follow it. You can change this in the letter key settings.")));
            }
            body.addView(note(L.t("첫 번째 문자는 키 오른쪽 위에 작게 보입니다.", "The first character is shown small at the top right of the key.")
                    + (".".equals(slot()) ? L.t(" 이메일·인터넷 주소 입력란에서는 .com 같은 주소가 대신 나옵니다.", " On email and web address fields, addresses like .com appear instead.") : "")
                    + symbolSwipeText()));
        } else if (mode == 1) {
            body.addView(note(L.t("누르고 있는 동안 이 글자를 반복 입력합니다.", "Keeps typing this character while held down. No characters to pick appear.")
                    + symbolSwipeText()));
        } else {
            body.addView(note(L.t("길게 눌러도 아무것도 하지 않습니다.", "Long press does nothing.") + symbolSwipeText()));
        }
    }

    /** '밀어서 기호 입력'이 이 키에 놓는 기호 (위·아래 중 쓰는 방향). 없으면 null. */
    private String symbolSwipe() {
        int dir = prefs.swipeSymbolDir();
        return dir < 0 || !swipeEditable() ? null : SwipeCustom.symbolSwipe(prefs, korean, slot(), dir, null);
    }

    /** 길게 누르기 안내 뒤에 붙는 '밀어서 기호 입력' 안내 (쓰지 않으면 빈 글). */
    private String symbolSwipeText() {
        String sym = symbolSwipe();
        if (sym == null) return "";
        boolean up = prefs.swipeSymbolDir() == Key.SWIPE_UP;
        return up ? L.t(" '밀어서 기호 입력'을 쓰고 있어 위로 밀면 " + sym + "을(를) 입력합니다.", " 'Swipe for symbols' is on, so swiping up types " + sym + ".")
                : L.t(" '밀어서 기호 입력'을 쓰고 있어 아래로 밀면 " + sym + "을(를) 입력합니다.", " 'Swipe for symbols' is on, so swiping down types " + sym + ".");
    }

    /** '밀어서 기호 입력' 때문에 그 방향이 고정된 이유. */
    private String symbolLockNote(int dir) {
        return dir == Key.SWIPE_UP
                ? L.t("'밀어서 기호 입력'을 쓰고 있어 위쪽은 길게 누르기의 첫 번째 기호로 고정됩니다. 글자 키 설정의 '밀기'에서 바꿀 수 있습니다.",
                        "'Swipe for symbols' is on, so up is fixed to the first long-press symbol. You can change this under Swipe in the letter key settings.")
                : L.t("'밀어서 기호 입력'을 쓰고 있어 아래쪽은 길게 누르기의 첫 번째 기호로 고정됩니다. 글자 키 설정의 '밀기'에서 바꿀 수 있습니다.",
                        "'Swipe for symbols' is on, so down is fixed to the first long-press symbol. You can change this under Swipe in the letter key settings.");
    }

    private static String joinItems(String[] items) {
        boolean single = true;
        for (String it : items) if (it.codePointCount(0, it.length()) != 1) single = false;
        return String.join(single ? " " : ", ", items);
    }

    // ---- 글자 키 밀기

    private LinearLayout swipePad;
    /** 밀기 칸 아래의 고정 안내 (길게 누르기를 바꾸면 '밀어서 기호 입력' 안내가 함께 바뀐다). */
    private LinearLayout swipeNotes;

    private void buildCharSwipe() {
        LinearLayout card = section(L.t("밀기", "Swipe"));
        swipePad = new LinearLayout(a);
        swipePad.setOrientation(LinearLayout.VERTICAL);
        card.addView(swipePad);
        swipeNotes = new LinearLayout(a);
        swipeNotes.setOrientation(LinearLayout.VERTICAL);
        card.addView(swipeNotes);
        fillCharPad();
    }

    private void fillSwipeNotes() {
        swipeNotes.removeAllViews();
        if (symbolSwipe() != null) {
            swipeNotes.addView(note(symbolLockNote(prefs.swipeSymbolDir())));
        }
        if (SwipeCustom.englishUpperSwipe(prefs, korean, slot(), Key.SWIPE_DOWN)) {
            swipeNotes.addView(note(L.t("영어 자판의 '아래로 밀어 대문자 입력'이 켜져 있어 아래쪽은 대문자로 고정됩니다. 글자 키 설정에서 끌 수 있습니다.", "'Swipe down for capitals' on the English keyboard is on, so down is fixed to the capital letter. You can turn it off in the letter key settings.")));
        } else if (SwipeCustom.hangulDownLocked(prefs, korean, slot(), Key.SWIPE_DOWN)) {
            swipeNotes.addView(note(downLockNote()));
        }
    }

    private void refreshCharPad() {
        refreshKey();
        fillCharPad();
    }

    private void fillCharPad() {
        swipePad.removeAllViews();
        String[] labels = new String[4];
        boolean[] on = new boolean[4];
        for (int dir : DIRS) {
            String s = key.swipeText(dir);
            on[dir] = s != null && !s.isEmpty();
            labels[dir] = on[dir] ? s : L.t("없음", "None");
        }
        swipePad.addView(dpad(key.label, labels, on, this::editSwipeText));
        if (swipeNotes != null) fillSwipeNotes();
    }

    /** 쌍자음·이중모음을 아래로 밀기로 입력해 이 키의 아래쪽이 고정된 이유. */
    private String downLockNote() {
        return vowel() ? L.t("'이중모음 입력'이 '아래로 밀기'를 쓰고 있어 아래쪽은 이중모음으로 고정됩니다. 글자 키 설정에서 바꿀 수 있습니다.", "'Y-vowel input' uses 'Swipe down', so down is fixed to the Y-vowel. Turn off 'Swipe down' in the letter key settings to set it.")
                : L.t("'쌍자음 입력'이 '아래로 밀기'를 쓰고 있어 아래쪽은 쌍자음으로 고정됩니다. 글자 키 설정에서 바꿀 수 있습니다.", "'Double consonant input' uses 'Swipe down', so down is fixed to the double consonant. Turn off 'Swipe down' in the letter key settings to set it.");
    }

    private String dialogTitle(int dir) {
        return SwipeCustom.swipeTitle("'" + key.label + "'", dir);
    }

    /** 글자 칸 아래에 놓는 빠른 선택: 이 키에 흔히 두는 글자 (쌍자음·거센소리·겹받침·이중모음, 온점 키는 쉼표, 기호 키는 길게 누르기 문자). */
    private java.util.List<String> suggestions(int dir) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        String def = SwipeCustom.defaultFor(korean, prefs.koreanNewSwipe(), slot(), dir);
        if (def != null) out.add(def);
        if (".".equals(slot())) out.add(",");
        if (",".equals(slot())) out.add(".");
        if (symbolKey()) {   // 기호 키는 길게 눌러 고를 문자(같은 갈래의 기호)를 빠른 선택으로
            for (String p : currentPopup()) if (Prefs.isSingleChar(p)) out.add(p);
        }
        if (hangul()) {
            char c = slot().charAt(0);
            if (vowel()) {
                if (VowelSwipes.iotizedFor(c) != null) out.add(VowelSwipes.iotizedFor(c));
                for (char o : VowelSwipes.optionsFor(c).toCharArray()) out.add(String.valueOf(o));
            } else {
                if (HangulComposer.doubled(c) != 0) out.add(String.valueOf(HangulComposer.doubled(c)));
                if (KeyboardLayout.nsRight(slot()) != null) out.add(KeyboardLayout.nsRight(slot()));
                for (char o : FinalSwipes.options(c).toCharArray()) out.add(String.valueOf(o));
            }
        }
        return new java.util.ArrayList<>(out);
    }

    /** 한 방향에 입력할 글자를 적는다. 아래의 빠른 선택을 누르면 그 글자가 칸에 들어간다. */
    private void editSwipeText(int dir) {
        String g = group(), s = slot();
        if (dir == prefs.swipeSymbolDir() && symbolSwipe() != null) {
            Toast.makeText(a, symbolLockNote(dir), Toast.LENGTH_SHORT).show();
            return;
        }
        if (SwipeCustom.englishUpperSwipe(prefs, korean, s, dir)) {
            Toast.makeText(a, L.t("'아래로 밀어 대문자 입력'이 켜져 있어 아래쪽은 대문자로 고정됩니다.", "'Swipe down for capitals' is on, so down is fixed to the capital letter."),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (SwipeCustom.hangulDownLocked(prefs, korean, s, dir)) {
            Toast.makeText(a, downLockNote(), Toast.LENGTH_SHORT).show();
            return;
        }
        String dirName = SwipeCustom.dirName(dir);
        EditText input = new EditText(a);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MAX_SWIPE_LENGTH)});
        String cur = SwipeCustom.get(prefs, korean, s, dir);
        input.setText(cur == null ? "" : cur);
        input.setSelection(input.getText().length());
        input.setGravity(Gravity.CENTER);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        LinearLayout box = dialogBox(L.t("입력할 글자를 적어 주세요 (최대 " + MAX_SWIPE_LENGTH + "자). 비워 두면 입력하지 않습니다.", "Enter the text to type (up to " + MAX_SWIPE_LENGTH
                + " characters). Leave it empty to type nothing in this direction."));
        box.addView(input);
        java.util.List<String> picks = suggestions(dir);
        if (!picks.isEmpty()) {
            LinearLayout chips = new LinearLayout(a);
            chips.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
            for (String pick : picks) {
                TextView chip = text(pick, 18, accentColor);
                chip.setGravity(Gravity.CENTER);
                chip.setMinWidth(Ui.dp(a, 44));
                chip.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
                chip.setBackground(Ui.ripple(accentColor & 0x00FFFFFF | 0x33000000,
                        Ui.round(accentColor & 0x00FFFFFF | 0x1F000000, Ui.dp(a, 10)), Ui.dp(a, 10)));
                if (NeuUi.on) NeuUi.button(chip, NeuUi.surface, Ui.dp(a, 10));   // Neumorphism: 솟아오른 버튼
                chip.setOnClickListener(v -> {
                    input.setText(pick);
                    input.setSelection(input.getText().length());
                });
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.rightMargin = Ui.dp(a, 6);
                chips.addView(chip, clp);
            }
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            hs.addView(chips);
            box.addView(hs);
        }
        AppDialog d = AppTheme.dialogBuilder(a)
                .setTitle(dialogTitle(dir))
                .setView(box)
                .setPositiveButton(L.t("저장", "Save"), (dlg, w) -> {
                    prefs.setSwipeCustomOverride(g, s, dirName, input.getText().toString());
                    confirmed();
                    refreshCharPad();
                })
                .setNeutralButton(L.t("기본값", "Default"), (dlg, w) -> {
                    prefs.resetSwipeCustomOverride(g, s, dirName);
                    refreshCharPad();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
        showKeyboardFor(d, input);
    }

    /** 길게 눌러 고를 문자를 한 칸에 하나씩 고치는 대화상자 (띄어쓰기가 있는 문장도 한 항목). */
    private void editPopup() {
        String g = group(), s = slot();
        LinearLayout box = dialogBox(L.t("길게 눌렀을 때 나올 문자나 기호를 입력해 주세요. 단어나 문장을 넣어 단축어처럼 쓸 수도 있습니다.",
                "Enter the characters or symbols that appear on long press. You can also enter words or sentences to use them like shortcuts."));
        LinearLayout rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        box.addView(rows);
        for (String item : currentPopup()) addPopupRow(rows, item, false);
        // 입력란이 하나도 없는 채로 대화상자를 띄우면 시스템이 '글자를 칠 수 없는 창'으로 보고 키보드를 막는다.
        if (rows.getChildCount() == 0) addPopupRow(rows, "", true);
        TextView add = text(L.t("+ 문자 추가", "+ Add character"), 15, accentColor);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setPadding(Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 12));
        add.setOnClickListener(v -> addPopupRow(rows, "", true));
        box.addView(add);
        ScrollView scroll = new ScrollView(a);
        com.alternative_studios.newswipe.ui.Metro.scrollIndicator(scroll);   // Metro: WP8처럼 끄는 동안만 보이는 가는 표시
        scroll.addView(box);
        AppDialog d = AppTheme.dialogBuilder(a)
                .setTitle(L.t("'" + key.label + "' 길게 누르기", "Long press '" + key.label + "'"))
                .setView(scroll)
                .setPositiveButton(L.t("저장", "Save"), (dlg, w) -> {
                    java.util.List<String> items = new java.util.ArrayList<>();
                    for (int i = 0; i < rows.getChildCount(); i++) {
                        EditText input = (EditText) ((LinearLayout) rows.getChildAt(i)).getChildAt(0);
                        // 줄바꿈은 저장 형식의 구분자라 넣을 수 없다 (한 줄 입력란이라 보통 들어오지 않는다).
                        String v = input.getText().toString().replace('\n', ' ').replace('\r', ' ').trim();
                        if (!v.isEmpty()) items.add(v);
                    }
                    prefs.setPopupOverride(g, s, items.toArray(new String[0]));
                    prefs.setRepeatChar(g, s, false);
                    confirmed();
                    rebuild();
                })
                .setNeutralButton(L.t("기본값", "Default"), (dlg, w) -> {
                    prefs.resetPopupOverride(g, s);
                    rebuild();
                })
                .setNegativeButton(L.t("취소", "Cancel"), (dlg, w) -> rebuild())
                .show();
        android.view.Window window = d.getWindow();
        if (window != null) {
            // 칸을 더한 뒤에도 키보드가 올라오게 하고, 올라와도 칸이 가려지지 않게 창 크기를 맞춘다.
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
    }

    private void addPopupRow(LinearLayout rows, String value, boolean focus) {
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        EditText input = new EditText(a);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(true);
        input.setHint(L.t("문자 또는 문장", "Character or phrase"));
        input.setText(value);
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int press = (textColor & 0x00FFFFFF) | 0x33000000;
        IconButton remove = new IconButton(a, Icons.CLOSE, hintColor, press, L.t("이 문자 지우기", "Delete this character"));
        remove.setOnClickListener(v -> rows.removeView(row));
        row.addView(remove, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));
        rows.addView(row);
        if (focus) input.requestFocus();
    }

    /** 쉼표·온점 자리의 키가 입력할 한 글자. */
    private void editSlotChar(String slot) {
        EditText input = new EditText(a);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(true);
        boolean bottom = ",".equals(slot) || ".".equals(slot);
        // 쉼표·온점은 코드 포인트 하나(최대 두 칸), 기호 키는 이모지처럼 여러 코드 포인트로 된 한 글자도 된다.
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(bottom ? 2 : 16)});
        input.setText(prefs.keyChar(slot));
        input.setSelection(input.getText().length());
        input.setGravity(Gravity.CENTER);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        LinearLayout box = dialogBox(L.t("한 글자만 입력해 주세요 (예: ? ! …). 길게 누르기·밀기 설정은 그대로 유지됩니다.", "Enter a single character for this key to type (e.g. ? ! …). Long-press and swipe settings stay the same."));
        box.addView(input);
        AppDialog d = AppTheme.dialogBuilder(a)
                .setTitle(",".equals(slot) ? L.t("쉼표 자리의 키", "Key in the comma spot") : ".".equals(slot) ? L.t("온점 자리의 키", "Key in the period spot")
                        : L.t("'" + slot + "' 자리의 키", "Key in the '" + slot + "' spot"))
                .setView(box)
                .setPositiveButton(L.t("저장", "Save"), null)
                .setNeutralButton(L.t("기본값", "Default"), (dlg, w) -> {
                    prefs.setKeyChar(slot, slot);
                    rebuild();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .create();
        d.setOnShowListener(x -> d.getButton(AppDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = input.getText().toString();
            if (!(bottom ? Prefs.isSingleCodePoint(s) : Prefs.isSingleChar(s))) {
                Toast.makeText(a, L.t("공백이 아닌 한 글자만 적어 주세요", "Enter a single character other than a space"), Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.setKeyChar(slot, s);
            d.dismiss();
            confirmed();
            rebuild();
        }));
        d.show();
        showKeyboardFor(d, input);
    }

    private void resetCharKey() {
        String g = group(), s = slot();
        prefs.resetPopupOverride(g, s);
        prefs.setRepeatChar(g, s, false);
        for (int dir : DIRS) prefs.resetSwipeCustomOverride(g, s, SwipeCustom.dirName(dir));
        // 쉼표·온점 자리의 '입력할 글자'도 이 창에 있다.
        if (",".equals(s)) prefs.raw().edit().remove(Prefs.COMMA_CHAR).apply();
        if (".".equals(s)) prefs.raw().edit().remove(Prefs.PERIOD_CHAR).apply();
        String bottomId = BottomKeys.idOf(key);   // 쉼표·온점 자리의 '인식 범위 좁히기'도
        if (bottomId != null) prefs.raw().edit().remove(Prefs.hitShrinkKey(bottomId)).remove(Prefs.hitShrinkPctKey(bottomId)).apply();
        if (symbolKey()) prefs.setKeyChar(s, s);   // 기호 키의 '입력할 글자'도
        rebuild();
    }

    // ================================================================ 기능키

    /** 길게 누르기 칸 (LongPressActions), 밀기 칸 (FunctionSwipes). 없으면 -1. */
    private int lpSlot() {
        return LongPressActions.slotOf(key.type);
    }

    private int fnSlot() {
        return FunctionSwipes.slotOf(key.type);
    }

    private String functionName() {
        if (key.type == Key.FUNCTION) return L.t("Fn 키", "Fn key");
        if (key.type == Key.SPACE) return L.t("스페이스바 (␣)", "Space bar (␣)");
        int lp = lpSlot();
        if (lp >= 0) return LongPressActions.SPEC.cardTitle(lp);
        int fn = fnSlot();
        return fn >= 0 ? FunctionSwipes.SPEC.cardTitle(fn) : L.t("기능키", "Function keys");
    }

    /** 네 방향 판 가운데에 쓰는 짧은 이름. */
    private String shortName() {
        switch (key.type) {
            case Key.SPACE: return "␣";
            case Key.DELETE: return "⌫";
            case Key.ENTER: return "↵";
            case Key.SHIFT: return "⇧";
            case Key.LANGUAGE: return "🌐︎";
            case Key.EMOJI:
            case Key.EMOJI_KEY: return "☺";
            case Key.CLIPBOARD: return "📋︎";
            case Key.CURSOR_PAD: return "✥";
            case Key.VOICE: return "🎤︎";
            case Key.HANJA: return "字";
            default: return key.label == null || key.label.isEmpty() ? L.t("키", "Keys") : key.label;
        }
    }

    private void buildFunctionKey() {
        String name = functionName();
        header(null, name, null);
        if (key.type == Key.FUNCTION) {
            buildFnKey();
            return;
        }

        // ---- 커서 이동 방식 (커서 이동 키: 밀기·길게 눌러 선택이 함께 따른다)
        if (key.type == Key.CURSOR_PAD) buildCursorMoveStyle();

        // ---- 누르기 (기능키의 순서·유무와 격자 정렬은 '기능키' 영역에 있다)
        String bottomId = BottomKeys.idOf(key);
        LinearLayout press = null;
        if (key.type == Key.TO_SYMBOLS || key.type == Key.TO_LETTERS) {
            press = section(L.t("누르기", "Tap"));
            press.addView(toggle(L.t("기호 자판 대신 숫자 패드 사용", "Use number pad instead of symbols"),
                    L.t("기호 키(?123)를 누르면 3×4 숫자 패드가 열립니다. 숫자 패드의 ?!@ 키로 기호 자판, 가·ABC 키로 글자 자판을 엽니다.", "The symbol key (?123) opens a 3×4 number pad instead of the symbol keyboard. On the number pad, ?!@ opens the symbol keyboard and 가·ABC opens the letter keyboard."),
                    prefs.numberPadForSymbols(), on -> put(Prefs.NUMBER_PAD_SYMBOLS, on)));
        } else if (key.type == Key.LANGUAGE) {
            press = section(L.t("누르기", "Tap"));
            press.addView(button(L.t("입력 언어", "Input languages"), v -> open(LanguageOrderEditorActivity.intent(a))));
            press.addView(note(L.t("🌐︎로 전환할 언어와 '언어 고르기' 말풍선의 순서를 정합니다.", "Turns on the languages 🌐︎ switches between and sets their order in the 'Pick language' popup.")));
        } else if (key.type == Key.SPACE) {
            buildSpacePress();
        } else if (key.type == Key.DELETE) {
            buildDeletePress();
        } else if (key.type == Key.SHIFT) {
            addShiftHitShrink(section(L.t("누르기", "Tap")));
        }
        if (bottomId != null) addBottomHitShrink(press != null ? press : section(L.t("누르기", "Tap")), bottomId);

        // ---- 길게 누르기
        LinearLayout lp = section(L.t("길게 누르기", "Long press"));
        if (lpSlot() >= 0) buildLongPressAction(lp);

        // ---- 밀기
        if (fnSlot() >= 0) buildFunctionSwipe();

        resetRow(name + L.t(" 설정", " settings"), () -> {
            // 이 창에 보이는 값 모두: 누르기 항목, 길게 누르기(와 그 지우는 속도), 밀기(와 커서 속도).
            android.content.SharedPreferences.Editor e = prefs.raw().edit();
            for (String k : pressKeysWithShrink()) e.remove(k);
            if (lpSlot() >= 0) {
                String action = LongPressActions.SPEC.get(prefs, lpSlot(), LongPressActions.DIR);
                if (SwipeAction.DELETE_REPEAT.equals(action)) e.remove(Prefs.DELETE_REPEAT_RATE);
                if (SwipeAction.DELETE_WORD_REPEAT.equals(action)) e.remove(Prefs.DELETE_WORD_REPEAT_RATE);
            }
            e.apply();
            if (lpSlot() >= 0) {
                LongPressActions.SPEC.reset(prefs, lpSlot(), LongPressActions.DIR);
                LongPressActions.LONG_SWIPES.resetSlot(prefs, lpSlot());
            }
            if (fnSlot() >= 0) for (int dir : DIRS) FunctionSwipes.SPEC.reset(prefs, fnSlot(), dir);
            rebuild();
        });
    }

    /** 이 기능키 창의 '누르기'·밀기 칸에 보이는 키 하나짜리 설정들 (되돌리기가 함께 지운다). */
    private String[] pressKeys() {
        switch (key.type) {
            case Key.TO_SYMBOLS:
            case Key.TO_LETTERS:
                return new String[]{Prefs.NUMBER_PAD_SYMBOLS};
            case Key.SPACE:
                return new String[]{Prefs.DOUBLE_SPACE_PERIOD, Prefs.SPACE_HIT_SHRINK, Prefs.SPACE_HIT_SHRINK_PCT,
                        Prefs.SPACE_LANG_LABEL, Prefs.SPACE_CURSOR_SPEED_H, Prefs.SPACE_CURSOR_SPEED_V};
            case Key.CURSOR_PAD:
                return new String[]{Prefs.CURSOR_KEY_SPEED_H, Prefs.CURSOR_KEY_SPEED_V, Prefs.CURSOR_STICK,
                        Prefs.CURSOR_STICK_SENSITIVITY, Prefs.CURSOR_STICK_DEADZONE};
            case Key.DELETE:
                return new String[]{Prefs.DELETE_HIT_SHRINK, Prefs.DELETE_HIT_SHRINK_PCT};
            case Key.SHIFT:
                return new String[]{Prefs.SHIFT_HIT_SHRINK, Prefs.SHIFT_HIT_SHRINK_PCT};
            default:
                return new String[0];
        }
    }

    /** 기능키 창의 '누르기' 칸에 보이는 키 하나짜리 설정들과 하단 기능키의 인식 범위 좁히기 (되돌리기가 함께 지운다). */
    private String[] pressKeysWithShrink() {
        String[] base = pressKeys();
        String id = BottomKeys.idOf(key);
        if (id == null) return base;
        String[] out = java.util.Arrays.copyOf(base, base.length + 2);
        out[base.length] = Prefs.hitShrinkKey(id);
        out[base.length + 1] = Prefs.hitShrinkPctKey(id);
        return out;
    }

    private void buildLongPressAction(LinearLayout card) {
        longPressEditor(card, L.t("길게 누르면", "Long press"), LongPressActions.SPEC, lpSlot(), LongPressActions.DIR,
                shortName(), keyReleaseNote(), this::rebuild);
    }

    /** 기능키를 길게 누른 뒤 밀지 않고 뗐을 때 ('밀어 글자 선택'). 알릴 것이 없으면 null. */
    private String keyReleaseNote() {
        if (key == null) return null;
        switch (key.type) {
            case Key.SPACE: return L.t("밀지 않고 떼면 띄어쓰기를 넣습니다.", "Lift without swiping to type a space.");
            case Key.SHIFT:
            case Key.CURSOR_PAD: return null;
            default: return L.t("밀지 않고 떼면 이 키를 누른 것과 같습니다.", "Lift without swiping to tap this key.");
        }
    }

    // ---- 길게 누르기 방식

    /** 길게 누르기 방식 (드롭다운의 차례). */
    private static final int LP_NONE = 0, LP_ACTION = 1, LP_SELECT = 2, LP_SWIPE = 3;
    /**
     * '길게 눌러 기능 실행'을 골랐지만 아직 기능을 고르지 않은 칸 (묶음/칸/자리). 저장값은 없음과 같아서, 창을 다시 그려도
     * 방식이 '없음'으로 돌아가지 않게 이 창이 기억한다.
     */
    private final java.util.Set<String> pendingAction = new java.util.HashSet<>();

    /** 길게 누르기 방식 드롭다운의 항목 이름 (LP_* 차례). */
    static String[] longPressModes() {
        return new String[]{L.t("없음", "None"), L.t("길게 눌러 기능 실행", "Long press to run an action"),
                L.t("길게 누른 뒤 밀어 글자 선택", "Long press, then swipe to select text"),
                L.t("길게 누른 뒤 밀어 기능 실행", "Long press, then swipe to run an action")};
    }

    private static int longPressMode(String action) {
        if (SwipeAction.NONE.equals(action)) return LP_NONE;
        if (SwipeAction.SPACE_SELECT.equals(action)) return LP_SELECT;
        if (SwipeAction.LONG_SWIPE.equals(action)) return LP_SWIPE;
        return LP_ACTION;
    }

    /**
     * 길게 누르기 설정 하나: 방식 드롭다운(없음·길게 눌러 기능 실행·길게 누른 뒤 밀어 글자 선택·길게 누른 뒤 밀어 기능 실행)과
     * 그 아래 방식마다의 설정. 기능 실행이면 기능을 고르는 줄, 밀어 기능 실행이면 밀기 설정과 같은 십자 판이 나온다.
     *
     * @param spec        길게 누르기를 저장하는 배치 (칸 slot의 자리 dir)
     * @param center      십자 판 가운데에 보일 이름
     * @param releaseNote '밀어 글자 선택'에서 밀지 않고 뗐을 때의 안내 (없으면 null)
     * @param done        값을 바꾼 뒤 다시 그리는 일
     */
    private void longPressEditor(LinearLayout card, String label, SwipeSpec spec, int slot, int dir, String center,
                                 String releaseNote, Runnable done) {
        String pendingKey = spec.group + "/" + spec.slotName(slot) + "/" + dir;
        int stored = longPressMode(spec.get(prefs, slot, dir));
        if (stored != LP_NONE) pendingAction.remove(pendingKey);
        int mode = pendingAction.contains(pendingKey) ? LP_ACTION : stored;
        java.util.List<View> body = new java.util.ArrayList<>();
        View[] modeRow = new View[1];
        modeRow[0] = longPressModeRow(label, mode, spec.defaultAction(prefs, slot, dir), i -> {
            pendingAction.remove(pendingKey);
            if (i == LP_ACTION) {   // 같은 방식을 다시 고르면 불리지 않으므로, 여기 오면 다른 방식에서 바꾼 것이다
                // 처음 기능이 정해진 키는 그 기능으로, 아니면 기능을 고를 때까지 '없음'인 채로 둔다.
                String def = spec.defaultAction(prefs, slot, dir);
                if (longPressMode(def) == LP_ACTION) {
                    spec.set(prefs, slot, dir, def);
                } else {
                    spec.set(prefs, slot, dir, SwipeAction.NONE);
                    pendingAction.add(pendingKey);
                }
                return;
            }
            spec.set(prefs, slot, dir, i == LP_SELECT ? SwipeAction.SPACE_SELECT : i == LP_SWIPE ? SwipeAction.LONG_SWIPE : SwipeAction.NONE);
        }, i -> swapAnimated(card, modeRow[0], body,
                longPressBody(i, spec, slot, dir, center, releaseNote, pendingKey, done)));
        card.addView(modeRow[0]);
        body.addAll(longPressBody(mode, spec, slot, dir, center, releaseNote, pendingKey, done));
        for (View v : body) card.addView(v);
    }

    /** 길게 누르기 방식(mode) 아래에 놓이는 그 방식의 설정 줄들. */
    private java.util.List<View> longPressBody(int mode, SwipeSpec spec, int slot, int dir, String center,
                                               String releaseNote, String pendingKey, Runnable done) {
        java.util.List<View> out = new java.util.ArrayList<>();
        String action = spec.get(prefs, slot, dir);
        switch (mode) {
            case LP_ACTION: {
                View pick = valueRow(L.t("실행할 기능", "Action"), SwipeAction.label(action),
                        v -> pickAction(spec, slot, dir, spec.dialogTitle(slot, dir), () -> {
                            pendingAction.remove(pendingKey);
                            done.run();
                        }));
                View speed = holdRepeatSpeed(action);
                out.add(speed == null ? subGroup(pick) : subGroup(pick, speed));
                break;
            }
            case LP_SELECT:
                out.add(note(L.t("길게 눌러 진동이 오면 그대로 밀어 선택합니다. 좌우는 글자, 위아래는 줄 단위입니다.",
                        "Long press until it vibrates, then without lifting, swipe left or right to select by character, or up and down to select by line.")
                        + (releaseNote == null ? "" : " " + releaseNote)));
                break;
            case LP_SWIPE:
                out.add(specPad(LongSwipes.of(spec, dir), slot, center, done));
                out.add(note(L.t("길게 눌러 진동이 오면 그대로 밀었다 떼어 그 방향의 기능을 실행합니다. 밀지 않거나 '없음' 방향으로 밀면 실행하지 않습니다.",
                        "Long press until it vibrates, then without lifting, swipe and let go to run the action set for that direction. "
                        + "Lifting without swiping, or swiping toward a direction set to 'None', does nothing.")));
                break;
            default:
                break;
        }
        return out;
    }

    /**
     * card 안 after 바로 아래의 줄들(old)을 next로 바꾼다: 예전 줄은 접히며 사라지고 새 줄은 펼쳐진다 (창 전체를 다시 그리면
     * 움직임 없이 한 번에 바뀐다). 끝나면 old가 next를 담는다.
     */
    private static void swapAnimated(LinearLayout card, View after, java.util.List<View> old, java.util.List<View> next) {
        int at = card.indexOfChild(after) + 1;
        for (View v : next) {
            v.setVisibility(View.GONE);
            card.addView(v, at++);
        }
        for (View v : old) {
            Ui.setVisibleAnimated(v, false, () -> {
                if (v.getVisibility() != View.VISIBLE && v.getParent() instanceof ViewGroup) {
                    ((ViewGroup) v.getParent()).removeView(v);
                }
            });
        }
        for (View v : next) Ui.setVisibleAnimated(v, true);
        old.clear();
        old.addAll(next);
    }

    /**
     * 길게 누르기 방식 드롭다운 줄. 고르면 줄의 값을 바로 바꾸고, 목록이 다 접힌 뒤에 onPick으로 저장하고 onChanged로 아래 줄들을
     * 바꾼다. 접히는 동안 저장하면 미리보기를 다시 그리느라 접히는 움직임이 끊기고, 줄의 값을 미리 바꿔 두지 않으면 접힌 뒤
     * 한 프레임 동안 예전 값이 보인다.
     */
    private View longPressModeRow(String label, int mode, String defaultAction, java.util.function.IntConsumer onPick,
                                  java.util.function.IntConsumer onChanged) {
        String[] names = longPressModes();
        int[] current = {mode};
        SettingsWidgets.ValueRow[] row = new SettingsWidgets.ValueRow[1];
        row[0] = widgets.dropdownRow(label, names[mode], v -> {
            // [0] 고른 차례(없으면 -1), [1] 목록이 닫혔으면 1. 둘 다 되면 저장한다 (움직임 없이 먼저 닫히는 경우도 있어 어느 쪽이 먼저 오든).
            int[] state = {-1, 0};
            Runnable apply = () -> afterDropdown(row[0].view, state[0], onPick, onChanged);
            DropdownMenu.of(v, names, current[0])
                    .defaultIndex(longPressMode(defaultAction))
                    .onDismiss(() -> {
                        state[1] = 1;
                        if (state[0] >= 0) apply.run();
                    })
                    .show(i -> {
                        row[0].set(names[i]);
                        current[0] = i;
                        state[0] = i;
                        if (state[1] == 1) apply.run();
                    });
        });
        return row[0].view;
    }

    /**
     * 드롭다운이 닫힌 뒤 고른 방식(i)을 저장하고 아래 줄들을 바꾼다. 바로 하지 않고 다음 차례로 미룬다: 목록이 붙은 줄이 화면에서
     * 떨어져 나가며 (다른 키를 고르거나 창을 닫는 등) 목록이 닫힌 경우에는 이 일이 뷰를 떼어 내는 도중에 불리는데, 그 자리에서
     * 뷰를 더하고 빼면 떼어 내던 자식 목록이 흐트러져 앱이 멈춘다. 저장은 늘 하고, 줄이 이미 화면에 없으면 줄은 바꾸지 않는다.
     */
    private static void afterDropdown(View row, int i, java.util.function.IntConsumer onPick,
                                      java.util.function.IntConsumer onChanged) {
        row.post(() -> {
            onPick.accept(i);
            if (row.isAttachedToWindow()) onChanged.accept(i);
        });
    }

    /**
     * 누르고 있는 동안 지우는 기능이면 그 지우는 속도 슬라이더, 아니면 null.
     * 지우는 속도는 같은 기능을 고른 모든 키가 함께 쓴다.
     */
    private View holdRepeatSpeed(String action) {
        if (SwipeAction.DELETE_REPEAT.equals(action)) {
            return slider(L.t("지우는 속도", "Delete speed"), Prefs.DELETE_REPEAT_RATE, prefs.deleteRepeatRate(),
                    Prefs.DELETE_REPEAT_RATE_MIN, Prefs.DELETE_REPEAT_RATE_MAX, 1, L.t("글자/초", "chars/s"));
        }
        if (SwipeAction.DELETE_WORD_REPEAT.equals(action)) {
            return slider(L.t("지우는 속도", "Delete speed"), Prefs.DELETE_WORD_REPEAT_RATE, prefs.deleteWordRepeatRate(),
                    Prefs.DELETE_WORD_REPEAT_RATE_MIN, Prefs.DELETE_WORD_REPEAT_RATE_MAX, 1, L.t("단어/초", "words/s"));
        }
        return null;
    }

    private void buildFunctionSwipe() {
        int slot = fnSlot();
        LinearLayout card = section(L.t("밀기", "Swipe"));
        card.addView(actionPad(FunctionSwipes.SPEC, slot, shortName()));
        if (key.type == Key.LANGUAGE) {
            card.addView(note(L.t("위쪽에 '언어 고르기'를 정하면 위로 밀 때 켜 둔 언어가 말풍선으로 뜹니다. 손을 떼지 않고 위아래로 움직여 고릅니다.", "Set 'Pick language' for up, then swipe up to show your languages in a popup. Without lifting, move up or down to pick one.")));
        } else if (key.type == Key.CURSOR_PAD) {
            // 커서 이동 방식과 그 설정은 맨 위 '커서 이동 방식' 칸에 있다.
            card.addView(note(L.t("'커서 자유 이동'을 정한 방향으로 밀면 커서가 움직입니다 (좌우는 글자, 위아래는 줄 단위).", "Swipe in a direction set to 'Free cursor' to move the cursor (by character left and right, by line up and down).")));
        } else if (key.type == Key.SPACE || usesFreeCursor(slot)) {
            card.addView(note(L.t("'커서 자유 이동'을 정한 방향으로 밀면 커서가 움직입니다 (좌우는 글자, 위아래는 줄 단위).", "Swipe in a direction set to 'Free cursor' to move the cursor (by character left and right, by line up and down).")));
            card.addView(slider(L.t("커서 이동 속도 좌우", "Cursor speed (horizontal)"), Prefs.SPACE_CURSOR_SPEED_H, prefs.spaceCursorSpeedH(), 50, 300, 10, "%"));
            card.addView(slider(L.t("커서 이동 속도 상하", "Cursor speed (vertical)"), Prefs.SPACE_CURSOR_SPEED_V, prefs.spaceCursorSpeedV(), 50, 300, 10, "%"));
            card.addView(note(L.t("스페이스바와 글자 키 트랙패드에 함께 쓰입니다. 값이 클수록 커서가 빠르게 움직입니다.", "The space bar and letter key trackpad share this speed. Higher values move the cursor faster with shorter swipes.")));
        }
    }

    /**
     * 커서 이동 키 창의 맨 위 칸: 커서 이동 방식(터치패드 · 조이스틱)과 그 방식의 설정. 밀어서 커서 이동과 '길게 누른 뒤 밀어서
     * 글자 선택'이 함께 따른다. 터치패드는 밀어 간 거리만큼 움직이고 속도는 스페이스바와 함께 쓴다. 조이스틱은 민 쪽으로 계속
     * 움직이고, 처음 닿은 자리에서 멀수록 빠르며 그 민감도를 정한다. 키 모드와 상관없다.
     */
    private void buildCursorMoveStyle() {
        LinearLayout card = section(L.t("커서 이동 방식", "Cursor movement"));
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        card.addView(Ui.choiceRow(a, new String[]{L.t("터치패드", "Touchpad"), L.t("조이스틱", "Joystick")}, prefs.cursorStick() ? 1 : 0,
                accentColor, onAccentColor, textColor, hintColor, 0, i -> {
                    put(Prefs.CURSOR_STICK, i == 1);
                    fillCursorMoveStyle(body);
                }));
        card.addView(body);
        fillCursorMoveStyle(body);
    }

    private void fillCursorMoveStyle(LinearLayout body) {
        body.removeAllViews();
        if (prefs.cursorStick()) {
            body.addView(note(L.t("민 쪽으로 커서가 계속 움직입니다. 처음 누른 자리에서 멀리 밀수록 빨라집니다.",
                    "The cursor keeps moving the way you push. The farther you push from where you first touched, the faster it goes.")));
            body.addView(slider(L.t("민감도", "Sensitivity"), Prefs.CURSOR_STICK_SENSITIVITY, prefs.cursorStickSensitivity(),
                    Prefs.CURSOR_STICK_SENSITIVITY_MIN, Prefs.CURSOR_STICK_SENSITIVITY_MAX, 10, "%"));
            body.addView(note(L.t("값이 클수록 조금만 밀어도 빨라집니다.", "Higher values speed up with a shorter push.")));
            body.addView(slider(L.t("데드존", "Dead zone"), Prefs.CURSOR_STICK_DEADZONE, prefs.cursorStickDeadzoneDp(),
                    Prefs.CURSOR_STICK_DEADZONE_MIN, Prefs.CURSOR_STICK_DEADZONE_MAX, 2, "dp"));
            body.addView(note(L.t("처음 누른 자리에서 이 거리 안에서는 커서를 움직이지 않습니다.",
                    "Within this distance from where you first touched, your finger counts as not moving and the cursor stops.")));
        } else {
            body.addView(note(L.t("손가락을 민 만큼 커서가 움직입니다.", "The cursor moves as much as you slide your finger.")));
            body.addView(slider(L.t("커서 이동 속도 좌우", "Cursor speed (horizontal)"), Prefs.CURSOR_KEY_SPEED_H, prefs.cursorKeySpeedH(), 50, 300, 10, "%"));
            body.addView(slider(L.t("커서 이동 속도 상하", "Cursor speed (vertical)"), Prefs.CURSOR_KEY_SPEED_V, prefs.cursorKeySpeedV(), 50, 300, 10, "%"));
            body.addView(note(L.t("이 키에만 쓰는 속도입니다. 값이 클수록 커서가 빠르게 움직입니다.", "Speed for this key only. Higher values move the cursor faster with shorter swipes.")));
        }
    }

    /** 이 기능키에 '커서 자유 이동'을 정한 방향이 있는지. */
    private boolean usesFreeCursor(int slot) {
        for (int dir : DIRS) if (SwipeAction.CURSOR_MOVE.equals(FunctionSwipes.SPEC.get(prefs, slot, dir))) return true;
        return false;
    }

    /** 스페이스바 누르기: 두 번으로 마침표, 인식 범위, 언어 이름. */
    private void buildSpacePress() {
        LinearLayout press = section(L.t("누르기", "Tap"));
        press.addView(toggle(L.t("두 번 눌러 마침표", "Double-tap for period"), L.t("스페이스바를 빠르게 두 번 누르면 '. '을 넣습니다.", "Double-tap the space bar to type '. '."),
                prefs.doubleSpacePeriod(), on -> put(Prefs.DOUBLE_SPACE_PERIOD, on)));
        View shrink = subGroup(slider(L.t("줄이는 정도", "Amount"), Prefs.SPACE_HIT_SHRINK_PCT, prefs.spaceHitShrinkPct(), 5, 50, 5, "%"));
        shrink.setVisibility(prefs.spaceHitShrink() ? View.VISIBLE : View.GONE);
        View shrinkToggle = toggle(L.t("인식 범위 좁히기", "Shrink touch area"),
                L.t("스페이스바 위쪽 가장자리를 윗줄 키로 인식해 잘못 누르는 일을 줄입니다.", "Taps on the top edge of the space bar count as the key above, so you hit the space bar by mistake less often."),
                prefs.spaceHitShrink(), on -> {
                    put(Prefs.SPACE_HIT_SHRINK, on);
                    Ui.setVisibleAnimated(shrink, on);
                });
        press.addView(shrinkToggle);
        press.addView(shrink);
        adaptiveHitShrink(press, shrinkToggle, shrink);
        press.addView(toggle(L.t("언어 이름 보이기", "Show language name"), L.t("스페이스바에 지금 쓰는 언어를 작게 보여 줍니다.", "Shows the current language small on the space bar."),
                prefs.spaceLangLabel(), on -> {
                    put(Prefs.SPACE_LANG_LABEL, on);
                    refreshKey();
                }));
    }

    /**
     * '적응형 인식 범위'를 켰으면 수동 '인식 범위 좁히기'는 쓰지 않는다: 스위치를 흐리게 두고(눌러도 바뀌지 않는다)
     * 줄이는 정도는 감춘 뒤 까닭을 알린다. 켰으면 true.
     */
    private boolean adaptiveHitShrink(LinearLayout press, View toggleRow, View shrink) {
        if (!prefs.touchAdapt()) return false;
        SettingsWidgets.dimToggle(toggleRow);
        shrink.setVisibility(View.GONE);
        press.addView(note(L.t("'추천, 학습 및 완성'의 '적응형 인식 범위'가 켜져 있어 이 키의 인식 범위도 학습한 대로 자동으로 맞춥니다. 직접 좁히려면 그 기능을 끄세요.",
                "'Adaptive touch areas' in 'Suggestions, learning & autofill' is on, so this key's touch area adjusts automatically from what it learns. Turn that off to shrink it by hand.")));
        return true;
    }

    /** ⌫ 누르기: 인식 범위. */
    private void buildDeletePress() {
        LinearLayout press = section(L.t("누르기", "Tap"));
        View shrink = subGroup(slider(L.t("줄이는 정도", "Amount"), Prefs.DELETE_HIT_SHRINK_PCT, prefs.deleteHitShrinkPct(), 5, 50, 5, "%"));
        shrink.setVisibility(prefs.deleteHitShrink() ? View.VISIBLE : View.GONE);
        View shrinkToggle = toggle(L.t("인식 범위 좁히기", "Shrink touch area"),
                L.t("⌫ 가장자리를 옆 키로 인식해 잘못 지우는 일을 줄입니다. 아래쪽 가장자리는 아랫줄이 글자 키일 때만 적용됩니다.", "Taps on the edges of ⌫ count as the neighboring key, so you delete by mistake less often. The bottom edge applies only when the row below has letter keys."),
                prefs.deleteHitShrink(), on -> {
                    put(Prefs.DELETE_HIT_SHRINK, on);
                    Ui.setVisibleAnimated(shrink, on);
                });
        press.addView(shrinkToggle);
        press.addView(shrink);
        adaptiveHitShrink(press, shrinkToggle, shrink);
    }

    /**
     * Shift·Fn 키의 '인식 범위 좁히기' (⌫와 같은 방식을 좌우만 뒤집어): 위·오른쪽·아래 가장자리를 누르면 그쪽 이웃 키를
     * 누른 것으로 본다. Shift와 Fn(한글 자판의 Shift 자리)이 함께 쓴다.
     */
    private void addShiftHitShrink(LinearLayout press) {
        View shrink = subGroup(slider(L.t("줄이는 정도", "Amount"), Prefs.SHIFT_HIT_SHRINK_PCT, prefs.shiftHitShrinkPct(), 5, 50, 5, "%"));
        shrink.setVisibility(prefs.shiftHitShrink() ? View.VISIBLE : View.GONE);
        View shrinkToggle = toggle(L.t("인식 범위 좁히기", "Shrink touch area"),
                L.t("Shift(Fn) 가장자리를 옆 키로 인식해 잘못 누르는 일을 줄입니다. 아래쪽 가장자리는 아랫줄이 글자 키일 때만 적용됩니다.", "Taps on the edges of Shift (Fn) count as the neighboring key, so you hit Shift by mistake less often. The bottom edge applies only when the row below has letter keys."),
                prefs.shiftHitShrink(), on -> {
                    put(Prefs.SHIFT_HIT_SHRINK, on);
                    Ui.setVisibleAnimated(shrink, on);
                });
        press.addView(shrinkToggle);
        press.addView(shrink);
        adaptiveHitShrink(press, shrinkToggle, shrink);
    }

    /**
     * 하단 기능키(스페이스바·Shift·⌫ 제외)의 '인식 범위 좁히기': 키의 위쪽 가장자리를 누르면 윗줄 키를 누른 것으로 본다.
     * 키마다 따로 저장한다 (BottomKeys ID). 맨 아래 줄에 있을 때만 적용된다.
     */
    private void addBottomHitShrink(LinearLayout press, String id) {
        View shrink = subGroup(slider(L.t("줄이는 정도", "Amount"), Prefs.hitShrinkPctKey(id), prefs.hitShrinkPct(id), 5, 50, 5, "%"));
        shrink.setVisibility(prefs.hitShrink(id) ? View.VISIBLE : View.GONE);
        View shrinkToggle = toggle(L.t("인식 범위 좁히기", "Shrink touch area"),
                L.t("이 키의 위쪽 가장자리를 윗줄 키로 인식해 잘못 누르는 일을 줄입니다.", "Taps on the top edge of this key count as the key above, so you hit this key by mistake less often."),
                prefs.hitShrink(id), on -> {
                    put(Prefs.hitShrinkKey(id), on);
                    Ui.setVisibleAnimated(shrink, on);
                });
        press.addView(shrinkToggle);
        press.addView(shrink);
        adaptiveHitShrink(press, shrinkToggle, shrink);
    }

    /** Fn 키: 누르기·길게 누르기·네 방향 밀기를 모두 직접 정한다. */
    private void buildFnKey() {
        LinearLayout press = section(L.t("누르기·길게 누르기", "Tap · Long press"));
        addPressRows(press, FnKeyActions.SPEC, FnKeyActions.PRESS, FnKeyActions.LONG, "Fn", this::rebuild);
        addShiftHitShrink(press);
        LinearLayout swipe = section(L.t("밀기", "Swipe"));
        swipe.addView(actionPad(FnKeyActions.SPEC, FnKeyActions.SWIPE, "Fn"));
        resetRow(L.t("Fn 키 설정", "Fn key settings"), () -> {
            prefs.resetSwipeActions(FnKeyActions.SPEC.group);
            prefs.raw().edit().remove(Prefs.SHIFT_HIT_SHRINK).remove(Prefs.SHIFT_HIT_SHRINK_PCT).apply();
            rebuild();
        });
    }

    // ================================================================ 도구 막대

    private void buildToolButton(String id) {
        header(null, ToolbarButtons.label(id), null);
        // 버튼의 순서·유무는 도구 막대(영역)에서 바꾼다.
        int slot = toolSlot(id);
        if (slot >= 0) {
            buildToolbarLongPress(slot, ToolbarButtons.label(id));
            buildToolbarSwipe(slot, ToolbarButtons.label(id));
        } else {
            section(L.t("버튼", "Button")).addView(note(L.t("이 버튼은 따로 설정할 항목이 없습니다. 순서와 표시 여부는 도구 막대 설정에서 바꿉니다.", "There is nothing to set for this button. Change the order and visibility in the toolbar.")));
        }
        resetRow(ToolbarButtons.label(id) + L.t(" 설정", " settings"), () -> {
            if (slot >= 0) {
                for (int dir : DIRS) ToolbarSwipes.SPEC.reset(prefs, slot, dir);
                ToolbarSwipes.LONG_PRESS.reset(prefs, slot, ToolbarSwipes.LONG);
                ToolbarSwipes.LONG_SWIPES.resetSlot(prefs, slot);
            }
            rebuild();
        });
    }

    private static int toolSlot(String id) {
        for (int i = 0; i < ToolbarSwipes.SPEC.slotCount(); i++) if (ToolbarSwipes.SPEC.slotName(i).equals(id)) return i;
        return -1;
    }

    /** 도구 막대 표시 스위치로 보이고 감출 것들 (buildToolbar가 채운다). */
    private final java.util.List<View> dependents = new java.util.ArrayList<>();
    /** 도구 막대 표시 스위치가 바뀌면 부른다 (영역 창의 다른 칸을 같이 감춘다). */
    private java.util.function.Consumer<Boolean> onToolbarShown;

    void setOnToolbarShown(java.util.function.Consumer<Boolean> l) {
        onToolbarShown = l;
    }

    private void buildToolbar() {
        dependents.clear();
        header(null, L.t("도구 막대", "Toolbar"), null);   // 제목만 (설명 줄은 두지 않는다)
        LinearLayout look = section(L.t("모양", "Look"));
        // 도구 막대를 끄면 이 스위치만 남기고 나머지 설정과 설명을 모두 감춘다 (켜면 다시 보인다).
        LinearLayout rest = new LinearLayout(a);
        rest.setOrientation(LinearLayout.VERTICAL);
        rest.addView(button(L.t("도구 막대 버튼 사용자화", "Customize toolbar buttons"), v -> open(new Intent(a, ToolbarButtonsEditorActivity.class))));
        rest.addView(note(L.t("도구 막대에 표시할 버튼과 순서를 정합니다.", "Shows, hides, and reorders toolbar buttons.")));
        rest.addView(toggle(L.t("자판 아래에 두기", "Place below keyboard"), L.t("도구 막대를 자판 위가 아니라 아래에 놓습니다. ", "Puts the toolbar below the keyboard instead of above it. "), prefs.toolbarBottom(),
                on -> put(Prefs.TOOLBAR_BOTTOM, on)));
        // 도구 막대 높이는 키보드(세로·가로·폴더블 내부 화면 세로·가로)마다 따로 정한다: 편집하는 키보드의 이름 표시를 붙인다.
        View toolbarHeight = slider(L.t("도구 막대 높이", "Toolbar height"), prefs.toolbarHeightKey(), prefs.toolbarHeight(), 70, 150, 5, "%");
        SettingsWidgets.badge(toolbarHeight, SettingsActivity.ownBadgeText(prefs.profile()), accentColor);
        rest.addView(toolbarHeight);
        rest.addView(slider(L.t("도구 버튼 크기", "Toolbar button size"), Prefs.TOOL_BUTTON_SIZE, prefs.toolButtonSize(), 70, 150, 1, "%"));
        rest.addView(note(L.t("도구 버튼의 아이콘은 막대보다 커지지 않습니다.", "Toolbar button icons never grow larger than the bar.")));
        boolean shown = prefs.toolbar();
        look.addView(toggle(L.t("도구 막대 표시", "Show toolbar"), L.t("자주 쓰는 도구를 모은 막대를 표시합니다.", "Shows a bar of handy tools."), shown, on -> {
            put(Prefs.TOOLBAR, on);
            for (View d : dependents) Ui.setVisibleAnimated(d, on);
            if (onToolbarShown != null) onToolbarShown.accept(on);
        }));
        look.addView(rest, SettingsWidgets.matchWrap());
        int swipeStart = root.getChildCount();
        buildToolbarLongPress(ToolbarSwipes.BAR, L.t("도구 막대", "Toolbar"));
        buildToolbarSwipe(ToolbarSwipes.BAR, L.t("도구 막대", "Toolbar"));   // 소제목과 카드
        dependents.add(rest);
        for (int k = swipeStart; k < root.getChildCount(); k++) dependents.add(root.getChildAt(k));
        for (View d : dependents) d.setVisibility(shown ? View.VISIBLE : View.GONE);
        // 되돌리기는 이 칸 아래(영역 창 맨 아래)에 도구 막대 영역 전체를 맡는 버튼 하나로 둔다.
    }

    /** 도구 막대 빈 공간(칸 BAR)이나 버튼 길게 누르기 (기능키 길게 누르기처럼 방식과 기능을 고른다). */
    private void buildToolbarLongPress(int slot, String name) {
        boolean bar = slot == ToolbarSwipes.BAR;
        LinearLayout card = section(L.t("길게 누르기", "Long press"));
        longPressEditor(card, bar ? L.t("빈 공간을 길게 누르면", "Long press empty space") : L.t("길게 누르면", "Long press"),
                ToolbarSwipes.LONG_PRESS, slot, ToolbarSwipes.LONG, name,
                L.t("밀지 않고 떼면 아무것도 하지 않습니다.", "Lifting without swiping does nothing."), this::rebuild);
        if (bar) {
            card.addView(note(L.t("버튼·추천 단어·칩이 없는 빈 곳을 길게 누를 때 실행합니다.",
                    "Runs when you long press a spot with no button, suggestion or chip.")));
        }
    }

    private void buildToolbarSwipe(int slot, String name) {
        LinearLayout card = section(L.t("밀기", "Swipe"));
        card.addView(actionPad(ToolbarSwipes.SPEC, slot, name));
        if (slot != ToolbarSwipes.BAR) card.addView(note(L.t("'없음'으로 둔 방향으로 밀면 도구 막대를 그 방향으로 민 것으로 봅니다.", "Swiping in a direction set to 'None' counts as swiping the toolbar that way.")));
    }

    // ================================================================ 공통 조각

    /** 바꾼 뒤 이 칸을 다시 만든다 (고른 키를 새 자판에서 다시 찾는다). */
    private void rebuild() {
        Key k = host.refreshNow();
        if (sel.kind == KeyboardPreview.SEL_KEY && k == null) {
            host.close();
            return;
        }
        show(sel, k);
    }

    private void put(String prefKey, boolean on) {
        prefs.raw().edit().putBoolean(prefKey, on).apply();
    }

    private void open(Intent i) {
        a.startActivity(i);
    }

    private void confirmed() {
        if (android.os.Build.VERSION.SDK_INT >= 30) root.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
    }

    /** 맨 위: 키 모양 그림과 설명. 이름은 창 헤더 가운데에 보인다 (title()). */
    private void header(String keyFace, String title, String subtitle) {
        this.title = title;
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(a, 4), Ui.dp(a, 6), 0, Ui.dp(a, 2));
        if (keyFace != null) {
            TextView face = text(keyFace, 24, kt.text);
            face.setGravity(Gravity.CENTER);
            face.setBackground(Ui.round(kt.key, Ui.dp(a, 12)));
            face.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48));
            flp.rightMargin = Ui.dp(a, 14);
            row.addView(face, flp);
        }
        if (subtitle != null && !subtitle.isEmpty()) {
            row.addView(text(subtitle, 14, hintColor), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        if (row.getChildCount() > 0) root.addView(row);
    }

    private LinearLayout dialogBox(String help) {
        int pad = Ui.dp(a, 20);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, Ui.dp(a, 8), pad, 0);
        TextView t = text(help, 13, hintColor);
        t.setPadding(0, 0, 0, Ui.dp(a, 8));
        box.addView(t);
        return box;
    }

    private void showKeyboardFor(AppDialog d, EditText input) {
        android.view.Window window = d.getWindow();
        if (window == null) return;
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        input.requestFocus();
    }

    // ---- 공통 조각 (SettingsWidgets)

    private LinearLayout section(String name) {
        return widgets.section(root, name);
    }

    private TextView text(String s, int sp, int color) {
        return widgets.text(s, sp, color);
    }

    private TextView note(String s) {
        return widgets.note(s);
    }

    private View toggle(String label, String desc, boolean value, java.util.function.Consumer<Boolean> onChange) {
        return widgets.toggle(label, desc, value, onChange);
    }

    private View subGroup(View... children) {
        return widgets.subGroup(children);
    }

    /** 저장하고 미리보기에 알리는 슬라이더. 손잡이로 같은 값이 바뀌면 syncSize가 맞춘다. */
    private View slider(String label, String prefKey, int value, int min, int max, int step, String unit) {
        SettingsWidgets.Slider sl = widgets.slider(label, value, min, max, step, unit, val -> {
            prefs.raw().edit().putInt(prefKey, val).apply();
            host.onSizeChanged(prefKey);
        });
        sizeSync.put(prefKey, () -> sl.set(prefs.raw().getInt(prefKey, value)));
        return sl.view;
    }

    private View button(String label, View.OnClickListener l) {
        return widgets.button(label, l);
    }

    /** 이름과 지금 값을 보여 주는 누를 수 있는 줄 (누르면 값을 고치는 창이 뜬다). */
    private View valueRow(String label, String value, View.OnClickListener l) {
        return widgets.valueRow(label, value, l).view;
    }

    /** 맨 아래 '기본값으로 되돌리기' (이 키·버튼의 값만). */
    private void resetRow(String name, Runnable onReset) {
        root.addView(ResetDialog.button(a, name, () -> {
            pendingAction.clear();   // 되돌린 값을 그대로 보인다 (고르다 만 '기능 실행' 방식을 잊는다)
            onReset.run();
        }));
    }

    /**
     * 위·아래·왼쪽·오른쪽 칸을 십자 모양으로 놓은 판: 가운데는 키, 둘레는 그 방향으로 밀었을 때 입력·실행하는 것.
     * labels·on은 Key.SWIPE_* 순서. 정해진 방향은 강조색 알약으로 보인다.
     */
    private View dpad(String center, String[] labels, boolean[] on, java.util.function.IntConsumer onTap) {
        LinearLayout pad = new LinearLayout(a);
        pad.setOrientation(LinearLayout.VERTICAL);
        pad.setBackground(Ui.round(kt.background, Ui.dp(a, 16)));
        int p = Ui.dp(a, 6);
        pad.setPadding(p, p, p, p);
        int[][] grid = {{-1, Key.SWIPE_UP, -1}, {Key.SWIPE_LEFT, -2, Key.SWIPE_RIGHT}, {-1, Key.SWIPE_DOWN, -1}};
        for (int[] line : grid) {
            LinearLayout row = new LinearLayout(a);
            row.setClipChildren(false);
            row.setBaselineAligned(false);
            for (int dir : line) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 58), 1f);
                int m = Ui.dp(a, 2.5f);
                lp.setMargins(m, m, m, m);
                if (dir == -1) {
                    row.addView(new View(a), lp);
                    continue;
                }
                if (dir == -2) {
                    ExpressiveChoiceButton c = new ExpressiveChoiceButton(a, center, false, false, false,
                            kt.accent, kt.onAccent, kt.text, kt.text);
                    c.setIdleColors(kt.functionKey, kt.functionKey);
                    c.setLabelSize(14);
                    c.setClickable(false);
                    c.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    row.addView(c, lp);
                    continue;
                }
                ExpressiveChoiceButton c = new ExpressiveChoiceButton(a, labels[dir], on[dir], false, false,
                        kt.accent, kt.onAccent, kt.text, kt.hint);
                c.setIdleColors(kt.key, kt.keyPressed);
                c.setLabelSize(14);
                c.setSubLabel(SwipeCustom.label(dir), 3, 12);
                c.setContentDescription(L.t(SwipeCustom.label(dir) + "으로 밀기: ", "Swipe " + SwipeCustom.label(dir).toLowerCase(java.util.Locale.ROOT) + ": ") + labels[dir]);
                c.setOnClickListener(v -> onTap.accept(dir));
                row.addView(c, lp);
            }
            pad.addView(row);
        }
        return pad;
    }

    /** 기능 배치(spec)의 한 칸을 네 방향 판으로: 칸을 누르면 기능 목록에서 고른다. */
    private View actionPad(SwipeSpec spec, int slot, String center) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(specPad(spec, slot, center, this::rebuild));
        String hint = spec.cardHint(slot);
        if (hint != null && !hint.isEmpty() && spec != FunctionSwipes.SPEC) box.addView(note(hint));
        return box;
    }

    /**
     * 키 편집 칸 밖(설정 화면)에서 쓰는 기능 배치 한 칸의 네 방향 판. 칸을 눌러 기능을 고르면 판을 새로 그린다.
     * 호스트 없이 만든 패널에서 부른다.
     */
    View standalonePad(SwipeSpec spec, int slot, String center) {
        FrameLayout holder = new FrameLayout(a);
        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            holder.removeAllViews();
            holder.addView(specPad(spec, slot, center, redraw[0]));
        };
        redraw[0].run();
        return holder;
    }

    /** 키 편집 칸 밖(설정 화면)에서 쓰는 누르기·길게 누르기 줄들 (addPressRows). 고르면 다시 그린다. */
    View standalonePress(SwipeSpec spec, int slot, int longDir, String center) {
        LinearLayout holder = new LinearLayout(a);
        holder.setOrientation(LinearLayout.VERTICAL);
        Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            holder.removeAllViews();
            addPressRows(holder, spec, slot, longDir, center, redraw[0]);
        };
        redraw[0].run();
        return holder;
    }

    /**
     * 누르기·길게 누르기 칸(Fn 키·가운데 공간): 누르기는 기능을 고르는 줄, 길게 누르기(자리 longDir)는 방식 드롭다운과 그 설정.
     * 길게 누른 뒤 밀지 않고 떼면 누르기 기능을 실행한다.
     */
    private void addPressRows(LinearLayout box, SwipeSpec spec, int slot, int longDir, String center, Runnable done) {
        for (int dir : spec.dirs(slot)) {
            if (dir == longDir) {
                longPressEditor(box, L.t("길게 누르면", "Long press"), spec, slot, dir, center,
                        L.t("밀지 않고 떼면 누르기 기능을 실행합니다.", "Lift without swiping to run the tap action."), done);
                continue;
            }
            String action = spec.get(prefs, slot, dir);
            box.addView(valueRow(spec.dirLabel(slot, dir), SwipeAction.label(action),
                    v -> pickAction(spec, slot, dir, spec.dialogTitle(slot, dir), done)));
        }
    }

    /** 기능 배치(spec)의 한 칸을 네 방향 판으로: 칸을 누르면 기능 목록에서 고르고 done으로 다시 그린다. */
    private View specPad(SwipeSpec spec, int slot, String center, Runnable done) {
        String[] labels = new String[4];
        boolean[] on = new boolean[4];
        for (int dir : DIRS) {
            String action = spec.get(prefs, slot, dir);
            on[dir] = !SwipeAction.NONE.equals(action);
            labels[dir] = SwipeAction.shortLabel(action);
        }
        return dpad(center, labels, on, dir -> pickAction(spec, slot, dir, spec.dialogTitle(slot, dir), done));
    }

    private void pickAction(SwipeSpec spec, int slot, int dir, String title, Runnable done) {
        ActionPicker.show(a, title, spec.choices(slot, dir), spec.get(prefs, slot, dir),
                id -> {
                    spec.set(prefs, slot, dir, id);   // 확인 진동은 고르는 창이 낸다
                    done.run();
                },
                () -> {
                    spec.reset(prefs, slot, dir);
                    done.run();
                });
    }
}
