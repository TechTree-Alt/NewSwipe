package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.ThemeArt;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.List;

/**
 * 테마 화면의 '내 테마' 묶음: 보관함({@link ThemeLibrary})의 테마를 작은 키보드 그림 카드로 두 줄씩 보여 준다.
 * <ul>
 *   <li>카드를 누르면 그 테마를 키보드에 적용한다. 쓰고 있는 카드를 누르거나 길게 누르거나 ⋮를 누르면 할 일(편집·복제·이름 바꾸기·
 *       코드 복사·공유·삭제)을 고른다.</li>
 *   <li>'새 테마 만들기'는 지금 키보드 모양에서 시작하는 편집 화면({@link ThemeEditorActivity})을 연다.</li>
 *   <li>'테마 가져오기'는 받은 테마 코드({@link SharedTheme}, 클립보드나 붙여 넣기)를 보여 주고 더한다. 코드 복사·공유도 같은 코드다.</li>
 *   <li>테마 갤러리({@link #buildGallery})는 다른 사람들이 올린 테마를 보여 주고, 내 테마를 GitHub 제출 양식으로 올리게 한다.</li>
 * </ul>
 * 테마를 바꾸면 changed를 불러 설정 화면을 새로 그리게 한다.
 */
final class MyThemesSection {
    private final Activity a;
    private final SettingsWidgets widgets;
    private final AppTheme colors;
    private final Prefs prefs;
    private final ThemeLibrary lib;
    private final Runnable changed;

    MyThemesSection(Activity a, SettingsWidgets widgets, AppTheme colors, Prefs prefs, Runnable changed) {
        this.a = a;
        this.widgets = widgets;
        this.colors = colors;
        this.prefs = prefs;
        this.lib = new ThemeLibrary(prefs.raw());
        this.changed = changed;
    }

    /** 맨 윗줄 키에 쓸 글자 (카드 그림). */
    static String sampleLetters() {
        return L.t("ㅂㅈㄷㄱㅅㅛㅕ", "qwertyu");
    }

    /** 백업으로 테마 값만 들어와 보관함에 없는 쓰고 있는 테마를 보관함에 더한다. */
    void adoptActive() {
        if (lib.adoptActive(lib.nextName(L.t("가져온 테마", "Imported theme"))) != null) SettingsActivity.settingsReplaced();
    }

    // ---------------------------------------------------------------- 목록

    void build(LinearLayout box) {
        // 카드 줄은 카드 안쪽 여백까지 조금 넓게 깔리므로 (고른 카드의 강조색 면) 여백에서 잘리지 않게
        box.setClipToPadding(false);
        box.setClipChildren(false);
        List<ThemeLibrary.Entry> all = lib.list();
        ThemeLibrary.Entry active = lib.active();
        if (all.isEmpty()) {
            box.addView(widgets.note(L.t("아직 만든 테마가 없습니다. 키 색뿐 아니라 키 모양·테두리·키 배경까지 마음대로 꾸며 보세요. "
                            + "추천 스타일에서 골라 시작하면 쉽습니다.",
                    "No themes yet. Style not just key colors but key shape, borders and key backgrounds. "
                            + "Starting from a suggested style makes it easy.")));
        } else {
            box.addView(widgets.note(L.t("눌러서 적용합니다. 길게 누르거나 ⋮를 누르면 편집·공유·삭제할 수 있습니다.",
                    "Tap to apply. Long-press or tap ⋮ to edit, share or delete.")));
            LinearLayout row = null;
            for (int i = 0; i < all.size(); i++) {
                if (i % 2 == 0) {
                    row = new LinearLayout(a);
                    LinearLayout.LayoutParams rlp = SettingsWidgets.matchWrap();
                    rlp.topMargin = Ui.dp(a, 4);
                    rlp.leftMargin = rlp.rightMargin = -Ui.dp(a, 4);   // 카드 안 여백은 두되 바깥 선은 다른 항목과 맞춘다
                    box.addView(row, rlp);
                }
                ThemeLibrary.Entry e = all.get(i);
                row.addView(card(e, active != null && active.id.equals(e.id)), cell());
            }
            // 홀수면 빈 칸으로 너비만 채운다 (높이를 정하지 않은 빈 View는 남은 높이를 모두 차지하므로 1px로)
            if (all.size() % 2 == 1) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
        }
        LinearLayout.LayoutParams gap = SettingsWidgets.matchWrap();
        View create = iconButton(L.t("새 테마 만들기", "Create a theme"), Icons.MENU_THEME, v -> create());
        gap.topMargin = Ui.dp(a, 10);
        box.addView(create, gap);
        box.addView(iconButton(L.t("테마 가져오기", "Import a theme"), Icons.IMPORT, v -> importCode()));
        box.addView(widgets.note(L.t("다른 사람이 공유한 테마 코드를 가져옵니다.", "Imports a theme code someone shared.")));
    }

    private LinearLayout.LayoutParams cell() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** 테마 카드: 작은 키보드 그림, 이름과 '사용 중', ⋮. */
    private View card(ThemeLibrary.Entry e, boolean isActive) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 4);
        card.setPadding(pad, pad, pad, Ui.dp(a, 2));
        float r = Ui.dp(a, 16);
        card.setBackground(Ui.ripple(Ui.tint(colors.text), isActive && !Metro.on ? Ui.round(Ui.tint(colors.accent), r) : null, r));

        ThemeArt art = new ThemeArt(a);
        art.set(e.theme, sampleLetters(), isActive, colors.accent);
        card.addView(art, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 96)));

        LinearLayout line = new LinearLayout(a);
        line.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(a);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(a);
        name.setText(e.name);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);   // 설정 검색이 항목(16sp)으로 모으지 않게
        name.setTextColor(isActive ? colors.accent : colors.text);
        if (isActive && !Metro.on) name.setTypeface(Ui.bold(a));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(name);
        if (isActive) {
            TextView using = new TextView(a);
            using.setText(L.t("사용 중", "In use"));
            using.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            using.setTextColor(colors.accent);
            texts.addView(using);
        }
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(a, 4);
        line.addView(texts, tlp);
        TextView more = new TextView(a);
        more.setText("⋮");
        more.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        more.setTextColor(colors.hint);
        more.setGravity(Gravity.CENTER);
        more.setBackground(Ui.ripple(Ui.tint(colors.text), null, Ui.dp(a, 20)));
        more.setContentDescription(L.t(e.name + " 더 보기", "More for " + e.name));
        more.setOnClickListener(v -> actions(e, isActive));
        line.addView(more, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));
        card.addView(line, SettingsWidgets.matchWrap());

        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(e.name + (isActive ? L.t(", 사용 중", ", in use") : ""));
        card.setOnClickListener(v -> {
            if (isActive) {
                actions(e, true);
            } else {
                haptic(v);
                lib.apply(e);
                changed.run();
            }
        });
        card.setOnLongClickListener(v -> {
            actions(e, isActive);
            return true;
        });
        Metro.tilt(card);
        LinearLayout.LayoutParams lp = cell();
        lp.leftMargin = lp.rightMargin = Ui.dp(a, 2);
        card.setLayoutParams(lp);
        return card;
    }

    private static void haptic(View v) {
        if (v.isHapticFeedbackEnabled()) {
            v.performHapticFeedback(android.os.Build.VERSION.SDK_INT >= 30 ? android.view.HapticFeedbackConstants.CONFIRM
                    : android.view.HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    // ---------------------------------------------------------------- 만들기

    /** 새 테마: 쓰고 있는 내 테마나 지금 키보드 모양에서 시작한다. */
    void create() {
        if (lib.full()) {
            Toast.makeText(a, L.t("내 테마는 " + ThemeLibrary.MAX + "개까지 저장할 수 있습니다. 쓰지 않는 테마를 지워 주세요",
                    "You can keep up to " + ThemeLibrary.MAX + " themes. Delete some you don't use"), Toast.LENGTH_LONG).show();
            return;
        }
        a.startActivity(ThemeEditorActivity.newTheme(a, lib.nextName(L.t("내 테마", "My theme")), currentLook(a, prefs)));
    }

    /** 지금 키보드의 모양 (내 테마를 쓰면 그 테마, 아니면 고른 모드·색·곡률·그림자를 옮긴 테마). */
    static CustomTheme currentLook(Context c, Prefs prefs) {
        CustomTheme mine = prefs.customTheme();
        if (mine != null) return mine;
        return KeyboardTheme.of(c).toCustom(prefs.keyRadiusDp(), prefs.keyShadow() ? prefs.keyShadowStrength() : 0);
    }

    /**
     * 테마 모드 줄을 골랐을 때: 마지막에 쓴(없으면 맨 앞) 보관함 테마를 적용한다. 보관함이 비었으면 새 테마 만들기 화면을 연다.
     *
     * @return 적용했으면 true (화면을 다시 그린다), 편집 화면을 열었으면 false
     */
    boolean switchOn() {
        ThemeLibrary.Entry e = lib.get(prefs.customThemeId());
        if (e == null) {
            List<ThemeLibrary.Entry> all = lib.list();
            if (!all.isEmpty()) e = all.get(0);
        }
        if (e == null) {
            create();
            return false;
        }
        lib.apply(e);
        return true;
    }

    /** 테마 모드 줄의 그림에 쓸 테마: 쓰고 있거나 마지막에 쓴 테마, 없으면 첫 테마, 그것도 없으면 첫 추천 스타일. */
    CustomTheme modeArt() {
        CustomTheme mine = prefs.customTheme();
        if (mine != null) return mine;
        ThemeLibrary.Entry e = lib.get(prefs.customThemeId());
        if (e != null) return e.theme;
        List<ThemeLibrary.Entry> all = lib.list();
        return all.isEmpty() ? CustomTheme.starters().get(0).theme : all.get(0).theme;
    }

    // ---------------------------------------------------------------- 할 일

    private void actions(ThemeLibrary.Entry e, boolean isActive) {
        Context dc = AppTheme.dialogContext(a);
        AppTheme dcColors = AppTheme.of(a);
        LinearLayout list = new LinearLayout(dc);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, Ui.dp(a, 4), 0, 0);
        AppDialog[] dialog = new AppDialog[1];
        Runnable[] then = new Runnable[1];
        java.util.function.BiConsumer<String, Runnable> add = (label, action) -> {
            TextView t = new TextView(dc);
            t.setText(label);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            t.setTextColor(action == null ? Ui.danger(dcColors.dark) : dcColors.text);
            int h = Ui.dp(a, 24);
            t.setPadding(h, Ui.dp(a, 13), h, Ui.dp(a, 13));
            t.setBackground(Ui.ripple(Ui.tint(dcColors.text), null, 0));
            t.setOnClickListener(v -> {
                if (dialog[0] != null) dialog[0].dismiss();
                (action == null ? then[0] : action).run();
            });
            list.addView(t, SettingsWidgets.matchWrap());
        };
        if (!isActive) add.accept(L.t("적용", "Apply"), () -> {
            lib.apply(e);
            changed.run();
        });
        add.accept(L.t("편집", "Edit"), () -> a.startActivity(ThemeEditorActivity.edit(a, e.id)));
        add.accept(L.t("복제", "Duplicate"), () -> {
            if (lib.duplicate(e.id, lib.copyName(e.name)) == null) {
                Toast.makeText(a, L.t("내 테마는 " + ThemeLibrary.MAX + "개까지 저장할 수 있습니다", "You can keep up to "
                        + ThemeLibrary.MAX + " themes"), Toast.LENGTH_LONG).show();
                return;
            }
            changed.run();
        });
        add.accept(L.t("이름 바꾸기", "Rename"), () -> rename(e));
        add.accept(L.t("코드 복사", "Copy code"), () -> copyCode(e));
        add.accept(L.t("공유", "Share"), () -> share(e));
        then[0] = () -> askDelete(e);
        add.accept(L.t("삭제", "Delete"), null);   // null: 위험한 일 (빨간 글자, then[0])
        dialog[0] = AppTheme.accentBuilder(dc)
                .setTitle(e.name)
                .setView(list)
                .setNegativeButton(L.t("닫기", "Close"), null)
                .show();
    }

    private void rename(ThemeLibrary.Entry e) {
        Context dc = AppTheme.dialogContext(a);
        EditText input = new EditText(dc);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(ThemeLibrary.MAX_NAME)});
        input.setText(e.name);
        input.setSelectAllOnFocus(true);
        LinearLayout box = new LinearLayout(dc);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, Ui.dp(a, 4), pad, 0);
        box.addView(input, SettingsWidgets.matchWrap());
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("테마 이름", "Theme name"))
                .setView(box)
                .setPositiveButton(L.t("확인", "OK"), (d, w) -> {
                    ThemeLibrary.Entry now = lib.get(e.id);
                    if (now == null) return;
                    lib.update(e.id, input.getText().toString(), now.theme);
                    changed.run();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
        input.requestFocus();
    }

    private void askDelete(ThemeLibrary.Entry e) {
        ThemeLibrary.Entry active = lib.active();
        boolean using = active != null && active.id.equals(e.id);
        AppTheme.dialogBuilder(a)
                .setTitle(L.t("테마 삭제", "Delete theme"))
                .setMessage(using
                        ? L.t("'" + e.name + "' 테마를 지울까요? 지금 쓰고 있는 테마라 키보드는 고른 모드의 모양으로 돌아갑니다.",
                        "Delete '" + e.name + "'? It's the theme in use, so the keyboard goes back to the look of your chosen mode.")
                        : L.t("'" + e.name + "' 테마를 지울까요?", "Delete '" + e.name + "'?"))
                .setPositiveButton(L.t("삭제", "Delete"), (d, w) -> {
                    lib.remove(e.id);
                    changed.run();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    // ---------------------------------------------------------------- 주고받기

    private void copyCode(ThemeLibrary.Entry e) {
        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return;
        cm.setPrimaryClip(ClipData.newPlainText(L.t("NewSwipe 테마", "NewSwipe theme"), exportCode(e)));
        Toast.makeText(a, L.t("테마 코드를 복사했습니다. 메신저나 메모에 붙여 넣어 나눠 보세요",
                "Theme code copied. Paste it into a message or note to share it"), Toast.LENGTH_LONG).show();
    }

    private void share(ThemeLibrary.Entry e) {
        String text = L.t("NewSwipe 테마 '" + e.name + "'", "NewSwipe theme '" + e.name + "'") + "\n"
                + exportCode(e);
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        try {
            a.startActivity(Intent.createChooser(send, L.t("테마 공유", "Share theme")));
        } catch (android.content.ActivityNotFoundException ex) {
            copyCode(e);
        }
    }

    /** 보관함 테마의 테마 코드 (이름만 담는다). */
    private String exportCode(ThemeLibrary.Entry e) {
        return SharedTheme.of(e.name, "", "", appVersion(), e.theme).toCode();
    }

    private String appVersion() {
        try {
            String v = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
            return v == null ? "" : v;
        } catch (Exception e) {
            return "";
        }
    }

    /** 클립보드에 테마 코드가 있으면 바로 읽고, 없거나 읽지 못하면 붙여 넣는 창을 연다. */
    void importCode() {
        String clip = clipboardText();
        if (ThemeCode.contains(clip)) {
            try {
                confirmImport(SharedTheme.fromCode(clip));
                return;
            } catch (IllegalArgumentException ex) {
                Toast.makeText(a, ex.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
        askPaste(ThemeCode.contains(clip) ? clip : "");
    }

    private void askPaste(String text) {
        Context dc = AppTheme.dialogContext(a);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, Ui.dp(a, 4), pad, 0);
        EditText input = new EditText(dc);
        input.setHint(ThemeCode.PREFIX + "…");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(3);
        input.setMaxLines(8);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setTypeface(Typeface.MONOSPACE);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setText(text);
        box.addView(input);
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("테마 가져오기", "Import a theme"))
                .setMessage(L.t("받은 테마 코드(" + ThemeCode.PREFIX + "로 시작하는 글)를 붙여 넣으세요. 앞뒤에 다른 글이 있어도 됩니다.",
                        "Paste the theme code you received (the text starting with " + ThemeCode.PREFIX + "). Other text around it is fine."))
                .setView(box)
                .setPositiveButton(L.t("가져오기", "Import"), (d, w) -> {
                    String t = input.getText().toString();
                    try {
                        confirmImport(SharedTheme.fromCode(t));
                    } catch (IllegalArgumentException ex) {
                        Toast.makeText(a, ex.getMessage(), Toast.LENGTH_LONG).show();
                        askPaste(t);   // 버튼을 누르면 창이 닫히므로 적은 것을 그대로 두고 다시 연다
                    }
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private void confirmImport(SharedTheme t) {
        confirmAdd(t.theme, t.name, t.byline(), t.description);
    }

    /**
     * 받은 테마를 보여 주고 더할지 묻는다 (가져오기·갤러리). 보관함에 똑같은 테마가 있으면 더하지 않고 그 테마를 적용할지만 묻는다.
     *
     * @param byline 만든 사람 (없으면 "")
     */
    private void confirmAdd(CustomTheme t, String givenName, String byline, String description) {
        ThemeLibrary.Entry same = null;
        for (ThemeLibrary.Entry e : lib.list()) {
            if (e.theme.equals(t)) {
                same = e;
                break;
            }
        }
        String base = givenName == null || givenName.trim().isEmpty() ? lib.nextName(L.t("가져온 테마", "Imported theme"))
                : ThemeLibrary.cleanName(givenName);
        String name = same != null ? same.name : lib.names().contains(base) ? lib.copyName(base) : base;

        Context dc = AppTheme.dialogContext(a);
        AppTheme dcColors = AppTheme.of(a);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, Ui.dp(a, 4), pad, 0);
        ThemeArt art = new ThemeArt(dc);
        art.set(t, sampleLetters(), false, colors.accent);
        box.addView(art, new LinearLayout.LayoutParams(Ui.dp(a, 220), Ui.dp(a, 140)));
        if (!byline.isEmpty() || (description != null && !description.isEmpty())) {
            StringBuilder b = new StringBuilder();
            if (!byline.isEmpty()) b.append(L.t("만든 사람: ", "By ")).append(byline);
            if (description != null && !description.isEmpty()) {
                if (b.length() > 0) b.append("\n\n");
                b.append(description);
            }
            TextView info = new TextView(dc);
            info.setText(b);
            info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            info.setTextColor(dcColors.text);
            info.setLineSpacing(Ui.dp(a, 3), 1f);
            info.setPadding(0, Ui.dp(a, 12), 0, 0);
            box.addView(info, SettingsWidgets.matchWrap());
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(dc);   // 설명이 길어도 버튼이 화면 밖으로 밀리지 않게
        sv.addView(box);
        AppDialog.Builder dlg = AppTheme.accentBuilder(dc).setTitle(name).setView(sv);
        if (same != null) {
            ThemeLibrary.Entry existing = same;
            dlg.setMessage(L.t("이미 내 테마에 있는 테마입니다.", "This theme is already in your themes."))
                    .setPositiveButton(L.t("적용", "Apply"), (d, w) -> {
                        lib.apply(existing);
                        changed.run();
                    });
        } else {
            dlg.setMessage(L.t("이 테마를 내 테마에 더할까요?", "Add this theme to your themes?"))
                    .setPositiveButton(L.t("더하고 적용", "Add and apply"), (d, w) -> {
                        ThemeLibrary.Entry e = addOrWarn(name, t);
                        if (e == null) return;
                        lib.apply(e);
                        changed.run();
                    })
                    .setNeutralButton(L.t("더하기만", "Just add"), (d, w) -> {
                        if (addOrWarn(name, t) != null) changed.run();
                    });
        }
        dlg.setNegativeButton(L.t("취소", "Cancel"), null).show();
    }

    /** 보관함에 더한다. 가득 찼으면 알리고 null. */
    private ThemeLibrary.Entry addOrWarn(String name, CustomTheme t) {
        ThemeLibrary.Entry e = lib.add(name, t);
        if (e == null) {
            Toast.makeText(a, L.t("내 테마는 " + ThemeLibrary.MAX + "개까지 저장할 수 있습니다. 쓰지 않는 테마를 지워 주세요",
                    "You can keep up to " + ThemeLibrary.MAX + " themes. Delete some you don't use"), Toast.LENGTH_LONG).show();
        }
        return e;
    }

    // ---------------------------------------------------------------- 테마 갤러리

    /** 테마 제출 양식 (GitHub 이슈, .github/ISSUE_TEMPLATE/theme.yml). */
    static final String SUBMIT_URL = "https://github.com/TechTree-Alt/NewSwipe/issues/new?template=theme.yml";
    /** 승인된 테마 라벨 (.github/workflows/themes.yml과 같아야 한다). */
    static final String APPROVED_LABEL = "테마(Themes)";
    /** 제출 양식 주소에 코드를 채워 넣는 최대 길이 (더 길면 클립보드로). */
    private static final int MAX_PREFILL = 6000;
    /** 한 번에 보이는 갤러리 테마 수 (더 보기를 누르면 이만큼 더). */
    private static final int PAGE = 12;

    /** 받은 갤러리 (앱이 떠 있는 동안 둔다: 화면을 다시 만들어도 다시 받지 않게). */
    private static SharedTheme.Gallery gallery;
    /** 지금 보이는 갤러리 테마 수. */
    private static int shown = PAGE;

    /**
     * 테마 갤러리: 다른 사람들이 올린 테마를 카드로 보여 주고 눌러 더한다. 인터넷 연결을 쓰지 않는 판(online이 null)은 웹 브라우저로
     * 승인된 테마 이슈 목록을 연다. 갤러리는 누를 때만 받는다 (화면을 열기만 해서는 인터넷에 연결하지 않는다).
     */
    void buildGallery(LinearLayout box, Online online) {
        box.setClipToPadding(false);
        box.setClipChildren(false);
        box.addView(widgets.note(L.t("다른 사람들이 만든 테마를 받아 쓰거나 내 테마를 올려 나눌 수 있습니다.",
                "Get themes other people made, or share one of yours.")));
        if (online == null) {
            box.addView(widgets.button(L.t("웹 브라우저로 갤러리 보기", "Open the gallery in a browser"), v -> openUrl(webUrl())));
            box.addView(widgets.note(L.t("올라온 테마 코드를 복사한 뒤 위의 '테마 가져오기'로 가져오세요.",
                    "Copy a theme code there, then use 'Import a theme' above.")));
        } else if (gallery == null) {
            box.addView(iconButton(L.t("갤러리 불러오기", "Load the gallery"), Icons.REFRESH, v -> loadGallery(online)));
        } else {
            List<SharedTheme> items = gallery.themes;
            String count = L.t("테마 " + items.size() + "개", items.size() + " themes");
            String updated = gallery.updated.length() >= 10 ? gallery.updated.substring(0, 10) : gallery.updated;
            box.addView(widgets.note(updated.isEmpty() ? count : count + L.t(" · " + updated + " 업데이트", " · updated " + updated)));
            if (items.isEmpty()) {
                box.addView(widgets.note(L.t("아직 갤러리에 테마가 없습니다. 첫 테마를 올려 주세요!",
                        "There are no themes in the gallery yet. Be the first to share one!")));
            }
            int n = Math.min(items.size(), shown);
            LinearLayout row = null;
            for (int i = 0; i < n; i++) {
                if (i % 2 == 0) {
                    row = new LinearLayout(a);
                    LinearLayout.LayoutParams rlp = SettingsWidgets.matchWrap();
                    rlp.topMargin = Ui.dp(a, 4);
                    rlp.leftMargin = rlp.rightMargin = -Ui.dp(a, 4);
                    box.addView(row, rlp);
                }
                row.addView(galleryCard(items.get(i)), cell());
            }
            if (n % 2 == 1) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
            if (n < items.size()) {
                box.addView(widgets.button(L.t("더 보기 (" + (items.size() - n) + "개 남음)", "Show more (" + (items.size() - n) + " left)"), v -> {
                    shown += PAGE;
                    changed.run();
                }));
            }
            box.addView(iconButton(L.t("새로 고침", "Refresh"), Icons.REFRESH, v -> loadGallery(online)));
        }
        box.addView(iconButton(L.t("내 테마 갤러리에 올리기", "Share my theme in the gallery"), Icons.SEND, v -> askShare()));
        box.addView(widgets.note(L.t("GitHub의 테마 제출 양식이 열립니다 (GitHub 계정이 필요합니다). 관리자가 확인하면 갤러리에 실립니다.",
                "Opens the theme submission form on GitHub (a GitHub account is needed). It appears in the gallery once a maintainer approves it.")));
    }

    static String webUrl() {
        return "https://github.com/TechTree-Alt/NewSwipe/issues?q=" + android.net.Uri.encode("is:issue label:\"" + APPROVED_LABEL + "\"");
    }

    private void loadGallery(Online online) {
        online.getThemeGallery(a, json -> {
            try {
                gallery = SharedTheme.parseGallery(json);
                shown = PAGE;
            } catch (org.json.JSONException e) {
                Toast.makeText(a, L.t("갤러리를 읽지 못했습니다", "Couldn't read the gallery"), Toast.LENGTH_LONG).show();
                return;
            }
            changed.run();
        });
    }

    /** 갤러리 카드: 작은 키보드 그림, 이름, 만든 사람. 누르면 자세히 보고 더한다. */
    private View galleryCard(SharedTheme p) {
        CustomTheme t = p.theme;
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 4);
        card.setPadding(pad, pad, pad, Ui.dp(a, 8));
        float r = Ui.dp(a, 16);
        card.setBackground(Ui.ripple(Ui.tint(colors.text), null, r));
        ThemeArt art = new ThemeArt(a);
        art.set(t, sampleLetters(), false, colors.accent);
        card.addView(art, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 96)));
        TextView name = new TextView(a);
        name.setText(p.name);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTextColor(colors.text);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), 0);
        card.addView(name);
        TextView by = new TextView(a);
        by.setText(p.byline().isEmpty() ? L.t("알 수 없음", "Unknown") : p.byline());
        by.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        by.setTextColor(colors.hint);
        by.setSingleLine(true);
        by.setEllipsize(TextUtils.TruncateAt.END);
        by.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), 0);
        card.addView(by);
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(p.name + (p.byline().isEmpty() ? "" : ", " + p.byline()));
        card.setOnClickListener(v -> confirmAdd(t, p.name, p.byline(), p.description));
        Metro.tilt(card);
        LinearLayout.LayoutParams lp = cell();
        lp.leftMargin = lp.rightMargin = Ui.dp(a, 2);
        card.setLayoutParams(lp);
        return card;
    }

    /** 올릴 테마를 고른다 (보관함의 테마 목록). */
    private void askShare() {
        List<ThemeLibrary.Entry> all = lib.list();
        if (all.isEmpty()) {
            Toast.makeText(a, L.t("먼저 테마를 만들어 주세요", "Create a theme first"), Toast.LENGTH_LONG).show();
            return;
        }
        if (all.size() == 1) {
            askShareDetails(all.get(0));
            return;
        }
        Context dc = AppTheme.dialogContext(a);
        AppTheme dcColors = AppTheme.of(a);
        LinearLayout list = new LinearLayout(dc);
        list.setOrientation(LinearLayout.VERTICAL);
        AppDialog[] dialog = new AppDialog[1];
        for (ThemeLibrary.Entry e : all) {
            LinearLayout row = new LinearLayout(dc);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int h = Ui.dp(a, 20);
            row.setPadding(h, Ui.dp(a, 6), h, Ui.dp(a, 6));
            ThemeArt art = new ThemeArt(dc);
            art.set(e.theme, "", false, colors.accent);
            row.addView(art, new LinearLayout.LayoutParams(Ui.dp(a, 72), Ui.dp(a, 48)));
            TextView t = new TextView(dc);
            t.setText(e.name);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            t.setTextColor(dcColors.text);
            t.setPadding(Ui.dp(a, 14), 0, 0, 0);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setBackground(Ui.ripple(Ui.tint(dcColors.text), null, 0));
            row.setOnClickListener(v -> {
                if (dialog[0] != null) dialog[0].dismiss();
                askShareDetails(e);
            });
            list.addView(row, SettingsWidgets.matchWrap());
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(dc);
        sv.addView(list);
        dialog[0] = AppTheme.accentBuilder(dc)
                .setTitle(L.t("올릴 테마 고르기", "Choose a theme to share"))
                .setView(sv)
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    /** 이름·만든 사람·설명을 적고 GitHub 제출 양식을 연다. */
    private void askShareDetails(ThemeLibrary.Entry e) {
        Context dc = AppTheme.dialogContext(a);
        android.content.SharedPreferences store = a.getSharedPreferences("themes_share", Context.MODE_PRIVATE);   // 지난번에 적은 제작자 이름
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 20);
        box.setPadding(pad, Ui.dp(a, 4), pad, 0);
        EditText name = shareField(dc, L.t("테마 이름", "Theme name"), SharedTheme.MAX_NAME, false, e.name);
        EditText author = shareField(dc, L.t("만든 사람 (선택)", "Made by (optional)"), SharedTheme.MAX_AUTHOR, false,
                store.getString("author", ""));
        EditText desc = shareField(dc, L.t("설명 (선택)", "Description (optional)"), SharedTheme.MAX_DESCRIPTION, true, "");
        box.addView(name);
        box.addView(author);
        box.addView(desc);
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("갤러리에 올리기", "Share in the gallery"))
                .setMessage(L.t("GitHub의 테마 제출 양식이 열리고 테마 코드가 채워집니다. 제출하면 관리자가 확인한 뒤 갤러리에 실립니다. "
                                + "갤러리에는 이름·만든 사람·설명과 제출한 GitHub 아이디가 보입니다.",
                        "The theme submission form opens on GitHub with the theme code filled in. Once a maintainer approves it, "
                                + "it appears in the gallery with the name, author, description and your GitHub username."))
                .setView(box)
                .setPositiveButton(L.t("양식 열기", "Open the form"), (d, w) -> {
                    String n = name.getText().toString().trim();
                    String au = author.getText().toString().trim();
                    store.edit().putString("author", au).apply();
                    submit(SharedTheme.of(n.isEmpty() ? e.name : n, au, desc.getText().toString(), appVersion(), e.theme));
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private EditText shareField(Context dc, String hint, int max, boolean multi, String text) {
        EditText f = new EditText(dc);
        f.setHint(hint);
        f.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        if (multi) {
            f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            f.setMinLines(2);
            f.setMaxLines(5);
            f.setGravity(Gravity.TOP | Gravity.START);
        } else {
            f.setSingleLine(true);
            f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        }
        f.setText(text);
        return f;
    }

    /** 코드를 채운 GitHub 제출 양식을 연다. 코드가 너무 길어 주소에 넣지 못하면 클립보드에 두고 붙여 넣게 한다. */
    private void submit(SharedTheme p) {
        String code = p.toCode();
        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(L.t("NewSwipe 테마", "NewSwipe theme"), code));
        String url = SUBMIT_URL + "&title=" + android.net.Uri.encode(L.t("[테마] ", "[Theme] ") + p.name);
        if (code.length() <= MAX_PREFILL) {
            url += "&code=" + android.net.Uri.encode(code);
            Toast.makeText(a, L.t("양식에 코드를 채웠습니다 (클립보드에도 복사했습니다)", "The form is filled in (the code is also copied)"),
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(a, L.t("테마 코드를 복사했습니다. 양식의 '테마 코드' 칸에 붙여 넣어 주세요",
                    "Theme code copied. Paste it into the 'Theme code' field"), Toast.LENGTH_LONG).show();
        }
        openUrl(url);
    }

    private void openUrl(String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException ex) {
            Toast.makeText(a, L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + url, Toast.LENGTH_LONG).show();
        }
    }

    /** 오른쪽 끝에 아이콘을 둔 실행 항목. */
    private View iconButton(String label, int icon, View.OnClickListener l) {
        View iconView = new View(a) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int size = Ui.dp(getContext(), 24);
                setMeasuredDimension(size, size);
            }

            @Override
            protected void onDraw(android.graphics.Canvas c) {
                p.setColor(colors.accent);
                Icons.draw(c, icon, getWidth() / 2f, getHeight() / 2f, Ui.dp(getContext(), 22), p);
            }
        };
        iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return widgets.button(label, iconView, l);
    }

    private String clipboardText() {
        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) return null;
        android.content.ClipDescription desc = cm.getPrimaryClipDescription();
        if (desc == null || !desc.hasMimeType("text/*")) return null;
        ClipData data = cm.getPrimaryClip();
        if (data == null || data.getItemCount() == 0) return null;
        CharSequence t = data.getItemAt(0).getText();
        return t == null ? null : t.toString();
    }
}
