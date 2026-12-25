package com.alternative_studios.newswipe.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.OverScroller;

import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 일본어·중국어·한자 변환 후보. 후보를 글자 칸으로 직접 그린다 (후보마다 뷰를 만들지 않는다).
 * <ul>
 *   <li>막대(strip): 도구 막대 자리에 한 줄로 놓고 좌우로 밀어 넘긴다. 오른쪽 끝의 펼치기 단추로 격자를 연다.</li>
 *   <li>격자(grid): 자판 자리를 덮어 후보를 여러 줄로 보이고 위아래로 넘긴다.</li>
 *   <li>한자 후보에는 뜻·음(可 옳을 가)을 작게 함께 보이고, 막대에 닫기 단추가 붙는다. 격자에서는 모든 후보가 한 칸씩 차지하고,
 *       격자를 펼친 동안 막대에는 단추만 남는다 (같은 후보가 두 번 보이지 않게).</li>
 * </ul>
 */
public final class CandidateView extends View {
    public interface Listener {
        void onCandidate(int index);

        /** 막대의 펼치기 단추 (격자를 열거나 닫는다). */
        void onExpand();

        /** 막대의 닫기 단추 ({@link #setClosable}). */
        void onClose();
    }

    private final boolean grid;
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics fm = new Paint.FontMetrics();
    private final Path chevron = new Path();
    private final OverScroller scroller;
    private final GestureDetector gestures;
    private final RectF tmp = new RectF();
    private KeyboardTheme theme;
    private Listener listener;
    private List<String> items = Collections.emptyList();
    /** 후보마다 작게 곁들이는 글 (한자의 뜻·음). 없으면 빈 목록. */
    private List<String> notes = Collections.emptyList();
    private boolean closable, expandable = true;
    private int highlight = -1;
    private boolean expanded;
    private float[] cx = new float[0], cy = new float[0], cw = new float[0], ch = new float[0];
    private float contentSize;
    private int scroll;
    private int pressed = -1;
    private boolean pressedExpand, pressedClose;
    private final float pad, minCell, expandW, rowH;
    /** 이보다 빠르게(px/초) 넘어가는 중에 누르면 멈추기만 하고 고르지 않는다. */
    private final float stopSpeed;

    public CandidateView(Context context, boolean grid) {
        super(context);
        this.grid = grid;
        text.setTextAlign(Paint.Align.CENTER);
        pad = Ui.dp(context, 10);
        minCell = Ui.dp(context, grid ? 52 : 40);
        expandW = grid ? 0 : Ui.dp(context, 40);
        rowH = Ui.dp(context, 50);
        stopSpeed = Ui.dp(context, 100);
        scroller = new OverScroller(context);
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                boolean stopping = !scroller.isFinished() && scroller.getCurrVelocity() > stopSpeed;
                scroller.forceFinished(true);
                pressedExpand = !grid && expandable && e.getX() >= getWidth() - expandW;
                pressedClose = !grid && !pressedExpand && e.getX() >= getWidth() - buttonsWidth();
                pressed = pressedExpand || pressedClose || stopping ? -1 : hit(e.getX(), e.getY());
                invalidate();
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                pressed = -1;
                pressedExpand = pressedClose = false;
                scrollTo(scroll + Math.round(grid ? dy : dx));
                return true;
            }

            @Override
            public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                pressed = -1;
                int max = maxScroll();
                if (grid) scroller.fling(0, scroll, 0, Math.round(-vy), 0, 0, 0, max);
                else scroller.fling(scroll, 0, Math.round(-vx), 0, 0, max, 0, 0);
                postInvalidateOnAnimation();
                return true;
            }

            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                if (listener == null) return true;
                if (pressedExpand) listener.onExpand();
                else if (pressedClose) listener.onClose();
                else if (pressed >= 0) listener.onCandidate(pressed);
                return true;
            }
        });
    }

    public void setTheme(KeyboardTheme t) {
        theme = t;
        invalidate();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    /** 후보 글자를 그릴 언어 (같은 한자도 일본어·중국어·한국어 글꼴 모양이 다르다). */
    public void setLanguage(String lang) {
        Locale l = "ja".equals(lang) ? Locale.JAPAN : "zh".equals(lang) ? Locale.SIMPLIFIED_CHINESE : Locale.KOREA;
        if (!l.equals(text.getTextLocale())) text.setTextLocale(l);
    }

    /** 막대의 펼치기 단추 왼쪽에 닫기 단추를 둘지. */
    public void setClosable(boolean on) {
        if (closable != on) {
            closable = on;
            invalidate();
        }
    }

    /** 막대에 펼치기 단추를 둘지 (자판 자리가 없어 격자를 펼칠 수 없으면 두지 않는다). */
    public void setExpandable(boolean on) {
        if (expandable != on) {
            expandable = on;
            invalidate();
        }
    }

    /** 격자를 펼친 동안의 한자 막대: 후보는 격자에 있으므로 단추만 둔다. */
    private boolean buttonsOnly() {
        return !grid && expanded && closable;
    }

    /** 막대 오른쪽 끝의 단추들이 차지하는 폭. */
    private float buttonsWidth() {
        return (closable ? expandW : 0) + (expandable ? expandW : 0);
    }

    /** 막대의 펼치기 단추 모양 (격자가 열려 있으면 위를 가리킨다). */
    public void setExpanded(boolean on) {
        if (expanded != on) {
            expanded = on;
            invalidate();
        }
    }

    public void setCandidates(List<String> list, int highlight) {
        setCandidates(list, Collections.emptyList(), highlight);
    }

    /** @param noteList 후보마다 곁들일 글 (list와 길이가 같다. 없는 칸은 빈 문자열). 쓰지 않으면 빈 목록. */
    public void setCandidates(List<String> list, List<String> noteList, int highlight) {
        boolean same = list.equals(items) && noteList.equals(notes);
        if (same && highlight == this.highlight) return;   // 그대로면 다시 그리지 않는다
        items = list;
        notes = noteList;
        this.highlight = highlight;
        if (!same) {
            scroller.forceFinished(true);
            scroll = 0;
            pressed = -1;
            measureCells();
        }
        if (highlight >= 0) reveal(highlight);
        invalidate();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        measureCells();
    }

    private void measureCells() {
        int n = items.size();
        cx = new float[n];
        cy = new float[n];
        cw = new float[n];
        ch = new float[n];
        text.setTextSize(textSize());
        float width = getWidth();
        float[] noteW = new float[n];   // 곁들이는 글의 폭
        if (!notes.isEmpty()) {
            text.setTextSize(noteSize());
            for (int i = 0; i < n; i++) noteW[i] = notes.get(i).isEmpty() ? 0 : text.measureText(notes.get(i));
            text.setTextSize(textSize());
        }
        if (!grid) {
            float x = 0;
            for (int i = 0; i < n; i++) {
                cw[i] = Math.max(minCell, text.measureText(items.get(i)) + (noteW[i] > 0 ? noteGap() + noteW[i] : 0) + 2 * pad);
                ch[i] = getHeight();
                cx[i] = x;
                x += cw[i];
            }
            contentSize = x;
            return;
        }
        // 격자: 칸 폭을 기본 폭의 배수로 맞춰 줄마다 세로로 가지런하게 놓는다.
        // 한자(뜻·음을 곁들이는 후보)는 모두 한 칸씩: 칸은 가장 넓은 후보에 맞추고, 긴 뜻은 칸에 맞게 줄인다 (drawWithNote).
        boolean oneCell = !notes.isEmpty();
        float least = Math.max(minCell, Ui.dp(getContext(), 64));
        if (oneCell) for (String s : items) least = Math.max(least, text.measureText(s) + 2 * pad);
        int columns = Math.max(1, oneCell ? (int) (width / least) : Math.round(width / least));
        float unit = width / columns;
        float x = 0, y = 0, rowH = rowHeight();
        for (int i = 0; i < n; i++) {
            float w = oneCell ? unit : Math.min(width, (float) Math.ceil((text.measureText(items.get(i)) + 2 * pad) / unit) * unit);
            if (x > 0 && x + w > width + 0.5f) {
                x = 0;
                y += rowH;
            }
            cx[i] = x;
            cy[i] = y;
            cw[i] = w;
            ch[i] = rowH;
            x += w;
        }
        contentSize = n == 0 ? 0 : y + rowH;
    }

    private float textSize() {
        return Ui.dp(getContext(), grid ? 19 : 18);
    }

    private float noteSize() {
        return Ui.dp(getContext(), 12);
    }

    /** 막대에서 후보와 곁들이는 글 사이. */
    private float noteGap() {
        return Ui.dp(getContext(), 4);
    }

    /** 격자의 줄 높이: 뜻·음을 글자 아래에 적을 때는 조금 더 높다. */
    private float rowHeight() {
        for (String s : notes) if (!s.isEmpty()) return rowH + Ui.dp(getContext(), 10);
        return rowH;
    }

    private int maxScroll() {
        float visible = grid ? getHeight() : getWidth() - buttonsWidth();
        return Math.max(0, Math.round(contentSize - visible));
    }

    private void scrollTo(int s) {
        int v = Math.max(0, Math.min(maxScroll(), s));
        if (v != scroll) {
            scroll = v;
            invalidate();
        }
    }

    /** 스페이스로 고른 후보가 보이게 넘긴다. */
    private void reveal(int i) {
        if (i >= cx.length) return;
        float visible = grid ? getHeight() : getWidth() - buttonsWidth();
        float start = grid ? cy[i] : cx[i], size = grid ? ch[i] : cw[i];
        if (start < scroll) scrollTo(Math.round(start));
        else if (start + size > scroll + visible) scrollTo(Math.round(start + size - visible));
    }

    private int hit(float x, float y) {
        float px = grid ? x : x + scroll, py = grid ? y + scroll : y;
        if (buttonsOnly()) return -1;
        for (int i = 0; i < cx.length; i++) {
            if (px >= cx[i] && px < cx[i] + cw[i] && py >= cy[i] && py < cy[i] + ch[i]) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean r = gestures.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            pressed = -1;
            pressedExpand = pressedClose = false;
            invalidate();
        }
        return r;
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(grid ? scroller.getCurrY() : scroller.getCurrX());
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (theme == null) return;
        if (grid) {   // drawColor는 부모가 자식을 자르지 않으면 위의 후보 막대까지 덮는다
            fill.setColor(theme.background);
            c.drawRect(0, 0, getWidth(), getHeight(), fill);
        }
        float right = getWidth() - buttonsWidth();
        text.getFontMetrics(fm);
        float radius = theme.metro ? 0 : Ui.dp(getContext(), 8), inset = Ui.dp(getContext(), 3);
        c.save();
        c.clipRect(0, 0, grid ? getWidth() : right, getHeight());
        for (int i = 0; i < cx.length && !buttonsOnly(); i++) {
            float x = grid ? cx[i] : cx[i] - scroll, y = grid ? cy[i] - scroll : 0;
            if (x + cw[i] < 0 || x > right || y + ch[i] < 0 || y > getHeight()) continue;
            if (i == pressed || i == highlight) {
                fill.setColor(i == pressed ? theme.keyPressed : theme.key);
                tmp.set(x + inset, y + inset, x + cw[i] - inset, y + ch[i] - inset);
                c.drawRoundRect(tmp, radius, radius, fill);
            }
            text.setColor(theme.text);
            text.setFakeBoldText(i == 0 && highlight < 0 && !grid && notes.isEmpty());   // 스페이스로 들어갈 첫 후보 (한자는 눌러야 들어간다)
            float mid = x + cw[i] / 2f, base = y + ch[i] / 2f - (fm.ascent + fm.descent) / 2f;
            String note = i < notes.size() ? notes.get(i) : "";
            // 격자에서 뜻이 없는 한자도 뜻이 있는 한자와 같은 높이에 놓는다
            if (note.isEmpty()) c.drawText(items.get(i), mid, grid && ch[i] > rowH ? base - Ui.dp(getContext(), 8) : base, text);
            else drawWithNote(c, items.get(i), note, mid, base, cw[i]);
        }
        text.setFakeBoldText(false);
        c.restore();
        if (!grid) {
            if (closable) drawClose(c, right);
            if (expandable) drawExpand(c, getWidth() - expandW);
        }
    }

    /** 후보와 뜻·음: 막대에서는 나란히(可 옳을 가), 격자에서는 글자 아래에 작게. */
    private void drawWithNote(Canvas c, String item, String note, float mid, float base, float cell) {
        float itemX = mid, noteX = mid, noteBase = base;
        if (grid) {
            base -= Ui.dp(getContext(), 8);
            noteBase = base + Ui.dp(getContext(), 19);
        } else {
            float itemW = text.measureText(item);
            text.setTextSize(noteSize());
            float noteW = text.measureText(note);
            text.setTextSize(textSize());
            float start = mid - (itemW + noteGap() + noteW) / 2f;
            itemX = start + itemW / 2f;
            noteX = start + itemW + noteGap() + noteW / 2f;
        }
        c.drawText(item, itemX, base, text);
        text.setFakeBoldText(false);
        text.setTextSize(noteSize());
        text.setColor(theme.hint);
        if (grid) {   // 칸보다 긴 뜻은 글자를 조금 줄이고, 그래도 넘치면 줄임표로 자른다
            float room = cell - Ui.dp(getContext(), 6), w = text.measureText(note);
            if (w > room) {
                text.setTextSize(Math.max(Ui.dp(getContext(), 9), noteSize() * room / w));
                note = TextUtils.ellipsize(note, text, room, TextUtils.TruncateAt.END).toString();
            }
        }
        c.drawText(note, noteX, noteBase, text);
        text.setTextSize(textSize());
    }

    private void drawClose(Canvas c, float left) {
        float x = left + expandW / 2f, y = getHeight() / 2f, r = Ui.dp(getContext(), 5);
        if (pressedClose) {
            fill.setColor(theme.keyPressed);
            c.drawCircle(x, y, Math.min(expandW, getHeight()) * 0.4f, fill);
        }
        fill.setColor(theme.text);
        fill.setStrokeWidth(Ui.dp(getContext(), 2));
        fill.setStrokeCap(Metro.on ? Paint.Cap.BUTT : Paint.Cap.ROUND);
        c.drawLine(x - r, y - r, x + r, y + r, fill);
        c.drawLine(x - r, y + r, x + r, y - r, fill);
    }

    private void drawExpand(Canvas c, float left) {
        float cxm = left + expandW / 2f, cym = getHeight() / 2f;
        if (pressedExpand) {
            fill.setColor(theme.keyPressed);
            c.drawCircle(cxm, cym, Math.min(expandW, getHeight()) * 0.4f, fill);
        }
        fill.setColor(theme.text);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(Ui.dp(getContext(), 2));
        fill.setStrokeCap(Metro.on ? Paint.Cap.BUTT : Paint.Cap.ROUND);   // Metro: 끝을 자른 각진 꺾쇠
        fill.setStrokeJoin(Metro.on ? Paint.Join.MITER : Paint.Join.ROUND);
        float hw = Ui.dp(getContext(), 6), hh = Ui.dp(getContext(), 3.5f) * (expanded ? -1 : 1);
        chevron.reset();
        chevron.moveTo(cxm - hw, cym - hh);
        chevron.lineTo(cxm, cym + hh);
        chevron.lineTo(cxm + hw, cym - hh);
        c.drawPath(chevron, fill);
        fill.setStyle(Paint.Style.FILL);
        fill.setStrokeJoin(Paint.Join.MITER);
    }
}
