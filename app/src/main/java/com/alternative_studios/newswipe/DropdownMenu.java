package com.alternative_studios.newswipe;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.Neu;
import com.alternative_studios.newswipe.ui.NeuUi;
import com.alternative_studios.newswipe.ui.Nothing;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.function.IntConsumer;
import java.util.function.ObjIntConsumer;

/**
 * 고르기를 대화상자 대신 누른 줄 위에 펼치는 드롭다운 목록 (맨 윗 항목이 누른 줄을 덮는다). 항목이 많아 화면에 다 들어가지 않으면
 * 화면 높이에 맞춘 상자 안에서 스크롤하고(스크롤 막대 없이), 고른 항목이 보이게 스크롤해 둔 채로 연다.
 * Metro는 항목 6개 높이까지만 펼치고 그 안에서 스크롤하며, 스크롤 막대를 늘 보인다.
 *
 * <ul>
 * <li>기본: Material 3 메뉴. 카드보다 한 단계 높은 면의 둥근 상자(16dp)가 그림자로 떠 있고, 누른 줄의 오른쪽 끝(지금 값
 *     자리)에 맞춰 80% 크기에서 커지며 나타나고(150ms 감속) 제자리에서 흐려지며 사라진다(100ms).
 *     고른 항목은 옅은 강조색 알약에 강조색 글자와 체크 표시, 기본값은 이름 아래 줄에 작은 '기본'.</li>
 * <li>Neumorphism: 바탕과 같은 색의 상자가 큰 그림자로 솟아오른다. 고른 항목은 안으로 들어간 홈, 누르는 동안의 항목도 들어간다.
 *     부드럽게 떠오르며(크기 96% → 100%, 감속) 나타나고 살짝 가라앉으며 사라진다.</li>
 * <li>Metro: Windows Phone Toolkit의 ListPicker처럼 떠 있는 창 없이 그 자리에서 아래 내용을 밀어내며 펼쳐진다(ExponentialEase
 *     EaseOut). 흰 바탕에 강조색 테두리의 네모, 고른 항목은 표시 없이 강조색 글자, 기본값은 이름 오른쪽에 작은 '기본', 누르면 틸트.</li>
 * </ul>
 *
 * <p>떠 있는 목록은 상자가 아니라 그림자 자리까지 담은 틀을 움직인다. 투명도가 1보다 작은 뷰는 자기 경계로 잘린 버퍼에 그려지므로,
 * 상자를 움직이면 상자 밖으로 번지는 그림자가 움직이는 동안 잘리거나 상자와 따로 흐려진다.
 *
 * <p>가볍게: XML·ListView·어댑터 없이 항목마다 TextView 하나(기본값 표시는 같은 글자에 붙인 작은 글씨)로 만들고, 움직이는 동안만 하드웨어 층으로 그린다.
 * 열 때마다 새로 만들고 닫으면 모두 놓는다. 한 번에 하나만 열린다.
 */
final class DropdownMenu {
    private static java.lang.ref.WeakReference<DropdownMenu> current;
    /** Metro: 이 태그가 붙은 네모(값 줄의 ListPicker 상자)가 있으면 그 자리에서 목록이 펼쳐진다. */
    static final Object PICKER_BOX = new Object();
    /** 목록이 펼쳐진 동안 숨긴 네모 (없으면 null). */
    private View replaced;

    private final View anchor;
    private final Context c;
    private final AppTheme t;
    private final String[] items;
    private int selected;
    private int defaultIndex = -1;
    private ObjIntConsumer<View> preview;
    private Runnable onDismiss;
    private IntConsumer onPick;

    private TextView[] rows;
    private PopupWindow popup;
    private View menu;
    /** Metro: 그 자리에 끼워 넣은 목록 (팝업이 아닐 때). */
    private View inline;
    private boolean closing;
    /** 펼쳐지는 기준점의 세로 위치 (상자 안, 누른 줄의 가운데). */
    private float pivotY;
    /** 미리 듣기를 하면서도 목록을 열어 둔다 (여러 개를 비교). */
    private boolean keepOpen;
    private final View.OnAttachStateChangeListener detach = new View.OnAttachStateChangeListener() {
        @Override
        public void onViewAttachedToWindow(View v) {
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            closeNow();   // 화면이 사라지면 움직임 없이 바로 닫는다 (창이 남지 않게)
        }
    };

    private DropdownMenu(View anchor, String[] items, int selected) {
        this.anchor = anchor;
        this.c = anchor.getContext();
        this.t = AppTheme.of(c);
        this.items = items;
        this.selected = selected;
    }

    /** anchor(누른 줄)에 items를 펼칠 준비를 한다. selected는 지금 고른 차례 (없으면 -1). */
    static DropdownMenu of(View anchor, String[] items, int selected) {
        return new DropdownMenu(anchor, items, selected);
    }

    /** 기본값 항목에 작게 '기본'을 붙인다 (대화상자의 '기본값' 버튼 대신). */
    DropdownMenu defaultIndex(int i) {
        defaultIndex = i;
        return this;
    }

    /** 항목을 누를 때마다 미리 들려주거나 울려 준다 (소리·진동). 같은 항목을 다시 눌러도 울린다. */
    DropdownMenu preview(ObjIntConsumer<View> p) {
        preview = p;
        return this;
    }

    /**
     * 항목을 눌러도 목록을 닫지 않는다 (누른 항목은 바로 고른 값이 된다). 미리 울려 보며 여러 개를 비교할 때 쓴다.
     * 바깥을 누르거나(Metro는 줄을 다시 누르면) 닫힌다.
     */
    DropdownMenu keepOpen() {
        keepOpen = true;
        return this;
    }

    /** 목록이 닫힐 때 (어떻게 닫히든 한 번). */
    DropdownMenu onDismiss(Runnable r) {
        onDismiss = r;
        return this;
    }

    /** 펼친다. onPick은 다른 항목을 골랐을 때만 그 차례로 부른다. 같은 줄의 목록이 이미 열려 있으면 접기만 한다. */
    void show(IntConsumer pick) {
        onPick = pick;
        DropdownMenu open = current == null ? null : current.get();
        if (open != null && !open.closing) {
            open.close();
            if (open.anchor == anchor) return;
        }
        current = new java.lang.ref.WeakReference<>(this);
        anchor.addOnAttachStateChangeListener(detach);
        // Metro: ListPicker 모양의 값 줄이면 그 네모 자리에서 목록이 펼쳐진다 (네모가 목록으로 바뀐다).
        View box = Metro.on ? anchor.findViewWithTag(PICKER_BOX) : null;
        if (box != null && box.getParent() instanceof LinearLayout
                && ((LinearLayout) box.getParent()).getOrientation() == LinearLayout.VERTICAL) {
            replaced = box;
            showInline((LinearLayout) box.getParent(), box);
        } else if (Metro.on && anchor.getParent() instanceof LinearLayout
                && ((LinearLayout) anchor.getParent()).getOrientation() == LinearLayout.VERTICAL) {
            showInline((LinearLayout) anchor.getParent(), anchor);
        } else {
            showPopup();
        }
    }

    /** 모든 항목이 한 줄에 들어가는 상자 너비: 가장 긴 글자 + 줄의 안쪽 여백·체크 자리 + 상자 여백 (반올림 오차로 꺾이지 않게 조금 더). */
    private int naturalWidth(LinearLayout box) {
        float max = 0;
        for (TextView r : rows) {
            float text = android.text.Layout.getDesiredWidth(r.getText(), r.getPaint());
            max = Math.max(max, text + r.getCompoundPaddingLeft() + r.getCompoundPaddingRight());
        }
        return (int) Math.ceil(max) + box.getPaddingLeft() + box.getPaddingRight() + dp(2);
    }

    private int dp(float v) {
        return Ui.dp(c, v);
    }

    // ---------------------------------------------------------------- 항목

    private TextView row(int i) {
        TextView v = new TextView(c);
        if (i == defaultIndex) {
            String tag = L.t("기본", "Default");
            // 기본값 표시는 항목 이름 아래 줄에 작게 (옆에 붙이면 목록이 쓸데없이 넓어진다).
            // Metro는 폭을 꽉 채워 그 자리에서 펼치므로 Windows Phone 목록처럼 이름 오른쪽에 둔다.
            SpannableString s = new SpannableString(items[i] + (Metro.on ? "   " : "\n") + tag);
            int start = s.length() - tag.length();
            s.setSpan(new RelativeSizeSpan(0.78f), start, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(Metro.on ? 0xFF8A8A8A : t.hint), start, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            v.setText(s);
        } else {
            v.setText(items[i]);
        }
        v.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        v.setClickable(true);
        v.setFocusable(true);
        v.setOnClickListener(x -> pick(i));
        if (Metro.on) {
            // ListPickerItem: PhoneFontSizeMediumLarge, Padding 8,10px (값 줄의 접힌 네모와 같은 높이·글자 자리).
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, Metro.sp(Metro.FONT_MEDIUM_LARGE));
            v.setTypeface(Metro.regular());
            v.setPadding(Metro.px(c, 8), Metro.px(c, 10), Metro.px(c, 8), Metro.px(c, 10));
            Metro.tilt(v);
        } else if (Nothing.on) {
            // Nothing의 드롭다운 항목: 44dp 줄, 체크 대신 고른 줄 왼쪽에 2dp 막대 (style).
            v.setMinHeight(dp(44));
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            v.setPadding(dp(16), dp(8), dp(16), dp(8));
        } else {
            v.setMinHeight(dp(48));
            v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            int h = dp(NeuUi.on ? 16 : 12);
            v.setPadding(h, dp(8), h, dp(8));
            v.setCompoundDrawablePadding(dp(12));
            // 체크는 끝(오른쪽, 오른쪽에서 왼쪽으로 쓰는 언어는 왼쪽)에 둔다. 상대 위치(setCompoundDrawablesRelative)는
            // 화면에 붙기 전까지 자리가 정해지지 않아 펼치기 전에 재는 너비(naturalWidth)에 들어가지 않으므로 실제 방향으로 붙인다.
            CheckMark check = new CheckMark(dp(20), t.accent);
            if (anchor.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) v.setCompoundDrawables(check, null, null, null);
            else v.setCompoundDrawables(null, null, check, null);
        }
        return v;
    }

    /** 고른 항목인지에 따라 줄의 글자색·바탕·체크를 맞춘다. */
    private void style(int i) {
        TextView v = rows[i];
        boolean on = i == selected;
        v.setSelected(on);   // 접근성: '선택됨'으로 읽힌다
        if (Metro.on) {
            // 펼친 ListPicker: 흰 상자 위의 PhoneTextBoxForeground 글자(다크 검정, 라이트 검정 87%), 고른 항목은 강조색 (표시 없이).
            v.setTextColor(on ? t.accent : Metro.dark ? 0xFF000000 : 0xDE000000);
            return;
        }
        if (Nothing.on) {
            // 고른 줄: 제목색 글자와 왼쪽 2dp 제목색 막대. 누르는 동안 줄을 글자색으로 옅게 덮는다 (물결 없이).
            v.setTextColor(on ? Nothing.display : Nothing.primary);
            Drawable bar = null;
            if (on) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(Nothing.display);
                android.graphics.drawable.LayerDrawable l = new android.graphics.drawable.LayerDrawable(new Drawable[]{g});
                l.setLayerGravity(0, Gravity.START | Gravity.FILL_VERTICAL);
                l.setLayerWidth(0, Math.max(1, dp(2)));
                l.setLayerInsetTop(0, dp(10));
                l.setLayerInsetBottom(0, dp(10));
                bar = l;
            }
            v.setBackground(Nothing.pressed(Nothing.pressTint(), bar, dp(4)));
            return;
        }
        v.setTextColor(on ? t.accent : t.text);
        for (Drawable d : v.getCompoundDrawables()) if (d instanceof CheckMark) ((CheckMark) d).set(on);
        float r = dp(NeuUi.on ? 14 : 12);
        if (NeuUi.on) {
            // 고른 줄은 들어간 홈 (고른 기능 줄과 같다), 나머지는 누르는 동안만 들어간다.
            if (on) {
                v.setBackground(NeuUi.sunkenFace(c, r));
            } else {
                StateListDrawable s = new StateListDrawable();
                s.addState(new int[]{android.R.attr.state_pressed}, NeuUi.sunkenFace(c, r));
                s.addState(new int[0], new ColorDrawable(0));
                v.setBackground(s);
            }
        } else {
            int press = (t.accent & 0x00FFFFFF) | 0x33000000;
            v.setBackground(Ui.ripple(press, on ? Ui.round((t.accent & 0x00FFFFFF) | 0x24000000, r) : null, r));
        }
    }

    private LinearLayout list() {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        rows = new TextView[items.length];
        for (int i = 0; i < items.length; i++) {
            rows[i] = row(i);
            style(i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (NeuUi.on && i > 0) lp.topMargin = dp(4);   // 들어간 홈끼리 붙지 않게
            box.addView(rows[i], lp);
        }
        return box;
    }

    private void pick(int i) {
        if (closing) return;
        boolean changed = i != selected;
        if (changed) {
            int old = selected;
            selected = i;
            if (old >= 0) style(old);
            style(i);
        }
        if (keepOpen) {
            // 목록을 열어 둔 채 바로 고르고 울린다.
            if (changed) onPick.accept(i);
            if (preview != null) preview.accept(rows[i], i);
            return;
        }
        if (preview != null) preview.accept(rows[i], i);
        close();
        if (changed) onPick.accept(i);
    }

    /** Metro: 펼친 목록에 한 번에 보이는 항목 수. 더 많으면 목록 안에서 스크롤한다. */
    private static final int METRO_MAX_ROWS = 6;

    /**
     * 항목을 담는 스크롤 틀. 기본·Neumorphism·Nothing은 스크롤 막대를 보이지 않고, Metro는 Windows Phone 목록처럼 스크롤 막대를
     * 늘 보인다. 설정 화면 같은 스크롤 화면 안에 끼워 넣어도(Metro) 목록 안을 밀면 목록이 스크롤되도록 바깥이 가로채지 못하게 한다.
     */
    private ScrollView scrollFrame() {
        ScrollView scroll = new ScrollView(c) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN && canScrollVertically(1) | canScrollVertically(-1)
                        && getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                return super.dispatchTouchEvent(e);
            }
        };
        scroll.setVerticalScrollBarEnabled(Metro.on);
        if (Metro.on) scroll.setScrollbarFadingEnabled(false);
        scroll.setOverScrollMode(Metro.on ? View.OVER_SCROLL_NEVER : View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        return scroll;
    }

    /** 앞에서 n개 항목의 높이 (잰 뒤에 부른다). */
    private int rowsHeight(int n) {
        int h = 0;
        for (int i = 0; i < Math.min(n, rows.length); i++) h += rowHeight(rows[i]);
        return h;
    }

    /** Metro: 6개보다 많은 항목을 스크롤하는 틀 (아니면 null). */
    private ScrollView inlineScroll;
    /** 펼칠 때 inlineScroll을 스크롤해 둘 자리 (고른 항목이 보이게). 배치되기 전의 움직임 계산에 쓴다. */
    private int inlineScrollTarget;

    // ---------------------------------------------------------------- Metro: 그 자리에서 펼치기 (ListPicker)

    private void showInline(LinearLayout parent, View after) {
        LinearLayout items = list();
        LinearLayout box;
        if (rows.length > METRO_MAX_ROWS) {
            // 항목이 많으면 6개 높이의 스크롤 틀에 넣는다 (테두리 네모는 그 바깥).
            box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            inlineScroll = scrollFrame();
            inlineScroll.addView(items, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(inlineScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            box = items;
        }
        box.setBackground(pickerBackground());
        box.setPadding(border(), border(), border(), border());
        // 펼치고 접는 동안 높이를 바꾸므로 여백 없는 틀로 감싼다 (틀의 높이를 움직이고 그 밖은 자른다).
        LinearLayout frame = new LinearLayout(c);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setClipChildren(true);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = replaced != null ? 0 : dp(2);
        blp.bottomMargin = replaced != null ? 0 : dp(10);
        frame.addView(box, blp);
        inlineList = box;
        // 접힌 높이: 네모가 목록으로 바뀌면 그 네모의 높이에서 시작해 그 높이로 돌아온다 (아니면 0).
        collapsed = replaced != null ? replaced.getHeight() : 0;
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, collapsed);
        if (replaced != null && replaced.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            flp.topMargin = ((LinearLayout.LayoutParams) replaced.getLayoutParams()).topMargin;
            replaced.setVisibility(View.GONE);   // 같은 높이의 목록 틀이 그 자리를 이어받는다
        }
        parent.addView(frame, parent.indexOfChild(after) + 1, flp);
        inline = frame;
        // 다 펼친 높이를 미리 잰다.
        int w = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
        frame.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, w), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        if (inlineScroll != null) {
            // 항목 6개 높이로 줄이고, 고른 항목이 틀 가운데쯤 오도록 스크롤해 둘 자리를 정한다.
            int visible = rowsHeight(METRO_MAX_ROWS);
            ViewGroup.LayoutParams slp = inlineScroll.getLayoutParams();
            slp.height = visible;
            inlineScroll.setLayoutParams(slp);
            int target = 0;
            if (selected >= 0) {
                target = rowsHeight(selected) - (visible - rowHeight(rows[selected])) / 2;
                target = Math.max(0, Math.min(target, rowsHeight(rows.length) - visible));
            }
            inlineScrollTarget = target;
            ScrollView sv = inlineScroll;
            sv.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    if (sv.getHeight() == 0) return;
                    sv.removeOnLayoutChangeListener(this);
                    sv.scrollTo(0, inlineScrollTarget);   // 처음 배치될 때 한 번 (그 전에는 스크롤할 수 없다)
                }
            });
            frame.measure(View.MeasureSpec.makeMeasureSpec(Math.max(1, w), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        }
        expanded = frame.getMeasuredHeight();
        // 틀이 낮은 동안 목록이 그 높이로 눌리지 않게 목록의 높이를 잰 값으로 고정한다 (틀 밖은 잘려 보이지 않는다).
        blp.height = box.getMeasuredHeight();
        box.setLayoutParams(blp);
        animateInline(true, null);
    }

    /** 펼친 ListPicker(Highlighted)의 바탕: PhoneTextBoxEditBackground(흰색)에 PhoneTextBoxEditBorder(강조색) 3px 테두리. */
    private GradientDrawable pickerBackground() {
        GradientDrawable bg = Ui.round(0xFFFFFFFF, 0);
        bg.setStroke(border(), t.accent);
        return bg;
    }

    private int border() {
        return Ui.dp(c, Metro.BORDER_DP);
    }

    /** Metro 펼친 목록의 틀 높이: 접혔을 때(네모 높이 또는 0)와 다 펼쳤을 때. */
    private int collapsed, expanded;
    private LinearLayout inlineList;
    private android.animation.ValueAnimator inlineAnim;

    /**
     * 고른 항목이 접힌 네모 자리(가운데)에 오도록 목록을 위로 올릴 거리. ListPicker처럼 네모가 고른 항목에서 위아래로 펼쳐지고,
     * 접힐 때는 고른 항목으로 오므라든다. 네모 없이 펼치면 0.
     */
    private float selectedOffset() {
        if (replaced == null || selected < 0 || inlineList == null) return 0f;
        int y = inlineList.getPaddingTop();
        for (int i = 0; i < selected; i++) {
            y += rowHeight(rows[i]);
        }
        // 스크롤하는 목록이면 지금 스크롤한 만큼 (배치 전에는 스크롤해 둘 자리) 위로 올라가 있다.
        if (inlineScroll != null) y -= inlineScroll.isLaidOut() ? inlineScroll.getScrollY() : inlineScrollTarget;
        int h = rowHeight(rows[selected]);
        return Math.max(0f, y - (collapsed - h) / 2f);
    }

    private static int rowHeight(View v) {
        int h = v.getHeight() > 0 ? v.getHeight() : v.getMeasuredHeight();
        if (v.getLayoutParams() instanceof LinearLayout.LayoutParams) h += ((LinearLayout.LayoutParams) v.getLayoutParams()).topMargin;
        return h;
    }

    /**
     * Metro 목록을 펼치거나 접는다: 틀의 높이를 움직이면서(그 밖은 자른다) 목록을 고른 항목 쪽으로 미끄러뜨린다. 항목은 사라지지 않고
     * 틀에 가려지기만 하므로, 접히는 내내 보이다가 마지막에 같은 높이의 네모와 바로 바뀐다.
     */
    private void animateInline(boolean open, Runnable onEnd) {
        View frame = inline;
        if (inlineAnim != null) inlineAnim.cancel();
        int fromH = frame.getHeight() > 0 ? frame.getHeight() : (open ? collapsed : expanded);
        int toH = open ? expanded : collapsed;
        float off = selectedOffset();
        float fromT = inlineList.getTranslationY(), toT = open ? 0f : -off;
        if (open) fromT = -off;
        inlineList.setTranslationY(fromT);
        float ft = fromT;
        inlineAnim = android.animation.ValueAnimator.ofFloat(0f, 1f);
        // 펼칠 때는 빠르게 펼쳐져 부드럽게 멈추고(EaseOut), 접을 때는 처음부터 끝까지 고르게 오므라든다.
        inlineAnim.setDuration(open ? 300 : 220);
        inlineAnim.setInterpolator(open ? Metro.EASE_OUT : new PathInterpolator(0.4f, 0f, 0.2f, 1f));
        inlineAnim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            ViewGroup.LayoutParams lp = frame.getLayoutParams();
            lp.height = Math.round(fromH + (toH - fromH) * f);
            frame.setLayoutParams(lp);
            inlineList.setTranslationY(ft + (toT - ft) * f);
        });
        inlineAnim.addListener(new AnimatorListenerAdapter() {
            private boolean canceled;

            @Override
            public void onAnimationCancel(Animator animation) {
                canceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (canceled) return;
                inlineAnim = null;
                if (open) {
                    ViewGroup.LayoutParams lp = frame.getLayoutParams();
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;   // 펼친 뒤에는 내용 그대로
                    frame.setLayoutParams(lp);
                }
                if (onEnd != null) onEnd.run();
            }
        });
        inlineAnim.start();
    }

    // ---------------------------------------------------------------- 기본·Neumorphism: 떠 있는 목록

    private void showPopup() {
        // 항목들은 스크롤 틀 안에 둔다: 언어 목록처럼 항목이 많아 화면에 다 들어가지 않으면 그 틀의 높이를 화면에 맞춰 줄이고 스크롤한다.
        LinearLayout items = list();
        ScrollView scroll = scrollFrame();
        scroll.addView(items, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        box.addView(scroll, slp);
        int radius;
        if (Metro.on) {
            // 끼워 넣을 수 없는 자리(세로 줄이 아닌 부모)의 Metro: 같은 ListPicker 모양으로 띄운다.
            box.setBackground(pickerBackground());
            box.setPadding(border(), border(), border(), border());
            radius = 0;
        } else if (NeuUi.on) {
            radius = dp(22);
            box.setPadding(dp(8), dp(8), dp(8), dp(8));
        } else if (Nothing.on) {
            // Nothing: 한 단계 위 면에 1dp 보이는 테두리, 모서리 8dp. 그림자 없이 테두리로 떠 있다.
            radius = dp(8);
            box.setBackground(Nothing.box(Nothing.raised, Nothing.borderVisible, dp(1), radius));
            box.setPadding(dp(4), dp(4), dp(4), dp(4));
            box.setClipToOutline(true);
        } else {
            // M3 메뉴: 카드보다 한 단계 높은 면 (글자색을 조금 섞는다), 그림자로 뜬다.
            radius = dp(16);
            box.setBackground(Ui.round(Neu.blend(t.card, t.text, t.dark ? 0.07f : 0.025f), radius));
            box.setPadding(dp(4), dp(4), dp(4), dp(4));
            box.setElevation(dp(6));
            box.setClipToOutline(true);
        }
        // 그림자 자리: 상자 둘레를 비워 둬야 창·틀 경계에서 그림자가 잘리지 않는다 (기본 모드의 높이 그림자는 아래로 더 번진다).
        int pad = Metro.on ? 0 : NeuUi.on ? (int) Math.ceil(NeuUi.spread(c, NeuUi.LARGE)) : dp(16);
        FrameLayout root = new FrameLayout(c);
        root.setPadding(pad, pad, pad, pad);
        root.setClipToPadding(false);
        root.setClipChildren(false);
        root.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (NeuUi.on) NeuUi.card(box, radius);

        // 너비: 항목이 다 보이는 만큼 (최소 180dp, 최대 화면 폭 - 32dp).
        Rect frame = new Rect();
        anchor.getWindowVisibleDisplayFrame(frame);
        int margin = dp(16);
        int maxW = frame.width() - margin * 2;
        int w = Math.max(Math.min(dp(180), maxW), Math.min(naturalWidth(box), maxW));
        box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = box.getMeasuredHeight();
        // 화면(위아래 여백 제외)보다 길면 스크롤 틀의 높이를 줄여 그 안에서 스크롤한다. Metro는 항목 6개 높이까지만.
        int maxH = frame.height() - margin * 2;
        int listMax = Math.max(dp(96), maxH - box.getPaddingTop() - box.getPaddingBottom());
        if (Metro.on && rows.length > METRO_MAX_ROWS) listMax = Math.min(listMax, rowsHeight(METRO_MAX_ROWS));
        boolean scrolls = h - box.getPaddingTop() - box.getPaddingBottom() > listMax;
        if (scrolls) {
            slp.height = listMax;
            scroll.setLayoutParams(slp);
            box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            h = box.getMeasuredHeight();
        }

        // 자리: 누른 줄의 오른쪽 끝(지금 값)에 맞추고, 맨 윗 항목이 누른 줄을 덮도록 (두 줄의 세로 가운데를 맞춘다).
        // 화면 아래가 모자라면 그만큼 위로 올린다.
        int[] loc = new int[2];
        anchor.getLocationInWindow(loc);
        int[] win = new int[2];
        anchor.getRootView().getLocationOnScreen(win);
        int top = loc[1] + win[1];
        int center = top + anchor.getHeight() / 2;
        int right = loc[0] + win[0] + anchor.getWidth() - anchor.getPaddingRight() + dp(Metro.on ? 0 : 4);
        int y = center - box.getPaddingTop() - rows[0].getMeasuredHeight() / 2;
        y = Math.max(frame.top + margin, Math.min(y, frame.bottom - margin - h));
        int x = Math.max(frame.left + margin, Math.min(right - w, frame.right - margin - w));
        pivotY = Math.max(0, Math.min(h, center - y));   // 누른 줄 자리에서 펼쳐진다

        // 높이는 창이 직접 재게 한다 (글자 줄 수가 예상과 달라도 아래가 잘리지 않게).
        popup = new PopupWindow(root, w + pad * 2, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(0));
        popup.setOutsideTouchable(true);
        popup.setAnimationStyle(0);   // 창 움직임은 직접 그린다
        popup.setClippingEnabled(false);
        popup.setTouchInterceptor((v, e) -> {
            // 바깥을 누르면 움직이며 닫는다 (기본 처리는 움직임 없이 바로 닫는다).
            boolean outside = e.getAction() == MotionEvent.ACTION_OUTSIDE
                    || (e.getAction() == MotionEvent.ACTION_DOWN && (e.getX() < pad || e.getY() < pad
                    || e.getX() > v.getWidth() - pad || e.getY() > v.getHeight() - pad));
            if (outside) {
                close();
                return true;
            }
            return false;
        });
        popup.setOnDismissListener(this::finish);
        menu = box;
        if (scrolls && selected >= 0) {
            // 고른 항목이 보이게 (틀 가운데쯤으로) 스크롤해 둔다.
            // 창이 처음 배치된 뒤에 한 번 (그 전에는 높이를 모른다).
            View sel = rows[selected];
            scroll.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    if (scroll.getHeight() == 0) return;
                    scroll.removeOnLayoutChangeListener(this);
                    scroll.scrollTo(0, Math.max(0, sel.getTop() - (scroll.getHeight() - sel.getHeight()) / 2));
                }
            });
        }
        popup.showAtLocation(anchor.getRootView(), Gravity.TOP | Gravity.START, x - win[0] - pad, y - win[1] - pad);
        enter(w);
    }

    /** 펼치는 움직임: 기본은 Material 메뉴처럼 모서리에서 커지며, Neumorphism은 부드럽게 떠오르고, Metro는 스위블. */
    private void enter(int w) {
        if (Metro.on) {
            Metro.swivelIn(menu);
            return;
        }
        if (Nothing.on) {
            // Nothing: 누른 줄 자리에서 위아래로 조금(94% → 100%) 펼쳐지며 나타난다 (짧은 ease-out, 되튐 없음).
            // 창이 처음 그려지기 직전에 시작한다: 띄우자마자 시작하면 창이 뜨는 동안 움직임의 앞부분이 지나가 버려 그냥 나타난 듯 보인다.
            View frame = animTarget();
            int pad = frame.getPaddingTop();
            frame.setPivotX(frame.getPaddingLeft() + w / 2f);
            frame.setPivotY(pad + pivotY);
            frame.setAlpha(0f);
            frame.setScaleY(0.94f);
            frame.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    if (frame.getViewTreeObserver().isAlive()) frame.getViewTreeObserver().removeOnPreDrawListener(this);
                    if (!closing) {
                        frame.animate().alpha(1f).scaleY(1f).setDuration(200).setInterpolator(Nothing.EASE)
                                .withLayer().start();
                    }
                    return true;
                }
            });
            return;
        }
        View frame = animTarget();
        int pad = frame.getPaddingLeft();
        frame.setPivotX(pad + w);
        frame.setPivotY(pad + pivotY);
        frame.setAlpha(0f);
        // 기본: Material 메뉴처럼 값 자리 모서리에서 80% 크기로 커지며 짧게. Neumorphism: 96%에서 부드럽게 떠오른다.
        float from = NeuUi.on ? 0.96f : 0.8f;
        frame.setScaleX(from);
        frame.setScaleY(from);
        frame.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(NeuUi.on ? 220 : 150)
                .setInterpolator(new DecelerateInterpolator(NeuUi.on ? 2f : 1.5f))
                .withLayer().start();   // 틀 경계 안에 그림자가 다 들어간다
    }

    // ---------------------------------------------------------------- 닫기

    /** 움직이며 닫는다. */
    void close() {
        if (closing) return;
        closing = true;
        if (inline != null) {
            View frame = inline;
            animateInline(false, () -> {
                // 같은 높이의 네모와 한 번에 바꾼다 (같은 배치에서 바뀌어 튀지 않는다).
                if (replaced != null) replaced.setVisibility(View.VISIBLE);
                if (frame.getParent() instanceof ViewGroup) ((ViewGroup) frame.getParent()).removeView(frame);
                finish();
            });
            return;
        }
        if (popup == null) {
            finish();
            return;
        }
        View v = animTarget();
        v.animate().cancel();
        if (Metro.on) {
            v.animate().alpha(0f).setDuration(100).withEndAction(this::dismissPopup).start();
            return;
        }
        if (Nothing.on) {   // 펼친 자리로 조금 오므라들며 흐려진다
            v.animate().alpha(0f).scaleY(0.97f).setDuration(120)
                    .setInterpolator(new android.view.animation.AccelerateInterpolator(1.5f))
                    .withLayer().withEndAction(this::dismissPopup).start();
            return;
        }
        // 기본: Material 메뉴처럼 제자리에서 일정한 빠르기로 흐려지기만 한다. Neumorphism: 살짝 가라앉으며 흐려진다.
        float scale = NeuUi.on ? 0.97f : 1f;
        v.animate().alpha(0f).scaleX(scale).scaleY(scale).setDuration(NeuUi.on ? 140 : 100)
                .setInterpolator(NeuUi.on ? new PathInterpolator(0.3f, 0f, 1f, 1f) : new LinearInterpolator())
                .withLayer().withEndAction(this::dismissPopup).start();
    }

    /** 펼치고 접을 때 움직이는 뷰: 그림자 자리까지 담은 틀 (Metro는 그림자가 없어 상자). */
    private View animTarget() {
        return !Metro.on && menu.getParent() instanceof View ? (View) menu.getParent() : menu;
    }

    private void dismissPopup() {
        if (popup != null && popup.isShowing()) {
            try {
                popup.dismiss();
            } catch (RuntimeException ignored) {
                // 창이 이미 사라졌으면 할 일이 없다
            }
        }
        finish();
    }

    /** 움직임 없이 바로 닫는다. */
    private void closeNow() {
        closing = true;
        if (menu != null) animTarget().animate().cancel();
        if (inlineAnim != null) inlineAnim.cancel();
        if (inline != null && inline.getParent() instanceof ViewGroup) ((ViewGroup) inline.getParent()).removeView(inline);
        if (replaced != null) replaced.setVisibility(View.VISIBLE);
        dismissPopup();
    }

    private boolean finished;

    private void finish() {
        if (finished) return;
        finished = true;
        closing = true;
        anchor.removeOnAttachStateChangeListener(detach);
        if (current != null && current.get() == this) current = null;
        if (onDismiss != null) onDismiss.run();
    }

    /** 고른 항목 끝의 체크 표시 (고르지 않은 항목은 같은 자리를 비워 둬 글자 줄이 가지런하다). */
    private static final class CheckMark extends Drawable {
        private final int size;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private boolean on;

        CheckMark(int size, int color) {
            this.size = size;
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(size * 0.11f);
            setBounds(0, 0, size, size);
        }

        void set(boolean checked) {
            if (on == checked) return;
            on = checked;
            invalidateSelf();
        }

        @Override
        public int getIntrinsicWidth() {
            return size;
        }

        @Override
        public int getIntrinsicHeight() {
            return size;
        }

        @Override
        public void draw(Canvas canvas) {
            if (!on) return;
            Rect b = getBounds();
            float s = b.width();
            // Metro: Windows Phone의 체크 표시처럼 끝을 자르고 꺾인 곳을 뾰족하게.
            p.setStrokeCap(Metro.on ? Paint.Cap.BUTT : Paint.Cap.ROUND);
            p.setStrokeJoin(Metro.on ? Paint.Join.MITER : Paint.Join.ROUND);
            path.reset();
            path.moveTo(b.left + s * 0.2f, b.top + s * 0.52f);
            path.lineTo(b.left + s * 0.42f, b.top + s * 0.73f);
            path.lineTo(b.left + s * 0.8f, b.top + s * 0.3f);
            canvas.drawPath(path, p);
        }

        @Override
        public void setAlpha(int alpha) {
            p.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            p.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
