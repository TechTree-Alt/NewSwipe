package com.alternative_studios.newswipe;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.Uri;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputContentInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.view.inputmethod.SurroundingText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.alternative_studios.newswipe.clipboard.ClipImageProvider;
import com.alternative_studios.newswipe.imagesearch.ImageFiles;
import com.alternative_studios.newswipe.imagesearch.ImagePanel;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;
import com.alternative_studios.newswipe.clipboard.ClipImages;
import com.alternative_studios.newswipe.clipboard.ClipSwap;
import com.alternative_studios.newswipe.clipboard.ClipboardHistory;
import com.alternative_studios.newswipe.clipboard.ClipboardPanel;
import com.alternative_studios.newswipe.edit.TextEditPanel;
import com.alternative_studios.newswipe.cjk.Candidate;
import com.alternative_studios.newswipe.cjk.CjkComposer;
import com.alternative_studios.newswipe.cjk.CjkPack;
import com.alternative_studios.newswipe.cjk.HanjaDictionary;
import com.alternative_studios.newswipe.cjk.HanjaTarget;
import com.alternative_studios.newswipe.emoji.EmojiData;
import com.alternative_studios.newswipe.emoji.EmojiPanel;
import com.alternative_studios.newswipe.emoji.EmojiRepository;
import com.alternative_studios.newswipe.hangul.Dubeolsik;
import com.alternative_studios.newswipe.hangul.HangulComposer;
import com.alternative_studios.newswipe.keyboard.FunctionSwipes;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;
import com.alternative_studios.newswipe.keyboard.ToolbarSwipes;
import com.alternative_studios.newswipe.keyboard.KeyboardSwipes;
import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.Key;
import com.alternative_studios.newswipe.keyboard.KeyboardLayout;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.keyboard.KeyboardView;
import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.ui.CandidateView;
import com.alternative_studios.newswipe.ui.CaretText;
import com.alternative_studios.newswipe.ui.ClipChip;
import com.alternative_studios.newswipe.ui.EditChip;
import com.alternative_studios.newswipe.ui.IconButton;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.Neu;
import com.alternative_studios.newswipe.ui.NeuUi;
import com.alternative_studios.newswipe.ui.SwipeVertical;
import com.alternative_studios.newswipe.ui.SwipeStrip;
import com.alternative_studios.newswipe.suggest.Shortcuts;
import com.alternative_studios.newswipe.suggest.DeleteUndo;
import com.alternative_studios.newswipe.suggest.TextMirror;
import com.alternative_studios.newswipe.suggest.UsageHistory;
import com.alternative_studios.newswipe.suggest.UserDictionary;
import com.alternative_studios.newswipe.suggest.WordSuggester;
import com.alternative_studios.newswipe.translate.TranslateEngines;
import com.alternative_studios.newswipe.translate.TranslateKey;
import com.alternative_studios.newswipe.translate.TranslateLanguages;
import com.alternative_studios.newswipe.translate.TranslateSession;
import com.alternative_studios.newswipe.translate.TranslateTargets;
import com.alternative_studios.newswipe.translate.Translator;
import com.alternative_studios.newswipe.ui.Ui;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** NewSwipe 키보드 서비스. */
public final class NewSwipeIME extends InputMethodService implements KeyboardView.Listener,
        EmojiPanel.Listener, ClipboardPanel.Listener, TextEditPanel.Listener, ClipboardManager.OnPrimaryClipChangedListener {

    private static final int PANEL_KEYBOARD = 0;
    private static final int PANEL_EMOJI = 1;
    private static final int PANEL_CLIPBOARD = 2;
    private static final int PANEL_SEARCH = 3;
    private static final int PANEL_TEXT_EDIT = 4;
    private static final String SENSITIVE_EXTRA = "android.content.extra.IS_SENSITIVE";

    private Prefs prefs;
    private Feedback feedback;
    /** 자동 완성 제안 칩 (Android 11 이상에서만 만든다). */
    private InlineAutofill autofill;
    private final HangulComposer composer = new HangulComposer();
    private ClipboardManager clipboard;
    /** 서식을 지키며 붙여 넣는 동안만 시스템 클립보드를 빌린다. 클립보드를 쓸 수 없으면 null. */
    private ClipSwap clipSwap;
    private ClipboardHistory clipHistory;
    private EmojiRepository emojiRepo;
    /** 파일 읽기·쓰기 같은 뒷일. 키 입력·화면 그리기와 CPU를 다투지 않도록 낮은 우선순위로 돌린다. */
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> new Thread(() -> {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        r.run();
    }, "NewSwipe-io"));
    /**
     * 이모지 검색. 글자를 칠 때마다 결과가 바로 나와야 하므로, 이미지 복사 등으로 길어질 수 있는 io 줄에 세우지 않고
     * 따로 돌린다 (보통 우선순위). 쉬는 동안에는 스레드를 남기지 않는다.
     */
    private final java.util.concurrent.ThreadPoolExecutor searchIo = new java.util.concurrent.ThreadPoolExecutor(
            0, 1, 30, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<>(),
            r -> new Thread(r, "NewSwipe-search"));
    private final Handler main = new Handler(Looper.getMainLooper());

    // 뷰
    private KeyboardTheme theme;
    private LinearLayout root;
    private FrameLayout topSlot;
    private SwipeStrip toolbar;
    private IconButton clipboardButton, emojiButton, settingsButton, hideButton;
    private IconButton voiceButton, undoButton, oneHandButton, floatButton, textEditButton, hanjaButton;
    /**
     * 한 손 모드 배치: body(가로) = [column(도구 막대·검색 결과·자판) | sideStrip(반대편 빈 곳)], 그 아래 liftSpace.
     * 한 손 모드가 꺼져 있으면 column만 꽉 차게 들어가고 sideStrip은 숨긴다. liftSpace는 가로 모드·폴더블 내부 화면의
     * '아래쪽 여백'을 정했을 때만 보인다.
     */
    private LinearLayout body, column, sideStrip;
    private View liftSpace;
    /**
     * 떠 있는 키보드: root = [floatTop | body | liftSpace], body = [floatLeft | column | floatRight] (빈 곳은 모두 투명),
     * column 맨 아래에 손잡이(floatHandle). 키보드 창은 상태 표시줄 아래부터 화면 아래까지 늘 같은 높이이고(root 최소 높이),
     * 세로 자리는 liftSpace 높이로 정하며 floatTop이 남는 위쪽을 채운다. 끄는 동안에는 translation·scale만 바꿔
     * 창 크기도 레이아웃도 바뀌지 않는다. 터치는 column 영역만 받는다 (onComputeInsets).
     */
    private View floatTop, floatLeft, floatRight, floatHandle;
    /** 지금 배치가 떠 있는 키보드인지 (applyOneHand가 마지막으로 놓은 상태). */
    private boolean floatingApplied;
    private final int[] floatLoc = new int[2];
    private IconButton sideSwap, sideExpand;
    /** 마지막으로 적용한 한 손 모드 배치 (상태·폭·띄우는 높이). 바뀌었을 때만 뷰를 다시 놓는다. */
    private String appliedOneHand;
    /** 도구 막대 밀기 배치: 도구 막대와 버튼마다 정한 기능 (설정이 바뀔 때 만든다). */
    private ToolbarSwipes toolbarSwipes = ToolbarSwipes.load(null);
    /** 입력란이 알려 준 마지막 선택 영역 (모르면 -1). 단어 단위 커서 이동이 입력란에 다시 묻지 않도록 기억한다. */
    private int selStart = -1, selEnd = -1;
    private LinearLayout searchBar;
    /** 이모지 검색줄의 뒤로 가기 칩과 검색창 (도구 막대 높이에 맞춰 sizeToolbar()가 크기를 정한다). */
    private IconButton searchBack;
    private LinearLayout searchPill;
    private LinearLayout suggestBar;
    /** 글자를 선택했을 때 뜨는 편집 칩 줄 (도구 막대 안, 추천 단어 줄 자리). */
    private FrameLayout editBar;
    /** 자동 완성 칩 줄 (도구 막대 안, 추천 단어 줄 자리). */
    private View autofillBar;
    private View toolSpacer;
    /** 방금 복사한 내용을 붙여 넣는 칩과 그 자리 (도구 막대 안, 왼쪽·오른쪽 도구 버튼 사이의 빈 공간). */
    private ClipChip.Slot clipChipSlot;
    private ClipChip clipChip;
    /** 도구 막대 버튼 배치 {왼쪽, 오른쪽} (ToolbarButtons ID). 바뀌었을 때만 버튼을 다시 놓는다. */
    private String[][] toolOrder;
    private final TextView[] suggestViews = new TextView[WordSuggester.MAX];
    private CaretText searchText;
    private HorizontalScrollView resultScroll;
    private LinearLayout results;
    /** 이모지 검색 결과 칸. 글자를 칠 때마다 새로 만들지 않고 다시 쓴다 (입력 뷰를 새로 만들 때 비운다). */
    private final java.util.ArrayList<TextView> resultViews = new java.util.ArrayList<>();
    private TextView resultNote;
    private FrameLayout content;
    private KeyboardView keyboard;
    private EmojiPanel emojiPanel;
    private ClipboardPanel clipPanel;
    private volatile int clipboardRefresh;
    private TextEditPanel textEditPanel;
    private int toolbarHeight, keyboardHeight;
    /** keyboardHeight 중 키 줄이 차지하는 부분 (여백 제외). 일본어 자판 높이는 이 부분만 비율대로 바꾼다. */
    private int keyRowsHeight;
    /** 마지막으로 자판에 적용한 {@link #jaExtraHeight()}. */
    private int appliedJaExtra;

    // 상태
    private boolean korean = true;
    /** 실험실의 일본어("ja")·중국어("zh") 자판을 쓰는 중이면 그 언어. 한글·영어면 null (korean이 둘을 가른다). */
    private String cjkLang;
    /** 일본어·중국어 조합기 (사전을 읽은 뒤에 생긴다). 언어마다 하나씩 두고 다시 쓴다. */
    private final java.util.Map<String, CjkComposer> cjkComposers = new java.util.HashMap<>();
    /** 사전을 읽는 중인 언어. */
    private final java.util.Set<String> cjkLoading = new java.util.HashSet<>();
    /** 언어마다 자주 고른 변환 후보의 기록 (사전을 놓아 줘도 남겨 둔다). 저장은 백그라운드에서 한다. */
    private final java.util.Map<String, com.alternative_studios.newswipe.cjk.CjkLearning> cjkLearnings =
            new java.util.HashMap<>();
    /** 사전을 읽을 때의 {@link CjkPack#changes()}. 팩을 바꾸거나 지우면 다시 읽는다. */
    private int cjkPackChanges = -1;
    /** 실험실에서 켰고 사전 팩도 있는 언어 (applySettings에서 정한다). */
    private boolean cfgJa, cfgZh;
    /** 이메일 입력란 등에서 영어로 바꾸기 전에 쓰던 일본어·중국어 (그 칸을 떠나면 돌아간다). */
    private String autoEnglishFrom;
    private CandidateView candidateBar, candidateGrid;
    private boolean candidateGridOpen;
    /** 한자 팩의 사전 (한자 변환을 처음 누를 때 열고, 키보드가 내려가 있으면 놓는다). 없으면 null. */
    private HanjaDictionary hanjaDict;
    /** 한자 후보가 떠 있으면 바꿀 곳, 아니면 null. 키를 누를 때마다 보는 것은 이 값뿐이다. */
    private HanjaTarget hanjaTarget;
    private List<HanjaDictionary.Entry> hanjaItems = java.util.Collections.emptyList();
    /** 후보를 띄울 때 커서 앞뒤에 있던 한글 (선택한 글을 바꾸는 중이면 그 글과 null). 그사이 글이 바뀌었는지 볼 때 쓴다. */
    private String hanjaHead, hanjaTail;
    private int layoutKind = KeyboardLayout.KOREAN;
    private int panel = PANEL_KEYBOARD;
    private int shiftState;
    private long lastShiftTime;
    private boolean hadComposing;
    /**
     * 앱이 조합 영역(밑줄)만 없앤 한글 조합 글자. 커서는 그 글자 바로 뒤에 그대로 있어서 사용자가 옮긴 것이 아니다.
     * 다음 입력 때 이 글자를 다시 조합 영역으로 만들고 이어서 조합한다 ({@link #restoreLostComposing}). 없으면 null.
     */
    private String lostComposing;
    private boolean lastWasSpace;
    private long lastSpaceTime;
    private final StringBuilder search = new StringBuilder();
    private String searchComposing = "";
    private WordSuggester suggester;
    private UserDictionary userWords;
    /** 한국어 단어와 이어 쓴 단어의 기록 (추천 순서를 내 말버릇에 맞춘다). */
    private UsageHistory usageHistory;
    /** '적응형 인식 범위'의 학습 값 (설정 화면과 같이 쓴다). 기능을 켜야 읽는다. */
    private com.alternative_studios.newswipe.keyboard.TouchModel touchModel;
    private String[] suggestions = new String[0];
    /** 지금 추천란의 단어가 앞 단어만 보고 예측한 다음 단어인지 (누르면 지우지 않고 커서 자리에 넣는다). */
    private boolean predictionShown;
    /** 마지막으로 보인 다음 단어 예측과 그 앞 단어: 다음 단어를 학습할 때 고르지 않은 예측인지 본다. */
    private String predictedAfter;
    private String[] predictedWords;
    /** 스페이스를 누르면 자동 수정될 단어가 있는 추천 칸 (굵게 보인다). 없으면 -1. */
    private int correctionShown = -1;
    /** 지금 입력란의 종류 (WordSuggester.FIELD_*: 검색·보통). 한국어 추천 순위에 쓴다. */
    private int fieldKind = WordSuggester.FIELD_NORMAL;
    /** 지금 추천란에 보이는 것이 단축어의 문장인지 (추천란 전체를 이 문장 하나가 채운다). */
    private boolean shortcutShown;
    private Shortcuts shortcuts = Shortcuts.of(null);
    private boolean cfgShortcuts;
    private String correctedFrom, correctedTo;   // 방금 자동 수정한 단어 (지우기 키로 되돌리기 위해)
    private String correctedSuffix = " ";        // 자동 수정하며 뒤에 넣은 글자 (스페이스나 문장 부호)
    private final java.util.HashSet<String> correctionIgnored = new java.util.HashSet<>();
    /** correctionIgnored를 채울 때의 학습한 단어 편집 번호. 설정에서 단어를 지우면 바뀌어 비운다. */
    private int ignoredEditVersion;
    private String suggestWord = "";
    /** 커서가 단어 중간에 있어 추천에 함께 넣은 커서 뒤의 나머지 부분 (추천을 고르면 이 부분까지 바꾼다). 없으면 빈 문자열. */
    private String suggestTail = "";
    /** 지금 추천란의 추천이 단어 전체로 찾은 것인지 ([단어]처럼 괄호를 씌워 커서 앞만 보고 찾은 추천과 구분한다). */
    private boolean wholeWordShown;
    /**
     * 커서 앞 단어를 지금 키로 입력하는 중인지 (글자 키나 지우기 키를 누른 뒤 커서를 옮기지 않았다).
     * 단축어는 입력하는 중에만 찾는다: 커서를 옮겨 단축어 위에 놓았을 때는 보이지 않는다.
     */
    private boolean typingWord;
    /** 마지막으로 글자 키나 지우기 키를 누른 시각 (SystemClock.uptimeMillis). */
    private long typedAt;
    /** 키를 누른 뒤 이 시간 안에 온 예상 밖의 커서 소식은 그 입력의 결과로 본다 (글자마다 내용을 고치는 바쁜 입력란). */
    private static final long TYPED_SELECTION_MS = 500;
    private boolean domainField;   // 이메일 주소·인터넷 주소 입력란: 온점 키를 길게 누르면 .com 등이 나온다
    private boolean passwordField;   // 비밀번호 입력란: 복사한 내용 칩의 미리보기를 가린다
    /** 이메일 입력란 등에서 영어로 시작했다 (설정에는 저장하지 않는다). 그런 칸이 아닌 곳으로 가면 한글로 돌아간다. */
    private boolean autoEnglish;
    /**
     * 영어로 시작한 칸에서 사용자가 직접 언어를 바꿨으면 그 칸 (앱 패키지와 칸 ID). 같은 칸을 다시 시작하거나
     * 키보드를 내렸다 다시 올려도 다시 영어로 바꾸지 않는다. 다른 칸으로 가면 잊는다.
     */
    private String autoEnglishDeclined;
    /**
     * 입력란이 새로 연결된 뒤(onStartInput) 아직 선택 영역이 바뀌지 않았다: EditorInfo에 담겨 온 커서 앞 글자를
     * 믿고 쓸 수 있다 (키보드를 내렸다 다시 올리면 같은 EditorInfo가 다시 오므로 그때는 쓰지 않는다).
     */
    private boolean initialTextFresh;
    /**
     * 방금 복사한 텍스트를 붙여 넣는 칩을 보여 줄 차례인지. 복사한 뒤 CLIP_CHIP_MS 동안 유지되고(글자를 입력해도),
     * 붙여 넣거나 시간이 지나면 사라진다. 추천 단어·자동 완성 칩이 떠 있는 동안에는 그 자리를 양보했다가 다시 뜬다.
     */
    private boolean clipChipActive;
    /** 칩의 미리보기 (복사한 글의 앞부분 한 줄). 민감한 정보로 표시된 복사면 null이고 내용은 기억하지 않는다. */
    private String clipChipPreview;
    /** 방금 복사한 것이 이미지면 칩이 붙여 넣을 이미지 형식(image/...), 텍스트면 null. */
    private String clipChipImageMime;
    /** 칩이 붙여 넣을 텍스트의 길이 (이미지면 -1). 내용 대신 길이만 기억해, 같은 글을 붙여 넣었는지 빨리 걸러 낼 때 쓴다. */
    private int clipChipTextLength = -1;
    private static final long CLIP_CHIP_MS = 60_000;
    private final Runnable expireClipChip = this::dismissClipChip;
    private boolean shortcutAllowed;   // 현재 입력란에서 단축어를 쓸 수 있는지 (비밀번호만 제외, 이메일 입력란은 허용)
    private boolean suggestAllowed;   // 현재 입력란에서 추천을 쓸 수 있는지 (비밀번호·이메일 등은 제외, 인터넷 주소 입력란은 허용)
    /** 설정값 (applySettings에서 읽어 둔다. 키마다 설정 파일을 읽지 않기 위해). */
    private boolean cfgSuggest, cfgAutoCorrect, cfgLearn, cfgPredict;
    /** 사전이 필요한지 (단어 추천이나 자동 수정 중 하나라도 켜져 있으면). */
    private boolean cfgWords;
    /** 커서 앞 글자를 따라 적어 둔 것. 추천을 찾을 때 앱에 묻는 횟수를 줄인다. */
    private final TextMirror mirror = new TextMirror();
    /** 사전을 읽는 작업을 이미 맡겼는지 (언어별). 같은 작업이 줄줄이 쌓이지 않게 한다. */
    private boolean warmingKo, warmingEn;
    /** 키보드 창이 내려가 있는지. 내려가 있는 동안에는 추천을 찾지도, 사전을 읽지도 않는다 (놓아 준 사전이 다시 올라오지 않게). */
    private volatile boolean windowHidden = true;
    private int hiddenSession;

    // ---------------------------------------------------------------- 생명주기

    @Override
    public void onCreate() {
        setTheme(R.style.Theme_NewSwipe_Ime);   // super.onCreate()보다 먼저 지정해야 키보드 창에 적용된다.
        super.onCreate();
        L.init(this);   // 앱 언어
        // 키보드 창의 창 장식(decor)이 시스템 바 높이만큼 스스로 안쪽 여백을 두지 않게 한다. 하단 바 자리는
        // 입력 뷰의 root만 비운다 (applySystemInsets). Android 15 이상에서 edge-to-edge가 강제되면 시스템이 이미 이렇게 하므로
        // 이 호출은 아무 일도 하지 않지만, 강제되지 않는 경우(제조사 설정 등)에도 두 겹으로 비우지 않게 모든 버전에서 부른다.
        // Android 9~10에는 이 메서드가 없어 applyNavigationBarStyle의 배치 플래그가 같은 일을 한다.
        if (Build.VERSION.SDK_INT >= 30 && getWindow() != null && getWindow().getWindow() != null) {
            getWindow().getWindow().setDecorFitsSystemWindows(false);
        }
        // 키보드 창을 카메라 구멍처럼 잘린 화면 위까지 놓는다. 기본값이면 시스템이 가로 모드에서 창을 잘린 화면 안쪽에
        // 놓아, 폴더블 등에서 키보드 한쪽에 앱 화면이 보이는 빈 띠가 생겼다. 잘린 화면 인셋은 applySystemInsets에서도
        // 무시하므로 자판이 화면 가로 끝까지 펼쳐진다. Android 9~10에는 ALWAYS가 없어 SHORT_EDGES를 쓴다
        // (가로 모드의 옆쪽처럼 짧은 변의 잘린 화면은 같게 동작한다).
        if (getWindow() != null && getWindow().getWindow() != null) {
            android.view.Window w = getWindow().getWindow();
            android.view.WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                    ? android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            w.setAttributes(lp);
        }
        prefs = new Prefs(this);
        feedback = new Feedback(this);
        inputManager = (android.hardware.input.InputManager) getSystemService(INPUT_SERVICE);
        if (inputManager != null) inputManager.registerInputDeviceListener(inputDeviceListener, main);
        hwKeyboardConnected = findHwKeyboard();
        if (Build.VERSION.SDK_INT >= 30) {
            autofill = new InlineAutofill(this, new InlineAutofill.Host() {
                @Override
                public void onAutofillBarChanged() {
                    onAutofillChipsChanged();
                }

                @Override
                public void onAutofillChipClicked() {
                    feedback.onToolbar();
                }
            });
        }
        refreshCjkAvailability();
        String lang = prefs.language();
        if (!languageAvailable(lang)) lang = firstLanguage();   // 입력 언어에서 껐다
        cjkLang = cjkAvailable(lang) ? lang : null;
        korean = cjkLang == null && !"en".equals(lang);
        emojiRepo = new EmojiRepository(this, io);
        userWords = UserDictionary.shared(getFilesDir());
        usageHistory = UsageHistory.shared(getFilesDir());
        touchModel = com.alternative_studios.newswipe.keyboard.TouchModel.shared(getFilesDir());
        suggester = new WordSuggester(this, userWords, usageHistory);
        clipHistory = prefs.applyClipboardLimits(new ClipboardHistory(new File(getFilesDir(), "clipboard.txt")));
        clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipSwap = new ClipSwap(this, clipboard, main, () -> notice(L.t("이전 클립보드 내용을 되돌리지 못했습니다",
                    "Couldn't restore the previous clipboard content")));
            clipboard.addPrimaryClipChangedListener(this);
        }
        pruneClipboard();
        prefs.raw().registerOnSharedPreferenceChangeListener(prefListener);
    }

    private final Runnable applyPrefsRunnable = () -> {
        if (keyboard == null) return;
        if (KeyboardTheme.of(this) != theme) {
            // 화면 모드나 강조 색이 바뀌었으면 입력 뷰를 새 색으로 다시 만든다.
            setInputView(onCreateInputView());
            setLayoutKind(layoutKind);
            EditorInfo ei = getCurrentInputEditorInfo();
            if (ei != null) keyboard.setEnterIcon(enterIcon(ei));
            applyNavigationBarStyle();
            return;
        }
        // 키보드가 내려가 있으면(설정 화면에서 슬라이더·손잡이를 끄는 중 등) 자판을 다시 만들지 않는다.
        // 다시 올라올 때 onStartInputView가 applySettings()와 setLayoutKind()로 새 설정을 모두 반영한다.
        // 외장 키보드를 쓰면 화면 자판 없이(onStartInputView 없이) 입력하므로 언어 전환 등에 쓰는 값을 예전처럼 바로 맞춘다.
        if (windowHidden && !this.hwKeyboardConnected) return;
        applySettings();
        setLayoutKind(layoutKind);   // 숫자 줄·Shift 키·쉼표 키·길게 누르기 문자는 자판을 다시 만들어야 한다.
    };

    /**
     * 설정 화면에서 값을 바꾸면 떠 있는 키보드에 바로 반영한다.
     * 슬라이더를 끄는 동안 값이 연달아 바뀌므로 짧게 모아서 한 번만 적용한다.
     */
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            (sp, key) -> {
                // 최근·고정 이모지가 바뀌면(이모지 입력, 고정, 설정 가져오기) 이모지 패널에 반영한다.
                if (Prefs.RECENT_EMOJI.equals(key) && emojiPanel != null) {
                    emojiPanel.setRecent(EmojiRepository.parseRecent(prefs.recentEmoji()));
                }
                if (Prefs.PINNED_EMOJI.equals(key) && emojiPanel != null) {
                    emojiPanel.setPinned(EmojiRepository.parseRecent(prefs.pinnedEmoji()));
                }
                // '고정 항목 분리'는 키보드를 다시 만들 필요는 없고, 떠 있는 클립보드 창만 바로 다시 그린다.
                if (Prefs.CLIPBOARD_SPLIT_PINNED.equals(key) && clipPanel != null && clipShown()) {
                    refreshClipboard();
                }
                if ((key == null || Prefs.DELETE_UNDO_CHIP.equals(key)) && !prefs.deleteUndoChip()) dismissDeleteUndo();
                // 클립보드 고급 설정(개수·시간 한도)이 바뀌면 기록에 적용하고, 떠 있는 클립보드 창을 다시 그린다.
                if ((key == null || Prefs.isClipboardLimitKey(key)) && clipHistory != null) {
                    prefs.applyClipboardLimits(clipHistory);
                    if (clipPanel != null && clipShown()) refreshClipboard();
                }
                if (key == null || Prefs.HW_TOOLBAR.equals(key)) {
                    updateInputViewShown();
                    refreshHwToolbar();
                }
                // key가 null이면 설정 전체가 지워진 경우(설정 가져오기 등)라 반영한다.
                if (keyboard == null || (key != null && !affectsKeyboard(key))) return;
                main.removeCallbacks(applyPrefsRunnable);
                main.postDelayed(applyPrefsRunnable, 50);
            };

    /** 사용할 때마다 설정에서 직접 읽는 값이나 키보드 화면과 상관없는 값은 다시 그릴 필요가 없다. */
    private static boolean affectsKeyboard(String key) {
        return !(Prefs.LANGUAGE.equals(key) || Prefs.RECENT_EMOJI.equals(key) || Prefs.PINNED_EMOJI.equals(key)
                || Prefs.CLIPBOARD_HISTORY.equals(key) || Prefs.CLIPBOARD_IMAGES.equals(key) || Prefs.CLIPBOARD_SENSITIVE.equals(key) || Prefs.CLIPBOARD_CLOSE_ON_USE.equals(key) || Prefs.CLIPBOARD_SPLIT_PINNED.equals(key) || Prefs.CLIPBOARD_CHIP.equals(key) || Prefs.DELETE_UNDO_CHIP.equals(key) || Prefs.isClipboardLimitKey(key) || Prefs.AUTO_CAP.equals(key)
                || Prefs.DOUBLE_SPACE_PERIOD.equals(key) || Prefs.CONFIRM_LEARNED_DELETE.equals(key)
                || Prefs.ONE_HAND_LAST.equals(key) || Prefs.ENGLISH_FIELDS.equals(key) || Prefs.MEMORY_LOG.equals(key)
                || key.startsWith(Prefs.HW_PREFIX)   // 외장 키보드 설정은 키를 누를 때 읽는다
                || key.contains(Prefs.FLOAT_POS_PREFIX));   // 떠 있는 키보드 자리는 끌기를 마칠 때 바로 반영한다
    }

    @Override
    public void onDestroy() {
        if (clipboard != null) clipboard.removePrimaryClipChangedListener(this);
        if (clipSwap != null) clipSwap.restoreNow();
        if (inputManager != null) inputManager.unregisterInputDeviceListener(inputDeviceListener);
        prefs.raw().unregisterOnSharedPreferenceChangeListener(prefListener);
        // 백그라운드 작업이 보내 둔 화면 갱신도 모두 버린다 (끝난 서비스를 붙잡거나, 닫힌 작업 줄에 다시 일을 맡기지 않게).
        main.removeCallbacksAndMessages(null);
        dismissForgetDialog();
        if (notice != null) notice.dismiss();
        // 이미 맡긴 단어 기록이 끝난 뒤에 저장하고 내리도록 같은 작업 줄에 넣는다 (shutdown은 남은 작업을 마저 한다).
        runIo(this::releaseLearned);
        saveCjkLearning();
        releaseCjk();
        suggester.release();
        io.shutdown();
        searchSeq++;   // 지금 돌고 있는 검색이 끝나서 보내는 결과도 버린다
        searchIo.shutdownNow();   // 남은 검색은 보여 줄 곳이 없다
        translateLatest = 0;   // 보내려고 기다리던 번역도 보내지 않는다
        translateIo.shutdownNow();
        releaseImages();
        if (feedback != null) feedback.release();
        super.onDestroy();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // UI_HIDDEN is a visibility event. It does not signal memory pressure.
        if (level >= TRIM_MEMORY_RUNNING_LOW && level != TRIM_MEMORY_UI_HIDDEN) {
            main.removeCallbacks(trimLanguages);
            if (!windowHidden) releaseInactiveLanguages();
            releaseUnusedPanels();
            if (imagePanel != null) imagePanel.trimMemory();
        }
        if ((level >= TRIM_MEMORY_BACKGROUND || level == TRIM_MEMORY_RUNNING_CRITICAL)
                && panel != PANEL_EMOJI && panel != PANEL_SEARCH) {
            if (!isInputViewShown()) {
                NeuUi.trimCache();
                Neu.trimCache();   // 그림자 비트맵은 다시 그릴 때 필요한 것만 굽는다
                if (keyboard != null) keyboard.trimShadows();   // 조이스틱에 파인 키의 그림자도
                releaseCjk();
                suggester.release();
                warmingKo = warmingEn = false;
                runIo(this::releaseLearned);
                if (!clipShown()) runIo(clipHistory::release);
            }
        }
    }

    // Keep dictionaries across short pauses between messages. Heavy panels expire earlier.
    private static final long RELEASE_DELAY_MS = 60_000;
    private static final long PANEL_DELAY_MS = 10_000;

    private final Runnable trimHiddenPanels = () -> {
        if (!windowHidden || isInputViewShown()) return;
        if (panel != PANEL_KEYBOARD) showPanel(PANEL_KEYBOARD);
        releaseUnusedPanels();
    };

    private final Runnable releaseWhileHidden = () -> {
        if (!windowHidden || isInputViewShown()) return;
        if (!prefs.memoryLog()) {
            this.releaseNow.run();   // this.: 아래에 선언한 필드
            return;
        }
        // 기록을 켰으면 놓기 전에 한 번 재어 둔다 (정보 › 메모리 사용량). 재는 일은 백그라운드에서 하고, 다 재면 놓는다.
        int session = hiddenSession;
        String held = heldParts();
        runIo(() -> {
            MemoryReport.record(getFilesDir(), MemoryReport.measure(
                    L.t("키보드를 내리고 60초 (놓기 전: ", "60 s after hiding (before release: ") + held + ")"));
            main.post(() -> {
                if (hiddenSession == session) this.releaseNow.run();
            });
        });
    };

    /** 지금 메모리에 올려 둔 것 (메모리 기록에 함께 남긴다). */
    private String heldParts() {
        List<String> parts = new java.util.ArrayList<>();
        if (suggester.isLoaded(true)) parts.add(L.t("한국어 사전", "Korean dictionary"));
        if (suggester.isLoaded(false)) parts.add(L.t("영어 사전", "English dictionary"));
        if (!cjkComposers.isEmpty()) parts.add(L.t("일본어·중국어 사전", "Japanese/Chinese dictionary"));
        if (hanjaDict != null) parts.add(L.t("한자 사전", "Hanja dictionary"));
        if (emojiPanel != null) parts.add(L.t("이모지", "emoji"));
        if (clipPanel != null) {
            parts.add((clipShown() ? L.t("클립보드 미리보기 ", "clipboard previews ")
                    : L.t("숨긴 클립보드 미리보기 ", "hidden clipboard previews "))
                    + MemoryReport.mb(clipPanel.thumbnailBytes() / 1024));
        }
        if (textEditPanel != null) parts.add(L.t("텍스트 편집", "text editing"));
        if (imagePanel != null) parts.add(L.t("미리보기 캐시 ", "preview cache ")
                + MemoryReport.mb(imagePanel.cacheBytes() / 1024));
        if (translateBar != null) parts.add(L.t("번역 줄", "translation bar"));
        BackgroundActivities activities = ((NewSwipeApplication) getApplication()).activities;
        int visible = activities.startedCount();
        int stopped = activities.aliveCount() - visible;
        if (visible > 0) parts.add(L.t("보이는 앱 화면 " + visible + "개", visible + " visible app screen(s)"));
        if (stopped > 0) parts.add(L.t("뒤에 남은 앱 화면 " + stopped + "개", stopped + " stopped app screen(s)"));
        if (suggester.loadCount(true) + suggester.loadCount(false) > 0) {
            parts.add(L.t("사전 누적 로드 ", "Dictionary loads ")
                    + "KO " + suggester.loadCount(true) + " / EN " + suggester.loadCount(false)
                    + " (" + suggester.loadMillis() + " ms)");
        }
        return parts.isEmpty() ? L.t("없음", "nothing") : String.join(", ", parts);
    }

    private final Runnable releaseNow = () -> {
        if (!windowHidden || isInputViewShown()) return;
        // 숨긴 채로 이모지·클립보드·검색 화면에 머물러 있었다면 자판으로 돌려놓고 놓아 준다.
        if (panel != PANEL_KEYBOARD) showPanel(PANEL_KEYBOARD);
        searchWaiting = false;
        releaseUnusedPanels();
        pruneClipboard();
        runIo(() -> ImageFiles.prune(this));   // 붙여 넣으려고 받아 둔 이미지 중 한 시간이 지난 것
        suggester.release();
        warmingKo = warmingEn = false;
        releaseCjk();
        runIo(this::releaseLearned);
        correctionIgnored.clear();
        NeuUi.trimCache();
        Neu.trimCache();   // Neumorphism 그림자 비트맵: 다시 올라오면 필요한 크기만 다시 굽는다
        if (keyboard != null) keyboard.trimShadows();   // 조이스틱에 파인 키의 그림자도
        // No forced finalization. Request at most one collection during a long idle period.
        if (activitiesStopped()) runIo(() -> {
            Runtime runtime = Runtime.getRuntime();
            if (windowHidden && runtime.totalMemory() - runtime.freeMemory() >= 16L * 1024 * 1024) runtime.gc();
        });
        main.removeCallbacks(this.recordIdleMemory);
        if (prefs.memoryLog()) main.postDelayed(this.recordIdleMemory, IDLE_MEASURE_DELAY_MS);
    };

    /** GC 뒤 힙을 줄이고(트림) 비트맵의 네이티브 메모리를 놓는 데 걸리는 시간을 넉넉히 두고 잰다. */
    private static final long IDLE_MEASURE_DELAY_MS = 8_000;

    // Sample near the language trim and again after the keyboard has settled.
    private void scheduleActiveMeasurement() {
        main.removeCallbacks(recordActiveMemory);
        main.removeCallbacks(recordSettledMemory);
        if (prefs.memoryLog()) {
            main.postDelayed(recordActiveMemory, 5000);
            main.postDelayed(recordSettledMemory, 18_000);
        }
    }

    private final Runnable recordActiveMemory = () -> measureVisible(5);
    private final Runnable recordSettledMemory = () -> measureVisible(18);

    private void measureVisible(int seconds) {
        if (!isInputViewShown() || !prefs.memoryLog()) return;
        String label = panel == PANEL_IMAGES ? L.t("이미지 검색 중", "Image search")
                : clipShown() ? L.t("클립보드 사용 중", "Clipboard visible")
                : L.t("키보드 사용 중", "Keyboard visible");
        String details = label + " +" + seconds + L.t("초", "s") + " (" + heldParts() + ")";
        runIo(() -> {
            if (prefs.memoryLog()) MemoryReport.record(getFilesDir(), MemoryReport.measure(details));
        });
    }

    /** 놓은 뒤의 메모리를 재어 남긴다 (정보 › 메모리 사용량: 키보드를 쓰지 않을 때의 값). */
    private final Runnable recordIdleMemory = () -> {
        if (!windowHidden || isInputViewShown() || !prefs.memoryLog()) return;
        String details = L.t("키보드를 쓰지 않을 때 (놓은 뒤)", "While the keyboard isn't used (after release)")
                + " (" + heldParts() + ")";
        runIo(() -> MemoryReport.record(getFilesDir(), MemoryReport.measure(details)));
    };

    private boolean activitiesStopped() {
        return ((NewSwipeApplication) getApplication()).activities.startedCount() == 0;
    }

    /** 기한이 지난 클립보드 항목과 그 이미지 파일을 지우고 기록을 메모리에서 내린다. */
    private void pruneClipboard() {
        runIo(() -> {
            clipHistory.prune(System.currentTimeMillis());
            clipHistory.release();
        });
    }

    /** 백그라운드 작업을 맡긴다. 서비스가 끝나는 중이면 조용히 버린다. */
    private void runIo(Runnable r) {
        if (io.isShutdown()) return;
        try {
            io.execute(r);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 서비스가 끝나는 중
        }
    }

    /** 이모지 패널과 데이터를 놓아 준다. 화면 트리에서도 떼어 내야 메모리가 실제로 풀린다. */
    private void releaseEmoji() {
        if (emojiPanel != null) {
            emojiPanel.dismissTones();
            if (content != null) content.removeView(emojiPanel);
            emojiPanel = null;
        }
        // 검색 결과 칸도 놓아 준다 (검색 화면이 아닐 때만 불린다).
        if (results != null) results.removeAllViews();
        resultViews.clear();
        resultNote = null;
        emojiRepo.release();
    }

    // Let quick panel switches reuse their views, but do not keep every panel
    // for the rest of a typing session. Never interrupt a visible picker.
    private final Runnable trimPanels = this::releaseUnusedPanels;

    private void schedulePanelTrim() {
        main.removeCallbacks(trimPanels);
        main.postDelayed(trimPanels, PANEL_DELAY_MS);
    }

    private void releaseUnusedPanels() {
        main.removeCallbacks(trimPanels);
        if (panel != PANEL_EMOJI && !(panel == PANEL_SEARCH && !searchImages)) {
            searchWaiting = false;
            releaseEmoji();
        }
        if (!clipShown() && clipPanel != null) {
            releaseClipboard();
            runIo(clipHistory::release);
        }
        if (panel != PANEL_TEXT_EDIT) releaseTextEdit();
        if (panel != PANEL_TRANSLATE) releaseTranslateViews();
    }

    private void releaseTranslateViews() {
        if (translateBar != null) topSlot.removeView(translateBar);
        if (translateChips != null) column.removeView(translateChips);
        translateBar = translatePill = translateChips = null;
        translateBack = null;
        translateText = null;
        translateDir = translateNote = null;
        translateClipChip = null;
        translateSelChip = translateUndoChip = translateClipboardChip = null;
        translateChipGapL = translateChipGapR = null;
        translateFixedChips = null;
        translateClipText = null;
        translator = null;
    }

    private void releaseClipboard() {
        if (clipPanel != null) {
            clipboardRefresh++;
            clipPanel.dismissDialog();
            if (content != null) content.removeView(clipPanel);
            clipPanel = null;
        }
    }

    private void releaseTextEdit() {
        if (textEditPanel != null) {
            textEditPanel.cancelRepeat();
            if (content != null) content.removeView(textEditPanel);
            textEditPanel = null;
        }
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;   // 가로 화면에서도 전체 화면 입력창을 쓰지 않는다.
    }

    /** 외장 키보드를 연결하면 시스템이 자판을 감춘다. 실험실 '도구 막대 보이기'를 켰으면 도구 막대만 보인다. */
    @Override
    public boolean onEvaluateInputViewShown() {
        return shouldShowKeyboard(super.onEvaluateInputViewShown()) || (prefs != null && prefs.hwToolbar() && hwKeyboardConnected);
    }

    /**
     * 화면 자판 전체를 보일 상황인지. 외장 키보드가 없거나, 시스템 설정 '화면 키보드 표시'를 켰거나,
     * 기기가 외장 키보드를 시스템 설정 값에 알리지 않아 시스템이 자판을 감추지 않는 경우 참이다.
     * 그래도 외장 키보드로 타자를 치기 시작하면(hwTyping) 자판을 내리고, 입력란을 다시 탭해도 올리지 않는다.
     */
    private boolean systemShowsKeyboard() {
        return shouldShowKeyboard(super.onEvaluateInputViewShown());
    }

    private boolean shouldShowKeyboard(boolean systemShows) {
        return systemShows && !(hwTyping && hwKeyboardConnected);
    }

    /** 화면 자판이 보이는 중에 외장 키보드로 타자를 쳤는지. 외장 키보드를 빼면 풀린다. */
    private boolean hwTyping;

    /**
     * 외장 키보드의 키를 눌렀다. 화면 자판 전체가 보이는 중이면 내린다 ('도구 막대 보이기'를 켰으면 도구 막대만 남긴다).
     * 도구 막대의 '키보드 보이기'로 직접 자판을 연 경우는 그대로 둔다.
     */
    private void onHwTyping() {
        if (!hwKeyboardConnected) hwKeyboardConnected = findHwKeyboard();   // 장치 알림이 늦게 온 경우
        if (hwTyping || !hwKeyboardConnected || hwFullKeyboard || !super.onEvaluateInputViewShown()) return;
        hwTyping = true;
        if (prefs.hwToolbar()) {
            updateInputViewShown();
            refreshHwToolbar();
        } else {
            requestHideSelf(0);
        }
    }

    /** 외장 키보드가 연결되어 있는지. 장치가 붙고 빠질 때마다 다시 센다 (시스템 설정 값이 바뀌기를 기다리지 않는다). */
    private boolean hwKeyboardConnected;

    private android.hardware.input.InputManager inputManager;

    private final android.hardware.input.InputManager.InputDeviceListener inputDeviceListener =
            new android.hardware.input.InputManager.InputDeviceListener() {
                @Override
                public void onInputDeviceAdded(int deviceId) {
                    onInputDevicesChanged();
                }

                @Override
                public void onInputDeviceRemoved(int deviceId) {
                    onInputDevicesChanged();
                }

                @Override
                public void onInputDeviceChanged(int deviceId) {
                    onInputDevicesChanged();
                }
            };

    /** 외장 키보드를 연결하거나 빼면 곧바로 도구 막대만 보이기와 자판 전체 보이기를 바꾼다. */
    private void onInputDevicesChanged() {
        boolean connected = findHwKeyboard();
        if (connected == hwKeyboardConnected) return;
        hwKeyboardConnected = connected;
        if (!connected) hwTyping = false;   // 다음에 연결하면 처음처럼 시스템 설정을 따른다
        updateInputViewShown();
        refreshHwToolbar();
    }

    /** 연결된 장치 가운데 외장 키보드(가상 장치가 아닌 글자 자판)가 있는지. isHardwareKey()와 같은 기준이다. */
    private static boolean findHwKeyboard() {
        for (int id : android.view.InputDevice.getDeviceIds()) {
            android.view.InputDevice d = android.view.InputDevice.getDevice(id);
            if (d != null && !d.isVirtual() && d.supportsSource(android.view.InputDevice.SOURCE_KEYBOARD)
                    && d.getKeyboardType() == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) return true;
        }
        return false;
    }

    /**
     * 외장 키보드가 있으면 시스템은 입력란이 저절로 요청한 표시(SHOW_IMPLICIT)를 받지 않는다.
     * 도구 막대만 보일 때는 화면을 가리지 않으므로 입력란에 들어갈 때마다 보인다.
     */
    @Override
    public boolean onShowInputRequested(int flags, boolean configChange) {
        return hwToolbarOnly() || super.onShowInputRequested(flags, configChange);
    }

    /** 외장 키보드를 연결해 화면 자판 대신 도구 막대만 보이는 상태인지 (실험실 '도구 막대 보이기'). */
    private boolean hwToolbarOnly() {
        return prefs != null && prefs.hwToolbar() && hwKeyboardConnected && !hwFullKeyboard
                && !systemShowsKeyboard();
    }

    /** 도구 막대만 보일 때 '키보드 보이기' 버튼을 눌러, 외장 키보드가 있어도 자판 전체를 보이는 중인지. 키보드를 감추면 풀린다. */
    private boolean hwFullKeyboard;

    /** 도구 막대의 '키보드 숨기기' 버튼. 도구 막대만 보일 때는 자판 전체를 보이고, 아니면 키보드를 감춘다. */
    private void onHideButton() {
        if (hwToolbarOnly()) {
            hwFullKeyboard = true;
            refreshHwToolbar();
        } else {
            hideKeyboard();
        }
    }

    /** 도구 막대만 보일 때는 '키보드 숨기기' 버튼을 위아래로 뒤집어 '키보드 보이기' 버튼으로 보인다. */
    private void updateHideButton() {
        if (hideButton == null) return;
        boolean show = hwToolbarOnly();
        hideButton.setFlipped(show);
        hideButton.setContentDescription(show ? L.t("키보드 보이기", "Show keyboard") : L.t("키보드 숨기기", "Hide keyboard"));
    }

    /** 지금 자판 자리를 비우고 도구 막대만 보이는지. 이모지·클립보드·검색 화면은 원래 크기로 보인다. */
    private boolean toolbarOnlyNow() {
        return panel == PANEL_KEYBOARD && hwToolbarOnly();
    }

    /** 마지막으로 applySettings()를 한 때의 hwToolbarOnly(). 자판 높이·한 손 모드 배치가 이 상태를 따른다. */
    private boolean appliedBarOnly;

    /** 외장 키보드를 연결·해제했거나 '도구 막대 보이기'를 바꿨으면 자판 크기와 배치를 다시 맞춘다. */
    private void refreshHwToolbar() {
        if (!hwKeyboardConnected || systemShowsKeyboard()) hwFullKeyboard = false;   // 외장 키보드를 뺐다
        if (keyboard == null || hwToolbarOnly() == appliedBarOnly) return;
        keyboard.cancelAll();
        applySettings();
        setLayoutKind(layoutKind);
        applyTopSlotVisibility();
        updateCandidates();   // 펼치기 단추
    }

    @Override
    public void onComputeInsets(Insets outInsets) {
        super.onComputeInsets(outInsets);
        if (floatingApplied && column != null && column.getHeight() > 0 && getWindow() != null
                && getWindow().getWindow() != null) {
            // 떠 있는 키보드: 앱 화면은 키보드 때문에 줄어들거나 밀려 올라가지 않고, 터치는 떠 있는 키보드 영역만 받는다
            // (나머지는 뒤의 앱으로 지나간다). 시스템이 그리는 키보드 내비게이션 바는 시스템이 따로 터치 영역에 더한다.
            int h = getWindow().getWindow().getDecorView().getHeight();
            outInsets.contentTopInsets = h;
            outInsets.visibleTopInsets = h;
            column.getLocationInWindow(floatLoc);   // 끄는 중의 translation까지 들어간 자리
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION;
            outInsets.touchableRegion.set(floatLoc[0], floatLoc[1],
                    floatLoc[0] + column.getWidth(), floatLoc[1] + column.getHeight());
            return;
        }
        // 툴바까지 키보드 영역으로 취급해 앱 화면이 툴바 위에서 끝나게 한다.
        if (root != null && root.getHeight() > 0 && !isFullscreenMode()) {
            int top = root.getTop() + (root.getParent() instanceof View ? ((View) root.getParent()).getTop() : 0);
            outInsets.contentTopInsets = top;
            outInsets.visibleTopInsets = top;
        }
    }

    @Override
    public View onCreateInputView() {
        dismissForgetDialog();   // 예전 화면에 붙은 창이 남지 않게
        theme = KeyboardTheme.of(this);
        searchWaiting = false;
        releaseEmoji();
        releaseClipboard();
        releaseTextEdit();
        if (panel == PANEL_TRANSLATE) closeTranslate();   // 넣어 둔 번역문을 확정한다 (새 화면은 자판으로 시작한다)
        releaseTranslateViews();
        forgetText = forgetOk = null;
        releaseImages();   // 예전 화면의 결과 창 (새 화면은 자판으로 시작한다)
        panel = PANEL_KEYBOARD;
        toolbarHeight = toolbarHeightPx();

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.background);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        // 키보드 창은 하단 바(내비게이션 바·키보드 내비게이션 바·작업 표시줄) 뒤까지 그려지므로, 그 자리만큼 root에
        // 안쪽 여백을 두어 키를 그 위에 놓는다 (applySystemInsets). 여백 자리에는 root 배경(키보드 배경색)이 보인다.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            refreshServerInsets();   // 비교할 창 관리자 값이 방금 온 인셋보다 오래되지 않게
            applySystemInsets();
            return insets;
        });
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnGlobalLayoutListener(systemInsetsWatcher);
                v.requestApplyInsets();
            }
            @Override public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnGlobalLayoutListener(systemInsetsWatcher);
            }
        });

        // 한 손 모드에서는 column(도구 막대와 자판)이 한쪽으로 좁아지고, 반대편에 sideStrip이 붙는다.
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        body.setClipChildren(false);
        body.setClipToPadding(false);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setClipChildren(false);
        column.setClipToPadding(false);
        sideStrip = buildSideStrip();
        liftSpace = new View(this);
        // Space는 남는 높이만 받는다 (보통 View는 WRAP_CONTENT로 재면 받을 수 있는 높이를 다 차지한다).
        floatTop = new android.widget.Space(this);
        floatTop.setVisibility(View.GONE);
        root.addView(floatTop, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        floatLeft = new View(this);
        floatRight = new View(this);
        floatingApplied = false;
        floatDragging = false;   // 끄는 도중 화면을 다시 만들면 새 손잡이에는 손을 뗀 이벤트가 오지 않는다
        floatWindowPx = -1;      // 화면 설정이 바뀌었을 수 있다
        updateFloatBack();   // 새 화면은 아직 떠 있지 않다 (떠 있으면 applySettings가 다시 둔다)
        floatClosing = false;
        floatEnterPending = false;
        main.removeCallbacks(floatCloseFallback);
        main.removeCallbacks(floatEnterFallback);
        veilOutline = null;   // 예전 body에 붙어 있던 것
        appliedOneHand = null;
        body.addView(column, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        liftSpace.setVisibility(View.GONE);
        root.addView(liftSpace, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));

        topSlot = new FrameLayout(this);
        toolbar = buildToolbar();
        toolOrder = null;   // 새 막대는 기본 배치라, 다음 applySettings에서 설정의 배치로 다시 놓는다
        topSlot.addView(toolbar);
        searchBar = buildSearchBar();
        searchBar.setVisibility(View.GONE);
        topSlot.addView(searchBar);
        translateClipOpen = false;   // 클립보드 창도 새로 만든다
        forgetBar = null;   // 도구 막대의 확인 줄은 필요할 때 만든다 (새 화면에는 아직 없다)
        column.addView(topSlot, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, toolbarHeight));

        resultViews.clear();   // 예전 색으로 만든 칸은 버린다
        resultNote = null;
        resultScroll = new HorizontalScrollView(this);
        resultScroll.setHorizontalScrollBarEnabled(false);
        results = new LinearLayout(this);
        results.setGravity(Gravity.CENTER_VERTICAL);
        results.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        resultScroll.addView(results);
        resultScroll.setVisibility(View.GONE);
        column.addView(resultScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                resultStripHeight()));

        content = new FrameLayout(this);
        content.setClipChildren(false);
        candidateGrid = null;   // 예전 화면의 격자는 버린다
        candidateGridOpen = false;
        hanjaTarget = null;
        hanjaItems = java.util.Collections.emptyList();
        cjkEnterConfirm = false;   // 새 자판의 엔터 키는 원래 모양이다
        keyboard = new KeyboardView(this);
        keyboardTouching = false;
        // 키가 배치되면(크기·한 손 모드가 바뀔 때) 도구 막대가 묶음 좌우를 따라가는 여백을 다시 맞춘다.
        keyboard.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) applyToolbarEdges();
        });
        keyboard.setListener(this);
        feedback.setHapticView(keyboard);   // 시스템 키보드 진동은 키보드 창으로 울린다
        // 손가락이 자판에 닿아 있는 동안은 선택 편집 칩 때문에 도구 막대 자리가 생기거나 없어지지 않게 한다 (editHoldsSlot).
        // 이벤트는 그대로 자판이 받는다 (false).
        keyboard.setOnTouchListener((v, e) -> {
            onKeyboardTouch(e.getActionMasked());
            return false;
        });
        keyboard.setTheme(theme);
        content.addView(keyboard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        // 그어 쓰기 자취는 자판 위에 겹친 뷰에 그린다 (긋는 동안 자판 전체를 다시 그리지 않게)
        content.addView(keyboard.glideTrailView(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        column.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        floatHandle = buildFloatHandle();
        column.addView(floatHandle);
        // 떠 있는 키보드에서 column 높이가 바뀌면(검색 결과 줄, 패널 전환 등) 화면 위로 넘지 않게 띄운 높이를 다시 맞춘다.
        column.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t == ob - ot) return;
            floatHeightHint = -1;   // 새 높이가 놓였다
            if (floatingApplied && !floatDragging) main.post(this::applyOneHand);
        });
        applySettings();
        // 새 자판 뷰에도 바로 배열을 놓는다 (회전·테마 변경으로 다시 만들 때 onStartInputView 전에 배열이 비어 있지 않게).
        setLayoutKind(layoutKind);
        applyNavigationBarStyle();
        return root;
    }

    /**
     * 하단 바(내비게이션 바) 영역의 색과 아이콘 밝기를 키보드 테마에 맞춘다.
     * 키보드 창은 모든 Android 버전에서 하단 바 뒤까지 그리고(창 자체는 시스템이 늘 화면 아래 끝까지 놓고, 창 장식이 여백을
     * 두지 않게 하는 것은 11 이상은 onCreate의 setDecorFitsSystemWindows, 9~10은 아래의 배치 플래그), 하단 바 자체는 테마에서
     * 투명이다. 하단 바 영역은 입력 뷰의 root가 배경색으로 직접 채운다 (안쪽 여백, applySystemInsets). 떠 있는 키보드에서는 root 배경이
     * 투명이라 하단 바 뒤로 앱이 보인다. 그래서 Android 15에서 지원 중단된 Window.setNavigationBarColor는 쓰지 않는다.
     * 하단 바 색이 투명이면 시스템이 아이콘을 구분하려고 그 위에 거의 불투명한 흰색·검은색 막을 까는데(Android 10 이상의 기본값),
     * 그러면 키보드 배경색이 가려지므로 끈다. 떠 있는 키보드만은 하단 바 뒤가 어떤 색일지 모르는 앱 화면이라 막을 그대로 둔다.
     * 아이콘 밝기는 창 테마(Theme.NewSwipe.Ime)가 시스템 화면 모드만 따르므로, 설정에서 시스템과 다른 화면 모드·키보드 테마를
     * 골랐을 때를 위해 여기서 다시 지정한다. 일부 기기(비보 등)의 하단 바 아이콘 색은 기기에서 확인해야 한다
     * (BUILDING.md '배포 전 기기에서 확인할 것').
     */
    @SuppressWarnings("deprecation")   // Android 9~10에는 WindowInsetsController·setDecorFitsSystemWindows가 없다
    private void applyNavigationBarStyle() {
        if (theme == null || getWindow() == null || getWindow().getWindow() == null) return;
        android.view.Window w = getWindow().getWindow();
        View d = w.getDecorView();
        if (Build.VERSION.SDK_INT >= 29 && w.isNavigationBarContrastEnforced() != floatingApplied) {
            w.setNavigationBarContrastEnforced(floatingApplied);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController c = d.getWindowInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(theme.dark ? 0 : android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        } else {
            // Android 9~10(minSdk 28): 키보드 창은 하단 바 아래까지 놓이고 바 위까지만 내용 인셋을 받는다.
            // LAYOUT_HIDE_NAVIGATION으로 창 장식(decor)이 하단 바 높이를 먹지 않게 해 root가 그 높이만큼 직접 띄운다
            // (하단 바를 숨기는 것이 아니라 배치만 바꾼다).
            int f = d.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            f = theme.dark ? f & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : f | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            if (f != d.getSystemUiVisibility()) d.setSystemUiVisibility(f);
        }
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        windowHidden = false;
        scheduleActiveMeasurement();
        scheduleLanguageTrim();
        floatWindowPx = -1;   // 상태 표시줄·잘린 화면 영역이 앱마다 다를 수 있어 올라올 때마다 한 번 다시 잰다
        boolean entering = floatEnterPending;
        endFloatClose();
        startFloatEnter();
        // 올라오는 움직임이 없으면(onStartInputView 없이 다시 보일 때 등) 내릴 때의 모습이 남지 않게 되돌린다.
        if (!entering && column != null && !floatDragging) {
            root.setTranslationY(0);
            resetFloatPreview();
        }
        updateFloatBack();
        refreshHwToolbar();
        main.removeCallbacks(trimHiddenPanels);
        main.removeCallbacks(releaseWhileHidden);
        main.removeCallbacks(recordIdleMemory);
        applyNavigationBarStyle();
        recheckSystemInsets();
    }

    /**
     * 키보드 창에서 시스템이 가리는 아래쪽(과 옆쪽)만큼 root에 안쪽 여백을 두어, 키를 그 위·안쪽에 놓는다.
     * Gboard·삼성 키보드처럼 키보드 창 자신이 받은 인셋만 기준으로 삼는다:
     * 1) 키보드 창은 시스템이 늘 화면 아래 끝까지 놓는다 (InputMethodService가 창의 아래쪽을 시스템 바에 맞추지 않는다).
     *    그 창이 받은 인셋에는 아래를 가리는 것이 모두 들어 있다: 버튼 탐색의 내비게이션 바, 제스처 탐색의 제스처 핸들,
     *    제스처 탐색에서 시스템이 키보드 창 맨 아래에 직접 그리는 키보드 내비게이션 바(˅·입력기 전환 버튼, captionBar 인셋),
     *    태블릿·폴더블의 작업 표시줄, 제조사가 키보드 창에만 더하는 하단 바(비보 등). 각 종류의 높이 중 가장 큰 값이 가려진 높이다.
     *    창 관리자에게 따로 묻는 값(다른 창 기준의 인셋)과 섞으면 기기에 따라 두 겹으로 더해지거나 모자라므로 쓰지 않는다.
     * 2) 지금 보이는 바만 센다: 앱이 하단 바를 숨긴 몰입 모드나 제스처 핸들을 끈 기기에서는 키보드가 화면 아래 끝까지 내려간다.
     *    시스템이 그리는 키보드 내비게이션 바도 같은 기준(보이는 시스템 바)으로 높이를 정한다.
     * 3) 시스템이 키보드 창 위에 실제로 그린 키보드 내비게이션 바(NavigationBarFrame)보다는 항상 높이 띄운다 (인셋 값이 어긋나도).
     * 4) 창 장식 등 root의 부모가 이미 비운 만큼은 뺀다. 창 장식이 시스템 바 높이를 스스로 비우는 경우(Android 15에서
     *    edge-to-edge 강제가 꺼진 창 등)에도 여백이 두 겹이 되지 않는다.
     * 5) 키보드 창이 받은 인셋이 탐색 방법을 바꾸기 전의 옛 값일 때가 있다: 시스템은 숨은 창에 인셋 변경을 보내지 않아,
     *    내려가 있는 동안 탐색 방법을 바꾸면 다음에 올라올 때 옛 값으로 놓이고, 그 뒤로 새 값이 오지 않으면 그 한 번 동안
     *    높이가 옛 탐색 방법대로 남는다 (닫았다 열면 맞는다). 그래서 창 관리자가 지금 계산하는 값(refreshServerInsets)과
     *    탐색 방법(제스처인지)을 견주어, 다르면 키보드 창 인셋의 내비게이션 바 높이 대신 창 관리자 값을 쓴다.
     *    키보드 창이 직접 정하는 키보드 내비게이션 바(captionBar)는 그대로 쓰고, 옛 인셋으로 높이를 정한
     *    NavigationBarFrame은 이때 보지 않는다. 높이를 바꾸면 창 크기가 바뀌어 키보드 창도 새 인셋을 받아 다시 맞는다.
     * 6) 탐색 방법은 같아도 하단 바가 숨어 있던 때(화면을 돌려 하단 바를 다시 그리는 동안 등)의 옛 값(0)이 남아
     *    키가 하단 바에 가려질 때가 있다 (#250). 받은 값이 0인데
     *    버튼 탐색의 하단 바가 창을 실제로 덮고 있을 때만 덮인 만큼 띄운다 (BottomInset). 5)처럼 새 인셋이 오면 그 값으로 돌아간다.
     * 옆쪽: 버튼 탐색의 가로 모드에서 옆에 붙은 내비게이션 바는 시스템이 창을 그 안쪽에 놓아 인셋이 0이다.
     * 카메라 구멍처럼 잘린 화면(displayCutout)은 보지 않는다: 폴더블 등에서 가로 모드의 잘린 화면 인셋이 크게 와
     * 키보드 한쪽에 넓은 빈 띠가 생겼다. 원래처럼 잘린 화면은 무시한다.
     * 부르는 때: 인셋이 올 때, 레이아웃이 끝날 때(값이 바뀐 경우만 다시 놓는다), 키보드가 올라올 때와 그 뒤 잠시 동안,
     * 화면 설정이 바뀔 때와 그 뒤 잠시 동안 (recheckSystemInsets).
     */
    @SuppressWarnings("deprecation")   // Android 9~10에는 WindowInsets.Type이 없다
    private void applySystemInsets() {
        if (root == null) return;
        WindowInsets insets = root.getRootWindowInsets();   // 부모가 먼저 쓰기 전의, 키보드 창이 받은 그대로의 인셋
        if (insets == null) return;   // 아직 창에 붙지 않았다
        int left, right, bottom;
        boolean stale = false;
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.tappableElement());
            left = bars.left;
            right = bars.right;
            bottom = bars.bottom;
            stale = serverNavBottom >= 0 && serverGesture != gestureNavigation(insets);
            if (stale) {
                bottom = Math.max(serverNavBottom, insets.getInsets(WindowInsets.Type.captionBar()).bottom);
            }
        } else {
            left = insets.getSystemWindowInsetLeft();
            right = insets.getSystemWindowInsetRight();
            bottom = insets.getSystemWindowInsetBottom();
        }
        View decor = getWindow() != null && getWindow().getWindow() != null
                ? getWindow().getWindow().peekDecorView() : null;
        if (!stale) {
            bottom = Math.max(bottom, imeNavBarFrameHeight(decor));
            if (bottom == 0 && serverNavBottom > 0 && decor != null) {
                decor.getLocationOnScreen(decorLoc);
                bottom = BottomInset.orCovered(bottom, serverNavBottom, serverGesture,
                        decorLoc[1] + decor.getHeight(), serverScreenBottom);
            }
        }
        // 부모가 이미 비운 만큼 (안쪽 여백·바깥 여백)
        View child = root;
        android.view.ViewParent p = root.getParent();
        while (p instanceof View) {
            View parent = (View) p;
            ViewGroup.LayoutParams lp = child.getLayoutParams();
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) lp;
                left -= m.leftMargin;
                right -= m.rightMargin;
                bottom -= m.bottomMargin;
            }
            left -= parent.getPaddingLeft();
            right -= parent.getPaddingRight();
            bottom -= parent.getPaddingBottom();
            if (parent == decor) break;
            child = parent;
            p = parent.getParent();
        }
        left = Math.max(0, left);
        right = Math.max(0, right);
        bottom = Math.max(0, bottom);
        if (root.getPaddingLeft() == left && root.getPaddingRight() == right && root.getPaddingBottom() == bottom) return;
        root.setPadding(left, 0, right, bottom);
        if (floatingApplied) applyOneHand();   // 띄울 수 있는 높이가 바뀌었다
    }

    /** 창 관리자가 마지막으로 계산해 준 내비게이션 바·작업 표시줄 높이 (-1 = 모른다, Android 9~10)와 그때의 탐색 방법. */
    private int serverNavBottom = -1;
    private boolean serverGesture;
    /** 그때의 화면 아래 끝 (화면 좌표). serverNavBottom은 여기서부터 잰 높이다. */
    private int serverScreenBottom;
    private final int[] decorLoc = new int[2];

    /**
     * 창 관리자에게 지금의 시스템 바 상태를 새로 묻는다 (프로세스 사이 호출이라 인셋이 올 때·올라올 때 등에만 부른다).
     * 이 값은 키보드 창 기준이 아니어서(키보드 내비게이션 바·키보드 창에만 붙는 영역이 빠진다) 높이로 바로 쓰지 않고,
     * 키보드 창 인셋이 옛 값인지 가리는 데 쓴다 (applySystemInsets 5·6).
     */
    private void refreshServerInsets() {
        serverNavBottom = -1;
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            android.view.WindowManager wm = getWindow() != null && getWindow().getWindow() != null
                    ? getWindow().getWindow().getWindowManager() : null;
            if (wm == null) wm = getSystemService(android.view.WindowManager.class);
            if (wm == null) return;
            android.view.WindowMetrics metrics = wm.getCurrentWindowMetrics();
            WindowInsets w = metrics.getWindowInsets();
            serverScreenBottom = metrics.getBounds().bottom;
            serverNavBottom = w.getInsets(WindowInsets.Type.navigationBars() | WindowInsets.Type.tappableElement()).bottom;
            serverGesture = gestureNavigation(w);
        } catch (RuntimeException e) {
            serverNavBottom = -1;
        }
    }

    /**
     * 제스처 탐색인지: 제스처 탐색은 화면 왼쪽·오른쪽 가장자리에 뒤로 가기 손짓 영역이 있고, 버튼 탐색에는 없다.
     * 가로 모드에서 옆에 붙은 버튼 탐색 바도 그쪽 손짓 영역으로 함께 들어오므로, 바 자리(mandatorySystemGestures)보다 넓을 때만 센다.
     * 키보드 창에만 붙는 하단 영역과 상관없이 탐색 방법만 보여 주는 신호다.
     */
    private static boolean gestureNavigation(WindowInsets insets) {
        if (Build.VERSION.SDK_INT < 30) return false;
        android.graphics.Insets g = insets.getInsets(WindowInsets.Type.systemGestures());
        android.graphics.Insets bar = insets.getInsets(WindowInsets.Type.mandatorySystemGestures());
        return g.left > bar.left || g.right > bar.right;
    }

    /**
     * 지금 바로, 그리고 잠시 뒤 몇 번 더 하단 바 자리를 다시 맞춘다. 탐색 방법·화면이 바뀐 직후에는 시스템 UI가
     * 새 하단 바를 늦게 놓아, 키보드가 올라온 뒤에야 값이 바뀌기도 한다. 키보드가 내려가면 남은 확인은 버린다.
     * 화면을 돌리면 시스템이 하단 바를 새로 그리는 것을 길면 2초까지 기다리므로, 마지막 확인은 그 뒤에 한다 (#250).
     */
    private void recheckSystemInsets() {
        main.removeCallbacks(systemInsetsRecheck);
        systemInsetsRechecks = 0;
        systemInsetsRecheck.run();
    }

    private static final long[] SYSTEM_INSETS_RECHECK_MS = {150, 500, 1200, 1200};   // 앞 확인부터 잰 간격
    private int systemInsetsRechecks;
    private final Runnable systemInsetsRecheck = new Runnable() {
        @Override
        public void run() {
            if (root == null) return;
            refreshServerInsets();
            applySystemInsets();
            root.requestApplyInsets();   // 창이 받아 둔 최신 인셋을 다시 받는다
            if (!windowHidden && systemInsetsRechecks < SYSTEM_INSETS_RECHECK_MS.length) {
                main.postDelayed(this, SYSTEM_INSETS_RECHECK_MS[systemInsetsRechecks++]);
            }
        }
    };

    /**
     * 시스템이 키보드 창 맨 아래에 직접 붙여 그리는 키보드 내비게이션 바(NavigationBarFrame)의 높이. 없거나 숨겨졌으면 0.
     * 이 뷰는 키보드 창 decor의 바로 아래 자식으로 붙고 id가 없어 클래스 이름으로 찾는다.
     */
    private int imeNavBarFrameHeight(View decor) {
        if (!(decor instanceof ViewGroup)) return 0;
        ViewGroup g = (ViewGroup) decor;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c != root && "NavigationBarFrame".equals(c.getClass().getSimpleName())) {
                return c.getVisibility() == View.VISIBLE ? c.getHeight() : 0;
            }
        }
        return 0;
    }

    /**
     * 키보드 내비게이션 바는 인셋과 따로 나타나거나 높이가 바뀔 수 있고, 창 장식의 여백도 인셋이 온 뒤에 놓인다.
     * 레이아웃이 끝날 때마다 다시 맞춘다 (창 관리자에 묻지 않는 가벼운 계산이고, 값이 같으면 아무것도 바꾸지 않는다).
     */
    private final android.view.ViewTreeObserver.OnGlobalLayoutListener systemInsetsWatcher = this::applySystemInsets;

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        L.init(this);   // 기기 언어나 앱별 언어가 바뀌었을 수 있다
        floatWindowPx = -1;   // 화면 크기·방향이 바뀌었을 수 있다
        recheckSystemInsets();   // 폴더블을 접고 펴거나 화면을 돌리거나 탐색 방법을 바꾸면 하단 바 자리가 달라진다
        hwKeyboardConnected = findHwKeyboard();   // 외장 키보드를 연결하거나 뺐다
        if (!hwKeyboardConnected) hwTyping = false;
        updateInputViewShown();
        refreshHwToolbar();
    }

    @Override
    public void onWindowHidden() {
        super.onWindowHidden();
        main.removeCallbacks(recordActiveMemory);
        main.removeCallbacks(recordSettledMemory);
        main.removeCallbacks(trimLanguages);
        windowHidden = true;
        hiddenSession++;
        main.removeCallbacks(trimPanels);
        main.removeCallbacks(trimHiddenPanels);
        main.postDelayed(trimHiddenPanels, PANEL_DELAY_MS);
        // 진행 중인 움직임은 멈추되 모습은 그대로 둔다: 창은 이 뒤에도 시스템의 내리는 움직임으로 잠깐 더 그려지므로,
        // 여기서 카드를 되돌리면 사라졌던 카드가 다시 보이며 한 번 더 내려간다. 모습은 다음에 올라올 때 되돌린다.
        stopFloatAnimations();
        updateFloatBack();
        hwFullKeyboard = false;   // 다음에 올라올 때는 다시 도구 막대만 보인다
        main.removeCallbacks(systemInsetsRecheck);
        main.removeCallbacks(suggestRunnable);
        main.removeCallbacks(releaseWhileHidden);
        main.postDelayed(releaseWhileHidden, RELEASE_DELAY_MS);
    }

    private SwipeStrip buildToolbar() {
        SwipeStrip bar = new SwipeStrip(this);
        bar.setListener(new SwipeStrip.Listener() {
            @Override
            public void onSwipe(int dir) {
                onToolbarSwipe(dir);
            }

            @Override
            public boolean isDrag(int dir) {
                return panel == PANEL_KEYBOARD && SwipeAction.CURSOR_MOVE.equals(toolbarAction(dir));
            }

            @Override
            public void onDragStart(int dir, float x, float y) {
                startToolbarDrag(ToolbarSwipes.BAR, x, y);
            }

            @Override
            public void onDragMove(float x, float y) {
                moveToolbarDrag(x, y);
            }

            @Override
            public boolean hasLongPress() {
                return panel == PANEL_KEYBOARD && !SwipeAction.NONE.equals(toolbarLongPressAction(ToolbarSwipes.BAR));
            }

            @Override
            public boolean onLongPress(float x, float y) {
                return onToolbarLongPress(ToolbarSwipes.BAR, x, y);
            }

            @Override
            public void onLongDrag(float x, float y) {
                moveToolbarLongDrag(x, y);
            }

            @Override
            public void onLongEnd(boolean cancelled) {
                endToolbarLongDrag(cancelled);
            }
        });
        bar.setGravity(Gravity.CENTER_VERTICAL);
        // 좌우 여백은 applySettings에서 자판의 좌우 여백과 같게 맞춘다.
        clipboardButton = toolButton(Icons.CLIPBOARD, L.t("클립보드", "Clipboard"), v -> showPanel(PANEL_CLIPBOARD));
        bar.addView(clipboardButton);
        emojiButton = toolButton(Icons.EMOJI, L.t("이모지", "Emoji"), v -> showPanel(PANEL_EMOJI));
        bar.addView(emojiButton);
        voiceButton = toolButton(Icons.MIC, L.t("음성 입력", "Voice input"), v -> startVoiceInput());
        bar.addView(voiceButton);
        undoButton = toolButton(Icons.UNDO, L.t("실행 취소", "Undo"), v -> undo());
        bar.addView(undoButton);
        textEditButton = toolButton(Icons.TEXT_EDIT, L.t("텍스트 편집", "Text editing"), v -> toggleTextEdit());
        bar.addView(textEditButton);
        // 번역 버튼 (온라인 기능)
        translateButton = toolButton(Icons.TRANSLATE, L.t("번역", "Translate"), v -> toggleTranslate());
        bar.addView(translateButton);
        // 이미지 검색 버튼 (온라인 기능)
        imageSearchButton = toolButton(Icons.IMAGE_SEARCH, L.t("이미지 검색", "Image search"), v -> toggleImageSearch());
        bar.addView(imageSearchButton);
        // 한자 버튼: 기본은 꺼짐. 한자 팩이 없으면 음성 입력 버튼처럼 도구 막대에서 안내한다.
        hanjaButton = toolButton(Icons.HANJA, L.t("한자 변환", "Convert to Hanja"), v -> toggleHanja());
        bar.addView(hanjaButton);
        toolSpacer = new View(this);
        bar.addView(toolSpacer, new LinearLayout.LayoutParams(0, 1, 1f));
        // 방금 복사한 내용 칩은 빈 공간 자리에 뜬다 (도구 버튼은 그대로 둔다).
        clipChipSlot = buildClipChipSlot();
        bar.addView(clipChipSlot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        // 추천 단어는 왼쪽 버튼들 오른쪽에 뜬다. 추천이 있으면 빈 공간 대신 이 영역을 쓰고 오른쪽 버튼들은 접는다.
        suggestBar = buildSuggestBar();
        suggestBar.setVisibility(View.GONE);
        bar.addView(suggestBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        // 일본어·중국어·한자 변환 후보도 같은 자리에 뜬다 (막대 전체를 쓴다).
        // 그 언어를 처음 쓸 때 만든다 (ensureCandidateBar): 쓰지 않는 사람은 뷰를 만들지 않는다.
        candidateBar = null;
        // 글자를 선택하면 같은 자리에 편집 칩(잘라내기·복사·붙여넣기·전체 선택)이 뜬다.
        editBar = buildEditBar();
        bar.addView(editBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        // 자동 완성 칩도 같은 자리에 뜬다 (추천 단어와 함께 뜨면 칩이 먼저).
        autofillBar = autofill != null ? autofill.createBar(theme) : null;
        if (autofillBar != null) {
            bar.addView(autofillBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        oneHandButton = toolButton(Icons.ONE_HAND, L.t("한 손 모드", "One-handed mode"), v -> toggleOneHand());
        bar.addView(oneHandButton);
        floatButton = toolButton(Icons.FLOAT, L.t("떠 있는 키보드", "Floating keyboard"), v -> toggleFloat());
        bar.addView(floatButton);
        settingsButton = toolButton(Icons.SETTINGS, L.t("설정", "Settings"), v -> openSettings());
        bar.addView(settingsButton);
        hideButton = toolButton(Icons.HIDE, L.t("키보드 숨기기", "Hide keyboard"), v -> onHideButton());
        bar.addView(hideButton);
        // 버튼을 위·아래·왼쪽·오른쪽으로 밀면 정해 둔 기능을 실행한다 (기본: 클립보드 위 = 복사·아래 = 붙여넣기,
        // 이모지 아래 = 최근 이모지, 실행 취소 아래 = 다시 실행, 한 손 모드 왼쪽·오른쪽 = 그쪽 한 손 모드).
        attachToolSwipe(clipboardButton, ToolbarSwipes.CLIPBOARD);
        attachToolSwipe(emojiButton, ToolbarSwipes.EMOJI);
        attachToolSwipe(voiceButton, ToolbarSwipes.VOICE);
        attachToolSwipe(undoButton, ToolbarSwipes.UNDO);
        attachToolSwipe(settingsButton, ToolbarSwipes.SETTINGS);
        attachToolSwipe(hideButton, ToolbarSwipes.HIDE);
        attachToolSwipe(oneHandButton, ToolbarSwipes.ONE_HAND);
        attachToolSwipe(floatButton, ToolbarSwipes.FLOAT);
        attachToolSwipe(textEditButton, ToolbarSwipes.TEXT_EDIT);
        attachToolSwipe(translateButton, ToolbarSwipes.TRANSLATE);
        attachToolSwipe(imageSearchButton, ToolbarSwipes.IMAGE_SEARCH);
        attachToolSwipe(hanjaButton, ToolbarSwipes.HANJA);
        // 기능이 있는 방향은 버튼이 처리하고, 없는 방향은 도구 막대를 그 방향으로 민 것으로 본다.
        // 자동 완성 칩 줄은 좌우로 밀어 스크롤하므로, 그 줄 위의 좌우 밀기는 도구 막대가 가로채지 않는다.
        bar.setSwipeOwner((v, dir) -> v == autofillBar || v == candidateBar
                ? dir == Key.SWIPE_LEFT || dir == Key.SWIPE_RIGHT
                : !SwipeAction.NONE.equals(toolButtonAction(toolSlotOf(v), dir)));
        return bar;
    }

    private View toolButtonOf(String id) {
        switch (id) {
            case ToolbarButtons.CLIPBOARD: return clipboardButton;
            case ToolbarButtons.EMOJI: return emojiButton;
            case ToolbarButtons.VOICE: return voiceButton;
            case ToolbarButtons.UNDO: return undoButton;
            case ToolbarButtons.SETTINGS: return settingsButton;
            case ToolbarButtons.ONE_HAND: return oneHandButton;
            case ToolbarButtons.FLOAT: return floatButton;
            case ToolbarButtons.TEXT_EDIT: return textEditButton;
            case ToolbarButtons.TRANSLATE: return translateButton;
            case ToolbarButtons.IMAGE_SEARCH: return imageSearchButton;
            case ToolbarButtons.HANJA: return hanjaButton;
            default: return hideButton;
        }
    }

    /**
     * 설정의 배치대로 버튼을 다시 놓는다: 왼쪽 버튼들, 빈 공간과 추천 단어 자리, 오른쪽 버튼들.
     * 버튼 객체는 그대로 두고 자리만 옮기므로 밀기 기능도 그대로 따라간다.
     */
    private void arrangeToolbar() {
        if (toolbar == null) return;
        String[][] order = prefs.toolOrder();
        if (toolOrder != null && java.util.Arrays.deepEquals(order, toolOrder)) return;
        toolOrder = order;
        for (String id : ToolbarButtons.ALL) toolbar.removeView(toolButtonOf(id));
        toolbar.removeView(toolSpacer);
        toolbar.removeView(clipChipSlot);
        toolbar.removeView(suggestBar);
        if (candidateBar != null) toolbar.removeView(candidateBar);
        toolbar.removeView(editBar);
        if (autofillBar != null) toolbar.removeView(autofillBar);
        for (String id : order[0]) toolbar.addView(toolButtonOf(id));
        toolbar.addView(toolSpacer, new LinearLayout.LayoutParams(0, 1, 1f));
        toolbar.addView(clipChipSlot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        toolbar.addView(suggestBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        if (candidateBar != null) {
            toolbar.addView(candidateBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        toolbar.addView(editBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        if (autofillBar != null) {
            toolbar.addView(autofillBar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        for (String id : order[1]) toolbar.addView(toolButtonOf(id));
        refreshToolbarVisibility();
    }

    private void attachToolSwipe(View button, int slot) {
        SwipeVertical.Drag drag = new SwipeVertical.Drag() {
            @Override
            public boolean isDrag(int dir) {
                return panel == PANEL_KEYBOARD && SwipeAction.CURSOR_MOVE.equals(toolButtonAction(slot, dir));
            }

            @Override
            public void start(int dir, float x, float y) {
                startToolbarDrag(slot, x, y);
            }

            @Override
            public void move(float x, float y) {
                moveToolbarDrag(x, y);
            }
        };
        SwipeVertical.attachFourWay(button, dir -> !SwipeAction.NONE.equals(toolButtonAction(slot, dir)),
                () -> Ui.dp(this, prefs.fnSwipeThresholdDp()),
                dir -> {
                    feedback.onToolbar();
                    String action = toolButtonAction(slot, dir);
                    // 한 손 모드 버튼의 기본 좌우 밀기는 그쪽 한 손 모드로 바꾼다 (이미 그쪽이어도 끄지 않는다).
                    if (slot == ToolbarSwipes.ONE_HAND && dir == Key.SWIPE_LEFT && SwipeAction.ONE_HAND_LEFT.equals(action)) {
                        setOneHand(Prefs.ONE_HAND_LEFT);
                    } else if (slot == ToolbarSwipes.ONE_HAND && dir == Key.SWIPE_RIGHT
                            && SwipeAction.ONE_HAND_RIGHT.equals(action)) {
                        setOneHand(Prefs.ONE_HAND_RIGHT);
                    } else {
                        onKeyFunction(null, action);
                    }
                }, drag, new SwipeVertical.Hold() {
                    // 길게 누르기: 정한 기능이 있을 때만 기다린다 (기능키와 같은 시간). 없으면 버튼은 예전처럼 누르기만 받는다.
                    @Override
                    public int delayMs() {
                        return panel == PANEL_KEYBOARD && !SwipeAction.NONE.equals(toolbarLongPressAction(slot))
                                ? prefs.deletePressMs() : 0;
                    }

                    @Override
                    public boolean fire(float x, float y) {
                        return onToolbarLongPress(slot, x, y);
                    }

                    @Override
                    public void move(float x, float y) {
                        moveToolbarLongDrag(x, y);
                    }

                    @Override
                    public void end(boolean cancelled) {
                        endToolbarLongDrag(cancelled);
                    }
                });
    }

    /** 도구 막대(칸 BAR)나 버튼에서 끌어 쓰는 '커서 자유 이동': 어느 칸의 방향 설정을 따르는지와 기준점. */
    private int toolDragSlot;
    private float toolDragX, toolDragY;
    private boolean toolDragStarted;

    private void startToolbarDrag(int slot, float x, float y) {
        toolDragSlot = slot;
        toolDragX = x;
        toolDragY = y;
        toolDragStarted = false;
        feedback.onToolbar();
    }

    /** 스페이스바와 같은 거리·속도로, 정한 축(좌우는 글자, 위아래는 줄)만 커서를 움직인다. */
    private void moveToolbarDrag(float x, float y) {
        boolean curH = toolbarSwipes.cursorH(toolDragSlot), curV = toolbarSwipes.cursorV(toolDragSlot);
        float stepX = keyboard.cursorStepX(), stepY = keyboard.cursorStepY();
        float d = x - toolDragX, dv = y - toolDragY;
        if (!toolDragStarted && ((curH && Math.abs(d) >= stepX) || (curV && Math.abs(dv) >= stepY))) {
            toolDragStarted = true;
            onCursorStart();
        }
        while (curH && Math.abs(d) >= stepX) {
            int dir = d > 0 ? 1 : -1;
            onCursorMove(dir);
            toolDragX += dir * stepX;
            d = x - toolDragX;
        }
        while (curV && Math.abs(dv) >= stepY) {
            int dir = dv > 0 ? 1 : -1;
            onCursorMoveVertical(dir);
            toolDragY += dir * stepY;
            dv = y - toolDragY;
        }
    }

    /**
     * 도구 막대 빈 공간(칸 BAR)과 버튼마다 길게 누를 때 실행할 기능 (ToolbarSwipes.LONG_PRESS). 도구 막대를 누를 때마다 묻기
     * 때문에 설정을 적용할 때 한 번 읽어 둔다 (밀기 표 toolbarSwipes와 같다).
     */
    private String[] toolLongPress = new String[0];

    private String[] loadToolLongPress() {
        String[] t = new String[ToolbarSwipes.LONG_PRESS.slotCount()];
        for (int i = 0; i < t.length; i++) t[i] = ToolbarSwipes.LONG_PRESS.get(prefs, i, ToolbarSwipes.LONG);
        return t;
    }

    private String toolbarLongPressAction(int slot) {
        return slot >= 0 && slot < toolLongPress.length ? toolLongPress[slot] : SwipeAction.NONE;
    }

    /** 도구 막대 '길게 누른 뒤 밀어 기능 실행'의 칸마다 네 방향 기능 ([칸][Key.SWIPE_*]). */
    private String[][] toolLongSwipes = new String[0][];

    /** 도구 막대를 길게 누른 뒤 미는 중의 기준점 ('밀어서 선택'·'밀어 기능 실행'). */
    private float toolLongX, toolLongY;
    /** '밀어 기능 실행'으로 길게 누른 칸 (아니면 -1: 밀어서 선택이거나 미는 중이 아니다)과 지금 민 방향의 기능 (없으면 null). */
    private int toolLongSwipeSlot = -1;
    private String toolLongSwipeAction;

    /**
     * 도구 막대 빈 공간이나 버튼을 길게 눌렀다: 정한 기능을 실행한다. 밀어서 선택·밀어 기능 실행이면 손을 떼지 않고 밀도록
     * true를 돌려준다 (그 뒤는 moveToolbarLongDrag·endToolbarLongDrag).
     */
    private boolean onToolbarLongPress(int slot, float x, float y) {
        if (panel != PANEL_KEYBOARD) return false;
        String action = toolbarLongPressAction(slot);
        if (SwipeAction.NONE.equals(action)) return false;
        feedback.onToolbar();
        if (!SwipeAction.longPressMode(action)) {
            onKeyFunction(null, action);
            return false;
        }
        boolean swipe = SwipeAction.LONG_SWIPE.equals(action);
        toolLongSwipeSlot = swipe ? slot : -1;
        toolLongSwipeAction = null;
        toolLongX = x;
        toolLongY = y;
        if (!swipe) onSelectStart();
        return true;
    }

    /**
     * 도구 막대를 길게 누른 뒤 밀기. 밀어서 선택이면 스페이스바와 같은 거리로, 좌우는 글자·위아래는 줄 단위로 고른다.
     * 밀어 기능 실행이면 '기능키 미는 거리'를 넘게 민 방향의 기능을 골라 두고 손을 뗄 때 실행한다.
     */
    private void moveToolbarLongDrag(float x, float y) {
        float dx = x - toolLongX, dy = y - toolLongY;
        if (toolLongSwipeSlot >= 0) {
            String a = null;
            if (Math.max(Math.abs(dx), Math.abs(dy)) > Ui.dp(this, prefs.fnSwipeThresholdDp())
                    && toolLongSwipeSlot < toolLongSwipes.length) {
                int dir = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? Key.SWIPE_RIGHT : Key.SWIPE_LEFT)
                        : (dy > 0 ? Key.SWIPE_DOWN : Key.SWIPE_UP);
                a = toolLongSwipes[toolLongSwipeSlot][dir];
            }
            toolLongSwipeAction = a == null || SwipeAction.NONE.equals(a) ? null : a;
            return;
        }
        float stepX = keyboard.cursorStepX(), stepY = keyboard.cursorStepY();
        while (Math.abs(x - toolLongX) >= stepX) {
            int dir = x > toolLongX ? 1 : -1;
            onSelectMove(dir);
            toolLongX += dir * stepX;
        }
        while (Math.abs(y - toolLongY) >= stepY) {
            int dir = y > toolLongY ? 1 : -1;
            onSelectMoveVertical(dir);
            toolLongY += dir * stepY;
        }
    }

    /** 도구 막대를 길게 누른 뒤 손을 뗐다: 밀어 기능 실행이면 민 방향의 기능을 실행한다 (취소면 하지 않는다). */
    private void endToolbarLongDrag(boolean cancelled) {
        String action = toolLongSwipeSlot >= 0 && !cancelled ? toolLongSwipeAction : null;
        toolLongSwipeSlot = -1;
        toolLongSwipeAction = null;
        if (action != null && panel == PANEL_KEYBOARD) {
            feedback.onToolbar();
            onKeyFunction(null, action);
        }
    }

    /** 도구 막대 버튼에 해당하는 칸 (ToolbarSwipes). 버튼이 아니면 -1. */
    private int toolSlotOf(View v) {
        if (v == clipboardButton) return ToolbarSwipes.CLIPBOARD;
        if (v == emojiButton) return ToolbarSwipes.EMOJI;
        if (v == voiceButton) return ToolbarSwipes.VOICE;
        if (v == undoButton) return ToolbarSwipes.UNDO;
        if (v == settingsButton) return ToolbarSwipes.SETTINGS;
        if (v == hideButton) return ToolbarSwipes.HIDE;
        if (v == oneHandButton) return ToolbarSwipes.ONE_HAND;
        if (v == floatButton) return ToolbarSwipes.FLOAT;
        if (v == textEditButton) return ToolbarSwipes.TEXT_EDIT;
        if (v == translateButton) return ToolbarSwipes.TRANSLATE;
        if (v == imageSearchButton) return ToolbarSwipes.IMAGE_SEARCH;
        if (v == hanjaButton) return ToolbarSwipes.HANJA;
        return -1;
    }

    /** 도구 막대 버튼을 이 방향으로 밀 때 실행할 기능. */
    private String toolButtonAction(int slot, int dir) {
        if (slot < 0) return SwipeAction.NONE;
        return toolbarSwipes.action(slot, dir);
    }

    /** 도구 막대 자체를 이 방향으로 밀 때 실행할 기능. */
    private String toolbarAction(int dir) {
        return toolbarSwipes.action(ToolbarSwipes.BAR, dir);
    }

    private IconButton toolButton(int icon, String desc, View.OnClickListener l) {
        IconButton b = new IconButton(this, icon, theme.text, theme.keyPressed, desc);
        b.setOnClickListener(v -> {
            feedback.onToolbar();
            l.onClick(v);
        });
        // 아이콘보다 조금 넓게만 잡아, 버튼이 많아도 추천이 쓸 공간이 넉넉하게 남게 한다. 폭은 sizeToolbar()가 설정의 버튼 크기에 맞춘다.
        b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 40), toolbarHeight));
        return b;
    }

    /** 설정의 '도구 막대 높이'(%)를 px로. 100%가 40dp. 한 손 모드·떠 있는 키보드에서는 키 높이 비율만큼 줄이고 키운다. */
    private int toolbarHeightPx() {
        return Math.round(Ui.dp(this, 40) * padPrefs().toolbarHeight() / 100f * toolbarScale());
    }

    /**
     * 한 손 모드·떠 있는 키보드에서 도구 막대(높이·버튼·아이콘·추천 글자)를 키 높이와 같은 비율로 맞춘다
     * (키 글자를 줄이는 비율과 같다). 그 밖에는 1.
     */
    private float toolbarScale() {
        if (prefs == null) return 1f;
        String side = activeOneHand();
        if (Prefs.ONE_HAND_FLOAT.equals(side)) return floatHeightPct() / 100f;
        if (!Prefs.ONE_HAND_OFF.equals(side)) return prefs.profileView(profile()).oneHandHeightForProfile() / 100f;
        return 1f;
    }

    /**
     * 한 손 모드·떠 있는 키보드에서 도구 막대 버튼의 폭을 자판 폭과 같은 비율로 맞춘다 (높이는 toolbarScale이 키 높이 비율로).
     * 그 밖에는 1.
     */
    private float toolbarWidthScale() {
        if (prefs == null) return 1f;
        String side = activeOneHand();
        if (Prefs.ONE_HAND_FLOAT.equals(side)) return floatWidthPct() / 100f;
        if (!Prefs.ONE_HAND_OFF.equals(side)) return prefs.profileView(profile()).oneHandWidthForProfile() / 100f;
        return 1f;
    }

    /**
     * 도구 막대 높이와 도구 버튼 크기를 설정값으로 맞춘다. 둘은 따로 정한다: 막대 높이는 줄의 높이(터치 영역)만,
     * 버튼 크기는 버튼의 폭과 아이콘 크기를 바꾼다 (기본 폭 40dp, 아이콘 22dp). 아이콘은 막대보다 커지지 않는다 (IconButton이 70%로 제한).
     */
    private void sizeToolbar() {
        toolbarHeight = toolbarHeightPx();
        // 도구 막대 영역의 위·아래 여백: 막대 자리를 그만큼 높이고 안쪽 여백으로 둔다 (막대 자체의 높이는 그대로).
        barPadTop = Ui.dp(this, padPrefs().areaPadDp(0, Prefs.SIDE_TOP));
        barPadBottom = Ui.dp(this, padPrefs().areaPadDp(0, Prefs.SIDE_BOTTOM));
        topSlot.setPadding(topSlot.getPaddingLeft(), barPadTop, topSlot.getPaddingRight(), barPadBottom);
        setHeight(topSlot, barSlotHeight());
        dropStalePanels();
        // 한 손 모드·떠 있는 키보드: 버튼 높이(막대 높이)는 키 높이 비율로, 버튼 폭은 자판 폭 비율로 따로 줄고 커진다.
        // 아이콘은 버튼 안에 들어가도록 두 비율 가운데 작은 쪽을 따른다.
        float barScale = toolbarScale(), widthScale = toolbarWidthScale();
        float size = prefs.toolButtonSize() / 100f;
        int width = Math.round(Ui.dp(this, 40) * size * widthScale);
        for (TextView t : suggestViews) {
            if (t != null) t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16 * barScale);   // 같은 크기면 아무 일도 하지 않는다
        }
        float icon = Ui.dp(this, 22) * size * Math.min(barScale, widthScale);
        // 버튼마다 자동 완성 칩과 같은 모양의 칩 배경을 씌운다 (IconButton.setToolbarStyle).
        int chipH = Ui.chipHeight(this, toolbarHeight);
        for (String id : ToolbarButtons.ALL) {
            View v = toolButtonOf(id);
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp != null && (lp.width != width || lp.height != toolbarHeight)) {
                lp.width = width;
                lp.height = toolbarHeight;
                v.setLayoutParams(lp);
            }
            ((IconButton) v).setIconSize(icon);
            ((IconButton) v).setToolbarStyle(theme, toolbarHeight);
        }
        sizeTranslateBar();
        if (searchBar != null) {
            searchBack.setToolbarStyle(theme, toolbarHeight);
            ViewGroup.LayoutParams lp = searchPill.getLayoutParams();
            if (lp.height != chipH) {
                lp.height = chipH;
                searchPill.setLayoutParams(lp);
            }
        }
        if (editBar != null) {
            LinearLayout row = (LinearLayout) editBar.getChildAt(0);
            for (int i = 0; i < row.getChildCount(); i++) {
                ViewGroup.LayoutParams lp = row.getChildAt(i).getLayoutParams();
                if (lp.height != chipH) {
                    lp.height = chipH;
                    row.getChildAt(i).setLayoutParams(lp);
                }
            }
        }
    }

    /**
     * 도구 막대(추천 단어·검색창 자리)를 자판 위 또는 아래에 놓는다. 검색 중에는 검색창과 결과가 자판 위에 있어야 하므로
     * 설정과 관계없이 위에 둔다.
     */
    private void placeTopSlot() {
        if (column == null || topSlot == null) return;
        boolean bottom = prefs.toolbarBottom() && !barShown();
        int at = column.indexOfChild(topSlot);
        if (bottom ? at == column.getChildCount() - 1 : at == 0) return;
        ViewGroup.LayoutParams lp = topSlot.getLayoutParams();
        column.removeView(topSlot);
        if (bottom) column.addView(topSlot, lp);
        else column.addView(topSlot, 0, lp);
    }

    /** 도구 막대 영역의 위·아래 여백 (px). */
    private int barPadTop, barPadBottom;

    /** 도구 막대 자리의 전체 높이: 막대 + 도구 막대 영역의 위·아래 여백. 이모지·클립보드 창은 이 자리까지 덮는다. */
    private int barSlotHeight() {
        return toolbarHeight + barPadTop + barPadBottom;
    }

    /** 추천 단어 앞의 빈 칸. 분리 키보드에서는 남는 폭을 모두 가져 추천 단어 세 개가 오른쪽 끝에 붙는다. */
    private View suggestLead;

    /** 방금 복사한 내용 칩의 자리 (많이 지운 뒤의 되돌리기 칩도 이 칩으로 보인다). 칩은 도구 막대 한가운데에 뜨고(버튼에 밀릴 때만 비켜 간다) 내용이 길면 줄어든다. */
    private ClipChip.Slot buildClipChipSlot() {
        ClipChip.Slot slot = new ClipChip.Slot(this);
        slot.setVisibility(View.GONE);
        clipChip = new ClipChip(this, theme.text, theme.hint, theme.key, theme.keyPressed);
        Neu.apply(clipChip, theme, theme.key, Ui.chipRadius(this));
        if (theme.metro) clipChip.setPressedInk(theme.onAccent);   // 누르는 동안 강조색 바탕 위의 글자 색
        clipChip.setOnClickListener(v -> {
            feedback.onToolbar();
            if (deleteUndoShowing()) undoDelete();
            else pasteClipChip();
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.leftMargin = Ui.dp(this, 4);
        lp.rightMargin = Ui.dp(this, 4);
        slot.addView(clipChip, lp);
        return slot;
    }

    /** 칩 하나의 최대 폭 (dp): 가로 모드처럼 막대가 아주 넓어도 칩이 길게 늘어나지 않게 한다. */
    private static final int EDIT_CHIP_MAX_DP = 96;

    /**
     * 글자를 선택했을 때 뜨는 편집 칩 줄: 잘라내기·복사·붙여넣기·전체 선택. 칩은 같은 폭으로 줄을 나눠 쓰고
     * (칩 하나가 EDIT_CHIP_MAX_DP보다 넓어지지 않게 줄 전체를 가운데에 모은다), 모양은 자동 완성 칩과 같다.
     * 칩마다 이름 앞에 아이콘이 있고, 칩이 좁아 이름이 들어가지 않으면 아이콘만 보인다.
     */
    private FrameLayout buildEditBar() {
        FrameLayout frame = new FrameLayout(this);
        frame.setVisibility(View.GONE);
        LinearLayout row = new LinearLayout(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                // 보이는 칩마다 최대 폭까지만 쓴다. 혼자 뜨는 '선택한 내용 번역' 칩은 이름이 다 들어가는 폭까지.
                int per = Ui.dp(getContext(), EDIT_CHIP_MAX_DP), max = 0;
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c.getVisibility() == View.GONE) continue;
                    max += c == soloTranslateChip ? Math.max(per, soloTranslateChip.wrapWidth()) : per;
                }
                if (MeasureSpec.getSize(widthSpec) > max) widthSpec = MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY);
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        row.setGravity(Gravity.CENTER_VERTICAL);
        editChips = new View[]{
                editChip(Icons.CUT, L.t("잘라내기", "Cut"), v -> contextAction(android.R.id.cut)),
                editChip(Icons.COPY, L.t("복사", "Copy"), v -> copySelection(false)),
                editChip(Icons.PASTE, L.t("붙여넣기", "Paste"), v -> contextAction(android.R.id.paste)),
                editChip(Icons.SELECT_ALL, L.t("전체 선택", "Select all"), v -> contextAction(android.R.id.selectAll))};
        for (View c : editChips) row.addView(c);
        // 번역 (온라인 기능, 설정 '선택하면 번역 버튼 보이기'): 편집 칩과 함께면 '번역', 혼자면 '선택한 내용 번역' (applyEditChips).
        editTranslateChip = editChip(Icons.TRANSLATE, L.t("번역", "Translate"), v -> translateSelectedText());
        soloTranslateChip = editChip(Icons.TRANSLATE, L.t("선택한 내용 번역", "Translate selection"), v -> translateSelectedText());
        row.addView(editTranslateChip);
        row.addView(soloTranslateChip);
        frame.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        return frame;
    }

    /** 선택 편집 칩 줄의 잘라내기·복사·붙여넣기·전체 선택 칩과, 번역 칩 둘 (편집 칩과 함께 뜨는 것, 혼자 뜨는 것). */
    private View[] editChips;
    private EditChip editTranslateChip, soloTranslateChip;

    /** 선택 편집 칩 줄에 보일 칩을 고른다: 편집 칩은 '선택하면 편집 버튼 보이기', 번역 칩은 '선택하면 번역 버튼 보이기'. */
    private void applyEditChips() {
        if (editChips == null) return;
        boolean edit = prefs.selectionChips(), translate = translateChipAvailable();
        for (View c : editChips) c.setVisibility(edit ? View.VISIBLE : View.GONE);
        editTranslateChip.setVisibility(edit && translate ? View.VISIBLE : View.GONE);
        soloTranslateChip.setVisibility(!edit && translate ? View.VISIBLE : View.GONE);
    }

    /** 선택한 글을 번역하는 칩을 띄울지: 설정을 켰고, 번역(온라인 기능)을 쓸 수 있는 입력란이다. */
    private boolean translateChipAvailable() {
        return prefs.translateSelectionChip() && Edition.online(prefs) != null && translateAllowed();
    }

    /** 번역 칩: 번역 줄을 열고 선택한 글을 원문에 넣어 바로 번역한다 (번역 줄의 '선택 내용 번역' 칩과 같다). */
    private void translateSelectedText() {
        if (!translateChipAvailable()) return;
        showPanel(PANEL_TRANSLATE);
        translateSelection();
    }

    private EditChip editChip(int icon, String label, View.OnClickListener l) {
        EditChip t = new EditChip(this, icon, label, theme.text, theme.key, theme.keyPressed);
        Neu.apply(t, theme, theme.key, Ui.chipRadius(this));
        if (theme.metro) t.setPressedInk(theme.onAccent);
        t.setOnClickListener(v -> {
            feedback.onToolbar();
            l.onClick(v);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.chipHeight(this, toolbarHeightPx()), 1f);
        lp.leftMargin = Ui.dp(this, 2);
        lp.rightMargin = Ui.dp(this, 2);
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout buildSuggestBar() {
        suggestions = new String[0];   // 새 막대는 비어 있다 (예전 막대의 내용과 비교하지 않도록)
        shortcutShown = false;
        wholeWordShown = false;
        suggestWord = "";
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        suggestLead = new View(this);
        bar.addView(suggestLead, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0f));
        for (int i = 0; i < suggestViews.length; i++) {
            final int index = i;
            TextView t = new TextView(this);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.START);   // 길면 앞을 …로 줄이고 뒤(어미)를 보인다
            t.setGravity(Gravity.CENTER);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            t.setTextColor(theme.text);
            t.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
            t.setBackground(Ui.keyPress(theme.keyPressed, null, 0));
            t.setOnClickListener(v -> {
                feedback.onKey(null);
                applySuggestion(index);
            });
            t.setOnLongClickListener(v -> forgetSuggestion(index));
            suggestViews[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        return bar;
    }

    private LinearLayout buildSearchBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        // 도구 막대 자리에 놓이므로 도구 막대와 같은 높이를 쓰고, 칩(뒤로·검색창)도 도구 막대 칩과 같은 높이다.
        // 높이는 sizeToolbar()가 설정의 도구 막대 높이에 맞춘다. 좌우 여백은 applySettings()가 도구 막대와 같게 맞춘다
        // (이모지 창 맨 위 줄과 같다).
        IconButton back = new IconButton(this, Icons.BACK, theme.text, theme.keyPressed, L.t("이모지로 돌아가기", "Back to emoji"));
        searchBack = back;
        // 이미지 검색에서는 자판으로, 이모지 검색에서는 이모지 창으로 돌아간다.
        back.setOnClickListener(v -> showPanel(searchImages ? PANEL_KEYBOARD : PANEL_EMOJI));
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 44), ViewGroup.LayoutParams.MATCH_PARENT));
        // 검색창은 이모지 창 맨 위 줄의 검색창과 같은 모양이다: 돋보기 아이콘과 글자, 칩과 같은 높이의 둥근 바탕.
        searchPill = new LinearLayout(this);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        searchPill.setBackground(Ui.round(theme.functionKey, Ui.chipRadius(this)));
        Neu.apply(searchPill, theme, theme.functionKey, Ui.chipRadius(this));
        searchPill.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 12), 0);
        IconButton glass = new IconButton(this, Icons.SEARCH, theme.hint, theme.keyPressed, null);
        glass.setClickable(false);
        searchPill.addView(glass, new LinearLayout.LayoutParams(Ui.dp(this, 28), ViewGroup.LayoutParams.MATCH_PARENT));
        searchText = new CaretText(this, theme.accent);   // 검색어 끝에 깜빡이는 강조색 커서
        searchText.setSingleLine(true);
        searchText.setEllipsize(TextUtils.TruncateAt.START);
        searchText.setGravity(Gravity.CENTER_VERTICAL);
        searchText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchText.setPadding(Ui.dp(this, 6), 0, 0, 0);
        searchPill.addView(searchText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        // 이미지 검색 결과를 보는 중에 검색창을 누르면 검색어를 고친다 (자판이 다시 나온다).
        searchPill.setOnClickListener(v -> {
            if (panel == PANEL_IMAGES) openImageSearch(imageQuery);
        });
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(0, Ui.chipHeight(this, toolbarHeightPx()), 1f);
        pillLp.leftMargin = Ui.dp(this, 2);
        pillLp.rightMargin = Ui.dp(this, 2);
        bar.addView(searchPill, pillLp);
        return bar;
    }

    /** 설정값을 뷰에 적용한다. 설정 화면에서 돌아올 때마다 호출된다. */
    private void applySettings() {
        refreshCjkAvailability();
        if (!languageAvailable(currentLanguage())) {
            switchLanguage(firstLanguage());   // 입력 언어·실험실에서 껐거나 팩을 지웠다
        } else if (cjkLang != null) {
            ensureCjk(cjkLang);
        }
        boolean wasWords = cfgWords, wasLearn = cfgLearn, wasSuggest = cfgSuggest;
        cfgSuggest = prefs.suggestWords();
        cfgShortcuts = prefs.shortcutsEnabled();
        shortcuts = cfgShortcuts ? Shortcuts.of(prefs.shortcuts()) : Shortcuts.of(null);
        cfgAutoCorrect = prefs.autoCorrect();   // 단어 추천과 따로 켜고 끈다
        cfgGlide = prefs.glideTyping();
        cfgGlideSpace = prefs.glideSpaceAfter();
        cfgGlideDeleteWord = prefs.glideDeleteWord();
        if (!cfgGlide) clearGlide();
        cfgWords = cfgSuggest || cfgAutoCorrect || cfgGlide;   // 그어 쓰기도 사전을 쓴다
        cfgLearn = cfgWords && prefs.learnWords();
        applyCjkLearning();
        cfgPredict = prefs.predictNext();
        suggester.setUserEnabled(cfgLearn);
        suggester.setSuggestEnabled(cfgSuggest);   // 자동 수정만 쓰면 추천에만 쓰는 초성 색인을 만들지 않는다
        if (cfgWords) {   // 오타 이웃 표는 추천·자동 수정에만 쓴다
            suggester.setKeyRows(KeyboardLayout.koreanLetterRows(prefs), KeyboardLayout.koreanRowOffsets(prefs),
                    KeyboardLayout.koreanAspirateSwipe(prefs), KeyboardLayout.koreanIotizedKeys(prefs));
        }
        if (suggester.packChanged()) {
            // 설정에서 사전 팩을 가져오거나 지웠다: 읽어 둔 사전을 놓고 필요할 때 새 사전을 읽는다.
            suggester.release();
            warmingKo = warmingEn = false;
        }
        feedback.configure(prefs);
        if (emojiPanel != null) emojiPanel.setSizeLevel(prefs.emojiSize());
        applyResultSize();
        composer.setDoubleTapVowel(prefs.doubleTapVowel());
        WordSuggester.setDoubleTapVowel(prefs.doubleTapVowel());   // '안너'도 '안녀…'로 찾는다
        composer.setDoubleTapConsonant(prefs.doubleTapConsonant(), prefs.doubleTapConsonantMs());
        // 가로 모드·폴더블 내부 화면에서 따로 정한 키보드 높이·글자 크기는 그 화면에서만 쓴다.
        Prefs sizePrefs = prefs.profileView(profile());
        // 한 손 모드에서는 키 높이를 줄인 만큼 키 글자도 같은 비율로 줄인다 (도구 막대는 줄어든 자판 바로 위에 붙어 따라온다).
        // 떠 있는 키보드는 따로 정한 키 높이를 따로 쓴다 (정하기 전에는 한 손 모드 값).
        String oneHandSide = activeOneHand();
        float oneHandScale = Prefs.ONE_HAND_FLOAT.equals(oneHandSide) ? floatHeightPct() / 100f
                : !Prefs.ONE_HAND_OFF.equals(oneHandSide) ? sizePrefs.oneHandHeightForProfile() / 100f : 1f;
        keyboard.configure(prefs.longPressMs(), prefs.swipeThresholdDp(), prefs.keyPreview(),
                Math.round(sizePrefs.keyTextSize() * oneHandScale));
        keyboard.setDirectionRatios(prefs.swipeDownRatio(), prefs.swipeUpRatio());
        keyboard.setFunctionSwipeThreshold(prefs.fnSwipeThresholdDp());
        keyboard.setGapSwipes(sizePrefs.gapSwipes(), sizePrefs.splitGapSpeed());
        keyboard.setCursorSpeed(prefs.spaceCursorSpeedH(), prefs.spaceCursorSpeedV());   // 글자 키 트랙패드도 같은 속도
        keyboard.setCursorKeySpeed(prefs.cursorKeySpeedH(), prefs.cursorKeySpeedV());   // 커서 이동 키 터치패드 방식은 따로
        keyboard.setCursorStick(prefs.cursorStick(), prefs.cursorStickSensitivity(), prefs.cursorStickDeadzoneDp());   // 커서 이동 키: 터치패드·조이스틱 방식
        keyboard.setDeleteRepeatRates(prefs.deleteRepeatRate(), prefs.deleteWordRepeatRate());
        // 길게 누르기·밀기는 모두 키마다 정한 기능을 쓴다 (키보드 사용자화에서 키를 눌러 정한다).
        keyboard.setFunctionLongPressMs(prefs.deletePressMs());
        if (toolbar != null) toolbar.setLongPressMs(prefs.deletePressMs());   // 도구 막대 길게 누르기도 기능키와 같은 시간
        keyboard.setLongPressActions(com.alternative_studios.newswipe.keyboard.LongPressActions.actions(prefs));
        keyboard.setFunctionSwipes(FunctionSwipes.load(prefs));
        keyboard.setFnKeyActions(com.alternative_studios.newswipe.keyboard.FnKeyActions.actions(prefs));
        keyboard.setLongPressSwipes(com.alternative_studios.newswipe.keyboard.LongPressActions.LONG_SWIPES.table(prefs));
        keyboard.setFnLongSwipes(com.alternative_studios.newswipe.keyboard.FnKeyActions.LONG_SWIPES.table(prefs)
                [com.alternative_studios.newswipe.keyboard.FnKeyActions.PRESS]);
        keyboard.applyHints(prefs);
        keyboard.setRepeatChars(prefs.repeatChars());
        keyboard.setVowelSwipeHold(prefs.swipeDownVowel());   // ㅜ↓에서 멈추면 ㅠㅠㅠ
        keyboard.setGlide(cfgGlide, prefs.glideTrail(), prefs.glideDistancePct(), prefs.glideKorean(), prefs.glideEnglish());
        applySuggestLead();
        if (touchAdaptActive()) {
            // '적응형 인식 범위'가 기능키의 인식 범위도 맞춘다: 수동 '인식 범위 좁히기'는 쓰지 않는다.
            keyboard.setHitShrink(0f, 0f, 0f, java.util.Collections.emptyMap());
        } else {
            keyboard.setHitShrink(prefs.deleteHitShrink() ? prefs.deleteHitShrinkPct() / 100f : 0f,
                    prefs.spaceHitShrink() ? prefs.spaceHitShrinkPct() / 100f : 0f,
                    prefs.shiftHitShrink() ? prefs.shiftHitShrinkPct() / 100f : 0f, prefs.bottomHitShrinks());
        }
        keyboard.setPickSwipe(prefs.swipePickMode());
        applyTouchAdapt();
        keyboard.setKeyboardSwipes(KeyboardSwipes.load(prefs));
        toolbarSwipes = ToolbarSwipes.load(prefs);
        toolLongPress = loadToolLongPress();
        toolLongSwipes = ToolbarSwipes.LONG_SWIPES.table(prefs);
        // 지우기 키를 밀어 단어를 지울 때와 같은 거리('기능키 미는 거리'의 1.5배)를 쓴다.
        if (toolbar != null) {
            toolbar.configure(!SwipeAction.NONE.equals(toolbarAction(Key.SWIPE_UP)),
                    !SwipeAction.NONE.equals(toolbarAction(Key.SWIPE_DOWN)),
                    !SwipeAction.NONE.equals(toolbarAction(Key.SWIPE_LEFT)),
                    !SwipeAction.NONE.equals(toolbarAction(Key.SWIPE_RIGHT)),
                    Ui.dp(this, prefs.fnSwipeThresholdDp()) * 1.5f);
        }
        keyboard.setKeyShadow(prefs.keyShadow(), prefs.keyShadowStrength());
        keyboard.setKeyRadius(Ui.dp(this, prefs.keyRadiusDp()));
        keyboard.setGridColors(prefs.gridColors());
        if (panel == PANEL_KEYBOARD) topSlot.setVisibility(toolbarGone() ? View.GONE : View.VISIBLE);
        refreshToolbarVisibility();
        if (cfgWords) {
            if (!wasWords || (cfgLearn && !wasLearn) || (cfgSuggest && !wasSuggest)) warmSuggester();
            if (panel == PANEL_KEYBOARD) scheduleSuggest();   // 추천을 껐으면 이 안에서 지운다
        } else {
            clearSuggestions();
            suggester.release();
            warmingKo = warmingEn = false;
            if (panel == PANEL_KEYBOARD) scheduleSuggest();   // 단축어는 단어 추천을 꺼도 쓴다
        }
        if (wasLearn && !cfgLearn) runIo(this::releaseLearned);   // 학습을 끄면 학습한 단어도 메모리에서 내린다
        float rows = KeyboardLayout.rowUnits(prefs);
        keyboard.setKeyGaps(Ui.dp(this, prefs.keyGapXDp()), Ui.dp(this, prefs.keyGapYDp()));
        keyboard.setInsets(Ui.dp(this, padPrefs().padLeftDp()), Ui.dp(this, padPrefs().padTopDp()),
                Ui.dp(this, padPrefs().padRightDp()), Ui.dp(this, padPrefs().padBottomDp()));
        keyboard.setAreaInsets(areaPadsPx());
        // 도구 막대의 양 끝 버튼이 자판의 양 끝 키와 같은 선에 오도록 키보드 좌우 여백을 따른다 (도구 막대 영역 여백을 더한다).
        applyToolbarEdges();
        if (keyboard != null) keyboard.post(this::applyToolbarEdges);   // 키가 새 설정으로 다시 배치된 뒤에 한 번 더 맞춘다
        applyPanelInsets();
        arrangeToolbar();
        if (topSlot != null) {
            sizeToolbar();
            placeTopSlot();
        }
        appliedBarOnly = hwToolbarOnly();
        updateHideButton();
        // 한 손 모드에서는 키 높이를 '키 높이' 비율만큼 줄인다.
        keyRowsHeight = Math.round(Ui.dp(this, 54) * rows * sizePrefs.keyboardHeight() / 100f * oneHandScale);
        keyboardHeight = keyRowsHeight
                + Ui.dp(this, padPrefs().padTopDp()) + Ui.dp(this, padPrefs().padBottomDp()) + Ui.dp(this, padPrefs().areaPadVerticalDp());
        keyboard.setKeyboardHeight(keyboardHeight);
        applyOneHand();
        updatePanelSizes();
    }

    /**
     * 도구 막대(와 검색줄)의 좌우 여백. 보통은 키보드 좌우 여백 + 도구 막대 영역 여백이다.
     * 분리 키보드에서 '도구 막대가 묶음 좌우를 따라가기'를 켜 두었으면(기본) 도구 막대의 양 끝 버튼이
     * 왼쪽 묶음의 왼쪽 끝·오른쪽 묶음의 오른쪽 끝(기능키 줄이 따라가는 선)에 오도록 여백을 정한다.
     */
    private void applyToolbarEdges() {
        int barL = Ui.dp(this, padPrefs().padLeftDp() + padPrefs().areaPadDp(0, Prefs.SIDE_LEFT));
        int barR = Ui.dp(this, padPrefs().padRightDp() + padPrefs().areaPadDp(0, Prefs.SIDE_RIGHT));
        if (keyboard != null && splitActive() && layoutPrefs().toolbarFollowBlocks()) {
            float[] e = keyboard.keyExtent();
            int w = keyboard.getWidth();
            if (e != null && w > 0) {
                barL = Math.round(e[0]) + Ui.dp(this, padPrefs().areaPadDp(0, Prefs.SIDE_LEFT));
                barR = Math.round(w - e[1]) + Ui.dp(this, padPrefs().areaPadDp(0, Prefs.SIDE_RIGHT));
            }
        }
        if (toolbar != null && (toolbar.getPaddingLeft() != barL || toolbar.getPaddingRight() != barR)) {
            toolbar.setPadding(barL, 0, barR, 0);
        }
        if (searchBar != null && (searchBar.getPaddingLeft() != barL || searchBar.getPaddingRight() != barR)) {
            searchBar.setPadding(barL, 0, barR, 0);
        }
        if (translateBar != null && (translateBar.getPaddingLeft() != barL || translateBar.getPaddingRight() != barR)) {
            translateBar.setPadding(barL, 0, barR, 0);
            translateChips.setPadding(barL, 0, barR, 0);
        }
    }

    /** 영역별 여백 (px, [영역][왼·위·오른·아래]). */
    private float[][] areaPadsPx() {
        float[][] pads = new float[4][4];
        for (int a = 0; a < 4; a++) for (int side = 0; side < 4; side++) pads[a][side] = Ui.dp(this, padPrefs().areaPadDp(a, side));
        return pads;
    }

    // ---------------------------------------------------------------- 한 손 모드

    /** 한 손 모드에서 자판 반대편 빈 곳: 반대편으로 옮기는 화살표와 일반 모드로 돌아가는 확장 아이콘. */
    private LinearLayout buildSideStrip() {
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setGravity(Gravity.CENTER);
        strip.setVisibility(View.GONE);
        sideSwap = sideButton(Icons.NEXT, L.t("반대편으로 옮기기", "Move to other side"), v ->
                setOneHand(Prefs.ONE_HAND_LEFT.equals(oneHandState()) ? Prefs.ONE_HAND_RIGHT : Prefs.ONE_HAND_LEFT));
        strip.addView(sideSwap);
        sideExpand = sideButton(Icons.EXPAND, L.t("한 손 모드 끄기", "Turn off one-handed mode"), v -> setOneHand(Prefs.ONE_HAND_OFF));
        strip.addView(sideExpand);
        return strip;
    }

    private IconButton sideButton(int icon, String desc, View.OnClickListener l) {
        IconButton b = new IconButton(this, icon, theme.hint, theme.keyPressed, desc);
        int r = Ui.dp(this, 12);
        b.setBackground(Ui.keyPress(theme.keyPressed, Ui.round(theme.functionKey, r), r));
        b.setOnClickListener(v -> {
            feedback.onKey(null);
            l.onClick(v);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        lp.setMargins(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        b.setLayoutParams(lp);
        return b;
    }

    /**
     * 키보드 여백(좌우·위·아래, 도구 막대·기능키 영역 여백)을 읽는 설정 보기. 가로 모드·폴더블 내부 화면에서 세로 모드와 따로 정한 값은
     * 그 화면에서만 쓴다 (세로 모드는 그대로).
     */
    /**
     * 키보드 여백을 읽는 설정 보기: 지금 화면의 프로필. 한 손 모드에서는 키보드 전체의 상하좌우 여백을 쓰지 않는 보기
     * (아래쪽은 한 손 모드의 '아래쪽 여백'만 applyOneHand가 둔다). 영역 여백은 그대로 쓴다.
     */
    private Prefs padPrefs() {
        Prefs p = prefs.profileView(profile());
        return Prefs.ONE_HAND_OFF.equals(activeOneHand()) ? p : p.oneHandView();
    }

    /** 지금 화면에서 쓸 키보드 모습의 묶음: 세로·가로 모드, 또는 (실험실 '폴더블 내부 화면 별도 키보드'이 켜져 있으면) 폴더블 내부 화면 세로·가로. */
    private String profile() {
        return prefs.profileFor(this);
    }

    /**
     * '적응형 인식 범위'를 자판에 알린다. 학습 값은 화면(세로·가로·대화면)과 한 손 모드(왼쪽·오른쪽)마다 따로 둔다.
     * 떠 있는 키보드는 위치가 계속 바뀌어 배우지도 쓰지도 않는다 (수동 '인식 범위 좁히기'를 그대로 쓴다).
     * 학습 값은 켤 때 처음 읽는다 (읽기 전에는 배운 것이 없는 것처럼 판정한다).
     */
    private void applyTouchAdapt() {
        boolean on = touchAdaptActive();
        if (on) runIo(touchModel::load);
        keyboard.setTouchAdapt(touchModel, on, touchProfile(profile(), activeOneHand()));
    }

    /** 적응형 인식 범위를 지금 쓰는지 (켰고, 떠 있는 키보드가 아니다). */
    private boolean touchAdaptActive() {
        return prefs.touchAdapt() && !Prefs.ONE_HAND_FLOAT.equals(activeOneHand());
    }

    /** 학습 값을 나누는 이름: 화면 프로필/한 손 모드 상태. 설정 화면의 시각화도 같은 이름을 쓴다. */
    static String touchProfile(String profile, String oneHand) {
        return (profile == null ? "" : profile) + "/" + (oneHand == null ? "" : oneHand);
    }

    /** 바뀐 학습 값을 파일에 쓴다 (키보드가 내려갈 때). */
    private void saveTouchModel() {
        if (keyboard != null) keyboard.touchFlush();
        if (touchModel != null && touchModel.needsSave()) runIo(touchModel::save);
    }

    /** 한 손 모드가 실제로 적용되는 상태. 외장 키보드로 도구 막대만 보일 때는 쓰지 않는다 (막대가 좁아지지 않게). */
    private String activeOneHand() {
        if (hwToolbarOnly()) return Prefs.ONE_HAND_OFF;
        return oneHandState();
    }

    /** 이 화면의 한 손 모드 상태 (떠 있는 키보드인지는 화면마다 따로다). */
    private String oneHandState() {
        return prefs.oneHand(prefs.floatScreen(this));
    }

    /** 도구 막대의 한 손 모드 버튼: 한 손 모드면 끄고, 아니면(떠 있는 키보드여도) 마지막으로 쓴 쪽의 한 손 모드를 켠다. */
    private void toggleOneHand() {
        String now = oneHandState();
        boolean oneHand = Prefs.ONE_HAND_LEFT.equals(now) || Prefs.ONE_HAND_RIGHT.equals(now);
        setOneHand(oneHand ? Prefs.ONE_HAND_OFF : prefs.oneHandLast());
    }

    /** 도구 막대의 떠 있는 키보드 버튼과 기능: 떠 있으면 원래대로, 아니면 띄운다. */
    private void toggleFloat() {
        setOneHand(Prefs.ONE_HAND_FLOAT.equals(oneHandState()) ? Prefs.ONE_HAND_OFF : Prefs.ONE_HAND_FLOAT);
    }

    /** 기능(밀어서 기능 등)의 '한 손 모드 (왼쪽·오른쪽)': 그쪽 한 손 모드를 켜고, 이미 그쪽이면 끈다. */
    private void toggleOneHand(String side) {
        setOneHand(side.equals(oneHandState()) ? Prefs.ONE_HAND_OFF : side);
    }

    /** 한 손 모드를 바꾸고 바로 적용한다 (설정이 바뀐 것을 알아채는 쪽에서도 한 번 더 적용하지만 바뀐 것이 없어 그냥 지나간다). */
    private void setOneHand(String side) {
        if (side.equals(oneHandState())) return;
        prefs.setOneHand(prefs.floatScreen(this), side);
        if (keyboard == null) return;
        keyboard.cancelAll();
        boolean wasFloating = floatingApplied;
        applySettings();
        setLayoutKind(layoutKind);   // 자·모음 균형 배열은 한 손 모드에서 빈틈 없는 배열로 바뀐다
        // 아래 키보드 ↔ 떠 있는 키보드: 새 배치가 놓인 첫 프레임부터 움직임을 보인다.
        if (!wasFloating && floatingApplied) beforeNextDraw(column, this::animateFloatIn);
        else if (wasFloating && !floatingApplied) beforeNextDraw(root, this::animateDockIn);
    }

    /**
     * 한 손 모드 배치를 뷰에 반영한다: column을 '자판 폭'만큼만 쓰고 한쪽으로 붙이며, 반대편에 sideStrip을 둔다.
     * 아래에는 그 화면 방향의 한 손 모드 '아래쪽 여백'만큼 빈 칸을 둔다 (한 손 모드가 아니면 0).
     */
    private void applyOneHand() {
        if (body == null) return;
        String side = activeOneHand();
        boolean on = !Prefs.ONE_HAND_OFF.equals(side);
        Prefs profilePrefs = prefs.profileView(profile());
        int width = profilePrefs.oneHandWidthForProfile();
        // 아래쪽 여백: 한 손 모드에서만 그 화면 방향의 한 손 모드 값을 쓴다 (그 밖에는 0).
        // 외장 키보드로 도구 막대만 보일 때는 두지 않는다 (막대 아래에 빈 칸만 남는다).
        int lift = appliedBarOnly ? 0 : Ui.dp(this, on ? profilePrefs.oneHandBottomForProfile() : 0);
        boolean floating = Prefs.ONE_HAND_FLOAT.equals(side);
        String floatScreen = prefs.floatScreen(this);
        int floatX = floating ? profilePrefs.floatX(floatScreen) : 0;
        int floatWindow = 0;
        float floatW = 0;
        if (floating) {
            floatW = floatWidthPct();
            width = Math.round(floatW * 100);   // 서명에만 쓴다 (0.01% 단위)
            lift = clampFloatLift(Ui.dp(this, profilePrefs.floatLiftDp(floatScreen)));
            floatWindow = floatWindowHeight();
        }
        String signature = side + "/" + width + "/" + lift + "/" + floatX + "/" + floatWindow;
        if (signature.equals(appliedOneHand)) return;
        appliedOneHand = signature;
        applyFloating(floating);
        root.setMinimumHeight(floatWindow);   // 떠 있는 키보드가 아니면 0
        // 한 손 모드를 켜고 끌 때마다 자동 완성 칩을 다시 배치한다 (한 손 모드에서는 열쇠만, 아니면 계정 칩 모두).
        if (autofill != null) autofill.setCompact(on);
        body.removeAllViews();
        if (floating) {
            float free = 100 - floatW;
            body.addView(floatLeft, new LinearLayout.LayoutParams(0, 0, free * floatX / 1000f));
            body.addView(column, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, floatW));
            body.addView(floatRight, new LinearLayout.LayoutParams(0, 0, free * (1000 - floatX) / 1000f));
            sideStrip.setVisibility(View.GONE);
        } else if (on) {
            boolean left = Prefs.ONE_HAND_LEFT.equals(side);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, width);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 100 - width);
            if (left) {
                body.addView(column, clp);
                body.addView(sideStrip, slp);
            } else {
                body.addView(sideStrip, slp);
                body.addView(column, clp);
            }
            // 화살표는 자판을 옮길 쪽(지금 빈 곳 쪽)을 가리킨다.
            sideSwap.setIcon(left ? Icons.NEXT : Icons.BACK);
            sideStrip.setVisibility(View.VISIBLE);
        } else {
            body.addView(column, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            sideStrip.setVisibility(View.GONE);
        }
        ViewGroup.LayoutParams llp = liftSpace.getLayoutParams();
        llp.height = lift;
        liftSpace.setLayoutParams(llp);
        liftSpace.setVisibility(lift > 0 ? View.VISIBLE : View.GONE);
    }

    // ---------------------------------------------------------------- 떠 있는 키보드 (실험실)

    /**
     * 키보드를 내린다. 떠 있는 키보드는 앱 화면을 가리지 않아(인셋이 0) 시스템이 내리는 움직임을 보이지 않으므로,
     * 카드가 아래로 살짝 내려가며 흐려지는 움직임을 직접 보인 뒤 내린다. 앱이 키보드를 내릴 때는 이 길을 거치지 않는다.
     */
    private void hideKeyboard() {
        if (!floatingApplied || column == null || !column.isShown()) {
            requestHideSelf(0);
            return;
        }
        if (floatClosing) return;
        floatClosing = true;
        keyboard.cancelAll();
        column.setPivotX(column.getWidth() / 2f);
        column.setPivotY(column.getHeight());
        column.animate().alpha(0f).translationY(Ui.dp(this, 24)).scaleX(0.94f).scaleY(0.94f)
                .setDuration(160).setInterpolator(new android.view.animation.AccelerateInterpolator())
                .withEndAction(() -> {
                    requestHideSelf(0);
                    // 시스템이 내리지 않았으면(그 사이 입력란이 바뀌는 등) 카드를 다시 보인다.
                    main.postDelayed(floatCloseFallback, 500);
                }).start();
    }

    // ---- 떠 있는 키보드가 나타나고, 아래 키보드로 돌아갈 때의 움직임.
    // 떠 있는 키보드는 인셋이 0이라 시스템이 올리고 내리는 움직임을 보이지 않으므로 직접 보인다.

    /** 키보드가 올라오기 전에, 떠 있는 키보드면 카드를 사라진 모습(아래로 조금, 작게, 투명)으로 둔다. onWindowShown에서 움직인다. */
    private void prepareFloatEnter() {
        if (!floatingApplied || column == null) return;
        floatEnterPending = true;
        setFloatHiddenPose();
        main.removeCallbacks(floatEnterFallback);
        main.postDelayed(floatEnterFallback, 300);   // onWindowShown이 오지 않아도 투명한 채로 남지 않게
    }

    /** 사라진 모습: 카드 아래쪽 가운데를 중심으로 조금 작고, 24dp 아래이고, 투명하다 (사라질 때 끝나는 모습과 같다). */
    private void setFloatHiddenPose() {
        column.animate().cancel();
        column.setPivotX(column.getWidth() / 2f);
        column.setPivotY(column.getHeight());
        column.setAlpha(0f);
        column.setTranslationY(Ui.dp(this, 24));
        column.setScaleX(0.94f);
        column.setScaleY(0.94f);
    }

    private boolean floatEnterPending;

    private final Runnable floatEnterFallback = this::startFloatEnter;

    private void startFloatEnter() {
        main.removeCallbacks(floatEnterFallback);
        if (!floatEnterPending) return;
        floatEnterPending = false;
        if (floatingApplied && column != null) animateFloatIn();
    }

    /** 카드가 사라진 모습에서 제자리로: 아래에서 살짝 올라오며 커지고 또렷해진다. */
    private void animateFloatIn() {
        if (column.getAlpha() == 1f) setFloatHiddenPose();   // 아래 키보드에서 바꿀 때는 여기서 처음 둔다
        column.setPivotX(column.getWidth() / 2f);
        column.setPivotY(column.getHeight());
        column.animate().alpha(1f).translationY(0).scaleX(1f).scaleY(1f)
                .setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    /** 떠 있는 키보드에서 아래 키보드로: 시스템이 키보드를 올릴 때처럼 화면 아래에서 미끄러져 올라온다. */
    private void animateDockIn() {
        root.animate().cancel();
        root.setTranslationY(root.getHeight());
        root.animate().translationY(0).setDuration(220)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    /** 진행 중인 움직임과 예약을 멈춘다 (모습은 그대로). */
    private void stopFloatAnimations() {
        main.removeCallbacks(floatEnterFallback);
        main.removeCallbacks(floatCloseFallback);
        floatEnterPending = false;
        floatClosing = false;
        floatDragging = false;   // 끄는 도중 키보드가 내려갔다 (모습은 다음에 올라올 때 되돌린다)
        if (root != null) root.animate().cancel();
        if (column != null) column.animate().cancel();
    }

    /**
     * Android 13 이상에서 뒤로 가기(손짓 포함)는 키 대신 뒤로 가기 콜백으로 온다. 입력기가 따로 콜백을 두지 않으면 앱 쪽이
     * 시스템의 키보드 내리는 움직임으로 바로 내리는데, 떠 있는 키보드는 인셋이 0이라 그 움직임이 보이지 않는다.
     * 떠 있는 동안에는 콜백을 직접 두어 사라지는 움직임을 보인 뒤 내린다.
     */
    private void updateFloatBack() {
        if (Build.VERSION.SDK_INT < 33 || getWindow() == null) return;
        boolean want = floatingApplied && !windowHidden;
        if (want == (floatBack != null)) return;
        if (want) floatBack = FloatBack.register(getWindow(), this::hideKeyboard);
        else {
            FloatBack.unregister(getWindow(), floatBack);
            floatBack = null;
        }
    }

    /** 등록한 뒤로 가기 콜백 (android.window.OnBackInvokedCallback). 없으면 null. */
    private Object floatBack;

    /** Android 13 이상에만 있는 클래스를 이 안에서만 쓴다 (낮은 버전에서 이 클래스를 읽지 않게). */
    @android.annotation.TargetApi(33)
    @SuppressWarnings("UseRequiresApi")   // AndroidX가 없어 @RequiresApi를 쓰지 않는다
    private static final class FloatBack {
        static Object register(android.app.Dialog window, Runnable onBack) {
            android.window.OnBackInvokedCallback cb = onBack::run;
            window.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY, cb);
            return cb;
        }

        static void unregister(android.app.Dialog window, Object cb) {
            if (cb != null) window.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback) cb);
        }
    }

    /** 다음 프레임을 그리기 직전(새 배치가 놓인 뒤)에 한 번 부른다. */
    private static void beforeNextDraw(View v, Runnable r) {
        v.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                v.getViewTreeObserver().removeOnPreDrawListener(this);
                r.run();
                return true;
            }
        });
        v.invalidate();
    }

    /** 떠 있는 키보드가 사라지는 움직임 중인지. */
    private boolean floatClosing;

    private final Runnable floatCloseFallback = () -> {
        if (!windowHidden) endFloatClose();
    };

    /** 사라지는 움직임을 멈추고 카드를 원래 모습으로 되돌린다. */
    private void endFloatClose() {
        main.removeCallbacks(floatCloseFallback);
        if (!floatClosing || column == null) return;
        floatClosing = false;
        column.animate().cancel();
        resetFloatPreview();
    }

    /** 이 화면에서 보통 키 한 줄의 높이 (dp): 54dp × 키보드 높이 설정. */
    private static float baseRowDp(Prefs sizePrefs) {
        return 54f * sizePrefs.keyboardHeight() / 100f;
    }

    /**
     * 떠 있는 키보드의 키 높이 (보통 키 높이의 %). 이 화면에서 정한 비율. 정하기 전에는 예전에 모든 화면이 함께 쓰던 키 한 줄 높이(dp)를
     * 이 화면의 비율로 바꾼 값, 그것도 없으면 한 손 모드 값.
     */
    private float floatHeightPct() {
        Prefs p = prefs.profileView(profile());
        int rowDp = prefs.floatSizeSet(prefs.floatScreen(this)) ? -1 : prefs.floatRowDp();
        if (rowDp <= 0) return p.floatHeight(prefs.floatScreen(this));
        return Math.max(Prefs.FLOAT_HEIGHT_MIN, Math.min(Prefs.FLOAT_HEIGHT_MAX, rowDp * 100f / baseRowDp(p)));
    }

    /** 떠 있는 키보드의 자판 폭 (화면 폭의 %). 이 화면에서 정하기 전에는 예전에 함께 쓰던 폭(dp)을 이 화면의 비율로 바꾼다. */
    private float floatWidthPct() {
        Prefs p = prefs.profileView(profile());
        int widthDp = prefs.floatSizeSet(prefs.floatScreen(this)) ? -1 : prefs.floatWidthDp();
        if (widthDp <= 0) return p.floatWidth(prefs.floatScreen(this));
        float density = getResources().getDisplayMetrics().density;
        int screenPx = body != null && body.getWidth() > 0 ? body.getWidth() : getResources().getDisplayMetrics().widthPixels;
        return Math.max(Prefs.FLOAT_WIDTH_MIN, Math.min(Prefs.FLOAT_WIDTH_MAX, widthDp * density * 100f / screenPx));
    }

    /** 카드 모서리 반지름의 최대값 (dp). */
    private static final int FLOAT_RADIUS_DP = 16;
    /** 지금 카드 모서리 반지름 (px, 0이면 아직 정하지 않음: FLOAT_RADIUS_DP). */
    private float floatRadius;
    private boolean floatCornerWatching;

    private float floatRadiusPx() {
        return floatRadius > 0 ? floatRadius : Ui.dp(this, FLOAT_RADIUS_DP);
    }

    /**
     * 카드 위쪽 모서리가 도구 막대 버튼(칩)을 자르지 않게 반지름을 맞춘다: 모서리 가까이의 칩마다 칩 모서리와 중심이 같은
     * 둥근 모서리(칩 반지름 + 카드 가장자리에서 칩까지의 거리)를 넘지 않게 하고, 가장 큰 값은 FLOAT_RADIUS_DP.
     * 배치가 바뀔 때마다(크기 조절, 버튼 순서·크기, 키 높이) 다시 잰다.
     */
    private void updateFloatCorner() {
        if (!floatingApplied || column == null || column.getWidth() == 0) return;
        float max = Ui.dp(this, FLOAT_RADIUS_DP), r = max;
        int w = column.getWidth();
        for (String id : ToolbarButtons.ALL) {
            View v = toolButtonOf(id);
            if (v == null || !v.isShown() || v.getWidth() == 0) continue;
            float x = 0, y = 0;
            View p = v;
            while (p != null && p != column) {
                x += p.getLeft() + p.getTranslationX();
                y += p.getTop() + p.getTranslationY();
                p = p.getParent() instanceof View ? (View) p.getParent() : null;
            }
            if (p == null) continue;
            int barH = v.getHeight(), insetH = Ui.dp(this, 2);
            int insetV = Math.max(0, (barH - Ui.chipHeight(this, barH)) / 2);
            float left = x + insetH, right = x + v.getWidth() - insetH, top = y + insetV;
            float chipR = Math.min(Ui.chipRadius(this), Math.min((barH - 2f * insetV) / 2f, (right - left) / 2f));
            if (top >= max) continue;   // 모서리 아래쪽이라 잘릴 일이 없다
            float side = Math.min(left, w - right);
            if (side >= max) continue;   // 모서리에서 멀리 떨어져 있다
            r = Math.min(r, chipR + Math.max(0f, Math.min(top, side)));
        }
        r = Math.max(0f, r);
        if (Math.abs(r - floatRadiusPx()) < 0.5f) return;
        floatRadius = Math.max(0.01f, r);
        for (android.graphics.drawable.Drawable d : new android.graphics.drawable.Drawable[]{column.getBackground(), column.getForeground(), veilOutline}) {
            if (d instanceof android.graphics.drawable.GradientDrawable) ((android.graphics.drawable.GradientDrawable) d).setCornerRadius(floatRadiusPx());
        }
        column.invalidateOutline();
        column.invalidate();
    }

    /** 카드 윤곽선. fill이 0이 아니면 그 색으로 카드 안을 덮는다 (크기 조절 중에 흐리게). */
    private android.graphics.drawable.GradientDrawable floatCardFront(int fill) {
        android.graphics.drawable.GradientDrawable d = Ui.round(fill, floatRadiusPx());
        d.setStroke(Math.max(1, Ui.dp(this, 1)), (theme.hint & 0x00FFFFFF) | 0x40000000);
        return d;
    }

    /**
     * 크기 조절 중과 아래 키보드로 돌아가기 직전: 카드 안을 바탕색으로 덮고 (Android 12 이상은 흐림 효과도) 늘어나 보이는 글자가
     * 드러나지 않게 한다. 흐림은 카드 전체(손잡이까지)를 한 장으로 흐려, 도구 막대와 자판 사이에 경계가 생기지 않게 한다.
     * 카드를 통째로 흐리면 윤곽선도 흐려지므로, 그동안 윤곽선은 body 위(overlay)에 따로 그린다 (updateVeilOutline).
     */
    private void veilFloatCard() {
        int veil = (theme.background & 0x00FFFFFF) | 0xB3000000;
        if (Build.VERSION.SDK_INT >= 31) {
            column.setForeground(Ui.round(veil, floatRadiusPx()));
            float r = Ui.dp(this, 6);
            column.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(r, r, android.graphics.Shader.TileMode.CLAMP));
            if (veilOutline == null) {
                veilOutline = floatCardFront(0);
                body.getOverlay().add(veilOutline);
            }
            updateVeilOutline();
        } else {
            column.setForeground(floatCardFront(veil));
        }
    }

    /** 흐리는 동안 body 위에 따로 그리는 카드 윤곽선 (없으면 null). */
    private android.graphics.drawable.GradientDrawable veilOutline;

    /** 따로 그리는 윤곽선을 지금 보이는 카드 자리(옮기기·크기 조절 미리 보기 포함)에 맞춘다. */
    private void updateVeilOutline() {
        if (veilOutline == null) return;
        float l = column.getLeft() + column.getTranslationX(), t = column.getTop() + column.getTranslationY();
        veilOutline.setBounds(Math.round(l), Math.round(t), Math.round(l + column.getWidth() * column.getScaleX()),
                Math.round(t + column.getHeight() * column.getScaleY()));
        body.invalidate();
    }

    /** 손잡이 줄의 높이 (dp). */
    private static final int FLOAT_HANDLE_DP = 24;
    /** 아래 키보드로 돌아가려면 손잡이를 적어도 이만큼(dp) 아래로 끌어야 한다 (손잡이를 잡기만 해서 돌아가지 않게). */
    private static final int FLOAT_DOCK_DP = 8;

    /** 떠 있는 키보드를 켜고 끌 때 바뀌는 모습: 투명한 바탕과 하단 바, 둥근 카드, 손잡이, 위쪽 빈 곳. */
    private void applyFloating(boolean floating) {
        if (floating == floatingApplied) return;
        floatingApplied = floating;
        floatHandle.setVisibility(floating ? View.VISIBLE : View.GONE);
        floatTop.setVisibility(floating ? View.VISIBLE : View.GONE);
        root.setBackgroundColor(floating ? android.graphics.Color.TRANSPARENT : theme.background);
        // 바탕은 카드 모양(둥근 잘라내기)만 맡고, 윤곽선은 자판이 그린 바탕에 가리지 않게 맨 위(foreground)에 그린다.
        column.setBackground(floating ? Ui.round(theme.background, floatRadiusPx()) : null);
        resetFloatPreview();
        column.setClipToOutline(floating);
        // 창 전체의 배치를 지켜본다: 키보드 화면을 다시 만들어(onCreateInputView) column이 바뀌어도 같은 창이라 계속 불린다
        // (column의 관찰자에 달면 붙기 전 관찰자에 달리거나, 새 column에서 다시 달 길이 없다). 떠 있지 않으면 바로 돌아간다.
        if (floating && !floatCornerWatching && getWindow() != null && getWindow().getWindow() != null) {
            floatCornerWatching = true;
            getWindow().getWindow().getDecorView().getViewTreeObserver().addOnGlobalLayoutListener(this::updateFloatCorner);
        }
        if (floating) column.post(this::updateFloatCorner);
        applyNavigationBarStyle();
        updateFloatBack();
    }

    /**
     * 손잡이 줄: 가운데를 끌면 키보드를 옮기고(화면 아래로 더 끌어 놓으면 아래 키보드로 돌아간다), 오른쪽 모서리를 끌면
     * 폭과 키 높이를 바꾼다. 놓으면 그 자리·크기를 프로필마다 저장한다 (크기는 떠 있는 키보드에만 쓴다).
     */
    private View buildFloatHandle() {
        FrameLayout handle = new FrameLayout(this);
        handle.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, FLOAT_HANDLE_DP)));
        handle.setContentDescription(L.t("키보드 옮기기", "Move keyboard"));
        handle.setVisibility(View.GONE);
        View pill = new View(this);
        pill.setBackground(Ui.round(theme.hint, Ui.dp(this, 2)));
        handle.addView(pill, new FrameLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 4), Gravity.CENTER));
        final int hint = theme.hint;
        View grip = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(android.graphics.Canvas c) {
                paint.setColor(hint);
                paint.setStrokeWidth(Ui.dp(getContext(), 2));
                paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                float s = Ui.dp(getContext(), 10), r = getWidth() - Ui.dp(getContext(), 10), b = getHeight() - Ui.dp(getContext(), 6);
                c.drawLine(r - s, b, r, b - s, paint);
                c.drawLine(r - s / 2, b, r, b - s / 2, paint);
            }
        };
        grip.setContentDescription(L.t("키보드 크기 조절", "Resize keyboard"));
        handle.addView(grip, new FrameLayout.LayoutParams(Ui.dp(this, 48), ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.END | Gravity.CENTER_VERTICAL));
        handle.setOnTouchListener((v, e) -> onFloatDrag(e, false));
        grip.setOnTouchListener((v, e) -> onFloatDrag(e, true));
        return handle;
    }

    private float dragRawX, dragRawY;
    private int dragStartLift, dragStartTop, dragStartW, dragStartH, dragOtherH;
    /** 끌기를 시작할 때의 키 높이 비율 (%). 크기 조절 미리 보기가 움직일 때마다 설정을 다시 읽지 않게 둔다. */
    private float dragStartHPct = 100f;
    /** 손잡이를 끄는 중인지 (그동안은 column 높이가 바뀌어도 자리를 다시 맞추지 않는다). */
    private boolean floatDragging;
    /** 이번 끌기가 크기 조절인지 (아니면 옮기기). */
    private boolean floatResizing;
    /** 옮기기에서 화면 아래로 충분히 끌어 놓으면 아래 키보드로 돌아갈 상태인지. */
    private boolean floatDocking;
    /** 크기 조절 중의 폭(%)·키 높이(%) (놓을 때 저장한다). */
    private float resizeWidthPct, resizeHeightPct;
    /** 크기를 바꾼 직후, 새 column 높이가 놓이기 전까지 쓸 예상 높이 (-1 = 없음). */
    private int floatHeightHint = -1;

    private boolean onFloatDrag(MotionEvent e, boolean resize) {
        if (!floatingApplied) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragRawX = e.getRawX();
                dragRawY = e.getRawY();
                dragStartLift = currentLift();
                dragStartTop = floatTop.getHeight();
                dragStartW = column.getWidth();
                dragStartH = column.getHeight();
                dragStartHPct = floatHeightPct();
                // 키 높이 비율을 따르는 부분: 자판과 도구 막대(여백 빼고). 나머지(손잡이, 영역 여백)는 그대로다.
                dragOtherH = dragStartH - keyboard.getHeight()
                        - (topSlot.getVisibility() == View.VISIBLE ? toolbarHeight : 0);
                floatDragging = true;
                floatResizing = resize;
                floatDocking = false;
                column.setPivotX(0);
                column.setPivotY(0);
                if (resize) veilFloatCard();
                feedback.onToolbar();
                break;
            case MotionEvent.ACTION_MOVE:
                if (!floatDragging) break;
                float dx = e.getRawX() - dragRawX, dy = e.getRawY() - dragRawY;
                if (floatResizing) previewFloatResize(dx, dy);
                else previewFloatMove(dx, dy);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!floatDragging) break;
                floatDragging = false;
                if (floatResizing) commitFloatResize();
                else if (floatDocking && e.getActionMasked() == MotionEvent.ACTION_UP) dockFloating();
                else commitFloatMove();
                break;
            default:
                break;
        }
        return true;
    }

    /** 옮기기: 레이아웃은 그대로 두고 translation만 바꾼다. 화면 아래 끝을 넘겨 끌면 살짝 따라 내려가며 흐려진다 (놓으면 돌아간다). */
    private void previewFloatMove(float dx, float dy) {
        int left = column.getLeft();
        column.setTranslationX(Math.max(-left, Math.min(body.getWidth() - left - dragStartW, dx)));
        float ty;
        if (dy <= dragStartLift) {
            ty = Math.max(-dragStartTop, dy);
        } else {
            float over = dy - dragStartLift;
            ty = dragStartLift + Math.min(over * 0.35f, root.getPaddingBottom() + Ui.dp(this, 16));
        }
        column.setTranslationY(ty);
        updateVeilOutline();
        // 카드 아래쪽이 화면 아래 끝에 닿으면 (처음부터 닿아 있었으면 조금이라도 아래로 끌면) 놓을 때 아래 키보드로 돌아간다.
        boolean docking = dy >= dragStartLift && dy > Ui.dp(this, FLOAT_DOCK_DP);
        if (docking != floatDocking) {
            floatDocking = docking;
            if (docking) veilFloatCard();
            else unveilFloatCard();
            feedback.onToolbar();
        }
    }

    private void commitFloatMove() {
        float tx = column.getTranslationX();
        float ty = Math.min(column.getTranslationY(), dragStartLift);
        int free = body.getWidth() - dragStartW;
        int x = free > 0 ? Math.round((column.getLeft() + tx) * 1000f / free) : Prefs.FLOAT_POS_X_DEFAULT;
        int liftDp = Math.round((dragStartLift - ty) / getResources().getDisplayMetrics().density);
        prefs.setFloatPos(prefs.floatScreen(this), x, liftDp);
        applyOneHand();
        resetFloatPreviewAfterLayout();
    }

    /** 화면 아래로 끌어 놓았다: 자리는 저장하지 않고(다음에 켜면 원래 자리) 아래 키보드로 돌아간다. */
    private void dockFloating() {
        resetFloatPreview();
        setOneHand(Prefs.ONE_HAND_OFF);
    }

    /**
     * 크기 조절: 왼쪽 위를 고정한 scale로 미리 보인다 (자판을 다시 배치하지 않아 끊기지 않는다).
     * 오른쪽·아래가 화면 끝에 닿으면 왼쪽·위로 밀어 자란다. 키 높이 비율에 맞춰 키 영역만 늘고 줄어든다고 보고 높이를 잰다.
     */
    private void previewFloatResize(float dx, float dy) {
        int bodyW = body.getWidth();
        if (bodyW <= 0 || dragStartW <= 0 || dragStartH <= 0) return;
        resizeWidthPct = Math.max(Prefs.FLOAT_WIDTH_MIN, Math.min(Prefs.FLOAT_WIDTH_MAX, (dragStartW + dx) * 100f / bodyW));
        float newW = bodyW * resizeWidthPct / 100f;
        int keyH = Math.max(1, dragStartH - dragOtherH);
        float startHPct = dragStartHPct;
        float hPct = startHPct * (keyH + dy) / keyH;
        float maxGrow = dragStartLift + dragStartTop;   // 아래쪽 여유 + 위쪽 여유
        hPct = Math.min(hPct, startHPct * (keyH + maxGrow) / keyH);
        resizeHeightPct = Math.max(Prefs.FLOAT_HEIGHT_MIN, Math.min(Prefs.FLOAT_HEIGHT_MAX, hPct));
        float newH = dragOtherH + keyH * resizeHeightPct / startHPct;
        column.setScaleX(newW / dragStartW);
        column.setScaleY(newH / dragStartH);
        int left = column.getLeft();
        column.setTranslationX(Math.max(-left, Math.min(0, bodyW - left - newW)));
        column.setTranslationY(Math.max(-dragStartTop, Math.min(0, dragStartLift - (newH - dragStartH))));
        updateVeilOutline();
    }

    private void commitFloatResize() {
        Prefs p = prefs.profileView(profile());
        int bodyW = body.getWidth();
        if (bodyW <= 0 || column.getScaleX() == 1f && column.getScaleY() == 1f) {
            resetFloatPreview();
            return;
        }
        float newW = dragStartW * column.getScaleX(), newH = dragStartH * column.getScaleY();
        float left = column.getLeft() + column.getTranslationX();
        float free = bodyW - newW;
        int x = free > 0.5f ? Math.round(left * 1000f / free) : Prefs.FLOAT_POS_X_DEFAULT;
        // 위쪽 끝을 고정한다: 새 띄운 높이 = 처음 띄운 높이 - (늘어난 높이) - (위로 민 만큼).
        float lift = dragStartLift - (newH - dragStartH) - column.getTranslationY();
        float density = getResources().getDisplayMetrics().density;
        floatHeightHint = Math.round(newH);   // 새 높이가 놓이기 전에 띄운 높이를 옛 높이로 줄이지 않게
        int liftDp = Math.round(Math.max(0, lift) / density);
        p.setFloatGeometry(prefs.floatScreen(this), Math.round(resizeWidthPct), Math.round(resizeHeightPct), x, liftDp);
        keyboard.cancelAll();
        applySettings();   // 키 높이·글자 크기·자판 폭을 새 크기로 (applyOneHand 포함)
        resetFloatPreviewAfterLayout();
    }

    /** 흐림을 걷고 떠 있는 키보드면 윤곽선만 남긴다. */
    private void unveilFloatCard() {
        column.setForeground(floatingApplied ? floatCardFront(0) : null);
        if (Build.VERSION.SDK_INT >= 31) column.setRenderEffect(null);
        if (veilOutline != null) {
            body.getOverlay().remove(veilOutline);
            veilOutline = null;
        }
    }

    /** 미리 보기로 바꾼 translation·scale·흐림을 지운다. */
    private void resetFloatPreview() {
        unveilFloatCard();
        column.setTranslationX(0);
        column.setTranslationY(0);
        column.setScaleX(1f);
        column.setScaleY(1f);
        column.setAlpha(1f);
        floatDocking = false;
    }

    /** 새 배치가 놓인 그 프레임에 미리 보기를 지운다 (손을 뗄 때 한 프레임 튀지 않게). */
    private void resetFloatPreviewAfterLayout() {
        final View c = column;
        c.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                c.getViewTreeObserver().removeOnPreDrawListener(this);
                floatHeightHint = -1;   // 새 배치가 놓였다
                if (!floatDragging) resetFloatPreview();
                return true;
            }
        });
        c.invalidate();
    }

    private int currentLift() {
        return liftSpace.getVisibility() == View.VISIBLE ? liftSpace.getLayoutParams().height : 0;
    }

    /**
     * 떠 있는 키보드 창의 높이: 상태 표시줄 아래부터 화면 아래까지 (px). root의 최소 높이로 쓴다.
     * 키보드 창은 상태 표시줄이 숨겨져 있어도 그 아래에 놓이므로 보이는지와 상관없이 뺀다 (안 빼면 창보다 커져 아래가 잘린다).
     * 창 관리자에 묻는 일(프로세스 사이 호출)이라, 올라올 때·화면 설정이 바뀔 때만 다시 재고 그 사이에는 기억해 둔 값을 쓴다.
     */
    private int floatWindowHeight() {
        if (floatWindowPx >= 0) return floatWindowPx;
        int h = Math.max(0, getResources().getDisplayMetrics().heightPixels - Ui.dp(this, 24));
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                android.view.WindowManager wm = getWindow() != null && getWindow().getWindow() != null
                        ? getWindow().getWindow().getWindowManager() : null;
                if (wm != null) {
                    android.view.WindowMetrics m = wm.getCurrentWindowMetrics();
                    h = Math.max(0, m.getBounds().height() - m.getWindowInsets().getInsetsIgnoringVisibility(
                            WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top);
                }
            } catch (RuntimeException ignored) {
                // 창 관리자에 물을 수 없다: 화면 높이로 어림한 값을 쓴다
            }
        }
        floatWindowPx = h;
        return h;
    }

    /** 기억해 둔 떠 있는 키보드 창의 높이 (-1 = 다시 잰다). */
    private int floatWindowPx = -1;

    /** 띄운 높이(px)를 키보드가 상태 표시줄 아래에 다 들어가는 만큼으로 줄인다 (화면을 돌리거나 키보드 높이가 바뀌어도). */
    private int clampFloatLift(int px) {
        int columnH = floatHeightHint > 0 ? floatHeightHint
                : column.getHeight() > 0 ? column.getHeight() : toolbarHeight + keyboardHeight + Ui.dp(this, FLOAT_HANDLE_DP);
        int max = floatWindowHeight() - root.getPaddingBottom() - columnH;
        return Math.max(0, Math.min(max, px));
    }

    // ---------------------------------------------------------------- 입력 시작/종료

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        initialTextFresh = true;
        hwForwarded.clear();
        lineEndAt = -1;   // 줄 맨 뒤로 보낸 자리는 다른 입력란에서는 뜻이 없다
        clearGlide();
        if (!restarting) dismissDeleteUndo();
        else deleteUndoSelection(attribute.initialSelStart, attribute.initialSelEnd);
        // 외장 키보드를 쓰면 자판 화면이 뜨지 않아 onStartInputView가 불리지 않는다. 입력란에 맞는 언어는 여기서도 정한다.
        applyFieldLanguage(attribute, restarting);
        if (autofill != null) autofill.onStartInput(attribute.fieldId, attribute.inputType, restarting);
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        boolean appearing = windowHidden;   // 내려가 있던 키보드가 이제 올라온다
        windowHidden = false;   // 창이 실제로 보이기(onWindowShown) 전에 불리므로 여기서도 켠다
        if (KeyboardTheme.of(this) != theme) {
            setInputView(onCreateInputView());
        }
        applySettings();
        if (appearing) {
            // 내릴 때의 모습(사라진 카드, 미끄러지던 자판)은 올라올 때 되돌린다.
            if (root != null) root.setTranslationY(0);
            if (floatingApplied) prepareFloatEnter();
            else if (column != null) resetFloatPreview();
        }
        InputConnection startIc = getCurrentInputConnection();
        // 같은 입력란을 앱이 다시 연결했을 뿐이고(검색창이 글자마다 결과를 새로 고칠 때 등) 조합하던 글자가 커서 앞에
        // 그대로 있으면, 조합을 이어 간다. 비우면 다음 자모가 새 글자로 시작해 '김'이 'ㄱㅣㅁ'으로 갈라진다.
        String keep = restarting ? composingBeforeCursor(startIc, info.initialSelStart, info.initialSelEnd) : null;
        if (keep == null) {
            composer.reset();
            hadComposing = false;
        }
        lostComposing = keep;
        if (hanjaTarget != null && (!restarting || !hanjaStillThere())) closeHanja();
        resetCjk();
        // 다른 앱에 다녀오면 입력란에 조합 중 표시(밑줄)가 남아 있는 일이 있다. 조합 상태는 위에서 비웠으므로
        // 그 표시도 확정해 둔다. 그대로 두면 다음 글자의 setComposingText가 남은 조합 영역(마지막 글자)을 덮어 지운다.
        // (이어 가는 조합은 다음 입력 때 그 글자를 다시 조합 영역으로 만든다.)
        if (startIc != null) startIc.finishComposingText();
        lastWasSpace = false;
        // 번역 줄: 같은 입력란을 다시 연결했으면(글자마다 입력란을 새로 고치는 앱 등) 번역 줄과 원문을 그대로 둔다.
        // 위에서 조합기를 비웠으므로 원문에서 조합하던 글자는 그대로 확정한다. 다른 입력란이면 자판으로 돌아간다.
        if (panel == PANEL_TRANSLATE) {
            if (restarting && translateAllowed()) {
                search.append(searchComposing);
                searchComposing = "";
                updateTranslate();
            } else {
                showPanel(PANEL_KEYBOARD);
            }
        }
        if (!restarting || panel == PANEL_SEARCH) showPanel(PANEL_KEYBOARD);
        int cls = info.inputType & InputType.TYPE_MASK_CLASS;
        suggestAllowed = suggestAllowedFor(info);
        fieldKind = fieldKindFor(info);
        shortcutAllowed = shortcutAllowedFor(info);
        domainField = domainFieldFor(info);
        passwordField = passwordFieldFor(info);
        // 시크릿 모드 등 앱이 학습하지 말라고 표시한 입력란에서는 단어를 학습하지 않는다 (추천은 그대로).
        learnAllowed = (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0;
        if (keyboard != null) {
            // 비밀번호 칸·학습하지 말라고 한 칸에서는 터치도 배우지 않는다 (판정에는 배운 값을 그대로 쓴다).
            keyboard.touchReset();
            keyboard.setTouchLearning(learnAllowed && !passwordField);
        }
        applyCjkLearning();
        mirror.start(info.initialSelStart, info.initialSelEnd);
        typingWord = false;   // 새 입력란: 아직 아무것도 입력하지 않았다
        if (initialTextFresh) seedMirror(info);
        initialTextFresh = false;
        selStart = info.initialSelStart;
        selEnd = info.initialSelEnd;
        forgetCursorEdges();
        clearSuggestions();
        applyFieldLanguage(info, restarting);
        if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
                || cls == InputType.TYPE_CLASS_DATETIME) {
            setLayoutKind(KeyboardLayout.NUMBER);
        } else {
            setLayoutKind(lettersKind());
        }
        if (lostComposing != null && !(korean && lettersLayout())) {
            // 이 입력란에서는 한글 자판으로 시작하지 않는다: 이어 가던 조합은 버린다 (글자는 입력란에 확정된 그대로다).
            composer.reset();
            hadComposing = false;
            lostComposing = null;
        }
        keyboard.setEnterIcon(enterIcon(info));
        if (textEditPanel != null) textEditPanel.setEnterIcon(enterIcon(info));
        setShift(0);
        updateAutoCap();
        warmSuggester();   // 첫 글자부터 추천이 나오도록 미리 읽어 둔다
        scheduleSuggest();
        refreshToolbarVisibility();   // 입력란이 바뀌면 복사한 내용 칩의 가림 여부도 다시 정한다 (비밀번호 입력란)
        applyTopSlotVisibility();
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        finishComposingOnLeave();
        // 내려가 있는 동안 깜빡이며 다시 그리지 않게 (번역 줄은 위에서 원문을 비우며 커서를 다시 켜므로 그 뒤에 끈다)
        if (searchText != null) searchText.setCaretActive(false);
        if (translateText != null) translateText.setCaretActive(false);
        super.onFinishInputView(finishingInput);
        dismissDeleteUndo();   // 지운 글을 붙잡아 두지 않는다
        // 내려가 있는 동안 미리보기를 붙잡지 않는다.
        if (panel == PANEL_IMAGES || (panel == PANEL_SEARCH && searchImages)) showPanel(PANEL_KEYBOARD);
        if (keyboard != null) keyboard.cancelAll();
        keyboardTouching = false;   // 손을 떼는 이벤트 없이 끝났을 수 있다
        if (emojiPanel != null) emojiPanel.dismissTones();
        if (clipPanel != null) clipPanel.dismissDialog();
        if (textEditPanel != null) textEditPanel.cancelRepeat();
        dismissForgetDialog();
        if (cfgLearn) runIo(() -> {   // 바뀐 것이 있을 때만 쓴다
            userWords.save();
            usageHistory.save();
        });
        saveTouchModel();
        saveCjkLearning();
    }

    @Override
    public void onFinishInput() {
        finishComposingOnLeave();
        super.onFinishInput();
        dismissDeleteUndo();
        composer.reset();
        resetCjk();
        hadComposing = false;
        lostComposing = null;
        mirror.forget();
        clearSuggestions();
        if (autofill != null) autofill.clear();   // 입력란을 떠나면 그 칸의 자동 완성 칩도 버린다
        copyPending = false;   // 다른 칸으로 갔으면 지난 칸의 복사 결과는 알리지 않는다
        main.removeCallbacks(copyRefused);
    }

    // ---------------------------------------------------------------- 자동 완성 (Android 11 이상)

    /**
     * 자동 완성 서비스에 칩을 도구 막대 자리에 보여 줄 수 있다고 알린다. 칩은 서비스가 채울 수 있는 칸에서만 온다.
     * 설정에서 껐으면 null을 돌려준다 (그러면 서비스가 앱 안에 원래의 자동 완성 목록을 띄운다).
     */
    @Override
    public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(android.os.Bundle uiExtras) {
        if (autofill == null || !prefs.autofillInline()) return null;
        KeyboardTheme t = theme != null ? theme : KeyboardTheme.of(this);
        // 키보드가 내려가 있는 동안 바꾼 설정은 다시 올라올 때(onStartInputView) 반영되므로, 그보다 먼저 올 수 있는 이 요청은
        // 도구 막대 높이를 설정에서 바로 구한다 (sizeToolbar와 같은 값).
        int height = toolbarHeightPx();
        // 칩은 쪽으로 넘기며 보므로, 한 칩이 칩 줄(왼쪽 도구 버튼을 뺀 폭에서 쪽 넘김 버튼·고정 칩 자리를 뺀 폭)에
        // 들어갈 만큼만 키운다. 긴 글은 서비스가 줄여 보인다.
        int maxWidth = Math.max(Ui.dp(this, 96), Math.min(Ui.dp(this, 260), chipSlotWidth() - autofill.reservedWidth()));
        return autofill.request(t, height, maxWidth);
    }

    /** 칩 줄 자리의 폭 (px): 도구 막대 폭에서 안 가려지는 왼쪽 도구 버튼들의 폭을 뺀 값 ('도구 막대 전체를 쓰기'면 막대 전체). */
    private int chipSlotWidth() {
        int width = toolbar != null && toolbar.getWidth() > 0 ? toolbar.getWidth() : getResources().getDisplayMetrics().widthPixels;
        width -= (toolbar != null ? toolbar.getPaddingLeft() + toolbar.getPaddingRight() : 0);
        if (!prefs.suggestFullBar() && prefs.toolbar()) {
            String[][] order = toolOrder != null ? toolOrder : prefs.toolOrder();
            for (String id : order[0]) {
                if (!prefs.toolShown(id)) continue;
                // 시스템이 onCreateInputView보다 먼저 칩 요청을 부르면 도구 버튼이 아직 없다 (기본 폭으로 센다).
                View button = toolButtonOf(id);
                ViewGroup.LayoutParams lp = button != null ? button.getLayoutParams() : null;
                width -= lp != null && lp.width > 0 ? lp.width : Ui.dp(this, 40);
            }
        }
        return width;
    }

    /** 자동 완성 서비스가 보낸 칩을 보여 준다 (빈 목록이면 감춘다). */
    @Override
    public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response) {
        if (android.os.Build.VERSION.SDK_INT < 30 || autofill == null) return false;
        autofill.setCompact(!Prefs.ONE_HAND_OFF.equals(activeOneHand()));   // 칩을 놓기 전에 지금 모드에 맞춘다
        autofill.show(response.getInlineSuggestions());
        return true;
    }

    @Override
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                                  int candidatesStart, int candidatesEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
        // Only snapshot editor text when a send/clear could require learning the last word.
        boolean mayHaveCleared = newSelStart == 0 && newSelEnd == 0 && oldSelStart > 1 && oldSelStart == oldSelEnd;
        String mirrored = mayHaveCleared ? mirror.text() : null;
        // 이모지 검색 중에도 실제 입력란의 커서 변화는 따라간다
        boolean moved = mirror.onSelection(newSelStart, newSelEnd);
        // 키 입력의 결과가 아닌 커서 변화(사용자가 커서를 옮겼다 등)면 입력 중이 아니다: 단축어를 찾지 않는다.
        if (moved && SystemClock.uptimeMillis() - typedAt > TYPED_SELECTION_MS) {
            typingWord = false;
            if (keyboard != null) keyboard.touchReset();   // 사용자가 커서를 옮겼다: 터치 기록과 글자가 더는 맞지 않는다
        }
        // 메신저의 보내기 버튼처럼 앱이 입력란을 한 번에 비웠다: 스페이스 없이 끝난 마지막 단어도 학습한다.
        if (mirrored != null && !mirror.isValid() && !barInput()) {
            learnFromText(mirrored);
        }
        initialTextFresh = false;   // EditorInfo의 커서 앞 글자는 이제 지난 내용일 수 있다
        boolean hadSelection = selStart >= 0 && selEnd >= 0 && selStart != selEnd;
        selStart = newSelStart;
        selEnd = newSelEnd;
        deleteUndoSelection(newSelStart, newSelEnd);
        if (hanjaTarget != null && !hanjaStillThere()) closeHanja();   // 커서를 옮겼거나 글이 바뀌었다
        // 줄 맨 뒤로 보낸 자리에서 커서가 떠났다: 나중에 우연히 같은 자리로 와도 다시 시도하지 않게 잊는다.
        if (lineEndAt >= 0 && focusPos() != lineEndAt) lineEndAt = -1;
        if (barInput() && userMovedCursor(oldSelStart, oldSelEnd, newSelStart, newSelEnd)) {
            // 사용자가 입력란을 눌러 커서를 옮겼다: 이모지 검색은 닫고, 번역 줄은 입력을 입력란으로 돌린다.
            if (panel == PANEL_SEARCH) {
                scheduleCloseBar();
                return;
            }
            setTranslateFocus(false);
        }
        if (panel == PANEL_SEARCH) return;
        if (panel == PANEL_TRANSLATE) {
            updateTranslateChips();   // 글자를 선택하거나 풀면 '선택 내용 번역' 칩을 띄우거나 감춘다
            if (translateFocus) return;
            // 입력란에 입력하는 중이면 자판 화면처럼 조합 중인 글자를 따라간다 (아래).
        }
        if (textEditPanel != null && panel == PANEL_TEXT_EDIT) updateEditSelectionCount();
        // 글자를 선택하거나 선택을 풀면 선택 편집 칩을 띄우거나 감춘다.
        if (hadSelection != (newSelStart >= 0 && newSelEnd >= 0 && newSelStart != newSelEnd)) onAutofillChipsChanged();
        // 사용자가 커서를 옮기면 조합 중인 글자를 확정하고 조합을 끝낸다.
        // 다만 조합 영역만 사라지고(candidatesEnd == -1) 커서는 조합하던 글자 바로 뒤에 그대로면 사용자가 옮긴 것이 아니다.
        // 바쁜 입력란(카카오톡 검색창 등)은 글자마다 결과를 고치며 조합 영역을 지우거나, 키보드의 편집 중간 상태나 늦은
        // 소식을 보낸다. 이때 조합을 끝내면 다음 자모가 새 글자로 시작해 '김'이 'ㄱㅣㅁ'으로 갈라진다.
        if (hadComposing && (candidatesEnd == -1 || newSelStart != candidatesEnd || newSelEnd != candidatesEnd)) {
            InputConnection ic = getCurrentInputConnection();
            String keep = candidatesEnd == -1 ? composingBeforeCursor(ic, newSelStart, newSelEnd) : null;
            if (keep != null) {
                lostComposing = keep;   // 조합은 이어 가고, 다음 입력 때 조합 영역을 되살린다
            } else {
                composer.reset();
                resetCjk();
                hadComposing = false;
                lostComposing = null;
                if (ic != null) ic.finishComposingText();
                mirror.forget();
            }
        }
        if (composer.isEmpty()) updateAutoCap();
        scheduleSuggest();
    }

    /** 지금 클립보드의 이미지가 키보드가 저장한 이미지면 그 id (아니면 null). */
    private String primaryClipImageId() {
        try {
            ClipData clip = clipSwap != null ? clipSwap.userClip() : null;
            if (clip == null || clip.getItemCount() == 0 || clip.getItemAt(0).getUri() == null) return null;
            return ClipImageProvider.idOf(this, clip.getItemAt(0).getUri());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 지금 클립보드의 텍스트 (이미지이거나 읽지 못하면 null). */
    private CharSequence primaryClipText() {
        try {
            ClipData clip = clipSwap != null ? clipSwap.userClip() : null;
            if (clip == null || clip.getItemCount() == 0) return null;
            ClipData.Item first = clip.getItemAt(0);
            return first.getUri() == null ? first.getText() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * 입력란을 연결할 때 함께 온 커서 앞 글자로 따라 적을 글자를 미리 채운다 (Android 11부터). 첫 글자부터 추천을 찾을 때
     * 앱에 다시 묻지 않아도 된다. 앱이 보내 주지 않았거나 선택 영역이 있으면 예전처럼 처음 필요할 때 앱에 묻는다.
     * 추천·단축어를 쓰지 않는 칸(비밀번호 등)에서는 읽지 않는다.
     */
    private void seedMirror(EditorInfo info) {
        if (Build.VERSION.SDK_INT < 30) return;
        if (!suggestAllowed && !shortcutAllowed) return;
        if (!cfgWords && !cfgShortcuts) return;   // 따라 적은 글자는 추천·학습·단축어에만 쓴다 (applySettings가 먼저 불렸다)
        int sel = info.initialSelStart;
        if (sel < 0 || sel != info.initialSelEnd) return;
        CharSequence before;
        try {
            before = info.getInitialTextBeforeCursor(TextMirror.KEEP, 0);
        } catch (RuntimeException e) {
            return;
        }
        if (before == null) return;
        // 요청보다 덜 왔더라도 커서 위치보다 짧으면 앱이 잘라 보낸 것이라, 입력란의 처음부터라고 보지 않는다.
        int requested = before.length() < TextMirror.KEEP && before.length() != sel ? before.length() : TextMirror.KEEP;
        mirror.fill(before, requested);
    }

    /**
     * 이메일 입력란이나 앱이 영어 입력을 요청한 칸이면 영어 자판으로 시작하고, 그런 칸을 떠나면 원래의 한글로 돌아간다.
     * 설정에 저장한 언어는 바꾸지 않는다. 사용자가 그 칸에서 직접 언어를 바꿨으면 그 선택을 따른다.
     * 자판을 놓기(setLayoutKind) 전에 부른다. 추천은 바로 앞에서 비웠다.
     */
    private void applyFieldLanguage(EditorInfo info, boolean restarting) {
        if (prefs.englishFields() && englishFieldFor(info)) {
            if (autoEnglishDeclined != null && (restarting || autoEnglishDeclined.equals(fieldKey(info)))) return;
            autoEnglishDeclined = null;
            if (korean || cjkLang != null) {
                if (cjkComposing()) commitComposing();   // 한글은 예전처럼 건드리지 않는다 (이미 비워져 있다)
                autoEnglishFrom = cjkLang;
                setCjkLang(null);
                korean = false;
                autoEnglish = true;
                languageChanged();
            }
            return;
        }
        autoEnglishDeclined = null;
        if (autoEnglish) {
            autoEnglish = false;
            setCjkLang(cjkAvailable(autoEnglishFrom) ? autoEnglishFrom : null);
            korean = cjkLang == null;
            autoEnglishFrom = null;
            languageChanged();
        }
    }

    /**
     * 영어로 시작할 칸: 이메일 주소 입력란, 앱이 영어(ASCII) 입력을 요청한 칸, 첫 언어로 영어를 알려 준 칸.
     * 인터넷 주소 입력란(웹 브라우저 주소창)은 검색어도 받으므로 빼고, 숫자 등 글자가 아닌 입력란도 뺀다.
     */
    private static boolean englishFieldFor(EditorInfo info) {
        int type = info.inputType;
        if ((type & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int variation = type & InputType.TYPE_MASK_VARIATION;
        if (variation == InputType.TYPE_TEXT_VARIATION_URI) return false;
        if (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS) return true;
        if ((info.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII) != 0) return true;
        android.os.LocaleList hints = info.hintLocales;
        return hints != null && !hints.isEmpty() && "en".equals(hints.get(0).getLanguage());
    }

    /** 입력란을 가리키는 이름 (앱 패키지와 칸 ID). */
    private static String fieldKey(EditorInfo info) {
        return info.packageName + "#" + info.fieldId;
    }

    private static boolean passwordFieldFor(EditorInfo info) {
        int type = info.inputType;
        int cls = type & InputType.TYPE_MASK_CLASS;
        int variation = type & InputType.TYPE_MASK_VARIATION;
        if (cls == InputType.TYPE_CLASS_NUMBER) return variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        return cls == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD);
    }

    private static int enterIcon(EditorInfo info) {
        if ((info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return Icons.ENTER;
        switch (info.imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_SEARCH:
                return Icons.SEARCH;
            case EditorInfo.IME_ACTION_SEND:
                return Icons.SEND;
            case EditorInfo.IME_ACTION_GO:
            case EditorInfo.IME_ACTION_NEXT:
                return Icons.NEXT;
            case EditorInfo.IME_ACTION_DONE:
                return Icons.DONE;
            default:
                return Icons.ENTER;
        }
    }

    // ---------------------------------------------------------------- 자판/패널 전환

    private void setLayoutKind(int kind) {
        layoutKind = kind;
        if (keyboard == null) return;   // 외장 키보드만 쓰면 자판 화면을 만들지 않은 채 언어를 바꿀 수 있다
        if (jaExtraHeight() != appliedJaExtra) updatePanelSizes();   // 일본어 자판만 높이를 따로 정했다
        // 한 손 모드에서는 자·모음 균형 배열의 가운데 빈틈을 없앤 배열을 쓴다.
        Prefs prefs = !Prefs.ONE_HAND_OFF.equals(activeOneHand()) ? this.prefs.oneHandView() : this.prefs;
        // 자·모음 균형 배열의 키 폭·위치는 가로 모드·폴더블 내부 화면일 때 세로 모드와 따로 정한 값을 쓴다.
        // 화면을 돌리면 시스템이 입력 뷰를 다시 만들고(onCreateInputView → applySettings), 입력을 다시 시작하므로 여기서 방향을 읽으면 된다.
        prefs = prefs.profileView(profile());
        // 상세 배열(자·모음 균형 배열·분리 키보드)은 한글·영어·기호 자판이 따로 정한다 (영어·기호 자판은 한글 자판을 따라갈 수 있다).
        prefs = prefs.boardView(boardFor(kind));
        KeyboardLayout l;
        switch (kind) {
            case KeyboardLayout.ENGLISH:
                l = KeyboardLayout.english(prefs);
                break;
            case KeyboardLayout.SYMBOLS:
                l = KeyboardLayout.symbols(backLabel(), prefs);
                break;
            case KeyboardLayout.SYMBOLS_2:
                l = KeyboardLayout.symbols2(backLabel(), prefs);
                break;
            case KeyboardLayout.JAPANESE:
                l = KeyboardLayout.japanese(prefs, prefs.jaQwerty());
                break;
            case KeyboardLayout.CHINESE:
                l = KeyboardLayout.chinese(prefs);
                break;
            case KeyboardLayout.NUMBER:
                l = KeyboardLayout.numberPad(KeyboardLayout.NUMBER_PAD_SYMBOLS_LABEL, backLabel());
                break;
            default:
                l = KeyboardLayout.korean(prefs);
                break;
        }
        if (domainField && kind != KeyboardLayout.NUMBER) KeyboardLayout.useDomainPeriodPopup(l);
        keyboard.setLayout(l);
        applyToolbarEdges();   // 자판이 바뀌면 묶음의 바깥 끝도 달라질 수 있다
        updateLanguagePopup();
        boolean shiftable = kind == KeyboardLayout.ENGLISH || kind == KeyboardLayout.CHINESE
                || (kind == KeyboardLayout.JAPANESE && this.prefs.jaQwerty());
        if (!shiftable && shiftState != 0) setShift(0);
        applySuggestLead();   // 분리 키보드인지에 따라 추천 단어 자리가 달라진다
    }

    private void showPanel(int p) {
        final int was = panel;
        translateClipOpen = false;   // 번역 줄 아래의 클립보드 창은 다른 창으로 가면 닫힌다 (아래에서 창 보이기를 다시 정한다)
        dismissForgetDialog();   // 삭제 확인 줄이 다른 화면(검색창 등) 위에 남지 않게
        if (p != PANEL_KEYBOARD) closeHanja();
        if (p != PANEL_SEARCH && panel == PANEL_SEARCH) {
            if (searchText != null) searchText.setCaretActive(false);
            composer.reset();
            search.setLength(0);
            searchComposing = "";
        }
        if (p != PANEL_TRANSLATE && panel == PANEL_TRANSLATE) closeTranslate();
        if (p != PANEL_IMAGES && panel == PANEL_IMAGES) releaseImages();   // 결과 창은 통째로 버린다 (미리보기·스레드까지)
        if (p != PANEL_KEYBOARD && p != PANEL_SEARCH && !(p == PANEL_TRANSLATE && panel == PANEL_TRANSLATE)) commitComposing();
        if (p != PANEL_TEXT_EDIT) editSelecting = false;   // 선택 모드는 텍스트 편집 창 안에서만 쓴다
        // 텍스트 편집 창에서 연 클립보드 창은 닫으면 텍스트 편집 창으로 돌아간다.
        if (p == PANEL_CLIPBOARD && panel != PANEL_CLIPBOARD) clipReturnPanel = panel == PANEL_TEXT_EDIT ? PANEL_TEXT_EDIT : PANEL_KEYBOARD;
        panel = p;
        if (root == null) return;
        boolean full = fullPanel(p);
        placeTopSlot();
        topSlot.setVisibility(full || (p == PANEL_KEYBOARD && toolbarGone()) ? View.GONE : View.VISIBLE);
        refreshToolbarVisibility();
        onAutofillChipsChanged();   // 자판이 아닌 화면에서는 칩 줄을 가린다
        searchBar.setVisibility(p == PANEL_SEARCH || p == PANEL_IMAGES ? View.VISIBLE : View.GONE);
        resultScroll.setVisibility(p == PANEL_SEARCH && !searchImages ? View.VISIBLE : View.GONE);
        if (imagePanel != null) imagePanel.setVisibility(p == PANEL_IMAGES ? View.VISIBLE : View.GONE);
        if (p == PANEL_TRANSLATE && was != PANEL_TRANSLATE) openTranslate();
        // 창을 열며 조합 중인 글자를 확정했을 수 있다: 그 커서 소식을 사용자가 입력란을 누른 것으로 보지 않는다.
        if ((p == PANEL_TRANSLATE || p == PANEL_SEARCH) && was != p) barEditAt = SystemClock.uptimeMillis();
        if (p != PANEL_TRANSLATE && p != PANEL_SEARCH) main.removeCallbacks(closeBarOnFieldTap);
        if (translateBar != null) {
            translateBar.setVisibility(p == PANEL_TRANSLATE ? View.VISIBLE : View.GONE);
            translateChips.setVisibility(p == PANEL_TRANSLATE ? View.VISIBLE : View.GONE);
        }
        if (p != PANEL_KEYBOARD) clearSuggestions();
        else scheduleSuggest();
        keyboard.cancelAll();
        if (emojiPanel != null) {
            emojiPanel.setVisibility(p == PANEL_EMOJI ? View.VISIBLE : View.GONE);
            emojiPanel.dismissTones();
        }
        if (clipPanel != null) clipPanel.setVisibility(p == PANEL_CLIPBOARD ? View.VISIBLE : View.GONE);
        if (textEditPanel != null) {
            textEditPanel.setVisibility(p == PANEL_TEXT_EDIT ? View.VISIBLE : View.GONE);
            if (p != PANEL_TEXT_EDIT) textEditPanel.cancelRepeat();
        }

        if (p == PANEL_EMOJI) {
            ensureEmojiPanel();
            emojiPanel.setVisibility(View.VISIBLE);
            emojiPanel.setBackLabel(backLabel());
            emojiPanel.reset();
            suggestEmoji();
        } else if (p == PANEL_CLIPBOARD) {
            ensureClipPanel();
            clipPanel.setVisibility(View.VISIBLE);
            refreshClipboard();
        } else if (p == PANEL_TEXT_EDIT) {
            ensureTextEditPanel();
            textEditPanel.setVisibility(View.VISIBLE);
            // 이미 글자를 선택해 두었으면 선택 모드로 연다: 이동 버튼이 그 선택을 넓히거나 줄인다.
            setEditSelecting(hasSelection());
            updateEditSelectionCount();
            // '선택'을 밀 때는 스페이스바 커서 이동과 같은 거리로 한 칸씩, 길게 누르기는 기능키와 같은 시간.
            textEditPanel.setDragConfig(keyboard.cursorStepX(), keyboard.cursorStepY(), prefs.deletePressMs());
            // 상하좌우 버튼을 밀어 끝으로 가는 거리는 기능키·도구 막대 버튼 밀기와 같다.
            textEditPanel.setSwipeThreshold(Ui.dp(this, prefs.fnSwipeThresholdDp()));
            // 되풀이하는 버튼은 기능키 길게 누르기 시간이 지나면 되풀이를 시작한다. ⌫·⌦는 자판 지우기 키처럼
            // '지우는 속도'(초당 글자 수)로 지운다.
            textEditPanel.setRepeatTiming(prefs.deletePressMs(), 1000L / Math.max(1, prefs.deleteRepeatRate()));
            EditorInfo editInfo = getCurrentInputEditorInfo();
            if (editInfo != null) textEditPanel.setEnterIcon(enterIcon(editInfo));
        } else if (p == PANEL_IMAGES) {
            ensureImagePanel();
            scheduleActiveMeasurement();
            imagePanel.setVisibility(View.VISIBLE);
            updateSearch();   // 검색창에 검색어를 커서 없이 보인다
        } else if (p == PANEL_SEARCH) {
            // 이모지 이름은 한글·영어로만 찾으므로 일본어·중국어에서는 검색창에만 영어 자판을 쓴다.
            // (이미지 검색도 검색창의 글자는 한글·영어 자판으로 친다: 일본어·중국어 변환은 입력란에만 쓴다.)
            if (cjkLang != null) setLayoutKind(KeyboardLayout.ENGLISH);
            else if (!lettersLayout()) setLayoutKind(lettersKind());
            keyboard.setEnterIcon(Icons.SEARCH);
            updateSearch();
        } else if (p == PANEL_TRANSLATE) {
            // 이모지 검색처럼 일본어·중국어 자판의 변환은 쓰지 않는다: 원문은 한글·영어 자판으로 친다.
            if (cjkLang != null) setLayoutKind(KeyboardLayout.ENGLISH);
            else if (!lettersLayout()) setLayoutKind(lettersKind());
            EditorInfo ei = getCurrentInputEditorInfo();
            if (ei != null) keyboard.setEnterIcon(enterIcon(ei));
            updateTranslate();
            updateTranslateChips();
        } else {
            if (cjkLang != null && layoutKind == KeyboardLayout.ENGLISH) setLayoutKind(lettersKind());   // 검색에서 돌아왔다
            EditorInfo ei = getCurrentInputEditorInfo();
            if (ei != null) keyboard.setEnterIcon(enterIcon(ei));
        }
        updatePanelSizes();
        if (was == PANEL_IMAGES && p != PANEL_IMAGES && !windowHidden) scheduleLanguageTrim();
        if (was != p && (p == PANEL_CLIPBOARD || (p == PANEL_KEYBOARD
                && (was == PANEL_IMAGES || was == PANEL_CLIPBOARD)))) scheduleActiveMeasurement();
        if (p == PANEL_IMAGES) {
            releaseUnusedPanels();
        } else if (was != p) schedulePanelTrim();
        if (theme.metro && was != p) {
            // Metro UI: 새로 연 창이 스위블(가로축으로 젖혀졌다 서는 움직임)로 들어온다.
            View shown = p == PANEL_EMOJI ? emojiPanel : p == PANEL_CLIPBOARD ? clipPanel
                    : p == PANEL_TEXT_EDIT ? textEditPanel : p == PANEL_IMAGES ? imagePanel
                    // 이모지 검색·번역 줄을 닫을 때는 자판이 그대로 보이던 채라 움직이지 않는다.
                    : p == PANEL_KEYBOARD && was != PANEL_SEARCH && was != PANEL_TRANSLATE ? keyboard : null;
            if (shown != null) Metro.swivelIn(shown);
        }
    }

    /** 도구 막대를 끈 상태로 자판을 보여 주는 중인지. 검색 패널은 도구 막대 자리에 검색창이 있어 해당하지 않는다. */
    private boolean toolbarGone() {
        // 일본어·중국어에서는 변환 후보가 뜰 자리를 늘 남겨 둔다 (후보가 뜰 때마다 자판이 움직이지 않게).
        // 단축어만 켰으면 자리를 늘 남겨 두지 않고, 자동 완성 칩처럼 단축어의 문장이 떠 있는 동안만 그 줄을 보인다.
        return cjkLang == null && !prefs.toolbar() && !toolbarOnlyNow() && !(cfgSuggest && suggestAllowed)
                && panel == PANEL_KEYBOARD && !autofillShowing() && !editHoldsSlot() && !shortcutHoldsSlot()
                // '방금 복사한 내용 붙여넣기' 칩이 떠 있는 동안은 도구 막대를 꺼 두었어도 그 줄을 다시 보인다.
                && !clipChipShowing() && !deleteUndoHoldsSlot() && !hanjaHoldsSlot();
    }

    /** 단축어의 문장이 추천란에 떠 있는지. 도구 막대·단어 추천을 꺼 두었으면 이 동안만 도구 막대 줄이 나타난다. */
    private boolean shortcutHoldsSlot() {
        return shortcutShown && suggestions.length > 0;
    }

    /** 손가락이 자판에 닿아 있는지, 그리고 닿은 순간 선택 편집 칩이 도구 막대 자리를 차지하고 있었는지. */
    private boolean keyboardTouching, editSlotAtTouch;
    /** 닿은 순간 되돌리기 칩이 도구 막대 자리를 차지하고 있었는지 (editSlotAtTouch와 같은 까닭). */
    private boolean undoSlotAtTouch;
    /** 닿은 순간 한자 후보가 도구 막대 자리를 차지하고 있었는지 (editSlotAtTouch와 같은 까닭: 길게 눌러 한자로 바꿀 때). */
    private boolean hanjaSlotAtTouch;

    /**
     * 선택 편집 칩이 도구 막대 자리를 차지하는지. 도구 막대를 아예 없앴으면 칩이 뜰 때 그 줄이 생겨 키보드가 높아지는데,
     * 스페이스바를 길게 눌러 선택하는 동안 높이가 바뀌면 창이 다시 배치되며 손가락 좌표가 줄 높이만큼 튀어 커서가
     * 엉뚱하게 움직이고, 그 때문에 선택이 풀렸다 생겼다 하며 줄이 생겼다 없어졌다를 되풀이한다.
     * 그래서 자판을 누르고 있는 동안은 누른 순간의 상태를 지키고, 손을 뗀 뒤에 맞춘다 (onKeyboardTouch).
     */
    private boolean editHoldsSlot() {
        return keyboardTouching ? editSlotAtTouch : editShowing();
    }

    /** 되돌리기 칩이 도구 막대 자리를 차지하는지. 자판을 누르고 있는 동안은 {@link #editHoldsSlot}처럼 높이를 바꾸지 않는다. */
    private boolean deleteUndoHoldsSlot() {
        return keyboardTouching ? undoSlotAtTouch : deleteUndoShowing();
    }

    /** 한자 후보가 도구 막대 자리를 차지하는지. 자판을 누르고 있는 동안은 {@link #editHoldsSlot}처럼 높이를 바꾸지 않는다. */
    private boolean hanjaHoldsSlot() {
        return keyboardTouching ? hanjaSlotAtTouch : hanjaTarget != null;
    }

    private void onKeyboardTouch(int action) {
        if (action == MotionEvent.ACTION_DOWN) {
            editSlotAtTouch = editShowing();
            undoSlotAtTouch = deleteUndoShowing();
            hanjaSlotAtTouch = hanjaTarget != null;
            keyboardTouching = true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (!keyboardTouching) return;
            keyboardTouching = false;
            // 누르는 동안 미뤄 둔 도구 막대 자리를 이제 맞춘다 (자판 처리가 끝난 뒤에).
            if ((editSlotAtTouch != editShowing() || undoSlotAtTouch != deleteUndoShowing()
                    || hanjaSlotAtTouch != (hanjaTarget != null)) && main != null) {
                main.post(this::applyTopSlotVisibility);
            }
        }
    }

    /**
     * 일본어 자판 높이 설정으로 더하거나 뺄 높이 (px). 일본어로 입력하는 동안의 글자·기호 자판에만 쓴다
     * (이모지·클립보드 창과 숫자 패드, 다른 언어는 그대로).
     */
    private int jaExtraHeight() {
        if (!CjkComposer.JA.equals(cjkLang) || panel != PANEL_KEYBOARD) return 0;
        if (layoutKind != KeyboardLayout.JAPANESE && layoutKind != KeyboardLayout.SYMBOLS
                && layoutKind != KeyboardLayout.SYMBOLS_2) return 0;
        int pct = prefs.jaHeight();
        return pct == 100 ? 0 : Math.round(keyRowsHeight * (pct - 100) / 100f);
    }

    private void updatePanelSizes() {
        if (content == null) return;
        boolean full = fullPanel(panel);
        // 외장 키보드로 도구 막대만 보일 때는 자판 자리를 비운다. 이모지·클립보드 창은 그때도 원래 크기로 연다.
        boolean barOnly = toolbarOnlyNow();
        // 번역 줄 아래에 클립보드 창을 열었으면 자판과 칩 줄 자리를 클립보드 창이 쓴다 (전체 높이는 그대로).
        boolean translateClip = translateClipOpen && panel == PANEL_TRANSLATE;
        keyboard.setVisibility(full || barOnly || translateClip || panel == PANEL_IMAGES ? View.GONE : View.VISIBLE);
        // '자판 아래에 두기'에서는 도구 막대를 맨 아래 키 줄 바로 밑에 붙이고, 자판의 아래쪽 여백은 도구 막대 밑으로 옮긴다
        // (전체 높이는 그대로다). 도구 막대가 안 보이거나 자판이 없으면 여백은 자판에 그대로 둔다.
        int padB = Ui.dp(this, padPrefs().padBottomDp());
        boolean liftBar = prefs.toolbarBottom() && panel == PANEL_KEYBOARD && !barOnly
                && topSlot != null && topSlot.getVisibility() == View.VISIBLE;
        int gap = liftBar ? padB : 0;
        // 위쪽 여백도 키보드 전체의 바깥 여백이다: 도구 막대가 자판 위에 있으면 여백을 도구 막대 위로 옮긴다 (전체 높이는 그대로).
        int padT = Ui.dp(this, padPrefs().padTopDp());
        boolean raiseBar = !prefs.toolbarBottom() && panel == PANEL_KEYBOARD && !barOnly
                && topSlot != null && topSlot.getVisibility() == View.VISIBLE;
        int gapTop = raiseBar ? padT : 0;
        keyboard.setInsets(Ui.dp(this, padPrefs().padLeftDp()), padT - gapTop,
                Ui.dp(this, padPrefs().padRightDp()), padB - gap);
        appliedJaExtra = jaExtraHeight();
        int kbH = keyboardHeight + appliedJaExtra;
        keyboard.setKeyboardHeight(kbH - gap - gapTop);
        if (topSlot != null && topSlot.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) topSlot.getLayoutParams();
            if (slp.bottomMargin != gap || slp.topMargin != gapTop) {
                slp.bottomMargin = gap;
                slp.topMargin = gapTop;
                topSlot.setLayoutParams(slp);
            }
        }
        int h = barOnly && panel != PANEL_IMAGES ? 0 : (full ? keyboardHeight : kbH) - gap - gapTop + (full ? barSlotHeight() : 0)
                + (translateClip ? translateStripHeight() : 0);
        ViewGroup.LayoutParams lp = content.getLayoutParams();
        if (lp != null && lp.height != h) {
            lp.height = h;
            content.setLayoutParams(lp);
        }
        if (emojiPanel != null) setHeight(emojiPanel, keyboardHeight + barSlotHeight());
        if (clipPanel != null) setHeight(clipPanel, translateClip ? h : keyboardHeight + barSlotHeight());
        if (translateChips != null && panel == PANEL_TRANSLATE) translateChips.setVisibility(translateClip ? View.GONE : View.VISIBLE);
        if (textEditPanel != null) setHeight(textEditPanel, keyboardHeight + barSlotHeight());
        if (imagePanel != null) setHeight(imagePanel, h);   // 결과는 자판 자리를 쓴다 (외장 키보드로 도구 막대만 보일 때도)
        // 자판 위에 도구 막대가 있으면 키 미리보기가 그 위까지 올라갈 수 있다 (아래에 두었거나 껐으면 자판 안에서 멈춘다).
        keyboard.setOverflowTop(panel == PANEL_SEARCH ? toolbarHeight + (searchImages ? 0 : resultStripHeight())
                : panel == PANEL_TRANSLATE ? toolbarHeight + translateStripHeight()
                : toolbarGone() || prefs.toolbarBottom() ? 0 : barSlotHeight());
    }

    private static void setHeight(View v, int h) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp != null && lp.height != h) {
            lp.height = h;
            v.setLayoutParams(lp);
        }
    }

    /** 이모지·클립보드 패널을 만들 때 쓴 맨 위 줄 높이 (도구 막대 높이). 높이 설정이 바뀌면 패널을 다시 만든다. */
    private int emojiPanelTop, clipPanelTop, textEditPanelTop;

    /**
     * 도구 막대 높이가 바뀌었으면, 예전 높이로 만든 이모지·클립보드 패널을 버린다 (다음에 열 때 새 높이로 만든다).
     * 지금 보고 있는 패널은 그대로 둔다.
     */
    private void dropStalePanels() {
        if (emojiPanel != null && emojiPanelTop != toolbarHeight && panel != PANEL_EMOJI && panel != PANEL_SEARCH) {
            // 패널만 버린다 (읽어 둔 이모지 데이터는 그대로 두고 새 패널에 다시 넘긴다).
            emojiPanel.dismissTones();
            if (content != null) content.removeView(emojiPanel);
            emojiPanel = null;
        }
        if (clipPanel != null && clipPanelTop != toolbarHeight && !clipShown()) releaseClipboard();
        if (textEditPanel != null && textEditPanelTop != toolbarHeight && panel != PANEL_TEXT_EDIT) releaseTextEdit();
    }

    /**
     * 이모지·클립보드 창이 키보드의 여백 설정(좌우·위·아래)을 따르게 한다. 맨 위 줄은 도구 막대와 같은 좌우 여백,
     * 이모지 격자·아래 줄과 클립보드 카드는 자판 키의 가장자리에 맞춘다.
     */
    private void applyPanelInsets() {
        int l = Ui.dp(this, padPrefs().padLeftDp()), r = Ui.dp(this, padPrefs().padRightDp());
        int halfGap = Ui.dp(this, prefs.keyGapXDp()) / 2;
        int t = Ui.dp(this, padPrefs().padTopDp()), b = Ui.dp(this, padPrefs().padBottomDp());
        if (emojiPanel != null) emojiPanel.setInsets(l, r, l + halfGap, t, r + halfGap, b);
        if (clipPanel != null) clipPanel.setInsets(l, r, l + halfGap, t, r + halfGap, b);
        if (textEditPanel != null) {
            textEditPanel.setKeyStyle(Ui.dp(this, prefs.keyRadiusDp()), Ui.dp(this, prefs.keyGapXDp()),
                    Ui.dp(this, prefs.keyGapYDp()));
            textEditPanel.setInsets(l, r, l + halfGap, t, r + halfGap, b);
        }
    }

    private void ensureEmojiPanel() {
        if (emojiPanel != null) return;
        // 패널 맨 위 줄(뒤로 가기·검색창)은 도구 막대 자리라 도구 막대 높이를 따른다.
        emojiPanelTop = toolbarHeight;
        emojiPanel = new EmojiPanel(this, theme, toolbarHeight, this);
        emojiPanel.setSizeLevel(prefs.emojiSize());
        applyPanelInsets();
        // 데이터를 읽는 동안 열려도 처음 탭(최근이 있으면 최근 탭)을 바로 고를 수 있게 사용 기록부터 넘긴다.
        emojiPanel.setRecent(EmojiRepository.parseRecent(prefs.recentEmoji()));
        emojiPanel.setPinned(EmojiRepository.parseRecent(prefs.pinnedEmoji()));
        content.addView(emojiPanel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                keyboardHeight + barSlotHeight()));
        final EmojiPanel target = emojiPanel;
        emojiRepo.load(d -> {
            if (target == emojiPanel) target.setData(d, EmojiRepository.parseRecent(prefs.recentEmoji()),
                    EmojiRepository.parseRecent(prefs.pinnedEmoji()));
        });
    }

    /**
     * 이모지 추천에 넘기는 커서 앞 글의 길이. 추천은 마지막 12단어만 보므로(EmojiData.SUGGEST_TOKENS) 12단어가 넉넉히
     * 들어갈 만큼만 읽는다 (한국어 한 단어는 띄어쓰기를 더해 대개 4~5글자, 영어는 6~7글자).
     */
    private static final int EMOJI_SUGGEST_CONTEXT = 160;
    /** 이모지 추천에 넘기는 커서 뒤 글의 길이. 뒤는 처음 6단어만 보므로(EmojiData.SUGGEST_TOKENS_AFTER) 앞의 절반만 읽는다. */
    private static final int EMOJI_SUGGEST_CONTEXT_AFTER = 80;
    /** 이모지 추천을 맡길 때마다 올리는 번호 (화면 스레드에서만 쓴다). 창을 다시 열면 이전 추천을 버린다. */
    private int emojiSuggestSeq;

    /**
     * 이모지 창을 열 때 커서 앞뒤의 글에 맞는 이모지를 골라 최근 탭 맨 위에 보여 준다.
     * 키워드를 훑는 일은 검색과 같은 스레드에서 한다 (EmojiData는 한 스레드에서만 쓴다). 비밀번호 입력란에서는 글을 읽지 않는다.
     */
    private void suggestEmoji() {
        final int seq = ++emojiSuggestSeq;
        final EmojiPanel target = emojiPanel;
        InputConnection ic = getCurrentInputConnection();
        if (target == null || ic == null || !shortcutAllowed || !prefs.emojiSuggest()) return;
        CharSequence before = ic.getTextBeforeCursor(EMOJI_SUGGEST_CONTEXT, 0);
        CharSequence after = ic.getTextAfterCursor(EMOJI_SUGGEST_CONTEXT_AFTER, 0);
        boolean noBefore = before == null || before.length() == 0;
        boolean noAfter = after == null || after.length() == 0;
        if (noBefore && noAfter) return;
        String read = noBefore ? "" : before.toString();
        if (read.length() >= EMOJI_SUGGEST_CONTEXT) {
            // 앞이 잘렸을 수 있다. 잘린 첫 단어('…생일'이 아니라 '…일')로 엉뚱하게 맞추지 않도록 버린다.
            int space = 0;
            while (space < read.length() && !Character.isWhitespace(read.charAt(space))) space++;
            read = read.substring(space);
        }
        String readAfter = noAfter ? "" : after.toString();
        if (readAfter.length() >= EMOJI_SUGGEST_CONTEXT_AFTER) {
            // 뒤가 잘렸을 수 있다. 잘린 마지막 단어('생일…'이 아니라 '생…')는 버린다.
            int space = readAfter.length();
            while (space > 0 && !Character.isWhitespace(readAfter.charAt(space - 1))) space--;
            readAfter = readAfter.substring(0, space);
        }
        final String text = read;
        final String textAfter = readAfter;
        emojiRepo.load(d -> {
            if (seq != emojiSuggestSeq || target != emojiPanel || panel != PANEL_EMOJI) return;
            try {
                searchIo.execute(() -> {
                    List<String> found = d.suggest(text, textAfter, 16);
                    if (found.isEmpty()) return;
                    main.post(() -> {
                        if (seq == emojiSuggestSeq && target == emojiPanel && panel == PANEL_EMOJI) {
                            target.setSuggestions(found);
                        }
                    });
                });
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // 서비스가 끝나는 중
            }
        });
    }

    /** 자판과 도구 막대 자리를 모두 덮는 창(이모지·클립보드·텍스트 편집)인지. */
    private static boolean fullPanel(int p) {
        return p == PANEL_EMOJI || p == PANEL_CLIPBOARD || p == PANEL_TEXT_EDIT;
    }

    private void ensureTextEditPanel() {
        if (textEditPanel != null) return;
        // 맨 위 줄(뒤로 가기·제목·실행 취소·다시 실행)은 도구 막대 자리라 도구 막대 높이를 따른다.
        textEditPanelTop = toolbarHeight;
        textEditPanel = new TextEditPanel(this, theme, toolbarHeight, this);
        applyPanelInsets();
        content.addView(textEditPanel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                keyboardHeight + barSlotHeight()));
    }

    private void ensureClipPanel() {
        if (clipPanel != null) return;
        // 패널 맨 위 줄(뒤로 가기·제목·모두 지우기)은 도구 막대 자리라 도구 막대 높이를 따른다.
        clipPanelTop = toolbarHeight;
        clipPanel = new ClipboardPanel(this, theme, toolbarHeight, this);
        applyPanelInsets();
        content.addView(clipPanel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                keyboardHeight + barSlotHeight()));
    }

    // ---------------------------------------------------------------- KeyboardView.Listener

    @Override
    public void onKeyPress(Key key) {
        deleteRepeatChecked = false;
        heldDeleteRead = false;
        deleteUndo.endRun();
        feedback.onKey(key);
    }

    /** 밀기·길게 누르기가 인식됐다 (KeyboardView가 알려 준다). Fn 키 탭처럼 기능을 실행하는 탭은 여기로 오지 않는다. */
    @Override
    public void onGesture(Key key) {
        feedback.onGesture(key);
    }

    @Override
    public void onPopupOpen() {
        feedback.onPopup();
    }

    @Override
    public void onKeyRepeat(Key key) {
        feedback.onRepeat(key.type);
        lastWasSpace = false;
        // 탭이 아니라 길게 눌러 입력하는 것이라 연속 탭(쌍자음·이중모음) 판단에서 빠진다.
        typeText(shiftState != 0 && lettersLayout() ? key.shifted : key.output, false);
    }

    @Override
    public void onKeyTap(Key key) {
        if (key.type != Key.SPACE) lastWasSpace = false;
        switch (key.type) {
            case Key.CHAR:
                if (shiftState != 0 && lettersLayout()) {
                    typeText(key.shifted, false);
                } else {
                    typeText(key.output, true);
                }
                break;
            case Key.SPACE:
                handleSpace();
                break;
            case Key.DELETE:
                handleDelete();
                break;
            case Key.ENTER:
                handleEnter();
                break;
            case Key.SHIFT:
                handleShift();
                break;
            case Key.TO_SYMBOLS:
                commitComposing();
                // '기호 자판 대신 숫자 패드 사용': 글자 자판의 기호 키는 숫자 패드를, 숫자 패드의 ?!@ 키는 기호 자판을 연다.
                if (prefs.numberPadForSymbols() && !numberPadOpen()) openNumberPad();
                else setLayoutKind(KeyboardLayout.SYMBOLS);
                break;
            case Key.TO_LETTERS:
                setLayoutKind(lettersKind());
                updateAutoCap();
                break;
            case Key.SYMBOL_PAGE:
                setLayoutKind(layoutKind == KeyboardLayout.SYMBOLS ? KeyboardLayout.SYMBOLS_2 : KeyboardLayout.SYMBOLS);
                break;
            case Key.LANGUAGE:
                // 일본어 12키 자판에서 글자를 조합하는 동안에는 Gboard처럼 ゛゜小 키로 쓴다.
                if (languageKeyIsMark()) typeCjk("゛");
                else {
                    toggleLanguage();
                    lettersAfterSymbolLanguageKey();
                }
                break;
            case Key.EMOJI:
            case Key.EMOJI_KEY:
                showPanel(PANEL_EMOJI);
                break;
            case Key.CLIPBOARD:
                showPanel(PANEL_CLIPBOARD);
                break;
            case Key.VOICE:
                startVoiceInput();
                break;
            case Key.HANJA:
                toggleHanja();
                break;
            case Key.CURSOR_PAD:
                break;   // 밀어야 커서가 움직인다 (KeyboardView)
            case Key.CURSOR_LEFT:
            case Key.CURSOR_RIGHT:   // 일본어 12키 자판의 ◀·▶
                forgetCursorEdges();
                moveCursor(key.type == Key.CURSOR_LEFT ? -1 : 1);
                break;
            default:
                break;
        }
    }

    @Override
    public void onKeySwipe(Key key, String text) {
        lastWasSpace = false;
        typeText(text, false);
    }

    // ---------------------------------------------------------------- 그어 쓰기

    /** '그어 쓰기'를 켰는지. */
    private boolean cfgGlide;
    /**
     * 방금 그어 넣은 단어. 커서 바로 앞에 그대로 있는 동안 추천란에 함께 찾은 다른 후보를 보이고(골라 바꾼다), ⌫ 한 번으로
     * 통째로 지운다. 없으면 null.
     */
    private String glideWord;
    /** glideWord와 함께 찾은 후보 (첫째가 glideWord). */
    private String[] glideCandidates = new String[0];
    /**
     * glideWord 바로 뒤에 글자를 치면 먼저 띄어 쓴다 (다음 단어를 그을 때처럼). 문장 부호는 띄우지 않고 붙인다.
     * 설정 '단어 뒤에 띄어쓰기'(cfgGlideSpace)를 껐으면 띄우지 않는다 (그은 단어에 조사를 쳐서 붙인다).
     */
    private boolean glideSpacePending;
    /** 그어 쓰기 설정: 그은 단어 뒤에 글자를 치면 띄어 쓸지, ⌫ 한 번으로 그은 단어를 통째로 지울지. */
    private boolean cfgGlideSpace, cfgGlideDeleteWord = true;

    private void clearGlide() {
        glideWord = null;
        glideCandidates = new String[0];
        glideSpacePending = false;
    }

    /** 그어 넣은 단어 앞에 띄어쓰기를 넣을지: 커서 앞이 글자·숫자나 단어를 끝내는 문장 부호면 넣는다. */
    static boolean glideNeedsSpace(CharSequence before) {
        if (before == null || before.length() == 0) return false;
        char c = before.charAt(before.length() - 1);
        return Character.isLetterOrDigit(c) || ".,!?;:)]}…~".indexOf(c) >= 0;
    }

    /** 지금 자판에서 그어 쓰기를 받는지 ('사용할 자판'에서 고른 한글·영어 자판). */
    private boolean glideLayout() {
        return layoutKind == KeyboardLayout.ENGLISH && prefs.glideEnglish() || layoutKind == KeyboardLayout.KOREAN && prefs.glideKorean();
    }

    /** 문장 첫 글자를 대문자로 써도 되는 입력란인지 (글 입력란이되 주소·이메일·비밀번호·거르기 칸이 아니다). */
    private boolean capsField() {
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei == null) return false;
        int type = ei.inputType;
        if ((type & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int v = type & InputType.TYPE_MASK_VARIATION;
        return v != InputType.TYPE_TEXT_VARIATION_URI && v != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                && v != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS && v != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && v != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD && v != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                && v != InputType.TYPE_TEXT_VARIATION_FILTER;
    }

    /** 영어 단어를 Shift·문장 첫머리에 맞춘다 (사전은 소문자다). i, i'm, English 같은 말은 늘 대문자로. */
    private String glideCase(String word, CharSequence before) {
        if (korean || word.isEmpty()) return word;
        if (shiftState == 2) return word.toUpperCase(java.util.Locale.ROOT);
        String proper = com.alternative_studios.newswipe.suggest.EnglishCase.proper(word);
        if (proper != null) return proper;
        // 문장 첫머리는 글에서 직접 본다 (자동 대문자로 켜진 Shift에만 기대면 Shift가 아직 안 켜졌거나 입력란이 대문자 설정을
        // 알리지 않을 때 놓친다). 주소·이메일·비밀번호 칸은 빼고.
        boolean sentence = prefs.autoCap() && capsField() && WordSuggester.sentenceStart(before);
        boolean pronounI = word.equals("i") || word.startsWith("i'");
        if (shiftState == 1 || sentence || pronounI) return Character.toUpperCase(word.charAt(0)) + word.substring(1);
        return word;
    }

    @Override
    public boolean glideReady() {
        return cfgGlide && suggestAllowed && panel == PANEL_KEYBOARD && !barInput() && cjkLang == null && glideLayout();
    }

    @Override
    public boolean glideStraightWord(com.alternative_studios.newswipe.suggest.GlideKeys keys, float x0, float y0, float x1, float y1) {
        return suggester.glideStraightWord(keys, x0, y0, x1, y1, korean);
    }

    @Override
    public void onGlideKeys(com.alternative_studios.newswipe.suggest.GlideKeys keys) {
        if (!cfgGlide || !suggestAllowed || cjkLang != null || !glideLayout()) {
            return;
        }
        final boolean lang = korean;
        int gen = suggester.generation();
        runIo(() -> {
            suggester.prepareGlide(keys, lang, gen);
            main.post(() -> trimAfterLoad(lang, gen));
        });
    }

    @Override
    public void onGlide(com.alternative_studios.newswipe.suggest.GlideKeys keys, float[] xs, float[] ys, int n) {
        if (!glideReady()) return;
        if (!suggester.isSettled(korean)) {
            warmSuggester();
            notice(L.t("사전을 읽는 중입니다. 잠시 뒤에 다시 그어 주세요", "Loading the dictionary. Try again in a moment"));
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        dismissDeleteUndo();
        markTyped();
        correctedTo = null;
        commitComposing();
        CharSequence before = ic.getTextBeforeCursor(TextMirror.KEEP, 0);
        mirror.fill(before, TextMirror.KEEP);
        String b = before == null ? "" : before.toString();
        boolean space = glideNeedsSpace(b);
        String prev = korean ? WordSuggester.previousWord(space ? b + " " : b) : null;
        String[] found = suggester.glideIfLoaded(keys, xs, ys, n, prev, korean, WordSuggester.MAX);
        if (found.length == 0) {
            notice(L.t("맞는 단어를 찾지 못했습니다", "No matching word found"));
            return;
        }
        for (int i = 0; i < found.length; i++) found[i] = glideCase(found[i], b);
        if (space) learnCurrentWord(b);   // 앞 단어는 스페이스를 친 것처럼 끝났다
        String word = found[0];
        String inserted = space ? " " + word : word;
        ic.commitText(inserted, 1);
        mirror.commit(inserted);
        glideWord = word;
        glideCandidates = found;
        glideSpacePending = cfgGlideSpace;
        lastWasSpace = false;
        if (shiftState == 1 && !keyboard.isShiftHeld()) setShift(0);
        applySuggestions(word, found, false, -1, false);
        scheduleSuggest();
    }

    /** 그어 넣은 단어가 아직 커서 바로 앞에 그대로 있는지 (그 뒤에 아무것도 치지 않았다). */
    private boolean glideWordBeforeCursor(InputConnection ic) {
        if (glideWord == null || ic == null || !composer.isEmpty() || selStart != selEnd) return false;
        CharSequence b = ic.getTextBeforeCursor(glideWord.length() + 1, 0);
        if (b == null || b.length() < glideWord.length()) return false;
        int at = b.length() - glideWord.length();
        if (!glideWord.contentEquals(b.subSequence(at, b.length()))) return false;
        return at == 0 || !Character.isLetterOrDigit(b.charAt(at - 1));
    }

    /** ⌫: 방금 그어 넣은 단어가 커서 바로 앞에 있으면 통째로 지운다 (설정 '단어 단위로 지우기'). 지웠으면 true. */
    private boolean deleteGlideWord() {
        if (glideWord == null) return false;
        if (!cfgGlideDeleteWord) {   // 여느 ⌫처럼 한 글자씩
            clearGlide();
            return false;
        }
        InputConnection ic = getCurrentInputConnection();
        boolean there = glideWordBeforeCursor(ic);
        String word = glideWord;
        clearGlide();
        if (!there) return false;
        ic.deleteSurroundingText(word.length(), 0);
        offerDeleteUndo(word, "", cursorAfterDelete(word.length()));
        mirror.replaceTail(word.length(), "");
        scheduleSuggest();
        return true;
    }

    /** 그어 넣은 단어 바로 뒤에 글자·숫자를 치려 한다: 먼저 띄어 쓴다. */
    private void spaceAfterGlide(String s) {
        boolean pending = glideSpacePending;
        glideSpacePending = false;
        if (!pending || s.isEmpty() || !Character.isLetterOrDigit(s.codePointAt(0))) return;
        InputConnection ic = getCurrentInputConnection();
        if (!glideWordBeforeCursor(ic)) return;
        learnCurrentWord(null);
        commitText(" ");
    }

    /** 모음 키를 아래로 민 채 멈춰 ㅣ계 이중모음을 연속 입력한다 (ㅜ↓ 멈춤 → ㅠㅠㅠ). 반복 입력 진동을 쓴다. */
    @Override
    public void onKeySwipeRepeat(Key key, String text) {
        feedback.onRepeat(key.type);
        lastWasSpace = false;
        typeText(text, false);
    }

    @Override
    public void onPopupChar(Key key, String text) {
        lastWasSpace = false;
        if (key.type == Key.LANGUAGE) {   // 🌐︎를 위로 밀어 연 말풍선에서 고른 언어
            int i = java.util.Arrays.asList(SPACE_NAMES).indexOf(text);
            if (i >= 0 && !LANGUAGE_IDS[i].equals(currentLanguage())) {
                switchLanguage(LANGUAGE_IDS[i]);
                lettersAfterSymbolLanguageKey();
            }
            return;
        }
        typeText(text, false);
    }

    /** 3×4 숫자 패드를 보이는 중인지 (숫자 입력란에서 떴거나 '기호 자판 대신 숫자 패드 사용'으로 열었다). */
    private boolean numberPadOpen() {
        return layoutKind == KeyboardLayout.NUMBER;
    }

    /** 3×4 숫자 패드를 연다 ('기호 자판 대신 숫자 패드 사용'). 패드의 ?!@ 키는 기호 자판을, 가·ABC 키는 글자 자판을 연다. */
    private void openNumberPad() {
        commitComposing();
        setLayoutKind(KeyboardLayout.NUMBER);
    }

    @Override
    public void onDeleteRepeat(boolean word) {
        // 더 지울 것이 없어 커서가 멈췄으면 진동하지 않는다 (지우기 자체는 예전처럼 보낸다).
        if (!nothingToDelete()) feedback.onRepeat(Key.DELETE);
        if (word) {
            deletingRun = true;   // 누르고 있는 동안 지운 단어를 모두 모아 되돌린다
            onDeleteWord();
            deletingRun = false;
            releaseDeleteRunLater();
            return;
        }
        followHeldDelete();
        // 선택 영역 확인(앱에 묻고 기다리는 호출)은 연속 삭제의 첫 번째에서만 한다.
        // 첫 삭제 뒤에는 선택 영역이 사라지므로 이후에는 묻지 않아도 된다.
        deletingHeld = deleteUndo.holding();
        handleDelete(deleteRepeatChecked);
        deletingHeld = false;
        deleteRepeatChecked = true;
    }

    /**
     * 연속 삭제에서 더 지울 것이 없는지: 조합 중인 글자도, 선택 영역도 없이 커서가 입력란 맨 앞이다 (검색 중이면 검색어가 비었다).
     * 앱이 알려 준 커서 위치로 판단해 앱에 묻지 않는다. 위치를 모르면 지울 것이 있다고 본다.
     */
    private boolean nothingToDelete() {
        if (!composer.isEmpty() || cjkComposing()) return false;
        if (barInput()) return search.length() == 0;   // 검색창·번역 원문 칸: 그 안의 글자만 지운다
        return selStart == 0 && selEnd == 0;
    }

    /** 이번 지우기 키 누름에서 선택 영역을 이미 확인했는지. 키를 누를 때마다 초기화된다. */
    private boolean deleteRepeatChecked;

    private void onDeleteWord() {
        markBarEdit();
        if (barInput()) {
            composer.reset();
            search.setLength(0);
            searchComposing = "";
            updateBar();
            return;
        }
        if (cjkComposing()) {   // 조합 중인 읽기를 모두 지운다
            cancelCjk();
            return;
        }
        commitComposing();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        correctedTo = null;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
            offerDeleteUndo(sel, "", selectionStart());
            mirror.forget();
            scheduleSuggest();
            return;
        }
        CharSequence before = ic.getTextBeforeCursor(64, 0);
        if (before == null || before.length() == 0) return;
        // 단어 단위 커서 이동과 같은 기준(공백 뒤의 글자 묶음, 아니면 문장 부호 하나)으로, 글자(코드 포인트) 단위로 센다.
        // UTF-16 한 칸씩 세면 이모지 같은 두 칸짜리 글자의 반쪽만 지워 깨진 글자가 남는다.
        int n = com.alternative_studios.newswipe.suggest.WordBoundary.distance(before, false);
        if (n <= 0) return;
        ic.deleteSurroundingText(n, 0);
        offerDeleteUndo(before.subSequence(before.length() - n, before.length()), "", cursorAfterDelete(n));
        mirror.replaceTail(n, "");
        scheduleSuggest();
    }

    /**
     * 지우기 키를 위로 밀었을 때: 커서가 있는 줄에서 커서 왼쪽을 모두 지운다 (줄바꿈은 지우지 않는다).
     * 커서가 이미 줄의 맨 앞이면 지우기 키를 한 번 누른 것처럼 윗줄과 합친다.
     */
    private void onDeleteToLineStart() {
        markBarEdit();
        if (barInput()) {
            composer.reset();
            search.setLength(0);
            searchComposing = "";
            updateBar();
            return;
        }
        if (cjkComposing()) {   // 조합 중인 읽기를 모두 지운다
            cancelCjk();
            return;
        }
        commitComposing();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        correctedTo = null;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {   // 선택한 글자가 있으면 그것만 지운다 (단어 지우기와 같다)
            ic.commitText("", 1);
            offerDeleteUndo(sel, "", selectionStart());
        } else if (joinWithPreviousLine(ic)) {
            dismissDeleteUndo();
        } else {
            int before = charsToLineEdge(ic, true);
            if (before > 0) {
                CharSequence text = ic.getTextBeforeCursor(before, 0);
                ic.deleteSurroundingText(before, 0);
                offerDeleteUndo(text, "", cursorAfterDelete(before));
            }
        }
        mirror.forget();
        scheduleSuggest();
    }

    /**
     * 커서 이동 틱 사이의 최소 간격. 빠르게 밀면 한 번의 터치 이벤트에 여러 칸이 움직이는데, 칸마다 진동기를 부르면
     * 진동이 뭉개지고 입력란에 묻는 호출도 늘어나므로 이 간격 안의 칸은 틱 없이(묻지도 않고) 옮긴다.
     */
    private static final long CURSOR_TICK_GAP_MS = 30;
    private long lastCursorTick;

    /** 지금 커서 이동 틱을 울릴 차례인지 (마지막 틱에서 CURSOR_TICK_GAP_MS가 지났는지). */
    private boolean cursorTickDue() {
        return SystemClock.uptimeMillis() - lastCursorTick >= CURSOR_TICK_GAP_MS;
    }

    private void cursorTick() {
        lastCursorTick = SystemClock.uptimeMillis();
        feedback.onRepeat();
    }

    /** 각 방향으로 몇 칸 더 갈 수 있는지 (끝에서 방향 키를 보내 포커스가 다른 영역으로 넘어가지 않게). */
    private final CursorBudget cursorBudget = new CursorBudget();
    private final CursorBudget.TextSource cursorText = (backward, n) -> {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return null;
        return backward ? ic.getTextBeforeCursor(n, 0) : ic.getTextAfterCursor(n, 0);
    };

    /** 좌우 이동에서 커서 위치를 직접 정할 때 쓰는 커서 주변 글. */
    private final CursorWindow cursorWindow = new CursorWindow();
    /** 이 입력란은 커서 주변 글과 위치를 알려 주지 않는다: 이번 밀기에서는 좌우도 방향 키로 옮긴다. */
    private boolean cursorWindowUnsupported;

    /**
     * 방향 키를 보낸 뒤 입력란이 그 키를 처리했다고 볼 때까지의 시간. 앱은 받은 키를 따로 줄 세워 나중에 처리하므로,
     * 그 전에 입력란에 글자나 위치를 물으면 커서가 움직이기 전의 답이 올 수 있다 (그 답을 믿으면 끝을 넘겨 키를 보낸다).
     */
    private static final long ARROW_SETTLE_MS = 100;
    private long lastArrowKey;

    /** 기억한 커서 주변 글과 칸 수를 모두 잊는다 (새로 밀기 시작할 때, 입력란이 바뀌었을 때). */
    private void forgetCursorEdges() {
        cursorBudget.reset();
        cursorWindow.reset();
        cursorWindowUnsupported = false;
    }

    /** 새로 밀어서 커서 이동을 시작했다: 그사이 커서나 글이 바뀌었을 수 있으므로 기억한 칸 수를 잊는다. */
    @Override
    public void onCursorStart() {
        forgetCursorEdges();
    }

    /** 밀어서 커서 이동(스페이스바·분리 키보드 가운데 빈 공간·글자 키): 커서가 실제로 한 칸 움직일 때마다 약한 진동(틱). */
    @Override
    public void onCursorMove(int direction) {
        if (moveCursor(direction) && cursorTickDue()) cursorTick();
    }

    /** 밀어서 커서 이동으로 한 줄 옮긴다. 실제로 움직였을 때만 약한 진동(틱)이 울린다. */
    @Override
    public void onCursorMoveVertical(int direction) {
        if (moveCursorVertical(direction) && cursorTickDue()) cursorTick();
    }

    /**
     * 커서를 왼쪽(-1)/오른쪽(+1)으로 한 칸 옮기고, 실제로 움직였는지 돌려준다. 글의 맨 앞·맨 뒤면 키를 보내지 않는다
     * (일부 앱은 끝에서 받은 방향 키로 다른 화면 영역에 포커스를 넘긴다).
     */
    private boolean moveCursor(int direction) {
        boolean moved = moveCursor(direction < 0 ? CursorBudget.LEFT : CursorBudget.RIGHT,
                direction < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
        if (moved) dismissDeleteUndo();
        return moved;
    }

    /** 커서를 위(-1)/아래(+1)로 한 줄 옮기고, 실제로 움직였는지 돌려준다 ({@link #moveCursor(int)} 참고). */
    private boolean moveCursorVertical(int direction) {
        if (!multiLineField()) return false;
        boolean moved = moveCursor(direction < 0 ? CursorBudget.UP : CursorBudget.DOWN,
                direction < 0 ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_DOWN);
        if (moved) dismissDeleteUndo();
        return moved;
    }

    private boolean moveCursor(int dir, int keyCode) {
        if (barInput()) return false;
        correctedTo = null;
        if (!composer.isEmpty() || hadComposing) {
            commitComposing();
            cursorBudget.reset();
            cursorWindow.reset();
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        if (!textField()) {
            // 터미널 등 글을 알려 주지 않는 입력란: 방향 키를 그대로 앱에 넘긴다 (끝을 알 수 없고, 앱이 키를 직접 쓴다).
            sendDownUpKeyEvents(keyCode);
            mirror.forget();
            return true;
        }
        if (selStart >= 0 && selEnd >= 0 && selStart != selEnd) {
            // 선택한 글자가 있으면 방향 키처럼 선택을 풀며 그쪽 끝으로 커서를 옮긴다. 선택이 글의 맨 앞·맨 뒤에 닿아 있어도
            // 방향 키를 보내지 않으므로 포커스가 넘어가지 않는다.
            boolean back = dir == CursorBudget.LEFT || dir == CursorBudget.UP;
            int pos = back ? Math.min(selStart, selEnd) : Math.max(selStart, selEnd);
            ic.setSelection(pos, pos);
            // 입력란이 바뀐 위치를 알려 주기 전에 이어서 밀어도 선택이 풀린 것으로 보도록 바로 기억해 둔다.
            placeCursorLocally(pos);
            cursorBudget.reset();
            cursorWindow.reset();
            mirror.forget();
            return true;
        }
        if (dir <= CursorBudget.RIGHT && !cursorWindowUnsupported) {
            int to = cursorWindow.next(dir == CursorBudget.LEFT);
            if (to == CursorWindow.UNKNOWN) {
                if (arrowKeyPending()) return false;   // 위아래로 옮긴 키를 아직 처리 중일 수 있다: 이번 칸은 건너뛴다
                if (readCursorWindow(ic)) {
                    to = cursorWindow.next(dir == CursorBudget.LEFT);
                } else {
                    cursorWindowUnsupported = true;
                }
            }
            if (to >= 0) {
                ic.setSelection(to, to);
                selStart = selEnd = to;
                cursorBudget.reset();   // 위아래로 갈 수 있는 줄 수가 바뀌었을 수 있다
                mirror.forget();
                return true;
            }
            if (to == CursorWindow.EDGE) return false;
            // 아주 긴 글자 묶음 등으로 위치를 정하지 못했다: 아래의 방향 키로 옮긴다
        }
        // 방향 키로 옮긴다 (위아래, 또는 커서 위치를 알려 주지 않는 입력란의 좌우). 끝에서는 보내지 않는다.
        if (!cursorBudget.known(dir) && arrowKeyPending()) return false;
        if (!cursorBudget.take(dir, cursorText)) return false;
        sendDownUpKeyEvents(keyCode);
        lastArrowKey = SystemClock.uptimeMillis();
        cursorWindow.reset();
        mirror.forget();
        return true;
    }

    /** 방금 보낸 방향 키를 입력란이 아직 처리하지 않았을 수 있는지 ({@link #ARROW_SETTLE_MS} 참고). */
    private boolean arrowKeyPending() {
        return SystemClock.uptimeMillis() - lastArrowKey < ARROW_SETTLE_MS;
    }

    /** 커서 앞뒤 글과 커서 위치를 입력란에서 읽어 둔다 (Android 12부터). 알려 주지 않으면 false. */
    private boolean readCursorWindow(InputConnection ic) {
        if (Build.VERSION.SDK_INT < 31) return false;
        try {
            SurroundingText st = ic.getSurroundingText(CursorWindow.WINDOW, CursorWindow.WINDOW, 0);
            if (st == null || st.getOffset() < 0 || st.getSelectionStart() != st.getSelectionEnd()) return false;
            cursorWindow.set(st.getText(), st.getOffset(), st.getSelectionStart(), CursorWindow.WINDOW);
            return true;
        } catch (RuntimeException e) {
            return false;   // 이 입력란이 지원하지 않는다: 방향 키로 옮긴다
        }
    }

    /** 글을 다루는 입력란인지. 터미널 등은 글 종류를 정하지 않고(TYPE_NULL) 방향 키를 직접 받는다. */
    private boolean textField() {
        EditorInfo ei = getCurrentInputEditorInfo();
        return ei != null && (ei.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_NULL;
    }

    /** 한 줄짜리 입력란에서 위/아래 키를 보내면 다른 입력란으로 포커스가 넘어가므로, 줄 이동은 여러 줄 입력란에서만 한다. */
    private boolean multiLineField() {
        EditorInfo ei = getCurrentInputEditorInfo();
        return ei != null && (ei.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
                && (ei.inputType & (InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE)) != 0;
    }

    // ---------------------------------------------------------------- 스페이스바를 길게 누른 뒤 밀어서 선택

    /** 선택 모드를 시작할 때의 선택 시작점 (움직이지 않는 끝). 움직이는 끝은 선택 영역의 다른 쪽이다. */
    private int selectAnchor = -1;

    @Override
    public void onSelectStart() {
        if (barInput()) return;
        correctedTo = null;
        commitComposing();
        selectAnchor = selStart;
    }

    @Override
    public void onSelectMove(int direction) {
        if (extendSelection(direction < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT,
                direction < 0, cursorTickDue())) {
            cursorTick();
        }
    }

    @Override
    public void onSelectMoveVertical(int direction) {
        if (!multiLineField()) return;
        if (extendSelection(direction < 0 ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_DOWN,
                direction < 0, cursorTickDue())) {
            cursorTick();
        }
    }

    /**
     * Shift+방향 키를 보내 선택 영역의 움직이는 끝을 옮긴다 (입력란이 Shift를 보고 선택을 넓히거나 좁힌다).
     * check면 실제로 움직일 수 있는지 돌려준다 (글의 맨 앞·맨 뒤에 닿았으면 false).
     */
    private boolean extendSelection(int keyCode, boolean backward, boolean check) {
        if (barInput()) return false;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        dismissDeleteUndo();
        correctedTo = null;
        commitComposing();
        boolean moves = check && selectionCanMove(ic, backward);
        long t = SystemClock.uptimeMillis();
        int meta = KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0, 0));
        mirror.forget();
        return moves;
    }

    /** 선택 영역의 움직이는 끝이 그쪽으로 더 갈 수 있는지. 선택 영역 안쪽으로 줄어드는 쪽이면 늘 갈 수 있다. */
    private boolean selectionCanMove(InputConnection ic, boolean backward) {
        if (selStart < 0 || selEnd < 0) return true;
        int lo = Math.min(selStart, selEnd), hi = Math.max(selStart, selEnd);
        int focus = selStart == selectAnchor ? selEnd : selStart;
        if (backward) return focus > lo || lo > 0;
        if (focus < hi) return true;
        CharSequence next = ic.getTextAfterCursor(1, 0);
        return next == null || next.length() > 0;
    }

    @Override
    public void onShiftChordEnd() {
        if (shiftState == 1) setShift(0);
    }

    // ---------------------------------------------------------------- 입력 처리

    /** 글자 하나(또는 문자열)를 입력한다. tap = 그냥 탭했는지 (모음·자음 연속 탭 판단용). */
    private void typeText(String s, boolean tap) {
        if (s == null || s.isEmpty()) return;
        dismissDeleteUndo();
        CharSequence replacing = selectionToReplace();
        insertText(s, tap, replacing != null);
        // 한글은 아직 조합 중인 글자가 들어가 있다. 일본어·중국어의 읽기는 변환 후보가 칩 자리를 쓰므로 띄우지 않는다.
        if (!cjkComposing()) offerReplaceUndo(replacing, composer.isEmpty() ? s : composer.getComposing());
    }

    /** @param replacing 긴 선택 영역을 바꾸는 중인지 (그 앞의 단어까지 자동 수정하면 되돌려도 원래대로가 되지 않아 하지 않는다). */
    private void insertText(String s, boolean tap, boolean replacing) {
        if (glideSpacePending) spaceAfterGlide(s);
        markTyped();
        correctedTo = null;
        boolean letters = lettersLayout();
        if (cjkTyping(letters)) {
            typeCjk(s);
            if (shiftState == 1 && !keyboard.isShiftHeld()) setShift(0);
            return;
        }
        if (korean && letters && s.length() == 1 && HangulComposer.isJamo(s.charAt(0))) {
            composer.input(s.charAt(0), tap, SystemClock.uptimeMillis());
            syncComposer();
        } else {
            commitComposing();
            if (!replacing && s.length() == 1 && CORRECT_PUNCT.indexOf(s.charAt(0)) >= 0 && punctCorrectActive()) {
                // 문장 부호도 스페이스처럼 단어를 끝내므로 앞 단어를 고친다 (굴자. → 글자.). 기호 자판으로 바꿔 친 물음표도.
                InputConnection ic = getCurrentInputConnection();
                CharSequence before = ic == null ? null : ic.getTextBeforeCursor(32, 0);
                mirror.fill(before, 32);
                if (ic != null && tryAutoCorrect(ic, before, s)) {
                    if (shiftState == 1 && letters && !keyboard.isShiftHeld()) setShift(0);
                    scheduleSuggest();
                    return;
                }
            }
            // 영어의 '는 단어를 끝내지 않는다 (don't): 앞부분(don)을 단어로 학습하지 않는다.
            if (letters && !Character.isLetterOrDigit(s.charAt(0)) && !(s.equals("'") && !korean)) learnCurrentWord(null);
            commitText(s);
        }
        if (shiftState == 1 && letters && !keyboard.isShiftHeld()) setShift(0);
        scheduleSuggest();
    }

    /** 조합기 상태를 편집기(또는 검색창)에 반영한다. */
    private void syncComposer() {
        String commit = composer.takeCommit();
        String comp = composer.getComposing();
        if (barInput()) {
            search.append(commit);
            searchComposing = comp;
            updateBar();
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        restoreLostComposing(ic);
        if (!commit.isEmpty()) {
            ic.commitText(commit, 1);
            mirror.commit(commit);
        }
        if (!comp.isEmpty() || (hadComposing && commit.isEmpty())) {
            ic.setComposingText(comp, 1);
            mirror.setComposing(comp);
        }
        ic.endBatchEdit();
        hadComposing = !comp.isEmpty();
    }

    /**
     * 키보드가 내려가거나 입력란을 떠날 때 조합 중인 글자를 그대로 확정한다 (입력란에 보이는 글자는 바뀌지 않는다).
     * 조합 상태만 비우고 입력란의 조합 영역을 남겨 두면, 돌아와서 친 글자가 그 영역을 덮어 마지막 글자가 사라진다.
     */
    private void finishComposingOnLeave() {
        if (panel == PANEL_TRANSLATE) {   // 넣어 둔 번역문을 확정하고 원문을 버린다 (번역 줄은 다음에 올라올 때 닫힌다)
            closeTranslate();
            showTranslateSource("");
            return;
        }
        if (cjkComposing() && panel != PANEL_SEARCH) {
            commitComposing();   // 병음의 '처럼 조합 영역에만 보이던 글자가 남지 않게 읽기 그대로 확정한다
            return;
        }
        if (panel == PANEL_SEARCH || (!hadComposing && composer.isEmpty())) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.finishComposingText();
        composer.reset();
        hadComposing = false;
        lostComposing = null;
        mirror.forget();
    }

    /**
     * 커서가 한 점이고 바로 앞 글자가 지금 조합 중인 한글이면 그 글자를, 아니면 null (앱이 조합 영역만 없앴는지 볼 때).
     * 일본어·중국어 조합은 읽기와 입력란의 글자가 달라 따지지 않는다.
     */
    private String composingBeforeCursor(InputConnection ic, int selStart, int selEnd) {
        if (ic == null || !hadComposing || cjkComposing() || selStart < 0 || selStart != selEnd) return null;
        String comp = composer.getComposing();
        if (comp.isEmpty() || selStart < comp.length()) return null;
        CharSequence before = ic.getTextBeforeCursor(comp.length(), 0);
        return before != null && comp.contentEquals(before) ? comp : null;
    }

    /**
     * 앱이 없앤 조합 영역을 되살린다: 커서 앞이 아직 그 글자면 지우고 같은 글자를 조합 글자로 다시 넣는다
     * (입력란에 보이는 글자는 그대로다). 이어지는 setComposingText·commitText가 그 글자를 바꾸게 된다.
     * 일괄 편집(beginBatchEdit) 안에서 부른다.
     */
    private void restoreLostComposing(InputConnection ic) {
        String lost = lostComposing;
        lostComposing = null;
        if (lost == null || !hadComposing) return;
        CharSequence before = ic.getTextBeforeCursor(lost.length(), 0);
        if (before == null || !lost.contentEquals(before)) return;   // 그사이 글자가 바뀌었다: 손대지 않는다
        ic.deleteSurroundingText(lost.length(), 0);
        ic.setComposingText(lost, 1);
        mirror.forget();   // 앱이 확정한 글자를 다시 조합 글자로 바꿨다. 다음에 필요할 때 앱에 다시 묻는다
    }

    private void commitComposing() {
        if (cjkComposing()) {
            CjkComposer c = cjkComposer();
            commitCjk(c.chinese() ? c.commitRaw() : c.enter());
            return;
        }
        if (composer.isEmpty() && !hadComposing) return;
        composer.flush();
        String s = composer.takeCommit();
        if (barInput()) {
            search.append(s);
            searchComposing = "";
            updateBar();
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            if (!s.isEmpty()) {
                ic.beginBatchEdit();
                restoreLostComposing(ic);   // 조합 영역이 없으면 commitText가 글자를 한 번 더 넣는다
                ic.commitText(s, 1);
                ic.endBatchEdit();
                mirror.commit(s);
            } else {
                ic.finishComposingText();
                mirror.finishComposing();
            }
        }
        hadComposing = false;
    }

    private void commitText(String s) {
        if (barInput()) {
            search.append(s);
            updateBar();
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.commitText(s, 1);
            mirror.commit(s);
        }
    }

    private void handleSpace() {
        dismissDeleteUndo();
        CharSequence replacing = selectionToReplace();
        String space = japaneseFullWidthSpace() ? "\u3000" : " ";
        insertSpace(replacing != null);
        offerReplaceUndo(replacing, space);
    }

    /** @param replacing 긴 선택 영역을 바꾸는 중인지 ({@link #insertText}와 같다). */
    private void insertSpace(boolean replacing) {
        glideSpacePending = false;
        if (cjkComposing()) {
            commitCjk(cjkComposer().space());
            return;
        }
        commitComposing();
        if (barInput()) {
            commitText(" ");
            return;
        }
        if (japaneseFullWidthSpace()) {   // Gboard처럼 일본어 입력 중의 스페이스는 전각 공백
            commitText("\u3000");
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long now = SystemClock.uptimeMillis();
        if (!replacing && prefs.doubleSpacePeriod() && cjkLang == null && lastWasSpace && now - lastSpaceTime < 1200) {
            // 바로 앞이 스페이스라 고치거나 기억할 단어가 없다. 글자를 바꾸므로 앱에서 직접 읽는다.
            correctedTo = null;
            CharSequence before = ic.getTextBeforeCursor(2, 0);
            if (before != null && before.length() == 2 && before.charAt(1) == ' '
                    && Character.isLetterOrDigit(before.charAt(0))) {
                ic.beginBatchEdit();
                ic.deleteSurroundingText(1, 0);
                ic.commitText(". ", 1);
                ic.endBatchEdit();
                mirror.replaceTail(1, ". ");
                lastWasSpace = false;
                return;
            }
        }
        // 자동 수정은 글자를 바꾸므로 앱에서 직접 읽고(한 번만 읽어 학습에도 쓴다), 학습만 할 때는 따라 적은 글자를 쓴다.
        CharSequence before = null;
        if (!replacing && autoCorrectActive()) {
            before = ic.getTextBeforeCursor(32, 0);
            mirror.fill(before, 32);
            if (tryAutoCorrect(ic, before, " ")) return;
        }
        learnCurrentWord(before);
        correctedTo = null;
        ic.commitText(" ", 1);
        mirror.commit(" ");
        lastWasSpace = true;
        lastSpaceTime = now;
    }

    private void handleDelete() {
        handleDelete(false);
    }

    /** @param skipSelectionCheck 연속 삭제 중이라 선택 영역 확인을 건너뛴다. */
    private void handleDelete(boolean skipSelectionCheck) {
        closeHanja();
        lastWasSpace = false;
        markTyped();
        if (cjkComposing()) {
            cjkComposer().backspace();
            syncCjk(null);
            return;
        }
        if (!composer.isEmpty()) {
            if (!deletingHeld) dismissDeleteUndo();
            composer.backspace();
            syncComposer();
            // '숫'→'수'처럼 조합 중인 글자만 바뀌면 커서 위치가 그대로라 앱이 알려 오지 않을 수 있다. 직접 다시 찾는다.
            scheduleSuggest();
            return;
        }
        if (barInput()) {   // 검색창·번역 원문 칸: 그 안의 글자만 지운다 (비었으면 입력란은 건드리지 않는다)
            if (search.length() > 0) search.setLength(search.offsetByCodePoints(search.length(), -1));
            updateBar();
            return;
        }
        if (undoAutoCorrect()) return;
        if (deleteGlideWord()) return;
        deleteBeforeCursor(skipSelectionCheck);
        scheduleSuggest();
    }

    private void deleteBeforeCursor(boolean skipSelectionCheck) {
        markBarEdit();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = skipSelectionCheck ? null : ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
            offerDeleteUndo(sel, "", selectionStart());
            mirror.forget();
        } else {
            if (!deletingHeld) dismissDeleteUndo();   // 누르고 있는 동안은 커서 소식을 보고 정한다
            if (emptyField(ic, skipSelectionCheck)) {
                // 빈 입력란에 지우기 키를 보내면, 입력란이 처리하지 않은 키가 바깥 화면으로 넘어가 포커스가 풀리는 앱이 있다.
                // 키 대신 지우기 요청만 보낸다: 보통 입력란은 아무 일도 하지 않고, 빈칸에서의 지우기를 직접 다루는 앱은 이 요청을 받는다.
                ic.deleteSurroundingText(1, 0);
                return;
            }
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
            mirror.deleteKey();
        }
    }

    /** 연속 삭제 중에 비었는지 묻기 시작하는 커서 위치. 커서 소식이 1초쯤 늦어도 비기 전에 묻기 시작할 만큼 넉넉하다. */
    private static final int EMPTY_NEAR = 20;

    /**
     * 지우기 키를 보내지 않을 빈 입력란인지 (앞뒤에 글자가 하나도 없는 것이 확실할 때만). 커서 소식은 늦게 올 수 있으므로 글자는 앱에 직접 묻는다.
     * 글이나 커서 위치를 알려 주지 않는 입력란(터미널, 일부 게임 등)은 글이 있어도 빈 글로 답할 수 있어 false로 본다.
     *
     * <p>문단마다 입력란이 따로인 편집기(노션 등)는 문단 맨 앞에서 받은 지우기 키로 윗문단과 합친다. 그래서 커서 뒤에 글자가 있거나,
     * 웹의 여러 줄 편집 영역이면(빈 문단을 지울 수 있게) 비었어도 false로 보아 키를 보낸다.
     * @param noSelection 선택 영역이 없는 것을 이미 확인했는지 (연속 삭제 중에는 기억해 둔 선택 영역이 늦을 수 있다).
     *                    연속 삭제 중에는 한 글자마다 앱에 묻지 않도록, 커서가 앞쪽 가까이({@link #EMPTY_NEAR}) 올 때까지는 비지 않은 것으로 본다.
     */
    private boolean emptyField(InputConnection ic, boolean noSelection) {
        if (!textField() || selStart < 0 || (!noSelection && selStart != selEnd)) return false;
        if (multiLineField() && (getCurrentInputEditorInfo().inputType & InputType.TYPE_MASK_VARIATION)
                == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT) return false;
        if (noSelection && selStart > EMPTY_NEAR) return false;
        CharSequence before = ic.getTextBeforeCursor(1, 0);
        if (before == null || before.length() > 0) return false;
        CharSequence after = ic.getTextAfterCursor(1, 0);
        return after != null && after.length() == 0;
    }

    private void handleEnter() {
        dismissDeleteUndo();
        markBarEdit();
        correctedTo = null;
        if (cjkComposing()) {   // 조합 중이면 엔터는 확정만 한다 (줄을 바꾸거나 보내지 않는다)
            commitCjk(cjkComposer().enter());
            return;
        }
        commitComposing();
        if (panel == PANEL_SEARCH) {
            if (searchImages) runImageSearch();
            return;
        }
        if (translateTyping() && translateEnter()) return;
        EditorInfo ei = getCurrentInputEditorInfo();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        learnCurrentWord(null);
        mirror.forget();   // 엔터가 줄을 바꿀지, 보내기를 할지는 앱 마음이다
        int action = ei == null ? EditorInfo.IME_ACTION_NONE : ei.imeOptions & EditorInfo.IME_MASK_ACTION;
        boolean noAction = ei == null || (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
        if (!noAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action);
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        }
    }

    private void handleShift() {
        long now = SystemClock.uptimeMillis();
        boolean quick = now - lastShiftTime < 350;
        lastShiftTime = now;
        int before = shiftState;
        // 빠르게 두 번 누르면 Caps Lock. Shift가 이미 켜져 있었으면(자동 대문자 등) 첫 탭이 끄고
        // 둘째 탭이 다시 켜게 되므로, 그 경우에도 둘째 탭에서 Caps Lock으로 간다.
        if (shiftState == 0) setShift(quick && lastShiftTapTurnedOff ? 2 : 1);
        else if (shiftState == 1) setShift(quick ? 2 : 0);
        else setShift(0);
        lastShiftTapTurnedOff = before == 1 && shiftState == 0;
    }

    /** 바로 앞의 Shift 탭이 켜져 있던 Shift(1)를 끈 것인지. */
    private boolean lastShiftTapTurnedOff;

    private void setShift(int s) {
        shiftState = s;
        if (keyboard != null) keyboard.setShiftState(s);
    }

    /** 영어 자판에서 문장 첫 글자면 Shift를 켠다. */
    private void updateAutoCap() {
        if (keyboard == null || shiftState == 2) return;
        if (korean || layoutKind != KeyboardLayout.ENGLISH || barInput() || !prefs.autoCap()) {
            if (shiftState == 1 && layoutKind != KeyboardLayout.ENGLISH) setShift(0);
            return;
        }
        EditorInfo ei = getCurrentInputEditorInfo();
        InputConnection ic = getCurrentInputConnection();
        if (ei == null || ic == null || ei.inputType == InputType.TYPE_NULL) return;
        setShift(ic.getCursorCapsMode(ei.inputType) != 0 ? 1 : 0);
    }

    /** 기호 키처럼: 기호 자판이면 글자 자판으로, 아니면 기호 자판으로 바꾼다. */
    private void toggleSymbols() {
        if (layoutKind == KeyboardLayout.SYMBOLS || layoutKind == KeyboardLayout.SYMBOLS_2 || numberPadOpen()) {
            setLayoutKind(lettersKind());
            updateAutoCap();
        } else {
            commitComposing();
            learnCurrentWord(null);   // 기호 자판에서 ?·! 등을 치면 단어가 끝난 것이다 (글자 자판일 때 기록해 둔다)
            if (prefs.numberPadForSymbols()) openNumberPad();   // 기호 키와 같게
            else setLayoutKind(KeyboardLayout.SYMBOLS);
        }
    }

    /** 지구본 키: 한글 → 영어 → (실험실에서 켰으면) 일본어 → 중국어 → 한글. 입력 언어에서 끈 언어는 건너뛴다. */
    private void toggleLanguage() {
        int at = java.util.Arrays.asList(LANGUAGE_IDS).indexOf(currentLanguage());
        for (int i = 1; i < LANGUAGE_IDS.length; i++) {
            String next = LANGUAGE_IDS[(at + i) % LANGUAGE_IDS.length];
            if (languageAvailable(next)) {
                switchLanguage(next);
                return;
            }
        }
    }

    /**
     * 기호 자판에서 언어 전환 키('기호 자판에서는' → '그대로')나 다른 키의 '언어 전환' 동작(길게 누르기·밀기 등)으로 언어를 바꿨으면
     * 바뀐 언어의 글자 자판으로 간다 (switchLanguage는 기호 자판에서 '가/ABC' 표시만 바꾼다).
     */
    private void lettersAfterSymbolLanguageKey() {
        if (panel != PANEL_KEYBOARD) return;   // 이모지 검색 등에서는 자판을 바꾸지 않는다
        if (layoutKind != KeyboardLayout.SYMBOLS && layoutKind != KeyboardLayout.SYMBOLS_2) return;
        setLayoutKind(lettersKind());
        updateAutoCap();
    }

    /** 이 언어로 바꿀 수 있는지: 한국어·영어는 입력 언어에서 켰을 때, 일본어·중국어는 실험실에서 켜고 사전 팩이 있을 때. */
    private boolean languageAvailable(String id) {
        if ("ko".equals(id)) return prefs.inputKorean();
        if ("en".equals(id)) return prefs.inputEnglish();
        return cjkAvailable(id);
    }

    /** 켜 둔 언어 중 언어 전환 차례로 첫 언어 (한국어·영어 중 하나는 늘 켜져 있다). */
    private String firstLanguage() {
        for (String id : LANGUAGE_IDS) if (languageAvailable(id)) return id;
        return "ko";
    }

    /** 언어 전환 차례. */
    private static final String[] LANGUAGE_IDS = {"ko", "en", CjkComposer.JA, CjkComposer.ZH};
    /** 언어 이름: 스페이스바('자판 모양 > 스페이스바에 언어 이름 보이기')와 🌐︎를 위로 밀었을 때의 말풍선에 쓴다. */
    private static final String[] SPACE_NAMES = {"한국어", "English", "日本語", "中文"};

    /**
     * 스페이스바의 언어 이름과, 🌐︎를 위로 밀어 '언어 고르기'를 할 때의 언어 말풍선을 놓는다. 말풍선은 '언어 순서 사용자화'에서 정한
     * 차례대로 위에서 아래로 늘 같은 자리에 놓인다 (켜 둔 언어만). 처음에는 지금 언어가 골라져 있다.
     */
    private void updateLanguagePopup() {
        if (keyboard == null) return;
        String now = currentLanguage();
        int nowAt = java.util.Arrays.asList(LANGUAGE_IDS).indexOf(now);
        keyboard.setSpaceLabel(prefs.spaceLangLabel() ? SPACE_NAMES[nowAt] : null);
        List<String> names = new java.util.ArrayList<>();
        int selected = 0;
        for (String id : prefs.languageOrder()) {
            int i = java.util.Arrays.asList(LANGUAGE_IDS).indexOf(id);
            if (!languageAvailable(id)) continue;
            if (i == nowAt) selected = names.size();
            names.add(SPACE_NAMES[i]);
        }
        keyboard.setLanguagePopup(names.toArray(new String[0]), selected);
    }

    /** 지금 언어: "ko" | "en" | "ja" | "zh". */
    private String currentLanguage() {
        return cjkLang != null ? cjkLang : korean ? "ko" : "en";
    }

    // A queued warm-up can publish the old language after its grace period expired.
    private void trimAfterLoad(boolean lang, int gen) {
        if (!windowHidden && gen == suggester.generation() && (cjkLang != null || korean != lang)
                && suggester.isLoaded(lang)) scheduleLanguageTrim();
    }

    private long lastLanguageChange = -1;
    private long keepLanguagesUntil;

    private void languageChanged() {
        long now = SystemClock.elapsedRealtime();
        boolean frequent = lastLanguageChange >= 0 && now - lastLanguageChange <= 30_000;
        lastLanguageChange = now;
        keepLanguagesUntil = now + (frequent ? 90_000 : 30_000);
        scheduleLanguageTrim();
    }

    private void scheduleLanguageTrim() {
        main.removeCallbacks(trimLanguages);
        if (cjkComposers.isEmpty() && !suggester.isLoaded(!korean)
                && (cjkLang == null || !suggester.isLoaded(korean))) return;
        long remaining = keepLanguagesUntil - SystemClock.elapsedRealtime();
        main.postDelayed(trimLanguages, Math.max(30_000, remaining));
    }

    // A search may outlast the switching grace period. Re-arm on return to typing.
    private final Runnable trimLanguages = () -> {
        if (!windowHidden && panel != PANEL_IMAGES) releaseInactiveLanguages();
    };

    private void releaseInactiveLanguages() {
        if (cjkLang != null) {
            if (suggester.isLoaded(false) || suggester.isLoaded(true)) {
                suggester.release();
                warmingKo = warmingEn = false;
            }
        } else if (suggester.isLoaded(!korean)) {
            suggester.releaseInactive(korean);
        }
        // Learning is shared separately. Keep the active composer and all pending edits.
        cjkComposers.entrySet().removeIf(entry -> !entry.getKey().equals(cjkLang)
                && entry.getValue().isEmpty());
    }

    private void switchLanguage(String next) {
        closeHanja();
        commitComposing();
        // 이메일 입력란 등에서 영어로 시작했어도 사용자가 직접 바꿨으면 그 선택을 따른다 (그 칸을 떠나도 되돌리지 않는다).
        if (autoEnglish) {
            EditorInfo ei = getCurrentInputEditorInfo();
            autoEnglishDeclined = ei != null ? fieldKey(ei) : "";
        }
        autoEnglish = false;
        autoEnglishFrom = null;
        setCjkLang(cjkAvailable(next) ? next : null);
        korean = cjkLang == null && !"en".equals(next);
        clearSuggestions();
        warmSuggester();
        languageChanged();
        prefs.setLanguage(currentLanguage());
        setShift(0);
        if (lettersKindOf(layoutKind)) {
            setLayoutKind(lettersKind());
        } else {
            setLayoutKind(layoutKind);   // 기호 자판의 '가/ABC' 표시만 바뀐다.
        }
        updateAutoCap();
        if (barInput()) updateBar();
    }

    // ---------------------------------------------------------------- 일본어·중국어 (실험실)

    /** 실험실에서 켰고 사전 팩도 있는 언어를 다시 정한다. 팩이 바뀌었으면 읽어 둔 사전을 버린다. */
    private void refreshCjkAvailability() {
        File dir = getFilesDir();
        // 입력란마다 불리므로 팩 정보는 읽지 않고 파일이 있는지만 본다 (켜지 않았으면 그것도 보지 않는다).
        cfgJa = prefs.cjkEnabled(CjkComposer.JA) && CjkPack.isInstalled(dir, CjkComposer.JA);
        cfgZh = prefs.cjkEnabled(CjkComposer.ZH) && CjkPack.isInstalled(dir, CjkComposer.ZH);
        if (cjkPackChanges != CjkPack.changes()) {
            cjkPackChanges = CjkPack.changes();
            cjkComposers.clear();
            hanjaDict = null;
        }
    }

    private boolean cjkAvailable(String lang) {
        return CjkComposer.JA.equals(lang) ? cfgJa : CjkComposer.ZH.equals(lang) && cfgZh;
    }

    /** 일본어·중국어 자판으로 바꾸거나(lang) 그만 쓴다(null). 그 언어의 사전은 처음 쓸 때 백그라운드에서 읽는다. */
    private void setCjkLang(String lang) {
        if (!java.util.Objects.equals(lang, cjkLang)) {
            resetCjk();
            cjkLang = lang;
        }
        if (lang != null) ensureCjk(lang);
        updateCandidates();
    }

    private int cjkGeneration;

    private void ensureCjk(String lang) {
        final int request = cjkGeneration;
        if (cjkComposers.containsKey(lang) || cjkLoading.contains(lang)) return;
        cjkLoading.add(lang);
        final int gen = CjkPack.changes();
        final File dir = getFilesDir();
        final boolean needLearning = !cjkLearnings.containsKey(lang);
        runIo(() -> {
            com.alternative_studios.newswipe.cjk.ConversionDictionary d = CjkPack.load(dir, lang);
            CjkComposer c = d == null ? null : new CjkComposer(lang, d);   // 병음 음절표도 여기서 만든다
            com.alternative_studios.newswipe.cjk.CjkLearning learn = needLearning
                    ? com.alternative_studios.newswipe.cjk.CjkLearning.shared(dir, lang) : null;
            main.post(() -> {
                if (request != cjkGeneration) return;
                cjkLoading.remove(lang);
                if (learn != null) cjkLearnings.putIfAbsent(lang, learn);
                if (c != null && gen == CjkPack.changes()) {
                    cjkComposers.put(lang, c);
                    applyCjkLearning();
                }
            });
        });
    }

    /**
     * 조합기마다 자주 고른 후보의 기록을 쓸지 정한다: '입력한 단어 학습'을 끄면 기록을 쓰지 않고, 시크릿 모드 등 앱이 학습하지 말라고
     * 표시한 입력란과 비밀번호 입력란에서는 있는 기록으로 순서만 정하고 고른 것을 더하지 않는다 (한글·영어 단어 학습과 같다).
     */
    private void applyCjkLearning() {
        boolean learn = prefs.learnWords();
        for (java.util.Map.Entry<String, CjkComposer> e : cjkComposers.entrySet()) {
            e.getValue().setLearning(learn ? cjkLearnings.get(e.getKey()) : null);
            e.getValue().setRecording(learnAllowed && !passwordField);
        }
    }

    /** 자주 고른 변환 후보의 기록을 바뀐 것이 있으면 파일에 쓴다 (백그라운드). */
    private void saveCjkLearning() {
        for (com.alternative_studios.newswipe.cjk.CjkLearning l : cjkLearnings.values()) runIo(l::save);
    }

    /** 쓰지 않는 동안 사전을 놓아 준다 (다시 쓰면 읽는다). 조합 중이면 그대로 둔다. */
    private void releaseCjk() {
        cjkGeneration++;
        cjkLoading.removeIf(lang -> !CjkPack.HANJA.equals(lang));
        if (!cjkComposing()) cjkComposers.clear();
        hanjaDict = null;
    }

    private CjkComposer cjkComposer() {
        return cjkLang == null ? null : cjkComposers.get(cjkLang);
    }

    /** 🌐 키가 지금 ゛゜小 키 노릇을 하는지 (일본어 12키 자판에서 가나를 조합하는 중). */
    private boolean languageKeyIsMark() {
        return jaFlick() && panel == PANEL_KEYBOARD && cjkComposing();
    }

    /** 일본어·중국어 조합 중인 글자가 있는지. */
    private boolean cjkComposing() {
        CjkComposer c = cjkComposer();
        return c != null && !c.isEmpty();
    }

    /** 지금 친 글자를 일본어·중국어 조합기로 보낼지 (그 언어의 글자 자판에서, 이모지 검색이 아닐 때). */
    private boolean cjkTyping(boolean letters) {
        return cjkLang != null && letters && panel == PANEL_KEYBOARD
                && (layoutKind == KeyboardLayout.JAPANESE || layoutKind == KeyboardLayout.CHINESE);
    }

    /** 지금 언어의 글자 자판. */
    private int lettersKind() {
        if (CjkComposer.JA.equals(cjkLang)) return KeyboardLayout.JAPANESE;
        if (CjkComposer.ZH.equals(cjkLang)) return KeyboardLayout.CHINESE;
        return korean ? KeyboardLayout.KOREAN : KeyboardLayout.ENGLISH;
    }

    private static boolean lettersKindOf(int kind) {
        return kind == KeyboardLayout.KOREAN || kind == KeyboardLayout.ENGLISH || kind == KeyboardLayout.JAPANESE
                || kind == KeyboardLayout.CHINESE;
    }

    /** 기호 자판·이모지 창에서 글자 자판으로 돌아가는 키의 이름. */
    private String backLabel() {
        if (CjkComposer.JA.equals(cjkLang)) return "あ";
        if (CjkComposer.ZH.equals(cjkLang)) return "中";
        return korean ? "가" : "ABC";
    }

    /** 중국어 자판에서 조합을 끝내며 넣는 문장 부호는 전각으로. */
    private static final String ZH_PUNCT_FROM = ",.?!:;()", ZH_PUNCT_TO = "，。？！：；（）";
    /** 일본어 읽기에 그대로 넣는 기호 (변환하면 그대로 남는다). */
    private static final String JA_READING_MARKS = "゛↶、。ー「」『』（）？！…・～";
    private static final String JA_ASCII_FROM = "?!~", JA_ASCII_TO = "？！～";

    private static boolean jaReadingText(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean kana = (c >= 'ぁ' && c <= 'ゖ') || (c >= 'ァ' && c <= 'ヶ');
            if (!kana && JA_READING_MARKS.indexOf(c) < 0) return false;
        }
        return !s.isEmpty();
    }

    /** 일본어 12키 자판인지 (로마자 QWERTY가 아니다). */
    private boolean jaFlick() {
        return CjkComposer.JA.equals(cjkLang) && layoutKind == KeyboardLayout.JAPANESE && !prefs.jaQwerty();
    }

    /** 일본어·중국어 자판에서 친 글자. */
    private void typeCjk(String s) {
        CjkComposer c = cjkComposer();
        if (c == null) {   // 사전을 읽는 중이다 (처음 바꾼 직후 잠깐): 친 글자를 그대로 넣는다
            if (!CjkComposer.TOGGLE_BACK.equals(s)) commitText(s);
            return;
        }
        char ch = s.length() == 1 ? s.charAt(0) : 0;
        String done;
        if (c.chinese()) {
            if ((ch >= 'a' && ch <= 'z') || (ch == '\'' && !c.isEmpty())) {
                done = c.typeLetter(ch);
            } else {   // 대문자·숫자·문장 부호: 조합 중인 병음을 첫 후보로 끝내고 그 글자를 넣는다
                int p = ch == 0 ? -1 : ZH_PUNCT_FROM.indexOf(ch);
                done = c.commitBest() + (p >= 0 ? String.valueOf(ZH_PUNCT_TO.charAt(p)) : s);
            }
        } else if (prefs.jaQwerty() && ((ch >= 'a' && ch <= 'z') || ch == '-')) {
            done = c.typeLetter(ch);
        } else if (ch != 0 && JA_ASCII_FROM.indexOf(ch) >= 0) {   // 길게 눌러 고른 ?·!·~는 전각으로 읽기에 넣는다
            done = c.typeKana(String.valueOf(JA_ASCII_TO.charAt(JA_ASCII_FROM.indexOf(ch))));
        } else if (jaReadingText(s)) {
            done = c.typeKana(s);
        } else {   // 숫자·영어 대문자·다른 기호: 조합을 그대로 확정하고 넣는다
            done = c.enter() + s;
        }
        commitCjk(done);
    }

    /** done을 확정하고(없으면 null), 조합기의 조합 영역과 후보를 입력란·후보 막대에 맞춘다. */
    private void commitCjk(String done) {
        CjkComposer c = cjkComposer();
        String comp = c == null ? "" : c.composingText();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.beginBatchEdit();
            if (done != null && !done.isEmpty()) {
                ic.commitText(done, 1);
                mirror.commit(done);
            } else if (comp.isEmpty() && hadComposing) {
                ic.commitText("", 1);   // 조합 중이던 읽기를 모두 지웠다
                mirror.forget();
            }
            if (!comp.isEmpty()) {
                ic.setComposingText(comp, 1);
                mirror.setComposing(comp);
            }
            ic.endBatchEdit();
        }
        hadComposing = !comp.isEmpty();
        updateCandidates();
    }

    private void syncCjk(String done) {
        commitCjk(done);
    }

    /** 조합 중인 읽기를 입력하지 않고 모두 지운다. */
    private void cancelCjk() {
        CjkComposer c = cjkComposer();
        if (c != null) c.reset();
        commitCjk(null);
    }

    /** 조합 상태만 비운다 (입력란은 건드리지 않는다: 커서를 옮겼거나 입력란을 떠났다). */
    private void resetCjk() {
        if (cjkComposers.isEmpty() && candidateBar == null) return;   // 일본어·중국어를 쓴 적이 없다
        for (CjkComposer c : cjkComposers.values()) c.reset();
        updateCandidates();
    }

    /** 후보 막대(와 펼친 격자)를 조합기의 후보로 채운다. 후보가 없으면 감춘다. */
    private void updateCandidates() {
        // 일본어·중국어를 쓰지 않고 한자 후보도 없으면 할 일이 없다 (커서가 움직일 때마다 불리므로 바로 돌아간다).
        if (cjkLang == null && hanjaTarget == null && !cjkEnterConfirm && (candidateBar == null || candidateBar.getVisibility() != View.VISIBLE)) return;
        if (cjkLang != null || hanjaTarget != null) ensureCandidateBar();
        if (candidateBar == null) return;
        CjkComposer c = cjkComposer();
        candidateBar.setClosable(hanjaTarget != null);
        boolean expandable = !toolbarOnlyNow();   // 외장 키보드로 도구 막대만 보일 때는 격자를 펼칠 자리가 없다
        candidateBar.setExpandable(expandable);
        if (!expandable) showCandidateGrid(false);
        fillCandidates(candidateBar);
        if (candidateGrid != null) fillCandidates(candidateGrid);
        boolean show = !candidateBar.isEmpty();
        if (!show) showCandidateGrid(false);
        // 조합 중에는 엔터가 확정만 하므로(보내거나 줄을 바꾸지 않는다) 확정 모양으로 보인다.
        boolean composing = c != null && !c.isEmpty() && panel == PANEL_KEYBOARD;
        if (keyboard != null && composing != cjkEnterConfirm) {
            cjkEnterConfirm = composing;
            EditorInfo ei = getCurrentInputEditorInfo();
            keyboard.setEnterIcon(composing ? Icons.DONE : ei != null ? enterIcon(ei) : Icons.ENTER);
        }
        if (keyboard != null) {
            keyboard.setLanguageKeyMark(languageKeyIsMark());
            keyboard.setToggleBackEnabled(c != null && !c.chinese() && c.canToggleBack() && panel == PANEL_KEYBOARD);
        }
        if ((candidateBar.getVisibility() == View.VISIBLE) != show) {
            candidateBar.setVisibility(show ? View.VISIBLE : View.GONE);
            refreshToolbarVisibility();
        }
    }

    /** 막대나 격자에 지금 후보를 넣는다: 한자 변환 중이면 한자와 그 뜻·음, 아니면 조합기의 후보. */
    private void fillCandidates(CandidateView v) {
        List<String> texts = new java.util.ArrayList<>();
        if (hanjaTarget != null) {
            List<String> notes = new java.util.ArrayList<>();
            for (HanjaDictionary.Entry e : hanjaItems) {
                texts.add(e.text);
                notes.add(e.shortMeaning());
            }
            v.setLanguage(CjkPack.HANJA);
            v.setCandidates(texts, notes, -1);
            return;
        }
        CjkComposer c = cjkComposer();
        boolean composing = c != null && !c.isEmpty() && panel == PANEL_KEYBOARD;
        if (composing) for (Candidate x : c.candidates()) texts.add(x.text);
        if (cjkLang != null) v.setLanguage(cjkLang);
        v.setCandidates(texts, composing ? c.highlight() : -1);
    }

    /** 변환 후보 때문에 자동 완성 칩 줄을 감춰 두었는지. */
    private boolean autofillHiddenForCandidates;

    /** 엔터 키를 조합 확정 모양으로 바꿔 두었는지. */
    private boolean cjkEnterConfirm;

    private boolean candidatesShown() {
        return candidateBar != null && candidateBar.getVisibility() == View.VISIBLE;
    }

    private final CandidateView.Listener candidateListener = new CandidateView.Listener() {
        @Override
        public void onCandidate(int index) {
            feedback.onKey(null);
            if (hanjaTarget != null) {
                applyHanja(index);
                return;
            }
            CjkComposer c = cjkComposer();
            if (c == null) return;
            showCandidateGrid(false);
            commitCjk(c.pick(index));
        }

        @Override
        public void onExpand() {
            feedback.onToolbar();
            showCandidateGrid(!candidateGridOpen);
        }

        @Override
        public void onClose() {
            feedback.onToolbar();
            closeHanja();
        }
    };

    // ---------------------------------------------------------------- 한자 변환 (한자 팩, HanjaTarget)

    /** 커서 앞의 단어나 선택한 한글의 한자 후보를 후보 막대에 띄운다. 이미 떠 있으면 닫는다. */
    private void toggleHanja() {
        if (hanjaTarget != null) {
            closeHanja();
            return;
        }
        if (barInput()) return;
        if (!prefs.hanjaInstalled()) {
            String need = L.t("한자 입력을 위한 한자 팩이 필요합니다.", "Hanja input requires the Hanja pack.");
            askOnBar(need, need, () -> openSettings("lab", L.t("한자 변환", "Hanja conversion")));
            return;
        }
        if (passwordField) {
            notice(L.t("비밀번호 입력란에서는 한자로 바꿀 수 없습니다", "Can't convert to Hanja in password fields"));
            return;
        }
        if (prefs.learnWords() && !cjkLearnings.containsKey(CjkPack.HANJA)) {
            loadHanjaLearning();
            return;
        }
        if (!beginEdit()) return;
        if (panel != PANEL_KEYBOARD) showPanel(PANEL_KEYBOARD);
        if (hanjaDict == null) hanjaDict = CjkPack.openHanja(getFilesDir());
        if (hanjaDict == null) {
            notice(L.t("한자 팩을 읽지 못했습니다. 설정에서 다시 설치해 주세요", "Couldn't read the Hanja pack. Please install it again in settings"));
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        boolean selected = sel != null && sel.length() > 0;
        String head = HanjaTarget.headOf(selected ? sel : ic.getTextBeforeCursor(HanjaTarget.REACH, 0));
        if (selected && head.length() != sel.length()) head = "";   // 한글이 아닌 글자가 섞였거나 너무 길다
        String tail = selected || head.isEmpty() ? "" : HanjaTarget.tailOf(ic.getTextAfterCursor(HanjaTarget.REACH, 0));
        HanjaTarget t = HanjaTarget.find(head, tail, hanjaDict::contains);
        if (t == null) {
            notice(head.isEmpty()
                    ? L.t("단어 뒤에 커서를 두거나 한글 단어를 선택해 주세요", "Place the cursor after a Korean word, or select one")
                    : L.t("'" + head + tail + "'에 맞는 한자를 찾지 못했습니다", "No Hanja found for '" + head + tail + "'"));
            return;
        }
        hanjaItems = HanjaDictionary.pickedFirst(hanjaDict.lookup(t.reading),
                prefs.learnWords() ? hanjaLearning().picked(t.reading) : java.util.Collections.emptyList());
        hanjaTarget = t;
        hanjaHead = head;
        hanjaTail = selected ? null : tail;
        updateCandidates();
        onAutofillChipsChanged();   // 추천 단어 줄을 감추고, 도구 막대를 꺼 두었으면 그 줄을 보인다
    }

    /**
     * 고른 한자의 기록을 백그라운드에서 읽고 한자 변환을 이어 간다 (한자를 처음 쓸 때 한 번). 큰 사전을 읽는 중에도
     * 기다리지 않도록 io와 따로 읽는다.
     */
    private void loadHanjaLearning() {
        if (!cjkLoading.add(CjkPack.HANJA)) return;
        final File dir = getFilesDir();
        new Thread(() -> {
            com.alternative_studios.newswipe.cjk.CjkLearning l = com.alternative_studios.newswipe.cjk.CjkLearning.shared(dir, CjkPack.HANJA);
            main.post(() -> {
                cjkLoading.remove(CjkPack.HANJA);
                cjkLearnings.putIfAbsent(CjkPack.HANJA, l);
                if (!windowHidden && hanjaTarget == null) toggleHanja();
            });
        }, "hanja-learning").start();
    }

    /** 고른 한자의 기록 (일본어·중국어 변환 기록처럼 입력란을 떠날 때 저장한다). */
    private com.alternative_studios.newswipe.cjk.CjkLearning hanjaLearning() {
        return cjkLearnings.computeIfAbsent(CjkPack.HANJA,
                k -> com.alternative_studios.newswipe.cjk.CjkLearning.shared(getFilesDir(), k));
    }

    /** 후보를 띄운 글이 아직 커서 앞뒤에(또는 선택 영역에) 그대로 있는지. */
    private boolean hanjaStillThere() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        CharSequence sel = ic.getSelectedText(0);
        if (hanjaTail == null) return sel != null && hanjaHead.contentEquals(sel);
        if (sel != null && sel.length() > 0) return false;
        CharSequence before = ic.getTextBeforeCursor(hanjaHead.length(), 0);
        if (before == null || !hanjaHead.contentEquals(before)) return false;
        if (hanjaTail.isEmpty()) return true;
        CharSequence after = ic.getTextAfterCursor(hanjaTail.length(), 0);
        return after != null && hanjaTail.contentEquals(after);
    }

    /** 누른 한자로 바꾼다. 조사 등 읽기가 아닌 글자는 그대로 둔다. */
    private void applyHanja(int index) {
        HanjaTarget t = hanjaTarget;
        InputConnection ic = getCurrentInputConnection();
        if (t == null || index >= hanjaItems.size()) return;
        String text = hanjaItems.get(index).text, head = hanjaHead;
        boolean selected = hanjaTail == null, there = hanjaStillThere();
        closeHanja();
        if (ic == null || !there) return;   // 그사이 글이 바뀌었다: 엉뚱한 글자를 지우지 않는다
        String inserted = text + t.kept;
        ic.beginBatchEdit();
        if (selected) {
            ic.commitText(head.substring(0, head.length() - t.before) + inserted, 1);
            mirror.forget();
        } else {
            ic.deleteSurroundingText(t.before, t.after);
            ic.commitText(inserted, 1);
            mirror.replaceTail(t.before, inserted);
        }
        ic.endBatchEdit();
        if (prefs.learnWords() && learnAllowed && !passwordField) hanjaLearning().record(t.reading, text);
        clearGlide();
        clearSuggestions();
        scheduleSuggest();
    }

    /** 한자 후보를 거둔다 (떠 있지 않으면 아무 일도 하지 않는다). */
    private void closeHanja() {
        if (hanjaTarget == null) return;
        hanjaTarget = null;
        hanjaItems = java.util.Collections.emptyList();
        updateCandidates();
        onAutofillChipsChanged();
    }

    /** 후보 막대를 도구 막대의 추천 단어 자리 바로 뒤에 만든다 (일본어·중국어·한자 변환을 처음 쓸 때). */
    private void ensureCandidateBar() {
        if (candidateBar != null || toolbar == null || suggestBar == null) return;
        CandidateView v = new CandidateView(this, false);
        v.setTheme(theme);
        v.setListener(candidateListener);
        v.setVisibility(View.GONE);
        candidateBar = v;
        toolbar.addView(v, toolbar.indexOfChild(suggestBar) + 1,
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    }

    /** 후보를 자판 자리를 덮는 격자로 펼치거나 접는다. */
    private void showCandidateGrid(boolean open) {
        if (open == candidateGridOpen && (!open || candidateGrid != null)) return;
        candidateGridOpen = open;
        if (candidateBar != null) candidateBar.setExpanded(open);
        if (open && candidateGrid == null && content != null) {
            candidateGrid = new CandidateView(this, true);
            candidateGrid.setTheme(theme);
            candidateGrid.setListener(candidateListener);
            content.addView(candidateGrid, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (candidateGrid != null) {
            candidateGrid.setVisibility(open ? View.VISIBLE : View.GONE);
            if (open) fillCandidates(candidateGrid);
        }
    }

    /** 외장 키보드에서 일본어·중국어 조합에 쓰는 키 (누른 키를 떼는 것도 앱에 보내지 않는다). */
    private final java.util.Set<Integer> hwCjkKeys = new java.util.HashSet<>();

    /**
     * 외장 키보드의 키를 일본어(로마자)·중국어(병음) 조합에 쓴다. 조합 중에는 스페이스(변환·고르기), 엔터(확정),
     * 지우기, Esc(취소), 숫자 1~9(그 후보 고르기)도 여기서 처리한다. 처리했으면 true.
     */
    private boolean hwCjkKey(int keyCode, KeyEvent event) {
        CjkComposer c = cjkComposer();
        if (c == null || !hwTextField()) return false;
        if (keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z && !event.isShiftPressed()) {
            correctedTo = null;
            commitCjk(c.typeLetter((char) ('a' + keyCode - KeyEvent.KEYCODE_A)));
            return true;
        }
        // 쉼표·온점: 일본어는 、。를 읽기에 넣고(변환해도 그대로 남는다), 중국어는 조합을 끝내고 ，。를 넣는다.
        if ((keyCode == KeyEvent.KEYCODE_COMMA || keyCode == KeyEvent.KEYCODE_PERIOD) && !event.isShiftPressed()) {
            boolean comma = keyCode == KeyEvent.KEYCODE_COMMA;
            if (c.chinese()) commitCjk(c.commitBest() + (comma ? "，" : "。"));
            else commitCjk(c.typeKana(comma ? "、" : "。"));
            return true;
        }
        if (c.isEmpty()) {
            if (keyCode == KeyEvent.KEYCODE_SPACE && !event.isShiftPressed() && japaneseFullWidthSpace()) {
                commitText("\u3000");
                return true;
            }
            return false;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_SPACE:
                commitCjk(c.space());
                return true;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                commitCjk(c.enter());
                return true;
            case KeyEvent.KEYCODE_DEL:
                c.backspace();
                commitCjk(null);
                return true;
            case KeyEvent.KEYCODE_ESCAPE:
                cancelCjk();
                return true;
            case KeyEvent.KEYCODE_MINUS:
                if (c.chinese() || event.isShiftPressed()) return false;
                commitCjk(c.typeLetter('-'));
                return true;
            case KeyEvent.KEYCODE_APOSTROPHE:
                if (!c.chinese() || event.isShiftPressed()) return false;
                commitCjk(c.typeLetter('\''));
                return true;
            default:
                break;
        }
        if (keyCode >= KeyEvent.KEYCODE_1 && keyCode <= KeyEvent.KEYCODE_9 && !event.isShiftPressed()) {
            int i = keyCode - KeyEvent.KEYCODE_1;
            if (i < c.candidates().size()) {
                commitCjk(c.pick(i));
                return true;
            }
        }
        return false;   // 다른 키는 조합을 확정한 뒤 앱에 넘긴다 (hwForward)
    }

    /**
     * 일본어 입력 중 스페이스로 전각 공백(　)을 넣을지: Gboard의 기본값과 같다 (일본어 입력이면 전각, 영어·숫자는 반각).
     * 실험실의 '반각 공백 쓰기'를 켜면 늘 반각이다 (Gboard의 '半角スペースの使用').
     */
    private boolean japaneseFullWidthSpace() {
        return CjkComposer.JA.equals(cjkLang) && layoutKind == KeyboardLayout.JAPANESE && !prefs.jaHalfSpace();
    }

    /** 외장 키보드로 글자를 조합할 입력란인지 (숫자·전화번호 입력란 등은 키를 그대로 둔다). */
    private boolean hwTextField() {
        EditorInfo ei = getCurrentInputEditorInfo();
        return ei != null && (ei.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT;
    }

    // ---------------------------------------------------------------- 외장 키보드

    /** 조합 중인 글자를 확정한 뒤 입력란에 그대로 보낸 키 (뗄 때도 같이 보낸다). */
    private final java.util.Set<Integer> hwForwarded = new java.util.HashSet<>();
    /** 혼자 눌렀다 떼면 한·영을 바꾸는 키(오른쪽 Alt, 직접 지정한 Ctrl 등)를 누른 뒤 다른 키를 누르지 않았으면 그 키 코드. 아니면 0. */
    private int hwAloneKey;

    /**
     * 외장 키보드(블루투스·USB)의 키. 한글이면 글자 키를 두벌식 자모로 조합하고, 영어면 앱에 그대로 넘긴다.
     * 한·영 전환 키는 실험실 '외장 키보드'에서 고른다. 자판의 키는 입력란에 직접 보내므로 여기로 오지 않는다.
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode != hwAloneKey) hwAloneKey = 0;
        InputConnection ic = getCurrentInputConnection();
        // 뒤로 가기·볼륨 같은 시스템 키와 이모지 검색 화면에서는 예전처럼 시스템과 앱에 맡긴다.
        if (ic == null || !isHardwareKey(event) || event.isSystem() || barInput()) {
            return super.onKeyDown(keyCode, event);
        }
        if (!KeyEvent.isModifierKey(keyCode) && panel == PANEL_KEYBOARD && isInputViewShown()) onHwTyping();
        if (isAloneLangKey(keyCode)) {
            // 떼는 순간 바꾼다: 다른 키와 함께 누르면(Alt+Tab, Ctrl+C 등) 원래 키로 쓴다.
            if (event.getRepeatCount() == 0) {
                hwAloneKey = (event.getModifiers() & ~modifierMetaOf(keyCode)) == 0 ? keyCode : 0;
            }
            return super.onKeyDown(keyCode, event);
        }
        if (isLangKey(keyCode, event)) {
            if (event.getRepeatCount() == 0) hwToggleLanguage();
            return true;
        }
        if (event.isCtrlPressed() || event.isAltPressed() || event.isMetaPressed()) {
            // 단축키(Ctrl+C 등)는 앱이 처리한다. 조합 중인 글자는 먼저 확정한다.
            return hwForward(ic, keyCode, event);
        }
        if (hwCjkKey(keyCode, event)) {
            hwCjkKeys.add(keyCode);
            return true;
        }
        char jamo = hwHangulAllowed() && keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z
                ? Dubeolsik.jamo((char) ('a' + keyCode - KeyEvent.KEYCODE_A), event.isShiftPressed()) : 0;
        if (jamo != 0) {
            correctedTo = null;
            lastWasSpace = false;
            composer.input(jamo, false, event.getEventTime());
            syncComposer();
            scheduleSuggest();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DEL && !composer.isEmpty()) {
            composer.backspace();
            syncComposer();
            scheduleSuggest();
            return true;
        }
        if (KeyEvent.isModifierKey(keyCode)) return super.onKeyDown(keyCode, event);
        return hwForward(ic, keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        // 떠 있는 키보드를 뒤로 가기로 내릴 때도 사라지는 움직임을 보인 뒤 내린다
        // (Android 13 이상의 뒤로 가기 손짓도 시스템이 이 키로 보낸다).
        if (keyCode == KeyEvent.KEYCODE_BACK && !event.isCanceled() && floatingApplied && isInputViewShown()) {
            hideKeyboard();
            return true;
        }
        if (keyCode == hwAloneKey && hwAloneKey != 0) {
            hwAloneKey = 0;
            hwToggleLanguage();
            return super.onKeyUp(keyCode, event);   // 수정 키를 뗀 것은 앱도 알아야 한다
        }
        if (hwCjkKeys.remove(keyCode)) return true;   // 누를 때 일본어·중국어 조합에 쓴 키
        if (hwForwarded.remove(keyCode)) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.sendKeyEvent(event);
            return true;
        }
        if (!isHardwareKey(event) || event.isSystem() || barInput()) {
            return super.onKeyUp(keyCode, event);
        }
        if (!isAloneLangKey(keyCode) && isLangKey(keyCode, event)) return true;   // 누를 때 한·영을 바꾼 키
        if (hwHangulAllowed() && keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z
                && !event.isCtrlPressed() && !event.isAltPressed() && !event.isMetaPressed()) {
            return true;   // 누를 때 자모로 넣은 키
        }
        return super.onKeyUp(keyCode, event);
    }

    /** 리눅스 입력 장치의 한·영 키 스캔 코드 (KEY_HANGEUL). 안드로이드 키 코드가 따로 없어 기기마다 다르게 온다. */
    private static final int SCAN_HANGEUL = 122;

    /**
     * 누를 때 한·영을 바꾸는 키: 한·영 키, Shift+Space, Ctrl+Space, 직접 지정한 키.
     * 실험실 '한·영 전환 키 바꾸기'를 켰을 때만 고른 대로 쓰고, 끄면 한·영 키와 Shift+Space(와 오른쪽 Alt)로 바꾼다.
     */
    private boolean isLangKey(int keyCode, KeyEvent event) {
        boolean custom = prefs.hwLangCustom();
        if ((!custom || prefs.hwLangKey())
                && (keyCode == KeyEvent.KEYCODE_LANGUAGE_SWITCH || event.getScanCode() == SCAN_HANGEUL)) {
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_SPACE) {
            if (event.hasModifiers(KeyEvent.META_SHIFT_ON)) return !custom || prefs.hwShiftSpace();
            if (event.hasModifiers(KeyEvent.META_CTRL_ON)) return custom && prefs.hwCtrlSpace();
            return false;
        }
        if (!custom) return false;
        int customKey = prefs.hwCustomKey(), scan = prefs.hwCustomScan();
        boolean hit = customKey != 0 ? keyCode == customKey
                : scan != 0 && keyCode == KeyEvent.KEYCODE_UNKNOWN && event.getScanCode() == scan;
        return hit && event.getModifiers() == 0;
    }

    /** 혼자 눌렀다 떼면 한·영을 바꾸는 수정 키: 오른쪽 Alt, 또는 직접 지정한 수정 키(오른쪽 Ctrl 등). */
    private boolean isAloneLangKey(int keyCode) {
        if (!KeyEvent.isModifierKey(keyCode)) return false;
        boolean custom = prefs.hwLangCustom();
        return (keyCode == KeyEvent.KEYCODE_ALT_RIGHT && (!custom || prefs.hwRightAlt()))
                || (custom && keyCode == prefs.hwCustomKey());
    }

    /** 수정 키를 누르고 있을 때 켜지는 메타 상태 (다른 수정 키 없이 그 키 혼자 눌렸는지 볼 때 쓴다). */
    private static int modifierMetaOf(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_ALT_LEFT: case KeyEvent.KEYCODE_ALT_RIGHT:
                return KeyEvent.META_ALT_MASK;
            case KeyEvent.KEYCODE_CTRL_LEFT: case KeyEvent.KEYCODE_CTRL_RIGHT:
                return KeyEvent.META_CTRL_MASK;
            case KeyEvent.KEYCODE_SHIFT_LEFT: case KeyEvent.KEYCODE_SHIFT_RIGHT:
                return KeyEvent.META_SHIFT_MASK;
            case KeyEvent.KEYCODE_META_LEFT: case KeyEvent.KEYCODE_META_RIGHT:
                return KeyEvent.META_META_MASK;
            case KeyEvent.KEYCODE_SYM: return KeyEvent.META_SYM_ON;
            case KeyEvent.KEYCODE_FUNCTION: return KeyEvent.META_FUNCTION_ON;
            default: return 0;
        }
    }

    /**
     * 한글 조합과 상관없는 키. 조합 중인 글자가 없으면 앱이 그대로 받게 두고, 있으면 먼저 확정한 뒤 같은 입력 통로로 보낸다
     * (그냥 넘기면 키가 확정한 글자보다 먼저 앱에 닿아 '안녕 '이 '안 녕'처럼 될 수 있다).
     */
    private boolean hwForward(InputConnection ic, int keyCode, KeyEvent event) {
        mirror.forget();   // 앱이 키로 무엇을 바꿀지 모른다
        if (composer.isEmpty() && !hadComposing) return super.onKeyDown(keyCode, event);
        commitComposing();
        ic.sendKeyEvent(event);
        hwForwarded.add(keyCode);
        return true;
    }

    /** 외장 키보드에서 온 키인지 (화면 키보드나 가상 장치에서 온 키는 건드리지 않는다). */
    private static boolean isHardwareKey(KeyEvent event) {
        android.view.InputDevice d = event.getDevice();
        return d != null && !d.isVirtual() && event.isFromSource(android.view.InputDevice.SOURCE_KEYBOARD)
                && d.getKeyboardType() == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC;
    }

    /** 지금 입력란에 외장 키보드로 한글을 넣을지. 숫자·전화번호 입력란 등에서는 키를 그대로 둔다. */
    private boolean hwHangulAllowed() {
        if (!korean) return false;
        EditorInfo ei = getCurrentInputEditorInfo();
        return ei != null && (ei.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT;
    }

    /** 외장 키보드로 한·영을 바꾼다. 자판이 보이지 않으면(도구 막대만 보일 때도) 바뀐 언어를 짧게 알려 준다 (실험실에서 끌 수 있다). */
    private void hwToggleLanguage() {
        // 외장 키보드의 한·영 키는 한글과 영어만 오간다 (일본어·중국어에서 누르면 한글로).
        // 입력 언어에서 한국어나 영어를 껐으면 바꿀 언어가 없다.
        if (!prefs.inputKorean() || !prefs.inputEnglish()) return;
        switchLanguage(korean ? "en" : "ko");
        if (prefs.hwToast() && (!isInputViewShown() || toolbarOnlyNow())) showLangNotice(korean ? L.t("한글", "Korean") : "English");
    }

    /**
     * 키보드의 짧은 알림. 시스템 토스트는 NewSwipe 앱 화면이 앞에 없으면 대부분 보이지 않아 직접 그린다 (KeyboardNotice):
     * 자판이 보이면 키보드 창 안 자판의 안쪽 위 가운데에, 감춰졌으면 키보드 전용 창으로 화면 아래 끝 가까이에.
     */
    private KeyboardNotice notice;

    private void showLangNotice(String text) {
        showNotice(text, KeyboardNotice.SHORT_MS, false);
    }

    /** 토스트 대신 쓰는 알림 (토스트의 짧은 시간). */
    private void notice(CharSequence text) {
        showNotice(text, KeyboardNotice.TOAST_MS, true);
    }

    private void showNotice(CharSequence text, long showMs, boolean speak) {
        if (notice == null) notice = new KeyboardNotice(this);
        android.view.Window w = getWindow() != null ? getWindow().getWindow() : null;
        // 자판이 보이면 키보드 창 안, 자판 영역(content: 도구 막대 아래)의 안쪽 위 가운데에 그린다
        // (떠 있는 키보드·한 손 모드도 그 키보드의 가운데를 따라간다). 외장 키보드로 도구 막대만 보일 때는 그 막대 안쪽 위에.
        if (w != null && isInputViewShown() && column != null && column.isShown() && column.getHeight() > 0
                && w.getDecorView() instanceof ViewGroup) {
            ViewGroup decor = (ViewGroup) w.getDecorView();
            View area = content != null && content.isShown() && content.getHeight() > 0 ? content : column;
            int[] d = new int[2], a = new int[2];
            decor.getLocationInWindow(d);
            area.getLocationInWindow(a);
            int left = a[0] - d[0], top = a[1] - d[1];
            if (notice.showOver(decor, left, left + area.getWidth(), top + dpToPx(10), text, showMs, speak)) return;
        }
        // 자판이 감춰졌으면 (외장 키보드로 타자를 칠 때) 키보드 전용 대화 창으로 화면 아래 끝 가까이에 띄운다.
        android.os.IBinder token = w != null ? w.getAttributes().token : null;
        if (notice.showWindow(w != null ? w.getWindowManager() : null, token, text, dpToPx(56), showMs, speak)) return;
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();   // 창을 붙이지 못한 기기에서만
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- 단어 추천

    private static boolean suggestAllowedFor(EditorInfo info) {
        int type = info.inputType;
        if ((type & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        switch (type & InputType.TYPE_MASK_VARIATION) {
            case InputType.TYPE_TEXT_VARIATION_PASSWORD:
            case InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
            case InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD:
            case InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
            case InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
            case InputType.TYPE_TEXT_VARIATION_FILTER:
                return false;
            default:
                return true;
        }
    }

    /** 한국어 추천 순위에 쓰는 입력란 종류: 검색 칸(주소창, 검색 동작)에서는 조사가 붙은 말을 뒤로 미룬다. */
    private static int fieldKindFor(EditorInfo info) {
        int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
        int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
        if ((info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return WordSuggester.FIELD_NORMAL;
        if (variation == InputType.TYPE_TEXT_VARIATION_URI || action == EditorInfo.IME_ACTION_SEARCH) {
            return WordSuggester.FIELD_SEARCH;
        }
        return WordSuggester.FIELD_NORMAL;
    }

    /** 학습한 단어와 쓴 기록을 저장하고 메모리에서 내린다 (백그라운드 스레드에서). */
    private void releaseLearned() {
        userWords.release();
        usageHistory.release();
    }

    /** 이메일 주소나 인터넷 주소(웹 브라우저의 주소창 등)를 적는 입력란인지. */
    private static boolean domainFieldFor(EditorInfo info) {
        int type = info.inputType;
        if ((type & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int variation = type & InputType.TYPE_MASK_VARIATION;
        return variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                || variation == InputType.TYPE_TEXT_VARIATION_URI;
    }

    /** 단축어는 비밀번호 입력란만 빼고 쓴다 (이메일 주소 입력란에서도 쓴다). */
    private static boolean shortcutAllowedFor(EditorInfo info) {
        int type = info.inputType;
        if ((type & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        switch (type & InputType.TYPE_MASK_VARIATION) {
            case InputType.TYPE_TEXT_VARIATION_PASSWORD:
            case InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
            case InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD:
                return false;
            default:
                return true;
        }
    }

    private static final String[] NO_SUGGESTIONS = new String[0];
    private final Runnable suggestRunnable = this::updateSuggestions;

    /** 지금 입력란에서 단어 추천을 쓰는지. */
    private boolean suggestOn() {
        return cfgSuggest && suggestAllowed && panel == PANEL_KEYBOARD && cjkLang == null;
    }

    /** 지금 입력란에서 단축어를 쓰는지 (정해 둔 단축어가 있을 때). */
    private boolean shortcutsOn() {
        return cfgShortcuts && !shortcuts.isEmpty() && shortcutAllowed && panel == PANEL_KEYBOARD && cjkLang == null;
    }

    /** 지금 입력란에서 사전을 쓰는 기능(추천·자동 수정·학습)을 쓰는지. */
    private boolean wordsOn() {
        return cfgWords && suggestAllowed && panel == PANEL_KEYBOARD && cjkLang == null;
    }

    private boolean autoCorrectActive() {
        return cfgAutoCorrect && wordsOn() && lettersLayout();
    }

    /**
     * 문장 부호로 앞 단어를 자동 수정하는지: 글자 자판·기호 자판과, 기호 키로 연 숫자 패드 (쉼표·온점 키가 있다).
     * 숫자 입력란은 추천을 쓰지 않아(wordsOn) 숫자 패드가 떠도 고치지 않는다.
     */
    private boolean punctCorrectActive() {
        KeyboardLayout l = keyboard == null ? null : keyboard.getLayout();
        return cfgAutoCorrect && wordsOn() && l != null
                && (l.isLetters() || l.kind == KeyboardLayout.SYMBOLS || l.kind == KeyboardLayout.SYMBOLS_2
                || l.kind == KeyboardLayout.NUMBER);
    }

    private boolean learningOn() {
        return cfgLearn && wordsOn() && lettersLayout();
    }

    /** 지금 언어의 사전(과 학습한 단어)을 백그라운드에서 읽어 둔다. 이미 읽었거나 읽는 중이면 아무것도 하지 않는다. */
    private void warmSuggester() {
        if (!cfgWords || !suggestAllowed || windowHidden || cjkLang != null) return;   // 일본어·중국어는 단어 추천을 쓰지 않는다
        final boolean lang = korean;
        if (lang ? warmingKo : warmingEn) return;
        if (suggester.isSettled(lang) && (!cfgLearn || (userWords.isLoaded() && suggester.historyLoaded()))
                && (!lang || suggester.chosungReady())) return;
        if (lang) warmingKo = true;
        else warmingEn = true;
        final int gen = suggester.generation();
        runIo(() -> {
            suggester.warmUp(lang, gen);
            main.post(() -> {
                if (gen != suggester.generation()) return;
                if (lang) warmingKo = false;
                else warmingEn = false;
                trimAfterLoad(lang, gen);
                if (lang == korean && !windowHidden && panel == PANEL_KEYBOARD) scheduleSuggest();
            });
        });
    }

    /**
     * 지금 자판이 글자 자판(한글·영어)인지. 입력 뷰를 새로 만든 직후(화면 회전, 테마 변경)에는 자판을 놓기 전이라
     * 아직 배열이 없으므로 false로 본다 (그대로 읽으면 NullPointerException으로 키보드가 죽는다).
     */
    private boolean lettersLayout() {
        KeyboardLayout l = keyboard == null ? null : keyboard.getLayout();
        return l != null && l.isLetters();
    }

    /** 글자가 바뀔 때마다 부르지만, 짧게 모아서 한 번만 찾는다. */
    private void scheduleSuggest() {
        if (suggester == null || keyboard == null) return;
        main.removeCallbacks(suggestRunnable);
        if ((!suggestOn() && !shortcutsOn() && glideWord == null) || !lettersLayout()) {
            if (suggestions.length > 0 || !suggestWord.isEmpty()) clearSuggestions();   // 꺼져 있으면 키마다 하는 일이 없다
            return;
        }
        if (windowHidden) return;   // 내려가 있는 동안 앱이 글자를 바꿔도(보낸 뒤 입력란 비우기 등) 찾지 않는다
        main.postDelayed(suggestRunnable, 30);
    }

    /** 글자 키나 지우기 키를 눌렀다: 지금 단어를 입력하는 중이다. */
    private void markTyped() {
        typingWord = true;
        typedAt = SystemClock.uptimeMillis();
    }

    /** 커서 앞의 입력 중인 단어. 따라 적은 글자로 알 수 없을 때만 앱에 묻는다. */
    private String wordBeforeCursor(InputConnection ic) {
        String word = mirror.currentWord(korean);
        if (word != null) return word;
        CharSequence before = ic.getTextBeforeCursor(32, 0);
        mirror.fill(before, 32);
        return before == null ? "" : WordSuggester.currentWord(before, korean);
    }

    /**
     * 커서가 단어 중간에 있으면 커서 뒤에 이어지는 그 단어의 나머지 부분 ('신나게 우|치원에서'에서 '치원에서').
     * 조합 중이거나 글자를 선택했으면 빈 문자열: 단어 가운데에 글자를 넣는 중에는 커서 앞까지만 본다.
     */
    private String wordAfterCursor(InputConnection ic) {
        if (!composer.isEmpty() || hadComposing || cjkComposing() || selStart != selEnd) return "";
        CharSequence after = ic.getTextAfterCursor(32, 0);
        String tail = WordSuggester.wordAfterCursor(after, korean);
        return tail.length() >= 32 ? "" : tail;   // 읽은 글자 전체가 한 단어면 더 긴 글자 덩어리라 단어로 보지 않는다
    }

    private void updateSuggestions() {
        if ((!suggestOn() && !shortcutsOn() && glideWord == null) || windowHidden || !lettersLayout()) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String head = wordBeforeCursor(ic);
        if (glideWord != null) {
            // 방금 그어 넣은 단어 바로 뒤면 함께 찾은 후보를 보인다 (고르면 그 단어로 바꾼다). 그 뒤에 무엇이든 쳤으면 잊는다.
            if (head.equals(glideWord) && selStart == selEnd && composer.isEmpty()) {
                suggestTail = "";
                applySuggestions(head, glideCandidates, false, -1, false);
                return;
            }
            clearGlide();
            if (!suggestOn() && !shortcutsOn()) {
                clearSuggestions();
                return;
            }
        }
        // 커서를 단어 중간으로 옮겼으면 커서 뒤의 나머지까지 합친 단어 전체로 추천한다 (고르면 단어 전체를 바꾼다).
        // 단어 전체로 찾은 것이 없으면 예전처럼 커서 앞부분만으로 찾고, 고르면 커서 앞부분만 바꾼다.
        suggestTail = head.isEmpty() ? "" : wordAfterCursor(ic);
        String word = suggestTail.isEmpty() ? head : head + suggestTail;
        // 입력 중인 단어가 정해 둔 단축어면 기존 추천은 모두 숨기고 그 문장이 추천란 전체를 채운다.
        // 키로 입력하는 중일 때만 찾는다. 커서를 옮겨 놓은 단어로는 단축어를 찾지 않는다.
        boolean shortcutLookup = shortcutsOn() && typingWord;
        String phrase = shortcutLookup ? shortcuts.lookup(word) : null;
        if (phrase == null && !suggestTail.isEmpty() && shortcutLookup) {
            phrase = shortcuts.lookup(head);
            if (phrase != null) {
                suggestTail = "";
                word = head;
            }
        }
        if (phrase != null) {
            applySuggestions(word, new String[]{phrase}, true, -1, false);
            return;
        }
        if (!suggestOn()) {
            showSuggestions(word, NO_SUGGESTIONS);
            return;
        }
        // 입력 중인 단어가 없으면 한글은 앞 단어 다음에 올 말을 예측한다 (설정에서 켰을 때).
        boolean predict = word.isEmpty() && korean && cfgPredict;
        if (word.isEmpty() && !predict) {
            showSuggestions(word, NO_SUGGESTIONS);
            return;
        }
        if (!suggester.isSettled(korean)) {
            // 사전을 아직 읽지 않았다 (처음이거나 한동안 내려 두었다). 다 읽으면 다시 찾는다. 화면은 기다리지 않는다.
            warmSuggester();
            showSuggestions(word, NO_SUGGESTIONS);
            return;
        }
        // 학습한 단어·쓴 기록을 다시 읽어 둔다 (설정에서 고친 뒤 등)
        if (cfgLearn && (!userWords.isLoaded() || !suggester.historyLoaded())) warmSuggester();
        String prev = korean ? prevWordBeforeCursor(ic) : null;
        if (predict) {
            WordSuggester.Suggestions predicted = suggester.predictIfLoaded(prev, fieldKind);
            if (predicted.words.length > 0) {
                predictedAfter = prev;
                predictedWords = predicted.words;
            }
            showSuggestions(word, predicted);
            return;
        }
        // 자동 수정이 켜져 있으면 스페이스에서 고칠 단어를 맨 앞에 굵게 보인다 (이번에 되돌린 단어는 고치지 않으니 보이지 않는다).
        syncIgnoredWithUserWords();
        if (!suggestTail.isEmpty()) {
            // 단어 중간에서는 스페이스가 커서 앞부분만 고치므로 단어 전체의 수정을 굵게 미리 보이지 않는다.
            WordSuggester.Suggestions whole = suggester.suggestIfLoaded(word, prev, korean, fieldKind, false);
            if (whole.words.length > 0) {
                showSuggestions(word, whole);
                return;
            }
            suggestTail = "";   // 단어 전체로는 찾은 것이 없다: 커서 앞부분만으로 찾는다
            word = head;
        }
        boolean preview = autoCorrectActive() && !correctionIgnored.contains(word) && !endsWithApostrophe(word);
        showSuggestions(word, suggester.suggestIfLoaded(word, prev, korean, fieldKind, preview));
    }

    /**
     * 영어 단어가 '로 끝나는지 (don' 처럼 줄임말을 치는 중이거나 닫는 따옴표). 이런 단어는 추천만 하고 자동 수정하지 않는다.
     */
    private boolean endsWithApostrophe(String word) {
        return !korean && word.endsWith("'");
    }

    /** 입력 중인 단어 바로 앞의 한글 단어 (없으면 null). 따라 적은 글자로 알 수 없을 때만 앱에 묻는다. */
    private String prevWordBeforeCursor(InputConnection ic) {
        if (mirror.isValid()) return mirror.previousWord();
        CharSequence before = ic.getTextBeforeCursor(TextMirror.KEEP, 0);
        mirror.fill(before, TextMirror.KEEP);
        return WordSuggester.previousWord(before);
    }

    private void showSuggestions(String word, String[] found) {
        applySuggestions(word, found, false, -1, false);
    }

    private void showSuggestions(String word, WordSuggester.Suggestions s) {
        applySuggestions(word, s.words, false, s.correction, s.prediction);
    }

    /** 단축어의 문장이 추천란 전체를 채울 때는 첫 칸만 보이고 길면 뒤를 …로 줄인다. 아니면 칸 모두 같은 폭이고 길면 앞을 줄인다. */
    private void setShortcutLook(boolean on) {
        if (suggestBar == null) return;
        applySuggestLead();
        suggestViews[0].setEllipsize(on ? TextUtils.TruncateAt.END : TextUtils.TruncateAt.START);
        for (int i = 1; i < suggestViews.length; i++) suggestViews[i].setVisibility(on ? View.GONE : View.VISIBLE);
    }

    /** 분리 키보드를 쓰는 중인지 (지금 자판의 상세 배열이 분리 키보드이고 한 손 모드가 아닐 때). */
    private boolean splitActive() {
        return Prefs.ONE_HAND_OFF.equals(activeOneHand()) && layoutPrefs().splitView();
    }

    /**
     * 자판 kind의 상세 배열(자·모음 균형 배열·분리 키보드)을 정하는 자판 (Prefs.BOARD_*): 영어 자판, 기호 자판(두 쪽 모두),
     * 그 밖(한글·일본어·중국어 자판)은 한글 자판.
     */
    private static int boardFor(int kind) {
        if (kind == KeyboardLayout.ENGLISH) return Prefs.BOARD_ENGLISH;
        if (kind == KeyboardLayout.SYMBOLS || kind == KeyboardLayout.SYMBOLS_2) return Prefs.BOARD_SYMBOLS;
        return Prefs.BOARD_KOREAN;
    }

    /** 지금 자판이 읽는 설정 보기 (지금 화면의 프로필, 지금 자판의 상세 배열). */
    private Prefs layoutPrefs() {
        return prefs.profileView(profile()).boardView(boardFor(layoutKind));
    }

    /** 분리 키보드에서 추천 단어 한 칸의 폭 (dp). 추천 단어는 이 폭에서 앞이 …로 줄어든다. */
    private static final int SPLIT_SUGGEST_DP = 104;

    /**
     * 분리 키보드에서는 추천 단어 세 개를 정해 둔 폭으로 오른쪽 끝에 붙여, 오른쪽 엄지로 고르기 쉽게 한다
     * (앞의 빈 칸이 남는 폭을 모두 가진다). 단축어의 문장도 이 오른쪽 자리(세 칸 폭 전체)에만 나온다.
     * 분리 키보드가 아니면 세 칸이 같은 폭이고, 단축어의 문장은 추천란 전체를 채운다.
     */
    private void applySuggestLead() {
        if (suggestLead == null) return;
        boolean split = splitActive();
        setLeadWeight(suggestLead, split ? 1f : 0f);
        for (int i = 0; i < suggestViews.length; i++) {
            TextView v = suggestViews[i];
            if (v == null) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
            int one = Ui.dp(this, SPLIT_SUGGEST_DP);
            int width = !split ? 0 : shortcutShown && i == 0 ? one * suggestViews.length : one;
            float weight = split ? 0f : 1f;
            if (lp.width != width || lp.weight != weight) {
                lp.width = width;
                lp.weight = weight;
                v.setLayoutParams(lp);
            }
        }
    }

    private static void setLeadWeight(View lead, float weight) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) lead.getLayoutParams();
        if (lp.weight != weight) {
            lp.weight = weight;
            lead.setLayoutParams(lp);
        }
    }

    /**
     * @param correction 스페이스에서 자동 수정될 단어의 칸 (굵게 보인다, 없으면 -1)
     * @param prediction 입력 중인 단어 없이 예측한 다음 단어인지
     */
    private void applySuggestions(String word, String[] found, boolean shortcut, int correction, boolean prediction) {
        suggestWord = word;
        predictionShown = prediction && found.length > 0;
        boolean whole = !suggestTail.isEmpty() && found.length > 0;
        if (shortcut == shortcutShown && correction == correctionShown && whole == wholeWordShown
                && java.util.Arrays.equals(found, suggestions)) return;   // 그대로면 다시 그리지 않는다
        wholeWordShown = whole;
        boolean wasShowing = suggestions.length > 0;
        boolean heldSlot = shortcutHoldsSlot();
        suggestions = found;
        correctionShown = correction;
        if (shortcut != shortcutShown) {
            shortcutShown = shortcut;
            setShortcutLook(shortcut);
        }
        if (suggestBar == null) return;
        boolean slotChanged = heldSlot != shortcutHoldsSlot();
        for (int i = 0; i < suggestViews.length; i++) {
            TextView t = suggestViews[i];
            CharSequence text = i >= found.length ? "" : whole ? "[" + found[i] + "]" : found[i];
            if (!TextUtils.equals(t.getText(), text)) t.setText(text);
            Typeface face = i == correction ? Ui.bold(this) : Ui.regular(this);   // Nothing: Space Grotesk (수정 후보는 Medium)
            if (t.getTypeface() != face) t.setTypeface(face);
            t.setEnabled(i < found.length);
        }
        boolean showing = found.length > 0;
        if (showing != wasShowing) {
            applySuggestBarVisibility();
            refreshToolbarVisibility();
        }
        if (slotChanged) applyTopSlotVisibility();   // 도구 막대를 꺼 두었으면 단축어가 뜰 줄을 열거나 거둔다
    }

    private void clearSuggestions() {
        if (main != null) main.removeCallbacks(suggestRunnable);
        suggestWord = "";
        suggestTail = "";
        predictionShown = false;
        if (suggestions.length == 0) return;
        wholeWordShown = false;
        suggestions = new String[0];
        correctionShown = -1;
        boolean heldSlot = shortcutShown;
        if (shortcutShown) {
            shortcutShown = false;
            setShortcutLook(false);
        }
        if (suggestBar != null) {
            for (TextView t : suggestViews) t.setText("");
            suggestBar.setVisibility(View.GONE);
        }
        refreshToolbarVisibility();
        if (heldSlot) applyTopSlotVisibility();   // 단축어와 함께 그 줄도 거둔다
    }

    /** 자동 완성 칩이 떠 있는지 (자판 화면에서만). */
    private boolean autofillShowing() {
        return autofill != null && autofill.shown() && panel == PANEL_KEYBOARD;
    }

    /**
     * 선택 편집 칩이 떠 있는지: 자판 화면에서 글자를 선택했을 때 (설정에서 껐거나 자동 완성 칩이 떠 있으면 뜨지 않는다).
     */
    private boolean editShowing() {
        return editBar != null && panel == PANEL_KEYBOARD && !autofillShowing()
                && selStart >= 0 && selEnd >= 0 && selStart != selEnd
                && (prefs.selectionChips() || translateChipAvailable());
    }

    /** 추천 단어 줄은 추천이 있고 되돌리기 칩·자동 완성 칩·선택 편집 칩이 없을 때만 보인다 (칩이 같은 자리를 쓴다). */
    private void applySuggestBarVisibility() {
        if (suggestBar != null) {
            suggestBar.setVisibility(suggestions.length > 0 && !deleteUndoShowing() && !autofillShowing() && !editShowing()
                    && hanjaTarget == null ? View.VISIBLE : View.GONE);
        }
    }

    /** 되돌리기 칩이나 자동 완성 칩, 선택 편집 칩이 생기거나 사라졌다: 추천 단어 줄과 도구 버튼, 도구 막대 자리를 다시 맞춘다. */
    private void onAutofillChipsChanged() {
        applySuggestBarVisibility();
        refreshToolbarVisibility();
        applyTopSlotVisibility();
    }

    /** 도구 막대는 추천이나 자동 완성 칩이 떠 있거나 검색 중이거나 설정에서 껐으면 가린다. */
    private void refreshToolbarVisibility() {
        if (toolbar == null) return;
        // 추천 단어 줄이나 자동 완성 칩 줄이 떠 있는 동안: 오른쪽 버튼들이 접히고 그 줄이 자리를 쓴다.
        boolean candidates = candidatesShown();
        // 많이 지운 뒤의 되돌리기 칩은 추천 단어와 다른 칩들보다 먼저다 (입력을 시작하면 사라지므로 변환 후보와는 겹치지 않는다).
        boolean undoing = !candidates && deleteUndoShowing();
        boolean editing = !candidates && !undoing && editShowing();   // 조합 중에는 변환 후보가 먼저다
        if (editBar != null) editBar.setVisibility(editing ? View.VISIBLE : View.GONE);
        if (editing) applyEditChips();
        // 변환 후보나 되돌리기 칩이 떠 있는 동안만 자동 완성 칩 줄을 감추고, 후보가 사라지면 되돌린다 (그 밖에는 손대지 않는다).
        if (autofillBar != null && autofill != null && (candidates || undoing || autofillHiddenForCandidates)) {
            autofillBar.setVisibility(!candidates && !undoing && autofill.shown() ? View.VISIBLE : View.GONE);
            autofillHiddenForCandidates = candidates || undoing;
        }
        boolean suggesting = !undoing && ((suggestBar != null && suggestBar.getVisibility() == View.VISIBLE)
                || autofillShowing() || editing || candidates);
        boolean on = prefs.toolbar() || toolbarOnlyNow();   // 도구 막대만 보일 때는 꺼 두었어도 보인다
        // 방금 복사한 내용 칩은 추천·자동 완성 칩이 없을 때 빈 공간 자리에 뜬다 (도구 버튼은 그대로 보인다).
        // 되돌리기 칩도 같은 자리에 같은 모습으로 뜬다. 도구 막대를 꺼 두었어도 칩만 있는 줄로 뜬다.
        boolean chip = undoing || (!suggesting && clipChipShowing());
        toolbar.setVisibility(barShown() || !(on || suggesting || chip) ? View.GONE : View.VISIBLE);
        // 설정에서 '도구 막대 전체를 쓰기'를 켰으면 추천이 떠 있는 동안 왼쪽 버튼들도 사라진다.
        // 선택 편집 칩은 칩 네 개가 넉넉히 들어가도록 언제나 막대 전체를 쓴다.
        boolean left = on && !(suggesting && (editing || candidates || prefs.suggestFullBar()));
        // 오른쪽 버튼들은 추천이 떠 있는 동안 사라져서 추천이 쓸 공간을 내준다.
        boolean right = on && !suggesting;
        String[][] order = toolOrder != null ? toolOrder : prefs.toolOrder();
        for (String id : order[0]) toolButtonOf(id).setVisibility(left && prefs.toolShown(id) ? View.VISIBLE : View.GONE);
        for (String id : order[1]) toolButtonOf(id).setVisibility(right && prefs.toolShown(id) ? View.VISIBLE : View.GONE);
        toolSpacer.setVisibility(suggesting || chip ? View.GONE : View.VISIBLE);
        if (clipChipSlot != null) {
            clipChip.setIcon(undoing ? Icons.UNDO : Icons.CLIPBOARD);
            if (undoing) {
                clipChip.setLabel(L.t("삭제 취소", "Undo delete"));
                clipChip.setContentDescription(L.t("방금 지운 내용 되돌리기", "Restore deleted text"));
            } else if (chip && clipChipImageMime != null) {
                clipChip.setLabel(L.t("이미지", "Image"));
                clipChip.setContentDescription(L.t("복사한 이미지 붙여넣기", "Paste copied image"));
            } else if (chip) {
                boolean masked = clipChipPreview == null || passwordField;
                clipChip.setLabel(masked ? "••••••" : clipChipPreview);
                clipChip.setContentDescription(masked ? L.t("복사한 내용 붙여넣기", "Paste copied text") : L.t("붙여넣기: ", "Paste: ") + clipChipPreview);
            }
            clipChipSlot.setVisibility(chip ? View.VISIBLE : View.GONE);
        }
    }

    /** 한 번에 많이 지운 글 (되돌리기 칩). */
    private final DeleteUndo deleteUndo = new DeleteUndo();
    /** 지우기 키를 누르고 있어 단어를 이어서 지우는 중인지. */
    private boolean deletingRun;
    /** 지우기 키를 누르고 있어 한 글자씩 지우는 중이고, 지운 글을 커서 소식으로 따라가는 중인지. */
    private boolean deletingHeld;
    /** 손을 뗀 뒤 모아 둔 글을 놓기까지의 시간. 단어를 가장 느리게 이어서 지울 때의 간격(1초)보다 길어야 한다. */
    private static final long DELETE_RUN_RELEASE_MS = 1500;
    private final Runnable releaseDeleteRun = deleteUndo::endRun;

    private void releaseDeleteRunLater() {
        main.removeCallbacks(releaseDeleteRun);
        main.postDelayed(releaseDeleteRun, DELETE_RUN_RELEASE_MS);
    }
    private final Runnable settleDeleteUndo = () -> {
        if (deleteUndo.settle()) onAutofillChipsChanged();
    };

    /** 되돌리기 칩이 떠 있는지 (자판 화면에서, 설정에서 켰을 때). */
    private boolean deleteUndoShowing() {
        return deleteUndo.active() && panel == PANEL_KEYBOARD && prefs.deleteUndoChip();
    }

    /**
     * 글을 한 번에 지웠다: 충분히 길면 되돌리기 칩을 띄우고, 짧으면 떠 있던 칩을 거둔다.
     * 비밀번호 입력란에서는 기억하지 않는다 (가린 글자(•)가 올 수도 있어 되돌리면 비밀번호가 망가진다).
     * @param before 커서 앞(또는 선택 영역)에서 지운 글
     * @param after 커서 뒤에서 지운 글
     * @param cursor 지운 뒤의 커서 위치 (모르면 -1)
     */
    private void offerDeleteUndo(CharSequence before, CharSequence after, int cursor) {
        if (deletingHeld) return;   // 한 글자씩 이어서 지우는 중: 커서 소식을 보고 정한다
        if (before == null || after == null || passwordField || !prefs.deleteUndoChip()) {
            dismissDeleteUndo();
            return;
        }
        boolean was = deleteUndo.active();
        long now = SystemClock.uptimeMillis();
        if (deletingRun) deleteUndo.deletedInRun(before.toString(), cursor, now);
        else deleteUndo.deleted(before.toString(), after.toString(), cursor, now);
        deleteUndoOffered(was);
    }

    /** 지운 글을 새로 기억했다(또는 짧아서 버렸다). was = 그 전에 칩이 있었는지. */
    private void deleteUndoOffered(boolean was) {
        main.removeCallbacks(settleDeleteUndo);
        if (deleteUndo.active()) main.postDelayed(settleDeleteUndo, DeleteUndo.SETTLE_MS);
        if (was != deleteUndo.active()) onAutofillChipsChanged();
    }

    /**
     * 이제 입력하면 바뀔 선택 영역의 글. 되돌리기 칩을 띄울 만큼 길지 않거나 띄우지 않는 입력란이면 null.
     * 앱이 알려 준 선택 영역이 충분히 길 때만 앱에 묻는다 (평소 입력에서는 묻지 않는다).
     */
    private CharSequence selectionToReplace() {
        if (selStart < 0 || selEnd < 0 || Math.abs(selEnd - selStart) < DeleteUndo.MIN_CHARS
                || Math.abs(selEnd - selStart) > DeleteUndo.MAX_LENGTH) return null;
        if (barInput() || passwordField || !prefs.deleteUndoChip()) return null;
        InputConnection ic = getCurrentInputConnection();
        CharSequence sel = ic == null ? null : ic.getSelectedText(0);
        return sel == null || sel.length() < DeleteUndo.MIN_CHARS ? null : sel;
    }

    /** 선택한 글 위에 입력해 그 글이 inserted로 바뀌었다: 되돌리기 칩을 띄운다. 커서 앞이 그 글이 아니면(앱이 바꿨다 등) 띄우지 않는다. */
    private void offerReplaceUndo(CharSequence replaced, String inserted) {
        InputConnection ic = getCurrentInputConnection();
        if (replaced == null || ic == null) return;
        CharSequence before = ic.getTextBeforeCursor(inserted.length(), 0);
        if (before == null || !inserted.contentEquals(before)) return;
        deleteUndo.replaced(replaced.toString(), inserted, selectionStart() + inserted.length(), SystemClock.uptimeMillis());
        deleteUndoOffered(false);
    }

    /** 선택 영역을 지운 뒤 커서가 놓일 자리 (모르면 -1). */
    private int selectionStart() {
        return Math.min(selStart, selEnd);
    }

    /** 커서 앞 n글자를 지운 뒤 커서가 놓일 자리 (모르면 -1). */
    private int cursorAfterDelete(int n) {
        return Math.max(-1, selStart - n);
    }

    /** 입력·지우기·커서 이동처럼 글을 바꾸는 동작 앞에서 되돌리기 칩과 한자 후보를 거둔다. */
    private void dismissDeleteUndo() {
        closeHanja();
        deleteUndo.endRun();   // 칩이 아직 없어도, 이어서 지운 글을 모으던 것은 여기서 끊는다
        if (!deleteUndo.active()) return;
        deleteUndo.clear();
        if (main != null) main.removeCallbacks(settleDeleteUndo);
        onAutofillChipsChanged();
    }

    /** 앱이 커서 위치를 알려 왔다: 지운 자리를 떠났으면 칩을 거둔다. */
    private void deleteUndoSelection(int start, int end) {
        boolean was = deleteUndo.active();
        deleteUndo.onSelection(start, end, SystemClock.uptimeMillis());
        if (was != deleteUndo.active()) onAutofillChipsChanged();
    }

    /** 이번에 지우기 키를 누르는 동안 커서 앞 글을 이미 읽어 보았는지. 키를 누를 때마다 초기화된다. */
    private boolean heldDeleteRead;

    /**
     * 지우기 키를 누르고 있어 곧 한 글자를 지운다. 지우는 것은 앱이 하므로(지우기 키를 보낸다), 처음 한 번만 커서 앞 글을
     * 읽어 두고 그 뒤로는 앱이 알려 주는 커서 위치로 얼마나 지웠는지 안다 (글자마다 앱에 묻지 않는다).
     */
    private void followHeldDelete() {
        if (!heldDeleteRead) {
            // 자동 수정을 되돌리거나 변환 중인 읽기를 지우는 동안은 글이 바뀌므로 그 뒤에 읽는다.
            if (barInput() || cjkComposing() || correctedTo != null) return;
            heldDeleteRead = true;
            if (passwordField || !prefs.deleteUndoChip()) return;
            dismissDeleteUndo();
            readHeldDelete(getCurrentInputConnection());
        }
        if (!deleteUndo.holding()) return;
        deleteUndo.holdTick(SystemClock.uptimeMillis());
        main.removeCallbacks(settleDeleteUndo);
        main.postDelayed(settleDeleteUndo, DeleteUndo.SETTLE_MS);   // 손을 떼면 읽어 둔 글을 놓는다
    }

    private void readHeldDelete(InputConnection ic) {
        if (ic == null) return;
        if (Build.VERSION.SDK_INT >= 31) {   // 글과 위치를 한 번에 받는다
            try {
                SurroundingText st = ic.getSurroundingText(DeleteUndo.HOLD_KEEP, 0, 0);
                if (st != null && st.getOffset() >= 0) {
                    int end = Math.max(st.getSelectionStart(), st.getSelectionEnd());
                    // 커서 소식과 다른 자리를 알려 주는 입력란: 지운 만큼을 잘못 셀 수 있어 따라가지 않는다.
                    if (!deleteRepeatChecked && st.getOffset() + end != Math.max(selStart, selEnd)) return;
                    deleteUndo.startHold(st.getText().subSequence(0, end).toString(), st.getOffset() + end);
                    return;
                }
            } catch (RuntimeException ignored) {
                // 이 입력란이 지원하지 않는다
            }
        }
        // 이번에 이미 무언가 지웠으면(deleteRepeatChecked) 알려 준 위치가 옛것일 수 있어 따라가지 않는다.
        if (deleteRepeatChecked || selStart < 0 || selEnd < 0) return;
        CharSequence before = ic.getTextBeforeCursor(DeleteUndo.HOLD_KEEP, 0);
        CharSequence sel = selStart != selEnd ? ic.getSelectedText(0) : "";
        if (before == null || sel == null) return;
        deleteUndo.startHold(before.toString() + sel, Math.max(selStart, selEnd));
    }

    /** 되돌리기 칩: 지운 글을 그 자리에 다시 넣는다. 키보드가 직접 넣으므로 Ctrl+Z를 지원하지 않는 앱에서도 된다. */
    private void undoDelete() {
        String before = deleteUndo.before(), after = deleteUndo.after(), inserted = deleteUndo.inserted();
        if (before == null || !beginEdit()) return;
        InputConnection ic = getCurrentInputConnection();
        if (!inserted.isEmpty()) {   // 선택한 글 대신 들어간 글을 먼저 지운다 (조합 중이던 한글은 위에서 확정했다)
            CharSequence now = ic.getTextBeforeCursor(inserted.length(), 0);
            if (now == null || !inserted.contentEquals(now)) {
                endEdit();
                notice(L.t("입력란이 바뀌어 되돌릴 수 없습니다", "The field has changed, so it can't be undone"));
                return;
            }
        }
        ic.beginBatchEdit();
        if (!inserted.isEmpty()) ic.deleteSurroundingText(inserted.length(), 0);
        if (!before.isEmpty()) ic.commitText(before, 1);
        if (!after.isEmpty()) ic.commitText(after, 0);   // 커서는 원래 있던 자리(넣은 글 앞)에 둔다
        ic.endBatchEdit();
        endEdit();
    }

    /** 방금 복사한 내용 칩을 보여 줄 수 있는지 (자판 화면에서, 설정에서 켰을 때). */
    private boolean clipChipShowing() {
        return clipChipActive && panel == PANEL_KEYBOARD && prefs.clipboardChip();
    }

    /** 방금 복사한 텍스트로 칩을 띄운다. 민감한 정보면 내용은 기억하지 않고 가린 채 보인다. */
    private void offerClipChip(CharSequence text, boolean sensitive) {
        // 비밀번호 입력란에서 복사했으면 다른 입력란이나 앱으로 가도 가린다 (그때는 미리보기 글을 아예 기억하지 않는다).
        // 키보드가 내려가 있을 때의 복사는 다른 앱에서 한 것이라 지난 입력란을 따르지 않는다.
        boolean masked = sensitive || (passwordField && !windowHidden);
        String preview = masked ? null : clipPreview(text);
        if (!masked && preview == null) {
            dismissClipChip();   // 빈 글이나 공백만 복사했다
            return;
        }
        clipChipActive = true;
        clipChipPreview = preview;
        clipChipImageMime = null;
        clipChipTextLength = text.length();
        main.removeCallbacks(expireClipChip);
        main.postDelayed(expireClipChip, CLIP_CHIP_MS);
        refreshToolbarVisibility();
        applyTopSlotVisibility();   // 도구 막대를 꺼 두었으면 칩이 뜰 줄을 다시 연다
    }

    /** 방금 복사한 이미지로 칩을 띄운다. 칩에는 내용 대신 '이미지'라고 보인다. */
    private void offerClipImageChip(String mime) {
        clipChipActive = true;
        clipChipPreview = null;
        clipChipImageMime = mime;
        clipChipTextLength = -1;
        main.removeCallbacks(expireClipChip);
        main.postDelayed(expireClipChip, CLIP_CHIP_MS);
        refreshToolbarVisibility();
        applyTopSlotVisibility();   // 도구 막대를 꺼 두었으면 칩이 뜰 줄을 다시 연다
    }

    /** 칩에 보일 한 줄: 앞부분만 잘라 줄바꿈·연속 공백을 한 칸으로 줄인다. 보일 글자가 없으면 null. */
    private static String clipPreview(CharSequence text) {
        if (text == null) return null;
        CharSequence head = text.length() > 200 ? text.subSequence(0, 200) : text;
        String s = head.toString().replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) return null;
        return s.length() > 60 ? s.substring(0, Character.isHighSurrogate(s.charAt(59)) ? 59 : 60) : s;
    }

    /** 칩을 거둔다 (붙여 넣었거나, 시간이 지났거나, 클립보드가 비었다). */
    private void dismissClipChip() {
        if (main != null) main.removeCallbacks(expireClipChip);
        if (!clipChipActive) return;
        clipChipActive = false;
        clipChipPreview = null;
        clipChipImageMime = null;
        clipChipTextLength = -1;
        refreshToolbarVisibility();
        applyTopSlotVisibility();   // 도구 막대를 꺼 두었으면 칩과 함께 그 줄도 거둔다
    }

    /**
     * 칩을 눌렀다: 지금 클립보드의 텍스트를 커서 자리에 붙여 넣는다 (칩에 보인 미리보기가 아니라 원래 내용 전체).
     * 이미지면 그 이미지를 붙여 넣는다.
     */
    private void pasteClipChip() {
        CharSequence text = null;
        Uri imageUri = null;
        String mime = null;
        try {
            ClipData clip = clipSwap != null ? clipSwap.userClip() : null;
            if (clip != null && clip.getItemCount() > 0) {
                ClipData.Item first = clip.getItemAt(0);
                mime = first.getUri() != null ? imageMime(clip.getDescription(), first.getUri()) : null;
                if (mime != null) imageUri = first.getUri();
                else text = first.getText();
            }
        } catch (RuntimeException ignored) {
            // 클립보드를 읽지 못했다
        }
        dismissClipChip();
        if (imageUri != null) {
            pasteClipboardImage(imageUri, mime);
            return;
        }
        if (text == null || text.length() == 0) return;
        correctedTo = null;
        lastWasSpace = false;
        pasteText(text.toString());
    }

    /**
     * 시스템 클립보드의 이미지를 붙여 넣는다. 입력란이 이미지를 받으면 앱 전용 저장소에 복사해(이미 기록에 있으면 그것을 써서)
     * 키보드가 내보내는 주소로 넣는다. 받지 않으면 앱의 붙여넣기 기능에 맡긴다 (클립보드에 이미 그 이미지가 있다).
     */
    private void pasteClipboardImage(Uri uri, String mime) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (!acceptsContent(getCurrentInputEditorInfo(), mime)) {
            if (!pasteFromMenu(ic, uri)) notice(L.t("여기에는 이미지를 붙여넣을 수 없습니다", "Can't paste images here"));
            return;
        }
        final String own = ClipImageProvider.idOf(this, uri);
        final long now = System.currentTimeMillis();
        runIo(() -> {
            String id = own != null ? own
                    : ClipImages.save(getContentResolver(), uri, clipHistory.imageDir(), getCacheDir());
            ClipboardHistory.Item item = id == null ? null : ClipboardHistory.Item.image(id, mime, now);
            main.post(() -> {
                if (item != null) {
                    pasteImage(item);
                } else {
                    notice(L.t("이미지를 붙여 넣지 못했습니다", "Couldn't paste image"));
                }
            });
        });
    }

    private void applyTopSlotVisibility() {
        if (panel == PANEL_KEYBOARD && topSlot != null) topSlot.setVisibility(toolbarGone() ? View.GONE : View.VISIBLE);
        if (keyboard != null) updatePanelSizes();
    }

    /**
     * 추천 단어를 눌렀을 때: 입력 중이던 단어를 추천 단어로 바꾸고 띄어쓴다.
     * 추천 목록은 조금 늦게 바뀌므로, 지울 단어는 누른 순간 앱에서 직접 읽어 정한다.
     */
    private void applySuggestion(int index) {
        if (index >= suggestions.length) return;
        dismissDeleteUndo();
        String replacement = suggestions[index];
        if (predictionShown) {
            applyPrediction(replacement);
            return;
        }
        correctedTo = null;
        commitComposing();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence before = ic.getTextBeforeCursor(TextMirror.KEEP, 0);
        mirror.fill(before, TextMirror.KEEP);
        String head = before == null ? "" : WordSuggester.currentWord(before, korean);
        if (head.isEmpty()) {
            // 그사이 단어가 끝났거나 커서가 옮겨졌다. 엉뚱한 글자를 지우지 않도록 넣지 않는다.
            clearSuggestions();
            scheduleSuggest();
            return;
        }
        // 단어 중간의 커서로 단어 전체를 추천했으면 커서 뒤의 나머지도 지운다. 그사이 그 글자가 바뀌었으면 커서 앞만 바꾼다.
        String tail = "";
        boolean spaceFollows = false;
        if (!suggestTail.isEmpty()) {
            CharSequence after = ic.getTextAfterCursor(suggestTail.length() + 1, 0);
            if (after != null && WordSuggester.wordAfterCursor(after, korean).equals(suggestTail)) {
                tail = suggestTail;
                spaceFollows = after.length() > tail.length() && Character.isWhitespace(after.charAt(tail.length()));
            }
        }
        String word = head + tail;
        boolean fromGlide = glideWord != null && tail.isEmpty() && head.equals(glideWord);
        // 설정의 '추천 단어 뒤에 공백 포함'을 따른다 (한글·영어 모두). 단축어의 문장은 늘 공백 없이 넣는다.
        // 글 중간의 단어를 바꿀 때 바로 뒤에 이미 공백이 있으면 하나 더 넣지 않는다.
        boolean withSpace = prefs.suggestSpace() && !shortcutShown && !spaceFollows;
        String inserted = withSpace ? replacement + " " : replacement;
        ic.beginBatchEdit();
        ic.deleteSurroundingText(head.length(), tail.length());
        ic.commitText(inserted, 1);
        ic.endBatchEdit();
        mirror.replaceTail(head.length(), inserted);
        if (keyboard != null) {
            // 친 글자를 이웃 키 하나만 다른 단어로 고른 것이면 그 터치를 배운다 (단어 중간을 바꾼 것은 기록과 맞지 않는다).
            if (tail.isEmpty() && !fromGlide && !shortcutShown) keyboard.touchCorrected(word, replacement);
            else keyboard.touchReset();
        }
        // 단축어의 문장은 학습하지 않는다
        if (!shortcutShown) {
            if (korean && cfgLearn && learnAllowed && !replacement.equals(word) && !fromGlide) {
                runIo(() -> suggester.notePick(word, replacement));   // 같은 오타에서 여러 번 고르면 그 단어로 자동 수정한다
            }
            learnWord(replacement, korean ? WordSuggester.previousWord(before) : null, false);
        }
        lastWasSpace = withSpace;
        if (withSpace) lastSpaceTime = SystemClock.uptimeMillis();
        composer.reset();
        hadComposing = false;
        String[] glideKept = fromGlide && !withSpace ? glideCandidates : null;
        clearGlide();
        clearSuggestions();
        if (glideKept != null) {
            // 그어 넣은 단어를 다른 후보로 바꿨다: 띄어 쓰지 않았으면 바꾼 단어를 그어 넣은 단어처럼 이어 간다
            glideWord = replacement;
            glideCandidates = glideKept;
            glideSpacePending = cfgGlideSpace;
        }
        updateAutoCap();
    }

    /** 예측한 다음 단어를 눌렀을 때: 지울 글자 없이 커서 자리에 넣고 (설정에 따라) 띄어쓴다. */
    private void applyPrediction(String replacement) {
        correctedTo = null;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence before = ic.getTextBeforeCursor(TextMirror.KEEP, 0);
        mirror.fill(before, TextMirror.KEEP);
        String prev = WordSuggester.previousWord(before);
        if (!composer.isEmpty() || prev == null || !WordSuggester.currentWord(before, true).isEmpty()) {
            // 그사이 글자를 쳤거나 커서가 옮겨졌다. 엉뚱한 자리에 넣지 않는다.
            clearSuggestions();
            scheduleSuggest();
            return;
        }
        boolean withSpace = prefs.suggestSpace();
        String inserted = withSpace ? replacement + " " : replacement;
        ic.commitText(inserted, 1);
        mirror.commit(inserted);
        learnWord(replacement, prev, false);
        lastWasSpace = withSpace;
        if (withSpace) lastSpaceTime = SystemClock.uptimeMillis();
        clearSuggestions();
        updateAutoCap();
    }

    /**
     * 추천을 길게 누르면: 학습한 단어면 학습한 단어에서 지운다. 기본 사전 단어는 내 입력 기록만 지운다.
     * 지운 단어는 다시 학습하지 않는다 (설정의 '학습하지 않는 단어 보기'에서 되돌린다).
     */
    private boolean forgetSuggestion(int index) {
        if (index >= suggestions.length || !cfgLearn || shortcutShown) return false;
        final String word = suggestions[index];
        final boolean lang = korean;
        if (!userWords.isKnownIfLoaded(word, lang)) {
            if (lang && usageHistory.countIfLoaded(word) > 0) {
                // 기본 사전 단어지만 내가 써서 앞으로 나온 단어: 내 입력 기록만 지워 원래 순서로 돌린다.
                feedback.onKey(null);
                Runnable forget = () -> runIo(() -> {
                    usageHistory.remove(word);
                    userWords.block(word, lang);
                    main.post(() -> {
                        notice(L.t("'" + word + "' 기록을 지웠습니다 (다시 학습 안 함)", "Cleared '" + word + "' (won't relearn)"));
                        updateSuggestions();
                    });
                });
                if (!prefs.confirmLearnedDelete()
                        || !confirmOnBar(L.t("'" + word + "'의 입력 기록을 지울까요?", "Delete the typing history of '" + word + "'?"), L.t("지우기", "Delete"), TextUtils.TruncateAt.MIDDLE, forget)) {
                    forget.run();
                }
                return true;
            }
            notice(L.t("기본 사전 단어는 지울 수 없습니다", "Built-in words can't be deleted"));
            return true;
        }
        feedback.onKey(null);
        Runnable delete = () -> runIo(() -> {
            userWords.forget(word, lang);
            if (lang) usageHistory.remove(word);
            main.post(() -> {
                notice(L.t("'" + word + "'" + WordSuggester.objectParticle(word) + " 지웠습니다 (다시 학습 안 함)", "Deleted '" + word + "' (won't relearn)"));
                updateSuggestions();
            });
        });
        if (prefs.confirmLearnedDelete()) confirmForget(word, delete);
        else delete.run();
        return true;
    }

    /**
     * 도구 막대 자리 위에 덮어 보여 주는 확인 줄 (학습한 단어 삭제, 음성 입력 안내 등).
     * 따로 창(대화상자)을 띄우지 않는다. 키보드 창에 붙인 대화상자는 뜨는 순간 포커스가 옮겨 가면서
     * 시스템이 키보드를 닫아 버리는 일이 있었다.
     */
    private LinearLayout forgetBar;
    private TextView forgetText, forgetOk;
    private Runnable forgetAction;

    private void confirmForget(String word, Runnable delete) {
        confirmOnBar(L.t("'" + word + "'" + WordSuggester.objectParticle(word) + " 지울까요?", "Delete '" + word + "'?"), L.t("지우기", "Delete"),
                TextUtils.TruncateAt.MIDDLE, delete);
    }

    /** 확인 줄을 띄운다. okLabel을 누르면 action을 실행한다. 도구 막대 자리가 보이지 않으면 false. */
    private boolean confirmOnBar(String message, String okLabel, TextUtils.TruncateAt ellipsize, Runnable action) {
        if (topSlot == null || !topSlot.isShown()) return false;
        if (forgetBar == null) {
            forgetBar = new LinearLayout(this);
            forgetBar.setGravity(Gravity.CENTER_VERTICAL);
            forgetBar.setBackgroundColor(theme.background);
            forgetBar.setClickable(true);   // 아래의 도구 막대·추천이 눌리지 않게
            forgetBar.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 4), 0);
            forgetText = new TextView(this);
            forgetText.setTextColor(theme.text);
            forgetText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            forgetText.setSingleLine(true);
            forgetBar.addView(forgetText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            forgetBar.addView(forgetButton(L.t("취소", "Cancel"), theme.text, theme.functionKey, v -> dismissForgetDialog()));
            forgetOk = forgetButton("", theme.onAccentChip(theme.onAccent), theme.accent, v -> {
                Runnable a = forgetAction;
                dismissForgetDialog();
                if (a != null) a.run();
            });
            forgetBar.addView(forgetOk);
            topSlot.addView(forgetBar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        forgetAction = action;
        forgetText.setEllipsize(ellipsize);
        forgetText.setText(message);
        forgetOk.setText(okLabel);
        forgetBar.setVisibility(View.VISIBLE);
        forgetBar.bringToFront();
        return true;
    }

    /** 확인 줄의 칩 버튼. 취소는 기능키 색, 확인은 강조 색 바탕이다. */
    private TextView forgetButton(String label, int color, int fill, View.OnClickListener l) {
        TextView b = Ui.chipButton(this, label, color, fill, toolbarHeightPx());
        Neu.apply(b, theme, fill, Ui.chipRadius(this));
        if (fill != theme.accent) Ui.metroBare(b, theme.keyPressed);   // Metro: 취소는 바탕 없이 글자만 (확인은 강조색 그대로)
        b.setOnClickListener(l);
        return b;
    }

    /** 확인 줄을 닫는다 (키보드가 내려가거나 다시 만들어질 때도 부른다). */
    private void dismissForgetDialog() {
        forgetAction = null;
        if (forgetBar != null) forgetBar.setVisibility(View.GONE);
    }

    /**
     * 커서 앞에 방금 끝낸 단어를 사용자 사전에 기록한다.
     * before: 이미 앱에서 읽어 둔 커서 앞 글자 (없으면 null; 따라 적은 글자를 쓰고, 그것도 없으면 앱에 묻는다).
     */
    private void learnCurrentWord(CharSequence before) {
        if (!learningOn()) return;
        String word, prev;
        if (before != null) {
            word = WordSuggester.currentWord(before, korean);
            prev = korean ? WordSuggester.previousWord(before) : null;
        } else {
            InputConnection ic = getCurrentInputConnection();
            if (ic == null) return;
            word = wordBeforeCursor(ic);
            prev = korean && !word.isEmpty() ? prevWordBeforeCursor(ic) : null;
        }
        word = korean ? WordSuggester.learnablePart(word)   // '알겠어ㅋㅋ' → 알겠어
                : WordSuggester.stripTrailingApostrophe(word);   // 'hello' → hello
        if (word.isEmpty()) return;
        // 자동 수정을 되돌려 이번에 그냥 두는 단어는 되돌릴 때만 센다 (두 번 되돌려야 학습되도록).
        syncIgnoredWithUserWords();
        if (cfgAutoCorrect && correctionIgnored.contains(word)) return;
        learnWord(word, prev, false);
    }

    /** 커서 앞 글자 text의 마지막 단어를 학습한다 (입력란이 비워지기 직전에 따라 적어 둔 글자). */
    private void learnFromText(String text) {
        if (!learningOn()) return;
        String word = WordSuggester.currentWord(text, korean);
        word = korean ? WordSuggester.learnablePart(word) : WordSuggester.stripTrailingApostrophe(word);
        if (word.isEmpty()) return;
        syncIgnoredWithUserWords();
        if (cfgAutoCorrect && correctionIgnored.contains(word)) return;
        learnWord(word, korean ? WordSuggester.previousWord(text) : null, false);
    }

    /** 단어 기록은 파일을 읽고 쓸 수 있어 백그라운드에서 한다. */
    /** 지금 입력란에서 단어를 학습해도 되는지 (IME_FLAG_NO_PERSONALIZED_LEARNING이 없을 때). */
    private boolean learnAllowed = true;

    /** prev = 바로 앞 단어 (한글만 쓴다, 없으면 null). */
    private void learnWord(String word, String prev, boolean strong) {
        // 이 앞 단어 다음에 예측을 보였는데 다른 말을 쳤으면 그 예측을 덜 보인다 (예측을 골랐거나 직접 쳐도 맞았으면 그대로)
        String[] shown = prev != null && prev.equals(predictedAfter) ? predictedWords : null;
        predictedAfter = null;
        predictedWords = null;
        if (!cfgLearn || !suggestAllowed || !learnAllowed || cjkLang != null) return;
        final boolean lang = korean;
        runIo(() -> {
            if (lang && shown != null) suggester.noteIgnoredPrediction(prev, shown, word);
            suggester.learn(word, prev, lang, strong);
            suggester.saveIfNeeded();
        });
    }

    /**
     * 설정에서 학습한 단어를 지웠으면(하나든 모두든), 이번에 되돌려서 그냥 두던 단어 목록도 비운다.
     * 그러지 않으면 지운 단어를 키보드를 내렸다 올릴 때까지 계속 고치지 않는다.
     */
    private void syncIgnoredWithUserWords() {
        int v = userWords.editVersion();
        if (v != ignoredEditVersion) {
            ignoredEditVersion = v;
            correctionIgnored.clear();
        }
    }

    /** 단어를 끝내며 자동 수정하는 문장 부호 (스페이스와 함께). */
    private static final String CORRECT_PUNCT = ".,?!~…;:";

    /**
     * 스페이스나 문장 부호(suffix)를 눌렀을 때 입력한 단어를 고칠 수 있으면 고치고 suffix를 넣는다. 고쳤으면 true.
     * before = 앱에서 읽은 커서 앞 글자.
     */
    private boolean tryAutoCorrect(InputConnection ic, CharSequence before, String suffix) {
        if (before == null) return false;
        String word = WordSuggester.currentWord(before, korean);
        // 읽은 글자 전체가 한 단어면 더 긴 글자 덩어리의 뒷부분일 수 있어 고치지 않는다.
        syncIgnoredWithUserWords();
        if (word.isEmpty() || word.length() == before.length() && before.length() == 32
                || correctionIgnored.contains(word) || endsWithApostrophe(word) || word.equals(glideWord)) {
            return false;
        }
        if (cfgLearn && !userWords.isLoaded()) {
            // 학습한 단어를 아직(또는 설정에서 고친 뒤 다시) 읽지 않았다. 내 단어를 잘못 고치지 않도록 이번에는 두고, 읽어 둔다.
            warmSuggester();
            return false;
        }
        if (!suggester.isSettled(korean)) {
            // 사전을 아직 읽지 않았다 (단어 추천을 끄고 자동 수정만 쓰면 추천이 대신 읽어 주지 않는다). 이번에는 두고 읽어 둔다.
            warmSuggester();
            return false;
        }
        String prev = korean ? WordSuggester.previousWord(before) : null;
        String fixed = suggester.autoCorrect(word, prev, korean, fieldKind);
        if (fixed == null) return false;
        learnWord(fixed, prev, false);   // 고친 단어도 내가 쓴 말로 센다 (되돌리면 입력한 그대로를 다시 센다)
        replaceBeforeCursor(ic, word, fixed + suffix);
        mirror.replaceTail(word.length(), fixed + suffix);
        correctedFrom = word;
        correctedTo = fixed;
        correctedSuffix = suffix;
        if (keyboard != null) keyboard.touchCorrected(word, fixed);
        lastWasSpace = false;
        clearSuggestions();
        updateAutoCap();
        return true;
    }

    /**
     * 커서 바로 앞의 글자 expected를 replacement로 바꾼다 (자동 수정과 그 되돌리기). Android 14부터는 입력란에 한 번의
     * 바꾸기(replaceText)로 맡겨, 앱의 실행 취소 기록과 화면에 지우기·넣기 두 번이 아니라 한 번의 편집으로 남게 한다.
     * 그 자리를 입력란에 다시 물어 커서 바로 앞이 정말 expected이고 위치를 알 때만 쓰며, 아니면 예전처럼 지우고 넣는다.
     */
    private void replaceBeforeCursor(InputConnection ic, String expected, String replacement) {
        int n = expected.length();
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                SurroundingText st = ic.getSurroundingText(n, 0, 0);
                if (st != null && st.getOffset() >= 0 && st.getSelectionStart() == st.getSelectionEnd()) {
                    CharSequence t = st.getText();
                    int cursor = st.getSelectionStart();
                    if (cursor == t.length() && cursor >= n
                            && TextUtils.equals(t.subSequence(cursor - n, cursor), expected)) {
                        int end = st.getOffset() + cursor;
                        if (ic.replaceText(end - n, end, replacement, 1, null)) return;
                    }
                }
            } catch (RuntimeException ignored) {
                // 이 입력란이 지원하지 않는다: 아래의 예전 방식으로 바꾼다
            }
        }
        ic.beginBatchEdit();
        ic.deleteSurroundingText(n, 0);
        ic.commitText(replacement, 1);
        ic.endBatchEdit();
    }

    /**
     * 자동 수정 직후 지우기 키를 누르면 (함께 넣은 스페이스·문장 부호를 지우고) 입력한 그대로 되돌리고, 같은 단어는 이번에
     * 다시 고치지 않는다. 추천란에서 여러 번 골라 고치게 된 단어였으면 그 기억도 지운다.
     */
    private boolean undoAutoCorrect() {
        if (correctedTo == null) return false;
        String from = correctedFrom, to = correctedTo + correctedSuffix;
        correctedTo = null;
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        CharSequence before = ic.getTextBeforeCursor(to.length(), 0);
        if (before == null || !before.toString().equals(to)) return false;
        replaceBeforeCursor(ic, to, from);
        mirror.replaceTail(to.length(), from);
        if (keyboard != null) keyboard.touchCorrectionUndone();
        syncIgnoredWithUserWords();
        correctionIgnored.add(from);
        if (korean) runIo(() -> suggester.forgetPick(from));
        learnWord(from, null, false);   // 되돌릴 때마다 한 번씩 센다. 두 번 되돌리면 학습되어 더는 고치지 않는다.
        scheduleSuggest();
        return true;
    }

    /**
     * 입력란의 글자나 커서를 직접 바꾸는 동작 앞에서: 조합 중인 글자를 먼저 확정하고(그래야 앱이 한 번의 입력으로 알고
     * 되돌리거나 옮긴다) 자동 수정 되돌리기 같은 상태를 정리한다. 입력 연결이 없으면 false.
     */
    private boolean beginEdit() {
        if (getCurrentInputConnection() == null) return false;
        dismissDeleteUndo();
        commitComposing();
        typingWord = false;   // 커서 이동·붙여넣기 등은 입력이 아니다: 단축어를 찾지 않는다
        correctedTo = null;
        if (keyboard != null) keyboard.touchReset();
        lastWasSpace = false;
        return true;
    }

    /** 글자나 커서가 바뀐 뒤: 따라 적어 둔 것은 버리고 추천을 새로 찾는다. */
    private void endEdit() {
        mirror.forget();
        clearSuggestions();
        scheduleSuggest();
    }

    /**
     * 실제 키보드처럼 Ctrl(+Shift)을 누른 채 키를 보낸다 (Ctrl 누름 → Shift 누름 → 키 누름·뗌 → 뗌).
     * 지원하는 건 앱의 입력란이라, 지원하지 않는 앱에서는 아무 일도 일어나지 않는다.
     */
    private void sendCtrlKey(int keyCode, boolean shift) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long t = SystemClock.uptimeMillis();
        int ctrl = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        int meta = shift ? ctrl | KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON : ctrl;
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, 0, ctrl));
        if (shift) ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0, meta));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0, meta));
        if (shift) ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0, ctrl));
        ic.sendKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CTRL_LEFT, 0, 0));
    }

    /** 입력란에 Ctrl+Z를 보낸다. */
    private void undo() {
        if (!beginEdit()) return;
        sendCtrlKey(KeyEvent.KEYCODE_Z, false);
        endEdit();
    }

    /** 입력란에 Ctrl+Shift+Z를 보낸다 (되돌린 것을 다시 실행). */
    private void redo() {
        if (!beginEdit()) return;
        sendCtrlKey(KeyEvent.KEYCODE_Z, true);
        endEdit();
    }

    private void moveCursorToLineEdge(boolean end) {
        moveToLineEdge(end, false);
    }

    /**
     * 커서를(extend면 선택 영역의 움직이는 끝을) 화면에 보이는 줄의 맨 앞·맨 뒤로 보낸다 (Home·End 키).
     *
     * <p>자동 줄바꿈된 줄의 경계에서는 '이 줄의 맨 뒤'와 '다음 줄의 맨 앞'이 글 안에서 같은 자리다. 띄어쓰기 없이 단어
     * 가운데에서 줄이 넘어가면(한글에서 흔하다) 일부 입력란(Compose 입력란 등)은 End 키로 커서를 바로 그 자리에 두고,
     * 그 뒤로는 커서가 다음 줄 맨 앞에 있다고 보아 Home 키를 받아도 움직이지 않는다. 키보드는 앱의 줄 배치를 알 수 없으므로,
     * 줄 맨 뒤로 보낸 자리에서 Home 키가 커서를 옮기지 못했으면(그 자리가 줄바꿈 바로 뒤가 아닐 때) 한 글자 왼쪽으로 옮겨
     * 그 줄 안으로 들어간 뒤 Home 키를 다시 보낸다.
     */
    private void moveToLineEdge(boolean end, boolean extend) {
        main.removeCallbacks(rememberLineEnd);
        main.removeCallbacks(retryLineStart);
        lineEdgeExtend = extend;
        if (end) {
            sendLineKey(KeyEvent.KEYCODE_MOVE_END, extend);
            main.postDelayed(rememberLineEnd, LINE_EDGE_SETTLE_MS);
        } else {
            lineStartFrom = focusPos();
            sendLineKey(KeyEvent.KEYCODE_MOVE_HOME, extend);
            if (lineStartFrom >= 0 && lineStartFrom == lineEndAt) main.postDelayed(retryLineStart, LINE_EDGE_SETTLE_MS);
        }
    }

    /** 줄 끝 키를 보낸 뒤 입력란이 커서 자리를 알려 올 때까지 기다리는 시간 (ms, ARROW_SETTLE_MS보다 조금 길게). */
    private static final long LINE_EDGE_SETTLE_MS = 150;
    /** 줄 맨 뒤로 보낸 뒤 커서(움직이는 끝)가 멈춘 자리 (모르면 -1)와, 줄 맨 앞으로 보내기 직전의 자리. */
    private int lineEndAt = -1, lineStartFrom = -1;
    private boolean lineEdgeExtend;

    private final Runnable rememberLineEnd = () -> lineEndAt = liveFocus(getCurrentInputConnection());

    private final Runnable retryLineStart = () -> {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        // 느린 앱은 커서가 움직였다는 소식(onUpdateSelection)이 늦게 온다: 그것만 믿고 다시 보내면 이미 줄 맨 앞에 간 커서를
        // 윗줄로 옮겨 버리므로, 알 수 있으면 지금 커서 자리를 앱에 직접 묻는다.
        int f = liveFocus(ic);
        if (f <= 0 || f != lineStartFrom || f != lineEndAt) return;   // Home 키로 움직였거나 그사이 커서가 바뀌었다
        lineEndAt = -1;
        if (charBeforeFocus(ic, f) != 1) return;   // 줄바꿈 바로 뒤(진짜 줄 맨 앞)거나 글을 읽을 수 없다
        sendLineKey(KeyEvent.KEYCODE_DPAD_LEFT, lineEdgeExtend);
        sendLineKey(KeyEvent.KEYCODE_MOVE_HOME, lineEdgeExtend);
        mirror.forget();
    };

    private void sendLineKey(int keyCode, boolean extend) {
        if (extend) {
            extendSelection(keyCode, keyCode == KeyEvent.KEYCODE_MOVE_HOME || keyCode == KeyEvent.KEYCODE_DPAD_LEFT, false);
        } else {
            sendDownUpKeyEvents(keyCode);
        }
    }

    /** 커서 자리 (선택 영역이 있으면 움직이는 끝). 모르면 -1. */
    private int focusPos() {
        return focusOf(selStart, selEnd);
    }

    private int focusOf(int start, int end) {
        if (start < 0 || end < 0) return -1;
        if (start == end) return end;
        return selectAnchor == end ? start : end;
    }

    /**
     * 앱에 지금의 커서 자리(움직이는 끝)를 직접 묻는다 (Android 12부터). 앞서 보낸 키를 앱이 처리한 뒤의 자리가 온다
     * (입력 연결의 요청은 보낸 순서대로 처리된다). 물을 수 없으면 입력란이 알려 준 자리를 쓴다.
     */
    private int liveFocus(InputConnection ic) {
        if (ic != null && Build.VERSION.SDK_INT >= 31) {
            try {
                SurroundingText st = ic.getSurroundingText(0, 0, 0);
                if (st != null && st.getOffset() >= 0) {
                    return focusOf(st.getOffset() + st.getSelectionStart(), st.getOffset() + st.getSelectionEnd());
                }
            } catch (RuntimeException ignored) {
                // 이 입력란이 지원하지 않는다
            }
        }
        return focusPos();
    }

    /** 커서(움직이는 끝) 바로 앞 글자가 줄바꿈이면 0, 다른 글자면 1, 읽을 수 없으면 -1. */
    private int charBeforeFocus(InputConnection ic, int focus) {
        CharSequence t = focus == Math.min(selStart, selEnd) ? ic.getTextBeforeCursor(1, 0) : ic.getSelectedText(0);
        if (t == null || t.length() == 0) return -1;
        return t.charAt(t.length() - 1) == '\n' ? 0 : 1;
    }

    /** 이모지 버튼을 아래로 밀었을 때: 마지막으로 쓴 이모지를 입력한다. */
    private void insertLastEmoji() {
        List<String> recent = EmojiRepository.parseRecent(prefs.recentEmoji());
        if (recent.isEmpty()) {
            notice(L.t("최근 이모지 없음", "No recent emoji"));
            return;
        }
        onEmoji(recent.get(0));
    }

    /** 이모지 창에서 맨 앞에 고정한 이모지(가장 먼저 고정한 것)를 입력한다. */
    private void insertFirstPinnedEmoji() {
        List<String> pinned = EmojiRepository.parseRecent(prefs.pinnedEmoji());
        if (pinned.isEmpty()) {
            notice(L.t("고정한 이모지 없음", "No pinned emoji"));
            return;
        }
        onEmoji(pinned.get(0));
    }

    /** 클립보드 창 맨 위에 보이는 고정 항목을 입력한다. */
    private void pasteFirstPinnedClip() {
        runIo(() -> {
            ClipboardHistory.Item pinned = clipHistory.firstPinned(System.currentTimeMillis());
            main.post(() -> {
                if (pinned != null && pinned.isImage()) pasteImage(pinned);
                else pasteClipOrNotify(pinned == null ? null : pinned.text, L.t("고정한 클립보드 항목 없음", "No pinned clips"));
            });
        });
    }

    private void pasteClipOrNotify(String text, String emptyMessage) {
        if (text == null || text.isEmpty()) {
            notice(emptyMessage);
            return;
        }
        pasteText(text);
    }

    /** 도구 막대를 밀었을 때 정해 둔 기능을 실행한다 (기본: 왼쪽 = 줄의 맨 앞, 오른쪽 = 줄의 맨 끝, 위아래 = 한 줄 위·아래). */
    private void onToolbarSwipe(int dir) {
        if (panel != PANEL_KEYBOARD) return;
        String action = toolbarAction(dir);
        if (SwipeAction.NONE.equals(action)) return;
        feedback.onToolbar();
        onKeyFunction(null, action);
    }

    private void showImePicker() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    /** 이모지 검색 중에 실제 입력란을 건드리지 않고 해도 되는 기능. */
    private static final List<String> SEARCH_SAFE = java.util.Arrays.asList(SwipeAction.NONE, SwipeAction.IME_PICKER,
            SwipeAction.LANGUAGE, SwipeAction.HIDE_KEYBOARD, SwipeAction.SETTINGS, SwipeAction.DELETE_WORD,
            SwipeAction.DELETE_LINE_START, SwipeAction.SPACE, SwipeAction.BACKSPACE,
            SwipeAction.EMOJI_OPEN, SwipeAction.CLIPBOARD_OPEN, SwipeAction.TEXT_EDIT_OPEN, SwipeAction.TRANSLATE_OPEN,
            SwipeAction.IMAGE_SEARCH_OPEN, SwipeAction.ONE_HAND_LEFT, SwipeAction.ONE_HAND_RIGHT, SwipeAction.FLOAT_KEYBOARD);

    /** 추천 단어 줄이 떠 있는지 (자판을 위로 밀어 추천 단어를 입력할 수 있을 때). */
    @Override
    public boolean suggestionsShown() {
        return panel == PANEL_KEYBOARD && suggestBar != null && suggestBar.getVisibility() == View.VISIBLE
                && suggestions.length > 0;
    }

    @Override
    public void onPickSuggestion(int slot) {
        if (!suggestionsShown()) return;
        // 단축어의 문장은 첫 칸 하나가 추천란을 채우므로 어느 자리에서 밀어도 그 문장을 입력한다.
        int index = shortcutShown ? 0 : slot;
        if (index >= suggestions.length) return;
        // KeyboardView가 밀기 진동(onGesture)을 이미 울렸고, 추천 단어를 넣을 때 한 번 더 울린다 (예전처럼 두 번).
        feedback.onGesture();
        applySuggestion(index);
    }

    /** 키를 밀거나 길게 눌러 정해 둔 기능(SwipeAction ID)을 실행한다. */
    @Override
    public void onKeyFunction(Key key, String actionId) {
        if (actionId == null) return;
        if (barInput() && !SEARCH_SAFE.contains(actionId)) return;
        if (!prefs.actionAvailable(actionId)) return;   // 인터넷 기능을 끈 뒤에 남은 설정
        switch (actionId) {
            case SwipeAction.HANJA:
                toggleHanja();
                break;
            case SwipeAction.TRANSLATE_OPEN:
                toggleTranslate();
                break;
            case SwipeAction.IMAGE_SEARCH_OPEN:
                toggleImageSearch();
                break;
            case SwipeAction.CLIPBOARD_OPEN:
                showPanel(PANEL_CLIPBOARD);
                break;
            case SwipeAction.CLIPBOARD_PINNED:
                pasteFirstPinnedClip();
                break;
            case SwipeAction.EMOJI_OPEN:
                showPanel(PANEL_EMOJI);
                break;
            case SwipeAction.TEXT_EDIT_OPEN:
                toggleTextEdit();
                break;
            case SwipeAction.EMOJI_LATEST:
                insertLastEmoji();
                break;
            case SwipeAction.EMOJI_PINNED:
                insertFirstPinnedEmoji();
                break;
            case SwipeAction.IME_PICKER:
                showImePicker();
                break;
            case SwipeAction.LANGUAGE:
                toggleLanguage();
                lettersAfterSymbolLanguageKey();
                break;
            case SwipeAction.SYMBOLS:
                toggleSymbols();
                break;
            case SwipeAction.NUMBER_PAD:
                if (panel != PANEL_KEYBOARD) showPanel(PANEL_KEYBOARD);
                if (numberPadOpen()) { setLayoutKind(lettersKind()); updateAutoCap(); }
                else openNumberPad();
                break;
            case SwipeAction.ENTER:
                handleEnter();
                break;
            case SwipeAction.SPACE:
                handleSpace();
                break;
            case SwipeAction.LINE_START:
            case SwipeAction.LINE_END:
                if (beginEdit()) {
                    moveCursorToLineEdge(SwipeAction.LINE_END.equals(actionId));
                    endEdit();
                }
                break;
            case SwipeAction.TEXT_START:
            case SwipeAction.TEXT_END:
                if (beginEdit()) {
                    sendCtrlKey(SwipeAction.TEXT_END.equals(actionId)
                            ? KeyEvent.KEYCODE_MOVE_END : KeyEvent.KEYCODE_MOVE_HOME, false);
                    endEdit();
                }
                break;
            case SwipeAction.CURSOR_LEFT:
                forgetCursorEdges();   // 한 번씩 옮기는 동작: 그사이 커서가 어디로 갔는지 모르므로 새로 센다
                moveCursor(-1);
                break;
            case SwipeAction.CURSOR_RIGHT:
                forgetCursorEdges();
                moveCursor(1);
                break;
            case SwipeAction.CURSOR_UP:
                forgetCursorEdges();
                moveCursorVertical(-1);   // 여러 줄 입력란에서만 움직인다
                break;
            case SwipeAction.CURSOR_DOWN:
                forgetCursorEdges();
                moveCursorVertical(1);
                break;
            case SwipeAction.WORD_LEFT:
            case SwipeAction.WORD_RIGHT:
                if (beginEdit()) {
                    moveCursorByWord(SwipeAction.WORD_RIGHT.equals(actionId));
                    endEdit();
                }
                break;
            case SwipeAction.BACKSPACE:
            case SwipeAction.DELETE_REPEAT:   // 길게 누르기 전용 (밀기 등 한 번 실행하는 곳에서는 한 글자 지우기)
                handleDelete();
                break;
            case SwipeAction.CAPS_LOCK:
                if (layoutKind == KeyboardLayout.ENGLISH) setShift(2);
                break;
            case SwipeAction.DELETE_WORD:
            case SwipeAction.DELETE_WORD_REPEAT:   // 길게 누르기 전용 (한 번 실행하는 곳에서는 단어 하나)
                onDeleteWord();
                break;
            case SwipeAction.DELETE_LINE_START:
                onDeleteToLineStart();
                break;
            case SwipeAction.DELETE_LINE:
                if (beginEdit()) {
                    deleteLine();
                    endEdit();
                }
                break;
            case SwipeAction.UNDO:
                undo();
                break;
            case SwipeAction.REDO:
                redo();
                break;
            case SwipeAction.SELECT_ALL:
                contextAction(android.R.id.selectAll);
                break;
            case SwipeAction.SELECT_ALL_COPY:
                copySelection(true);
                break;
            case SwipeAction.COPY:
                copySelection(false);
                break;
            case SwipeAction.CUT:
                contextAction(android.R.id.cut);
                break;
            case SwipeAction.PASTE:
                contextAction(android.R.id.paste);
                break;
            case SwipeAction.VOICE:
                startVoiceInput();
                break;
            case SwipeAction.HIDE_KEYBOARD:
                hideKeyboard();
                break;
            case SwipeAction.SETTINGS:
                openSettings();
                break;
            case SwipeAction.ONE_HAND_LEFT:
                toggleOneHand(Prefs.ONE_HAND_LEFT);
                break;
            case SwipeAction.ONE_HAND_RIGHT:
                toggleOneHand(Prefs.ONE_HAND_RIGHT);
                break;
            case SwipeAction.FLOAT_KEYBOARD:
                toggleFloat();
                break;
            default:
                break;
        }
    }

    /**
     * 커서를 단어 단위로 옮긴다. 앱마다 Ctrl+←/→ 지원이 달라서(안드로이드 기본 입력란은 잘 따르지 않는다)
     * 단어 경계를 직접 찾아 커서를 놓는다. 커서 위치는 입력란이 알려 준 선택 영역을 쓰고,
     * 그것을 모르거나 입력란의 글을 읽을 수 없는 앱에서만 Ctrl+←/→를 보낸다.
     */
    private void moveCursorByWord(boolean right) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence around = right ? ic.getTextAfterCursor(256, 0) : ic.getTextBeforeCursor(256, 0);
        if (around == null || selStart < 0 || selEnd < 0) {
            sendCtrlKey(right ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT, false);
            return;
        }
        // 선택 영역이 있으면 옮기는 쪽 끝에서 시작한다.
        int start = Math.min(selStart, selEnd), end = Math.max(selStart, selEnd);
        int n = com.alternative_studios.newswipe.suggest.WordBoundary.distance(around, right);
        int pos = right ? end + n : Math.max(0, start - n);
        ic.setSelection(pos, pos);
        // 입력란이 바뀐 위치를 알려 주기 전에 다시 밀어도 이어서 움직이도록 바로 기억해 둔다.
        placeCursorLocally(pos);
    }

    /**
     * 입력란이 알려 주기 전에 커서 자리를 미리 기억한다. 그 전에 글자가 선택되어 있었으면 여기서 선택이 풀린 것이므로
     * 선택 편집 칩도 지금 거둔다: 나중에 온 onUpdateSelection은 이미 선택이 없던 것으로 보아 칩을 맞추지 않는다.
     */
    private void placeCursorLocally(int pos) {
        boolean hadSelection = selStart >= 0 && selEnd >= 0 && selStart != selEnd;
        selStart = selEnd = pos;
        if (hadSelection) onAutofillChipsChanged();
        if (hadSelection && textEditPanel != null && panel == PANEL_TEXT_EDIT) textEditPanel.setSelectedCount(0, 0);
    }

    /** 입력란의 메뉴 동작(모두 선택, 복사, 잘라내기, 붙여넣기)을 실행한다. */
    private void contextAction(int id) {
        if (!beginEdit()) return;
        if (id == android.R.id.paste && clipSwap != null) clipSwap.restoreNow();   // 사용자가 복사해 둔 내용을 붙여 넣는다
        getCurrentInputConnection().performContextMenuAction(id);
        endEdit();
        if (id == android.R.id.paste) dismissClipChip();   // 방금 복사한 것을 붙여 넣었으니 칩은 할 일을 다 했다
    }

    /** 선택한 글자를 복사하고, 실제로 복사했으면 키보드 위에 알린다 (선택한 글자가 없으면 아무것도 보이지 않는다). */
    private void copySelection(boolean selectAllFirst) {
        if (!beginEdit()) return;
        InputConnection ic = getCurrentInputConnection();
        if (selectAllFirst) ic.performContextMenuAction(android.R.id.selectAll);
        CharSequence selected = ic.getSelectedText(0);   // 복사하면 앱이 선택을 풀 수 있어 먼저 읽는다
        boolean hasSelection = (selected != null && selected.length() > 0) || selStart != selEnd;
        ic.performContextMenuAction(android.R.id.copy);
        endEdit();
        EditorInfo ei = getCurrentInputEditorInfo();
        main.removeCallbacks(copyRefused);
        copyPending = false;
        if (ei != null && passwordFieldFor(ei) && (selectAllFirst || hasSelection)) {
            // 비밀번호 입력란은 글자를 가렸는지(앱의 '비밀번호 보기' 등)에 따라 복사를 막기도 하고 허락하기도 한다.
            // 입력란 종류로는 알 수 없으므로, 클립보드가 실제로 바뀌는지 잠깐 기다려 보고 알린다.
            copyPending = true;
            main.postDelayed(copyRefused, COPY_WAIT_MS);
        } else if (selected != null && selected.length() > 0) {
            notice(L.t("복사했습니다", "Copied"));
        }
    }

    /** 비밀번호 입력란에서 복사를 요청하고 클립보드가 바뀌기를 기다리는 중인지. */
    private boolean copyPending;
    /** 이만큼 기다려도 클립보드가 바뀌지 않으면 입력란이 복사를 막은 것으로 본다. */
    private static final long COPY_WAIT_MS = 300;
    private final Runnable copyRefused = () -> {
        copyPending = false;
        notice(L.t("복사할 수 없는 내용입니다", "This content can't be copied"));
    };

    /**
     * 커서가 있는 줄의 글자를 모두 지운다 (줄바꿈은 남겨 빈 줄이 된다).
     * 이미 빈 줄이면 지우기 키를 한 번 누른 것처럼 윗줄과 합친다.
     */
    private void deleteLine() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        int before = charsToLineEdge(ic, true), after = charsToLineEdge(ic, false);
        if (before + after > 0) {
            CharSequence head = before > 0 ? ic.getTextBeforeCursor(before, 0) : "";
            CharSequence tail = after > 0 ? ic.getTextAfterCursor(after, 0) : "";
            ic.deleteSurroundingText(before, after);
            offerDeleteUndo(head, tail, cursorAfterDelete(before));
        } else if (joinWithPreviousLine(ic)) mirror.forget();
    }

    /**
     * 커서가 줄의 맨 앞(바로 앞 글자가 줄바꿈)이면 그 줄바꿈을 지워 커서 뒤의 내용을 윗줄 끝에 붙이고 true를 돌려준다.
     * 글의 맨 앞이거나 줄 중간이면 아무것도 하지 않고 false.
     */
    private static boolean joinWithPreviousLine(InputConnection ic) {
        CharSequence prev = ic.getTextBeforeCursor(1, 0);
        if (prev == null || prev.length() != 1 || prev.charAt(0) != '\n') return false;
        ic.deleteSurroundingText(1, 0);
        return true;
    }

    /**
     * 커서에서 같은 줄의 처음(backward)이나 끝까지의 글자 수. 앱에 한꺼번에 많이 묻지 않도록 조금씩 늘려 가며 읽는다.
     * 줄이 너무 길면(10만 자) 거기까지만 센다.
     */
    private static int charsToLineEdge(InputConnection ic, boolean backward) {
        int want = 256;
        while (true) {
            CharSequence s = backward ? ic.getTextBeforeCursor(want, 0) : ic.getTextAfterCursor(want, 0);
            if (s == null) return 0;
            int len = s.length();
            if (backward) {
                int i = len;
                while (i > 0 && s.charAt(i - 1) != '\n') i--;
                if (i > 0) return len - i;
            } else {
                int i = 0;
                while (i < len && s.charAt(i) != '\n') i++;
                if (i < len) return i;
            }
            if (len < want || want >= 100_000) return len;   // 글의 처음·끝까지 왔다
            want *= 4;
        }
    }

    private void startVoiceInput() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            // 켜 둔 음성 입력기의 음성 서브타입 중 지금 자판 언어(한글 = ko, 영어 = en)와 맞는 것을 먼저 고른다.
            // 언어별 서브타입이 없으면 처음 찾은 음성 서브타입을 쓴다.
            InputMethodInfo firstImi = null, matchImi = null;
            InputMethodSubtype first = null, match = null;
            String lang = cjkLang != null ? cjkLang : korean ? "ko" : "en";
            for (InputMethodInfo imi : imm.getEnabledInputMethodList()) {
                if (imi.getPackageName().equals(getPackageName())) continue;
                for (InputMethodSubtype st : imm.getEnabledInputMethodSubtypeList(imi, true)) {
                    if (!"voice".equals(st.getMode())) continue;
                    if (first == null) { first = st; firstImi = imi; }
                    if (match == null && subtypeLanguage(st).equals(lang)) { match = st; matchImi = imi; }
                }
            }
            if (match == null) { match = first; matchImi = firstImi; }
            if (match != null) {
                commitComposing();
                switchInputMethod(matchImi.getId(), match);
                return;
            }
        }
        // 켜 둔 음성 입력기가 없다: Google 음성 입력(음성 인식 및 합성 앱)을 설치하거나 켜도록 안내한다.
        if (!installed(GOOGLE_SPEECH)) {
            askOnBar(L.t("음성 입력 앱을 설치할까요?", "Install a voice input app?"),
                    L.t("음성 입력 앱을 설치해 주세요", "Install a voice input app"), this::openSpeechAppStore);
        } else {
            askOnBar(L.t("Google 음성 입력을 켜 주세요", "Please turn on Google voice typing"),
                    L.t("Google 음성 입력을 켜 주세요", "Turn on Google voice typing"), this::openInputMethodSettings);
        }
    }

    /** 서브타입 로케일의 언어 부분 (예: "ko_KR" -> "ko"). 로케일이 비어 있으면 빈 문자열. */
    private static String subtypeLanguage(InputMethodSubtype st) {
        String loc = st.getLocale();
        if (loc == null) return "";
        int i = 0;
        while (i < loc.length() && loc.charAt(i) != '_' && loc.charAt(i) != '-') i++;
        return loc.substring(0, i).toLowerCase(java.util.Locale.ROOT);
    }

    /** Google 음성 입력을 제공하는 '음성 인식 및 합성(Speech Recognition & Synthesis)' 앱. */
    private static final String GOOGLE_SPEECH = "com.google.android.tts";

    /**
     * 도구 막대에 묻고(question) 확인을 누르면 action을 실행한다. 도구 막대 자리가 가려져 있으면 묻지 않고
     * 짧은 안내(instead: 질문이 아닌 글)만 띄우고 바로 실행한다.
     */
    private void askOnBar(String question, String instead, Runnable action) {
        if (confirmOnBar(question, L.t("확인", "OK"), TextUtils.TruncateAt.END, action)) return;
        notice(instead);
        action.run();
    }

    private boolean installed(String pkg) {
        try {
            getPackageManager().getApplicationInfo(pkg, 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /**
     * 음성 인식 및 합성 앱의 설치 페이지를 연다. 비보 등 제조사 기기는 market:// 주소를 자체 앱스토어가 받으므로,
     * 구글 플레이 스토어 앱을 직접 지정해 바로 거기로 보낸다. 플레이 스토어가 없으면 웹 주소로 연다.
     */
    private void openSpeechAppStore() {
        Intent play = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + GOOGLE_SPEECH));
        play.setPackage(PLAY_STORE);
        if (startNewTask(play)) return;
        startNewTask(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=" + GOOGLE_SPEECH)));
    }

    private static final String PLAY_STORE = "com.android.vending";

    private void openInputMethodSettings() {
        startNewTask(new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS));
    }

    /** 키보드에서 다른 화면을 연다 (서비스에서 열므로 새 작업으로). 열 수 있는 앱이 없으면 false. */
    private boolean startNewTask(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
            return true;
        } catch (android.content.ActivityNotFoundException e) {
            return false;
        }
    }

    private void openSettings() {
        openSettings(null, null);
    }

    /**
     * 설정을 연다. section이 있으면 그 메뉴 화면을 바로 열고, highlight(화면에 보이는 항목 이름)가 있으면 검색 결과로 열 때처럼
     * 그 항목까지 스크롤해 깜빡인다.
     */
    private void openSettings(String section, String highlight) {
        // 이미 열린 설정 화면들을 모두 닫고 첫 화면 하나만 새로 연다. CLEAR_TOP만 쓰면 맨 위의 설정 화면(하위 화면일 수 있다)
        // 자리에 첫 화면이 새로 생겨, 뒤로 가기를 눌러도 아래에 남은 첫 화면이 또 보였다.
        Intent i = new Intent(this, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (section != null) i.putExtra(SettingsActivity.EXTRA_SECTION, section);
        if (highlight != null) i.putExtra(SettingsActivity.EXTRA_HIGHLIGHT, highlight);
        startActivity(i);
    }

    // ---------------------------------------------------------------- 이모지

    @Override
    public void onEmoji(String emoji) {
        dismissDeleteUndo();
        markBarEdit();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            if (panel == PANEL_SEARCH) {
                ic.commitText(emoji, 1);   // 검색창이 아니라 실제 입력란에 넣는다.
            } else {
                commitComposing();
                ic.commitText(emoji, 1);
            }
            mirror.commit(emoji);
        }
        String recent = EmojiRepository.pushRecent(prefs.recentEmoji(), emoji);
        prefs.setRecentEmoji(recent);   // 이모지 패널에는 설정 변경 리스너가 반영한다
    }

    @Override
    public void onEmojiDelete() {
        deleteBeforeCursor(false);
    }

    @Override
    public void onEmojiBack() {
        showPanel(PANEL_KEYBOARD);
    }

    @Override
    public void onEmojiSearch() {
        searchImages = false;
        composer.reset();
        search.setLength(0);
        searchComposing = "";
        showPanel(PANEL_SEARCH);
    }

    @Override
    public void onEmojiChipPress() {
        feedback.onToolbar();
    }

    @Override
    public void onEmojiKeyPress() {
        feedback.onKey(null);
    }

    @Override
    public void onEmojiPinToggle(String emoji) {
        prefs.setPinnedEmoji(EmojiRepository.togglePinned(prefs.pinnedEmoji(), emoji));   // 패널에는 리스너가 반영한다
    }

    private boolean searchWaiting;
    /**
     * 검색을 맡길 때마다 올리는 번호 (화면 스레드에서만 올린다). 늦게 끝난 이전 검색의 결과가
     * 새 검색어의 결과를 덮어쓰지 않도록, 결과를 보여 줄 때 이 번호가 그대로인지 확인한다.
     */
    private volatile int searchSeq;

    private void updateSearch() {
        if (searchText == null) return;
        if (searchImages) {
            updateImageSearchBar();
            return;
        }
        searchBack.setContentDescription(L.t("이모지로 돌아가기", "Back to emoji"));
        String q = search + searchComposing;
        if (q.isEmpty()) {
            searchText.setText(korean ? L.t("이모지 검색 (한글)", "Search emoji (Korean)") : "Search emoji (English)");
            searchText.setTextColor(theme.hint);
        } else {
            searchText.setText(q);
            searchText.setTextColor(theme.text);
        }
        searchText.setEmpty(q.isEmpty());
        searchText.setCaretActive(panel == PANEL_SEARCH);
        final int seq = ++searchSeq;   // 아직 끝나지 않은 이전 검색의 결과는 버린다
        EmojiData data = emojiRepo.peek();
        if (data == null) {
            results.removeAllViews();
            // 데이터를 읽는 동안 글자를 칠 때마다 콜백이 쌓이지 않도록 한 번만 기다린다.
            if (!searchWaiting) {
                searchWaiting = true;
                emojiRepo.load(d -> {
                    searchWaiting = false;
                    updateSearch();
                });
            }
            return;
        }
        if (q.trim().isEmpty()) {
            showSearchResults(Collections.emptyList(), q);
            return;
        }
        // 이모지 2천여 개의 키워드를 훑는 일이라 화면 스레드에서 하지 않는다. 결과가 올 때까지는 이전 결과를 그대로 둔다.
        try {
            searchIo.execute(() -> {
                if (seq != searchSeq) return;   // 그사이 글자를 더 쳤다
                List<EmojiData.Emoji> found = data.search(q, 40);
                main.post(() -> {
                    if (seq == searchSeq && panel == PANEL_SEARCH) showSearchResults(found, q);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 서비스가 끝나는 중
        }
    }

    /** 검색 결과(없으면 고정·최근 이모지나 안내)를 결과 줄에 보여 준다. */
    private void showSearchResults(List<EmojiData.Emoji> found, String q) {
        results.removeAllViews();
        if (found.isEmpty()) {
            List<String> recent = EmojiRepository.withPinned(EmojiRepository.parseRecent(prefs.pinnedEmoji()),
                    EmojiRepository.parseRecent(prefs.recentEmoji()));
            if (q.trim().isEmpty() && !recent.isEmpty()) {
                for (int i = 0; i < recent.size(); i++) results.addView(resultView(i, recent.get(i)));
            } else {
                if (resultNote == null) {
                    resultNote = new TextView(this);
                    resultNote.setTextColor(theme.hint);
                    resultNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    resultNote.setPadding(Ui.dp(this, 10), 0, 0, 0);
                }
                resultNote.setText(q.trim().isEmpty() ? L.t("검색어를 입력하세요", "Type a search term") : L.t("검색 결과가 없습니다", "No results"));
                results.addView(resultNote);
            }
        } else {
            for (int i = 0; i < found.size(); i++) results.addView(resultView(i, found.get(i).value));
        }
        resultScroll.scrollTo(0, 0);
    }

    /** 이모지 검색 결과 칸의 한 변. 이모지 창의 칸 높이와 같다 (기본 단계는 예전의 46dp). */
    private int resultCellPx() {
        return EmojiPanel.cellHeightPx(this, prefs.emojiSize());
    }

    /** 결과 줄 높이: 칸 + 위아래 2dp씩 (기본 단계는 예전의 50dp). */
    private int resultStripHeight() {
        return resultCellPx() + Ui.dp(this, 4);
    }

    /** 이모지 크기 설정이 바뀌면 이미 만들어 둔 결과 칸과 줄 높이를 새 크기로 맞춘다. */
    private void applyResultSize() {
        if (resultScroll == null) return;
        ViewGroup.LayoutParams slp = resultScroll.getLayoutParams();
        if (slp != null && slp.height != resultStripHeight()) {
            slp.height = resultStripHeight();
            resultScroll.setLayoutParams(slp);
        }
        float sp = EmojiPanel.textSp(prefs.emojiSize());
        int cell = resultCellPx();
        for (TextView t : resultViews) {
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);   // 같은 크기면 아무 일도 하지 않는다
            ViewGroup.LayoutParams lp = t.getLayoutParams();
            if (lp != null && (lp.width != cell || lp.height != cell)) {   // 설정이 바뀔 때마다 불리므로 바뀐 때만 다시 배치한다
                lp.width = cell;
                lp.height = cell;
                t.setLayoutParams(lp);
            }
        }
    }

    /** i번째 결과 칸에 emoji를 넣어 돌려준다. 모자라면 그때 만든다. */
    private View resultView(int i, String emoji) {
        while (resultViews.size() <= i) {
            TextView t = new TextView(this);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, EmojiPanel.textSp(prefs.emojiSize()));
            t.setGravity(Gravity.CENTER);
            t.setBackground(Ui.keyPress(theme.keyPressed, null, Ui.dp(this, 10)));
            t.setOnClickListener(v -> {
                feedback.onKey(null);
                onEmoji(((TextView) v).getText().toString());
            });
            t.setLayoutParams(new LinearLayout.LayoutParams(resultCellPx(), resultCellPx()));
            resultViews.add(t);
        }
        TextView t = resultViews.get(i);
        t.setText(emoji);
        return t;
    }

    // ---------------------------------------------------------------- 이미지 검색 (온라인 기능)

    /*
     * 이미지 검색: 도구 막대의 이미지 검색 버튼을 누르면 도구 막대 자리에 검색창이 뜨고 (이모지 검색창과 같은 줄·같은 버퍼:
     * search·searchComposing, searchImages가 켜짐), 엔터를 누르면 자판 자리에 결과 격자가 뜬다 (PANEL_IMAGES, ImagePanel).
     * 결과를 누르면 원본을 받아 (받지 못하면 미리보기) 입력란에 바로 붙여 넣고 자판으로 돌아간다. 입력란이 이미지를 받지 않으면
     * 클립보드 이미지처럼 시스템 클립보드에 담는다 (pasteImageUri). 검색어는 DuckDuckGo에만 보낸다.
     * 결과 창을 닫으면 미리보기·격자·스레드를 모두 놓는다. Edition.online이 있을 때만 쓴다 (Prefs.toolAvailable).
     */

    private static final int PANEL_IMAGES = 6;

    private IconButton imageSearchButton;
    /** 검색창(PANEL_SEARCH)이 이모지가 아니라 이미지를 찾는지. PANEL_IMAGES에서도 켜져 있다. */
    private boolean searchImages;
    /** 결과 격자 (결과 창을 열 때 만들고 닫을 때 버린다). */
    private ImagePanel imagePanel;
    /** 결과 창이 쓰는 검색 (결과를 받은 곳에서 원본도 받는다). */
    private ImageSearch imageSearch;
    /** 결과를 보이고 있는 검색어. */
    private String imageQuery = "";
    /** 고른 이미지를 받을 때마다 올린다. 받는 동안 창을 닫거나 다른 이미지를 고르면 늦게 온 것은 붙여 넣지 않는다. */
    private volatile int imagePickSeq;

    /** 도구 막대의 이미지 검색 버튼. */
    private void toggleImageSearch() {
        if ((panel == PANEL_SEARCH && searchImages) || panel == PANEL_IMAGES) {
            showPanel(PANEL_KEYBOARD);
            return;
        }
        if (Edition.online(prefs) == null) return;   // 버튼이 보이지 않지만 만일을 위해
        if (getCurrentInputConnection() == null || getCurrentInputEditorInfo() == null) return;
        openImageSearch("");
    }

    /** 검색창을 연다 (query: 처음부터 들어 있을 검색어. 결과에서 검색어를 고칠 때). */
    private void openImageSearch(String query) {
        commitComposing();   // 입력란에 조합 중인 글자는 입력란에 확정한다 (검색창으로 가져가지 않는다)
        composer.reset();
        hadComposing = false;
        searchImages = true;
        search.setLength(0);
        search.append(query);
        searchComposing = "";
        showPanel(PANEL_SEARCH);
    }

    /** 검색창에서 엔터: 결과 창을 열고 찾는다. 검색어가 비었으면 아무것도 하지 않는다. */
    private void runImageSearch() {
        String q = (search + searchComposing).trim();
        if (q.isEmpty()) return;
        imageQuery = q;
        showPanel(PANEL_IMAGES);
        startImageSearch();
    }

    /** 지금 엔진으로 imageQuery를 찾는다 (지난 검색은 놓는다). */
    private void startImageSearch() {
        Online online = Edition.online(prefs);
        if (online == null || imagePanel == null) {
            showPanel(PANEL_KEYBOARD);
            return;
        }
        cancelImagePick();
        imageSearch = online.imageSearch(this);
        imagePanel.search(imageSearch, imageQuery);
    }

    /** 이미지 검색창(과 결과 창의 검색어 줄)을 그린다. */
    private void updateImageSearchBar() {
        boolean typing = panel == PANEL_SEARCH;
        String q = typing ? search + searchComposing : imageQuery;
        if (q.isEmpty()) {
            searchText.setText(L.t("DuckDuckGo에서 이미지 검색", "Search images on DuckDuckGo"));
            searchText.setTextColor(theme.hint);
        } else {
            searchText.setText(q);
            searchText.setTextColor(theme.text);
        }
        searchText.setEmpty(q.isEmpty());
        searchText.setCaretActive(typing);
        searchBack.setContentDescription(L.t("자판으로 돌아가기", "Back to keyboard"));
    }

    private void ensureImagePanel() {
        if (imagePanel != null) return;
        imagePanel = new ImagePanel(this, theme, new ImagePanel.Listener() {
            @Override
            public void onImagePicked(ImageSearch.Result result) {
                pickImage(result, false);
            }

            @Override
            public void onImageLongPress(ImageSearch.Result result) {
                pickImage(result, true);
            }

            @Override
            public void onImagePress() {
                feedback.onKey(null);
            }

            @Override
            public void onPickCancel() {
                feedback.onToolbar();
                cancelImagePick();
            }
        });
        content.addView(imagePanel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, keyboardHeight));
    }

    /** 결과 창을 통째로 버린다: 진행 중인 받기를 멈추고, 미리보기·격자 뷰·스레드를 모두 놓는다. */
    private void releaseImages() {
        cancelImagePick();
        if (imagePanel != null) {
            // 화면에서 먼저 떼어야 미리보기를 바로 놓을 수 있다 (그리는 중인 비트맵은 놓을 수 없다).
            if (content != null) content.removeView(imagePanel);
            imagePanel.release();
            imagePanel = null;
            runIo(() -> ImageFiles.prune(this));   // 한 시간이 지난 받은 이미지 (다시 검색하지 않으면 남아 있었다)
        }
        imageSearch = null;
    }

    /** 고른 이미지 받기를 멈춘다 (늦게 와도 붙여 넣지 않고, 받던 파일은 지운다). */
    private void cancelImagePick() {
        imagePickSeq++;
        if (imagePanel != null) imagePanel.setBusy(null);
    }

    /**
     * 고른 이미지를 받아 붙여 넣는다 (save면 붙여 넣지 않고 원본을 기기의 사진 폴더에 저장한다). 원본을 받지 못하거나 모르는 형식이면
     * 미리보기를 쓴다. 받는 동안 결과 창 아래에 진행률과 취소 버튼을 보인다. 원본은 파일로 바로 받고, 붙여 넣을 때만 입력란이 받는
     * 형식으로 맞추거나 너무 크면 줄인다 (ImageFiles). 저장한 뒤에는 결과 창에 그대로 머문다.
     */
    private void pickImage(ImageSearch.Result r, boolean save) {
        ImageSearch s = imageSearch;
        if (s == null || imagePanel == null) return;
        // Android 9는 사진 폴더에 쓰려면 저장소 권한이 필요한데, 키보드에서는 권한을 물을 수 없다: 길게 눌러도 저장하지 않는다.
        if (save && Build.VERSION.SDK_INT < 29) return;
        final EditorInfo ei = getCurrentInputEditorInfo();
        final int seq = ++imagePickSeq;
        imagePanel.setBusy(r, save);
        final int[] shown = {-2};
        ImageSearch.Progress progress = (read, total) -> {
            if (seq != imagePickSeq) return false;   // 취소했다: 받기를 멈춘다
            int pct = total > 0 ? (int) Math.min(99, read * 100 / total) : -1;
            if (pct != shown[0]) {   // 바뀔 때만 화면에 알린다
                shown[0] = pct;
                showPickProgress(seq, pct);
            }
            return true;
        };
        try {
            searchIo.execute(() -> {
                if (seq != imagePickSeq) return;
                File tmp = null;
                String mime = null, id = null, saved = null;
                try {
                    tmp = ImageFiles.tempFile(this);
                    mime = downloadImage(s, r, tmp, progress, seq);
                    if (mime != null && seq == imagePickSeq) {
                        showPickProgress(seq, 100);
                        if (save) {
                            saved = ImageFiles.saveToGallery(this, tmp, mime);
                        } else {
                            String out = ImageFiles.target(mime, m -> acceptsContent(ei, m));
                            if (out == null) out = mime;
                            id = ImageFiles.save(this, tmp, mime, out);
                            mime = out;
                        }
                    }
                } catch (java.io.IOException | RuntimeException ignored) {
                    // Report failures on the main thread below.
                } finally {
                    // Only the download worker owns the temporary file, even on cancellation.
                    //noinspection ResultOfMethodCallIgnored
                    if (tmp != null) tmp.delete();
                }
                final String file = id, type = mime, name = saved;
                main.post(() -> onImagePicked(seq, save, file, type, name));
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 서비스가 끝나는 중
        }
    }

    private void showPickProgress(int seq, int pct) {
        main.post(() -> {
            if (seq == imagePickSeq && imagePanel != null) imagePanel.setPickProgress(pct);
        });
    }

    /** 받기가 끝났다 (화면 스레드). file: 붙여 넣을 파일 이름, name: 기기에 저장한 파일 이름 (실패하면 null). */
    private void onImagePicked(int seq, boolean save, String file, String mime, String name) {
        boolean current = seq == imagePickSeq && panel == PANEL_IMAGES;
        if (save) {
            if (current) {
                imagePanel.setBusy(null);
            }
            // 저장은 결과 창을 닫았어도 끝난 대로 알린다.
            if (name != null) {
                notice(L.t("Pictures/" + ImageFiles.GALLERY_FOLDER + "에 저장했습니다", "Saved to Pictures/" + ImageFiles.GALLERY_FOLDER));
            } else if (current) {
                notice(L.t("저장하지 못했습니다", "Couldn't save image"));
            }
            return;
        }
        if (!current) {
            if (file != null) runIo(() -> {   // 늦게 온 것은 붙여 넣지 않는다
                //noinspection ResultOfMethodCallIgnored
                ImageFiles.file(this, file).delete();
            });
            return;
        }
        if (file == null) {
            imagePanel.setBusy(null);
            notice(L.t("이미지를 받지 못했습니다", "Couldn't download image"));
            return;
        }
        pasteImageUri(ClipImageProvider.uri(this, file, mime), mime);
        showPanel(PANEL_KEYBOARD);
    }

    /** 원본(받지 못하면 미리보기)을 tmp로 받고 형식을 돌려준다 (백그라운드). 받지 못했거나 모르는 형식이거나 취소했으면 null. */
    private String downloadImage(ImageSearch s, ImageSearch.Result r, File tmp, ImageSearch.Progress progress, int seq) {
        for (String url : r.image.equals(r.thumb) ? new String[]{r.thumb} : new String[]{r.image, r.thumb}) {
            if (seq != imagePickSeq) return null;
            try {
                s.download(url, tmp, ImageFiles.MAX_BYTES, progress);
                String mime = ImageFiles.sniff(tmp);
                if (mime != null) return mime;   // 아니면 이미지가 아니다 (오류 페이지 등) 또는 모르는 형식: 미리보기로
            } catch (java.io.IOException | RuntimeException ignored) {
                // 다음 주소(미리보기)로
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- 번역 (온라인 기능)

    /*
     * 번역 줄 (Gboard의 번역처럼): 도구 막대 자리에 [뒤로][원문][방향] 줄이, 그 아래에 칩 줄(클립보드, 가장 최근 복사한 글,
     * 선택 내용 번역, 되돌리기)이 뜬다. 칩으로 고른 글은 원문에 넣고 바로 번역한다. 안내(키 없음, 번역 중, 오류)는 그동안 칩 대신 그 줄에 뜬다.
     * 번역 엔진은 설정에서 고른다 (TranslateEngines: Microsoft Translator 기본, DeepL).
     * 자판으로 친 글은 입력란이 아니라 번역 줄의 원문에 쌓이고 (이모지 검색과 같은 버퍼: search·searchComposing),
     * 엔터를 누를 때만 번역 엔진에 보내 번역문을 입력란에 넣는다 (글자를 칠 때마다 보내지 않아 엔진의 한도를 아낀다).
     * 키보드 밖의 입력란을 누르면 번역 줄은 그대로 두고 입력만 입력란으로 간다 (원문 칸을 누르면 다시 원문으로).
     * 이미 옮겨 본 글이면 보내지 않고 기억해 둔 결과를 쓴다 (TranslateSession).
     * 번역은 온라인 판에서 Edition.online이 있을 때만 쓴다 (도구 막대 버튼도 그때만 보인다: Prefs.toolAvailable).
     */

    private static final int PANEL_TRANSLATE = 5;

    private LinearLayout translateBar;
    private IconButton translateBack;
    private LinearLayout translatePill;
    private CaretText translateText;
    private TextView translateDir;
    /** 원문 아래의 칩 줄: [클립보드][복사한 글][선택 내용 번역][되돌리기], 또는 그 자리에 뜨는 안내. */
    private LinearLayout translateChips;
    private ClipChip translateClipChip;
    private EditChip translateSelChip;
    /** 복사한 글 칩이 붙여 넣을 글 (칩이 없으면 null). */
    private String translateClipText;
    /** 입력란에 선택한 글이 있어 '선택 내용 번역' 칩을 보일지. */
    private boolean translateSelectionShown;
    /** 칩 자리에 뜨는 안내 (키 없음, 번역 중, 오류). */
    private TextView translateNote;
    /** 되돌리기 칩 (원문 아래 줄 오른쪽 끝)과, 칩 양옆의 빈 자리 (복사한 글·선택 칩을 가운데에 모은다). */
    private EditChip translateUndoChip;
    /** 클립보드 칩 (원문 아래 줄 왼쪽 끝): 번역 줄은 그대로 두고 그 아래에 클립보드 창을 연다. */
    private EditChip translateClipboardChip;
    /** 번역 줄 아래에 클립보드 창을 열어 두었는지 (창은 그대로 PANEL_TRANSLATE). 항목을 누르면 그 글을 바로 번역한다. */
    private boolean translateClipOpen;
    private View translateChipGapL, translateChipGapR;
    /** 칩 줄에서 폭이 정해진 칩들 (복사한 글 칩이 남은 폭을 잴 때 뺀다). */
    private View[] translateFixedChips;
    /** 방금 넣은 번역 {넣은 글, 원문, 그 번역문이 바꾼 선택한 글("" = 없음)}. 되돌릴 것이 없으면 null. */
    private String[] translateUndo;
    private IconButton translateButton;
    private final TranslateSession translateSession = new TranslateSession();
    /** 즐겨찾는 번역 언어 (번역 줄을 열 때 설정에서 읽는다). */
    private java.util.List<String> translateFavorites = java.util.Collections.singletonList(TranslateLanguages.DEFAULT_THEIRS);
    /** 번역 줄을 열 때 정한 번역 엔진 (그 엔진의 API 키가 없거나 맞지 않는 형식이면 null). */
    private Translator translator;
    /** 번역 줄을 열 때 고른 엔진 ID (TranslateEngines). 바뀌면 지난 엔진의 결과 기억을 버린다. */
    private String translateEngine;
    /** 번역 줄에서 입력이 원문 칸으로 가는지 (false면 키보드 밖의 입력란으로: 원문은 회색, 커서 없음). */
    private boolean translateFocus = true;
    /** 지금 원문의 요청 번호 (없으면 0). 번역 스레드가 지난 요청을 보내지 않고 버리는 데 쓴다. */
    private volatile int translateLatest;
    /** 번역 요청. 네트워크를 기다리므로 다른 작업 줄과 따로 두고, 쉬는 동안에는 스레드를 남기지 않는다. */
    private final java.util.concurrent.ThreadPoolExecutor translateIo = new java.util.concurrent.ThreadPoolExecutor(
            0, 1, 30, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<>(),
            r -> new Thread(r, "NewSwipe-translate"));

    /*
     * 입력 포커스가 키보드 안(이모지 검색창·번역 원문 칸)에 있을 때 사용자가 키보드 밖의 입력란을 누르면: 이모지 검색은 닫고
     * 자판으로 돌아가고, 번역 줄은 그대로 둔 채 입력만 입력란으로 돌린다 (setTranslateFocus). 입력란을 누른 것은 시스템이 알려 주는
     * onViewClicked로 알고, 그것을 알려 주지 않는 입력란(웹뷰 등)을 위해 키보드가 바꾸지 않았는데 커서가 옮겨진 것도 본다.
     */

    /** 키보드가 입력란을 바꾼 직후 이 시간 안의 커서 소식은 키보드가 바꾼 것으로 본다 (앱이 보내기 뒤 입력란을 비우는 것도). */
    private static final long BAR_EDIT_ECHO_MS = 600;
    /** 이모지 검색·번역 줄에서 키보드가 마지막으로 입력란을 바꾼 때 (이모지 넣기, 번역문 넣기·되돌리기, 지우기, 엔터). */
    private long barEditAt;

    private void markBarEdit() {
        if (barShown()) barEditAt = SystemClock.uptimeMillis();
    }

    /** 키보드가 바꾸지 않았는데 커서가 옮겨졌는지 (앱이 입력란을 비운 것은 빼고). */
    private boolean userMovedCursor(int oldStart, int oldEnd, int newStart, int newEnd) {
        if (SystemClock.uptimeMillis() - barEditAt < BAR_EDIT_ECHO_MS) return false;
        if (oldStart == newStart && oldEnd == newEnd) return false;
        return !(newStart == 0 && newEnd == 0);   // 앱이 입력란을 비웠다 (보내기 등)
    }

    private final Runnable closeBarOnFieldTap = () -> {
        if (panel == PANEL_SEARCH) showPanel(PANEL_KEYBOARD);
    };

    /** 입력란을 누른 결과(커서·선택)가 앱에서 오기를 잠깐 기다렸다가 닫는다. */
    private void scheduleCloseBar() {
        main.removeCallbacks(closeBarOnFieldTap);
        main.postDelayed(closeBarOnFieldTap, 150);
    }

    @Override
    public void onViewClicked(boolean focusChanged) {
        super.onViewClicked(focusChanged);
        deleteUndo.endRun();   // 이제부터의 커서 소식은 지운 것이 아니라 누른 것이다
        if (!isInputViewShown()) return;
        if (panel == PANEL_SEARCH) scheduleCloseBar();
        else if (panel == PANEL_TRANSLATE) setTranslateFocus(false);   // 번역 줄은 그대로, 입력은 입력란으로
    }

    /** 키보드 입력이 입력란이 아니라 키보드 안의 줄(이모지 검색창, 원문 칸에 입력 중인 번역 줄)로 가는지. */
    private boolean barInput() {
        return panel == PANEL_SEARCH || translateTyping();
    }

    /** 도구 막대 자리에 이모지·이미지 검색줄·번역 줄이 떠 있는지 (입력이 어디로 가든). */
    private boolean barShown() {
        return panel == PANEL_SEARCH || panel == PANEL_TRANSLATE || panel == PANEL_IMAGES;
    }

    /** 번역 줄의 원문 칸에 입력하는 중인지 (입력란을 누르면 입력이 입력란으로 가고 원문은 회색이 된다). */
    private boolean translateTyping() {
        return panel == PANEL_TRANSLATE && translateFocus;
    }

    /**
     * 입력이 갈 곳을 바꾼다: 원문 칸(깜빡이는 커서, 원문은 보통 색)과 키보드 밖의 입력란(커서 없음, 원문은 회색).
     * 바꾸기 전에 지금 조합 중인 글자를 지금 자리(원문 또는 입력란)에 확정한다.
     */
    private void setTranslateFocus(boolean on) {
        if (panel != PANEL_TRANSLATE || translateFocus == on) return;
        if (!composer.isEmpty() || hadComposing) commitComposing();   // 지금 자리에 확정
        composer.reset();
        hadComposing = false;
        translateFocus = on;
        barEditAt = SystemClock.uptimeMillis();   // 확정으로 생긴 커서 소식을 입력란을 누른 것으로 보지 않는다
        mirror.forget();
        showTranslateSource(search + searchComposing);
        updateAutoCap();
    }

    /** 원문이 바뀌거나 원문 칸에 입력을 돌려받으면 커서를 보이고 깜빡임을 처음부터 (입력란의 커서처럼). */
    private void restartTranslateCaret() {
        if (translateText != null) translateText.setCaretActive(translateTyping());
    }

    /** 검색창·번역 원문이 바뀌었다. */
    private void updateBar() {
        if (panel == PANEL_TRANSLATE) updateTranslate();
        else updateSearch();
    }

    /** 도구 막대의 번역 버튼. */
    private void toggleTranslate() {
        if (panel == PANEL_TRANSLATE) {
            showPanel(PANEL_KEYBOARD);
            return;
        }
        if (Edition.online(prefs) == null) return;   // 버튼이 보이지 않지만 만일을 위해
        if (!translateAllowed()) {
            notice(L.t("여기서는 번역할 수 없습니다", "Can't translate here"));
            return;
        }
        showPanel(PANEL_TRANSLATE);
    }

    /** 번역을 쓸 수 있는 입력란인지: 글자 입력란이고 비밀번호 칸이 아니다 (비밀번호를 밖으로 보내지 않는다). */
    private boolean translateAllowed() {
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei == null || getCurrentInputConnection() == null) return false;
        return (ei.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT && !passwordFieldFor(ei);
    }

    /** 번역 줄을 연다 (showPanel에서). */
    private void openTranslate() {
        ensureTranslateBar();
        translateFocus = true;
        Online online = Edition.online(prefs);
        String engine = prefs.translateEngine();
        if (!engine.equals(translateEngine)) translateSession.clearCache();
        translateEngine = engine;
        translator = online != null ? online.translator(this, engine, TranslateKey.get(this, engine), TranslateKey.region(this)) : null;
        translateFavorites = prefs.translateTargets();
        translateSession.configure(prefs.translateTarget());
        resetTranslateBuffer();
    }

    /** 번역 줄을 닫는다 (다른 창으로 가거나 키보드가 내려갈 때): 원문은 버리고, 아직 오지 않은 번역은 기다리지 않는다. */
    private void closeTranslate() {
        // 입력란에 입력하던 중이면 그 조합 글자를 먼저 입력란에 확정한다 (원문 조합은 아래에서 버린다).
        if (!translateFocus && (hadComposing || !composer.isEmpty())) commitComposing();
        translateFocus = true;
        if (translateText != null) translateText.setCaretActive(false);
        resetTranslateBuffer();
        translateUndo = null;
        clearTranslateNotices();
    }

    /** 원문과 진행 중인 요청을 버린다 (입력란의 글자는 건드리지 않는다). */
    private void resetTranslateBuffer() {
        composer.reset();
        search.setLength(0);
        searchComposing = "";
        translateSession.cancel();
        translateLatest = 0;
    }

    /** 원문이 바뀌었다: 화면을 고친다 (번역은 엔터를 누를 때 보낸다: translateEnter). 진행 중인 요청은 버린다. */
    private void updateTranslate() {
        if (translateBar == null) return;
        String src = search + searchComposing;
        if (!src.isEmpty() && translateUndo != null) {   // 새 글을 치기 시작했다: 지난 번역은 되돌리지 않는다
            translateUndo = null;
            applyTranslateStrip();
        }
        showTranslateSource(src);
        // 엔터 뒤에 글을 더 쳤거나 지웠으면 기다리던 번역은 버린다 (오더라도 넣지 않는다).
        translateSession.cancel();
        translateLatest = 0;
        setTranslating(false);
    }

    /** 번역 엔진에 요청을 맡긴다. 그사이 글이 바뀌었으면 보내지 않는다. */
    private void sendTranslation(TranslateSession.Request r) {
        final Translator t = translator;
        if (t == null || translateIo.isShutdown()) return;
        setTranslating(true);
        try {
            translateIo.execute(() -> {
                if (r.seq != translateLatest) return;   // 그사이 글을 더 쳤다: 보내지 않는다 (한도를 아낀다)
                try {
                    Translator.Result res = t.translate(r.text, null, r.target);   // 원문 언어는 엔진이 감지한다
                    main.post(() -> onTranslated(r, res));
                } catch (Translator.Failure f) {
                    main.post(() -> onTranslateFailed(r, f));
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // 서비스가 끝나는 중
        }
    }

    private void onTranslated(TranslateSession.Request r, Translator.Result res) {
        String text = translateSession.accept(r, res);   // 지난 요청이어도 결과는 기억해 둔다
        if (text == null || panel != PANEL_TRANSLATE) return;
        setTranslating(false);
        insertTranslation(search + searchComposing, text);
    }

    /**
     * 번역문을 입력란에 넣고 원문을 비운다. 입력란에 선택한 글이 있으면 번역문이 그 자리를 바꾼다.
     * 되돌리기 칩으로 되돌릴 수 있게 넣은 글·원문·바꾼 글을 기억한다.
     */
    private void insertTranslation(String src, String translated) {
        markBarEdit();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        // 번역을 기다리는 동안 입력란에서 한글을 조합하기 시작했으면 그 글자를 먼저 확정한다 (번역문이 조합 글자를 덮지 않게).
        if (!translateFocus && (hadComposing || !composer.isEmpty())) commitComposing();
        String output = TranslateSession.output(src, translated);
        CharSequence replaced = ic.getSelectedText(0);
        ic.commitText(output, 1);
        mirror.forget();
        translateUndo = new String[]{output, src, replaced == null ? "" : replaced.toString()};
        clearTranslateSource();
        applyTranslateStrip();
    }

    /**
     * 되돌리기 칩: 방금 넣은 번역문을 지우고 (선택한 글을 번역했으면 그 글을 다시 넣어 선택해 두고) 원문을 번역 줄에 되돌린다.
     * 그사이 입력란이 바뀌어 커서 앞이 그 번역문이 아니면 손대지 않고 알린다.
     */
    private void undoTranslation() {
        markBarEdit();
        String[] u = translateUndo;
        translateUndo = null;
        InputConnection ic = getCurrentInputConnection();
        if (u == null || ic == null) return;
        String inserted = u[0], src = u[1], replaced = u[2];
        CharSequence before = ic.getTextBeforeCursor(inserted.length(), 0);
        if (before == null || !inserted.contentEquals(before) || (selStart >= 0 && selStart != selEnd)) {
            translateNotice(L.t("입력란이 바뀌어 되돌릴 수 없습니다", "The field has changed, so it can't be undone"));
            return;
        }
        ic.beginBatchEdit();
        ic.deleteSurroundingText(inserted.length(), 0);
        if (!replaced.isEmpty()) {
            ic.commitText(replaced, 1);
            if (selStart >= 0) {   // 원래처럼 선택해 둔다 (다시 '선택 내용 번역'을 누를 수 있게)
                int at = selStart - inserted.length();
                ic.setSelection(at, at + replaced.length());
            }
        }
        ic.endBatchEdit();
        mirror.forget();
        setTranslateFocus(true);   // 되돌린 원문을 고칠 수 있게 입력을 원문 칸으로 돌린다
        composer.reset();
        search.setLength(0);
        searchComposing = "";
        search.append(src);
        updateTranslate();
        applyTranslateStrip();
    }

    private void onTranslateFailed(TranslateSession.Request r, Translator.Failure f) {
        if (panel != PANEL_TRANSLATE || !translateSession.isCurrent(r)) return;
        setTranslating(false);
        translateNotice(f.getMessage());
    }

    /** 원문을 비운다 (번역문을 넣었거나 공백뿐인 원문을 버릴 때). */
    private void clearTranslateSource() {
        resetTranslateBuffer();
        showTranslateSource("");
    }

    /**
     * 번역 줄에서 엔터: 원문이 있으면 번역해 입력란에 넣는다 (이미 옮겨 본 글이면 기억해 둔 결과를 바로). 원문이 비었으면 false를
     * 돌려주어 입력란에 원래 엔터(보내기·줄바꿈)를 보내게 한다. 그래서 '치고 엔터(번역) → 엔터(보내기)'로 쓴다.
     */
    private boolean translateEnter() {
        String src = search + searchComposing;
        if (src.strip().isEmpty()) {
            if (!src.isEmpty()) clearTranslateSource();   // 공백뿐이면 버린다
            return false;
        }
        TranslateSession.Request r = translateSession.prepare(src);
        translateLatest = r.seq;
        if (translator == null) return true;   // 원문 아래에 키 안내가 떠 있다
        if (TranslateSession.tooLong(r)) {
            translateNotice(L.t("글이 너무 길어 번역할 수 없습니다 (" + TranslateSession.MAX_CHARS + "자까지)",
                    "Too long to translate (up to " + TranslateSession.MAX_CHARS + " characters)"));
            return true;
        }
        Translator.Result hit = translateSession.cached(r);
        if (hit != null) onTranslated(r, hit);
        else sendTranslation(r);
        return true;
    }

    /** 언어 버튼: 설정에서 고른 즐겨찾는 언어를 차례로 오간다. 고른 언어는 기억한다. */
    private void cycleTranslateTarget() {
        java.util.List<String> favorites = translateFavorites;
        if (favorites.size() < 2) {
            translateNotice(L.t("설정 › 번역에서 즐겨 찾는 언어를 추가하면 눌러서 바꿀 수 있습니다",
                    "Choose more favorite languages in Translation settings to switch here"));
            return;
        }
        String target = TranslateTargets.next(translateSession.target(), favorites);
        prefs.setTranslateTarget(target);
        translateSession.configure(target);
        updateTranslate();   // 언어 버튼의 글도 고친다
    }

    /** 언어 버튼의 글 ("→ EN")과 읽어 주는 글 (언어 이름). */
    private void showTranslateTarget() {
        String target = translateSession.target();
        translateDir.setText(TranslateTargets.label(target, translateFavorites));
        translateDir.setContentDescription(L.t("번역할 언어: ", "Translate into: ") + TranslateLanguages.name(target)
                + L.t(". 눌러서 바꾸기", ". Tap to change"));
    }

    private void showTranslateSource(String src) {
        if (translateText == null) return;
        translateText.setEmpty(src.isEmpty());
        if (src.isEmpty()) {
            translateText.setText(L.t("번역할 내용 입력", "Type to translate"));
            translateText.setTextColor(theme.hint);
        } else {
            translateText.setText(src);
            // 입력이 입력란으로 가는 동안 원문은 회색이다.
            translateText.setTextColor(translateFocus ? theme.text : theme.hint);
        }
        restartTranslateCaret();
        showTranslateTarget();
    }

    /** 오류·너무 긴 글 안내가 원문 아래에 떠 있는 시간. 그동안 칩은 잠시 사라진다. */
    private static final long TRANSLATE_NOTICE_MS = 2000;
    /** 원문 아래에 잠시 떠 있는 안내 (없으면 null). */
    private String translateNoticeText;
    /** 번역을 기다리는 중인지 (원문 아래에 '번역 중…'이 뜬다). */
    private boolean translateBusy;
    private final Runnable clearTranslateNotice = () -> {
        translateNoticeText = null;
        applyTranslateStrip();
    };

    /** 키가 없을 때의 안내 (엔진과 상관없이 같다. 원문 아래에 계속 떠 있고, 누르면 설정을 연다). */
    private static String noKeyText() {
        return L.t("API 키를 넣어 주세요. (눌러서 설정 열기)", "Add an API key. (Tap to open settings)");
    }

    /** 오류·너무 긴 글: 원문 아래에 2초 동안 띄운다 (그동안 칩은 잠시 사라진다). */
    private void translateNotice(String message) {
        if (message == null || message.isEmpty()) return;
        translateNoticeText = message;
        main.removeCallbacks(clearTranslateNotice);
        main.postDelayed(clearTranslateNotice, TRANSLATE_NOTICE_MS);
        applyTranslateStrip();
    }

    /** 번역을 기다리는 동안 원문 아래에 '번역 중…'을 띄운다 (칩은 그동안 사라진다). */
    private void setTranslating(boolean on) {
        if (translateBusy == on) return;
        translateBusy = on;
        if (on) {   // 새 번역을 보내면 지난 안내는 지운다
            translateNoticeText = null;
            main.removeCallbacks(clearTranslateNotice);
        }
        applyTranslateStrip();
    }

    /** 안내를 모두 지운다 (번역 줄을 닫을 때). */
    private void clearTranslateNotices() {
        translateBusy = false;
        translateNoticeText = null;
        main.removeCallbacks(clearTranslateNotice);
        applyTranslateStrip();
    }

    /**
     * 원문 아래 줄: 안내가 있으면 안내 글을, 없으면 칩을 보인다. 안내는 키 없음(계속), 번역 중(기다리는 동안), 오류·너무 긴 글(2초)의
     * 차례로 고른다.
     */
    private void applyTranslateStrip() {
        if (translateChips == null) return;
        boolean noKey = translator == null;
        String message = noKey ? noKeyText() : translateBusy ? L.t("번역 중…", "Translating…") : translateNoticeText;
        boolean note = message != null;
        if (note) {
            translateNote.setText(message);
            translateNote.setTextColor(noKey || !translateBusy ? theme.accent : theme.hint);
        }
        translateNote.setVisibility(note ? View.VISIBLE : View.GONE);
        translateNote.setClickable(noKey);
        translateClipChip.setVisibility(!note && translateClipText != null ? View.VISIBLE : View.GONE);
        translateSelChip.setVisibility(!note && translateSelectionShown ? View.VISIBLE : View.GONE);
        // 되돌리기 칩은 늘 보이고, 되돌릴 번역이 없으면 흐리게 해 누를 수 없게 한다.
        translateUndoChip.setVisibility(note ? View.GONE : View.VISIBLE);
        boolean canUndo = translateUndo != null;
        translateUndoChip.setEnabled(canUndo);
        translateUndoChip.setAlpha(canUndo ? 1f : 0.38f);
        translateClipboardChip.setVisibility(note ? View.GONE : View.VISIBLE);
        translateChipGapL.setVisibility(note ? View.GONE : View.VISIBLE);
        translateChipGapR.setVisibility(note ? View.GONE : View.VISIBLE);
    }

    /** 원문 아래 칩 줄의 높이: 도구 막대와 같다 (칩도 도구 막대 칩과 같은 크기). */
    private int translateStripHeight() {
        return toolbarHeight;
    }

    /**
     * 칩 줄을 지금 상태에 맞춘다: 클립보드의 가장 최근 글(민감한 정보로 표시된 복사와 이미지는 빼고)이 있으면 복사한 글 칩,
     * 입력란에서 글자를 선택해 두었으면 '선택 내용 번역' 칩. 키가 없으면 칩을 보이지 않는다.
     */
    private void updateTranslateChips() {
        if (translateChips == null) return;
        String clip = translator != null ? clipboardText() : null;
        translateClipText = clip;
        if (clip != null) {
            String preview = clip.replaceAll("\\s+", " ").trim();
            if (preview.length() > 60) preview = preview.substring(0, 60);
            translateClipChip.setLabel(preview);
            translateClipChip.setContentDescription(L.t("복사한 내용 번역: ", "Translate copied text: ") + preview);
        }
        translateSelectionShown = translator != null && selStart >= 0 && selEnd >= 0 && selStart != selEnd;
        applyTranslateStrip();   // 안내가 떠 있으면 칩은 그동안 감춘다
    }

    /** 클립보드의 가장 최근 글. 없거나, 이미지이거나, 민감한 정보로 표시된 복사(비밀번호 등)면 null. 아주 긴 글은 앞부분만. */
    private String clipboardText() {
        if (clipboard == null) return null;
        try {
            ClipData clip = clipSwap.userClip();
            if (clip == null || clip.getItemCount() == 0) return null;
            ClipDescription desc = clip.getDescription();
            PersistableBundle extras = desc != null ? desc.getExtras() : null;
            if (extras != null && extras.getBoolean(SENSITIVE_EXTRA, false)) return null;
            ClipData.Item first = clip.getItemAt(0);
            if (first.getUri() != null || first.getText() == null) return null;
            CharSequence text = first.getText();
            // 번역 한도보다 조금 더 가져온다 (넘치면 번역할 때 너무 길다고 알린다).
            int max = TranslateSession.MAX_CHARS * 2 + 1;
            String t = (text.length() > max ? text.subSequence(0, max) : text).toString();
            return t.strip().isEmpty() ? null : t;
        } catch (RuntimeException e) {
            return null;   // 클립보드를 읽지 못했다
        }
    }

    /**
     * 칩을 눌렀다: 글을 원문 칸에 넣고 바로 번역한다 (엔터를 누른 것과 같다). 복사한 글은 지금 원문 뒤에 붙이고,
     * 선택한 글은 원문을 바꾼다. 선택한 글의 번역문은 입력란의 선택 영역을 바꿔 들어간다.
     */
    private void translateFrom(String text, boolean replace) {
        if (text == null || text.isEmpty() || panel != PANEL_TRANSLATE) return;
        // 조합 중인 글자는 지금 입력하던 자리(원문 칸, 또는 입력란)에 먼저 확정한다.
        if (!composer.isEmpty() || hadComposing) commitComposing();
        if (replace) {
            search.setLength(0);
            searchComposing = "";
        }
        search.append(text);
        updateTranslate();
        translateEnter();
    }

    /** '선택 내용 번역' 칩: 입력란에서 선택한 글. */
    private void translateSelection() {
        InputConnection ic = getCurrentInputConnection();
        CharSequence sel = ic != null ? ic.getSelectedText(0) : null;
        if (sel == null || sel.length() == 0) return;
        translateFrom(sel.toString(), true);
    }

    /** 번역 줄을 만든다 (처음 열 때. 쓰지 않는 사람은 뷰를 만들지 않는다). */
    private void ensureTranslateBar() {
        if (translateBar != null || topSlot == null || column == null) return;
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setVisibility(View.GONE);
        // 이모지 검색줄과 같은 모양: 도구 막대 높이, 도구 막대 칩과 같은 높이의 칩 (sizeToolbar·applyToolbarEdges가 맞춘다).
        translateBack = new IconButton(this, Icons.BACK, theme.text, theme.keyPressed, L.t("번역 닫기", "Close translation"));
        translateBack.setOnClickListener(v -> {
            feedback.onToolbar();
            showPanel(PANEL_KEYBOARD);
        });
        bar.addView(translateBack, new LinearLayout.LayoutParams(Ui.dp(this, 44), ViewGroup.LayoutParams.MATCH_PARENT));
        translatePill = new LinearLayout(this);
        translatePill.setGravity(Gravity.CENTER_VERTICAL);
        translatePill.setBackground(Ui.round(theme.functionKey, Ui.chipRadius(this)));
        Neu.apply(translatePill, theme, theme.functionKey, Ui.chipRadius(this));
        translatePill.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 6), 0);
        translatePill.setOnClickListener(v -> setTranslateFocus(true));   // 원문 칸을 누르면 다시 원문에 입력한다
        IconButton icon = new IconButton(this, Icons.TRANSLATE, theme.hint, theme.keyPressed, null);
        icon.setClickable(false);
        translatePill.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 28), ViewGroup.LayoutParams.MATCH_PARENT));
        translateText = new CaretText(this, theme.accent);
        translateText.setSingleLine(true);
        translateText.setEllipsize(TextUtils.TruncateAt.START);   // 긴 글은 끝(지금 치는 곳)이 보이게
        translateText.setGravity(Gravity.CENTER_VERTICAL);
        translateText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        translateText.setPadding(Ui.dp(this, 6), 0, 0, 0);
        translatePill.addView(translateText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        translateDir = new TextView(this);
        translateDir.setGravity(Gravity.CENTER);
        translateDir.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        translateDir.setTypeface(Ui.bold(this));
        translateDir.setTextColor(theme.accent);
        translateDir.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        translateDir.setBackground(Ui.keyPress(theme.keyPressed, null, Ui.chipRadius(this)));
        translateDir.setOnClickListener(v -> {
            feedback.onToolbar();
            cycleTranslateTarget();
        });
        translatePill.addView(translateDir, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(0, Ui.chipHeight(this, toolbarHeightPx()), 1f);
        pillLp.leftMargin = Ui.dp(this, 2);
        pillLp.rightMargin = Ui.dp(this, 2);
        bar.addView(translatePill, pillLp);
        bar.setPadding(toolbar.getPaddingLeft(), 0, toolbar.getPaddingRight(), 0);
        topSlot.addView(bar);
        translateBar = bar;

        // 원문 아래 줄: 칩들 (방금 복사한 내용 칩과 같은 모양), 안내가 있으면 그동안 칩 대신 안내 글.
        translateClipChip = new ClipChip(this, theme.text, theme.hint, theme.key, theme.keyPressed);
        Neu.apply(translateClipChip, theme, theme.key, Ui.chipRadius(this));
        if (theme.metro) translateClipChip.setPressedInk(theme.onAccent);
        translateClipChip.setOnClickListener(v -> {
            feedback.onToolbar();
            translateFrom(translateClipText, false);
        });
        translateSelChip = new EditChip(this, Icons.TRANSLATE, L.t("선택 내용 번역", "Translate selection"),
                theme.text, theme.key, theme.keyPressed);
        Neu.apply(translateSelChip, theme, theme.key, Ui.chipRadius(this));
        if (theme.metro) translateSelChip.setPressedInk(theme.onAccent);
        translateSelChip.setOnClickListener(v -> {
            feedback.onToolbar();
            translateSelection();
        });
        translateChips = new LinearLayout(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                // 폭이 정해진 칩(클립보드·선택 내용 번역·되돌리기) 자리를 먼저 남기고, 복사한 글 칩은 남은 폭 안에서 내용만큼만
                // (길면 …로 줄인다).
                int full = MeasureSpec.getSize(widthSpec);
                int room = full - getPaddingLeft() - getPaddingRight();
                for (View fixed : translateFixedChips) {
                    if (fixed.getVisibility() == GONE) continue;
                    LinearLayout.LayoutParams sl = (LinearLayout.LayoutParams) fixed.getLayoutParams();
                    room -= sl.width + sl.leftMargin + sl.rightMargin;
                }
                LinearLayout.LayoutParams cl = (LinearLayout.LayoutParams) translateClipChip.getLayoutParams();
                // 복사한 글 칩은 줄 전체 너비의 절반까지만.
                room = Math.max(0, Math.min(room - cl.leftMargin - cl.rightMargin, full / 2));
                translateClipChip.measure(MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(Math.max(0, cl.height), MeasureSpec.EXACTLY));
                cl.width = translateClipChip.getMeasuredWidth();
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        translateChips.setGravity(Gravity.CENTER);
        translateChips.setPadding(toolbar.getPaddingLeft(), 0, toolbar.getPaddingRight(), 0);
        translateChips.setVisibility(View.GONE);
        // [클립보드][빈 자리][복사한 글][선택 내용 번역][빈 자리][되돌리기]: 클립보드는 왼쪽 끝, 되돌리기는 오른쪽 끝,
        // 가운데 두 칩은 남는 자리의 가운데에.
        translateClipboardChip = new EditChip(this, Icons.CLIPBOARD, L.t("클립보드", "Clipboard"),
                theme.text, theme.key, theme.keyPressed);
        Neu.apply(translateClipboardChip, theme, theme.key, Ui.chipRadius(this));
        if (theme.metro) translateClipboardChip.setPressedInk(theme.onAccent);
        translateClipboardChip.setIconOnly(true);
        translateClipboardChip.setContentDescription(L.t("클립보드에서 골라 번역", "Pick from the clipboard to translate"));
        translateClipboardChip.setOnClickListener(v -> {
            feedback.onToolbar();
            openTranslateClipboard();
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(translateClipboardChip.wrapWidth(),
                Ui.chipHeight(this, toolbarHeight));
        blp.leftMargin = blp.rightMargin = Ui.dp(this, 2);
        translateChips.addView(translateClipboardChip, blp);
        translateChipGapL = new View(this);
        translateChips.addView(translateChipGapL, new LinearLayout.LayoutParams(0, 1, 1f));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, toolbarHeight);
        clp.leftMargin = clp.rightMargin = Ui.dp(this, 2);
        translateChips.addView(translateClipChip, clp);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(translateSelChip.wrapWidth(),
                Ui.chipHeight(this, toolbarHeight));
        elp.leftMargin = elp.rightMargin = Ui.dp(this, 2);
        translateChips.addView(translateSelChip, elp);
        translateChipGapR = new View(this);
        translateChips.addView(translateChipGapR, new LinearLayout.LayoutParams(0, 1, 1f));
        translateUndoChip = new EditChip(this, Icons.UNDO, L.t("되돌리기", "Undo"), theme.text, theme.key, theme.keyPressed);
        Neu.apply(translateUndoChip, theme, theme.key, Ui.chipRadius(this));
        if (theme.metro) translateUndoChip.setPressedInk(theme.onAccent);
        translateUndoChip.setIconOnly(true);
        translateUndoChip.setContentDescription(L.t("방금 넣은 번역 되돌리기", "Undo the last translation"));
        translateUndoChip.setOnClickListener(v -> {
            feedback.onToolbar();
            undoTranslation();
        });
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(translateUndoChip.wrapWidth(),
                Ui.chipHeight(this, toolbarHeight));
        ulp.leftMargin = ulp.rightMargin = Ui.dp(this, 2);
        translateChips.addView(translateUndoChip, ulp);
        translateFixedChips = new View[]{translateClipboardChip, translateSelChip, translateUndoChip};
        translateNote = new TextView(this);
        translateNote.setSingleLine(true);
        translateNote.setEllipsize(TextUtils.TruncateAt.END);
        translateNote.setGravity(Gravity.CENTER);
        translateNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        translateNote.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        translateNote.setVisibility(View.GONE);
        translateNote.setOnClickListener(v -> {   // 키가 없을 때만 누를 수 있다: 설정을 연다
            // 번역 메뉴를 열고 키(리소스) 만들기 버튼을 깜빡여 알려 준다.
            if (translator == null) openSettings(SettingsActivity.SECTION_TRANSLATE, SettingsActivity.signupLabel(translateEngine));
        });
        translateChips.addView(translateNote, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        column.addView(translateChips, column.indexOfChild(resultScroll) + 1,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, translateStripHeight()));
        sizeTranslateBar();
    }

    /** 번역 줄의 칩 높이를 도구 막대에 맞춘다 (sizeToolbar에서도 부른다). */
    private void sizeTranslateBar() {
        if (translateBar == null) return;
        translateBack.setToolbarStyle(theme, toolbarHeight);
        int chipH = Ui.chipHeight(this, toolbarHeight);
        ViewGroup.LayoutParams lp = translatePill.getLayoutParams();
        if (lp.height != chipH) {
            lp.height = chipH;
            translatePill.setLayoutParams(lp);
        }
        setHeight(translateChips, translateStripHeight());
        setHeight(translateClipChip, toolbarHeight);
        setHeight(translateSelChip, chipH);
        setHeight(translateUndoChip, chipH);
        setHeight(translateClipboardChip, chipH);
    }

    // ---------------------------------------------------------------- 클립보드

    @Override
    public void onPrimaryClipChanged() {
        if (panel == PANEL_TRANSLATE) updateTranslateChips();   // 번역 줄의 복사한 글 칩
        if (copyPending) {
            // 비밀번호 입력란에서 요청한 복사가 실제로 됐다.
            copyPending = false;
            main.removeCallbacks(copyRefused);
            notice(L.t("복사했습니다", "Copied"));
        }
        if (clipboard == null) return;
        boolean history = prefs.clipboardHistory(), chip = prefs.clipboardChip();
        // 기록도 칩도 쓰지 않으면 복사한 내용을 읽지 않는다 (붙여 넣으려고 클립보드를 빌린 동안은 새로 복사했는지 알아야 한다).
        if (!history && !chip && !clipSwap.borrowed()) return;
        ClipData clip;
        try {
            clip = clipboard.getPrimaryClip();
        } catch (RuntimeException e) {
            return;
        }
        // 키보드가 붙여 넣으려고 잠깐 담은 글이거나 되돌린 원래 내용이다: 새로 복사한 것이 아니다.
        if (ClipSwap.isOwn(clip)) return;
        if (clip != null) clipSwap.forget();
        if (!history && !chip) return;
        if (clip == null || clip.getItemCount() == 0) {
            dismissClipChip();   // 클립보드를 비웠다
            return;
        }
        ClipDescription desc = clip.getDescription();
        PersistableBundle extras = desc != null ? desc.getExtras() : null;
        boolean sensitive = extras != null && extras.getBoolean(SENSITIVE_EXTRA, false);
        ClipData.Item first = clip.getItemAt(0);
        String imageMime = imageMime(desc, first.getUri());
        // 키보드가 붙여 넣으려고 담은 이미지는 이미 붙여 넣었거나 그렇다고 알렸다: 칩으로 다시 띄우지 않는다.
        boolean own = ownPastedClip != null && ownPastedClip.equals(first.getUri());
        ownPastedClip = null;
        if (chip && own) {
            dismissClipChip();
        } else if (chip) {
            // 방금 복사한 텍스트나 이미지를 칩으로 띄운다. 비밀번호처럼 민감한 정보도 붙여 넣을 수 있게 하되 내용은 가린다.
            if (first.getUri() == null && first.getText() != null) offerClipChip(first.getText(), sensitive);
            else if (imageMime != null) offerClipImageChip(imageMime);
            else dismissClipChip();
        }
        // 비밀번호 관리자 등이 민감 정보로 표시한 복사와, 비밀번호 입력란에서 한 복사(글자가 보이게 바꾼 칸 포함)는
        // 클립보드 기록에 저장하지 않는다 (설정에서 '민감한 정보도 저장'을 켠 경우만 저장한다). 키보드가 내려가 있을 때의 복사는 다른 앱에서 한 것이라 지난 입력란을 따르지 않는다.
        if (!history || ((sensitive || (passwordField && !windowHidden)) && !prefs.clipboardSensitive())) return;
        if (imageMime != null) {
            if (prefs.clipboardImages()) saveClipImage(first.getUri(), imageMime);
            return;
        }
        CharSequence text = first.getText();
        if (text == null) return;
        // 아주 긴 텍스트를 통째로 문자열로 만들지 않고, 저장할 길이만큼만 잘라 온다.
        boolean cut = text.length() > ClipboardHistory.MAX_LENGTH;
        final String s = cut ? text.subSequence(0, ClipboardHistory.MAX_LENGTH).toString() : text.toString();
        // 잘라 저장하는 글의 서식은 두지 않는다: 붙여 넣으면 자르기 전의 글이 나온다.
        final String html = cut ? null : first.getHtmlText();
        final long now = System.currentTimeMillis();
        runIo(() -> {
            clipHistory.add(s, html, now);
            main.post(() -> {
                if (clipShown()) refreshClipboard();
            });
        });
    }

    /** 복사한 것이 이미지면 그 형식(image/...), 아니면 null. */
    private String imageMime(ClipDescription desc, Uri uri) {
        if (uri == null || !"content".equals(uri.getScheme())) return null;
        if (desc != null) {
            for (int i = 0; i < desc.getMimeTypeCount(); i++) {
                String m = ClipboardHistory.cleanMime(desc.getMimeType(i));
                if (m != null && !m.equals("image/*")) return m;
            }
        }
        try {
            return ClipboardHistory.cleanMime(getContentResolver().getType(uri));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 이미지 원본을 그대로 복사하고 미리보기를 만들어 기록에 넣는다 (이 키보드가 클립보드에 넣은 이미지면 앞으로 옮기기만 한다). */
    private void saveClipImage(Uri uri, String mime) {
        final long now = System.currentTimeMillis();
        final String own = ClipImageProvider.idOf(this, uri);
        runIo(() -> {
            String id = own != null ? own
                    : ClipImages.save(getContentResolver(), uri, clipHistory.imageDir(), getCacheDir());
            if (id == null) return;
            clipHistory.addImage(id, mime, now);
            main.post(() -> {
                if (own == null) clipSwap.rememberImage(uri, ClipImageProvider.uri(this, id, mime));
                if (clipShown()) refreshClipboard();
            });
        });
    }

    private void refreshClipboard() {
        if (clipPanel == null) return;
        final int request = ++clipboardRefresh;
        final boolean enabled = prefs.clipboardHistory();
        clipPanel.setSplitPinned(prefs.clipboardSplitPinned());
        clipPanel.setFormattedPaste(!translateClipOpen);
        clipPanel.setLimits(prefs.clipboardMaxItems(), prefs.clipboardMaxImages(), prefs.clipboardExpireHours(),
                prefs.clipboardMaxPinned());
        if (!enabled) {
            clipPanel.show(Collections.emptyList(), false, currentClipText());
            return;
        }
        runIo(() -> {
            if (request != clipboardRefresh) return;
            List<ClipboardHistory.Item> items = clipHistory.items(System.currentTimeMillis());
            main.post(() -> {
                if (request == clipboardRefresh && clipPanel != null && clipShown()) clipPanel.show(items, true, null);
            });
        });
    }

    private String currentClipText() {
        if (clipboard == null) return null;
        try {
            ClipData clip = clipSwap.userClip();
            if (clip == null || clip.getItemCount() == 0) return null;
            CharSequence t = clip.getItemAt(0).getText();
            if (t == null) return null;
            return t.length() > ClipboardHistory.MAX_LENGTH
                    ? t.subSequence(0, ClipboardHistory.MAX_LENGTH).toString() : t.toString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public void onClipPaste(String text) {
        feedback.onKey(null);
        pasteClip(text, null, false);
    }

    /** 길게 눌러 뜬 팝업에서 '서식을 유지하며 붙여넣기'를 골랐다 (누르는 소리·진동은 팝업이 냈다). */
    @Override
    public void onClipPasteFormatted(String text, String html) {
        pasteClip(text, html, true);
    }

    private void pasteClip(String text, String html, boolean formatted) {
        if (translateClipOpen) {   // 번역 줄의 클립보드: 닫고 그 글을 원문에 넣어 바로 번역한다
            closeTranslateClipboard();
            translateFrom(text, false);
            return;
        }
        if (formatted) pasteFormatted(text, html);
        else pasteText(text);
        closeClipboardAfterUse();
    }

    @Override
    public void onClipPasteImage(ClipboardHistory.Item item) {
        feedback.onKey(null);
        if (translateClipOpen) {
            closeTranslateClipboard();
            translateNotice(L.t("이미지는 번역할 수 없습니다", "Images can't be translated"));
            return;
        }
        pasteImage(item);
        closeClipboardAfterUse();
    }

    /** '항목 입력 후 클립보드 닫기'가 켜져 있으면 클립보드 창을 닫고 자판으로 돌아간다. */
    private void closeClipboardAfterUse() {
        if (prefs.clipboardCloseOnUse() && panel == PANEL_CLIPBOARD) showPanel(clipReturnPanel);
    }

    @Override
    public void onClipThumbnail(ClipboardHistory.Item item, java.util.function.Consumer<Bitmap> done) {
        File f = ClipboardHistory.thumbnail(clipHistory.imageDir(), item.text);
        runIo(() -> {
            Bitmap b;
            try {
                // 불투명한 미리보기(JPEG)는 픽셀당 2바이트로 (클립보드 카드의 작은 미리보기라 색 차이가 보이지 않는다).
                b = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(f), (decoder, info, src) -> {
                    decoder.setMemorySizePolicy(android.graphics.ImageDecoder.MEMORY_POLICY_LOW_RAM);
                    decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                });
            } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) {
                b = null;
            }
            final Bitmap bitmap = b;
            main.post(() -> done.accept(bitmap));
        });
    }

    /**
     * 이미지를 붙여 넣는다. 입력란이 이미지를 받으면 바로 넣고, 받지 않으면 시스템 클립보드에 담아
     * 앱의 붙여넣기 메뉴로 넣을 수 있게 한다.
     */
    private void pasteImage(ClipboardHistory.Item item) {
        if (!ClipboardHistory.original(clipHistory.imageDir(), item.text).isFile()) {
            notice(L.t("이미지 파일이 없습니다", "Image file missing"));
            refreshClipboard();
            return;
        }
        if (pasteImageUri(ClipImageProvider.uri(this, item.text, item.mime), item.mime)
                && clipChipImageMime != null && item.text.equals(primaryClipImageId())) {
            dismissClipChip();
        }
    }

    /**
     * 이 앱이 건네는 이미지(ClipImageProvider 주소)를 붙여 넣는다. 입력란이 그 형식을 받으면 키보드가 바로 넣고 (commitContent),
     * 받는다고 알리지 않은 입력란이면 클립보드에 담고 앱의 붙여넣기를 실행한다 (pasteFromMenu): 키보드에서 이미지를 받는다고
     * 알리지는 않지만 붙여넣기로는 이미지를 받는 앱이 많다. 붙여넣었으면(으로 보이면) true.
     */
    private boolean pasteImageUri(Uri uri, String mime) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null && acceptsContent(getCurrentInputEditorInfo(), mime)) {
            commitComposing();
            InputContentInfo info = new InputContentInfo(uri, new ClipDescription(L.t("이미지", "Image"), new String[]{mime}));
            if (ic.commitContent(info, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)) return true;
        }
        if (clipboard != null) {
            try {
                ownPastedClip = uri;   // 이 변경으로는 '방금 복사한 내용' 칩을 띄우지 않는다
                clipboard.setPrimaryClip(ClipData.newUri(getContentResolver(), L.t("이미지", "Image"), uri));
            } catch (RuntimeException e) {
                ownPastedClip = null;
                notice(L.t("여기에는 이미지를 붙여넣을 수 없습니다", "Can't paste images here"));
                return false;
            }
            if (ic != null && pasteFromMenu(ic, uri)) return true;
            notice(L.t("여기에는 이미지를 바로 붙여넣을 수 없어 클립보드에 담았습니다.", "Can't paste images directly here, so it was copied to the clipboard."));
            return false;
        }
        notice(L.t("여기에는 이미지를 붙여넣을 수 없습니다", "Can't paste images here"));
        return false;
    }

    /** 키보드가 붙여 넣으려고 클립보드에 담은 이미지 (그 변경으로는 '방금 복사한 내용' 칩을 띄우지 않는다). */
    private Uri ownPastedClip;

    /**
     * 클립보드에 있는 이미지(uri)를 입력란의 붙여넣기로 넣는다 (사용자가 길게 눌러 '붙여넣기'를 고른 것과 같다).
     * 입력란이 붙여넣기를 받지 않으면 false. 이미지를 받지 못하는 글자 칸은 안드로이드가 이미지 대신 그 주소를 글자로 넣는데,
     * 그러면 바로 지우고 넣을 수 없다고 알린다 (그 판단은 붙여넣기가 끝난 뒤라 이때는 true를 돌려준다).
     */
    private boolean pasteFromMenu(InputConnection ic, Uri uri) {
        commitComposing();
        if (!ic.performContextMenuAction(android.R.id.paste)) return false;
        mirror.forget();   // 무엇이 들어갔는지는 앱이 정한다
        final String text = uri.toString();
        // 입력 연결의 요청은 보낸 차례대로 처리되므로, 붙여넣기 뒤에 묻는 커서 앞 글은 붙여넣은 결과다.
        main.post(() -> {
            CharSequence before = ic.getTextBeforeCursor(text.length(), 0);
            if (before == null || !text.contentEquals(before)) return;
            ic.deleteSurroundingText(text.length(), 0);
            mirror.forget();
            notice(L.t("여기에는 이미지를 붙여넣을 수 없습니다", "Can't paste images here"));
        });
        return true;
    }

    private static boolean acceptsContent(EditorInfo info, String mime) {
        if (info == null || info.contentMimeTypes == null) return false;
        for (String accepted : info.contentMimeTypes) {
            if (ClipDescription.compareMimeTypes(mime, accepted)) return true;
        }
        return false;
    }

    /**
     * 클립보드의 글을 서식을 지키며 붙여 넣는다: 시스템 클립보드에 잠깐 담고 앱의 붙여넣기를 실행해, 복사하고 바로 붙여 넣은 것과
     * 같게 한다. 원래 클립보드 내용은 잠시 뒤 되돌린다. 비밀번호 칸과 붙여넣기 메뉴가 없는 터미널 등에는 글자로 넣는다.
     * 민감한 정보도 저장하는 설정이면 이 글이 민감한지 알 수 없으므로, 시스템이 내용을 화면에 띄우지 않게 한다.
     */
    private void pasteFormatted(String text, String html) {
        if (clipSwap == null || passwordField || !textField() || !clipSwap.put(text, html, prefs.clipboardSensitive())) {
            pasteText(text);
            return;
        }
        if (beginEdit()) {
            getCurrentInputConnection().performContextMenuAction(android.R.id.paste);
            endEdit();
            dismissClipChipFor(text);
        }
        clipSwap.restoreLater();
    }

    /** 방금 복사한 것과 같은 글을 붙여 넣었으면 칩을 거둔다. */
    private void dismissClipChipFor(String text) {
        if (!clipChipActive || clipChipTextLength != text.length()) return;
        CharSequence clip = primaryClipText();
        if (clip != null && text.contentEquals(clip)) dismissClipChip();
    }

    /** 텍스트를 커서 자리에 붙여 넣는다 (키를 누르는 소리·진동은 부르는 쪽이 정한다). */
    private void pasteText(String text) {
        dismissDeleteUndo();
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            commitComposing();
            ic.commitText(text, 1);
            mirror.commit(text);
            // 클립보드 창·고정 항목 등에서 방금 복사한 것과 같은 글을 붙여 넣었으면 칩을 거둔다.
            dismissClipChipFor(text);
        }
    }

    @Override
    public void onClipChipPress() {
        feedback.onToolbar();
    }

    /** 클립보드 창을 닫으면 돌아갈 화면: 자판, 또는 클립보드 창을 연 텍스트 편집 창. */
    private int clipReturnPanel = PANEL_KEYBOARD;

    @Override
    public void onClipBack() {
        if (translateClipOpen) {
            closeTranslateClipboard();
            return;
        }
        showPanel(clipReturnPanel);
    }

    /** 클립보드 창이 보이는지 (클립보드 창, 또는 번역 줄 아래에 연 클립보드). */
    private boolean clipShown() {
        return panel == PANEL_CLIPBOARD || (translateClipOpen && panel == PANEL_TRANSLATE);
    }

    /** 번역 줄의 클립보드 칩: 번역 줄은 그대로 두고 그 아래(자판과 칩 줄 자리)에 클립보드 창을 연다. */
    private void openTranslateClipboard() {
        if (panel != PANEL_TRANSLATE || content == null) return;
        commitComposing();   // 조합 중인 글자는 원문에 확정해 둔다
        ensureClipPanel();
        translateClipOpen = true;
        keyboard.cancelAll();
        clipPanel.setVisibility(View.VISIBLE);
        refreshClipboard();
        updatePanelSizes();
    }

    private void closeTranslateClipboard() {
        if (!translateClipOpen) return;
        translateClipOpen = false;
        schedulePanelTrim();
        if (clipPanel != null) {
            clipPanel.dismissDialog();
            clipPanel.setVisibility(View.GONE);
        }
        updatePanelSizes();
        updateTranslateChips();
    }

    // ---------------------------------------------------------------- 텍스트 편집 창

    /** 텍스트 편집 창의 선택 모드: 켜져 있으면 이동 버튼이 커서 대신 선택 영역의 움직이는 끝을 옮긴다. */
    private boolean editSelecting;

    /** 텍스트 편집 창을 연다. 이미 열려 있으면 닫고 자판으로 돌아간다. */
    private void toggleTextEdit() {
        showPanel(panel == PANEL_TEXT_EDIT ? PANEL_KEYBOARD : PANEL_TEXT_EDIT);
    }

    /** 입력란에 선택한 글자가 있는지 (입력란이 알려 준 위치로). */
    private boolean hasSelection() {
        return selStart >= 0 && selEnd >= 0 && selStart != selEnd;
    }

    /** 선택 모드를 켜거나 끈다. 켤 때의 커서(선택 영역이 있으면 그 시작점)가 움직이지 않는 끝이 된다. 꺼도 선택은 남는다. */
    private void setEditSelecting(boolean on) {
        if (on && !editSelecting) {
            commitComposing();
            selectAnchor = selStart;
        }
        editSelecting = on;
        if (textEditPanel != null) textEditPanel.setSelecting(on);
    }

    @Override
    public void onEditBack() {
        showPanel(PANEL_KEYBOARD);
    }

    /**
     * 선택한 글자 수와 그 가운데 띄어쓰기·줄바꿈 수를 텍스트 편집 창 맨 위 줄에 보인다. 글자(코드 포인트) 단위로 세고, 아주 길게 고른 글은 입력란에서
     * 읽지 않고 위치의 차이로 센다.
     */
    private void updateEditSelectionCount() {
        if (textEditPanel == null) return;
        main.removeCallbacks(countEditSelection);
        if (!hasSelection()) {
            textEditPanel.setSelectedCount(0, 0);   // 읽을 것이 없다: 바로 지운다
            return;
        }
        // 선택한 글을 읽는 것은 앱에 묻는 일(메인 스레드에서 기다린다)이라, 선택을 밀어 넓히는 동안 바뀔 때마다 묻지 않고
        // 움직임이 잠깐 멎었을 때 한 번 읽는다.
        main.postDelayed(countEditSelection, EDIT_COUNT_DELAY_MS);
    }

    private static final long EDIT_COUNT_DELAY_MS = 80;
    private final Runnable countEditSelection = () -> {
        if (textEditPanel != null && panel == PANEL_TEXT_EDIT) countEditSelectionNow();
    };

    private void countEditSelectionNow() {
        int n = hasSelection() ? Math.abs(selEnd - selStart) : 0;
        int spaces = n == 0 ? 0 : -1;   // 선택한 글을 읽지 못하면 공백 수는 모른다
        if (n > 0 && n <= SELECTION_COUNT_READ_MAX) {
            InputConnection ic = getCurrentInputConnection();
            CharSequence sel = ic == null ? null : ic.getSelectedText(0);
            if (sel != null && sel.length() > 0) {
                n = 0;
                spaces = 0;
                for (int i = 0; i < sel.length(); ) {
                    int cp = Character.codePointAt(sel, i);
                    n++;
                    if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) spaces++;   // 띄어쓰기·탭·줄바꿈·NBSP 등
                    i += Character.charCount(cp);
                }
            }
        }
        textEditPanel.setSelectedCount(n, spaces);
    }

    /** 선택한 글을 읽어 글자 수를 셀 최대 길이 (UTF-16 단위). 넘으면 위치의 차이를 쓴다. */
    private static final int SELECTION_COUNT_READ_MAX = 5000;

    /** 텍스트 편집 창에서 지금 실행하는 동작이 누르고 있어서 되풀이하는 것인지. */
    private boolean editPressRepeat;

    @Override
    public void onEditPress(boolean repeat) {
        editPressRepeat = repeat;
        if (repeat) {
            if (cursorTickDue()) cursorTick();
        } else {
            feedback.onKey(null);
            forgetCursorEdges();   // 버튼을 새로 눌렀다: 그사이 커서가 어디로 갔는지 모르므로 새로 센다
        }
    }

    @Override
    public void onEditDrag(int dx, int dy) {
        if (panel != PANEL_TEXT_EDIT) return;
        if (editMove(dx, dy) && cursorTickDue()) cursorTick();
    }

    @Override
    public void onEditAction(int action) {
        if (panel != PANEL_TEXT_EDIT) return;
        switch (action) {
            case TextEditPanel.SELECT:
                setEditSelecting(!editSelecting);
                break;
            case TextEditPanel.SELECT_ON:
                feedback.onKey(null);   // 길게 눌러 선택 모드가 켜졌다
                setEditSelecting(true);
                break;
            case TextEditPanel.OPEN_CLIPBOARD:
                showPanel(PANEL_CLIPBOARD);
                break;
            case TextEditPanel.ENTER:
            case TextEditPanel.SPACE:
            case TextEditPanel.TAB: {
                boolean had = hasSelection();   // 고른 글자는 입력한 것으로 바뀐다
                if (action == TextEditPanel.ENTER) handleEnter();
                else if (action == TextEditPanel.SPACE) handleSpace();
                else typeTab();
                if (had) setEditSelecting(false);
                break;
            }
            case TextEditPanel.MOVE_LEFT: editMove(-1, 0); break;
            case TextEditPanel.MOVE_RIGHT: editMove(1, 0); break;
            case TextEditPanel.MOVE_UP: editMove(0, -1); break;
            case TextEditPanel.MOVE_DOWN: editMove(0, 1); break;
            case TextEditPanel.LINE_START:
            case TextEditPanel.LINE_END:
                if (beginEdit()) {
                    boolean end = action == TextEditPanel.LINE_END;
                    moveToLineEdge(end, editSelecting);
                    endEdit();
                }
                break;
            case TextEditPanel.TEXT_START:
            case TextEditPanel.TEXT_END:
                if (beginEdit()) {
                    sendCtrlKey(action == TextEditPanel.TEXT_END ? KeyEvent.KEYCODE_MOVE_END : KeyEvent.KEYCODE_MOVE_HOME,
                            editSelecting);
                    endEdit();
                }
                break;
            case TextEditPanel.WORD_LEFT:
            case TextEditPanel.WORD_RIGHT:
                editWord(action == TextEditPanel.WORD_RIGHT);
                break;
            case TextEditPanel.CUT:
                contextAction(android.R.id.cut);
                setEditSelecting(false);
                break;
            case TextEditPanel.COPY:
                copySelection(false);
                break;
            case TextEditPanel.PASTE:
                contextAction(android.R.id.paste);
                setEditSelecting(false);
                break;
            case TextEditPanel.SELECT_ALL:
                contextAction(android.R.id.selectAll);
                // 글 전체를 고른 채 선택 모드로: 이동 버튼은 맨 뒤 끝을 옮긴다.
                setEditSelecting(true);
                selectAnchor = 0;
                break;
            case TextEditPanel.BACKSPACE: {
                boolean had = hasSelection();
                // 되풀이 중에는 매번 선택한 글자를 앱에 묻지 않는다 (첫 번에 지웠다). 자판의 연속 삭제와 같다.
                if (beginEdit()) handleDelete(editPressRepeat && !had);
                if (had) setEditSelecting(false);
                break;
            }
            case TextEditPanel.FORWARD_DELETE:
                deleteForward();
                break;
            case TextEditPanel.UNDO:
                undo();
                break;
            case TextEditPanel.REDO:
                redo();
                break;
            default:
                break;
        }
    }

    /**
     * 텍스트 편집 창의 방향 버튼과 '선택' 밀기: 가로 dx, 세로 dy칸 옮긴다 (밀기는 둘 다일 수 있다). 선택 모드면 선택 영역의
     * 움직이는 끝을 옮긴다. 둘 다면 좌우를 먼저 옮긴다: 좌우는 커서 위치를 바로 정하지만, 위아래는 방향 키를 보내 앱이 처리할
     * 때까지 커서 위치를 모른다.
     */
    private boolean editMove(int dx, int dy) {
        boolean moved = false;
        if (editSelecting) {
            if (dx != 0) moved = editExtend(dx < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT, dx < 0);
            if (dy != 0 && multiLineField()) {
                moved |= editExtend(dy < 0 ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_DOWN, dy < 0);
            }
        } else {
            if (dx != 0) moved = moveCursor(dx);
            if (dy != 0) moved |= moveCursorVertical(dy);
        }
        return moved;
    }

    /** 탭 글자를 넣는다. 글을 알려 주지 않는 입력란(터미널 등)에는 Tab 키를 보낸다. */
    private void typeTab() {
        if (!beginEdit()) return;
        if (textField()) getCurrentInputConnection().commitText("\t", 1);
        else sendDownUpKeyEvents(KeyEvent.KEYCODE_TAB);
        endEdit();
    }

    /** 선택 영역의 움직이는 끝을 Shift+방향 키로 옮긴다. 글의 맨 앞·맨 뒤면 보내지 않는다 (포커스가 넘어가지 않게). */
    private boolean editExtend(int keyCode, boolean backward) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return false;
        // 그사이 입력란을 눌러 선택을 바꿨다: 지금 선택의 시작점을 움직이지 않는 끝으로 삼는다.
        if (selectAnchor != selStart && selectAnchor != selEnd) selectAnchor = selStart;
        if (!selectionCanMove(ic, backward)) return false;
        extendSelection(keyCode, backward, false);
        return true;
    }

    /**
     * 단어 단위로 옮긴다. 선택 모드면 선택 영역의 움직이는 끝을 다음 단어 경계로 옮긴다: 앱마다 Ctrl+Shift+←/→ 지원이
     * 달라서 경계를 직접 찾아 선택 영역을 정하고, 글이나 위치를 알려 주지 않는 입력란에서만 그 키를 보낸다.
     */
    private void editWord(boolean right) {
        if (!beginEdit()) return;
        if (!editSelecting) {
            moveCursorByWord(right);
            endEdit();
            return;
        }
        InputConnection ic = getCurrentInputConnection();
        if (selStart < 0 || selEnd < 0) {
            sendCtrlKey(right ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT, true);
            endEdit();
            return;
        }
        if (selectAnchor != selStart && selectAnchor != selEnd) selectAnchor = selStart;
        int anchor = selectAnchor;
        int focus = anchor == selStart ? selEnd : selStart;
        int lo = Math.min(selStart, selEnd), hi = Math.max(selStart, selEnd);
        // 움직이는 끝에서 그쪽 방향의 글: 선택 영역 바깥쪽이면 커서 앞뒤 글, 안쪽으로 줄어드는 쪽이면 선택한 글이 앞에(뒤에) 붙는다.
        CharSequence around;
        if (right) {
            CharSequence after = ic.getTextAfterCursor(256, 0);
            if (focus == hi) {
                around = after;
            } else {
                CharSequence sel = ic.getSelectedText(0);
                around = sel == null ? null : TextUtils.concat(sel, after == null ? "" : after);
            }
        } else {
            CharSequence before = ic.getTextBeforeCursor(256, 0);
            if (focus == lo) {
                around = before;
            } else {
                CharSequence sel = ic.getSelectedText(0);
                around = sel == null ? null : TextUtils.concat(before == null ? "" : before, sel);
            }
        }
        if (around == null) {
            sendCtrlKey(right ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT, true);
            endEdit();
            return;
        }
        int n = com.alternative_studios.newswipe.suggest.WordBoundary.distance(around, right);
        int to = right ? focus + n : Math.max(0, focus - n);
        ic.setSelection(anchor, to);
        // 입력란이 알려 주기 전에 이어서 눌러도 이어서 움직이도록 바로 기억해 둔다.
        selStart = anchor;
        selEnd = to;
        if (textEditPanel != null) updateEditSelectionCount();
        endEdit();
    }

    /** 커서 뒤 글자 하나(선택한 글자가 있으면 그것)를 지운다. */
    private void deleteForward() {
        if (!beginEdit()) return;
        InputConnection ic = getCurrentInputConnection();
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
            offerDeleteUndo(sel, "", selectionStart());
            setEditSelecting(false);
        } else {
            // 커서 뒤 한 글자 (이모지처럼 두 칸짜리 글자면 두 칸). 글을 알려 주지 않는 입력란(터미널 등)에는 Delete 키를 보낸다.
            CharSequence after = textField() ? ic.getTextAfterCursor(2, 0) : null;
            if (after == null) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_FORWARD_DEL);
            } else if (after.length() > 0) {
                int n = after.length() > 1 && Character.isHighSurrogate(after.charAt(0))
                        && Character.isLowSurrogate(after.charAt(1)) ? 2 : 1;
                ic.deleteSurroundingText(0, n);
            }
        }
        endEdit();
    }

    @Override
    public void onClipPin(ClipboardHistory.Item item, boolean pinned) {
        runIo(() -> {
            boolean ok = clipHistory.setPinned(item, pinned);
            main.post(() -> {
                if (!ok) {
                    int max = clipHistory.maxPinned();
                    notice(L.t("최대 " + max + "개까지 고정할 수 있습니다", "Up to " + max + " pins"));
                }
                refreshClipboard();
            });
        });
    }

    @Override
    public void onClipMovePinned(ClipboardHistory.Item item, ClipboardHistory.Item after, int to) {
        runIo(() -> {
            // 화면은 이미 새 순서다. 옮기지 못했으면(그사이 지워졌거나 고정이 풀림) 저장된 대로 다시 그린다.
            if (!clipHistory.movePinned(item, after, to)) main.post(this::refreshClipboard);
        });
    }

    @Override
    public void onClipDelete(ClipboardHistory.Item item) {
        runIo(() -> {
            clipHistory.remove(item);
            main.post(this::refreshClipboard);
        });
    }

    @Override
    public void onClipClear() {
        runIo(() -> {
            clipHistory.clearUnpinned();
            main.post(this::refreshClipboard);
        });
    }
}
