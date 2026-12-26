package com.alternative_studios.newswipe.keyboard;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import com.alternative_studios.newswipe.hangul.HangulComposer;
import com.alternative_studios.newswipe.ui.Neu;

import java.util.ArrayList;
import java.util.Locale;

/**
 * 자판을 직접 그리고 터치를 처리하는 뷰. 키 하나하나를 뷰로 만들지 않아서 메모리를 적게 쓴다.
 *
 * <p>제스처:
 * <ul>
 *   <li>탭 — 키의 글자</li>
 *   <li>아래로 스와이프 — 쌍자음·이중모음 (ㄱ→ㄲ, ㅏ→ㅑ …), 모음은 왼쪽으로도 ({@link VowelSwipes})</li>
 *   <li>위·왼쪽·오른쪽으로 스와이프 — 겹받침 (ㄹ→ㄺ …, {@link FinalSwipes})</li>
 *   <li>길게 누르기 — 특수문자 팝업, 손가락을 옆으로 옮겨 선택</li>
 *   <li>스페이스바 좌우 드래그 — 커서 이동</li>
 *   <li>백스페이스 왼쪽으로 밀기 — 단어 삭제, 길게 누르기 — 연속 삭제</li>
 * </ul>
 */
public final class KeyboardView extends View {

    public interface Listener {
        /** 키를 누른 순간 (진동·소리용). */
        void onKeyPress(Key key);

        /** 키를 탭했다 (손을 뗌). Shift는 누르는 순간 호출된다. */
        void onKeyTap(Key key);

        /** 키를 스와이프했다. text는 그 방향에 배치된 글자 (쌍자음, 겹받침 …). */
        void onKeySwipe(Key key, String text);

        void onPopupChar(Key key, String text);

        /**
         * 길게 눌러 연속 입력으로 정한 글자 키를 누르고 있는 동안 반복해서 입력한다.
         * 탭이 아니므로 쌍자음·이중모음의 연속 탭 판단에 들어가지 않는다.
         */
        void onKeyRepeat(Key key);

        /**
         * 모음 키를 아래로 민 채 손가락을 멈추고 있는 동안 그 ㅣ계 이중모음(text)을 반복해서 입력한다 (ㅜ↓ 멈춤 → ㅠㅠㅠ).
         * 처음 한 글자도 여기로 온다 (손을 떼도 onKeySwipe는 따로 오지 않는다).
         */
        default void onKeySwipeRepeat(Key key, String text) {
            onKeySwipe(key, text);
        }

        /** 키를 밀거나 길게 눌러 정해 둔 기능(SwipeAction ID)을 실행하라는 요청. */
        void onKeyFunction(Key key, String actionId);

        /** 길게 눌러 계속 지우기의 한 번 (word: 단어 단위). */
        void onDeleteRepeat(boolean word);

        /** 이번 터치에서 처음으로 밀어서 커서를 옮기려 한다 (바로 뒤에 onCursorMove·onCursorMoveVertical이 온다). */
        default void onCursorStart() {
        }

        void onCursorMove(int direction);

        /** 스페이스바를 위(-1)/아래(+1)로 밀어 커서를 한 줄 옮긴다. */
        void onCursorMoveVertical(int direction);

        /** Shift를 누른 채 다른 키를 친 뒤 Shift에서 손을 뗐다. */
        void onShiftChordEnd();

        /**
         * 밀기나 길게 누르기가 인식됐다 (밀기·길게 누르기 진동용). 밀기는 손을 떼어 실행할 때, 길게 누르기는 인식한 순간 한 번 부른다.
         * 누르고 있는 동안 반복 입력·연속 지우기로 넘어가는 길게 누르기와 밀어서 커서 이동은 반복 입력 진동이
         * 칸마다 따로 울리므로 부르지 않는다.
         */
        default void onGesture() {
        }

        /** {@link #onGesture()}와 같되 밀었거나 길게 누른 키를 함께 알린다 (그 키의 키음을 한 번 더 내는 데 쓴다). */
        default void onGesture(Key key) {
            onGesture();
        }

        /**
         * '그어 쓰기': 손가락을 떼지 않고 글자 키 위를 그었다. xs·ys[0..n)는 자취를 키 단위로 잰 자리이고(keys와 같은 잣대),
         * keys는 지금 자판의 글자마다 키 가운데 자리다.
         */
        default void onGlide(com.alternative_studios.newswipe.suggest.GlideKeys keys, float[] xs, float[] ys, int n) {
        }

        /** 지금 그어 쓰기로 단어를 넣을 수 있는지. 없으면(비밀번호 칸, 검색·번역 줄 등) 긋지 않고 여느 누르기·밀기로 받는다. */
        default boolean glideReady() {
            return true;
        }

        /** 두 글자 키의 가운데(키 단위, keys와 같은 잣대) 사이를 곧게 그어 넣는 단어가 있는지 (we, as, 새 등). */
        default boolean glideStraightWord(com.alternative_studios.newswipe.suggest.GlideKeys keys, float x0, float y0, float x1, float y1) {
            return false;
        }

        /** 그어 쓰기의 글자 자리를 새로 만들었다 (자판이 바뀐 뒤 글자 키를 처음 누를 때). 인식에 쓸 색인을 미리 만들 때 쓴다. */
        default void onGlideKeys(com.alternative_studios.newswipe.suggest.GlideKeys keys) {
        }

        /** 길게 눌러 악센트·언어 말풍선을 열었다 (Metro 모드 키음용). */
        default void onPopupOpen() {
        }

        /** 스페이스바를 길게 눌러 선택 모드를 시작했다 (이제부터 밀면 선택 영역을 넓히거나 좁힌다). */
        default void onSelectStart() {
        }

        /** 선택 모드에서 좌우로 밀어 선택 영역의 움직이는 끝을 한 글자 왼쪽(-1)/오른쪽(+1)으로 옮긴다. */
        default void onSelectMove(int direction) {
        }

        /** 선택 모드에서 위아래로 밀어 선택 영역의 움직이는 끝을 한 줄 위(-1)/아래(+1)로 옮긴다. */
        default void onSelectMoveVertical(int direction) {
        }

        /** 추천 단어가 도구 막대에 떠 있는지 (위로 밀어 추천 단어를 입력할 수 있을 때). */
        default boolean suggestionsShown() {
            return false;
        }

        /** 자판 왼쪽(0)·가운데(1)·오른쪽(2)을 위로 밀었다: 그 자리의 추천 단어를 입력한다. */
        default void onPickSuggestion(int slot) {
        }
    }

    private static final int NORMAL = 0;
    private static final int SWIPED = 1;
    private static final int POPUP = 2;
    private static final int CURSOR = 3;
    private static final int REPEAT = 5;
    private static final int CONSUMED = 6;
    /** 키마다 정한 밀기 기능을 실행하려고 키를 밀고 있는 중 (손을 떼면 실행한다). */
    private static final int FN_SWIPE = 8;
    /** 길게 눌러 연속 입력하는 글자 키를 누르고 있는 중 (손을 뗄 때까지 계속 입력한다). */
    private static final int CHAR_REPEAT = 10;
    /** 키를 길게 누른 뒤 밀고 있는 중 (밀어 글자 선택): 커서 이동처럼 움직이되 선택 영역을 넓힌다. */
    private static final int SELECT = 11;
    /** 문자 키를 위로 밀고 있는 중 (손을 떼면 밀기 시작한 자리의 추천 단어를 입력한다). */
    private static final int PICK_SWIPE = 12;
    /** 모음 키를 아래로 민 채 멈춰 ㅣ계 이중모음을 연속 입력하는 중 (손을 뗄 때까지 계속 입력한다). */
    private static final int SWIPE_REPEAT = 13;
    /** 길게 누른 뒤 밀고 있는 중: 손을 떼면 민 방향에 정한 기능을 실행한다 ('길게 누른 뒤 밀어 기능 실행'). */
    private static final int LONG_SWIPE = 14;
    /** '그어 쓰기': 글자 키 위를 긋고 있는 중 (손을 떼면 그은 자취로 단어를 찾는다). */
    private static final int GLIDE = 15;

    private static final class Pointer {
        int id;
        Key key;
        float downX, downY;
        int mode;
        /** mode가 SWIPED·FN_SWIPE일 때의 방향 (Key.SWIPE_*). */
        int swipeDir;
        /** mode가 FN_SWIPE일 때 실행할 기능 (SwipeAction ID). */
        String fnAction;
        /** mode가 PICK_SWIPE일 때 입력할 추천 단어 자리 (0 왼쪽, 1 가운데, 2 오른쪽). */
        int pickSlot;
        float cursorAnchorX, cursorAnchorY;
        /** 마지막으로 본 손가락 위치 (두 손가락 밀기를 알아채는 데 쓴다). */
        float lastX, lastY;
        /** 문자 키를 밀어 시작한 커서 이동: 스페이스바 설정 대신 이 축 설정(freeH·freeV)을 따른다. */
        boolean freeCursor, freeH, freeV;
        /** 분리 키보드 가운데 빈 공간에서 시작한 커서 이동: 가운데 공간의 방향 설정을 따른다. */
        boolean gap;
        /** 기능키에서 시작한 커서 이동: 그 키(FunctionSwipes 칸)의 방향 설정을 따르고, 속도는 스페이스바 커서 이동과 같다. */
        int cursorSlot = FunctionSwipes.SPACE;
        boolean chord;
        /** 선택 모드에서 선택 영역을 한 번이라도 움직였는지 (움직이지 않고 떼면 그냥 스페이스로 입력한다). */
        boolean selectMoved;
        /** 이번 터치에서 커서 이동을 시작했다고 이미 알렸는지. */
        boolean cursorStarted;
        /** 아래로 민 모음 키에서 손가락이 멈추기 시작한 자리 (이 자리에서 멈춰 있으면 ㅣ계 이중모음을 연속 입력한다). */
        float holdX, holdY;
        /** 손가락이 누른 자리에서 움직인 가장 먼 거리 (px): 누르기·밀기 혼동을 배울 때 쓴다. */
        float maxMove;
        /** 이 손가락의 글자 밀기 판정: 미는 거리와 아래·위 판정 비율 (실험실 밀기 보정을 곱한 값). */
        float swipeThr, downR, upR;
        /** 그어 쓰기: 글자 키에서 누른 뒤의 자취 (px). 그어 쓰기를 켰을 때 글자 키에서만 모은다. */
        float[] trailX, trailY;
        /** 자취의 점마다의 시각 (ms, MotionEvent 시각). */
        long[] trailT;
        int trailN;

        void addTrail(float x, float y, long t) {
            if (trailX == null) {
                trailX = new float[64];
                trailY = new float[64];
                trailT = new long[64];
            } else if (trailN == trailX.length) {
                if (trailN >= 4096) return;   // 아주 긴 자취는 더 모으지 않는다
                trailX = java.util.Arrays.copyOf(trailX, trailN * 2);
                trailY = java.util.Arrays.copyOf(trailY, trailN * 2);
                trailT = java.util.Arrays.copyOf(trailT, trailN * 2);
            }
            if (trailN > 0 && trailX[trailN - 1] == x && trailY[trailN - 1] == y) return;
            trailX[trailN] = x;
            trailY[trailN] = y;
            trailT[trailN] = t;
            trailN++;
        }
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayList<Pointer> pointers = new ArrayList<>(4);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmp = new RectF();
    /** 키 면에서 오려 낼 조이스틱 자리 (그릴 때마다 다시 채워 쓴다). */
    private final Path joyHoles = new Path();
    private final Paint.FontMetrics fm = new Paint.FontMetrics();

    private Listener listener;
    private KeyboardLayout layout;
    private KeyboardTheme theme;
    private int shiftState;          // 0 꺼짐, 1 한 번, 2 고정
    private int enterIcon = Icons.ENTER;
    private int fixedHeight;
    private float overflowTop;

    // 설정
    private int longPressMs = 350;
    /** 기능키를 밀 때 실행할 기능 (키·방향마다). 없으면(미리보기 등) 기능키를 밀어도 아무 일도 없다. */
    private FunctionSwipes fnSwipes;
    /** 기능키 길게 누르기 시간 (모든 기능키 공통). */
    private int fnPressMs = 350;
    /** 글자를 밀어 입력하는 거리 (글자 키 영역의 '미는 거리'). */
    private float swipeThreshold;
    /** 글자 키 스와이프 방향 판정 비율 (SwipeDirection): 세로가 가로의 몇 배를 넘어야 아래·위로 치는지. */
    private float downRatio = SwipeDirection.DOWN_OVER_HORIZONTAL, upRatio = SwipeDirection.UP_OVER_HORIZONTAL;
    /** 기능키·키보드를 밀어 기능을 실행하는 거리 ('기능키 미는 거리'). */
    private float fnSwipeThreshold;
    private boolean showPreview = true;
    /** 힌트 자판(Prefs.HINT_LAYOUT_*: 한글·영어·기호)마다 길게 누르기 힌트를 그리는지. */
    private final boolean[] showHints = {true, true, true};
    /** 힌트 자판마다 길게 누르기 힌트의 자리 (Prefs.HINT_POS_*: 왼쪽 위부터 시계 방향, 기본 오른쪽 위). */
    private final int[] hintPosition = {2, 2, 2};
    /** 길게 누르기 힌트를 키 글자 색으로 그리는지 (아니면 흐린 힌트 색). */
    private boolean hintKeyColor;
    /** 길게 누르기 힌트를 더 크게 그리는지. */
    private boolean hintLarge;
    /** 영어 글자 키에 그리는 두벌식 자모 힌트의 자리 (Prefs.HINT_POS_*). -1이면 그리지 않는다. */
    private int dubeolsikHintPosition = -1;
    /** 두벌식 자모 힌트를 키 글자 색으로·더 크게 그리는지 (길게 누르기 힌트와 따로). */
    private boolean dubeolsikKeyColor, dubeolsikLarge;
    /** 글자 키를 네 방향으로 밀었을 때 입력되는 글자를 키의 네 변 가운데에 그리는지 (밀기 힌트). */
    private final boolean[] swipeHints = new boolean[3];
    /** 밀기 힌트를 키 글자 색으로·더 크게 그리는지 (길게 누르기 힌트와 따로). */
    private boolean swipeHintKeyColor, swipeHintLarge;
    /** 숫자 키(1~0)의 힌트만 숨긴다. */
    private boolean numberHintHidden;
    /** 키를 길게 눌러 문자를 입력하는 기능. 끄면 팝업도, 키 위의 작은 글자도 없다. */
    private boolean keyShadow;
    private int keyShadowStrength = 50;
    private Paint shadowPaint;
    private GapSwipes gapSwipes;
    /** 커서 이동이 시작된 뒤 손가락이 움직이는 거리당 커서가 움직이는 빠르기 (1 = 기본). 스페이스바·문자 키, 좌우·상하 따로. */
    private float gapSpeed = 1f;
    private float cursorSpeedH = 1f, cursorSpeedV = 1f;
    /** 커서 이동 키 터치패드 방식의 속도 (스페이스바·글자 키와 따로). */
    private float keySpeedH = 1f, keySpeedV = 1f;
    /** 키보드 밀기 (한 손가락·두 손가락). 쓰지 않으면 null. */
    private KeyboardSwipes kbSwipes;
    /** 위로 밀어서 추천 단어 입력의 방식 (Prefs.PICK_*와 같은 값): 없음, 글자 키 위로 밀기, 스페이스바 위로 밀기. */
    public static final int PICK_NONE = 0, PICK_LETTER = 1, PICK_SPACE = 2;
    private int pickSwipe;
    /**
     * 두 손가락 밀기를 기다리는 중: 앞 손가락(deferred)의 입력을 미루고 두 번째 손가락(second)과 함께 지켜본다.
     * 둘이 같은 방향으로 충분히 움직이면 두 손가락 밀기, 아니면 어느 한 손가락을 뗄 때 평소처럼 앞 키부터 입력한다.
     */
    private Pointer deferred, second;
    private float deferredStartX, deferredStartY;
    private float textScale = 1f;
    /** '그어 쓰기'를 쓰는지, 그은 자취를 그리는지. */
    private boolean glideEnabled, glideTrail = true;
    /** 그어 쓰기에 쓰는 지금 자판의 글자 자리 (키 배치가 바뀌면 다시 만든다). */
    private com.alternative_studios.newswipe.suggest.GlideKeys glideKeys;
    /** glideKeys의 잣대: 글자 키 한 칸의 폭·높이 (px). */
    private float glideUnitX = 1f, glideUnitY = 1f;
    private final Paint glidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path glidePath = new Path();

    // 크기
    private float gapX, gapY;   // 키 사이 간격 (좌우·상하)
    /** 일반 줄(높이 1.0) 하나의 높이 (px). 기능키 줄·숫자 줄의 높이를 바꿔도 아이콘 크기는 이것을 기준으로 정한다. */
    private float rowUnitPx;
    private float radius;   // 키 모서리 곡률 (설정의 '키 곡률')
    private final float cursorStep, cursorStepY;
    private float padL, padT, padR, padB;

    // 길게 누르기
    private Pointer longPressTarget;
    private final Runnable longPressRunnable = this::onLongPress;
    private final Runnable repeatRunnable = new Runnable() {
        @Override
        public void run() {
            if (listener != null) {
                if (repeatCursor != 0) listener.onCursorMove(repeatCursor);
                else listener.onDeleteRepeat(repeatWord);
            }
            handler.postDelayed(this, repeatWord ? wordRepeatMs : charRepeatMs);
        }
    };

    /** 길게 누르면 팝업 대신 계속 입력하는 글자 ("<자판>_<글자>", 설정의 '길게 눌러 연속 입력'). */
    private java.util.Set<String> repeatChars = java.util.Collections.emptySet();
    private Pointer charRepeatPointer;
    private final Runnable charRepeatRunnable = new Runnable() {
        @Override
        public void run() {
            Pointer p = charRepeatPointer;
            if (p == null || !pointers.contains(p) || listener == null) return;
            listener.onKeyRepeat(p.key);
            handler.postDelayed(this, 60);
        }
    };

    /** 모음 키를 아래로 민 채 멈추면 ㅣ계 이중모음을 연속 입력할지 ('이중모음 입력'이 '아래로 밀기'나 '둘 다'). */
    private boolean vowelSwipeHold;
    /** 아래로 민 채 멈추기를 지켜보는(또는 연속 입력 중인) 손가락. */
    private Pointer swipeHoldPointer;
    /** 손가락이 이만큼 안에서만 움직이면 멈춘 것으로 본다 (미는 거리에 대한 비율). */
    private static final float SWIPE_HOLD_SLOP = 0.3f;
    private final Runnable swipeHoldRunnable = new Runnable() {
        @Override
        public void run() {
            Pointer p = swipeHoldPointer;
            if (p == null || !pointers.contains(p) || !swipeHoldAllowed(p)) return;
            p.mode = SWIPE_REPEAT;
            markChord();
            swipeRepeatRunnable.run();
            invalidate();
        }
    };
    private final Runnable swipeRepeatRunnable = new Runnable() {
        @Override
        public void run() {
            Pointer p = swipeHoldPointer;
            if (p == null || p.mode != SWIPE_REPEAT || !pointers.contains(p) || listener == null) return;
            String t = p.key.swipeText(p.swipeDir);
            if (t == null) return;
            listener.onKeySwipeRepeat(p.key, t);
            handler.postDelayed(this, 60);
        }
    };

    public void setVowelSwipeHold(boolean on) {
        vowelSwipeHold = on;
        if (!on) cancelSwipeHold();
    }

    /** 이 손가락이 한글 모음 키를 아래로 밀어 ㅣ계 이중모음(ㅜ→ㅠ, ㅗ→ㅛ …)을 고른 상태인지. */
    private boolean swipeHoldAllowed(Pointer p) {
        if (!vowelSwipeHold || p.mode != SWIPED || p.swipeDir != Key.SWIPE_DOWN || p.key.type != Key.CHAR
                || deferred != null || layout == null || layout.kind != KeyboardLayout.KOREAN) return false;
        String label = p.key.label;
        return label != null && label.length() == 1 && HangulComposer.isVowel(label.charAt(0))
                && VowelSwipes.isIotized(p.key.swipeText(Key.SWIPE_DOWN));
    }

    /**
     * 손가락이 움직였다: 모음을 아래로 민 상태면 멈춘 자리에서 '문자 길게 누르기 시간'을 다시 잰다.
     * 그 시간 동안 멈춰 있으면 ㅣ계 이중모음 연속 입력을 시작한다.
     */
    private void updateSwipeHold(Pointer p, float x, float y) {
        if (!swipeHoldAllowed(p)) {
            if (swipeHoldPointer == p) cancelSwipeHold();
            return;
        }
        if (swipeHoldPointer != p || Math.hypot(x - p.holdX, y - p.holdY) > swipeThreshold * SWIPE_HOLD_SLOP) {
            handler.removeCallbacks(swipeHoldRunnable);
            swipeHoldPointer = p;
            p.holdX = x;
            p.holdY = y;
            handler.postDelayed(swipeHoldRunnable, longPressMs);
        }
    }

    private void cancelSwipeHold() {
        handler.removeCallbacks(swipeHoldRunnable);
        handler.removeCallbacks(swipeRepeatRunnable);
        swipeHoldPointer = null;
    }

    public void setRepeatChars(java.util.Set<String> chars) {
        repeatChars = chars;
        invalidate();
    }

    private boolean isRepeatChar(Key k) {
        return k.type == Key.CHAR && !k.noRepeat && !repeatChars.isEmpty() && layout != null
                && repeatChars.contains(KeyboardLayout.groupOf(layout.kind == KeyboardLayout.KOREAN, k.slot()) + "_" + k.slot());
    }

    // 팝업 (길게 누르기 문자 선택)
    private Pointer popupPointer;
    private String[] popupItems;
    private int popupCols, popupSelected;
    /** 팝업이 열린 뒤 손가락이 실제로 움직였는지. 움직이기 전에는 첫 번째 문자를 유지한다. */
    private boolean popupMoved;
    private float popupLeft, popupTop, popupCellW, popupCellH;
    /** 말풍선 글자 배율: 칸보다 넓은 글자(.co.kr 같은 여러 글자)는 칸 안에 들어가도록 줄인다. */
    private float popupTextScale = 1f;

    public KeyboardView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        gapX = dp(5);
        gapY = dp(9);
        padL = padR = dp(3);
        padB = dp(4);
        radius = dp(7);
        cursorStep = dp(11);
        cursorStepY = dp(28);   // 한 줄 이동은 손가락 떨림에 흔들리지 않도록 가로보다 넓게 잡는다
        swipeThreshold = dp(22);
        fnSwipeThreshold = dp(22);
        text.setTextAlign(Paint.Align.CENTER);
        theme = KeyboardTheme.of(context);
        updateTextSizes();
    }

    // ---------------------------------------------------------------- 설정

    public void setListener(Listener l) {
        listener = l;
    }

    /** 키 사이 간격(px): 좌우, 상하. 그리기만 바뀌고 키가 눌리는 범위는 그대로다. */
    public void setKeyGaps(int x, int y) {
        if (gapX == x && gapY == y) return;
        gapX = x;
        gapY = y;
        joyGeomDirty = true;   // 조이스틱이 파낸 자리는 키 간격을 따른다
        invalidate();
    }

    /** 영역별 여백(px): [영역][왼·위·오른·아래]. 영역 번호: 1 숫자 줄, 2 글자 키, 3 기능키 (0 도구 막대는 쓰지 않는다). */
    private final float[][] areaPad = new float[4][4];
    public static final int AREA_NUMBER = 1, AREA_LETTERS = 2, AREA_FN = 3;

    public void setAreaInsets(float[][] pads) {
        boolean same = true;
        for (int a = 0; a < 4; a++) for (int s = 0; s < 4; s++) if (areaPad[a][s] != pads[a][s]) same = false;
        if (same) return;
        for (int a = 0; a < 4; a++) System.arraycopy(pads[a], 0, areaPad[a], 0, 4);
        layoutKeys(getWidth(), getHeight());
        invalidate();
    }

    /**
     * 줄 i가 속한 영역: 글자 자판 맨 위의 숫자 줄, 맨 아래 기능키 줄, 그 사이의 글자 키. 숫자 패드처럼 영역이 없는 자판은 -1.
     */
    public int rowArea(int i) {
        if (layout == null || layout.kind == KeyboardLayout.NUMBER || layout.rows.length < 2) return -1;
        if (i == layout.rows.length - 1) return AREA_FN;
        // 기호 자판도 숫자 줄을 켜면 첫 줄이 숫자 줄 영역이다: 숫자 줄 영역의 여백이 한글·영어 자판과 똑같이 들어가야
        // 전체 높이에서 같은 만큼을 빼서 키 높이가 자판마다 같다.
        if (i == 0 && (layout.isLetters() || layout.numberRowOnTop) && digitRow(layout.rows[0])) return AREA_NUMBER;
        return AREA_LETTERS;
    }

    private static boolean digitRow(KeyboardLayout.Row row) {
        for (Key k : row.keys) {
            if (k.type == Key.GAP || k.type == Key.SPACER) continue;
            return KeyboardLayout.isDigit(k.label);
        }
        return false;
    }

    /** 자판 둘레의 여백(px). */
    public void setInsets(int left, int top, int right, int bottom) {
        if (padL == left && padT == top && padR == right && padB == bottom) return;
        padL = left;
        padT = top;
        padR = right;
        padB = bottom;
        layoutKeys(getWidth(), getHeight());
        invalidate();
    }

    public void setLayout(KeyboardLayout l) {
        cancelAll();
        if (touchLearner != null) touchLearner.boundary();   // 자판이 바뀌면 단어도 끝난다
        layout = l;
        glideKeys = null;
        joyGeomDirty = true;   // 키가 새로 만들어졌다: 예전 키의 파인 모양·그림자는 놓아 준다
        // 같은 한자라도 일본어·중국어 글꼴 모양이 다르다: 자판 언어에 맞춰 그린다 (글꼴은 시스템 것을 쓴다).
        // 한글·영어 자판은 처음 값(시스템 언어 목록)을 그대로 쓴다.
        if (defaultTextLocales == null) defaultTextLocales = text.getTextLocales();
        android.os.LocaleList want = l.kind == KeyboardLayout.JAPANESE ? new android.os.LocaleList(Locale.JAPAN)
                : l.kind == KeyboardLayout.CHINESE ? new android.os.LocaleList(Locale.SIMPLIFIED_CHINESE) : defaultTextLocales;
        if (!want.equals(text.getTextLocales())) text.setTextLocales(want);
        requestLayout();
        layoutKeys(getWidth(), getHeight());
        invalidate();
    }

    public KeyboardLayout getLayout() {
        return layout;
    }

    /**
     * 맨 아래 줄(기능키)을 뺀 줄의 보이는 키들이 차지한 가로 범위 {왼쪽 끝, 오른쪽 끝} (이 뷰 안의 px). 분리 키보드에서는
     * 왼쪽 묶음의 왼쪽 끝과 오른쪽 묶음의 오른쪽 끝이다 (도구 막대가 따라간다). 기능키 줄은 따로 '묶음 좌우 따라가기'와 영역 여백을
     * 정하므로 넣지 않는다 (기능키 줄을 바꿔도 도구 막대가 따라 움직이지 않게). 아직 배치되지 않았으면 null.
     */
    public float[] keyExtent() {
        if (layout == null || getWidth() == 0) return null;
        float left = Float.MAX_VALUE, right = -Float.MAX_VALUE;
        int rows = layout.rows.length > 1 ? layout.rows.length - 1 : layout.rows.length;
        for (int r = 0; r < rows; r++) {
            KeyboardLayout.Row row = layout.rows[r];
            for (Key k : row.keys) {
                if (k.type == Key.SPACER || k.type == Key.GAP || k.isHidden() || k.rect.width() <= 0) continue;
                left = Math.min(left, k.rect.left);
                right = Math.max(right, k.rect.right);
            }
        }
        return left < right ? new float[]{left, right} : null;
    }

    public void setTheme(KeyboardTheme t) {
        // 조이스틱에 파인 키의 모양(그림자·테두리·키캡 윗면)은 테마의 키 형태를 따라 만들어 둔 것이다: 테마가 바뀌면 다시 만든다.
        if (t != theme) joyGeomDirty = true;
        theme = t;
        invalidate();
    }

    public void setShiftState(int s) {
        if (shiftState != s) {
            shiftState = s;
            invalidate();
        }
    }

    public void setEnterIcon(int i) {
        enterIcon = i;
        invalidate();
    }

    public void setKeyboardHeight(int px) {
        if (fixedHeight != px) {
            fixedHeight = px;
            requestLayout();
        }
    }

    /** 미리보기·팝업이 뷰 위쪽으로 넘어가 그려질 수 있는 높이. */
    public void setOverflowTop(float px) {
        overflowTop = px;
    }

    /** 키(와 미리보기·길게 누르기 팝업)의 모서리 곡률 (px). 키가 작으면 그리기에서 알아서 반원 이하로 줄어든다. */
    public void setKeyRadius(float px) {
        if (radius != px) {
            radius = px;
            joyGeomDirty = true;   // 파인 키 모양은 모서리 곡률을 따른다
            invalidate();
        }
    }

    /** @param strength 0~100 */
    public void setKeyShadow(boolean on, int strength) {
        if (keyShadow != on || keyShadowStrength != strength) {
            keyShadow = on;
            keyShadowStrength = strength;
            invalidate();
        }
    }

    /** 길게 눌러 계속 지우기의 간격: 지금 누르고 있는 것이 단어 지우기인지와 글자·단어 사이 시간 (ms). */
    private boolean repeatWord;
    /** 길게 누른 ◀(-1)·▶(+1) 키로 커서를 계속 옮기는 중이면 그 방향, 아니면 0 (⌫ 반복). */
    private int repeatCursor;
    private long charRepeatMs = 50, wordRepeatMs = 200;

    /** 길게 눌러 계속 지우기의 속도 (초당 글자 수, 초당 단어 수). */
    public void setDeleteRepeatRates(int charsPerSecond, int wordsPerSecond) {
        charRepeatMs = 1000L / Math.max(1, charsPerSecond);
        wordRepeatMs = 1000L / Math.max(1, wordsPerSecond);
    }

    /** 커서 이동 속도 (%). 100 = 기본. 스페이스바·커서 이동 키·자판 트랙패드(글자 키)가 함께 쓴다. */
    public void setCursorSpeed(int h, int v) {
        cursorSpeedH = Math.max(10, h) / 100f;
        cursorSpeedV = Math.max(10, v) / 100f;
    }

    public void setCursorKeySpeed(int h, int v) {
        keySpeedH = Math.max(10, h) / 100f;
        keySpeedV = Math.max(10, v) / 100f;
    }

    /** 이 손가락이 커서 이동 키 자기 속도(keySpeedH·V)를 따르는지: 커서 이동 키에서 시작한 커서 이동·선택. 아니면 스페이스바·글자 키 속도. */
    private boolean ownKeySpeed(Pointer p) {
        if (p.mode == SELECT) return p.key.type == Key.CURSOR_PAD;
        return !p.gap && !p.freeCursor && p.cursorSlot == FunctionSwipes.CURSOR;
    }

    // ---------------------------------------------------------------- 커서 이동 키의 조이스틱 방식
    //
    // 커서 이동 키를 밀어 커서 이동이 시작되면, 손가락이 처음 닿은 자리에서 민 쪽(좌우·위아래 중 더 많이 민 축)으로
    // 커서를 일정한 간격으로 계속 옮긴다. 간격은 처음 자리에서 멀수록 짧아지고(빨라지고), 민감도가 클수록 조금만 밀어도 빨라진다.
    // 처음 자리 가까이로 돌아오면 멈춘다. 손을 떼거나 취소하면 반복을 바로 멈춘다.

    private boolean cursorStick;
    private float stickSensitivity = 1f;
    /** 데드존 (px): 처음 자리에서 이 거리 안이면 손가락이 움직이지 않은 것으로 본다. */
    private float stickDeadzone;
    /** 조이스틱 방식으로 커서를 옮기고 있는 손가락 (없으면 null). */
    private Pointer stickPointer;
    /** 한 칸(한 줄)씩 옮기는 빠르기의 범위 (칸/초). 줄은 글자보다 크게 움직이므로 더 느리게. */
    private static final float STICK_MIN_RATE = 3f, STICK_MAX_RATE_H = 30f, STICK_MAX_RATE_V = 10f;
    /** 멈춰 있는 동안 손가락을 다시 볼 간격 (ms). */
    private static final long STICK_IDLE_MS = 40;

    /**
     * @param sensitivityPct 50~300 (100 = 기본)
     * @param deadzoneDp     처음 자리에서 이 거리(dp) 안이면 멈춘다
     */
    public void setCursorStick(boolean stick, int sensitivityPct, int deadzoneDp) {
        cursorStick = stick;
        stickSensitivity = Math.max(10, sensitivityPct) / 100f;
        stickDeadzone = dp(Math.max(0, deadzoneDp));
        if (!stick) stopStick();
    }

    private final Runnable stickRunnable = new Runnable() {
        @Override
        public void run() {
            Pointer p = stickPointer;
            if (p == null || (p.mode != CURSOR && p.mode != SELECT) || !pointers.contains(p)) {
                stickPointer = null;
                return;
            }
            handler.postDelayed(this, stickStep(p));
        }
    };

    private void stopStick() {
        handler.removeCallbacks(stickRunnable);
        stickPointer = null;
    }

    /**
     * 이 손가락이 조이스틱 방식으로 움직이는지 (조이스틱 방식을 골랐을 때): 커서 이동 키에서 시작한 커서 이동,
     * 또는 커서 이동 키를 길게 누른 뒤 밀어서 글자 선택.
     */
    private boolean usesStick(Pointer p) {
        if (!cursorStick) return false;
        if (p.mode == SELECT) return p.key.type == Key.CURSOR_PAD;
        return !p.gap && !p.freeCursor && p.cursorSlot == FunctionSwipes.CURSOR;
    }

    /** 조이스틱 방식의 반복을 이 손가락으로 시작한다 (이미 이 손가락이면 그대로). */
    private void startStick(Pointer p) {
        if (stickPointer == p) return;
        handler.removeCallbacks(stickRunnable);
        stickPointer = p;
        handler.post(stickRunnable);
    }

    /**
     * 처음 자리에서 민 만큼 커서(선택 중이면 선택 영역의 끝)를 한 칸(한 줄) 옮기고 다음까지 기다릴 시간(ms)을 돌려준다.
     * 멈춰 있으면 옮기지 않는다. 처음 자리는 커서 이동이면 누른 자리, 선택이면 선택을 시작한(진동이 온) 자리다.
     */
    private long stickStep(Pointer p) {
        boolean select = p.mode == SELECT;
        // 선택은 좌우·위아래 모두, 커서 이동은 그 키에 '커서 자유 이동'을 정한 축만.
        boolean curH = select || (fnSwipes != null && fnSwipes.cursorH(p.cursorSlot));
        boolean curV = select || (fnSwipes != null && fnSwipes.cursorV(p.cursorSlot));
        float dx = p.lastX - (select ? p.cursorAnchorX : p.downX), dy = p.lastY - (select ? p.cursorAnchorY : p.downY);
        boolean horizontal = curH && (!curV || Math.abs(dx) >= Math.abs(dy));
        if (!horizontal && !curV) return STICK_IDLE_MS;
        float d = Math.abs(horizontal ? dx : dy);
        float dead = stickDeadzone;   // 데드존: 처음 자리 가까이로 돌아오면 멈춘다
        if (d <= dead) return STICK_IDLE_MS;
        // 처음 자리에서 멀수록 빠르다: 민감도 100%면 데드존 밖으로 약 60dp 더 밀었을 때 가장 빠르다.
        float t = Math.min(1f, (d - dead) * stickSensitivity / dp(60));
        float max = horizontal ? STICK_MAX_RATE_H : STICK_MAX_RATE_V;
        float rate = STICK_MIN_RATE + (max - STICK_MIN_RATE) * t * t;   // 처음에는 천천히, 멀리 밀수록 빠르게
        int dir = (horizontal ? dx : dy) > 0 ? 1 : -1;
        if (select) {
            p.selectMoved = true;
            if (listener != null) {
                if (horizontal) listener.onSelectMove(dir);
                else listener.onSelectMoveVertical(dir);
            }
        } else if (listener != null) {
            if (!p.cursorStarted) {
                p.cursorStarted = true;
                listener.onCursorStart();
            }
            if (horizontal) listener.onCursorMove(dir);
            else listener.onCursorMoveVertical(dir);
        }
        return Math.max(16, Math.round(1000f / rate));
    }

    /** 커서 이동 한 칸·한 줄에 필요한 손가락 거리 (px, 속도 반영). 도구 막대의 커서 자유 이동도 같은 거리를 쓴다. */
    public float cursorStepX() {
        return cursorStep / cursorSpeedH;
    }

    public float cursorStepY() {
        return cursorStepY / cursorSpeedV;
    }

    public void setKeyboardSwipes(KeyboardSwipes k) {
        kbSwipes = k;
    }

    /**
     * 위로 밀어 첫째·둘째·셋째 추천 단어를 입력하는 방식 (PICK_*): 글자 키는 자판의 왼쪽·가운데·오른쪽,
     * 스페이스바는 스페이스바의 왼쪽·가운데·오른쪽에서 밀기 시작한 자리로 고른다.
     */
    public void setPickSwipe(int mode) {
        pickSwipe = mode;
    }

    /** 숫자 키(1~0)에는 길게 눌러 입력할 문자 힌트를 그리지 않을지. */
    public void setNumberHintHidden(boolean on) {
        if (numberHintHidden != on) {
            numberHintHidden = on;
            invalidate();
        }
    }

    /** 글자 키인지: 한글·영어 글자 키와 기호 자판의 키 (숫자 줄·쉼표·온점 키는 아니다). '글자 키 힌트 표시'와 그 자리가 적용된다. */
    private boolean isLetterKey(Key k) {
        if (k.type != Key.CHAR || KeyboardLayout.isDigit(k.label)) return false;
        if (layout.kind == KeyboardLayout.SYMBOLS || layout.kind == KeyboardLayout.SYMBOLS_2) return true;
        return layout.isLetters() && !KeyboardLayout.isSymbol(k.label);
    }

    /**
     * 글자 키의 작은 글자(길게 눌러 입력할 문자 힌트)를 그릴지와 그 자리. 기호 자판의 키도 포함하고, 숫자 키는 따로 정한다.
     * 길게 눌러 입력하는 기능과는 상관없다.
     * @param hintLayout 이 값을 쓰는 자판 (Prefs.HINT_LAYOUT_*: 한글·영어·기호).
     * @param position 키 안의 자리 (Prefs.HINT_POS_*: 왼쪽 위부터 시계 방향 여덟 곳). 글자 키가 아닌 키의 힌트는 늘 오른쪽 위다.
     */
    public void setPopupHints(int hintLayout, boolean on, int position) {
        if (showHints[hintLayout] != on || hintPosition[hintLayout] != position) {
            showHints[hintLayout] = on;
            hintPosition[hintLayout] = position;
            invalidate();
        }
    }

    /**
     * 글자 키 힌트의 모양.
     * @param keyColor 흐린 힌트 색 대신 그 키의 글자 색으로 그린다.
     * @param large 보통보다 크게 그린다.
     */
    public void setPopupHintStyle(boolean keyColor, boolean large) {
        if (hintKeyColor != keyColor || hintLarge != large) {
            hintKeyColor = keyColor;
            hintLarge = large;
            invalidate();
        }
    }

    /**
     * 두벌식 자모 힌트의 모양 (글자 키 힌트의 setPopupHintStyle과 따로).
     * @param keyColor 흐린 힌트 색 대신 그 키의 글자 색으로 그린다.
     * @param large 보통보다 크게 그린다.
     */
    public void setDubeolsikHintStyle(boolean keyColor, boolean large) {
        if (dubeolsikKeyColor != keyColor || dubeolsikLarge != large) {
            dubeolsikKeyColor = keyColor;
            dubeolsikLarge = large;
            invalidate();
        }
    }

    /**
     * 영어 글자 키에 두벌식 자판에서 같은 자리의 자모(q → ㅂ, Shift면 ㅃ)를 작게 그릴 자리.
     * @param position Prefs.HINT_POS_*. -1이면 그리지 않는다. 길게 눌러 입력할 문자 힌트와 같은 자리면 맞은편에 그린다.
     */
    public void setDubeolsikHint(int position) {
        if (dubeolsikHintPosition != position) {
            dubeolsikHintPosition = position;
            invalidate();
        }
    }

    /**
     * 밀기 힌트: 글자 키를 위·아래·왼쪽·오른쪽으로 밀었을 때 입력되는 글자를 키의 네 변 가운데에 작게 그린다.
     * 켜면 길게 누르기·두벌식 자모 힌트의 자리는 꼭짓점이어야 한다 (Prefs가 맞춰 넘긴다).
     * @param hintLayout 켜고 끄는 자판 (Prefs.HINT_LAYOUT_*: 한글·영어·기호). 색·크기는 세 자판이 함께 쓴다.
     * @param keyColor 흐린 힌트 색 대신 그 키의 글자 색으로 그린다.
     * @param large 보통보다 크게 그린다.
     */
    public void setSwipeHints(int hintLayout, boolean on, boolean keyColor, boolean large) {
        if (swipeHints[hintLayout] != on || swipeHintKeyColor != keyColor || swipeHintLarge != large) {
            swipeHints[hintLayout] = on;
            swipeHintKeyColor = keyColor;
            swipeHintLarge = large;
            invalidate();
        }
    }

    /** 기능키 길게 누르기: 칸(LongPressActions.SHIFT~VOICE)마다 기능 ID. null이면(미리보기 등) 길게 누르기가 없다. */
    private String[] longPressActions;

    public void setLongPressActions(String[] actions) {
        longPressActions = actions;
    }

    /** 기능키 '길게 누른 뒤 밀어 기능 실행': [칸][Key.SWIPE_*]마다 기능 ID (LongPressActions.longSwipes). */
    private String[][] longPressSwipes;
    /** Fn 키의 '길게 누른 뒤 밀어 기능 실행': Key.SWIPE_*마다 기능 ID. */
    private String[] fnLongSwipes;

    public void setLongPressSwipes(String[][] swipes) {
        longPressSwipes = swipes;
    }

    public void setFnLongSwipes(String[] swipes) {
        fnLongSwipes = swipes;
    }

    /** 이 키를 길게 누른 뒤 dir 쪽으로 밀었을 때 실행할 기능. 없음이면 null. */
    private String longSwipeAction(Key k, int dir) {
        String[] row = null;
        if (k.type == Key.FUNCTION) row = fnLongSwipes;
        else if (k.type == Key.SPACER) row = gapSwipes == null ? null : gapSwipes.longSwipes();
        else if (longPressSwipes != null) {
            int slot = LongPressActions.slotOf(k.type);
            if (slot >= 0 && slot < longPressSwipes.length) row = longPressSwipes[slot];
        }
        if (row == null || dir < 0 || dir >= row.length) return null;
        return SwipeAction.NONE.equals(row[dir]) ? null : row[dir];
    }

    /** Fn 키의 기능: {탭, 길게 누르기, 아래·위·왼쪽·오른쪽 밀기} (FnKeyActions.actions). */
    private String[] fnKeyActions;

    public void setFnKeyActions(String[] actions) {
        fnKeyActions = actions;
    }

    /** Fn 키의 한 동작(FnKeyActions.I_*)에 정한 기능. 없음이면 null. */
    private String fnKeyAction(int index) {
        if (fnKeyActions == null) return null;
        String a = fnKeyActions[index];
        return SwipeAction.NONE.equals(a) ? null : a;
    }

    /** 이 키를 길게 누르면 실행할 기능. 없음이거나 대상이 아닌 키면 null. Fn 키는 자기 설정(FnKeyActions)을 따른다. */
    private String customLongPress(Key k) {
        if (k.type == Key.FUNCTION) return fnKeyAction(FnKeyActions.I_LONG);
        if (k.type == Key.SPACER) return gapSwipes == null ? null : gapSwipes.longPress();
        if (longPressActions == null) return null;
        int slot = LongPressActions.slotOf(k.type);
        if (slot < 0) return null;
        String a = longPressActions[slot];
        return SwipeAction.NONE.equals(a) ? null : a;
    }

    public void setFunctionSwipes(FunctionSwipes f) {
        fnSwipes = f;
    }

    /** 기능키 길게 누르기 시간 (ms, 모든 기능키 공통). */
    public void setFunctionLongPressMs(int ms) {
        fnPressMs = ms;
    }

    /** 분리 키보드 가운데 빈 공간을 밀 때 실행할 기능과 '커서 자유 이동'의 속도 (%, 100 = 기본). */
    public void setGapSwipes(GapSwipes swipes, int speedPercent) {
        gapSwipes = swipes;
        gapSpeed = Math.max(10, speedPercent) / 100f;
    }

    /** '기능키 미는 거리'. */
    public void setFunctionSwipeThreshold(int dpValue) {
        fnSwipeThreshold = dp(dpValue);
    }

    /** 글자 키 스와이프의 아래·위 판정 비율 (세로 움직임이 가로 움직임의 몇 배를 넘어야 하는지). */
    public void setDirectionRatios(float down, float up) {
        downRatio = down;
        upRatio = up;
    }

    /** 길게 누르기 시간, 미는 거리, 누름 미리보기, 글자 크기(%). 힌트는 setPopupHints로 따로 정한다. */
    public void configure(int longPressMs, int swipeThresholdDp, boolean preview, int textScalePercent) {
        this.longPressMs = longPressMs;
        this.swipeThreshold = dp(swipeThresholdDp);
        this.showPreview = preview;
        this.textScale = textScalePercent / 100f;
        updateTextSizes();
        invalidate();
    }

    // ---------------------------------------------------------------- 배치

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), fixedHeight);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        layoutKeys(w, h);
    }

    private void layoutKeys(int w, int h) {
        glideKeys = null;   // 키 자리가 바뀐다: 그어 쓰기의 글자 자리는 다음에 쓸 때 다시 만든다
        if (layout == null || w == 0 || h == 0) {
            rebuildTouch();   // 예전 자판의 키 자리를 버린다
            return;
        }
        // 영역별 위·아래 여백은 그 영역의 첫 줄 위와 마지막 줄 아래에 두고, 그만큼 줄 높이에서 뺀다.
        boolean[] present = new boolean[4];
        for (int i = 0; i < layout.rows.length; i++) {
            int a = rowArea(i);
            if (a >= 0) present[a] = true;
        }
        float extraV = 0;
        for (int a = 0; a < 4; a++) if (present[a]) extraV += areaPad[a][1] + areaPad[a][3];
        float rowUnit = (h - padT - padB - extraV) / layout.totalHeight();
        rowUnitPx = rowUnit;
        float y = padT;
        int prevArea = -2;
        for (int i = 0; i < layout.rows.length; i++) {
            KeyboardLayout.Row row = layout.rows[i];
            int a = rowArea(i);
            if (a != prevArea) {
                if (prevArea >= 0) y += areaPad[prevArea][3];
                if (a >= 0) y += areaPad[a][1];
                prevArea = a;
            }
            float left = padL + (a >= 0 ? areaPad[a][0] : 0), right = padR + (a >= 0 ? areaPad[a][2] : 0);
            float unit = (w - left - right) / layout.columns;
            float rh = row.height * rowUnit;
            float sum = 0;
            for (Key k : row.keys) sum += k.weight;
            float scale = sum > layout.columns ? layout.columns / sum : 1f;
            float x = left + (layout.columns - sum * scale) * unit / 2f;
            for (Key k : row.keys) {
                float kw = k.weight * scale * unit;
                k.rect.set(x, y, x + kw, y + rh);
                x += kw;
            }
            y += rh;
        }
        layoutJoysticks(w);
        joyGeomDirty = true;
        rebuildTouch();
    }

    /** 조이스틱의 누르는 범위: 보이는 원 반지름의 몇 배인지. */
    public static final float JOYSTICK_HIT = 1.2f;

    /** 조이스틱의 보이는 반지름 (px). 배치 뒤의 rect(누르는 범위)에서 구한다. */
    public static float joystickRadius(Key k) {
        return k.rect.width() / 2f / JOYSTICK_HIT;
    }

    /** 조이스틱이 이웃 키들을 파낸 원의 반지름 (px): 보이는 원에 키 사이 간격만큼 더한다. */
    public float joystickHoleRadius(Key k) {
        return joystickRadius(k) + Math.max(gapX, gapY) * 0.6f + dp(1);
    }

    /**
     * 조이스틱(폭 없는 커서 이동 키)을 앞뒤 두 키의 경계 위쪽, 윗줄과 만나는 곳에 놓는다. 줄에서 폭이 0인 자리(경계)가
     * 가로 위치이고, 그 줄의 위쪽 가장자리가 세로 위치다. rect는 누르는 범위(원을 감싼 정사각형)로 바꾼다.
     */
    private void layoutJoysticks(int w) {
        for (KeyboardLayout.Row row : layout.rows) {
            for (Key k : row.keys) {
                if (!k.isJoystick()) continue;
                float r = rowUnitPx * k.joystickRadius(), hit = r * JOYSTICK_HIT;   // 반지름은 줄 높이에 대한 비율 (모드마다)
                float cx = Math.max(r, Math.min(w - r, k.rect.left));
                float cy = k.rect.top;
                k.rect.set(cx - hit, cy - hit, cx + hit, cy + hit);
            }
        }
    }

    /** (x, y)를 덮는 조이스틱. 없으면 null. 조이스틱은 키들 위에 얹혀 있어 다른 키보다 먼저 본다. */
    private Key joystickAt(float x, float y) {
        ensureJoyGeom();   // 조이스틱이 없으면 바로 끝난다
        for (int i = 0; i < joys.size(); i++) {
            Key k = joys.get(i);
            if (Math.hypot(x - k.rect.centerX(), y - k.rect.centerY()) <= k.rect.width() / 2f) return k;
        }
        return null;
    }

    /** 설정의 글자 키 힌트(길게 누르기 힌트, 밀기 힌트, 두벌식 자모 힌트, 숫자 힌트)를 따른다. */
    public void applyHints(com.alternative_studios.newswipe.Prefs prefs) {
        for (int l = 0; l < 3; l++) {
            setPopupHints(l, !prefs.popupHintHidden(l), prefs.popupHintPosition(l));
            setSwipeHints(l, prefs.swipeHint(l), prefs.swipeHintKeyColor(), prefs.swipeHintLarge());
        }
        setPopupHintStyle(prefs.popupHintKeyColor(), prefs.popupHintLarge());
        setDubeolsikHint(prefs.dubeolsikHintShown());
        setDubeolsikHintStyle(prefs.dubeolsikHintKeyColor(), prefs.dubeolsikHintLarge());
        setNumberHintHidden(prefs.numberHintHidden());
    }

    /** 설정의 키 모양(그림자, 모서리, 격자 색, 키 간격)과 글자 키 힌트를 따른다 (설정 화면의 키보드 미리보기). */
    public void applyLook(com.alternative_studios.newswipe.Prefs prefs) {
        Context c = getContext();
        setKeyShadow(prefs.keyShadow(), prefs.keyShadowStrength());
        setKeyRadius(com.alternative_studios.newswipe.ui.Ui.dp(c, prefs.keyRadiusDp()));
        setGridColors(prefs.gridColors());
        applyHints(prefs);
        setKeyGaps(com.alternative_studios.newswipe.ui.Ui.dp(c, prefs.keyGapXDp()), com.alternative_studios.newswipe.ui.Ui.dp(c, prefs.keyGapYDp()));
    }

    /** 색 정렬: Shift·⌫는 글자 키 색, 스페이스바는 기능키 색, Shift 고정은 강조색 없이. */
    private boolean gridColors;

    public void setGridColors(boolean on) {
        if (gridColors == on) return;
        gridColors = on;
        invalidate();
    }

    /**
     * ⌫(위·왼쪽·아래), Shift·Fn(위·오른쪽·아래)와 스페이스바(위쪽)의 터치 인식 범위에서 뺄 비율 (0이면 그대로).
     * 키 모양은 바꾸지 않는다.
     */
    private float deleteShrink, spaceShrink, shiftShrink;
    /** 그 밖의 하단 기능키(BottomKeys ID)마다 위쪽 터치 인식 범위에서 뺄 비율. 없는 키는 그대로. */
    private java.util.Map<String, Float> bottomShrink = java.util.Collections.emptyMap();

    public void setHitShrink(float deleteFraction, float spaceFraction, float shiftFraction,
                             java.util.Map<String, Float> bottomFractions) {
        deleteShrink = deleteFraction;
        spaceShrink = spaceFraction;
        shiftShrink = shiftFraction;
        bottomShrink = bottomFractions;
    }

    private float bottomShrinkOf(Key k) {
        if (bottomShrink.isEmpty()) return 0f;
        String id = BottomKeys.idOf(k);
        Float f = id == null ? null : bottomShrink.get(id);
        return f == null ? 0f : f;
    }

    /**
     * 손가락이 닿은 자리의 키. '적응형 인식 범위'를 켰으면 학습한 대로 다시 판정한다 (글자 키와 기능키 모두).
     */
    private Key keyAt(float x, float y) {
        Key k = keyAtRaw(x, y);
        int ti = touchIndexOf(k);
        if (!touchAdapt || ti < 0) return k;
        ensureTouch();
        if (touchGeo == null) return k;
        int i = touchGeo.resolve(ti, x, y);
        return i == ti || i < 0 ? k : touchKeys[i];
    }

    /** 키 k의 지금 자판 키 자리 번호 (지금 자판의 키가 아니거나 배우지 않는 키면 -1). */
    private int touchIndexOf(Key k) {
        if (k == null || touchGeo == null) return -1;
        int i = k.touchIndex;
        return i >= 0 && i < touchKeys.length && touchKeys[i] == k ? i : -1;
    }

    /** 손가락이 닿은 자리의 키 (그린 키 그대로, 학습한 판정 없이). */
    private Key keyAtRaw(float x, float y) {
        if (layout == null) return null;
        Key joy = joystickAt(x, y);
        if (joy != null) return joy;
        int ri = layout.rows.length - 1;
        for (int i = 0; i < layout.rows.length; i++) {
            KeyboardLayout.Row row = layout.rows[i];
            if (row.keys.length > 0 && y < row.keys[0].rect.bottom) {
                ri = i;
                break;
            }
        }
        Key k = keyInRow(layout.rows[ri], x);
        if (k == null) return null;
        // 좁힌 범위 밖(⌫의 위·왼쪽·아래 끝, Shift·Fn의 위·오른쪽·아래 끝, 스페이스바·하단 기능키의 위쪽 끝)을 누르면
        // 그쪽 이웃 키(윗줄·옆·아랫줄 키)를 누른 것으로 본다. ㅣ·ㅡ 등을 누르려다 ⌫가, ㅋ·ㅁ 등을 누르려다 Shift가,
        // 윗줄 글자를 누르려다 스페이스바·하단 기능키가 눌리는 일을 줄인다.
        // 하단 기능키 설정은 맨 아래 줄에 있을 때만 쓴다 (쉼표·온점이 다른 줄에 있는 자판도 있다).
        boolean delete = k.type == Key.DELETE, shift = k.type == Key.SHIFT || k.type == Key.FUNCTION;
        float shrink = delete ? deleteShrink : shift ? shiftShrink : k.type == Key.SPACE ? spaceShrink
                : ri == layout.rows.length - 1 ? bottomShrinkOf(k) : 0f;
        if (shrink <= 0f) return k;
        float bandY = k.rect.height() * shrink, bandX = k.rect.width() * shrink;
        // 각 가장자리에서 얼마나 떨어져 있는지 (좁힌 범위 안이면 그 가장자리 쪽 이웃이 후보).
        float fromTop = y - k.rect.top, fromLeft = x - k.rect.left, fromRight = k.rect.right - x, fromBottom = k.rect.bottom - y;
        Key best = null;
        float bestDist = Float.MAX_VALUE;
        if (fromTop < bandY && ri > 0) {
            Key above = keyInRow(layout.rows[ri - 1], x);
            if (above != null && above.type != Key.SPACER && above.type != Key.GAP) {
                best = above;
                bestDist = fromTop;
            }
        }
        if (delete && fromLeft < bandX && fromLeft < bestDist) {
            Key left = leftNeighbor(layout.rows[ri], k);
            if (left != null) {
                best = left;
                bestDist = fromLeft;
            }
        }
        if (shift && fromRight < bandX && fromRight < bestDist) {
            Key right = rightNeighbor(layout.rows[ri], k);
            if (right != null) {
                best = right;
                bestDist = fromRight;
            }
        }
        if ((delete || shift) && fromBottom < bandY && fromBottom < bestDist && ri < layout.rows.length - 1) {
            // 아래쪽은 글자 키일 때만 넘긴다 (맨 아래 기능키 줄의 엔터 등이 잘못 눌리지 않게).
            Key below = keyInRow(layout.rows[ri + 1], x);
            if (below != null && below.type == Key.CHAR && !below.isFunctional()) best = below;
        }
        // 모서리에서는 더 가까운 가장자리 쪽 이웃을 고른다.
        return best != null ? best : k;
    }

    /** 줄에서 바로 왼쪽의 실제 키 (빈칸은 건너뛴다). 없으면 null. */
    private static Key leftNeighbor(KeyboardLayout.Row row, Key k) {
        Key prev = null;
        for (Key other : row.keys) {
            if (other == k) return prev;
            if (other.type != Key.SPACER && other.type != Key.GAP && !other.isJoystick()) prev = other;
        }
        return null;
    }

    /** 줄에서 바로 오른쪽의 실제 키 (빈칸은 건너뛴다). 없으면 null. */
    private static Key rightNeighbor(KeyboardLayout.Row row, Key k) {
        boolean seen = false;
        for (Key other : row.keys) {
            if (other == k) seen = true;
            else if (seen && other.type != Key.SPACER && other.type != Key.GAP && !other.isJoystick()) return other;
        }
        return null;
    }

    /** 줄에서 x 위치의 키. 키 사이 빈틈(GAP 포함)이면 가장 가까운 키. */
    private static Key keyInRow(KeyboardLayout.Row target, float x) {
        Key best = null;
        float bestDist = Float.MAX_VALUE;
        for (Key k : target.keys) {
            if (k.type == Key.GAP || k.isJoystick()) continue;   // 빈틈은 건너뛰어 양옆 중 가까운 키로 간다 (조이스틱은 따로 본다)
            if (x >= k.rect.left && x < k.rect.right) return k;
            float d = Math.min(Math.abs(x - k.rect.left), Math.abs(x - k.rect.right));
            if (d < bestDist) {
                bestDist = d;
                best = k;
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- 그리기

    @Override
    protected void onDraw(Canvas c) {
        if (layout == null) return;
        ensureJoyGeom();
        // 미리보기가 위로 넘어가려고 클리핑을 껐으므로, drawColor를 쓰면 위쪽 툴바까지 덮어 버린다.
        fill.setColor(theme.background);
        c.drawRect(0, 0, getWidth(), getHeight(), fill);
        if (theme.neu) {
            // 그림자를 먼저 모두 깔고 키 면을 그 위에 그려, 이웃 키의 그림자가 키 면을 덮지 않게 한다 (조이스틱의 그림자도).
            for (KeyboardLayout.Row row : layout.rows) {
                for (Key k : row.keys) {
                    if (k.type != Key.SPACER && k.type != Key.GAP && !k.hidden && !isPressed(k)) drawNeuRaised(c, k);
                }
            }
        }
        // 조이스틱이 있으면 키 면에서 조이스틱 자리를 둥글게 오려 낸다. 바탕색으로 덮어 파내면 그 자리에 깔린 이웃 키의
        // 그림자(Neumorphism)까지 지워지므로, 그림자는 그대로 두고 면만 오린다. 조이스틱이 없으면 아무것도 하지 않는다.
        boolean holes = !joys.isEmpty();
        if (holes && keyShadow && !theme.neu && !theme.metro && !theme.nothing && theme.faceAlpha > 0) {
            // 기본 모드의 키 그림자: 조이스틱에 파인 키는 파인 모양 그대로 그림자를 드리운다 (면을 오리기 전에 그려, 파인 가장자리
            // 아래 조이스틱 둘레에도 그림자가 보이게). 네모 그림자는 drawKey가 그리지 않는다.
            for (int i = 0; i < notchList.size(); i++) {
                Notch n = notchList.get(i);
                if (!isPressed(n.key)) drawNotchedShadow(c, n);
            }
        }
        if (holes) {
            c.save();
            c.clipOutPath(joyHoles);
        }
        for (int ri = 0; ri < layout.rows.length; ri++) {
            drawingNumberRow = rowArea(ri) == AREA_NUMBER;
            for (Key k : layout.rows[ri].keys) if (k.type != Key.SPACER && k.type != Key.GAP && !k.hidden && !k.joystick) drawKey(c, k);
        }
        drawingNumberRow = false;
        if (holes) c.restore();
        // 조이스틱은 키들 위에 얹는다.
        for (int i = 0; i < joys.size(); i++) drawJoystick(c, joys.get(i));
        // 미리보기 말풍선
        if (showPreview) {
            for (int i = 0; i < pointers.size(); i++) {
                Pointer p = pointers.get(i);
                if (p.key.type == Key.CHAR && (p.mode == NORMAL || p.mode == SWIPED || p.mode == SWIPE_REPEAT)) {
                    String swiped = p.mode == SWIPED || p.mode == SWIPE_REPEAT ? p.key.swipeText(p.swipeDir) : null;
                    drawPreview(c, p.key, swiped != null ? swiped : displayLabel(p.key));
                }
            }
        }
        if (!trailViewShown()) drawGlideTrail(c);
        if (touchMap) drawTouchMap(c);
        if (popupItems != null) drawPopup(c);
    }

    /** 키 글자의 글꼴: Nothing은 Space Grotesk (라틴 문자·숫자·기호, 한글은 시스템 글꼴로 이어 쓴다). */
    private Typeface charFace() {
        return theme.nothing ? com.alternative_studios.newswipe.ui.Nothing.grotesk(getContext()) : Typeface.DEFAULT;
    }

    /** 힌트·기능키 이름의 글꼴: Nothing은 계기판 라벨처럼 Space Mono. */
    private Typeface monoFace() {
        return theme.nothing ? com.alternative_studios.newswipe.ui.Nothing.mono(getContext()) : Typeface.DEFAULT;
    }

    private boolean isPressed(Key k) {
        for (int i = 0; i < pointers.size(); i++) {
            if (pointers.get(i).key == k && pointers.get(i).mode != GLIDE) return true;
        }
        return false;
    }

    /** 조이스틱 점이 가운데에서 옮겨 간 거리 (joyDot이 채운다). */
    private float dotDx, dotDy;

    /** 손가락이 (dx, dy) 움직였을 때 조이스틱 점의 자리: 손가락을 따라가되 반지름 r의 절반까지만. */
    private void joyDot(float dx, float dy, float r) {
        float d = (float) Math.hypot(dx, dy), max = r * 0.5f;
        if (d > max) {
            dx *= max / d;
            dy *= max / d;
        }
        dotDx = dx;
        dotDy = dy;
    }

    private Pointer pointerOn(Key k) {
        for (int i = 0; i < pointers.size(); i++) {
            if (pointers.get(i).key == k) return pointers.get(i);
        }
        return null;
    }

    /**
     * 조이스틱 모드의 커서 이동 키: 키 사이를 배경색 원으로 파내고 그 안에 기능키 색의 동그란 면과 강조색 점을 그린다.
     * 누르고 밀면 점이 미는 쪽으로 따라간다. Neumorphism·Metro 모드에서는 그 모드의 키 모양을 따른다.
     */
    private void drawJoystick(Canvas c, Key k) {
        float cx = k.rect.centerX(), cy = k.rect.centerY(), r = joystickRadius(k);
        Pointer p = pointerOn(k);
        boolean pressed = p != null;
        // 이웃 키들을 파낸 자리는 onDraw가 키 면을 그릴 때 오려 둔다 (그 자리의 그림자는 남는다).
        RectF face = tmp;
        face.set(cx - r, cy - r, cx + r, cy + r);
        if (theme.neu) {
            if (pressed) {
                Neu.drawInset(c, face, r, neuOffset(), neuBlur(), theme.keyPressed, Neu.pressedLight(theme, theme.functionKey),
                        Neu.pressedDark(theme, theme.functionKey), fill);
            } else {
                // 솟아오른 그림자는 onDraw가 다른 키 그림자와 함께 먼저 깔아 두었다 (이웃 키 면을 덮지 않게).
                Neu.drawFace(c, face, r, theme.functionKey, theme, fill);
            }
        } else if (theme.metro) {
            // Metro: 다른 키처럼 그림자 없이, 누르면 강조색으로 빛나고 점은 그 위의 색이 된다.
            fill.setColor(pressed ? theme.accent : theme.functionKey);
            c.drawCircle(cx, cy, r, fill);
        } else if (theme.custom != null) {
            // 내 테마: 다른 키처럼 키 배경 채우기와 테두리를 따른다.
            if (keyShadow && !pressed && theme.faceAlpha > 0) drawCircleShadow(c, cx, cy, r);
            boolean keycap = theme.shape == KeyShape.KEYCAP;
            if (keycap && pressed) {
                // 키캡: 다른 키처럼 색을 바꾸지 않고 윗면이 가운데로 내려앉는다 (음각)
                int sunkFace = theme.faceAlpha > 0 ? theme.face(theme.functionKey) : (theme.keyPressed & 0x00FFFFFF) | 0x66000000;
                fill.setColor(KeyShapePath.keycapRim(KeyShapePath.keycapRim(sunkFace)));
                c.drawCircle(cx, cy, r, fill);
                float tr = joyCapRadius(r);
                fill.setColor(sunkFace);
                c.drawCircle(cx, cy, tr, fill);
                drawSunkCircle(c, cx, cy, tr);
                if (theme.borderDp > 0) {
                    float bw = borderWidth();
                    stroke().setStrokeWidth(bw);
                    stroke.setColor(theme.functionBorder);   // 조이스틱은 기능키
                    c.drawCircle(cx, cy, Math.max(0, r - bw / 2), stroke);
                    if (theme.faceAlpha == 0) {
                        stroke.setStrokeWidth(bw * 0.7f);
                        c.drawCircle(cx, cy, tr, stroke);
                    }
                }
                keycap = false;   // 점은 가운데 그대로
            } else {
                fill.setColor(pressed ? (theme.keyPressed & 0x00FFFFFF) | (Math.max(theme.faceAlpha, 0x66) << 24)
                        : theme.face(theme.functionKey));
                int capFace = fill.getColor();
                if ((capFace >>> 24) > 0) {
                    if (keycap) fill.setColor(KeyShapePath.keycapRim(capFace));
                    c.drawCircle(cx, cy, r, fill);
                    if (keycap) {
                        // 키캡: 다른 키처럼 조금 위로 올라온 둥근 윗면
                        fill.setColor(capFace);
                        c.drawCircle(cx, cy - joyCapLift(r), joyCapRadius(r), fill);
                    }
                }
                if (theme.borderDp > 0) {
                    float bw = borderWidth();
                    stroke().setStrokeWidth(bw);
                    stroke.setColor(theme.functionBorder);   // 조이스틱은 기능키
                    c.drawCircle(cx, cy, Math.max(0, r - bw / 2), stroke);
                    if (keycap && theme.faceAlpha == 0) {
                        stroke.setStrokeWidth(bw * 0.7f);
                        c.drawCircle(cx, cy - joyCapLift(r), joyCapRadius(r), stroke);
                    }
                }
            }
            if (keycap) cy -= joyCapLift(r);   // 점도 윗면 가운데에
        } else {
            // '키 그림자'를 켜면 다른 키처럼 아래에 그림자 (Nothing에는 그림자가 없다)
            if (keyShadow && !pressed && !theme.nothing) drawCircleShadow(c, cx, cy, r);
            fill.setColor(pressed ? theme.keyPressed : theme.functionKey);
            c.drawCircle(cx, cy, r, fill);
        }
        float dotX = cx, dotY = cy;
        if (pressed) {
            joyDot(p.lastX - p.downX, p.lastY - p.downY, r);
            dotX += dotDx;
            dotY += dotDy;
        }
        // Nothing: 빨강은 엔터 키 하나에만 쓰고, 조이스틱의 점은 제목색
        fill.setColor(theme.metro && pressed ? theme.onAccent : theme.nothing ? theme.display : theme.accent);
        c.drawCircle(dotX, dotY, Math.max(dp(3), r * 0.3f), fill);
    }

    /** 키캡 조이스틱 윗면의 반지름과 올라온 만큼 (키의 윗면 여백 {@link KeyShape#keycapInsets}과 같은 비율). */
    private static float joyCapRadius(float r) {
        float[] in = KeyShape.keycapInsets(2 * r, 2 * r);
        return r - (in[0] + (in[1] + in[3]) / 2f) / 2f;
    }

    private static float joyCapLift(float r) {
        return KeyShape.keycapLift(2 * r, 2 * r);
    }

    /** Shift를 켜면 로마자를 대문자로 보이는 자판 (영어, 중국어 병음, 일본어 로마자). */
    private boolean upperCaseLayout() {
        return layout.kind == KeyboardLayout.ENGLISH || layout.kind == KeyboardLayout.CHINESE
                || layout.kind == KeyboardLayout.JAPANESE;
    }

    private String displayLabel(Key k) {
        if (k.type == Key.CHAR && layout.isLetters() && shiftState != 0) return k.shifted;
        return k.label;
    }

    /**
     * 키 아랫변 바로 밑에만 보이는 그림자 (삼성 키보드처럼). 조금 아래로 내려 그린 그림자를
     * 키 아래쪽 절반 영역으로만 잘라 내서 위쪽과 옆쪽에는 번지지 않게 한다.
     */
    private void drawShadow(Canvas c, RectF r) {
        if (shadowPaint == null) {
            shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadowPaint.setMaskFilter(new android.graphics.BlurMaskFilter(dp(1.6f), android.graphics.BlurMaskFilter.Blur.NORMAL));
        }
        int max = theme.dark ? 190 : 130;
        shadowPaint.setColor((Math.round(max * keyShadowStrength / 100f) << 24));
        float dy = dp(1.3f);
        float blur = dp(3);
        c.save();
        c.clipRect(r.left - blur, r.centerY(), r.right + blur, r.bottom + dy + blur);
        // 옆으로 번진 부분이 키 가장자리 밖으로 보이지 않도록 좌우를 살짝 줄여 그린다.
        if (theme.shape == KeyShape.ROUNDED) {
            c.drawRoundRect(r.left + dp(0.8f), r.top + dy, r.right - dp(0.8f), r.bottom + dy, radius, radius, shadowPaint);
        } else {
            shapePath.rewind();
            addFace(shapePath, r.left + dp(0.8f), r.top + dy, r.right - dp(0.8f), r.bottom + dy, 0);
            c.drawPath(shapePath, shadowPaint);
        }
        c.restore();
    }

    // ---------------------------------------------------------------- 조이스틱에 파인 키 (그림자·면)
    //
    // 조이스틱 자리와 파인 키는 배치·키 간격·곡률·화면 밀도가 바뀔 때만 다시 센다 (joyGeomDirty). 그릴 때는 센 것만 쓰고,
    // 조이스틱이 없으면 joys가 비어 있어 아무 일도 하지 않는다. 파인 모양(Path)과 Neumorphism 그림자 비트맵은 쓸 때 한 번 만든다.

    /** 조이스틱에 파인 키 하나: 면 자리, 파낸 조이스틱들, 쓸 때 만들어 두는 모양·그림자. */
    private static final class Notch {
        final Key key;
        final RectF face = new RectF();
        final ArrayList<Key> holes = new ArrayList<>(1);
        /** 기본 모드 그림자 모양: 뷰 좌표, 좌우를 조금 줄이고 그림자 거리만큼 내린 (네모 - 원). */
        Path flatShadow;
        /** 내 테마의 테두리 모양과 그때의 두께 (px). */
        Path border;
        /** 내 테마 키캡의 윗면 (파낸 자리 둘레에 가장자리를 남긴 모양). */
        Path keycapTop;
        float borderWidth;
        /** Neumorphism 그림자: 구운 비트맵과 그때의 색·흐림 값. */
        Bitmap neuShadow;
        int neuSig;

        Notch(Key key) {
            this.key = key;
        }
    }

    private boolean joyGeomDirty = true;
    private final ArrayList<Key> joys = new ArrayList<>();
    private final ArrayList<Notch> notchList = new ArrayList<>();
    private final java.util.IdentityHashMap<Key, Notch> notches = new java.util.IdentityHashMap<>();

    /** 바뀐 것이 있으면 조이스틱 자리·오려 낼 모양·파인 키를 다시 센다 (그리기 전에 부른다). */
    private void ensureJoyGeom() {
        if (!joyGeomDirty) return;
        joyGeomDirty = false;
        joys.clear();
        notchList.clear();
        notches.clear();
        joyHoles.rewind();
        if (layout == null) return;
        for (KeyboardLayout.Row row : layout.rows) {
            for (Key k : row.keys) {
                if (!k.joystick) continue;
                joys.add(k);
                joyHoles.addCircle(k.rect.centerX(), k.rect.centerY(), joystickHoleRadius(k), Path.Direction.CW);
            }
        }
        if (joys.isEmpty()) return;
        for (KeyboardLayout.Row row : layout.rows) {
            for (Key k : row.keys) {
                if (k.type == Key.SPACER || k.type == Key.GAP || k.hidden || k.joystick) continue;
                Notch n = null;
                for (int i = 0; i < joys.size(); i++) {
                    Key j = joys.get(i);
                    float l = k.rect.left + gapX / 2, t = k.rect.top + gapY / 2, r = k.rect.right - gapX / 2, b = k.rect.bottom - gapY / 2;
                    float cx = j.rect.centerX(), cy = j.rect.centerY();
                    float nx = Math.max(l, Math.min(cx, r)), ny = Math.max(t, Math.min(cy, b));
                    if (Math.hypot(nx - cx, ny - cy) >= joystickHoleRadius(j)) continue;
                    if (n == null) {
                        n = new Notch(k);
                        n.face.set(l, t, r, b);
                    }
                    n.holes.add(j);
                }
                if (n != null) {
                    notchList.add(n);
                    notches.put(k, n);
                }
            }
        }
    }

    /** 파인 키의 (네모 - 원) 모양. dx, dy만큼 옮긴 좌표로, 좌우를 inset만큼 줄여서. */
    private Path notchShape(Notch n, float dx, float dy, float inset) {
        RectF f = n.face;
        Path shape = new Path();
        addFace(shape, f.left + inset + dx, f.top + dy, f.right - inset + dx, f.bottom + dy, 0);
        cutHoles(shape, n, dx, dy, 0);
        return shape;
    }

    /** 조이스틱에 파인 키의 모양 path에서 조이스틱 자리(원, 반지름에 grow를 더해)를 파낸다. (dx, dy)만큼 옮긴 자리. */
    private void cutHoles(Path path, Notch n, float dx, float dy, float grow) {
        Path hole = holePath;
        for (int i = 0; i < n.holes.size(); i++) {
            Key j = n.holes.get(i);
            hole.rewind();
            hole.addCircle(j.rect.centerX() + dx, j.rect.centerY() + dy, joystickHoleRadius(j) + grow, Path.Direction.CW);
            path.op(hole, Path.Op.DIFFERENCE);
        }
    }

    /** {@link #cutHoles}가 쓰는 원 (그릴 때마다 만들지 않게). */
    private final Path holePath = new Path();

    /** Neumorphism: 조이스틱에 파인 긴 흰색 면(스페이스바 등)은 파인 가장자리 안쪽에도 변 띠를 붙인다 (Neu.drawNotchEdgeShade). */
    private void drawNotchEdgeShades(Canvas c, Notch n, int color) {
        if (n == null || color != theme.key) return;
        for (int i = 0; i < n.holes.size(); i++) {
            Key j = n.holes.get(i);
            Neu.drawNotchEdgeShade(c, n.face, radius, color, theme, j.rect.centerX(), j.rect.centerY(), joystickHoleRadius(j), fill);
        }
    }

    /** 기본 모드: {@link #drawShadow}와 같은 그림자를, 조이스틱 자리만큼 둥글게 파인 키 모양 그대로 그린다. */
    private void drawNotchedShadow(Canvas c, Notch n) {
        if (shadowPaint == null) {
            shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadowPaint.setMaskFilter(new android.graphics.BlurMaskFilter(dp(1.6f), android.graphics.BlurMaskFilter.Blur.NORMAL));
        }
        int max = theme.dark ? 190 : 130;
        shadowPaint.setColor((Math.round(max * keyShadowStrength / 100f) << 24));
        float dy = dp(1.3f), blur = dp(3);
        if (n.flatShadow == null) n.flatShadow = notchShape(n, 0, dy, dp(0.8f));
        RectF r = n.face;
        c.save();
        c.clipRect(r.left - blur, r.centerY(), r.right + blur, r.bottom + dy + blur);
        c.drawPath(n.flatShadow, shadowPaint);
        c.restore();
    }

    /** 조이스틱 아래쪽에만 보이는 그림자: {@link #drawShadow}와 같은 붓·세기·거리로, 둥근 면에 맞춰 그린다. */
    private void drawCircleShadow(Canvas c, float cx, float cy, float r) {
        if (shadowPaint == null) {
            shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            shadowPaint.setMaskFilter(new android.graphics.BlurMaskFilter(dp(1.6f), android.graphics.BlurMaskFilter.Blur.NORMAL));
        }
        int max = theme.dark ? 190 : 130;
        shadowPaint.setColor((Math.round(max * keyShadowStrength / 100f) << 24));
        float dy = dp(1.3f), blur = dp(3);
        c.save();
        c.clipRect(cx - r - blur, cy, cx + r + blur, cy + r + dy + blur);   // 아래쪽 절반만 (위·옆으로 번지지 않게)
        c.drawCircle(cx, cy + dy, r - dp(0.4f), shadowPaint);
        c.restore();
    }

    /** 눌린 키캡 조이스틱의 둥근 윗면 (그릴 때마다 만들지 않게). */
    private final Path facePath = new Path();
    /** 내 테마의 테두리 붓 (쓸 때 만든다). */
    private Paint stroke;

    private Paint stroke() {
        if (stroke == null) {
            stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
        }
        return stroke;
    }

    /** 내 테마의 테두리 두께 (px). */
    private float borderWidth() {
        return dp(theme.borderDp);
    }

    /** 지금 그리는 키의 테두리 색 (drawKey가 키의 영역에 맞춰 정한다). */
    private int keyBorder;

    /**
     * 내 테마의 키 테두리: 면 안쪽에 그린다 (키 사이 간격을 침범하지 않게). 조이스틱에 파인 키는 파인 모양 그대로.
     * sunk: 눌려 들어간 키캡 (배경 없는 키캡의 윗면 선도 내려앉은 자리에).
     */
    private void drawBorder(Canvas c, RectF r, Notch notch, boolean sunk) {
        if (theme.borderDp <= 0) return;
        float bw = Math.min(borderWidth(), Math.min(r.width(), r.height()) / 4f);
        if (bw <= 0) return;
        Paint p = stroke();
        p.setStrokeWidth(bw);
        p.setColor(keyBorder);
        float in = bw / 2f;
        if (notch != null) {
            if (notch.border == null || notch.borderWidth != bw) {
                notch.border = notchBorder(notch, in);
                notch.borderWidth = bw;
            }
            c.drawPath(notch.border, p);
            if (theme.shape == KeyShape.KEYCAP && theme.faceAlpha == 0) {
                p.setStrokeWidth(bw * 0.7f);
                c.drawPath(sunk ? keycapSunkTop(r, notch) : keycapTop(r, notch), p);
            }
            return;
        }
        if (theme.shape == KeyShape.ROUNDED || theme.shape == KeyShape.KEYCAP) {
            float rr = Math.max(0, Math.min(radius, Math.min(r.width(), r.height()) / 2f) - in);
            c.drawRoundRect(r.left + in, r.top + in, r.right - in, r.bottom - in, rr, rr, p);
            if (theme.shape == KeyShape.KEYCAP && theme.faceAlpha == 0) {
                // 배경 없는 키캡: 윗면도 조금 가는 선으로
                p.setStrokeWidth(bw * 0.7f);
                c.drawPath(sunk ? keycapSunkTop(r, null) : keycapTop(r, null), p);
            }
        } else {
            shapePath.rewind();
            addFace(shapePath, r.left + in, r.top + in, r.right - in, r.bottom - in, in);
            c.drawPath(shapePath, p);
        }
    }

    /**
     * 키캡 윗면 모양. 조이스틱에 파인 키는 파낸 원 둘레에도 가장자리가 남게, 윗면을 원보다 가장자리 폭만큼 더 크게 파낸다
     * (파인 키의 윗면은 Notch에 한 번 만들어 둔다).
     */
    private Path keycapTop(RectF r, Notch notch) {
        if (notch != null && notch.keycapTop != null) return notch.keycapTop;
        Path top = notch != null ? new Path() : shapePath;
        top.rewind();
        KeyShapePath.addKeycapTop(top, r.left, r.top, r.right, r.bottom, keyRadius(r));
        if (notch != null) {
            cutHoles(top, notch, 0, 0, KeyShape.keycapInsets(r.width(), r.height())[0]);
            notch.keycapTop = top;
        }
        return top;
    }

    /** 눌린 키캡의 내려앉은 윗면 모양 (조이스틱에 파인 키는 파낸 자리 둘레를 남기고). 누를 때만 쓰므로 그때그때 만든다. */
    private Path keycapSunkTop(RectF r, Notch notch) {
        Path top = shapePath;
        top.rewind();
        KeyShapePath.addKeycapPressedTop(top, r.left, r.top, r.right, r.bottom, keyRadius(r));
        if (notch != null) cutHoles(top, notch, 0, 0, KeyShape.keycapInsets(r.width(), r.height())[0]);
        return top;
    }

    /** 오목한 면 안쪽 그림자를 그리는 흐린 선. */
    private Paint sunkPaint;

    /**
     * 눌린 키캡 (음각): 가장자리(짙은 색) 안으로 윗면이 내려앉고, 내려앉은 윗면 안쪽 위 가장자리에 그림자, 아래 가장자리에 옅은 빛이
     * 든다 (Neumorphism의 눌린 키처럼). 면 색은 바꾸지 않는다.
     */
    private void drawKeycapPressed(Canvas c, RectF r, Notch notch, int face) {
        fill.setColor(KeyShapePath.keycapRim(KeyShapePath.keycapRim(face)));   // 우물 벽: 평소 가장자리보다 조금 더 짙게
        c.drawRoundRect(r, radius, radius, fill);
        Path top = keycapSunkTop(r, notch);
        fill.setColor(face);
        c.drawPath(top, fill);
        float off = Math.max(dp(1), Math.min(dp(2f), Math.min(r.width(), r.height()) * 0.03f));
        float blur = off * 1.4f;
        sunkPaint = KeyShapePath.sunkPaint(sunkPaint, blur);
        float[] in = KeyShape.keycapPressedInsets(r.width(), r.height());
        float rr = KeyShape.keycapTopRadius(r.width(), r.height(), radius);
        KeyShapePath.drawSunkShade(c, sunkPaint, top, r.left + in[0], r.top + in[1], r.right - in[2], r.bottom - in[3], rr,
                off, blur, theme.dark);
    }

    /** 오목하게 내려앉은 둥근 면(눌린 키캡 조이스틱)의 안쪽 그림자. */
    private void drawSunkCircle(Canvas c, float cx, float cy, float r) {
        float off = Math.max(dp(1), Math.min(dp(2f), r * 0.06f)), blur = off * 1.4f;
        sunkPaint = KeyShapePath.sunkPaint(sunkPaint, blur);
        facePath.rewind();
        facePath.addCircle(cx, cy, r, Path.Direction.CW);
        // 반지름 r의 둥근 사각형(정사각형)은 원이다
        KeyShapePath.drawSunkShade(c, sunkPaint, facePath, cx - r, cy - r, cx + r, cy + r, r, off, blur, theme.dark);
    }

    /**
     * 키 k가 그려지는 면(키 사이 틈을 뺀 자리)을 out에 넣고 그 곡률을 돌려준다 (이 뷰 기준 좌표). 첫 시작 가이드가 실제 키 자리에
     * 누르는 모습을 얹는 데 쓴다.
     */
    public float keyFace(Key k, RectF out) {
        out.set(k.rect.left + gapX / 2, k.rect.top + gapY / 2, k.rect.right - gapX / 2, k.rect.bottom - gapY / 2);
        return keyRadius(out);
    }

    /** 키 r의 실제 곡률 (짧은 변의 반까지). */
    private float keyRadius(RectF r) {
        return Math.min(radius, Math.min(r.width(), r.height()) / 2f);
    }

    /** 키캡은 글자·아이콘을 윗면 가운데로 (조금 위로) 올린다. */
    private static float keycapLift(RectF r) {
        return KeyShape.keycapLift(r.width(), r.height());
    }

    /** 형태를 그릴 때 쓰는 모양 (그릴 때마다 만들지 않게). */
    private final Path shapePath = new Path();

    /**
     * path에 키 면 모양을 더한다: 내 테마는 고른 형태({@link KeyShape}), 다른 모드는 둥근 사각형. shrink는 면 안쪽으로 줄인 만큼 (테두리):
     * 그만큼 곡률도 줄여 바깥 모양과 나란하게 한다.
     */
    private void addFace(Path path, float l, float t, float r, float b, float shrink) {
        float rr = Math.max(0, Math.min(radius, Math.min(r - l + shrink * 2, b - t + shrink * 2) / 2f) - shrink);
        KeyShapePath.add(path, theme.shape, l, t, r, b, rr, lineWidth(), lineLength(),
                theme.custom != null && theme.custom.lineRound);
    }

    /** 밑줄 형태의 막대 두께 (px, 내 테마만). */
    private float lineWidth() {
        return theme.custom != null ? dp(theme.custom.lineDp()) : 0f;
    }

    /** 밑줄 형태의 막대 길이 (키 너비에 대한 비율, 내 테마만). */
    private float lineLength() {
        return theme.custom != null ? theme.custom.lineFraction() : KeyShape.DEFAULT_BAR_LEN;
    }

    /** 조이스틱에 파인 키의 테두리 모양: 면을 in만큼 안으로 줄이고, 파낸 원은 in만큼 키운다. */
    private Path notchBorder(Notch n, float in) {
        RectF f = n.face;
        Path shape = new Path();
        addFace(shape, f.left + in, f.top + in, f.right - in, f.bottom - in, in);
        cutHoles(shape, n, 0, 0, in);
        return shape;
    }

    /** 아이콘 크기: 기준 크기(최대 capDp)에 글자 크기 배율을 곱하고, 키 안에 들어가게 maxPx로 막는다. */
    private float iconSize(float base, int capDp, float maxPx) {
        return Math.min(Math.min(base, dp(capDp)) * textScale, maxPx);
    }

    /** 지금 그리는 키가 숫자 줄({@link #AREA_NUMBER})에 있는지: onDraw가 줄마다 정한다. */
    private boolean drawingNumberRow;

    /** 숫자 줄의 숫자 키인지 (내 테마에서 숫자 줄 색을 따로 쓴다). */
    private boolean numberRowKey(Key k) {
        return drawingNumberRow && !k.isFunctional();
    }

    /** 키 면의 종류: 글자 키, 기능키, 강조색, 숫자 줄, Nothing의 제목색 (면 색과 그 위의 글자 색을 정한다). */
    private static final int FACE_KEY = 0, FACE_FN = 1, FACE_ACCENT = 2, FACE_NUMBER = 3, FACE_DISPLAY = 4;

    /** 키 면의 종류 (눌리지 않았을 때). */
    private int faceKind(Key k) {
        if (k.type == Key.ENTER) {
            return theme.metro ? FACE_FN : FACE_ACCENT;   // Windows Phone의 엔터 키는 다른 기능키와 같은 회색
        } else if (gridColors && k.gridLetterColor) {
            return FACE_KEY;   // 일본어 12키: ま·ら 아래 칸은 가나 키와 같은 글자 키 색
        } else if (gridColors && layout.kind != KeyboardLayout.NUMBER && (k.type == Key.SHIFT || k.type == Key.FUNCTION
                || (k.type == Key.DELETE && !layout.flickSpace()) || k.type == Key.SYMBOL_PAGE)) {
            // 색 정렬: 글자 사이의 Shift·⌫·기호 쪽 넘김 키는 글자 키 색 (Shift 고정도 강조색 없이).
            // 숫자 자판과 일본어 12키 자판의 ⌫는 오른쪽 줄(▶·스페이스바 등)과 같은 기능키 색으로 둔다.
            return FACE_KEY;
        } else if (gridColors && layout.kind == KeyboardLayout.NUMBER && k.type == Key.CHAR
                && ("*".equals(k.label) || "#".equals(k.label))) {
            // 숫자 패드: 숫자 사이의 *·#는 숫자 키 색. 왼쪽 줄(가·?!@·쉼표·온점)은 오른쪽 줄(-·스페이스바·⌫)과
            // 같은 기능키 색으로 둔다 (아래의 기본 색).
            return FACE_KEY;
        } else if (gridColors && k.type == Key.SPACE) {
            return FACE_FN;   // 스페이스바는 맨 아래 줄의 다른 기능키 색
        } else if (k.type == Key.SHIFT && shiftState == 2) {
            return theme.nothing ? FACE_DISPLAY : FACE_ACCENT;   // Nothing: Shift 고정은 빨강 대신 뒤집힌 제목색
        } else if (numberRowKey(k)) {
            return FACE_NUMBER;
        } else {
            return k.isFunctional() ? FACE_FN : FACE_KEY;
        }
    }

    /** 키 면의 색 (눌리지 않았을 때). */
    private int faceColor(Key k) {
        switch (faceKind(k)) {
            case FACE_FN: return theme.functionKey;
            case FACE_ACCENT: return theme.accent;
            case FACE_NUMBER: return theme.numberKey;
            case FACE_DISPLAY: return theme.display;
            default: return theme.key;
        }
    }

    /** 면 종류 kind의 테두리 색 (내 테마는 영역마다 따로 고른다). */
    private int borderColor(int kind) {
        switch (kind) {
            case FACE_FN: return theme.functionBorder;
            case FACE_ACCENT: return theme.accentBorder;
            case FACE_NUMBER: return theme.numberBorder;
            default: return theme.border;
        }
    }

    /** 면 종류 kind 위의 글자·아이콘 색 (내 테마는 영역마다 따로 고른다). */
    private int labelColor(int kind) {
        switch (kind) {
            case FACE_FN: return theme.functionText;
            case FACE_ACCENT: return theme.accentText;
            case FACE_NUMBER: return theme.numberText;
            case FACE_DISPLAY: return theme.onDisplay;
            default: return theme.text;
        }
    }

    private void drawKey(Canvas c, Key k) {
        RectF r = tmp;
        r.set(k.rect.left + gapX / 2, k.rect.top + gapY / 2, k.rect.right - gapX / 2, k.rect.bottom - gapY / 2);
        boolean pressed = isPressed(k);
        int kind = faceKind(k);
        int bg = faceColor(k);
        int fg = labelColor(kind);
        keyBorder = borderColor(kind);
        // Nothing: Shift 고정은 제목색 면에 뒤집힌 글자색. '색 정렬'이면 면이 글자 키 색 그대로이므로 글자색도 그대로 둔다.
        boolean displayFace = kind == FACE_DISPLAY;
        float cx = r.centerX(), cy = r.centerY();
        float hintDy = 0f;   // 눌린 키캡: 힌트는 누르기 전 자리에서 이만큼만 내린다
        if (theme.neu) {
            boolean accent = bg == theme.accent;
            if (pressed) {
                // 눌린 키는 안으로 들어가 테두리 안쪽에 그림자가 진다. 글자도 함께 살짝 내려간다.
                Neu.drawInset(c, r, radius, neuOffset(), neuBlur(),
                        accent ? Neu.blend(theme.accent, theme.text, 0.12f) : theme.keyPressed, Neu.pressedLight(theme, bg),
                        Neu.pressedDark(theme, bg), fill);
                cy += dp(1);
            } else {
                Neu.drawFace(c, r, radius, bg, theme, fill);
                if (!notches.isEmpty()) drawNotchEdgeShades(c, notches.get(k), bg);
            }
        } else if (theme.nothing) {
            // Nothing: 그림자 없는 평평한 면. 누른 키는 밝아진다(보이는 테두리 색). 엔터(빨강)는 조금 밝은 빨강.
            if (pressed) {
                if (k.type == Key.ENTER) {
                    bg = Neu.blend(theme.accent, 0xFFFFFFFF, 0.18f);
                } else if (displayFace) {
                    bg = Neu.blend(theme.display, theme.background, 0.2f);
                } else {
                    bg = theme.keyPressed;
                }
            }
            fill.setColor(bg);
            c.drawRoundRect(r, radius, radius, fill);
        } else if (theme.metro) {
            // Windows Phone 키보드: 모서리 없는 네모 키, 그림자 없음. 누른 키는 강조색으로 빛나고 글자는 그 위의 색이 된다.
            if (pressed) {
                bg = theme.accent;
                fg = theme.onAccent;
            }
            fill.setColor(bg);
            c.drawRect(r, fill);
        } else if (theme.custom != null) {
            // 내 테마: 면(키 배경을 칠하지 않으면 투명), 테두리, 그림자. 배경 없는 키는 눌러도 보이게 면을 옅게 덮는다.
            // 강조색 키의 글자: 면이 없거나 밑줄 형태면 '키 색에 알맞게'가 강조색 글자다 (CustomTheme.accentText)
            Notch notch = notches.isEmpty() ? null : notches.get(k);
            if (keyShadow && !pressed && notch == null && theme.faceAlpha > 0) drawShadow(c, r);   // 파인 키는 onDraw가 파인 모양으로
            boolean keycap = theme.shape == KeyShape.KEYCAP;
            if (pressed && keycap) {
                // 키캡: 색을 바꾸지 않고 윗면이 가장자리 안으로 눌려 들어간다 (음각). 배경 없는 키캡만 눌린 자리를 옅게 칠한다.
                drawKeycapPressed(c, r, notch, theme.faceAlpha > 0 ? theme.face(bg)
                        : (theme.keyPressed & 0x00FFFFFF) | 0x66000000);
                drawBorder(c, r, notch, true);
                // 글자도 함께 내려앉는다 (윗면 가운데). 힌트도 함께 내리되, 모서리 쪽으로 비켜 놓는 셈은 누르기 전 자리로 해서
                // 좌우로 움직이지 않게 한다.
                hintDy = dp(0.5f) + keycapLift(r);
                cy += dp(0.5f);
            } else {
                // 밑줄 형태의 막대도 다른 형태의 면처럼 그 키의 면 색이다 (사용자가 영역마다 고른다)
                if (pressed) {
                    int pc = k.type == Key.ENTER ? Neu.blend(theme.accent, theme.text, 0.25f) : theme.keyPressed;
                    fill.setColor((pc & 0x00FFFFFF) | (Math.max(theme.faceAlpha, 0x66) << 24));
                } else {
                    fill.setColor(theme.face(bg));
                }
                int face = fill.getColor();
                if ((face >>> 24) > 0) {
                    if (keycap) fill.setColor(KeyShapePath.keycapRim(face));   // 키캡: 가장자리는 조금 짙게, 윗면은 면 색
                    if (theme.shape == KeyShape.ROUNDED || theme.shape == KeyShape.KEYCAP) {
                        c.drawRoundRect(r, radius, radius, fill);
                    } else {
                        shapePath.rewind();
                        addFace(shapePath, r.left, r.top, r.right, r.bottom, 0);
                        c.drawPath(shapePath, fill);
                    }
                    if (keycap) {
                        fill.setColor(face);
                        c.drawPath(keycapTop(r, notch), fill);
                    }
                }
                drawBorder(c, r, notch, false);
                if (keycap) cy -= keycapLift(r);
            }
        } else {
            if (pressed) bg = k.type == Key.ENTER ? Neu.blend(theme.accent, theme.text, 0.25f) : theme.keyPressed;
            if (keyShadow && !pressed && (notches.isEmpty() || !notches.containsKey(k))) drawShadow(c, r);   // 파인 키는 onDraw가 파인 모양으로
            fill.setColor(bg);
            c.drawRoundRect(r, radius, radius, fill);
        }

        // 아이콘 크기: 이 줄의 높이가 아니라 일반 줄 높이를 기준으로 해서 기능키 줄의 높이를 바꿔도 그대로이고,
        // 글자처럼 '키 글자 크기'를 따라 커지고 작아진다. 키 밖으로 넘치지 않게만 막는다.
        float baseH = rowUnitPx > 0 ? rowUnitPx - gapY : r.height();
        float iconSize = Math.min(baseH, r.width()) * 0.52f;
        float iconMax = Math.min(r.height(), r.width()) * 0.8f;
        icon.setColor(fg);
        switch (k.type) {
            case Key.SHIFT:
                Icons.draw(c, shiftState == 0 ? Icons.SHIFT : shiftState == 1 ? Icons.SHIFT_ON : Icons.SHIFT_LOCK,
                        cx, cy, iconSize(iconSize, 24, iconMax), icon);
                return;
            case Key.DELETE:
                Icons.draw(c, Icons.DELETE, cx, cy, iconSize(iconSize, 24, iconMax), icon);
                return;
            case Key.ENTER:
                Icons.draw(c, enterIcon, cx, cy, iconSize(iconSize, 24, iconMax), icon);
                return;
            case Key.LANGUAGE:
                if (languageKeyMark && layout.kind == KeyboardLayout.JAPANESE) {   // 조합 중인 일본어 12키: ゛゜小 키
                    text.setColor(fg);
                    text.setTypeface(charFace());
                    text.setTextSize(Math.min(spHint * 1.4f, r.width() * 0.26f));
                    drawCentered(c, "゛゜小", cx, cy);
                    return;
                }
                Icons.draw(c, Icons.GLOBE, cx, cy, iconSize(iconSize, 22, iconMax), icon);
                return;
            case Key.EMOJI:
            case Key.EMOJI_KEY:
                Icons.draw(c, Icons.EMOJI, cx, cy, iconSize(iconSize, 22, iconMax), icon);
                return;
            case Key.CLIPBOARD:
                Icons.draw(c, Icons.CLIPBOARD, cx, cy, iconSize(iconSize, 22, iconMax), icon);
                return;
            case Key.VOICE:
                Icons.draw(c, Icons.MIC, cx, cy, iconSize(iconSize, 22, iconMax), icon);
                return;
            case Key.HANJA:
                Icons.draw(c, Icons.HANJA, cx, cy, iconSize(iconSize, 22, iconMax), icon);
                return;
            case Key.CURSOR_PAD:
                Icons.draw(c, Icons.MENU_MOVE, cx, cy, iconSize(iconSize, 22, iconMax), icon);
                return;
            case Key.SPACE:
                // 글자·기호 자판의 스페이스바는 비워 두고(설정하면 글자 자판에 언어 이름), 숫자 자판에서만 ␣로 띄어쓰기 키임을 알린다.
                // 일본어 12키 자판의 스페이스바도 한 칸짜리 키라 숫자 패드처럼 ␣를 그린다.
                if (layout.kind != KeyboardLayout.NUMBER && !layout.flickSpace()) {
                    if (spaceLabel != null && layout.isLetters() && r.width() > dp(48)) {
                        text.setColor(theme.hint);
                        text.setTypeface(monoFace());
                        text.setTextSize(spHint * 1.15f);
                        if (theme.nothing) {
                            // Nothing: 스페이스바의 언어 이름은 계기판 라벨 (Space Mono 대문자, 넓은 자간)
                            text.setLetterSpacing(com.alternative_studios.newswipe.ui.Nothing.LABEL_TRACKING);
                            drawCentered(c, spaceLabelUpper, cx, cy);
                            text.setLetterSpacing(0f);
                        } else {
                            drawCentered(c, spaceLabel, cx, cy);
                        }
                    }
                    return;
                }
                // ␣는 글꼴 글자가 아니라 직접 그린다: 일본어 자판은 글자 로케일이 일본어라 같은 ␣도 일본어 글꼴의
                // (더 넓고 얇은) 모양으로 나온다. 숫자 패드와 일본어 12키가 완전히 같은 모양이 되게 한다.
                drawSpaceSymbol(c, cx, cy, fg);
                return;
            default:
                break;
        }
        String label = displayLabel(k);
        // 일본어 12키의 ↶ 키는 돌릴 앞 글자가 있을 때만 쓸 수 있어 그 밖에는 흐리게 보인다.
        boolean dim = !toggleBackEnabled && layout.kind == KeyboardLayout.JAPANESE && k.flick
                && com.alternative_studios.newswipe.cjk.CjkComposer.TOGGLE_BACK.equals(k.label);
        text.setColor(dim ? theme.hint : fg);
        // 기능 키(?123, ABC, 가 등)의 글자는 글자 수와 상관없이 같은 크기로 그린다.
        boolean longLabel = !label.isEmpty() && k.type != Key.CHAR;
        // Metro에는 굵은 글자가 없다. Nothing은 기능키 이름(?123·ABC)을 Space Mono로, 글자는 Space Grotesk로 쓴다.
        text.setTypeface(theme.nothing ? (longLabel ? monoFace() : charFace())
                : (longLabel && !theme.metro) || theme.bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        text.setTextSize(longLabel ? spLabel : layout.kind == KeyboardLayout.NUMBER ? spNumber : spChar);
        drawCentered(c, label, cx, cy);

        if (k.flick) {
            drawFlickHints(c, k, r, cx, cy);
            return;
        }
        int hl = com.alternative_studios.newswipe.Prefs.hintLayoutOf(layout.kind);
        if (swipeHints[hl] && k.type == Key.CHAR && layout.kind != KeyboardLayout.NUMBER) {
            text.setColor(swipeHintKeyColor ? fg : theme.hint);
            text.setTypeface(monoFace());
            text.setTextSize(swipeHintLarge ? Math.min(spHint * 1.35f, r.width() * 0.3f) : spHint);
            drawSwipeHint(c, k.swipeUp, 1, r, cx, cy - hintDy, hintDy);
            drawSwipeHint(c, k.swipeRight, 3, r, cx, cy - hintDy, hintDy);
            drawSwipeHint(c, k.swipeDown, 5, r, cx, cy - hintDy, hintDy);
            drawSwipeHint(c, k.swipeLeft, 7, r, cx, cy - hintDy, hintDy);
        }
        String hint = shiftState != 0 && upperCaseLayout() ? k.hintUpper() : k.hint();
        if (hint != null && layout.kind != KeyboardLayout.NUMBER && !isRepeatChar(k)
                && !(!showHints[hl] && isLetterKey(k))
                && !(numberHintHidden && KeyboardLayout.isDigit(k.label))) {
            boolean letter = isLetterKey(k);
            text.setColor(letter && hintKeyColor ? fg : theme.hint);
            text.setTypeface(monoFace());
            text.setTextSize(letter && hintLarge ? Math.min(spHint * 1.35f, r.width() * 0.3f) : spHint);
            text.getFontMetrics(fm);
            drawHintAt(c, hint, letter ? hintPosition[hl] : 2, r, cx, cy - hintDy, hintDy);
        }
        String jamo = dubeolsikHint(k);
        if (jamo != null) {
            text.setColor(dubeolsikKeyColor ? fg : theme.hint);
            text.setTypeface(monoFace());
            text.setTextSize(dubeolsikLarge ? Math.min(spHint * 1.35f, r.width() * 0.3f) : spHint);
            int pos = dubeolsikHintPosition;
            if (showHints[hl] && pos == hintPosition[hl]) pos = (pos + 4) % 8;   // 길게 누르기 힌트와 겹치지 않게
            drawHintAt(c, jamo, pos, r, cx, cy - hintDy, hintDy);
        }
    }

    /**
     * 키 안의 여덟 자리(Prefs.HINT_POS_*) 가운데 한 곳에 작은 글자를 그린다. 글자 크기·색은 미리 정해 둔다.
     * dy: 자리를 다 정한 뒤 위아래로만 더 옮길 만큼 (눌린 키캡의 글자와 함께 내려앉는다).
     */
    private void drawHintAt(Canvas c, String s, int pos, RectF r, float cx, float cy, float dy) {
        text.getFontMetrics(fm);
        // 열은 왼쪽(0·6·7)·가운데(1·5)·오른쪽(2·3·4), 줄은 위(0·1·2)·가운데(3·7)·아래(4·5·6).
        float x = pos == 0 || pos == 6 || pos == 7 ? r.left + dp(7) : pos == 1 || pos == 5 ? cx : r.right - dp(7);
        float shift = cy - r.centerY();   // 글자를 위아래로 옮겨 그린 키(맨 아래 줄 등)는 힌트도 같이 옮긴다
        float y = pos <= 2 ? r.top + shift - fm.ascent + dp(2)
                : pos >= 4 && pos <= 6 ? r.bottom + shift - fm.descent - dp(2)
                : cy - (fm.ascent + fm.descent) / 2f;
        if (radius > 0 || theme.shape != KeyShape.ROUNDED) {
            // 곡률이 크거나 모서리가 깎인 형태면 모서리 쪽 힌트가 면 밖으로 나간다: 다 들어올 때까지 키 가운데 쪽으로 옮긴다.
            float half = text.measureText(s) / 2f;
            float tx = cx - x, ty = cy - (fm.ascent + fm.descent) / 2f - y;
            float f = KeyShape.hintShift(theme.shape, r.width(), r.height(),
                    theme.shape == KeyShape.UNDERLINE ? lineWidth() : radius, lineLength(),   // 밑줄은 곡률 대신 막대 두께
                    x - half - r.left, y + fm.ascent * 0.8f - r.top, x + half - r.left, y + fm.descent * 0.5f - r.top,
                    tx, ty, dp(2.5f + theme.borderDp), 0.6f);   // 테두리 두께만큼 더 띄워 선에 닿지 않게
            x += tx * f;
            y += ty * f;
        }
        c.drawText(s, x, y + dy, text);
    }

    /** 밀기 힌트 하나: 그 방향에 밀어서 입력할 글자가 있으면 네 변 가운데 자리(pos)에 그린다. 여러 글자면 첫 글자만 보인다. */
    private void drawSwipeHint(Canvas c, String s, int pos, RectF r, float cx, float cy, float dy) {
        if (s == null || s.isEmpty()) return;
        if (s.length() > 1 && s.codePointCount(0, s.length()) > 1) s = s.substring(0, s.offsetByCodePoints(0, 1));
        drawHintAt(c, s, pos, r, cx, cy, dy);
    }

    /** 영어 자판의 a~z 키에 그릴 두벌식 자모 (Shift를 누르면 쌍자음·ㅒㅖ). 그리지 않으면 null. */
    private String dubeolsikHint(Key k) {
        if (dubeolsikHintPosition < 0 || layout.kind != KeyboardLayout.ENGLISH || k.type != Key.CHAR
                || k.label == null || k.label.length() != 1) return null;
        return com.alternative_studios.newswipe.hangul.Dubeolsik.jamoText(k.label.charAt(0), shiftState != 0);
    }

    // ---------------------------------------------------------------- 뉴모피즘

    /** 그림자가 키에서 비켜나는 거리. 키 사이 간격이 좁으면 그만큼 얕게 한다. */
    private float neuOffset() {
        return Math.max(dp(1), Math.min(dp(2.5f), Math.min(gapX, gapY) * 0.45f));
    }

    private float neuBlur() {
        return neuOffset() * 1.3f;
    }

    /** 솟아오른 키의 그림자 (키 면은 drawKey가 그 위에 그린다). 그림자는 Neu가 크기마다 한 번만 구워 둔 비트맵이다. */
    private void drawNeuRaised(Canvas c, Key k) {
        if (k.joystick) {
            float r = joystickRadius(k), cx = k.rect.centerX(), cy = k.rect.centerY();
            int fc = theme.functionKey;
            Neu.drawRaised(c, cx - r, cy - r, cx + r, cy + r, r, neuOffset(), Neu.shadowBlur(theme, fc, neuBlur()),
                    Neu.raisedLight(theme, fc, r * 2, r * 2), Neu.darkShadow(theme, fc));
            return;
        }
        int face = faceColor(k);
        if (!notches.isEmpty()) {
            Notch n = notches.get(k);
            if (n != null) {
                drawNotchedRaised(c, n, face);
                return;
            }
        }
        Neu.drawRaised(c, k.rect.left + gapX / 2, k.rect.top + gapY / 2, k.rect.right - gapX / 2,
                k.rect.bottom - gapY / 2, radius, neuOffset(), Neu.shadowBlur(theme, face, neuBlur()),
                Neu.raisedLight(theme, face, k.rect.width() - gapX, k.rect.height() - gapY), Neu.darkShadow(theme, face));
    }

    /**
     * Neumorphism: 조이스틱에 파인 키의 그림자. 네모 그림자를 그대로 쓰면 오려 낸 자리에 없는 모서리·변의 그림자가 조이스틱 둘레에
     * 남으므로, (네모 - 원) 모양의 그림자를 키마다 한 번 구워 둔다. 색·흐림 값(neuSig)이 바뀌면 다시 굽는다.
     */
    private void drawNotchedRaised(Canvas c, Notch n, int face) {
        RectF f = n.face;
        int w = Math.round(f.width()), h = Math.round(f.height());
        if (w <= 0 || h <= 0) return;
        float offset = neuOffset(), blur = Neu.shadowBlur(theme, face, neuBlur());
        int light = Neu.raisedLight(theme, face, f.width(), f.height()), dark = Neu.darkShadow(theme, face);
        int sig = ((Math.round(offset * 16) * 31 + Math.round(blur * 16)) * 31 + light) * 31 + dark;
        if (n.neuShadow == null || n.neuSig != sig) {
            n.neuShadow = Neu.bakeShadow(notchShape(n, -f.left, -f.top, 0f), w, h, offset, blur, light, dark);
            n.neuSig = sig;
        }
        Neu.drawShadowBitmap(c, n.neuShadow, f.left, f.top, f.right, f.bottom, offset, blur);
    }

    /** 12키 플릭 키: 밀면 들어갈 글자를 키의 네 가장자리에 작게 그린다 (왼쪽·위·오른쪽·아래). */
    private void drawFlickHints(Canvas c, Key k, RectF r, float cx, float cy) {
        text.setColor(theme.hint);
        text.setTypeface(monoFace());
        text.setTextSize(spHint);
        float inset = Math.min(r.width(), r.height()) * 0.17f;
        if (k.swipeLeft != null) drawCentered(c, k.swipeLeft, r.left + inset, cy);
        if (k.swipeRight != null) drawCentered(c, k.swipeRight, r.right - inset, cy);
        if (k.swipeUp != null) drawCentered(c, k.swipeUp, cx, r.top + inset);
        if (k.swipeDown != null) drawCentered(c, k.swipeDown, cx, r.bottom - inset);
    }

    /** 스페이스바 기호 ␣ (밑이 트인 네모의 아랫변): 글꼴과 무관하게 숫자 패드와 일본어 12키가 같은 모양이다. */
    private void drawSpaceSymbol(Canvas c, float cx, float cy, int color) {
        float w = spChar * 0.82f, h = spChar * 0.26f;
        icon.setColor(color);
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeWidth(spChar * 0.085f);
        icon.setStrokeCap(Paint.Cap.SQUARE);
        icon.setStrokeJoin(Paint.Join.MITER);
        float top = cy + spChar * 0.02f;
        symbolPath.reset();
        symbolPath.moveTo(cx - w / 2, top);
        symbolPath.lineTo(cx - w / 2, top + h);
        symbolPath.lineTo(cx + w / 2, top + h);
        symbolPath.lineTo(cx + w / 2, top);
        c.drawPath(symbolPath, icon);
    }

    private final Path symbolPath = new Path();

    private void drawCentered(Canvas c, String s, float cx, float cy) {
        text.getFontMetrics(fm);
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, text);
    }

    /**
     * Metro: 누른 키가 위로 솟아오른 듯한 강조색 네모. 키 면과 같은 폭으로 키 윗변에 붙어 누른 키(강조색)와 한 덩어리로 보인다.
     */
    private void drawMetroPreview(Canvas c, Key k, String label) {
        float faceW = k.rect.width() - gapX, faceH = k.rect.height() - gapY;
        float w = Math.max(faceW, dp(44));
        float h = faceH * 1.15f;
        float left = Math.max(0, Math.min(getWidth() - w, k.rect.centerX() - w / 2));
        float bottom = k.rect.top + gapY / 2;
        float top = Math.max(-overflowTop, bottom - h);
        tmp.set(left, top, left + w, bottom + (w == faceW ? gapY / 2 + 1 : 0));   // 같은 폭이면 키 사이 틈까지 메워 이어 붙인다
        fill.setColor(theme.accent);
        c.drawRect(tmp, fill);
        text.setColor(theme.onAccent);
        text.setTypeface(Typeface.DEFAULT);
        text.setTextSize(spPreview);
        drawCentered(c, label, tmp.centerX(), (top + bottom) / 2f);
    }

    private void drawPreview(Canvas c, Key k, String label) {
        if (theme.metro) {
            drawMetroPreview(c, k, label);
            return;
        }
        float w = Math.max(k.rect.width() * 1.05f, dp(46));
        float h = k.rect.height() * 1.15f;
        float left = Math.max(0, Math.min(getWidth() - w, k.rect.centerX() - w / 2));
        float top = Math.max(-overflowTop, k.rect.top + gapY / 2 - h - dp(4));
        tmp.set(left, top, left + w, top + h);
        drawBubble(c, tmp);
        text.setColor(theme.text);
        text.setTypeface(charFace());
        text.setTextSize(spPreview);
        drawCentered(c, label, tmp.centerX(), tmp.centerY());
    }

    /**
     * 누름 말풍선과 길게 누름 말풍선의 바탕 (둘이 똑같은 모양이 되게 같이 쓴다): 바깥쪽 1dp 윤곽선(구분선 색), 말풍선 면,
     * 내 테마면 키와 같은 형태와 테두리. Metro는 모서리 없는 네모에 굵은 윤곽선.
     */
    private void drawBubble(Canvas c, RectF r) {
        if (theme.metro) {
            float b = dp(2);
            fill.setColor(theme.divider);
            r.inset(-b, -b);
            c.drawRect(r, fill);
            r.inset(b, b);
            fill.setColor(theme.popup);
            c.drawRect(r, fill);
            return;
        }
        boolean border = theme.custom != null && theme.borderDp > 0;
        if (!border) {
            // 윤곽선: 면보다 1dp 크게 (내 테마의 테두리가 있으면 그 테두리가 윤곽선이다)
            float b = Math.max(1f, dp(1));
            fill.setColor(theme.divider);
            r.inset(-b, -b);
            previewFace(c, r, fill, -b);
            r.inset(b, b);
        }
        fill.setColor(theme.popup);
        previewFace(c, r, fill, 0);
        if (border) {
            // 내 테마의 키 테두리 (키와 같은 두께·색, 면 안쪽에)
            float bw = Math.min(borderWidth(), Math.min(r.width(), r.height()) / 4f);
            Paint p = stroke();
            p.setStrokeWidth(bw);
            p.setColor(theme.border);
            float in = bw / 2f;
            r.inset(in, in);
            previewFace(c, r, p, in);
            r.inset(-in, -in);
        }
    }

    /**
     * 말풍선의 면: 내 테마는 키 형태 (키캡은 윗면 없이, 밑줄은 막대 대신 둥근 사각형), 다른 모드는 둥근 사각형.
     * shrink는 면 안쪽으로 줄인 만큼.
     */
    private void previewFace(Canvas c, RectF r, Paint p, float shrink) {
        if (theme.shape == KeyShape.ROUNDED || theme.shape == KeyShape.KEYCAP || theme.shape == KeyShape.UNDERLINE) {
            float rr = Math.max(0, Math.min(radius, Math.min(r.width(), r.height()) / 2f + shrink) - shrink);
            c.drawRoundRect(r, rr, rr, p);
        } else {
            shapePath.rewind();
            addFace(shapePath, r.left, r.top, r.right, r.bottom, shrink);
            c.drawPath(shapePath, p);
        }
    }

    private void drawPopup(Canvas c) {
        int rows = (popupItems.length + popupCols - 1) / popupCols;
        tmp.set(popupLeft, popupTop, popupLeft + popupCols * popupCellW, popupTop + rows * popupCellH);
        drawBubble(c, tmp);
        text.setTypeface(charFace());
        text.setTextSize(spChar * popupTextScale);
        for (int i = 0; i < popupItems.length; i++) {
            float l = popupLeft + (i % popupCols) * popupCellW;
            float t = popupTop + (i / popupCols) * popupCellH;
            tmp.set(l + dp(2), t + dp(2), l + popupCellW - dp(2), t + popupCellH - dp(2));
            if (i == popupSelected) {
                fill.setColor(theme.popupSelected);
                if (theme.metro) c.drawRect(tmp, fill);
                else previewFace(c, tmp, fill, 0);
                text.setColor(theme.onPopupSelected());
            } else {
                text.setColor(theme.text);
            }
            drawCentered(c, popupItems[i], tmp.centerX(), tmp.centerY());
        }
    }

    // ---------------------------------------------------------------- 터치

    /** 지금 처리하는 터치 이벤트의 시각 (ms). */
    private long eventTime;

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        long before = visualState();
        eventTime = e.getEventTime();
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (action == MotionEvent.ACTION_DOWN) cancelAll();
                // 두 손가락 밀기를 쓰면, 한 손가락만 누르고 있을 때 들어온 두 번째 손가락은 바로 앞 키를 입력하지 않고 지켜본다.
                if (action == MotionEvent.ACTION_POINTER_DOWN && deferred == null && pointers.size() == 1
                        && kbSwipes != null && kbSwipes.uses(KeyboardSwipes.TWO) && releasable(pointers.get(0))) {
                    Pointer first = pointers.get(0);
                    cancelLongPress(first);
                    down(e.getPointerId(idx), e.getX(idx), e.getY(idx));
                    Pointer next = find(e.getPointerId(idx));
                    if (next != null) {
                        deferred = first;
                        second = next;
                        deferredStartX = first.lastX;
                        deferredStartY = first.lastY;
                    } else {
                        release(first);   // 두 번째 손가락이 빈 자리에 닿았으면 평소처럼
                        pointers.remove(first);
                    }
                    break;
                }
                deferred = second = null;
                // 빠르게 칠 때 앞 손가락을 떼기 전에 다음 키를 누르면, 앞 키를 먼저 입력한다.
                for (int i = pointers.size() - 1; i >= 0; i--) {
                    Pointer p = pointers.get(i);
                    if (p.key.type == Key.SHIFT) {
                        p.chord = true;
                    } else if (releasable(p)) {
                        release(p);
                        pointers.remove(i);
                    }
                }
                down(e.getPointerId(idx), e.getX(idx), e.getY(idx));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    Pointer p = find(e.getPointerId(i));
                    if (p != null) move(p, e.getX(i), e.getY(i));
                }
                if (deferred != null) checkTwoFingerSwipe();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                Pointer p = find(e.getPointerId(idx));
                if (p != null) {
                    move(p, e.getX(idx), e.getY(idx));
                    if (deferred != null && p != deferred && pointers.contains(deferred)) {
                        // 두 번째 손가락을 먼저 떼면, 미뤄 둔 앞 키를 먼저 입력해 순서를 지킨다.
                        release(deferred);
                        pointers.remove(deferred);
                    }
                    if (p == deferred || p == second) deferred = second = null;
                    if (glidesOnLift(p)) beginGlide(p);
                    release(p);
                    pointers.remove(p);
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                cancelAll();
                break;
            default:
                break;
        }
        // 손가락이 움직일 때마다 전체를 다시 그리지 않고, 보이는 것이 바뀐 경우에만 다시 그린다.
        if (visualState() != before) invalidate();
        return true;
    }

    /**
     * 화면에 보이는 터치 상태를 하나의 값으로 요약한다: 눌린 키와 그 모드(미리보기 글자, 쌍자음 표시),
     * 팝업 열림과 선택 칸. 이 값이 그대로면 다시 그릴 필요가 없다.
     */
    private long visualState() {
        long h = popupItems == null ? 0 : 1 + System.identityHashCode(popupItems);
        h = h * 31 + popupSelected;
        h = h * 31 + pointers.size();
        for (int i = 0; i < pointers.size(); i++) {
            Pointer p = pointers.get(i);
            h = h * 31 + System.identityHashCode(p.key);
            h = h * 31 + p.mode;
            h = h * 31 + (p.mode == SWIPED ? p.swipeDir : 0);
        }
        return h;
    }

    private Pointer find(int id) {
        for (int i = 0; i < pointers.size(); i++) {
            if (pointers.get(i).id == id) return pointers.get(i);
        }
        return null;
    }

    private void down(int id, float x, float y) {
        Key k = keyAt(x, y);
        boolean gap = k != null && k.type == Key.SPACER && k.dragCursor && gapSwipes != null && gapSwipes.any();
        if (k == null || (!gap && (k.type == Key.SPACER || k.type == Key.GAP))) return;
        Pointer p = new Pointer();
        p.id = id;
        p.key = k;
        p.downX = x;
        p.downY = y;
        p.cursorAnchorX = x;
        p.cursorAnchorY = y;
        p.lastX = x;
        p.lastY = y;
        p.mode = NORMAL;
        setSwipeJudgement(p, x);
        if (glideAllowed() && k.type == Key.CHAR) {
            startTrail(p, x, y);
            if (glideKeys == null && ensureGlideKeys() && listener != null) listener.onGlideKeys(glideKeys);
        }
        pointers.add(p);
        // 가운데 공간은 눌러도 아무 키도 입력되지 않고 소리·진동도 없다. 정해 둔 기능만 실행한다.
        if (!gap && listener != null) {
            listener.onKeyPress(k);
            if (k.type == Key.SHIFT) {
                listener.onKeyTap(k);
                p.mode = CONSUMED;
            }
        }
        handler.removeCallbacks(longPressRunnable);
        // 길게 누를 수 있는 기능키인지 정한다 (시간은 모든 기능키가 같다).
        // 기능키는 정한 기능이 있는 키만 길게 누를 수 있다.
        String action = customLongPress(k);
        boolean del = SwipeAction.holdRepeat(action);
        boolean select = SwipeAction.SPACE_SELECT.equals(action);
        boolean lang = action != null && !del && !select;
        boolean chars = k.type == Key.CHAR && (k.popup != null || isRepeatChar(k));
        boolean cursorKey = k.type == Key.CURSOR_LEFT || k.type == Key.CURSOR_RIGHT;
        if (del || lang || chars || select || cursorKey) {
            longPressTarget = p;
            // 기능키는 모두 '기능키 길게 누르기 시간'을, 문자 키는 '문자 길게 누르기 시간'을 따른다.
            long delay = del || lang || select || cursorKey ? fnPressMs : longPressMs;
            handler.postDelayed(longPressRunnable, delay);
        }
    }

    /** 두 번째 손가락이 닿을 때 앞 키를 바로 입력해도 되는 상태 (아직 입력하지 않은 키). */
    private static boolean releasable(Pointer p) {
        return p.key.type != Key.SHIFT
                && (p.mode == NORMAL || p.mode == SWIPED || p.mode == FN_SWIPE
                || p.mode == PICK_SWIPE);
    }

    /** 두 손가락이 같은 방향으로 충분히 움직였으면 그 방향의 기능을 실행하고, 두 손가락의 입력은 모두 취소한다. */
    private void checkTwoFingerSwipe() {
        if (second == null || !pointers.contains(deferred) || !pointers.contains(second)) return;
        float d1x = deferred.lastX - deferredStartX, d1y = deferred.lastY - deferredStartY;
        float d2x = second.lastX - second.downX, d2y = second.lastY - second.downY;
        int dir = strictDirection(d1x, d1y);
        if (dir < 0 || dir != strictDirection(d2x, d2y)) return;
        float need = fnSwipeThreshold * 1.5f;
        if (swipeDistance(dir, d1x, d1y) < need || swipeDistance(dir, d2x, d2y) < need) return;
        String action = kbSwipes.action(KeyboardSwipes.TWO, dir);
        if (SwipeAction.NONE.equals(action)) return;
        for (Pointer p : new Pointer[]{deferred, second}) {
            cancelLongPress(p);
            if (p.mode == REPEAT) handler.removeCallbacks(repeatRunnable);
            if (p.mode == CHAR_REPEAT) stopCharRepeat();
            if (p == swipeHoldPointer) cancelSwipeHold();
            if (p == popupPointer) closePopup();
            p.mode = CONSUMED;
        }
        deferred = second = null;
        if (listener != null) {
            listener.onGesture();
            listener.onKeyFunction(null, action);
        }
    }

    /** 한 축으로 뚜렷하게 민 방향. 대각선이면 -1. */
    private static int strictDirection(float dx, float dy) {
        if (Math.abs(dx) > Math.abs(dy) * 1.5f) return dx < 0 ? Key.SWIPE_LEFT : Key.SWIPE_RIGHT;
        if (Math.abs(dy) > Math.abs(dx) * 1.5f) return dy < 0 ? Key.SWIPE_UP : Key.SWIPE_DOWN;
        return -1;
    }

    private void move(Pointer p, float x, float y) {
        if (p.key.joystick) {
            // 조이스틱의 점이 손가락을 따라간다. 점이 끝까지 간 뒤에는 움직이지 않으므로, 점이 실제로 옮겨 갈 때만 다시 그린다
            // (커서를 미는 동안 터치 이벤트마다 자판 전체를 다시 그리지 않게).
            float r = joystickRadius(p.key);
            joyDot(p.lastX - p.downX, p.lastY - p.downY, r);
            float ox = dotDx, oy = dotDy;
            joyDot(x - p.downX, y - p.downY, r);
            if (Math.abs(dotDx - ox) >= 0.5f || Math.abs(dotDy - oy) >= 0.5f) invalidate();
        }
        p.lastX = x;
        p.lastY = y;
        float dx = x - p.downX, dy = y - p.downY;
        p.maxMove = Math.max(p.maxMove, (float) Math.hypot(dx, dy));
        if (p.trailX != null) {
            p.addTrail(x, y, eventTime);
            if (p.mode == GLIDE) {
                if (glideTrail) invalidateTrail();
                return;
            }
            if (startsGlide(p, x, y, false)) {
                beginGlide(p);
                return;
            }
        }
        switch (p.mode) {
            case SWIPE_REPEAT:
                // ㅣ계 이중모음 연속 입력 중에 손가락을 다시 움직이면 연속 입력을 끝낸다 (손을 떼도 더 입력하지 않는다).
                if (Math.hypot(x - p.holdX, y - p.holdY) > swipeThreshold * SWIPE_HOLD_SLOP) {
                    if (p == swipeHoldPointer) cancelSwipeHold();
                    p.mode = CONSUMED;
                    invalidate();
                }
                break;
            case NORMAL:
            case SWIPED:
                if (p.key.type == Key.SPACER) {
                    // 분리 키보드 가운데 빈 공간: 충분히 밀면 그 방향에 정한 기능 (스페이스바와 같은 거리).
                    // '커서 자유 이동'이면 커서를 옮기고, 다른 기능이면 손을 뗄 때 실행한다.
                    if (Math.hypot(dx, dy) > fnSwipeThreshold) cancelLongPress(p);
                    if (deferred == null && gapSwipes != null) {
                        boolean horizontal = Math.abs(dx) > Math.abs(dy);
                        int dir = horizontal ? (dx > 0 ? Key.SWIPE_RIGHT : Key.SWIPE_LEFT)
                                : (dy > 0 ? Key.SWIPE_DOWN : Key.SWIPE_UP);
                        String action = gapSwipes.action(dir);
                        if (swipeDistance(dir, dx, dy) > fnSwipeThreshold * (horizontal ? 1f : 1.5f)
                                && !SwipeAction.NONE.equals(action)) {
                            if (SwipeAction.CURSOR_MOVE.equals(action)) {
                                p.mode = CURSOR;
                                p.gap = true;
                                p.cursorAnchorX = x;
                                p.cursorAnchorY = y;
                            } else {
                                p.mode = FN_SWIPE;
                                p.fnAction = action;
                                p.swipeDir = dir;
                            }
                        }
                    }
                    break;
                }
                if (p.key.type == Key.FUNCTION) {
                    moveFnKey(p, dx, dy);
                    break;
                }
                int fnSlot = fnSwipes == null ? -1 : FunctionSwipes.slotOf(p.key.type);
                if (fnSlot >= 0) {
                    moveFunctionKey(p, fnSlot, dx, dy, x, y);
                    break;
                }
                if (p.key.type == Key.CHAR) {
                    if (Math.hypot(dx, dy) > p.swipeThr) cancelLongPress(p);
                    // 움직인 방향이 문턱을 넘고 그 방향에 배치된 글자가 있으면 스와이프. 좌우로 밀 때 손가락이 아래로 처지는 것을
                    // 감안해 좌우는 후하게, 아래는 엄격하게 판정한다 (SwipeDirection). 미는 거리와 비율은 이 손가락의 값이다
                    // (실험실 밀기 보정을 켰으면 배운 만큼 조금 바뀐다: setSwipeJudgement).
                    int dir = SwipeDirection.of(dx, dy, p.downR, p.upR);
                    // 그 방향에 밀어서 입력할 글자가 있으면 커서 이동·키보드 밀기보다 글자 입력이 먼저다
                    // ('기능키 미는 거리'가 더 짧아도 글자를 밀다가 커서가 움직이지 않게).
                    boolean letterThere = p.key.swipeText(dir) != null;
                    if (swipeDistance(dir, dx, dy) > p.swipeThr && letterThere) {
                        p.mode = SWIPED;
                        p.swipeDir = dir;
                    } else if (p.mode == SWIPED && swipeDistance(p.swipeDir, dx, dy) > p.swipeThr * 0.5f) {
                        // 한번 스와이프로 들어가면 문턱의 절반까지 되돌려도 유지한다.
                    } else if (pickSwipe == PICK_LETTER && p.mode == NORMAL && deferred == null && !letterThere && dir == Key.SWIPE_UP
                            && swipeDistance(dir, dx, dy) > fnSwipeThreshold && listener != null
                            && listener.suggestionsShown()) {
                        // 추천 단어가 떠 있으면 위로 밀기는 추천 단어 입력이 먼저다 (커서 이동·키보드 밀기보다).
                        // 밀기 시작한 자리가 자판의 왼쪽·가운데·오른쪽 3분의 1 중 어디인지로 고른다.
                        p.mode = PICK_SWIPE;
                        p.swipeDir = dir;
                        p.pickSlot = Math.max(0, Math.min(2, (int) (p.downX * 3 / Math.max(1, getWidth()))));
                        cancelLongPress(p);
                    } else if (kbSwipes != null && p.mode == NORMAL && deferred == null && !letterThere && p.trailX == null
                            && SwipeAction.FREE_CURSOR.equals(kbSwipes.action(KeyboardSwipes.ONE, dir))
                            && swipeDistance(dir, dx, dy)
                            > fnSwipeThreshold * (dir == Key.SWIPE_UP || dir == Key.SWIPE_DOWN ? 1.5f : 1f)) {
                        // 한 손가락 키보드 밀기의 '커서 자유 이동': 문자 키 커서 이동과 똑같이 움직인다.
                        // 그어 쓰기를 켰으면(자취를 모으는 손가락) 쓰지 않는다: 긋기와 구분할 수 없다.
                        p.mode = CURSOR;
                        p.freeCursor = true;
                        p.freeH = kbSwipes.freeCursor(true);
                        p.freeV = kbSwipes.freeCursor(false);
                        p.cursorAnchorX = x;
                        p.cursorAnchorY = y;
                        cancelLongPress(p);
                    } else if (kbSwipes != null && p.mode == NORMAL && deferred == null && !letterThere
                            && swipeDistance(dir, dx, dy) > fnSwipeThreshold
                            && !SwipeAction.NONE.equals(kbSwipes.action(KeyboardSwipes.ONE, dir))
                            && !SwipeAction.FREE_CURSOR.equals(kbSwipes.action(KeyboardSwipes.ONE, dir))) {
                        // 한 손가락 키보드 밀기: 손을 떼면 그 방향의 기능을 실행한다 (되돌리면 취소).
                        p.mode = FN_SWIPE;
                        p.fnAction = kbSwipes.action(KeyboardSwipes.ONE, dir);
                        p.swipeDir = dir;
                        cancelLongPress(p);
                    } else {
                        p.mode = NORMAL;
                    }
                    updateSwipeHold(p, x, y);
                }
                break;
            case CURSOR: {
                if (usesStick(p)) {
                    // 조이스틱 방식: 거리만큼 옮기지 않고, 반복이 손가락 자리(lastX·lastY)를 보고 계속 옮긴다.
                    startStick(p);
                    break;
                }
                // 기능키는 그 키에 '커서 자유 이동'을 정한 축만 움직인다.
                // 분리 키보드 가운데 빈 공간도 '커서 자유 이동'을 정한 축만 움직이고 속도는 따로 정한다.
                boolean curH = p.gap ? gapSwipes != null && gapSwipes.cursorH() : p.freeCursor ? p.freeH
                        : fnSwipes != null && fnSwipes.cursorH(p.cursorSlot);
                boolean curV = p.gap ? gapSwipes != null && gapSwipes.cursorV() : p.freeCursor ? p.freeV
                        : fnSwipes != null && fnSwipes.cursorV(p.cursorSlot);
                // 커서 이동 속도: 한 칸(한 줄) 움직이는 데 필요한 손가락 거리를 속도만큼 줄이거나 늘린다.
                boolean own = ownKeySpeed(p);
                float stepX = cursorStep / (p.gap ? gapSpeed : own ? keySpeedH : cursorSpeedH);
                float stepY = cursorStepY / (p.gap ? gapSpeed : own ? keySpeedV : cursorSpeedV);
                float d = x - p.cursorAnchorX;
                float dv = y - p.cursorAnchorY;
                if (!p.cursorStarted && listener != null
                        && ((curH && Math.abs(d) >= stepX) || (curV && Math.abs(dv) >= stepY))) {
                    p.cursorStarted = true;
                    listener.onCursorStart();
                }
                while (curH && Math.abs(d) >= stepX) {
                    int dir = d > 0 ? 1 : -1;
                    if (listener != null) listener.onCursorMove(dir);
                    p.cursorAnchorX += dir * stepX;
                    d = x - p.cursorAnchorX;
                }
                while (curV && Math.abs(dv) >= stepY) {
                    int dir = dv > 0 ? 1 : -1;
                    if (listener != null) listener.onCursorMoveVertical(dir);
                    p.cursorAnchorY += dir * stepY;
                    dv = y - p.cursorAnchorY;
                }
                break;
            }
            case SELECT: {
                if (usesStick(p)) {
                    // 커서 이동 키의 조이스틱 방식: 선택 영역의 끝도 민 쪽으로 계속 옮긴다 (선택을 시작한 자리가 가운데).
                    startStick(p);
                    break;
                }
                // 스페이스바 커서 이동과 같은 속도로(커서 이동 키는 그 키의 속도로), 좌우는 글자 단위·위아래는 줄 단위로 선택 영역의 끝을 옮긴다.
                boolean own = ownKeySpeed(p);
                float stepX = cursorStep / (own ? keySpeedH : cursorSpeedH);
                float stepY = cursorStepY / (own ? keySpeedV : cursorSpeedV);
                float d = x - p.cursorAnchorX;
                while (Math.abs(d) >= stepX) {
                    int dir = d > 0 ? 1 : -1;
                    p.selectMoved = true;
                    if (listener != null) listener.onSelectMove(dir);
                    p.cursorAnchorX += dir * stepX;
                    d = x - p.cursorAnchorX;
                }
                float dv = y - p.cursorAnchorY;
                while (Math.abs(dv) >= stepY) {
                    int dir = dv > 0 ? 1 : -1;
                    p.selectMoved = true;
                    if (listener != null) listener.onSelectMoveVertical(dir);
                    p.cursorAnchorY += dir * stepY;
                    dv = y - p.cursorAnchorY;
                }
                break;
            }
            case LONG_SWIPE: {
                // 길게 누른 자리에서 가장 많이 민 방향이 문턱을 넘으면 그 방향의 기능을 고른다 (되돌리면 다시 아무것도 아니다).
                float lx = x - p.cursorAnchorX, ly = y - p.cursorAnchorY;
                int dir = Math.abs(lx) > Math.abs(ly) ? (lx > 0 ? Key.SWIPE_RIGHT : Key.SWIPE_LEFT)
                        : (ly > 0 ? Key.SWIPE_DOWN : Key.SWIPE_UP);
                p.fnAction = swipeDistance(dir, lx, ly) > fnSwipeThreshold ? longSwipeAction(p.key, dir) : null;
                p.swipeDir = dir;
                break;
            }
            case FN_SWIPE:
                // 한번 밀기로 들어가면 문턱의 절반까지 되돌려도 유지하고, 그보다 더 되돌리면 그냥 탭으로 돌아간다.
                if (swipeDistance(p.swipeDir, dx, dy) < fnSwipeThreshold * 0.5f) {
                    p.mode = NORMAL;
                    p.fnAction = null;
                }
                break;
            case PICK_SWIPE:
                if (-dy < fnSwipeThreshold * 0.5f) p.mode = NORMAL;
                break;
            case POPUP:
                if (p == popupPointer) updatePopupSelection(x, y);
                break;
            default:
                break;
        }
    }

    /** 해당 방향으로 얼마나 움직였는지. */
    private static float swipeDistance(int dir, float dx, float dy) {
        switch (dir) {
            case Key.SWIPE_DOWN: return dy;
            case Key.SWIPE_UP: return -dy;
            case Key.SWIPE_LEFT: return -dx;
            default: return dx;
        }
    }

    private void release(Pointer p) {
        releaseInput(p);
        learnRelease(p);
    }

    private void releaseInput(Pointer p) {
        cancelLongPress(p);
        if (p == stickPointer) stopStick();   // 조이스틱 방식의 반복은 손을 떼면 바로 멈춘다
        boolean swipeRepeating = p.mode == SWIPE_REPEAT;
        if (p == swipeHoldPointer) cancelSwipeHold();
        if (listener == null || swipeRepeating) return;   // 연속 입력은 손을 떼면 끝난다 (더 입력하지 않는다)
        if (p.trailX != null && p.mode == NORMAL && startsGlide(p, p.lastX, p.lastY, true)) p.mode = GLIDE;
        switch (p.mode) {
            case GLIDE:
                finishGlide(p);
                break;
            case NORMAL:
                if (p.key.type == Key.FUNCTION) {
                    String tap = fnKeyAction(FnKeyActions.I_TAP);
                    if (tap != null) listener.onKeyFunction(p.key, tap);
                    markChord();
                } else if (p.key.type == Key.SPACER) {
                    String tap = gapSwipes == null ? null : gapSwipes.tap();
                    if (tap != null) {
                        listener.onGesture(p.key);
                        listener.onKeyFunction(p.key, tap);
                    }
                } else if (p.key.type != Key.SHIFT) {
                    listener.onKeyTap(p.key);
                    markChord();
                }
                break;
            case SWIPED:
                String swiped = p.key.swipeText(p.swipeDir);
                if (swiped != null) {
                    listener.onGesture(p.key);
                    listener.onKeySwipe(p.key, swiped);
                }
                markChord();
                break;
            case POPUP:
                if (popupItems != null && popupSelected >= 0) {
                    listener.onPopupChar(p.key, popupItems[popupSelected]);
                    markChord();
                }
                closePopup();
                break;
            case FN_SWIPE:
                if (p.fnAction != null) {
                    listener.onGesture(p.key);
                    listener.onKeyFunction(p.key, p.fnAction);
                }
                markChord();
                break;
            case PICK_SWIPE:
                listener.onGesture(p.key);
                listener.onPickSuggestion(p.pickSlot);
                markChord();
                break;
            case LONG_SWIPE:
                // 밀지 않았거나 '없음'인 방향으로 밀었으면 아무것도 하지 않는다.
                if (p.fnAction != null) {
                    listener.onGesture(p.key);
                    listener.onKeyFunction(p.key, p.fnAction);
                }
                break;
            case REPEAT:
                handler.removeCallbacks(repeatRunnable);
                break;
            case CHAR_REPEAT:
                stopCharRepeat();
                break;
            case SELECT:
                // 길게 누르기만 하고 밀지 않았으면 그 키를 누른 것으로 본다 (스페이스바면 띄어쓰기).
                if (!p.selectMoved) {
                    if (p.key.type == Key.SPACER) {
                        // 가운데 공간은 띄어쓰기 대신 정해 둔 누르기 기능을 실행한다.
                        String tap = gapSwipes == null ? null : gapSwipes.tap();
                        if (tap != null) {
                            listener.onGesture(p.key);
                            listener.onKeyFunction(p.key, tap);
                        }
                    } else if (p.key.type == Key.FUNCTION) {
                        // Fn 키는 정해 둔 누르기 기능을 실행한다.
                        String tap = fnKeyAction(FnKeyActions.I_TAP);
                        if (tap != null) listener.onKeyFunction(p.key, tap);
                        markChord();
                    } else if (p.key.type != Key.SHIFT) {   // Shift 키는 누르는 순간 이미 입력되었다
                        listener.onKeyTap(p.key);
                        markChord();
                    }
                }
                break;
            case CONSUMED:
                if (p.key.type == Key.SHIFT && p.chord) listener.onShiftChordEnd();
                break;
            default:
                break;
        }
    }

    /**
     * 기능 키의 밀기를 처리한다. 가장 많이 움직인 방향이 문턱을 넘으면 그 방향에
     * 정해 둔 기능을 실행할 준비를 하고(손을 떼면 실행), '커서 이동'이면 스페이스바 커서 이동을 시작한다.
     * 스페이스바를 세로로 밀 때는 가로 때보다 1.5배 더 밀어야 한다 (손가락이 떨리는 것과 구분하려고).
     */
    private void moveFunctionKey(Pointer p, int slot, float dx, float dy, float x, float y) {
        // 충분히 움직였으면 길게 누르기(지우기 반복, 이모지 열기, 입력기 선택 등)는 취소한다.
        if (Math.hypot(dx, dy) > fnSwipeThreshold) cancelLongPress(p);
        boolean horizontal = Math.abs(dx) > Math.abs(dy);
        int dir = horizontal ? (dx > 0 ? Key.SWIPE_RIGHT : Key.SWIPE_LEFT) : (dy > 0 ? Key.SWIPE_DOWN : Key.SWIPE_UP);
        float need = fnSwipeThreshold * (slot == FunctionSwipes.SPACE && !horizontal ? 1.5f : 1f);
        if (pickSwipe == PICK_SPACE && p.key.type == Key.SPACE && dir == Key.SWIPE_UP && deferred == null
                && swipeDistance(dir, dx, dy) > need && listener != null && listener.suggestionsShown()) {
            // 추천 단어가 떠 있으면 스페이스바 위로 밀기는 추천 단어 입력이 먼저다 (스페이스바 위로 밀기에 정한 기능보다).
            // 밀기 시작한 자리가 스페이스바의 왼쪽·가운데·오른쪽 3분의 1 중 어디인지로 고른다.
            RectF r = p.key.rect;
            p.mode = PICK_SWIPE;
            p.swipeDir = dir;
            p.pickSlot = Math.max(0, Math.min(2, (int) ((p.downX - r.left) * 3 / Math.max(1f, r.width()))));
            cancelLongPress(p);
            return;
        }
        String action = swipeDistance(dir, dx, dy) > need ? fnSwipes.action(slot, dir) : null;
        if (SwipeAction.LANGUAGE_PICK.equals(action)) {
            // 🌐︎를 위로 밀었다: 켜 둔 언어를 세로로 늘어놓은 말풍선을 띄운다. 손가락을 위아래로 옮겨 고르고 떼면 바꾼다.
            if (p.key.type != Key.LANGUAGE || languagePopup == null || deferred != null
                    || (languageKeyMark && layout.kind == KeyboardLayout.JAPANESE)) return;
            cancelLongPress(p);
            p.mode = POPUP;
            openPopup(p, languagePopup.clone(), languagePopupSelected, true);
            popupMoved = true;   // 이미 밀고 있으므로 손가락 위치대로 바로 고른다
            if (listener != null) listener.onGesture(p.key);
            return;
        }
        if (SwipeAction.CURSOR_MOVE.equals(action)) {
            if (deferred != null) return;   // 두 손가락 밀기를 지켜보는 동안에는 커서를 움직이지 않는다
            p.mode = CURSOR;
            p.cursorSlot = slot;   // 그 키는 자기 칸의 방향 설정을 따른다
            p.cursorAnchorX = x;
            p.cursorAnchorY = y;
            cancelLongPress(p);
        } else if (action != null && !SwipeAction.NONE.equals(action)) {
            p.mode = FN_SWIPE;
            p.fnAction = action;
            p.swipeDir = dir;
        }
    }

    /** Fn 키의 밀기: 가장 많이 움직인 방향이 문턱을 넘고 그 방향에 기능이 있으면 손을 뗄 때 실행할 준비를 한다. */
    private void moveFnKey(Pointer p, float dx, float dy) {
        if (Math.hypot(dx, dy) > fnSwipeThreshold) cancelLongPress(p);
        int dir = Math.abs(dx) > Math.abs(dy)
                ? (dx > 0 ? Key.SWIPE_RIGHT : Key.SWIPE_LEFT)
                : (dy > 0 ? Key.SWIPE_DOWN : Key.SWIPE_UP);
        String action = swipeDistance(dir, dx, dy) > fnSwipeThreshold ? fnKeyAction(FnKeyActions.I_SWIPE + dir) : null;
        if (action != null) {
            p.mode = FN_SWIPE;
            p.fnAction = action;
            p.swipeDir = dir;
        }
    }

    private void markChord() {
        for (int i = 0; i < pointers.size(); i++) {
            if (pointers.get(i).key.type == Key.SHIFT) pointers.get(i).chord = true;
        }
    }

    private void stopCharRepeat() {
        handler.removeCallbacks(charRepeatRunnable);
        charRepeatPointer = null;
    }

    private void cancelLongPress(Pointer p) {
        if (longPressTarget == p) {
            handler.removeCallbacks(longPressRunnable);
            longPressTarget = null;
        }
    }

    private void onLongPress() {
        Pointer p = longPressTarget;
        longPressTarget = null;
        if (p == null || !pointers.contains(p)) return;
        Key k = p.key;
        // Shift 키는 누르는 순간 입력되므로(CONSUMED) 그대로 길게 누를 수 있다. 다른 키와 함께 눌렀으면(chord) 하지 않는다.
        boolean shiftHeld = k.type == Key.SHIFT && p.mode == CONSUMED && !p.chord;
        if (p.mode != NORMAL && !shiftHeld) return;
        if (k.type == Key.CURSOR_LEFT || k.type == Key.CURSOR_RIGHT) {   // 일본어 자판의 ◀·▶: 누르고 있는 동안 계속 옮긴다
            p.mode = REPEAT;
            repeatWord = false;
            repeatCursor = k.type == Key.CURSOR_LEFT ? -1 : 1;
            if (listener != null) listener.onCursorStart();
            repeatRunnable.run();
            invalidate();
            return;
        }
        String custom = customLongPress(k);
        if (custom != null) {
            if (SwipeAction.holdRepeat(custom)) {
                p.mode = REPEAT;
                repeatCursor = 0;
                repeatWord = SwipeAction.DELETE_WORD_REPEAT.equals(custom);
                repeatRunnable.run();
            } else if (SwipeAction.LONG_SWIPE.equals(custom)) {
                // 밀어 기능 실행: 이제부터 민 방향(진동이 온 자리에서 잰다)의 기능을 손을 뗄 때 실행한다.
                p.mode = LONG_SWIPE;
                p.fnAction = null;
                p.cursorAnchorX = p.lastX;
                p.cursorAnchorY = p.lastY;
                if (listener != null) listener.onGesture(p.key);
            } else if (SwipeAction.SPACE_SELECT.equals(custom)) {
                // 선택 모드: 이제부터 밀면 커서 대신 선택 영역의 끝이 움직인다. 손가락이 지금 있는 자리에서 잰다.
                p.mode = SELECT;
                p.selectMoved = false;
                p.cursorAnchorX = p.lastX;
                p.cursorAnchorY = p.lastY;
                if (listener != null) {
                    listener.onGesture(p.key);
                    listener.onSelectStart();
                }
            } else {
                p.mode = CONSUMED;
                if (listener != null) {
                    listener.onGesture(k);
                    listener.onKeyFunction(k, custom);
                }
            }
            invalidate();
            return;
        }
        if (shiftHeld) return;
        if (isRepeatChar(k)) {
            p.mode = CHAR_REPEAT;
            charRepeatPointer = p;
            charRepeatRunnable.run();
            markChord();
        } else if (k.popup != null) {
            p.mode = POPUP;
            openPopup(p);
            if (listener != null) listener.onGesture(p.key);
        }
        invalidate();
    }

    /** 🌐︎를 위로 밀었을 때 고를 언어 이름들(위에서 아래 차례)과 처음 골라져 있을 번호. null이면 쓰지 않는다. */
    private String[] languagePopup;
    private int languagePopupSelected;

    /** 글자 자판의 스페이스바에 보일 언어 이름. null이면 비워 둔다. */
    private String spaceLabel;
    /** spaceLabel의 대문자 (Nothing 모드가 그린다). */
    private String spaceLabelUpper;
    /** 글자 Paint의 처음 언어 목록 (일본어·중국어 자판에서 바꿨다가 되돌린다). */
    private android.os.LocaleList defaultTextLocales;

    public void setSpaceLabel(String label) {
        if (!java.util.Objects.equals(spaceLabel, label)) {
            spaceLabel = label;
            spaceLabelUpper = label != null ? label.toUpperCase(Locale.ROOT) : null;
            invalidate();
        }
    }

    /** 일본어 12키의 ↶ 키를 쓸 수 있는지 (돌릴 앞 글자가 있다). 아니면 흐리게 그린다. */
    private boolean toggleBackEnabled;

    public void setToggleBackEnabled(boolean on) {
        if (toggleBackEnabled != on) {
            toggleBackEnabled = on;
            invalidate();
        }
    }

    /** 🌐︎ 키를 ゛゜小 키로 그리는지 (일본어 12키 자판에서 글자를 조합하는 동안). */
    private boolean languageKeyMark;

    public void setLanguageKeyMark(boolean on) {
        if (languageKeyMark != on) {
            languageKeyMark = on;
            invalidate();
        }
    }

    /** 🌐︎를 위로 밀었을 때의 언어 말풍선 (위에서 아래 차례, 둘 이상일 때만 쓴다). null이면 끈다. */
    public void setLanguagePopup(String[] labels, int selected) {
        languagePopup = labels != null && labels.length >= 2 ? labels : null;
        languagePopupSelected = selected;
    }

    private void openPopup(Pointer p) {
        openPopup(p, p.key.popup.clone(), 0, false);
    }

    /** vertical: 항목을 한 줄에 하나씩 세로로 쌓는다 (언어 말풍선. 이름이 길어 칸을 넓게 쓴다). */
    /** 세로 말풍선(언어)인지와 처음 골라져 있던 칸. 손가락이 말풍선 아래(키 쪽)로 내려오면 처음 칸으로 돌아간다. */
    private boolean popupVertical;
    private int popupInitial;

    private void openPopup(Pointer p, String[] items, int selected, boolean vertical) {
        popupVertical = vertical;
        if (shiftState != 0 && upperCaseLayout()) {
            // 한 글자(é 같은 악센트 문자)만 Shift를 따른다. 두 글자 이상(단어)은 정해 둔 그대로 입력한다.
            for (int i = 0; i < items.length; i++) {
                if (Key.isSingleChar(items[i])) items[i] = items[i].toUpperCase(Locale.ROOT);
            }
        }
        popupItems = items;
        popupPointer = p;
        if (listener != null) listener.onPopupOpen();
        popupCellW = Math.max(dp(40), Math.min(p.key.rect.width(), dp(52)));
        popupCellH = Math.min(p.key.rect.height(), dp(54));
        // 여러 글자로 된 항목(.com, .co.kr 등)은 칸을 조금 넓히고, 그래도 넘치면 글자를 줄여 칸 안에 넣는다.
        text.setTypeface(charFace());
        text.setTextSize(spChar);
        float widest = 0f;
        for (String item : items) widest = Math.max(widest, text.measureText(item));
        float pad = dp(10);
        popupCellW = Math.max(popupCellW, Math.min(widest + pad, dp(vertical ? 120 : 64)));
        if (vertical) {
            popupCellW = Math.max(popupCellW, widest + 2 * pad);
            popupCellH = Math.min(popupCellH, dp(46));
        }
        popupTextScale = widest + pad > popupCellW ? Math.max(0.3f, (popupCellW - pad) / widest) : 1f;
        float margin = dp(4);
        popupCols = vertical ? 1 : Math.max(1, Math.min(items.length, (int) ((getWidth() - 2 * margin) / popupCellW)));
        int rows = (items.length + popupCols - 1) / popupCols;
        float w = popupCols * popupCellW;
        popupLeft = p.key.rect.centerX() - popupCellW / 2;
        popupLeft = Math.max(margin, Math.min(getWidth() - margin - w, popupLeft));
        popupTop = p.key.rect.top + gapY / 2 - rows * popupCellH - dp(4);
        popupTop = Math.max(-overflowTop, popupTop);
        popupSelected = Math.max(0, Math.min(items.length - 1, selected));
        popupInitial = popupSelected;
        popupMoved = false;
    }

    private void updatePopupSelection(float x, float y) {
        if (!popupMoved) {
            // 손가락을 떼지 않고 그 자리에 있으면 팝업의 어느 칸 아래에 있든 첫 번째 문자가 선택돼야 한다.
            // 살짝 떨리는 정도(터치 슬롭 이내)로는 선택을 바꾸지 않는다.
            float dx = x - popupPointer.downX, dy = y - popupPointer.downY;
            if (dx * dx + dy * dy < dp(10) * dp(10)) return;
            popupMoved = true;
        }
        int rows = (popupItems.length + popupCols - 1) / popupCols;
        if (popupVertical && y > popupTop + rows * popupCellH) {
            popupSelected = popupInitial;   // 아직 말풍선에 닿지 않았다 (떼면 그대로)
            return;
        }
        int col = (int) Math.floor((x - popupLeft) / popupCellW);
        int row = (int) Math.floor((y - popupTop) / popupCellH);
        col = Math.max(0, Math.min(popupCols - 1, col));
        row = Math.max(0, Math.min(rows - 1, row));
        popupSelected = Math.min(popupItems.length - 1, row * popupCols + col);
    }

    private void closePopup() {
        popupItems = null;
        popupPointer = null;
    }

    /** Shift 키를 누르고 있는 중인지 (누른 채 여러 글자를 대문자로 칠 때). */
    public boolean isShiftHeld() {
        for (int i = 0; i < pointers.size(); i++) {
            if (pointers.get(i).key.type == Key.SHIFT) return true;
        }
        return false;
    }

    public void cancelAll() {
        handler.removeCallbacks(longPressRunnable);
        stopStick();
        handler.removeCallbacks(repeatRunnable);
        stopCharRepeat();
        cancelSwipeHold();
        longPressTarget = null;
        pointers.clear();
        deferred = second = null;
        closePopup();
        invalidate();
    }

    // ---------------------------------------------------------------- 적응형 인식 범위 (실험실)

    private TouchModel touchModel;
    private TouchLearner touchLearner;
    /** 학습한 대로 판정할지 (실험실 기능을 켰는지), 밀기 판정도 고칠지, 이 입력란에서 배워도 되는지. */
    private boolean touchAdapt, touchSwipeAdapt, touchLearnAllowed = true;
    /** 이동 한도 (키 크기에 대한 비율). */
    private float touchLimit = TouchModel.LIMIT;
    /** 화면·자세 (학습 값을 따로 두는 단위). */
    private String touchProfile = "";
    /** 지금 자판의 글자 키 자리와 그 키들 (번호는 Key.touchIndex). 쓰지 않으면 null. */
    private TouchGeometry touchGeo;
    private Key[] touchKeys = new Key[0];
    private String touchSignature;
    private TouchModel.Board touchBoard;
    private int touchVersion = -1, touchEpoch = -1;
    private float[] touchTuning = {1f, 1f, 1f, 1f, 1f};
    /** 설정 화면의 미리보기: 배우지 않고, 없는 세트를 만들지도 않고 보여 주기만 한다. */
    private boolean touchViewOnly;

    /**
     * '적응형 인식 범위'를 정한다. model이 null이거나 on이 false면 지금까지와 똑같이 판정한다.
     * 켜면 인식 범위와 밀기 방향·미는 거리를 모두 배운다 (사용자가 정할 값이 없다). profile은 화면·자세 이름.
     */
    public void setTouchAdapt(TouchModel model, boolean on, String profile) {
        touchModel = on ? model : null;
        touchAdapt = on && model != null;
        touchSwipeAdapt = touchAdapt;
        touchLimit = TouchModel.LIMIT;
        String p = profile == null ? "" : profile;
        boolean profileChanged = !p.equals(touchProfile);
        touchProfile = p;
        if (touchAdapt && !touchViewOnly && touchLearner == null) touchLearner = new TouchLearner(model);
        if (touchLearner != null) {
            if (profileChanged || !touchAdapt) touchLearner.flush();
            touchLearner.setEnabled(touchAdapt && touchLearnAllowed && !touchViewOnly, touchSwipeAdapt);
        }
        touchEpoch = -1;
        rebuildTouch();
    }

    /** 이 입력란에서 터치를 배워도 되는지 (비밀번호 칸, 학습하지 말라고 한 칸이면 false). 판정에는 배운 값을 그대로 쓴다. */
    public void setTouchLearning(boolean allowed) {
        touchLearnAllowed = allowed;
        if (touchLearner != null) touchLearner.setEnabled(touchAdapt && allowed && !touchViewOnly, touchSwipeAdapt);
    }

    /** 설정 화면 미리보기: 학습한 값을 보여 주기만 한다 (배우지 않고 세트를 만들지 않는다). */
    public void setTouchViewOnly(boolean on) {
        touchViewOnly = on;
        if (on && touchLearner != null) touchLearner.setEnabled(false, false);
    }

    /** 입력기가 단어 typed를 corrected로 바꿨다 (자동 수정, 추천 고르기). */
    public void touchCorrected(String typed, String corrected) {
        if (touchLearner != null) touchLearner.corrected(typed, corrected);
    }

    /** 입력기가 자동 수정을 되돌렸다. */
    public void touchCorrectionUndone() {
        if (touchLearner != null) touchLearner.correctionUndone();
    }

    /** 입력 흐름이 끊겼다 (커서를 옮기거나 붙여 넣는 등): 기록을 버린다. */
    public void touchReset() {
        if (touchLearner != null) touchLearner.reset();
    }

    /** 키보드를 내린다: 남은 기록을 마저 배운다. */
    public void touchFlush() {
        if (touchLearner != null) touchLearner.flush();
    }

    /** 지금 자판의 글자 키 자리 (설정 화면 시각화용, 쓰지 않으면 null). */
    public TouchGeometry touchGeometry() {
        if (touchGeo != null) ensureTouch();
        return touchGeo;
    }

    /** 지금 자판의 세트 (없으면 null). */
    public TouchModel.Board touchBoard() {
        return touchBoard;
    }

    /** 자판 배열을 가리는 이름: 자판 종류, 열 수, 줄마다 글자 키 이름. 키 자리(여백·크기)는 넣지 않는다. */
    private String touchSignatureOf(KeyboardLayout l) {
        StringBuilder sb = new StringBuilder();
        sb.append(l.kind).append('/').append(l.columns);
        for (KeyboardLayout.Row row : l.rows) {
            sb.append('/');
            for (Key k : row.keys) if (touchable(k)) sb.append(k.type).append(':').append(k.slot()).append('\u001f');
        }
        // 이름이 길어지지 않게 64비트 해시로 줄인다 (FNV-1a).
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < sb.length(); i++) {
            h ^= sb.charAt(i);
            h *= 0x100000001b3L;
        }
        return Long.toHexString(h);
    }

    /** 인식 범위를 배우는 키: 그리지 않는 빈 자리·빈틈과 조이스틱을 뺀 모든 키 (글자 키와 기능키). */
    private static boolean touchable(Key k) {
        return k.type != Key.SPACER && k.type != Key.GAP && !k.isJoystick();
    }

    /** 배치가 끝난 자판에서 키 자리를 모으고 세트를 정한다. 기능을 껐으면 비운다. */
    private void rebuildTouch() {
        // 예전 자판의 키 번호도 지운다: 손을 떼는 사이 자판이 바뀌어도 예전 키를 새 자판의 번호로 배우지 않는다.
        for (Key k : touchKeys) k.touchIndex = -1;
        if (layout != null) {
            for (KeyboardLayout.Row row : layout.rows) for (Key k : row.keys) k.touchIndex = -1;
        }
        touchGeo = null;
        touchBoard = null;
        touchKeys = new Key[0];
        touchVersion = -1;
        if (touchModel == null || layout == null || getWidth() == 0 || getHeight() == 0) return;
        java.util.ArrayList<Key> keys = new java.util.ArrayList<>();
        java.util.ArrayList<Integer> rows = new java.util.ArrayList<>();
        for (int ri = 0; ri < layout.rows.length; ri++) {
            for (Key k : layout.rows[ri].keys) {
                if (!touchable(k) || k.rect.width() <= 0f) continue;
                keys.add(k);
                rows.add(ri);
            }
        }
        int n = keys.size();
        if (n == 0) return;
        float[] l = new float[n], t = new float[n], r = new float[n], b = new float[n];
        int[] row = new int[n];
        String[] slot = new String[n], out = new String[n];
        java.util.HashMap<String, Integer> seen = new java.util.HashMap<>();
        for (int i = 0; i < n; i++) {
            Key k = keys.get(i);
            k.touchIndex = i;
            l[i] = k.rect.left;
            t[i] = k.rect.top;
            r[i] = k.rect.right;
            b[i] = k.rect.bottom;
            row[i] = rows.get(i);
            String name = k.slot();
            Integer dup = seen.get(name);
            seen.put(name, dup == null ? 1 : dup + 1);
            slot[i] = dup == null ? name : name + "#" + (dup + 1);   // 같은 이름의 키가 또 있으면 차례를 붙인다
            out[i] = k.output;
        }
        touchKeys = keys.toArray(new Key[0]);
        touchGeo = new TouchGeometry(getWidth(), getHeight(), l, t, r, b, row, slot, out);
        touchSignature = touchSignatureOf(layout);
        touchEpoch = -1;
        ensureTouch();
    }

    /** 학습 값이 바뀌었으면 판정용 오프셋과 밀기 보정을 다시 구한다 (키 40여 개의 사칙연산). */
    private void ensureTouch() {
        if (touchModel == null || touchGeo == null) return;
        int epoch = touchModel.epoch();
        if (epoch != touchEpoch) {
            touchEpoch = epoch;
            touchBoard = touchViewOnly ? touchModel.find(touchProfile, touchSignature)
                    : touchModel.board(touchProfile, touchSignature, touchGeo, System.currentTimeMillis());
            touchVersion = -1;
        }
        int v = touchModel.version();
        if (v != touchVersion) {
            touchVersion = touchModel.version();
            touchModel.fillOffsets(touchBoard, touchGeo, touchLimit);
            touchTuning = touchModel.tuning(touchProfile);
        }
    }

    /** 손가락 p의 글자 밀기 판정(미는 거리, 아래·위 비율)을 정한다. 밀기 보정을 켰으면 누른 쪽 절반의 배운 값을 곱한다. */
    private void setSwipeJudgement(Pointer p, float x) {
        p.swipeThr = swipeThreshold;
        p.downR = downRatio;
        p.upR = upRatio;
        if (!touchSwipeAdapt || touchModel == null) return;
        ensureTouch();
        boolean left = x < getWidth() / 2f;
        p.swipeThr *= touchTuning[TouchModel.T_DIST];
        p.downR *= touchTuning[left ? TouchModel.T_DOWN_L : TouchModel.T_DOWN_R];
        p.upR *= touchTuning[left ? TouchModel.T_UP_L : TouchModel.T_UP_R];
    }

    /** 손을 뗀 뒤: 무엇을 입력했는지 학습 신호로 알린다 (입력기가 먼저 처리한 뒤라 자동 수정 소식이 앞서 와 있다). */
    private void learnRelease(Pointer p) {
        TouchLearner tl = touchLearner;
        if (tl == null || !tl.enabled()) return;
        long now = android.os.SystemClock.uptimeMillis();
        Key k = p.key;
        if (k == null) return;
        int ti = touchIndexOf(k);   // 입력하며 자판이 바뀌었으면 -1 (예전 자판의 키)
        switch (p.mode) {
            case NORMAL:
                if (k.type == Key.CHAR) {
                    if (ti >= 0 && !k.hidden) {
                        tl.tap(touchBoard, touchGeo, touchProfile, ti, p.downX, p.downY, p.maxMove, p.swipeThr, now);
                    } else {
                        tl.otherChar(now);
                    }
                } else if (k.type == Key.DELETE) {
                    tl.delete(touchBoard, touchGeo, touchProfile, ti, p.downX, p.downY, now);
                } else if (k.type != Key.SHIFT) {
                    // 스페이스·엔터·자판 바꾸기 등: 단어가 끝난다. 스페이스·엔터는 ⌫로 지울 수 있는 글자를 넣는다.
                    // Fn 키는 정한 기능이 무엇이든 단어를 끊지 않는다 (한글 자판의 Shift 자리).
                    tl.functionTap(touchBoard, touchGeo, touchProfile, ti, p.downX, p.downY,
                            k.type == Key.SPACE || k.type == Key.ENTER, k.type != Key.FUNCTION, now);
                }
                break;
            case SWIPED:
                if (k.type == Key.CHAR && ti >= 0) {
                    float dx = p.lastX - p.downX, dy = p.lastY - p.downY;
                    boolean vertical = p.swipeDir == Key.SWIPE_DOWN || p.swipeDir == Key.SWIPE_UP;
                    // 좌우로 판정된 밀기는 '아래' 판정 비율과 견준다 (좌우로 판정되며 아래로 처진 것이 가장 흔하다).
                    float ratio = p.swipeDir == Key.SWIPE_UP || (!vertical && dy < 0) ? p.upR : p.downR;
                    tl.swipe(touchBoard, touchGeo, touchProfile, ti, p.downX, p.downY, p.swipeDir, dx, dy,
                            swipeDistance(p.swipeDir, dx, dy), p.swipeThr, ratio, now);
                } else {
                    tl.otherChar(now);
                }
                break;
            case POPUP:
                tl.otherChar(now);
                break;
            case CONSUMED:
                // Shift: 누르는 순간 입력됐다. 다른 키와 함께 누른 Shift(chord)는 배우지 않는다. 단어는 이어진다.
                if (k.type == Key.SHIFT && !p.chord) tl.shiftTap(touchBoard, touchGeo, touchProfile, ti, p.downX, p.downY, now);
                break;
            default:
                tl.reset();   // 그어 쓰기, 커서 이동, 연속 입력, 기능 실행: 입력 흐름이 끊겼다
                break;
        }
    }

    // ---- 인식 범위 보기 (설정 화면)

    /** 설정 화면 미리보기에서 학습으로 바뀐 인식 범위를 겹쳐 그릴지. */
    private boolean touchMap;
    private Path touchMapFill, touchMapLines;
    private float[] touchMapDots;
    private int touchMapVersion = -1, touchMapGen = -1;
    private final Paint touchMapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /**
     * 인식 범위 보기를 켠다 (설정 화면 미리보기). 키마다 그 키로 판정되는 전체 자리를 칠해 보여 준다: 이웃한 키끼리는 번갈아
     * 다른 옅기로 칠하고 경계에 선을 긋는다 (학습으로 넓어진 자리도 그 키와 같은 칠). 키마다 평균적으로 누른 자리는 키
     * 가운데에서 이어지는 점으로 그린다.
     */
    public void setTouchMap(boolean on) {
        touchMap = on;
        touchMapFill = touchMapLines = null;
        invalidate();
    }

    /** 다시 그리게 한다 (학습 값을 지웠을 때 등). */
    public void refreshTouchMap() {
        touchEpoch = -1;
        touchMapFill = touchMapLines = null;
        invalidate();
    }

    /** 인식 범위 보기의 칠: 번갈아 칠하는 두 무리 가운데 두 번째. */
    private Path touchMapFillB;

    private void drawTouchMap(Canvas c) {
        TouchGeometry g = touchGeometry();
        if (g == null) return;
        if (touchMapFill == null || touchMapVersion != touchVersion || touchMapGen != g.generation) buildTouchMap(g);
        int accent = theme.accent;
        touchMapPaint.setStyle(Paint.Style.FILL);
        touchMapPaint.setColor(accent & 0x00FFFFFF | 0x2E000000);
        c.drawPath(touchMapFill, touchMapPaint);
        touchMapPaint.setColor(accent & 0x00FFFFFF | 0x0C000000);
        c.drawPath(touchMapFillB, touchMapPaint);
        touchMapPaint.setStyle(Paint.Style.STROKE);
        touchMapPaint.setStrokeWidth(dp(1));
        touchMapPaint.setStrokeJoin(Paint.Join.ROUND);
        touchMapPaint.setColor(accent & 0x00FFFFFF | 0x90000000);
        c.drawPath(touchMapLines, touchMapPaint);
        // 평균적으로 누른 자리: 키 가운데에서 그 자리까지 선과 점. 데이터가 적은 키는 키 색 쪽으로 옅게 (반투명이 아니라
        // 섞은 색이라 어두운 테두리 위에서도 검게 보이지 않는다). 테두리는 키 색이라 테마 색 키(엔터) 위에서도 보인다.
        for (int i = 0; i < g.count; i++) {
            float x0 = touchMapDots[i * 5], y0 = touchMapDots[i * 5 + 1], x1 = touchMapDots[i * 5 + 2], y1 = touchMapDots[i * 5 + 3];
            // 테마 색 키(엔터 등) 위에서는 그 키의 글자 색으로, 테두리는 테마 색으로 바꿔 그린다.
            boolean onAccent = i < touchKeys.length && faceColor(touchKeys[i]) == accent;
            int ring = onAccent ? accent : theme.key, ink = onAccent ? theme.accentText : accent;
            int col = mix(ring, ink, 0.35f + 0.65f * touchMapDots[i * 5 + 4]);
            touchMapPaint.setStyle(Paint.Style.STROKE);
            touchMapPaint.setStrokeWidth(dp(1.5f));
            touchMapPaint.setColor(col);
            if (Math.hypot(x1 - x0, y1 - y0) >= 1f) c.drawLine(x0, y0, x1, y1, touchMapPaint);
            touchMapPaint.setStyle(Paint.Style.FILL);
            touchMapPaint.setColor(ring);
            c.drawCircle(x1, y1, dp(4.5f), touchMapPaint);
            touchMapPaint.setColor(col);
            c.drawCircle(x1, y1, dp(3), touchMapPaint);
        }
    }

    /** a에서 b로 t만큼 섞은 불투명한 색. */
    private static int mix(int a, int b, float t) {
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int gr = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, gr, bl);
    }

    /** 키 k의 인식 범위를 담을 칠 (번갈아 칠하는 두 무리 가운데 하나). */
    private Path touchMapFillOf(java.util.Map<Key, Integer> group, Key k) {
        Integer g = group.get(k);
        return g != null && g == 1 ? touchMapFillB : touchMapFill;
    }

    /**
     * 판정을 2dp 격자로 훑어 그림을 만든다 (학습 값이나 배치가 바뀔 때만). 키보드 한 장에 2만여 번 판정하지만, 설정 화면에서만
     * 하고 키보드 자체는 그리지 않는다.
     */
    private void buildTouchMap(TouchGeometry g) {
        touchMapVersion = touchVersion;
        touchMapGen = g.generation;
        touchMapFill = new Path();
        touchMapFillB = new Path();
        touchMapLines = new Path();
        // 번갈아 칠할 무리: 줄 번호 + 줄 안의 차례가 짝수인지 (옆 키끼리 다르다).
        java.util.IdentityHashMap<Key, Integer> group = new java.util.IdentityHashMap<>();
        for (int ri = 0; ri < layout.rows.length; ri++) {
            int col = 0;
            for (Key k : layout.rows[ri].keys) {
                if (k.type == Key.SPACER || k.type == Key.GAP) continue;
                group.put(k, (ri + col++) % 2);
            }
        }
        float step = Math.max(2f, dp(2));
        int cols = (int) Math.ceil(getWidth() / step), rows = (int) Math.ceil(getHeight() / step);
        Key[] prev = new Key[cols], cur = new Key[cols];
        // 세로 경계선이 시작된 줄 (경계가 없으면 -1): 같은 자리에서 이어지는 세로선은 한 선으로 긋는다.
        int[] vStart = new int[cols + 1];
        java.util.Arrays.fill(vStart, -1);
        // 칸마다, 거기서 시작해 아래로 이어지고 있는 사각형의 키·오른쪽 끝·시작 줄 (없으면 null).
        Key[] openKey = new Key[cols];
        int[] openEnd = new int[cols], openTop = new int[cols], end = new int[cols];
        for (int r = 0; r < rows; r++) {
            float y = (r + 0.5f) * step, top = r * step;
            for (int col = 0; col < cols; col++) {
                float x = (col + 0.5f) * step;
                Key got = keyAt(x, y);
                cur[col] = got;
            }
            // 같은 칠이 이어지는 칸을 한 사각형으로 묶고, 위 줄과 폭이 같으면 세로로도 묶는다 (키 하나가 사각형 몇 개로 줄어든다).
            for (int col = cols - 1; col >= 0; col--) {
                end[col] = col + 1 < cols && cur[col + 1] == cur[col] ? end[col + 1] : col + 1;
            }
            for (int col = 0; col < cols; col++) {
                Key k = col == 0 || cur[col] != cur[col - 1] ? cur[col] : null;
                if (openKey[col] != null && (openKey[col] != k || openEnd[col] != end[col])) {
                    touchMapFillOf(group, openKey[col]).addRect(col * step, openTop[col] * step, openEnd[col] * step, top, Path.Direction.CW);
                    openKey[col] = null;
                }
                if (k == null || openKey[col] != null) continue;
                openKey[col] = k;
                openEnd[col] = end[col];
                openTop[col] = r;
            }
            int hStart = -1;   // 가로 경계선이 시작된 칸: 이어지는 가로선도 한 선으로
            for (int col = 0; col <= cols; col++) {
                boolean v = col > 0 && col < cols && cur[col] != cur[col - 1];
                if (v && vStart[col] < 0) vStart[col] = r;
                else if (!v && vStart[col] >= 0) {
                    touchMapLines.moveTo(col * step, vStart[col] * step);
                    touchMapLines.lineTo(col * step, top);
                    vStart[col] = -1;
                }
                boolean h = col < cols && r > 0 && cur[col] != prev[col];
                if (h && hStart < 0) hStart = col;
                else if (!h && hStart >= 0) {
                    touchMapLines.moveTo(hStart * step, top);
                    touchMapLines.lineTo(col * step, top);
                    hStart = -1;
                }
            }
            Key[] t = prev;
            prev = cur;
            cur = t;
        }
        for (int col = 0; col < cols; col++) {   // 아래 끝까지 이어진 사각형
            if (openKey[col] == null) continue;
            touchMapFillOf(group, openKey[col]).addRect(col * step, openTop[col] * step, openEnd[col] * step, rows * step, Path.Direction.CW);
        }
        for (int col = 0; col <= cols; col++) {
            if (vStart[col] < 0) continue;   // 아래 끝까지 이어진 세로선
            touchMapLines.moveTo(col * step, vStart[col] * step);
            touchMapLines.lineTo(col * step, rows * step);
        }
        touchMapDots = new float[g.count * 5];
        for (int i = 0; i < g.count; i++) {
            touchMapDots[i * 5] = g.cx(i);
            touchMapDots[i * 5 + 1] = g.cy(i);
            touchMapDots[i * 5 + 2] = g.cx(i) + g.ox[i];
            touchMapDots[i * 5 + 3] = g.cy(i) + g.oy[i];
            float n = touchModel == null ? 0f : touchModel.samples(touchBoard, g.slot(i));
            touchMapDots[i * 5 + 4] = Math.min(1f, n / (TouchModel.PRIOR * 2f));
        }
    }

    // ---------------------------------------------------------------- 그어 쓰기

    /** '그어 쓰기': 손가락을 떼지 않고 글자 키 위를 그어 단어를 넣는다. trail = 그은 자취를 그린다. */
    /** distancePct: 밀기가 있는 방향으로 곧게 움직일 때 긋기로 볼 거리 (글자 키 한 칸의 %, 기본 200). 클수록 길게 밀어도 밀어서 입력으로 본다. */
    /** korean·english: 그어 쓰기를 받을 자판 (설정 '사용할 자판'). 고르지 않은 자판은 밀어서 입력만. */
    public void setGlide(boolean enabled, boolean trail, int distancePct, boolean korean, boolean english) {
        glideEnabled = enabled;
        glideTrail = trail;
        glideStart = Math.max(0.5f, distancePct / 100f);
        glideKorean = korean;
        glideEnglish = english;
    }

    /** 한글·영어 자판에서 그어 쓰기를 받는지. */
    private boolean glideKorean = true, glideEnglish = true;

    /** 지금 자판에서 그어 쓰기를 받는지 ('사용할 자판'에서 고른 한글·영어 글자 자판). */
    private boolean glideAllowed() {
        return glideEnabled && listener != null && layout != null
                && (layout.kind == KeyboardLayout.ENGLISH && glideEnglish || layout.kind == KeyboardLayout.KOREAN && glideKorean);
    }

    /** 긋기로 들어가는 거리 (글자 키 한 칸 단위, 설정 '긋기 민감도'). 글자를 밀어 넣는 거리(보통 키 반 칸쯤)보다 넉넉히 길다. */
    private float glideStart = 2f;
    /** 손을 뗄 때 다른 글자 키의 가운데쯤에 있으면 긋기로 보는 거리 (밀어서 넣을 글자도, 정한 밀기 기능도 없을 때). */
    private static final float GLIDE_RELEASE = 0.7f;

    /**
     * 손가락 p가 (x, y)에 왔을 때 긋기로 들어가는지. 다른 글자 키 위에 있고 다음 중 하나면 긋기다.
     * <ul>
     *   <li>glideStart(기본 키 두 칸, 설정 '긋기 민감도') 넘게 벗어났다.</li>
     *   <li>민감도와 상관없이 (두 키가 모두 글자일 때): 그쪽으로 밀어서 할 일이 없거나, 도중에 다른 쪽으로 꺾였다 ({@link GlideStart}).</li>
     * </ul>
     * atRelease면 손을 떼는 순간이다: 밀어서 넣을 글자가 없어 그냥 탭이 될 손가락이 GLIDE_RELEASE 넘게 움직여 다른 글자 키의
     * 가운데쯤에서 떨어졌으면 두 글자를 그은 것으로 본다 (옆 키로 가는 짧은 단어: we, to).
     * 한 손가락으로 누르고 있을 때만 본다 (빠르게 칠 때 두 손가락이 겹치는 것과 구분한다).
     */
    private boolean startsGlide(Pointer p, float x, float y, boolean atRelease) {
        if (!glideAllowed() || p.key.type != Key.CHAR || pointers.size() != 1 || deferred != null) return false;
        if (p.mode != NORMAL && p.mode != SWIPED && p.mode != FN_SWIPE && p.mode != PICK_SWIPE) return false;
        if (!ensureGlideKeys()) return false;
        float nx = (x - p.downX) / glideUnitX, ny = (y - p.downY) / (glideUnitY * 1.1f);
        float d = (float) Math.hypot(nx, ny);
        if (atRelease && d < GLIDE_RELEASE) return false;
        Key k = keyAtRaw(x, y);
        if (k == null || k == p.key || k.type != Key.CHAR || k.hidden) return false;
        // 숫자 줄·문장 부호 키에서 옆 키로 미끄러진 것을 긋기로 보면 누른 글자가 사라진다
        boolean letters = isLetterKey(p.key) && isLetterKey(k);
        if (!atRelease) {
            float dx = x - p.downX, dy = y - p.downY;
            boolean glide = d >= glideStart
                    || letters && d >= GlideStart.FREE_DISTANCE
                    && GlideStart.free(dx, dy, SwipeDirection.of(dx, dy, p.downR, p.upR), takenDirections(p.key))
                    || letters && GlideStart.bent(p.trailX, p.trailY, p.trailN, glideUnitX, glideUnitY);
            return glide && listener.glideReady();
        }
        return letters && Math.abs(x - k.rect.centerX()) < k.rect.width() * 0.4f
                && Math.abs(y - k.rect.centerY()) < k.rect.height() * 0.4f && listener.glideReady();
    }

    /**
     * 밀기로 판정된 손가락 p를 뗄 때 긋기로 바꿀지: 다른 글자 키의 가운데쯤에서 속도를 줄이며 뗐고 (GlideStart.slowed),
     * 두 키 사이를 곧게 그어 넣는 단어가 있다. 단어를 함께 보므로 천천히 미는 사람의 쌍자음 밀기(ㄷ↓)는 긋기가 되지 않는다.
     * 다음 키를 누르며 앞 손가락을 먼저 입력할 때는 멈춰 있던 것뿐일 수 있어 부르지 않는다 (정말 손을 뗄 때만).
     */
    private boolean glidesOnLift(Pointer p) {
        if (p.trailX == null || p.mode != SWIPED && p.mode != FN_SWIPE && p.mode != PICK_SWIPE) return false;
        if (!startsGlide(p, p.lastX, p.lastY, true)) return false;
        if (!GlideStart.slowed(p.trailX, p.trailY, p.trailT, p.trailN, eventTime, glideUnitX, glideUnitY)) return false;
        RectF a = p.key.rect, b = keyAtRaw(p.lastX, p.lastY).rect;
        return listener.glideStraightWord(glideKeys, a.centerX() / glideUnitX, a.centerY() / glideUnitY,
                b.centerX() / glideUnitX, b.centerY() / glideUnitY);
    }

    /** 이 글자 키에서 밀어서 할 일이 있는 방향들 (GlideStart.bit): 밀 글자, 한 손가락 키보드 밀기, 위로 밀어 추천 단어 입력. */
    private int takenDirections(Key k) {
        int taken = 0;
        for (int dir = 0; dir < 4; dir++) {
            // '커서 자유 이동'은 그어 쓰기를 켠 자판에서 쓰지 않으므로 빼고 본다 (move)
            String fn = kbSwipes == null ? SwipeAction.NONE : kbSwipes.action(KeyboardSwipes.ONE, dir);
            if (k.swipeText(dir) != null || !SwipeAction.NONE.equals(fn) && !SwipeAction.FREE_CURSOR.equals(fn)) {
                taken |= GlideStart.bit(dir);
            }
        }
        if (pickSwipe == PICK_LETTER && listener.suggestionsShown()) taken |= GlideStart.bit(Key.SWIPE_UP);
        return taken;
    }

    private void beginGlide(Pointer p) {
        cancelLongPress(p);
        if (p == swipeHoldPointer) cancelSwipeHold();
        p.mode = GLIDE;
        p.fnAction = null;
        invalidate();
    }

    /** 손을 뗐다: 자취를 키 단위로 바꿔 알린다. */
    private void finishGlide(Pointer p) {
        if (listener == null || p.trailN < 2 || !ensureGlideKeys()) return;
        int n = p.trailN;
        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = p.trailX[i] / glideUnitX;
            ys[i] = p.trailY[i] / glideUnitY;
        }
        listener.onGlide(glideKeys, xs, ys, n);
        invalidate();
        invalidateTrail();
    }

    // 자취를 모으는 배열: 글자 키를 누를 때마다 새로 만들지 않고, 마지막에 쓴 것을 아무 손가락도 쓰지 않으면 다시 쓴다.
    private float[] spareTrailX, spareTrailY;
    private long[] spareTrailT;

    private void startTrail(Pointer p, float x, float y) {
        boolean inUse = spareTrailX == null;
        for (int i = 0; i < pointers.size() && !inUse; i++) inUse = pointers.get(i).trailX == spareTrailX;
        if (!inUse) {
            p.trailX = spareTrailX;
            p.trailY = spareTrailY;
            p.trailT = spareTrailT;
            p.trailN = 0;
        }
        p.addTrail(x, y, eventTime);
        spareTrailX = p.trailX;
        spareTrailY = p.trailY;
        spareTrailT = p.trailT;
    }

    /**
     * 그은 자취만 그리는 투명한 뷰. 자판 위에 겹쳐 두면(입력 뷰가 {@link #glideTrailView}를 자판 바로 위에 넣는다) 긋는 동안 손가락이
     * 움직일 때마다 이 뷰만 다시 그린다. 자판에 바로 그리면 키(Neumorphism 그림자까지)를 화면 새로 고침마다 모두 다시 그린다.
     */
    private View trailView;

    public View glideTrailView() {
        if (trailView == null) {
            trailView = new View(getContext()) {
                @Override
                protected void onDraw(Canvas c) {
                    c.save();
                    c.translate(KeyboardView.this.getX() - getX(), KeyboardView.this.getY() - getY());
                    drawGlideTrail(c);
                    c.restore();
                }

                @Override
                public boolean dispatchTouchEvent(android.view.MotionEvent e) {
                    return false;   // 터치는 아래의 자판이 받는다
                }
            };
            trailView.setWillNotDraw(false);
            trailView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        return trailView;
    }

    private boolean trailViewShown() {
        return trailView != null && trailView.isAttachedToWindow() && trailView.getVisibility() == VISIBLE;
    }

    private void invalidateTrail() {
        if (trailViewShown()) trailView.invalidate();
        else invalidate();
    }

    /** 지금 키 배치로 그어 쓰기의 글자 자리를 만든다 (없으면). 글자 키가 없으면 false. */
    private boolean ensureGlideKeys() {
        if (glideKeys != null) return true;
        if (layout == null) return false;
        java.util.List<Key> chars = new java.util.ArrayList<>();
        for (KeyboardLayout.Row row : layout.rows) {
            for (Key k : row.keys) {
                if (k.type == Key.CHAR && !k.hidden && !k.grayStyle && k.rect.width() > 0 && k.rect.height() > 0) chars.add(k);
            }
        }
        if (chars.isEmpty()) return false;
        // 잣대는 글자 키 한 칸의 폭·높이 (가운데 값: 넓은 키·좁은 키에 흔들리지 않게)
        float[] w = new float[chars.size()], h = new float[chars.size()];
        for (int i = 0; i < w.length; i++) {
            w[i] = chars.get(i).rect.width();
            h[i] = chars.get(i).rect.height();
        }
        java.util.Arrays.sort(w);
        java.util.Arrays.sort(h);
        glideUnitX = Math.max(1f, w[w.length / 2]);
        glideUnitY = Math.max(1f, h[h.length / 2]);
        com.alternative_studios.newswipe.suggest.GlideKeys.Builder b = new com.alternative_studios.newswipe.suggest.GlideKeys.Builder();
        for (Key k : chars) {
            b.addKey(k.rect.centerX() / glideUnitX, k.rect.centerY() / glideUnitY, new String[]{k.output, k.label},
                    new String[]{k.shifted, k.swipeDown, k.swipeUp, k.swipeLeft, k.swipeRight});
        }
        glideKeys = b.build();
        return true;
    }

    /** 긋고 있는 손가락의 자취를 강조 색 선으로 그린다 (앞쪽일수록 진하게). */
    private void drawGlideTrail(Canvas c) {
        if (!glideTrail) return;
        for (int i = 0; i < pointers.size(); i++) {
            Pointer p = pointers.get(i);
            if (p.mode != GLIDE || p.trailN < 2) continue;
            glidePaint.setStyle(Paint.Style.STROKE);
            glidePaint.setStrokeCap(Paint.Cap.ROUND);
            glidePaint.setStrokeJoin(Paint.Join.ROUND);
            float width = Math.max(4f, glideUnitX * 0.14f);
            int color = theme.accent;
            // 오래된 쪽은 가늘고 옅게: 세 토막으로 나눠 그린다 (점마다 다르게 그리지 않아 가볍다)
            int n = p.trailN, from = Math.max(0, n - 160);
            for (int part = 0; part < 3; part++) {
                int a = from + (n - 1 - from) * part / 3, b = from + (n - 1 - from) * (part + 1) / 3;
                if (b <= a) continue;
                glidePath.rewind();
                glidePath.moveTo(p.trailX[a], p.trailY[a]);
                for (int k = a + 1; k <= b; k++) glidePath.lineTo(p.trailX[k], p.trailY[k]);
                glidePaint.setColor(color);
                glidePaint.setAlpha(90 + 55 * part);
                glidePaint.setStrokeWidth(width * (0.6f + 0.2f * part));
                c.drawPath(glidePath, glidePaint);
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancelAll();
        trimShadows();
    }

    /** 구워 둔 파인 키 그림자를 놓아 준다 (다음에 그릴 때 다시 굽는다). Neu.trimCache와 함께 부른다. */
    public void trimShadows() {
        for (int i = 0; i < notchList.size(); i++) notchList.get(i).neuShadow = null;
    }

    // ---------------------------------------------------------------- 단위

    /** 화면 밀도. 그릴 때마다 읽지 않고 한 번만 읽어 두며, 설정이 바뀌면 다시 읽는다. */
    private float density;

    private float dp(float v) {
        return v * density;
    }

    @Override
    protected void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        density = getResources().getDisplayMetrics().density;
        joyGeomDirty = true;
        updateTextSizes();
    }

    /**
     * 키 글자 크기(px): 기능키 글자(14sp), 글자 키(22sp), 숫자 자판(24sp), 길게 누르기 힌트(9.5sp), 미리보기(30sp).
     * 그릴 때마다 단위를 바꾸지 않도록 글자 크기 비율이나 화면 설정이 바뀔 때만 다시 구한다.
     * (Android 14부터 큰 글꼴 배율은 sp에 비례하지 않으므로 1sp 값을 곱하지 않고 크기마다 따로 구한다.)
     */
    private float spLabel, spChar, spNumber, spHint, spPreview;

    private void updateTextSizes() {
        spLabel = sp(14);
        spChar = sp(22);
        spNumber = sp(24);
        spHint = sp(9.5f);
        spPreview = sp(30);
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics()) * textScale;
    }
}
