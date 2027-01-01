package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.ExpressiveChoiceButton;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.NeuUi;
import com.alternative_studios.newswipe.ui.ExpressiveButton;
import com.alternative_studios.newswipe.ui.OnboardingArt;
import com.alternative_studios.newswipe.ui.Spring;
import com.alternative_studios.newswipe.ui.ThemeArt;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 앱을 처음 열 때 한 번 보여 주는 첫 시작 가이드.
 * 1. 앱 이름·아이콘과 '시작하기' (또는 '설정 가져오기'로 바로 끝내기, 왼쪽 아래 지구본으로 앱 언어 고르기) → 2. 키보드 사용 설정·기본 키보드로 선택
 * → 3. 한글 자판 배열과 쌍자음·이중모음 입력 방식 고르기
 * → 4. 자음 키로 된소리 입력해 보기 → 5. 모음 키로 ㅣ계 이중모음 입력해 보기 (4·5는 3에서 고른 입력 방식으로)
 * → 6. 키보드 테마(추천 스타일) 고르기 → 7. 인터넷 연결 권한 (인터넷 권한이 있는 판에만) → 8. 축하.
 * 입력 언어는 앱 언어를 따른다: 한국어면 한국어·영어, 영어면 영어만 (첫 화면에서 앱 언어를 고르면 함께 바뀌고,
 * 그 뒤에는 설정 › 입력 언어에서 바꾼다). 한국어를 쓰지 않으면 3~5(한글 자판·한글 입력 연습)는
 * 건너뛴다. 고르는 화면은 모두 기본값이 골라져 있어
 * '다음으로'만 눌러도 된다. 마치면 설정 화면으로 넘어가고, 다시는 뜨지 않는다.
 */
public final class OnboardingActivity extends Activity {

    /** 화면 번호는 보이는 차례대로다 ({@link #flow}가 판과 고른 언어에 따라 몇 화면을 뺀다). */
    private static final int PAGE_WELCOME = 0, PAGE_SETUP = 1, PAGE_KOREAN = 2, PAGE_SWIPE = 3,
            PAGE_VOWEL = 4, PAGE_THEME = 5, PAGE_INTERNET = 6, PAGE_FINISH = 7;
    private static final int REQ_IMPORT = 1;

    private Prefs prefs;
    /** 자판 그림이 읽는 설정: 지금 설정 그대로이되 도구 막대 줄만 뺀다 (설정 파일을 복사하지 않고 늘 지금 값을 읽는다). */
    private Prefs sample;
    private AppTheme colors;
    private KeyboardTheme keys;
    private FrameLayout pages;
    private View[] pageViews;
    private int page;
    private OnboardingArt.PageDots dots;

    // 1번째 화면
    private View welcomeHero, welcomeTitle, welcomeSub, welcomeButton, welcomeImport, welcomeLanguage;
    private boolean welcomePlayed;

    // 2번째 화면
    private OnboardingKeyboard miniKeyboard;
    /** 키보드 설정 화면의 자판을 마지막으로 그린 한글 배열·입력 방식 (바뀌었을 때만 다시 그린다). */
    private String miniKeyboardKey;
    private View enableButton, selectButton, nextButton;
    private CheckMark enableCheck, selectCheck;
    private boolean nextShown;

    // 3번째 화면: 한글 자판
    private KeyboardPreview koreanSample;
    private TextView koreanNote;

    // 4·5번째 화면: 3번째 화면에서 고른 입력 방식으로 만든다 (바꾸면 다시 만든다: practiceModes)
    private Practice swipePractice, vowelPractice;
    private int practiceModes = -1;

    // 6번째 화면: 테마. 고른 추천 스타일은 내 테마 보관함에 한 항목으로 더해 적용하고, 다시 고르면 그 항목을 고친다.
    private final List<ThemeCard> themeCards = new ArrayList<>();
    private int themeChoice;
    private String themeEntryId;

    // 7번째 화면: 인터넷 연결 권한
    private View internetFeatures;

    // 8번째 화면
    private OnboardingArt.ShapeBadge finishBadge;
    private OnboardingArt.Confetti confetti;
    private View finishTitle, finishSub, finishButton;

    private Object backCallback;   // Android 13+의 OnBackInvokedCallback (첫 화면이 아닐 때만 등록)

    /** {사용 설정됨, 기본 키보드로 선택됨}. 설정 화면의 '시작하기'와 같이 쓴다. */
    static boolean[] keyboardState(Context c) {
        InputMethodManager imm = (InputMethodManager) c.getSystemService(INPUT_METHOD_SERVICE);
        String id = null;
        if (imm != null) {
            for (InputMethodInfo imi : imm.getEnabledInputMethodList()) {
                if (imi.getPackageName().equals(c.getPackageName())) id = imi.getId();
            }
        }
        String current = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return new boolean[]{id != null, id != null && id.equals(current)};
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppTheme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppTheme.applyFonts(this);   // Nothing 모드: 화면의 기본 글꼴 (화면을 만들기 전에)
        prefs = new Prefs(this);
        java.util.Map<String, Object> noBar = new java.util.HashMap<>();
        noBar.put(Prefs.TOOLBAR, false);
        noBar.put(Prefs.SUGGEST_WORDS, false);
        sample = Prefs.overlay(prefs.raw(), noBar);
        colors = AppTheme.of(this);
        keys = KeyboardTheme.of(this);
        // 가이드를 시작했다고 적어 둔다: 도중에 키보드를 고르고 닫아도 다음에 가이드를 다시 보여 준다 (Prefs.onboardingDone 참고).
        if (!prefs.raw().contains(Prefs.ONBOARDING_DONE)) {
            prefs.raw().edit().putBoolean(Prefs.ONBOARDING_DONE, false).apply();
        }

        if (savedInstanceState != null) themeEntryId = savedInstanceState.getString("themeEntry");
        if (!prefs.raw().contains(Prefs.INPUT_KO)) {
            // 입력 언어를 처음 정하는 것이면 앱 언어로 정해 둔다 (첫 화면에서 앱 언어를 고르면 다시 정한다).
            // 한글 화면을 보일지가 이 값을 따르므로 화면을 만들기 전에 정한다.
            applyInputLanguages(L.ko());
        }

        Ui.edgeToEdge(getWindow(), colors.dark);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(colors.bg);

        FrameLayout top = new FrameLayout(this);
        dots = new OnboardingArt.PageDots(this, stepCount(), colors.accent, (colors.hint & 0x00FFFFFF) | 0x4D000000);
        top.addView(dots, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        root.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)));

        pages = new FrameLayout(this);
        pageViews = new View[PAGE_FINISH + 1];   // 화면은 처음 보일 때 만든다 (ensurePage): 흐름에서 빠진 화면은 만들지 않는다
        root.addView(pages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Ui.padForSystemBars(root);
        setContentView(root);

        page = savedInstanceState == null ? PAGE_WELCOME : savedInstanceState.getInt("page", PAGE_WELCOME);
        if (indexOf(flow(), page) < 0) page = PAGE_WELCOME;
        ensurePage(page).setVisibility(View.VISIBLE);
        boolean stepPage = isStep(page);
        dots.setAlpha(stepPage ? 1f : 0f);
        if (stepPage) dots.setPosition(stepIndex(page), false);
        onPageShown(savedInstanceState == null);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("page", page);
        if (themeEntryId != null) out.putString("themeEntry", themeEntryId);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateSetup(true);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && page == PAGE_SETUP) updateSetup(true);   // 입력기 선택 창을 닫고 돌아왔을 때
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        // 문제없이 가져왔으면 가이드를 건너뛰고 바로 설정 화면으로 간다 (다른 기기에서 이미 익힌 사람).
        SettingsImport.onPicked(this, data.getData(), this::finishOnboarding);
    }

    /**
     * 보여 줄 화면들의 차례. 한국어를 쓰지 않으면 한글 자판·한글 입력 연습이 빠지고,
     * 인터넷 권한이 없는 판(오프라인 판)에는 인터넷 연결 권한 화면이 없다.
     */
    private int[] flow() {
        List<Integer> f = new ArrayList<>();
        f.add(PAGE_WELCOME);
        f.add(PAGE_SETUP);
        if (prefs.inputKorean()) {
            f.add(PAGE_KOREAN);
            f.add(PAGE_SWIPE);
            f.add(PAGE_VOWEL);
        }
        f.add(PAGE_THEME);
        if (Edition.ONLINE) f.add(PAGE_INTERNET);
        f.add(PAGE_FINISH);
        int[] a = new int[f.size()];
        for (int i = 0; i < a.length; i++) a[i] = f.get(i);
        return a;
    }

    private static int indexOf(int[] a, int v) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return i;
        return -1;
    }

    /** 쪽 표시 점은 따라 하는 단계(첫 화면과 축하 화면 사이)에만 보인다. */
    private boolean isStep(int p) {
        return p != PAGE_WELCOME && p != PAGE_FINISH && indexOf(flow(), p) >= 0;
    }

    /** 따라 하는 단계의 수 (첫 화면과 축하 화면을 뺀 화면 수). */
    private int stepCount() {
        return flow().length - 2;
    }

    /** 따라 하는 단계 가운데 몇 번째인지 (0부터). */
    private int stepIndex(int p) {
        return indexOf(flow(), p) - 1;
    }

    private int nextPage(int p) {
        int[] f = flow();
        int i = indexOf(f, p);
        return i < 0 || i + 1 >= f.length ? PAGE_FINISH : f[i + 1];
    }

    private int previousPage(int p) {
        int[] f = flow();
        int i = indexOf(f, p);
        return i <= 0 ? PAGE_WELCOME : f[i - 1];
    }

    /** 화면 p를 돌려준다. 아직 만들지 않았으면 만들어 (숨긴 채로) 붙인다. */
    private View ensurePage(int p) {
        if (pageViews[p] != null) return pageViews[p];
        View v;
        switch (p) {
            case PAGE_WELCOME: v = buildWelcome(); break;
            case PAGE_SETUP: v = buildSetup(); break;
            case PAGE_KOREAN: v = buildKorean(); break;
            case PAGE_SWIPE: v = buildSwipe(); break;
            case PAGE_VOWEL: v = buildVowel(); break;
            case PAGE_THEME: v = buildTheme(); break;
            case PAGE_INTERNET: v = buildInternet(); break;
            default: v = buildFinish(); break;
        }
        if (p == PAGE_SWIPE || p == PAGE_VOWEL) practiceModes = inputModesKey();
        v.setVisibility(View.GONE);
        pages.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        pageViews[p] = v;
        return v;
    }

    // ---------------------------------------------------------------- 1. 환영

    private View buildWelcome() {
        LinearLayout root = column();
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(root.getPaddingLeft(), root.getPaddingTop(), root.getPaddingRight(), Ui.dp(this, 12));

        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        // 아이콘 바탕색의 물결 모양(Material 3 Expressive 모양)이 천천히 돌고, 그 위에 아이콘의 앞면(잔상, 키, 화살표)만 얹는다.
        // 물결 모양 자체가 아이콘의 바탕이 되어, 아이콘 모양과 물결이 따로 보이지 않는다.
        FrameLayout hero = new FrameLayout(this);
        OnboardingArt.ShapeBadge halo = new OnboardingArt.ShapeBadge(this,
                getColor(R.color.ic_launcher_background), 9, 0.07f);
        int haloSize = Ui.dp(this, 216);
        hero.addView(halo, new FrameLayout.LayoutParams(haloSize, haloSize, Gravity.CENTER));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(getDrawable(R.drawable.ic_launcher_foreground));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int size = Ui.dp(this, 184);
        hero.addView(icon, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        root.addView(hero, new LinearLayout.LayoutParams(haloSize, haloSize));
        welcomeHero = hero;

        TextView title = text(getString(R.string.app_name), 44, colors.text, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = wrap();
        tlp.topMargin = Ui.dp(this, 12);
        root.addView(title, tlp);
        welcomeTitle = title;

        TextView sub = text(L.t("밀어서 조작하는 입력 시스템", "Swipe-to-control input system"), 15, colors.hint, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = wrap();
        slp.topMargin = Ui.dp(this, 8);
        root.addView(sub, slp);
        welcomeSub = sub;

        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        ExpressiveButton start = new ExpressiveButton(this, L.t("시작하기", "Get started"), colors.accent, colors.onAccent);
        start.setOnClickListener(v -> goTo(PAGE_SETUP));
        root.addView(start, bottomButton());
        welcomeButton = start;

        // 맨 아래 줄: 왼쪽은 앱 언어 (지구본과 지금 언어 이름. 고르면 입력 언어와 가이드의 흐름도 그 언어에 맞춘다),
        // 오른쪽은 다른 기기에서 내보낸 설정을 바로 가져오기.
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        View language = textButton(L.ko() ? "한국어" : "English", Icons.GLOBE, this::pickAppLanguage);
        language.setContentDescription(L.t("앱 언어: 한국어", "App language: English"));
        bottom.addView(language, wrap());
        welcomeLanguage = language;
        bottom.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        View importButton = textButton(L.t("설정 가져오기", "Import settings"), Icons.IMPORT, v -> SettingsImport.pick(this, REQ_IMPORT));
        bottom.addView(importButton, wrap());
        welcomeImport = importButton;
        LinearLayout.LayoutParams blp = matchWrap();
        blp.topMargin = Ui.dp(this, 8);
        blp.leftMargin = blp.rightMargin = -Ui.dp(this, 12);   // 화면 가장자리 쪽으로 붙인다 (글자 버튼의 안쪽 여백만큼)
        root.addView(bottom, blp);
        return wrapScroll(root);
    }

    /** 처음 열 때 아이콘이 스프링으로 커지고, 글자와 버튼이 차례로 떠오른다. */
    private void animateWelcome() {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        welcomeHero.setScaleX(0.5f);
        welcomeHero.setScaleY(0.5f);
        welcomeHero.setAlpha(0f);
        welcomeHero.setRotation(-30f);
        welcomeHero.animate().scaleX(1f).scaleY(1f).alpha(1f).rotation(0f).setDuration(800).setStartDelay(80)
                .setInterpolator(Spring.BOUNCY).start();
        int i = 0;
        for (View v : new View[]{welcomeTitle, welcomeSub, welcomeButton, welcomeImport, welcomeLanguage}) {
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(this, 24));
            v.animate().alpha(1f).translationY(0f).setDuration(600).setStartDelay(260 + 90L * i++)
                    .setInterpolator(Spring.SOFT).start();
        }
    }

    /**
     * 앱 언어를 고른다 (한국어·English). 고른 언어가 기기 언어와 같으면 앱 언어는 '시스템'으로 둔다. 입력 언어도 함께 정한다:
     * 한국어면 한국어·영어 (한글 자판·연습 화면이 나온다), 영어면 영어만. 화면은 새 언어로 다시 만든다
     * (Android 13 이상은 시스템이 다시 만든다).
     */
    private void pickAppLanguage(View anchor) {
        DropdownMenu.of(anchor, new String[]{"한국어", "English"}, L.ko() ? 0 : 1).show(i -> {
            boolean ko = i == 0, was = L.ko();
            L.setLanguage(this, ko == systemKorean() ? "" : ko ? "ko" : "en");
            applyInputLanguages(ko);
            dots.setCount(stepCount());
            if (ko != was && Build.VERSION.SDK_INT < 33) recreate();
        });
    }

    /** 기기(시스템) 언어가 한국어인지. 앱 언어와 상관없이 기기 설정을 본다. */
    private static boolean systemKorean() {
        android.os.LocaleList system = android.content.res.Resources.getSystem().getConfiguration().getLocales();
        return !system.isEmpty() && "ko".equals(system.get(0).getLanguage());
    }

    /**
     * 입력 언어를 앱 언어에 맞춘다: 한국어면 한국어·영어, 영어면 영어만. 언어가 하나뿐이면 바꿀 언어가 없으니
     * 기능키의 지구본 자리에 이모지 키를 놓는다 (기능키 사용자화에서 되돌릴 수 있다).
     */
    private void applyInputLanguages(boolean korean) {
        saveLanguages(korean, true);
        prefs.applyLanguageKeyDefault();
    }

    // ---------------------------------------------------------------- 2. 키보드 설정

    private View buildSetup() {
        LinearLayout root = column();
        root.addView(pageTitle(L.t("키보드 설정", "Keyboard setup")));
        root.addView(pageNote(L.t("NewSwipe로 입력하려면 아래 두 가지를 차례로 해 주세요.", "To type with NewSwipe, do these two steps in order.")));

        // 실제 키보드와 같은 자판(보기 전용 미리보기) 위에서 '새로운 시작'을 쳐 보인다.
        miniKeyboard = new OnboardingKeyboard(this, sample, keys, colors.accent);
        LinearLayout.LayoutParams mlp = matchWrap();
        mlp.topMargin = Ui.dp(this, 28);
        root.addView(miniKeyboard, mlp);

        LinearLayout.LayoutParams first = matchWrap();
        first.topMargin = Ui.dp(this, 28);
        enableCheck = new CheckMark(this, colors.accent, colors.onAccent);
        enableButton = stepButton(L.t("1. 키보드 사용 설정", "1. Enable the keyboard"), v ->
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        root.addView(stepRow(enableButton, enableCheck), first);

        LinearLayout.LayoutParams second = matchWrap();
        second.topMargin = Ui.dp(this, 12);
        selectCheck = new CheckMark(this, colors.accent, colors.onAccent);
        selectButton = stepButton(L.t("2. NewSwipe를 기본 키보드로 선택", "2. Select NewSwipe as default"), v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        });
        root.addView(stepRow(selectButton, selectCheck), second);

        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        ExpressiveButton next = new ExpressiveButton(this, L.t("다음으로", "Next"), colors.accent, colors.onAccent);
        next.setOnClickListener(v -> goTo(nextPage(PAGE_SETUP)));
        next.setVisibility(View.INVISIBLE);   // 두 가지를 다 마치면 나타난다 (자리는 미리 잡아 둔다)
        root.addView(next, bottomButton());
        nextButton = next;
        return wrapScroll(root);
    }

    /** 단계 버튼: 옅은 강조색 면에 강조색 글자 (Material 3 Expressive의 색조 버튼). */
    private View stepButton(String label, View.OnClickListener l) {
        int tonal = (colors.accent & 0x00FFFFFF) | 0x1F000000;
        ExpressiveButton b = new ExpressiveButton(this, label, tonal, colors.accent);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setMinWidth(0);
        b.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        // 체크 알약이 나오며 폭이 줄어도 한 줄을 지키도록 글자가 조금 작아질 수 있다 (줄이 바뀌어 높이가 출렁이지 않게).
        b.setMaxLines(1);
        b.setAutoSizeTextTypeUniformWithConfiguration(12, 16, 1, TypedValue.COMPLEX_UNIT_SP);
        b.setOnClickListener(l);
        return b;
    }

    /** 처음에는 버튼이 줄을 꽉 채우고, 단계를 마치면 오른쪽에서 체크 알약이 자라나며 버튼이 그만큼 줄어든다. */
    private View stepRow(View button, View check) {
        LinearLayout row = new LinearLayout(this);
        row.addView(button, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(check, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
        return row;
    }

    /** 키보드 상태를 읽어 체크 표시·버튼 흐림·'다음으로'를 맞춘다. */
    private void updateSetup(boolean animate) {
        boolean[] state = keyboardState(this);
        boolean enabled = state[0], selected = state[1];
        if (selected && !prefs.setupDone()) prefs.raw().edit().putBoolean(Prefs.SETUP_DONE, true).apply();
        if (enableButton == null) return;   // 키보드 설정 화면을 아직 만들지 않았다
        boolean anim = animate && page == PAGE_SETUP;
        setStepDone(enableButton, enableCheck, enabled, anim);
        setStepDone(selectButton, selectCheck, selected, anim);
        boolean both = enabled && selected;
        if (both != nextShown) {
            nextShown = both;
            if (both) popIn(nextButton, anim, 150);
            else {
                nextButton.animate().cancel();
                nextButton.setVisibility(View.INVISIBLE);
            }
        }
    }

    private static void setStepDone(View button, CheckMark check, boolean done, boolean animate) {
        button.setEnabled(!done);
        float alpha = done ? 0.38f : 1f;
        if (animate) button.animate().alpha(alpha).setDuration(120).setStartDelay(0).start();
        else button.setAlpha(alpha);
        check.setShown(done, animate);
    }

    // ---------------------------------------------------------------- 입력 언어

    /** 입력 언어를 저장하고, 키보드가 켠 언어로 시작하게 한다 (한국어를 쓰면 한국어로). */
    private void saveLanguages(boolean korean, boolean english) {
        prefs.setInputLanguages(korean, english);
        prefs.setLanguage(korean ? "ko" : "en");
    }

    /** 이름·설명과 오른쪽 스위치가 있는 카드. 카드 어디를 눌러도 스위치가 바뀐다. */
    private final class SwitchCard {
        final View view;
        final com.alternative_studios.newswipe.ui.ExpressiveSwitch sw;

        SwitchCard(String name, String desc, boolean checked,
                   com.alternative_studios.newswipe.ui.ExpressiveSwitch.OnCheckedChange onChange) {
            Context c = OnboardingActivity.this;
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.ripple((colors.accent & 0x00FFFFFF) | 0x33000000, Ui.round(colors.card, Ui.dp(c, 24)),
                    Ui.dp(c, 24)));
            if (NeuUi.on) NeuUi.button(row, NeuUi.surface, Ui.dp(c, 24));
            row.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 16), Ui.dp(c, 18));
            LinearLayout texts = new LinearLayout(c);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text(name, 18, colors.text, true));
            LinearLayout.LayoutParams dlp = wrap();
            dlp.topMargin = Ui.dp(c, 2);
            texts.addView(text(desc, 13, colors.hint, false), dlp);
            row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            sw = new com.alternative_studios.newswipe.ui.ExpressiveSwitch(c, colors.accent, colors.onAccent, colors.hint, colors.card);
            sw.setCheckedImmediately(checked);
            sw.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);   // 카드 전체가 스위치 역할을 한다
            sw.setOnCheckedChangeListener(onChange);
            LinearLayout.LayoutParams slp = wrap();
            slp.leftMargin = Ui.dp(c, 12);
            row.addView(sw, slp);
            row.setClickable(true);
            row.setFocusable(true);
            row.setContentDescription(name);
            row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setCheckable(true);
                    info.setChecked(sw.isChecked());
                }
            });
            row.setOnClickListener(v -> sw.toggle());
            view = row;
        }
    }

    // ---------------------------------------------------------------- 3. 한글 자판

    /**
     * 한글 자판 배열(두벌식·단모음·NewSwipe 단모음)과 쌍자음·이중모음 입력 방식(아래로 밀기·두 번 누르기·길게 누르기)을 고른다.
     * 고르는 즉시 저장하고, 작은 자판 견본과 예시(ㄱ↓ → ㄲ)가 따라 바뀐다. 처음에는 기본값이 골라져 있다.
     */
    private View buildKorean() {
        LinearLayout root = column();
        root.addView(pageTitle(L.t("한글 자판", "Korean keyboard")));
        root.addView(pageNote(L.t("손에 맞는 배열과 입력 방식을 고르세요. 나중에 설정에서 바꿀 수 있습니다.",
                "Pick the layout and input style that suit you. You can change them later in Settings.")));

        String[] layouts = {Prefs.KOREAN_LAYOUT_DUBEOLSIK, Prefs.KOREAN_LAYOUT_8, Prefs.KOREAN_LAYOUT_D7};
        int selected = prefs.koreanDubeolsik() ? 0 : prefs.koreanD7() ? 2 : 1;
        LinearLayout choices = Ui.choiceRow(this, new String[]{L.t("두벌식", "Dubeolsik"), L.t("단모음", "Danmoeum"),
                        L.t("NewSwipe 단모음", "NewSwipe Danmoeum")}, selected, colors.accent, colors.onAccent, colors.text,
                colors.hint, 0, i -> {
                    prefs.setKoreanLayout(layouts[i]);
                    updateKoreanSample(true);
                });
        ((LinearLayout.LayoutParams) choices.getLayoutParams()).topMargin = Ui.dp(this, 20);
        root.addView(choices);

        // 실제 키보드와 같은 자판 뷰(설정 화면의 미리보기를 보기 전용으로)로 그린다: Shift·⌫·?123·지구본·엔터 키와 키 위 힌트까지 같다.
        koreanSample = KeyboardPreview.display(this, sample, keys);
        koreanSample.setTab(KeyboardPreview.TAB_KOREAN);
        koreanSample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        FrameLayout sampleFrame = new FrameLayout(this);
        sampleFrame.addView(koreanSample, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        OnboardingKeyboard.clipToKeys(sampleFrame, koreanSample);   // 모서리는 키 곡률에 맞춘다
        LinearLayout.LayoutParams slp = matchWrap();
        slp.topMargin = Ui.dp(this, 12);
        root.addView(sampleFrame, slp);

        koreanNote = text("", 14, colors.hint, false);
        koreanNote.setLineSpacing(Ui.dp(this, 2), 1f);
        koreanNote.setMinLines(2);   // 배열마다 설명 길이가 달라도 아래 항목이 출렁이지 않게
        LinearLayout.LayoutParams nlp = matchWrap();
        nlp.topMargin = Ui.dp(this, 10);
        root.addView(koreanNote, nlp);
        updateKoreanSample(false);

        TextView modesTitle = text(L.t("쌍자음·이중모음 입력", "Double consonants & Y-vowels"), 18, colors.text, true);
        LinearLayout.LayoutParams mlp = matchWrap();
        mlp.topMargin = Ui.dp(this, 24);
        root.addView(modesTitle, mlp);
        TextView modesNote = text(L.t("여러 개를 함께 고를 수 있습니다.", "You can pick more than one."), 13, colors.hint, false);
        LinearLayout.LayoutParams mnlp = matchWrap();
        mnlp.topMargin = Ui.dp(this, 2);
        root.addView(modesNote, mnlp);
        root.addView(inputModeGroup(false));
        root.addView(inputModeGroup(true));

        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        ExpressiveButton next = new ExpressiveButton(this, L.t("다음으로", "Next"), colors.accent, colors.onAccent);
        next.setOnClickListener(v -> {
            refreshPractices();   // 연습 화면을 고른 입력 방식으로
            goTo(nextPage(PAGE_KOREAN));
        });
        root.addView(next, bottomButton());
        return wrapScroll(root);
    }

    /** 고른 한글 배열로 자판 미리보기와 설명을 바꾼다. animate면 미리보기가 살짝 흐려졌다가 새 배열로 나타난다. */
    private void updateKoreanSample(boolean animate) {
        koreanNote.setText(SettingsActivity.koreanLayoutNote(prefs));
        if (!animate || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            koreanSample.setDisplay(sample, keys);
            return;
        }
        koreanSample.animate().cancel();
        koreanSample.animate().alpha(0f).setDuration(90).setStartDelay(0).withEndAction(() -> {
            koreanSample.setDisplay(sample, keys);
            koreanSample.animate().alpha(1f).setDuration(220).start();
        }).start();
    }

    /**
     * 쌍자음(vowel이 false) 또는 이중모음의 입력 방식 고르기: 이름과 지금 고른 방식의 예시(ㄱ↓ 또는 ㄱㄱ → ㄲ), 그 아래 세 칸짜리
     * 연결된 버튼 그룹. 여럿을 함께 켤 수 있고, 마지막 하나는 끌 수 없다.
     */
    private View inputModeGroup(boolean vowel) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text(vowel ? L.t("이중모음", "Y-vowels") : L.t("쌍자음", "Double consonants"), 15, colors.text, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView example = text("", 14, colors.accent, true);
        head.addView(example, wrap());
        LinearLayout.LayoutParams hlp = matchWrap();
        hlp.topMargin = Ui.dp(this, 16);
        box.addView(head, hlp);

        LinearLayout row = new LinearLayout(this);
        row.setBaselineAligned(false);
        row.setClipChildren(false);
        String[] names = SettingsActivity.inputModes();
        int[] bits = SettingsActivity.INPUT_MODE_BITS;
        int[] modes = {vowel ? prefs.vowelInputModes() : prefs.consonantInputModes()};
        ExpressiveChoiceButton[] cells = new ExpressiveChoiceButton[names.length];
        for (int i = 0; i < names.length; i++) {
            int bit = bits[i];
            ExpressiveChoiceButton cell = new ExpressiveChoiceButton(this, names[i], (modes[0] & bit) != 0, i == 0,
                    i == names.length - 1, colors.accent, colors.onAccent, colors.text, colors.hint);
            cells[i] = cell;
            cell.setOnClickListener(v -> {
                int m = modes[0] ^ bit;
                if (m == 0) {
                    android.widget.Toast.makeText(this, L.t("입력 방식을 하나 이상 골라 주세요", "Choose at least one input style"),
                            android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                modes[0] = m;
                cell.setChosen((m & bit) != 0, true);
                if (v.isHapticFeedbackEnabled()) {
                    v.performHapticFeedback(Build.VERSION.SDK_INT >= 30
                            ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.KEYBOARD_TAP);
                }
                if (vowel) prefs.setVowelInputModes(m);
                else prefs.setConsonantInputModes(m);
                example.setText(inputModeExample(vowel, m));
                koreanSample.setDisplay(sample, keys);   // 길게 누르기를 켜고 끄면 키 위 힌트가 바뀐다
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            int gap = NeuUi.on ? 5 : Metro.on ? 2 : com.alternative_studios.newswipe.ui.Nothing.on ? 0 : 1;   // Ui.choiceRow와 같은 칸 사이
            lp.setMargins(Ui.dp(this, gap), 0, Ui.dp(this, gap), 0);
            row.addView(cell, lp);
        }
        for (int i = 0; i < cells.length; i++) {
            cells[i].setNeighbors(i > 0 ? cells[i - 1] : null, i + 1 < cells.length ? cells[i + 1] : null);
        }
        LinearLayout.LayoutParams rlp = matchWrap();
        rlp.topMargin = Ui.dp(this, 8);
        box.addView(row, rlp);
        example.setText(inputModeExample(vowel, modes[0]));
        return box;
    }

    /** 고른 입력 방식의 예시: "ㄱ↓ 또는 ㄱㄱ → ㄲ" (설정 화면의 설명과 같은 표기). */
    private static String inputModeExample(boolean vowel, int modes) {
        String from = vowel ? "ㅓ" : "ㄱ", to = vowel ? "ㅕ" : "ㄲ";
        String[] forms = {from + "↓", from + from, from + "…"};
        int[] g = gestures(modes);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < g.length; i++) {
            if (i > 0) b.append(i == g.length - 1 ? L.t(" 또는 ", " or ") : ", ");
            b.append(forms[g[i]]);
        }
        return b.append(" → ").append(to).toString();
    }

    // ---------------------------------------------------------------- 4·5. 입력해 보기

    private View buildSwipe() {
        int modes = prefs.consonantInputModes();
        int[] g = gestures(modes);
        String[] row = {"ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ"};
        String[][] titles = {
                {"밀어서 된소리 입력", "Swipe for double consonants"},
                {"두 번 눌러 된소리 입력", "Double-tap for double consonants"},
                {"길게 눌러 된소리 입력", "Long-press for double consonants"}};
        String title = g.length == 1 ? L.t(titles[g[0]][0], titles[g[0]][1]) : L.t("된소리 입력", "Type double consonants");
        String when = verbsKo(modes, true, true);
        swipePractice = new Practice(title,
                L.t("자음 키를 " + verbsKo(modes, false, true) + " 된소리를 입력하세요",
                        capitalize(verbsEn(modes, true)) + " a consonant key to type its double consonant"),
                "빨간색 꼬까옷",
                L.t(g.length == 1 ? "ㅂ을 " + when + " ㅃ, ㄱ을 " + when + " ㄲ" : "ㅂ을 " + when + " ㅃ, ㄱ은 ㄲ",
                        capitalize(verbsEn(modes, true)) + " ㅂ for ㅃ, and ㄱ for ㄲ"),
                PAGE_SWIPE,
                new OnboardingArt.Step(row, 0, "ㅃ", g[0]),
                new OnboardingArt.Step(row, 3, "ㄲ", g[1 % g.length]));
        return swipePractice.view;
    }

    private View buildVowel() {
        int modes = prefs.vowelInputModes();
        int[] g = gestures(modes);
        vowelPractice = new Practice(L.t("ㅣ계 이중모음 입력", "Type Y-vowels"),
                L.t("모음 키를 " + verbsKo(modes, false, false) + " ㅣ계 이중모음을 입력하세요",
                        capitalize(verbsEn(modes, false)) + " a vowel key to type its Y-vowel"),
                "여유 있는 요즘",
                L.t("ㅓ를 " + verbsKo(modes, true, false) + " ㅕ, ㅜ는 ㅠ, ㅗ는 ㅛ",
                        capitalize(verbsEn(modes, false)) + " ㅓ for ㅕ; ㅜ gives ㅠ, ㅗ gives ㅛ"),
                PAGE_VOWEL,
                new OnboardingArt.Step(new String[]{"ㅎ", "ㅓ", "ㅏ", "ㅣ"}, 1, "ㅕ", g[0]),
                new OnboardingArt.Step(new String[]{"ㅊ", "ㅍ", "ㅜ", "ㅡ"}, 2, "ㅠ", g[1 % g.length]),
                new OnboardingArt.Step(new String[]{"ㅅ", "ㅗ", "ㅐ", "ㅔ"}, 1, "ㅛ", g[2 % g.length]));
        return vowelPractice.view;
    }

    /** 고른 입력 방식(Prefs.INPUT_* 비트)을 시연 동작으로 (아래로 밀기 → 두 번 누르기 → 길게 누르기 차례). */
    private static int[] gestures(int modes) {
        int[] all = {OnboardingArt.GESTURE_SWIPE, OnboardingArt.GESTURE_TAP, OnboardingArt.GESTURE_LONG};
        List<Integer> g = new ArrayList<>();
        for (int i = 0; i < all.length; i++) if ((modes & SettingsActivity.INPUT_MODE_BITS[i]) != 0) g.add(all[i]);
        if (g.isEmpty()) g.add(OnboardingArt.GESTURE_SWIPE);
        int[] a = new int[g.size()];
        for (int i = 0; i < a.length; i++) a[i] = g.get(i);
        return a;
    }

    /** 고른 동작을 '-거나'로 잇는다: "아래로 밀거나 두 번 눌러" (when이면 "… 두 번 누르면"). */
    private static String verbsKo(int modes, boolean when, boolean quick) {
        // 자음 두 번 누르기는 두 번째 누르기가 '쌍자음 인식 시간'(기본 0.3초) 안에 들어와야 한다: 천천히 누르면 ㄱㄱ로 남는다.
        // 모음 두 번 누르기는 시간 제한이 없다.
        String tap = quick ? "빠르게 두 번 " : "두 번 ";
        String[] middle = {"아래로 밀거나", tap + "누르거나", "길게 누르거나"};
        String[] last = when ? new String[]{"아래로 밀면", tap + "누르면", "길게 누르면"}
                : new String[]{"아래로 밀어", tap + "눌러", "길게 눌러"};
        int[] g = gestures(modes);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < g.length; i++) {
            if (i > 0) b.append(' ');
            b.append(i == g.length - 1 ? last[g[i]] : middle[g[i]]);
        }
        return b.toString();
    }

    /** 고른 동작을 영어로 잇는다: "swipe down, double-tap or long-press". */
    private static String verbsEn(int modes, boolean quick) {
        String[] names = {"swipe down", quick ? "quickly double-tap" : "double-tap", "long-press"};
        int[] g = gestures(modes);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < g.length; i++) {
            if (i > 0) b.append(i == g.length - 1 ? " or " : ", ");
            b.append(names[g[i]]);
        }
        return b.toString();
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** 쌍자음·이중모음 입력 방식을 한 값으로 (연습 화면을 다시 만들어야 하는지 알아보는 데 쓴다). */
    private int inputModesKey() {
        return prefs.consonantInputModes() | prefs.vowelInputModes() << 4;
    }

    /** 한글 자판 화면에서 입력 방식을 바꿨으면 연습 두 화면을 그 방식으로 다시 만든다. */
    private void refreshPractices() {
        int key = inputModesKey();
        if (key == practiceModes) return;
        practiceModes = key;
        // 아직 만들지 않은 화면은 처음 보일 때 지금 입력 방식으로 만든다.
        if (pageViews[PAGE_SWIPE] != null) replacePage(PAGE_SWIPE, buildSwipe());
        if (pageViews[PAGE_VOWEL] != null) replacePage(PAGE_VOWEL, buildVowel());
    }

    private void replacePage(int p, View v) {
        int at = pages.indexOfChild(pageViews[p]);
        pages.removeViewAt(at);
        v.setVisibility(View.GONE);
        pages.addView(v, at, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        pageViews[p] = v;
    }

    /** 따라 입력해 보는 화면: 시연 그림, 따라 칠 글, 입력창. 다 맞게 치면 '다음으로'가 나타난다. */
    private final class Practice {
        final View view;
        final String target;
        final OnboardingArt.KeyDemo demo;
        final EditText input;
        final TextView targetView;
        final View done, next, skip;
        boolean ok;

        Practice(String title, String note, String target, String tip, int pageId, OnboardingArt.Step... steps) {
            this.target = target;
            LinearLayout root = column();
            root.addView(pageTitle(title));
            root.addView(pageNote(note));

            demo = new OnboardingArt.KeyDemo(OnboardingActivity.this, new int[]{keys.background, keys.key,
                    keys.keyPressed, keys.text, colors.hint, colors.accent, colors.onAccent}, steps);
            LinearLayout.LayoutParams dlp = matchWrap();
            dlp.topMargin = Ui.dp(OnboardingActivity.this, 12);
            root.addView(demo, dlp);

            Context c = OnboardingActivity.this;
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setBackground(Ui.round(colors.card, Ui.dp(c, 28)));
            if (NeuUi.on) NeuUi.card(card, Ui.dp(c, 28));   // Neumorphism: 솟아오른 카드
            int p = Ui.dp(c, 20);
            card.setPadding(p, Ui.dp(c, 20), p, p);

            card.addView(text(L.t("따라 입력해 보세요", "Try typing this"), 13, colors.hint, false), wrap());
            targetView = text(target, 30, colors.text, true);
            targetView.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams plp = wrap();
            plp.topMargin = Ui.dp(c, 4);
            card.addView(targetView, plp);
            TextView tipView = text(tip, 13, colors.hint, false);
            tipView.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlp = wrap();
            tlp.topMargin = Ui.dp(c, 4);
            card.addView(tipView, tlp);

            input = new EditText(c);
            input.setHint(L.t("여기에 입력해 보세요", "Type here"));
            input.setTextColor(colors.text);
            input.setHintTextColor(colors.hint);
            input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            input.setGravity(Gravity.CENTER);
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            input.setBackground(Ui.round(colors.bg, Ui.dp(c, 16)));
            if (NeuUi.on) NeuUi.sunken(input, Ui.dp(c, 16));   // Neumorphism: 안으로 들어간 입력란
            input.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14));
            tintCursor(input);
            if (com.alternative_studios.newswipe.ui.Nothing.on) com.alternative_studios.newswipe.ui.Nothing.textField(input);
            input.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override public void afterTextChanged(Editable s) {
                    update(s.toString());
                }
            });
            LinearLayout.LayoutParams ilp = matchWrap();
            ilp.topMargin = Ui.dp(c, 16);
            card.addView(input, ilp);

            TextView doneView = text(L.t("잘하셨어요!", "Well done!"), 15, colors.accent, true);
            doneView.setGravity(Gravity.CENTER);
            doneView.setVisibility(View.GONE);
            LinearLayout.LayoutParams olp = matchWrap();
            olp.topMargin = Ui.dp(c, 12);
            card.addView(doneView, olp);
            done = doneView;

            LinearLayout.LayoutParams clp = matchWrap();
            clp.topMargin = Ui.dp(c, 12);
            root.addView(card, clp);
            root.addView(new View(c), new LinearLayout.LayoutParams(1, 0, 1f));

            // 아래쪽: 다 입력하면 '다음으로'가, 그전에는 '건너뛰기'가 보인다.
            FrameLayout bottom = new FrameLayout(c);
            TextView skipView = text(L.t("건너뛰기", "Skip"), 15, colors.hint, false);
            skipView.setGravity(Gravity.CENTER);
            int sp = Ui.dp(c, 16);
            skipView.setPadding(sp * 2, sp, sp * 2, sp);
            skipView.setBackground(Ui.ripple((colors.hint & 0x00FFFFFF) | 0x33000000, null, Ui.dp(c, 24)));
            skipView.setClickable(true);
            skipView.setFocusable(true);
            skipView.setOnClickListener(v -> goTo(nextPage(pageId)));
            bottom.addView(skipView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            skip = skipView;
            ExpressiveButton nextView = new ExpressiveButton(c, L.t("다음으로", "Next"), colors.accent, colors.onAccent);
            nextView.setOnClickListener(v -> goTo(nextPage(pageId)));
            nextView.setVisibility(View.INVISIBLE);
            bottom.addView(nextView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            next = nextView;
            root.addView(bottom, bottomButton());
            view = wrapScroll(root);
        }

        /** 맞게 입력한 앞부분을 강조색으로 칠하고, 다 맞으면 칭찬과 '다음으로' 버튼을 띄운다. */
        void update(String typed) {
            String t = typed.trim();
            int n = 0;
            while (n < Math.min(t.length(), target.length()) && t.charAt(n) == target.charAt(n)) n++;
            SpannableString s = new SpannableString(target);
            if (n > 0) s.setSpan(new ForegroundColorSpan(colors.accent), 0, n, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            targetView.setText(s);

            boolean match = t.equals(target);
            if (match == ok) return;
            ok = match;
            Ui.setVisibleAnimated(done, match);
            if (match) {
                next.performHapticFeedback(Build.VERSION.SDK_INT >= 30
                        ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.KEYBOARD_TAP);
                skip.setVisibility(View.INVISIBLE);
                popIn(next, true, 0);
                // 키보드가 올라와 있으면 '다음으로'가 가려질 수 있으니, 칭찬 글이 펼쳐진 뒤 맨 아래까지 올린다.
                ScrollView scroll = (ScrollView) view;
                scroll.postDelayed(() -> scroll.smoothScrollTo(0, scroll.getChildAt(0).getHeight()), 250);
                // 따라 칠 글이 한 번 통통 튄다.
                if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                    targetView.setScaleX(1.12f);
                    targetView.setScaleY(1.12f);
                    targetView.animate().scaleX(1f).scaleY(1f).setDuration(500).setStartDelay(0)
                            .setInterpolator(Spring.BOUNCY).start();
                }
            } else {
                next.animate().cancel();
                next.setVisibility(View.INVISIBLE);
                skip.setVisibility(View.VISIBLE);
            }
        }

        void focus() {
            if (isFinishing() || isDestroyed() || pageViews[page] != view) return;
            input.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void tintCursor(EditText e) {
        e.setHighlightColor((colors.accent & 0x00FFFFFF) | 0x55000000);
        if (Build.VERSION.SDK_INT >= 29) {
            android.graphics.drawable.Drawable cursor = e.getTextCursorDrawable();
            if (cursor != null) {
                cursor = cursor.mutate();
                cursor.setTint(colors.accent);
                e.setTextCursorDrawable(cursor);
            }
        }
    }

    // ---------------------------------------------------------------- 6. 테마

    /**
     * 키보드 테마를 추천 스타일에서 고른다 (화면 모드·디자인 모드는 고르지 않는다). 맨 앞의 '기본'은 지금 모드의 키보드 모양
     * 그대로이고 처음에는 이것이 골라져 있다. 추천 스타일을 고르면 그 이름으로 내 테마 보관함에 더해 바로 적용하고, 다른 스타일을
     * 다시 고르면 더한 항목을 그 스타일로 고친다 (보관함에 고른 것 하나만 남는다). '기본'으로 돌아가면 더한 항목을 지운다.
     * 목록이 길어 '다음으로'는 스크롤 밖 아래에 둔다.
     */
    private View buildTheme() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout content = column();
        content.setPadding(content.getPaddingLeft(), content.getPaddingTop(), content.getPaddingRight(), Ui.dp(this, 16));
        content.setClipChildren(false);
        content.setClipToPadding(false);
        content.addView(pageTitle(L.t("키보드 테마", "Keyboard theme")));
        content.addView(pageNote(L.t("마음에 드는 스타일을 골라 보세요. 나중에 설정 › 테마에서 바꾸거나 직접 꾸밀 수 있습니다.",
                "Pick a style you like. You can change it or design your own later in Settings › Theme.")));

        ThemeLibrary lib = new ThemeLibrary(prefs.raw());
        ThemeLibrary.Entry added = themeEntryId == null ? null : lib.get(themeEntryId);
        if (added == null) themeEntryId = null;
        List<CustomTheme.Starter> starters = CustomTheme.starters();
        themeChoice = 0;
        if (added != null) {
            for (int i = 0; i < starters.size(); i++) if (starters.get(i).theme.equals(added.theme)) themeChoice = i + 1;
        }
        themeCards.clear();
        // 기본: 지금 모드(기본·Neumorphism·Metro·Nothing)의 키보드 모양. 내 테마를 적용해도 바뀌지 않게 모드의 색으로 만든다.
        boolean neu = prefs.neumorphism() && !colors.metro && !colors.nothing;
        CustomTheme base = KeyboardTheme.preview(colors.dark, colors.keyAccent, colors.keyOnAccent, neu, colors.metro, colors.nothing)
                .toCustom(prefs.keyRadiusDp(), prefs.keyShadow() ? prefs.keyShadowStrength() : 0);
        themeCards.add(new ThemeCard(0, L.t("기본", "Default"), base, true));
        for (int i = 0; i < starters.size(); i++) {
            CustomTheme.Starter st = starters.get(i);
            // 추천 스타일의 '기본'은 앞의 '기본' 카드와 겹친다: 여기서는 지금 모드·다크 모드를 따르는 앞의 카드만 둔다.
            if (st.theme.equals(CustomTheme.DEFAULT)) continue;
            themeCards.add(new ThemeCard(i + 1, L.t(st.ko, st.en), st.theme, false));
        }
        LinearLayout row = null;
        for (int i = 0; i < themeCards.size(); i++) {
            if (i % 3 == 0) {   // 세 칸씩
                row = new LinearLayout(this);
                row.setClipChildren(false);
                LinearLayout.LayoutParams rlp = matchWrap();
                rlp.topMargin = Ui.dp(this, i == 0 ? 20 : 4);
                rlp.leftMargin = rlp.rightMargin = -Ui.dp(this, 4);   // 카드 안 여백만큼 넓혀 그림의 가장자리를 글자와 맞춘다
                content.addView(row, rlp);
            }
            row.addView(themeCards.get(i).view, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        for (int i = themeCards.size() % 3; i > 0 && i < 3; i++) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        ScrollView scroll = wrapScroll(content);
        scroll.setVerticalFadingEdgeEnabled(true);   // 아래에 더 있다는 것을 흐려지는 끝으로 알린다
        scroll.setFadingEdgeLength(Ui.dp(this, 32));
        outer.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        ExpressiveButton next = new ExpressiveButton(this, L.t("다음으로", "Next"), colors.accent, colors.onAccent);
        next.setOnClickListener(v -> goTo(nextPage(PAGE_THEME)));
        LinearLayout.LayoutParams blp = bottomButton();
        blp.topMargin = Ui.dp(this, 8);
        blp.bottomMargin = Ui.dp(this, 32);
        outer.addView(next, blp);
        return outer;
    }

    /** 테마 카드: 작은 키보드 그림과 이름. 고른 카드는 그림 둘레에 강조색 테두리와 ✓, 옅은 강조색 면. */
    private final class ThemeCard {
        final int index;
        final CustomTheme theme;
        final LinearLayout view;
        final ThemeArt art;
        final TextView name;

        ThemeCard(int index, String label, CustomTheme theme, boolean base) {
            this.index = index;
            this.theme = theme;
            Context c = OnboardingActivity.this;
            view = new LinearLayout(c);
            view.setOrientation(LinearLayout.VERTICAL);
            int pad = Ui.dp(c, 4);
            view.setPadding(pad, pad, pad, Ui.dp(c, 6));
            art = new ThemeArt(c);
            if (base) art.setDark(false);   // 기본의 색은 이미 지금 모드의 색이다 (다크 모드 색을 따로 만들지 않는다)
            view.addView(art, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 68)));
            name = text(label, 13, colors.text, false);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nlp = matchWrap();
            nlp.topMargin = Ui.dp(c, 6);
            view.addView(name, nlp);
            view.setClickable(true);
            view.setFocusable(true);
            view.setContentDescription(label);
            view.setOnClickListener(v -> chooseTheme(index));
            Metro.tilt(view);
            show(index == themeChoice);
        }

        void show(boolean selected) {
            art.set(theme, "", selected, colors.accent);   // 그림이 작아 글자는 그리지 않는다 (테마 편집 화면의 추천 스타일과 같다)
            name.setTextColor(selected ? colors.accent : colors.text);
            name.setTypeface(selected && !Metro.on ? Ui.bold(OnboardingActivity.this) : android.graphics.Typeface.DEFAULT);
            float r = Ui.dp(OnboardingActivity.this, 16);
            view.setBackground(Ui.ripple(Ui.tint(colors.text), selected && !Metro.on ? Ui.round(Ui.tint(colors.accent), r) : null, r));
            view.setSelected(selected);
        }
    }

    /** 테마 카드를 골랐을 때: 0은 기본(내 테마를 끈다), 그 밖에는 추천 스타일을 내 테마로 적용한다. */
    private void chooseTheme(int index) {
        if (index == themeChoice) return;
        ThemeLibrary lib = new ThemeLibrary(prefs.raw());
        if (index == 0) {
            if (themeEntryId != null) lib.remove(themeEntryId);   // 쓰고 있던 항목이라 내 테마도 꺼진다
            themeEntryId = null;
        } else {
            CustomTheme.Starter st = CustomTheme.starters().get(index - 1);
            String name = L.t(st.ko, st.en);
            ThemeLibrary.Entry e = null;
            if (themeEntryId != null && lib.update(themeEntryId, name, st.theme)) e = lib.get(themeEntryId);
            if (e == null) {
                e = lib.add(name, st.theme);
                if (e == null) {
                    MyThemesSection.warnFull(this);
                    return;
                }
                themeEntryId = e.id;
            }
            lib.apply(e);
        }
        themeChoice = index;
        View v = null;
        for (ThemeCard card : themeCards) {
            card.show(card.index == index);
            if (card.index == index) v = card.view;
        }
        if (v == null) return;
        if (v.isHapticFeedbackEnabled()) {
            v.performHapticFeedback(Build.VERSION.SDK_INT >= 30 ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.KEYBOARD_TAP);
        }
        // 고른 카드가 살짝 통통 튄다.
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            v.setScaleX(0.94f);
            v.setScaleY(0.94f);
            v.animate().scaleX(1f).scaleY(1f).setDuration(450).setStartDelay(0).setInterpolator(Spring.BOUNCY).start();
        }
    }

    // ---------------------------------------------------------------- 7. 인터넷 연결 권한

    /**
     * 인터넷 연결 권한 (인터넷 권한이 있는 판에만, 설정 › 정보의 '인터넷 연결 권한'과 같은 값). 인터넷을 쓰는 기능을 보여 주고
     * 스위치로 켜고 끈다. 처음에는 켜져 있고, 끄면 기능 목록이 흐려진다.
     */
    private View buildInternet() {
        LinearLayout root = column();
        root.addView(pageTitle(L.t("인터넷 연결", "Internet access")));
        root.addView(pageNote(L.t("NewSwipe는 아래 기능을 쓸 때만 인터넷에 연결합니다. 입력한 글은 번역이나 이미지 검색을 할 때만 전송됩니다.",
                "NewSwipe connects to the internet only for the features below. What you type is sent only when you use translation or image search yourself.")));

        LinearLayout features = new LinearLayout(this);
        features.setOrientation(LinearLayout.VERTICAL);
        features.setBackground(Ui.round(colors.card, Ui.dp(this, 24)));
        if (NeuUi.on) NeuUi.card(features, Ui.dp(this, 24));
        features.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        features.addView(featureRow(Icons.TRANSLATE, L.t("번역", "Translation"),
                L.t("키보드에서 바로 번역 (Microsoft Translator·DeepL)", "Translate right in the keyboard (Microsoft Translator, DeepL)")));
        features.addView(featureRow(Icons.IMAGE_SEARCH, L.t("이미지 검색", "Image search"),
                L.t("DuckDuckGo에서 이미지를 찾아 붙여 넣기", "Find images on DuckDuckGo and paste them")));
        features.addView(featureRow(Icons.IMPORT, L.t("내려받기", "Downloads"),
                L.t("사전·언어 팩, 테마 갤러리 등", "Dictionary and language packs, theme gallery and more")));
        features.addView(featureRow(Icons.REFRESH, L.t("업데이트", "Updates"),
                L.t("새 버전과 변경 사항 확인", "Check for new versions and what's changed")));
        LinearLayout.LayoutParams flp = matchWrap();
        flp.topMargin = Ui.dp(this, 24);
        root.addView(features, flp);
        internetFeatures = features;

        SwitchCard allow = new SwitchCard(L.t("인터넷 연결 허용", "Allow internet access"),
                L.t("끄면 인터넷을 전혀 쓰지 않습니다", "When off, no internet access is used at all"), prefs.internet(), on -> {
                    prefs.raw().edit().putBoolean(Prefs.INTERNET, on).apply();
                    internetFeatures.animate().alpha(on ? 1f : 0.38f).setDuration(150).setStartDelay(0).start();
                });
        features.setAlpha(prefs.internet() ? 1f : 0.38f);
        LinearLayout.LayoutParams alp = matchWrap();
        alp.topMargin = Ui.dp(this, 12);
        root.addView(allow.view, alp);

        TextView later = text(L.t("나중에 설정 › 정보 › 인터넷 연결 권한에서 바꿀 수 있습니다.",
                "You can change this later in Settings › About › Internet access."), 13, colors.hint, false);
        LinearLayout.LayoutParams llp = matchWrap();
        llp.topMargin = Ui.dp(this, 12);
        llp.leftMargin = Ui.dp(this, 4);
        root.addView(later, llp);

        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        ExpressiveButton next = new ExpressiveButton(this, L.t("다음으로", "Next"), colors.accent, colors.onAccent);
        next.setOnClickListener(v -> goTo(nextPage(PAGE_INTERNET)));
        root.addView(next, bottomButton());
        return wrapScroll(root);
    }

    /** 인터넷을 쓰는 기능 한 줄: 강조색 아이콘, 이름과 설명. */
    private View featureRow(int icon, String name, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        View iconView = iconView(icon, colors.accent, 22);
        row.addView(iconView, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(name, 16, colors.text, true));
        LinearLayout.LayoutParams dlp = wrap();
        dlp.topMargin = Ui.dp(this, 1);
        texts.addView(text(desc, 13, colors.hint, false), dlp);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 16);
        row.addView(texts, tlp);
        return row;
    }

    // ---------------------------------------------------------------- 8. 축하

    private View buildFinish() {
        FrameLayout frame = new FrameLayout(this);
        LinearLayout root = column();
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        finishBadge = new OnboardingArt.ShapeBadge(this, colors.accent, 12, 0.06f);
        finishBadge.setCheck(colors.onAccent);
        int size = Ui.dp(this, 168);
        root.addView(finishBadge, new LinearLayout.LayoutParams(size, size));

        TextView title = text(L.t("축하합니다!\nNewSwipe의 기본기를\n모두 익히셨습니다.", "Congratulations!\nYou've learned\nthe NewSwipe basics."), 30, colors.text, true);
        title.setGravity(Gravity.CENTER);
        title.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams tlp = wrap();
        tlp.topMargin = Ui.dp(this, 36);
        root.addView(title, tlp);
        finishTitle = title;

        TextView sub = text(L.t("설정에서 모양과 동작을 원하는 대로 바꿀 수 있습니다.", "You can change how it looks and works in Settings."), 15, colors.hint, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = wrap();
        slp.topMargin = Ui.dp(this, 12);
        root.addView(sub, slp);
        finishSub = sub;

        root.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));

        ExpressiveButton settings = new ExpressiveButton(this, L.t("설정하기", "Go to settings"), colors.accent, colors.onAccent);
        settings.setOnClickListener(v -> finishOnboarding());
        root.addView(settings, bottomButton());
        finishButton = settings;

        frame.addView(wrapScroll(root), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        confetti = new OnboardingArt.Confetti(this, colors.accent);
        frame.addView(confetti, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return frame;
    }

    /** 배지가 돌며 튀어나오고, 체크가 그려지고, 색종이가 터진다. 글자와 버튼은 차례로 떠오른다. */
    private void celebrate() {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) {
            finishBadge.setCheckProgress(1f);
            return;
        }
        finishBadge.animate().cancel();
        finishBadge.setScaleX(0f);
        finishBadge.setScaleY(0f);
        finishBadge.setRotation(-120f);
        finishBadge.setCheckProgress(0f);
        finishBadge.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(900).setStartDelay(150)
                .setInterpolator(Spring.BOUNCY).start();
        android.animation.ValueAnimator check = android.animation.ValueAnimator.ofFloat(0f, 1f);
        check.setDuration(420);
        check.setStartDelay(520);
        check.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
        check.addUpdateListener(a -> finishBadge.setCheckProgress((float) a.getAnimatedValue()));
        check.start();
        int i = 0;
        for (View v : new View[]{finishTitle, finishSub, finishButton}) {
            v.animate().cancel();
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(this, 24));
            v.animate().alpha(1f).translationY(0f).setDuration(600).setStartDelay(420 + 100L * i++)
                    .setInterpolator(Spring.SOFT).start();
        }
        confetti.postDelayed(() -> {
            if (page != PAGE_FINISH) return;
            int[] at = new int[2], base = new int[2];
            finishBadge.getLocationInWindow(at);
            confetti.getLocationInWindow(base);
            confetti.burst(at[0] - base[0] + finishBadge.getWidth() / 2f,
                    at[1] - base[1] + finishBadge.getHeight() / 2f);
            confetti.performHapticFeedback(Build.VERSION.SDK_INT >= 30
                    ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.KEYBOARD_TAP);
        }, 600);
    }

    @SuppressWarnings("deprecation")   // overridePendingTransition: 설정 화면으로 넘어가는 전환 효과 (Android 14 이상에서도 동작한다)
    private void finishOnboarding() {
        hideKeyboard();
        prefs.raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).apply();
        startActivity(new Intent(this, SettingsActivity.class));
        finish();
        overridePendingTransition(R.anim.onboarding_enter, R.anim.onboarding_exit);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        View focus = getCurrentFocus();
        if (imm != null && focus != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    // ---------------------------------------------------------------- 화면 넘기기

    /**
     * Material 3 Expressive의 '가로 축 공유' 전환: 나가는 화면은 진행 방향 반대로 조금 밀리며 빠르게 사라지고,
     * 들어오는 화면은 진행 방향에서 공간 스프링으로 미끄러져 들어오며 나타난다. 뒤로 가면 방향이 반대다.
     */
    private void goTo(int to) {
        if (to == page) return;
        View out = pageViews[page], in = ensurePage(to);
        float dir = to > page ? 1f : -1f;
        float shift = Ui.dp(this, 48) * dir;
        boolean keepKeyboard = practice(to) != null && practice(page) != null;
        if (!keepKeyboard) hideKeyboard();
        page = to;

        boolean motion = android.animation.ValueAnimator.areAnimatorsEnabled();
        out.animate().cancel();
        if (motion) {
            out.animate().translationX(-shift).alpha(0f).setDuration(100).setStartDelay(0)
                    .setInterpolator(new PathInterpolator(0.3f, 0f, 1f, 1f))
                    .withEndAction(() -> {
                        out.setVisibility(View.GONE);
                        out.setTranslationX(0f);
                        out.setAlpha(1f);
                    }).start();
        } else {
            out.setVisibility(View.GONE);
        }
        in.animate().cancel();
        in.setVisibility(View.VISIBLE);
        if (motion) {
            in.setTranslationX(shift);
            in.setAlpha(0f);
            in.animate().translationX(0f).alpha(1f).setDuration(320).setStartDelay(30)
                    .setInterpolator(Spring.SOFT).start();
        } else {
            in.setTranslationX(0f);
            in.setAlpha(1f);
        }

        boolean step = isStep(to);
        dots.animate().cancel();
        dots.animate().alpha(step ? 1f : 0f).setDuration(150).setStartDelay(0).start();
        if (step) dots.setPosition(stepIndex(to), dots.getAlpha() > 0f && motion);
        onPageShown(true);
    }

    private Practice practice(int p) {
        return p == PAGE_SWIPE ? swipePractice : p == PAGE_VOWEL ? vowelPractice : null;
    }

    private void onPageShown(boolean first) {
        if (page == PAGE_SETUP) updateSetup(false);
        switch (page) {
            case PAGE_WELCOME:
                if (first && !welcomePlayed) animateWelcome();
                welcomePlayed = true;
                break;
            case PAGE_SETUP:
                // 한글 자판 화면에서 배열·입력 방식을 바꾸고 돌아왔으면 다시 그린다.
                String key = prefs.koreanLayoutId() + "/" + inputModesKey();
                if (miniKeyboardKey != null && !key.equals(miniKeyboardKey)) miniKeyboard.setDisplay(sample, keys);
                miniKeyboardKey = key;
                if (first) miniKeyboard.playIntro();
                break;
            case PAGE_SWIPE:
            case PAGE_VOWEL:
                Practice p = practice(page);
                p.demo.restart();
                pages.postDelayed(p::focus, first ? 200 : 0);
                break;
            case PAGE_FINISH:
                if (first) celebrate();
                else finishBadge.setCheckProgress(1f);
                break;
            default:
                break;
        }
        updateBackCallback();
    }

    private void updateBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return;
        android.window.OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (page > PAGE_WELCOME && backCallback == null) {
            android.window.OnBackInvokedCallback cb = () -> goTo(previousPage(page));
            d.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
            backCallback = cb;
        } else if (page == PAGE_WELCOME && backCallback != null) {
            d.unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback) backCallback);
            backCallback = null;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    @android.annotation.SuppressLint("GestureBackNavigation") // Legacy fallback. API 33+ uses platform callbacks.
    public void onBackPressed() {   // Android 12 이하
        if (page > PAGE_WELCOME) goTo(previousPage(page));
        else super.onBackPressed();
    }

    // ---------------------------------------------------------------- 화면 조각

    /** 나타날 때 스프링으로 커지며 보인다. */
    private static void popIn(View v, boolean animate, long delay) {
        v.animate().cancel();
        v.setVisibility(View.VISIBLE);
        if (!animate || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            v.setAlpha(1f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            return;
        }
        v.setAlpha(0f);
        v.setScaleX(0.7f);
        v.setScaleY(0.7f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(600).setStartDelay(delay)
                .setInterpolator(Spring.BOUNCY).start();
    }

    private LinearLayout column() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 24);
        root.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 32));
        return root;
    }

    /** 작은 화면이나 키보드가 올라왔을 때도 다 볼 수 있게 스크롤로 감싼다. 내용이 짧으면 화면을 꽉 채운다 (빈 칸이 늘어난다). */
    private ScrollView wrapScroll(View content) {
        ScrollView scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);   // Metro: WP8처럼 끄는 동안만 보이는 가는 표시
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    /** 아이콘이 붙은 글자 버튼 (Material 3 텍스트 버튼). */
    private View textButton(String label, int icon, View.OnClickListener l) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        int h = Ui.dp(this, 16);
        b.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), h, Ui.dp(this, 10));
        b.setMinimumHeight(Ui.dp(this, 48));
        b.setBackground(Ui.ripple((colors.accent & 0x00FFFFFF) | 0x33000000, null, Ui.dp(this, 24)));
        b.addView(iconView(icon, colors.accent, 18), new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20)));
        TextView t = text(label, 15, colors.accent, true);
        LinearLayout.LayoutParams tlp = wrap();
        tlp.leftMargin = Ui.dp(this, 8);
        b.addView(t, tlp);
        b.setClickable(true);
        b.setFocusable(true);
        b.setContentDescription(label);
        b.setOnClickListener(l);
        return b;
    }

    /** 아이콘 하나를 가운데에 그리는 뷰 (크기는 담는 쪽의 LayoutParams로 정한다). */
    private View iconView(int icon, int color, int sizeDp) {
        View v = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas c) {
                p.setColor(color);
                Icons.draw(c, icon, getWidth() / 2f, getHeight() / 2f, Ui.dp(getContext(), sizeDp), p);
            }
        };
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    private TextView pageTitle(String s) {
        TextView t = text(s, 30, colors.text, true);
        t.setLayoutParams(matchWrap());
        return t;
    }

    private TextView pageNote(String s) {
        TextView t = text(s, 16, colors.hint, false);
        t.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams lp = matchWrap();
        lp.topMargin = Ui.dp(this, 10);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Ui.bold(t.getContext()));
        return t;
    }

    /** 화면 아래 가운데의 버튼 자리. */
    private LinearLayout.LayoutParams bottomButton() {
        LinearLayout.LayoutParams lp = wrap();
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = Ui.dp(this, 16);
        return lp;
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /**
     * 단계를 마치면 버튼 오른쪽에 나타나는 체크 알약 (버튼과 같은 높이의 세로로 긴 알약, 강조색 면에 체크).
     * 나타날 때 폭이 0에서 스프링으로 자라나며 옆 버튼을 밀어 줄이고, 체크는 조금 늦게 커진다.
     */
    private static final class CheckMark extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final android.graphics.RectF rect = new android.graphics.RectF();
        private final int pillWidth, gap;
        private boolean shown;
        private float progress;   // 0 = 숨김, 1 = 다 나옴 (스프링으로 1을 조금 넘을 수 있다)
        private android.animation.ValueAnimator anim;

        CheckMark(Context c, int accent, int onAccent) {
            super(c);
            fill.setColor(accent);
            stroke.setColor(onAccent);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setStrokeWidth(Ui.dp(c, 3));
            pillWidth = Ui.dp(c, 56);
            gap = Ui.dp(c, 8);
            setContentDescription(L.t("완료", "Done"));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setShown(boolean show, boolean animate) {
            if (show == shown) return;
            shown = show;
            setImportantForAccessibility(show ? IMPORTANT_FOR_ACCESSIBILITY_YES : IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (anim != null) anim.cancel();
            float to = show ? 1f : 0f;
            if (!animate || !android.animation.ValueAnimator.areAnimatorsEnabled()) {
                setProgress(to);
                return;
            }
            anim = android.animation.ValueAnimator.ofFloat(progress, to);
            anim.setDuration(show ? 380 : 150);
            anim.setInterpolator(show ? Spring.BOUNCY : new PathInterpolator(0.3f, 0f, 0.8f, 0.15f));
            anim.addUpdateListener(a -> setProgress((float) a.getAnimatedValue()));
            anim.start();
            if (show) performHapticFeedback(Build.VERSION.SDK_INT >= 30
                    ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.KEYBOARD_TAP);
        }

        /** 알약 폭과 버튼과의 간격을 progress에 맞춘다. 줄의 버튼은 남은 폭을 채우므로 같이 줄었다 늘어난다. */
        private void setProgress(float p) {
            progress = p;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) getLayoutParams();
            float k = Math.max(0f, p);
            if (lp != null) {
                lp.width = Math.round(pillWidth * k);
                lp.leftMargin = Math.round(gap * Math.min(1f, k));
                setLayoutParams(lp);
            }
            invalidate();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (anim != null) anim.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0f) return;
            rect.set(0, 0, w, h);
            float r = Math.min(w, h) / 2f;
            canvas.drawRoundRect(rect, r, r, fill);
            // 체크는 알약이 반쯤 자란 뒤에 가운데에서 커진다.
            float c = Math.max(0f, Math.min(1.1f, (progress - 0.45f) / 0.55f));
            if (c <= 0f) return;
            float s = Ui.dp(getContext(), 26) * c;
            canvas.save();
            canvas.translate(w / 2f, h / 2f);
            path.rewind();
            path.moveTo(-s * 0.42f, s * 0.02f);
            path.lineTo(-s * 0.13f, s * 0.3f);
            path.lineTo(s * 0.44f, -s * 0.28f);
            canvas.drawPath(path, stroke);
            canvas.restore();
        }
    }
}
