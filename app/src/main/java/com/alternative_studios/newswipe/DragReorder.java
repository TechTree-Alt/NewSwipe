package com.alternative_studios.newswipe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;

import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.NeuUi;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 세로 목록(LinearLayout)의 줄을 손잡이(≡)로 끌어 순서를 바꾼다 (하단 키·도구 막대 버튼·입력 언어 편집).
 * 목록 맨 위 {@code fixed}개(제목 등)는 자리를 지키고 그 아래 줄만 옮긴다. 순서가 바뀌면 목록을 새 순서로 다시 놓은 뒤
 * {@code onReordered}를 부른다. 끌 수 없는 화면 읽기(TalkBack) 사용자를 위해 손잡이에 '위로·아래로 옮기기' 동작도 둔다.
 */
final class DragReorder {
    private static final int ACTION_MOVE_UP = 0x7E570001, ACTION_MOVE_DOWN = 0x7E570002;

    private final LinearLayout list;
    private final int fixed;
    private final Runnable onReordered;
    /** 끌기를 시작할 때의 줄 순서 (화면 배치 그대로, 맨 위 fixed개를 뺀 것). */
    private final List<View> rows = new ArrayList<>();
    private View dragging;
    private int from, to;
    private float downY;

    DragReorder(LinearLayout list, int fixed, Runnable onReordered) {
        this.list = list;
        this.fixed = fixed;
        this.onReordered = onReordered;
    }

    /**
     * 끌어 옮길 줄들을 담을 카드 (세로 목록). 줄을 카드 안쪽으로 조금 들여 놓고 자식을 자르지 않아, 끌어 올린 줄의 둥근 모서리와
     * 그림자가 카드 가장자리에서 잘리지 않게 한다. Metro에는 카드가 없어 줄이 바탕 위에 바로 놓인다. parent는 카드를 넣을 목록.
     */
    static LinearLayout card(LinearLayout parent, int color) {
        Context c = parent.getContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        if (Metro.on) {
            card.setPadding(0, 0, 0, 0);
        } else {
            card.setBackground(Ui.round(color, Ui.dp(c, 16)));
            if (NeuUi.on) NeuUi.card(card, Ui.dp(c, 16));   // Neumorphism: 솟아오른 카드
            int inset = Ui.dp(c, 6);
            card.setPadding(inset, Ui.dp(c, 4), inset, Ui.dp(c, 4));
        }
        card.setClipChildren(false);
        card.setClipToPadding(false);
        parent.setClipChildren(false);
        return card;
    }

    /** row 끝에 끌어서 옮기는 손잡이(44dp)를 붙이고 돌려준다. label = 줄의 이름 (화면 읽기용). */
    View addHandle(LinearLayout row, String label, int color) {
        Context c = row.getContext();
        View handle = new Handle(c, color);
        handle.setContentDescription(L.t(label + " 순서 바꾸기", "Reorder " + label));
        handle.setOnTouchListener((v, ev) -> onTouch(row, ev));
        handle.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_MOVE_UP, L.t("위로 옮기기", "Move up")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(ACTION_MOVE_DOWN, L.t("아래로 옮기기", "Move down")));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == ACTION_MOVE_UP) return moveBy(row, -1);
                if (action == ACTION_MOVE_DOWN) return moveBy(row, 1);
                return super.performAccessibilityAction(host, action, args);
            }
        });
        row.addView(handle, new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));
        return handle;
    }

    /** 줄을 한 칸 위(-1)나 아래(+1)로 옮기고 알린다. */
    private boolean moveBy(View row, int delta) {
        if (dragging != null) return false;
        int at = list.indexOfChild(row), dest = at + delta;
        if (at < 0 || dest < fixed || dest >= list.getChildCount()) return false;
        list.removeView(row);
        list.addView(row, dest);
        onReordered.run();
        return true;
    }

    private boolean onTouch(View row, MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (dragging != null) return false;
                dragging = row;
                rows.clear();
                for (int i = fixed; i < list.getChildCount(); i++) rows.add(list.getChildAt(i));
                from = to = rows.indexOf(row);
                downY = ev.getRawY();
                list.getParent().requestDisallowInterceptTouchEvent(true);   // 끄는 동안 화면이 스크롤되지 않게
                // 크기는 그대로 두고 그림자만 띄워, 끌어 올린 줄의 좌우가 카드 밖으로 넘치지 않게 한다.
                row.animate().translationZ(Metro.on ? 0 : Ui.dp(row.getContext(), 8)).setDuration(120).start();   // Metro에는 그림자가 없다
                row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (dragging != row) return false;
                // 끌고 있는 줄의 가운데가 맨 위 줄의 가운데 조금 위부터 맨 아래 줄의 가운데 조금 아래까지 움직이게 한다.
                // 줄의 위아래 끝으로 막으면 줄의 가운데가 맨 아래 줄(또는 줄보다 낮은 제목)의 가운데를 넘지 못해
                // 맨 아래로 옮길 수 없었다.
                float dy = ev.getRawY() - downY;
                View first = rows.get(0), last = rows.get(rows.size() - 1);
                float rowCenter = row.getTop() + row.getHeight() / 2f;
                float minDy = first.getTop() + first.getHeight() / 2f - 1 - rowCenter;
                float maxDy = last.getTop() + last.getHeight() / 2f + 1 - rowCenter;
                dy = Math.max(minDy, Math.min(maxDy, dy));
                row.setTranslationY(dy);
                // 끌고 있는 줄의 가운데가 지나간 줄 수만큼 자리를 옮긴다.
                float center = row.getTop() + dy + row.getHeight() / 2f;
                int dest = 0;
                for (View other : rows) {
                    if (other != row && center > other.getTop() + other.getHeight() / 2f) dest++;
                }
                if (dest != to) {
                    to = dest;
                    row.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE);
                    layoutOthers();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging != row) return false;
                drop();
                return true;
            default:
                return dragging == row;
        }
    }

    /** 끌고 있는 줄을 to에 놓았다고 보고, 나머지 줄들을 그 순서의 자리로 미끄러뜨린다. */
    private void layoutOthers() {
        float top = rows.get(0).getTop();
        for (View v : orderWithDrop()) {
            if (v != dragging) v.animate().translationY(top - v.getTop()).setDuration(150).start();
            top += v.getHeight();
        }
    }

    private List<View> orderWithDrop() {
        List<View> order = new ArrayList<>(rows);
        order.remove(dragging);
        order.add(to, dragging);
        return order;
    }

    /** 손을 떼면 끌던 줄을 새 자리에 내려놓고, 목록을 그 순서로 다시 놓은 뒤 순서가 바뀌었으면 알린다. */
    private void drop() {
        View row = dragging;
        List<View> order = orderWithDrop();
        float top = rows.get(0).getTop();
        for (View v : order) {
            if (v == row) break;
            top += v.getHeight();
        }
        row.animate().translationY(top - row.getTop()).translationZ(0).setDuration(150)
                .withEndAction(() -> {
                    while (list.getChildCount() > fixed) list.removeViewAt(fixed);
                    for (View v : order) {
                        v.animate().cancel();
                        v.setTranslationY(0);
                        list.addView(v);
                    }
                    if (to != from) onReordered.run();
                    dragging = null;
                })
                .start();
    }

    /** 끌어서 옮기는 손잡이(≡): 가로줄 세 개. */
    private static final class Handle extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float halfWidth, gap;

        Handle(Context context, int color) {
            super(context);
            paint.setColor(color);
            paint.setStrokeWidth(Ui.dp(context, 2));
            paint.setStrokeCap(Paint.Cap.ROUND);
            halfWidth = Ui.dp(context, 8);
            gap = Ui.dp(context, 5);
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            for (int i = -1; i <= 1; i++) c.drawLine(cx - halfWidth, cy + i * gap, cx + halfWidth, cy + i * gap, paint);
        }
    }
}
