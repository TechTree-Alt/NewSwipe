package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.Ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 프리셋 화면 ({@link Preset}). 두 가지로 쓴다.
 * <ul>
 *   <li>목록 (설정 › 프리셋): 내 설정으로 프리셋 만들기(글자 복사·공유·파일), 글자·파일로 받은 프리셋 가져오기, 마지막 적용 되돌리기,
 *       그리고 갤러리. 갤러리는 온라인 기능이라 {@link Edition#online}이 있을 때만 앱 안에서 받아 카드(키보드 미리보기·이름·제작자·제작일)로
 *       보이고, 없으면(오프라인 판, 인터넷 연결 권한을 끔) 웹 브라우저로 갤러리 페이지를 연다. 프리셋을 올리는 곳(GitHub 이슈 양식)은
 *       두 경우 모두 웹 브라우저로 연다.</li>
 *   <li>자세히 ({@link #EXTRA_PRESET}): 이름·제작자·제작일·설명, 한글·영어·기호 자판을 오가는 미리보기, 적용할 부분 고르기와 적용.</li>
 * </ul>
 * 갤러리는 사용자가 '갤러리 불러오기'를 누를 때만 받는다 (화면을 열기만 해서는 인터넷을 쓰지 않는다).
 */
public final class PresetActivity extends Activity {

    /** 자세히 보일 프리셋 (Preset.toJson(true)). 없으면 목록. */
    static final String EXTRA_PRESET = "preset";

    /** 프리셋을 올리는 곳: GitHub 이슈의 프리셋 양식 (.github/ISSUE_TEMPLATE/preset.yml). */
    static final String SUBMIT_URL = "https://github.com/TechTree-Alt/NewSwipe/issues/new?template=preset.yml";
    /** 웹 브라우저로 보는 갤러리: 승인된(라벨 '프리셋(Presets)') 프리셋 이슈 목록 (오프라인 판, 인터넷 연결 권한을 껐을 때). */
    static final String GALLERY_WEB_URL = "https://github.com/TechTree-Alt/NewSwipe/issues?q=is%3Aissue%20label%3A%22%ED%94%84%EB%A6%AC%EC%85%8B%28Presets%29%22";

    private static final int REQ_IMPORT = 1, REQ_EXPORT = 2;
    /** 갤러리에서 한 번에 더 그리는 카드 수 (카드마다 키보드 미리보기를 그리므로 나눠 그린다). */
    private static final int PAGE = 8;

    private Prefs prefs;
    private AppTheme colors;
    private SettingsWidgets widgets;
    private LinearLayout list;
    private String themeSignature;
    private int bg, textColor, hintColor, accentColor;

    /** 자세히 보는 프리셋 (목록이면 null). */
    private Preset detail;

    /** 받은 갤러리 (받기 전이면 null). 화면을 다시 만들어도 다시 받지 않게 프로세스 안에 둔다. */
    private static List<Preset> gallery;
    /** 갤러리 거르기: 0 전체, 1 자판, 2 키 동작, 3 테마. */
    private static int filter;
    private int shown;
    private LinearLayout galleryBox;

    /** 파일로 내보내려고 고른 프리셋 (저장할 곳을 고르는 동안). */
    private Preset pendingExport;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppTheme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppTheme.applyFonts(this);
        prefs = new Prefs(this);
        colors = AppTheme.of(this);
        themeSignature = AppTheme.signature(this);
        bg = colors.bg;
        textColor = colors.text;
        hintColor = colors.hint;
        accentColor = colors.accent;
        widgets = new SettingsWidgets(this, colors, null);

        String json = getIntent().getStringExtra(EXTRA_PRESET);
        if (json != null) {
            try {
                detail = Preset.fromText(json);
            } catch (IllegalArgumentException e) {
                finish();
                return;
            }
        }

        ScrollView scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);
        scroll.setBackgroundColor(bg);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Metro.pagePad(this, 16);
        list.setPadding(pad, 0, pad, Ui.dp(this, 32));
        scroll.addView(list);
        String title = detail != null ? (detail.name.isEmpty() ? L.t("이름 없는 프리셋", "Untitled preset") : detail.name)
                : L.t("프리셋", "Presets");
        setContentView(new SettingsFrame(this, title, getString(R.string.app_name)).wrap(scroll));
        if (detail != null) renderDetail();
        else renderList();
        renderedChanges = changes;
    }

    /** 프리셋을 적용하거나 되돌린 횟수 (프로세스 안). 목록은 그린 뒤에 이것이 바뀌었으면 돌아왔을 때 다시 그린다. */
    private static int changes;
    private int renderedChanges;

    @Override
    protected void onResume() {
        super.onResume();
        if (!themeSignature.equals(AppTheme.signature(this))) {
            SettingsFrame.recreateQuietly(this);   // 테마를 담은 프리셋을 적용했다
            return;
        }
        // 프리셋을 적용하고 돌아왔다: '되돌리기' 항목을 보이고, 갤러리 미리보기도 바뀐 설정으로 다시 그린다.
        if (detail == null && list != null && renderedChanges != changes) {
            renderList();
            renderedChanges = changes;
        }
    }

    @Override
    public void onBackPressed() {
        if (!SettingsFrame.consumeBack(this) && !SettingsFrame.metroBack(this)) super.onBackPressed();
    }

    // ---------------------------------------------------------------- 목록

    private void renderList() {
        list.removeAllViews();
        TextView intro = widgets.note(L.t("프리셋은 자판 배열·크기, 키 동작(길게 누르기·밀기), 테마를 묶은 설정입니다. "
                + "다른 사람이 만든 프리셋을 받아 적용하거나, 내 설정을 프리셋으로 만들어 나눌 수 있습니다. "
                + "단축어, 학습한 단어, 클립보드 기록, 소리·진동, 번역 키 같은 개인 설정은 담기지 않습니다.",
                "A preset bundles your layout and size, key actions (long press and swipe) and theme. "
                + "Apply presets others have made, or turn your own setup into a preset and share it. "
                + "Personal settings such as text shortcuts, learned words, clipboard history, sound and vibration, "
                + "and translation keys are never included."));
        intro.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, 0);
        list.addView(intro);

        LinearLayout share = widgets.section(list, L.t("내 설정 나누기", "Share your setup"));
        share.addView(iconButton(L.t("내 설정으로 프리셋 만들기", "Make a preset from my settings"), Icons.EXPORT, v -> askExport()));

        LinearLayout get = widgets.section(list, L.t("프리셋 가져오기", "Import a preset"));
        get.addView(iconButton(L.t("텍스트로 가져오기", "Import from text"), Icons.IMPORT, v -> askImportText()));
        get.addView(iconButton(L.t("파일에서 가져오기", "Import from a file"), Icons.IMPORT, v -> pickFile()));
        if (Preset.canUndo(this)) {
            get.addView(iconButton(L.t("마지막 프리셋 적용 되돌리기", "Undo the last preset"), Icons.UNDO, v -> askUndo()));
        }

        LinearLayout box = widgets.section(list, L.t("갤러리", "Gallery"));
        Online online = Edition.online(prefs);
        if (online == null) {
            box.addView(widgets.note(L.t("다른 사람들이 만들어 올린 프리셋을 웹 브라우저로 둘러봅니다. "
                    + "마음에 드는 프리셋의 코드를 복사해 '텍스트로 가져오기'에 붙여 넣으세요.",
                    "Browse presets others have shared in your web browser. "
                    + "Copy the code of a preset you like and paste it into 'Import from text'.")));
            box.addView(iconButton(L.t("웹 브라우저로 갤러리 보기", "Open the gallery in a browser"), Icons.SEARCH,
                    v -> openUrl(GALLERY_WEB_URL)));
        } else if (gallery == null) {
            box.addView(widgets.note(L.t("다른 사람들이 만들어 올린 프리셋을 둘러보고 미리 본 뒤 적용합니다. 누르면 GitHub에서 목록을 받습니다.",
                    "Browse, preview and apply presets others have shared. Tapping downloads the list from GitHub.")));
            box.addView(iconButton(L.t("갤러리 불러오기", "Load the gallery"), Icons.SEARCH,
                    v -> online.getPresetGallery(this, this::onGallery)));
        }
        box.addView(iconButton(L.t("내 프리셋 갤러리에 올리기", "Share my preset in the gallery"), Icons.SEND, v -> explainSubmit()));

        galleryBox = new LinearLayout(this);
        galleryBox.setOrientation(LinearLayout.VERTICAL);
        list.addView(galleryBox, SettingsWidgets.matchWrap());
        if (online != null && gallery != null) renderGallery(true);
    }

    private void onGallery(String json) {
        try {
            gallery = Preset.parseGallery(json);
        } catch (org.json.JSONException e) {
            Toast.makeText(this, L.t("갤러리를 읽지 못했습니다", "Couldn't read the gallery"), Toast.LENGTH_LONG).show();
            return;
        }
        renderList();
    }

    private static String filterPart(int f) {
        switch (f) {
            case 1: return PresetParts.LAYOUT;
            case 2: return PresetParts.KEYS;
            case 3: return PresetParts.THEME;
            default: return null;
        }
    }

    private List<Preset> filtered() {
        String part = filterPart(filter);
        List<Preset> out = new ArrayList<>();
        for (Preset p : gallery) if (part == null || p.has(part)) out.add(p);
        return out;
    }

    /** 갤러리 카드들을 그린다. reset이면 거르기를 바꾼 것으로 보고 처음 몇 장만. */
    private void renderGallery(boolean reset) {
        galleryBox.removeAllViews();
        if (reset) shown = PAGE;
        if (gallery.isEmpty()) {
            TextView empty = widgets.note(L.t("아직 갤러리에 프리셋이 없습니다. 첫 프리셋을 올려 주세요!",
                    "There are no presets in the gallery yet. Be the first to share one!"));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 24));
            galleryBox.addView(empty);
            return;
        }
        galleryBox.addView(Ui.choiceRow(this, new String[]{L.t("전체", "All"), PresetParts.shortLabel(PresetParts.LAYOUT),
                PresetParts.shortLabel(PresetParts.KEYS), PresetParts.shortLabel(PresetParts.THEME)}, filter,
                colors.accent, colors.onAccent, textColor, hintColor, 0, i -> {
                    filter = i;
                    renderGallery(true);
                }));
        List<Preset> items = filtered();
        if (items.isEmpty()) {
            TextView none = widgets.note(L.t("이 종류의 프리셋은 아직 없습니다.", "No presets of this kind yet."));
            none.setGravity(Gravity.CENTER);
            none.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 24));
            galleryBox.addView(none);
            return;
        }
        int n = Math.min(shown, items.size());
        for (int i = 0; i < n; i++) galleryBox.addView(galleryCard(items.get(i)));
        if (n < items.size()) {
            LinearLayout more = widgets.card(galleryBox);
            more.addView(widgets.button(L.t("더 보기 (" + (items.size() - n) + "개 남음)", "Show more (" + (items.size() - n) + " left)"), v -> {
                shown += PAGE;
                renderGallery(false);
            }));
        }
    }

    /** 갤러리의 프리셋 하나: 키보드 미리보기, 이름, 제작자·제작일, 담은 부분. 누르면 자세히 본다. */
    private View galleryCard(Preset p) {
        LinearLayout card = widgets.card(new LinearLayout(this));
        ((ViewGroup) card.getParent()).removeView(card);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 14));
        card.addView(preview(p, KeyboardPreview.TAB_KOREAN));
        TextView name = widgets.text(p.name.isEmpty() ? L.t("이름 없는 프리셋", "Untitled preset") : p.name, 17, textColor);
        name.setTypeface(Ui.bold(this));
        name.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), 0);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(name);
        TextView meta = widgets.text(metaLine(p), 13, hintColor);
        meta.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4), 0);
        card.addView(meta);
        if (!p.description.isEmpty()) {
            TextView desc = widgets.text(p.description, 14, textColor);
            desc.setMaxLines(2);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            desc.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), 0);
            card.addView(desc);
        }
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(p.name + ", " + metaLine(p));
        card.setOnClickListener(v -> openDetail(p));
        if (Metro.on) Metro.tilt(card);
        LinearLayout.LayoutParams lp = SettingsWidgets.matchWrap();
        lp.topMargin = Ui.dp(this, 12);
        card.setLayoutParams(lp);
        return card;
    }

    /** "제작자 · 제작일 · 자판·테마". */
    private static String metaLine(Preset p) {
        StringBuilder b = new StringBuilder(p.byline());
        if (!p.created.isEmpty()) b.append(" · ").append(p.created);
        StringBuilder parts = new StringBuilder();
        for (String part : p.parts) {
            if (parts.length() > 0) parts.append('·');
            parts.append(PresetParts.shortLabel(part));
        }
        return b.append(" · ").append(parts).toString();
    }

    /** 프리셋을 적용했을 때의 키보드 (보기 전용, 둥근 모서리). */
    private KeyboardPreview preview(Preset p, int tab) {
        Prefs view = p.previewPrefs(this);
        KeyboardPreview kp = KeyboardPreview.display(this, view, AppTheme.keyboardThemeFor(this, view));
        kp.setTab(tab);
        float r = Ui.dp(this, Metro.on ? 0 : 12);
        kp.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
            }
        });
        kp.setClipToOutline(true);
        kp.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return kp;
    }

    private void openDetail(Preset p) {
        startActivity(new Intent(this, PresetActivity.class).putExtra(EXTRA_PRESET, p.toJson(true)));
    }

    // ---------------------------------------------------------------- 자세히

    private KeyboardPreview detailPreview;
    private final Set<String> chosen = new HashSet<>();

    private void renderDetail() {
        list.removeAllViews();
        Preset p = detail;
        LinearLayout info = widgets.card(list);
        ((LinearLayout.LayoutParams) info.getLayoutParams()).topMargin = Ui.dp(this, 12);
        info.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        TextView name = widgets.text(p.name.isEmpty() ? L.t("이름 없는 프리셋", "Untitled preset") : p.name, 20, textColor);
        name.setTypeface(Ui.bold(this));
        info.addView(name);
        info.addView(infoRow(L.t("제작자", "Made by"), p.byline()));
        if (!p.created.isEmpty()) info.addView(infoRow(L.t("제작일", "Made on"), p.created));
        if (!p.appVersion.isEmpty()) info.addView(infoRow(L.t("앱 버전", "App version"), "NewSwipe " + p.appVersion));

        // 미리보기: 한글·영어·기호 자판을 오간다.
        widgets.sectionHeader(list, L.t("미리보기", "Preview"));
        list.addView(Ui.choiceRow(this, new String[]{L.t("한글", "Korean"), L.t("영어", "English"), L.t("기호", "Symbols")}, 0,
                colors.accent, colors.onAccent, textColor, hintColor, 0, i -> detailPreview.setTab(i)));
        detailPreview = preview(p, KeyboardPreview.TAB_KOREAN);
        LinearLayout.LayoutParams plp = SettingsWidgets.matchWrap();
        plp.topMargin = Ui.dp(this, 8);
        list.addView(detailPreview, plp);
        TextView previewNote = widgets.note(L.t("고른 부분을 모두 적용했을 때의 모습입니다. 실제 키보드는 기기의 화면 크기에 따라 조금 다를 수 있습니다.",
                "This is how the keyboard looks with every part applied. The real keyboard may look slightly different depending on your screen size."));
        previewNote.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), 0, 0);
        list.addView(previewNote);

        if (!p.description.isEmpty()) {
            LinearLayout desc = widgets.section(list, L.t("설명", "Description"));
            TextView t = widgets.text(p.description, 15, textColor);
            t.setLineSpacing(Ui.dp(this, 3), 1f);
            t.setTextIsSelectable(true);
            t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            desc.addView(t);
        }

        LinearLayout parts = widgets.section(list, L.t("적용할 부분", "Parts to apply"));
        chosen.clear();
        for (String part : p.parts) {
            chosen.add(part);
            int n = p.count(part);
            String desc = n == 0 ? L.t("모두 기본값", "All defaults") : L.t("바꾼 설정 " + n + "개", n + " changed settings");
            parts.addView(widgets.toggle(PresetParts.label(part), desc, true, on -> {
                if (on) chosen.add(part);
                else chosen.remove(part);
            }));
        }
        parts.addView(widgets.note(L.t("적용하면 고른 부분의 지금 설정이 이 프리셋의 설정으로 바뀝니다. 바로 전 설정은 '마지막 프리셋 적용 되돌리기'로 되돌릴 수 있습니다.",
                "Applying replaces your current settings in the chosen parts. You can go back with 'Undo the last preset'.")));
        parts.addView(widgets.button(L.t("이 프리셋 적용하기", "Apply this preset"), v -> apply()));

        LinearLayout more = widgets.section(list, L.t("나누기", "Share"));
        more.addView(iconButton(L.t("프리셋 코드 복사", "Copy preset code"), Icons.COPY, v -> copyCode(p)));
        if (!p.url.isEmpty()) more.addView(iconButton(L.t("GitHub에서 보기", "View on GitHub"), Icons.SEARCH, v -> openUrl(p.url)));
    }

    private View infoRow(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 6), 0, 0);
        TextView l = widgets.text(label, 14, hintColor);
        l.setMinWidth(Ui.dp(this, 72));
        row.addView(l);
        TextView v = widgets.text(value, 14, textColor);
        v.setTextIsSelectable(true);
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void apply() {
        if (chosen.isEmpty()) {
            Toast.makeText(this, L.t("적용할 부분을 하나 이상 골라 주세요", "Choose at least one part to apply"), Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder names = new StringBuilder();
        for (String part : detail.parts) {
            if (!chosen.contains(part)) continue;
            names.append("\n· ").append(PresetParts.label(part));
        }
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("프리셋 적용", "Apply preset"))
                .setMessage(L.t("아래 부분의 지금 설정을 이 프리셋의 설정으로 바꿉니다.", "These parts of your settings will be replaced by the preset:")
                        + "\n" + names)
                .setPositiveButton(L.t("적용", "Apply"), (d, w) -> {
                    detail.apply(this, chosen);
                    changes++;
                    SettingsActivity.settingsReplaced();
                    Toast.makeText(this, L.t("프리셋을 적용했습니다", "Preset applied"), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    // ---------------------------------------------------------------- 만들기 (내보내기)

    private void askExport() {
        Context dc = AppTheme.dialogContext(this);
        SettingsWidgets dw = new SettingsWidgets(dc, colors, null);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, 0);
        EditText name = field(dc, L.t("프리셋 이름", "Preset name"), Preset.MAX_NAME, false);
        EditText author = field(dc, L.t("제작자 (선택)", "Made by (optional)"), Preset.MAX_AUTHOR, false);
        EditText desc = field(dc, L.t("설명 (선택)", "Description (optional)"), Preset.MAX_DESCRIPTION, true);
        box.addView(name);
        box.addView(author);
        box.addView(desc);
        Set<String> parts = new HashSet<>(java.util.Arrays.asList(PresetParts.ALL));
        TextView head = dw.text(L.t("담을 부분", "Include"), 14, colors.accent);
        head.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 2));
        box.addView(head);
        for (String part : PresetParts.ALL) {
            box.addView(dw.toggle(PresetParts.label(part), null, true, on -> {
                if (on) parts.add(part);
                else parts.remove(part);
            }));
        }
        TextView note = dw.note(L.t("길게 누르기에 넣은 상용구도 '키 동작'에 함께 담깁니다. 개인 정보가 들어 있지 않은지 확인하세요.",
                "Phrases you added to long press are included in 'Key actions'. Make sure they contain no personal information."));
        box.addView(note);
        ScrollView scroll = new ScrollView(dc);
        scroll.addView(box);
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("프리셋 만들기", "Make a preset"))
                .setView(scroll)
                .setPositiveButton(L.t("다음", "Next"), (d, w) -> {
                    if (parts.isEmpty()) {
                        Toast.makeText(this, L.t("담을 부분을 하나 이상 골라 주세요", "Choose at least one part"), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) n = L.t("내 프리셋", "My preset");
                    Preset p = Preset.fromCurrent(this, n, author.getText().toString(), desc.getText().toString(), parts);
                    d.dismiss();
                    chooseExport(p);
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private static EditText field(Context dc, String hint, int max, boolean multiLine) {
        EditText e = new EditText(dc);
        e.setHint(hint);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        if (multiLine) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(2);
            e.setMaxLines(6);
            e.setGravity(Gravity.TOP | Gravity.START);
        } else {
            e.setSingleLine(true);
            e.setInputType(InputType.TYPE_CLASS_TEXT);
        }
        return e;
    }

    /** 만든 프리셋을 어떻게 내보낼지: 코드 복사, 공유, 파일로 저장. */
    private void chooseExport(Preset p) {
        Context dc = AppTheme.dialogContext(this);
        SettingsWidgets dw = new SettingsWidgets(dc, colors, null);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, 0, pad, 0);
        box.addView(dw.note(L.t("프리셋 코드는 한 줄 글자라 메신저·메모에 붙여 넣어 나눌 수 있습니다. 갤러리에 올릴 때도 이 코드를 씁니다.",
                "The preset code is a single line of text you can paste into messages or notes. You also use it to share in the gallery.")));
        AppDialog[] dialog = new AppDialog[1];
        View copy = dw.button(L.t("프리셋 코드 복사", "Copy preset code"), v -> {
            copyCode(p);
            if (dialog[0] != null) dialog[0].dismiss();
        });
        View send = dw.button(L.t("공유", "Share"), v -> {
            shareCode(p);
            if (dialog[0] != null) dialog[0].dismiss();
        });
        View save = dw.button(L.t("파일로 저장", "Save as a file"), v -> {
            saveFile(p);
            if (dialog[0] != null) dialog[0].dismiss();
        });
        for (View b : new View[]{copy, send, save}) {
            LinearLayout.LayoutParams lp = SettingsWidgets.matchWrap();
            lp.topMargin = Ui.dp(this, 8);
            box.addView(b, lp);
        }
        dialog[0] = AppTheme.dialogBuilder(this)
                .setTitle(L.t("프리셋 내보내기", "Export preset"))
                .setView(box)
                .setNegativeButton(L.t("닫기", "Close"), null)
                .create();
        dialog[0].show();
    }

    private void copyCode(Preset p) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null) return;
        cm.setPrimaryClip(ClipData.newPlainText(L.t("NewSwipe 프리셋", "NewSwipe preset"), p.toCode()));
        Toast.makeText(this, L.t("프리셋 코드를 복사했습니다", "Preset code copied"), Toast.LENGTH_SHORT).show();
    }

    private void shareCode(Preset p) {
        String text = L.t("NewSwipe 프리셋 '" + p.name + "'", "NewSwipe preset '" + p.name + "'") + "\n" + p.toCode();
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(send, L.t("프리셋 공유", "Share preset")));
        } catch (android.content.ActivityNotFoundException e) {
            copyCode(p);
        }
    }

    private void saveFile(Preset p) {
        pendingExport = p;
        String file = "NewSwipe-preset-" + p.name.replaceAll("[\\\\/:*?\"<>|\\s]+", "_") + ".json";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE, file);
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, L.t("파일을 저장할 수 없습니다", "Can't save files"), Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- 가져오기

    private void askImportText() {
        Context dc = AppTheme.dialogContext(this);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, 0);
        EditText input = new EditText(dc);
        input.setHint(PresetCode.PREFIX + "…");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(3);
        input.setMaxLines(8);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setTypeface(Typeface.MONOSPACE);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        String clip = clipboardText();
        if (PresetCode.contains(clip)) input.setText(clip);   // 복사해 둔 프리셋 코드를 미리 넣는다
        box.addView(input);
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("텍스트로 가져오기", "Import from text"))
                .setMessage(L.t("프리셋 코드(" + PresetCode.PREFIX + "로 시작)나 프리셋 파일의 내용을 붙여 넣으세요.",
                        "Paste a preset code (starting with " + PresetCode.PREFIX + ") or the contents of a preset file."))
                .setView(box)
                .setPositiveButton(L.t("가져오기", "Import"), (d, w) -> {
                    if (openImported(input.getText().toString())) d.dismiss();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private String clipboardText() {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip()) return null;
        android.content.ClipDescription desc = cm.getPrimaryClipDescription();
        if (desc == null || !desc.hasMimeType("text/*")) return null;
        ClipData data = cm.getPrimaryClip();
        if (data == null || data.getItemCount() == 0) return null;
        CharSequence t = data.getItemAt(0).getText();
        return t == null ? null : t.toString();
    }

    /** 받은 글을 읽어 자세히 본다. 읽지 못하면 알리고 false. */
    private boolean openImported(String text) {
        try {
            openDetail(Preset.fromText(text));
            return true;
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private void pickFile() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),
                    REQ_IMPORT);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, L.t("파일을 열 수 없습니다", "Can't open files"), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Uri uri = data == null ? null : data.getData();
        if (resultCode != RESULT_OK || uri == null) return;
        if (requestCode == REQ_IMPORT) {
            try {
                openImported(readText(uri));
            } catch (IOException e) {
                Toast.makeText(this, L.t("가져오지 못했습니다: ", "Couldn't import: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQ_EXPORT && pendingExport != null) {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException(L.t("파일을 열 수 없습니다", "Can't open the file"));
                out.write(pendingExport.toJson(false).getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, L.t("프리셋을 저장했습니다", "Preset saved"), Toast.LENGTH_SHORT).show();
            } catch (IOException e) {
                Toast.makeText(this, L.t("저장하지 못했습니다: ", "Couldn't save: ") + e.getMessage(), Toast.LENGTH_LONG).show();
            }
            pendingExport = null;
        }
    }

    private String readText(Uri uri) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException(L.t("파일을 열 수 없습니다", "Can't open the file"));
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            for (int n; (n = in.read(chunk)) > 0; ) {
                buf.write(chunk, 0, n);
                if (buf.size() > PresetCode.MAX_JSON) throw new IOException(L.t("파일이 너무 큽니다", "The file is too large"));
            }
            return new String(buf.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private void askUndo() {
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("프리셋 적용 되돌리기", "Undo preset"))
                .setMessage(L.t("마지막으로 프리셋을 적용하기 바로 전의 설정으로 되돌립니다.", "Restores the settings you had right before you last applied a preset."))
                .setPositiveButton(L.t("되돌리기", "Undo"), (d, w) -> {
                    boolean ok = Preset.undo(this);
                    changes++;
                    SettingsActivity.settingsReplaced();
                    Toast.makeText(this, ok ? L.t("되돌렸습니다", "Restored") : L.t("되돌리지 못했습니다", "Couldn't undo"),
                            Toast.LENGTH_SHORT).show();
                    if (!themeSignature.equals(AppTheme.signature(this))) {
                        SettingsFrame.recreateQuietly(this);
                    } else {
                        renderList();
                        renderedChanges = changes;
                    }
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    // ---------------------------------------------------------------- 갤러리에 올리기

    private void explainSubmit() {
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("갤러리에 올리기", "Share in the gallery"))
                .setMessage(L.t("1. '내 설정으로 프리셋 만들기'에서 이름과 설명을 적고 '프리셋 코드 복사'를 누릅니다.\n"
                        + "2. 아래 버튼으로 GitHub의 프리셋 제출 양식을 열고, 코드를 붙여 넣어 제출합니다 (GitHub 계정이 필요합니다).\n"
                        + "3. 관리자가 확인하면 갤러리에 실립니다. 제작자에는 적은 이름과 GitHub 아이디가 함께 보입니다.",
                        "1. In 'Make a preset from my settings', enter a name and description, then tap 'Copy preset code'.\n"
                        + "2. Open the preset form on GitHub with the button below, paste the code and submit it (you need a GitHub account).\n"
                        + "3. Once a maintainer reviews it, it appears in the gallery with your name and GitHub username."))
                .setPositiveButton(L.t("GitHub 열기", "Open GitHub"), (d, w) -> openUrl(SUBMIT_URL))
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + url, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- 조각

    /** 오른쪽 끝에 하는 일을 나타내는 아이콘을 둔 항목 (설정 화면의 iconButton과 같다). */
    private View iconButton(String label, int icon, View.OnClickListener l) {
        View iconView = new View(this) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int size = Ui.dp(getContext(), 24);
                setMeasuredDimension(size, size);
            }

            @Override
            protected void onDraw(android.graphics.Canvas c) {
                p.setColor(accentColor);
                Icons.draw(c, icon, getWidth() / 2f, getHeight() / 2f, Ui.dp(getContext(), 22), p);
            }
        };
        iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return widgets.button(label, iconView, l);
    }
}
