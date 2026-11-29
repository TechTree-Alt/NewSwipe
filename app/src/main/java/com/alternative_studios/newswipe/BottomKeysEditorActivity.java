package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.keyboard.BottomKeys;
import com.alternative_studios.newswipe.keyboard.KeyboardLayout;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.keyboard.KeyboardView;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.NeuUi;
import com.alternative_studios.newswipe.ui.Chevron;
import com.alternative_studios.newswipe.ui.ExpressiveSwitch;
import com.alternative_studios.newswipe.ui.Ui;

/** 맨 아래 줄 키(기호 키, 쉼표, 지구본 키, 스페이스바, 온점, 엔터)를 켜고 끄고 순서를 바꾸고, Shift 키·⌫를 켜고 끄는 화면 (기능키 순서·유무 사용자화). */
public final class BottomKeysEditorActivity extends Activity {

    private Prefs prefs;
    private LinearLayout list, keyList;
    /** 실제 키보드 뷰로 그리는 맨 아래 줄 미리보기 (글자·아이콘이 키보드와 똑같다). */
    private KeyboardView preview;
    private KeyboardTheme keyboardTheme;
    private String themeSignature;
    private int bg, card, textColor, hintColor, accentColor, onAccentColor;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppTheme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppTheme.applyFonts(this);   // Nothing 모드: 화면의 기본 글꼴 (화면을 만들기 전에)
        prefs = new Prefs(this);
        keyboardTheme = KeyboardTheme.of(this);
        AppTheme colors = AppTheme.of(this);
        themeSignature = AppTheme.signature(this);
        bg = colors.bg;
        card = colors.card;
        textColor = colors.text;
        hintColor = colors.hint;
        accentColor = colors.accent;
        onAccentColor = colors.onAccent;

        ScrollView scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);   // Metro: WP8처럼 끄는 동안만 보이는 가는 표시
        scroll.setBackgroundColor(bg);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Metro.pagePad(this, 16);
        list.setPadding(pad, 0, pad, Ui.dp(this, 32));
        scroll.addView(list);
        setContentView(new SettingsFrame(this, L.t("기능키 순서·유무 사용자화", "Customize function keys"), getString(R.string.app_name)).wrap(scroll));
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!themeSignature.equals(AppTheme.signature(this))) SettingsFrame.recreateQuietly(this);   // 옛 색이 한 프레임 보이지 않게
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private void render() {
        list.removeAllViews();
        TextView note = text(L.t("오른쪽의 ≡를 잡고 끌어 순서를 바꿀 수 있습니다. 맨 아래 줄의 키는 스페이스바를 포함해 "
                + BottomKeys.MAX_SHOWN + "개까지 켤 수 있습니다.", "Drag ≡ on the right to reorder. Up to " + BottomKeys.MAX_SHOWN
                + " keys can be on in the bottom row, including the space bar."), 13, hintColor);
        note.setPadding(Ui.dp(this, 4), 0, 0, Ui.dp(this, 4));
        if (Metro.on) note.setPadding(0, 0, 0, Ui.dp(this, 4));   // Metro: 다른 줄과 같은 왼쪽 선
        list.addView(note);

        // 미리보기: 실제 키보드 뷰에 아래 두 줄(Shift·⌫ 줄과 맨 아래 줄)만 넣어 그린다. 눌러도 반응하지 않는다.
        preview = new KeyboardView(this);
        preview.setTheme(keyboardTheme);
        preview.configure(prefs.longPressMs(), prefs.swipeThresholdDp(), false, prefs.keyTextSize());
        preview.setKeyShadow(prefs.keyShadow(), prefs.keyShadowStrength());
        preview.setKeyRadius(Ui.dp(this, prefs.keyRadiusDp()));
        preview.setGridColors(prefs.gridColors());
        preview.setPopupHints(!prefs.popupHintHidden(), prefs.popupHintPosition());
        preview.setPopupHintStyle(prefs.popupHintKeyColor(), prefs.popupHintLarge());
        preview.setDubeolsikHint(prefs.dubeolsikHintShown());
        preview.setDubeolsikHintStyle(prefs.dubeolsikHintKeyColor(), prefs.dubeolsikHintLarge());
        preview.setNumberHintHidden(prefs.numberHintHidden());
        // 키보드와 같은 좌우 여백과 한 줄 높이(키보드 높이 설정 반영)를 쓴다.
        int p = Ui.dp(this, 4);
        preview.setKeyGaps(Ui.dp(this, prefs.keyGapXDp()), Ui.dp(this, prefs.keyGapYDp()));
        preview.setInsets(Ui.dp(this, prefs.padLeftDp()), p, Ui.dp(this, prefs.padRightDp()), p);
        preview.setKeyboardHeight(Math.round(Ui.dp(this, 54) * 2 * prefs.keyboardHeight() / 100f) + 2 * p);
        preview.setOnTouchListener((v, ev) -> true);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        // 둥근 모서리로 자른다.
        preview.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Ui.dp(view.getContext(), 16));
            }
        });
        preview.setClipToOutline(true);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(this, 12);
        list.addView(preview, plp);
        updatePreview();

        // 키 목록 (지금 순서대로)
        LinearLayout keys = new LinearLayout(this);
        keyList = keys;
        keys.setOrientation(LinearLayout.VERTICAL);
        keys.setBackground(Ui.round(card, Ui.dp(this, 16)));
        if (NeuUi.on) NeuUi.card(keys, Ui.dp(this, 16));   // Neumorphism: 솟아오른 카드
        // 줄을 카드 안쪽으로 조금 들여 놓아, 끌어 올린 줄의 둥근 모서리와 그림자가 카드 가장자리에서 잘리지 않게 한다.
        int inset = Ui.dp(this, 6);
        keys.setPadding(inset, Ui.dp(this, 4), inset, Ui.dp(this, 4));
        keys.setClipChildren(false);
        keys.setClipToPadding(false);
        list.setClipChildren(false);
        if (Metro.on) {   // Metro에는 카드가 없다: 줄이 바탕 위에 바로 놓인다 (입력 언어 화면과 같다)
            keys.setBackground(null);
            keys.setPadding(0, 0, 0, 0);
        }
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.topMargin = Ui.dp(this, 12);
        list.addView(keys, klp);
        String[] order = prefs.bottomKeyOrder();
        for (String id : order) keys.addView(keyRow(id));

        // Shift 키·⌫: 글자 사이 양 끝에 고정이라 순서는 바꾸지 않고 켜고 끄기만 한다.
        LinearLayout fixed = new LinearLayout(this);
        fixed.setOrientation(LinearLayout.VERTICAL);
        fixed.setBackground(Ui.round(card, Ui.dp(this, 16)));
        if (NeuUi.on) NeuUi.card(fixed, Ui.dp(this, 16));   // Neumorphism: 솟아오른 카드
        fixed.setPadding(Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        if (Metro.on) {
            fixed.setBackground(null);
            fixed.setPadding(0, 0, 0, 0);
        }
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(this, 12);
        list.addView(fixed, flp);
        // Shift 키를 끄면 그 자리에 Fn 키를 놓을 수 있다. Fn 키의 동작은 키보드 사용자화에서 그 키를 눌러 정한다 (KeyEditPanel).
        View fnToggle = fixedRow(L.t("Shift 키 대신 Fn 키 사용", "Use Fn key instead of Shift"),
                L.t("한글 자판의 Shift 자리에 Fn 키를 놓습니다. Fn 키의 동작은 키보드 사용자화에서 Fn 키를 눌러 정합니다. NewSwipe 단모음 배열에는 Shift 자리가 없어 나타나지 않습니다.", "Puts an Fn key where Shift is on the Korean keyboard. Set what it does by tapping the Fn key in Keyboard customization. Not shown in the NewSwipe Danmoeum layout, which has no Shift key."),
                prefs.koreanShiftFn(), L.t("Shift 키 대신 Fn 키 사용", "Use Fn key instead of Shift"),
                on -> {
                    prefs.raw().edit().putBoolean(Prefs.KOREAN_SHIFT_FN, on).apply();
                });
        // 하위 항목은 왼쪽의 강조색 선이 들여쓰기를 대신하므로 줄 자체의 왼쪽 여백은 없앤다.
        fnToggle.setPadding(0, fnToggle.getPaddingTop(), fnToggle.getPaddingRight(), fnToggle.getPaddingBottom());
        View fnGroup = subGroup(16, fnToggle);   // 카드 안 줄의 왼쪽 여백(10dp) + 설정 화면의 들여쓰기(6dp)
        // NewSwipe 단모음에는 Shift 자리가 없어, 꺼진 채 흐리게 두고 바꿀 수 없게 한다 (저장된 값은 건드리지 않는다).
        // 두벌식은 쌍자음·ㅒ·ㅖ에 Shift를 쓰므로 기본으로 보이고, 다른 배열과 따로 켜고 끈다.
        boolean noShiftSlot = prefs.koreanNewSwipe();
        String shiftKey = prefs.koreanDubeolsik() ? Prefs.DUBEOLSIK_SHIFT_HIDDEN : Prefs.KOREAN_SHIFT_HIDDEN;
        View shiftRow = fixedRow(L.t("Shift 키 (⇧)", "Shift key (⇧)"),
                noShiftSlot ? L.t("이 레이아웃에서는 사용할 수 없습니다.", "Not available in this layout.")
                        : prefs.koreanDubeolsik() ? L.t("끄면 두벌식에서 Shift로 치던 쌍자음·ㅒ·ㅖ는 두 번 연속으로 누르거나 밀어서 입력합니다.", "When off, the double consonants, ㅒ and ㅖ that Shift types in Dubeolsik are typed by double-tapping or swiping.")
                        : L.t("꺼도 한글 자판에서만 사라집니다.", "Turning it off removes it from the Korean keyboard only."),
                !noShiftSlot && !prefs.koreanShiftHidden(),
                on -> {
                    prefs.raw().edit().putBoolean(shiftKey, !on).apply();
                    Ui.setVisibleAnimated(fnGroup, !on);
                });
        if (noShiftSlot) setRowDisabled(shiftRow);
        fixed.addView(shiftRow);
        fnGroup.setVisibility(!noShiftSlot && prefs.koreanShiftHidden() ? View.VISIBLE : View.GONE);
        fixed.addView(fnGroup);
        fixed.addView(fixedRow(L.t("지우기 키 (⌫)", "Delete key (⌫)"), null,
                !prefs.deleteKeyHidden(),
                on -> prefs.raw().edit().putBoolean(Prefs.DELETE_KEY_HIDDEN, !on).apply()));
        list.addView(ResetDialog.button(this, L.t("기능키 순서·유무 사용자화", "Customize function keys"), () -> {
            prefs.resetBottomKeys();
            render();
        }));
    }

    /** 쉼표·온점 키의 줄 이름: 다른 글자로 바꿨으면 그 글자를 괄호 안에 보여 준다. */
    private String rowName(String id) {
        if (BottomKeys.COMMA.equals(id)) return L.t("쉼표 키 (", "Comma key (") + prefs.keyChar(",") + ")";
        if (BottomKeys.PERIOD.equals(id)) return L.t("온점 키 (", "Period key (") + prefs.keyChar(".") + ")";
        return BottomKeys.label(id);
    }

    /** 쉼표·온점 키가 입력할 글자를 정하는 하위 버튼. 오른쪽에 지금 글자를 보여 준다. */
    private View charButton(String id, TextView nameView) {
        String slot = BottomKeys.COMMA.equals(id) ? "," : ".";
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int h = Ui.dp(this, 14);
        row.setPadding(h, Ui.dp(this, 12), h, Ui.dp(this, 12));
        row.setBackground(Ui.ripple(accentColor & 0x00FFFFFF | 0x33000000,
                Ui.round(accentColor & 0x00FFFFFF | 0x1F000000, Ui.dp(this, 12)), Ui.dp(this, 12)));
        if (NeuUi.on) NeuUi.button(row, NeuUi.surface, Ui.dp(this, 12));   // Neumorphism: 솟아오른 버튼
        row.addView(text(L.t("다른 키로 설정", "Change key"), 15, accentColor),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView current = text(prefs.keyChar(slot), 15, accentColor);
        current.setPadding(0, 0, Ui.dp(this, 8), 0);
        row.addView(current);
        row.addView(new Chevron(this, accentColor));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> editChar(slot, () -> {
            current.setText(prefs.keyChar(slot));
            nameView.setText(rowName(id));
            updatePreview();
        }));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        row.setLayoutParams(lp);
        SettingsWidgets.metroButton(row);   // Metro: 다른 버튼처럼 테두리 네모
        return row;
    }

    /** 언어 전환 키의 하위 버튼: 기호 자판에서 그 자리에 놓을 키를 고른다. 오른쪽에 지금 고른 키를 보여 준다. */
    private View symbolGlobeButton() {
        String[] ids = BottomKeys.SYMBOL_GLOBE_CHOICES;
        String[] names = new String[ids.length], shortNames = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            names[i] = BottomKeys.symbolGlobeChoice(ids[i]);
            shortNames[i] = BottomKeys.symbolGlobeLabel(ids[i]);
        }
        return choiceButton(L.t("기호 자판에서는", "On the symbol keyboard"),
                BottomKeys.symbolGlobeKey(null), ids, names, shortNames,
                prefs::symbolGlobeKey, prefs::setSymbolGlobeKey);
    }

    /** 커서 이동 키의 하위 항목 '모드': 키 · 조이스틱 · 작은 조이스틱 (조이스틱은 순서상 앞뒤 두 키 사이 위에 동그랗게 끼운다). */
    private View cursorModeButton() {
        String[] ids = BottomKeys.CURSOR_MODES;
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) names[i] = BottomKeys.cursorModeLabel(ids[i]);
        return choiceButton(L.t("모드", "Mode"), BottomKeys.cursorMode(null), ids, names, names,
                prefs::cursorKeyMode, prefs::setCursorKeyMode);
    }

    /**
     * 이름과 지금 고른 값을 한 줄에 보이고, 누르면 버튼 아래에 드롭다운이 펼쳐지는 하위 항목 버튼 ('기호 자판에서는', 커서 이동 키 '모드').
     * names는 드롭다운에, shortNames는 버튼에 보이는 이름이다. defaultId에는 '기본'이 붙는다.
     */
    private View choiceButton(String titleText, String defaultId, String[] ids, String[] names, String[] shortNames,
                              java.util.function.Supplier<String> now, java.util.function.Consumer<String> pick) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int h = Ui.dp(this, 14);
        row.setPadding(h, Ui.dp(this, 12), h, Ui.dp(this, 12));
        row.setBackground(Ui.ripple(accentColor & 0x00FFFFFF | 0x33000000,
                Ui.round(accentColor & 0x00FFFFFF | 0x1F000000, Ui.dp(this, 12)), Ui.dp(this, 12)));
        if (NeuUi.on) NeuUi.button(row, NeuUi.surface, Ui.dp(this, 12));   // Neumorphism: 솟아오른 버튼
        TextView title = text(titleText, 15, accentColor);
        TextView current = text(shortNames[Math.max(0, java.util.Arrays.asList(ids).indexOf(now.get()))], 15, accentColor);
        int gap = Ui.dp(this, 12), valuePad = Ui.dp(this, 8);
        // 쉼표·온점 키의 '다른 키로 설정'처럼 이름과 지금 고른 키를 한 줄에 놓는다. 자리가 모자라면 고른 키의 글씨를
        // 최소 크기까지 줄여 한 줄에 맞추고, 그래도 안 되면 이름 아래에 작게 놓는다.
        LinearLayout texts = new LinearLayout(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
                float full = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15, dm);
                float min = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, dm);
                // 15sp로 잰 너비에서 비례로 크기를 구한다. 글자 크기를 바꿔 가며 재면 레이아웃을 다시 요청해 끝없이 돈다.
                android.text.TextPaint paint = new android.text.TextPaint(title.getPaint());
                paint.setTextSize(full);
                float titleW = paint.measureText(title.getText().toString());
                float valueW = paint.measureText(current.getText().toString());
                float size = full;
                boolean oneLine = true;
                if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && valueW > 0) {
                    float room = MeasureSpec.getSize(widthSpec) - titleW - gap - valuePad - Ui.dp(getContext(), 2);
                    if (room < valueW) {
                        size = (float) Math.floor(full * room / valueW * 2) / 2;   // 0.5px 단위로 내려 같은 너비에서 늘 같은 값
                        if (size < min) {
                            oneLine = false;
                            size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 13, dm);
                        }
                    }
                }
                int o = oneLine ? HORIZONTAL : VERTICAL;
                if (getOrientation() != o) setOrientation(o);
                LinearLayout.LayoutParams tp = (LinearLayout.LayoutParams) title.getLayoutParams();
                tp.width = oneLine ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT;
                tp.weight = oneLine ? 1f : 0f;
                if (current.getTextSize() != size) current.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
                current.setAlpha(oneLine ? 1f : 0.8f);
                current.setPadding(0, 0, oneLine ? valuePad : 0, 0);
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        current.setMaxLines(1);   // onMeasure 안에서 부르면 레이아웃을 다시 요청한다
        texts.setGravity(Gravity.CENTER_VERTICAL);
        texts.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(current, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(new Chevron(this, accentColor));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            int checked = Math.max(0, java.util.Arrays.asList(ids).indexOf(now.get()));
            // 항목이 몇 개뿐이라 대화상자 대신 버튼 아래에 펼친다.
            DropdownMenu.of(v, names, checked).defaultIndex(java.util.Arrays.asList(ids).indexOf(defaultId)).show(which -> {
                pick.accept(ids[which]);
                current.setText(shortNames[which]);
                updatePreview();
            });
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        row.setLayoutParams(lp);
        SettingsWidgets.metroButton(row);   // Metro: 다른 버튼처럼 테두리 네모
        return row;
    }

    /** 쉼표·온점 키가 입력할 한 글자를 적는 대화상자. */
    private void editChar(String slot, Runnable done) {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(true);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2)});   // 코드 포인트 하나는 최대 두 칸
        input.setText(prefs.keyChar(slot));
        input.setSelection(input.getText().length());
        input.setGravity(Gravity.CENTER);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        int pad = Ui.dp(this, 20);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        box.addView(text(L.t("이 키가 입력할 글자를 한 글자만 적어 주세요 (예: ? ! …). 길게 누르기·밀기 설정은 그대로 이어집니다.", "Enter a single character for this key to type (e.g. ? ! …). Long-press and swipe settings stay the same."), 13, hintColor));
        box.addView(input);
        AppDialog d = AppTheme.dialogBuilder(this)
                .setTitle(slot.equals(",") ? L.t("쉼표 키 다른 키로 설정", "Change comma key") : L.t("온점 키 다른 키로 설정", "Change period key"))
                .setView(box)
                .setPositiveButton(L.t("저장", "Save"), null)
                .setNeutralButton(L.t("기본값", "Default"), (dlg, w) -> {
                    prefs.setKeyChar(slot, slot);
                    done.run();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .create();
        d.setOnShowListener(x -> d.getButton(AppDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = input.getText().toString();
            if (s.isEmpty() || s.codePointCount(0, s.length()) != 1 || Character.isWhitespace(s.codePointAt(0))) {
                Toast.makeText(this, L.t("공백이 아닌 한 글자만 적어 주세요", "Enter a single character other than a space"), Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.setKeyChar(slot, s);
            done.run();
            d.dismiss();
        }));
        d.show();
    }

    private View subGroup(int leftMarginDp, View... children) {
        View group = SettingsWidgets.subGroup(this, accentColor, leftMarginDp, children);
        if (Metro.on && group.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            // Metro 하위 묶음은 설정 화면의 항목 사이 여백(토글 아래 여백)을 아래에 품는다. 이 화면은 줄마다 위아래 안쪽 여백으로
            // 항목 사이를 띄우므로, 그 여백까지 더하면 하위 항목이 있는 줄 아래만 더 벌어진다: 없앤다 (펼치고 접을 때도 0).
            ((ViewGroup.MarginLayoutParams) group.getLayoutParams()).bottomMargin = 0;
            group.setTag(R.id.shown_margins, new int[]{0, 0, 0});
        }
        return group;
    }

    /** fixedRow로 만든 줄을 쓸 수 없는 상태로: 글자를 흐리게 하고 스위치를 끈다. */
    private static void setRowDisabled(View row) {
        ViewGroup g = (ViewGroup) row;
        g.getChildAt(0).setAlpha(0.5f);   // 이름·설명
        g.getChildAt(g.getChildCount() - 1).setEnabled(false);   // 스위치
    }

    /** 순서를 바꾸지 않는 키(Shift 키·⌫)의 줄: 이름·설명과 켜고 끄기. */
    private View fixedRow(String label, String hint, boolean shown, java.util.function.Consumer<Boolean> onChange) {
        return fixedRow(label, hint, shown, L.t(label + " 표시", "Show " + label), onChange);
    }

    private View fixedRow(String label, String hint, boolean shown, String description,
                          java.util.function.Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(label, 16, textColor);
        texts.addView(name);
        TextView hintView = hint == null ? null : text(hint, 12, hintColor);
        if (hintView != null) texts.addView(hintView);
        metroRow(row, name, hintView);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ExpressiveSwitch sw = new ExpressiveSwitch(this, accentColor, onAccentColor, hintColor, card);
        sw.setCheckedImmediately(shown);
        sw.setContentDescription(description);
        sw.setOnCheckedChangeListener(checked -> {
            onChange.accept(checked);
            updatePreview();
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(this, 8);
        row.addView(sw, slp);
        return row;
    }

    /** 키 한 줄: 이름·설명, 켜고 끄기, 끌어서 옮기는 손잡이(≡). */
    private View keyRow(String id) {
        // parts: {이름·설명을 담은 틀, 하위 묶음, 스위치, 손잡이}
        final View[] parts = new View[4];
        LinearLayout row = new LinearLayout(this) {
            /**
             * Metro: 하위 항목이 있는 줄의 스위치·손잡이는 줄 전체가 아니라 항목의 글(이름의 위)부터 하위 버튼(바깥 여백 제외)까지의
             * 가운데에 놓는다. 하위 묶음을 펼치고 접는 동안에도 그 높이를 따라 함께 움직인다.
             */
            @Override
            protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                if (!Metro.on || parts[1] == null || parts[2] == null) return;
                ViewGroup head = (ViewGroup) parts[0];
                View texts = (View) head.getParent();
                View group = parts[1];
                View firstText = head.getChildAt(0), lastText = head.getChildAt(head.getChildCount() - 1);
                int top = texts.getTop() + head.getTop() + firstText.getTop();
                int bottom = texts.getTop() + head.getTop() + lastText.getBottom();
                if (group.getVisibility() != GONE) {
                    // 하위 버튼 아래의 바깥 여백은 줄 사이 여백이므로 뺀다 (펼친 정도만큼).
                    int trail = Math.round(Ui.dp(getContext(), 6) * Ui.shownFraction(group));
                    bottom = Math.max(bottom, texts.getTop() + group.getBottom() - trail);
                }
                int center = (top + bottom) / 2;
                for (int i = 2; i < parts.length; i++) {
                    View v = parts[i];
                    if (v != null) v.offsetTopAndBottom(center - (v.getTop() + v.getBottom()) / 2);
                }
            }
        };
        row.setTag(id);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        row.setBackground(Ui.round(card, Ui.dp(this, 12)));   // 끌어 올렸을 때 아래 줄이 비치지 않게
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView nameView = text(rowName(id), 16, textColor);
        String hint = BottomKeys.hint(id);
        TextView hintView = hint == null ? null : text(hint, 12, hintColor);
        if (Metro.on) {
            // Metro: 이름·설명은 스위치·손잡이 높이(44dp)의 틀 가운데에 둔다. 하위 항목이 있어도 이름이 하위 항목이 없는 줄과
            // 같은 자리에 놓여, 위 항목과의 거리가 다른 항목 사이와 같다.
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.VERTICAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setMinimumHeight(Ui.dp(this, 44));
            head.addView(nameView);
            if (hintView != null) head.addView(hintView);
            texts.addView(head);
            parts[0] = head;
        } else {
            texts.addView(nameView);
            if (hintView != null) texts.addView(hintView);
        }
        metroRow(row, nameView, hintView);
        // 쉼표·온점 키는 켜면 하위 항목으로 다른 글자로 바꾸는 버튼이 나온다 (설정 화면의 하위 항목과 같은 모양).
        View charGroup = null;
        if (BottomKeys.COMMA.equals(id) || BottomKeys.PERIOD.equals(id)) {
            LinearLayout edit = new LinearLayout(this);
            edit.setOrientation(LinearLayout.VERTICAL);
            edit.addView(charButton(id, nameView));
            charGroup = subGroup(0, edit);
            charGroup.setVisibility(prefs.bottomKeyShown(id) ? View.VISIBLE : View.GONE);
            texts.addView(charGroup);
        }
        // 언어 전환 키는 켜면 하위 항목으로 기호 자판에서 그 자리에 놓을 키(기본 이모지 키)를 고르는 버튼이 나온다.
        if (BottomKeys.GLOBE.equals(id)) {
            LinearLayout edit = new LinearLayout(this);
            edit.setOrientation(LinearLayout.VERTICAL);
            edit.addView(symbolGlobeButton());
            charGroup = subGroup(0, edit);
            charGroup.setVisibility(prefs.bottomKeyShown(id) ? View.VISIBLE : View.GONE);
            texts.addView(charGroup);
        }
        // 커서 이동 키는 켜면 하위 항목으로 모드(키 · 조이스틱 · 작은 조이스틱)를 고르는 버튼이 나온다.
        if (BottomKeys.CURSOR.equals(id)) {
            LinearLayout edit = new LinearLayout(this);
            edit.setOrientation(LinearLayout.VERTICAL);
            edit.addView(cursorModeButton());
            charGroup = subGroup(0, edit);
            charGroup.setVisibility(prefs.bottomKeyShown(id) ? View.VISIBLE : View.GONE);
            texts.addView(charGroup);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parts[1] = charGroup;

        ExpressiveSwitch sw = new ExpressiveSwitch(this, accentColor, onAccentColor, hintColor, card);
        sw.setCheckedImmediately(prefs.bottomKeyShown(id));
        sw.setContentDescription(L.t(BottomKeys.label(id) + " 표시", "Show " + BottomKeys.label(id)));
        final View group = charGroup;
        sw.setOnCheckedChangeListener(checked -> {
            if (!checked && shownCount() <= 1) {
                // 맨 아래 줄이 비지 않도록 마지막 키는 끌 수 없다.
                Toast.makeText(this, L.t("적어도 한 키는 남겨 두어야 합니다", "At least one key must stay on"), Toast.LENGTH_SHORT).show();
                sw.post(sw::toggle);
                return;
            }
            if (checked && !prefs.bottomKeyShown(id) && shownCount() >= BottomKeys.MAX_SHOWN) {
                // 맨 아래 줄에는 스페이스바를 포함해 MAX_SHOWN개까지만 켤 수 있다 (Shift 키·⌫는 세지 않는다).
                Toast.makeText(this, L.t("기능키는 스페이스바를 포함해 " + BottomKeys.MAX_SHOWN + "개까지 켤 수 있습니다",
                        "Up to " + BottomKeys.MAX_SHOWN + " function keys can be on, including the space bar"),
                        Toast.LENGTH_SHORT).show();
                sw.post(sw::toggle);
                return;
            }
            prefs.setBottomKeyShown(id, checked);
            if (group != null) Ui.setVisibleAnimated(group, checked);
            updatePreview();
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(this, 8);
        row.addView(sw, slp);
        parts[2] = sw;

        View handle = new DragHandle(this, hintColor);
        handle.setContentDescription(L.t(BottomKeys.label(id) + " 순서 바꾸기", "Reorder " + BottomKeys.label(id)));
        handle.setOnTouchListener((v, ev) -> onHandleTouch(row, ev));
        // 끌 수 없는 화면 읽기(TalkBack) 사용자를 위해 '위로·아래로 옮기기' 동작도 둔다.
        handle.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                        ACTION_MOVE_UP, L.t("위로 옮기기", "Move up")));
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                        ACTION_MOVE_DOWN, L.t("아래로 옮기기", "Move down")));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == ACTION_MOVE_UP) return moveBy(row, -1);
                if (action == ACTION_MOVE_DOWN) return moveBy(row, 1);
                return super.performAccessibilityAction(host, action, args);
            }
        });
        row.addView(handle, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        parts[3] = handle;
        return row;
    }

    // ---------------------------------------------------------------- 끌어서 순서 바꾸기

    private static final int ACTION_MOVE_UP = 0x7E570001, ACTION_MOVE_DOWN = 0x7E570002;

    /** 줄을 한 칸 위(-1)나 아래(+1)로 옮기고 순서를 저장한다. */
    private boolean moveBy(View row, int delta) {
        if (dragging != null) return false;
        int from = keyList.indexOfChild(row), to = from + delta;
        if (from < 0 || to < 0 || to >= keyList.getChildCount()) return false;
        keyList.removeView(row);
        keyList.addView(row, to);
        saveOrder();
        return true;
    }

    private void saveOrder() {
        String[] ids = new String[keyList.getChildCount()];
        for (int i = 0; i < ids.length; i++) ids[i] = (String) keyList.getChildAt(i).getTag();
        prefs.setBottomKeyOrder(ids);
        updatePreview();
    }

    /** 끌기를 시작할 때의 줄 순서 (화면 배치 그대로). */
    private final java.util.List<View> dragRows = new java.util.ArrayList<>();
    private View dragging;
    private int dragFrom, dragTo;
    private float dragDownY;

    private boolean onHandleTouch(View row, android.view.MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                if (dragging != null) return false;
                dragging = row;
                dragRows.clear();
                for (int i = 0; i < keyList.getChildCount(); i++) dragRows.add(keyList.getChildAt(i));
                dragFrom = dragTo = dragRows.indexOf(row);
                dragDownY = ev.getRawY();
                keyList.getParent().requestDisallowInterceptTouchEvent(true);   // 끄는 동안 화면이 스크롤되지 않게
                // 크기는 그대로 두고 그림자만 띄워, 끌어 올린 줄의 좌우가 카드 밖으로 넘치지 않게 한다.
                row.animate().translationZ(Metro.on ? 0 : Ui.dp(this, 8)).setDuration(120).start();   // Metro에는 그림자가 없다
                row.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                return true;
            case android.view.MotionEvent.ACTION_MOVE: {
                if (dragging != row) return false;
                // 목록 안에서만 움직이게 한다.
                float dy = ev.getRawY() - dragDownY;
                // 끌고 있는 줄의 가운데가 맨 위 줄의 가운데 조금 위부터 맨 아래 줄의 가운데 조금 아래까지 움직이게 한다.
                // 줄의 위아래 끝으로 막으면 줄의 가운데가 맨 아래 줄의 가운데를 넘지 못해(같거나 낮은 높이일 때)
                // 맨 아래 항목 아래로 옮길 수 없었다.
                View first = dragRows.get(0), last = dragRows.get(dragRows.size() - 1);
                float rowCenter = row.getTop() + row.getHeight() / 2f;
                float minDy = first.getTop() + first.getHeight() / 2f - 1 - rowCenter;
                float maxDy = last.getTop() + last.getHeight() / 2f + 1 - rowCenter;
                dy = Math.max(minDy, Math.min(maxDy, dy));
                row.setTranslationY(dy);
                // 끌고 있는 줄의 가운데가 지나간 줄 수만큼 자리를 옮긴다.
                float center = row.getTop() + dy + row.getHeight() / 2f;
                int to = 0;
                for (View other : dragRows) {
                    if (other == row) continue;
                    if (center > other.getTop() + other.getHeight() / 2f) to++;
                }
                if (to != dragTo) {
                    dragTo = to;
                    if (android.os.Build.VERSION.SDK_INT >= 27) {
                        row.performHapticFeedback(android.view.HapticFeedbackConstants.TEXT_HANDLE_MOVE);
                    }
                    layoutOthers();
                }
                return true;
            }
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL:
                if (dragging != row) return false;
                drop();
                return true;
            default:
                return dragging == row;
        }
    }

    /** 끌고 있는 줄을 dragTo에 놓았다고 보고, 나머지 줄들을 그 순서의 자리로 미끄러뜨린다. */
    private void layoutOthers() {
        java.util.List<View> order = orderWithDrop();
        float top = dragRows.get(0).getTop();
        for (View v : order) {
            if (v != dragging) v.animate().translationY(top - v.getTop()).setDuration(150).start();
            top += v.getHeight();
        }
    }

    private java.util.List<View> orderWithDrop() {
        java.util.List<View> order = new java.util.ArrayList<>(dragRows);
        order.remove(dragging);
        order.add(dragTo, dragging);
        return order;
    }

    /** 손을 떼면 끌던 줄을 새 자리에 내려놓고, 순서를 저장한 뒤 목록을 그 순서로 다시 놓는다. */
    private void drop() {
        View row = dragging;
        java.util.List<View> order = orderWithDrop();
        float top = dragRows.get(0).getTop();
        for (View v : order) {
            if (v == row) break;
            top += v.getHeight();
        }
        row.animate().translationY(top - row.getTop()).translationZ(0).setDuration(150)
                .withEndAction(() -> {
                    keyList.removeAllViews();
                    for (View v : order) {
                        v.animate().cancel();
                        v.setTranslationY(0);
                        keyList.addView(v);
                    }
                    if (dragTo != dragFrom) saveOrder();
                    dragging = null;
                })
                .start();
    }

    /** 끌어서 옮기는 손잡이(≡): 가로줄 세 개. */
    private static final class DragHandle extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        DragHandle(Context context, int color) {
            super(context);
            paint.setColor(color);
            paint.setStrokeWidth(Ui.dp(context, 2));
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float hw = Ui.dp(getContext(), 8), gap = Ui.dp(getContext(), 5);
            for (int i = -1; i <= 1; i++) c.drawLine(cx - hw, cy + i * gap, cx + hw, cy + i * gap, paint);
        }
    }

    private int shownCount() {
        int n = 0;
        for (String id : BottomKeys.DEFAULT_ORDER) if (prefs.bottomKeyShown(id)) n++;
        return n;
    }

    /** 실제 자판과 같은 계산으로 만든 한글 자판의 맨 아래 줄을 그린다. */
    private void updatePreview() {
        preview.setLayout(KeyboardLayout.bottomRowPreview(prefs));
    }

    /** 뒤로 가기: 검색창이나 키보드 시험 입력창이 열려 있으면 그것부터 닫고, 그다음에 이전 화면으로 간다 (Android 12 이하). */
    @Override
    public void onBackPressed() {
        if (!SettingsFrame.consumeBack(this) && !SettingsFrame.metroBack(this)) super.onBackPressed();
    }
    /** Metro: 줄을 다른 설정 줄처럼 (크고 가는 이름, 카드 없이 바탕색, 왼쪽 선 맞춤). 끌어 올려도 아래 줄이 비치지 않게 바탕을 칠한다. */
    private void metroRow(LinearLayout row, TextView name, TextView hint) {
        if (!Metro.on) return;
        row.setPadding(0, row.getPaddingTop(), row.getPaddingRight(), row.getPaddingBottom());
        row.setBackground(Ui.round(bg, 0));
        Metro.text(name, 20, Metro.light(), 16);
        if (hint != null) Metro.text(hint, 14, Metro.regular(), 12);
    }

}
