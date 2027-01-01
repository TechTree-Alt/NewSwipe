package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.ExpressiveButton;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.Nothing;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.HashMap;
import java.util.Map;

/**
 * 받은 테마 미리보기 ('테마 가져오기'로 붙여 넣은 코드, 테마 갤러리의 카드).
 * <ul>
 *   <li>위: 테마 이름(이미 가진 테마면 그렇다고 알린다), 제작자, 제작일, 설명, 그리고 '내 테마에 더하기'·'더하고 적용' 버튼
 *       (보관함에 똑같은 테마가 있으면 그 테마를 '적용'만 한다).</li>
 *   <li>아래: 이 테마를 지금 내 설정(크기·배열·키 모양 등)에 적용하면 보일 키보드. 라이트·다크 모드의 색을
 *       연결된 버튼 그룹으로 오가며 본다 (처음에는 지금 화면 모드의 색). 자판은 앱 언어의 것(한글 또는 영어)이다.</li>
 * </ul>
 * 미리보기는 저장된 설정을 바꾸지 않는다 (지금 설정에 받은 테마 값만 얹은 보기: Prefs.detached). 더하거나 적용하면 닫는다.
 */
public final class ThemePreviewActivity extends Activity {
    /** 받은 테마 ({@link SharedTheme#toText}). */
    private static final String EXTRA_TEXT = "text";
    /** 갤러리의 id와 올린 사람의 GitHub 아이디 (코드로 받은 테마는 없다). */
    private static final String EXTRA_ID = "id", EXTRA_GITHUB = "github";

    /** 받은 테마를 보여 주는 화면을 연다. */
    static Intent intent(Context c, SharedTheme t) {
        return new Intent(c, ThemePreviewActivity.class)
                .putExtra(EXTRA_TEXT, t.toText())
                .putExtra(EXTRA_ID, t.id)
                .putExtra(EXTRA_GITHUB, t.github);
    }

    private Prefs prefs;
    private AppTheme colors;
    private SettingsWidgets widgets;
    private ThemeLibrary lib;
    private String themeSignature;
    private SharedTheme shared;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppTheme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppTheme.applyFonts(this);
        try {
            Intent in = getIntent();
            shared = SharedTheme.parse(in.getStringExtra(EXTRA_TEXT))
                    .inGallery(nonNull(in.getStringExtra(EXTRA_ID)), nonNull(in.getStringExtra(EXTRA_GITHUB)));
        } catch (IllegalArgumentException e) {
            finish();
            return;
        }
        prefs = new Prefs(this);
        colors = AppTheme.of(this);
        themeSignature = AppTheme.signature(this);
        widgets = new SettingsWidgets(this, colors, null);
        lib = new ThemeLibrary(prefs.raw());

        ScrollView scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);
        scroll.setBackgroundColor(colors.bg);
        scroll.setFillViewport(true);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Metro.pagePad(this, 16);
        list.setPadding(pad, 0, pad, Ui.dp(this, 24));
        scroll.addView(list);
        buildInfo(list);

        SettingsFrame frame = new SettingsFrame(this, L.t("테마 미리보기", "Theme preview"), getString(R.string.app_name));
        setContentView(frame.wrap(scroll, buildPreview()));
    }

    private static String nonNull(String s) {
        return s == null ? "" : s;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (themeSignature != null && !themeSignature.equals(AppTheme.signature(this))) SettingsFrame.recreateQuietly(this);
    }

    @Override
    @android.annotation.SuppressLint("GestureBackNavigation") // Legacy fallback. API 33+ uses platform callbacks.
    public void onBackPressed() {
        if (SettingsFrame.consumeBack(this)) return;
        if (!SettingsFrame.metroBack(this)) super.onBackPressed();
    }

    private void close() {
        if (!SettingsFrame.metroBack(this)) finish();
    }

    // ---------------------------------------------------------------- 위: 정보와 버튼

    private void buildInfo(LinearLayout list) {
        ThemeLibrary.Entry same = sameInLibrary();
        String name = same != null ? same.name : shared.name.isEmpty() ? L.t("이름 없는 테마", "Untitled theme") : shared.name;

        LinearLayout card = widgets.card(list);
        ((LinearLayout.LayoutParams) card.getLayoutParams()).topMargin = Ui.dp(this, 12);
        int p = Ui.dp(this, 20);
        card.setPadding(p, Ui.dp(this, 18), p, Ui.dp(this, 18));
        if (Metro.on) card.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

        TextView title = widgets.text(name, 24, colors.text);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        if (Metro.on) Metro.text(title, Metro.sp(Metro.FONT_LARGE), Metro.light(), 24);
        if (Nothing.on) title.setTypeface(Nothing.mono(this));
        title.setTextIsSelectable(true);
        card.addView(title, SettingsWidgets.matchWrap());

        if (same != null) {
            TextView status = widgets.text(L.t("이미 가지고 있는 테마입니다.", "You already have this theme."), 13, colors.hint);
            status.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(status, SettingsWidgets.matchWrap());
        }
        View top = divider();
        ((LinearLayout.LayoutParams) top.getLayoutParams()).topMargin = Ui.dp(this, 14);
        card.addView(top);
        String unknown = L.t("알 수 없음", "Unknown");
        String by = shared.byline();
        String date = SharedTheme.displayDate(shared.created, L.ko());
        card.addView(infoRow(L.t("제작자", "Author"), by.isEmpty() ? unknown : by, by.isEmpty()));
        card.addView(infoRow(L.t("제작일", "Created"), date.isEmpty() ? unknown : date, date.isEmpty()));
        card.addView(divider());

        TextView descLabel = widgets.text(L.t("설명", "Description"), 13, colors.hint);
        descLabel.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
        card.addView(descLabel);
        boolean noDesc = shared.description.isEmpty();
        TextView desc = widgets.text(noDesc ? L.t("설명이 없습니다", "No description") : shared.description, 15,
                noDesc ? colors.hint : colors.text);
        desc.setLineSpacing(Ui.dp(this, 4), 1f);
        desc.setTextIsSelectable(!noDesc);
        card.addView(desc, SettingsWidgets.matchWrap());

        // 버튼: 보조(색조) 버튼과 주(채운) 버튼을 나란히
        LinearLayout buttons = new LinearLayout(this);
        buttons.setClipChildren(false);
        buttons.setClipToPadding(false);
        buttons.setBaselineAligned(false);
        LinearLayout.LayoutParams blp = SettingsWidgets.matchWrap();
        blp.topMargin = Ui.dp(this, 16);
        list.addView(buttons, blp);
        list.setClipChildren(false);
        if (same != null) {
            ThemeLibrary.Entry existing = same;
            buttons.addView(button(L.t("적용", "Apply"), true, v -> {
                lib.apply(existing);
                done(L.t("'" + existing.name + "' 테마를 적용했습니다", "Applied '" + existing.name + "'"));
            }), weighted(0));
        } else {
            String newName = newName();
            buttons.addView(button(L.t("내 테마에 더하기", "Add to my themes"), false, v -> {
                ThemeLibrary.Entry e = add(newName);
                if (e != null) done(L.t("'" + e.name + "' 테마를 내 테마에 더했습니다", "Added '" + e.name + "' to your themes"));
            }), weighted(0));
            buttons.addView(button(L.t("더하고 적용", "Add and apply"), true, v -> {
                ThemeLibrary.Entry e = add(newName);
                if (e == null) return;
                lib.apply(e);
                done(L.t("'" + e.name + "' 테마를 더하고 적용했습니다", "Added and applied '" + e.name + "'"));
            }), weighted(Ui.dp(this, 10)));
        }
    }

    /** 보관함에서 똑같은 테마 (없으면 null). */
    private ThemeLibrary.Entry sameInLibrary() {
        for (ThemeLibrary.Entry e : lib.list()) if (e.theme.equals(shared.theme)) return e;
        return null;
    }

    /** 보관함에 더할 이름: 받은 이름 (없으면 '가져온 테마 n'), 같은 이름이 있으면 사본 이름. */
    private String newName() {
        String given = shared.name.trim();
        String base = given.isEmpty() ? lib.nextName(L.t("가져온 테마", "Imported theme")) : ThemeLibrary.cleanName(given);
        for (ThemeLibrary.Entry e : lib.list()) if (e.name.equals(base)) return lib.copyName(base);
        return base;
    }

    private ThemeLibrary.Entry add(String name) {
        ThemeLibrary.Entry e = lib.add(name, shared.theme);
        if (e == null) MyThemesSection.warnFull(this);
        return e;
    }

    private void done(String message) {
        SettingsActivity.settingsReplaced();   // 돌아가면 설정 화면이 보관함·테마를 새로 그린다
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        close();
    }

    private LinearLayout.LayoutParams weighted(int leftMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = leftMargin;
        return lp;
    }

    /** 주 버튼은 강조색 면, 보조 버튼은 옅은 강조색 면에 강조색 글자 (Material 3 Expressive의 채운·색조 버튼). */
    private View button(String label, boolean primary, View.OnClickListener l) {
        int tonal = (colors.accent & 0x00FFFFFF) | 0x1F000000;
        ExpressiveButton b = new ExpressiveButton(this, label, primary ? colors.accent : tonal, primary ? colors.onAccent : colors.accent);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setMinWidth(0);
        b.setMinHeight(Ui.dp(this, 56));
        b.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
        b.setMaxLines(1);
        b.setAutoSizeTextTypeUniformWithConfiguration(12, 16, 1, TypedValue.COMPLEX_UNIT_SP);
        b.setOnClickListener(l);
        return b;
    }

    /** 이름표와 값을 나란히 놓은 한 줄 (제작자·제작일). */
    private View infoRow(String label, String value, boolean faint) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        TextView l = widgets.text(label, 14, colors.hint);
        row.addView(l, new LinearLayout.LayoutParams(Ui.dp(this, 76), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView v = widgets.text(value, 15, faint ? colors.hint : colors.text);
        v.setTextIsSelectable(!faint);
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View divider() {
        View d = new View(this);
        d.setBackgroundColor((colors.text & 0x00FFFFFF) | 0x1A000000);
        d.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 1) / 2)));
        return d;
    }

    // ---------------------------------------------------------------- 아래: 라이트·다크 탭과 미리보기

    private View buildPreview() {
        boolean dark = AppTheme.of(this).dark;
        Prefs shown = previewPrefs();
        KeyboardPreview preview = KeyboardPreview.display(this, shown, look(dark));
        preview.setTab(L.ko() ? KeyboardPreview.TAB_KOREAN : KeyboardPreview.TAB_ENGLISH);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(colors.bg);
        LinearLayout tabs = Ui.choiceRow(this, new String[]{L.t("라이트 모드", "Light mode"), L.t("다크 모드", "Dark mode")},
                dark ? 1 : 0, colors.accent, colors.onAccent, colors.text, colors.hint, 0,
                i -> preview.setDisplay(shown, look(i == 1)));
        int pad = Metro.pagePad(this, 16);
        LinearLayout tabBox = new LinearLayout(this);
        tabBox.setOrientation(LinearLayout.VERTICAL);
        tabBox.setClipChildren(false);
        tabBox.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 8));
        tabBox.addView(tabs);
        bottom.addView(tabBox, SettingsWidgets.matchWrap());
        bottom.addView(preview, SettingsWidgets.matchWrap());
        return bottom;
    }

    /** 받은 테마의 라이트 또는 다크 모드 색. */
    private KeyboardTheme look(boolean dark) {
        return KeyboardTheme.custom(shared.theme.forMode(dark));
    }

    /** 지금 설정에서 내 테마 값을 빼고 받은 테마 값을 얹은 보기. */
    private Prefs previewPrefs() {
        Map<String, Object> m = new HashMap<>(prefs.raw().getAll());
        m.keySet().removeIf(CustomTheme::isKey);
        m.put(Prefs.THEME_CUSTOM, true);
        m.putAll(shared.theme.toValues());
        return Prefs.detached(m);
    }
}
