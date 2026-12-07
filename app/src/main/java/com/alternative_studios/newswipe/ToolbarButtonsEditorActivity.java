package com.alternative_studios.newswipe;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;
import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.ExpressiveSwitch;
import com.alternative_studios.newswipe.ui.IconButton;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * 도구 막대 버튼을 켜고 끄고, 왼쪽·오른쪽 중 어디에 어떤 순서로 둘지 바꾸는 화면 (도구 막대 버튼 사용자화).
 * 한 카드 안에 '왼쪽'·'오른쪽' 제목을 두고, ≡를 잡고 끌면 제목을 넘어 다른 쪽으로도 옮길 수 있다.
 */
public final class ToolbarButtonsEditorActivity extends EditorActivity {

    private LinearLayout keyList, preview;
    /** 줄을 끌어 순서를 바꾼다 (목록을 만들 때마다 새로). */
    private DragReorder drag;
    /** 목록 안의 '오른쪽' 제목. 이보다 위의 줄은 왼쪽, 아래의 줄은 오른쪽 버튼이다. */
    private View rightHeader;
    private KeyboardTheme keyboardTheme;

    @Override
    String title() {
        return L.t("도구 막대 버튼 사용자화", "Customize toolbar buttons");
    }

    @Override
    void prepare() {
        keyboardTheme = KeyboardTheme.of(this);
    }

    @Override
    void render() {
        list.removeAllViews();
        TextView note = text(L.t("버튼을 켜고 끄거나, 오른쪽의 ≡를 잡고 끌어 순서를 바꿉니다.", "Turn buttons on or off, or drag ≡ on the right to reorder."), 13, hintColor);
        note.setPadding(Ui.dp(this, 4), 0, 0, Ui.dp(this, 4));
        if (Metro.on) note.setPadding(0, 0, 0, Ui.dp(this, 4));   // Metro: 다른 줄과 같은 왼쪽 선
        list.addView(note);

        // 미리보기: 키보드 색으로 그린 도구 막대. 눌러도 반응하지 않는다.
        preview = new LinearLayout(this);
        preview.setGravity(Gravity.CENTER_VERTICAL);
        preview.setBackground(Ui.round(keyboardTheme.background, Ui.dp(this, 16)));
        preview.setPadding(Ui.dp(this, prefs.padLeftDp()), Ui.dp(this, 4), Ui.dp(this, prefs.padRightDp()), Ui.dp(this, 4));
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(this, 12);
        list.addView(preview, plp);

        // 버튼 목록: '왼쪽' 제목, 왼쪽 버튼들, '오른쪽' 제목, 오른쪽 버튼들
        LinearLayout keys = DragReorder.card(list, cardColor);
        keyList = keys;
        drag = new DragReorder(keys, 1, this::saveOrder);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.topMargin = Ui.dp(this, 12);
        list.addView(keys, klp);
        String[][] order = prefs.toolOrder();
        keys.addView(header(L.t("왼쪽", "Left"), false));
        // 쓸 수 없는 버튼(온라인 기능을 쓸 수 없을 때의 번역 버튼)은 목록에 없다. 순서를 저장할 때 빠진 버튼은
        // 기본으로 붙던 쪽 끝에 다시 붙는다 (ToolbarButtons.order).
        for (String id : order[0]) if (prefs.toolAvailable(id)) keys.addView(buttonRow(id));
        rightHeader = header(L.t("오른쪽", "Right"), true);
        keys.addView(rightHeader);
        for (String id : order[1]) if (prefs.toolAvailable(id)) keys.addView(buttonRow(id));
        updatePreview();
        list.addView(ResetDialog.button(this, L.t("도구 막대 버튼 사용자화", "Customize toolbar buttons"), () -> {
            prefs.resetToolButtons();
            render();
        }));
    }

    /** 목록 안의 구역 제목 ('왼쪽'·'오른쪽'). 끌던 줄이 지나가면 함께 밀려나지만 직접 잡을 수는 없다. */
    private View header(String label, boolean divided) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (divided) {
            View line = new View(this);
            line.setBackgroundColor(hintColor & 0x00FFFFFF | 0x33000000);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.max(1, Ui.dp(this, 1)));
            llp.leftMargin = llp.rightMargin = Ui.dp(this, 10);
            llp.topMargin = Ui.dp(this, 6);
            box.addView(line, llp);
        }
        TextView t = text(label, 13, accentColor);
        t.setTypeface(Ui.bold(this));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, divided ? 10 : 8), Ui.dp(this, 10), Ui.dp(this, 4));
        box.addView(t);
        box.setBackgroundColor(cardColor);   // 끌던 줄이 지나갈 때 아래 줄이 비치지 않게
        if (Metro.on) {
            // Metro: 구분선·띠 없이 다른 소제목처럼 강조색의 가는 소문자
            if (divided) box.removeViewAt(0);
            box.setBackgroundColor(bg);
            t.setText(Metro.lower(label));
            Metro.text(t, 22, Metro.light(), 13);
            t.setPadding(0, Ui.dp(this, divided ? 18 : 6), 0, Ui.dp(this, 2));
        }
        return box;
    }

    /** 버튼 한 줄: 이름·설명, 켜고 끄기, 끌어서 옮기는 손잡이(≡). */
    private View buttonRow(String id) {
        LinearLayout row = new LinearLayout(this);
        row.setTag(id);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        row.setBackground(Ui.round(cardColor, Ui.dp(this, 12)));   // 끌어 올렸을 때 아래 줄이 비치지 않게
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(ToolbarButtons.label(id), 16, textColor);
        texts.addView(name);
        String hint = ToolbarButtons.hint(id);
        TextView hintView = hint == null ? null : text(hint, 12, hintColor);
        if (hintView != null) texts.addView(hintView);
        metroRow(row, name, hintView);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ExpressiveSwitch sw = new ExpressiveSwitch(this, accentColor, onAccentColor, hintColor, cardColor);
        sw.setCheckedImmediately(prefs.toolShown(id));
        sw.setContentDescription(L.t(ToolbarButtons.label(id) + " 표시", "Show " + ToolbarButtons.label(id)));
        sw.setOnCheckedChangeListener(checked -> {
            prefs.setToolShown(id, checked);
            updatePreview();
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = Ui.dp(this, 8);
        row.addView(sw, slp);

        drag.addHandle(row, ToolbarButtons.label(id), hintColor);
        return row;
    }

    /** 목록의 줄 순서대로 왼쪽·오른쪽 배치를 저장한다. */
    private void saveOrder() {
        List<String> left = new ArrayList<>(), right = new ArrayList<>();
        boolean isRight = false;
        for (int i = 0; i < keyList.getChildCount(); i++) {
            View v = keyList.getChildAt(i);
            if (v == rightHeader) isRight = true;
            else if (v.getTag() instanceof String) (isRight ? right : left).add((String) v.getTag());
        }
        // 목록에 없는(지금 쓸 수 없는) 버튼은 저장돼 있던 자리 그대로 둔다: 같은 쪽에서 원래 바로 앞에 있던 버튼 뒤에 끼운다.
        String[][] saved = prefs.toolOrder();
        for (int side = 0; side < 2; side++) {
            List<String> out = side == 0 ? left : right;
            for (int i = 0; i < saved[side].length; i++) {
                String id = saved[side][i];
                if (prefs.toolAvailable(id)) continue;
                int at = 0;
                for (int j = i - 1; j >= 0; j--) {
                    int k = out.indexOf(saved[side][j]);
                    if (k >= 0) {
                        at = k + 1;
                        break;
                    }
                }
                out.add(at, id);
            }
        }
        prefs.setToolOrder(left.toArray(new String[0]), right.toArray(new String[0]));
        updatePreview();
    }

    /** 켜 둔 버튼만 지금 배치대로 키보드 색의 도구 막대에 그린다. */
    private void updatePreview() {
        preview.removeAllViews();
        String[][] order = prefs.toolOrder();
        for (String id : order[0]) addPreviewButton(id);
        preview.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        for (String id : order[1]) addPreviewButton(id);
    }

    private void addPreviewButton(String id) {
        if (!prefs.toolShown(id)) return;
        IconButton b = new IconButton(this, ToolbarButtons.icon(id), keyboardTheme.text, keyboardTheme.keyPressed,
                ToolbarButtons.label(id));
        b.setToolbarStyle(keyboardTheme, Ui.dp(this, 40));
        b.setClickable(false);
        b.setFocusable(false);
        preview.addView(b, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
    }

    /** Metro: 줄을 다른 설정 줄처럼 (크고 가는 이름, 카드 없이 바탕색, 왼쪽 선 맞춤). 끌어 올려도 아래 줄이 비치지 않게 바탕을 칠한다. */
    private void metroRow(LinearLayout row, TextView name, TextView hint) {
        if (!Metro.on) return;
        row.setPadding(0, row.getPaddingTop(), row.getPaddingRight(), row.getPaddingBottom());
        row.setBackground(Ui.round(bg, 0));
        Metro.text(name, 20, Metro.light(), 16);
        if (hint != null) Metro.text(hint, 14, Metro.regular(), 12);
    }
}
