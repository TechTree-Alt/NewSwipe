package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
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
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 프리셋 화면 ({@link Preset}). 프리셋은 한 줄짜리 프리셋 코드({@link PresetCode})로만 주고받는다. 두 가지로 쓴다.
 * <ul>
 *   <li>목록 (설정 › 프리셋): '프리셋 가져오기/내보내기'(복사한 코드 가져오기, 내 설정을 코드로 내보내기, 갤러리에 올리기,
 *       마지막 적용 되돌리기)와 '갤러리'. Metro UI에서는 두 섹션이 피벗의 두 페이지가 된다 (다른 설정 메뉴처럼).
 *       갤러리는 온라인 기능이라 {@link Edition#online}이 있을 때만 앱 안에서 받아 카드(키보드 미리보기·이름·제작자·제작일)로
 *       보이고, 없으면(오프라인 판, 인터넷 연결 권한을 끔) 웹 브라우저로 갤러리 페이지를 연다. 갤러리에 올리기는 두 경우 모두
 *       프리셋 코드를 채운 GitHub 이슈 양식을 웹 브라우저로 연다.</li>
 *   <li>자세히 ({@link #EXTRA_PRESET}): 이름·제작자·제작일·설명, 한글·영어·기호 자판을 오가는 미리보기,
 *       적용할 부분 고르기(미리보기가 바로 따라 바뀐다)와 적용.</li>
 * </ul>
 * 갤러리는 사용자가 '갤러리 불러오기'·'새로 고침'을 누를 때만 받는다 (화면을 열기만 해서는 인터넷을 쓰지 않는다).
 */
public final class PresetActivity extends Activity {

    /** 자세히 보일 프리셋 (Preset.toJson(true)). 없으면 목록. */
    static final String EXTRA_PRESET = "preset";

    /** 프리셋을 올리는 곳: GitHub 이슈의 프리셋 양식 (.github/ISSUE_TEMPLATE/preset.yml). */
    static final String SUBMIT_URL = "https://github.com/TechTree-Alt/NewSwipe/issues/new?template=preset.yml";
    /** 웹 브라우저로 보는 갤러리: 승인된(라벨 '프리셋(Presets)') 프리셋 이슈 목록 (오프라인 판, 인터넷 연결 권한을 껐을 때). */
    static final String GALLERY_WEB_URL = "https://github.com/TechTree-Alt/NewSwipe/issues?q=is%3Aissue%20label%3A%22%ED%94%84%EB%A6%AC%EC%85%8B%28Presets%29%22";
    /** 제출 양식 주소에 코드를 채워 넣는 최대 길이 (더 길면 양식만 열고 코드는 클립보드로: 주소가 너무 길면 GitHub가 받지 않는다). */
    private static final int MAX_PREFILL = 6000;

    /** 갤러리에서 한 번에 더 그리는 카드 수 (카드마다 키보드 미리보기를 그리므로 나눠 그린다). */
    private static final int PAGE = 8;

    private Prefs prefs;
    private AppTheme colors;
    private SettingsWidgets widgets;
    private LinearLayout list;
    private String themeSignature;

    /** 자세히 보는 프리셋 (목록이면 null). */
    private Preset detail;

    /** 받은 갤러리 (받기 전이면 null). 화면을 다시 만들어도 다시 받지 않게 프로세스 안에 둔다. */
    private static Preset.Gallery gallery;
    private int shown;
    private LinearLayout galleryBox;

    /** 목록의 두 섹션을 놓을 곳. 보통은 둘 다 list, Metro UI에서는 피벗의 두 페이지. */
    private LinearLayout portHost, galleryHost;
    /** Metro UI 목록의 피벗 (아니면 null). */
    private Metro.Pivot pivot;
    private static final String STATE_PIVOT = "pivot_page";

    /** 프리셋을 적용하거나 되돌린 횟수 (프로세스 안). 목록은 그린 뒤에 이것이 바뀌었으면 돌아왔을 때 다시 그린다. */
    private static int changes;
    private int renderedChanges;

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
        widgets = new SettingsWidgets(this, colors, null);

        String json = getIntent().getStringExtra(EXTRA_PRESET);
        if (json != null) {
            detail = Preset.fromJson(json);
            if (detail == null) {
                finish();
                return;
            }
        }

        String title = detail != null ? displayName(detail) : L.t("프리셋", "Presets");
        SettingsFrame frame = new SettingsFrame(this, title, getString(R.string.app_name));
        if (detail == null && Metro.on) {
            // Metro UI: 다른 설정 메뉴처럼 섹션마다 피벗 페이지 하나 ('가져오기/내보내기', '갤러리').
            String[] names = {Metro.lower(L.t("가져오기/내보내기", "import/export")), Metro.lower(L.t("갤러리", "gallery"))};
            LinearLayout[] pages = new LinearLayout[names.length];
            ScrollView[] scrolls = new ScrollView[names.length];
            FrameLayout pager = new FrameLayout(this);
            for (int i = 0; i < names.length; i++) {
                scrolls[i] = page(0x5E772001 + i);
                pages[i] = (LinearLayout) scrolls[i].getChildAt(0);
                pager.addView(scrolls[i], new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
            }
            setContentView(frame.wrap(pager));
            list = portHost = pages[0];
            galleryHost = pages[1];
            renderList();
            int start = savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_PIVOT, 0);
            pivot = frame.installPivot(L.t("프리셋", "presets"), names, scrolls, Math.max(0, Math.min(names.length - 1, start)),
                    new Metro.Pivot.Host() {
                        @Override
                        public boolean canPivot() {
                            return !isFinishing() && !isDestroyed();
                        }

                        @Override
                        public boolean usesHorizontalDrag(View v) {
                            return false;   // 갤러리의 미리보기는 보기 전용이라 끌어도 피벗이 넘어간다
                        }

                        @Override
                        public void onSelected(int index) {
                        }
                    });
        } else {
            ScrollView scroll = page(View.NO_ID);
            list = portHost = galleryHost = (LinearLayout) scroll.getChildAt(0);
            setContentView(frame.wrap(scroll));
            if (detail != null) renderDetail();
            else renderList();
        }
        renderedChanges = changes;
    }

    /** 스크롤되는 세로 목록 한 장. */
    private ScrollView page(int id) {
        ScrollView scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);
        scroll.setBackgroundColor(colors.bg);
        scroll.setFillViewport(true);
        if (id != View.NO_ID) scroll.setId(id);   // 화면을 다시 만들 때 페이지마다 스크롤 위치를 복원한다
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Metro.pagePad(this, 16);
        content.setPadding(pad, 0, pad, Ui.dp(this, 32));
        scroll.addView(content);
        return scroll;
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (pivot != null) out.putInt(STATE_PIVOT, pivot.index());
    }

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

    private static String displayName(Preset p) {
        return p.name.isEmpty() ? L.t("이름 없는 프리셋", "Untitled preset") : p.name;
    }

    // ---------------------------------------------------------------- 목록

    private void renderList() {
        portHost.removeAllViews();
        galleryHost.removeAllViews();
        TextView intro = widgets.note(L.t("프리셋은 자판 배열·크기, 키 동작(길게 누르기·밀기), 테마를 묶은 한 줄짜리 코드입니다. "
                + "단축어, 학습한 단어, 클립보드 기록, 소리·진동, 번역 키 같은 개인 설정은 담기지 않습니다.",
                "A preset is a one-line code that bundles your layout and size, key actions (long press and swipe) and theme. "
                + "Personal settings such as text shortcuts, learned words, clipboard history, sound and vibration, "
                + "and translation keys are never included."));
        intro.setPadding(Ui.dp(this, 4), Ui.dp(this, Metro.on ? 0 : 12), 0, 0);
        portHost.addView(intro);

        LinearLayout port = group(portHost, L.t("프리셋 가져오기/내보내기", "Import & export presets"));
        port.addView(iconButton(L.t("프리셋 가져오기", "Import a preset"), Icons.IMPORT, v -> importCode()));
        port.addView(iconButton(L.t("내 설정으로 프리셋 내보내기", "Export my settings as a preset"), Icons.EXPORT,
                v -> askMake(false, null)));
        port.addView(iconButton(L.t("내 프리셋 갤러리에 올리기", "Share my preset in the gallery"), Icons.SEND,
                v -> askMake(true, null)));
        if (Preset.canUndo(this)) {
            port.addView(iconButton(L.t("마지막 프리셋 적용 되돌리기", "Undo the last preset"), Icons.UNDO, v -> askUndo()));
        }

        LinearLayout box = group(galleryHost, L.t("갤러리", "Gallery"));
        Online online = Edition.online(prefs);
        if (online == null) {
            box.addView(widgets.note(L.t("다른 사람들이 올린 프리셋을 웹 브라우저로 둘러봅니다. "
                    + "마음에 드는 프리셋의 코드를 복사한 뒤 '프리셋 가져오기'를 누르세요.",
                    "Browse presets others have shared in your web browser. "
                    + "Copy the code of a preset you like, then tap 'Import a preset'.")));
            box.addView(iconButton(L.t("웹 브라우저로 갤러리 보기", "Open the gallery in a browser"), Icons.SEARCH,
                    v -> openUrl(GALLERY_WEB_URL)));
        } else if (gallery == null) {
            box.addView(widgets.note(L.t("다른 사람들이 올린 프리셋을 미리 보고 적용합니다. 누르면 GitHub에서 목록을 받습니다.",
                    "Preview and apply presets others have shared. Tapping downloads the list from GitHub.")));
            box.addView(iconButton(L.t("갤러리 불러오기", "Load the gallery"), Icons.SEARCH, v -> loadGallery(online)));
        } else {
            String count = L.t("프리셋 " + gallery.presets.size() + "개", gallery.presets.size() + " presets");
            box.addView(widgets.note(gallery.updated.isEmpty() ? count
                    : count + L.t(" · " + gallery.updated + " 업데이트", " · updated " + gallery.updated)));
            box.addView(iconButton(L.t("새로 고침", "Refresh"), Icons.REFRESH, v -> loadGallery(online)));
        }

        galleryBox = new LinearLayout(this);
        galleryBox.setOrientation(LinearLayout.VERTICAL);
        galleryHost.addView(galleryBox, SettingsWidgets.matchWrap());
        if (online != null && gallery != null) renderGallery(true);
    }

    /** 섹션 하나: 보통은 소제목과 카드, Metro 피벗에서는 페이지 이름이 소제목을 대신하므로 카드만. */
    private LinearLayout group(LinearLayout host, String name) {
        if (pivot == null && portHost == galleryHost) return widgets.section(host, name);
        LinearLayout box = widgets.card(host);
        if (host.getChildCount() == 1) ((LinearLayout.LayoutParams) box.getLayoutParams()).topMargin = 0;
        return box;
    }

    private void loadGallery(Online online) {
        online.getPresetGallery(this, json -> {
            try {
                gallery = Preset.parseGallery(json);
            } catch (org.json.JSONException e) {
                Toast.makeText(this, L.t("갤러리를 읽지 못했습니다", "Couldn't read the gallery"), Toast.LENGTH_LONG).show();
                return;
            }
            renderList();
        });
    }

    /** 갤러리 카드들을 그린다. reset이면 처음 몇 장만 (새로 받았거나 다시 그린다). */
    private void renderGallery(boolean reset) {
        galleryBox.removeAllViews();
        if (reset) shown = PAGE;
        if (gallery.presets.isEmpty()) {
            galleryBox.addView(centerNote(L.t("아직 갤러리에 프리셋이 없습니다. 첫 프리셋을 올려 주세요!",
                    "There are no presets in the gallery yet. Be the first to share one!")));
            return;
        }
        List<Preset> items = gallery.presets;
        int n = Math.min(shown, items.size());
        for (int i = 0; i < n; i++) galleryBox.addView(galleryCard(items.get(i)));
        if (n < items.size()) {
            int left = items.size() - n;
            LinearLayout more = widgets.card(galleryBox);
            more.addView(widgets.button(L.t("더 보기 (" + left + "개 남음)", "Show more (" + left + " left)"), v -> {
                shown += PAGE;
                renderGallery(false);
            }));
        }
    }

    private TextView centerNote(String s) {
        TextView t = widgets.note(s);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 24));
        return t;
    }

    /** 갤러리의 프리셋 하나: 키보드 미리보기, 이름, 제작자·제작일·담은 부분, 설명 두 줄. 누르면 자세히 본다. */
    private View galleryCard(Preset p) {
        LinearLayout card = widgets.card(new LinearLayout(this));
        ((ViewGroup) card.getParent()).removeView(card);
        card.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 14));
        card.addView(preview(p, new HashSet<>(p.parts), L.ko() ? KeyboardPreview.TAB_KOREAN : KeyboardPreview.TAB_ENGLISH));
        TextView name = widgets.text(displayName(p), 17, colors.text);
        name.setTypeface(Ui.bold(this));
        name.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), 0);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(name);
        String meta = metaLine(p);
        TextView metaView = widgets.text(meta, 13, colors.hint);
        metaView.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4), 0);
        card.addView(metaView);
        if (!p.description.isEmpty()) {
            TextView desc = widgets.text(p.description, 14, colors.text);
            desc.setMaxLines(2);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            desc.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), 0);
            card.addView(desc);
        }
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(displayName(p) + ", " + meta);
        card.setOnClickListener(v -> startActivity(new Intent(this, PresetActivity.class).putExtra(EXTRA_PRESET, p.toJson(true))));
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
        return b.append(" · ").append(partsLine(p.parts, "·")).toString();
    }

    private static String partsLine(List<String> parts, String sep) {
        StringBuilder b = new StringBuilder();
        for (String part : parts) {
            if (b.length() > 0) b.append(sep);
            b.append(PresetParts.shortLabel(part));
        }
        return b.toString();
    }

    /** 프리셋의 부분 chosen을 적용했을 때의 키보드 (보기 전용, 둥근 모서리). */
    private KeyboardPreview preview(Preset p, Set<String> chosen, int tab) {
        Prefs view = p.previewPrefs(this, chosen);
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

    // ---------------------------------------------------------------- 자세히

    private LinearLayout previewBox;
    private int previewTab = KeyboardPreview.TAB_KOREAN;
    private final Set<String> chosen = new HashSet<>();

    private void renderDetail() {
        list.removeAllViews();
        Preset p = detail;
        chosen.clear();
        chosen.addAll(p.parts);

        // 이 프리셋에 대한 것: 이름, 제작자, 제작일, 담은 부분, 설명, 올린 곳(GitHub).
        LinearLayout info = widgets.card(list);
        ((LinearLayout.LayoutParams) info.getLayoutParams()).topMargin = Ui.dp(this, 12);
        info.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        TextView name = widgets.text(displayName(p), 20, colors.text);
        name.setTypeface(Ui.bold(this));
        info.addView(name);
        info.addView(infoRow(L.t("제작자", "Made by"), p.byline()));
        if (!p.created.isEmpty()) info.addView(infoRow(L.t("제작일", "Made on"), p.created));
        info.addView(infoRow(L.t("담은 부분", "Includes"), partsLine(p.parts, ", ")));
        if (!p.appVersion.isEmpty()) info.addView(infoRow(L.t("앱 버전", "App version"), "NewSwipe " + p.appVersion));
        if (!p.description.isEmpty()) {
            TextView t = widgets.text(p.description, 15, colors.text);
            t.setLineSpacing(Ui.dp(this, 3), 1f);
            t.setTextIsSelectable(true);
            t.setPadding(0, Ui.dp(this, 12), 0, 0);
            info.addView(t);
        }
        // 미리보기: 한글·영어·기호 자판을 오가고, 아래에서 고른 부분만 적용한 모습을 보인다.
        widgets.sectionHeader(list, L.t("미리보기", "Preview"));
        previewTab = L.ko() ? KeyboardPreview.TAB_KOREAN : KeyboardPreview.TAB_ENGLISH;
        list.addView(Ui.choiceRow(this, new String[]{L.t("한글", "Korean"), L.t("영어", "English"), L.t("기호", "Symbols")}, previewTab,
                colors.accent, colors.onAccent, colors.text, colors.hint, 0, i -> {
                    previewTab = i;
                    View kp = previewBox.getChildAt(0);
                    if (kp instanceof KeyboardPreview) ((KeyboardPreview) kp).setTab(i);
                }));
        previewBox = new LinearLayout(this);
        previewBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams plp = SettingsWidgets.matchWrap();
        plp.topMargin = Ui.dp(this, 8);
        list.addView(previewBox, plp);
        refreshPreview();
        TextView previewNote = widgets.note(L.t("아래에서 고른 부분을 적용했을 때의 모습입니다. 실제 키보드는 화면 크기에 따라 조금 다를 수 있습니다.",
                "How your keyboard will look with the parts chosen below. The real keyboard may differ slightly depending on your screen size."));
        previewNote.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), 0, 0);
        list.addView(previewNote);

        LinearLayout apply = widgets.section(list, L.t("적용하기", "Apply"));
        if (p.parts.size() > 1) {
            for (String part : p.parts) {
                int n = p.count(part);
                String desc = n == 0 ? L.t("모두 기본값", "All defaults") : L.t("바꾼 설정 " + n + "개", n + " changed settings");
                apply.addView(widgets.toggle(PresetParts.label(part), desc, true, on -> {
                    if (on) chosen.add(part);
                    else chosen.remove(part);
                    refreshPreview();
                }));
            }
        }
        apply.addView(widgets.note(L.t("적용하면 " + (p.parts.size() > 1 ? "고른 부분의" : PresetParts.label(p.parts.get(0)) + "의")
                        + " 지금 설정이 이 프리셋의 설정으로 바뀝니다. 마음에 들지 않으면 '마지막 프리셋 적용 되돌리기'로 되돌릴 수 있습니다.",
                "Applying replaces your current settings in " + (p.parts.size() > 1 ? "the chosen parts" : PresetParts.label(p.parts.get(0)))
                        + ". If you don't like it, use 'Undo the last preset'.")));
        apply.addView(widgets.button(L.t("이 프리셋 적용하기", "Apply this preset"), v -> apply()));
    }

    /** 고른 부분에 맞춰 미리보기를 다시 그린다 (보던 자판 그대로). */
    private void refreshPreview() {
        previewBox.removeAllViews();
        previewBox.addView(preview(detail, chosen, previewTab));
    }

    private View infoRow(String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 6), 0, 0);
        TextView l = widgets.text(label, 14, colors.hint);
        l.setMinWidth(Ui.dp(this, 72));
        row.addView(l);
        TextView v = widgets.text(value, 14, colors.text);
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
        for (String part : detail.parts) if (chosen.contains(part)) names.append("\n· ").append(PresetParts.label(part));
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("'" + displayName(detail) + "' 적용", "Apply '" + displayName(detail) + "'"))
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

    // ---------------------------------------------------------------- 만들기

    /** 만들기 창에 적은 것 (창을 다시 열 때 그대로 채운다). */
    private static final class Draft {
        String name = "", author = "", description = "";
        final Set<String> parts = new HashSet<>(Arrays.asList(PresetParts.ALL));
    }

    private SharedPreferences store() {
        return getSharedPreferences("presets", MODE_PRIVATE);
    }

    /**
     * 내 설정으로 프리셋을 만드는 창. 이름·제작자·설명과 담을 부분을 고른다.
     * forGallery가 false면 코드를 복사하거나 공유하고, true면 코드를 채운 GitHub 제출 양식을 연다.
     */
    private void askMake(boolean forGallery, Draft draft) {
        Draft in = draft != null ? draft : new Draft();
        if (draft == null) in.author = store().getString("author", "");
        Context dc = AppTheme.dialogContext(this);
        SettingsWidgets dw = new SettingsWidgets(dc, colors, null);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, 0);
        if (forGallery) {
            box.addView(dw.note(L.t("프리셋 코드를 만들어 GitHub의 제출 양식에 채워 엽니다. 제출하려면 GitHub 계정이 필요하고, "
                    + "관리자가 확인하면 갤러리에 실립니다. 제작자 옆에 GitHub 아이디도 함께 보입니다.",
                    "This makes a preset code and opens GitHub's submission form with it filled in. You need a GitHub account to submit. "
                    + "Once a maintainer reviews it, it appears in the gallery with your GitHub username.")));
        }
        EditText name = field(dc, L.t(forGallery ? "프리셋 이름" : "프리셋 이름 (선택)", forGallery ? "Preset name" : "Preset name (optional)"),
                Preset.MAX_NAME, false, in.name);
        EditText author = field(dc, L.t("제작자 (선택)", "Made by (optional)"), Preset.MAX_AUTHOR, false, in.author);
        EditText desc = field(dc, L.t("설명 (선택)", "Description (optional)"), Preset.MAX_DESCRIPTION, true, in.description);
        box.addView(name);
        box.addView(author);
        box.addView(desc);
        TextView head = dw.text(L.t("담을 부분", "Include"), 14, colors.accent);
        head.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 2));
        box.addView(head);
        for (String part : PresetParts.ALL) {
            box.addView(dw.toggle(PresetParts.label(part), null, in.parts.contains(part), on -> {
                if (on) in.parts.add(part);
                else in.parts.remove(part);
            }));
        }
        box.addView(dw.note(L.t("길게 누르기에 넣은 상용구도 '키 동작'에 함께 담깁니다. 개인 정보가 들어 있지 않은지 확인하세요.",
                "Phrases you added to long press are included in 'Key actions'. Make sure they contain no personal information.")));
        ScrollView scroll = new ScrollView(dc);
        scroll.addView(box);

        // 버튼을 누르면 창이 닫히므로, 고칠 것이 있으면 적은 것을 그대로 채워 다시 연다.
        java.util.function.Consumer<java.util.function.Consumer<Preset>> make = then -> {
            in.name = name.getText().toString().trim();
            in.author = author.getText().toString().trim();
            in.description = desc.getText().toString().trim();
            String problem = in.parts.isEmpty() ? L.t("담을 부분을 하나 이상 골라 주세요", "Choose at least one part")
                    : forGallery && in.name.isEmpty() ? L.t("갤러리에 올릴 프리셋의 이름을 적어 주세요", "Give your preset a name for the gallery")
                    : null;
            if (problem != null) {
                Toast.makeText(this, problem, Toast.LENGTH_SHORT).show();
                askMake(forGallery, in);
                return;
            }
            store().edit().putString("author", in.author).apply();
            then.accept(Preset.fromCurrent(this, in.name.isEmpty() ? L.t("내 프리셋", "My preset") : in.name,
                    in.author, in.description, in.parts));
        };
        AppDialog.Builder b = AppTheme.accentBuilder(dc)
                .setTitle(forGallery ? L.t("갤러리에 올리기", "Share in the gallery") : L.t("프리셋 내보내기", "Export a preset"))
                .setView(scroll)
                .setNegativeButton(L.t("취소", "Cancel"), null);
        if (forGallery) {
            b.setPositiveButton(L.t("GitHub에서 제출", "Submit on GitHub"), (d, w) -> make.accept(this::submit));
        } else {
            b.setPositiveButton(L.t("코드 복사", "Copy code"), (d, w) -> make.accept(this::copyCode));
            b.setNeutralButton(L.t("공유", "Share"), (d, w) -> make.accept(this::shareCode));
        }
        b.show();
    }

    private static EditText field(Context dc, String hint, int max, boolean multiLine, String text) {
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
        e.setText(text);
        return e;
    }

    private void putClip(Preset p) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(L.t("NewSwipe 프리셋", "NewSwipe preset"), p.toCode()));
    }

    private void copyCode(Preset p) {
        putClip(p);
        Toast.makeText(this, L.t("프리셋 코드를 복사했습니다. 메신저나 메모에 붙여 넣어 나눠 보세요",
                "Preset code copied. Paste it into a message or note to share it"), Toast.LENGTH_LONG).show();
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

    /** 코드를 채운 GitHub 제출 양식을 연다. 코드가 너무 길어 주소에 넣지 못하면 클립보드에 두고 붙여 넣게 한다. */
    private void submit(Preset p) {
        String code = p.toCode();
        putClip(p);   // 양식이 채워지지 않았거나 로그인하느라 지워져도 붙여 넣을 수 있게
        String url = SUBMIT_URL + "&title=" + Uri.encode(L.t("[프리셋] ", "[Preset] ") + p.name);
        if (code.length() <= MAX_PREFILL) {
            url += "&code=" + Uri.encode(code);
            Toast.makeText(this, L.t("양식에 코드를 채웠습니다 (클립보드에도 복사했습니다)", "The form is filled in (the code is also copied)"),
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, L.t("프리셋 코드를 복사했습니다. 양식의 '프리셋 코드' 칸에 붙여 넣어 주세요",
                    "Preset code copied. Paste it into the 'Preset code' field"), Toast.LENGTH_LONG).show();
        }
        openUrl(url);
    }

    // ---------------------------------------------------------------- 가져오기

    /** 클립보드에 프리셋 코드가 있으면 바로 열고, 없거나 읽지 못하면 붙여 넣는 창을 연다. */
    private void importCode() {
        String clip = clipboardText();
        if (PresetCode.contains(clip)) {
            try {
                openDetail(Preset.fromCode(clip));
                return;
            } catch (IllegalArgumentException e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
        askPaste(PresetCode.contains(clip) ? clip : "");
    }

    private void askPaste(String text) {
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
        input.setText(text);
        box.addView(input);
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("프리셋 가져오기", "Import a preset"))
                .setMessage(L.t("받은 프리셋 코드(" + PresetCode.PREFIX + "로 시작하는 글)를 붙여 넣으세요. 앞뒤에 다른 글이 있어도 됩니다.",
                        "Paste the preset code you received (the text starting with " + PresetCode.PREFIX + "). Other text around it is fine."))
                .setView(box)
                .setPositiveButton(L.t("가져오기", "Import"), (d, w) -> {
                    String t = input.getText().toString();
                    try {
                        openDetail(Preset.fromCode(t));
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                        askPaste(t);   // 버튼을 누르면 창이 닫히므로 적은 것을 그대로 두고 다시 연다
                    }
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private void openDetail(Preset p) {
        startActivity(new Intent(this, PresetActivity.class).putExtra(EXTRA_PRESET, p.toJson(true)));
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
                p.setColor(colors.accent);
                Icons.draw(c, icon, getWidth() / 2f, getHeight() / 2f, Ui.dp(getContext(), 22), p);
            }
        };
        iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return widgets.button(label, iconView, l);
    }
}
