package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.clipboard.ClipboardHistory;
import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.suggest.CorrectionMemory;
import com.alternative_studios.newswipe.suggest.DictionaryPack;
import com.alternative_studios.newswipe.suggest.PackFiles;
import com.alternative_studios.newswipe.suggest.UsageHistory;
import com.alternative_studios.newswipe.suggest.UserDictionary;
import com.alternative_studios.newswipe.translate.TranslateEngines;
import com.alternative_studios.newswipe.translate.TranslateKey;
import com.alternative_studios.newswipe.translate.TranslateLanguages;
import com.alternative_studios.newswipe.translate.TranslateTargets;
import com.alternative_studios.newswipe.translate.Translator;
import com.alternative_studios.newswipe.ui.NeuUi;
import com.alternative_studios.newswipe.ui.Chevron;
import com.alternative_studios.newswipe.ui.ExpressiveSwitch;
import com.alternative_studios.newswipe.ui.IconView;
import com.alternative_studios.newswipe.ui.IconButton;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.MetroTiles;
import com.alternative_studios.newswipe.ui.ModePreview;
import com.alternative_studios.newswipe.ui.Nothing;
import com.alternative_studios.newswipe.ui.ThemeArt;
import com.alternative_studios.newswipe.ui.Ui;

import java.io.File;

/** 설정 화면. 런처에서 앱을 열면 이 화면이 뜬다. */
public final class SettingsActivity extends Activity {

    /** 하위 메뉴를 열 때 넘기는 값. 없으면 첫 화면이다. */
    static final String EXTRA_SECTION = "section";
    /** 번역 메뉴 (키보드의 번역 줄에서 키가 없을 때 연다). 온라인 기능이라 쓸 수 있을 때만 메뉴에 보인다. */
    static final String SECTION_TRANSLATE = "translate";
    /** 검색 결과로 열 때 스크롤해서 깜빡일 항목의 이름 (화면에 보이는 글자). */
    static final String EXTRA_HIGHLIGHT = "highlight";
    /** 키보드 사용자화에서 열 영역·키 (검색 결과에서 들어올 때): EDITOR_PART로 시작하는 검색 화면 id. */
    static final String EXTRA_TARGET = "target";
    /**
     * 검색 목록에서 키보드 사용자화의 영역 창·키 창을 가리키는 화면 id: "keyboard:a:<영역>:<이름>" 또는 "keyboard:k:<키 종류>:<이름>".
     * 영역·키 창의 설정은 목록에 없으므로 검색 목록을 모을 때 그 창들도 따로 만들어 모은다 (harvestEditorParts).
     */
    private static final String EDITOR_PART = "keyboard:";
    /** 검색 목록을 모을 때 영역·키 창들을 모으라는 표시 (HARVEST_IDS). */
    private static final String EDITOR_PARTS = "keyboard:parts";

    private Prefs prefs;
    private LinearLayout list;
    /** 스크롤 목록 위에 고정되어 스크롤해도 늘 보이는 곳 (키보드 미리보기). 담은 것이 없으면 숨긴다. */
    /** 스크롤 목록 아래(화면 맨 아래)에 고정되는 곳: 키보드 사용자화의 미리보기가 실제 키보드 자리에 놓인다. */
    private LinearLayout pinnedBottom;
    private ScrollView scrollView;
    /** 스크롤 목록을 감싼 틀. 키 편집 창(시트)이 그 위에 겹친다. */
    private android.widget.FrameLayout middle;
    private TextView status;
    private View setupCard, setupHeading, appCard;
    /** 첫 화면의 설정 메뉴 (제목과 카드). 시작하기를 처음 마치기 전에는 흐리게 하고 막는다. */
    /** 시작하기를 마칠 때까지 막아 두는 메인 화면의 설정 메뉴 줄 (정보는 늘 열 수 있다). */
    private final java.util.List<View> lockedRows = new java.util.ArrayList<>();
    private int textColor, hintColor, accentColor, cardColor, onAccentColor;
    /** 클립보드 '이미지 저장' 스위치 (끄기를 취소하면 되돌린다). */
    private ExpressiveSwitch clipImagesSwitch;
    private String themeSignature;
    /** 메인 화면을 Metro 타일로 만들었는지 (테마에서 바꾸고 돌아오면 다시 만든다). */
    private boolean builtTiles;
    /** 설정 화면의 공통 조각 (키 창과 같은 모양). */
    private SettingsWidgets widgets;
    /**
     * 설정을 가져올 때마다 늘어난다. 뒤에 쌓여 있던 다른 설정 화면은 돌아왔을 때 이 값이 바뀌었으면
     * 가져온 값으로 다시 그린다 (옛 값이 보이거나, 옛 화면에서 만진 값이 가져온 설정을 덮지 않게).
     */
    private static int importGeneration;

    /** 다른 화면(테마 편집 등)이 설정을 한꺼번에 바꿨다: 뒤에 쌓인 설정 화면도 돌아오면 바뀐 값으로 다시 그린다. */
    static void settingsReplaced() {
        importGeneration++;
    }
    private int builtGeneration;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppTheme.wrap(base));   // 고른 화면 모드로 리소스(night)를 맞춘다
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppTheme.applyFonts(this);   // Nothing 모드: 화면의 기본 글꼴 (화면을 만들기 전에)
        prefs = new Prefs(this);
        translateMenu = Edition.online(prefs) != null;
        builtOnline = translateMenu;
        // 설정 화면은 세로로 고정이지만(매니페스트), 키보드 사용자화와 한 손 모드는 화면을 돌려 가며 그 방향의 미리보기와 설정을 볼 수 있다.
        String openId = getIntent().getStringExtra(EXTRA_SECTION);
        if (KEYBOARD.equals(openId) || "onehand".equals(openId)) {
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
        // 키보드 사용자화는 지금 화면에서 쓰는 키보드(세로·가로, 폴더블 내부 화면 세로·가로)를 편집한다 (키보드가 고르는 규칙과 같다).
        editorProfileId = KEYBOARD.equals(openId) ? prefs.profileFor(this) : Prefs.PROFILE_PORTRAIT;
        editorViewPrefs = editorProfileId.isEmpty() ? prefs : prefs.profileView(editorProfileId);
        // 앱을 처음 열면 첫 시작 가이드부터 보여 준다 (가이드를 마치면 이 화면을 다시 연다).
        if (getIntent().getStringExtra(EXTRA_SECTION) == null && !prefs.onboardingDone()) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }
        AppTheme colors = AppTheme.of(this);
        themeSignature = AppTheme.signature(this);
        builtGeneration = importGeneration;
        builtTiles = mainTiles();
        cardColor = colors.card;
        textColor = colors.text;
        hintColor = colors.hint;
        accentColor = colors.accent;
        onAccentColor = colors.onAccent;
        widgets = new SettingsWidgets(this, colors, this::markItem);

        // 위쪽 머리글(고정) + 아래 스크롤 목록
        String sectionId = getIntent().getStringExtra(EXTRA_SECTION);
        String sectionName = sectionId == null ? null : sectionTitle(sectionId);
        // 키보드 사용자화는 지금 화면의 키보드를 편집하므로 제목에 그 키보드의 이름을 붙인다.
        if (KEYBOARD.equals(sectionId)) sectionName = editorTitle(editorProfileId);
        // Metro UI: 메뉴에 들어갔을 때 위에 크게 뜨는 제목은 짧게 (메인 화면의 메뉴 이름은 그대로).
        if (Metro.on && sectionId != null && shortTitle(sectionId) != null) sectionName = shortTitle(sectionId);
        // 모드 등을 바꾸고 돌아와 다시 만든 화면: 처음 열 때가 아니라 돌아온 화면처럼 들어온다.
        boolean asReturn = savedInstanceState != null && savedInstanceState.getBoolean(STATE_RETURN, false);
        SettingsFrame frame = sectionName == null
                ? new SettingsFrame(this, getString(R.string.app_name), L.t("밀어서 조작하는 입력 시스템", "Swipe-to-control input system"))
                        .withSearch(this::onSearchQuery)
                : LEARNED.equals(sectionId) || BLOCKED.equals(sectionId)
                ? new SettingsFrame(this, sectionName, getString(R.string.app_name)).withSearch(this::onWordSearch, L.t("단어 검색", "Search words"))
                : new SettingsFrame(this, sectionName, getString(R.string.app_name));
        metroFrame = frame;
        if (asReturn) frame.enterAsReturn();
        // Metro: 설정 창(시트)은 머리글을 덮으므로, 창이 열려 있는 동안 앱 바의 키보드 버튼은 창의 입력 시험 창을 연다.
        frame.setKeyboardOverride(() -> {
            if (sheet == null || !sheet.isOpen()) return false;
            sheet.toggleTestInput();
            return true;
        });
        pivotStart = savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_PIVOT, 0);
        // 키보드 사용자화: 되돌리기 앞에 '키보드 숨기기'를 둔다. 미리보기가 커서 설정 창을 열면 화면을 좌우로 나눌 때만 보인다
        // (updatePreviewHideButton): 미리보기를 치워 위 목록(키 모양·키보드 여백 등)을 넉넉히 볼 수 있게 한다.
        if (KEYBOARD.equals(sectionId)) frame.withToggleAction(Icons.KEYBOARD_HIDE, L.t("키보드 숨기기", "Hide keyboard"), L.t("숨기기", "hide"), v -> setPreviewHidden(!previewHidden))
                .withAction(Icons.UNDO, L.t("마지막 변경 되돌리기", "Undo last change"), L.t("되돌리기", "undo"), v -> undoLast()).keyboardOverlays();
        // Metro: '기본값으로 되돌리기'는 목록 맨 아래 버튼 대신 앱 바 메뉴 항목 (자주 쓰지 않는 동작).
        if (sectionId != null && hasReset(sectionId) && !KEYBOARD.equals(sectionId)) {
            String resetName = sectionTitle(sectionId);
            frame.withMenuItem(L.t("기본값으로 되돌리기", "reset to defaults"), () -> ResetDialog.confirm(this, resetName, () -> reset(sectionId)));
        }
        // 한 손 모드: 키보드 사용자화처럼 키보드가 화면 아래(미리보기)를 그대로 덮게 한다 (화면을 줄여 미리보기를 위로 밀지 않는다).
        // 위의 되돌리기 메뉴 항목과는 따로 정한다 (한 손 모드에도 되돌리기가 있다).
        if ("onehand".equals(sectionId)) frame.keyboardOverlays();
        ScrollView scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);   // Metro: WP8처럼 끄는 동안만 보이는 가는 표시
        scrollView = scroll;
        scroll.setFillViewport(true);
        scroll.setId(R.id.settings_scroll);   // 화면 모드를 바꿔 다시 만들 때 스크롤 위치를 복원한다
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Metro.pagePad(this, 16);
        list.setPadding(pad, 0, pad, Ui.dp(this, 32));
        scroll.addView(list);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        // 스크롤 목록 위에 겹쳐 띄우는 층 (키보드 사용자화의 키 편집 창)을 놓을 수 있게 틀로 감싼다.
        middle = new android.widget.FrameLayout(this);
        middle.addView(scroll, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(middle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        // 화면 맨 아래의 키보드 미리보기 (미리보기가 있는 화면에서만 보인다). 설정 창은 이것을 가리지 않는다.
        pinnedBottom = new LinearLayout(this);
        pinnedBottom.setOrientation(LinearLayout.VERTICAL);
        pinnedBottom.setVisibility(View.GONE);
        setContentView(frame.wrap(content, pinnedBottom));
        overlayHost = frame.overlayHost();
        fullHost = frame.fullHost();
        if (KEYBOARD.equals(sectionId)) {
            previewHideButton = frame.actionButton(0);
            undoButton = frame.actionButton(1);
            frame.setActionShown(previewHideButton, false);
            // 화면 크기나 미리보기 높이(키보드 높이 슬라이더 등)가 바뀌면 버튼을 보일지 다시 정한다.
            View.OnLayoutChangeListener relayout = (v, l, t, r, b, ol, ot, or, ob) -> {
                if (r - l != or - ol || b - t != ob - ot) v.post(this::updatePreviewHideButton);
            };
            fullHost.addOnLayoutChangeListener(relayout);
            pinnedBottom.addOnLayoutChangeListener(relayout);
        } else {
            undoButton = frame.actionButton(0);
        }
        build();
        installSectionPivot(sectionId);
        // 업데이트한 뒤 처음 열었으면 '업데이트 완료' 창을 띄운다 (첫 화면에서만. 버전을 적어 두므로 한 번만 뜬다).
        if (sectionId == null) UpdateNotice.maybeShow(this, prefs);
        // 검색 결과에서 들어왔으면 그 항목까지 스크롤하고 깜빡여 알려 준다.
        String highlight = getIntent().getStringExtra(EXTRA_HIGHLIGHT);
        String target = getIntent().getStringExtra(EXTRA_TARGET);
        if (highlight != null && target != null && editorPreview != null) {
            scroll.postDelayed(() -> openEditorTarget(target, highlight), 250);
        } else if (highlight != null) {
            scroll.postDelayed(() -> highlightItem(scroll, highlight), 250);
        }
    }

    /** 머리글부터 미리보기 위까지를 덮는 틀: 설정 창(시트)을 여기에 겹쳐 띄운다. */
    private android.widget.FrameLayout overlayHost;
    /** 화면 전체(머리글부터 미리보기까지)를 덮는 틀: 미리보기가 클 때 설정 창을 여기의 왼쪽 절반에 띄운다. */
    private android.widget.FrameLayout fullHost;
    @Override
    protected void onResume() {
        super.onResume();
        // 다른 화면에서 화면 모드나 강조 색을 바꿨으면 이 화면도 새 색으로 다시 만든다.
        if (!themeSignature.equals(AppTheme.signature(this)) || builtGeneration != importGeneration || editorProfileChanged()
                || builtOnline != (Edition.online(prefs) != null)
                || (getIntent().getStringExtra(EXTRA_SECTION) == null && builtTiles != mainTiles())) {
            recreateQuietly(true);
            return;
        }
        updateStatus();
        refreshTiles();   // 다른 화면에서 언어를 켜고 껐을 때
        refreshLayoutPreview();   // 기능키 순서·유무 화면에서 돌아왔을 때 미리보기에 바로 반영한다
        refreshOneHandPreview();
        refreshEditorPanel();   // 언어 순서·기능키 순서 화면 등에서 돌아왔을 때
        Online online = Edition.online(prefs);
        if (online != null) online.onResume(this);   // 온라인 판: 앱 설치를 허용하고 돌아왔으면 받아 둔 업데이트를 설치한다
        if (online != null) online.dailyUpdateCheck(this, prefs);   // 온라인 판: 하루에 한 번, 그날 처음 열 때 업데이트 확인
    }

    /**
     * 앱이 뒤로 갔거나 메모리가 모자라면 다시 만들 수 있는 것을 놓아 준다: Neumorphism 그림자 조각(다음에 그릴 때 필요한 것만 다시 굽는다).
     */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            NeuUi.trimCache();
        }
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && editorPreview != null) {   // 키보드 사용자화를 떠난다: 되돌리기 기록도 버린다
            EditorUndo.clearAll();
        }
        if (editorPrefListener != null) prefs.raw().unregisterOnSharedPreferenceChangeListener(editorPrefListener);
        if (vibePreview != null) vibePreview.release();   // 키 소리 미리 듣기에 읽어 둔 소리를 놓는다
        // 테마 사용자화를 떠난다: 받아 둔 테마 갤러리를 놓는다 (설정 화면은 키보드와 같은 프로세스라 계속 남지 않게)
        if (isFinishing() && MY_THEMES.equals(getIntent().getStringExtra(EXTRA_SECTION))) MyThemesSection.releaseGallery();
        super.onDestroy();
    }

    /** 되돌리기 단계: 화면을 한 번 눌렀다 뗄 때까지(손잡이·슬라이더 끌기) 바뀐 값을 한 단계로 묶는다. */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) EditorUndo.touchDown();
        try {
            return super.dispatchTouchEvent(e);
        } finally {
            int action = e.getActionMasked();
            // 떼는 순간에 저장하는 값까지 이 터치에 넣고 나서 끝낸다.
            if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL) EditorUndo.touchUp();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) updateStatus();   // 입력기 선택 창을 닫고 돌아왔을 때
    }

    // ---------------------------------------------------------------- 화면 구성

    /**
     * 키보드 사용자화: 미리보기에서 키보드·영역·키를 눌러 설정하는 화면 (예전의 자판 레이아웃·자판 모양·입력 동작·길게 누르기·
     * 밀어서 글자 입력·밀어서 기능·도구 막대 메뉴를 합쳤다). 목록의 기본값으로 되돌리기는 설정 범위(Prefs.editorResetChoices)로 고른다.
     */
    private static final String KEYBOARD = "keyboard";
    /**
     * 입력 언어 화면. 보통은 메뉴와 검색에서 설정 화면 대신 LanguageOrderEditorActivity를 열고, Metro UI에서는 다른 메뉴처럼
     * 이 화면의 피벗 한 칸으로 연다 (내용은 둘 다 LanguageOrderEditor가 만든다).
     */
    static final String LANGUAGES = "languages";
    /** 그어 쓰기 화면 (예전에는 실험실 안의 섹션이었다). */
    static final String GLIDE = "glide";

    /** 하위 메뉴 정의: {id, 제목, 설명}. */
    /**
     * 번역 메뉴를 보일지: 온라인 기능이라 {@link Edition#online}이 있을 때만 (화면을 만들 때마다 정한다. 인터넷 연결 권한을 바꾸면
     * 화면을 다시 만든다).
     */
    private static boolean translateMenu;
    /**
     * 이 화면을 만들 때 온라인 기능을 쓸 수 있었는지. 정보 화면에서 '인터넷 연결 허용'을 바꾸고 돌아오면 이 화면(메인 메뉴의 '번역' 메뉴,
     * 온라인 기능 항목)도 다시 만든다 (onResume).
     */
    private boolean builtOnline;

    private static String[][] sections() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        for (String[] s : sectionsAll()) {
            if (SECTION_TRANSLATE.equals(s[0]) && !translateMenu) continue;
            out.add(s);
        }
        return out.toArray(new String[0][]);
    }

    private static String[][] sectionsAll() {
        return new String[][]{
            {LANGUAGES, L.t("언어", "Languages"), L.t("입력 언어, 앱 언어", "Input languages, app language")},
            {KEYBOARD, L.t("키보드 사용자화", "Customize keyboard"), L.t("자판 배열, 모양, 입력, 길게 누르기, 밀기", "Layout, look, input, long press, swipe")},
            {"theme", L.t("테마", "Theme"), L.t("모드, 라이트/다크 모드, 강조 색", "Mode, light/dark mode, accent color")},
            {"feedback", L.t("소리 및 진동", "Sound & vibration"), L.t("키를 누를 때의 진동과 소리", "Vibration and sound when you press keys")},
            {"words", L.t("추천, 학습 및 완성", "Suggestions, learning & autofill"), L.t("단어 추천, 학습, 단축어, 자동 완성", "Word suggestions, learning, text shortcuts, autofill")},
            {GLIDE, L.t("그어 쓰기", "Glide typing"), L.t("글자 키 위를 그어 단어 입력, 민감도, 띄어쓰기", "Slide across letters to type words, sensitivity, spacing")},
            {"clipemoji", L.t("클립보드 및 이모지", "Clipboard & emoji"), L.t("클립보드 기록, 편집 버튼, 이모지 크기·추천", "Clipboard history, edit buttons, emoji size and suggestions")},
            {SECTION_TRANSLATE, L.t("번역", "Translation"), L.t("번역 엔진, API 키, 언어", "Translation engine, API key, languages")},
            {"onehand", L.t("한 손 모드", "One-handed mode"), L.t("자판 폭·키 높이, 아래쪽 여백", "Keyboard width, key height, bottom padding")},
            {"backup", L.t("백업 및 복원", "Backup & restore"), L.t("모든 설정을 파일로 저장하거나 불러오기", "Save all settings to a file or load them")},
            {"lab", L.t("실험실", "Labs"), L.t("밀기 방향 판정, 한자 변환, 추가 언어 입력, 외장 키보드", "Swipe direction, Hanja conversion, additional languages, physical keyboard")},
    };
    }

    /** 첫 화면 맨 위에 설정 메뉴와 따로 두는 항목. */
    private static String[] appEntry() {
        return new String[]{"app", L.t("정보", "About"), L.t("앱 버전, 개인정보 처리방침, 라이선스, 문의", "App version, privacy policy, licenses, contact")};
    }

    /** 메뉴에는 없고 다른 화면에서 여는 하위 화면. */
    private static final String LEARNED = "learned", BLOCKED = "blocked", PRIVACY = "privacy", LICENSES = "licenses",
            HALL_OF_FAME = "halloffame";
    /** 테마 사용자화: 내 테마 보관함과 테마 갤러리 (테마 화면에서 '내 테마' 모드일 때 연다). */
    static final String MY_THEMES = "mythemes";

    private static final String SOURCE_URL = "https://github.com/TechTree-Alt/NewSwipe";
    private static final String ISSUES_URL = SOURCE_URL + "/issues";

    private static String sectionTitle(String id) {
        if (id.startsWith(EDITOR_PART)) return L.t("키보드 사용자화", "Customize keyboard") + " · " + id.substring(id.lastIndexOf(':') + 1);
        for (String[] s : sections()) if (s[0].equals(id)) return s[1];
        if (appEntry()[0].equals(id)) return appEntry()[1];
        switch (id) {
            case LEARNED: return L.t("학습한 단어", "Learned words");
            case BLOCKED: return L.t("학습하지 않는 단어", "Blocked words");
            case PRIVACY: return L.t("개인정보 처리방침", "Privacy policy");
            case LICENSES: return L.t("오픈소스 라이선스", "Open source licenses");
            case HALL_OF_FAME: return L.t("명예의 전당", "Hall of fame");
            case MY_THEMES: return L.t("테마 사용자화", "Customize themes");
            default: return null;
        }
    }

    private void build() {
        String id = getIntent().getStringExtra(EXTRA_SECTION);
        if (id == null || sectionTitle(id) == null) {
            buildMain();
            return;
        }
        buildScreen(id);
        // 키보드 사용자화는 목록 안에 따로 둔다. Metro는 앱 바 메뉴에 있다 (onCreate).
        if (hasReset(id) && !KEYBOARD.equals(id) && !Metro.on) addResetButton(id);
    }

    /** 설정 화면 하나의 내용을 지금의 list에 만든다 (설정 검색이 화면 글자를 모을 때도 이것을 쓴다). */
    private void buildScreen(String id) {
        switch (id) {
            case KEYBOARD: buildKeyboardEditor(); break;
            case LANGUAGES: new LanguageOrderEditor(this, list, true).render(); break;
            case "onehand": buildOneHand(); break;
            case "theme": buildTheme(); break;
            case MY_THEMES: buildMyThemes(); break;
            case "words": buildWords(); break;
            case "clipemoji": buildTools(); break;
            case SECTION_TRANSLATE: buildTranslate(); break;
            case LEARNED: buildLearned(); break;
            case BLOCKED: buildBlocked(); break;
            case "feedback": buildFeedback(); break;
            case "backup": buildBackup(); break;
            case PRIVACY: buildPrivacy(); break;
            case LICENSES: buildLicenses(); break;
            case HALL_OF_FAME: buildHallOfFame(); break;
            case GLIDE: addGlideTyping(); break;
            case "lab": buildLab(); break;
            default: buildApp(); break;
        }
    }

    /** 기본값으로 되돌릴 설정이 있는 메뉴인지 (설정 메뉴. 정보·백업 및 복원·학습한 단어 등은 제외). */
    private static boolean hasReset(String id) {
        for (String[] sec : sections()) if (sec[0].equals(id) && !"backup".equals(id)) return true;
        return false;
    }

    /** 메뉴 맨 아래의 '기본값으로 되돌리기'. 확인을 거쳐 이 메뉴 안의 모든 값을 기본값으로 바꾼다. */
    private void addResetButton(String id) {
        list.addView(ResetDialog.button(this, sectionTitle(id), () -> reset(id)));
    }

    /** 이 화면이 담당하는 값만 기본값으로 바꾼다 (확인은 ResetDialog가 이미 받았다). */
    private void reset(String id) {
        if (LANGUAGES.equals(id)) LanguageOrderEditor.reset(this);   // 언어 순서와 앱 언어
        else prefs.resetSection(id);
        importGeneration++;   // 뒤에 쌓인 설정 화면도 돌아오면 기본값으로 다시 그린다
        recreateQuietly(false);
        Toast.makeText(this, L.t("기본값으로 되돌렸습니다", "Restored defaults"), Toast.LENGTH_SHORT).show();
    }

    private void buildMain() {
        // 시작하기 (이미 기본 키보드로 쓰고 있으면 updateStatus()가 접는다)
        LinearLayout setup = section(L.t("시작하기", "Get started"));
        setupCard = setup;
        setupHeading = list.getChildAt(list.indexOfChild(setup) - 1);
        status = new TextView(this);
        status.setTextColor(textColor);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        status.setPadding(0, 0, 0, Ui.dp(this, 8));
        setup.addView(status);
        setup.addView(button(L.t("1. 키보드 사용 설정", "1. Enable the keyboard"), v ->
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))));
        setup.addView(button(L.t("2. NewSwipe를 기본 키보드로 선택", "2. Select NewSwipe as default"), v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }));

        if (mainTiles()) {
            buildMainTiles();
        } else {
            buildMainList();
        }

        // 검색하는 동안에는 위 내용을 통째로 숨기고 검색 결과를 대신 보여 준다.
        wrapMainForSearch();
    }

    /** Metro UI에서 메인 화면의 메뉴를 타일로 보이는지 (Metro를 끄면 저장된 값과 상관없이 목록). */
    private boolean mainTiles() {
        return Metro.on && prefs.metroTiles();
    }

    /** 설정 메뉴: 소제목 없이 한 묶음에 정보를 맨 위에, 그 아래 설정 메뉴들을 둔다. */
    private void buildMainList() {
        LinearLayout menu = menuCard(card());
        appCard = menu;
        menu.addView(menuRow(menuIcon(appEntry()[0]), appEntry()[1], appEntry()[2], v -> openSection(appEntry()[0])));
        for (String[] sec : sections()) {
            menu.addView(divider());
            View row = menuRow(menuIcon(sec[0]), sec[1], sec[2], v -> openSection(sec[0]));
            lockedRows.add(row);
            menu.addView(row);
        }
    }

    /**
     * Metro UI: 설정 메뉴를 Windows Phone 8 시작 화면처럼 라이브 타일로 놓는다 ({@link MetroTiles}). 키보드 사용자화는 넓은 타일,
     * 자주 여는 메뉴는 중간 타일, 나머지(한 손 모드·백업·실험실·정보)는 작은 타일 넷이 중간 타일 한 자리를 나눠 쓴다. 중간·넓은 타일의
     * 뒷면에는 목록의 설명이 보인다.
     */
    private void buildMainTiles() {
        MetroTiles tiles = new MetroTiles(this);
        LinearLayout.LayoutParams lp = matchWrap();
        list.addView(tiles, lp);
        appCard = tiles;
        for (String[] sec : sections()) {
            View tile = addTile(tiles, sec[0], sec[1], sec[2]);
            lockedRows.add(tile);
        }
        addTile(tiles, appEntry()[0], appEntry()[1], appEntry()[2]);   // 정보는 늘 열 수 있다
        refreshTiles();
    }

    /** 메인 화면 타일 가운데 앞면에 지금 상태를 보이는 타일 (id → 타일). 타일 판이 아니면 비어 있다. */
    private final java.util.Map<String, MetroTiles.Tile> liveTiles = new java.util.HashMap<>();

    /**
     * 타일 앞면을 지금 상태로 맞춘다 (WP8 시작 화면처럼 타일마다 생김새가 다르게): 언어는 켠 입력 언어 수를 Iconic 타일의 숫자로
     * (뒷면은 그 이름들), 키보드 사용자화(넓은 타일)는 지금 키보드 색으로 그린 자판 그림을 보인다.
     * 테마를 바꾸면 화면을 다시 만들므로 자판 그림은 만들 때 한 번이면 되고, 숫자는 다른 화면에서 돌아올 때마다 다시 센다.
     */
    private void refreshTiles() {
        if (liveTiles.isEmpty()) return;
        MetroTiles.Tile t = liveTiles.get(LANGUAGES);
        if (t != null) {
            java.util.List<String> names = new java.util.ArrayList<>();
            for (String id : prefs.languageOrder()) {
                if (!prefs.languageOn(id)) continue;
                switch (id) {
                    case "ko": names.add("한국어"); break;
                    case "en": names.add("English"); break;
                    case "ja": names.add("日本語"); break;
                    case "zh": names.add("中文"); break;
                    default: break;
                }
            }
            t.setCount(names.size());
            if (!names.isEmpty()) t.setBackContent(String.join(", ", names));
        }
        t = liveTiles.get(KEYBOARD);
        if (t != null) {
            KeyboardTheme k = KeyboardTheme.of(this);
            t.setArt(new MetroTiles.KeyboardArt(k.background, k.key, k.functionKey, k.accent), k.text);
        }
    }

    private View addTile(MetroTiles tiles, String id, String title, String desc) {
        int size;
        switch (id) {
            case KEYBOARD: size = MetroTiles.WIDE; break;
            case "onehand": case "backup": case "lab": case "app": size = MetroTiles.SMALL; break;
            default: size = MetroTiles.MEDIUM; break;
        }
        String shortName = shortTitle(id);
        // WP8 시작 화면의 타일 이름은 앱 이름 그대로 첫 글자가 대문자다 (Calendar, Music+Videos). 목록·제목의 소문자와 다르다.
        MetroTiles.Tile tile = tiles.add(size, menuIcon(id), capitalize(shortName != null ? shortName : title), desc, title + ", " + desc, v -> {
            SettingsFrame.metroLastOut(this, v);   // 누른 타일은 다른 타일들이 돌아 나간 뒤 마지막으로
            openSection(id);
        });
        if (LANGUAGES.equals(id) || KEYBOARD.equals(id)) liveTiles.put(id, tile);
        return tile;
    }

    /** 첫 글자만 대문자로 (한국어는 그대로). */
    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        int first = s.offsetByCodePoints(0, 1);
        return s.substring(0, first).toUpperCase(java.util.Locale.ROOT) + s.substring(first);
    }

    private void wrapMainForSearch() {
        mainWrap = new LinearLayout(this);
        mainWrap.setOrientation(LinearLayout.VERTICAL);
        while (list.getChildCount() > 0) {
            View child = list.getChildAt(0);
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            list.removeViewAt(0);
            mainWrap.addView(child, lp);
        }
        list.addView(mainWrap, matchWrap());
        searchResults = menuCard(new LinearLayout(this));
        searchResults.setOrientation(LinearLayout.VERTICAL);
        searchResults.setBackground(Metro.on ? null : Ui.round(cardColor, Ui.dp(this, 16)));
        if (NeuUi.on) NeuUi.card(searchResults, Ui.dp(this, 20));
        searchResults.setVisibility(View.GONE);
        LinearLayout.LayoutParams rlp = matchWrap();
        rlp.topMargin = Ui.dp(this, 8);
        list.addView(searchResults, rlp);
    }

    /** 줄이 카드 가장자리까지 닿도록 안쪽 여백을 없애고, 리플이 둥근 모서리를 넘지 않게 자른다. */
    private static LinearLayout menuCard(LinearLayout card) {
        card.setPadding(0, 0, 0, 0);
        card.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        // Neumorphism 카드의 그림자는 카드 밖에 그려지므로 테두리로 자르지 않는다 (자르면 그림자가 사라진다).
        card.setClipToOutline(!NeuUi.on);
        return card;
    }

    // ---------------------------------------------------------------- Metro 피벗

    /** 이 화면의 틀 (Metro 피벗을 놓을 때 쓴다). */
    private SettingsFrame metroFrame;
    /** 화면을 다시 만들 때(테마 변경 등) 돌아갈 피벗 페이지. */
    private static final String STATE_PIVOT = "pivot_page";
    private int pivotStart;
    /** Metro 피벗의 섹션 이름·페이지·스크롤 틀 (피벗이 없으면 null). */
    private String[] pivotNames;
    private LinearLayout[] pivotPages;
    private ScrollView[] pivotScrolls;
    private Metro.Pivot sectionPivot;

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (sectionPivot != null) out.putInt(STATE_PIVOT, sectionPivot.index());
        if (recreatingAsReturn) out.putBoolean(STATE_RETURN, true);
    }

    /** 다른 화면에서 돌아와 다시 만드는 중 (새 화면은 돌아온 화면의 턴스타일로 들어온다). */
    private boolean recreatingAsReturn;
    private static final String STATE_RETURN = "metro_return";

    /**
     * 새 설정(화면 모드·강조 색·디자인 모드 등)으로 화면을 다시 만든다. 다시 만들기 전에 창을 새 바탕색으로 칠하고 내용을 숨겨, 옛 색의
     * 화면이 한 프레임 보였다가 바뀌는 깜빡임을 없앤다.
     *
     * @param returning 다른 화면에서 돌아와 다시 만드는지 (Metro: 새 화면이 돌아온 화면처럼 들어온다)
     */
    private void recreateQuietly(boolean returning) {
        SettingsFrame.prepareRecreate(this, AppTheme.of(this));
        recreatingAsReturn = returning;
        recreate();
    }

    /**
     * Metro UI의 짧은 메뉴 이름 (피벗이 없는 화면의 큰 제목, 피벗 화면의 작은 제목). 메인 화면의 메뉴 이름은 그대로 둔다.
     * 짧은 이름이 따로 없는 화면은 null.
     */
    static String shortTitle(String id) {
        switch (id) {
            case LANGUAGES: return L.t("언어", "languages");
            case KEYBOARD: return L.t("사용자화", "customize");
            case "theme": return L.t("테마", "theme");
            case "feedback": return L.t("소리 & 진동", "sound");
            case "words": return L.t("추천", "suggestions");
            case "clipemoji": return L.t("클립보드", "clipboard");
            case SECTION_TRANSLATE: return L.t("번역", "translation");
            case "onehand": return L.t("한 손 모드", "one-handed mode");
            case "backup": return L.t("백업 및 복원", "backup & restore");
            case GLIDE: return L.t("그어 쓰기", "glide typing");
            case "lab": return L.t("실험실", "labs");
            case "app": return L.t("정보", "about");
            default: return null;
        }
    }

    /**
     * Metro UI: 메뉴 안의 섹션들을 Windows Phone 피벗의 페이지로 나눈다 (공식 지침: 피벗은 한 영역 안의 관련된 보기들을 오가는 데 쓴다).
     * 만든 목록을 섹션 소제목마다 끊어 페이지로 옮기고, 소제목은 피벗 머리글의 이름이 된다. 첫 소제목 앞의 내용은 첫 페이지 위에 둔다.
     * 섹션이 하나뿐이면 피벗 없이 소제목만 뺀다 (화면 제목으로 충분하다). 키보드 사용자화는 아래 미리보기·편집 창과 얽혀 있어 그대로 두고,
     * 메뉴가 아닌 하위 화면(학습한 단어 등)은 목록을 다시 만들므로 그대로 둔다.
     */
    private void installSectionPivot(String id) {
        if (!Metro.on || id == null || KEYBOARD.equals(id)) return;
        // 메뉴 화면만 (학습한 단어처럼 검색할 때마다 목록을 다시 만드는 하위 화면은 그대로 둔다).
        boolean menu = "app".equals(id);
        for (String[] sec : sections()) if (sec[0].equals(id)) menu = true;
        if (!menu) return;
        // 목록을 섹션 조각으로 나눈다: {이름(소제목 글자), 소제목, 그 아래 뷰들}. 첫 소제목 앞의 내용은 lead.
        java.util.List<View> lead = new java.util.ArrayList<>();
        java.util.List<Object[]> segs = new java.util.ArrayList<>();
        java.util.List<View> cur = lead;
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            if (SettingsWidgets.isSectionHeader(v)) {
                cur = new java.util.ArrayList<>();
                segs.add(new Object[]{String.valueOf(((TextView) v).getText()), v, cur});
            } else {
                cur.add(v);
            }
        }
        if (segs.isEmpty()) return;
        list.removeAllViews();
        // 계획대로 섹션을 페이지로 묶는다 (계획이 없으면 섹션마다 한 페이지). 계획에 없는 섹션은 끝에 제 페이지로, 뺄 섹션은 버린다.
        java.util.List<String> titles = new java.util.ArrayList<>();
        java.util.List<java.util.List<Object[]>> groups = new java.util.ArrayList<>();
        java.util.Set<Object[]> used = new java.util.HashSet<>();
        // 첫 소제목 앞의 내용(lead)에 제 페이지를 줄 메뉴: 그 이름으로 맨 앞 페이지를 따로 만든다 (아니면 lead는 첫 섹션 페이지 위에 붙는다).
        String leadTitle = pivotLeadTitle(id);
        if (leadTitle != null && !lead.isEmpty()) {
            titles.add(Metro.lower(leadTitle));
            groups.add(new java.util.ArrayList<>());
        }
        String[][] plan = pivotPlan(id);
        if (plan != null) {
            for (String[] row : plan) {
                java.util.List<Object[]> g = new java.util.ArrayList<>();
                for (int k = 1; k < row.length; k++) {
                    for (Object[] seg : segs) {
                        if (!used.contains(seg) && seg[0].equals(Metro.lower(row[k]))) {
                            g.add(seg);
                            used.add(seg);
                        }
                    }
                }
                if (!g.isEmpty()) {
                    titles.add(Metro.lower(row[0]));
                    groups.add(g);
                }
            }
        }
        java.util.List<String> dropped = new java.util.ArrayList<>();
        for (String d : pivotDropped(id)) dropped.add(Metro.lower(d));
        for (Object[] seg : segs) {
            if (used.contains(seg) || dropped.contains((String) seg[0])) continue;
            titles.add((String) seg[0]);
            java.util.List<Object[]> g = new java.util.ArrayList<>();
            g.add(seg);
            groups.add(g);
        }
        int n = groups.size();
        if (n <= 1) {
            // 페이지가 하나뿐이면 피벗 없이 한 목록으로 (화면 제목으로 충분하다).
            fillPivotPage(list, lead, n == 0 ? new java.util.ArrayList<>() : groups.get(0), n == 0 ? "" : titles.get(0));
            return;
        }
        pivotNames = titles.toArray(new String[0]);
        pivotPages = new LinearLayout[n];
        pivotScrolls = new ScrollView[n];
        android.widget.FrameLayout pager = new android.widget.FrameLayout(this);
        int pad = Metro.pagePad(this, 16);
        for (int i = 0; i < n; i++) {
            LinearLayout p = new LinearLayout(this);
            p.setOrientation(LinearLayout.VERTICAL);
            p.setPadding(pad, 0, pad, Ui.dp(this, 32));
            ScrollView sv = new ScrollView(this);
            Metro.scrollIndicator(sv);
            sv.setFillViewport(true);
            sv.setId(0x5E771001 + i);   // 화면을 다시 만들 때 페이지마다 스크롤 위치를 복원한다
            sv.addView(p);
            pager.addView(sv, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            pivotPages[i] = p;
            pivotScrolls[i] = sv;
            fillPivotPage(p, i == 0 ? lead : java.util.Collections.emptyList(), groups.get(i), titles.get(i));
        }
        middle.removeView(scrollView);
        middle.addView(pager, 0, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        int start = Math.max(0, Math.min(n - 1, pivotStart));
        list = pivotPages[start];
        scrollView = pivotScrolls[start];
        sectionPivot = metroFrame.installPivot(sectionTitle(id), pivotNames, pivotScrolls, start, new Metro.Pivot.Host() {
            @Override
            public boolean canPivot() {
                return !panelOpen() && !isFinishing() && !isDestroyed();
            }

            @Override
            public boolean usesHorizontalDrag(View v) {
                return v instanceof com.alternative_studios.newswipe.ui.ExpressiveSlider || v instanceof KeyboardPreview
                        || v instanceof OneHandPreview;
            }

            @Override
            public void onSelected(int index) {
                list = pivotPages[index];
                scrollView = pivotScrolls[index];
            }
        });
    }

    /**
     * 피벗 페이지 하나를 채운다: lead(첫 소제목 앞의 내용), 그리고 묶은 섹션들의 내용. 여러 섹션을 한 페이지에 묶었을 때 섹션 소제목은
     * 페이지 이름과 같거나 바로 아래 첫 설정과 이름이 같으면 빼고, 아니면 묶음 머리글로 남긴다.
     */
    private void fillPivotPage(LinearLayout page, java.util.List<View> lead, java.util.List<Object[]> group, String title) {
        for (View v : lead) page.addView(v);
        for (Object[] seg : group) {
            @SuppressWarnings("unchecked")
            java.util.List<View> views = (java.util.List<View>) seg[2];
            if (group.size() > 1 && !seg[0].equals(title) && !startsWithLabel(views, (String) seg[0])) {
                // 바로 아래 첫 설정이 같은 이름이면 소제목은 되풀이일 뿐이라 뺀다. 아니면(안내·버튼뿐인 '한국어 사전' 등)
                // 묶음 머리글(PhoneTextGroupHeaderStyle)로 남겨 그 아래가 무엇인지 알린다.
                page.addView((View) seg[1]);
            }
            for (View v : views) page.addView(v);
        }
        // 맨 위의 뷰는 머리글과 조금만 띄운다 (소제목 아래 카드는 위 여백이 0, 소제목은 위로 크게 띄워 두었다).
        if (page.getChildCount() > 0) {
            View first = page.getChildAt(0);
            if (SettingsWidgets.isSectionHeader(first)) {
                first.setPadding(first.getPaddingLeft(), Ui.dp(this, 4), first.getPaddingRight(), first.getPaddingBottom());
            } else if (first.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                ((LinearLayout.LayoutParams) first.getLayoutParams()).topMargin = Ui.dp(this, 4);
            }
        }
    }

    /** views에서 처음 만나는 글자가 name인지 (대소문자 무시): 소제목과 바로 아래 설정의 이름이 같은지. */
    private static boolean startsWithLabel(java.util.List<View> views, String name) {
        for (View v : views) {
            TextView t = firstLabel(v);
            if (t != null) return t.getText().toString().trim().equalsIgnoreCase(name.trim());
        }
        return false;
    }

    private static TextView firstLabel(View v) {
        if (v.getVisibility() == View.GONE || SettingsWidgets.isBadge(v)) return null;
        if (v instanceof TextView) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = firstLabel(g.getChildAt(i));
                if (t != null) return t;
            }
        }
        return null;
    }

    /**
     * Metro 피벗의 페이지 계획 {페이지 이름, 묶을 섹션 이름…} (차례대로). 피벗은 네 페이지 이하가 권장이라 섹션이 많은 메뉴는 묶는다.
     * null이면 섹션마다 한 페이지.
     */
    private static String[][] pivotPlan(String id) {
        switch (id) {
            case "theme":
                return new String[][]{
                        {L.t("모드", "Mode"), L.t("모드", "Mode")},   // 모드 고르기만
                        {L.t("색", "Colors"), L.t("라이트/다크 모드", "Light/dark mode"), L.t("강조 색", "Accent color"),
                                L.t("키 색", "Key colors")},
                };
            case "words":
                return new String[][]{
                        {L.t("추천 및 수정", "Suggestions & correction"), L.t("단어 추천", "Word suggestions"),
                                L.t("자동 수정", "Autocorrect"), L.t("한국어 사전", "Korean dictionary")},
                        {L.t("단어 학습", "Word learning"), L.t("입력한 단어 학습", "Learn typed words")},
                        {L.t("인식 범위", "Touch areas"), L.t("적응형 인식 범위", "Adaptive touch areas")},
                        {L.t("단축어", "Text shortcuts"), L.t("단축어", "Text shortcuts")},
                        {L.t("자동 완성", "Autofill"), L.t("자동 완성", "Autofill")},
                };
            case "app":
                return new String[][]{
                        {L.t("인터넷", "Internet"), L.t("인터넷 연결 권한", "Internet access")},
                };
            case "lab":
                return new String[][]{
                        {L.t("밀기 방향 판정", "Swipe direction"), L.t("밀기 방향 판정", "Swipe direction")},
                        {L.t("한자 변환", "Hanja"), L.t("한자 변환", "Hanja conversion")},
                        {L.t("추가 언어", "Languages"), L.t("추가 언어 입력", "Additional languages")},
                        {L.t("외장 키보드", "Physical keyboard"), L.t("외장 키보드", "Physical keyboard")},
                };
            default:
                return null;
        }
    }

    /** Metro 피벗에서 첫 소제목 앞의 내용에 따로 줄 맨 앞 페이지의 이름 (없으면 null: 첫 섹션 페이지에 붙인다). */
    private static String pivotLeadTitle(String id) {
        if ("app".equals(id)) return L.t("정보", "About");   // 앱 이름·버전과 업데이트 확인 등의 버튼
        return null;
    }

    /** Metro 피벗에서 뺄 섹션 (안내문뿐인 섹션). */
    private static String[] pivotDropped(String id) {
        if ("words".equals(id)) return new String[]{L.t("개인 정보", "Privacy")};
        return new String[0];
    }

    /**
     * 피벗 화면에서 label(항목 이름 또는 섹션 이름)이 있는 페이지로 옮긴다. 옮겼거나 이미 그 페이지면 그 페이지의 스크롤 틀,
     * 피벗이 없거나 못 찾으면 null.
     */
    private ScrollView pivotTo(String label) {
        if (sectionPivot == null) return null;
        for (int i = 0; i < pivotNames.length; i++) {
            if (pivotNames[i].equalsIgnoreCase(label) || Metro.lower(pivotNames[i]).equals(Metro.lower(label))) {
                sectionPivot.select(i);
                return pivotScrolls[i];
            }
        }
        for (int i = 0; i < pivotPages.length; i++) {
            if (findLabel(pivotPages[i], label, false) != null) {
                sectionPivot.select(i);
                return pivotScrolls[i];
            }
        }
        return null;
    }

    /** Metro UI: 이 앱의 다른 화면을 열 때는 지금 화면이 턴스타일로 돌아 나간 뒤에 연다. */
    @Override
    public void startActivity(Intent intent, Bundle options) {
        if (Metro.on && SettingsFrame.metroForward(this, intent, () -> super.startActivity(intent, options))) return;
        super.startActivity(intent, options);
    }

    private void openSection(String id) {
        if (LANGUAGES.equals(id)) {
            startActivity(LanguageOrderEditorActivity.intent(this));
            return;
        }
        startActivity(new Intent(this, SettingsActivity.class).putExtra(EXTRA_SECTION, id));
    }

    // ---------------------------------------------------------------- 설정 검색

    private LinearLayout mainWrap, searchResults;

    /**
     * 설정 검색에서 항목 이름만으로는 못 찾는 말(줄임말·영어·같은 뜻의 다른 말)을 더해 주는 보조 사전:
     * {화면 id, 항목 이름, 같이 찾을 낱말}. 항목 목록 자체는 설정 화면을 실제로 만들어 모으므로 여기 없는 항목도 검색된다.
     * 이름이 바뀌어 맞는 항목이 없어진 줄은 그냥 무시된다 (검색이 깨지지 않고, 그 낱말로만 못 찾게 된다).
     */
    private static String[][] searchSynonyms() {
        return new String[][]{
            {KEYBOARD, L.t("글자 키 높이", "Letter key height"), L.t("키보드 높이 키 높이 크기", "keyboard height key height size")},
            {KEYBOARD, L.t("키 글자 크기", "Key text size"), L.t("폰트 글씨 크기", "font text size")},
            {KEYBOARD, L.t("키 곡률", "Key corner radius"), L.t("둥글기 모서리 라운드", "round rounded corners")},
            {KEYBOARD, L.t("그림자 세기", "Shadow strength"), L.t("그림자", "shadow")},
            {KEYBOARD, L.t("키 그림자", "Key shadow"), L.t("입체감", "depth 3d")},
            {KEYBOARD, L.t("숫자 줄 높이", "Number row height"), L.t("숫자 행 크기", "number row size")},
            {KEYBOARD, L.t("기능키 높이", "Function key height"), L.t("맨 아래 줄 스페이스바 줄 높이 크기", "bottom row space bar row height size")},
            {KEYBOARD, L.t("키 누름 미리보기", "Key press popup"), L.t("말풍선 팝업 확대", "popup bubble enlarge preview")},
            {KEYBOARD, L.t("길게 누르기 힌트 표시", "Show long-press hints"), L.t("글자 키 힌트 숨기기 없애기 보이기 길게 눌러 입력할 문자 롱프레스", "letter key hint hide show long press characters")},
            {KEYBOARD, L.t("밀기 힌트 표시", "Show swipe hints"), L.t("글자 키 힌트 스와이프 밀어서 입력할 문자 상하좌우 위 아래 왼쪽 오른쪽 쌍자음 겹받침 이중모음",
                    "letter key hint swipe characters up down left right flick")},
            {KEYBOARD, L.t("글자 키 색과 같게", "Same color as key text"), L.t("길게 누르기 힌트 밀기 힌트 두벌식 자모 힌트 색 진하게 글자 색", "long press hint swipe hint dubeolsik hint color darker text color")},
            {KEYBOARD, L.t("더 크게", "Larger"), L.t("길게 누르기 힌트 밀기 힌트 두벌식 자모 힌트 크기 크게 키우기", "long press hint swipe hint dubeolsik hint size bigger larger")},
            {KEYBOARD, L.t("힌트 위치", "Hint position"), L.t("길게 누르기 힌트 자리 왼쪽 위 오른쪽 위 가운데 아래 중간 꼭짓점", "long press hint position top left top right center bottom middle corner")},
            {KEYBOARD, L.t("숫자 키 힌트 없애기", "Hide number key hints"), L.t("힌트 숨기기", "hint hide")},
            {KEYBOARD, L.t("스페이스바에 언어 이름 보이기", "Show language name on space bar"), L.t("스페이스 띄어쓰기 언어 표시 한국어 영어 일본어 중국어", "space label language korean english japanese chinese")},
            {KEYBOARD, L.t("왼쪽 여백", "Left padding"), L.t("패딩 간격", "padding margin spacing")},
            {KEYBOARD, L.t("오른쪽 여백", "Right padding"), L.t("패딩 간격", "padding margin spacing")},
            {KEYBOARD, L.t("위쪽 여백", "Top padding"), L.t("패딩 간격", "padding margin spacing")},
            {KEYBOARD, L.t("아래쪽 여백", "Bottom padding"), L.t("패딩 간격", "padding margin spacing")},
            {KEYBOARD, L.t("키 사이 좌우 간격", "Horizontal key gap"), L.t("키 간격 갭", "key gap spacing")},
            {KEYBOARD, L.t("키 사이 상하 간격", "Vertical key gap"), L.t("키 간격 갭", "key gap spacing")},
            {"clipemoji", L.t("이모지 크기", "Emoji size"), L.t("이모티콘 크기 글자 키우기 크게 이모지 창", "emoji size bigger large emoji panel")},
            {KEYBOARD, L.t("상세 배열", "Advanced layout"), L.t("자·모음 균형 배열 분리 키보드 스플릿 split 자음 모음 반반 균형 한글 자판 배열 두벌식 단모음 쿼티 qwerty 레이아웃", "balanced consonant vowel layout split keyboard halves korean layout dubeolsik danmoeum qwerty")},
            {KEYBOARD, L.t("숫자 줄 표시", "Show number row"), L.t("숫자 줄 1234567890 숫자열", "number row 1234567890 digits")},
            {KEYBOARD, L.t("기능키 사용자화", "Customize function keys"), L.t("맨 아래 줄 하단 키 쉼표 지구본 온점 엔터 언어 전환 키 기호 자판 이모지 키", "bottom row keys comma globe period enter language switch symbol keyboard emoji key")},
            {KEYBOARD, L.t("격자 정렬", "Grid alignment"), L.t("그리드 정렬 칸", "grid align columns")},
            // 모드·라이트/다크 모드·강조 색은 소제목뿐이라 검색 목록에 없다: 테마 화면 자체로 찾게 한다.
            {"theme", L.t("테마", "Theme"), L.t("다크 라이트 어두운 밝은 야간 화면 모드 라이트/다크 모드 색상 컬러 포인트 강조 색 디자인 모드 뉴모피즘 Neumorphism 메트로 Metro 윈도우 폰 윈도우폰 타일 루미아 낫싱 Nothing 점 행렬 도트 모노크롬 단색",
                    "dark light night mode theme color accent design mode neumorphism metro windows phone wp7 wp8 tiles lumia nothing dot matrix monochrome")},
            {"theme", L.t("색 정렬", "Color alignment"), L.t("키 색", "Key colors")},
            {MY_THEMES, L.t("내 테마", "My themes"), L.t("사용자 테마 테마 갤러리 다른 사람 테마 받기 올리기 커스텀 테마 만들기 꾸미기 테마 편집 키 모양 테두리 외곽선 키 배경 투명 반투명 글자만 모서리 곡률 그림자 굵은 글자 색 고르기 컬러 피커 테마 가져오기 내보내기 공유 테마 코드",
                    "custom theme create design edit key shape border outline key background transparent text only corner radius shadow bold color picker import export share theme code")},
            {KEYBOARD, L.t("문자 길게 누르기 시간", "Character long-press delay"), L.t("롱프레스 길게 누르기 시간 지연 특수문자 반복 입력 연타 연속 입력", "long press delay time special characters repeat")},
            {KEYBOARD, L.t("기능키 길게 누르기 시간", "Function key long-press delay"), L.t("롱프레스 시간 길게 눌러 지우기 이모지 입력기 선택", "long press delay hold delete emoji keyboard picker")},
            {KEYBOARD, L.t("쌍자음 인식 시간", "Double consonant tap window"), L.t("연속 탭 연속 누르기 된소리 ㄲ ㅆ 시간", "double tap repeat ㄲ ㅆ time")},
            {KEYBOARD, L.t("쌍자음 입력", "Double consonant input"), L.t("된소리 ㄲ ㅆ ㅃ 자음 연속 탭 연속 누르기 두 번 아래로 밀기 길게 누르기", "double consonants ㄲ ㅆ ㅃ double tap swipe down long press")},
            {KEYBOARD, L.t("이중모음 입력", "Y-vowel input"), L.t("ㅑ ㅛ ㅕ 모음 연속 탭 연속 누르기 두 번 아래로 밀기 길게 누르기", "ㅑ ㅛ ㅕ vowels double tap swipe down long press")},
            {KEYBOARD, L.t("영어 자동 대문자", "English auto-capitalize"), L.t("대소문자 자동 대문자 shift 첫 글자", "capital letters uppercase shift first letter sentence")},
            {KEYBOARD, L.t("두 번 눌러 마침표", "Double-tap for period"), L.t("점 온점 더블 스페이스바", "period dot double tap space")},
            {KEYBOARD, L.t("인식 범위 좁히기", "Shrink touch area"), L.t("지우기 백스페이스 시프트 Shift Fn 스페이스바 하단 기능키 엔터 기호 키 쉼표 온점 오타 오입력 터치 영역", "delete backspace shift Fn space bar bottom function keys enter symbol comma period typos mistaps touch area")},
            {KEYBOARD, L.t("미는 거리", "Swipe distance"), L.t("스와이프 거리 민감도 밀어서 쌍자음 겹받침 이중모음 ㄲ ㅆ ㅘ 쉼표 글자 입력", "swipe distance sensitivity double consonants final clusters ㄲ ㅆ ㅘ comma characters")},
            {KEYBOARD, L.t("기능키 미는 거리", "Function key swipe distance"), L.t("스와이프 기능 스페이스바 커서 이동 언어 전환 단어 삭제 이모지 도구 막대 밀기 복사 붙여넣기", "swipe actions space bar cursor language switch delete word emoji toolbar copy paste")},
            {KEYBOARD, KeyboardSwipeCards.title(0), L.t("키보드 밀기 자판 스와이프 기능 트랙패드 커서 자유 이동 문자 키", "keyboard swipe actions gestures trackpad free cursor letter keys")},
            {KEYBOARD, KeyboardSwipeCards.title(1), L.t("키보드 밀기 자판 스와이프 기능 실행 취소 다시 실행 undo redo", "keyboard swipe actions gestures undo redo")},
            {KEYBOARD, L.t("커서 이동 속도 좌우", "Cursor speed (horizontal)"), L.t("스페이스바 커서 키 트랙패드", "space bar cursor key trackpad")},
            {KEYBOARD, L.t("입력 언어", "Input languages"), L.t("지구본 언어 차례 순서 바꾸기 한국어 영어 일본어 중국어", "globe language order switch korean english japanese chinese")},
            {LANGUAGES, L.t("입력 언어", "Input languages"), L.t("지구본 언어 차례 순서 바꾸기 한국어 영어 일본어 중국어 자판 끄기 켜기", "globe language order switch korean english japanese chinese keyboard on off")},
            {LANGUAGES, L.t("앱 언어", "App language"), L.t("인터페이스 언어 화면 언어 표시 언어 한국어 영어 English 시스템", "interface language display language ui korean english system")},
            {"words", L.t("위로 밀어서 추천 단어 입력", "Swipe up to pick suggestions"), L.t("추천 단어 스와이프 고르기 자판 글자 키 스페이스바 위로", "suggestions swipe pick keyboard letter keys space bar up")},
            {"words", L.t("도구 막대 전체를 쓰기", "Use full toolbar"), L.t("추천 툴바 전체", "suggestions toolbar full width")},
            {"words", L.t("추천 단어 뒤에 공백 포함", "Add space after suggestions"), L.t("띄어쓰기 스페이스", "space after word")},
            {"words", L.t("단어 추천", "Word suggestions"), L.t("자동 완성 예측 추천", "autocomplete prediction suggestions")},
            {"clipemoji", L.t("이모지 추천", "Emoji suggestions"), L.t("이모티콘 추천", "emoji suggestions")},
            {"words", L.t("단축어 사용자화", "Customize text shortcuts"), L.t("줄임말 약어 텍스트 확장", "abbreviations text expansion snippets")},
            {"words", L.t("단축어 사용", "Use text shortcuts"), L.t("줄임말 약어 텍스트 확장", "abbreviations text expansion snippets")},
            {"words", L.t("자동 수정", "Autocorrect"), L.t("오타 교정 자동 고침", "typos correction spelling")},
            {"words", L.t("입력한 단어 학습", "Learn typed words"), L.t("사용자 사전 개인화", "personal dictionary personalization")},
            {"words", L.t("단어를 지울 때 확인", "Confirm before deleting words"), L.t("삭제 확인 학습한 단어", "delete confirm learned words")},
            {"words", L.t("학습한 단어 보기", "View learned words"), L.t("사용자 사전 목록", "personal dictionary list")},
            {"words", L.t("학습하지 않는 단어 보기", "View blocked words"), L.t("학습 제외 차단 지운 단어 다시 학습", "blocked excluded deleted words learn again")},
            {"words", L.t("학습한 단어 모두 지우기", "Delete all learned words"), L.t("사용자 사전 초기화 삭제", "personal dictionary reset clear")},
            {"words", L.t("적응형 인식 범위", "Adaptive touch areas"), L.t("오타 터치 학습 누르는 자리 키 영역 확장 히트 타깃 밀기 방향 미는 거리", "typos touch learning tap position key area hit target swipe direction distance")},
            {"words", L.t("학습된 인식 범위 지우기", "Clear learned touch areas"), L.t("적응형 인식 범위 초기화 삭제", "adaptive touch areas reset clear")},
            {"words", L.t("자동 완성 제안", "Autofill suggestions"), L.t("오토필 Autofill Google 삼성패스 비밀번호 아이디 계정 칩 인증번호", "autofill google samsung pass passwords username account chips codes")},
            {"feedback", L.t("키 진동", "Key vibration"), L.t("햅틱 진동 켜기 끄기 진동 없음 틱 클릭 묵직한 클릭 시스템 기본 사용자 설정 진동 방식", "haptics vibration on off none tick click heavy click system default custom type")},
            {"feedback", L.t("반복 입력·연속 지우기 진동", "Repeat and hold-delete vibration"), L.t("햅틱 길게 눌러 반복 연속 지우기 틱 클릭", "haptics hold repeat continuous delete tick click")},
            {"feedback", L.t("진동 세기", "Vibration strength"), L.t("햅틱 세기 사용자 설정 primitive 틱 클릭", "haptics strength custom primitive tick click")},
            {"feedback", L.t("진동 길이", "Vibration length"), L.t("햅틱 ms 밀리초 진동 시간", "haptics ms milliseconds vibration duration")},
            {"feedback", L.t("진동 강도", "Vibration strength"), L.t("햅틱 세기 진폭", "haptics strength amplitude")},
            {"feedback", L.t("키 종류별로 다르게", "Different for each key type"), L.t("진동 지우기 스페이스 엔터 Shift 기호 언어 전환 도구 막대 키 햅틱", "vibration delete space enter shift symbols language switch toolbar keys haptics")},
            {"feedback", L.t("밀기·길게 누르기 진동", "Swipe and long-press vibration"), L.t("햅틱 스와이프 롱프레스 틱 클릭", "haptics swipe long press tick click")},
            {"feedback", L.t("키 소리", "Key sound"), L.t("클릭음 사운드 소리 켜기 종류 없음 모드 따라가기 NewSwipe Metro 윈도우 폰 Neumorphism 뉴모피즘 Nothing 낫싱",
                    "click sound audio on type none follow mode NewSwipe Metro Windows Phone Neumorphism Nothing")},
            {"feedback", L.t("소리 크기", "Sound volume"), L.t("볼륨 클릭음", "volume click sound")},
            {KEYBOARD, L.t("도구 막대 표시", "Show toolbar"), L.t("툴바 켜기 끄기", "toolbar on off")},
            {KEYBOARD, L.t("도구 막대 버튼 사용자화", "Customize toolbar buttons"), L.t("툴바 버튼 순서 음성 입력 마이크 클립보드 이모지 실행 취소 텍스트 편집 커서 선택", "toolbar buttons order voice input microphone clipboard emoji undo text editing cursor select")},
            {KEYBOARD, L.t("자판 아래에 두기", "Place below keyboard"), L.t("툴바 위치 아래 위", "toolbar position bottom top")},
            {KEYBOARD, L.t("도구 막대 높이", "Toolbar height"), L.t("툴바 높이 크기", "toolbar height size")},
            {KEYBOARD, L.t("도구 버튼 크기", "Toolbar button size"), L.t("툴바 아이콘 크기", "toolbar icon size")},
            {"clipemoji", L.t("이미지 저장", "Save images"), L.t("클립보드 사진", "clipboard photos pictures")},
            {"clipemoji", L.t("클립보드 기록 저장", "Save clipboard history"), L.t("복사 기록 히스토리", "copy history")},
            {"clipemoji", L.t("클립보드 고급 설정", "Advanced clipboard settings"), L.t("클립보드 항목 최대 개수 이미지 최대 개수 삭제 시간 고정 항목 개수", "clipboard maximum items images delete time pinned count limit")},
            {"clipemoji", L.t("방금 복사한 내용 붙여넣기", "Paste recently copied content"), L.t("클립보드 칩 도구 막대 이미지", "clipboard chip toolbar image")},
            {"clipemoji", L.t("고정 항목 분리", "Separate pinned items"), L.t("클립보드 고정 핀 페이지 따로", "clipboard pinned pin page separate")},
            {"clipemoji", L.t("선택하면 편집 버튼 보이기", "Show edit buttons on selection"), L.t("잘라내기 복사 붙여넣기 전체 선택 편집 칩", "cut copy paste select all edit chips")},
            {"clipemoji", L.t("지운 내용 되돌리기", "Undo deleted text"), L.t("되돌리기 칩 실행 취소 삭제 복구 도구 막대", "undo chip restore deleted toolbar")},
            {"clipemoji", L.t("클립보드 기록 모두 지우기", "Delete all clipboard history"), L.t("복사 기록 삭제", "copy history delete clear")},
            {"onehand", L.t("자판 폭", "Keyboard width"), L.t("한 손 모드 너비 가로 세로", "one-handed mode width landscape portrait")},
            {"onehand", L.t("키 높이", "Key height"), L.t("한 손 모드 높이", "one-handed mode height")},
            {"onehand", L.t("아래쪽 여백", "Bottom padding"), L.t("한 손 모드 세로 위치 올리기 띄우기", "one-handed mode vertical position raise lift")},
            {"lab", L.t("한자 변환", "Hanja conversion"), L.t("한자 입력 한자 팩 받기 설치하기 한자 버튼 뜻 음 漢字 hanja", "hanja chinese characters korean convert hanja pack get install button")},
            {"lab", L.t("추가 언어 입력", "Additional languages"), L.t("일본어 중국어 외국어 자판 언어 팩 받기 설치하기 사전 팩 japanese chinese", "japanese chinese foreign language keyboard language pack get install dictionary pack")},
            {"lab", L.t("일본어 자판", "Japanese keyboard"), L.t("일본어 히라가나 가타카나 한자 변환 플릭 로마자 언어 팩 japanese", "japanese hiragana katakana kanji conversion flick romaji language pack")},
            {"lab", L.t("반각 공백 쓰기", "Use half-width spaces"), L.t("일본어 스페이스 전각 공백 반각 공백 띄어쓰기", "japanese space full-width half-width spacing")},
            {"lab", L.t("중국어 자판", "Chinese keyboard"), L.t("중국어 병음 한자 간체 언어 팩 chinese pinyin", "chinese pinyin hanzi simplified language pack")},
            {KEYBOARD, L.t("기호 자판 대신 숫자 패드 사용", "Use number pad instead of symbols"), L.t("숫자 패드 넘버 패드 3×4 숫자 자판 기호 키 ?123 계산기 전화", "number pad numpad 3x4 digits symbol key ?123 calculator phone")},
            {GLIDE, L.t("그어 쓰기", "Glide typing"), L.t("글라이드 스와이프 타이핑 긋기 연속 입력 단어 그리기", "glide swipe typing gesture typing shape writing")},
            {GLIDE, L.t("긋기 민감도", "Glide sensitivity"), L.t("그어 쓰기 긋기로 볼 거리 밀어서 입력 구분", "glide typing start distance swipe letters")},
            {GLIDE, L.t("사용할 자판", "Keyboards to use"), L.t("그어 쓰기 한글 영어 둘 다 자판 고르기", "glide typing korean english both keyboard choose")},
            {GLIDE, L.t("그은 자취 보이기", "Show glide trail"), L.t("그어 쓰기 자취 선 강조 색", "glide typing trail path line accent color")},
            {GLIDE, L.t("단어 뒤에 띄어쓰기", "Space after word"), L.t("그어 쓰기 공백 조사 붙여 쓰기 자동 띄어쓰기", "glide typing space after word auto space")},
            {GLIDE, L.t("단어 단위로 지우기", "Delete whole word"), L.t("그어 쓰기 지우기 백스페이스 단어 삭제", "glide typing backspace delete word")},
            {"lab", L.t("아래로 밀기 엄격도", "Swipe-down strictness"), L.t("스와이프 방향 판정 민감도", "swipe direction detection sensitivity")},
            {"lab", L.t("위로 밀기 엄격도", "Swipe-up strictness"), L.t("스와이프 방향 판정 민감도", "swipe direction detection sensitivity")},
            {KEYBOARD, L.t("폴더블 내부 화면 판정 기준", "Inner screen threshold"), L.t("대화면 폴더블 큰 화면 태블릿 dp 짧은 쪽 폭", "large screen foldable big screen tablet dp shortest width")},
            {KEYBOARD, L.t("폴더블 내부 화면 별도 키보드", "Separate inner screen keyboard"), L.t("대화면 레이아웃 폴더블 큰 화면 태블릿", "large screen layout foldable big screen tablet")},
            {"lab", L.t("한·영 전환 키 바꾸기", "Change Korean/English switch keys"), L.t("한영 한/영 전환 언어 전환 키 외장 키보드 블루투스 USB 물리 하드웨어", "han yeong korean english switch language key physical keyboard bluetooth usb hardware")},
            {"lab", L.t("한·영 키", "Han/Yeong key"), L.t("한영 한/영 전환 언어 전환 키 외장 키보드", "han yeong korean english switch language key physical keyboard")},
            {"lab", L.t("한·영 키 직접 지정", "Assign switch key"), L.t("한영 한/영 전환 키 바꾸기 외장 키보드", "han yeong korean english switch key change physical keyboard")},
            {"lab", L.t("언어 전환 알림", "Language switch notice"), L.t("한영 전환 외장 키보드", "korean english switch physical keyboard")},
            {"lab", L.t("도구 막대 보이기", "Keep toolbar visible"), L.t("외장 키보드 물리 키보드 블루투스 연결 툴바 클립보드 이모지", "physical keyboard hardware bluetooth connected toolbar clipboard emoji")},
            {"app", L.t("개인정보 처리방침", "Privacy policy"), L.t("프라이버시 privacy 정보", "privacy")},
            {"app", L.t("오픈소스 라이선스", "Open source licenses"), L.t("라이센스 license 정보", "license")},
            {"app", L.t("소스 코드", "Source code"), L.t("깃허브 github 정보", "github source")},
            {"app", L.t("문의", "Contact"), L.t("이슈 버그 제보 연락 정보", "issue bug report contact")},
            {"app", L.t("명예의 전당", "Hall of fame"), L.t("비공개 테스트 테스터 감사 정보", "closed test testers thanks")},
            {"app", L.t("런처에 앱 아이콘 표시", "Show app icon in launcher"), L.t("앱 아이콘 숨기기 홈 화면", "app icon hide home screen launcher")},
            {"backup", L.t("설정 가져오기", "Import settings"), L.t("복원 불러오기 import", "restore load import")},
            {"backup", L.t("설정 내보내기", "Export settings"), L.t("백업 저장 export", "backup save export")},
    };
    }

    /** 검색 화면에 마지막으로 들어온 검색어 (검색 목록이 준비되면 그 검색어로 다시 찾는다). */
    private String lastQuery = "";

    private void onSearchQuery(String raw) {
        if (mainWrap == null || searchResults == null) return;
        String query = raw == null ? "" : raw.trim();
        lastQuery = query;
        boolean on = !query.isEmpty();
        mainWrap.setVisibility(on ? View.GONE : View.VISIBLE);
        searchResults.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        searchResults.removeAllViews();
        ensureSearchIndex();
        if (searchEntries == null) {   // 설정 화면의 글자를 모으는 중이다 (처음 한 번만)
            searchResults.addView(searchNote(L.t("검색 목록을 준비하는 중입니다…", "Preparing search…")));
            return;
        }
        // 항목: {화면 id, 이름, 설명·같이 찾을 낱말, "m" = 설정 메뉴, (메뉴만) 보일 설명}. 메뉴는 상수에서, 나머지는 모아 둔 글자에서 온다.
        java.util.List<String[]> entries = new java.util.ArrayList<>();
        for (String[] sec : sections()) {
            String extra = synonyms().get(sec[0] + "\0" + sec[1]);   // 화면 자체에 붙인 같이 찾을 낱말
            entries.add(new String[]{sec[0], sec[1], extra == null ? sec[2] : sec[2] + " " + extra, "m", sec[2]});
        }
        entries.add(new String[]{appEntry()[0], appEntry()[1], appEntry()[2], "m", appEntry()[2]});
        for (String[] e : searchEntries) {
            String extra = synonyms().get(synonymScreen(e[0]) + "\0" + e[1]);
            entries.add(new String[]{e[0], e[1], extra == null ? e[2] : e[2] + " " + extra, ""});
        }
        java.util.List<String[]> hits = new java.util.ArrayList<>();   // 이름에서 찾은 것을 먼저
        java.util.List<String[]> weak = new java.util.ArrayList<>();
        for (String[] e : entries) {
            if (matchesAll(query, e[1])) hits.add(e);
            else if (matchesAll(query, e[1] + " " + e[2] + " " + sectionTitle(e[0]))) weak.add(e);
        }
        hits.addAll(weak);
        boolean unlocked = prefs.setupDone();
        int shown = 0;
        for (String[] e : hits) {
            if (shown >= 40) break;
            String section = e[0], title = e[1];
            boolean isMenu = "m".equals(e[3]);
            if (shown > 0) searchResults.addView(divider());
            View row = menuRow(menuIcon(section), title, isMenu ? e[4] : sectionTitle(section),
                    v -> openSection(section, isMenu ? null : title));
            if (!unlocked) {   // 시작하기를 마치기 전에는 설정 메뉴처럼 누를 수 없다
                dimContents(row, true);
                setEnabledDeep(row, false);
            }
            searchResults.addView(row);
            shown++;
        }
        if (shown == 0) searchResults.addView(searchNote(L.t("일치하는 설정이 없습니다", "No matching settings")));
    }

    /** 같이 찾을 낱말(searchSynonyms())을 찾을 때 쓰는 화면 id: 창을 가리키는 id는 그 창이 있는 화면. */
    private static String synonymScreen(String id) {
        if (id.startsWith(EDITOR_PART)) return KEYBOARD;
        return id;
    }

    private TextView searchNote(String text) {
        TextView none = new TextView(this);
        none.setText(text);
        none.setTextColor(hintColor);
        none.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        none.setGravity(Gravity.CENTER);
        none.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 24));
        return none;
    }

    private java.util.Map<String, String> synonymMap;

    private java.util.Map<String, String> synonyms() {
        if (synonymMap == null) {
            synonymMap = new java.util.HashMap<>();
            for (String[] r : searchSynonyms()) synonymMap.put(r[0] + "\0" + r[1], r[2]);
        }
        return synonymMap;
    }

    // ---- 검색 목록: 설정 화면을 실제로 만들어 항목 이름을 모은다
    //
    // 설정을 추가하거나 이름을 바꿔도 검색 목록을 따로 고칠 필요가 없다. 부담을 줄이려고
    //  - 검색창을 처음 열어 글자를 입력할 때만 모으고,
    //  - 화면마다 한 번씩 나눠서 (사이마다 화면이 반응하게) 만들고, 미리보기 자판처럼 무거운 부분은 건너뛰며,
    //  - 글자만 뽑고 뷰는 곧바로 버리고, 결과는 앱 버전별 파일에 저장해 다음부터는 파일만 읽는다.

    /** 모은 항목: {화면 id, 이름, 설명}. 아직 모으지 않았으면 null. */
    private java.util.List<String[]> searchEntries;
    private boolean harvestRunning;
    /** 화면을 검색용으로 만드는 중인지 (무거운 미리보기를 건너뛴다). */
    private boolean harvesting;
    private final android.os.Handler uiHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    /** 검색 목록에 넣을 화면 (개인정보 처리방침 같은 안내문과 학습한 단어는 뺀다). */
    private static final String[] HARVEST_IDS = {KEYBOARD, EDITOR_PARTS, "theme", MY_THEMES, "feedback", "words", GLIDE, "clipemoji", "onehand", "backup", "lab", "app"};

    private void ensureSearchIndex() {
        if (searchEntries != null || harvestRunning) return;
        java.util.List<String[]> cached = readSearchCache();
        if (cached != null) {
            searchEntries = cached;
            return;
        }
        harvestRunning = true;
        stepHarvest(new java.util.ArrayList<>(), 0);
    }

    private void stepHarvest(java.util.List<String[]> out, int index) {
        if (isFinishing() || isDestroyed()) {
            harvestRunning = false;
            return;
        }
        if (index >= HARVEST_IDS.length) {
            // 같은 화면의 같은 이름은 하나로 합친다.
            java.util.Map<String, String[]> unique = new java.util.LinkedHashMap<>();
            for (String[] e : out) unique.putIfAbsent(e[0] + "\0" + e[1], e);
            searchEntries = new java.util.ArrayList<>(unique.values());
            harvestRunning = false;
            writeSearchCache(searchEntries);
            if (!lastQuery.isEmpty()) onSearchQuery(lastQuery);
            return;
        }
        if (EDITOR_PARTS.equals(HARVEST_IDS[index])) harvestEditorParts(out);
        else harvestScreen(HARVEST_IDS[index], out);
        uiHandler.post(() -> stepHarvest(out, index + 1));
    }

    /** 검색 목록에 넣는 기능키 창 (영역 창은 모두 넣는다). 지금 자판에 없는 키는 건너뛴다. */
    private static final int[] HARVEST_KEYS = {com.alternative_studios.newswipe.keyboard.Key.SPACE,
            com.alternative_studios.newswipe.keyboard.Key.DELETE, com.alternative_studios.newswipe.keyboard.Key.ENTER,
            com.alternative_studios.newswipe.keyboard.Key.SHIFT, com.alternative_studios.newswipe.keyboard.Key.TO_SYMBOLS,
            com.alternative_studios.newswipe.keyboard.Key.LANGUAGE, com.alternative_studios.newswipe.keyboard.Key.EMOJI,
            com.alternative_studios.newswipe.keyboard.Key.EMOJI_KEY, com.alternative_studios.newswipe.keyboard.Key.FUNCTION,
            com.alternative_studios.newswipe.keyboard.Key.CLIPBOARD, com.alternative_studios.newswipe.keyboard.Key.CURSOR_PAD,
            com.alternative_studios.newswipe.keyboard.Key.VOICE, com.alternative_studios.newswipe.keyboard.Key.HANJA};
    /** 검색 목록에 넣는 글자 키 창: 따로 정할 것(입력할 글자)이 있는 쉼표·온점 자리. */
    private static final String[] HARVEST_CHAR_SLOTS = {",", "."};

    /**
     * 키보드 사용자화의 영역 창·키 창·도구 막대 버튼 창을 보이지 않는 곳에 만들어 항목 이름을 모은다
     * (목록에는 없는 설정들). 창마다 그 창 자체("… 설정")도 넣어, 창 이름으로 찾아 그 창을 바로 열 수 있게 한다.
     * 메인 화면처럼 키보드 사용자화가 아닌 화면에서도 모으므로, 창이 쓰는 칸(키 편집 칸·안내 칸)은 여기서 임시로 만든다.
     */
    private void harvestEditorParts(java.util.List<String[]> out) {
        LinearLayout savedList = list, savedNote = areaNoteBox, savedSplit = splitHolder, savedBalanced = balancedHolder;
        KeyEditPanel savedPanel = keyPanel;
        TextView savedSpaceNote = toolbarSpaceNote;
        ExpressiveSwitch savedClipSwitch = clipImagesSwitch;
        int savedTab = letterTab;
        KeyEditPanel.Host idle = new KeyEditPanel.Host() {
            @Override public com.alternative_studios.newswipe.keyboard.Key refreshNow() { return null; }
            @Override public void close() { }
            @Override public void onSizeChanged(String prefKey) { }
        };
        harvesting = true;
        try {
            areaNoteBox = new LinearLayout(this);
            areaNoteBox.setOrientation(LinearLayout.VERTICAL);
            keyPanel = new KeyEditPanel(this, prefs, idle);
            // 키보드 전체 설정 창 ("b:0:이름").
            String boardName = L.t("키보드 전체", "Whole keyboard");
            harvestPart(EDITOR_PART + "b:0:" + boardName, boardName + L.t(" 설정", " settings"), out, scratch -> buildBoard());
            for (int a = 0; a < KeyboardPreview.AREAS; a++) {
                final int area = a;
                if (a == KeyboardPreview.AREA_LETTERS) {
                    // 글자 키 창은 자판마다 항목이 달라 자판마다 모은다 ("t:자판:이름").
                    for (int t = 0; t < KeyboardPreview.tabNames().length; t++) {
                        letterTab = t;
                        String name = KeyboardPreview.areaName(a, t);
                        harvestPart(EDITOR_PART + "t:" + t + ":" + name, name + L.t(" 설정", " settings"), out, scratch -> buildArea(area));
                    }
                    letterTab = KeyboardPreview.TAB_KOREAN;
                    continue;
                }
                String name = KeyboardPreview.areaNames()[a];
                harvestPart(EDITOR_PART + "a:" + a + ":" + name, name + L.t(" 설정", " settings"), out, scratch -> {
                    if (area == KeyboardPreview.AREA_TOOLBAR) {   // 도구 막대 창은 위에 도구 막대 칸(KeyEditPanel)이 있다
                        keyPanel = new KeyEditPanel(this, prefs, idle);
                        keyPanel.show(KeyboardPreview.Selection.toolbar(), null);
                        scratch.addView(keyPanel.view());
                    }
                    buildArea(area);
                });
            }
            com.alternative_studios.newswipe.keyboard.KeyboardLayout l =
                    com.alternative_studios.newswipe.keyboard.KeyboardLayout.korean(prefs);
            for (int type : HARVEST_KEYS) {
                com.alternative_studios.newswipe.keyboard.Key k = firstKey(l, type);
                if (k == null) continue;
                harvestPanel(out, idle, KeyboardPreview.Selection.key(k, KeyboardPreview.TAB_KOREAN), k, "k:" + type);
            }
            for (String slot : HARVEST_CHAR_SLOTS) {
                com.alternative_studios.newswipe.keyboard.Key k = charKey(l, slot);
                if (k == null) continue;
                harvestPanel(out, idle, KeyboardPreview.Selection.key(k, KeyboardPreview.TAB_KOREAN), k, "c:" + slot);
            }
            for (String id : com.alternative_studios.newswipe.keyboard.ToolbarButtons.ALL) {
                if (!prefs.toolAvailable(id)) continue;   // 번역 버튼: 온라인 기능을 쓸 수 없으면 검색에도 없다
                harvestPanel(out, idle, KeyboardPreview.Selection.tool(id), null, "o:" + id);
            }
        } catch (RuntimeException ignored) {
            // 자판을 못 읽었어도 이미 모은 창은 쓴다.
        } finally {
            harvesting = false;
            list = savedList;
            areaNoteBox = savedNote;
            splitHolder = savedSplit;
            balancedHolder = savedBalanced;
            keyPanel = savedPanel;
            toolbarSpaceNote = savedSpaceNote;
            clipImagesSwitch = savedClipSwitch;
            letterTab = savedTab;
        }
        // 키 창의 '길게 누르면' 옆에 보이는 지금 방식·기능 이름(없음·이모지 열기 등)과 되돌리기 버튼은 설정 이름이 아니다.
        java.util.Set<String> values = new java.util.HashSet<>();
        for (String id : com.alternative_studios.newswipe.keyboard.SwipeAction.idsForLongPress()) {
            values.add(com.alternative_studios.newswipe.keyboard.SwipeAction.label(id));
        }
        values.addAll(java.util.Arrays.asList(KeyEditPanel.longPressModes()));
        values.add(L.t("기본값으로 되돌리기", "Reset to default"));
        values.addAll(java.util.Arrays.asList(inputModes()));   // 쌍자음·이중모음 입력 줄 옆의 지금 값
        values.add(inputModesText(prefs.consonantInputModes()));
        values.add(inputModesText(prefs.vowelInputModes()));
        values.add(detailName(Prefs.DETAIL_NONE));   // 상세 배열 줄 옆의 지금 값 (나머지는 설정 이름으로도 찾게 둔다)
        values.add(detailName(Prefs.DETAIL_FOLLOW));
        out.removeIf(e -> e[0].startsWith(EDITOR_PART) && values.contains(e[1]) && !e[1].endsWith(L.t(" 설정", " settings")));
    }

    /** 키·도구 막대 버튼 창 하나를 만들어 모은다. where는 화면 id의 종류와 값 ("k:키 종류", "c:글자 자리", "o:버튼 ID"). */
    private void harvestPanel(java.util.List<String[]> out, KeyEditPanel.Host host, KeyboardPreview.Selection sel,
                              com.alternative_studios.newswipe.keyboard.Key k, String where) {
        KeyEditPanel panel = new KeyEditPanel(this, prefs, host);
        try {
            panel.show(sel, k);
        } catch (RuntimeException e) {
            return;
        }
        String title = panel.title();
        if (title == null || title.isEmpty()) return;
        String sheetTitle = title + L.t(" 설정", " settings");
        for (String[] e : out) if (e[0].startsWith(EDITOR_PART) && e[1].equals(sheetTitle)) return;   // 같은 창 (예: 이모지 키 두 종류)
        harvestPart(EDITOR_PART + where + ":" + title, sheetTitle, out, scratch -> scratch.addView(panel.view()));
    }

    /**
     * 창 하나를 build로 빈 칸에 만들어 항목 이름을 모은다. 맨 앞에는 창 자체(창 머리글에 보이는 이름)를 넣는다.
     * 한 창을 못 만들어도 다른 창은 계속 모은다.
     */
    private void harvestPart(String id, String sheetTitle, java.util.List<String[]> out,
                             java.util.function.Consumer<LinearLayout> build) {
        LinearLayout scratch = new LinearLayout(this);
        scratch.setOrientation(LinearLayout.VERTICAL);
        LinearLayout saved = list;
        list = scratch;
        java.util.List<String[]> found = new java.util.ArrayList<>();
        try {
            build.accept(scratch);
            collectLabels(id, scratch, found, new View[1], new String[1][]);
        } catch (RuntimeException ignored) {
            // 만들다 만 창이라도 그때까지 모은 항목과 창 이름은 넣는다.
        } finally {
            list = saved;
            areaNoteBox.removeAllViews();
        }
        out.add(new String[]{id, sheetTitle, String.join(" ", names(found))});
        out.addAll(found);
    }

    /** 모은 항목들의 이름 (창 자체를 찾을 때 같이 견줄 낱말). 너무 길지 않게 앞쪽만. */
    private static java.util.List<String> names(java.util.List<String[]> found) {
        java.util.List<String> n = new java.util.ArrayList<>();
        for (String[] e : found) {
            if (n.size() >= 12) break;
            n.add(e[1]);
        }
        return n;
    }

    /** 자판에서 글자 자리가 slot인 첫 글자 키. */
    private static com.alternative_studios.newswipe.keyboard.Key charKey(
            com.alternative_studios.newswipe.keyboard.KeyboardLayout l, String slot) {
        if (l == null) return null;
        for (com.alternative_studios.newswipe.keyboard.KeyboardLayout.Row row : l.rows) {
            for (com.alternative_studios.newswipe.keyboard.Key k : row.keys) {
                if (k.type == com.alternative_studios.newswipe.keyboard.Key.CHAR && slot.equals(k.slot())) return k;
            }
        }
        return null;
    }

    private static com.alternative_studios.newswipe.keyboard.Key firstKey(
            com.alternative_studios.newswipe.keyboard.KeyboardLayout l, int type) {
        if (l == null) return null;
        for (com.alternative_studios.newswipe.keyboard.KeyboardLayout.Row row : l.rows) {
            for (com.alternative_studios.newswipe.keyboard.Key k : row.keys) if (k.type == type) return k;
        }
        return null;
    }

    /**
     * 검색 결과로 키보드 사용자화에 들어왔다: 그 영역·키·버튼의 창을 열고 항목을 찾아 깜빡인다.
     * label이 창 이름("… 설정")이면 창만 연다.
     */
    private void openEditorTarget(String target, String label) {
        if (isFinishing() || isDestroyed() || editorPreview == null) return;
        String[] parts = target.split(":", 4);
        if (parts.length < 4) return;
        KeyboardPreview.Selection sel;
        String kind = parts[1], arg = parts[2];
        if ("c".equals(kind) || "o".equals(kind)) {
            // 글자 키(쉼표·온점 자리)와 도구 막대 버튼은 한글 자판에서 고른다 (그 영역이 가운데로 온다).
            showEditorTab(KeyboardPreview.TAB_KOREAN);
            if ("c".equals(kind)) {
                com.alternative_studios.newswipe.keyboard.Key k = charKey(editorPreview.layout(), arg);
                if (k == null) return;
                sel = KeyboardPreview.Selection.key(k, KeyboardPreview.TAB_KOREAN);
            } else {
                if (!prefs.toolbar() || !prefs.toolShown(arg)) {   // 도구 막대나 그 버튼을 감춰 두면 도구 막대 창을 연다
                    sel = KeyboardPreview.Selection.area(KeyboardPreview.AREA_TOOLBAR);
                } else {
                    sel = KeyboardPreview.Selection.tool(arg);
                }
            }
        } else {
            int n;
            try {
                n = Integer.parseInt(arg);
            } catch (NumberFormatException e) {
                return;
            }
            if ("b".equals(kind)) {
                sel = KeyboardPreview.Selection.board();
            } else if ("a".equals(kind)) {
                sel = KeyboardPreview.Selection.area(n);
            } else if ("t".equals(kind)) {   // 글자 키 창: 그 자판으로 바꿔 연다 (탭 버튼도 맞춘다)
                if (n < 0 || n >= KeyboardPreview.tabNames().length) return;
                showEditorTab(n);
                sel = KeyboardPreview.Selection.area(KeyboardPreview.AREA_LETTERS);
            } else if ("k".equals(kind)) {
                showEditorTab(KeyboardPreview.TAB_KOREAN);
                com.alternative_studios.newswipe.keyboard.Key k = firstKey(editorPreview.layout(), n);
                if (k == null) return;
                sel = KeyboardPreview.Selection.key(k, KeyboardPreview.TAB_KOREAN);
            } else {
                // 예전의 '키보드 전체 설정' 창 등: 그 항목은 이제 목록에 있다.
                highlightItem(scrollView, label);
                return;
            }
        }
        onPreviewTap(sel, () -> {
            if (!panelOpen() || label.equals(parts[3]) || label.equals(parts[3] + L.t(" 설정", " settings"))) return;   // 창 자체를 찾았으면 창만 연다
            // 창이 올라온 뒤에 찾는다 (배치가 끝나야 위치를 안다).
            sheet.scroll().postDelayed(() -> highlightItem(sheet.scroll(), sheet.body(), label), 450);
        });
    }

    /** 미리보기의 자판을 tab으로 바꾼다 (위의 탭 버튼도 맞춘다). */
    private void showEditorTab(int tab) {
        if (editorPreview.tab() == tab) return;
        if (editorTabs != null && tab < editorTabs.getChildCount()) editorTabs.getChildAt(tab).performClick();
        if (editorPreview.tab() != tab) editorPreview.setTab(tab);
    }

    /** 화면 하나를 보이지 않는 곳에 만들어 항목 이름을 모으고 버린다. 진짜 화면이 쓰는 값은 건드리지 않게 되돌려 놓는다. */
    private void harvestScreen(String id, java.util.List<String[]> out) {
        LinearLayout savedList = list;
        ExpressiveSwitch savedClipSwitch = clipImagesSwitch;
        LinearLayout scratch = new LinearLayout(this);
        scratch.setOrientation(LinearLayout.VERTICAL);
        harvesting = true;
        list = scratch;
        try {
            buildScreen(id);
            collectLabels(id, scratch, out, new View[1], new String[1][]);
        } catch (RuntimeException ignored) {
            // 한 화면을 못 만들어도 나머지는 계속 모은다.
        } finally {
            harvesting = false;
            list = savedList;
            clipImagesSwitch = savedClipSwitch;
            scratch.removeAllViews();
        }
    }

    /**
     * 만들어 둔 화면의 글자를 위에서 아래로 훑는다. 크기와 색으로 구분한다:
     * 15~18sp = 항목 이름(스위치·슬라이더·버튼), 14sp 강조색 = 소제목(검색에 넣지 않는다), 그 항목 이름 바로 아래(같은 칸)의 작은 글자 = 설명.
     * 슬라이더 값(예: "12ms")이나 화면 아래 안내문은 모으지 않는다.
     */
    private void collectLabels(String id, View v, java.util.List<String[]> out, View[] lastParent, String[][] last) {
        if (SettingsWidgets.isBadge(v)) return;   // '세로만' 같은 표시는 항목 이름도 설명도 아니다
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            String text = t.getText().toString().trim();
            if (!text.isEmpty()) {
                float px = Metro.searchPx(t);   // Metro 모드에서 크기를 바꾼 글자는 원래 크기로 본다
                boolean label = px >= spPx(15) - 0.5f && px <= spPx(18) + 0.5f;
                boolean heading = !label && Math.abs(px - spPx(14)) < 0.5f && (t.getCurrentTextColor() == accentColor || SettingsWidgets.isSectionHeader(t));
                if (heading) {
                    // 섹션 이름(소제목)은 검색에 넣지 않는다. 그 아래 항목들이 각자 검색된다.
                    last[0] = null;
                    lastParent[0] = null;
                } else if (label || heading) {
                    last[0] = new String[]{id, singleLine(text), ""};
                    lastParent[0] = (View) t.getParent();
                    out.add(last[0]);
                } else if (last[0] != null && t.getParent() == lastParent[0] && !(text.length() <= 8 && hasDigit(text))) {
                    last[0][2] = (last[0][2].isEmpty() ? "" : last[0][2] + " ") + singleLine(text);
                }
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectLabels(id, g.getChildAt(i), out, lastParent, last);
        }
    }

    private float spPx(float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
    }

    private static boolean hasDigit(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isDigit(s.charAt(i))) return true;
        return false;
    }

    private static String singleLine(String s) {
        return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    // ---- 검색 목록 파일 (앱을 업데이트하거나 다시 설치하면 다시 모은다)

    private File searchCacheFile() {
        return new File(getFilesDir(), "settings_search.tsv");
    }

    private String searchCacheStamp() {
        try {
            // lastUpdateTime은 설치·업데이트·재설치 때마다 바뀌므로, 버전 번호를 올리지 않은
            // 빌드를 덮어 설치해도 예전 메뉴로 모은 목록을 쓰지 않는다.
            PackageInfo info =
                    getPackageManager().getPackageInfo(getPackageName(), 0);
            // 화면 언어가 바뀌면 이름도 바뀌므로 언어마다 따로 모은다.
            // 온라인 판에서 인터넷 연결을 켜고 끄면 팩 받기 버튼 이름이 바뀌므로 따로 모은다.
            return "v" + info.getLongVersionCode() + "-t" + info.lastUpdateTime + "-" + (L.ko() ? "ko" : "en")
                    + (Edition.online(prefs) != null ? "-net" : "");
        } catch (PackageManager.NameNotFoundException e) {
            return "v?";
        }
    }

    private java.util.List<String[]> readSearchCache() {
        File f = searchCacheFile();
        if (!f.isFile()) return null;
        try {
            java.util.List<String> lines = java.nio.file.Files.readAllLines(f.toPath(),
                    java.nio.charset.StandardCharsets.UTF_8);
            if (lines.isEmpty() || !lines.get(0).equals(searchCacheStamp())) return null;
            java.util.List<String[]> out = new java.util.ArrayList<>();
            for (int i = 1; i < lines.size(); i++) {
                String[] cols = lines.get(i).split("\t", -1);
                if (cols.length == 3) out.add(cols);
            }
            return out.isEmpty() ? null : out;
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    private void writeSearchCache(java.util.List<String[]> entries) {
        final String stamp = searchCacheStamp();
        final java.util.List<String[]> copy = new java.util.ArrayList<>(entries);
        final File f = searchCacheFile();
        new Thread(() -> {
            try {
                java.util.List<String> lines = new java.util.ArrayList<>();
                lines.add(stamp);
                for (String[] e : copy) lines.add(e[0] + "\t" + e[1] + "\t" + e[2]);
                java.nio.file.Files.write(f.toPath(), lines, java.nio.charset.StandardCharsets.UTF_8);
            } catch (java.io.IOException | RuntimeException ignored) {
                // 저장하지 못하면 다음에 다시 모은다.
            }
        }, "settings-search-cache").start();
    }

    /** 검색어의 낱말(띄어 쓴 것)이 모두 text에 들어 있는지. 낱말이 초성뿐이면 초성으로도 찾는다 (예: ㅈㄷ → 진동). */
    private static boolean matchesAll(String query, String text) {
        String lower = text.toLowerCase(java.util.Locale.ROOT);
        String initials = null;
        for (String token : query.toLowerCase(java.util.Locale.ROOT).split("\\s+")) {
            if (token.isEmpty() || lower.contains(token)) continue;
            if (!isInitials(token)) return false;
            if (initials == null) initials = initialsOf(lower);
            if (!initials.contains(token)) return false;
        }
        return true;
    }

    private static boolean isInitials(String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < 'ㄱ' || s.charAt(i) > 'ㅎ') return false;
        return true;
    }

    private static final String CHOSEONG = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";

    /** 한글 음절은 첫 자음(초성)으로 바꾸고 나머지 글자는 그대로 둔 문자열. */
    private static String initialsOf(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '가' && c <= '힣' ? CHOSEONG.charAt((c - '가') / 588) : c);
        }
        return b.toString();
    }

    /**
     * 항목 이름 글자 → 그 항목 전체를 감싼 줄 (깜빡일 때 줄 전체를 칠한다).
     * 줄은 이름 글자를 자식으로 품고 있어서, 값을 그대로 넣으면 WeakHashMap의 키가 영영 풀리지 않는다. 그래서 값도 약하게 잡는다.
     */
    private final java.util.Map<TextView, java.lang.ref.WeakReference<View>> itemRow = new java.util.WeakHashMap<>();

    void markItem(TextView label, View row) {
        if (harvesting) return;   // 검색 목록을 모으려고 잠깐 만든 화면은 기억하지 않는다
        itemRow.put(label, new java.lang.ref.WeakReference<>(row));
    }

    /**
     * 검색 결과로 연 화면에서 그 항목(화면에 보이는 이름이 같은 글자)을 찾아 스크롤하고, 항목 전체를 반투명 강조색으로 두 번 깜빡인다.
     * 항목이 다른 설정 아래에 접혀 있으면 그것을 접어 둔 설정(접힌 칸 바로 위의 보이는 줄)을 대신 깜빡여, 무엇을 켜야 하는지 알려 준다.
     */
    private void highlightItem(ScrollView scroll, String label) {
        // Metro 피벗: 항목(또는 섹션)이 있는 페이지로 먼저 옮긴다. 섹션 이름이면 그 페이지를 보이는 것으로 충분하다.
        if (sectionPivot != null) {
            ScrollView page = pivotTo(label);
            if (page != null) {
                scroll = page;
                for (String n : pivotNames) if (n.equalsIgnoreCase(label)) return;
            }
        }
        highlightItem(scroll, list, label);
    }

    /**
     * root(스크롤 안의 내용) 안에서 이름이 label인 항목을 찾아 스크롤하고 깜빡인다.
     * 설정이 꺼져 있어 화면에 만들지 않은 항목이면 그것을 켜는 설정(또는 왜 없는지 알리는 안내)을 깜빡인다.
     *
     * @return 무언가를 깜빡였는지 (root 안에 항목도, 그것을 켜는 설정도 없으면 false)
     */
    private boolean highlightItem(ScrollView scroll, ViewGroup root, String label) {
        if (isFinishing() || isDestroyed()) return false;
        // 섹션 제목과 항목의 이름이 같을 수 있다 (예: '단어 추천' 섹션의 '단어 추천' 스위치). 그때는 항목을 먼저 찾는다.
        TextView target = findLabel(root, label, true, itemRow::containsKey);
        if (target == null) target = findLabel(root, label, false, itemRow::containsKey);
        if (target == null) target = findLabel(root, label, true);
        if (target == null) target = findLabel(root, label, false);
        View hidden = target == null ? null : outermostHidden(target, root);
        View box;
        if (target == null) {
            box = absentReason(label, root);
        } else if (hidden != null) {
            box = controllerOf(hidden);
        } else {
            java.lang.ref.WeakReference<View> ref = itemRow.get(target);
            box = ref == null ? null : ref.get();
            if (box == null) box = itemBoxOf(target, root);
        }
        if (box == null) return false;
        int y = 0;
        for (View v = box; v != null && v != root; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            y += v.getTop();
        }
        scroll.smoothScrollTo(0, Math.max(0, y - Ui.dp(this, 96)));
        flash(box, root);
        return true;
    }

    /**
     * 설정이 꺼져 있어 만들지 않은 항목 이름 → 그 항목을 보이게 하는 설정 줄 (예: 분리 키보드를 켜야 생기는 항목 → 분리 키보드 스위치).
     * 검색 목록은 설정을 모두 켠 것처럼 모으므로, 이런 항목으로 들어오면 대신 이 줄을 깜빡인다.
     */
    private final java.util.Map<String, java.lang.ref.WeakReference<View>> absentItems = new java.util.HashMap<>();

    /** labels의 항목은 지금 만들지 않았고 reason을 바꾸면 생긴다고 기억한다. */
    private void markAbsent(View reason, String... labels) {
        if (harvesting) return;
        for (String l : labels) absentItems.put(l, new java.lang.ref.WeakReference<>(reason));
    }

    /** 만들지 않은 항목 label 대신 깜빡일 root 안의 칸. 없으면 null. */
    private View absentReason(String label, View root) {
        java.lang.ref.WeakReference<View> ref = absentItems.get(label);
        View v = ref == null ? null : ref.get();
        return v != null && v.isShown() && isInside(v, root) ? v : null;
    }

    private static boolean isInside(View v, View root) {
        for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) {
            if (p == root) return true;
        }
        return false;
    }

    /**
     * 항목 줄이 알려지지 않은 이름 글자(직접 만든 줄 등)의 항목 칸: 이름 글자에서 위로 올라가며, 다른 항목 이름이나 소제목을
     * 품지 않은 가장 바깥 칸. 이름 글자만 칠하면 강조가 항목의 일부(이름)에만 걸려 보이므로 이름·값·슬라이더를 함께 감싼다.
     */
    private View itemBoxOf(TextView label, View root) {
        // 항목 줄 안의 다른 글자(예: 값 줄의 지금 값)라면 그 줄을 쓴다.
        java.util.Set<View> rows = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (java.lang.ref.WeakReference<View> ref : itemRow.values()) {
            View row = ref.get();
            if (row != null) rows.add(row);
        }
        for (View v = label; v != null && v != root; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (rows.contains(v)) return v;
        }
        View box = label;
        while (box.getParent() instanceof ViewGroup && box.getParent() != root) {
            ViewGroup parent = (ViewGroup) box.getParent();
            if (countLabels(parent, 2) > 1) break;
            box = parent;
        }
        return box;
    }

    /** v 안의 보이는 항목 이름·소제목 글자 수 (limit에 이르면 더 세지 않는다). collectLabels와 같은 기준이다. */
    private int countLabels(View v, int limit) {
        if (v.getVisibility() != View.VISIBLE) return 0;
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            if (t.getText().toString().trim().isEmpty()) return 0;
            float px = Metro.searchPx(t);
            boolean label = px >= spPx(15) - 0.5f && px <= spPx(18) + 0.5f;
            boolean heading = !label && Math.abs(px - spPx(14)) < 0.5f && (t.getCurrentTextColor() == accentColor || SettingsWidgets.isSectionHeader(t));
            return label || heading ? 1 : 0;
        }
        int n = 0;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount() && n < limit; i++) n += countLabels(g.getChildAt(i), limit - n);
        }
        return n;
    }

    /**
     * 반투명 강조색을 항목 위에 두 번 깔았다 걷는다 (부드럽게 나타났다 사라진다).
     * 글자가 칸 가장자리에 붙어 보이지 않도록 항목보다 좌우·위아래로 조금 더 넓게 칠한다. 항목 안에서는 그릴 수 없는 바깥 여백이라
     * 항목이 아니라 항목을 담은 부모의 위에 그린다.
     */
    private void flash(View box, View root) {
        int w = box.getWidth(), h = box.getHeight();
        if (w == 0 || h == 0) return;
        // 줄(바탕 없음)은 글자가 가장자리에 붙지 않게 좌우로 넓게 칠한다. 버튼처럼 둥근 바탕이 있는 항목은
        // 그 모양을 사방으로 똑같이 조금 키운 모양으로 칠한다 (모서리도 바탕의 둥글기에 넓힌 만큼 더해 나란하게).
        float shapeRadius = shapeRadius(box.getBackground());
        boolean shaped = shapeRadius >= 0;
        int dx = Ui.dp(this, shaped ? 4 : 10), dy = Ui.dp(this, shaped ? 4 : 2);
        final View host = box.getParent() instanceof ViewGroup ? (View) box.getParent() : box;
        android.graphics.Rect bounds = host == box
                ? new android.graphics.Rect(-dx, -dy, w + dx, h + dy)
                : new android.graphics.Rect(box.getLeft() - dx, box.getTop() - dy, box.getRight() + dx, box.getBottom() + dy);
        android.graphics.drawable.GradientDrawable d = Ui.round(accentColor, shaped ? shapeRadius + dx : Ui.dp(this, 12));
        d.setBounds(bounds);
        d.setAlpha(0);
        host.getOverlay().add(d);
        // 부모들은 자식이 자기 영역(안쪽 여백 포함) 밖에 그리지 못하게 잘라 낸다. 그대로 두면 넓힌 부분이 잘려 모서리가 각져 보이므로
        // 깜빡이는 동안만 항목을 담은 칸들(카드 안쪽)의 자르기를 끄고 끝나면 되돌린다.
        java.util.List<ViewGroup> unclipped = new java.util.ArrayList<>();
        java.util.List<boolean[]> saved = new java.util.ArrayList<>();
        for (android.view.ViewParent vp = host instanceof ViewGroup ? (ViewGroup) host : host.getParent();
                vp instanceof ViewGroup && vp != root; vp = vp.getParent()) {
            ViewGroup g = (ViewGroup) vp;
            unclipped.add(g);
            saved.add(new boolean[]{g.getClipChildren(), g.getClipToPadding()});
            g.setClipChildren(false);
            g.setClipToPadding(false);
        }
        android.animation.ValueAnimator pulse = android.animation.ValueAnimator.ofFloat(0f, 1f);
        pulse.setDuration(2000);
        pulse.addUpdateListener(a -> {
            double s = Math.sin(2 * Math.PI * (Float) a.getAnimatedValue());   // 0 → 1 → 0 → 1 → 0
            d.setAlpha((int) Math.round(120 * s * s));
        });
        pulse.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                host.getOverlay().remove(d);
                for (int i = 0; i < unclipped.size(); i++) {
                    unclipped.get(i).setClipChildren(saved.get(i)[0]);
                    unclipped.get(i).setClipToPadding(saved.get(i)[1]);
                }
            }
        });
        pulse.start();
    }

    /**
     * 칸의 바탕이 눈에 보이는 둥근 모양이면 그 모서리 반지름(px), 아니면 -1.
     * 누를 때만 보이는 물결(ripple)의 가림판은 모양으로 치지 않는다.
     */
    private static float shapeRadius(android.graphics.drawable.Drawable bg) {
        if (bg instanceof android.graphics.drawable.RippleDrawable) {
            android.graphics.drawable.RippleDrawable r = (android.graphics.drawable.RippleDrawable) bg;
            for (int i = 0; i < r.getNumberOfLayers(); i++) {
                if (r.getId(i) == android.R.id.mask) continue;
                float radius = shapeRadius(r.getDrawable(i));
                if (radius >= 0) return radius;
            }
            return -1;
        }
        if (bg instanceof android.graphics.drawable.GradientDrawable) {
            return Math.max(0, ((android.graphics.drawable.GradientDrawable) bg).getCornerRadius());
        }
        return -1;
    }

    /** label에서 위로 올라가며 만나는 접힌(GONE) 칸 중 가장 바깥의 것. 접힌 칸이 없으면 null. */
    private View outermostHidden(View label, View root) {
        View hidden = null;
        for (View v = label; v != null && v != root; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
            if (v.getVisibility() == View.GONE) hidden = v;
        }
        return hidden;
    }

    /**
     * 접힌 칸을 열고 닫는 설정: 같은 부모 안에서 그 칸 바로 앞에 있는 보이는 줄.
     * 앞에 보이는 줄이 없으면 바로 뒤에 있는 보이는 줄 (예: 접힌 설정 아래에 '사용자화' 버튼만 있는 경우). 둘 다 없으면 null.
     */
    private static View controllerOf(View hidden) {
        if (!(hidden.getParent() instanceof ViewGroup)) return null;
        ViewGroup parent = (ViewGroup) hidden.getParent();
        int at = parent.indexOfChild(hidden);
        for (int i = at - 1; i >= 0; i--) {
            View sibling = parent.getChildAt(i);
            if (sibling.getVisibility() == View.VISIBLE && sibling.getHeight() > 2) return sibling;
        }
        for (int i = at + 1; i < parent.getChildCount(); i++) {
            View sibling = parent.getChildAt(i);
            if (sibling.getVisibility() == View.VISIBLE && sibling.getHeight() > 2) return sibling;
        }
        return null;
    }

    private static TextView findLabel(View v, String label, boolean shownOnly) {
        return findLabel(v, label, shownOnly, t -> true);
    }

    /** 이름이 label이고 accept를 통과하는 첫 글자 뷰. */
    private static TextView findLabel(View v, String label, boolean shownOnly, java.util.function.Predicate<TextView> accept) {
        if (v instanceof TextView && (!shownOnly || v.isShown()) && label.contentEquals(((TextView) v).getText())
                && accept.test((TextView) v)) {
            return (TextView) v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView found = findLabel(g.getChildAt(i), label, shownOnly, accept);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void openSection(String id, String highlight) {
        if (LANGUAGES.equals(id)) {
            openSection(id);
            return;
        }
        Intent i = new Intent(this, SettingsActivity.class);
        if (id.startsWith(EDITOR_PART)) i.putExtra(EXTRA_SECTION, KEYBOARD).putExtra(EXTRA_TARGET, id);
        else i.putExtra(EXTRA_SECTION, id);
        if (highlight != null) i.putExtra(EXTRA_HIGHLIGHT, highlight);
        startActivity(i);
    }

    // ---------------------------------------------------------------- 키보드 사용자화

    /** 설정 설명에서 '미리보기에서 키를 눌러 바꾼다'를 알리는 말머리. */

    /** 키보드 사용자화 화면 아래에 붙는 미리보기와, 고른 키를 편집하는 칸. 다른 화면에서는 null이다. */
    private KeyboardPreview editorPreview;
    /**
     * 키보드 사용자화가 편집하는 키보드의 프로필 (Prefs.PROFILE_*): 화면을 만들 때 그 화면에서 쓰는 키보드 (Prefs.profileFor).
     * 키보드 사용자화가 아닌 화면에서는 세로 모드.
     */
    private String editorProfileId = Prefs.PROFILE_PORTRAIT;
    /** 그 키보드가 읽는 설정 보기 (분리 키보드를 켰으면 그 키보드의 묶음 폭·위치를 읽는다). */
    private Prefs editorViewPrefs;

    /**
     * 키보드 사용자화가 편집하는 키보드의 설정 보기. 화면마다 따로 정하는 값(키보드 높이·여백 등)은 이 보기의 키로 저장하고,
     * 함께 쓰는 값은 어느 보기로 읽고 써도 같다. 설정 검색 목록을 모을 때는 늘 세로 모드다.
     */
    private Prefs editorView() {
        return harvesting || editorViewPrefs == null ? prefs : editorViewPrefs;
    }

    /** 키보드 사용자화가 편집하는 키보드의 프로필 (Prefs.PROFILE_*). */
    private String editorProfile() {
        return harvesting ? Prefs.PROFILE_PORTRAIT : editorProfileId;
    }

    /** 세로 모드가 아닌 키보드(가로 모드·폴더블 내부 화면)를 편집하는 중인지: 따로 정하는 값을 그 키보드의 키로 저장한다. */
    private boolean editingOwn() {
        return !editorProfile().isEmpty();
    }

    /**
     * 키보드 사용자화를 만든 뒤 이 화면에서 쓰는 키보드가 바뀌었는지 (폴더블 내부 화면 별도 키보드·판정 기준을 바꾸었거나 되돌렸다).
     * 바뀌었으면 화면을 다시 만들어 그 키보드를 편집한다.
     */
    private boolean editorProfileChanged() {
        return editorPreview != null && !editorProfileId.equals(prefs.profileFor(this));
    }

    /** 키보드 사용자화 제목: 편집하는 키보드의 이름. */
    private static String editorTitle(String profile) {
        switch (profile) {
            case Prefs.PROFILE_LANDSCAPE: return L.t("가로 키보드 사용자화", "Customize landscape keyboard");
            case Prefs.PROFILE_LARGE_PORTRAIT: return L.t("폴더블 내부 화면 세로 키보드 사용자화", "Customize inner screen portrait keyboard");
            case Prefs.PROFILE_LARGE_LANDSCAPE: return L.t("폴더블 내부 화면 가로 키보드 사용자화", "Customize inner screen landscape keyboard");
            default: return L.t("세로 키보드 사용자화", "Customize portrait keyboard");
        }
    }

    /** 키보드 이름 (안내·표시에 쓴다): 세로, 가로, 폴더블 세로, 폴더블 가로. */
    static String profileShortName(String profile) {
        switch (profile) {
            case Prefs.PROFILE_LANDSCAPE: return L.t("가로", "Landscape");
            case Prefs.PROFILE_LARGE_PORTRAIT: return L.t("폴더블 세로", "Inner portrait");
            case Prefs.PROFILE_LARGE_LANDSCAPE: return L.t("폴더블 가로", "Inner landscape");
            default: return L.t("세로", "Portrait");
        }
    }

    /**
     * 화면마다 따로 정하는 설정 줄(row)에 '세로만'·'가로만' 같은 표시를 붙인다 (표시가 없는 설정은 모든 키보드가 함께 쓴다).
     * 설정 검색 목록을 모을 때는 붙이지 않는다.
     */
    private View own(View row) {
        if (!harvesting) SettingsWidgets.badge(row, ownBadgeText(editorProfile()), accentColor);
        return row;
    }

    /** 따로 정하는 설정의 표시 글: '세로만', '가로만', '폴더블 세로만', '폴더블 가로만'. */
    static String ownBadgeText(String profile) {
        return L.t(profileShortName(profile) + "만", profileShortName(profile) + " only");
    }
    private KeyEditPanel keyPanel;
    /** 모든 설정 목록. */
    private LinearLayout overviewBox;
    /** 설정 창: 목록 위에 겹쳐 아래에서 올라오는 시트 (영역·키·도구 막대 버튼 설정). */
    private EditorSheet sheet;
    /** 편집 칸을 연 동안 설정이 바뀌어, 닫을 때 모든 설정 목록을 다시 만들어야 하는지. */
    private boolean overviewStale;
    /** 미리보기 손잡이로도 바뀌는 크기 슬라이더: 설정 키 → 값을 다시 읽어 맞추는 일들. */
    private final java.util.Map<String, java.util.List<Runnable>> sizeSliders = new java.util.HashMap<>();
    private android.content.SharedPreferences.OnSharedPreferenceChangeListener editorPrefListener;
    private final Runnable editorRefresh = this::onEditorPrefsChanged;
    /** Android 13+: 편집 칸이 열린 동안 뒤로 가기로 칸을 닫는다. */
    private Object panelBackCallback;

    /**
     * 키보드 사용자화: 목록에는 '키보드 전체 설정'·'도구 막대 설정'·'숫자 줄 설정'·'글자 키 설정'·'기능키 설정' 항목과
     * 그 아래 폴더블 설정을 둔다. 항목을 누르면 목록 위로 그 설정 창(시트)이 올라오고, 화면 아래에 실제 키보드와 같은 미리보기가
     * 나타나 그 영역을 가운데로 가져온다 (키보드 전체는 전체를 윤곽선으로 감싸고 여백 손잡이를 둔다). 창을 연 동안 미리보기에서
     * 다른 영역이나 그 영역의 키·버튼을 누르면 그 창으로 바뀐다. 창을 닫으면 미리보기도 내려간다.
     */
    private void buildKeyboardEditor() {
        if (!harvesting) {
            editorPreview = new KeyboardPreview(this, editorView(), new KeyboardPreview.Listener() {
                @Override
                public void onTap(KeyboardPreview.Selection s) {
                    onPreviewTap(s);
                }

                @Override
                public void onSizeChanged(String prefKey) {
                    syncSizeSliders(prefKey);
                }
            });
            keyPanel = new KeyEditPanel(this, editorView(), new KeyEditPanel.Host() {
                @Override
                public com.alternative_studios.newswipe.keyboard.Key refreshNow() {
                    editorPreview.refresh();
                    return editorPreview.selectedKey();
                }

                @Override
                public void close() {
                    closeKeyPanel();
                }

                @Override
                public void onSizeChanged(String prefKey) {
                    syncSizeSliders(prefKey);
                }

            });
            // 어느 자판을 보며 편집할지: 글자 키를 가운데로 끌어온 동안만 미리보기 안쪽 위에 뜬다 (KeyboardPreview.setTabsView).
            editorTabs = Ui.choiceRow(this, KeyboardPreview.tabNames(), 0, accentColor, onAccentColor,
                    textColor, hintColor, 0, i -> {
                        // 탭을 바꿔도 글자 키에 머문다: 키를 골랐으면 그 자판의 글자 키 영역 창으로 바뀐다 (글자 키 창은 그 자판의 항목으로).
                        boolean keep = panelOpen();
                        editorPreview.setTab(i);
                        if (keep) showSelection(editorPreview.selection());
                        else closeKeyPanel();
                    });
            // 탭 띠: 불투명한 바탕으로 그 뒤(흐려진 미리보기)를 가리고, 탭 사이·옆을 눌러도 미리보기로 넘어가지 않는다.
            LinearLayout tabs = new LinearLayout(this);
            tabs.setOrientation(LinearLayout.VERTICAL);
            int tabPad = Ui.dp(this, 16);
            tabs.setPadding(tabPad, Ui.dp(this, 2), tabPad, Ui.dp(this, 6));
            tabs.setBackgroundColor(AppTheme.of(this).bg);
            tabs.setClickable(true);
            tabs.addView(editorTabs);
            editorPreview.setTabsView(tabs);
            pinnedBottom.addView(editorPreview, matchWrap());
            // 미리보기는 목록에서 항목을 눌러 설정 창을 연 동안만 화면 아래에 보인다 (openSheet·closeKeyPanel).
            pinnedBottom.setVisibility(View.GONE);

            buildSheet();

            // 목록의 스위치·슬라이더나 다른 편집 화면에서 값을 바꾸면 미리보기를 다시 그린다 (한 프레임에 한 번).
            editorUndo = new EditorUndo(prefs, uiHandler, this::updateUndoButton);
            updateUndoButton();
            editorPrefListener = (sp, key) -> {
                editorUndo.record(key);
                uiHandler.removeCallbacks(editorRefresh);
                uiHandler.post(editorRefresh);
                if (panelOpen()) overviewStale = true;
            };
            prefs.raw().registerOnSharedPreferenceChangeListener(editorPrefListener);
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        list.addView(box, matchWrap());
        if (!harvesting) overviewBox = box;
        fillOverview(box);
    }

    /** 키보드 사용자화의 기본 목록을 box에 만든다 (설정 창을 여는 항목들, 폴더블 설정). */
    private void fillOverview(LinearLayout box) {
        LinearLayout saved = list;
        list = box;
        try {
            // 나머지 설정은 모두 항목을 눌러 여는 창에 있다 (키 모양·키보드 여백은 '키보드 전체 설정' 창).
            addOrientationIntro();   // 맨 위: 이 화면이 편집하는 키보드와 '세로만' 같은 표시의 뜻
            addEditorEntries();
            addLargeLayoutSection();
        } finally {
            list = saved;
        }
    }

    /**
     * 키보드 사용자화 목록 맨 위의 항목들: 누르면 그 설정 창과 미리보기가 열린다. 글자 키 창은 미리보기의 지금 자판으로 연다.
     * 설정 검색 목록을 모을 때는 넣지 않는다 (창마다 따로 모은다: harvestEditorParts).
     */
    private void addEditorEntries() {
        if (harvesting) return;
        LinearLayout card = menuCard(section(L.t("사용자화", "Customize")));
        String[] names = KeyboardPreview.areaNames();
        String[][] rows = {
                {L.t("키보드 전체 설정", "Whole keyboard settings"), L.t("키 모양, 글자 크기, 키 간격, 키보드 여백", "Key look, text size, key gaps, keyboard padding")},
                {names[KeyboardPreview.AREA_TOOLBAR] + L.t(" 설정", " settings"), L.t("도구 막대 버튼 배치, 위치, 높이", "Toolbar button layout, position, height")},
                {names[KeyboardPreview.AREA_NUMBER] + L.t(" 설정", " settings"), L.t("숫자 줄 표시, 높이, 여백", "Show number row, height, padding")},
                {names[KeyboardPreview.AREA_LETTERS] + L.t(" 설정", " settings"), L.t("배열(레이아웃), 크기, 쌍자음/이중모음 입력 방식, 힌트 표시, 밀기", "Layout, size, double consonant/vowel input, hints, swipe")},
                {names[KeyboardPreview.AREA_FUNCTION] + L.t(" 설정", " settings"), L.t("기능키 배치, 높이, 격자 정렬", "Function key layout, height, grid alignment")},
        };
        KeyboardPreview.Selection[] targets = {
                KeyboardPreview.Selection.board(),
                KeyboardPreview.Selection.area(KeyboardPreview.AREA_TOOLBAR),
                KeyboardPreview.Selection.area(KeyboardPreview.AREA_NUMBER),
                KeyboardPreview.Selection.area(KeyboardPreview.AREA_LETTERS),
                KeyboardPreview.Selection.area(KeyboardPreview.AREA_FUNCTION),
        };
        int[] icons = {Icons.MENU_KEYBOARD, Icons.MENU_TOOLBAR, Icons.MENU_NUMBER_ROW, Icons.MENU_LETTER_KEY, Icons.MENU_FUNCTION_KEY};
        for (int i = 0; i < rows.length; i++) {
            KeyboardPreview.Selection target = targets[i];
            if (i > 0) card.addView(divider());
            card.addView(menuRow(icons[i], rows[i][0], rows[i][1], v -> onPreviewTap(target)));
        }
    }

    /**
     * '키보드 전체 설정' 창의 내용: 키 모양, 키보드 여백, 키보드 사용자화 전체의 '기본값으로 되돌리기'.
     * 어느 영역·키 창에도 없고 키보드 전체에 걸리는 것만 둔다.
     */
    private void buildBoard() {
        buildLook();
        buildPad(-1);   // 미리보기 윤곽선 가장자리의 여백 손잡이를 끌면 이 슬라이더도 따라 움직인다
        if (!harvesting) list.addView(editorResetButton());
    }

    /**
     * 키보드 사용자화 목록 맨 위의 안내: 지금 화면에서 쓰는 키보드를 편집하고, 다른 키보드의 설정은 기기를 돌리거나 다른 화면에서
     * 열면 보인다. 화면마다 따로 정하는 값과 함께 쓰는 값, '세로만' 같은 표시의 뜻을 알린다.
     */
    private void addOrientationIntro() {
        if (harvesting) return;   // 안내문뿐이라 검색 목록에 넣지 않는다
        String p = editorProfile(), name = profileShortName(p);
        boolean land = Prefs.PROFILE_LANDSCAPE.equals(p) || Prefs.PROFILE_LARGE_LANDSCAPE.equals(p);
        String other = land ? "세로" : "가로";
        LinearLayout intro = card();
        intro.addView(note(L.t(name + " 키보드의 모양과 동작을 정합니다. " + other + "일 때의 설정은 기기를 " + other + "로 돌리면 보입니다.",
                "Sets the look and behavior of the " + name.toLowerCase(java.util.Locale.ROOT) + " keyboard. To see the settings for "
                + (land ? "portrait" : "landscape") + ", rotate the device.")));
        intro.addView(note(L.t("'" + ownBadgeText(p) + "' 표시가 붙은 설정은 이 키보드에만 적용됩니다. 나머지는 모든 키보드에 공통으로 적용됩니다.",
                "Settings marked '" + ownBadgeText(p) + "' apply only to this keyboard. "
                + "Unmarked settings are shared by the portrait, landscape and inner screen keyboards.")));
    }

    /**
     * 키보드 사용자화 목록의 '폴더블 설정' 섹션: 폴더블 내부 화면 별도 키보드 스위치와, 켰을 때 보이는 판정 기준 슬라이더.
     * 이 화면에서 쓰는 키보드가 바뀌면(내부 화면에서 켜고 끄거나 기준을 넘나들면) 화면을 다시 만들어 그 키보드를 편집한다.
     */
    private void addLargeLayoutSection() {
        LinearLayout large = section(L.t("폴더블 설정", "Foldable"));
        SettingsWidgets.Slider sl = sliderRow(L.t("폴더블 내부 화면 판정 기준", "Inner screen threshold"), Prefs.LARGE_SCREEN_DP, prefs.largeScreenDp(),
                Prefs.LARGE_SCREEN_DP_MIN, Prefs.LARGE_SCREEN_DP_MAX, 20, "dp", null);
        if (!harvesting) sl.onRelease(() -> {
            if (editorProfileChanged()) recreateQuietly(false);
        });
        int nowDp = getResources().getConfiguration().smallestScreenWidthDp;
        View largeGroup = subGroup(sl.view,
                note(L.t("화면의 짧은 쪽 폭이 이 값(dp) 이상이면 폴더블 내부 화면으로 판단합니다. 휴대폰은 보통 360~480dp, "
                        + "폴더블 내부 화면은 600dp 이상입니다. 지금 화면은 " + nowDp + "dp입니다.",
                        "A screen whose shorter side is at least this wide (dp) counts as a foldable inner screen. Phones are usually 360–480dp, "
                        + "and foldable inner screens are 600dp or more. The shorter side of this screen is " + nowDp + "dp.")));
        large.addView(toggle(L.t("폴더블 내부 화면 별도 키보드", "Separate inner screen keyboard"),
                L.t("폴더블 내부 화면에서 쓸 키보드 모양을 따로 정합니다. 내부 화면에서 이 메뉴를 열면 내부 화면 키보드를 설정합니다.",
                        "Sets a separate keyboard look for the inner screen of foldable devices. Open this menu on the inner screen to set it up."),
                prefs.largeLayout(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.LARGE_LAYOUT, on).apply();
                    Ui.setVisibleAnimated(largeGroup, on);
                    // 지금 화면이 내부 화면이면 편집하는 키보드가 바뀐다: 스위치가 움직인 뒤 다시 만든다.
                    if (editorProfileChanged()) uiHandler.postDelayed(() -> {
                        if (!isFinishing() && !isDestroyed() && editorProfileChanged()) recreateQuietly(false);
                    }, 350);
                }));
        largeGroup.setVisibility(prefs.largeLayout() || harvesting ? View.VISIBLE : View.GONE);
        large.addView(largeGroup);   // 접혀 있을 때 검색으로 판정 기준을 찾아 들어오면 바로 위의 스위치를 깜빡인다 (controllerOf)
    }

    /**
     * 두 묶음(자음·모음 쪽, 왼쪽·오른쪽 묶음)의 폭·가로 위치 슬라이더 (5단위). 다른 묶음은 지금 자리에 둔 채 두 묶음 사이의
     * 빈 자리 안에서만 움직인다: 다른 묶음에 닿으면 슬라이더가 더 나아가지 않는다 (owner.fitBlockValue).
     * 미리보기에서 묶음 가장자리의 손잡이를 끌면 슬라이더도 따라 움직인다. after는 값을 바꾼 뒤 그 키로 할 일.
     */
    private View blockSlider(Prefs owner, String label, String key, java.util.function.IntSupplier current, int min, int max,
                             String unit, java.util.function.Consumer<String> after) {
        SettingsWidgets.Slider[] ref = new SettingsWidgets.Slider[1];
        SettingsWidgets.Slider sl = widgets.slider(label, current.getAsInt(), min, max, 5, unit, val -> {
            // 폭을 바꾸기 전에, 예전 방식에서 옮겨 읽고 있던 가로 위치를 새 방식으로 저장해 둔다 (안쪽 경계가 그 자리에 남게).
            String posKey = owner.pairedPosKey(key);
            if (posKey != null && !prefs.raw().contains(posKey)) {
                prefs.raw().edit().putInt(posKey, posKey.equals(owner.balancedConsonantPosKey())
                        ? owner.balancedConsonantPos() : owner.balancedVowelPos()).apply();
            }
            int fit = owner.fitBlockValue(key, current.getAsInt(), val);   // 저장하기 전의 값에서 출발
            prefs.raw().edit().putInt(key, fit).apply();
            if (fit != val && ref[0] != null) ref[0].set(fit);
            after.accept(key);
        });
        ref[0] = sl;
        if (!harvesting) sliderSink.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(() -> sl.set(current.getAsInt()));
        return sl.view;
    }

    /** 키 설정 창(열려 있으면)의 같은 값 슬라이더를 맞춘다. */
    private void syncKeyPanel(String key) {
        if (keyPanel != null) keyPanel.syncSize(key);
    }

    /** 손잡이로도 바뀌는 크기 슬라이더. 손잡이를 끌면 syncSizeSliders가 값을 다시 읽어 맞춘다. */
    private View sizeSlider(String label, String key, java.util.function.IntSupplier current, int min, int max, int step,
                            String unit) {
        SettingsWidgets.Slider sl = sliderRow(label, key, current.getAsInt(), min, max, step, unit, () -> {
            if (keyPanel != null) keyPanel.syncSize(key);
        });
        if (!harvesting) {
            sliderSink.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(() -> sl.set(current.getAsInt()));
        }
        return sl.view;
    }

    // ---- 되돌리기: 키보드 사용자화에서 마지막으로 바꾼 설정을 원래대로 (기록은 EditorUndo)

    private EditorUndo editorUndo;
    private View undoButton;

    /** 머리글의 되돌리기 버튼: 마지막 단계를 되돌리고 미리보기·열린 창·목록을 되돌린 값으로 다시 그린다. */
    private void undoLast() {
        if (editorUndo == null || !editorUndo.undo()) return;
        if (Build.VERSION.SDK_INT >= 30) {
            View b = sheet != null && sheet.isOpen() && sheet.undoButton() != null ? sheet.undoButton() : undoButton;
            if (b != null) b.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
        }
        if (editorPreview == null || editorProfileChanged()) {
            // 폴더블 내부 화면 별도 키보드·판정 기준을 되돌려 이 화면에서 쓰는 키보드가 바뀌었다: 그 키보드로 다시 만든다.
            recreateQuietly(false);
            return;
        }
        editorPreview.refresh();
        overviewStale = true;
        if (panelOpen()) showSelection(editorPreview.selection());
        else rebuildOverviewIfStale();
    }

    private void updateUndoButton() {
        boolean any = editorUndo != null && editorUndo.canUndo();
        // 머리글의 버튼과, 머리글을 덮는 설정 창 헤더의 버튼을 함께 맞춘다.
        for (View b : new View[]{undoButton, sheet == null ? null : sheet.undoButton()}) {
            if (b == null) continue;
            b.setEnabled(any);
            b.setAlpha(any ? 1f : 0.38f);
        }
    }

    private void syncSizeSliders(String key) {
        java.util.List<Runnable> syncs = sizeSliders.get(key);
        if (syncs != null) for (Runnable r : syncs) r.run();
        java.util.List<Runnable> area = areaSliders.get(key);
        if (area != null) for (Runnable r : area) r.run();
        if (keyPanel != null) keyPanel.syncSize(key);
    }

    private void onEditorPrefsChanged() {
        if (editorPreview == null || isFinishing() || isDestroyed()) return;
        editorPreview.refresh();
        // 고른 키가 없어졌으면(기능키를 끄거나 숫자 줄을 껐다) 편집 칸을 닫는다.
        if (panelOpen() && editorPreview.selection() == null) closeKeyPanel();
    }

    /** 다른 화면에서 돌아왔을 때: 미리보기와 열려 있는 편집 칸을 지금 설정으로 다시 만든다. */
    private void refreshEditorPanel() {
        if (editorPreview == null) return;
        editorPreview.refresh();
        if (!panelOpen()) return;
        showSelection(editorPreview.selection());
    }

    private boolean panelOpen() {
        return sheet != null && sheet.isOpen();
    }

    /** 설정 창을 만든다: 키 창(KeyEditPanel)과 그 아래 영역·여백 창(areaBox)을 담는다. */
    private void buildSheet() {
        sheet = new EditorSheet(this, overlayHost, this::closeKeyPanel, v -> undoLast());
        sheet.setSplitHost(fullHost);
        sheet.setSideInsets(metroFrame::sideCutout);   // 틀이 카메라 구멍 자리까지 닿으므로 창은 그만큼 안쪽에
        // 창을 왼쪽 절반에 띄운 채 미리보기 높이가 바뀌면(키보드 높이 슬라이더 등) 줄인 자리를 다시 맞춘다.
        pinnedBottom.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (previewSplit > 0f && (r - l != or - ol || b - t != ob - ot)) v.post(this::applyPreviewSplit);
        });
        updateUndoButton();
        areaNoteBox = widgets.card(sheet.body());
        sheet.body().removeView(areaNoteBox);
        sheet.body().addView(areaNoteBox, 0, areaNoteBox.getLayoutParams());
        areaNoteBox.setVisibility(View.GONE);
        sheet.body().addView(keyPanel.view(), matchWrap());
        areaBox = new LinearLayout(this);
        areaBox.setOrientation(LinearLayout.VERTICAL);
        areaBox.setVisibility(View.GONE);
        sheet.body().addView(areaBox, matchWrap());
    }

    private void openSheet() {
        if (previewHidden) setPreviewHidden(false);
        // 목록만 보이던 동안 내려가 있던 미리보기를 창과 함께 올린다.
        previewIdle = false;
        slidePreview(false);
        boolean half = previewTooTall();
        sheet.open(half);
        setPreviewSplit(half);
        setPanelBack(true);
    }

    // ---- 큰 미리보기 (바형 폰의 가로 키보드 등): 설정 창을 왼쪽 절반에, 미리보기를 오른쪽 절반으로 줄인다

    /** 머리글의 '키보드 숨기기' (키보드 사용자화에만 있다, 아니면 null). */
    private View previewHideButton;
    /** 머리글의 '키보드 숨기기'로 미리보기를 치웠는지. */
    private boolean previewHidden;
    /** 설정 창이 닫혀 목록만 보이는 동안이라 미리보기를 내려 두었는지 (키보드 사용자화는 이렇게 시작한다). */
    private boolean previewIdle = true;
    private android.animation.ValueAnimator previewHideAnim;
    /** previewHideAnim이 미리보기를 내리는 중인지 (아니면 올리는 중). */
    private boolean previewSlidingOut;
    /** 미리보기를 화면 아래에 숨긴 채 배치해 두었는지 (preparePreview): 고른 뒤 slidePreview(false)로 올린다. */
    private boolean previewPrepared;

    /**
     * 내려가 없던 미리보기를 보이지 않게(투명하게, 제 높이만큼 화면 아래로 밀어) 되살려 배치되게 한다. 영역 자리는 배치가 끝나야
     * 알 수 있으므로, 그 뒤에 고르고 나서 올린다.
     */
    private void preparePreview() {
        View p = pinnedBottom;
        if (p.getVisibility() == View.VISIBLE || !(p.getLayoutParams() instanceof LinearLayout.LayoutParams)) return;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) p.getLayoutParams();
        p.setAlpha(0f);
        p.setVisibility(View.VISIBLE);
        p.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, ((View) p.getParent()).getWidth()), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        lp.bottomMargin = -p.getMeasuredHeight();
        p.setLayoutParams(lp);
        previewPrepared = true;
    }

    /**
     * 머리글의 '키보드 숨기기'는 설정 창을 열면 화면을 좌우로 나눌 만큼 공간이 좁을 때만 보인다 (previewTooTall).
     * 미리보기를 숨긴 동안에는 다시 보일 수 있게 늘 보인다.
     */
    private void updatePreviewHideButton() {
        if (previewHideButton == null || isFinishing() || isDestroyed()) return;
        boolean shown = !previewIdle && (previewHidden || previewTooTall());
        if (metroFrame != null) metroFrame.setActionShown(previewHideButton, shown);
    }

    /**
     * 머리글의 '키보드 숨기기'·'키보드 보이기': 미리보기를 화면 아래로 밀어 내며 위 목록을 그 자리까지 늘리거나, 되돌린다.
     * 숨기는 동안은 미리보기의 아래 여백을 음수로 키워 목록이 함께 자라게 하고, 다 숨기면 미리보기를 없앤다.
     */
    private void setPreviewHidden(boolean hide) {
        if (pinnedBottom == null || previewHidden == hide) return;
        previewHidden = hide;
        if (previewHideButton instanceof com.alternative_studios.newswipe.ui.ExpressiveIconButton) {
            com.alternative_studios.newswipe.ui.ExpressiveIconButton b = (com.alternative_studios.newswipe.ui.ExpressiveIconButton) previewHideButton;
            b.setIcon(hide ? Icons.KEYBOARD_SHOW : Icons.KEYBOARD_HIDE);
            b.setActive(hide);   // '키보드 열기'처럼: 숨긴 동안은 켜진 모양 (기본 모드는 옅은 네모)
        }
        if (previewHideButton != null) {
            previewHideButton.setContentDescription(hide ? L.t("키보드 보이기", "Show keyboard") : L.t("키보드 숨기기", "Hide keyboard"));
        }
        slidePreview(hide || previewIdle);
    }

    /**
     * 미리보기를 화면 아래로 밀어 내며 위 목록을 그 자리까지 늘리거나(hide), 아래에서 올린다. 이미 그 상태면 아무것도 하지 않는다.
     * 숨기는 동안은 미리보기의 아래 여백을 음수로 키워 목록이 함께 자라게 하고, 다 숨기면 미리보기를 없앤다.
     */
    private void slidePreview(boolean hide) {
        if (pinnedBottom == null) return;
        boolean gone = pinnedBottom.getVisibility() != View.VISIBLE, moving = previewHideAnim != null;
        // 이미 그쪽으로 움직이는 중이거나 그 상태로 멈춰 있으면 그대로 둔다 (화면 아래에 준비해 둔 미리보기는 올린다).
        if (moving ? previewSlidingOut == hide : hide ? gone : !gone && !previewPrepared) return;
        previewPrepared = false;
        previewSlidingOut = hide;
        if (previewHideAnim != null) previewHideAnim.cancel();
        previewHideAnim = Ui.slideFromBottom(pinnedBottom, hide, () -> {
            previewHideAnim = null;
            // 창을 닫아 내려갔다: 고른 것은 다 내려간 뒤에 움직임 없이 푼다 (내려가는 동안 전체 모습으로 바뀌지 않게).
            if (hide && previewIdle && editorPreview != null && !panelOpen()) editorPreview.select(null, false);
            updatePreviewHideButton();
        });
        if (previewHideAnim != null) previewHideAnim.start();
        else updatePreviewHideButton();
    }

    /** 미리보기를 줄인 정도: 0 = 실제 크기, 1 = 화면 오른쪽 절반에 맞춘 크기 (그 사이는 움직이는 중). */
    private float previewSplit;
    private android.animation.ValueAnimator previewSplitAnim;
    /**
     * 오른쪽에 맞춘 미리보기 배율. 왼쪽 설정 창은 왼쪽 카메라 구멍(잘린 화면) 폭만큼 비운 뒤 남은 폭의 절반을 쓰고
     * (EditorSheet.place), 미리보기는 나머지 절반에 맞춘다. 미리보기는 실제 키보드처럼 잘린 화면 자리까지 닿는 폭 그대로 줄인다.
     * 잘린 화면이 없으면 0.5.
     */
    private float splitScale() {
        int width = pinnedBottom != null ? pinnedBottom.getWidth() : 0;
        if (width <= 0) return 0.5f;
        int cutLeft = metroFrame != null ? metroFrame.sideCutout()[0] : 0;
        return Math.max(0.1f, (width - cutLeft) / (2f * width));
    }

    /** 설정 창을 보통처럼 미리보기 위에 띄울 때 보이는 높이가 이보다 낮으면 화면을 좌우로 나눈다. */
    private static final int SPLIT_MAX_ROOM_DP = 250;
    /** 화면 폭이 이만큼은 되어야 좌우로 나눈다 (좁은 화면에서는 반으로 나눈 설정 창이 너무 좁다). */
    private static final int SPLIT_MIN_WIDTH_DP = 500;

    /**
     * 화면 폭이 500dp 이상이고, 설정 창을 보통처럼 미리보기(실제 크기, 자판 탭·페이지 표시 포함) 위에 띄우면 보이는 높이가
     * 250dp보다 낮은지: 그러면 설정 창을 열 때 화면을 좌우로 나눈다 (바형 폰의 가로 키보드 등).
     */
    private boolean previewTooTall() {
        if (fullHost == null || pinnedBottom == null || pinnedBottom.getVisibility() != View.VISIBLE) return false;
        int screen = fullHost.getHeight() - fullHost.getPaddingTop() - fullHost.getPaddingBottom();
        int width = fullHost.getWidth() - fullHost.getPaddingLeft() - fullHost.getPaddingRight();
        if (screen <= 0 || width < Ui.dp(this, SPLIT_MIN_WIDTH_DP)) return false;
        // 보통일 때 창이 보이는 높이: 미리보기 위 전부. 막 올라오기 시작한 미리보기는 잰 높이로 본다.
        int preview = Math.max(pinnedBottom.getHeight(), pinnedBottom.getMeasuredHeight());
        return screen - preview < Ui.dp(this, SPLIT_MAX_ROOM_DP);
    }

    /** 미리보기를 오른쪽 절반으로 줄이거나(on) 실제 크기로 되돌린다. 설정 창이 오르내리는 동안 함께 움직인다. */
    private void setPreviewSplit(boolean on) {
        float target = on ? 1f : 0f;
        if (previewSplitAnim != null) previewSplitAnim.cancel();
        previewSplitAnim = null;
        if (previewSplit == target) {
            applyPreviewSplit();
            return;
        }
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(previewSplit, target);
        a.setDuration(on ? 300 : 200);
        a.setInterpolator(on ? new android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f)
                : new android.view.animation.PathInterpolator(0.3f, 0f, 0.8f, 0.15f));
        a.addUpdateListener(an -> {
            previewSplit = (float) an.getAnimatedValue();
            applyPreviewSplit();
        });
        previewSplitAnim = a;
        a.start();
    }

    /**
     * 지금 줄인 정도대로 미리보기를 오른쪽 아래 모서리를 기준으로 줄이고, 줄어서 빈 높이만큼 위의 목록에 자리를 돌려준다
     * (음수 위 여백). 손잡이를 끄는 거리도 배율에 맞춘다.
     */
    private void applyPreviewSplit() {
        if (pinnedBottom == null) return;
        float scale = 1f - previewSplit * (1f - splitScale());
        View p = pinnedBottom;
        p.setPivotX(p.getWidth());
        p.setPivotY(p.getHeight());
        p.setScaleX(scale);
        p.setScaleY(scale);
        ViewGroup.LayoutParams raw = p.getLayoutParams();
        if (raw instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) raw;
            int margin = previewSplit > 0f ? -Math.round(p.getHeight() * (1f - scale)) : 0;
            if (lp.topMargin != margin) {
                lp.topMargin = margin;
                p.setLayoutParams(lp);
            }
        }
        if (editorPreview != null) editorPreview.setTouchScale(scale);
        // Metro: 앱 바 버튼이 왼쪽 설정 창에 가리지 않게 오른쪽 부분(미리보기 위)의 가운데로 옮긴다. 설정 창은 왼쪽 잘린 화면을
        // 비운 나머지 폭의 절반을 쓴다 (EditorSheet.place). 앱 바는 잘린 화면 여백을 이미 두므로 그 절반만큼 더 비운다.
        if (metroFrame != null) {
            int cutLeft = metroFrame.sideCutout()[0];
            metroFrame.setAppBarStart(Math.round(previewSplit * Math.max(0, p.getWidth() - cutLeft) / 2f));
        }
    }

    /** 지금 설정 창이 보여 주는 것 (창이 닫혀 있으면 null). */
    private KeyboardPreview.Selection shownSelection;

    /**
     * 미리보기에서 영역·키·버튼을 눌렀다: 그것을 편집하는 창을 연다 (미리보기는 그것이 속한 영역을 가운데로 가져온다).
     * 빈 곳이면 닫는다.
     */
    private void onPreviewTap(KeyboardPreview.Selection s) {
        onPreviewTap(s, null);
    }

    /**
     * onPreviewTap과 같고, 창을 열었거나 내용을 바꾼 뒤에 after를 부른다 (고를 수 없어 창을 열지 않았으면 부르지 않는다).
     * 목록만 보이던 동안(미리보기가 내려가 있다)이면 미리보기를 먼저 올리고, 배치가 끝나 영역 자리를 알게 된 뒤에 고른다.
     */
    private void onPreviewTap(KeyboardPreview.Selection s, Runnable after) {
        if (s == null) {
            closeKeyPanel();
            return;
        }
        if (!panelOpen() && pinnedBottom.getVisibility() != View.VISIBLE) {
            // 목록 전체 모습으로 올라왔다가 영역으로 옮겨 가지 않게: 숨긴 채 배치해 두고, 고른 다음에 올린다.
            previewIdle = false;
            preparePreview();
            android.view.ViewTreeObserver vto = pinnedBottom.getViewTreeObserver();
            vto.addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    pinnedBottom.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    if (isFinishing() || isDestroyed()) return;
                    onPreviewTap(s, after);
                    // 고를 수 없었다(지금 자판에 없는 키 등): 올리던 미리보기를 다시 내린다.
                    if (!panelOpen()) {
                        previewIdle = true;
                        slidePreview(true);
                    }
                }
            });
            return;
        }
        if (panelOpen() && s.same(shownSelection)) {
            if (after != null) after.run();
            return;
        }
        editorPreview.select(s, !previewPrepared);   // 아직 화면 아래에 숨어 있으면 움직임 없이 그 영역을 고른 모습으로
        KeyboardPreview.Selection now = editorPreview.selection();
        if (now == null) return;   // 지금 자판에 없는 키
        showSelection(now);
        sheet.scroll().scrollTo(0, 0);
        if (panelOpen()) {
            // 이미 열려 있으면 내용만 바꾼다: 짧게 흐렸다가 또렷해져 다른 것으로 바뀐 것을 알린다.
            View body = sheet.scroll().getChildAt(0);
            body.animate().cancel();
            body.setAlpha(0.3f);
            body.animate().alpha(1f).setDuration(160).start();
        } else {
            openSheet();
        }
        if (after != null) after.run();
    }

    /**
     * 고른 것의 편집 내용을 창에 채운다. 키·도구 막대 버튼·도구 막대는 키 편집 칸(KeyEditPanel)이, 영역은 그 영역 전체에
     * 해당하는 설정(areaBox)이 맡는다. 도구 막대 영역은 도구 막대 칸(KeyEditPanel)이 맡는다.
     */
    private void showSelection(KeyboardPreview.Selection s) {
        if (s == null) {
            closeKeyPanel();
            return;
        }
        shownSelection = s;
        areaNoteBox.removeAllViews();   // 영역 창이 다시 채울 때만 안내가 있다
        areaNoteBox.setVisibility(View.GONE);
        if (s.kind == KeyboardPreview.SEL_BOARD) {
            // 키보드 전체 설정: 키 창 없이 목록 조각(키 모양·여백 등)만 창에 채운다.
            sheet.setBack(null, null);
            keyPanel.view().setVisibility(View.GONE);
            toolbarSpaceNote = null;
            fillAreaBox(this::buildBoard);
            sheet.setTitle(L.t("키보드 전체 설정", "Whole keyboard settings"));
            return;
        }
        boolean area = s.kind == KeyboardPreview.SEL_AREA;
        int areaId = area ? s.area() : -1;
        // 키·버튼 창은 헤더의 ←(와 뒤로 가기)로 그 키·버튼이 있는 영역의 창으로 돌아간다.
        int parentArea = area ? -1 : editorPreview.focusArea();
        if (parentArea >= 0) {
            String parentName = KeyboardPreview.areaName(parentArea, editorPreview.tab()) + L.t(" 설정", " settings");
            sheet.setBack(() -> onPreviewTap(KeyboardPreview.Selection.area(parentArea)),
                    L.t(parentName + "으로 돌아가기", "Back to " + parentName));
        } else {
            sheet.setBack(null, null);
        }
        boolean panel = !area || areaId == KeyboardPreview.AREA_TOOLBAR;
        if (panel) keyPanel.show(area ? KeyboardPreview.Selection.toolbar() : s, editorPreview.selectedKey());
        keyPanel.view().setVisibility(panel ? View.VISIBLE : View.GONE);
        fillArea(areaId);
        sheet.setTitle((area ? KeyboardPreview.areaName(areaId, editorPreview.tab()) : keyPanel.title()) + L.t(" 설정", " settings"));
    }

    /** 영역 편집 창의 크기 슬라이더 (손잡이를 끌면 같이 맞춘다). 창을 채울 때마다 새로 모은다. */
    private final java.util.Map<String, java.util.List<Runnable>> areaSliders = new java.util.HashMap<>();
    /** sizeSlider가 맞출 일을 넣을 곳: 보통은 목록(sizeSliders), 영역 창을 채우는 동안은 areaSliders. */
    private java.util.Map<String, java.util.List<Runnable>> sliderSink = sizeSliders;
    private LinearLayout areaBox;

    /** 영역 편집 내용을 areaBox에 만든다 (영역이 아니면 비운다). 목록을 만드는 조각을 그대로 써서 이름·설명이 같다. */
    private void fillArea(int areaId) {
        if (areaId < 0) {
            areaBox.removeAllViews();
            areaSliders.clear();
            areaBox.setVisibility(View.GONE);
            return;
        }
        letterTab = editorPreview.tab();
        toolbarSpaceNote = null;
        fillAreaBox(() -> {
            buildArea(areaId);
            addAreaReset(areaId);
            if (areaId == KeyboardPreview.AREA_TOOLBAR) addToolbarSpaceNote();
        });
    }

    /** 도구 막대 창 맨 아래(되돌리기 아래)의 '도구 막대 공간을 완전히 없애려면…' 안내. 도구 막대 창이 아니면 null. */
    private TextView toolbarSpaceNote;

    /** 도구 막대를 꺼 두었는데 단어 추천이 켜져 있어 키보드에 도구 막대 자리(빈 공간)가 남아 있는지. */
    private boolean toolbarSpaceLeft() {
        return !prefs.toolbar() && prefs.suggestWords();
    }

    /**
     * 도구 막대를 꺼도 단어 추천이 켜져 있으면 추천이 뜰 자리가 빈 채로 남는다. 그 자리를 없애는 법을 알리고,
     * 강조색 '단어 추천'을 누르면 검색으로 찾은 것처럼 '추천, 학습 및 완성' 메뉴를 열어 그 스위치를 깜빡인다.
     */
    private void addToolbarSpaceNote() {
        String link = L.t("단어 추천", "Word suggestions");
        String text = L.t("도구 막대 공간을 완전히 없애려면 '" + sectionTitle("words") + "'에서 " + link + "을 끄세요.",
                "To remove the toolbar space completely, turn off " + link + " in '" + sectionTitle("words") + "'.");
        android.text.SpannableString span = new android.text.SpannableString(text);
        int start = text.lastIndexOf(link);
        span.setSpan(new android.text.style.ClickableSpan() {
            @Override
            public void onClick(View widget) {
                openSection("words", link);
            }

            @Override
            public void updateDrawState(android.text.TextPaint ds) {
                ds.setColor(accentColor);
                ds.setUnderlineText(false);
            }
        }, start, start + link.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = note("");
        t.setText(span);
        t.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        t.setHighlightColor(Color.TRANSPARENT);
        t.setVisibility(toolbarSpaceLeft() ? View.VISIBLE : View.GONE);
        list.addView(t, matchWrap());
        toolbarSpaceNote = t;
    }

    /** 영역 설정 창 맨 아래의 '기본값으로 되돌리기' (그 창이 담당하는 값만). */
    private void addAreaReset(int area) {
        String name = KeyboardPreview.areaName(area, letterTab) + L.t(" 설정", " settings");
        int tab = letterTab;
        list.addView(ResetDialog.button(this, name, () -> {
            // 세로·가로가 따로 정하는 값은 지금 편집하는 방향의 값만 되돌린다.
            Prefs v = editorView();
            v.resetEditorScopeInView(area == KeyboardPreview.AREA_MIDDLE ? Prefs.SCOPE_MIDDLE : Prefs.AREA_SCOPES[area]);
            // 글자 키 창은 세 자판이 함께 쓰는 값과 그 자판에만 있는 값을 되돌린다.
            if (area == KeyboardPreview.AREA_LETTERS && tab == KeyboardPreview.TAB_KOREAN) {
                v.resetEditorScopeInView(Prefs.SCOPE_LETTERS_KO);
            } else if (area == KeyboardPreview.AREA_LETTERS && tab == KeyboardPreview.TAB_ENGLISH) {
                v.resetEditorScopeInView(Prefs.SCOPE_LETTERS_EN);
            } else if (area == KeyboardPreview.AREA_LETTERS && tab == KeyboardPreview.TAB_SYMBOLS) {
                v.resetEditorScopeInView(Prefs.SCOPE_LETTERS_SYM);
            }
            editorPreview.refresh();
            showSelection(editorPreview.selection());   // 창의 슬라이더·스위치를 되돌린 값으로 다시 만든다
        }));
    }

    /** areaBox를 비우고 build로 다시 채운다 (목록을 만드는 조각을 그대로 쓰도록 list를 잠깐 areaBox로 돌린다). */
    private void fillAreaBox(Runnable build) {
        areaBox.removeAllViews();
        areaSliders.clear();
        areaBox.setVisibility(View.VISIBLE);
        LinearLayout saved = list;
        list = areaBox;
        sliderSink = areaSliders;
        try {
            build.run();
        } finally {
            list = saved;
            sliderSink = sizeSliders;
        }
    }

    /**
     * 여백 창: area가 -1이면 키보드 전체 둘레의 여백, 아니면 그 영역의 여백 (키보드 전체 여백 안쪽에 더한다).
     * 키보드 전체 여백과 영역마다의 여백은 이 슬라이더로만 바꾼다.
     */
    private void buildPad(int area) {
        Prefs v = editorView();   // 키보드 여백과 도구 막대·기능키 여백은 세로·가로가 따로 정한다 (가로 모드는 정하기 전에는 세로 모드 값)
        if (area < 0) {
            LinearLayout c = section(L.t("키보드 여백", "Keyboard padding"));
            c.addView(own(sizeSlider(L.t("왼쪽 여백", "Left padding"), v.padKey(Prefs.SIDE_LEFT), v::padLeftDp, 0, Prefs.PAD_MAX, 1, "dp")));
            c.addView(own(sizeSlider(L.t("오른쪽 여백", "Right padding"), v.padKey(Prefs.SIDE_RIGHT), v::padRightDp, 0, Prefs.PAD_MAX, 1, "dp")));
            c.addView(own(sizeSlider(L.t("위쪽 여백", "Top padding"), v.padKey(Prefs.SIDE_TOP), v::padTopDp, 0, Prefs.PAD_MAX, 1, "dp")));
            c.addView(own(sizeSlider(L.t("아래쪽 여백", "Bottom padding"), v.padKey(Prefs.SIDE_BOTTOM), v::padBottomDp, 0, v.padBottomMax(), 1, "dp")));
            c.addView(note(L.t("키보드 바깥쪽 여백입니다. 미리보기 테두리의 손잡이를 끌어서도 바꿀 수 있습니다. 영역별 여백은 각 영역 설정의 '여백'에서 정합니다.",
                    "Padding around the whole keyboard. You can also drag the handles on the outline in the preview below. "
                    + "To set padding for each area, use 'Padding' at the bottom of that area's settings.")));
            return;
        }
        LinearLayout c = section(L.t("여백", "Padding"));
        c.addView(areaPadSlider(L.t("왼쪽 여백", "Left padding"), area, Prefs.SIDE_LEFT));
        c.addView(areaPadSlider(L.t("오른쪽 여백", "Right padding"), area, Prefs.SIDE_RIGHT));
        c.addView(areaPadSlider(L.t("위쪽 여백", "Top padding"), area, Prefs.SIDE_TOP));
        c.addView(areaPadSlider(L.t("아래쪽 여백", "Bottom padding"), area, Prefs.SIDE_BOTTOM));
    }

    private View areaPadSlider(String label, int area, int side) {
        Prefs v = editorView();
        String key = v.areaPadSeparate(area) ? v.profileAreaPadKey(area, side) : Prefs.areaPadKey(area, side);
        return own(sizeSlider(label, key, () -> v.areaPadDp(area, side), 0, Prefs.AREA_PAD_MAX, 1, "dp"));
    }

    /** 영역 설정 창의 분리된 안내 칸: 하나하나의 설정은 미리보기에서 그 키·버튼을 눌러 바꾼다. pick은 조사가 붙은 말 ("키를", "버튼을"). */
    private void addKeyPageNote(String what, String pick) {
        // 설정 창 맨 위(areaNoteBox)에 둔다.
        areaNoteBox.removeAllViews();
        areaNoteBox.addView(note(L.t(what + " 하나하나의 설정은 아래쪽 미리보기에서 원하는 " + pick
                + " 눌러 바꿀 수 있습니다.", "To change each of the " + what.toLowerCase(java.util.Locale.ROOT)
                + " one by one, tap it in the preview below.")));
        areaNoteBox.setVisibility(View.VISIBLE);
    }

    /** 설정 창 맨 위의 안내 카드 ('키 하나하나의 설정은 … 바꿀 수 있습니다.'). 영역 창에서만 보인다. */
    private LinearLayout areaNoteBox;

    private void buildArea(int areaId) {
        switch (areaId) {
            case KeyboardPreview.AREA_TOOLBAR:
                // 도구 막대 칸은 위의 KeyEditPanel이 맡는다. 클립보드·이모지는 메인 화면의 '클립보드 및 이모지' 메뉴에 있다.
                // 도구 막대 표시를 끄면 안내와 여백도 감춘다 (설정 칸은 KeyEditPanel이 같이 감춘다).
                LinearLayout tb = new LinearLayout(this);
                tb.setOrientation(LinearLayout.VERTICAL);
                tb.setVisibility(prefs.toolbar() ? View.VISIBLE : View.GONE);
                // 도구 막대 버튼 안내(설정 창 맨 위)도 도구 막대를 껐을 때는 감춘다.
                keyPanel.setOnToolbarShown(on -> {
                    Ui.setVisibleAnimated(tb, on);
                    Ui.setVisibleAnimated(areaNoteBox, on);
                    if (toolbarSpaceNote != null) Ui.setVisibleAnimated(toolbarSpaceNote, toolbarSpaceLeft());
                });
                list.addView(tb, matchWrap());
                LinearLayout savedList = list;
                list = tb;
                try {
                    if (anySplit()) buildSplitArea(KeyboardPreview.AREA_TOOLBAR);
                    addKeyPageNote(L.t("도구 막대 버튼", "Toolbar buttons"), "버튼을");
                    if (!prefs.toolbar()) areaNoteBox.setVisibility(View.GONE);
                    buildPad(areaId);
                } finally {
                    list = savedList;
                }
                break;
            case KeyboardPreview.AREA_NUMBER: {
                LinearLayout c = section(L.t("모양", "Look"));
                // 숫자 줄을 끄면 나머지 항목과 맨 위 안내는 쓸 일이 없어 감춘다.
                LinearLayout rest = new LinearLayout(this);
                rest.setOrientation(LinearLayout.VERTICAL);
                Prefs nv = editorView();   // 숫자 줄 높이는 세로·가로·폴더블 내부 화면 세로·가로가 따로 정한다
                rest.addView(own(sizeSlider(L.t("숫자 줄 높이", "Number row height"), editingOwn() ? nv.numberRowHeightKey() : Prefs.NUMBER_ROW_HEIGHT,
                        nv::numberRowHeight, Prefs.NUMBER_ROW_HEIGHT_MIN, Prefs.NUMBER_ROW_HEIGHT_MAX, 5, "%")));
                rest.addView(numberHintToggle());
                // 여백 섹션도 숫자 줄을 켰을 때만 보인다.
                LinearLayout padBox = new LinearLayout(this);
                padBox.setOrientation(LinearLayout.VERTICAL);
                c.addView(toggle(L.t("숫자 줄 표시", "Show number row"), L.t("자판 위에 1~0 숫자 줄을 보여 줍니다.", "Shows a 1–0 number row above the keyboard."), Prefs.NUMBER_ROW, prefs.numberRow(), rest, padBox, areaNoteBox));
                c.addView(rest, matchWrap());
                list.addView(padBox, matchWrap());
                LinearLayout saved = list;
                list = padBox;
                try {
                    addKeyPageNote(L.t("숫자 줄 키", "Number row keys"), "키를");
                    // 키 하나하나의 안내(설정 창 맨 위)도 숫자 줄을 껐을 때는 감춘다 (도구 막대와 같다).
                    if (!prefs.numberRow()) areaNoteBox.setVisibility(View.GONE);
                    buildPad(areaId);
                } finally {
                    list = saved;
                }
                break;
            }
            case KeyboardPreview.AREA_LETTERS: {
                // 한글·영어·기호 자판의 글자 키는 따로 다룬다: 그 자판에만 있는 항목(한글 자판 배열·연속 탭, 영어 자동 대문자 등)은
                // 그 자판의 창에만 둔다. 높이·길게 누르기·밀기·여백은 세 자판이 함께 쓰되, 길게 누르기·밀기 힌트 표시는 자판마다 따로다.
                boolean ko = letterTab == KeyboardPreview.TAB_KOREAN, en = letterTab == KeyboardPreview.TAB_ENGLISH;
                splitHolder = null;
                balancedHolder = null;
                if (ko) buildKoreanLayoutSection();
                if (en) buildEnglishLayoutSection();   // 영어·기호 자판의 상세 배열은 한글 자판과 따로 (따라갈 수도 있다)
                if (letterTab == KeyboardPreview.TAB_SYMBOLS) buildSymbolsLayoutSection();
                LinearLayout size = section(L.t("모양", "Look"));
                // 글자 키 높이는 세로·가로가 따로 정한다 (가로 모드는 더 낮게 줄일 수 있다).
                Prefs v = editorView();
                size.addView(own(sizeSlider(L.t("글자 키 높이", "Letter key height"), editingOwn() ? v.heightKey() : Prefs.KEYBOARD_HEIGHT, v::keyboardHeight,
                        editingOwn() ? Prefs.PROFILE_HEIGHT_MIN : 70, 140, 5, "%")));
                // 분리 키보드 섹션은 틀에 담아, 상세 배열에서 분리 키보드를 고르면 창을 다시 만들지 않고 그 자리에 채워 펼친다.
                splitHolder = new LinearLayout(this);
                splitHolder.setOrientation(LinearLayout.VERTICAL);
                list.addView(splitHolder, matchWrap());
                fillSplitHolder();
                // 자·모음 균형 배열 섹션도 같은 방식: 상세 배열에서 자·모음 균형 배열을 고르면 그 자리에 채워 펼친다 (세 자판 모두).
                {
                    balancedHolder = new LinearLayout(this);
                    balancedHolder.setOrientation(LinearLayout.VERTICAL);
                    list.addView(balancedHolder, matchWrap());
                    fillBalancedHolder();
                }
                if (ko) addKoreanInput(section(L.t("입력", "Input")));
                if (en) addEnglishInput(section(L.t("입력", "Input")));   // ⌫ 인식 범위는 ⌫ 키 설정에
                LinearLayout lp = section(L.t("길게 누르기", "Long press"));
                addLetterLongPress(lp);
                lp.addView(popupHintToggle());
                dubeolsikRow = null;
                if (en) section(L.t("한글 자모 힌트", "Korean letter hints")).addView(dubeolsikHintToggle());
                LinearLayout swipe = section(L.t("밀기", "Swipe"));
                swipe.addView(swipeDistanceSlider());
                addKeyboardSwipe(swipe);
                // Metro에는 카드가 없어 밀기 칸 카드 아래에 여백이 없다: 다른 항목 사이만큼 띄운다 (테마 화면의 타일 토글과 같다).
                LinearLayout.LayoutParams hlp = matchWrap();
                if (Metro.on) hlp.topMargin = Ui.dp(this, SettingsWidgets.METRO_TOGGLE_GAP_DP - 9);
                swipe.addView(swipeHintToggle(), hlp);
                swipe.addView(swipeSymbolRow());   // 밀어서 기호 입력 (밀기 섹션 맨 아래)
                addKeyPageNote(KeyboardPreview.areaName(areaId, letterTab), "키를");
                buildPad(areaId);
                break;
            }
            case KeyboardPreview.AREA_MIDDLE:
                // 분리 키보드의 가운데 공간: 밀어서 커서 이동과 그 속도.
                buildSplitArea(KeyboardPreview.AREA_MIDDLE);
                break;
            default: {
                // 기능키 전체에 걸리는 것만 둔다. 스페이스바·⌫·기호 키·🌐︎처럼 키 하나에 매인 설정은 '키' 페이지의 그 키에 있다.
                LinearLayout fn = section(L.t("모양", "Look"));
                Prefs v = editorView();   // 기능키 높이는 세로·가로가 따로 정한다
                fn.addView(own(sizeSlider(L.t("기능키 높이", "Function key height"), editingOwn() ? v.fnRowHeightKey() : Prefs.FN_ROW_HEIGHT, v::fnRowHeight,
                        Prefs.FN_ROW_HEIGHT_MIN, Prefs.FN_ROW_HEIGHT_MAX, 5, "%")));
                addFunctionKeyLayout(fn);
                if (anySplit()) buildSplitArea(KeyboardPreview.AREA_FUNCTION);
                LinearLayout swipe = section(L.t("길게 누르기·밀기", "Long press · Swipe"));
                swipe.addView(fnLongPressSlider());
                swipe.addView(fnSwipeDistanceSlider());
                addKeyPageNote(L.t("기능키", "Function keys"), "키를");
                buildPad(areaId);
                break;
            }
        }
    }

    /** 한글·영어·기호 자판 탭 버튼 줄 (글자 키를 고른 동안 미리보기 안쪽 위에 뜬다). */
    private LinearLayout editorTabs;
    /** 글자 키 창을 만들 자판 (KeyboardPreview.TAB_*): 창을 열 때 미리보기의 탭, 설정 검색 목록을 만들 때는 자판마다. */
    private int letterTab = KeyboardPreview.TAB_KOREAN;

    /**
     * 편집 창을 내려 닫고 목록으로 돌아간다 (창에서 바꾼 값이 있으면 다 내려간 뒤 목록을 다시 만든다).
     * 미리보기는 가운데로 가져왔던 영역을 제자리로 돌리고 흐림을 걷는다.
     */
    private void closeKeyPanel() {
        shownSelection = null;
        if (!panelOpen()) {
            if (editorPreview != null) editorPreview.select(null);
            return;
        }
        // 창을 닫을 때는 미리보기를 고른 모습 그대로 내린다 (고른 것은 다 내려간 뒤 slidePreview가 푼다).
        setPanelBack(false);
        setPreviewSplit(false);   // 창이 내려가는 동안 미리보기도 실제 크기로 돌아간다
        sheet.close(() -> {
            // 창이 다 내려가면 미리보기도 내려 목록만 남긴다 (그사이 다시 열었으면 그대로 둔다).
            if (!panelOpen()) {
                previewIdle = true;
                slidePreview(true);
                updatePreviewHideButton();
            }
            rebuildOverviewIfStale();
        });
    }

    /** 편집 창에서 바꾼 값이 있으면 목록을 다시 만든다 (보던 자리는 그대로). */
    private void rebuildOverviewIfStale() {
        if (!overviewStale || overviewBox == null) return;
        overviewStale = false;
        int y = scrollView.getScrollY();
        overviewBox.removeAllViews();
        sizeSliders.clear();
        fillOverview(overviewBox);
        scrollView.post(() -> scrollView.scrollTo(0, y));
    }

    /** 뒤로 가기: 키·버튼 창이면 그 영역의 창으로 돌아가고, 영역 창이면 창을 닫는다. */
    private void sheetBack() {
        if (panelOpen()) sheet.back();
        else closeKeyPanel();
    }

    private void setPanelBack(boolean on) {
        if (Build.VERSION.SDK_INT < 33) return;
        android.window.OnBackInvokedDispatcher dispatcher = getOnBackInvokedDispatcher();
        if (on && panelBackCallback == null) {
            android.window.OnBackInvokedCallback cb = this::sheetBack;
            panelBackCallback = cb;
            dispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
        } else if (!on && panelBackCallback != null) {
            dispatcher.unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback) panelBackCallback);
            panelBackCallback = null;
        }
    }

    /** 키보드 사용자화의 '기본값으로 되돌리기': 되돌릴 묶음을 고른다 (모두 한꺼번에 지우지 않게). */
    private View editorResetButton() {
        TextView b = ResetDialog.button(this, L.t("키보드 사용자화", "Customize keyboard"), () -> { });
        b.setOnClickListener(v -> {
            String[][] groups = Prefs.editorResetChoices();
            String[] names = new String[groups.length];
            boolean[] checked = new boolean[names.length];
            for (int i = 0; i < names.length; i++) names[i] = groups[i][1];
            AppDialog[] dialog = new AppDialog[1];
            dialog[0] = AppTheme.dialogBuilder(this)
                    .setTitle(L.t("기본값으로 되돌릴 설정", "Settings to reset"))
                    .setMultiChoiceItems(names, checked, (d, which, on) -> {
                        checked[which] = on;
                        boolean any = false;
                        for (boolean c : checked) any |= c;
                        dialog[0].getButton(AppDialog.BUTTON_POSITIVE).setEnabled(any);
                    })
                    .setPositiveButton(L.t("되돌리기", "Reset"), (d, w) -> {
                        // 세로·가로가 따로 정하는 값은 지금 편집하는 방향의 값만 되돌린다.
                        for (int i = 0; i < checked.length; i++) if (checked[i]) editorView().resetEditorScopeInView(groups[i][0]);
                        importGeneration++;   // 뒤에 쌓인 설정 화면도 돌아오면 기본값으로 다시 그린다
                        recreateQuietly(false);
                        Toast.makeText(this, L.t("기본값으로 되돌렸습니다", "Restored defaults"), Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton(L.t("취소", "Cancel"), null)
                    .show();
            dialog[0].getButton(AppDialog.BUTTON_POSITIVE).setEnabled(false);
        });
        return b;
    }

    /** 키 모양: 글자 크기, 곡률, 키 간격, 그림자, 누름 미리보기. 글자 키 높이는 글자 키 영역 창에, 여백은 미리보기의 키보드·여백 페이지에 있다. */
    private void buildLook() {
        LinearLayout look = section(L.t("키 모양", "Key look"));
        // 키 글자 크기는 세로·가로가 따로 정한다 (가로 모드는 더 작게 줄일 수 있다).
        Prefs v = editorView();
        look.addView(own(slider(L.t("키 글자 크기", "Key text size"), editingOwn() ? v.textSizeKey() : Prefs.KEY_TEXT_SIZE, v.keyTextSize(),
                editingOwn() ? Prefs.PROFILE_HEIGHT_MIN : 70, 140, 5, "%")));
        boolean custom = prefs.customThemeOn();
        View radiusRow = slider(L.t("키 곡률", "Key corner radius"), Prefs.KEY_RADIUS, prefs.keyRadiusDp(), 0, 24, 1, "dp");
        if (prefs.metro() || custom) {
            // Metro UI는 키 모서리가 늘 각져 있고, 내 테마는 테마가 곡률을 정한다. 저장된 값은 그대로 두고 흐리게 막아 둔다.
            setEnabledDeep(radiusRow, false);
            radiusRow.setAlpha(0.38f);
        }
        look.addView(radiusRow);
        if (custom) {
            look.addView(note(L.t("내 테마를 쓰는 동안 키 곡률과 그림자는 테마 화면의 테마 편집에서 정합니다.",
                    "While you use one of your themes, key corner radius and shadow are set in the theme editor (Theme screen).")));
        }
        look.addView(slider(L.t("키 사이 좌우 간격", "Horizontal key gap"), Prefs.KEY_GAP_X, prefs.keyGapXDp(), 0, 12, 1, "dp"));
        look.addView(slider(L.t("키 사이 상하 간격", "Vertical key gap"), Prefs.KEY_GAP_Y, prefs.keyGapYDp(), 0, 20, 1, "dp"));
        View shadowStrength = subGroup(slider(L.t("그림자 세기", "Shadow strength"), Prefs.KEY_SHADOW_STRENGTH, prefs.keyShadowStrength(), 10, 100, 5, "%"));
        if (custom) {
            View row = toggle(L.t("키 그림자", "Key shadow"), L.t("내 테마의 그림자를 씁니다.", "Uses your theme's shadow."),
                    prefs.keyShadow(), on -> { });
            disableToggle(row);
            look.addView(row);
        } else if (prefs.neumorphism() || prefs.metro() || prefs.nothing()) {
            // Neumorphism·Metro 디자인이 키 그림자 대신 쓰이고 Nothing에는 그림자가 없으므로, 저장된 값은 그대로 두고 꺼진 모양으로
            // 흐리게 막아 둔다.
            View row = toggle(L.t("키 그림자", "Key shadow"), prefs.metro()
                    ? L.t("Metro 모드에서는 사용할 수 없습니다.", "Not available in Metro mode.")
                    : prefs.nothing() ? L.t("Nothing 모드에서는 사용할 수 없습니다.", "Not available in Nothing mode.")
                    : L.t("Neumorphism 모드에서는 사용할 수 없습니다.", "Not available in Neumorphism mode."), false, on -> { });
            disableToggle(row);
            look.addView(row);
        } else {
            look.addView(toggle(L.t("키 그림자", "Key shadow"), L.t("키 아래에 그림자를 그려 입체감을 줍니다.", "Draws a shadow under the keys for depth."),
                    Prefs.KEY_SHADOW, prefs.keyShadow(), shadowStrength));
            look.addView(shadowStrength);
        }
        look.addView(toggle(L.t("키 누름 미리보기", "Key press popup"), L.t("누른 키를 말풍선으로 크게 보여 줍니다.", "Shows the pressed key enlarged in a popup."),
                Prefs.KEY_PREVIEW, prefs.keyPreview()));
    }

    /** 글자 키 창의 '길게 누르기 힌트'의 '힌트 위치' 줄 (다른 창이면 null). 밀기 힌트를 켜고 끄면 실제 자리가 바뀔 수 있어 다시 쓴다. */
    private SettingsWidgets.ValueRow popupHintRow;

    private void updatePopupHintRow() {
        if (popupHintRow != null) popupHintRow.set(Prefs.hintPositionNames()[prefs.popupHintPosition(hintLayout())]);
    }

    /** 글자 키 창에서 보고 있는 자판의 힌트 자판 (Prefs.HINT_LAYOUT_*): 길게 누르기·밀기 힌트 표시는 자판마다 따로 정한다. */
    private int hintLayout() {
        return letterTab == KeyboardPreview.TAB_ENGLISH ? Prefs.HINT_LAYOUT_ENGLISH
                : letterTab == KeyboardPreview.TAB_SYMBOLS ? Prefs.HINT_LAYOUT_SYMBOLS : Prefs.HINT_LAYOUT_KOREAN;
    }

    /**
     * '길게 누르기 힌트 표시' 스위치와, 켜져 있을 때만 보이는 '힌트 위치'·'글자 키 색과 같게'·'더 크게' 줄.
     * 켜고 끄기는 지금 창의 자판(한글·영어·기호)에만 걸리고, 저장은 예전처럼 '없애기'(popupHintHiddenKey)로 뒤집어 한다.
     * 위치·색·크기는 세 자판이 함께 쓴다.
     */
    private View popupHintToggle() {
        int hl = hintLayout();
        SettingsWidgets.ValueRow[] pos = new SettingsWidgets.ValueRow[1];
        pos[0] = widgets.valueRow(L.t("힌트 위치", "Hint position"), Prefs.hintPositionNames()[prefs.popupHintPosition(hl)], v ->
                pickHintPosition(p -> {
                    android.content.SharedPreferences.Editor e = prefs.raw().edit().putInt(Prefs.POPUP_HINT_POSITION, p);
                    // 두벌식 자모 힌트가 그 자리에 있으면 서로 자리를 바꾼다 (두 힌트가 겹치지 않게). 두벌식 자모 힌트는 영어 자판에만 있다.
                    if (prefs.dubeolsikHintPositionBase() == p) {
                        e.putInt(Prefs.DUBEOLSIK_HINT_POSITION, prefs.popupHintPosition(Prefs.HINT_LAYOUT_ENGLISH));
                    }
                    e.apply();
                    updatePopupHintRow();
                    updateDubeolsikRow();
                    refreshLayoutPreview();
                }));
        popupHintRow = pos[0];
        View keyColor = toggle(L.t("글자 키 색과 같게", "Same color as key text"), L.t("힌트를 흐린 색 대신 키 글자 색으로 표시합니다.", "Draws hints in the same color as the key text instead of a faded color."),
                prefs.popupHintKeyColor(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.POPUP_HINT_KEY_COLOR, on).apply();
                    refreshLayoutPreview();
                });
        View large = toggle(L.t("더 크게", "Larger"), L.t("힌트 글자를 더 크게 표시합니다.", "Draws hint characters larger."),
                prefs.popupHintLarge(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.POPUP_HINT_LARGE, on).apply();
                    refreshLayoutPreview();
                });
        View position = subGroup(pos[0].view, keyColor, large);
        boolean shown = !prefs.popupHintHidden(hl);
        position.setVisibility(shown ? View.VISIBLE : View.GONE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(toggle(L.t("길게 누르기 힌트 표시", "Show long-press hints"), L.t("길게 눌러 입력할 문자를 글자 키에 작게 표시합니다.", "Shows a small hint on letter keys for the characters you can type by long press."), shown, on -> {
            prefs.raw().edit().putBoolean(Prefs.popupHintHiddenKey(hl), !on).apply();
            Ui.setVisibleAnimated(position, on);
            updateDubeolsikRow();
            refreshLayoutPreview();
        }), matchWrap());
        box.addView(position, matchWrap());
        return box;
    }

    /**
     * '밀기 힌트 표시' 스위치와, 켜져 있을 때만 보이는 '글자 키 색과 같게'·'더 크게' 줄 (글자 키 창의 '밀기' 섹션 맨 아래).
     * 밀기 힌트는 키의 네 변 가운데를 쓰므로, 켜면 길게 누르기·두벌식 자모 힌트는 꼭짓점으로 옮겨 그린다 (Prefs).
     * 켜고 끄기는 지금 창의 자판(한글·영어·기호)에만 걸리고, 색·크기는 세 자판이 함께 쓴다.
     */
    private View swipeHintToggle() {
        int hl = hintLayout();
        View keyColor = toggle(L.t("글자 키 색과 같게", "Same color as key text"), L.t("밀기 힌트를 흐린 색 대신 키 글자 색으로 표시합니다.", "Draws swipe hints in the same color as the key text instead of a faded color."),
                prefs.swipeHintKeyColor(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.SWIPE_HINT_KEY_COLOR, on).apply();
                    refreshLayoutPreview();
                });
        View large = toggle(L.t("더 크게", "Larger"), L.t("밀기 힌트를 더 크게 표시합니다.", "Draws swipe hints larger."),
                prefs.swipeHintLarge(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.SWIPE_HINT_LARGE, on).apply();
                    refreshLayoutPreview();
                });
        View sub = subGroup(keyColor, large);
        boolean shown = prefs.swipeHint(hl);
        sub.setVisibility(shown ? View.VISIBLE : View.GONE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(toggle(L.t("밀기 힌트 표시", "Show swipe hints"),
                L.t("글자 키를 상하좌우로 밀 때 입력되는 문자를 키 가장자리에 작게 표시합니다. 켜면 길게 누르기 힌트는 꼭짓점에만 둘 수 있습니다.",
                        "Shows the characters you type by swiping a letter key up, down, left, or right small on that edge of the key. "
                        + "While this is on, the long-press hint can only go in a corner of the key."), shown, on -> {
            prefs.raw().edit().putBoolean(Prefs.swipeHintKey(hl), on).apply();
            Ui.setVisibleAnimated(sub, on);
            updatePopupHintRow();
            updateDubeolsikRow();
            refreshLayoutPreview();
        }), matchWrap());
        box.addView(sub, matchWrap());
        return box;
    }

    /**
     * 힌트 자리 고르는 창에서 다른 힌트가 쓰는 자리 (HintPositionPicker의 blocked): 밀기 힌트가 켜져 있으면 네 변 가운데에
     * 이 키(label)를 그 방향으로 밀어 입력할 글자를 흐리게 보이고 막는다. hintLayout: 밀기 힌트를 볼 자판 (Prefs.HINT_LAYOUT_*).
     */
    private String[] swipeHintBlocked(int hintLayout, boolean korean, String label) {
        String[] blocked = new String[8];
        if (!prefs.swipeHint(hintLayout)) return blocked;
        int[] dirs = {com.alternative_studios.newswipe.keyboard.Key.SWIPE_UP, com.alternative_studios.newswipe.keyboard.Key.SWIPE_RIGHT,
                com.alternative_studios.newswipe.keyboard.Key.SWIPE_DOWN, com.alternative_studios.newswipe.keyboard.Key.SWIPE_LEFT};   // 위·오른쪽·아래·왼쪽 가운데 (1·3·5·7)
        for (int i = 0; i < 4; i++) {
            String t = com.alternative_studios.newswipe.keyboard.SwipeCustom.get(prefs, korean, label, dirs[i]);
            if (t != null && t.codePointCount(0, t.length()) > 1) t = t.substring(0, t.offsetByCodePoints(0, 1));
            blocked[i * 2 + 1] = t != null ? t : "";
        }
        return blocked;
    }

    /** 영어 글자 키 창의 '두벌식 자모 힌트 위치' 줄 (다른 창이면 null). 길게 누르기·밀기 힌트를 바꾸면 실제 자리가 바뀔 수 있어 다시 쓴다. */
    private SettingsWidgets.ValueRow dubeolsikRow;

    private void updateDubeolsikRow() {
        if (dubeolsikRow != null) dubeolsikRow.set(Prefs.hintPositionNames()[prefs.dubeolsikHintPosition()]);
    }

    /** '두벌식 자모 힌트 표시' 스위치와, 켜져 있을 때만 보이는 '힌트 위치'·'글자 키 색과 같게'·'더 크게' 줄 (영어 글자 키 창). */
    private View dubeolsikHintToggle() {
        SettingsWidgets.ValueRow[] pos = new SettingsWidgets.ValueRow[1];
        pos[0] = widgets.valueRow(L.t("힌트 위치", "Hint position"), Prefs.hintPositionNames()[prefs.dubeolsikHintPosition()], v ->
                pickDubeolsikHintPosition(p -> {
                    prefs.raw().edit().putInt(Prefs.DUBEOLSIK_HINT_POSITION, p).apply();
                    updateDubeolsikRow();
                    refreshLayoutPreview();
                }));
        dubeolsikRow = pos[0];
        View keyColor = toggle(L.t("글자 키 색과 같게", "Same color as key text"), L.t("두벌식 자모 힌트를 흐린 색 대신 키 글자 색으로 표시합니다.", "Draws Dubeolsik hints in the same color as the key text instead of a faded color."),
                prefs.dubeolsikHintKeyColor(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.DUBEOLSIK_HINT_KEY_COLOR, on).apply();
                    refreshLayoutPreview();
                });
        View large = toggle(L.t("더 크게", "Larger"), L.t("두벌식 자모 힌트를 더 크게 표시합니다.", "Draws Dubeolsik hints larger."),
                prefs.dubeolsikHintLarge(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.DUBEOLSIK_HINT_LARGE, on).apply();
                    refreshLayoutPreview();
                });
        View position = subGroup(pos[0].view, keyColor, large);
        boolean shown = prefs.dubeolsikHint();
        position.setVisibility(shown ? View.VISIBLE : View.GONE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(toggle(L.t("두벌식 자모 힌트 표시", "Show Dubeolsik hints"),
                L.t("두벌식에서 같은 자리의 한글 자모(q → ㅂ, a → ㅁ)를 영어 글자 키에 작게 표시합니다. Shift를 누르면 쌍자음·ㅒ·ㅖ로 바뀝니다.", "Shows the Korean letter in the same spot on the Dubeolsik layout (q → ㅂ, a → ㅁ) small on English letter keys. With Shift, it changes to the double consonant, ㅒ or ㅖ."), shown, on -> {
            prefs.raw().edit().putBoolean(Prefs.DUBEOLSIK_HINT, on).apply();
            Ui.setVisibleAnimated(position, on);
            refreshLayoutPreview();
        }), matchWrap());
        box.addView(position, matchWrap());
        return box;
    }

    /**
     * 두벌식 자모 힌트의 자리를 고르는 창. 길게 누르기 힌트가 보이면 그 자리는 막아 두고 그 힌트 글자를 흐리게 보여 준다.
     * 밀기 힌트가 켜져 있으면 네 변 가운데도 막는다.
     */
    private void pickDubeolsikHintPosition(java.util.function.IntConsumer onPick) {
        int current = prefs.dubeolsikHintPosition();
        String[] blocked = swipeHintBlocked(Prefs.HINT_LAYOUT_ENGLISH, false, "r");
        boolean popupBlocked = !prefs.popupHintHidden(Prefs.HINT_LAYOUT_ENGLISH);
        if (popupBlocked) blocked[prefs.popupHintPosition(Prefs.HINT_LAYOUT_ENGLISH)] = "4";
        AppDialog[] dialog = new AppDialog[1];
        HintPositionPicker picker = new HintPositionPicker(this,
                KeyboardTheme.of(this), accentColor, onAccentColor,
                "r", "ㄱ", L.t("두벌식 자모 힌트 위치", "Dubeolsik hint position"), current, blocked, p -> {
                    if (dialog[0] != null) dialog[0].dismiss();
                    if (p != current) onPick.accept(p);
                });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        box.addView(picker, matchWrap());
        dialog[0] = AppTheme.dialogBuilder(this)
                .setTitle(L.t("두벌식 자모 힌트 위치", "Dubeolsik hint position"))
                .setMessage(prefs.swipeHint(Prefs.HINT_LAYOUT_ENGLISH)
                        ? L.t("힌트를 표시할 자리를 누르세요. 밀기 힌트를 켜 두면 꼭짓점에만 둘 수 있고, 길게 누르기 힌트가 있는 자리는 고를 수 없습니다.",
                                "Tap where to show the hint. While swipe hints are shown, it can only go in a corner, and the spot with the long-press hint can't be chosen.")
                        : !popupBlocked ? L.t("힌트를 표시할 자리를 누르세요.", "Tap where to show the hint.")
                        : L.t("힌트를 표시할 자리를 누르세요. 길게 누르기 힌트가 있는 자리는 고를 수 없습니다.", "Tap where to show the hint. Spots with a long-press character hint can't be chosen."))
                .setView(box)
                .setNeutralButton(L.t("기본값", "Default"), (d, w) -> {
                    // 기본 자리(왼쪽 아래)가 길게 누르기 힌트 자리면 Prefs가 맞은편(오른쪽 위)에 그린다.
                    prefs.raw().edit().putInt(Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_BOTTOM_LEFT).apply();
                    updateDubeolsikRow();
                    refreshLayoutPreview();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    /**
     * 길게 누르기 힌트의 자리를 고르는 창: 키 그림에서 여덟 곳 가운데 하나를 누르면 바로 정하고 닫는다.
     * 밀기 힌트가 켜져 있으면 네 변 가운데는 막고 꼭짓점 네 곳에서만 고른다.
     */
    private void pickHintPosition(java.util.function.IntConsumer onPick) {
        int hl = hintLayout();
        int current = prefs.popupHintPosition(hl);
        AppDialog[] dialog = new AppDialog[1];
        HintPositionPicker picker = new HintPositionPicker(this,
                KeyboardTheme.of(this), accentColor, onAccentColor, "ㄱ", "ㄲ",
                L.t("길게 누르기 힌트 위치", "Long-press hint position"), current, swipeHintBlocked(hl, true, "ㄱ"), p -> {
                    if (dialog[0] != null) dialog[0].dismiss();
                    if (p != current) onPick.accept(p);
                });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        box.addView(picker, matchWrap());
        dialog[0] = AppTheme.dialogBuilder(this)
                .setTitle(L.t("힌트 위치", "Hint position"))
                .setMessage(prefs.swipeHint(hl)
                        ? L.t("힌트를 표시할 자리를 누르세요. 밀기 힌트를 켜 두면 꼭짓점에만 둘 수 있습니다.",
                                "Tap where to show the hint. While swipe hints are shown, it can only go in a corner.")
                        : L.t("힌트를 표시할 자리를 누르세요.", "Tap where to show the hint."))
                .setView(box)
                .setNeutralButton(L.t("기본값", "Default"), (d, w) -> {
                    if (current != Prefs.HINT_POS_TOP_RIGHT) onPick.accept(Prefs.HINT_POS_TOP_RIGHT);
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    // ---- 목록과 영역 편집 창이 함께 쓰는 항목 (같은 설정이 두 곳에 보여도 이름·설명이 어긋나지 않게 한곳에서 만든다)

    private View numberHintToggle() {
        return toggle(L.t("숫자 키 힌트 없애기", "Hide number key hints"), L.t("숫자 키에 길게 누르기 힌트를 표시하지 않습니다.", "Hides the long-press character hints on number keys."),
                Prefs.NUMBER_HINT_HIDDEN, prefs.numberHintHidden());
    }

    /** 맨 아래 줄 기능키의 순서·유무와 격자 정렬. */
    private void addFunctionKeyLayout(LinearLayout c) {
        c.addView(button(L.t("기능키 사용자화", "Customize function keys"), v -> startActivity(new Intent(this, BottomKeysEditorActivity.class))));
        c.addView(note(L.t("맨 아래 줄에 표시할 기능키와 순서를 정합니다.", "Changes the order and visibility of the function keys in the bottom row.")));
        // 바꾸면 미리보기도 바로 다시 그린다. '상세 배열 폭에 맞추기'는 격자 정렬을 켰을 때만 보인다.
        View detail = subGroup(toggle(L.t("상세 배열 폭에 맞추기", "Match advanced layout widths"),
                L.t("상세 배열을 쓸 때 기능키 폭을 바로 위 글자 키 폭에 맞춥니다.",
                        "When using an advanced layout, matches each function key's width to the letter keys above it."),
                prefs.gridDetail(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.GRID_DETAIL, on).apply();
                    refreshLayoutPreview();
                }));
        detail.setVisibility(prefs.gridLayout() ? View.VISIBLE : View.GONE);
        c.addView(toggle(L.t("격자 정렬", "Grid alignment"), gridDesc(), prefs.gridLayout(), on -> {
            prefs.raw().edit().putBoolean(Prefs.GRID_LAYOUT, on).apply();
            Ui.setVisibleAnimated(detail, on);
            refreshLayoutPreview();
        }));
        c.addView(detail);
    }

    /** 쌍자음·이중모음 입력 방식의 이름 (INPUT_MODE_BITS 차례). 첫 시작 가이드의 한글 자판 화면도 쓴다. */
    static String[] inputModes() {
        return new String[]{L.t("아래로 밀기", "Swipe down"), L.t("두 번 누르기", "Double tap"), L.t("길게 누르기", "Long press")};
    }

    static final int[] INPUT_MODE_BITS = {Prefs.INPUT_SWIPE, Prefs.INPUT_TAP, Prefs.INPUT_LONG};

    /** 고른 입력 방식들을 줄 옆에 보일 글 (아래로 밀기, 길게 누르기). */
    private static String inputModesText(int modes) {
        java.util.List<String> names = new java.util.ArrayList<>();
        String[] all = inputModes();
        for (int i = 0; i < all.length; i++) if ((modes & INPUT_MODE_BITS[i]) != 0) names.add(all[i]);
        return String.join(", ", names);
    }

    /** 한글 글자 키의 입력 동작: 쌍자음·이중모음 입력 방식 (아래로 밀기·두 번 누르기·길게 누르기, 여럿 고를 수 있다). */
    private void addKoreanInput(LinearLayout input) {
        View doubleTapTime = subGroup(
                slider(L.t("쌍자음 인식 시간", "Double consonant tap window"), Prefs.DOUBLE_TAP_CONSONANT_MS, prefs.doubleTapConsonantMs(),
                        80, 500, 10, "ms"),
                note(L.t("이 시간 안에 두 번 눌러야 쌍자음이 됩니다. 짧게 하면 '학교'가 '하꾜'로 입력되는 일이 줄지만, 쌍자음은 더 빨리 눌러야 합니다.", "The second tap must come within this time to make a double consonant. Lower values make '학교' turn into '하꾜' less often, but you need to tap faster for double consonants.")));
        doubleTapTime.setVisibility((prefs.consonantInputModes() & Prefs.INPUT_TAP) != 0 || harvesting ? View.VISIBLE : View.GONE);
        SettingsWidgets.ValueRow[] consonant = new SettingsWidgets.ValueRow[1];
        String consonantTitle = L.t("쌍자음 입력", "Double consonant input");
        consonant[0] = widgets.valueRow(consonantTitle, inputModesText(prefs.consonantInputModes()), v ->
                pickInputModes(consonantTitle, prefs.consonantInputModes(), modes -> {
                    prefs.setConsonantInputModes(modes);
                    consonant[0].set(inputModesText(prefs.consonantInputModes()));
                    Ui.setVisibleAnimated(doubleTapTime, (modes & Prefs.INPUT_TAP) != 0);
                    refreshLayoutPreview();
                }));
        input.addView(consonant[0].view);
        input.addView(doubleTapTime);
        SettingsWidgets.ValueRow[] vowel = new SettingsWidgets.ValueRow[1];
        String vowelTitle = L.t("이중모음 입력", "Y-vowel input");
        vowel[0] = widgets.valueRow(vowelTitle, inputModesText(prefs.vowelInputModes()), v ->
                pickInputModes(vowelTitle, prefs.vowelInputModes(), modes -> {
                    prefs.setVowelInputModes(modes);
                    vowel[0].set(inputModesText(prefs.vowelInputModes()));
                    refreshLayoutPreview();
                }));
        input.addView(vowel[0].view);
        input.addView(note(L.t("아래로 밀기: 키를 아래로 밀어 입력합니다 (ㄱ ↓ → ㄲ).\n두 번 누르기: 키를 두 번 눌러 입력합니다 (ㄱㄱ → ㄲ).\n길게 누르기: 키를 길게 눌러 입력합니다 (ㄱ… → ㄲ).",
                "Swipe down: swipe a key down (ㄱ ↓ → ㄲ) to type a double consonant or Y-vowel.\n"
                + "Double tap: tap a key twice (ㄱㄱ → ㄲ) to type a double consonant or Y-vowel.\n"
                + "Long press: hold a key (ㄱ… → ㄲ) to type a double consonant or Y-vowel.")));
    }

    /**
     * 쌍자음·이중모음 입력 방식을 체크박스로 고르는 대화상자. 다른 대화상자(백업에 담을 기록 등)처럼 체크박스를 직접 쌓는다.
     * 하나도 고르지 않으면 확인을 누를 수 없다.
     */
    private void pickInputModes(String title, int current, java.util.function.IntConsumer onPick) {
        Context dc = AppTheme.dialogContext(this);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 8));
        String[] names = inputModes();
        android.widget.CheckBox[] checks = new android.widget.CheckBox[names.length];
        AppDialog[] dialog = new AppDialog[1];
        for (int i = 0; i < names.length; i++) {
            checks[i] = exportCheck(dc, box, names[i]);
            checks[i].setChecked((current & INPUT_MODE_BITS[i]) != 0);
            checks[i].setOnCheckedChangeListener((btn, on) -> {
                boolean any = false;
                for (android.widget.CheckBox c : checks) any |= c.isChecked();
                if (dialog[0] != null) dialog[0].getButton(AppDialog.BUTTON_POSITIVE).setEnabled(any);
            });
        }
        dialog[0] = AppTheme.accentBuilder(dc)
                .setTitle(title)
                .setView(box)
                .setPositiveButton(L.t("확인", "OK"), (d, w) -> {
                    int modes = 0;
                    for (int i = 0; i < checks.length; i++) if (checks[i].isChecked()) modes |= INPUT_MODE_BITS[i];
                    if (modes != 0) onPick.accept(modes);
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    /** 영어 글자 키의 입력 동작: 자동 대문자, 아래로 밀어 대문자, 이메일 입력란. */
    private void addEnglishInput(LinearLayout input) {
        input.addView(toggle(L.t("영어 자동 대문자", "English auto-capitalize"), L.t("문장의 첫 글자를 대문자로 씁니다.", "Capitalizes the first letter of each sentence."), Prefs.AUTO_CAP, prefs.autoCap()));
        input.addView(toggle(L.t("영어 자판 아래로 밀어 대문자 입력", "Swipe down for capitals"),
                L.t("영어 자판에서 글자 키를 아래로 밀면 대문자를 입력합니다. 켜면 키별 '아래로 밀기' 설정보다 우선합니다.", "On the English keyboard, swipe a letter key down to type its capital. When on, swipe down in each key's settings is fixed to the capital letter."),
                Prefs.ENGLISH_SWIPE_UPPER, prefs.englishSwipeUpper()));
        input.addView(toggle(L.t("이메일 입력란은 영어로 시작", "Start email fields in English"),
                L.t("이메일 주소나 아이디처럼 영어 입력이 필요한 칸에서는 영어 자판으로 시작하고, 칸을 벗어나면 원래 언어로 돌아갑니다. 웹 브라우저 주소창은 제외합니다.", "Starts with the English keyboard on email address fields and fields where the app asks for English (such as usernames), then returns to the previous language when you leave. The browser address bar is not changed, since it is also used for search."),
                Prefs.ENGLISH_FIELDS, prefs.englishFields()));
    }

    /** 글자 키 길게 누르기 시간 (길게 눌러 기호 입력과 연속 입력이 함께 쓴다. 무엇을 할지는 키마다 정한다). */
    private void addLetterLongPress(LinearLayout c) {
        c.addView(slider(L.t("문자 길게 누르기 시간", "Character long-press delay"), Prefs.LONG_PRESS_MS, prefs.longPressMs(), 100, 800, 20, "ms"));
    }

    /** 모든 기능키(⌫·기호 키·🌐︎·Shift 키·엔터 키·Fn 키 등)가 같은 시간을 쓴다. */
    private View fnLongPressSlider() {
        return slider(L.t("기능키 길게 누르기 시간", "Function key long-press delay"), Prefs.DELETE_PRESS_MS, prefs.deletePressMs(), 200, 800, 50, "ms");
    }

    private View swipeDistanceSlider() {
        return slider(L.t("미는 거리", "Swipe distance"), Prefs.SWIPE_THRESHOLD, prefs.swipeThresholdDp(), 12, 48, 2, "dp");
    }

    private View fnSwipeDistanceSlider() {
        return slider(L.t("기능키 미는 거리", "Function key swipe distance"), Prefs.FN_SWIPE_THRESHOLD, prefs.fnSwipeThresholdDp(), 12, 48, 2, "dp");
    }

    /** 키보드 밀기(한 손가락·두 손가락). */
    private void addKeyboardSwipe(LinearLayout board) {
        board.addView(KeyboardSwipeCards.create(this, prefs, this::markItem));
    }

    /** 위로 밀어서 추천 단어 입력의 방식 이름 (Prefs.PICK_* 차례). */
    private static String[] pickSwipeModes() {
        return new String[]{L.t("없음", "None"), L.t("글자 키", "Letter keys"), L.t("스페이스바", "Space bar")};
    }

    private static String pickSwipeNote(int mode) {
        return mode == Prefs.PICK_SPACE
                ? L.t("추천 단어가 있을 때 스페이스바의 왼쪽·가운데·오른쪽에서 위로 밀면 첫째·둘째·셋째 추천 단어를 입력합니다. 이때는 스페이스바 위로 밀기 기능보다 우선합니다.",
                        "When suggestions are shown, swipe up from the left, center, or right of the space bar to type the first, second, or third suggestion. "
                        + "This takes the place of the space bar's swipe-up action while suggestions are shown.")
                : L.t("추천 단어가 있을 때 자판의 왼쪽·가운데·오른쪽 글자 키를 위로 밀면 첫째·둘째·셋째 추천 단어를 입력합니다. 위로 밀기 글자가 정해진 키는 그 글자를 입력합니다.",
                        "When suggestions are shown, swipe up on a letter key on the left, center, or right of the keyboard to type the first, second, or third suggestion. "
                        + "Keys with a swipe-up character still type that character.");
    }

    /**
     * 글자 키 '밀기'의 '밀어서 기호 입력' (사용 안 함·위로 밀기·아래로 밀기). 고르면 글자 키를 그 방향으로 밀어 길게 누르기의
     * 첫 번째 기호를 입력한다. 설명에는 같은 방향을 쓰는 다른 기능(쌍자음·이중모음 밀기, 대문자 밀기)과
     * 겹칠 때의 안내가 붙고, 같은 창에서 그 기능을 바꾸면 설명도 바로 바뀐다.
     */
    private View swipeSymbolRow() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView desc = note(SwipeSymbolNote.text(prefs, prefs.swipeSymbolMode()));
        desc.setVisibility(prefs.swipeSymbolMode() == Prefs.SWIPE_SYMBOL_OFF ? View.GONE : View.VISIBLE);
        SettingsWidgets.ValueRow[] row = new SettingsWidgets.ValueRow[1];
        row[0] = widgets.dropdownRow(L.t("밀어서 기호 입력", "Swipe for symbols"), SwipeSymbolNote.modes()[prefs.swipeSymbolMode()], v ->
                DropdownMenu.of(v, SwipeSymbolNote.modes(), prefs.swipeSymbolMode()).defaultIndex(Prefs.SWIPE_SYMBOL_OFF).show(i -> {
                    prefs.raw().edit().putInt(Prefs.SWIPE_SYMBOL, i).apply();
                    row[0].set(SwipeSymbolNote.modes()[i]);
                    desc.setText(SwipeSymbolNote.text(prefs, i));
                    Ui.setVisibleAnimated(desc, i != Prefs.SWIPE_SYMBOL_OFF);
                    refreshLayoutPreview();
                }));
        box.addView(row[0].view);
        box.addView(desc);
        // 같은 창의 쌍자음·이중모음 입력, 대문자 밀기를 바꾸면 겹침 안내를 다시 쓴다.
        // (SharedPreferences는 듣는 쪽을 약하게 쥐므로 이 상자가 붙어 있는 동안 상자의 리스너가 붙든다.)
        android.content.SharedPreferences.OnSharedPreferenceChangeListener listener = (sp, key) -> {
            int mode = prefs.swipeSymbolMode();
            if (mode != Prefs.SWIPE_SYMBOL_OFF) desc.setText(SwipeSymbolNote.text(prefs, mode));
        };
        box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                prefs.raw().registerOnSharedPreferenceChangeListener(listener);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                prefs.raw().unregisterOnSharedPreferenceChangeListener(listener);
            }
        });
        return box;
    }

    /** 단어 추천의 하위 항목: 위로 밀어서 추천 단어 입력 (없음·글자 키 위로 밀기·스페이스바 위로 밀기). */
    private View pickSwipeRow() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int mode = prefs.swipePickMode();
        TextView desc = note(pickSwipeNote(mode));
        desc.setVisibility(mode == Prefs.PICK_NONE ? View.GONE : View.VISIBLE);
        SettingsWidgets.ValueRow[] row = new SettingsWidgets.ValueRow[1];
        row[0] = widgets.dropdownRow(L.t("위로 밀어서 추천 단어 입력", "Swipe up to pick suggestions"), pickSwipeModes()[mode], v ->
                DropdownMenu.of(v, pickSwipeModes(), prefs.swipePickMode()).defaultIndex(Prefs.PICK_NONE).show(i -> {
                    prefs.raw().edit().putInt(Prefs.SWIPE_PICK_MODE, i).apply();
                    row[0].set(pickSwipeModes()[i]);
                    desc.setText(pickSwipeNote(i));
                    Ui.setVisibleAnimated(desc, i != Prefs.PICK_NONE);
                }));
        box.addView(row[0].view);
        box.addView(desc);
        return box;
    }

    /** 이모지 창의 이모지 크기 (기본·크게·더 크게). 고르면 아래 견본 글자도 같은 크기로 바뀐다. */
    private View emojiSizeRow() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        TextView t = new TextView(this);
        t.setText(L.t("이모지 크기", "Emoji size"));
        t.setTextColor(textColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        markItem(t, box);
        box.addView(t);
        TextView sample = new TextView(this);
        sample.setText("😀 😍 👍 🎉");
        sample.setGravity(Gravity.CENTER);
        sample.setTextSize(TypedValue.COMPLEX_UNIT_SP, com.alternative_studios.newswipe.emoji.EmojiPanel.textSp(prefs.emojiSize()));
        box.addView(choiceRowNow(new String[]{L.t("기본", "Default"), L.t("크게", "Large"), L.t("더 크게", "Larger")}, prefs.emojiSize(), i -> {
            prefs.raw().edit().putInt(Prefs.EMOJI_SIZE, i).apply();
            sample.setTextSize(TypedValue.COMPLEX_UNIT_SP, com.alternative_studios.newswipe.emoji.EmojiPanel.textSp(i));
        }));
        LinearLayout.LayoutParams slp = matchWrap();
        slp.topMargin = Ui.dp(this, 6);
        box.addView(sample, slp);
        return box;
    }

    /** 한글 자판 배열: 배열 고르기와 설명, 상세 배열 (사용 안 함·자·모음 균형 배열·분리 키보드)과 그 하위 항목. */
    private void buildKoreanLayoutSection() {
        LinearLayout korean = section(L.t("한글 자판 배열", "Korean layout"));
        String[] koreanLayouts = {Prefs.KOREAN_LAYOUT_DUBEOLSIK, Prefs.KOREAN_LAYOUT_8, Prefs.KOREAN_LAYOUT_D7};
        int selected = prefs.koreanDubeolsik() ? 0 : prefs.koreanD7() ? 2 : 1;
        // 배열을 고르면 화면을 다시 만들지 않고 안내문·토글·미리보기를 그 자리에서 바꾼다 (선택 버튼의 스프링이 끊기지 않게).
        TextView layoutNote = note(layoutNoteText());
        LinearLayout choices = choiceRowNow(new String[]{L.t("두벌식", "Dubeolsik"), L.t("단모음", "Danmoeum"), L.t("NewSwipe 단모음", "NewSwipe Danmoeum")}, selected,
                i -> {
                    prefs.setKoreanLayout(koreanLayouts[i]);
                    layoutNote.setText(layoutNoteText());
                    if (detailRefresh != null) detailRefresh.run();
                    // 균형 배열·분리 키보드의 묶음 폭·위치는 배열마다 따로 저장하므로 고른 배열의 것으로 다시 채운다.
                    if (detailLayout() == Prefs.DETAIL_BALANCED) fillBalancedHolder();
                    if (letterView().profileSplit()) fillSplitHolder();
                    refreshLayoutPreview();
                });
        korean.addView(choices);
        korean.addView(layoutNote);
        addDetailLayout(korean);
    }

    /** 영어 글자 키 창의 '영어 자판 배열' 섹션: 한글 자판과 따로 정하는 상세 배열 (한글 자판 따라가기·사용 안 함·균형 배열·분리 키보드). */
    private void buildEnglishLayoutSection() {
        addDetailLayout(section(L.t("영어 자판 배열", "English layout")));
    }

    /** 기호 글자 키 창의 '기호 자판 배열' 섹션: 한글 자판과 따로 정하는 상세 배열 (영어 자판과 같다). */
    private void buildSymbolsLayoutSection() {
        addDetailLayout(section(L.t("기호 자판 배열", "Symbols layout")));
    }

    /** 한글 자판 배열을 바꿨을 때 상세 배열 줄·하위 토글·설명을 그 배열에 맞추는 일 (한글 글자 키 창에서만). */
    private Runnable detailRefresh;

    /**
     * 글자 키 창의 '상세 배열' 줄과 그 하위 항목·설명을 card에 더한다. 한글 자판과 영어 자판이 따로 정하고(letterView),
     * 키보드(세로·가로·폴더블 내부 화면 세로·가로)마다도 따로 정한다.
     * 분리 키보드의 하위 항목(좌·우 균형 배열 또는 자·모음 분리 배열)은 두벌식이 아닌 한글 자판에만 있다.
     */
    private void addDetailLayout(LinearLayout card) {
        int board = letterBoard();
        // 하위 토글의 값과 이름이 분리 키보드 사용 여부·배열에 따라 달라지므로 보일 때마다 새로 만든다.
        LinearLayout splitSub = new LinearLayout(this);
        splitSub.setOrientation(LinearLayout.VERTICAL);
        splitSub.setLayoutParams(matchWrap());
        Runnable fillSplitSub = () -> {
            splitSub.removeAllViews();
            if (!splitSubShown()) return;
            splitSub.addView(subGroup(own(splitArrangeToggle(letterView(), letterView().splitReachColumnKey(), () -> {
                if (editorPreview != null) editorPreview.refresh();
                refreshLayoutPreview();
            }))));
        };
        fillSplitSub.run();
        splitSub.setVisibility(splitSubShown() ? View.VISIBLE : View.GONE);
        // 상세 배열 아래의 설명: 고른 배열의 것만 보인다 ('사용 안 함'이면 감춘다).
        // 글에 위아래 여백이 있어 여백 없는 틀(fold)로 감싸 그 틀을 펼치고 접는다 (하위 항목과 같은 까닭).
        TextView detailNote = note(detailNoteText(detailLayout(), board));
        View detailNoteBox = fold(detailNote);
        detailNoteBox.setVisibility(detailLayout() == Prefs.DETAIL_NONE ? View.GONE : View.VISIBLE);
        SettingsWidgets.ValueRow[] detail = new SettingsWidgets.ValueRow[1];
        detail[0] = widgets.dropdownRow(L.t("상세 배열", "Advanced layout"), detailName(detailLayout()), v ->
                pickDetailLayout(v, mode -> {
                    editorView().setDetailMode(board, mode);   // 상세 배열은 자판·키보드마다 따로
                    detail[0].set(detailName(mode));
                    showDetailNote(detailNoteBox, detailNote, mode, board);
                    if (balancedHolder != null) {
                        if (mode == Prefs.DETAIL_BALANCED) {
                            fillBalancedHolder();
                            balancedHolder.setVisibility(View.GONE);
                            Ui.setVisibleAnimated(balancedHolder, true);
                        } else {
                            Ui.setVisibleAnimated(balancedHolder, false);
                        }
                    }
                    if (splitSubShown()) {
                        fillSplitSub.run();
                        splitSub.setVisibility(View.GONE);
                        Ui.setVisibleAnimated(splitSub, true);
                    } else {
                        Ui.setVisibleAnimated(splitSub, false);
                    }
                    if (splitHolder != null) {
                        if (mode == Prefs.DETAIL_SPLIT) {
                            fillSplitHolder();
                            splitHolder.setVisibility(View.GONE);
                            Ui.setVisibleAnimated(splitHolder, true);
                        } else {
                            Ui.setVisibleAnimated(splitHolder, false);
                        }
                    }
                    refreshLayoutPreview();
                }));
        detailRefresh = board != Prefs.BOARD_KOREAN ? null : () -> {
            // 예전에 배열마다 저장한 균형 배열 값이 남아 있으면 배열에 따라 달라질 수 있으므로 상세 배열을 다시 맞춘다.
            detail[0].set(detailName(detailLayout()));
            showDetailNote(detailNoteBox, detailNote, detailLayout(), Prefs.BOARD_KOREAN);
            // 하위 토글은 배열마다 이름이 달라 (두벌식은 없음) 고른 배열의 것으로 다시 만든다.
            if (splitSubShown()) fillSplitSub.run();
            Ui.setVisibleAnimated(splitSub, splitSubShown());
        };
        card.addView(own(detail[0].view));
        detailRow = detail[0].view;
        // 하위 항목(좌·우 균형 배열·자·모음 분리 배열)이 상세 배열 바로 아래, 설명은 그 아래.
        card.addView(splitSub);
        card.addView(detailNoteBox);
    }

    /**
     * 편집하는 키보드에서 한글·영어 자판 중 하나라도 분리 키보드를 쓰는지: 분리 키보드에만 있는 도구 막대·기능키 항목
     * (묶음 좌우 따라가기, 스페이스바 잇기 등)을 보인다. 이 항목들은 두 자판이 함께 쓴다.
     */
    private boolean anySplit() {
        return editorView().koreanView().profileSplit() || editorView().englishView().profileSplit()
                || editorView().symbolsView().profileSplit();
    }

    /** 글자 키 창이 편집하는 자판 (Prefs.BOARD_*): 한글·영어·기호. */
    private int letterBoard() {
        return letterTab == KeyboardPreview.TAB_ENGLISH ? Prefs.BOARD_ENGLISH
                : letterTab == KeyboardPreview.TAB_SYMBOLS ? Prefs.BOARD_SYMBOLS : Prefs.BOARD_KOREAN;
    }

    /**
     * 글자 키 창이 편집하는 자판의 설정 보기 (편집하는 키보드의 보기): 그 자판의 상세 배열·묶음 폭·위치를 읽는다.
     * 영어·기호 자판이 한글 자판 따라가기면 한글 자판의 보기다.
     */
    private Prefs letterView() {
        return editorView().boardView(letterBoard());
    }

    /** 분리 키보드의 하위 항목(좌·우 균형 배열·자·모음 분리 배열)이 보이는지: 한글 자판에서 분리 키보드를 골랐고 두벌식이 아닐 때. */
    private boolean splitSubShown() {
        return letterTab == KeyboardPreview.TAB_KOREAN && letterView().profileSplit() && !prefs.koreanDubeolsik();
    }

    /** 상세 배열 아래의 설명 (고른 배열의 것). '사용 안 함'이면 빈 글. board는 그 자판 (Prefs.BOARD_*). */
    private static String detailNoteText(int mode, int board) {
        String name = board == Prefs.BOARD_ENGLISH ? L.t("영어 자판", "English keyboard")
                : board == Prefs.BOARD_SYMBOLS ? L.t("기호 자판", "symbol keyboard") : L.t("한글 자판", "Korean keyboard");
        if (mode == Prefs.DETAIL_FOLLOW) {
            return L.t("상세 배열 종류, 묶음 폭, 가로 위치는 한글 자판 설정을 따릅니다. 한글 글자 키 설정에서 바꿀 수 있습니다.",
                    "Uses the Korean keyboard's advanced layout, block width and position. Change them in the Korean letter keys panel.");
        }
        if (mode == Prefs.DETAIL_BALANCED) {
            if (board == Prefs.BOARD_ENGLISH) return L.t("자·모음 균형 배열은 영어 자판을 두벌식처럼 가운데에서 나눠 왼쪽 5·5·4키, 오른쪽 5·4·3키로 놓습니다.", "The balanced layout splits the English keyboard in the middle like Dubeolsik, with 5·5·4 keys on the left and 5·4·3 on the right.");
            if (board == Prefs.BOARD_SYMBOLS) return L.t("자·모음 균형 배열은 기호 자판의 줄을 가운데에서 나눠 왼쪽·오른쪽 묶음에 놓습니다. 맨 아래 줄은 그대로입니다.", "The balanced layout splits the symbol keyboard's rows in the middle into left and right blocks. The bottom row stays as it is.");
            return L.t("자·모음 균형 배열은 한글 글자 키를 반으로 나눠 자음과 모음을 양쪽에 놓습니다.", "The balanced consonant/vowel layout splits the Korean letter keys in half, with consonants on one side and vowels on the other.");
        }
        if (mode == Prefs.DETAIL_SPLIT) {
            return L.t("분리 키보드는 " + name + " 전체를 반으로 나눕니다.", "The split keyboard splits the whole " + name + " in half.");
        }
        return "";
    }

    /** 상세 배열을 바꾸면 설명을 고른 배열의 것으로 바꾼다 ('사용 안 함'이면 접는다. 접는 동안은 앞의 글을 그대로 둔다). */
    private void showDetailNote(View box, TextView note, int mode, int board) {
        if (mode != Prefs.DETAIL_NONE) note.setText(detailNoteText(mode, board));
        Ui.setVisibleAnimated(box, mode != Prefs.DETAIL_NONE);
    }

    /** 상세 배열 종류(Prefs.DETAIL_*)의 이름. */
    private static String detailName(int mode) {
        switch (mode) {
            case Prefs.DETAIL_FOLLOW: return L.t("한글 자판 따라가기", "Follow Korean keyboard");
            case Prefs.DETAIL_BALANCED: return L.t("자·모음 균형 배열", "Balanced consonant/vowel layout");
            case Prefs.DETAIL_SPLIT: return L.t("분리 키보드", "Split keyboard");
            default: return L.t("사용 안 함", "Off");
        }
    }

    /** 자판 board에서 고를 수 있는 상세 배열 (차례대로): 영어·기호 자판은 맨 앞에 '한글 자판 따라가기'가 있다. */
    private static int[] detailModes(int board) {
        return board == Prefs.BOARD_KOREAN ? new int[]{Prefs.DETAIL_NONE, Prefs.DETAIL_BALANCED, Prefs.DETAIL_SPLIT}
                : new int[]{Prefs.DETAIL_FOLLOW, Prefs.DETAIL_NONE, Prefs.DETAIL_BALANCED, Prefs.DETAIL_SPLIT};
    }

    /**
     * 글자 키 창이 편집하는 자판의 상세 배열 (Prefs.DETAIL_*): 영어·기호 자판은 한글 자판 따라가기(DETAIL_FOLLOW)일 수 있다.
     * 상세 배열은 한글·영어·기호 자판마다, 키보드(세로·가로·폴더블 내부 화면 세로·가로)마다 따로 정한다.
     */
    private int detailLayout() {
        return editorView().detailModeOf(letterBoard());
    }

    /** 상세 배열을 고르는 드롭다운. 기본값(한글 자판은 사용 안 함, 영어·기호 자판은 따라가기)에는 '기본'이 붙는다. */
    private void pickDetailLayout(View anchor, java.util.function.IntConsumer onPick) {
        int[] modes = detailModes(letterBoard());
        String[] names = new String[modes.length];
        int current = detailLayout(), checked = 0;
        for (int i = 0; i < modes.length; i++) {
            names[i] = detailName(modes[i]);
            if (modes[i] == current) checked = i;
        }
        DropdownMenu.of(anchor, names, checked).defaultIndex(0).show(i -> onPick.accept(modes[i]));
    }

    /** 고른 한글 배열의 설명. */
    private String layoutNoteText() {
        return koreanLayoutNote(prefs);
    }

    /** 고른 한글 배열의 설명. 첫 시작 가이드의 한글 자판 화면도 쓴다. */
    static String koreanLayoutNote(Prefs prefs) {
        if (prefs.koreanDubeolsik()) {
            return L.t("컴퓨터 키보드와 같은 표준 한글 배열입니다.", "The standard Korean layout, the same as on computer keyboards.");
        }
        return prefs.koreanD7()
                ? L.t("거센소리 일부(ㅊ, ㅌ)를 빼 한 줄을 7칸으로 줄인 배열입니다. "
                        + "ㅊ·ㅌ은 ㅈ·ㄷ을 오른쪽으로 밀어 입력합니다.", "Drops some aspirated consonants (ㅊ, ㅌ) to fit 7 keys per row. Type ㅊ and ㅌ by swiping ㅈ and ㄷ to the right.")
                : L.t("두벌식에서 ㅣ계 이중모음(ㅑ·ㅕ·ㅛ·ㅠ)을 빼 한 줄을 8칸으로 줄인 배열입니다.", "Drops the Y-vowels (ㅑ·ㅕ·ㅛ·ㅠ) from Dubeolsik to fit 8 keys per row.");
    }

    private static String gridDesc() {

        return L.t("아래 줄 기능키를 한글 키와 같은 폭으로 맞춰 세로줄을 정렬합니다. 오쏘리니어 키보드를 참고했습니다.", "Makes the function keys in the bottom row as wide as the Korean keys so the columns line up. Inspired by ortholinear keyboards.");

    }

    /** 실험실: 아직 시험 중인 기능. */
    private void buildLab() {
        LinearLayout intro = card();
        intro.addView(note(L.t("아직 시험 중인 기능입니다. 동작이 바뀌거나 없어질 수 있습니다.", "These features are still experimental and may change or be removed.")));

        LinearLayout direction = section(L.t("밀기 방향 판정", "Swipe direction"));
        direction.addView(slider(L.t("아래로 밀기 엄격도", "Swipe-down strictness"), Prefs.SWIPE_DOWN_RATIO, prefs.swipeDownRatioPct(),
                Prefs.SWIPE_RATIO_MIN, Prefs.SWIPE_RATIO_MAX, 10, "%"));
        direction.addView(slider(L.t("위로 밀기 엄격도", "Swipe-up strictness"), Prefs.SWIPE_UP_RATIO, prefs.swipeUpRatioPct(),
                Prefs.SWIPE_RATIO_MIN, Prefs.SWIPE_RATIO_MAX, 10, "%"));
        direction.addView(note(L.t("세로 이동 거리가 가로 이동 거리의 이 비율을 넘어야 위·아래로 민 것으로 판단합니다. 값이 클수록 좌우로 밀 때 위·아래로 잘못 인식되는 일이 줄어듭니다. 기본값은 아래 150%, 위 120%입니다.", "For a swipe on a letter key to count as up or down, the vertical distance must exceed this percentage of the horizontal distance. Higher values make up and down stricter, so sideways swipes are still recognized when your finger drifts. Defaults are 150% for down and 120% for up.")));

        addHanja();
        addLanguagePacks();
        addHardwareKeyboard();
    }

    /**
     * '추천, 학습 및 완성'의 '적응형 인식 범위': 고쳐 친 기록으로 키마다 실제로 누르는 자리를 배워 키(글자 키와 기능키)의 인식 범위를 조금씩
     * 옮긴다. 켜면 기능키의 수동 '인식 범위 좁히기'는 쓰지 않는다.
     * 인식 범위와 밀기 방향 판정·미는 거리는 모두 알아서 배운다 (따로 정할 값이 없다). 떠 있는 키보드에서는 배우지 않는다.
     * 배운 결과는 기본 자세의 미리보기에 겹쳐 그린다.
     */
    private void addTouchAdapt() {
        LinearLayout box = section(L.t("적응형 인식 범위", "Adaptive touch areas"));
        com.alternative_studios.newswipe.keyboard.TouchModel model =
                com.alternative_studios.newswipe.keyboard.TouchModel.shared(getFilesDir());

        // 미리보기는 기본 자세(한 손 모드가 아닌)의 지금 화면 방향 값을 보여 준다. 자판 하나를 통째로 그리므로 켰을 때만 만든다
        // (꺼 두었거나 검색 목록을 모으는 중이면 학습 값도 읽지 않는다).
        android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        KeyboardPreview[] shown = new KeyboardPreview[1];
        int[] tab = {0};
        Runnable refresh = () -> {
            if (shown[0] == null) {
                model.load();   // 작은 파일 하나 (키보드가 이미 읽었으면 바로 끝난다)
                shown[0] = KeyboardPreview.display(this, prefs, KeyboardTheme.of(this));
                shown[0].keyView().setTouchViewOnly(true);
                holder.addView(shown[0], matchWrap());
            }
            shown[0].setTab(tab[0]);
            com.alternative_studios.newswipe.keyboard.KeyboardView kv = shown[0].keyView();
            String profile = NewSwipeIME.touchProfile(prefs.profileFor(this), Prefs.ONE_HAND_OFF);
            kv.setTouchAdapt(model, true, profile);
            kv.setTouchMap(true);
            kv.refreshTouchMap();
        };
        View tabs = Ui.choiceRow(this, KeyboardPreview.tabNames(), 0, accentColor, onAccentColor, textColor, hintColor, 0,
                i -> {
                    tab[0] = i;
                    refresh.run();
                });
        LinearLayout map = new LinearLayout(this);
        map.setOrientation(LinearLayout.VERTICAL);
        map.addView(note(L.t("각 키의 추가적인 인식 범위를 확인할 수 있습니다. 점은 각 키를 평균적으로 누른 자리입니다. 흐린 점은 아직 학습량이 적은 키입니다.",
                "See each key's extra touch area. Dots mark where you tap each key on average. Faint dots are keys with little data so far.")));
        map.addView(tabs, matchWrap());
        LinearLayout.LayoutParams plp = matchWrap();
        plp.topMargin = Ui.dp(this, 8);
        plp.bottomMargin = Ui.dp(this, 8);
        map.addView(holder, plp);
        map.addView(trashButton(L.t("학습된 인식 범위 지우기", "Clear learned touch areas"), v -> AppTheme.dialogBuilder(this)
                .setTitle(L.t("학습된 인식 범위 지우기", "Clear learned touch areas"))
                .setMessage(L.t("모든 화면과 자세에서 배운 누르는 자리와 밀기 보정 값을 지웁니다. 되돌릴 수 없습니다.",
                        "Clears where you tend to tap and the swipe adjustments for every screen and posture. This can't be undone."))
                .setPositiveButton(L.t("지우기", "Clear"), (d, w) -> {
                    model.clear();
                    new Thread(model::save).start();
                    refresh.run();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show()));

        View sub = subGroup(map);
        box.addView(toggle(L.t("적응형 인식 범위", "Adaptive touch areas"),
                L.t("입력으로부터 키마다 실제로 누르는 자리를 배워, 키의 인식 범위를 확장합니다.",
                        "Learns where you actually tap each key as you type, and extends each key's touch area."),
                prefs.touchAdapt(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.TOUCH_ADAPT, on).apply();
                    if (on) refresh.run();
                    Ui.setVisibleAnimated(sub, on);
                }));
        sub.setVisibility(prefs.touchAdapt() ? View.VISIBLE : View.GONE);
        box.addView(sub);
        if (prefs.touchAdapt() && !harvesting) refresh.run();
    }

    /** 메인 메뉴 '그어 쓰기': 손가락을 떼지 않고 글자 키 위를 그어 단어를 넣는다 (한글·영어). */
    private void addGlideTyping() {
        LinearLayout box = section(L.t("그어 쓰기", "Glide typing"));
        String[] boards = glideBoardNames();
        SettingsWidgets.ValueRow[] boardRow = new SettingsWidgets.ValueRow[1];
        boardRow[0] = widgets.dropdownRow(L.t("사용할 자판", "Keyboards to use"), boards[prefs.glideBoards()], v ->
                DropdownMenu.of(v, boards, prefs.glideBoards()).defaultIndex(Prefs.GLIDE_BOARDS_BOTH).show(i -> {
                    prefs.setGlideBoards(i);
                    boardRow[0].set(boards[i]);
                }));
        View sub = subGroup(
                boardRow[0].view,
                slider(L.t("긋기 민감도", "Glide sensitivity"), Prefs.GLIDE_SENSITIVITY, prefs.glideSensitivity(),
                        Prefs.GLIDE_SENSITIVITY_MIN, Prefs.GLIDE_SENSITIVITY_MAX, 10, "%"),
                note(L.t("밀기 동작이 있는 방향으로 곧게 움직일 때만 적용됩니다. 높을수록 짧게 움직여도 긋기로 인식합니다.",
                        "Applies only when you move straight in a direction that has a swipe action. Higher values start gliding sooner.")),
                toggle(L.t("그은 자취 보이기", "Show glide trail"),
                        L.t("긋는 동안 손가락이 지나간 길을 강조 색 선으로 그립니다.", "Draws the path of your finger in the accent color while you glide."),
                        Prefs.GLIDE_TRAIL, prefs.glideTrail()),
                toggle(L.t("단어 뒤에 띄어쓰기", "Space after word"),
                        L.t("그은 단어 뒤에 띄어쓰기를 자동으로 넣습니다.", "Automatically adds a space after a glided word."),
                        Prefs.GLIDE_SPACE_AFTER, prefs.glideSpaceAfter()),
                toggle(L.t("단어 단위로 지우기", "Delete whole word"),
                        L.t("그은 단어 바로 뒤에서 ⌫를 누르면 단어 전체를 지웁니다.",
                                "Pressing ⌫ right after a glided word deletes the whole word."),
                        Prefs.GLIDE_DELETE_WORD, prefs.glideDeleteWord()));
        box.addView(toggle(L.t("그어 쓰기", "Glide typing"),
                L.t("손가락을 떼지 않고 글자 키 위를 차례로 그어 단어를 입력합니다.",
                        "Enter a word by sliding your finger across its letters without lifting it."),
                Prefs.GLIDE_TYPING, prefs.glideTyping(), sub));
        box.addView(sub);
    }

    /** 그어 쓰기 '사용할 자판'의 이름 (Prefs.GLIDE_BOARDS_* 차례). */
    private static String[] glideBoardNames() {
        return new String[]{L.t("한글", "Korean"), L.t("영어", "English"), L.t("둘 다", "Both")};
    }

    /**
     * 실험실 '추가 언어 입력': 일본어·중국어 자판. 앱에는 변환 엔진만 들어 있어, 그 언어의 언어 팩을 설치해야 켤 수 있다
     * (쓰지 않는 사람의 앱 크기를 늘리지 않는다). 설치할 때 팩의 언어를 읽어 알아서 그 언어로 넣으므로 버튼은 하나다.
     * 설치한 언어마다 설정을 보이고, 언제든 다른 언어 팩을 더 설치할 수 있게 받기·설치 버튼을 맨 아래에 둔다.
     * 켜면 지구본 키가 한글 → 영어 → 일본어 → 중국어 차례로 바꾼다.
     */
    private void addLanguagePacks() {
        LinearLayout box = section(L.t("추가 언어 입력", "Additional languages"));
        String[] langs = {com.alternative_studios.newswipe.cjk.CjkComposer.JA, com.alternative_studios.newswipe.cjk.CjkComposer.ZH};
        int installed = 0;
        for (String lang : langs) {
            com.alternative_studios.newswipe.cjk.CjkPack.Info info =
                    com.alternative_studios.newswipe.cjk.CjkPack.installed(getFilesDir(), lang);
            if (info == null) continue;
            if (installed++ > 0) box.addView(languageDivider());
            addCjkLanguage(box, lang, info);
        }
        Online online = Edition.online(prefs);
        if (online != null) {
            // 온라인 판: 설치하지 않은 언어만 골라 받는다 (받으면 바로 설치되고 자판이 켜진다). 설치한 언어는 언어마다 '업데이트 확인'.
            java.util.List<String> missing = new java.util.ArrayList<>();
            for (String lang : langs) {
                if (com.alternative_studios.newswipe.cjk.CjkPack.installed(getFilesDir(), lang) == null) missing.add(lang);
            }
            if (missing.isEmpty()) return;   // 모두 설치했다: 언어마다 '업데이트 확인'만 있다
            if (installed > 0) box.addView(languageDivider());
            box.addView(note(installed == 0
                    ? L.t("언어 팩을 받으면 다른 언어를 입력할 수 있습니다. 현재 일본어와 중국어를 지원합니다 (시험 기능).",
                    "Get a language pack to type in other languages. Japanese and Chinese input are currently supported experimentally.")
                    : L.t("다른 언어 팩도 받을 수 있습니다.", "You can get packs for other languages too.")));
            box.addView(button(L.t("언어 팩 받기", "Get language packs"), v -> {
                String[] names = new String[missing.size()];
                for (int i = 0; i < names.length; i++) names[i] = com.alternative_studios.newswipe.cjk.CjkPack.languageName(missing.get(i));
                DropdownMenu.of(v, names, -1).show(i -> getLanguagePack(online, missing.get(i), null));
            }));
            return;
        }
        if (installed > 0) box.addView(languageDivider());
        if (installed < langs.length) {
            box.addView(note(installed == 0
                    ? L.t("언어 팩을 설치하면 다른 언어를 입력할 수 있습니다. 현재 일본어와 중국어를 지원합니다 (시험 기능).",
                    "Install a language pack to type in other languages. Japanese and Chinese input are currently supported experimentally.")
                    : L.t("다른 언어 팩도 설치할 수 있습니다. 새 버전의 팩을 설치하면 기존 팩을 대체합니다.",
                    "You can install packs for other languages too. Installing an updated language pack automatically replaces that language's pack.")));
        } else {
            box.addView(note(L.t("새 버전의 팩을 설치하면 기존 팩을 대체합니다.",
                    "Installing an updated language pack automatically replaces that language's pack.")));
        }
        box.addView(button(L.t("언어 팩 받기", "Get language packs"),
                v -> openUrl(SOURCE_URL + "/releases?q=ja-standard&expanded=true")));   // 일본어·중국어 팩이 함께 든 릴리스
        box.addView(iconButton(L.t("언어 팩 설치하기", "Install language pack"), Icons.IMPORT, v -> SettingsImport.pick(this, REQ_LANG_PACK)));
    }

    /**
     * 온라인 판: 그 언어의 최신 팩을 GitHub에서 찾아 받는다 (설치했으면 새 팩이 있는지 확인하고 업데이트한다).
     * 받으면 설치하고 그 언어의 자판을 켠다.
     *
     * @param installedVersion 설치한 팩의 버전 (설치하지 않았으면 null)
     */
    private void getLanguagePack(Online online, String lang, String installedVersion) {
        online.getPack(this, com.alternative_studios.newswipe.cjk.CjkPack.releaseName(lang),
                com.alternative_studios.newswipe.cjk.CjkPack.packName(lang), installedVersion,
                in -> installLanguagePack(in, lang), this::onLanguagePackInstalled);
    }

    /**
     * 실험실 '한자 변환': 한글을 한자로 바꾸는 한자 팩. 입력 언어가 아니라 한국어 자판의 기능이라 '추가 언어 입력'과 따로 둔다.
     * 한자 버튼·한자 키·'한자 변환' 기능을 팩 없이 실행하면 키보드가 이 섹션을 열어 준다.
     */
    private void addHanja() {
        LinearLayout box = section(L.t("한자 변환", "Hanja conversion"));
        String lang = com.alternative_studios.newswipe.cjk.CjkPack.HANJA;
        com.alternative_studios.newswipe.cjk.CjkPack.Info info =
                com.alternative_studios.newswipe.cjk.CjkPack.installed(getFilesDir(), lang);
        Online online = Edition.online(prefs);
        if (info == null) {
            box.addView(note(L.t("한자 팩을 설치하면 입력한 한글을 한자로 바꿀 수 있습니다 (시험 기능).",
                    "Install the Hanja pack to convert Korean text to Hanja (experimental).")));
            if (online != null) {
                box.addView(button(L.t("한자 팩 받기", "Get Hanja pack"), v -> getLanguagePack(online, lang, null)));
                return;
            }
        } else {
            box.addView(note(L.t("단어 뒤에 커서를 두거나 한글을 선택하고 도구 막대의 한자 버튼을 누르면 한자 후보가 나옵니다. 한자 버튼은 '도구 막대 버튼 사용자화'에서 켤 수 있습니다. 기능키에 한자 키를 더하거나, 키를 밀거나 길게 누를 때 실행할 기능으로 '한자 변환'을 고를 수도 있습니다.",
                    "Place the cursor after a word or select Korean text, then tap the Hanja button on the toolbar to see Hanja candidates. Turn the button on in 'Customize toolbar buttons'. You can also add the Hanja key to the function keys, or assign 'Convert to Hanja' to a key swipe or long press.")));
            addPackDetails(box, lang, info);
            box.addView(trashButton(L.t("한자 팩 지우기", "Delete Hanja pack"), v -> AppTheme.dialogBuilder(this)
                    .setTitle(L.t("한자 팩 지우기", "Delete Hanja pack"))
                    .setMessage(L.t("설치한 한자 팩과 고른 한자의 기록을 지웁니다. 다시 쓰려면 팩을 다시 설치해야 합니다.",
                            "Deletes the installed Hanja pack and the history of Hanja you picked. To use it again, install the pack again."))
                    .setPositiveButton(L.t("지우기", "Delete"), (d, w) -> {
                        com.alternative_studios.newswipe.cjk.CjkPack.remove(getFilesDir(), lang);
                        forgetCjkLearning(lang);
                        Toast.makeText(this, L.t("한자 팩을 지웠습니다", "Hanja pack deleted"), Toast.LENGTH_SHORT).show();
                        recreateQuietly(false);
                    })
                    .setNegativeButton(L.t("취소", "Cancel"), null)
                    .show()));
            if (online != null) return;   // '업데이트 확인'으로 새 팩을 받는다
            box.addView(note(L.t("새 버전의 팩을 설치하면 기존 팩을 대체합니다.", "Installing a newer pack replaces the current one.")));
        }
        box.addView(button(L.t("한자 팩 받기", "Get Hanja pack"), v -> openUrl(SOURCE_URL + "/releases?q=hanja-standard&expanded=true")));
        box.addView(iconButton(L.t("한자 팩 설치하기", "Install Hanja pack"), Icons.IMPORT, v -> SettingsImport.pick(this, REQ_HANJA_PACK)));
    }

    /** 설치한 팩의 이름·크기·출처와 '업데이트 확인'(온라인 판), 라이선스 버튼. */
    private void addPackDetails(LinearLayout box, String lang, com.alternative_studios.newswipe.cjk.CjkPack.Info info) {
        StringBuilder b = new StringBuilder(info.name);
        if (!info.version.isEmpty()) b.append(" ").append(info.version);
        b.append(L.t("\n읽기 ", "\n")).append(String.format(java.util.Locale.ROOT, "%,d", info.words)).append(L.t("개 · ", " readings · "))
                .append(String.format(java.util.Locale.ROOT, "%.1f", info.bytes / 1048576.0)).append("MB");
        if (!info.description.isEmpty()) b.append("\n").append(info.description);
        if (!info.attribution.isEmpty()) {
            b.append(L.t("\n출처: ", "\nSource: ")).append(info.attribution);
            if (!info.license.isEmpty()) b.append(" (").append(info.license).append(")");
        }
        box.addView(note(b.toString()));
        Online online = Edition.online(prefs);
        if (online != null) {
            box.addView(button(L.t("업데이트 확인", "Check for updates"), v -> getLanguagePack(online, lang, info.version)));
        }
        if (!info.licenseText.isEmpty()) {
            boolean hanja = com.alternative_studios.newswipe.cjk.CjkPack.HANJA.equals(lang);
            box.addView(button(hanja ? L.t("한자 팩의 라이선스 보기", "View Hanja pack license")
                    : L.t("언어 팩의 라이선스 보기", "View language pack license"), v -> AppTheme.dialogBuilder(this)
                    .setTitle(info.name)
                    .setMessage(info.licenseText)
                    .setPositiveButton(L.t("닫기", "Close"), null)
                    .show()));
        }
    }

    /** '추가 언어 입력'에서 설치된 언어 하나(ja·zh)의 스위치·설정·팩 정보·지우기. */
    private void addCjkLanguage(LinearLayout box, String lang, com.alternative_studios.newswipe.cjk.CjkPack.Info info) {
        boolean ja = com.alternative_studios.newswipe.cjk.CjkComposer.JA.equals(lang);
        String name = ja ? L.t("일본어 자판", "Japanese keyboard") : L.t("중국어 자판", "Chinese keyboard");
        String langName = com.alternative_studios.newswipe.cjk.CjkPack.languageName(lang);
        // 기능키 자리 버튼은 12키 플릭 자판에만 쓰여, 12키 플릭을 골랐을 때만 보인다.
        View fnOrder = ja ? jaFnOrderRows() : null;
        if (fnOrder != null) fnOrder.setVisibility(prefs.jaQwerty() ? View.GONE : View.VISIBLE);
        View group = ja ? subGroup(choiceRow(new String[]{L.t("12키 플릭", "12-key flick"), L.t("로마자 (QWERTY)", "Romaji (QWERTY)")}, prefs.jaQwerty() ? 1 : 0,
                        i -> {
                            prefs.raw().edit().putString(Prefs.CJK_JA_LAYOUT, i == 1 ? Prefs.JA_QWERTY : Prefs.JA_FLICK).apply();
                            fnOrder.setVisibility(i == 1 ? View.GONE : View.VISIBLE);
                        }),
                fnOrder,
                sizeSlider(L.t("일본어 자판 높이", "Japanese keyboard height"), Prefs.CJK_JA_HEIGHT, prefs::jaHeight, Prefs.CJK_JA_HEIGHT_MIN,
                        Prefs.CJK_JA_HEIGHT_MAX, 5, "%"),
                note(L.t("다른 자판 높이 대비 비율입니다.", "Relative to the other keyboards.")),
                toggle(L.t("반각 공백 쓰기", "Use half-width spaces"), L.t("스페이스로 반각 공백을 넣습니다. 끄면 일본어 입력 중에는 Gboard처럼 전각 공백( )을 넣습니다 (변환 중에는 다음 변환으로 넘어갑니다).", "Space types a half-width space. When off, it types a full-width space (　) while typing Japanese, like Gboard (during conversion it picks a candidate)."),
                        Prefs.CJK_JA_HALF_SPACE, prefs.jaHalfSpace()))
                : subGroup(note(L.t("스페이스는 첫 번째 한자를, 엔터는 병음을 그대로 입력합니다. 음절은 '로 나눕니다 (xi'an).", "Space enters the first candidate, and enter types the pinyin as is. To split syllables yourself, use ' (xi'an).")));
        box.addView(toggle(name, ja ? L.t("지구본 키로 일본어 자판으로 바꿀 수 있게 합니다.", "Lets you switch to the Japanese keyboard with the globe key.")
                        : L.t("지구본 키로 중국어 자판으로 바꿀 수 있게 합니다.", "Lets you switch to the Chinese keyboard with the globe key."),
                Prefs.CJK_PREFIX + lang, prefs.cjkEnabled(lang), group));
        box.addView(group);
        addPackDetails(box, lang, info);
        box.addView(trashButton(L.t(langName + " 언어 팩 지우기", "Delete " + langName + " language pack"), v -> AppTheme.dialogBuilder(this)
                .setTitle(L.t(langName + " 언어 팩 지우기", "Delete " + langName + " language pack"))
                .setMessage(L.t("설치한 " + langName + " 언어 팩과 변환 기록을 지우고 " + name + "을 끕니다. 다시 쓰려면 팩을 다시 설치해야 합니다.",
                        "Deletes the installed " + langName + " language pack and the " + langName + " conversion candidates you picked often, and turns off the " + name + ". To use it again, install the pack again."))
                .setPositiveButton(L.t("지우기", "Delete"), (d, w) -> {
                    prefs.setCjkEnabled(lang, false);
                    com.alternative_studios.newswipe.cjk.CjkPack.remove(getFilesDir(), lang);
                    forgetCjkLearning(lang);
                    Toast.makeText(this, L.t(langName + " 언어 팩을 지웠습니다", langName + " language pack deleted"), Toast.LENGTH_SHORT).show();
                    recreateQuietly(false);
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show()));
    }

    /** 일본어·중국어·한자 변환에서 자주 고른 후보의 기록을 지운다 (키보드가 쓰는 것과 같은 기록, 파일은 백그라운드에서 지운다). */
    private void forgetCjkLearning(String... langs) {
        File dir = getFilesDir();
        new Thread(() -> {
            for (String lang : langs) com.alternative_studios.newswipe.cjk.CjkLearning.forget(dir, lang);
        }, "NewSwipe-forget").start();
    }

    /**
     * 12키 플릭 자판의 기능키(↶·이모지·?123·🌐) 자리. 자리마다 둘 키를 고르면 그 키가 있던 자리와 서로 바꾼다.
     */
    private View jaFnOrderRows() {
        String[] slots = {L.t("왼쪽 위", "Top left"), L.t("왼쪽 셋째 줄", "Left, third row"),
                L.t("왼쪽 아래", "Bottom left"), L.t("아래 둘째 칸", "Bottom, second key")};
        String codes = Prefs.JA_FN_ORDER_DEFAULT;
        String[] names = {L.t("↶ 되돌리기", "↶ Undo"), L.t("이모지", "Emoji"), L.t("?123 기호", "?123 Symbols"),
                L.t("🌐 언어 전환", "🌐 Language")};
        TextView[] values = new TextView[slots.length];
        Runnable refresh = () -> {
            String order = prefs.jaFnOrder();
            for (int i = 0; i < values.length; i++) values[i].setText(names[codes.indexOf(order.charAt(i))]);
        };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < slots.length; i++) {
            int slot = i;
            values[i] = new TextView(this);
            values[i].setTextColor(hintColor);
            values[i].setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            box.addView(button(L.t("기능키 자리: ", "Function key: ") + slots[i], values[i], v -> {
                String order = prefs.jaFnOrder();
                DropdownMenu.of(v, names, codes.indexOf(order.charAt(slot)))
                        .defaultIndex(codes.indexOf(Prefs.JA_FN_ORDER_DEFAULT.charAt(slot)))
                        .show(which -> {
                            char[] o = order.toCharArray();
                            int from = order.indexOf(codes.charAt(which));
                            char t = o[slot];
                            o[slot] = o[from];
                            o[from] = t;
                            prefs.raw().edit().putString(Prefs.CJK_JA_FN_ORDER, new String(o)).apply();
                            refresh.run();
                        });
            }));
        }
        refresh.run();
        box.addView(note(L.t("12키 플릭에서 고른 키는 그 자리에 있던 키와 서로 바뀝니다.",
                "On the 12-key flick keyboard, the chosen key swaps places with the key already there.")));
        return box;
    }

    /** 안내 글에서 부르는 팩 이름: 한자 팩만 받는 자리면 '한자 팩', 아니면 '언어 팩'. */
    private static String packWord(String expectLang) {
        return com.alternative_studios.newswipe.cjk.CjkPack.HANJA.equals(expectLang) ? L.t("한자 팩", "Hanja pack") : L.t("언어 팩", "language pack");
    }

    private static String packFailed(String expectLang) {
        return L.t(packWord(expectLang) + "을 설치하지 못했습니다: ", "Couldn't install the " + packWord(expectLang) + ": ");
    }

    /**
     * 고른 언어 팩을 검사하고, 팩에 적힌 언어로 설치한 뒤 그 언어의 자판을 켠다. 일본어·중국어 팩만 받으며,
     * 한국어 사전 팩은 설치하지 않고 한국어 사전 설정을 안내한다.
     *
     * @param expectLang 이 팩만 받는다 ('한자 변환'의 한자 팩). null이면 팩에 적힌 언어로 설치한다.
     */
    private void importLanguagePack(android.net.Uri uri, String expectLang) {
        Toast.makeText(this, L.t(packWord(expectLang) + "을 확인하는 중입니다…", "Checking " + packWord(expectLang) + "…"), Toast.LENGTH_SHORT).show();
        Context app = getApplicationContext();
        new Thread(() -> {
            PackResult r;
            try (java.io.InputStream in = app.getContentResolver().openInputStream(uri)) {
                r = in == null ? new PackResult(false, packFailed(expectLang) + L.t("파일을 열지 못했습니다", "Couldn't open the file"), null)
                        : installLanguagePack(in, expectLang);
            } catch (Exception e) {
                r = new PackResult(false, packFailed(expectLang) + e.getMessage(), null);
            }
            PackResult result = r;
            runOnUiThread(() -> onLanguagePackInstalled(result));
        }).start();
    }

    /**
     * 언어 팩 zip(파일이나 온라인 판이 받는 중인 것)을 검사해 설치한다. 백그라운드 스레드에서 부른다.
     *
     * @param expectLang 이 언어의 팩만 받는다 (null이면 팩에 적힌 언어로 설치한다)
     */
    private PackResult installLanguagePack(java.io.InputStream in, String expectLang) {
        try {
            com.alternative_studios.newswipe.cjk.CjkPack.Info info =
                    com.alternative_studios.newswipe.cjk.CjkPack.install(in, getApplicationContext().getFilesDir(), expectLang);
            if (com.alternative_studios.newswipe.cjk.CjkPack.HANJA.equals(info.lang)) {
                return new PackResult(true, L.t("'" + info.name + "'을 설치했습니다. 한자 버튼은 '도구 막대 버튼 사용자화'에서 켤 수 있습니다",
                        "Installed '" + info.name + "'. Turn on the Hanja button in 'Customize toolbar buttons'"), info.lang);
            }
            String langName = com.alternative_studios.newswipe.cjk.CjkPack.languageName(info.lang);
            return new PackResult(true, L.t("'" + info.name + "'을 설치해 " + langName + " 자판을 켰습니다. 지구본 키로 바꿀 수 있습니다",
                    "Installed '" + info.name + "' and turned on the " + langName + " keyboard. Switch to it with the globe key"), info.lang);
        } catch (com.alternative_studios.newswipe.cjk.CjkPack.OtherLanguageException e) {
            return new PackResult(false, "ko".equals(e.lang)
                    ? L.t("한국어 사전 팩은 여기서 설치할 수 없습니다. 설정 › 추천, 학습 및 완성 › 한국어 사전에서 가져와 주세요",
                    "Korean dictionary packs can't be installed here. Import it from Settings › Suggestions, learning & autofill › Korean dictionary")
                    : L.t("설치할 수 없는 " + packWord(expectLang) + "입니다: ", "Can't install this " + packWord(expectLang) + ": ") + e.getMessage(), null);
        } catch (PackFiles.InvalidPackException e) {
            return new PackResult(false, L.t("설치할 수 없는 " + packWord(expectLang) + "입니다: ", "Can't install this " + packWord(expectLang) + ": ") + e.getMessage(), null);
        } catch (Exception e) {
            return new PackResult(false, packFailed(expectLang) + e.getMessage(), null);
        }
    }

    private void onLanguagePackInstalled(PackResult r) {
        // 한자 팩은 켤 것이 없다: 한자 버튼·한자 키는 사용자가 직접 켠다.
        if (r.ok && !com.alternative_studios.newswipe.cjk.CjkPack.HANJA.equals(r.lang)) prefs.setCjkEnabled(r.lang, true);
        Toast.makeText(getApplicationContext(), r.message, Toast.LENGTH_LONG).show();
        if (r.ok && !isFinishing()) recreateQuietly(false);
    }

    /** 실험실 '외장 키보드': 블루투스·USB 키보드의 한·영 전환 키, 언어 전환 알림, 도구 막대. */
    private void addHardwareKeyboard() {
        LinearLayout hw = section(L.t("외장 키보드", "Physical keyboard"));
        hw.addView(note(L.t("한글은 두벌식 배열로 입력합니다. 한·영 전환은 시스템 기본값을 따르며, 바꿀 수 있습니다.", "Korean follows the Dubeolsik layout. Korean/English switching uses the system default, but you can change it.")));
        TextView customValue = new TextView(this);
        customValue.setTextColor(hintColor);
        customValue.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        customValue.setText(hwKeyName(prefs.hwCustomKey(), prefs.hwCustomScan()));
        View langGroup = subGroup(
                toggle(L.t("한·영 키", "Han/Yeong key"), L.t("키보드의 한·영 키로 전환합니다. 전환되지 않으면 아래 '한·영 키 직접 지정'을 써 보세요.", "Switches with the keyboard's Han/Yeong key (language switch key). If the system takes this key first on your device and nothing changes, try 'Assign switch key' below."),
                        Prefs.HW_LANG_KEY, prefs.hwLangKey()),
                toggle("Shift+Space", L.t("Shift를 누른 채 스페이스바를 누르면 전환합니다.", "Switches when you press space while holding Shift."),
                        Prefs.HW_SHIFT_SPACE, prefs.hwShiftSpace()),
                toggle(L.t("오른쪽 Alt", "Right Alt"), L.t("오른쪽 Alt만 눌렀다 떼면 전환합니다. 한·영 키가 오른쪽 Alt로 동작하는 키보드가 많습니다. " + "다른 키와 함께 누르면 Alt로 쓰입니다.", "Switches when you press and release right Alt alone. Many keyboards send right Alt from the Han/Yeong key. Pressed with other keys, it works as a normal Alt."),
                        Prefs.HW_RIGHT_ALT, prefs.hwRightAlt()),
                toggle("Ctrl+Space", L.t("Ctrl을 누른 채 스페이스바를 누르면 전환합니다. 기기에 따라 시스템의 배열 전환과 겹칠 수 있습니다.", "Switches when you press space while holding Ctrl. On some devices the system may use it first to switch keyboard layouts."),
                        Prefs.HW_CTRL_SPACE, prefs.hwCtrlSpace()),
                button(L.t("한·영 키 직접 지정", "Assign switch key"), customValue, v -> pickHardwareLangKey(customValue)),
                note(L.t("위에 없는 키(오른쪽 Ctrl, 한자 키 등)를 한·영 전환에 씁니다. Ctrl·Alt 같은 수정 키는 단독으로 눌렀다 뗄 때만 전환합니다.", "Uses a key not listed above (right Ctrl, Hanja key, etc.) for Korean/English switching. Modifier keys like Ctrl or Alt switch only when pressed and released alone.")));
        hw.addView(toggle(L.t("한·영 전환 키 바꾸기", "Change Korean/English switch keys"), L.t("다른 키 조합으로도 한·영을 전환합니다.", "Lets you switch between Korean and English with other key combinations too."),
                Prefs.HW_LANG_CUSTOM, prefs.hwLangCustom(), langGroup));
        hw.addView(langGroup);
        hw.addView(toggle(L.t("언어 전환 알림", "Language switch notice"), L.t("화면 자판이 숨겨진 상태에서 한·영을 바꾸면 '한글' 또는 'English'를 잠깐 표시합니다.", "When the on-screen keyboard is hidden, briefly shows '한글' or 'English' when you switch."),
                Prefs.HW_TOAST, prefs.hwToast()));
        hw.addView(toggle(L.t("도구 막대 보이기", "Keep toolbar visible"),
                L.t("외장 키보드 연결로 화면 자판이 숨겨져도 도구 막대를 표시합니다. '키보드 보이기' 버튼으로 자판 전체를 열 수 있습니다.", "Shows the toolbar even when the on-screen keyboard is hidden because a physical keyboard is connected. Clipboard and emoji panels open at full size. Tap 'Show keyboard' on the toolbar to show the whole keyboard."),
                Prefs.HW_TOOLBAR, prefs.hwToolbar()));
    }

    /** 외장 키보드에서 키를 하나 눌러 한·영 전환 키로 정한다. */
    private void pickHardwareLangKey(TextView valueView) {
        Context dc = AppTheme.dialogContext(this);
        TextView message = new TextView(dc);
        message.setText(L.t("외장 키보드에서 한·영 전환에 쓸 키를 누르세요.", "Press the key on your physical keyboard to use for Korean/English switching."));
        message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        message.setTextColor(textColor);
        int pad = Ui.dp(this, 24);
        message.setPadding(pad, Ui.dp(this, 8), pad, 0);
        AppDialog dialog = AppTheme.accentBuilder(dc)
                .setTitle(L.t("한·영 키 직접 지정", "Assign switch key"))
                .setView(message)
                .setNeutralButton(L.t("지정 해제", "Unassign"), (d, w) -> saveHardwareLangKey(valueView, 0, 0))
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .create();
        dialog.setOnKeyListener((d, keyCode, event) -> {
            // 시스템 키와 Esc는 그대로 둔다 (Esc는 창을 닫는 데 쓴다).
            if (event.isSystem() || keyCode == KeyEvent.KEYCODE_ESCAPE
                    || event.getDevice() == null || event.getDevice().isVirtual()) {
                return false;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN) return true;
            if (event.getRepeatCount() > 0) return true;
            if (event.isPrintingKey() || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DEL
                    || keyCode == KeyEvent.KEYCODE_TAB) {
                message.setText(L.t("글자·스페이스·엔터·지우기·탭 키는 지정할 수 없습니다. 다른 키를 누르세요.", "Letter, space, enter, delete and tab keys are used for typing and can't be assigned. Press another key."));
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_CAPS_LOCK || keyCode == KeyEvent.KEYCODE_NUM_LOCK
                    || keyCode == KeyEvent.KEYCODE_SCROLL_LOCK) {
                // 잠금 키는 누를 때마다 시스템의 잠금 상태도 함께 바뀌어, 영어로 바꾸면 대문자로 입력되는 일이 생긴다.
                message.setText(L.t("잠금 키(Caps Lock 등)는 지정할 수 없습니다. 다른 키를 누르세요.", "Lock keys (such as Caps Lock) can't be assigned because their lock state would change too. Press another key."));
                return true;
            }
            int scan = keyCode == KeyEvent.KEYCODE_UNKNOWN ? event.getScanCode() : 0;
            if (keyCode == KeyEvent.KEYCODE_UNKNOWN && scan == 0) {
                message.setText(L.t("알 수 없는 키입니다. 다른 키를 누르세요.", "This key can't be recognized. Press another key."));
                return true;
            }
            saveHardwareLangKey(valueView, keyCode, scan);
            dialog.dismiss();
            return true;
        });
        dialog.show();
    }

    private void saveHardwareLangKey(TextView valueView, int keyCode, int scanCode) {
        prefs.raw().edit().putInt(Prefs.HW_CUSTOM_KEY, keyCode).putInt(Prefs.HW_CUSTOM_SCAN, scanCode).apply();
        valueView.setText(hwKeyName(keyCode, scanCode));
    }

    /** 직접 지정한 한·영 키의 이름 (설정 화면에 보인다). */
    private static String hwKeyName(int keyCode, int scanCode) {
        switch (keyCode) {
            case 0: return scanCode != 0 ? L.t("키 ", "Key ") + scanCode : L.t("없음", "None");
            case KeyEvent.KEYCODE_CTRL_RIGHT: return L.t("오른쪽 Ctrl", "Right Ctrl");
            case KeyEvent.KEYCODE_CTRL_LEFT: return L.t("왼쪽 Ctrl", "Left Ctrl");
            case KeyEvent.KEYCODE_ALT_RIGHT: return L.t("오른쪽 Alt", "Right Alt");
            case KeyEvent.KEYCODE_ALT_LEFT: return L.t("왼쪽 Alt", "Left Alt");
            case KeyEvent.KEYCODE_SHIFT_RIGHT: return L.t("오른쪽 Shift", "Right Shift");
            case KeyEvent.KEYCODE_SHIFT_LEFT: return L.t("왼쪽 Shift", "Left Shift");
            case KeyEvent.KEYCODE_META_RIGHT: return L.t("오른쪽 Meta", "Right Meta");
            case KeyEvent.KEYCODE_META_LEFT: return L.t("왼쪽 Meta", "Left Meta");
            case KeyEvent.KEYCODE_LANGUAGE_SWITCH: return L.t("언어 전환 키", "Language switch key");
            default:
                String name = KeyEvent.keyCodeToString(keyCode);
                return name.startsWith("KEYCODE_") ? name.substring(8) : name;
        }
    }

    /**
     * 분리 키보드 한글 자판의 배열 토글. 단모음(8열)은 기본으로 양쪽 묶음을 4열씩 맞추고, '자·모음 분리 배열'을 켜면 자음과 모음이
     * 깔끔하게 나뉜다. NewSwipe 단모음은 원래대로 '좌·우 균형 배열'(꺼짐이 기본)이다.
     */
    private View splitArrangeToggle(Prefs p, String reachKey, Runnable after) {
        if (p.koreanD7()) {
            return toggle(L.t("좌·우 균형 배열", "Balanced left/right layout"), L.t("한글 자판의 왼쪽·오른쪽 묶음을 4열로 맞춥니다.", "Lines up the left and right blocks of the Korean keyboard in 4 columns."), p.splitReachColumn(), on -> {
                prefs.raw().edit().putBoolean(reachKey, on).apply();
                after.run();
            });
        }
        return toggle(L.t("자·모음 분리 배열", "Consonant/vowel split layout"),
                L.t("자음은 왼쪽에, 모음은 오른쪽에 나눠 놓습니다.", "Places consonants on the left and vowels on the right."),
                p.splitSeparateJamo(), on -> {
                    prefs.raw().edit().putBoolean(reachKey, !on).apply();
                    after.run();
                });
    }

    /**
     * 키보드 사용자화 글자 키 창의 분리 키보드 항목: 왼쪽·오른쪽 묶음의 폭·가로 위치(미리보기의 묶음 경계 손잡이와 같이 움직인다)와,
     * 한글 자판이면 자·모음 분리 배열.
     */
    /** 글자 키 창의 분리 키보드 섹션을 담는 틀 (기호 자판 창이나 다른 창에서는 null). */
    private LinearLayout splitHolder;

    /**
     * 분리 키보드 섹션을 지금 설정으로 다시 채운다. 슬라이더의 설정 키가 분리 키보드 사용 여부에 따라 달라지므로
     * 켤 때마다 새로 만든다. 분리 키보드를 쓰지 않으면 비워 둔다.
     */
    private void fillSplitHolder() {
        if (splitHolder == null) return;
        splitHolder.removeAllViews();
        if (detailLayout() != Prefs.DETAIL_SPLIT) return;   // 한글 자판 따라가기면 한글 글자 키 창에서 정한다
        LinearLayout saved = list;
        list = splitHolder;
        try {
            addEditorSplitBlocks();
        } finally {
            list = saved;
        }
    }

    /** 한글 글자 키 창의 '상세 배열' 줄 (자·모음 균형 배열·분리 키보드를 고른다). */
    private View detailRow;

    /** 한글 글자 키 창의 자·모음 균형 배열 섹션을 담는 틀 (다른 창에서는 null). */
    private LinearLayout balancedHolder;

    /**
     * 자·모음 균형 배열 섹션을 지금 설정으로 다시 채운다. 슬라이더의 설정 키가 한글 배열마다 달라 펼칠 때·배열을 바꿀 때 새로 만든다.
     * 자·모음 균형 배열을 쓰지 않으면 비워 둔다 (설정 검색 목록을 만들 때는 늘 넣는다).
     */
    private void fillBalancedHolder() {
        if (balancedHolder == null) return;
        balancedHolder.removeAllViews();
        if (detailLayout() != Prefs.DETAIL_BALANCED && !harvesting) {
            if (detailRow != null) markAbsent(detailRow, balancedItems(letterTab != KeyboardPreview.TAB_KOREAN));
            return;
        }
        LinearLayout saved = list;
        list = balancedHolder;
        try {
            addEditorBalancedBlocks();
        } finally {
            list = saved;
        }
    }

    /**
     * 자·모음 균형 배열 섹션: 자음·모음 쪽의 키 폭·가로 위치. 아래 미리보기에서 글자 키 영역을 고르면
     * 자음·모음 쪽 왼쪽·오른쪽 가장자리의 손잡이로도 바꿀 수 있고, 손잡이를 끌면 슬라이더도 따라 움직인다.
     */
    /** 자·모음 균형 배열 섹션의 이름과 항목 (상세 배열에서 고르기 전에는 만들지 않는다). */
    private static String[] balancedItems() {
        return balancedItems(false);
    }

    /** 자·모음 균형 배열 섹션의 이름과 항목: 영어 자판은 자음·모음 대신 왼쪽·오른쪽 묶음이다. */
    private static String[] balancedItems(boolean english) {
        if (english) return new String[]{L.t("자·모음 균형 배열", "Balanced consonant/vowel layout"), L.t("왼쪽 묶음 폭", "Left block width"), L.t("왼쪽 묶음 가로 위치", "Left block position"),
                L.t("오른쪽 묶음 폭", "Right block width"), L.t("오른쪽 묶음 가로 위치", "Right block position")};
        return new String[]{L.t("자·모음 균형 배열", "Balanced consonant/vowel layout"), L.t("자음 키 폭", "Consonant key width"), L.t("자음 가로 위치", "Consonant position"), L.t("모음 키 폭", "Vowel key width"), L.t("모음 가로 위치", "Vowel position")};
    }

    private void addEditorBalancedBlocks() {
        Prefs p = letterView();   // 분리 키보드를 쓰지 않는 보기: 이 자판·키보드의 균형 배열 키 폭·위치 (따로 정한다)
        LinearLayout c = section(balancedItems()[0]);
        if (letterBoard() != Prefs.BOARD_KOREAN) {
            // 영어·기호 자판은 자음·모음이 아니라 왼쪽·오른쪽 묶음이다 (검색 목록을 모을 때 따라가기여도 같은 이름).
            c.addView(own(blockSlider(p, L.t("왼쪽 묶음 폭", "Left block width"), p.balancedConsonantWidthKey(), p::balancedConsonantWidth, p.balancedWidthMin(), p.balancedWidthMax(), "%", this::syncKeyPanel)));
            c.addView(own(blockSlider(p, L.t("왼쪽 묶음 가로 위치", "Left block position"), p.balancedConsonantPosKey(), p::balancedConsonantPos, Prefs.BALANCED_POS_MIN, Prefs.BALANCED_POS_MAX, "", this::syncKeyPanel)));
            c.addView(own(blockSlider(p, L.t("오른쪽 묶음 폭", "Right block width"), p.balancedVowelWidthKey(), p::balancedVowelWidth, p.balancedWidthMin(), p.balancedWidthMax(), "%", this::syncKeyPanel)));
            c.addView(own(blockSlider(p, L.t("오른쪽 묶음 가로 위치", "Right block position"), p.balancedVowelPosKey(), p::balancedVowelPos, Prefs.BALANCED_POS_MIN, Prefs.BALANCED_POS_MAX, "", this::syncKeyPanel)));
            return;
        }
        c.addView(own(blockSlider(p, L.t("자음 키 폭", "Consonant key width"), p.balancedConsonantWidthKey(), p::balancedConsonantWidth, p.balancedWidthMin(), p.balancedWidthMax(), "%", this::syncKeyPanel)));
        c.addView(own(blockSlider(p, L.t("자음 가로 위치", "Consonant position"), p.balancedConsonantPosKey(), p::balancedConsonantPos, Prefs.BALANCED_POS_MIN, Prefs.BALANCED_POS_MAX, "", this::syncKeyPanel)));
        c.addView(own(blockSlider(p, L.t("모음 키 폭", "Vowel key width"), p.balancedVowelWidthKey(), p::balancedVowelWidth, p.balancedWidthMin(), p.balancedWidthMax(), "%", this::syncKeyPanel)));
        c.addView(own(blockSlider(p, L.t("모음 가로 위치", "Vowel position"), p.balancedVowelPosKey(), p::balancedVowelPos, Prefs.BALANCED_POS_MIN, Prefs.BALANCED_POS_MAX, "", this::syncKeyPanel)));
    }

    private void addEditorSplitBlocks() {
        Prefs p = letterView();   // 분리 키보드의 묶음 폭·위치는 자판·키보드마다 따로 정한다
        LinearLayout c = section(L.t("분리 키보드", "Split keyboard"));
        c.addView(own(blockSlider(p, L.t("왼쪽 묶음 폭", "Left block width"), p.balancedConsonantWidthKey(), p::balancedConsonantWidth, p.balancedWidthMin(), p.balancedWidthMax(), "%", this::syncKeyPanel)));
        c.addView(own(blockSlider(p, L.t("왼쪽 묶음 가로 위치", "Left block position"), p.balancedConsonantPosKey(), p::balancedConsonantPos, Prefs.BALANCED_POS_MIN, Prefs.BALANCED_POS_MAX, "", this::syncKeyPanel)));
        c.addView(own(blockSlider(p, L.t("오른쪽 묶음 폭", "Right block width"), p.balancedVowelWidthKey(), p::balancedVowelWidth, p.balancedWidthMin(), p.balancedWidthMax(), "%", this::syncKeyPanel)));
        c.addView(own(blockSlider(p, L.t("오른쪽 묶음 가로 위치", "Right block position"), p.balancedVowelPosKey(), p::balancedVowelPos, Prefs.BALANCED_POS_MIN, Prefs.BALANCED_POS_MAX, "", this::syncKeyPanel)));
    }

    /**
     * 분리 키보드를 켰을 때 영역 창(도구 막대·가운데 공간·기능키)에 더하는 항목. 높이·여백은 그 창이 따로 둔다.
     * 묶음 좌우 따라가기와 가운데 공간은 모든 키보드가 함께 쓰고, 스페이스바 잇기·하단 기능키 폭은 키보드마다 따로 정한다.
     */
    private void buildSplitArea(int area) {
        Prefs edit = prefs.profileEditView(editorProfile());
        switch (area) {
            case KeyboardPreview.AREA_TOOLBAR: {
                LinearLayout c = section(L.t("분리 키보드", "Split keyboard"));
                String followKey = edit.toolbarFollowKey();
                c.addView(toggle(L.t("묶음 좌우 따라가기", "Follow blocks"),
                        L.t("분리 키보드에서 도구 막대 양 끝을 양쪽 묶음의 바깥 끝에 맞춥니다. 끄면 키보드 전체 폭을 씁니다.", "On the split keyboard, the toolbar's ends follow the outer edges of the left and right blocks. When off, the toolbar uses the full keyboard width."),
                        edit.getRawFollow(), v -> {
                            prefs.raw().edit().putBoolean(followKey, v).apply();
                            refreshLayoutPreview();
                        }));
                break;
            }
            case KeyboardPreview.AREA_MIDDLE: {
                LinearLayout c = section(L.t("가운데 공간", "Center gap"));
                // 도구 막대처럼 네 방향마다 밀 때 실행할 기능을 정한다 (기본은 모두 '커서 자유 이동').
                KeyEditPanel gapPanel = new KeyEditPanel(this, edit, null);
                c.addView(gapPanel.standalonePress(com.alternative_studios.newswipe.keyboard.GapSwipes.SPEC,
                        com.alternative_studios.newswipe.keyboard.GapSwipes.pressSlot(edit.gapSlot()),
                        com.alternative_studios.newswipe.keyboard.GapSwipes.LONG, L.t("가운데 공간", "Center gap")));
                c.addView(gapPanel.standalonePad(
                        com.alternative_studios.newswipe.keyboard.GapSwipes.SPEC, edit.gapSlot(), L.t("가운데 공간", "Center gap")));
                c.addView(note(L.t("'없음'인 방향은 밀어도 실행하지 않습니다. '커서 자유 이동' 방향으로 밀면 커서가 움직입니다 (좌우는 글자, 위아래는 줄 단위).", "Swiping in a direction set to 'None' does nothing. Swipe in a direction set to 'Free cursor' to move the cursor (by character left and right, by line up and down).")));
                c.addView(slider(L.t("커서 이동 속도", "Cursor speed"), edit.splitGapSpeedKey(), edit.splitGapSpeed(), 50, 300, 10, "%"));
                break;
            }
            case KeyboardPreview.AREA_FUNCTION: {
                LinearLayout c = section(L.t("분리 키보드", "Split keyboard"));
                String fnFollowKey = edit.fnFollowKey();
                c.addView(toggle(L.t("묶음 좌우 따라가기", "Follow blocks"),
                        L.t("분리 키보드에서 기능키 줄 양 끝을 양쪽 묶음의 바깥 끝에 맞춥니다. 끄면 키보드 전체 폭을 씁니다.", "On the split keyboard, the function key row's ends follow the outer edges of the left and right blocks. When off, the function key row uses the full keyboard width."),
                        edit.getRawFnFollow(), v -> {
                            prefs.raw().edit().putBoolean(fnFollowKey, v).apply();
                            refreshLayoutPreview();
                        }));
                // 스페이스바 잇기 (분리 키보드): 이었을 때만 하단 기능키 폭을 정한다. 둘 다 키보드마다 따로.
                View fnWidth = subGroup(
                        own(sizeSlider(L.t("하단 기능키 폭", "Bottom function key width"), edit.splitFnWidthKey(), edit::splitFnWidthSetting, 50, 200, 5, "%")),
                        note(L.t("스페이스바·Shift·⌫를 제외한 맨 아래 줄 키의 폭입니다. 줄이면 스페이스바가 넓어지고, 늘리면 좁아집니다. 격자 정렬을 켜면 격자 폭을 따릅니다.", "Width of the bottom row keys other than space, Shift and ⌫ (symbol key, comma, globe, period, enter). The space bar shrinks or grows to match. With grid alignment on, they follow the grid alignment width instead.")));
                fnWidth.setVisibility(edit.splitSpaceJoin() ? View.VISIBLE : View.GONE);
                String joinKey = edit.splitSpaceJoinKey();
                c.addView(own(toggle(L.t("스페이스바 잇기", "Join space bar"),
                        L.t("양쪽으로 나뉜 스페이스바를 하나로 잇습니다.", "Joins the space bar halves across both sides."),
                        edit.splitSpaceJoin(), on -> {
                            prefs.raw().edit().putBoolean(joinKey, on).apply();
                            Ui.setVisibleAnimated(fnWidth, on);
                            refreshLayoutPreview();
                        })));
                c.addView(fnWidth);
                break;
            }
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 한 손 모드

    /** 한 손 모드 화면 아래의 미리보기 (손잡이로 자판 폭·키 높이·아래쪽 여백을 바꾼다). 다른 화면에서는 null. */
    private OneHandPreview oneHandPreview;

    /**
     * 한 손 모드: 키보드 사용자화처럼 지금 화면 방향(세로·가로, 폴더블 내부 화면 세로·가로)의 값만 보여 주고,
     * 기기를 돌리면 그 방향의 값이 보인다. 실제 키보드와 같은 미리보기를 화면 아래에 붙이고, 그 손잡이(자판 오른쪽 가장자리 =
     * 자판 폭, 위 가장자리 = 키 높이, 아래 가장자리 = 아래쪽 여백)로 값을 바꾼다. 목록의 슬라이더도 같은 값을 바꾸고,
     * 손잡이를 끌면 슬라이더도 따라 움직인다.
     */
    private void buildOneHand() {
        if (harvesting) {
            // 설정 검색: 항목 이름은 방향과 상관없이 같다. 지금 방향의 것만 모아도 된다.
            addOneHandSize(prefs.profileView(prefs.profileFor(this)));
            return;
        }
        String profile = prefs.profileFor(this);
        Prefs view = prefs.profileView(profile);
        if (!harvesting) {   // 피벗 미리보기에는 아래 미리보기를 붙이지 않는다
            oneHandPreview = new OneHandPreview(this, view, this::syncSizeSliders);
            pinnedBottom.addView(oneHandPreview, matchWrap());
            pinnedBottom.setVisibility(View.VISIBLE);
        }
        boolean land = Prefs.PROFILE_LANDSCAPE.equals(profile) || Prefs.PROFILE_LARGE_LANDSCAPE.equals(profile);
        String now = land ? "가로" : "세로", other = land ? "세로" : "가로";
        LinearLayout intro = card();
        intro.addView(note(L.t(now + "로 들었을 때의 한 손 모드를 정합니다. " + other + "일 때의 설정은 기기를 " + other + "로 돌리면 보입니다.",
                "Sets one-handed mode for when the device is held " + (land ? "sideways" : "upright") + ". To see the settings for "
                + (land ? "portrait" : "landscape") + ", rotate the device.")));
        intro.addView(note(L.t("'" + ownBadgeText(profile) + "' 표시가 붙은 설정은 이 키보드에만 적용됩니다.",
                "Settings marked '" + ownBadgeText(profile) + "' apply only to this keyboard.")));
        addOneHandSize(view);
    }

    /**
     * 이 프로필(view)의 한 손 모드 '크기와 여백' 섹션. 세 값 모두 키보드(세로·가로·폴더블 내부 화면 세로·가로)마다 따로 정하므로
     * 키보드 사용자화처럼 '세로만' 같은 표시를 붙인다.
     */
    private void addOneHandSize(Prefs view) {
        LinearLayout size = section(L.t("크기와 여백", "Size & padding"));
        size.addView(oneHandOwn(view, oneHandSlider(L.t("자판 폭", "Keyboard width"), view.oneHandWidthKey(), view::oneHandWidthForProfile,
                view.oneHandWidthMin(), Prefs.ONE_HAND_WIDTH_MAX, 5, "%")));
        size.addView(oneHandOwn(view, oneHandSlider(L.t("키 높이", "Key height"), view.oneHandHeightKey(), view::oneHandHeightForProfile,
                Prefs.ONE_HAND_HEIGHT_MIN, Prefs.ONE_HAND_HEIGHT_MAX, 5, "%")));
        size.addView(oneHandOwn(view, oneHandSlider(L.t("아래쪽 여백", "Bottom padding"), view.oneHandBottomKey(), view::oneHandBottomForProfile,
                0, Prefs.ONE_HAND_LIFT_MAX, 4, "dp")));
        size.addView(note(L.t("자판 폭은 화면 폭 대비, 키 높이는 기본 키 높이 대비 비율입니다. 아래쪽 여백을 늘리면 자판이 위로 올라갑니다. 한 손 모드에서는 '키보드 사용자화'의 여백 대신 이 값을 씁니다.",
                "Keyboard width is relative to the screen width, and key height is relative to the normal key height. "
                + "Bottom padding is the empty space below the keyboard; higher values move it up. "
                + "In one-handed mode, only this value is used instead of the padding in 'Customize keyboard'.")));
    }

    /** 한 손 모드 줄에 그 키보드(view의 프로필) 이름 표시를 붙인다 (설정 검색 목록을 모을 때는 붙이지 않는다). */
    private View oneHandOwn(Prefs view, View row) {
        if (!harvesting) SettingsWidgets.badge(row, ownBadgeText(view.profile()), accentColor);
        return row;
    }

    /** 미리보기 손잡이로도 바뀌는 한 손 모드 슬라이더: 바꾸면 미리보기를 다시 그리고, 손잡이를 끌면 따라 움직인다. */
    private View oneHandSlider(String label, String key, java.util.function.IntSupplier current, int min, int max, int step,
                               String unit) {
        SettingsWidgets.Slider sl = sliderRow(label, key, current.getAsInt(), min, max, step, unit, this::refreshOneHandPreview);
        if (!harvesting) sliderSink.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(() -> sl.set(current.getAsInt()));
        return sl.view;
    }

    private void refreshOneHandPreview() {
        if (oneHandPreview != null) oneHandPreview.refresh();
    }

    /** 키보드 사용자화의 미리보기를 지금 설정으로 다시 그린다 (고른 영역·키가 없어졌으면 창을 닫는다). */
    private void refreshLayoutPreview() {
        if (editorPreview == null || isFinishing() || isDestroyed()) return;
        editorPreview.refresh();
        if (panelOpen() && editorPreview.selection() == null) closeKeyPanel();
    }

    private static final int[] PALETTE = {
            0xFF2F62E8, 0xFF039BE5, 0xFF00897B, 0xFF188038, 0xFFFBC02D, 0xFFF57C00,
            0xFFD93025, 0xFFD81B60, 0xFF7E57C2, 0xFF6D4C41, 0xFF5F6368, 0xFF1D1E21,
    };

    private void buildTheme() {
        MyThemesSection themes = new MyThemesSection(this, widgets, AppTheme.of(this), prefs, () -> {
            settingsReplaced();   // 뒤에 쌓인 설정 화면(키보드 미리보기)도 돌아오면 새 테마로 다시 그린다
            recreateQuietly(false);
        });
        // 백업으로 들어온 테마를 보관함에 (모드 줄이 그 테마를 보이게 먼저). 검색 목록을 모으려고 잠깐 만드는 화면에서는 설정을 바꾸지 않는다.
        if (!harvesting) themes.adoptActive();
        buildDesignMode(themes);   // 화면 전체의 모양을 정하므로 맨 위에
        boolean custom = prefs.customThemeOn();

        // Metro: 라이트/다크 모드·강조 색·키 색은 '색' 피벗 한 페이지에 묶음 머리글과 함께 모인다 (pivotPlan).
        LinearLayout mode = section(L.t("라이트/다크 모드", "Light/dark mode"));
        String[] modeValues = {Prefs.THEME_SYSTEM, Prefs.THEME_LIGHT, Prefs.THEME_DARK};
        mode.addView(choiceRow(new String[]{L.t("시스템", "System"), L.t("라이트", "Light"), L.t("다크", "Dark")}, indexOf(modeValues, prefs.themeMode()), i -> {
            prefs.raw().edit().putString(Prefs.THEME_MODE, modeValues[i]).apply();
            recreateQuietly(false);
        }));
        // 내 테마도 이 모드를 따라 테마의 라이트 모드 색이나 다크 모드 색을 쓴다 (KeyboardTheme.of: CustomTheme.forMode)
        mode.addView(note(custom
                ? L.t("'시스템'을 고르면 기기의 라이트/다크 설정을 따릅니다. 설정 화면과 키보드에 모두 적용되며, 내 테마도 이에 맞춰 라이트·다크 색을 씁니다.",
                "System follows your device's light/dark setting. Applies to both the settings and the keyboard; your theme uses its light or dark mode colors to match.")
                : L.t("'시스템'을 고르면 기기의 라이트/다크 설정을 따릅니다. 설정 화면과 키보드에 모두 적용됩니다.", "System follows your device's light/dark setting. Applies to both the settings and the keyboard.")));

        LinearLayout accent = section(L.t("강조 색", "Accent color"));
        if (Nothing.on) {
            // Nothing: 단색이 바탕이고 색은 사건이다. 고르기 대신 안내만 둔다 (고른 강조 색은 그대로 남아 다른 모드에서 다시 쓰인다).
            accent.addView(note(L.t("Nothing 모드는 흑백과 회색만 쓰고, 엔터 키와 되돌릴 수 없는 동작에만 빨강(#D71921)을 씁니다. 고른 강조 색은 다른 모드에서 다시 쓰입니다.",
                    "Nothing mode draws in white, black and shades of gray, and uses signal red (#D71921) only for the "
                            + "keyboard's enter key and actions that can't be undone. Your accent color comes back when you switch to another mode.")));
        } else {
            buildAccentChoices(accent);
            if (custom) {
                accent.addView(note(L.t("내 테마를 쓰는 동안 키보드에는 테마의 강조 색이 쓰이고, 여기서 고른 색은 설정 화면에만 적용됩니다.",
                        "While you use one of your themes, the keyboard uses the theme's accent color (enter key) and this color applies only to the settings.")));
            }
        }

        LinearLayout keyColors = section(L.t("키 색", "Key colors"));
        keyColors.addView(toggle(L.t("색 정렬", "Color alignment"),
                L.t("Shift 키와 ⌫를 글자 키 색으로, 스페이스바는 다른 기능키 색으로 바꿉니다.", "Gives Shift and ⌫ the letter key color, and the space bar the other function key color."),
                Prefs.GRID_COLORS, prefs.gridColors()));
    }

    /** 테마 사용자화: 내 테마(보관함 카드·만들기·가져오기)와 테마 갤러리. */
    private void buildMyThemes() {
        MyThemesSection themes = new MyThemesSection(this, widgets, AppTheme.of(this), prefs, () -> {
            settingsReplaced();   // 뒤에 쌓인 테마 화면·첫 화면(키보드 미리보기)도 돌아오면 새 테마로 다시 그린다
            recreateQuietly(false);
        });
        if (!harvesting) themes.adoptActive();   // 검색 목록을 모으려고 잠깐 만드는 화면에서는 설정을 바꾸지 않는다
        themes.build(section(L.t("내 테마", "My themes")));
        themes.buildGallery(section(L.t("테마 갤러리", "Theme gallery")), Edition.online(prefs));
    }

    /** 강조 색 고르기: 시스템·지정 색상, 색 동그라미(Metro는 타일), 색 코드 입력. */
    private void buildAccentChoices(LinearLayout accent) {
        String[] accentValues = {Prefs.ACCENT_SYSTEM, Prefs.ACCENT_CUSTOM};
        accent.addView(choiceRow(new String[]{L.t("시스템", "System"), L.t("지정 색상", "Custom color")}, indexOf(accentValues, prefs.accentMode()), i -> {
            prefs.raw().edit().putString(Prefs.ACCENT_MODE, accentValues[i]).apply();
            recreateQuietly(false);
        }));
        if (Build.VERSION.SDK_INT < 31) {
            accent.addView(note(L.t("'시스템' 색은 Android 12 이상에서 기기 색을 따르며, 그 이전 버전에서는 지정 색상을 씁니다.", "System color follows your device colors on Android 12 and later. Earlier versions use the custom color.")));
        } else {
            accent.addView(note(L.t("'시스템'을 고르면 기기의 강조 색(배경화면 색)을 따릅니다.", "System follows your device's accent color (wallpaper color).")));
        }
        if (Prefs.ACCENT_CUSTOM.equals(prefs.accentMode()) || Build.VERSION.SDK_INT < 31) {
            int current = prefs.accentColor();
            if (prefs.metro()) {
                // Metro UI: Windows Phone 8의 강조색 20가지를 네모 타일로 (다섯 개씩 네 줄).
                for (int r = 0; r < 4; r++) accent.addView(swatchRow(Metro.ACCENTS, r * 5, r * 5 + 5, current));
            } else {
                accent.addView(swatchRow(PALETTE, 0, 6, current));
                accent.addView(swatchRow(PALETTE, 6, 12, current));
            }
            View hex = button(L.t("색 코드 직접 입력 (", "Enter color code (") + String.format("#%06X", current & 0xFFFFFF) + ")",
                    v -> askAccentHex(current));
            ((LinearLayout.LayoutParams) hex.getLayoutParams()).topMargin = Ui.dp(this, 16);   // 색 동그라미와 띄운다
            accent.addView(hex);
        }
        if (AppTheme.of(this).accentAdjusted()) {
            accent.addView(note(L.t("설정 화면에서는 가독성을 위해 색을 조금 조정해 표시할 수 있습니다. 키보드에는 고른 색 그대로 쓰입니다.",
                    "The color may look adjusted here for visibility. Accent keys on the keyboard use your original color, not the adjusted one.")));
        }
    }

    /**
     * 디자인 모드: 기본, Neumorphism, Metro, Nothing. 값은 예전처럼 모드마다 스위치(NEUMORPHISM, METRO, NOTHING)에 저장하되 하나만
     * 켜진다 (예전 백업은 NOTHING 없이도 그대로 읽힌다).
     */
    private static final int MODE_DEFAULT = 0, MODE_NEU = 1, MODE_METRO = 2, MODE_NOTHING = 3;
    /** 내 테마: 키보드를 보관함의 테마로 그린다 (설정 화면은 기본 모드 모양). 디자인 모드 스위치와 따로 THEME_CUSTOM에 저장한다. */
    private static final int MODE_CUSTOM = 4;

    /**
     * 테마 화면 맨 위의 '모드': 앱 전체의 디자인을 고른다. 모드마다 한 줄씩, 왼쪽에 그 모드의 키·스위치·슬라이더 그림(ModePreview), 오른쪽에 이름과
     * 설명을 둔다. 고르면 화면 전체의 모양이 바뀌므로 이 화면을 새 모양으로 다시 만든다.
     */
    private void buildDesignMode(MyThemesSection themes) {
        LinearLayout box = section(L.t("모드", "Mode"));
        box.setClipToPadding(false);   // 고른 줄의 바탕은 카드 안쪽 여백까지 넓게 깔리므로 여백에서 잘리지 않게
        // '키 소리'의 '모드' 링크로 들어오면 머리글만이 아니라 목록을 함께 깜빡인다.
        int at = list.indexOfChild(box);
        if (at > 0 && list.getChildAt(at - 1) instanceof TextView) markItem((TextView) list.getChildAt(at - 1), box);
        if (Metro.on) widgets.fieldHeader(box, L.t("모드", "Mode"));   // 소제목은 피벗 이름이 되므로 목록 위에 옅은 머리글
        int current = prefs.customThemeOn() ? MODE_CUSTOM : prefs.metro() ? MODE_METRO : prefs.nothing() ? MODE_NOTHING
                : prefs.neumorphism() ? MODE_NEU : MODE_DEFAULT;
        addModeRow(box, MODE_DEFAULT, current, "NewSwipe",
                L.t("Material 3 Expressive를 바탕으로 한 NewSwipe 기본 모드입니다.",
                        "NewSwipe's default mode, inspired by Material 3 Expressive."),
                false, false, false);
        if (SHOW_NEUMORPHISM || prefs.neumorphism()) {
            addModeRow(box, MODE_NEU, current, "Neumorphism",
                    L.t("빛과 그림자로 입체감을 살린 모드입니다. 키를 누르는 감각이 좋습니다.",
                            "A mode that brings out depth through light. Pressing keys feels better."),
                    true, false, false);
        }
        addModeRow(box, MODE_METRO, current, "Metro",
                L.t("Windows Phone의 디자인을 이어받은 모드입니다.",
                        "A mode that beautifully carries on the design of Windows Phone."),
                false, true, false);
        addModeRow(box, MODE_NOTHING, current, "Nothing",
                L.t("Nothing의 디자인을 따른 모드입니다. 깔끔한 단색과 개성 있는 글꼴이 특징입니다.",
                        "A mode based on Nothing's design, featuring clean monochrome and distinctive typography."),
                false, false, true);
        ThemeArt mine = new ThemeArt(this);
        mine.set(themes.modeArt(), "", current == MODE_CUSTOM, accentColor);
        modeRow(box, current == MODE_CUSTOM, L.t("내 테마", "My theme"),
                L.t("키 색·모양·테두리·키 배경을 마음대로 꾸민 나만의 키보드입니다.",
                        "Your own keyboard, with key colors, shapes, borders and backgrounds just the way you like."),
                mine, themes::switchOn);
        if (current == MODE_CUSTOM) {
            // 내 테마: 보관함(만들기·편집·가져오기)과 테마 갤러리는 '테마 사용자화' 화면에
            View custom = iconButton(L.t("테마 사용자화", "Customize themes"), Icons.MENU_THEME, v -> openSection(MY_THEMES));
            // 버튼의 아래 여백은 그대로 두고 (다른 카드의 마지막 버튼과 같게) 위 여백만 바꾼다
            if (custom.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                ((LinearLayout.LayoutParams) custom.getLayoutParams()).topMargin = Ui.dp(this, 10);
            }
            box.addView(custom);
        }
        if (current == MODE_METRO) {
            View tilesToggle = toggle(L.t("메인 화면을 타일로 보기", "Show main screen as tiles"),
                    L.t("설정 메뉴를 목록 대신 Windows Phone 시작 화면처럼 라이브 타일로 보여 줍니다.",
                            "Shows the settings menus as live tiles, like the Windows Phone Start screen, instead of a list."),
                    Prefs.METRO_TILES, prefs.metroTiles());
            LinearLayout.LayoutParams tlp = matchWrap();
            tlp.topMargin = Ui.dp(this, SettingsWidgets.METRO_TOGGLE_GAP_DP - 9);   // 위 설명과 항목 사이만큼 띄운다
            box.addView(tilesToggle, tlp);
        }
    }

    /**
     * 모드 고르기에 Neumorphism을 보일지 (잠시 숨겨야 할 때 false로). 숨겨도 기능과 저장된 값은 그대로이고, 이미 Neumorphism을 쓰고
     * 있으면 보인다.
     */
    private static final boolean SHOW_NEUMORPHISM = true;

    /** 모드를 골라 화면을 다시 만드는 중인지 (그사이 다른 줄을 또 눌러도 무시한다). */
    private boolean modeSwitching;

    /**
     * 모드 목록의 한 줄: 왼쪽에 그 모드의 키·스위치·슬라이더 그림, 오른쪽에 이름과 설명. 지금 모드는 강조색을 옅게 깐 둥근 바탕(Neumorphism은 안으로
     * 들어간 면, Metro는 바탕 없이)에 강조색 이름과 ✓, 그림 테두리도 강조색이다 (기능 고르기 창의 줄과 같은 모양).
     */
    private void addModeRow(LinearLayout box, int mode, int current, String name, String desc,
                            boolean neu, boolean metro, boolean nothing) {
        boolean selected = mode == current;
        // 그림은 지금 라이트/다크 설정과 고른 강조 색으로 그린다 (키는 키보드처럼 보정 전 색, 화면은 바탕에 맞게 보정한 색).
        // Nothing은 화면의 강조가 제목색이고 키보드의 강조색 키는 신호 빨강이다.
        boolean dark = AppTheme.isDark(this, prefs);
        int key = AppTheme.keyAccent(this, prefs, dark), shown = AppTheme.accent(this, prefs, dark);
        ModePreview art = new ModePreview(this,
                KeyboardTheme.preview(dark, key, AppTheme.onAccent(this, prefs, dark, key), neu, metro, nothing),
                AppTheme.preview(dark, shown, AppTheme.onAccent(this, prefs, dark, shown), neu, metro, nothing),
                L.t("가", "A"), prefs.keyRadiusDp(), (textColor & 0x00FFFFFF) | 0x24000000, accentColor, selected);
        modeRow(box, selected, name, desc, art, () -> {
            prefs.raw().edit().putBoolean(Prefs.NEUMORPHISM, mode == MODE_NEU).putBoolean(Prefs.METRO, mode == MODE_METRO)
                    .putBoolean(Prefs.NOTHING, mode == MODE_NOTHING).putBoolean(Prefs.THEME_CUSTOM, false).apply();
            return true;
        });
    }

    /**
     * 모드 목록의 한 줄 (그림 art와 이름·설명). 고르면 onPick을 부르고, true를 돌려주면(설정을 바꿨으면) 화면을 새 모양으로 다시 만든다.
     */
    private void modeRow(LinearLayout box, boolean selected, String name, String desc, View art,
                         java.util.function.BooleanSupplier onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int side = Metro.on ? 0 : Ui.dp(this, 10);   // Metro는 카드 여백이 없어 줄이 목록 왼쪽 선에 바로 붙는다
        row.setPadding(side, Ui.dp(this, 8), side, Ui.dp(this, 8));
        float r = Ui.dp(this, 14);
        row.setBackground(Ui.ripple(Ui.tint(textColor), selected && !Metro.on ? Ui.round(Ui.tint(accentColor), r) : null, r));
        if (NeuUi.on && selected) NeuUi.sunken(row, r);
        row.setSelected(selected);
        row.addView(art, new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 64)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(name);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTextColor(selected ? accentColor : textColor);
        if (Metro.on) Metro.text(title, Metro.sp(Metro.FONT_MEDIUM_LARGE), Metro.light(), 16);   // 검색은 원래 크기(16sp)로 찾는다
        else if (selected) title.setTypeface(Ui.bold(this));   // Metro: 고른 줄은 굵기 대신 강조색만
        texts.addView(title);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        d.setTextColor(hintColor);
        if (Metro.on) Metro.text(d, Metro.sp(Metro.FONT_NORMAL), Metro.regular(), 13);
        d.setLineSpacing(Ui.dp(this, 2), 1f);
        d.setPadding(0, Ui.dp(this, 2), 0, 0);
        texts.addView(d);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 14);
        row.addView(texts, tlp);
        if (selected) {
            TextView check = new TextView(this);
            check.setText("\u2713");
            check.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            check.setTypeface(Metro.on ? android.graphics.Typeface.DEFAULT : Ui.bold(this));
            check.setTextColor(accentColor);
            check.setPadding(Ui.dp(this, 8), 0, 0, 0);
            check.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(check);
            row.setContentDescription(name + ", " + desc + L.t(", 선택됨", ", selected"));
        }

        row.setOnClickListener(v -> {
            if (selected || modeSwitching) return;
            if (v.isHapticFeedbackEnabled()) {
                v.performHapticFeedback(Build.VERSION.SDK_INT >= 30 ? android.view.HapticFeedbackConstants.CONFIRM
                        : android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            }
            if (!onPick.getAsBoolean()) return;   // 바꾸지 않았다 (예: 내 테마가 없어 만들기 화면을 열었다)
            modeSwitching = true;
            settingsReplaced();
            recreateQuietly(false);
        });
        Metro.tilt(row);   // Metro: 목록 줄은 누르면 기울어진다
        markItem(title, row);

        LinearLayout.LayoutParams lp = matchWrap();
        lp.leftMargin = lp.rightMargin = -side;   // 글자는 다른 항목과 같은 선에, 고른 줄 바탕은 카드 가장자리 가까이까지
        lp.topMargin = lp.bottomMargin = Ui.dp(this, NeuUi.on ? 4 : 1);   // Neumorphism: 들어간 면의 그림자 자리
        box.addView(row, lp);
    }

    private static int indexOf(String[] values, String v) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(v)) return i;
        return 0;
    }

    private View choiceRow(String[] labels, int selected, java.util.function.IntConsumer onSelect) {
        return Ui.choiceRow(this, labels, selected, accentColor, onAccentColor, textColor, hintColor, onSelect);
    }

    /** 고르는 즉시 onSelect를 부르는 선택 줄 (화면을 다시 만들지 않고 그 자리에서 갱신할 때). */
    private LinearLayout choiceRowNow(String[] labels, int selected, java.util.function.IntConsumer onSelect) {
        return Ui.choiceRow(this, labels, selected, accentColor, onAccentColor, textColor, hintColor, 0, onSelect);
    }

    private View swatchRow(int[] palette, int from, int to, int current) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rlp = matchWrap();
        rlp.topMargin = Ui.dp(this, 6);
        row.setLayoutParams(rlp);
        for (int i = from; i < to; i++) {
            final int color = palette[i];
            final boolean square = Metro.on;
            final boolean selected = (color & 0xFFFFFF) == (current & 0xFFFFFF);
            final int mark = Color.luminance(color) > 0.5 ? 0xFF1D1E21 : 0xFFFFFFFF;
            final int ring = hintColor;
            View sw = new View(this) {
                private final android.graphics.Path path = new android.graphics.Path();
                private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                private final android.graphics.RectF face = new android.graphics.RectF();   // 그릴 때마다 만들지 않게

                @Override
                protected void onDraw(android.graphics.Canvas c) {
                    float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - Ui.dp(getContext(), 3);
                    if (NeuUi.on) {
                        // Neumorphism: 고른 색은 안으로 들어간 홈에 앉고, 나머지는 솟아오른 동그라미
                        r = Math.min(cx, cy) - NeuUi.spread(getContext(), NeuUi.SMALL) * 0.7f;
                        android.graphics.RectF f = face;
                        f.set(cx - r, cy - r, cx + r, cy + r);
                        if (selected) {
                            NeuUi.drawInset(getContext(), c, f, r, NeuUi.surface, p);
                            r -= Ui.dp(getContext(), 4);
                        } else {
                            NeuUi.drawRaised(getContext(), c, f, r, NeuUi.SMALL);
                        }
                    }
                    p.setStyle(android.graphics.Paint.Style.FILL);
                    p.setColor(color);
                    if (square) c.drawRect(cx - r, cy - r, cx + r, cy + r, p);
                    else c.drawCircle(cx, cy, r, p);
                    if (selected && square) {   // Metro: 고른 타일은 글자 색 테두리
                        p.setStyle(android.graphics.Paint.Style.STROKE);
                        p.setStrokeWidth(Ui.dp(getContext(), 3));
                        p.setColor(textColor);
                        float in = Ui.dp(getContext(), 1.5f);
                        c.drawRect(cx - r + in, cy - r + in, cx + r - in, cy + r - in, p);
                    }
                    if (selected) {
                        p.setStyle(android.graphics.Paint.Style.STROKE);
                        p.setStrokeWidth(Ui.dp(getContext(), 2));
                        p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                        p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                        p.setColor(mark);
                        path.rewind();
                        path.moveTo(cx - r * 0.38f, cy + r * 0.02f);
                        path.lineTo(cx - r * 0.1f, cy + r * 0.3f);
                        path.lineTo(cx + r * 0.4f, cy - r * 0.28f);
                        c.drawPath(path, p);
                    } else if (!square && (NeuUi.on ? AppTheme.contrast(color | 0xFF000000, cardColor) < 1.6
                            : Math.abs(color - cardColor) < 0x101010)) {   // 바탕에 묻히는 색은 옅은 테두리로
                        p.setStyle(android.graphics.Paint.Style.STROKE);
                        p.setStrokeWidth(Ui.dp(getContext(), 1));
                        p.setColor(ring);
                        c.drawCircle(cx, cy, r, p);
                    }
                }
            };
            sw.setClickable(true);
            sw.setContentDescription(String.format("#%06X", color & 0xFFFFFF));
            sw.setOnClickListener(v -> {
                prefs.raw().edit().putInt(Prefs.ACCENT_COLOR, color).apply();
                recreateQuietly(false);
            });
            Metro.tilt(sw);
            row.addView(sw, new LinearLayout.LayoutParams(0, Ui.dp(this, square ? 64 : 48), 1f));
        }
        return row;
    }

    private void askAccentHex(int current) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setText(String.format("#%06X", current & 0xFFFFFF));
        input.setSelection(input.getText().length());
        int pad = Ui.dp(this, 20);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        box.addView(input, matchWrap());
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("강조 색 코드", "Accent color code"))
                .setMessage(L.t("#RRGGBB 형식으로 적어 주세요.", "Enter it as #RRGGBB."))
                .setView(box)
                .setPositiveButton(L.t("적용", "Apply"), (d, w) -> {
                    try {
                        String v = input.getText().toString().trim();
                        if (!v.startsWith("#")) v = "#" + v;
                        int color = Color.parseColor(v) | 0xFF000000;
                        prefs.raw().edit().putInt(Prefs.ACCENT_COLOR, color).apply();
                        d.dismiss();   // 대화상자를 닫고 다시 만들어야 창이 남지 않는다
                        recreateQuietly(false);
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, L.t("색 코드를 읽을 수 없습니다", "Can't read the color code"), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private void buildWords() {
        LinearLayout suggest = section(L.t("단어 추천", "Word suggestions"));
        View fullBar = subGroup(toggle(L.t("도구 막대 전체를 쓰기", "Use full toolbar"),
                L.t("추천 단어가 있을 때 도구 막대 전체를 추천에 씁니다.", "Uses the whole toolbar for suggestions while they are shown."),
                Prefs.SUGGEST_FULL_BAR, prefs.suggestFullBar()),
                toggle(L.t("추천 단어 뒤에 공백 포함", "Add space after suggestions"),
                        L.t("추천 단어를 입력할 때 뒤에 공백을 붙입니다.", "Adds a space after the suggestion you pick. When off, only the word is typed."),
                        Prefs.SUGGEST_SPACE, prefs.suggestSpace()),
                toggle(L.t("다음 단어 예측", "Next-word prediction"),
                        L.t("앞 단어 다음에 자주 오는 단어를 미리 보여 줍니다 (예: '좋은' 다음에 하루·아침). ", "Shows words that often come after the previous word (e.g. after '좋은': 하루, 아침). "),
                        Prefs.PREDICT_NEXT, prefs.predictNext()),
                pickSwipeRow());
        suggest.addView(toggle(L.t("단어 추천", "Word suggestions"), L.t("입력 중인 단어를 예측해 도구 막대에 보여 줍니다. ", "Shows predicted words on the toolbar as you type. "),
                Prefs.SUGGEST_WORDS, prefs.suggestWords(), fullBar));
        suggest.addView(fullBar);

        LinearLayout shortcut = section(L.t("단축어", "Text shortcuts"));
        View shortcutGroup = fold(button(L.t("단축어 사용자화", "Customize text shortcuts"), v -> startActivity(new Intent(this, ShortcutEditorActivity.class))));
        shortcut.addView(toggle(L.t("단축어 사용", "Use text shortcuts"), L.t("정해 둔 줄임말을 입력하면 그 문장을 추천란에 표시합니다 (예: ㅈㄱㅈ → 지금 가는 중)", "Type a shortcut you set to see its phrase in the suggestions (e.g. ㅈㄱㅈ → 지금 가는 중)"),
                Prefs.SHORTCUTS_ENABLED, prefs.shortcutsEnabled(), shortcutGroup));
        shortcut.addView(shortcutGroup);

        LinearLayout correct = section(L.t("자동 수정", "Autocorrect"));
        correct.addView(toggle(L.t("자동 수정", "Autocorrect"), L.t("스페이스바를 누를 때 오타를 사전의 단어로 고칩니다. 고친 직후 ⌫를 누르면 되돌리며, 같은 단어를 두 번 되돌리면 더는 고치지 않습니다.", "When you press space, replaces a likely typo with a word from the dictionary. Press ⌫ right after to undo; undo twice and it learns the word and stops correcting it."),
                Prefs.AUTO_CORRECT, prefs.autoCorrect()));

        LinearLayout learn = section(L.t("입력한 단어 학습", "Learn typed words"));
        learn.addView(toggle(L.t("입력한 단어 학습", "Learn typed words"), L.t("자주 입력하는 단어를 기억해 추천에서 먼저 보여 주고, 자동 수정에서 제외합니다. 단어 추천이나 자동 수정이 켜져 있을 때만 적용됩니다.", "Remembers words you type often, shows them first in suggestions, and keeps autocorrect from changing them. Works only when word suggestions or autocorrect is on."),
                Prefs.LEARN_WORDS, prefs.learnWords()));
        learn.addView(toggle(L.t("단어를 지울 때 확인", "Confirm before deleting words"), L.t("학습한 단어를 지울 때 한 번 더 확인합니다.", "Asks again before you delete a learned word."),
                Prefs.CONFIRM_LEARNED_DELETE, prefs.confirmLearnedDelete()));
        learn.addView(button(L.t("학습한 단어 보기", "View learned words"), v -> openSection(LEARNED)));
        learn.addView(button(L.t("학습하지 않는 단어 보기", "View blocked words"), v -> openSection(BLOCKED)));
        learn.addView(trashButton(L.t("학습한 단어 모두 지우기", "Delete all learned words"), v -> AppTheme.dialogBuilder(this)
                .setTitle(L.t("학습한 단어 모두 지우기", "Delete all learned words"))
                .setMessage(L.t("학습한 단어, 입력 기록, 자동 수정 기록, 일본어·중국어·한자 변환 기록을 모두 지웁니다. 되돌릴 수 없습니다.", "Deletes the words the keyboard remembers, the typing history used to order suggestions (frequent words and word pairs), words picked from suggestions for autocorrect, and the Japanese, Chinese and Hanja conversion candidates you picked often. This can't be undone."))
                .setPositiveButton(L.t("모두 지우기", "Delete all"), (d, w) -> {
                    UserDictionary.shared(getFilesDir()).clear();
                    UsageHistory.shared(getFilesDir()).clear();
                    CorrectionMemory.shared(getFilesDir()).clear();
                    forgetCjkLearning(com.alternative_studios.newswipe.cjk.CjkComposer.JA, com.alternative_studios.newswipe.cjk.CjkComposer.ZH,
                            com.alternative_studios.newswipe.cjk.CjkPack.HANJA);
                    Toast.makeText(this, L.t("학습한 단어를 지웠습니다", "Learned words deleted"), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show()));

        addTouchAdapt();

        // 자동 완성: 서비스(Autofill with Google, 삼성 패스 등)의 제안을 도구 막대 자리에 칩으로 (Android 11 이상).
        LinearLayout autofill = section(L.t("자동 완성", "Autofill"));
        if (Build.VERSION.SDK_INT >= 30) {
            autofill.addView(toggle(L.t("자동 완성 제안", "Autofill suggestions"),
                    L.t("자동 완성 서비스의 내용(예: 아이디와 비밀번호, 인증 코드)을 도구 막대에 보여 줍니다. ", "Shows content from your autofill service (e.g. usernames, passwords, verification codes) on the toolbar. "),
                    Prefs.AUTOFILL_INLINE, prefs.autofillInline()));
            autofill.addView(note(L.t("기기 설정에서 고른 자동 완성 서비스(Autofill with Google, 삼성 패스 등)를 사용합니다. ", "Uses the autofill service chosen in device settings (Autofill with Google, Samsung Pass, etc.). ")));
        } else {
            autofill.addView(note(L.t("Android 11 이상에서 쓸 수 있습니다. 이 기기에서는 앱 안에 뜨는 원래의 자동 완성 목록을 쓰세요.", "Available on Android 11 and later. On this device, use the app's own autofill list.")));
        }

        LinearLayout about = section(L.t("개인 정보", "Privacy"));
        about.addView(note(Edition.ONLINE
                ? L.t("입력과 학습은 모두 기기 안에서 처리되며 인터넷을 쓰지 않습니다. 비밀번호·이메일 입력란의 글은 학습하지 않습니다.",
                "Typing and learning are processed only on your device, without the internet. Nothing is learned on password or email fields.")
                : L.t("모든 처리는 기기 안에서 이루어지며 인터넷을 쓰지 않습니다. 비밀번호·이메일 입력란의 글은 학습하지 않습니다.", "Everything is processed on your device, without the internet. Nothing is learned on password or email fields.")));

        buildDictionaryPack();
    }

    /**
     * 한국어 사전: 앱에 든 기본 사전 대신 쓸 사전 팩을 가져오거나 지운다. 팩은 사용자가 브라우저로 받은 zip 파일이며
     * 파일 고르기 창으로 가져온다. 온라인 판은 '사전 팩 받기'로 GitHub의 최신 팩을 바로 받아 설치한다.
     */
    private void buildDictionaryPack() {
        LinearLayout dict = section(L.t("한국어 사전", "Korean dictionary"));
        DictionaryPack.Info info = DictionaryPack.installed(getFilesDir());
        if (info == null) {
            dict.addView(note(L.t("기본 사전을 사용 중입니다. 사전 팩을 가져오면 더 정확한 추천을 받을 수 있습니다.", "Using the built-in dictionary included with NewSwipe. Import a dictionary pack with more words and word pairs for better suggestions.")));
        } else {
            StringBuilder b = new StringBuilder();
            b.append(info.name);
            if (!info.version.isEmpty()) b.append(" ").append(info.version);
            b.append(L.t("\n단어 ", "\n")).append(String.format(java.util.Locale.ROOT, "%,d", info.words)).append(L.t("개", " words"));
            if (info.pairs > 0) b.append(L.t(" · 단어 쌍 ", " · ")).append(String.format(java.util.Locale.ROOT, "%,d", info.pairs)).append(L.t("개", " word pairs"));
            b.append(" · ").append(String.format(java.util.Locale.ROOT, "%.1f", info.bytes / 1048576.0)).append("MB");
            if (!info.description.isEmpty()) b.append("\n").append(info.description);
            if (!info.attribution.isEmpty() || !info.license.isEmpty()) {
                b.append(L.t("\n출처: ", "\nSource: ")).append(info.attribution);
                if (!info.license.isEmpty()) b.append(" (").append(info.license).append(")");
            }
            dict.addView(note(b.toString()));
        }
        Online online = Edition.online(prefs);
        if (online != null) {
            // 온라인 판: 받으면 바로 설치되므로 파일로 가져오기는 두지 않는다. 설치했으면 같은 자리에서 새 팩이 있는지 확인한다.
            dict.addView(button(info == null ? L.t("사전 팩 받기", "Get dictionary pack") : L.t("업데이트 확인", "Check for updates"),
                    v -> online.getPack(this, DictionaryPack.RELEASE_NAME, L.t("사전 팩", "dictionary pack"), info == null ? null : info.version,
                            this::installDictionaryPack, this::onDictionaryPackInstalled)));
        } else {
            dict.addView(button(L.t("사전 팩 받는 곳", "Get dictionary packs"), v -> openUrl(SOURCE_URL + "/releases?q=ko-standard&expanded=true")));   // 사전 팩 릴리스만 (검색은 태그가 아니라 제목·설명에서 찾는다)
            dict.addView(iconButton(L.t("사전 팩 가져오기", "Import dictionary pack"), Icons.IMPORT, v -> SettingsImport.pick(this, REQ_DICT)));
        }
        if (info != null) {
            if (!info.licenseText.isEmpty()) {
                dict.addView(button(L.t("사전 팩의 라이선스 보기", "View dictionary pack license"), v -> AppTheme.dialogBuilder(this)
                        .setTitle(info.name)
                        .setMessage(info.licenseText)
                        .setPositiveButton(L.t("닫기", "Close"), null)
                        .show()));
            }
            dict.addView(trashButton(L.t("기본 사전으로 되돌리기", "Restore built-in dictionary"), v -> AppTheme.dialogBuilder(this)
                    .setTitle(L.t("기본 사전으로 되돌리기", "Restore built-in dictionary"))
                    .setMessage(L.t("가져온 사전 팩을 지우고 기본 사전으로 돌아갑니다. 학습한 단어와 입력 기록은 유지됩니다.", "Deletes the imported dictionary pack and uses the built-in dictionary. Learned words and typing history are kept."))
                    .setPositiveButton(L.t("되돌리기", "Reset"), (d, w) -> {
                        DictionaryPack.remove(getFilesDir());
                        Toast.makeText(this, L.t("기본 사전으로 되돌렸습니다", "Restored the built-in dictionary"), Toast.LENGTH_SHORT).show();
                        recreateQuietly(false);
                    })
                    .setNegativeButton(L.t("취소", "Cancel"), null)
                    .show()));
        }
        dict.addView(note(L.t("사전 팩마다 데이터 출처와 라이선스가 다르니 가져오기 전에 확인하세요.", "Each dictionary pack has its own data source and license, so check them before importing.")));
    }

    /** 팩 설치 결과: 성공했는지, 알릴 말, 설치한 언어(언어 팩만). */
    private static final class PackResult {
        final boolean ok;
        final String message, lang;

        PackResult(boolean ok, String message, String lang) {
            this.ok = ok;
            this.message = message;
            this.lang = lang;
        }
    }

    /** 고른 사전 팩 파일을 검사해 설치한다 (크기가 커서 따로 처리한다). */
    private void importDictionaryPack(android.net.Uri uri) {
        Toast.makeText(this, L.t("사전 팩을 확인하는 중입니다…", "Checking dictionary pack…"), Toast.LENGTH_SHORT).show();
        Context app = getApplicationContext();
        new Thread(() -> {
            PackResult r;
            try (java.io.InputStream in = app.getContentResolver().openInputStream(uri)) {
                r = in == null ? new PackResult(false, L.t("사전 팩을 가져오지 못했습니다: ", "Couldn't import the dictionary pack: ")
                        + L.t("파일을 열지 못했습니다", "Couldn't open the file"), null) : installDictionaryPack(in);
            } catch (Exception e) {
                r = new PackResult(false, L.t("사전 팩을 가져오지 못했습니다: ", "Couldn't import the dictionary pack: ") + e.getMessage(), null);
            }
            PackResult result = r;
            runOnUiThread(() -> onDictionaryPackInstalled(result));
        }).start();
    }

    /** 사전 팩 zip(파일이나 온라인 판이 받는 중인 것)을 검사해 설치한다. 백그라운드 스레드에서 부른다. */
    private PackResult installDictionaryPack(java.io.InputStream in) {
        try {
            DictionaryPack.Info info = DictionaryPack.install(in, getApplicationContext().getFilesDir());
            return new PackResult(true, L.t("'" + info.name + "' 사전을 가져왔습니다", "Imported the '" + info.name + "' dictionary"), null);
        } catch (PackFiles.InvalidPackException e) {
            return new PackResult(false, L.t("가져올 수 없는 사전 팩입니다: ", "Can't import this dictionary pack: ") + e.getMessage(), null);
        } catch (Exception e) {
            return new PackResult(false, L.t("사전 팩을 가져오지 못했습니다: ", "Couldn't import the dictionary pack: ") + e.getMessage(), null);
        }
    }

    private void onDictionaryPackInstalled(PackResult r) {
        Toast.makeText(getApplicationContext(), r.message, Toast.LENGTH_LONG).show();
        if (r.ok && !isFinishing()) recreateQuietly(false);
    }

    /** 학습한 단어·학습하지 않는 단어 화면의 검색어 (비어 있으면 모두 보인다). */
    private String wordQuery = "";

    /**
     * 처음 그릴 때 읽어 정렬해 둔 학습한 단어({단어, 횟수, 마지막 시각}, 많이 쓴 순)와 학습하지 않는 단어. 검색할 때는 파일을
     * 다시 읽거나 정렬하지 않고 이것을 거른다. 지우거나 되돌리면 여기서도 뺀다.
     */
    private java.util.List<String[]> learnedCache;
    private java.util.List<String> blockedCache;
    /** 단어 검색은 입력이 멈추고 이만큼 지나서 다시 그린다 (한글은 자모를 칠 때마다 검색어가 바뀐다). */
    private static final int WORD_SEARCH_DELAY_MS = 200;
    private final Runnable wordSearchRedraw = this::redrawWordList;

    /** 단어 검색: 검색어가 바뀌면 잠깐 기다렸다가 목록을 그 검색어로 다시 그린다. */
    private void onWordSearch(String raw) {
        String q = raw == null ? "" : raw.trim();
        if (q.equals(wordQuery)) {
            uiHandler.removeCallbacks(wordSearchRedraw);   // 바뀌었다가 되돌아왔으면 다시 그리지 않는다
            return;
        }
        pendingWordQuery = q;
        uiHandler.removeCallbacks(wordSearchRedraw);
        uiHandler.postDelayed(wordSearchRedraw, q.isEmpty() ? 0 : WORD_SEARCH_DELAY_MS);
    }

    private String pendingWordQuery = "";

    private void redrawWordList() {
        if (isFinishing() || isDestroyed() || pendingWordQuery.equals(wordQuery)) return;
        wordQuery = pendingWordQuery;
        String id = getIntent().getStringExtra(EXTRA_SECTION);
        list.removeAllViews();
        if (LEARNED.equals(id)) buildLearned();
        else if (BLOCKED.equals(id)) buildBlocked();
    }

    /** 검색 결과가 없을 때의 안내. */
    private void noWordMatch() {
        card().addView(note(L.t("'" + wordQuery + "'" + com.alternative_studios.newswipe.suggest.WordSuggester.objectParticle(wordQuery)
                + " 포함한 단어가 없습니다.", "No words contain '" + wordQuery + "'.")));
    }

    /** 한 번에 그리는 학습한 단어 줄 수. 더 있으면 '더 보기'로 이어서 그린다 (수천 줄을 한꺼번에 만들지 않도록). */
    private static final int LEARNED_PAGE = 200;
    /** 검색하는 동안 한 번에 그리는 줄 수 (칠 때마다 다시 그리므로 적게). */
    private static final int SEARCH_PAGE = 50;

    private int wordPage() {
        return wordQuery.isEmpty() ? LEARNED_PAGE : SEARCH_PAGE;
    }

    /** 학습한 단어 목록 (많이 쓴 순). 줄마다 오른쪽 휴지통 버튼으로 지운다. */
    private void buildLearned() {
        UserDictionary dict = UserDictionary.shared(getFilesDir());
        if (learnedCache == null) {
            java.util.List<String[]> read = dict.snapshot();
            // 문자열을 비교할 때마다 숫자로 풀지 않게 한 번만 푼다
            java.util.Map<String[], long[]> key = new java.util.IdentityHashMap<>();
            for (String[] w : read) key.put(w, new long[]{Long.parseLong(w[1]), Long.parseLong(w[2])});
            read.sort((a, b) -> {
                long[] ka = key.get(a), kb = key.get(b);
                int c = Long.compare(kb[0], ka[0]);
                return c != 0 ? c : Long.compare(kb[1], ka[1]);
            });
            learnedCache = read;
        }
        java.util.List<String[]> all = new java.util.ArrayList<>(learnedCache);
        if (all.isEmpty()) {
            card().addView(note(L.t("아직 학습한 단어가 없습니다. 단어 추천이나 자동 수정을 켜고 입력하면 자주 쓰는 단어가 여기에 표시됩니다.", "No learned words yet. Turn on word suggestions or autocorrect and type, and the words you use often will appear here.")));
            return;
        }
        boolean searching = !wordQuery.isEmpty();
        if (searching) {
            all.removeIf(w -> !UserDictionary.matchesQuery(w[0], wordQuery));
            if (all.isEmpty()) {
                noWordMatch();
                return;
            }
        }
        // 두 번 이상 쓴 단어(실제로 쓰이는 것)와, 한 번만 쓴 후보를 나눈다.
        java.util.List<String[]> known = new java.util.ArrayList<>(), candidates = new java.util.ArrayList<>();
        for (String[] w : all) {
            (Integer.parseInt(w[1]) >= UserDictionary.KNOWN_COUNT ? known : candidates).add(w);
        }
        TextView summary = note("");
        card().addView(summary);
        int[] remaining = {known.size(), candidates.size()};
        Runnable updateSummary = () -> summary.setText(remaining[0] + remaining[1] == 0
                ? (searching ? L.t("찾은 단어를 모두 지웠습니다.", "Deleted all matching words.") : L.t("학습한 단어를 모두 지웠습니다.", "Deleted all learned words."))
                : searching
                ? L.t("'" + wordQuery + "' 검색 결과: 학습한 단어 " + remaining[0] + "개, 한 번 입력한 단어 " + remaining[1] + "개 (많이 쓴 순서)",
                        "Results for '" + wordQuery + "': " + remaining[0] + " learned, " + remaining[1] + " candidates (most used first)")
                : L.t("학습한 단어 " + remaining[0] + "개, 한 번 입력한 단어 " + remaining[1] + "개 (많이 쓴 순서). "
                + "학습한 단어는 추천에 먼저 나오고 자동 수정에서 제외됩니다.",
                        remaining[0] + " learned words, " + remaining[1] + " candidates, most used first. "
                + "Learned words come first in suggestions and are never autocorrected."));
        updateSummary.run();

        if (!known.isEmpty()) {
            LinearLayout words = learnedCard(L.t("학습한 단어", "Learned words"));
            addLearnedRows(words, known, 0, dict, remaining, 0, updateSummary);
        }
        if (!candidates.isEmpty() && searching) {
            // 검색 중에는 찾은 후보를 바로 보인다.
            addLearnedRows(learnedCard(L.t("한 번 입력한 단어", "Candidates (typed once)")), candidates, 0, dict, remaining, 1, updateSummary);
        } else if (!candidates.isEmpty()) {
            // 후보는 실제로 쓰이지 않으므로 접어 둔다.
            LinearLayout cands = learnedCard(L.t("한 번 입력한 단어", "Candidates (typed once)"));
            TextView open = new TextView(this);
            open.setText(L.t("한 번 입력한 단어 " + candidates.size() + "개 보기 · 한 번 더 입력하면 학습합니다",
                    "Show " + candidates.size() + " candidates · Type one once more to learn it"));
            open.setTextColor(accentColor);
            open.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            open.setGravity(Gravity.CENTER);
            open.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            open.setBackground(Ui.ripple(hintColor & 0x00FFFFFF | 0x33000000, null, 0));
            open.setOnClickListener(v -> {
                cands.removeView(open);
                addLearnedRows(cands, candidates, 0, dict, remaining, 1, updateSummary);
            });
            cands.addView(open);
        }
    }

    private LinearLayout learnedCard(String title) {
        return menuCard(section(title));
    }

    /** slot: remaining에서 이 목록의 개수가 들어 있는 칸 (0 = 학습한 단어, 1 = 후보). */
    private void addLearnedRows(LinearLayout words, java.util.List<String[]> all, int from, UserDictionary dict,
                                int[] remaining, int slot, Runnable updateSummary) {
        int to = Math.min(all.size(), from + wordPage());
        for (int i = from; i < to; i++) {
            String[] w = all.get(i);
            if (words.getChildCount() > 0) words.addView(divider());
            words.addView(learnedRow(words, w[0], Integer.parseInt(w[1]), dict, remaining, slot, updateSummary));
        }
        if (to < all.size()) {
            TextView more = new TextView(this);
            more.setText(L.t("더 보기 (" + (all.size() - to) + "개 남음)", "Show more (" + (all.size() - to) + " left)"));
            more.setTextColor(accentColor);
            more.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
            more.setBackground(Ui.ripple(hintColor & 0x00FFFFFF | 0x33000000, null, 0));
            more.setOnClickListener(v -> {
                words.removeView(more);
                addLearnedRows(words, all, to, dict, remaining, slot, updateSummary);
            });
            words.addView(divider());
            words.addView(more);
        }
    }

    private View learnedRow(LinearLayout words, String word, int count, UserDictionary dict,
                            int[] remaining, int slot, Runnable updateSummary) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(word);
        t.setTextColor(textColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        texts.addView(t);
        TextView d = new TextView(this);
        d.setText(L.t(count + "회 입력", count == 1 ? "Typed once" : "Typed " + count + " times"));
        d.setTextColor(hintColor);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        texts.addView(d);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        IconButton trash = new IconButton(this, Icons.TRASH, hintColor, hintColor & 0x00FFFFFF | 0x33000000, L.t("'" + word + "' 지우기", "Delete '" + word + "'"));
        Runnable delete = () -> {
            boolean korean = word.codePoints().anyMatch(c -> c >= 0xAC00 && c <= 0xD7A3);
            dict.forget(word, korean);   // 지운 단어는 다시 학습하지 않는다
            if (learnedCache != null) learnedCache.removeIf(w -> w[0].equals(word));
            if (blockedCache != null && !blockedCache.contains(word)) blockedCache.add(word);
            if (korean) UsageHistory.shared(getFilesDir()).remove(word);
            // 줄과 그 위(첫 줄이면 아래)의 구분선을 함께 뗀다.
            int idx = words.indexOfChild(row);
            if (idx > 0) words.removeViewAt(idx - 1);
            else if (words.getChildCount() > 1) words.removeViewAt(1);
            words.removeView(row);
            // '더 보기'만 남았을 때 맨 위에 남는 구분선도 뗀다.
            if (words.getChildCount() > 0 && !(words.getChildAt(0) instanceof TextView)
                    && !(words.getChildAt(0) instanceof LinearLayout)) {
                words.removeViewAt(0);
            }
            if (words.getChildCount() == 0) {
                // 다 지웠으면 빈 카드와 그 제목을 숨긴다.
                words.setVisibility(View.GONE);
                int at = list.indexOfChild(words);
                if (at > 0) list.getChildAt(at - 1).setVisibility(View.GONE);
            }
            remaining[slot]--;
            updateSummary.run();
            Toast.makeText(this, L.t("'" + word + "'" + com.alternative_studios.newswipe.suggest.WordSuggester.objectParticle(word)
                    + " 지웠습니다. 다시 학습하지 않습니다", "Deleted '" + word + "'. It won't be learned again"), Toast.LENGTH_SHORT).show();
        };
        trash.setOnClickListener(v -> {
            if (prefs.confirmLearnedDelete()) confirmLearnedDelete(word, delete);
            else delete.run();
        });
        row.addView(trash, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        return row;
    }

    /**
     * 학습하지 않는 단어 목록 (사용자가 학습한 단어나 입력 기록을 지운 단어, 사전 순). 줄마다 오른쪽 버튼으로 목록에서 빼면
     * 다시 학습한다.
     */
    private void buildBlocked() {
        UserDictionary dict = UserDictionary.shared(getFilesDir());
        if (blockedCache == null) blockedCache = dict.blockedSnapshot();
        java.util.List<String> all = new java.util.ArrayList<>(blockedCache);
        if (all.isEmpty()) {
            card().addView(note(L.t("학습하지 않는 단어가 없습니다. 학습한 단어를 지우면 여기에 표시되며, 다시 학습하지 않습니다.", "No blocked words. When you delete a learned word (in settings, or by long-pressing a suggestion), it won't be learned again and appears here.")));
            return;
        }
        boolean searching = !wordQuery.isEmpty();
        if (searching) {
            all.removeIf(w -> !UserDictionary.matchesQuery(w, wordQuery));
            if (all.isEmpty()) {
                noWordMatch();
                return;
            }
        }
        TextView summary = note("");
        card().addView(summary);
        int[] remaining = {all.size()};
        Runnable updateSummary = () -> summary.setText(remaining[0] == 0
                ? (searching ? L.t("찾은 단어를 모두 목록에서 뺐습니다.", "Removed all matching words from the list.") : L.t("학습하지 않는 단어가 없습니다.", "No blocked words."))
                : searching
                ? L.t("'" + wordQuery + "' 검색 결과: 학습하지 않는 단어 " + remaining[0] + "개",
                        "Results for '" + wordQuery + "': " + remaining[0] + " blocked words")
                : L.t("학습하지 않는 단어 " + remaining[0] + "개. 되돌리기 버튼을 누르면 목록에서 빠지고 다시 학습합니다.",
                        remaining[0] + " blocked words. These were deleted, so they aren't learned even if you type them again. "
                + "Tap the restore button to remove a word from the list and learn it again."));
        updateSummary.run();
        LinearLayout words = learnedCard(L.t("학습하지 않는 단어", "Blocked words"));
        addBlockedRows(words, all, 0, dict, remaining, updateSummary);
    }

    private void addBlockedRows(LinearLayout words, java.util.List<String> all, int from, UserDictionary dict,
                                int[] remaining, Runnable updateSummary) {
        int to = Math.min(all.size(), from + wordPage());
        for (int i = from; i < to; i++) {
            if (words.getChildCount() > 0) words.addView(divider());
            words.addView(blockedRow(words, all.get(i), dict, remaining, updateSummary));
        }
        if (to < all.size()) {
            TextView more = new TextView(this);
            more.setText(L.t("더 보기 (" + (all.size() - to) + "개 남음)", "Show more (" + (all.size() - to) + " left)"));
            more.setTextColor(accentColor);
            more.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
            more.setBackground(Ui.ripple(hintColor & 0x00FFFFFF | 0x33000000, null, 0));
            more.setOnClickListener(v -> {
                words.removeView(more);
                addBlockedRows(words, all, to, dict, remaining, updateSummary);
            });
            words.addView(divider());
            words.addView(more);
        }
    }

    private View blockedRow(LinearLayout words, String word, UserDictionary dict, int[] remaining, Runnable updateSummary) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
        TextView t = new TextView(this);
        t.setText(word);
        t.setTextColor(textColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        IconButton restore = new IconButton(this, Icons.UNDO, hintColor, hintColor & 0x00FFFFFF | 0x33000000,
                L.t("'" + word + "' 다시 학습하기", "Learn '" + word + "' again"));
        restore.setOnClickListener(v -> {
            dict.unblock(word);
            if (blockedCache != null) blockedCache.remove(word);
            int idx = words.indexOfChild(row);
            if (idx > 0) words.removeViewAt(idx - 1);
            else if (words.getChildCount() > 1) words.removeViewAt(1);
            words.removeView(row);
            if (words.getChildCount() > 0 && !(words.getChildAt(0) instanceof TextView)
                    && !(words.getChildAt(0) instanceof LinearLayout)) {
                words.removeViewAt(0);
            }
            if (words.getChildCount() == 0) {
                words.setVisibility(View.GONE);
                int at = list.indexOfChild(words);
                if (at > 0) list.getChildAt(at - 1).setVisibility(View.GONE);
            }
            remaining[0]--;
            updateSummary.run();
            Toast.makeText(this, L.t("'" + word + "'" + com.alternative_studios.newswipe.suggest.WordSuggester.objectParticle(word)
                    + " 다시 학습합니다", "'" + word + "' will be learned again"), Toast.LENGTH_SHORT).show();
        });
        row.addView(restore, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        return row;
    }

    /** 학습한 단어를 지울지 묻는다. '다시 보지 않음'을 체크하고 삭제하면 다음부터는 묻지 않는다. */
    private void confirmLearnedDelete(String word, Runnable delete) {
        Context dc = AppTheme.dialogContext(this);
        android.widget.CheckBox dontAsk = new android.widget.CheckBox(dc);
        dontAsk.setText(L.t("다시 보지 않음", "Don't show again"));
        dontAsk.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        android.widget.FrameLayout box = new android.widget.FrameLayout(dc);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, 0);
        box.addView(dontAsk);
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("학습한 단어 지우기", "Delete learned word"))
                .setMessage(L.t("'" + word + "'" + com.alternative_studios.newswipe.suggest.WordSuggester.objectParticle(word) + " 지울까요? "
                        + "지운 단어는 다시 학습하지 않습니다 ('학습하지 않는 단어 보기'에서 되돌릴 수 있습니다).",
                        "Delete '" + word + "'? Deleted words aren't learned again (you can undo this in 'View blocked words')."))
                .setView(box)
                .setPositiveButton(L.t("지우기", "Delete"), (d, w) -> {
                    // 취소했을 때는 체크해도 저장하지 않는다 (실수로 체크한 채 닫는 경우).
                    if (dontAsk.isChecked()) prefs.raw().edit().putBoolean(Prefs.CONFIRM_LEARNED_DELETE, false).apply();
                    delete.run();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private Feedback vibePreview;

    private Feedback vibePreview() {
        if (vibePreview == null) vibePreview = new Feedback(this, false);   // 키음은 키 소리 고르기 창에서만 읽는다
        vibePreview.configure(prefs);
        return vibePreview;
    }

    /** 방금 바꾼 일반 키 진동 설정(직접 정한 길이·강도)을 바로 느껴 보게 한다. */
    private void previewVibration() {
        vibePreview().previewChannel(Feedback.CH_KEY, list);
    }

    /**
     * 진동 방식을 고르기 창에 보이는 차례 ('진동 없음' 다음). 사용자 설정은 primitive를 쓸 수 있는 기기이거나
     * (primitive 틱·클릭과 세기) 일반 키일 때(길이와 강도)만 있다.
     */
    private static int[] styleOrder(boolean customAllowed) {
        return customAllowed
                ? new int[]{Feedback.STYLE_TICK, Feedback.STYLE_CLICK, Feedback.STYLE_HEAVY_CLICK, Feedback.STYLE_SYSTEM, Feedback.STYLE_CUSTOM}
                : new int[]{Feedback.STYLE_TICK, Feedback.STYLE_CLICK, Feedback.STYLE_HEAVY_CLICK, Feedback.STYLE_SYSTEM};
    }

    /** 사용자 설정의 primitive 이름 (Feedback.PRIMITIVE_* 차례). */
    private static String[] primitiveLabels() {
        return new String[]{L.t("틱 (primitive)", "Tick (primitive)"), L.t("클릭 (primitive)", "Click (primitive)")};
    }

    /** 설정 화면의 키 진동 목록에서 '진동 없음' (키 진동 스위치를 끈 것). */
    private static final int STYLE_NONE = Feedback.STYLE_NONE;

    /** 일반 키 진동 방식의 이름 ({@link Feedback#normalizeStyle}로 바꾼 값, 또는 STYLE_NONE). */
    private static String styleLabel(int style) {
        switch (style) {
            case STYLE_NONE: return L.t("진동 없음", "No vibration");
            case Feedback.STYLE_TICK: return L.t("틱", "Tick");
            case Feedback.STYLE_HEAVY_CLICK: return L.t("묵직한 클릭", "Heavy click");
            case Feedback.STYLE_CUSTOM: return L.t("사용자 설정", "Custom");
            case Feedback.STYLE_SYSTEM: return L.t("시스템 기본", "System default");
            default: return L.t("클릭", "Click");
        }
    }

    /**
     * 진동을 고르는 드롭다운 (기본값에는 '기본'이 붙는다). 항목을 누르면 바로 그 진동으로 바꾸고 울려 주며, 목록은 닫히지 않아
     * 여러 개를 느껴 보고 비교할 수 있다. 바깥을 누르면 닫힌다. Metro에서는 울려 주고 바로 닫힌다.
     *
     * @param preview 항목을 눌렀을 때 그 진동을 울린다 (누른 항목 뷰, 목록 차례)
     * @param onPick  바뀐 목록 차례를 알려 준다
     */
    private void pickVibration(View anchor, String[] labels, int current, int defaultIndex,
                               java.util.function.ObjIntConsumer<View> preview, java.util.function.IntConsumer onPick) {
        DropdownMenu m = DropdownMenu.of(anchor, labels, current).defaultIndex(defaultIndex).preview(preview);
        if (!Metro.on) m.keepOpen();   // Metro: 키 소리처럼 고르면 울려 주고 바로 닫힌다
        m.show(onPick);
    }

    /**
     * 진동 없음·틱·클릭·강한 클릭·시스템 기본·사용자 설정 중에서 고르는 줄과 그 하위 항목.
     * '진동 없음'은 onKey 스위치를 끈 것이다 (onKey가 null이면 styleKey에 STYLE_NONE으로 저장한다). 사용자 설정이면 primitive 틱·클릭과 세기 막대가
     * (primitive를 못 쓰는 기기의 일반 키는 길이·강도 막대가), 시스템 기본이면 안내가 펼쳐진다.
     * 고르기 창에서 항목을 누르면 그 진동을 바로 울려 준다.
     *
     * @param channel      Feedback.CH_*
     * @param on           지금 켜져 있는가 (onKey)
     * @param storedStyle  저장된 진동 방식 (styleKey)
     * @param defaultStyle '기본값'으로 돌아갈 방식
     * @param primKey      사용자 설정의 primitive (Feedback.PRIMITIVE_*)
     * @param defaultPrim  primitive의 기본값
     * @param ampKey       사용자 설정의 세기 %
     * @param extra        하위 항목 끝에 더 붙일 것 (일반 키의 키 종류별 진동)
     * @return {줄, 하위 항목 묶음}: 하위 항목 묶음은 '진동 없음'이면 감춘다
     */
    private View[] vibrationChooser(int channel, String title, String onKey, java.util.function.BooleanSupplier on,
                                    String styleKey, java.util.function.IntSupplier storedStyle, int defaultStyle,
                                    String primKey, int prim, int defaultPrim, String ampKey, int amp,
                                    String systemDesc, View... extra) {
        boolean primitives = vibePreview().supportsPrimitives();
        boolean key = channel == Feedback.CH_KEY;
        boolean customAllowed = primitives || key;
        int[] styles = styleOrder(customAllowed);
        int[] order = new int[styles.length + 1];
        order[0] = STYLE_NONE;
        System.arraycopy(styles, 0, order, 1, styles.length);
        java.util.function.IntSupplier current = () -> on == null || on.getAsBoolean()
                ? Feedback.normalizeStyle(storedStyle.getAsInt(), customAllowed) : STYLE_NONE;
        int style0 = current.getAsInt();
        View customGroup;
        if (primitives) {
            // 사용자 설정: primitive 틱·클릭 중 하나와 그 세기.
            SettingsWidgets.ValueRow[] primRow = new SettingsWidgets.ValueRow[1];
            int[] nowPrim = {prim == Feedback.PRIMITIVE_TICK ? Feedback.PRIMITIVE_TICK : Feedback.PRIMITIVE_CLICK};
            String primTitle = L.t("진동 종류", "Vibration kind");
            primRow[0] = widgets.dropdownRow(primTitle, primitiveLabels()[nowPrim[0]], v ->
                    pickVibration(v, primitiveLabels(), nowPrim[0], defaultPrim,
                            (view, i) -> vibePreview().previewPrimitive(channel, i), i -> {
                                nowPrim[0] = i;
                                prefs.raw().edit().putInt(primKey, i).apply();
                                primRow[0].set(primitiveLabels()[i]);
                            }));
            customGroup = fold(primRow[0].view,
                    slider(L.t("진동 세기", "Vibration strength"), ampKey, amp, 10, 100, 5, "%",
                            () -> vibePreview().previewChannel(channel, list)));
        } else if (key) {
            // primitive를 못 쓰는 기기의 일반 키 사용자 설정: 길이와 강도로 정하는 한 번 진동.
            customGroup = fold(
                    slider(L.t("진동 길이", "Vibration length"), Prefs.VIBRATE_MS, prefs.vibrateMs(), 1, 40, 1, "ms",
                            () -> previewVibration()),
                    slider(L.t("진동 강도", "Vibration strength"), ampKey, amp, 10, 100, 5, "%",
                            () -> previewVibration()),
                    note(L.t("진동 세기 조절을 지원하는 기기에서만 적용됩니다.", "Strength works only on devices that can adjust vibration strength.")));
        } else {
            customGroup = null;
        }
        View systemGroup = fold(note(systemDesc));
        java.util.function.BiConsumer<Integer, Boolean> showFor = (style, animate) -> {
            View[] views = {customGroup, systemGroup};
            boolean[] shown = {style == Feedback.STYLE_CUSTOM, style == Feedback.STYLE_SYSTEM};
            for (int i = 0; i < views.length; i++) {
                if (views[i] == null) continue;
                if (animate) Ui.setVisibleAnimated(views[i], shown[i]);
                else views[i].setVisibility(shown[i] ? View.VISIBLE : View.GONE);
            }
        };
        showFor.accept(style0, false);
        String[] labels = new String[order.length];
        int defaultIndex = 0;
        for (int i = 0; i < order.length; i++) {
            labels[i] = styleLabel(order[i]);
            if (order[i] == defaultStyle) defaultIndex = i;
        }
        int defaultIdx = defaultIndex;
        java.util.List<View> children = new java.util.ArrayList<>();
        if (customGroup != null) children.add(customGroup);
        children.add(systemGroup);
        children.addAll(java.util.Arrays.asList(extra));
        View options = subGroup(children.toArray(new View[0]));
        // 하위 항목이 하나도 보이지 않으면 세로 안내선만 남지 않게 묶음째 감춘다.
        java.util.function.IntPredicate hasOptions = st -> st != STYLE_NONE
                && (extra.length > 0 || st == Feedback.STYLE_SYSTEM || (st == Feedback.STYLE_CUSTOM && customGroup != null));
        options.setVisibility(hasOptions.test(style0) ? View.VISIBLE : View.GONE);
        SettingsWidgets.ValueRow[] row = new SettingsWidgets.ValueRow[1];
        row[0] = widgets.dropdownRow(title, styleLabel(style0), v -> {
            int style = current.getAsInt(), now = 0;
            for (int i = 0; i < order.length; i++) if (order[i] == style) now = i;
            pickVibration(v, labels, now, defaultIdx,
                    (view, i) -> {
                        if (order[i] != STYLE_NONE) vibePreview().previewStyle(channel, order[i], view);
                    }, i -> {
                        int picked = order[i];
                        android.content.SharedPreferences.Editor e = prefs.raw().edit();
                        if (onKey != null) e.putBoolean(onKey, picked != STYLE_NONE);
                        if (onKey == null || picked != STYLE_NONE) e.putInt(styleKey, picked);
                        e.apply();
                        row[0].set(styleLabel(picked));
                        if (picked != STYLE_NONE) showFor.accept(picked, true);
                        Ui.setVisibleAnimated(options, hasOptions.test(picked));
                    });
        });
        return new View[]{row[0].view, options};
    }

    private void buildFeedback() {
        LinearLayout vib = section(L.t("진동", "Vibration"));
        String systemNote = L.t("시스템 기본 진동을 씁니다. 세기는 시스템 설정을 따르며, 시스템의 터치 진동을 끄면 울리지 않습니다.",
                "Uses the vibration set by the system. Strength follows the system settings, "
                        + "and it does not vibrate if keyboard (touch) vibration is turned off in the system.");
        // 키 종류별 진동: 키마다 진동 없음·틱·클릭·강한 클릭·시스템 기본·사용자 설정 (Prefs.VIBRATE_KEYS 차례).
        LinearLayout perKeyBox = new LinearLayout(this);
        perKeyBox.setOrientation(LinearLayout.VERTICAL);
        String[] perKeyNames = {L.t("지우기 키", "Delete key"), L.t("스페이스 키", "Space key"), L.t("엔터 키", "Enter key"),
                L.t("Shift 키 (Fn 키)", "Shift key (Fn key)"), L.t("기호 키", "Symbol key"),
                L.t("언어 전환 키", "Language switch key"), L.t("도구 막대 키", "Toolbar keys")};
        for (int i = 0; i < Prefs.VIBRATE_KEYS.length; i++) {
            String base = Prefs.VIBRATE_KEYS[i];
            for (View v : vibrationChooser(Feedback.CH_DELETE + i, perKeyNames[i], null, null,
                    base + "_style", () -> prefs.vibrateKeyStyle(base), Feedback.STYLE_CLICK,
                    base + "_primitive", prefs.vibrateKeyPrimitive(base), Feedback.PRIMITIVE_CLICK,
                    base + "_amp", prefs.vibrateKeyAmp(base), systemNote)) {
                perKeyBox.addView(v);
            }
        }
        perKeyBox.addView(note(L.t("그 밖의 키는 위에서 고른 진동을 씁니다.", "Other keys use the vibration chosen above.")));
        View perKeySub = subGroup(perKeyBox);
        View perKeyToggle = toggle(L.t("키 종류별로 다르게", "Different for each key type"), null,
                Prefs.VIBRATE_PER_KEY, prefs.vibratePerKey(), perKeySub);
        // 키 진동: '진동 없음'은 키 진동 스위치(Prefs.VIBRATE)를 끈 것이다.
        for (View v : vibrationChooser(Feedback.CH_KEY, L.t("키 진동", "Key vibration"), Prefs.VIBRATE, prefs::vibrate,
                Prefs.VIBRATE_STYLE, prefs::vibrateStyle, Feedback.STYLE_CLICK,
                Prefs.VIBRATE_PRIMITIVE, prefs.vibratePrimitive(), Feedback.PRIMITIVE_CLICK, Prefs.VIBRATE_AMP, prefs.vibrateAmp(),
                L.t("제조사가 키보드용으로 맞춘 진동을 씁니다. 세기는 시스템 설정을 따르며, 시스템의 터치 진동을 끄면 울리지 않습니다.",
                        "Uses the vibration your device maker tuned for keyboards. Strength follows the system settings, "
                                + "and it does not vibrate if keyboard (touch) vibration is turned off in the system."),
                perKeyToggle, perKeySub)) {
            vib.addView(v);
        }
        // 반복 입력·연속 지우기와 밀기·길게 누르기 진동은 키 진동과 따로 고른다.
        for (View v : vibrationChooser(Feedback.CH_REPEAT, L.t("반복 입력·연속 지우기 진동", "Repeat and hold-delete vibration"),
                Prefs.VIBRATE_REPEAT_ON, prefs::vibrateRepeatOn, Prefs.VIBRATE_REPEAT_STYLE, prefs::vibrateRepeatStyle,
                Feedback.STYLE_TICK, Prefs.VIBRATE_REPEAT_PRIMITIVE, prefs.vibrateRepeatPrimitive(), Feedback.PRIMITIVE_TICK,
                Prefs.VIBRATE_REPEAT_AMP, prefs.vibrateRepeatAmp(), systemNote)) {
            vib.addView(v);
        }
        for (View v : vibrationChooser(Feedback.CH_GESTURE, L.t("밀기·길게 누르기 진동", "Swipe and long-press vibration"),
                Prefs.VIBRATE_GESTURE_ON, prefs::vibrateGestureOn, Prefs.VIBRATE_GESTURE_STYLE, prefs::vibrateGestureStyle,
                Feedback.STYLE_CLICK, Prefs.VIBRATE_GESTURE_PRIMITIVE, prefs.vibrateGesturePrimitive(), Feedback.PRIMITIVE_CLICK,
                Prefs.VIBRATE_GESTURE_AMP, prefs.vibrateGestureAmp(), systemNote)) {
            vib.addView(v);
        }
        LinearLayout snd = section(L.t("소리", "Sound"));
        // '모드 따라가기'의 설명은 키 소리 줄 바로 밑의 설명이고, 그 아래에 소리 크기가 보통 항목으로 이어진다 (키 소리를 끄면 숨는다).
        // 글에 위아래 여백이 있어 여백 없는 틀(fold)로 감싸 그 틀을 펼치고 접는다.
        TextView followNoteText = soundFollowNote();
        // 키 소리 줄에 붙인다. Metro는 그 아래 소리 크기와 항목 사이만큼 띄운다.
        followNoteText.setPadding(0, 0, 0, Metro.on ? Ui.dp(this, SettingsWidgets.METRO_TOGGLE_GAP_DP - 9) : followNoteText.getPaddingBottom());
        View followNote = fold(followNoteText);
        View soundVolume = fold(slider(L.t("소리 크기", "Sound volume"), Prefs.SOUND_VOLUME, prefs.soundVolume(), 0, 100, 5, "%"));
        int style0 = prefs.soundStyle();
        soundVolume.setVisibility(style0 != Prefs.SOUND_STYLE_NONE ? View.VISIBLE : View.GONE);
        followNote.setVisibility(style0 == Prefs.SOUND_STYLE_FOLLOW ? View.VISIBLE : View.GONE);
        SettingsWidgets.ValueRow[] row = new SettingsWidgets.ValueRow[1];
        String title = L.t("키 소리", "Key sound");
        row[0] = widgets.dropdownRow(title, soundStyleLabels()[style0], v -> pickSoundStyle(v, picked -> {
            prefs.raw().edit().putInt(Prefs.SOUND_STYLE, picked).apply();
            row[0].set(soundStyleLabels()[picked]);
            Ui.setVisibleAnimated(followNote, picked == Prefs.SOUND_STYLE_FOLLOW);
            Ui.setVisibleAnimated(soundVolume, picked != Prefs.SOUND_STYLE_NONE);
        }));
        snd.addView(row[0].view);
        snd.addView(followNote);
        snd.addView(soundVolume);
    }

    /**
     * '모드 따라가기'의 안내. 강조색 '모드'를 누르면 테마 화면을 열어 '모드' 고르기를 깜빡인다
     * (Metro 모드의 묶음 머리글은 소문자로 보이므로 그 글자로 찾는다).
     */
    private TextView soundFollowNote() {
        String link = L.t("모드", "Mode");
        String text = L.t("테마 › " + link + "에서 선택한 모드에 맞는 소리가 나옵니다.",
                "Plays the sound that matches the mode chosen in Theme › " + link + ".");
        android.text.SpannableString span = new android.text.SpannableString(text);
        int start = text.indexOf("› ") + 2;
        span.setSpan(new android.text.style.ClickableSpan() {
            @Override
            public void onClick(View widget) {
                openSection("theme", Metro.on ? Metro.lower(link) : link);
            }

            @Override
            public void updateDrawState(android.text.TextPaint ds) {
                ds.setColor(accentColor);
                ds.setUnderlineText(false);
            }
        }, start, start + link.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = note("");
        t.setText(span);
        t.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        t.setHighlightColor(Color.TRANSPARENT);
        return t;
    }

    /** 키 소리 종류의 이름 (Prefs.SOUND_STYLE_* 차례). */
    private static String[] soundStyleLabels() {
        return new String[]{L.t("없음", "None"), L.t("모드 따라가기", "Follow design mode"),
                "NewSwipe", "Metro", "Neumorphism", "Nothing"};
    }

    /** 미리 들려준 키음을 놓는 작업 (소리가 끝까지 나도록 목록이 닫히고 조금 뒤에 부른다). */
    private final Runnable releaseSoundPreview = () -> {
        if (vibePreview != null) vibePreview.release();
    };

    /** 키 소리 종류를 고르는 드롭다운. 항목을 누르면 그 소리를 들려주고 바로 고른 뒤 닫힌다. */
    private void pickSoundStyle(View anchor, java.util.function.IntConsumer onPick) {
        Feedback preview = vibePreview();
        anchor.removeCallbacks(releaseSoundPreview);   // 놓기 전에 다시 열었으면 놓지 않는다
        preview.prepareSynthSounds();
        DropdownMenu.of(anchor, soundStyleLabels(), prefs.soundStyle()).defaultIndex(Prefs.SOUND_STYLE_FOLLOW)
                .preview((view, which) -> preview.previewSound(which, prefs.metro(), prefs.neumorphism(), prefs.nothing(), prefs.soundVolume()))
                // 다 들었으면 읽어 둔 소리를 놓는다 (닫히자마자 놓으면 방금 고른 소리가 끊긴다).
                .onDismiss(() -> anchor.postDelayed(releaseSoundPreview, 1500))
                .show(onPick);
    }

    private void buildTools() {
        LinearLayout clip = section(L.t("클립보드", "Clipboard"));
        View clipImagesToggle = toggle(L.t("이미지 저장", "Save images"), clipImagesDesc(),
                prefs.clipboardImages(), this::onClipImagesChanged);
        clipImagesSwitch = switchOf(clipImagesToggle);
        View clipSensitiveToggle = toggle(L.t("민감한 정보도 저장", "Save sensitive content"),
                L.t("비밀번호 같은 민감한 정보도 클립보드에 저장합니다. 보안에 주의하세요.", "Also saves sensitive content such as passwords to the clipboard. Be careful with your security."),
                Prefs.CLIPBOARD_SENSITIVE, prefs.clipboardSensitive());
        View clipCloseToggle = toggle(L.t("항목 입력 후 클립보드 닫기", "Close clipboard after use"),
                L.t("클립보드 항목을 입력하면 클립보드 창을 닫고 자판으로 돌아갑니다.", "Closes the clipboard and returns to the keyboard when you tap an item to type it."),
                Prefs.CLIPBOARD_CLOSE_ON_USE, prefs.clipboardCloseOnUse());
        View clipSplitToggle = toggle(L.t("고정 항목 분리", "Separate pinned items"),
                L.t("클립보드를 두 페이지로 나눠 고정 항목을 왼쪽에 따로 모읍니다.", "Splits the clipboard into two pages, with pinned items on the left."),
                Prefs.CLIPBOARD_SPLIT_PINNED, prefs.clipboardSplitPinned());
        // 클립보드 고급 설정: 보관 개수·지우는 시간·고정 개수. 값을 바꾸면 위 스위치들의 설명도 바로 바뀐다.
        View[] historyToggle = new View[1];
        Runnable refreshDescs = () -> {
            TextView d = SettingsWidgets.descOf(clipImagesToggle);
            if (d != null) d.setText(clipImagesDesc());
            d = historyToggle[0] != null ? SettingsWidgets.descOf(historyToggle[0]) : null;
            if (d != null) d.setText(clipHistoryDesc());
        };
        String countUnit = L.t("개", "");
        LinearLayout advBox = new LinearLayout(this);
        advBox.setOrientation(LinearLayout.VERTICAL);
        advBox.addView(slider(L.t("항목 최대 개수", "Maximum items"), Prefs.CLIPBOARD_MAX_ITEMS, prefs.clipboardMaxItems(),
                ClipboardHistory.COUNT_STEP, ClipboardHistory.ITEMS_LIMIT, ClipboardHistory.COUNT_STEP, countUnit, refreshDescs));
        advBox.addView(slider(L.t("이미지 최대 개수", "Maximum images"), Prefs.CLIPBOARD_MAX_IMAGES, prefs.clipboardMaxImages(),
                ClipboardHistory.COUNT_STEP, ClipboardHistory.IMAGES_LIMIT, ClipboardHistory.COUNT_STEP, countUnit, refreshDescs));
        advBox.addView(slider(L.t("삭제 시간", "Delete after"), Prefs.CLIPBOARD_EXPIRE_HOURS, prefs.clipboardExpireHours(),
                ClipboardHistory.HOURS_STEP, ClipboardHistory.EXPIRE_HOURS_LIMIT, ClipboardHistory.HOURS_STEP, L.t("시간", " h"), refreshDescs));
        advBox.addView(slider(L.t("고정 항목 개수", "Maximum pinned items"), Prefs.CLIPBOARD_MAX_PINNED, prefs.clipboardMaxPinned(),
                ClipboardHistory.COUNT_STEP, ClipboardHistory.PINNED_LIMIT, ClipboardHistory.COUNT_STEP, countUnit, refreshDescs));
        advBox.addView(note(L.t("이미지 개수를 늘리면 메모리 사용량이 늘어 느려질 수 있습니다. 현재 항목보다 적게 줄이면 오래된 항목부터 지워집니다.",
                "Raising the maximum number of images increases memory usage and may affect performance. If you lower a limit below the current number of items, the oldest items over it are deleted, so be careful.")));
        View advSub = subGroup(advBox);
        advSub.setVisibility(View.GONE);
        // 누르면 그 자리에 펼치고 접는다 (화살표가 아래를 가리키면 펼친 상태).
        Chevron advArrow = new Chevron(this, accentColor);
        View advToggle = button(L.t("클립보드 고급 설정", "Advanced clipboard settings"), advArrow, v -> {
            boolean open = advSub.getVisibility() != View.VISIBLE;
            Ui.setVisibleAnimated(advSub, open);
            advArrow.animate().rotation(open ? 90f : 0f).setDuration(200).start();
        });
        View clipImages = subGroup(clipImagesToggle, clipSensitiveToggle, clipCloseToggle, clipSplitToggle, advToggle, advSub);
        historyToggle[0] = toggle(L.t("클립보드 기록 저장", "Save clipboard history"), clipHistoryDesc(),
                Prefs.CLIPBOARD_HISTORY, prefs.clipboardHistory(), clipImages);
        clip.addView(historyToggle[0]);
        clip.addView(clipImages);
        clip.addView(toggle(L.t("선택하면 편집 버튼 보이기", "Show edit buttons on selection"),
                L.t("글자를 선택하면 도구 막대에 잘라내기·복사·붙여넣기·전체 선택 버튼이 뜹니다.", "When you select text, cut, copy, paste and select all buttons appear on the toolbar."),
                Prefs.SELECTION_CHIPS, prefs.selectionChips()));
        clip.addView(toggle(L.t("방금 복사한 내용 붙여넣기", "Paste recently copied content"),
                L.t("방금 복사한 텍스트나 이미지를 1분 동안 도구 막대에 표시해 바로 붙여 넣을 수 있습니다.", "Shows text or an image you just copied on the toolbar for 1 minute so you can paste it quickly."),
                Prefs.CLIPBOARD_CHIP, prefs.clipboardChip()));
        clip.addView(trashButton(L.t("클립보드 기록 모두 지우기", "Delete all clipboard history"), v -> AppTheme.dialogBuilder(this)
                .setTitle(L.t("클립보드 기록 모두 지우기", "Delete all clipboard history"))
                .setMessage(L.t("고정 항목을 포함해 클립보드 기록을 모두 지웁니다. 되돌릴 수 없습니다.", "Deletes all saved clipboard history, including pinned items. This can't be undone."))
                .setPositiveButton(L.t("모두 지우기", "Delete all"), (d, w) -> {
                    clipHistory().clearAll();
                    Toast.makeText(this, L.t("클립보드 기록을 지웠습니다", "Clipboard history deleted"), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show()));
        clip.addView(toggle(L.t("지운 내용 되돌리기", "Undo deleted text"),
                L.t("한 번에 10글자 이상을 지우면 도구 막대에 뜨는 '삭제 취소' 버튼으로 되돌릴 수 있습니다.", "When you delete 10 or more characters at once, you can restore them with the \"Undo delete\" button that appears on the toolbar."),
                Prefs.DELETE_UNDO_CHIP, prefs.deleteUndoChip()));

        LinearLayout emoji = section(L.t("이모지", "Emoji"));
        emoji.addView(emojiSizeRow());
        emoji.addView(toggle(L.t("이모지 추천", "Emoji suggestions"), L.t("이모지 창을 열면 커서 앞 12단어와 뒤 6단어에 맞는 이모지를 보여 줍니다.", "When you open the emoji panel, shows emoji that match the text around the cursor (12 words before, 6 after)."), Prefs.EMOJI_SUGGEST, prefs.emojiSuggest()));
    }

    // ---------------------------------------------------------------- 번역 (온라인 기능)

    /**
     * 번역 메뉴. 온라인 기능이라 {@link Edition#online}이 null이면(오프라인 판, 인터넷 연결을 끔) 메뉴에 없고, 열려도 비어 있다.
     * 번역 엔진(Microsoft Translator 기본, DeepL)을 고르고, 고른 엔진의 키(와 Microsoft는 지역)를 넣는다. 키는 엔진마다
     * 설정 파일과 따로 저장한다 ({@link TranslateKey}: 내보내기·되돌리기에 섞이지 않게).
     */
    private void buildTranslate() {
        Online online = Edition.online(prefs);
        if (online == null) return;
        String engine = prefs.translateEngine();
        LinearLayout t = section(L.t("번역 엔진", "Translation engine"));
        String[] engines = TranslateEngines.ALL;
        String[] engineNames = new String[engines.length];
        for (int i = 0; i < engines.length; i++) engineNames[i] = TranslateEngines.name(engines[i]);
        t.addView(widgets.dropdownRow(L.t("번역 엔진", "Translation engine"), TranslateEngines.name(engine), v ->
                DropdownMenu.of(v, engineNames, java.util.Arrays.asList(engines).indexOf(engine))
                        .defaultIndex(java.util.Arrays.asList(engines).indexOf(TranslateEngines.DEFAULT))
                        .show(i -> {
                            if (engines[i].equals(engine)) return;
                            prefs.raw().edit().putString(Prefs.TRANSLATE_ENGINE, engines[i]).apply();
                            recreateQuietly(false);   // 엔진마다 키 항목과 안내가 다르다
                        })).view);
        // 요금제(무료로 쓸 수 있는 양)와, 보낸 글을 저장하거나 학습에 쓰는지.
        t.addView(note(TranslateEngines.freeNote(engine) + " " + privacyNote(engine)));
        View keyButton = button(keyButtonLabel(engine), v -> { });
        TextView keyText = (TextView) ((ViewGroup) keyButton).getChildAt(0);
        keyButton.setOnClickListener(v -> askTranslateKey(online, engine, () -> keyText.setText(keyButtonLabel(engine))));
        t.addView(keyButton);
        t.addView(button(signupLabel(engine), v -> openUrl(TranslateEngines.signupUrl(engine))));
        // DeepL은 남은 양을 알려 준다 (Microsoft는 사용량 API가 없고, 키는 저장할 때 바로 확인한다).
        if (TranslateEngines.DEEPL.equals(engine)) {
            t.addView(button(L.t("사용량 확인", "Check usage"), v -> checkTranslateUsage(online, engine)));
        }
        t = section(L.t("언어", "Languages"));
        t.addView(translateTargetsRow());
        t.addView(note(L.t("원문 언어는 자동으로 감지합니다. 번역 줄의 언어 버튼을 누르면 여기서 고른 언어를 차례로 전환합니다.",
                "The engine detects the language of the text you translate. Each tap on the language button in the translation bar switches to the next language chosen here.")));
        t = section(L.t("선택한 글 번역", "Translating selected text"));
        t.addView(toggle(L.t("선택하면 번역 버튼 보이기", "Show translate button on selection"),
                L.t("글자를 선택하면 도구 막대에 '선택한 내용 번역' 버튼이 표시됩니다. 누르면 선택한 글을 바로 번역합니다. '선택하면 편집 버튼 보이기'가 켜져 있으면 편집 버튼 옆에 표시됩니다.",
                        "When you select text, a 'Translate selection' button appears on the toolbar. Tap it to open the translation bar and translate the selected text right away. If 'Show edit buttons on selection' is on, it appears as a 'Translate' button next to the edit buttons."),
                Prefs.TRANSLATE_SELECTION_CHIP, prefs.translateSelectionChip()));
    }

    /**
     * 키(리소스)를 만드는 곳을 여는 버튼의 글. 키보드의 'API 키를 넣어 주세요'를 누르면 이 글을 EXTRA_HIGHLIGHT로 넘겨
     * 이 버튼까지 스크롤하고 깜빡인다 (검색 결과로 열 때처럼).
     */
    static String signupLabel(String engine) {
        return TranslateEngines.DEEPL.equals(engine) ? L.t("DeepL API 키 만들기", "Get a DeepL API key")
                : L.t("API 키 발급 가이드", "API key guide");
    }

    /** 엔진이 보낸 글을 어떻게 다루는지 (개인정보 처리방침과 같은 내용). */
    private static String privacyNote(String engine) {
        if (TranslateEngines.DEEPL.equals(engine)) {
            return L.t("DeepL 무료 요금제로 보낸 글은 DeepL이 서비스 개선에 쓸 수 있으니 민감한 내용은 번역하지 마세요.",
                    "DeepL may use text sent with its free plan to improve its service, so don't translate sensitive content.");
        }
        return L.t("Microsoft는 Translator로 받은 글을 저장하지 않는다고 밝히고 있습니다 (No Trace).",
                "Microsoft states that Translator doesn't store the text it receives (No Trace).");
    }

    /** API 키 버튼의 글: 키가 없으면 'API 키 입력', 있으면 끝 몇 글자(Microsoft는 지역도)를 붙인 'API 키 변경'. */
    private String keyButtonLabel(String engine) {
        if (!TranslateKey.has(this, engine)) return L.t("API 키 입력", "Enter API key");
        return L.t("API 키 변경 (", "Change API key (") + keyLabel(engine) + ")";
    }

    /** 저장된 API 키의 가린 값: 키의 끝 몇 글자만 (Microsoft는 지역도). */
    private String keyLabel(String engine) {
        String label = TranslateKey.masked(TranslateKey.get(this, engine));
        if (TranslateEngines.usesRegion(engine)) {
            String region = TranslateKey.region(this);
            label += " · " + (region.isEmpty() ? L.t("전역", "global") : region);
        }
        return label;
    }

    /** 즐겨찾는 번역 언어 줄: 누르면 언어를 여러 개 고르는 창이 뜬다. 하나는 꼭 골라야 한다. */
    private View translateTargetsRow() {
        SettingsWidgets.ValueRow[] row = new SettingsWidgets.ValueRow[1];
        row[0] = widgets.valueRow(L.t("즐겨찾는 언어", "Favorite languages"), TranslateTargets.names(prefs.translateTargets()), v -> {
            String[] codes = TranslateLanguages.codes();
            String[] names = new String[codes.length];
            boolean[] checked = new boolean[codes.length];
            java.util.List<String> old = prefs.translateTargets();
            for (int i = 0; i < codes.length; i++) {
                names[i] = TranslateLanguages.name(codes[i]);
                checked[i] = old.contains(codes[i]);
            }
            AppDialog[] dialog = new AppDialog[1];
            dialog[0] = AppTheme.dialogBuilder(this)
                    .setTitle(L.t("즐겨찾는 언어", "Favorite languages"))
                    .setMultiChoiceItems(names, checked, (d, which, on) -> {
                        checked[which] = on;
                        dialog[0].getButton(AppDialog.BUTTON_POSITIVE).setEnabled(TranslateTargets.apply(old, codes, checked) != null);
                    })
                    .setPositiveButton(L.t("확인", "OK"), (d, w) -> {
                        java.util.List<String> picked = TranslateTargets.apply(old, codes, checked);
                        if (picked == null) return;
                        prefs.setTranslateTargets(picked);
                        row[0].set(TranslateTargets.names(picked));
                    })
                    .setNegativeButton(L.t("취소", "Cancel"), null)
                    .show();
        });
        return row[0].view;
    }

    /** 고른 엔진의 키(Microsoft는 지역도)를 넣는 창. 저장하면 키가 맞는지 바로 확인한다. */
    private void askTranslateKey(Online online, String engine, Runnable changed) {
        boolean ms = TranslateEngines.usesRegion(engine);
        Context dc = AppTheme.dialogContext(this);
        int pad = Ui.dp(this, 20);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, Ui.dp(this, 4), pad, 0);
        TextView info = new TextView(dc);
        info.setText(ms
                ? L.t("Azure 포털의 Translator 리소스 › '키 및 엔드포인트'에서 키 1(또는 2)과 '위치/지역'을 복사해 넣으세요. "
                        + "리소스가 '전역(Global)'이면 지역은 비워 둡니다. 키는 이 기기에만 저장되며 설정 내보내기에 포함되지 않습니다.",
                "Open 'Keys and Endpoint' on your Translator resource in the Azure portal and copy KEY 1 (or 2) and 'Location/Region'. "
                        + "Leave the region empty if the resource is 'Global'. The key is stored only on this device and isn't included in exported settings files.")
                : L.t("DeepL 계정의 'API 키' 화면에서 키를 복사해 붙여 넣으세요. 키는 이 기기에만 저장되며 설정 내보내기에 포함되지 않습니다.",
                "Copy the key from the 'API keys' page of your DeepL account and paste it here. The key is stored only on this device "
                        + "and isn't included in exported settings files."));
        info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        box.addView(info);
        EditText input = secretField(dc, ms ? L.t("키", "Key") : "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx:fx");
        input.setText(TranslateKey.get(this, engine));
        input.setSelection(input.getText().length());
        box.addView(input);
        EditText regionInput = null;
        if (ms) {
            regionInput = secretField(dc, L.t("지역 (예: koreacentral, 전역이면 비움)", "Region (e.g. koreacentral, empty for global)"));
            regionInput.setText(TranslateKey.region(this));
            box.addView(regionInput);
        }
        TextView error = new TextView(dc);
        error.setTextColor(0xFFE5484D);
        error.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        error.setVisibility(View.GONE);
        box.addView(error);
        AppDialog.Builder b = AppTheme.accentBuilder(dc)
                .setTitle(L.t(TranslateEngines.name(engine) + " 키", TranslateEngines.name(engine) + " key"))
                .setView(box)
                .setPositiveButton(L.t("저장", "Save"), null)
                .setNegativeButton(L.t("취소", "Cancel"), null);
        if (TranslateKey.has(this, engine)) {
            b.setNeutralButton(L.t("지우기", "Remove"), (d, w) -> {
                TranslateKey.set(this, engine, null);
                if (ms) TranslateKey.setRegion(this, null);
                changed.run();
                Toast.makeText(this, L.t("키를 지웠습니다", "Key removed"), Toast.LENGTH_SHORT).show();
            });
        }
        AppDialog dialog = b.create();
        EditText regionField = regionInput;
        dialog.setOnShowListener(d -> dialog.getButton(AppDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = input.getText().toString().trim();
            String region = regionField == null ? "" : TranslateEngines.cleanRegion(regionField.getText().toString());
            String problem = null;
            if (raw.isEmpty()) problem = L.t("키를 넣어 주세요", "Enter a key");
            else if (region == null) problem = L.t("지역은 영문 소문자와 숫자로만 적어 주세요 (예: koreacentral)",
                    "Write the region with lowercase letters and numbers only (e.g. koreacentral)");
            Translator tr = problem == null ? online.translator(this, engine, raw, region) : null;
            if (problem == null && tr == null) {
                problem = L.t("키 형식이 맞지 않습니다. 공백이나 다른 글자 없이 키만 붙여 넣어 주세요",
                        "That doesn't look like a key. Paste only the key, without spaces or other text");
            }
            if (problem != null) {
                error.setText(problem);
                error.setVisibility(View.VISIBLE);
                return;
            }
            TranslateKey.set(this, engine, raw);
            if (ms) TranslateKey.setRegion(this, region);
            changed.run();
            boolean turnedOn = false;
            if (prefs.translateButtonUntouched()) {   // 처음 키를 넣으면 도구 막대에 번역 버튼을 켜 준다
                prefs.setToolShown(com.alternative_studios.newswipe.keyboard.ToolbarButtons.TRANSLATE, true);
                turnedOn = true;
            }
            dialog.dismiss();
            verifyTranslateKey(tr, turnedOn);
        }));
        dialog.show();
    }

    /** 키·지역 입력란: 붙여 넣은 값을 볼 수 있게 보이되, 맞춤법 검사·추천·자동 완성·학습은 하지 않는다. */
    private static EditText secretField(Context dc, String hint) {
        EditText e = new EditText(dc);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        return e;
    }

    /** 저장한 키가 맞는지 엔진에 물어 알린다 (네트워크는 백그라운드에서). */
    private void verifyTranslateKey(Translator tr, boolean turnedOn) {
        String on = turnedOn ? L.t(" 도구 막대에 번역 버튼을 켰습니다.", " The translate button is now on the toolbar.") : "";
        runTranslateCheck(tr, usage -> AppTheme.dialogBuilder(this)
                        .setTitle(L.t("키를 저장했습니다", "Key saved"))
                        .setMessage(usageText(usage) + on)
                        .setPositiveButton(L.t("확인", "OK"), null)
                        .show(),
                f -> AppTheme.dialogBuilder(this)
                        .setTitle(L.t("키를 저장했습니다", "Key saved"))
                        .setMessage(L.t("키를 확인하지 못했습니다: ", "Couldn't verify the key: ") + f.getMessage() + "." + on)
                        .setPositiveButton(L.t("확인", "OK"), null)
                        .show());
    }

    /** DeepL의 '사용량 확인': 이번 달에 쓴 글자 수와 한도. */
    private void checkTranslateUsage(Online online, String engine) {
        Translator tr = online.translator(this, engine, TranslateKey.get(this, engine), TranslateKey.region(this));
        if (tr == null) {
            Toast.makeText(this, L.t("먼저 API 키를 넣어 주세요", "Add an API key first"), Toast.LENGTH_SHORT).show();
            return;
        }
        runTranslateCheck(tr, usage -> AppTheme.dialogBuilder(this)
                        .setTitle(TranslateEngines.name(engine))
                        .setMessage(usageText(usage))
                        .setPositiveButton(L.t("확인", "OK"), null)
                        .show(),
                f -> Toast.makeText(this, f.getMessage(), Toast.LENGTH_LONG).show());
    }

    /** 확인 결과: 사용량을 알면 사용량, 모르면 (Microsoft) 키가 맞다는 말과 사용량을 볼 곳. */
    private static String usageText(Translator.Usage u) {
        if (u == null) {
            return L.t("키와 지역이 맞습니다. 사용량은 Azure 포털의 Translator 리소스 '메트릭'에서 볼 수 있습니다.",
                    "The key and region work. You can see usage under 'Metrics' on your Translator resource in the Azure portal.");
        }
        java.text.NumberFormat nf = java.text.NumberFormat.getIntegerInstance();
        if (u.limit <= 0) {
            return L.t("키가 맞습니다. 지금까지 " + nf.format(u.count) + "자를 번역했습니다.",
                    "The key works. You've translated " + nf.format(u.count) + " characters so far.");
        }
        long left = Math.max(0, u.limit - u.count);
        return L.t("키가 맞습니다. " + nf.format(u.count) + " / " + nf.format(u.limit) + "자를 썼습니다 (" + nf.format(left) + "자 남음).",
                "The key works. Used " + nf.format(u.count) + " / " + nf.format(u.limit) + " characters (" + nf.format(left) + " left).");
    }

    /** 키 확인을 백그라운드에서 하고, 이 화면이 아직 살아 있으면 결과를 화면 스레드에서 넘긴다 (Usage는 null일 수 있다). */
    private void runTranslateCheck(Translator tr, java.util.function.Consumer<Translator.Usage> ok,
                                   java.util.function.Consumer<Translator.Failure> fail) {
        Toast.makeText(this, L.t("키를 확인하는 중…", "Checking the key…"), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Translator.Usage usage = null;
            Translator.Failure failure = null;
            try {
                usage = tr.check();
            } catch (Translator.Failure f) {
                failure = f;
            }
            Translator.Usage u = usage;
            Translator.Failure f = failure;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (f == null) ok.accept(u);
                else fail.accept(f);
            });
        }, "NewSwipe-translate-check").start();
    }

    /** 클립보드 고급 설정의 한도를 따르는 클립보드 기록. */
    private ClipboardHistory clipHistory() {
        return prefs.applyClipboardLimits(new ClipboardHistory(new File(getFilesDir(), "clipboard.txt")));
    }

    /** '클립보드 기록 저장' 설명 (고급 설정의 항목 수·삭제 시간을 따른다). */
    private String clipHistoryDesc() {
        int items = prefs.clipboardMaxItems(), hours = prefs.clipboardExpireHours();
        return L.t("복사하거나 잘라낸 내용을 최근 " + items + "개까지 모아 둡니다. 고정하지 않은 항목은 " + hours + "시간 뒤 지워집니다.",
                "Keeps the last " + items + (items == 1 ? " item" : " items") + " you copied or cut. Unpinned items are deleted after "
                        + hours + (hours == 1 ? " hour." : " hours."));
    }

    /** '이미지 저장' 설명 (고급 설정의 이미지 수를 따른다). */
    private String clipImagesDesc() {
        int images = prefs.clipboardMaxImages();
        return L.t("복사한 이미지도 클립보드에 저장합니다 (최대 " + images + "개).",
                "Also saves copied images to the clipboard (up to " + images + ").");
    }

    /**
     * 이미지 저장을 끄면 보관 중인 이미지를 고정한 것까지 모두 지운다.
     * 지울 이미지가 있으면 먼저 확인하고, 취소하면 스위치를 다시 켠다.
     */
    private void onClipImagesChanged(boolean checked) {
        ClipboardHistory history = clipHistory();
        if (checked || !history.hasImages(System.currentTimeMillis())) {
            prefs.raw().edit().putBoolean(Prefs.CLIPBOARD_IMAGES, checked).apply();
            if (!checked) history.clearImages();   // 기한이 지나 남은 파일까지 정리한다
            return;
        }
        ExpressiveSwitch sw = clipImagesSwitch;
        boolean[] done = {false};
        AppTheme.dialogBuilder(this)
                .setTitle(L.t("이미지 저장 끄기", "Turn off saving images"))
                .setMessage(L.t("클립보드에 이미지가 있습니다. 이미지 저장을 끄면 클립보드의 이미지가 모두 삭제됩니다. 계속할까요?", "The clipboard has images. Turning off image saving removes all images from the clipboard. Continue?"))
                .setPositiveButton(L.t("끄기", "Turn off"), (d, w) -> {
                    done[0] = true;
                    prefs.raw().edit().putBoolean(Prefs.CLIPBOARD_IMAGES, false).apply();
                    history.clearImages();
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .setOnDismissListener(d -> {
                    if (!done[0] && sw != null) sw.setCheckedSilently(true);
                })
                .show();
    }

    private void buildApp() {
        // 정보: 앱 이름과 버전 아래에 업데이트 확인·개인정보 처리방침·라이선스·소스 코드·문의를 둔다.
        LinearLayout about = card();
        LinearLayout head = new LinearLayout(this);   // 가로 배치는 기본으로 글자 기준선을 맞춘다
        TextView name = new TextView(this);
        name.setText(R.string.app_name);
        name.setTextColor(textColor);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        name.setTypeface(Ui.bold(this));
        if (Metro.on) Metro.text(name, 30, Metro.light(), 22);   // Metro: 굵기 대신 크고 가는 글자
        head.addView(name);
        TextView version = new TextView(this);
        version.setText(versionName());
        version.setTextColor(hintColor);
        version.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        version.setTypeface(android.graphics.Typeface.MONOSPACE);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.leftMargin = Ui.dp(this, 10);
        head.addView(version, vlp);
        LinearLayout.LayoutParams hlp = matchWrap();
        hlp.topMargin = Ui.dp(this, 12);
        hlp.bottomMargin = Ui.dp(this, 8);
        about.addView(head, hlp);

        // 앱 아이콘: 런처와 같은 적응형 아이콘으로 그려 기기의 아이콘 모양(원·둥근 사각 등)으로 잘려 보이게 하고,
        // 바탕과 화살표를 런처의 파랑 대신 지금 고른 강조색으로 칠한다.
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageDrawable(new android.graphics.drawable.AdaptiveIconDrawable(
                new android.graphics.drawable.ColorDrawable(accentColor),
                new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                        getDrawable(R.drawable.ic_launcher_foreground), new IconArrow(accentColor)})));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int iconSize = Ui.dp(this, 96);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iconSize, iconSize);
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        ilp.topMargin = Ui.dp(this, 8);
        ilp.bottomMargin = Ui.dp(this, 20);
        if (!Metro.on) about.addView(icon, ilp);   // Metro: 꾸밈 그림 없이 글과 버튼만 (콘텐츠 우선)

        // Google Play에서 설치했으면: Play 스토어의 NewSwipe 페이지를 연다 (업데이트는 Play가 한다. 판과 상관없이).
        // 온라인 판: GitHub에서 새 버전을 확인해 변경 사항과 함께 보이고 받아 설치한다.
        // 오프라인 판(또는 인터넷 연결을 끔): 최신 앱 릴리스 페이지를 연다 (사전 팩 릴리스는 'Latest'로 표시하지 않으므로 앱 릴리스가 열린다).
        about.addView(button(L.t("업데이트 확인하기", "Check for updates"), v -> {
            Online online = Edition.online(prefs);
            if (PlayStore.installedFrom(this)) PlayStore.open(this);
            else if (online != null) online.checkForUpdate(this);
            else openUrl(SOURCE_URL + "/releases/latest");
        }));
        about.addView(button(L.t("개인정보 처리방침", "Privacy policy"), v -> openSection(PRIVACY)));
        about.addView(button(L.t("오픈소스 라이선스", "Open source licenses"), v -> openSection(LICENSES)));
        about.addView(button(L.t("소스 코드", "Source code"), v -> openUrl(SOURCE_URL)));
        about.addView(button(L.t("문의", "Contact"), v -> openUrl(ISSUES_URL)));
        about.addView(hallOfFameButton());
        about.addView(button(L.t("메모리 사용량", "Memory usage"), v -> showMemoryReport()));

        if (Edition.ONLINE) addInternetAccess();

        LinearLayout app = section(L.t("앱 아이콘", "App icon"));
        app.addView(launcherToggle());
    }

    /**
     * 정보 '메모리 사용량': 키보드 프로세스가 어디에 메모리를 쓰는지 (ADB 없이 보도록). 지금 값(이 설정 화면의 몫이 함께 들어간다)과,
     * 기록을 켰으면 키보드가 내려가 60초가 지났을 때 놓기 전·놓은 뒤에 잰 기록 ({@link MemoryReport}). 같은 앱의 다른 프로세스(인터넷 :net)도 보인다.
     * 기록은 이 창에서 켜고 끈다 (기본 꺼짐: 재는 데 전력을 쓰므로).
     */
    private void showMemoryReport() {
        File dir = getFilesDir();
        new Thread(() -> {
            MemoryReport.Snapshot now = MemoryReport.measure(L.t("지금 (설정 화면을 연 채)", "Now (with settings open)"));
            StringBuilder b = new StringBuilder(MemoryReport.format(now));
            android.app.ActivityManager am = getSystemService(android.app.ActivityManager.class);
            java.util.List<android.app.ActivityManager.RunningAppProcessInfo> procs = am != null ? am.getRunningAppProcesses() : null;
            if (procs != null) {
                for (android.app.ActivityManager.RunningAppProcessInfo p : procs) {
                    if (p.pid == android.os.Process.myPid() || !p.processName.startsWith(getPackageName() + ":")) continue;
                    android.os.Debug.MemoryInfo[] mi = am.getProcessMemoryInfo(new int[]{p.pid});
                    int kb = mi != null && mi.length > 0 ? mi[0].getTotalPss() : 0;
                    b.append("\n\n").append(L.t("다른 프로세스 ", "Other process ")).append(p.processName.substring(getPackageName().length()))
                            .append(kb > 0 ? L.t("  합계 ", "  Total ") + MemoryReport.mb(kb) : "");
                }
            }
            boolean logging = prefs.memoryLog();
            if (!logging) MemoryReport.clear(dir);   // 기록을 끈 동안에는 남겨 두지 않는다 (예전 판이 늘 남기던 기록도)
            java.util.List<MemoryReport.Snapshot> history = MemoryReport.history(dir);
            b.append("\n\n").append(L.t("키보드가 남긴 기록 (최근 것이 아래)", "Recorded by the keyboard (newest last)"));
            if (!logging) {
                b.append("\n").append(L.t("기록이 꺼져 있습니다. '기록 켜기'를 누르면 키보드나 이미지 검색을 연 뒤 5초와 18초, 키보드를 내린 뒤 약 60초와 68초에 메모리 사용량을 기록합니다 (배터리를 쓰므로 필요할 때만 켜 두세요).",
                        "Recording is off. Tap 'Start recording' to measure memory five and 18 seconds after opening the keyboard or image search and about 60 and 68 seconds after hiding the keyboard "
                                + "(measuring uses a little power, so turn it on only when you need it)."));
            } else if (history.isEmpty()) {
                b.append("\n").append(L.t("아직 없습니다. 키보드를 연 뒤 5초쯤 지나면 남습니다.",
                        "Nothing yet. Leave the keyboard open for five seconds to record a sample."));
            }
            for (MemoryReport.Snapshot s : history) b.append("\n\n").append(MemoryReport.format(s));
            String text = b.toString();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                AppTheme.dialogBuilder(this)
                        .setTitle(L.t("메모리 사용량", "Memory usage"))
                        .setMessage(text)
                        .setPositiveButton(L.t("확인", "OK"), null)
                        .setNeutralButton(L.t("복사", "Copy"), (d, w) -> {
                            android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
                            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("NewSwipe memory", text));
                        })
                        .setNegativeButton(logging ? L.t("기록 끄기", "Stop recording") : L.t("기록 켜기", "Start recording"), (d, w) -> {
                            prefs.raw().edit().putBoolean(Prefs.MEMORY_LOG, !logging).apply();
                            if (logging) new Thread(() -> MemoryReport.clear(dir), "NewSwipe-memory").start();   // 끄면 남긴 기록도 지운다
                            Toast.makeText(this, logging ? L.t("메모리 기록을 끄고 남긴 기록을 지웠습니다", "Memory recording stopped and the records deleted")
                                    : L.t("메모리 기록을 켰습니다", "Memory recording started"), Toast.LENGTH_SHORT).show();
                        })
                        .show();
            });
        }, "NewSwipe-memory").start();
    }

    /**
     * 정보 '인터넷 연결 권한' (온라인 판에만). 끄면 온라인 판도 오프라인 판과 똑같다: 온라인 기능은 모두 숨고
     * ({@link Edition#online}이 null), 업데이트 확인·사전 팩·언어 팩 받기는 GitHub 페이지를 웹 브라우저로 연다.
     * 보이는 항목과 버튼 이름이 바뀌므로 화면을 다시 그린다 (설정 검색 목록도 따로 모은다: searchCacheStamp).
     */
    private void addInternetAccess() {
        LinearLayout net = section(L.t("인터넷 연결 권한", "Internet access"));
        net.addView(toggle(L.t("인터넷 연결 허용", "Allow internet access"),
                L.t("NewSwipe의 인터넷 연결을 허용합니다 (사전·언어 팩 받기, 번역, 이미지 검색 등). 끄면 인터넷이 필요한 기능이 모두 꺼지고 인터넷에 연결하지 않습니다.",
                        "Allows NewSwipe to access the internet (downloading dictionary and language packs, translation and image search in the keyboard and more). When off, every feature that needs internet access is turned off, and no internet access is used at all."),
                prefs.internet(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.INTERNET, on).apply();
                    recreateQuietly(false);
                }));
    }

    /**
     * 명예의 전당에 올릴 출시 테스트 참여자 (닉네임, 프로필 사진). 사진은 앱 용량을 아끼려고
     * 160×160 WebP로 줄여 res/drawable-nodpi에 둔다 (한 장에 몇 KB).
     */
    private static final Object[][] HALL_OF_FAME_PEOPLE = {
            {"마로코기", R.drawable.hof_marokogi},
            {"ssonbin", R.drawable.hof_ssonbin},
            {"청보라", R.drawable.hof_cheongbora},
            {"ia297", R.drawable.hof_ia297},
            {"LinusJS", R.drawable.hof_linusjs},
            {"낮은하늘", R.drawable.hof_najeunhaneul},
            {"수취인불명", R.drawable.hof_suchwiinbulmyeong},
    };

    /** 명예의 전당 프로필 사진 테두리에 쓰는 옅은 무지개 색. */
    private static final int[] RAINBOW = {0xFFFFB3BA, 0xFFFFD8A8, 0xFFFFF3A6, 0xFFBDF2C4, 0xFFB5DEFF, 0xFFD5BEFF};

    /** 명예의 전당 버튼 글자에 쓰는 선명한 무지개 색 (바탕은 다른 버튼과 같다). */
    private static final int[] RAINBOW_TEXT = {0xFFFF3B47, 0xFFFF9500, 0xFFF5C400, 0xFF34C759, 0xFF2D9CFF, 0xFFA855F7};

    /** 정보 화면의 '명예의 전당' 버튼. 다른 버튼과 같은 모양이되, 글자만 무지개색으로 돋보이게 한다. */
    private View hallOfFameButton() {
        View row = button(L.t("명예의 전당", "Hall of fame"), v -> openSection(HALL_OF_FAME));
        TextView t = (TextView) ((ViewGroup) row).getChildAt(0);
        t.setTypeface(Metro.on ? Metro.semibold() : Ui.bold(this));
        float w = t.getPaint().measureText(t.getText().toString());
        t.getPaint().setShader(new android.graphics.LinearGradient(0, 0, w, 0, RAINBOW_TEXT, null,
                android.graphics.Shader.TileMode.CLAMP));
        return row;
    }

    /** 명예의 전당 신청 안내. 강조색 '신청서'를 누르면 신청서(Google 설문지)를 연다. */
    private TextView hallOfFameApplyNote() {
        String link = L.t("신청서", "application form");
        String text = L.t("Google Play에서 유료로 NewSwipe를 구매해 사전 테스트에 참여하신 분들은 명예의 전당에 이름을 올릴 수 있습니다. "
                        + "원하시는 분은 " + link + "를 작성해 주세요.",
                "If you bought NewSwipe on Google Play and joined the pre-release test, you can have your name in the hall of fame. "
                        + "If you'd like that, please fill out the " + link + ".");
        android.text.SpannableString span = new android.text.SpannableString(text);
        int start = text.lastIndexOf(link);
        span.setSpan(new android.text.style.ClickableSpan() {
            @Override
            public void onClick(View widget) {
                openUrl(HALL_OF_FAME_FORM_URL);
            }

            @Override
            public void updateDrawState(android.text.TextPaint ds) {
                ds.setColor(accentColor);
                ds.setUnderlineText(false);
            }
        }, start, start + link.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = note("");
        t.setText(span);
        t.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        t.setHighlightColor(Color.TRANSPARENT);
        return t;
    }

    private static final String HALL_OF_FAME_FORM_URL =
            "https://docs.google.com/forms/d/e/1FAIpQLSdFzCqaJ6oLivN73Gq8uxO9o-aiGtW04OgdLpjfNYDBHVjg1g/viewform?usp=header";

    /**
     * 명예의 전당에 올릴 참여자 전체 수. '외 N명'은 이 수에서 사진과 닉네임을 실은 사람 수를 빼서 구하므로,
     * HALL_OF_FAME_PEOPLE에 한 사람을 더하면 N이 저절로 하나 줄어든다.
     */
    private static final int HALL_OF_FAME_TOTAL = 40;
    private static final int HALL_OF_FAME_OTHERS = HALL_OF_FAME_TOTAL - HALL_OF_FAME_PEOPLE.length;

    private void buildHallOfFame() {
        LinearLayout c = card();
        c.addView(note(L.t("출시 테스트에 참여해 NewSwipe를 응원하고 함께 다듬어 주신 분들입니다. 감사합니다.",
                "People who joined the pre-release test, cheered NewSwipe on and helped shape it. Thank you.")));
        int size = Ui.dp(this, 56);
        for (Object[] p : HALL_OF_FAME_PEOPLE) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.ImageView photo = new android.widget.ImageView(this);
            photo.setImageDrawable(circlePhoto((Integer) p[1]));
            photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(photo, new LinearLayout.LayoutParams(size, size));
            TextView name = new TextView(this);
            name.setText((String) p[0]);
            name.setTextColor(textColor);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.leftMargin = Ui.dp(this, 16);
            row.addView(name, nlp);
            LinearLayout.LayoutParams rlp = matchWrap();
            rlp.topMargin = Ui.dp(this, 12);
            rlp.bottomMargin = Ui.dp(this, 4);
            c.addView(row, rlp);
        }
        TextView more = note(L.t("외 " + HALL_OF_FAME_OTHERS + "명의 고마운 분들",
                "and " + HALL_OF_FAME_OTHERS + " other people we're grateful to"));
        LinearLayout.LayoutParams mlp = matchWrap();
        mlp.topMargin = Ui.dp(this, 16);
        c.addView(more, mlp);

        // 신청 안내는 참여자 목록과 따로 아래 카드에 둔다.
        card().addView(hallOfFameApplyNote(), matchWrap());
    }

    /** 정사각형 사진을 동그랗게 잘라 그리는 Drawable (외부 라이브러리 없이 BitmapShader로). */
    private android.graphics.drawable.Drawable circlePhoto(int res) {
        android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeResource(getResources(), res);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG
                | android.graphics.Paint.FILTER_BITMAP_FLAG);
        android.graphics.BitmapShader shader = new android.graphics.BitmapShader(bmp,
                android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
        paint.setShader(shader);
        // 명예의 전당 버튼과 같은 무지개 색으로 둥글게 이어지는 테두리를 두른다 (흰 바탕 사진도 카드와 구분된다).
        android.graphics.Paint ring = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(android.graphics.Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dp(this, 2.5f));
        int[] loop = java.util.Arrays.copyOf(RAINBOW, RAINBOW.length + 1);
        loop[RAINBOW.length] = RAINBOW[0];   // 한 바퀴 돌아 처음 색으로 이어지게 한다
        return new android.graphics.drawable.Drawable() {
            @Override public void draw(android.graphics.Canvas c) {
                android.graphics.Rect r = getBounds();
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.setScale(r.width() / (float) bmp.getWidth(), r.height() / (float) bmp.getHeight());
                m.postTranslate(r.left, r.top);
                shader.setLocalMatrix(m);
                c.drawOval(r.left, r.top, r.right, r.bottom, paint);
                ring.setShader(new android.graphics.SweepGradient(r.exactCenterX(), r.exactCenterY(), loop, null));
                float in = ring.getStrokeWidth() / 2;
                c.drawOval(r.left + in, r.top + in, r.right - in, r.bottom - in, ring);
            }
            @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
            @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        };
    }

    /**
     * 정보 화면 아이콘의 흰 키 위 화살표를 강조색으로 다시 그린다. ic_launcher_foreground.xml의 화살표와 같은 자리·굵기
     * (108 단위 좌표)로 덮고, 런처 아이콘처럼 위는 밝게 아래는 짙게 칠한다.
     */
    private static final class IconArrow extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        private final int mid;

        IconArrow(int accent) {
            mid = accent | 0xFF000000;
            path.moveTo(54, 47);
            path.lineTo(54, 65);
            path.moveTo(46.5f, 58);
            path.lineTo(54, 65.5f);
            path.lineTo(61.5f, 58);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(6.4f);   // 원래 화살표(6)의 가장자리까지 덮는다
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            paint.setShader(new android.graphics.LinearGradient(0, 47, 0, 65.5f,
                    AppTheme.blend(mid, 0xFFFFFFFF, 0.15f), AppTheme.blend(mid, 0xFF000000, 0.25f), android.graphics.Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(android.graphics.Canvas c) {
            android.graphics.Rect r = getBounds();
            int save = c.save();
            c.translate(r.left, r.top);
            c.scale(r.width() / 108f, r.height() / 108f);
            c.drawPath(path, paint);
            c.restoreToCount(save);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, L.t("웹 브라우저를 열 수 없습니다: ", "Can't open a web browser: ") + url, Toast.LENGTH_LONG).show();
        }
    }

    private void buildBackup() {
        LinearLayout backup = card();
        backup.addView(note(L.t("모든 설정을 파일로 저장하거나 불러옵니다. 학습한 단어, 최근 이모지, 클립보드 기록(텍스트만)은 내보낼 때 포함 여부를 고를 수 있습니다. 개인정보가 담기므로 포함할 때는 비밀번호로 암호화하는 것이 좋습니다. 암호 없이 내보낸 파일은 공유 시 주의하시기 바랍니다.", "Save all settings to a file or load them. When exporting, you can choose whether to include learned words, recent emoji (including pinned emoji), and clipboard history (including pinned items). Only text from the clipboard history is included, not images. These contain personal information, so encrypting the file with a password is recommended. Be careful when sharing a file exported without a password.")));
        backup.addView(iconButton(L.t("설정 가져오기", "Import settings"), Icons.IMPORT, v -> SettingsImport.pick(this, REQ_IMPORT)));
        backup.addView(iconButton(L.t("설정 내보내기", "Export settings"), Icons.EXPORT, v -> chooseExportExtras()));
    }

    private void buildPrivacy() {
        buildGuide("guide/privacy.txt", false);
    }

    private void buildLicenses() {
        buildGuide("guide/licenses.txt", true);
    }

    /**
     * assets의 안내 글을 카드로 그린다 (형식은 {@link GuideText}). 본문은 큰 글자(guide), 라이선스 원문은 작은 글자로 쓴다.
     *
     * @param noteIntro 제목 없는 첫 카드를 설정 화면의 설명처럼 작은 글자로 쓴다 (오픈소스 라이선스)
     */
    private void buildGuide(String asset, boolean noteIntro) {
        java.util.Map<String, String> values = new java.util.HashMap<>();
        values.put("CLIP_MAX", String.valueOf(prefs.clipboardMaxItems()));
        values.put("CLIP_IMAGES", String.valueOf(prefs.clipboardMaxImages()));
        values.put("CLIP_HOURS", String.valueOf(prefs.clipboardExpireHours()));
        values.put("USAGE_WORDS", String.valueOf(UsageHistory.MAX_WORDS));
        values.put("USAGE_PAIRS", String.valueOf(UsageHistory.MAX_PAIRS));
        values.put("CJK_LEARN", String.valueOf(com.alternative_studios.newswipe.cjk.CjkLearning.MAX_ENTRIES));
        values.put("ISSUES_URL", ISSUES_URL);
        String text;
        try {
            // 두 언어가 한 파일에 들었으면 (%%en) 그 반을, 아니면 영어 화면에서는 같은 이름의 영어 글(assets/guide/en/)을 쓴다.
            text = readAsset(asset);
            String part = GuideText.pick(text, L.ko());
            if (part != null) text = part;
            else if (!L.ko()) text = readAsset(asset.replace("guide/", "guide/en/"));
        } catch (java.io.IOException e) {
            card().addView(note(L.t("안내를 불러오지 못했습니다.", "Couldn't load this page.")));
            return;
        }
        for (GuideText.Section sec : GuideText.parse(text, values)) {
            LinearLayout c = sec.title == null ? card() : section(sec.title);
            if (!sec.body.isEmpty()) c.addView(sec.title == null && noteIntro ? note(sec.body) : guide(sec.body));
            if (sec.small != null) c.addView(licenseText(sec.small));
        }
    }

    private String readAsset(String asset) throws java.io.IOException {
        try (java.io.InputStream in = getAssets().open(asset)) {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) bytes.write(buf, 0, n);
            return new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    /** 개인정보 처리방침 같은 안내 글의 본문. 설정 설명(note)보다 크고 진한 글자로 쓴다. */
    private TextView guide(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(textColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setLineSpacing(Ui.dp(this, 5), 1f);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        return t;
    }

    /** 라이선스 원문. 길어서 작은 글자로 두고, 복사할 수 있게 한다. */
    private TextView licenseText(String s) {
        TextView t = note(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setTextIsSelectable(true);
        return t;
    }

    private static final int REQ_EXPORT = 1, REQ_IMPORT = 2, REQ_DICT = 3, REQ_LANG_PACK = 4, REQ_HANJA_PACK = 5;
    private boolean exportWithWords, exportWithEmoji, exportWithClipboard;

    /**
     * 학습한 단어·최근 이모지·클립보드 기록은 개인적인 사용 기록이라, 내보낼 때마다 담을지 고르게 한다 (기본은 담지 않음).
     * 모두 비어 있으면 묻지 않고 바로 내보낸다. 목록(setMultiChoiceItems) 대신 체크박스를 직접 쌓아
     * 항목이 적을 때 목록이 스크롤되며 잘리지 않게 한다.
     */
    private void chooseExportExtras() {
        boolean hasWords = !UserDictionary.shared(getFilesDir()).isEmpty()
                || new File(getFilesDir(), "usage.txt").length() > 0
                || new File(getFilesDir(), "picked_corrections.txt").length() > 0;   // 단어 사용 기록·자동 수정 기억
        boolean hasEmoji = !prefs.recentEmoji().isEmpty() || !prefs.pinnedEmoji().isEmpty();
        boolean hasClip = !clipHistory()
                .snapshot(System.currentTimeMillis()).isEmpty();   // 이미지는 백업에 넣지 않는다
        if (!hasWords && !hasEmoji && !hasClip) {
            startExport(false, false, false, null);
            return;
        }
        Context dc = AppTheme.dialogContext(this);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 8));
        android.widget.CheckBox words = hasWords ? exportCheck(dc, box, L.t("학습한 단어 (단어 사용 기록·자동 수정 기억 포함)", "Learned words (including word usage and autocorrect memory)")) : null;
        android.widget.CheckBox emoji = hasEmoji ? exportCheck(dc, box, L.t("최근 사용한 이모지 (고정한 이모지 포함)", "Recent emoji (including pinned emoji)")) : null;
        android.widget.CheckBox clip = hasClip ? exportCheck(dc, box, L.t("클립보드 기록 (고정한 항목 포함, 이미지 제외)", "Clipboard history (including pinned items, no images)")) : null;
        AppTheme.accentBuilder(dc)
                .setTitle(L.t("백업 파일에 함께 담을 기록", "Include in backup file"))
                .setView(box)
                .setPositiveButton(L.t("내보내기", "Export"), (d, w) -> {
                    boolean ww = words != null && words.isChecked(), we = emoji != null && emoji.isChecked(),
                            wc = clip != null && clip.isChecked();
                    // 개인적인 기록을 담을 때만 비밀번호로 암호화할지 묻는다.
                    if (ww || we || wc) askExportPassword(ww, we, wc);
                    else startExport(false, false, false, null);
                })
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .show();
    }

    private android.widget.CheckBox exportCheck(Context dc, LinearLayout box, String label) {
        android.widget.CheckBox c = new android.widget.CheckBox(dc);
        c.setText(label);
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        c.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        box.addView(c);
        return c;
    }

    /**
     * 학습한 단어·이모지·클립보드 기록을 담을 때, 백업 파일을 비밀번호로 암호화할지 묻는다.
     * 비밀번호는 두 번 입력해 같은지 확인한다. 규칙이 맞지 않거나 다르면 창을 닫지 않고 알려 준다.
     */
    private void askExportPassword(boolean withWords, boolean withEmoji, boolean withClipboard) {
        Context dc = AppTheme.dialogContext(this);
        LinearLayout box = new LinearLayout(dc);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, Ui.dp(this, 4), pad, 0);
        TextView info = new TextView(dc);
        info.setText(L.t("개인정보가 담기므로 비밀번호로 암호화하는 것이 좋습니다. 비밀번호는 영문·숫자·특수문자 " + BackupCrypto.MIN_PASSWORD
                + "자 이상이며, 잊으면 파일을 열 수 없습니다.",
                "This contains personal information, so encrypting it with a password is strongly recommended. The password must be at least "
                + BackupCrypto.MIN_PASSWORD + " English letters, numbers or symbols. If you forget it, the file can't be opened, so keep it safe."));
        info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        box.addView(info);
        EditText pw1 = SettingsImport.passwordField(dc, L.t("비밀번호", "Password"));
        EditText pw2 = SettingsImport.passwordField(dc, L.t("비밀번호 확인", "Confirm password"));
        box.addView(pw1);
        box.addView(pw2);
        TextView error = new TextView(dc);
        error.setTextColor(0xFFE5484D);
        error.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        error.setVisibility(View.GONE);
        box.addView(error);
        AppDialog dialog = AppTheme.accentBuilder(dc)
                .setTitle(L.t("백업 파일 암호화", "Encrypt backup file"))
                .setView(box)
                .setPositiveButton(L.t("암호화하여 내보내기", "Encrypt and export"), null)
                .setNeutralButton(L.t("암호 없이", "No password"), (d, w) -> startExport(withWords, withEmoji, withClipboard, null))
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AppDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String problem = BackupCrypto.checkPassword(pw1.getText());
            if (problem == null && !pw1.getText().toString().equals(pw2.getText().toString())) {
                problem = L.t("두 비밀번호가 다릅니다", "Passwords don't match");
            }
            if (problem != null) {
                error.setText(problem);
                error.setVisibility(View.VISIBLE);
                return;
            }
            char[] password = SettingsImport.chars(pw1);
            pw1.getText().clear();
            pw2.getText().clear();
            dialog.dismiss();
            startExport(withWords, withEmoji, withClipboard, password);
        }));
        dialog.show();
    }

    /** 파일 고르기 화면으로 넘어가는 동안 들고 있는 내보내기용 비밀번호 (내보낸 뒤 바로 지운다). */
    private char[] exportPassword;

    private void startExport(boolean withWords, boolean withEmoji, boolean withClipboard, char[] password) {
        if (exportPassword != null) java.util.Arrays.fill(exportPassword, '\0');
        exportPassword = password;
        exportWithWords = withWords;
        exportWithEmoji = withEmoji;
        exportWithClipboard = withClipboard;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json")
                .putExtra(Intent.EXTRA_TITLE, "newswipe-settings-"
                        + new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                        .format(new java.util.Date()) + ".json");
        startActivityForResult(i, REQ_EXPORT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        android.net.Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            boolean words = exportWithWords, emoji = exportWithEmoji, clip = exportWithClipboard;
            char[] password = exportPassword;
            exportPassword = null;
            if (password != null) Toast.makeText(this, L.t("암호화하는 중입니다…", "Encrypting…"), Toast.LENGTH_SHORT).show();
            // 비밀번호에서 키를 만드는 데 시간이 걸리므로 화면이 멈추지 않게 따로 처리한다.
            Context app = getApplicationContext();
            new Thread(() -> {
                String message;
                try {
                    SettingsBackup.export(app, uri, words, emoji, clip, password);
                    message = password != null ? L.t("설정을 암호화하여 내보냈습니다", "Settings encrypted and exported") : L.t("설정을 내보냈습니다", "Settings exported");
                } catch (Exception e) {
                    message = L.t("내보내지 못했습니다: ", "Couldn't export: ") + e.getMessage();
                } finally {
                    if (password != null) java.util.Arrays.fill(password, '\0');
                }
                String m = message;
                runOnUiThread(() -> Toast.makeText(app, m, Toast.LENGTH_LONG).show());
            }).start();
        } else if (requestCode == REQ_DICT) {
            importDictionaryPack(uri);
        } else if (requestCode == REQ_LANG_PACK) {
            importLanguagePack(uri, null);
        } else if (requestCode == REQ_HANJA_PACK) {
            importLanguagePack(uri, com.alternative_studios.newswipe.cjk.CjkPack.HANJA);
        } else if (requestCode == REQ_IMPORT) {
            SettingsImport.onPicked(this, uri, () -> {
                importGeneration++;
                recreateQuietly(false);
            });
        }
    }

    /**
     * views를 (차례대로) 여백 없는 틀로 감싼다. 위아래 여백이 있는 줄(버튼 등)을 펼치고 접을 때는 줄 자체가 아니라 이 틀을
     * setVisibleAnimated로 움직여야 여백이 높이와 함께 부드럽게 줄어든다.
     */
    private View fold(View... views) {
        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setLayoutParams(matchWrap());
        for (View view : views) frame.addView(view);
        return frame;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(Nothing.on ? Nothing.border : hintColor & 0x00FFFFFF | 0x26000000);   // Nothing: 구분선 토큰
        if (Metro.on) v.setVisibility(View.GONE);   // Metro의 목록에는 구분선이 없다
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = Ui.dp(this, 16);
        lp.rightMargin = Ui.dp(this, 16);
        v.setLayoutParams(lp);
        return v;
    }

    /** 설정 메뉴 항목의 왼쪽 아이콘. */
    private static int menuIcon(String id) {
        if (id.startsWith(EDITOR_PART)) return Icons.MENU_KEYBOARD;
        switch (id) {
            case KEYBOARD: return Icons.MENU_KEYBOARD;
            case LANGUAGES: return Icons.GLOBE;
            case "onehand": return Icons.ONE_HAND;
            case "theme": return Icons.MENU_THEME;
            case "words": return Icons.MENU_WORDS;
            case "clipemoji": return Icons.CLIPBOARD;
            case SECTION_TRANSLATE: return Icons.TRANSLATE;
            case "feedback": return Icons.MENU_SOUND;
            case "backup": return Icons.MENU_BACKUP;
            case GLIDE: return Icons.MENU_GLIDE;
            case "lab": return Icons.MENU_LAB;
            default: return Icons.MENU_INFO;
        }
    }

    private View menuRow(int icon, String title, String desc, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.rightMargin = Ui.dp(this, 14);
        // Metro: Windows Phone 8 설정 목록처럼 왼쪽 아이콘 없이 글자만 둔다.
        if (!Metro.on && icon >= 0) row.addView(new IconView(this, icon, accentColor, 40, 22), ilp);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(Metro.on ? Metro.lower(title) : title);   // Metro: WP8처럼 영어 이름은 소문자
        t.setTextColor(textColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        texts.addView(t);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(hintColor);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        texts.addView(d);
        if (Metro.on) {
            // Windows Phone 설정 목록: 크고 가는 이름(PhoneTextExtraLargeStyle 42.667px) 아래 옅은 설명(PhoneTextSubtleStyle),
            // 카드·구분선·화살표·아이콘 없이 화면 왼쪽 선에 맞춘다.
            Metro.text(t, Metro.sp(Metro.FONT_EXTRA_LARGE), Metro.light(), 16);
            Metro.text(d, Metro.sp(Metro.FONT_NORMAL), Metro.regular(), 13);   // PhoneTextSubtleStyle
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            // 목록 항목 템플릿처럼 이름과 설명을 위로 6px씩 당겨 큰 글자의 줄 높이 여백을 줄인다.
            ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = -Metro.px(this, 6);
            ((LinearLayout.LayoutParams) d.getLayoutParams()).topMargin = -Metro.px(this, 6);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            Metro.tilt(row);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(new Chevron(this, hintColor));
        row.setClickable(true);
        row.setFocusable(true);
        // 카드 가장자리까지 채우는 사각형 리플 (바깥 모서리는 카드의 clipToOutline이 둥글게 자른다)
        row.setBackground(Ui.ripple(hintColor & 0x00FFFFFF | 0x33000000, null, 0));
        row.setOnClickListener(l);
        return row;
    }

    /** 런처 아이콘 표시 여부는 설정값이 아니라 별칭의 사용 상태로 저장된다. */
    private View launcherToggle() {
        return toggle(L.t("런처에 앱 아이콘 표시", "Show app icon in launcher"),
                L.t("끄면 홈 화면과 앱 목록에서 아이콘이 사라집니다. 설정은 시스템 키보드 설정이나 도구 막대의 설정 버튼으로 열 수 있습니다.", "When off, the app icon disappears from the home screen and app list. You can still open settings from the system keyboard settings or the settings button on the keyboard toolbar. If you also turned off the settings button, you'll have to open it from System settings > Keyboard."),
                SettingsBackup.launcherShown(this), checked -> SettingsBackup.setLauncherShown(this, checked));
    }

    private String versionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /**
     * 줄을 흐리게(0.38) 하거나 되돌린다. 줄 자체가 아니라 그 안의 내용에 건다: 줄의 불투명도는 Metro 턴스타일이 차례를 기다리는 줄을
     * 숨기는 데 쓰므로, 창 포커스를 얻을 때(updateStatus) 줄에 불투명도를 다시 치면 숨어 있던 줄이 시작 각도 그대로 보인다.
     */
    private static void dimContents(View row, boolean dim) {
        float a = dim ? 0.38f : 1f;
        if (!(row instanceof ViewGroup)) {
            row.setAlpha(a);
            return;
        }
        ViewGroup g = (ViewGroup) row;
        for (int i = 0; i < g.getChildCount(); i++) g.getChildAt(i).setAlpha(a);
    }

    private static void setEnabledDeep(View v, boolean enabled) {
        v.setEnabled(enabled);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) setEnabledDeep(g.getChildAt(i), enabled);
        }
    }

    private void updateStatus() {
        if (status == null) return;
        boolean[] state = OnboardingActivity.keyboardState(this);
        boolean enabled = state[0], selected = state[1];
        if (selected && !prefs.setupDone()) prefs.raw().edit().putBoolean(Prefs.SETUP_DONE, true).apply();
        // 처음 쓸 때는 시작하기를 마칠 때까지 설정 메뉴를 흐리게 하고 누를 수 없게 한다 (한 번 마치면 다시 막지 않는다).
        boolean locked = !prefs.setupDone();
        for (View v : lockedRows) {
            dimContents(v, locked);
            setEnabledDeep(v, !locked);
        }
        int setupVisibility = selected ? View.GONE : View.VISIBLE;
        if (setupCard != null) setupCard.setVisibility(setupVisibility);
        if (setupHeading != null) setupHeading.setVisibility(setupVisibility);
        if (appCard != null) {
            // 시작하기가 보이면 그 아래로 떨어뜨리고, 접히면 화면 맨 위에 붙인다.
            ((LinearLayout.LayoutParams) appCard.getLayoutParams()).topMargin = Ui.dp(this, selected ? 8 : 20);
            appCard.requestLayout();
        }
        if (selected) {
            status.setText(L.t("✓ NewSwipe를 사용하고 있습니다", "✓ NewSwipe is ready to use"));
            status.setTextColor(accentColor);
        } else if (enabled) {
            status.setText(L.t("사용 설정됨 · 2번을 눌러 기본 키보드로 선택하세요", "Enabled · Tap 2 to select it as the default keyboard"));
            status.setTextColor(textColor);
        } else {
            status.setText(L.t("1번을 눌러 NewSwipe를 켜 주세요", "Tap 1 to enable NewSwipe"));
            status.setTextColor(textColor);
        }
    }

    // ---------------------------------------------------------------- 화면 조각

    // ---- 공통 조각 (SettingsWidgets): 목록(list)에 더하거나, 만든 조각을 돌려준다.

    private LinearLayout section(String name) {
        return widgets.section(list, name);
    }

    private LinearLayout card() {
        return widgets.card(list);
    }

    private View toggle(String label, String desc, boolean value, java.util.function.Consumer<Boolean> onChange) {
        return widgets.toggle(label, desc, value, onChange);
    }

    /** toggle()로 만든 줄을 회색으로 흐리게 하고 눌러도 바뀌지 않게 한다 (스위치는 지금 보이는 상태 그대로). */
    private static void disableToggle(View toggleRow) {
        SettingsWidgets.dimToggle(toggleRow);
    }

    private static ExpressiveSwitch switchOf(View toggleRow) {
        return SettingsWidgets.switchOf(toggleRow);
    }

    /** @param onChange 사용자가 값을 바꿀 때마다 (저장한 뒤에) 부를 작업. 없으면 null. */
    private SettingsWidgets.Slider sliderRow(String label, String key, int value, int min, int max, int step, String unit,
                                             Runnable onChange) {
        return widgets.slider(label, value, min, max, step, unit, val -> {
            prefs.raw().edit().putInt(key, val).apply();
            if (onChange != null) onChange.run();
        });
    }

    private View slider(String label, String key, int value, int min, int max, int step, String unit, Runnable onChange) {
        return sliderRow(label, key, value, min, max, step, unit, onChange).view;
    }

    private View button(String label, View.OnClickListener l) {
        return widgets.button(label, l);
    }

    /** '추가 언어 입력'에서 언어와 언어 사이를 나누는 선. 보통 구분선보다 진하고 위아래 여백이 넓다 (Metro는 선 없이 여백만). */
    private View languageDivider() {
        View v = new View(this);
        v.setBackgroundColor(Metro.on ? 0 : Nothing.on ? Nothing.border : hintColor & 0x00FFFFFF | 0x59000000);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        lp.leftMargin = Ui.dp(this, 16);
        lp.rightMargin = Ui.dp(this, 16);
        lp.topMargin = Ui.dp(this, 12);
        lp.bottomMargin = Ui.dp(this, 12);
        v.setLayoutParams(lp);
        return v;
    }

    private View button(String label, View trailing, View.OnClickListener l) {
        return widgets.button(label, trailing, l);
    }

    private View subGroup(View... children) {
        return widgets.subGroup(children);
    }

    private TextView note(String s) {
        return widgets.note(s);
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return SettingsWidgets.matchWrap();
    }

    private View toggle(String label, String desc, String key, boolean value) {
        return toggle(label, desc, value, checked -> prefs.raw().edit().putBoolean(key, checked).apply());
    }

    /** 스위치가 켜져 있을 때만 dependents를 보여 준다. */
    private View toggle(String label, String desc, String key, boolean value, View... dependents) {
        for (View d : dependents) d.setVisibility(value ? View.VISIBLE : View.GONE);
        return toggle(label, desc, value, checked -> {
            prefs.raw().edit().putBoolean(key, checked).apply();
            for (View d : dependents) Ui.setVisibleAnimated(d, checked);
        });
    }

    private View slider(String label, String key, int value, int min, int max, int step, String unit) {
        return slider(label, key, value, min, max, step, unit, null);
    }

    /** 무언가를 모두 지우는 항목. 화살표 대신 학습한 단어 목록과 같은 휴지통 아이콘을 둔다. */
    private View trashButton(String label, View.OnClickListener l) {
        return iconButton(label, Icons.TRASH, l);
    }

    /** 화살표 대신 하는 일을 나타내는 아이콘을 오른쪽 끝에 둔 항목. */
    private View iconButton(String label, int icon, View.OnClickListener l) {
        return widgets.iconButton(label, icon, l);
    }

    /** 뒤로 가기: 검색창이나 키보드 시험 입력창이 열려 있으면 그것부터 닫고, 그다음에 이전 화면으로 간다 (Android 12 이하). */
    @Override
    @android.annotation.SuppressLint("GestureBackNavigation") // Legacy fallback. API 33+ uses platform callbacks.
    public void onBackPressed() {
        if (SettingsFrame.consumeBack(this)) return;
        if (panelOpen()) {
            sheetBack();
            return;
        }
        if (SettingsFrame.metroBack(this)) return;   // Metro UI: 턴스타일로 나간다
        super.onBackPressed();
    }
}
