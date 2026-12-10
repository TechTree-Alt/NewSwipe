package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.KeyShape;
import com.alternative_studios.newswipe.keyboard.KeyShapePath;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.Chevron;
import com.alternative_studios.newswipe.ui.ExpressiveSwitch;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.ThemeArt;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 내 테마 만들기·고치기. 화면 아래에 실제 키보드와 같은 미리보기가 붙어 있고, 위에서 고르는 대로 바로 바뀐다.
 * <ol>
 *   <li>이름</li>
 *   <li>추천 스타일: 눌러서 통째로 시작한다 (지금 키보드와 추천 스타일들). 이름은 그대로 남는다.</li>
 *   <li>색: 라이트·다크 모드를 따로, 영역(글자 키·기능키·숫자 줄·도구 막대)마다 바탕·키·글자·테두리·강조(엔터) 색.
 *       누르면 색 고르기 창. 강조색 하나로 모든 색을 자동으로 만들기도 한다. 글자가 키에서 잘 안 보이면 알린다.</li>
 *   <li>키 모양: 형태(사각형·스쿼클·알약·밑줄·키캡), 채우기(채움·채움+테두리·테두리만·글자만), 테두리 두께, 모서리 곡률,
 *       밑줄 두께·길이·둥근 끝, 그림자, 굵은 글자.</li>
 * </ol>
 * 저장하면 보관함({@link ThemeLibrary})에 남고 키보드에 바로 적용된다. 하나라도 고친 채 뒤로 가기로 나가려 하면 묻는다.
 * 미리보기는 저장된 설정을 바꾸지 않는다 (지금 설정에 고치는 테마만 얹은 보기: Prefs.detached).
 */
public final class ThemeEditorActivity extends Activity {
    /** 고칠 보관함 테마의 id. 없으면 새 테마. */
    static final String EXTRA_ID = "id";
    /** 새 테마의 처음 모양과 이름 (ThemeLibrary.encode). */
    static final String EXTRA_START = "start";

    private static final String STATE_THEME = "theme", STATE_SAVED = "saved", STATE_ID = "id";

    private Prefs prefs;
    private AppTheme colors;
    private SettingsWidgets widgets;
    private ThemeLibrary lib;
    private String themeSignature;

    /** 보관함 id (새 테마면 null: 저장하면 정해진다). */
    private String id;
    private String name, savedName;
    private CustomTheme theme, saved;

    private LinearLayout list;
    private ScrollView scroll;
    private KeyboardPreview preview;
    /** 미리보기의 바탕 설정 (지금 설정에서 내 테마 값을 뺀 것). 테마를 고칠 때마다 이 위에 테마 값만 얹는다. */
    private Map<String, Object> baseValues;

    // 고친 뒤 맞추는 조각들
    private final View[] colorSwatches = new View[CustomTheme.SLOTS];
    private final TextView[] colorValues = new TextView[CustomTheme.SLOTS];
    private final View[] colorRows = new View[CustomTheme.SLOTS];
    private final List<StyleTile> styleTiles = new ArrayList<>();
    private final List<ThemeArt> starterArts = new ArrayList<>();
    private final List<CustomTheme> starterThemes = new ArrayList<>();
    private SettingsWidgets.Slider borderSlider, radiusSlider, lineSlider, lineLenSlider, shadowSlider;
    private TextView contrastNote, shadowNote, radiusNote, darkNote;
    private View darkAutoButton;
    /** 다크 모드의 '라이트 모드와 동일하게' 토글과, 그것을 켜면 감추는 색 설정 묶음. */
    private View darkSameToggle, colorControls;
    /** 색을 고치는 모드: 다크 모드 색이면 true (처음에는 라이트). 미리보기와 작은 그림도 이 모드의 색으로 그린다. */
    private boolean editDark;
    private View boldToggle, lineRoundToggle;
    private SettingsWidgets.ValueRow nameRow;
    /** 색 영역(글자 키·기능키·숫자 줄·도구 막대)마다 펼쳐 두었는지 (목록을 다시 만들어도 그대로). */
    private final boolean[] areaOpen = new boolean[CustomTheme.EDITOR_AREAS.length];

    /** 되돌리기: 바뀌기 전의 테마와 이름. */
    private static final class Step {
        final CustomTheme theme;
        final String name;

        Step(CustomTheme theme, String name) {
            this.theme = theme;
            this.name = name;
        }
    }

    private final UndoHistory<Step> undo = new UndoHistory<>(50);
    private SettingsFrame frame;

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
        lib = new ThemeLibrary(prefs.raw());

        if (savedInstanceState != null) {
            String sid = savedInstanceState.getString(STATE_ID);
            ThemeLibrary.Entry now = ThemeLibrary.decode("", savedInstanceState.getString(STATE_THEME));
            ThemeLibrary.Entry was = ThemeLibrary.decode("", savedInstanceState.getString(STATE_SAVED));
            if (now != null && was != null) {
                id = sid;
                name = now.name;
                theme = now.theme;
                savedName = was.name;
                saved = was.theme;
            }
        }
        if (theme == null) {
            id = getIntent().getStringExtra(EXTRA_ID);
            ThemeLibrary.Entry start = id != null ? lib.get(id)
                    : ThemeLibrary.decode("", getIntent().getStringExtra(EXTRA_START));
            if (start == null) {
                finish();   // 지워진 테마 등
                return;
            }
            name = savedName = start.name;
            theme = saved = start.theme;
        }

        baseValues = new HashMap<>(prefs.raw().getAll());
        baseValues.keySet().removeIf(CustomTheme::isKey);
        baseValues.put(Prefs.THEME_CUSTOM, true);

        scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);
        scroll.setBackgroundColor(colors.bg);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Metro.pagePad(this, 16);
        list.setPadding(pad, 0, pad, Ui.dp(this, 32));
        scroll.addView(list);

        preview = KeyboardPreview.display(this, previewPrefs(), KeyboardTheme.custom(theme.forMode(editDark)));
        preview.setTab(L.ko() ? KeyboardPreview.TAB_KOREAN : KeyboardPreview.TAB_ENGLISH);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        String title = id == null ? L.t("새 테마 만들기", "New theme") : L.t("테마 편집", "Edit theme");
        // 머리글: 미리보기 내리기·올리기, 되돌리기, 저장하고 적용 (키보드 사용자화와 같은 버튼). 아래 미리보기가 키보드를 보여 주므로
        // 키보드 열기 버튼은 두지 않는다.
        frame = new SettingsFrame(this, title, getString(R.string.app_name))
                .withToggleAction(Icons.KEYBOARD_HIDE, L.t("미리보기 내리기", "Hide preview"), L.t("내리기", "hide"),
                        v -> setPreviewHidden(!previewHidden))
                .withAction(Icons.UNDO, L.t("마지막 변경 되돌리기", "Undo last change"), L.t("되돌리기", "undo"), v -> undoLast())
                .withAction(Icons.DONE, L.t("저장하고 적용", "Save and apply"), L.t("저장", "save"), v -> save())
                .withoutTestKeyboard();
        setContentView(frame.wrap(scroll, preview));
        previewHideButton = frame.actionButton(0);
        undoButton = frame.actionButton(1);
        updateUndoButton();
        render();
    }

    /** 되돌리기 단계: 화면을 한 번 눌렀다 뗄 때까지(슬라이더 끌기) 바뀐 것을 한 단계로 묶는다. */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) undo.touchDown();
        try {
            return super.dispatchTouchEvent(e);
        } finally {
            int action = e.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) undo.touchUp();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (theme == null) return;
        out.putString(STATE_ID, id);
        out.putString(STATE_THEME, ThemeLibrary.encode(new ThemeLibrary.Entry("", name, theme)));
        out.putString(STATE_SAVED, ThemeLibrary.encode(new ThemeLibrary.Entry("", savedName, saved)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (themeSignature != null && !themeSignature.equals(AppTheme.signature(this))) SettingsFrame.recreateQuietly(this);
    }

    @Override
    public void onBackPressed() {
        if (SettingsFrame.consumeBack(this)) return;
        if (dirty()) {
            askLeave();
            return;
        }
        if (!SettingsFrame.metroBack(this)) super.onBackPressed();
    }

    /** Android 13+의 뒤로 가기 콜백 (android.window.OnBackInvokedCallback). 고친 것이 있는 동안만 등록한다. */
    private Object backCallback;

    /**
     * 고친 것이 있으면 뒤로 가기를 가로채 묻는다. 매니페스트가 enableOnBackInvokedCallback을 켜 두어 Android 13+에서는
     * {@link #onBackPressed}가 불리지 않으므로, 그동안은 콜백으로 받는다 (고친 것이 없으면 풀어 평소처럼 나간다).
     */
    private void updateBackCallback() {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        boolean needed = dirty();
        android.window.OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (needed && backCallback == null) {
            android.window.OnBackInvokedCallback cb = () -> {
                if (SettingsFrame.consumeBack(this)) return;
                if (dirty()) askLeave();
                else if (!SettingsFrame.metroBack(this)) finish();
            };
            d.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
            backCallback = cb;
        } else if (!needed && backCallback != null) {
            d.unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback) backCallback);
            backCallback = null;
        }
    }

    private boolean dirty() {
        return theme != null && (!theme.equals(saved) || !name.equals(savedName));
    }

    private void askLeave() {
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("저장하지 않은 변경 사항", "Unsaved changes"))
                .setMessage(L.t("고친 테마를 저장할까요?", "Save the changes to this theme?"))
                .setPositiveButton(L.t("저장", "Save"), (d, w) -> save())
                .setNeutralButton(L.t("저장 안 함", "Discard"), (d, w) -> {
                    theme = saved;   // 되묻지 않고 나간다
                    name = savedName;
                    updateBackCallback();
                    if (!SettingsFrame.metroBack(this)) finish();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    // ---------------------------------------------------------------- 저장

    private void save() {
        if (theme == null || isFinishing()) return;
        ThemeLibrary.Entry e;
        if (id != null && lib.get(id) != null) {
            lib.update(id, name, theme);
            e = lib.get(id);
        } else {
            e = lib.add(name, theme);
            if (e == null) {
                MyThemesSection.warnFull(this);
                return;
            }
            id = e.id;
        }
        if (e == null) return;
        lib.apply(e);
        SettingsActivity.settingsReplaced();   // 뒤에 쌓인 설정 화면도 돌아오면 새 테마로 다시 그린다
        saved = theme;
        savedName = name;
        Toast.makeText(this, L.t("'" + e.name + "' 테마를 저장하고 적용했습니다", "Saved and applied '" + e.name + "'"),
                Toast.LENGTH_SHORT).show();
        if (!SettingsFrame.metroBack(this)) finish();
    }

    // ---------------------------------------------------------------- 미리보기

    private Prefs previewPrefs() {
        Map<String, Object> m = new HashMap<>(baseValues);
        m.putAll(theme.toValues());
        // 숫자 줄 색을 따로 골랐으면 숫자 줄을 꺼 두었어도 미리보기에는 보인다 (고른 색이 바로 보이게)
        if (theme.ownColor(CustomTheme.SLOT_NUMBER, editDark) || theme.ownColor(CustomTheme.SLOT_NUMBER_TEXT, editDark)) {
            m.put(Prefs.NUMBER_ROW, true);
        }
        return Prefs.detached(m);
    }

    private boolean previewPending;

    /** 미리보기를 고친 테마로 다시 그린다 (슬라이더를 끄는 동안 여러 번 불려도 한 프레임에 한 번만). */
    private void refreshPreview() {
        if (previewPending) return;
        previewPending = true;
        preview.postOnAnimation(() -> {
            previewPending = false;
            if (isFinishing() || isDestroyed()) return;
            preview.setDisplay(previewPrefs(), KeyboardTheme.custom(theme.forMode(editDark)));
        });
    }

    /** 테마를 바꾼다. 목록은 다시 만들지 않고 바뀐 표시만 맞춘다 (보던 자리·추천 스타일 줄의 스크롤이 그대로). */
    private void change(CustomTheme t) {
        if (t.equals(theme)) return;
        undo.record(new Step(theme, name));
        theme = t;
        refreshPreview();
        sync();
        updateUndoButton();
    }

    // ---------------------------------------------------------------- 되돌리기

    private View undoButton;

    /** 머리글의 되돌리기: 마지막 변경 전의 테마와 이름으로. */
    private void undoLast() {
        Step s = undo.undo();
        if (s == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 30 && undoButton != null) {
            undoButton.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
        }
        theme = s.theme;
        name = s.name;
        refreshPreview();
        sync();
        updateUndoButton();
    }

    private void updateUndoButton() {
        updateBackCallback();
        if (undoButton == null) return;
        boolean any = undo.canUndo();
        undoButton.setEnabled(any);
        undoButton.setAlpha(any ? 1f : 0.38f);
    }

    // ---------------------------------------------------------------- 미리보기 내리기·올리기

    /** 머리글의 '미리보기 내리기'. */
    private View previewHideButton;
    private boolean previewHidden;
    private android.animation.ValueAnimator previewHideAnim;

    /** 미리보기를 화면 아래로 내려 목록을 그 자리까지 늘리거나, 되돌린다 (키보드 사용자화의 '키보드 숨기기'와 같다). */
    private void setPreviewHidden(boolean hide) {
        if (previewHidden == hide) return;
        previewHidden = hide;
        if (previewHideButton instanceof com.alternative_studios.newswipe.ui.ExpressiveIconButton) {
            com.alternative_studios.newswipe.ui.ExpressiveIconButton b = (com.alternative_studios.newswipe.ui.ExpressiveIconButton) previewHideButton;
            b.setIcon(hide ? Icons.KEYBOARD_SHOW : Icons.KEYBOARD_HIDE);
            b.setActive(hide);   // 내린 동안은 켜진 모양
        }
        if (previewHideButton != null) {
            previewHideButton.setContentDescription(hide ? L.t("미리보기 올리기", "Show preview") : L.t("미리보기 내리기", "Hide preview"));
        }
        slidePreview(hide);
    }

    /**
     * 미리보기를 화면 아래로 밀어 내며(hide) 아래 여백을 음수로 키워 목록이 함께 자라게 하고, 다 내리면 없앤다. 올릴 때는 없앴던
     * 미리보기를 화면 아래에 숨긴 채 되살려 위로 올린다.
     */
    private void slidePreview(boolean hide) {
        View p = preview;
        if (previewHideAnim != null) previewHideAnim.cancel();
        previewHideAnim = null;
        if (!(p.getLayoutParams() instanceof LinearLayout.LayoutParams)) {
            p.setVisibility(hide ? View.GONE : View.VISIBLE);
            return;
        }
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) p.getLayoutParams();
        if (!hide && p.getVisibility() != View.VISIBLE) {
            p.setAlpha(0f);
            p.setVisibility(View.VISIBLE);
            p.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, ((View) p.getParent()).getWidth()), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            lp.bottomMargin = -p.getMeasuredHeight();
            p.setLayoutParams(lp);
        }
        int h = p.getVisibility() == View.VISIBLE && p.getHeight() > 0 ? p.getHeight() : p.getMeasuredHeight();
        float from = h > 0 ? Math.min(1f, -lp.bottomMargin / (float) h) : (hide ? 0f : 1f);
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(from, hide ? 1f : 0f);
        a.setDuration(hide ? 300 : 250);
        a.setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f));
        a.addUpdateListener(an -> {
            float t = (float) an.getAnimatedValue();
            int height = p.getHeight() > 0 ? p.getHeight() : p.getMeasuredHeight();
            lp.bottomMargin = -Math.round(height * t);
            p.setLayoutParams(lp);
            p.setAlpha(1f - t);
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (cancelled) return;
                previewHideAnim = null;
                if (hide) p.setVisibility(View.GONE);   // 목록이 화면 맨 아래까지 온전히 쓴다
                lp.bottomMargin = 0;
                p.setLayoutParams(lp);
                p.setAlpha(1f);
            }
        });
        previewHideAnim = a;
        a.start();
    }

    // ---------------------------------------------------------------- 목록

    private void render() {
        list.removeAllViews();
        styleTiles.clear();
        starterArts.clear();
        starterThemes.clear();

        // 이름
        LinearLayout top = widgets.card(list);
        ((LinearLayout.LayoutParams) top.getLayoutParams()).topMargin = Ui.dp(this, Metro.on ? 0 : 12);
        nameRow = widgets.valueRow(L.t("이름", "Name"), name, v -> MyThemesSection.askName(this, name, n -> {
            if (n.equals(name)) return;
            undo.record(new Step(theme, name));
            name = n;
            sync();
            updateUndoButton();
        }));
        top.addView(nameRow.view);

        // 추천 스타일
        LinearLayout starters = widgets.section(list, L.t("추천 스타일", "Starting points"));
        starters.addView(widgets.note(L.t("눌러서 그 모양으로 시작합니다. 아래에서 색과 모양을 마음대로 바꿀 수 있습니다.",
                "Tap one to start from it. You can change any color or shape below.")));
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setClipToPadding(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));
        CustomTheme now = MyThemesSection.currentLook(this, prefs);
        addStarter(row, L.t("지금 키보드", "Current keyboard"), now);
        for (CustomTheme.Starter s : CustomTheme.starters()) {
            if (!s.theme.equals(now)) addStarter(row, L.t(s.ko, s.en), s.theme);
        }
        strip.addView(row);
        starters.addView(strip, SettingsWidgets.matchWrap());

        // 색: 라이트·다크 모드마다 (다크는 따로 고르지 않은 색이 자동)
        LinearLayout colorBox = widgets.section(list, L.t("색", "Colors"));
        colorBox.addView(Ui.choiceRow(this, new String[]{L.t("라이트 모드", "Light mode"), L.t("다크 모드", "Dark mode")},
                editDark ? 1 : 0, colors.accent, colors.onAccent, colors.text, colors.hint, 0, i -> {
                    if (editDark == (i == 1)) return;
                    editDark = i == 1;
                    refreshPreview();
                    sync();
                }));
        darkNote = widgets.note(L.t("기기가 다크 모드일 때 쓰는 색입니다. 따로 고르지 않은 색은 라이트 모드 색에 맞춰 자동으로 정해집니다.",
                "Colors used when the device is in dark mode. Colors you don't set follow the light mode colors automatically."));
        colorBox.addView(darkNote);
        // 라이트 모드와 동일하게: 켜면 다크 모드에서도 라이트 모드 색을 쓰고, 아래의 다크 모드 색 설정은 모두 감춘다.
        darkSameToggle = widgets.toggle(L.t("라이트 모드와 동일하게", "Same as light mode"),
                L.t("다크 모드에서도 라이트 모드와 같은 색을 씁니다.", "Uses the light mode colors in dark mode too."),
                theme.darkSame, on -> change(theme.withDarkSame(on)));
        colorBox.addView(darkSameToggle);
        // 아래의 색 설정은 한 묶음: 다크 모드에서 '라이트 모드와 동일하게'를 켜면 통째로 감춘다.
        LinearLayout colorBoxAll = colorBox;
        colorBox = new LinearLayout(this);
        colorBox.setOrientation(LinearLayout.VERTICAL);
        colorControls = colorBox;
        colorBoxAll.addView(colorControls, SettingsWidgets.matchWrap());
        // 바탕과 강조색(엔터 키)은 어느 영역에도 들지 않고 따로, 나머지는 영역마다 누르면 펼쳐지는 묶음 (면·글자·테두리)
        String[] names = slotNames();
        for (int i : CustomTheme.EDITOR_SHARED) colorBox.addView(colorRow(i, names[i]));
        String[] areaNames = {L.t("글자 키", "Letter keys"), L.t("기능키", "Function keys"), L.t("숫자 줄", "Number row"),
                L.t("도구 막대", "Toolbar")};
        for (int a = 0; a < CustomTheme.EDITOR_AREAS.length; a++) {
            int area = a;
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            for (int i : CustomTheme.EDITOR_AREAS[a]) box.addView(colorRow(i, names[i]));
            View sub = widgets.subGroup(box);
            sub.setVisibility(areaOpen[a] ? View.VISIBLE : View.GONE);
            // 누르면 그 자리에 펼치고 접는다 (화살표가 아래를 가리키면 펼친 상태): 클립보드 고급 설정과 같다
            Chevron arrow = new Chevron(this, colors.accent);
            arrow.setRotation(areaOpen[a] ? 90f : 0f);
            View toggle = widgets.button(areaNames[a], arrow, v -> {
                boolean open = sub.getVisibility() != View.VISIBLE;
                areaOpen[area] = open;
                Ui.setVisibleAnimated(sub, open);
                arrow.animate().rotation(open ? 90f : 0f).setDuration(200).start();
            });
            LinearLayout.LayoutParams tlp = SettingsWidgets.matchWrap();
            tlp.topMargin = Ui.dp(this, 8);
            colorBox.addView(toggle, tlp);
            colorBox.addView(sub);
        }
        contrastNote = widgets.note(L.t("⚠ 글자·아이콘이 키 색과 비슷해 잘 보이지 않을 수 있습니다. 글자 색이나 키 색을 바꿔 보세요.",
                "⚠ Some labels or icons may be hard to read on their key color. Try a different label or key color."));
        contrastNote.setTextColor(Ui.danger(colors.dark));
        colorBox.addView(contrastNote);
        // 위 영역 묶음 버튼들과 같은 간격(위 8dp, 아래 0)으로 잇는다: 기본 버튼 여백(위아래 6dp)을 그대로 두면 이 둘만 간격이 어긋난다
        darkAutoButton = widgets.iconButton(L.t("다크 모드 색을 자동으로 되돌리기", "Reset dark mode colors to automatic"),
                Icons.UNDO, v -> change(theme.withDarkAuto()));
        matchToggleGap(darkAutoButton, 0);
        colorBox.addView(darkAutoButton);
        View harmony = widgets.iconButton(L.t("색상 자동 생성", "Generate colors automatically"),
                Icons.MENU_THEME, v -> askHarmony());
        matchToggleGap(harmony, 6);
        colorBox.addView(harmony);
        colorBox.addView(widgets.note(L.t("강조색 하나를 고르면 그에 어울리게 바탕·키·글자 색을 자동으로 맞춥니다.",
                "Pick one accent color and the background, key and label colors are set to match it.")));

        // 키 모양: 형태(사각형·스쿼클·알약·밑줄·키캡)와 채우기(채움·테두리·글자만). 도구 막대 버튼도 같은 모양이다.
        LinearLayout shape = widgets.section(list, L.t("키 모양", "Key shape"));
        widgets.fieldHeader(shape, L.t("형태", "Shape"));
        String[] shapeNames = {L.t("사각형", "Rounded"), L.t("스쿼클", "Squircle"), L.t("알약", "Pill"), L.t("밑줄", "Underline"),
                L.t("키캡", "Keycap")};
        LinearLayout forms = tileRow();
        for (int i = 0; i < KeyShape.ALL.length; i++) addTile(forms, new StyleTile(this, StyleTile.SHAPE, KeyShape.ALL[i], shapeNames[i]));
        shape.addView(forms, SettingsWidgets.matchWrap());
        widgets.fieldHeader(shape, L.t("채우기", "Fill"));
        String[] styleNames = {L.t("채움", "Filled"), L.t("채움+테두리", "Filled + border"), L.t("테두리만", "Outline"),
                L.t("글자만", "Text only")};
        LinearLayout styles = tileRow();
        for (int i = 0; i < styleNames.length; i++) addTile(styles, new StyleTile(this, StyleTile.FILL, i, styleNames[i]));
        shape.addView(styles, SettingsWidgets.matchWrap());
        borderSlider = widgets.slider(L.t("테두리 두께", "Border width"), theme.borderQ, 0, CustomTheme.MAX_BORDER_Q, 1,
                ThemeEditorActivity::borderLabel, v -> change(theme.withBorderQ(v)));
        shape.addView(borderSlider.view);
        radiusSlider = widgets.slider(L.t("모서리 곡률", "Corner radius"), theme.radiusDp, 0, CustomTheme.MAX_RADIUS, 1, "dp",
                v -> change(theme.withRadius(v)));
        shape.addView(radiusSlider.view);
        // 밑줄 형태: 곡률 자리에 막대 두께
        lineSlider = widgets.slider(L.t("밑줄 두께", "Underline thickness"), theme.lineQ, CustomTheme.MIN_LINE_Q,
                CustomTheme.MAX_LINE_Q, 1, CustomTheme::borderText, v -> change(theme.withLineQ(v)));
        shape.addView(lineSlider.view);
        lineLenSlider = widgets.slider(L.t("밑줄 길이", "Underline length"), theme.lineLen, CustomTheme.MIN_LINE_LEN,
                CustomTheme.MAX_LINE_LEN, 5, "%", v -> change(theme.withLineLen(v)));
        shape.addView(lineLenSlider.view);
        radiusNote = widgets.note(L.t("알약은 형태가 모서리를 정합니다.", "The pill shape sets its own corners."));
        shape.addView(radiusNote);
        shadowSlider = widgets.slider(L.t("그림자", "Shadow"), theme.shadow, 0, 100, 10, "%",
                v -> change(theme.withShadow(v)));
        shape.addView(shadowSlider.view);
        shadowNote = widgets.note(L.t("키 배경이 없으면 그림자도 그리지 않습니다.", "Keys without a background have no shadow."));
        shape.addView(shadowNote);
        lineRoundToggle = widgets.toggle(L.t("둥근 밑줄", "Rounded underline"),
                L.t("밑줄 양 끝을 둥글게 그립니다.", "Rounds the ends of the underline."),
                theme.lineRound, on -> change(theme.withLineRound(on)));
        shape.addView(lineRoundToggle);
        boldToggle = widgets.toggle(L.t("굵은 글자", "Bold labels"), L.t("키 글자를 굵게 씁니다.", "Draws key labels in bold."),
                theme.bold, on -> change(theme.withBold(on)));
        shape.addView(boldToggle);

        // 저장
        LinearLayout end = widgets.card(list);
        ((LinearLayout.LayoutParams) end.getLayoutParams()).topMargin = Ui.dp(this, 20);
        end.addView(widgets.iconButton(L.t("저장하고 적용", "Save and apply"), Icons.DONE, v -> save()));
        sync();
    }

    private LinearLayout tileRow() {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        return row;
    }

    private void addTile(LinearLayout row, StyleTile tile) {
        styleTiles.add(tile);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = lp.rightMargin = Ui.dp(this, 3);
        row.addView(tile.view, lp);
    }

    /** 0.25dp 단위 테두리 두께 글자 ("0.75dp"), 0이면 '없음'. */
    private static String borderLabel(int q) {
        return q <= 0 ? L.t("없음", "None") : CustomTheme.borderText(q);
    }

    /** 칸 차례의 색 이름. */
    private static String[] slotNames() {
        return new String[]{L.t("바탕", "Background"), L.t("글자 키", "Letter keys"), L.t("기능키", "Function keys"),
                L.t("글자 키 글자", "Letter key labels"), L.t("강조 (엔터 키)", "Accent (enter key)"),
                L.t("글자 키 테두리", "Letter key border"), L.t("숫자 줄 키", "Number row keys"),
                L.t("도구 막대 버튼", "Toolbar buttons"), L.t("기능키 글자", "Function key labels"),
                L.t("강조 키 글자", "Accent key labels"), L.t("숫자 줄 글자", "Number row labels"),
                L.t("도구 막대 아이콘", "Toolbar icons"), L.t("기능키 테두리", "Function key border"),
                L.t("숫자 줄 테두리", "Number row border"), L.t("도구 막대 버튼 테두리", "Toolbar button border"),
                L.t("강조 키 테두리", "Accent key border")};
    }

    /** 테두리가 없어 쓰이지 않는 테두리 색 칸인지. */
    private boolean unusedBorder(int slot) {
        return CustomTheme.anyBorder(slot) && theme.borderQ == 0;
    }

    /** '같게'의 이름: 숫자 줄 → 글자 키, 도구 막대 버튼 → 기능키, 글자·아이콘 → 글자 키 (글자), 테두리 → 글자 키 테두리 (강조 키 테두리 → 기능키 테두리). */
    private static String linkLabel(int slot, boolean done) {
        int to = CustomTheme.linkOf(slot);
        if (to == CustomTheme.SLOT_FUNCTION || to == CustomTheme.SLOT_FN_BORDER) {
            return done ? L.t("기능키와 같음", "same as function keys") : L.t("기능키와 같게", "Same as function keys");
        }
        return done ? L.t("글자 키와 같음", "same as letter keys") : L.t("글자 키와 같게", "Same as letter keys");
    }

    /** 키 배경을 칠하지 않아 쓰이지 않는 면 색 칸인지 (강조 키는 그 글자가 '키 색에 알맞게'면 강조색 글자로 쓰인다). */
    private boolean unusedFace(int slot) {
        if (theme.filled) return false;
        switch (slot) {
            case CustomTheme.SLOT_KEY: case CustomTheme.SLOT_FUNCTION: case CustomTheme.SLOT_NUMBER:
            case CustomTheme.SLOT_TOOLBAR:
                return true;
            case CustomTheme.SLOT_ACCENT:
                return theme.mode(CustomTheme.SLOT_ACCENT_TEXT, editDark) != CustomTheme.MODE_AUTO;
            default:
                return false;
        }
    }

    /** 색 한 줄: 동그란 색, 이름과 색 코드, 화살표. 누르면 색 고르기 창. */
    private View colorRow(int slot, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        View sw = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas c) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - Ui.dp(getContext(), 1);
                p.setStyle(Paint.Style.FILL);
                p.setColor(theme.color(slot, editDark));
                c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Ui.dp(getContext(), 1));
                p.setColor((colors.hint & 0x00FFFFFF) | 0x66000000);
                c.drawCircle(cx, cy, r, p);
            }
        };
        sw.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        colorSwatches[slot] = sw;
        row.addView(sw, new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = widgets.text(label, 16, colors.text);
        texts.addView(t);
        TextView v = widgets.text("", 13, colors.hint);
        v.setTypeface(android.graphics.Typeface.MONOSPACE);
        colorValues[slot] = v;
        texts.addView(v);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 14);
        row.addView(texts, tlp);
        row.addView(new Chevron(this, colors.accent));
        row.setBackground(Ui.ripple((colors.hint & 0x00FFFFFF) | 0x33000000, null, Ui.dp(this, 8)));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(x -> {
            // 왼쪽 아래: 글자·아이콘은 '키 색에 알맞게'(·'글자 키와 같게'), 숫자 줄·도구 막대 면과 테두리는 '글자 키와 같게'·'기능키와 같게'
            List<ColorPickerDialog.Extra> extras = new ArrayList<>();
            if (CustomTheme.canAuto(slot)) {
                extras.add(new ColorPickerDialog.Extra(L.t("키 색에 알맞게", "Match key color"),
                        () -> change(theme.withMode(slot, CustomTheme.MODE_AUTO, editDark))));
            }
            if (CustomTheme.canLink(slot)) {
                extras.add(new ColorPickerDialog.Extra(linkLabel(slot, false),
                        () -> change(theme.withMode(slot, CustomTheme.MODE_LINK, editDark))));
            }
            ColorPickerDialog.show(this, label, theme.color(slot, editDark), otherColors(slot), c -> {
                CustomTheme next = theme.withColor(slot, c, editDark);
                // 테두리가 없을 때 테두리 색을 고르면 테두리를 켠다 (고른 색이 바로 보이게)
                if (CustomTheme.anyBorder(slot) && next.borderQ == 0) next = next.withBorder(1);
                // 채우기가 없을 때 키 면 색을 고르면 채우기를 켠다 (테두리는 그대로)
                if (unusedFace(slot)) {
                    next = next.withStyle(next.borderQ > 0 ? CustomTheme.STYLE_FILLED_BORDER : CustomTheme.STYLE_FILLED);
                }
                change(next);
            }, extras.toArray(new ColorPickerDialog.Extra[0]));
        });
        Metro.tilt(row);
        colorRows[slot] = row;
        return row;
    }

    /** 다른 칸의 색 (색 고르기 창의 '이 테마의 색'). */
    private int[] otherColors(int slot) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < CustomTheme.SLOTS; i++) {
            int c = theme.color(i, editDark);
            if (i != slot && !out.contains(c)) out.add(c);
        }
        int[] a = new int[out.size()];
        for (int i = 0; i < a.length; i++) a[i] = out.get(i);
        return a;
    }

    /** 추천 스타일 한 칸: 작은 키보드 그림과 이름. */
    private void addStarter(LinearLayout row, String label, CustomTheme t) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        ThemeArt art = new ThemeArt(this);
        art.set(t, "", false, colors.accent);
        starterArts.add(art);
        starterThemes.add(t);
        cell.addView(art, new LinearLayout.LayoutParams(Ui.dp(this, 108), Ui.dp(this, 72)));
        TextView n = widgets.text(label, 13, colors.text);
        n.setGravity(Gravity.CENTER);
        n.setSingleLine(true);
        n.setEllipsize(TextUtils.TruncateAt.END);
        n.setPadding(0, Ui.dp(this, 4), 0, 0);
        cell.addView(n, new LinearLayout.LayoutParams(Ui.dp(this, 108), ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.setClickable(true);
        cell.setFocusable(true);
        cell.setContentDescription(label);
        cell.setBackground(Ui.ripple((colors.hint & 0x00FFFFFF) | 0x33000000, null, Ui.dp(this, 14)));
        cell.setOnClickListener(v -> change(t));
        Metro.tilt(cell);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 6);
        row.addView(cell, lp);
    }

    /** 바뀐 값에 맞춰 표시를 고친다 (목록은 그대로). */
    private void sync() {
        for (int i = 0; i < CustomTheme.SLOTS; i++) {
            if (colorSwatches[i] != null) colorSwatches[i].invalidate();
            if (colorValues[i] != null) {
                String v = CustomTheme.hex(theme.color(i, editDark));
                int mode = theme.mode(i, editDark);
                if (mode == CustomTheme.MODE_LINK) v += " · " + linkLabel(i, true);
                else if (mode == CustomTheme.MODE_AUTO) v += L.t(" · 키 색에 알맞음", " · matches key color");
                else if (editDark && !theme.darkCustom(i)) v += L.t(" · 자동", " · auto");
                if (unusedBorder(i)) v += L.t(" · 테두리 없음", " · no border");
                if (unusedFace(i)) v += L.t(" · 채우기 없음", " · no fill");
                colorValues[i].setText(v);
            }
        }
        darkNote.setVisibility(editDark ? View.VISIBLE : View.GONE);
        darkSameToggle.setVisibility(editDark ? View.VISIBLE : View.GONE);
        ExpressiveSwitch sameSw = SettingsWidgets.switchOf(darkSameToggle);
        if (sameSw != null && sameSw.isChecked() != theme.darkSame) sameSw.setCheckedSilently(theme.darkSame);
        boolean showColors = !(editDark && theme.darkSame);
        if ((colorControls.getVisibility() == View.VISIBLE) != showColors) {
            if (colorControls.isLaidOut()) Ui.setVisibleAnimated(colorControls, showColors);
            else colorControls.setVisibility(showColors ? View.VISIBLE : View.GONE);
        }
        darkAutoButton.setVisibility(editDark && theme.hasDarkColors() ? View.VISIBLE : View.GONE);
        for (int i = 0; i < CustomTheme.SLOTS; i++) {
            if (colorRows[i] == null) continue;
            boolean off = unusedBorder(i) || unusedFace(i);
            colorRows[i].setAlpha(off ? 0.6f : 1f);
        }
        contrastNote.setVisibility(theme.textContrast(editDark) < CustomTheme.LOW_CONTRAST ? View.VISIBLE : View.GONE);
        for (StyleTile tile : styleTiles) tile.update();
        for (int i = 0; i < starterArts.size(); i++) {
            starterArts.get(i).setDark(editDark);
            starterArts.get(i).set(starterThemes.get(i), "", starterThemes.get(i).equals(theme), colors.accent);
        }
        borderSlider.set(theme.borderQ);
        radiusSlider.set(theme.radiusDp);
        lineSlider.set(theme.lineQ);
        lineLenSlider.set(theme.lineLen);
        shadowSlider.set(theme.shadow);
        boolean noFace = !theme.filled;
        shadowSlider.view.setAlpha(noFace ? 0.45f : 1f);
        setEnabledDeep(shadowSlider.view, !noFace);
        shadowNote.setVisibility(noFace ? View.VISIBLE : View.GONE);
        boolean underline = theme.shape == KeyShape.UNDERLINE;
        boolean radiusOn = KeyShape.usesRadius(theme.shape);
        radiusSlider.view.setVisibility(underline ? View.GONE : View.VISIBLE);
        radiusSlider.view.setAlpha(radiusOn ? 1f : 0.45f);
        setEnabledDeep(radiusSlider.view, radiusOn);
        radiusNote.setVisibility(radiusOn || underline ? View.GONE : View.VISIBLE);
        lineSlider.view.setVisibility(underline ? View.VISIBLE : View.GONE);
        lineLenSlider.view.setVisibility(underline ? View.VISIBLE : View.GONE);
        lineRoundToggle.setVisibility(underline ? View.VISIBLE : View.GONE);
        ExpressiveSwitch roundSw = SettingsWidgets.switchOf(lineRoundToggle);
        if (roundSw != null && roundSw.isChecked() != theme.lineRound) roundSw.setCheckedSilently(theme.lineRound);
        ExpressiveSwitch sw = SettingsWidgets.switchOf(boldToggle);
        if (sw != null && sw.isChecked() != theme.bold) sw.setCheckedSilently(theme.bold);
        nameRow.set(name);
    }

    private static void setEnabledDeep(View v, boolean on) {
        v.setEnabled(on);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) setEnabledDeep(g.getChildAt(i), on);
        }
    }

    // ---------------------------------------------------------------- 창

    /** 색 영역 묶음 버튼(위 8dp)과 같은 간격으로 맞춘다. Metro·Neumorphism은 그 모양만의 여백을 그대로 둔다. */
    private void matchToggleGap(View button, int bottomDp) {
        if (Metro.on || com.alternative_studios.newswipe.ui.NeuUi.on) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) button.getLayoutParams();
        lp.topMargin = Ui.dp(this, 8);
        lp.bottomMargin = Ui.dp(this, bottomDp);
    }

    private void askHarmony() {
        // 라이트 모드는 지금 바탕의 밝기대로(어두운 테마는 어둡게), 다크 모드는 어둡게 맞춘다.
        boolean darkLook = editDark || theme.dark();
        ColorPickerDialog.show(this, L.t("기준 색", "Base color"), theme.color(CustomTheme.SLOT_ACCENT, editDark), otherColors(-1),
                c -> change(theme.withPalette(CustomTheme.harmonizedColors(c, darkLook), editDark)));
    }

    // ---------------------------------------------------------------- 조각

    /**
     * 키 모양 고르기 한 칸: 그 형태나 채우기로 그린 키 하나(지금 색)와 이름. 고른 칸이면 강조색 테두리.
     * kind가 {@link #SHAPE}면 value는 {@link KeyShape}의 형태, {@link #FILL}이면 CustomTheme.STYLE_*.
     */
    private final class StyleTile {
        static final int SHAPE = 0, FILL = 1;
        final int kind, value;
        final LinearLayout view;
        private final View art;
        private final TextView label;
        /** 칸에 그릴 테마 (편집 중인 모드의 색): {@link #update}가 정한다. 그릴 때마다 만들지 않게. */
        private CustomTheme shown;

        StyleTile(Context c, int kind, int value, String name) {
            this.kind = kind;
            this.value = value;
            view = new LinearLayout(c);
            view.setOrientation(LinearLayout.VERTICAL);
            view.setGravity(Gravity.CENTER_HORIZONTAL);
            art = new View(c) {
                private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                private final android.graphics.Path path = new android.graphics.Path();
                private final Paint.FontMetrics fm = new Paint.FontMetrics();

                @Override
                protected void onDraw(Canvas cv) {
                    float w = getWidth(), h = getHeight(), dp = Ui.dp(getContext(), 1);
                    boolean on = selected();
                    CustomTheme t = shown;
                    // 판: 테마 바탕
                    float fr = 12 * dp;
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(t.background);
                    cv.drawRoundRect(0, 0, w, h, fr, fr, p);
                    // 키 하나: 이 형태·채우기로 (형태 칸은 글자만이어도 모양이 보이게 테두리를 그린다: shown)
                    float kw = Math.min(w * 0.62f, h * 1.1f), kh = h * 0.62f;
                    float l = (w - kw) / 2f, top = (h - kh) / 2f;
                    float rr = Math.min(kh / 2f, t.radiusDp * dp * 0.9f);
                    float bw = t.borderQ > 0 ? Math.max(dp, t.borderDp() * dp * 0.8f) : 0;
                    KeyShapePath.drawKey(cv, path, p, p, t.shape, l, top, l + kw, top + kh, rr, t.filled ? t.key : 0, bw,
                            t.borderColor, t.lineDp() * dp * 0.9f, t.lineFraction(), t.lineRound);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(t.text);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setTextSize(kh * 0.45f);
                    p.setTypeface(t.bold ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
                    p.getFontMetrics(fm);
                    float lift = t.shape == KeyShape.KEYCAP ? KeyShape.keycapLift(kw, kh) : 0f;
                    cv.drawText(L.t("가", "A"), w / 2f, h / 2f - lift - (fm.ascent + fm.descent) / 2f, p);
                    // 고른 칸: 강조색 테두리
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(on ? 2.5f * dp : dp);
                    p.setColor(on ? colors.accent : (colors.hint & 0x00FFFFFF) | 0x55000000);
                    float in = p.getStrokeWidth() / 2f;
                    cv.drawRoundRect(in, in, w - in, h - in, fr - in, fr - in, p);
                }
            };
            art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            view.addView(art, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 52)));
            label = widgets.text(name, 12, colors.text);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            label.setPadding(0, Ui.dp(c, 4), 0, 0);
            view.addView(label, SettingsWidgets.matchWrap());
            view.setClickable(true);
            view.setFocusable(true);
            view.setOnClickListener(v -> change(kind == SHAPE ? theme.withShape(value) : theme.withStyle(value)));
            Metro.tilt(view);
            update();
        }

        boolean selected() {
            return kind == SHAPE ? theme.shape == value : theme.style() == value;
        }

        /** 칸에 그릴 테마. */
        CustomTheme preview() {
            if (kind == FILL) return theme.withStyle(value);
            CustomTheme t = theme.withShape(value);
            return t.style() == CustomTheme.STYLE_TEXT_ONLY ? t.withStyle(CustomTheme.STYLE_OUTLINE) : t;
        }

        void update() {
            shown = preview().forMode(editDark);
            boolean on = selected();
            label.setTextColor(on ? colors.accent : colors.text);
            label.setTypeface(on ? Ui.bold(view.getContext()) : android.graphics.Typeface.DEFAULT);
            view.setContentDescription(label.getText() + (on ? L.t(", 선택됨", ", selected") : ""));
            art.invalidate();
        }
    }

    /** 새 테마 만들기 화면을 연다: start에서 시작하고 이름은 name. */
    static Intent newTheme(Context c, String name, CustomTheme start) {
        return new Intent(c, ThemeEditorActivity.class)
                .putExtra(EXTRA_START, ThemeLibrary.encode(new ThemeLibrary.Entry("", name, start)));
    }

    /** 보관함 테마를 고치는 화면을 연다. */
    static Intent edit(Context c, String id) {
        return new Intent(c, ThemeEditorActivity.class).putExtra(EXTRA_ID, id);
    }
}
