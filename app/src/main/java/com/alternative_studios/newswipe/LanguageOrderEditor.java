package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.cjk.CjkPack;
import com.alternative_studios.newswipe.ui.ExpressiveSwitch;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 입력 언어 화면의 내용: 켜고 끌 언어와 '🌐︎을 위로 밀어 언어 고르기' 말풍선의 차례를 끌어서 정한다.
 * 화면(Activity)과 떼어 두어, 보통은 {@link LanguageOrderEditorActivity}가 쓰고, Metro UI에서는 설정 화면(SettingsActivity)이
 * 피벗의 한 칸으로 같은 내용을 만든다. 부모 목록에 자기 칸을 하나 더하고 그 칸만 비우고 채운다.
 */
final class LanguageOrderEditor {
    private final Activity a;
    private final Prefs prefs;
    /** 이 편집기의 칸 (부모 목록 안). */
    private final LinearLayout list;
    private LinearLayout langList;
    /** 줄을 끌어 순서를 바꾼다 (목록을 만들 때마다 새로). */
    private DragReorder drag;
    private final int bg, card, textColor, hintColor, accentColor, onAccentColor;

    /** 설정 화면(SettingsActivity)이 품었는지: 그러면 부모 목록에 바로 채우고(Metro 피벗이 소제목마다 페이지로 나눈다),
     * 되돌리기는 설정 화면이 맡는다. */
    private final boolean hosted;

    LanguageOrderEditor(Activity activity, LinearLayout parent) {
        this(activity, parent, false);
    }

    LanguageOrderEditor(Activity activity, LinearLayout parent, boolean hosted) {
        this.hosted = hosted;
        a = activity;
        prefs = new Prefs(activity);
        AppTheme colors = AppTheme.of(activity);
        bg = colors.bg;
        card = colors.card;
        textColor = colors.text;
        hintColor = colors.hint;
        accentColor = colors.accent;
        onAccentColor = colors.onAccent;
        if (hosted) {
            list = parent;
        } else {
            list = new LinearLayout(activity);
            list.setOrientation(LinearLayout.VERTICAL);
            parent.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    /** 말풍선에 나올 수 있는 언어인지: 한국어·영어는 늘, 일본어·중국어는 실험실에서 켜고 사전 팩이 있을 때. */
    private boolean available(String id) {
        if ("ko".equals(id) || "en".equals(id)) return true;
        return prefs.cjkEnabled(id) && CjkPack.installed(a.getFilesDir(), id) != null;
    }

    private static String name(String id) {
        switch (id) {
            case "ko": return L.t("한국어", "Korean (한국어)");
            case "en": return L.t("영어 (English)", "English");
            case "ja": return L.t("일본어 (日本語)", "Japanese (日本語)");
            default: return L.t("중국어 (中文)", "Chinese (中文)");
        }
    }

    /** 화면 내용을 (다시) 만든다. 이 편집기의 칸만 비우고 다시 채운다. */
    void render() {
        list.removeAllViews();
        SettingsWidgets widgets = new SettingsWidgets(a, AppTheme.of(a), null);
        widgets.sectionHeader(list, L.t("입력 언어", "Input languages"));
        LinearLayout langs = DragReorder.card(list, card);
        langList = langs;
        drag = new DragReorder(langs, 0, this::saveOrder);
        if (list.getParent() instanceof ViewGroup) ((ViewGroup) list.getParent()).setClipChildren(false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(a, 4);
        list.addView(langs, llp);
        for (String id : prefs.languageOrder()) if (available(id)) langs.addView(langRow(id));

        if (!available("ja") || !available("zh")) {
            // '실험실'은 강조색 링크: 누르면 설정의 실험실 화면이 열린다.
            String link = L.t("실험실", "Labs");
            String msg = L.t("일본어·중국어는 설정 › " + link + " › 추가 언어 입력에서 언어 팩을 설치해 켜면 여기에 나타납니다.",
                    "Japanese and Chinese appear here after you install a language pack and turn them on in Settings › " + link + " › Additional languages.");
            android.text.SpannableString span = new android.text.SpannableString(msg);
            int at = msg.lastIndexOf(link);
            span.setSpan(new android.text.style.ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    a.startActivity(new android.content.Intent(a, SettingsActivity.class)
                            .putExtra(SettingsActivity.EXTRA_SECTION, "lab"));
                }

                @Override
                public void updateDrawState(android.text.TextPaint ds) {
                    ds.setColor(accentColor);
                    ds.setUnderlineText(false);
                }
            }, at, at + link.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            TextView more = text("", 13, hintColor);
            more.setText(span);
            more.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            more.setHighlightColor(android.graphics.Color.TRANSPARENT);
            more.setPadding(Metro.on ? 0 : Ui.dp(a, 4), Ui.dp(a, 10), 0, 0);
            list.addView(more);
        }

        // 앱 언어: 앱 화면의 글 언어 (시스템을 따르거나 한국어·영어).
        LinearLayout ui = widgets.section(list, L.t("앱 언어", "App language"));
        String[] tags = {"", "ko", "en"};
        String now = L.language(a);
        int sel = 0;
        for (int i = 0; i < tags.length; i++) if (tags[i].equals(now)) sel = i;
        ui.addView(Ui.choiceRow(a, new String[]{L.t("시스템", "System"), "한국어", "English"}, sel,
                accentColor, onAccentColor, textColor, hintColor, i -> {
                    if (tags[i].equals(L.language(a))) return;
                    L.setLanguage(a, tags[i]);
                    // Android 13 이상은 시스템이 앱 화면을 새 언어로 다시 만든다.
                    if (android.os.Build.VERSION.SDK_INT < 33) a.recreate();
                }));
        TextView uiNote = text(L.t("설정 화면과 키보드에 보이는 글의 언어입니다. 시스템을 고르면 기기 언어가 한국어일 때 한국어로, 그 밖에는 영어로 보입니다.",
                "The language of the text in settings and on the keyboard. With System, it's Korean when the device language is Korean, and English otherwise."),
                13, hintColor);
        if (Metro.on) Metro.text(uiNote, 14, Metro.regular(), 13);
        uiNote.setPadding(0, Ui.dp(a, 8), 0, 0);
        ui.addView(uiNote);

        // 맨 아래 '기본값으로 되돌리기': 언어 순서와 앱 언어 (설정 화면이 품으면 그쪽이 맡는다: Metro는 앱 바 메뉴).
        if (!hosted) {
            list.addView(ResetDialog.button(a, L.t("언어", "Languages"), () -> {
                boolean langChanged = reset(a);
                if (!langChanged) render();
                else if (android.os.Build.VERSION.SDK_INT < 33) a.recreate();
            }));
        }
    }

    /** 언어 화면의 값을 기본값으로: 언어 순서, 앱 언어(시스템). 앱 언어가 바뀌었으면 true. */
    static boolean reset(Context c) {
        new Prefs(c).resetLanguageOrder();
        if (L.language(c).isEmpty()) return false;
        L.setLanguage(c, "");
        return true;
    }

    /** 한국어·영어를 켜고 끄는 스위치. 둘 다 끌 수는 없다 (일본어·중국어는 실험실에서 켜고 끈다). */
    private View inputSwitch(String id) {
        boolean ko = "ko".equals(id);
        ExpressiveSwitch sw = new ExpressiveSwitch(a, accentColor, onAccentColor, hintColor, card);
        sw.setCheckedImmediately(prefs.languageOn(id));
        sw.setContentDescription(L.t(name(id) + " 사용", "Use " + name(id)));
        sw.setOnCheckedChangeListener(checked -> {
            boolean korean = ko ? checked : prefs.inputKorean(), english = ko ? prefs.inputEnglish() : checked;
            if (!korean && !english) {
                Toast.makeText(a, L.t("한국어와 영어 중 하나는 켜 두어야 합니다", "Keep Korean or English on"), Toast.LENGTH_SHORT).show();
                sw.post(sw::toggle);
                return;
            }
            prefs.setInputLanguages(korean, english);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(a, 4);
        sw.setLayoutParams(lp);
        return sw;
    }

    /** 언어 한 줄: 이름, (한국어·영어는) 켜고 끄는 스위치, 끌어서 옮기는 손잡이(≡). */
    private View langRow(String id) {
        LinearLayout row = new LinearLayout(a);
        row.setTag(id);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), 0, Ui.dp(a, 8));
        row.setBackground(Ui.round(card, Ui.dp(a, 12)));   // 끌어 올렸을 때 아래 줄이 비치지 않게
        TextView label = text(name(id), 16, textColor);
        if (Metro.on) {
            // Metro: 다른 설정 줄처럼 크고 가는 이름, 줄 바탕은 화면 바탕색 (끌어 올려도 아래 줄이 비치지 않게)
            row.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            row.setBackground(Ui.round(bg, 0));
            Metro.text(label, 20, Metro.light(), 16);
        }
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if ("ko".equals(id) || "en".equals(id)) row.addView(inputSwitch(id));

        drag.addHandle(row, name(id), hintColor);
        return row;
    }

    /**
     * 화면에 보이는 차례를 저장한다. 보이지 않는 언어(켜지 않은 일본어·중국어)는 원래 자리를 지켜,
     * 나중에 켜면 예전에 정한 자리에 나온다.
     */
    private void saveOrder() {
        List<String> shown = new ArrayList<>();
        for (int i = 0; i < langList.getChildCount(); i++) shown.add((String) langList.getChildAt(i).getTag());
        String[] old = prefs.languageOrder();
        String[] out = new String[old.length];
        int next = 0;
        for (int i = 0; i < old.length; i++) out[i] = shown.contains(old[i]) ? shown.get(next++) : old[i];
        prefs.setLanguageOrder(out);
    }
}
