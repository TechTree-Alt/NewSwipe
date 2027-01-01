package com.alternative_studios.newswipe.clipboard;

import com.alternative_studios.newswipe.L;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.IconButton;
import com.alternative_studios.newswipe.ui.Neu;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 클립보드 기록 화면. 항목을 누르면 붙여넣고, 오른쪽 버튼으로 고정·삭제할 수 있다. 이미지는 미리보기로 보인다.
 * 길게 누르면 그 항목에 할 수 있는 일(고정 항목 순서 변경, 서식을 유지하며 붙여넣기)을 고르는 팝업이 뜬다 ({@link #showMenu}).
 * 순서 변경 모드에서는 고정 항목을 길게 누른 채 끌어 옮기고({@link Drag}), 맨 위 줄의 '완료'를 눌러야 저장된다.
 */
@SuppressLint("ViewConstructor")
public final class ClipboardPanel extends LinearLayout {

    public interface Listener {
        void onClipPaste(String text);

        /** 길게 눌러 뜬 팝업에서 '서식을 유지하며 붙여넣기'를 골랐다. */
        void onClipPasteFormatted(String text, String html);

        void onClipPasteImage(ClipboardHistory.Item item);

        /** 이미지 미리보기를 백그라운드에서 읽어 메인 스레드에서 돌려준다 (읽지 못하면 null). */
        void onClipThumbnail(ClipboardHistory.Item item, Consumer<Bitmap> done);

        void onClipBack();

        /** 헤더 칩을 눌렀다 (도구 막대 버튼처럼 진동·소리를 낸다). */
        void onClipChipPress();

        void onClipPin(ClipboardHistory.Item item, boolean pinned);

        void onClipDelete(ClipboardHistory.Item item);

        /**
         * 고정 항목을 after 바로 뒤(null이면 맨 앞)로 옮겼다. after가 그사이 사라졌으면 고정 항목 사이의 to번째로 옮긴다
         * ({@link ClipboardHistory#movePinned(ClipboardHistory.Item, ClipboardHistory.Item, int)}).
         * 화면은 이미 바뀌어 있으니 저장만 하면 된다. 순서 변경 모드에서 '완료'를 누르면 옮긴 차례대로 한 번씩 부른다.
         */
        void onClipMovePinned(ClipboardHistory.Item item, ClipboardHistory.Item after, int to);

        void onClipClear();
    }

    private final KeyboardTheme theme;
    private final Listener listener;
    /** 일반 항목 목록(분리하지 않으면 고정 항목도 여기에)과, '고정 항목 분리'를 켰을 때의 고정 항목 목록. */
    private final LinearLayout list, pinList;
    /** 분리하지 않을 때 쓰는 세로 스크롤과, 분리했을 때 두 페이지(일반·고정)를 가로로 넘기는 스크롤. */
    private final ScrollView scroll, pinScroll;
    private final PageSwipe pager;
    private final LinearLayout tabs;
    private final IconButton tabNormal, tabPinned;
    private final TextView title;
    private final FrameLayout headerWrap;
    private final int barHeight;
    private boolean splitPinned, splitShown;
    /** 아래 안내 글에 보일 한도 (클립보드 고급 설정). */
    private int maxItems = ClipboardHistory.MAX_ITEMS, maxImages = ClipboardHistory.MAX_IMAGES,
            expireHours = ClipboardHistory.EXPIRE_HOURS, maxPinned = ClipboardHistory.MAX_PINNED;
    private final IconButton clear;
    /** 맨 위 줄(뒤로·제목·모두 지우기)과, 모두 지우기를 누르면 그 자리에 대신 보이는 확인 줄. */
    private final LinearLayout header, confirmRow;
    /** 고정 항목 순서를 바꾸는 동안 맨 위 줄 자리에 대신 보이는 줄 (안내 글, 취소, 완료). */
    private final LinearLayout reorderRow;
    /** 고정 항목 순서를 바꾸는 중인지와, 그동안 옮긴 것들 (완료를 누르면 차례대로 저장하고, 취소하면 버린다). */
    private boolean reordering;
    private final List<Move> moves = new java.util.ArrayList<>();
    /** 순서를 바꾸기 전의 목록 (취소하면 이 목록으로 돌아간다). */
    private List<ClipboardHistory.Item> beforeReorder;
    /** 길게 눌러 띄운 팝업. 없으면 null. */
    private PopupWindow menu;
    /** 팝업 밖을 눌러 닫은 손짓의 나머지는 버린다 (아래 항목이 눌리지 않게). */
    private boolean swallowTouch;
    private boolean formattedPaste = true;
    /** 고정·삭제를 누른 뒤 다음 show()에서 항목이 새 자리로 움직이는 애니메이션을 보여 준다. */
    private boolean animateNext;
    private static final long MOVE_MS = 200;
    /** 항목 텍스트 크기(sp)와 최대 줄 수. 이미지도 이 줄 수만큼의 높이를 넘지 않는다. */
    private static final float TEXT_SP = 14;
    private static final int MAX_LINES = 4;
    private int maxContentHeight;
    /** 항목 사이 간격 (dp). */
    private static final int GAP_DP = 6;
    /** 한 칸의 목표 폭 (dp). */
    private static final int CELL_DP = 190;
    /** 읽어 둔 이미지 미리보기 (이미지 이름 → 그림). 패널을 놓으면 함께 사라지고, 기록에서 빠진 이미지는 show()에서 버린다. */
    private final Map<String, Bitmap> thumbs = new HashMap<>();
    private final Map<String, ThumbView> imageCards = new java.util.LinkedHashMap<>();
    private final Set<String> loading = new HashSet<>();
    private final Rect cardBounds = new Rect();
    private boolean layoutDirty = true;
    private boolean updatePosted;

    public int thumbnailBytes() {
        int bytes = 0;
        for (Bitmap b : thumbs.values()) bytes += b.getAllocationByteCount();
        return bytes;
    }

    /** 지금 보이는 목록과 그 인자 (끌어 옮긴 뒤 저장을 기다리지 않고 새 순서로 다시 그릴 때 쓴다). */
    private List<ClipboardHistory.Item> shownItems = java.util.Collections.emptyList();
    private boolean shownEnabled;
    private String shownCurrent;
    /** 고정 항목 카드와 그 항목(같은 순서), 카드들이 들어 있는 목록. 고정 항목이 없으면 비어 있다. */
    private final List<View> pinnedCards = new java.util.ArrayList<>();
    private final List<ClipboardHistory.Item> pinnedItems = new java.util.ArrayList<>();
    private LinearLayout pinnedHost;
    /** 끄는 중인 고정 항목. 없으면 null. */
    private Drag drag;
    /** 순서를 바꾸는 동안 들어온 show()는 미뤄 두었다가 끝날 때 그린다. */
    private boolean pendingShow;
    private List<ClipboardHistory.Item> pendingItems;
    private boolean pendingEnabled;
    private String pendingCurrent;
    /** 길게 누르기가 시작될 때 손가락 자리를 알기 위한 마지막 터치 이벤트 (패널 좌표). */
    private MotionEvent lastTouch;
    private static final long SHIFT_MS = 150;

    public ClipboardPanel(Context context, KeyboardTheme theme, int topBarHeight, Listener listener) {
        super(context);
        this.theme = theme;
        this.listener = listener;
        setOrientation(VERTICAL);
        setBackgroundColor(theme.background);

        header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(context, 4), 0, Ui.dp(context, 8), 0);
        IconButton back = new IconButton(context, Icons.BACK, theme.text, theme.keyPressed, L.t("키보드로 돌아가기", "Back to keyboard"));
        back.setToolbarStyle(theme, topBarHeight);   // 도구 막대 버튼과 같은 칩
        back.setOnClickListener(v -> {
            listener.onClipChipPress();
            listener.onClipBack();
        });
        header.addView(back, new LayoutParams(Ui.dp(context, 44), topBarHeight));
        this.barHeight = topBarHeight;
        title = new TextView(context);
        title.setText(L.t("클립보드", "Clipboard"));
        title.setTextColor(theme.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        LayoutParams titleLp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = Ui.dp(context, 10);   // 뒤로 가기 칩에 붙지 않게
        header.addView(title, titleLp);
        // 모두 지우기: 휴지통 아이콘 칩 (뒤로 가기 칩과 같은 크기)
        clear = new IconButton(context, Icons.TRASH, Ui.danger(theme.dark), theme.keyPressed, L.t("모두 지우기", "Delete all"));
        clear.setToolbarStyle(theme, topBarHeight, theme.toolbar, Ui.danger(theme.dark));
        clear.setOnClickListener(v -> {
            listener.onClipChipPress();
            confirmClear();
        });
        header.addView(clear, new LayoutParams(Ui.dp(context, 44), topBarHeight));
        // 고정 항목 분리를 쓰면 두 페이지 칩이 헤더 정중앙에 놓인다 (위에 겹쳐 둔다).
        headerWrap = new FrameLayout(context);
        headerWrap.addView(header, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        addView(headerWrap, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, topBarHeight));

        // 모두 지우기 확인: 따로 창(대화상자)을 띄우지 않고 맨 위 줄을 확인 줄로 바꾼다.
        // 키보드 창에 붙인 대화상자는 뜨는 순간 포커스가 옮겨 가면서 시스템이 키보드를 닫아 버리는 일이 있었다.
        confirmRow = new LinearLayout(context);
        confirmRow.setGravity(Gravity.CENTER_VERTICAL);
        confirmRow.setPadding(Ui.dp(context, 14), 0, Ui.dp(context, 8), 0);
        TextView ask = new TextView(context);
        ask.setText(L.t("고정하지 않은 기록을 모두 지울까요?", "Delete all unpinned items?"));
        ask.setTextColor(theme.text);
        ask.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        ask.setMaxLines(2);
        ask.setEllipsize(TextUtils.TruncateAt.END);
        confirmRow.addView(ask, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView cancel = Ui.chipButton(context, L.t("취소", "Cancel"), theme.text, theme.functionKey, topBarHeight);
        Neu.apply(cancel, theme, theme.functionKey, Ui.chipRadius(context));
        Ui.metroBare(cancel, theme.keyPressed);   // Metro: 바탕 없이 글자만 (지우기는 강조색 그대로)
        cancel.setOnClickListener(v -> {
            listener.onClipChipPress();
            closeConfirm();
        });
        confirmRow.addView(cancel);
        TextView ok = Ui.chipButton(context, L.t("지우기", "Delete"), theme.onAccentChip(theme.onAccent), theme.accent,
                topBarHeight);
        Neu.apply(ok, theme, theme.accent, Ui.chipRadius(context));
        ok.setOnClickListener(v -> {
            listener.onClipChipPress();
            closeConfirm();
            listener.onClipClear();
        });
        confirmRow.addView(ok);
        confirmRow.setVisibility(GONE);
        addView(confirmRow, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, topBarHeight));

        // 고정 항목 순서 변경: 지우기 확인처럼 맨 위 줄을 안내와 취소·완료 버튼으로 바꾼다.
        reorderRow = new LinearLayout(context);
        reorderRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView guide = new TextView(context);
        guide.setText(L.t("길게 누르고 드래그해 순서 변경", "Long-press and drag to reorder"));
        guide.setTextColor(theme.text);
        guide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        guide.setMaxLines(2);
        guide.setEllipsize(TextUtils.TruncateAt.END);
        reorderRow.addView(guide, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView undo = Ui.chipButton(context, L.t("취소", "Cancel"), theme.text, theme.functionKey, topBarHeight);
        Neu.apply(undo, theme, theme.functionKey, Ui.chipRadius(context));
        Ui.metroBare(undo, theme.keyPressed);
        undo.setOnClickListener(v -> {
            listener.onClipChipPress();
            endReorder(false);
        });
        reorderRow.addView(undo);
        TextView done = Ui.chipButton(context, L.t("완료", "Done"), theme.onAccentChip(theme.onAccent), theme.accent,
                topBarHeight);
        Neu.apply(done, theme, theme.accent, Ui.chipRadius(context));
        done.setOnClickListener(v -> {
            listener.onClipChipPress();
            endReorder(true);
        });
        reorderRow.addView(done);
        reorderRow.setVisibility(GONE);
        addView(reorderRow, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, topBarHeight));

        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        list = newList(context);
        scroll.addView(list, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // 고정 항목 분리: 왼쪽 페이지는 일반 항목(list), 오른쪽 페이지는 고정 항목(pinList). 위의 두 글자로 어느 쪽인지 보이고 눌러 넘길 수 있다.
        tabs = new LinearLayout(context);
        tabs.setGravity(Gravity.CENTER);
        tabPinned = tab(context, Icons.PIN, L.t("고정 항목", "Pinned"), 0, topBarHeight);
        tabNormal = tab(context, Icons.CLIPBOARD, L.t("기록", "History"), 1, topBarHeight);
        tabs.addView(tabPinned, new LayoutParams(Ui.dp(context, 44), topBarHeight));
        tabs.addView(tabNormal, new LayoutParams(Ui.dp(context, 44), topBarHeight));
        tabs.setVisibility(GONE);
        headerWrap.addView(tabs, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        // 이모지 탭 전환과 같은 방식: 미는 동안 옆 페이지가 붙어서 따라오고, 놓으면 넘기거나 제자리로 돌아간다.
        pager = new PageSwipe(context);
        ScrollView normalScroll = new ScrollView(context);
        normalScroll.setVerticalScrollBarEnabled(false);
        pinScroll = new ScrollView(context);
        pinScroll.setVerticalScrollBarEnabled(false);
        pinList = newList(context);
        pinListRef = pinList;
        pinScroll.addView(pinList, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        pager.setPages(pinScroll, normalScroll);
        pager.setVisibility(GONE);
        // 일반 항목 목록은 분리했을 때 왼쪽 페이지에 들어간다 (list를 두 곳에 두지 않고 부모를 옮긴다).
        normalPage = normalScroll;
        View.OnScrollChangeListener changed = (v, x, y, oldX, oldY) -> scheduleThumbnails();
        scroll.setOnScrollChangeListener(changed);
        normalPage.setOnScrollChangeListener(changed);
        pinScroll.setOnScrollChangeListener(changed);
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(pager, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private final ScrollView normalPage;
    private View pinListRef;

    private LinearLayout newList(Context context) {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(VERTICAL);
        l.setClipChildren(false);   // 끌거나 자리를 옮기는 카드가 줄 밖으로 나가도 잘리지 않게
        int p = Ui.dp(context, 8);
        l.setPadding(p, 0, p, p);
        return l;
    }

    /** 페이지 버튼: 도구 막대 버튼과 같은 모양의 아이콘 칩. 지금 페이지는 강조색 칩이다. */
    private IconButton tab(Context context, int icon, String description, int page, int barHeight) {
        IconButton t = new IconButton(context, icon, theme.text, theme.keyPressed, description);
        t.setToolbarStyle(theme, barHeight);
        t.setOnClickListener(v -> {
            listener.onClipChipPress();
            pager.goTo(page);
        });
        return t;
    }

    /** 지금 보이는 페이지의 버튼만 강조색 칩으로 보인다. */
    private void updateTabs() {
        updateTabs(pager.page());
    }

    private void updateTabs(int page) {
        boolean normal = page == 1;
        styleTab(tabNormal, normal);
        styleTab(tabPinned, !normal);
    }

    private void styleTab(IconButton t, boolean on) {
        if (on) t.setToolbarStyle(theme, barHeight, theme.active, theme.onAccentChip(theme.onActive));
        else t.setToolbarStyle(theme, barHeight);
    }

    /**
     * 두 페이지(일반·고정)를 좌우로 넘기는 틀. 이모지 탭 전환(EmojiPanel.SwipeFrame)과 같은 방식이다:
     * 가로로 미는 손짓을 가로채 지금 페이지를 손가락을 따라 옮기고 그 옆에 다른 페이지를 붙여 함께 움직이며,
     * 놓을 때 폭의 1/4 넘게 밀었거나 빠르게 튕겼으면 넘기고 아니면 제자리로 돌린다.
     * 세로로 미는 손짓(목록 스크롤)과 항목 누르기는 그대로 목록이 받는다.
     */
    private final class PageSwipe extends FrameLayout {
        private final int slop;
        private final float minFling;
        private android.view.VelocityTracker velocity;
        private View[] pages;
        private int cur;
        private float downX, downY;
        private boolean dragging, animating;

        PageSwipe(Context context) {
            super(context);
            android.view.ViewConfiguration vc = android.view.ViewConfiguration.get(context);
            slop = vc.getScaledTouchSlop();
            minFling = vc.getScaledMinimumFlingVelocity() * 4f;
        }

        void setPages(View first, View second) {
            pages = new View[]{first, second};
            for (View v : pages) {
                addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
            }
            reset();
        }

        int page() {
            return cur;
        }

        /** 첫 페이지로 돌아가 진행 중인 움직임을 멈춘다. */
        void reset() {
            reset(1);
        }

        void reset(int first) {
            for (View v : pages) {
                v.animate().cancel();
                v.setTranslationX(0f);
            }
            animating = false;
            dragging = false;
            cur = first;
            pages[first].setVisibility(VISIBLE);
            pages[1 - first].setVisibility(GONE);
        }

        /** 버튼으로 그 페이지로 넘긴다. */
        void goTo(int target) {
            if (target == cur || animating || getWidth() == 0) return;
            View to = pages[target];
            int dir = target > cur ? 1 : -1;
            to.setVisibility(VISIBLE);
            to.setTranslationX(dir * getWidth());
            animating = true;
            // Metro: 누른 버튼은 누르는 동안 강조색으로 덮이므로, 넘기기가 끝난 뒤에 강조색 칩으로 바꾸면 손을 뗄 때 덮개가
            // 페이드아웃되었다가 다시 강조색이 나타난다. 누르자마자 바꿔 두면 강조색이 끊기지 않고 이어진다.
            if (theme.metro) updateTabs(target);
            slide(-dir * getWidth(), 200, target);
        }

        @Override
        public boolean onInterceptTouchEvent(android.view.MotionEvent ev) {
            track(ev);
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    dragging = false;
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (!dragging) startDragIfHorizontal(ev);
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    if (!dragging) recycleTracker();
                    break;
                default:
                    break;
            }
            return dragging;
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent ev) {
            track(ev);
            switch (ev.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = ev.getX();
                    downY = ev.getY();
                    dragging = false;
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (!dragging) startDragIfHorizontal(ev);
                    if (dragging) drag(ev.getX() - downX);
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    if (dragging) finish(ev.getX() - downX);
                    dragging = false;
                    recycleTracker();
                    return true;
                case android.view.MotionEvent.ACTION_CANCEL:
                    if (dragging) slide(0, 160, cur);
                    dragging = false;
                    recycleTracker();
                    return true;
                default:
                    return true;
            }
        }

        private void startDragIfHorizontal(android.view.MotionEvent ev) {
            float dx = ev.getX() - downX, dy = ev.getY() - downY;
            if (reordering || animating || Math.abs(dx) < slop || Math.abs(dx) < Math.abs(dy) * 1.5f) return;
            dragging = true;
            downX = ev.getX();   // 문턱만큼 튀지 않게 여기서부터 따라간다
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
        }

        /** 손가락을 따라 옮긴다. 넘어갈 곳이 없는 쪽(첫 페이지에서 오른쪽, 둘째에서 왼쪽)으로는 조금만 따라온다. */
        private void drag(float dx) {
            int other = 1 - cur;
            boolean toOther = cur == 0 ? dx < 0 : dx > 0;
            if (!toOther) {
                pages[other].setVisibility(GONE);
                pages[cur].setTranslationX(dx * 0.25f);
                return;
            }
            int dir = cur == 0 ? 1 : -1;
            pages[other].setVisibility(VISIBLE);
            pages[cur].setTranslationX(dx);
            pages[other].setTranslationX(dx + dir * getWidth());
        }

        private void finish(float dx) {
            float vx = 0;
            if (velocity != null) {
                velocity.computeCurrentVelocity(1000);
                vx = velocity.getXVelocity();
            }
            // +1이면 다음(왼쪽으로 밀었다), -1이면 이전, 0이면 제자리
            int dir = dx < -getWidth() / 4f || (vx < -minFling && dx < 0) ? 1
                    : dx > getWidth() / 4f || (vx > minFling && dx > 0) ? -1 : 0;
            int next = cur + dir;
            if (dir == 0 || next < 0 || next > 1) {
                slide(0, 160, cur);
                return;
            }
            animating = true;
            slide(-dir * getWidth(), 200, next);
        }

        /** 지금 페이지를 x로 옮기고(옆 페이지는 그 옆에 붙여) 끝나면 target 페이지만 보이게 한다. */
        private void slide(float to, long ms, int target) {
            animating = true;
            int other = 1 - cur;
            int dir = cur == 0 ? 1 : -1;
            View now = pages[cur], side = pages[other];
            now.animate().cancel();
            side.animate().cancel();
            if (target != cur || side.getVisibility() == VISIBLE) {
                side.animate().translationX(to + dir * getWidth()).setDuration(ms)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
            now.animate().translationX(to).setDuration(ms).setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> {
                        cur = target;
                        for (int i = 0; i < 2; i++) {
                            pages[i].setTranslationX(0f);
                            pages[i].setVisibility(i == cur ? VISIBLE : GONE);
                        }
                        animating = false;
                        updateTabs();
                    }).start();
        }

        private void track(android.view.MotionEvent ev) {
            if (velocity == null) velocity = android.view.VelocityTracker.obtain();
            velocity.addMovement(ev);
        }

        private void recycleTracker() {
            if (velocity != null) {
                velocity.recycle();
                velocity = null;
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            recycleTracker();
            if (pages != null) reset();
        }
    }

    /** 고정 항목을 따로 한 페이지에 모을지 ('고정 항목 분리'). 다음 show()부터 적용된다. */
    public void setSplitPinned(boolean on) {
        layoutDirty |= splitPinned != on;
        splitPinned = on;
    }

    /** 팝업에 '서식을 유지하며 붙여넣기'를 보일지. 번역할 글을 고르는 중에는 서식이 쓰이지 않으므로 끈다. 다음 show()부터 적용된다. */
    public void setFormattedPaste(boolean on) {
        layoutDirty |= formattedPaste != on;
        formattedPaste = on;
    }

    /** 아래 안내 글에 보일 한도 (클립보드 고급 설정). */
    public void setLimits(int items, int images, int expireHours, int pinned) {
        layoutDirty |= maxItems != items || maxImages != images || this.expireHours != expireHours
                || maxPinned != pinned;
        maxItems = items;
        maxImages = images;
        this.expireHours = expireHours;
        maxPinned = pinned;
    }

    /**
     * 키보드의 여백 설정을 따른다. 맨 위 줄(뒤로 가기·제목·모두 지우기, 지우기 확인 줄)은 도구 막대처럼 좌우 여백
     * (barLeft·barRight)만큼, 항목 카드는 자판 키의 가장자리(keyLeft·keyRight)에 맞춘다.
     * 카드 목록 위는 자판 위 여백(top)만큼, 아래는 자판 아래 여백(bottom)만큼 띄운다.
     */
    public void setInsets(int barLeft, int barRight, int keyLeft, int top, int keyRight, int bottom) {
        header.setPadding(barLeft, 0, barRight, 0);
        // 확인 줄의 글은 뒤로 가기 칩 자리만큼 들여 쓴다.
        confirmRow.setPadding(barLeft + Ui.dp(getContext(), 10), 0, barRight, 0);
        reorderRow.setPadding(barLeft + Ui.dp(getContext(), 10), 0, barRight, 0);
        list.setPadding(keyLeft, top, keyRight, bottom);
        pinList.setPadding(keyLeft, top, keyRight, bottom);
    }

    /**
     * @param enabled 설정에서 기록 저장이 켜져 있는지
     * @param current 지금 클립보드에 있는 텍스트 (기록을 끈 경우에도 보여 준다)
     */
    public void show(List<ClipboardHistory.Item> items, boolean enabled, String current) {
        if (reordering) {   // 순서를 바꾸는 중에는 카드를 바꾸지 않고, 끝난 뒤에 그린다
            pendingShow = true;
            pendingItems = items;
            pendingEnabled = enabled;
            pendingCurrent = current;
            return;
        }
        // History snapshots reuse immutable Item instances until a change.
        if (!layoutDirty && !animateNext && shownEnabled == enabled && shownItems.equals(items)
                && (enabled || TextUtils.equals(shownCurrent, current))) {
            for (ThumbView img : imageCards.values()) img.failed = false;
            scheduleThumbnails();
            return;
        }
        render(items, enabled, current);
    }

    private void render(List<ClipboardHistory.Item> items, boolean enabled, String current) {
        dismissMenu();   // 팝업이 가리키던 카드가 바뀐다
        layoutDirty = false;
        shownItems = items;
        shownEnabled = enabled;
        shownCurrent = current;
        pinnedCards.clear();
        pinnedItems.clear();
        pinnedHost = null;
        Map<String, int[]> before = new HashMap<>();
        if (animateNext) {
            for (View card : cards()) {
                int[] at = position(card);
                // 아직 움직이는 중인 카드(방금 끌어 놓은 것 등)는 보이는 자리에서 이어 간다.
                at[0] += Math.round(card.getTranslationX());
                at[1] += Math.round(card.getTranslationY());
                before.put((String) card.getTag(), at);
            }
        }
        animateNext = false;
        boolean split = splitPinned && enabled && !items.isEmpty();
        setSplit(split);
        list.removeAllViews();
        pinList.removeAllViews();
        imageCards.clear();
        if (!thumbs.isEmpty()) {
            Set<String> shown = new HashSet<>();
            for (ClipboardHistory.Item item : items) if (item.isImage()) shown.add(item.text);
            thumbs.keySet().retainAll(shown);
        }
        clear.setVisibility(enabled && !items.isEmpty() ? VISIBLE : GONE);
        if (!enabled || items.isEmpty()) closeConfirm();   // 지울 것이 없어졌으면 확인 줄도 닫는다
        if (!enabled) {
            if (current != null && !current.isEmpty()) {
                View card = itemView(current, null);
                LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = Ui.dp(getContext(), GAP_DP);
                list.addView(card, lp);
            }
            list.addView(note(L.t("클립보드 기록이 꺼져 있습니다. 설정에서 켤 수 있습니다.", "Clipboard history is off. You can turn it on in settings.")));
            return;
        }
        if (items.isEmpty()) {
            list.addView(note(L.t("복사하거나 잘라낸 텍스트와 이미지가 여기에 모입니다.\n누르면 바로 붙여넣습니다.", "Text and images you copy or cut are collected here.\nTap one to paste it.")));
            return;
        }
        List<ClipboardHistory.Item> pinned = new java.util.ArrayList<>(), normal = new java.util.ArrayList<>();
        for (ClipboardHistory.Item it : items) (it.pinned ? pinned : normal).add(it);
        if (split) {
            addGrid(list, normal);
            if (normal.isEmpty()) list.addView(note(L.t("고정하지 않은 항목이 없습니다.", "No unpinned items.")));
            pinnedCards.addAll(addGrid(pinList, pinned));
            pinnedHost = pinList;
            if (pinned.isEmpty()) pinList.addView(note(L.t("고정한 항목이 여기에 모입니다.\n항목의 핀 버튼으로 고정할 수 있습니다.", "Pinned items are collected here.\nTap an item's pin button to pin it.")));
        } else {
            // 고정 항목을 위에 모으고, 분리선으로 일반 항목과 구분한다.
            pinnedCards.addAll(addGrid(list, pinned));
            pinnedHost = list;
            if (!pinned.isEmpty() && !normal.isEmpty()) list.addView(divider());
            addGrid(list, normal);
        }
        pinnedItems.addAll(pinned);
        for (int i = 0; i < pinnedCards.size(); i++) {
            View card = pinnedCards.get(i);
            ClipboardHistory.Item item = pinned.get(i);
            if (reordering) card.setOnLongClickListener(v -> startDrag(card, item));
            else setMenu(card, item.text, item, pinned.size() >= 2);
        }
        if (!before.isEmpty()) animateMoves(before);
        String footer = L.t("클립보드 항목은 최대 " + maxItems + "개(이미지 " + maxImages
                + "개)까지 저장되며, " + expireHours + "시간 후 삭제됩니다. 핀 버튼으로 " + maxPinned
                + "개까지 고정할 수 있고, 고정 항목은 길게 눌러 순서를 바꿀 수 있습니다. "
                + "서식이 있는 항목은 길게 눌러 서식을 유지하며 붙여넣을 수 있습니다.",
                "The clipboard keeps up to " + maxItems + " items (" + maxImages
                + " images), deleted after " + expireHours + (expireHours == 1 ? " hour" : " hours") + ". Pin up to " + maxPinned
                + " items with the pin button, and long-press a pinned item to reorder pinned items. "
                + "Long-press an item with formatting to paste it with formatting.");
        list.addView(note(footer));
        if (split) pinList.addView(note(footer));
    }

    /** 분리 여부에 따라 보이는 스크롤을 바꾸고, 일반 항목 목록을 그 안으로 옮긴다. */
    private void setSplit(boolean split) {
        if (split == splitShown && (list.getParent() != null)) return;
        splitShown = split;
        if (list.getParent() instanceof ViewGroup) ((ViewGroup) list.getParent()).removeView(list);
        ViewGroup host = split ? normalPage : scroll;
        host.addView(list, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setVisibility(split ? GONE : VISIBLE);
        pager.setVisibility(split ? VISIBLE : GONE);
        tabs.setVisibility(split ? VISIBLE : GONE);
        title.setVisibility(split ? INVISIBLE : VISIBLE);   // 두 칩이 헤더 가운데에 오므로 '클립보드' 글자는 감춘다
        if (split) {
            pager.reset();
            updateTabs();
        }
    }

    /** 항목들을 한 줄에 columns() 칸씩 놓는다. 한 줄의 항목은 높이를 맞춘다. 만든 카드를 항목 순서대로 돌려준다. */
    private List<View> addGrid(LinearLayout target, List<ClipboardHistory.Item> items) {
        Context c = getContext();
        int gap = Ui.dp(c, GAP_DP);
        int cols = columns();
        List<View> cards = new java.util.ArrayList<>(items.size());
        for (int i = 0; i < items.size(); i += cols) {
            LinearLayout row = new LinearLayout(c);
            row.setBaselineAligned(false);
            row.setClipChildren(false);
            for (int k = i; k < i + cols; k++) {
                View card;
                if (k < items.size()) {
                    card = itemView(items.get(k).text, items.get(k));
                    cards.add(card);
                } else {
                    card = new View(c);
                }
                LayoutParams lp = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (k > i) lp.leftMargin = gap;
                row.addView(card, lp);
            }
            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = gap;
            target.addView(row, lp);
        }
        return cards;
    }

    /** 고정 항목과 일반 항목 사이의 분리선. */
    private View divider() {
        Context c = getContext();
        View v = new View(c);
        v.setBackgroundColor((theme.hint & 0x00FFFFFF) | 0x80000000);
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(c, 1)));
        lp.topMargin = Ui.dp(c, GAP_DP + 4);
        lp.bottomMargin = Ui.dp(c, 4);
        v.setLayoutParams(lp);
        return v;
    }

    /** 한 줄의 칸 수: 화면 폭에 맞춰 칸 폭이 CELL_DP쯤 되도록 한다 (보통 휴대폰 세로 화면은 2칸, 가로 모드·대화면은 더 많이). */
    private int columns() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        return Math.max(2, Math.min(8, widthDp / CELL_DP));
    }

    /** 기록 항목 카드들 (각 줄 안에 있다. 안내 문구와 빈자리는 빼고). */
    private List<View> cards() {
        List<View> out = new java.util.ArrayList<>();
        for (LinearLayout l : new LinearLayout[]{list, pinList}) {
            for (int i = 0; i < l.getChildCount(); i++) {
                View child = l.getChildAt(i);
                if (!(child instanceof LinearLayout) || child.getTag() != null) continue;
                ViewGroup row = (ViewGroup) child;
                for (int k = 0; k < row.getChildCount(); k++) {
                    if (row.getChildAt(k).getTag() instanceof String) out.add(row.getChildAt(k));
                }
            }
        }
        return out;
    }

    /** 목록 안에서 카드의 자리 (줄의 자리 + 줄 안의 자리). */
    private int[] position(View card) {
        View row = (View) card.getParent();
        int page = row.getParent() == pinListRef ? 1 : 0;   // 페이지가 바뀐 항목은 미끄러지지 않고 서서히 나타난다
        return new int[]{row.getLeft() + card.getLeft(), row.getTop() + card.getTop(), page};
    }

    /** 항목이 원래 자리에서 새 자리로 짧게 미끄러지게 한다 (옆 칸·윗줄로도). 원래 없던 항목은 서서히 나타난다. */
    private void animateMoves(Map<String, int[]> before) {
        list.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                list.getViewTreeObserver().removeOnPreDrawListener(this);
                for (View card : cards()) {
                    int[] old = before.get((String) card.getTag());
                    int[] now = position(card);
                    if (old == null || old[2] != now[2]) {
                        card.setAlpha(0f);
                        card.animate().alpha(1f).setDuration(MOVE_MS).start();
                    } else if (old[0] != now[0] || old[1] != now[1]) {
                        card.setTranslationX(old[0] - now[0]);
                        card.setTranslationY(old[1] - now[1]);
                        card.animate().translationX(0f).translationY(0f).setDuration(MOVE_MS)
                                .setInterpolator(new DecelerateInterpolator()).start();
                    }
                }
                return true;
            }
        });
    }

    /** 항목 카드: 위에 내용(텍스트 또는 이미지), 아래 오른쪽에 고정·삭제 버튼. */
    private View itemView(String text, ClipboardHistory.Item item) {
        Context c = getContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(VERTICAL);
        card.setBackground(Ui.keyPress(theme.keyPressed, Ui.round(theme.key, Ui.dp(c, 10)), Ui.dp(c, 10)));
        int p = Ui.dp(c, 10);
        card.setPadding(p, p, p, item == null ? p : 0);
        if (item != null && item.isImage()) {
            card.addView(imageView(item), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            if (!reordering) card.setOnClickListener(v -> listener.onClipPasteImage(item));
        } else {
            TextView t = new TextView(c);
            t.setText(text.length() > 400 ? text.substring(0, 400) : text);
            t.setTextColor(theme.text);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP);
            t.setMaxLines(MAX_LINES);
            t.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(t, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            if (!reordering) {
                card.setOnClickListener(v -> listener.onClipPaste(text));
                if (item == null || !item.pinned) setMenu(card, text, item, false);
            }
        }
        if (reordering && !item.pinned) card.setAlpha(0.4f);   // 순서를 바꾸는 동안에는 고정 항목만 쓸 수 있다
        if (item != null) {
            card.setTag(item.key());   // 다시 그릴 때 같은 항목을 찾아 움직임을 이어 준다
            LinearLayout bar = new LinearLayout(c);
            bar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            if (reordering) bar.setVisibility(INVISIBLE);   // 자리는 남겨 카드 크기가 바뀌지 않게
            LayoutParams barLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            barLp.rightMargin = -Ui.dp(c, 6);   // 버튼 안쪽 여백만큼 카드 오른쪽 끝에 붙인다
            card.addView(bar, barLp);
            // 고정 / 삭제 버튼 (고정된 항목의 핀은 강조색)
            IconButton pin = new IconButton(c, item.pinned ? Icons.PIN_FILLED : Icons.PIN, theme.active, theme.keyPressed,
                    item.pinned ? L.t("고정 해제", "Unpin") : L.t("고정", "Pin"));
            pin.setOnClickListener(v -> {
                animateNext = true;
                listener.onClipPin(item, !item.pinned);
            });
            bar.addView(pin, new LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)));
            // 아이콘만 있는 버튼: 핀은 강조 색(고정 여부는 채워졌는지로 구분), 삭제는 붉은색
            IconButton trash = new IconButton(c, Icons.TRASH, Ui.danger(theme.dark), theme.keyPressed, L.t("지우기", "Delete"));
            trash.setOnClickListener(v -> {
                animateNext = true;
                listener.onClipDelete(item);
            });
            bar.addView(trash, new LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)));
        }
        return card;
    }

    /** 이미지 미리보기. 읽어 둔 것이 없으면 자리를 잡아 두고 백그라운드에서 읽어 채운다. */
    private View imageView(ClipboardHistory.Item item) {
        Context c = getContext();
        FrameLayout box = new FrameLayout(c);
        ThumbView img = new ThumbView(c, maxContentHeight(), Ui.dp(c, 56), item);
        imageCards.put(item.text, img);
        img.setContentDescription(L.t("복사한 이미지", "Copied image"));
        int r = Ui.dp(c, 6);
        img.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        img.setClipToOutline(true);
        box.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        Bitmap cached = thumbs.get(item.text);
        if (cached != null) img.setImageBitmap(cached);
        return box;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        scheduleThumbnails();
    }

    private void scheduleThumbnails() {
        if (updatePosted || imageCards.isEmpty() || !isShown()) return;
        updatePosted = true;
        postOnAnimation(updateThumbnails);
    }

    // Keep a row of slack above and below each viewport. Dropping the pixels
    // preserves the measured aspect ratio so the scroll position stays stable.
    private final Runnable updateThumbnails = this::updateThumbnailWindow;

    private void updateThumbnailWindow() {
        updatePosted = false;
        if (!isShown()) return;
        for (ThumbView img : imageCards.values()) {
            LinearLayout host = splitShown && img.item.pinned ? pinList : list;
            ScrollView viewport = (ScrollView) host.getParent();
            if (viewport == null || viewport.getVisibility() != VISIBLE || viewport.getHeight() == 0
                    || !img.isLaidOut()) continue;
            img.getDrawingRect(cardBounds);
            host.offsetDescendantRectToMyCoords(img, cardBounds);
            int y = viewport.getScrollY() - host.getTop();
            int extra = Math.max(img.emptyHeight, img.maxHeight);
            img.near = cardBounds.bottom >= y - extra && cardBounds.top <= y + viewport.getHeight() + extra;
            String id = img.item.text;
            if (!img.near) {
                if (thumbs.remove(id) != null) img.setImageDrawable(null);
            } else if (img.getDrawable() == null && !img.failed && loading.size() < 2 && loading.add(id)) {
                listener.onClipThumbnail(img.item, bitmap -> {
                    loading.remove(id);
                    scheduleThumbnails();
                    ThumbView target = imageCards.get(id);
                    if (target == null || !target.near || !isShown()) return;
                    target.failed = bitmap == null;
                    if (bitmap != null) {
                        thumbs.put(id, bitmap);
                        target.setImageBitmap(bitmap);
                    }
                });
            }
        }
    }

    /**
     * 이미지 미리보기 칸. 카드 너비를 가득 채우도록 이미지 비율대로 키우되, 높이는 카드 너비와 maxHeight(텍스트 4줄)를 넘지 않는다
     * (세로로 긴 이미지는 높이에 맞춰 줄고 가운데에 놓인다). 칸 크기가 이미지와 같아 둥근 모서리가 이미지에 딱 맞는다.
     */
    @SuppressLint("ViewConstructor")
    private static final class ThumbView extends ImageView {
        private final int maxHeight;
        private final int emptyHeight;

        final ClipboardHistory.Item item;
        boolean near, failed;
        private float ratio;

        ThumbView(Context context, int maxHeight, int emptyHeight, ClipboardHistory.Item item) {
            super(context);
            this.item = item;
            this.maxHeight = maxHeight;
            this.emptyHeight = emptyHeight;
            setScaleType(ScaleType.FIT_XY);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int avail = MeasureSpec.getSize(widthSpec);
            Drawable d = getDrawable();
            if (d != null && d.getIntrinsicWidth() > 0 && d.getIntrinsicHeight() > 0) {
                ratio = (float) d.getIntrinsicWidth() / d.getIntrinsicHeight();
            }
            if (ratio <= 0 || avail <= 0) {
                setMeasuredDimension(avail, emptyHeight);   // 읽는 동안 자리만 잡아 둔다
                return;
            }
            int h = Math.max(1, Math.min(Math.round(avail / ratio), Math.min(avail, maxHeight)));
            int w = Math.max(1, Math.min(avail, Math.round(h * ratio)));
            setMeasuredDimension(w, h);
        }
    }

    /**
     * 텍스트 MAX_LINES줄의 높이. 이미지 미리보기도 이보다 높아지지 않게 해 모든 항목의 높이를 맞춘다.
     * 한글은 대체 글꼴의 줄 간격이 기본 글꼴보다 커서, 글꼴 수치로 계산하지 않고 항목과 같은 TextView를 실제로 재어 구한다.
     */
    private int maxContentHeight() {
        if (maxContentHeight > 0) return maxContentHeight;
        TextView probe = new TextView(getContext());
        probe.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP);
        StringBuilder b = new StringBuilder("가");
        for (int i = 1; i < MAX_LINES; i++) b.append("\n가");
        probe.setText(b);
        int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        probe.measure(unspecified, unspecified);
        maxContentHeight = probe.getMeasuredHeight();
        return maxContentHeight;
    }

    private View note(String s) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextColor(theme.hint);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        t.setGravity(Gravity.CENTER);
        int p = Ui.dp(getContext(), 16);
        t.setPadding(p, p, p, p);
        return t;
    }

    /**
     * 열려 있는 것(지우기 확인 줄, 길게 눌러 띄운 팝업, 순서 변경 모드)을 모두 닫는다. 저장하지 않은 순서는 버린다.
     * 키보드가 숨겨지거나 패널이 사라질 때도 부른다.
     */
    public void dismissDialog() {
        closeConfirm();
        dismissMenu();
        endReorder(false);
    }

    /** 모두 지우기 확인 줄을 닫고 원래 맨 위 줄로 돌아간다. */
    private void closeConfirm() {
        if (confirmRow.getVisibility() != VISIBLE) return;
        confirmRow.setVisibility(GONE);
        headerWrap.setVisibility(VISIBLE);
    }

    // ---------------------------------------------------------------- 길게 눌러 뜨는 팝업

    /** 카드를 길게 누르면 할 수 있는 일을 고르는 팝업을 띄우게 한다. 할 수 있는 일이 없으면 그대로 둔다. */
    private void setMenu(View card, String text, ClipboardHistory.Item item, boolean canReorder) {
        String html = item == null ? null : item.html;
        boolean paste = formattedPaste && (item == null || !item.isImage()) && ClipFormat.isFormatted(text, html);
        if (!paste && !canReorder) return;
        card.setOnLongClickListener(v -> {
            LinearLayout box = new LinearLayout(getContext());
            box.setOrientation(VERTICAL);
            if (canReorder) box.addView(menuRow(L.t("고정 항목 순서 변경", "Reorder pinned items"), this::startReorder));
            if (paste) {
                box.addView(menuRow(L.t("서식을 유지하며 붙여넣기", "Paste with formatting"),
                        () -> listener.onClipPasteFormatted(text, html)));
            }
            return showMenu(card, box);   // 시스템이 길게 누르기 진동을 낸다
        });
    }

    private View menuRow(String label, Runnable action) {
        Context c = getContext();
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextColor(theme.text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine(true);
        t.setMinHeight(Ui.dp(c, 48));
        t.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        t.setBackground(Ui.keyPress(theme.keyPressed, null, Ui.dp(c, 8)));
        t.setLayoutParams(new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        t.setOnClickListener(v -> {
            dismissMenu();
            listener.onClipChipPress();
            action.run();
        });
        return t;
    }

    /** 카드 가운데에 팝업을 띄운다. 패널 밖으로 나가지 않게 자리를 맞춘다. */
    private boolean showMenu(View card, LinearLayout box) {
        Context c = getContext();
        dismissMenu();
        int p = Ui.dp(c, 4);
        box.setPadding(p, p, p, p);
        box.setBackground(Ui.round(theme.popup, theme.metro ? 0 : Ui.dp(c, 12)));
        box.setElevation(theme.metro ? 0 : Ui.dp(c, 6));   // Metro에는 그림자가 없다
        int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        box.measure(unspecified, unspecified);
        int w = box.getMeasuredWidth(), h = box.getMeasuredHeight();
        PopupWindow pw = new PopupWindow(box, w, h, false);   // 포커스를 가져가면 입력이 끊긴다
        pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        pw.setElevation(theme.metro ? 0 : Ui.dp(c, 6));
        pw.setClippingEnabled(false);
        getLocationInWindow(locA);
        card.getLocationInWindow(locB);
        int cardX = locB[0] - locA[0], cardY = locB[1] - locA[1], edge = Ui.dp(c, 8);
        int x = Math.max(edge, Math.min(getWidth() - w - edge, cardX + (card.getWidth() - w) / 2));
        int y = Math.max(edge, Math.min(getHeight() - h - edge, cardY + (card.getHeight() - h) / 2));
        try {
            pw.showAsDropDown(card, x - cardX, y - cardY - card.getHeight());
        } catch (RuntimeException e) {
            return false;
        }
        menu = pw;
        return true;
    }

    private void dismissMenu() {
        if (menu == null) return;
        menu.dismiss();
        menu = null;
    }

    // ---------------------------------------------------------------- 고정 항목 순서 변경 모드

    /** 순서를 바꾸는 동안 한 번 옮긴 것 ({@link Listener#onClipMovePinned}의 인자). */
    private static final class Move {
        final ClipboardHistory.Item item, after;
        final int to;

        Move(ClipboardHistory.Item item, ClipboardHistory.Item after, int to) {
            this.item = item;
            this.after = after;
            this.to = to;
        }
    }

    private void startReorder() {
        if (reordering || pinnedItems.size() < 2) return;
        closeConfirm();
        reordering = true;
        moves.clear();
        beforeReorder = shownItems;
        headerWrap.setVisibility(GONE);
        reorderRow.setVisibility(VISIBLE);
        render(shownItems, shownEnabled, shownCurrent);
    }

    /** 순서 변경 모드를 끝낸다. save면 옮긴 것을 저장하고, 아니면 원래 순서로 돌아간다. */
    private void endReorder(boolean save) {
        if (!reordering) return;
        cancelDrag(false);
        reordering = false;
        reorderRow.setVisibility(GONE);
        headerWrap.setVisibility(VISIBLE);
        // 그사이 새 목록이 왔으면 그 목록에 같은 옮기기를 한다 (저장할 때도 같은 결과가 된다).
        List<ClipboardHistory.Item> items = pendingShow ? pendingItems : beforeReorder;
        boolean enabled = pendingShow ? pendingEnabled : shownEnabled;
        String current = pendingShow ? pendingCurrent : shownCurrent;
        List<Move> done = save ? new java.util.ArrayList<>(moves) : java.util.Collections.emptyList();
        clearPending();
        moves.clear();
        beforeReorder = null;
        for (Move m : done) items = ClipboardHistory.withPinnedMoved(items, m.item, m.after, m.to);
        animateNext = isShown();
        render(items, enabled, current);
        for (Move m : done) listener.onClipMovePinned(m.item, m.after, m.to);
    }

    /** 키보드가 패널을 떼지 않고 숨기기만 해도(GONE) 팝업과 순서 변경을 끝낸다. 안 그러면 그 뒤의 show()가 계속 미뤄진다. */
    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (!isVisible) dismissDialog();
        else scheduleThumbnails();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(updateThumbnails);
        updatePosted = false;
        super.onDetachedFromWindow();
        dismissDialog();
        if (lastTouch != null) {
            lastTouch.recycle();
            lastTouch = null;
        }
    }

    /** 지우기 전에 맨 위 줄을 확인 줄로 바꾼다. */
    private void confirmClear() {
        headerWrap.setVisibility(GONE);
        confirmRow.setVisibility(VISIBLE);
    }

    // ---------------------------------------------------------------- 고정 항목 끌어 옮기기

    /**
     * 끄는 중의 상태. 끌기를 시작할 때 고정 카드들의 자리(칸)를 재어 두고, 끄는 카드의 가운데에서 가장 가까운 칸을
     * 새 자리로 삼는다. 다른 카드는 그 순서에 맞는 칸으로 미끄러져 비켜 준다. 좌표는 모두 pinnedHost 안의 좌표다.
     */
    private final class Drag {
        final View card;
        final ClipboardHistory.Item item;
        final LinearLayout host;
        final List<View> cards;
        final List<ClipboardHistory.Item> items;
        final int from;
        /** 각 카드 칸의 왼쪽 위와 크기 (끌기 시작할 때의 배치)와, 지금 각 카드가 가 있는 칸. */
        final int[] left, top, width, height, slot;
        final int pointerId;
        /** 끌기 시작할 때 손가락의 자리 (host 좌표)와 마지막 손가락 자리 (패널 좌표). */
        final float downX, downY;
        float lastX, lastY;
        int to;
        boolean scrolling;

        Drag(View card, ClipboardHistory.Item item, LinearLayout host, List<View> cards, List<ClipboardHistory.Item> items,
                int from, int pointerId, float panelX, float panelY) {
            this.card = card;
            this.item = item;
            this.host = host;
            this.cards = cards;
            this.items = items;
            this.from = from;
            this.to = from;
            this.pointerId = pointerId;
            int n = cards.size();
            left = new int[n];
            top = new int[n];
            width = new int[n];
            height = new int[n];
            slot = new int[n];
            for (int i = 0; i < n; i++) {
                slot[i] = i;
                View c = cards.get(i);
                View row = (View) c.getParent();
                left[i] = row.getLeft() + c.getLeft();
                top[i] = row.getTop() + c.getTop();
                width[i] = c.getWidth();
                height[i] = c.getHeight();
            }
            toHost(host, panelX, panelY);
            downX = hostPoint[0];
            downY = hostPoint[1];
            lastX = panelX;
            lastY = panelY;
        }

        /** 끄는 동안 i번째 카드가 들어갈 칸. */
        int slotOf(int i) {
            if (i == from) return to;
            if (from < to && i > from && i <= to) return i - 1;
            if (to < from && i >= to && i < from) return i + 1;
            return i;
        }

        /** 놓은 자리의 바로 앞 항목 (맨 앞에 놓았으면 null). */
        ClipboardHistory.Item after() {
            if (to == 0) return null;
            int before = to > from ? to : to - 1;   // 새 순서에서 to-1번째에 오는 원래 항목
            return items.get(before);
        }
    }

    /** 좌표 계산에 쓰는 배열 (손가락이 움직일 때마다 새로 만들지 않는다). */
    private final int[] locA = new int[2], locB = new int[2];
    private final float[] hostPoint = new float[2];

    /** 패널 좌표를 host(고정 항목 목록) 안의 좌표로 바꿔 hostPoint에 둔다. 스크롤한 만큼도 반영된다. */
    private void toHost(View host, float x, float y) {
        getLocationInWindow(locA);
        host.getLocationInWindow(locB);
        hostPoint[0] = x + locA[0] - locB[0];
        hostPoint[1] = y + locA[1] - locB[1];
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            if (drag != null) cancelDrag(true);   // 놓친 끝 (드물다)
            swallowTouch = menu != null;   // 팝업 밖을 눌렀다: 팝업만 닫는다
            dismissMenu();
        }
        if (swallowTouch) return true;
        if (drag != null) {
            onDragTouch(ev);
            return true;
        }
        if (lastTouch != null) {
            lastTouch.recycle();
            lastTouch = null;
        }
        if (reordering) lastTouch = MotionEvent.obtain(ev);   // 끌 수 있을 때만 기억한다
        return super.dispatchTouchEvent(ev);
    }

    /** 순서 변경 모드에서 고정 카드를 길게 눌렀다: 카드를 들어 올리고, 이 손짓의 나머지 이벤트는 패널이 직접 받아 끈다. */
    private boolean startDrag(View card, ClipboardHistory.Item item) {
        if (drag != null || lastTouch == null || pinnedHost == null || !card.isAttachedToWindow()) return false;
        int from = pinnedCards.indexOf(card);
        if (from < 0 || pinnedCards.size() < 2 || card.getWidth() == 0) return false;
        // 카드 위에 있는 손가락을 찾는다 (여러 손가락이면 그 카드를 누른 손가락).
        int[] a = new int[2], b = new int[2];
        getLocationInWindow(a);
        card.getLocationInWindow(b);
        int index = 0;
        for (int i = 0; i < lastTouch.getPointerCount(); i++) {
            float x = lastTouch.getX(i) + a[0] - b[0], y = lastTouch.getY(i) + a[1] - b[1];
            if (x >= 0 && y >= 0 && x < card.getWidth() && y < card.getHeight()) {
                index = i;
                break;
            }
        }
        int action = lastTouch.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) return false;
        drag = new Drag(card, item, pinnedHost, new java.util.ArrayList<>(pinnedCards),
                new java.util.ArrayList<>(pinnedItems), from,
                lastTouch.getPointerId(index), lastTouch.getX(index), lastTouch.getY(index));
        // 아래 뷰들(카드의 눌림 표시, 스크롤, 페이지 넘기기)의 손짓을 끝내고, 위쪽이 이 손짓을 가로채지 않게 한다.
        MotionEvent cancel = MotionEvent.obtain(lastTouch);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cancel);
        cancel.recycle();
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        // 들어 올린 카드가 다른 줄의 카드보다 위에 그려지게 줄과 카드를 함께 띄운다.
        float z = Ui.dp(getContext(), 8);
        ((View) card.getParent()).setTranslationZ(z);
        card.animate().cancel();
        card.animate().scaleX(1.05f).scaleY(1.05f).translationZ(z).setDuration(SHIFT_MS).start();
        card.setAlpha(0.95f);
        return true;   // 시스템이 길게 누르기 진동을 낸다
    }

    private void onDragTouch(MotionEvent ev) {
        Drag d = drag;
        int index = ev.findPointerIndex(d.pointerId);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (index < 0) return;
                d.lastX = ev.getX(index);
                d.lastY = ev.getY(index);
                follow();
                autoScroll();
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (ev.getPointerId(ev.getActionIndex()) == d.pointerId) drop();
                break;
            case MotionEvent.ACTION_UP:
                if (index >= 0) {
                    d.lastX = ev.getX(index);
                    d.lastY = ev.getY(index);
                    follow();
                }
                drop();
                break;
            case MotionEvent.ACTION_CANCEL:
                cancelDrag(true);
                break;
            default:
                break;
        }
    }

    /** 카드를 손가락 자리로 옮기고, 카드 가운데에 가장 가까운 칸이 바뀌었으면 다른 카드들을 비켜 준다. */
    private void follow() {
        Drag d = drag;
        toHost(d.host, d.lastX, d.lastY);
        float tx = hostPoint[0] - d.downX, ty = hostPoint[1] - d.downY;
        d.card.setTranslationX(tx);
        d.card.setTranslationY(ty);
        float cx = d.left[d.from] + d.width[d.from] / 2f + tx, cy = d.top[d.from] + d.height[d.from] / 2f + ty;
        int best = d.to;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < d.cards.size(); i++) {
            float dx = d.left[i] + d.width[i] / 2f - cx, dy = d.top[i] + d.height[i] / 2f - cy;
            float dist = dx * dx + dy * dy;
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        if (best == d.to) return;
        d.to = best;
        for (int i = 0; i < d.cards.size(); i++) {
            if (i == d.from) continue;
            int slot = d.slotOf(i);
            if (slot == d.slot[i]) continue;   // 자리가 그대로인 카드는 움직임을 다시 시작하지 않는다
            d.slot[i] = slot;
            View c = d.cards.get(i);
            c.animate().translationX(d.left[slot] - d.left[i]).translationY(d.top[slot] - d.top[i])
                    .setDuration(SHIFT_MS).setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    /** 손가락이 목록 위·아래 가장자리에 있으면 그쪽으로 스크롤한다 (고정 항목이 화면보다 많을 때). */
    private final Runnable scrollStep = new Runnable() {
        @Override
        public void run() {
            Drag d = drag;
            if (d == null) return;
            d.scrolling = false;
            if (!(d.host.getParent() instanceof ScrollView)) return;
            ScrollView sv = (ScrollView) d.host.getParent();
            getLocationInWindow(locA);
            sv.getLocationInWindow(locB);
            float y = d.lastY + locA[1] - locB[1];
            int zone = Math.min(Ui.dp(getContext(), 48), sv.getHeight() / 4);
            int max = Ui.dp(getContext(), 14);
            int dy = 0;
            if (y < zone) dy = -Math.round(max * Math.min(1f, (zone - y) / zone));
            else if (y > sv.getHeight() - zone) dy = Math.round(max * Math.min(1f, (y - sv.getHeight() + zone) / zone));
            if (dy == 0 || !sv.canScrollVertically(dy)) return;
            sv.scrollBy(0, dy);
            follow();
            d.scrolling = true;
            postOnAnimation(this);
        }
    };

    private void autoScroll() {
        if (drag != null && !drag.scrolling) scrollStep.run();
    }

    /** 놓았다: 자리가 바뀌었으면 새 순서로 다시 그린다. 저장은 완료를 누를 때 한다. */
    private void drop() {
        Drag d = drag;
        if (d == null) return;
        if (d.to == d.from) {
            cancelDrag(true);
            return;
        }
        removeCallbacks(scrollStep);
        drag = null;
        animateNext = true;   // 카드들이 지금 보이는 자리에서 새 자리로 이어서 움직인다
        ClipboardHistory.Item after = d.after();
        moves.add(new Move(d.item, after, d.to));
        render(ClipboardHistory.withPinnedMoved(shownItems, d.item, after, d.to), shownEnabled, shownCurrent);
    }

    /** 끌기를 그만두고 카드들을 제자리로 돌린다. */
    private void cancelDrag(boolean animate) {
        Drag d = drag;
        if (d == null) return;
        removeCallbacks(scrollStep);
        drag = null;
        View row = (View) d.card.getParent();
        d.card.setAlpha(1f);
        boolean animated = animate && d.card.isAttachedToWindow() && isShown();
        if (row != null && !animated) row.setTranslationZ(0f);
        for (View c : d.cards) {
            c.animate().cancel();
            if (animated) {
                android.view.ViewPropertyAnimator a = c.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
                        .translationZ(0f).setDuration(SHIFT_MS).setInterpolator(new DecelerateInterpolator());
                if (c == d.card && row != null) {
                    // 돌아가는 동안에도 다른 줄 위에 그려지게, 다 돌아간 뒤에 줄을 내린다 (그 줄에서 새로 끄는 중이면 두고).
                    a.withEndAction(() -> {
                        if (drag == null || drag.card.getParent() != row) row.setTranslationZ(0f);
                    });
                }
                a.start();
            } else {
                c.setTranslationX(0f);
                c.setTranslationY(0f);
                c.setScaleX(1f);
                c.setScaleY(1f);
                c.setTranslationZ(0f);
            }
        }
    }

    private void clearPending() {
        pendingShow = false;
        pendingItems = null;
        pendingCurrent = null;
    }
}
