package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * 색 고르기 창 (내 테마 편집). 시스템 색 고르기 대신 한 화면에서 끝나게 만든다.
 * <ul>
 *   <li>맨 위: 원래 색과 새 색을 나란히 (원래 색을 누르면 되돌아간다), 새 색 위에 색 코드.</li>
 *   <li>채도·밝기 판(가로 채도, 세로 밝기)과 색상 막대: 끌면 바로 바뀐다.</li>
 *   <li>색 코드 칸: #RRGGBB를 적으면 바로 따라간다 (#RGB도 된다).</li>
 *   <li>이 테마의 다른 색, 최근에 고른 색, 추천 색: 눌러서 바로 고른다 (같은 색으로 맞추기 쉽게).</li>
 * </ul>
 * 확인을 눌러야 고른 색이 넘어가고, 최근에 고른 색에 남는다.
 */
final class ColorPickerDialog {
    private ColorPickerDialog() {
    }

    /** 추천 색: 흰색·회색·검정, 옅은 색, 또렷한 색, 짙은 색. */
    private static final int[] SUGGESTED = {
            0xFFFFFFFF, 0xFFE6E8EC, 0xFFBDC1C6, 0xFF80868B, 0xFF5F6368, 0xFF3A3B40, 0xFF1B1C1F, 0xFF000000,
            0xFFFCE4EC, 0xFFFFE9E3, 0xFFFFF3B0, 0xFFE0F2EF, 0xFFDDEBFA, 0xFFEDE7F6, 0xFFF6F4EF, 0xFFE8DCC4,
            0xFFE05A87, 0xFFFF6F4F, 0xFFFBC02D, 0xFF13A08A, 0xFF2F7AE5, 0xFF7E57C2, 0xFFD93025, 0xFF188038,
            0xFF5D2A3A, 0xFF4A2219, 0xFF3E2F1C, 0xFF1E3D38, 0xFF1A3350, 0xFF35294F, 0xFF0E1A2B, 0xFF1E2A22,
    };
    private static final int PER_ROW = 8, MAX_RECENT = PER_ROW;
    private static final String STORE = "color_picker", RECENT = "recent";

    /**
     * 창을 연다.
     *
     * @param themeColors 이 테마가 쓰는 다른 색 (같은 색으로 맞추기 쉽게 보인다. 없으면 빈 배열)
     * @param onPick      확인을 누르면 고른 색 (불투명)으로
     */
    static void show(Activity a, String title, int initial, int[] themeColors, IntConsumer onPick) {
        show(a, title, initial, themeColors, onPick, new Extra[0]);
    }

    /** 창 왼쪽 아래에 더하는 버튼: 이름과 누르면 할 일. */
    static final class Extra {
        final String label;
        final Runnable action;

        Extra(String label, Runnable action) {
            this.label = label;
            this.action = action;
        }
    }

    /**
     * {@link #show}와 같되 창 왼쪽 아래에 버튼을 (둘까지) 더한다 (예: 글자 색을 '키 색에 알맞게', '글자 키와 같게').
     */
    static void show(Activity a, String title, int initial, int[] themeColors, IntConsumer onPick, Extra... extras) {
        Picker p = new Picker(a, title, initial | 0xFF000000, themeColors, onPick);
        p.extras = extras;
        p.open();
    }

    private static final class Picker {
        final Activity a;
        final Context dc;
        final AppTheme colors;
        final String title;
        final int initial;
        final int[] themeColors;
        final IntConsumer onPick;
        Extra[] extras = new Extra[0];
        float hue, sat, val;
        int color;
        SvPanel sv;
        HueBar hueBar;
        Compare compare;
        EditText hex;
        boolean writingHex;
        final List<Swatch> swatches = new ArrayList<>();

        Picker(Activity a, String title, int initial, int[] themeColors, IntConsumer onPick) {
            this.a = a;
            this.dc = AppTheme.dialogContext(a);
            this.colors = AppTheme.of(a);
            this.title = title;
            this.initial = initial;
            this.themeColors = themeColors;
            this.onPick = onPick;
            float[] hsv = CustomTheme.toHsv(initial);
            hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
            color = initial;
        }

        void open() {
            int pad = Ui.dp(dc, 20);
            LinearLayout box = new LinearLayout(dc);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(pad, Ui.dp(dc, 2), pad, Ui.dp(dc, 4));

            compare = new Compare(dc);
            compare.setOnTouchListener((v, e) -> {
                // 왼쪽(원래 색)을 누르면 되돌린다
                if (e.getAction() == MotionEvent.ACTION_UP && e.getX() < v.getWidth() / 2f) setColor(initial, null);
                return true;
            });
            compare.setContentDescription(L.t("원래 색과 새 색. 원래 색을 누르면 되돌립니다", "Original and new color. Tap the original to go back"));
            box.addView(compare, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(dc, 44)));

            sv = new SvPanel(dc);
            LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(dc, 168));
            svp.topMargin = Ui.dp(dc, 14);
            box.addView(sv, svp);

            hueBar = new HueBar(dc);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(dc, 36));
            hp.topMargin = Ui.dp(dc, 10);
            box.addView(hueBar, hp);

            // 색 코드
            LinearLayout hexRow = new LinearLayout(dc);
            hexRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView hexLabel = label(L.t("색 코드", "Color code"));
            hexRow.addView(hexLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            hex = new EditText(dc);
            hex.setSingleLine(true);
            hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
            hex.setTypeface(Typeface.MONOSPACE);
            hex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            hex.setGravity(Gravity.CENTER);
            hex.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            hex.setContentDescription(L.t("색 코드", "Color code"));
            hex.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override public void afterTextChanged(Editable s) {
                    if (writingHex) return;
                    String t = s.toString().trim();
                    // #RGB는 세 글자에서 멈춘 것인지 더 적는 중인지 모르므로 여섯 글자일 때만 따라간다
                    if (t.replace("#", "").length() != 6) return;
                    Integer c = CustomTheme.parseHex(t);
                    if (c != null) setColor(c, hex);
                }
            });
            hex.setOnFocusChangeListener((v, has) -> {
                if (has) return;
                Integer c = CustomTheme.parseHex(hex.getText().toString());   // 칸을 떠날 때는 #RGB도 읽는다
                if (c != null) setColor(c, null);
                else writeHex();   // 읽지 못하면 지금 색으로 되돌린다
            });
            hexRow.addView(hex, new LinearLayout.LayoutParams(Ui.dp(dc, 128), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams hrp = SettingsWidgets.matchWrap();
            hrp.topMargin = Ui.dp(dc, 6);
            box.addView(hexRow, hrp);

            // 고르기 쉬운 색들
            List<Integer> mine = new ArrayList<>();
            for (int c : themeColors) if (!mine.contains(c | 0xFF000000)) mine.add(c | 0xFF000000);
            if (!mine.isEmpty()) addSwatches(box, L.t("이 테마의 색", "Colors in this theme"), mine);
            List<Integer> recent = recent(a);
            if (!recent.isEmpty()) addSwatches(box, L.t("최근에 고른 색", "Recent colors"), recent);
            List<Integer> suggested = new ArrayList<>();
            for (int c : SUGGESTED) suggested.add(c);
            addSwatches(box, L.t("추천 색", "Suggested colors"), suggested);

            ScrollView scroll = new ScrollView(dc);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.addView(box);
            writeHex();
            AppDialog.Builder b = AppTheme.accentBuilder(dc)
                    .setTitle(title)
                    .setView(scroll)
                    .setPositiveButton(L.t("확인", "OK"), (d, w) -> {
                        Integer typed = CustomTheme.parseHex(hex.getText().toString());
                        if (typed != null && hex.hasFocus()) color = typed;   // 적고 바로 확인을 눌렀을 때
                        remember(a, color);
                        onPick.accept(color);
                    })
                    .setNegativeButton(L.t("취소", "Cancel"), null);
            if (extras.length > 0) b.setNeutralButton(extras[0].label, (d, w) -> extras[0].action.run());
            if (extras.length > 1) b.setSecondNeutralButton(extras[1].label, (d, w) -> extras[1].action.run());
            b.show();
        }

        private TextView label(String s) {
            TextView t = new TextView(dc);
            t.setText(s);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            t.setTextColor(colors.hint);
            return t;
        }

        private void addSwatches(LinearLayout box, String name, List<Integer> list) {
            TextView h = label(name);
            h.setPadding(0, Ui.dp(dc, 14), 0, Ui.dp(dc, 2));
            box.addView(h);
            for (int i = 0; i < list.size(); i += PER_ROW) {
                LinearLayout row = new LinearLayout(dc);
                for (int j = i; j < i + PER_ROW; j++) {
                    View cell;
                    if (j < list.size()) {
                        Swatch s = new Swatch(dc, list.get(j));
                        swatches.add(s);
                        s.setOnClickListener(v -> setColor(((Swatch) v).value, null));
                        cell = s;
                    } else {
                        cell = new View(dc);
                    }
                    row.addView(cell, new LinearLayout.LayoutParams(0, Ui.dp(dc, 40), 1f));
                }
                box.addView(row, SettingsWidgets.matchWrap());
            }
        }

        /** 색을 바꾸고 다른 조각들을 맞춘다. from(바꾼 조각)은 그대로 둔다. hsv는 그 조각이 이미 정했으면 다시 계산하지 않는다. */
        void setColor(int c, View from) {
            c |= 0xFF000000;
            if (from != sv && from != hueBar) {
                float[] hsv = CustomTheme.toHsv(c);
                // 회색·검정은 색상이 없으므로 고르던 색상을 그대로 둔다 (막대가 빨강으로 튀지 않게)
                if (hsv[1] > 0.001f && hsv[2] > 0.001f) hue = hsv[0];
                sat = hsv[1];
                val = hsv[2];
            }
            color = c;
            if (from != hex) writeHex();
            sv.invalidate();
            hueBar.invalidate();
            compare.invalidate();
            for (Swatch s : swatches) s.invalidate();
        }

        void fromHsv(View from) {
            setColor(CustomTheme.fromHsv(hue, sat, val), from);
        }

        void writeHex() {
            writingHex = true;
            hex.setText(CustomTheme.hex(color));
            hex.setSelection(hex.getText().length());
            writingHex = false;
        }

        // ------------------------------------------------------------ 조각들

        /** 원래 색(왼쪽)과 새 색(오른쪽)을 붙인 알약. 새 색 위에 색 코드. */
        final class Compare extends View {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF r = new RectF();

            Compare(Context c) {
                super(c);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(Ui.dp(c, 14));
                p.setTypeface(Typeface.MONOSPACE);
            }

            @Override
            protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight(), rad = h / 2f;
                p.setStyle(Paint.Style.FILL);
                c.save();
                c.clipRect(0, 0, w * 0.32f, h);
                p.setColor(initial);
                r.set(0, 0, w, h);
                c.drawRoundRect(r, rad, rad, p);
                c.restore();
                c.save();
                c.clipRect(w * 0.32f, 0, w, h);
                p.setColor(color);
                c.drawRoundRect(r, rad, rad, p);
                c.restore();
                ring(c, p, r, rad, colors.hint);
                p.setStyle(Paint.Style.FILL);
                p.setColor(CustomTheme.onColor(color));
                Paint.FontMetrics fm = p.getFontMetrics();
                c.drawText(CustomTheme.hex(color), w * 0.66f, h / 2f - (fm.ascent + fm.descent) / 2f, p);
                p.setColor(CustomTheme.onColor(initial));
                p.setTextSize(Ui.dp(getContext(), 11));
                fm = p.getFontMetrics();
                c.drawText(L.t("원래", "Before"), w * 0.16f, h / 2f - (fm.ascent + fm.descent) / 2f, p);
                p.setTextSize(Ui.dp(getContext(), 14));
            }
        }

        /** 채도(가로)·밝기(세로) 판. */
        final class SvPanel extends View {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF r = new RectF();
            private float shaderHue = -1;
            private int shaderW, shaderH;

            SvPanel(Context c) {
                super(c);
                setContentDescription(L.t("채도와 밝기", "Saturation and brightness"));
            }

            @Override
            protected void onDraw(Canvas c) {
                int w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                float rad = Ui.dp(getContext(), 14);
                if (shaderHue != hue || shaderW != w || shaderH != h) {
                    p.setShader(new LinearGradient(0, 0, w, 0, 0xFFFFFFFF, CustomTheme.fromHsv(hue, 1, 1), Shader.TileMode.CLAMP));
                    shade.setShader(new LinearGradient(0, 0, 0, h, 0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
                    shaderHue = hue;
                    shaderW = w;
                    shaderH = h;
                }
                r.set(0, 0, w, h);
                c.drawRoundRect(r, rad, rad, p);
                c.drawRoundRect(r, rad, rad, shade);
                thumb(c, sat * w, (1 - val) * h, color);
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        getParent().requestDisallowInterceptTouchEvent(true);   // 창의 스크롤이 가로채지 않게
                        // fall through
                    case MotionEvent.ACTION_MOVE:
                        sat = clamp01(e.getX() / Math.max(1, getWidth()));
                        val = 1 - clamp01(e.getY() / Math.max(1, getHeight()));
                        fromHsv(this);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    default:
                        return true;
                }
            }
        }

        /** 색상 막대. */
        final class HueBar extends View {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF r = new RectF();
            private int shaderW;

            HueBar(Context c) {
                super(c);
                setContentDescription(L.t("색상", "Hue"));
            }

            @Override
            protected void onDraw(Canvas c) {
                int w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                float bar = Ui.dp(getContext(), 14), knob = h / 2f - Ui.dp(getContext(), 2);
                float l = knob, rt = w - knob;
                if (shaderW != w) {
                    int[] hues = new int[7];
                    for (int i = 0; i < 7; i++) hues[i] = CustomTheme.fromHsv(i * 60f, 1, 1);
                    p.setShader(new LinearGradient(l, 0, rt, 0, hues, null, Shader.TileMode.CLAMP));
                    shaderW = w;
                }
                r.set(l - bar / 2f, h / 2f - bar / 2f, rt + bar / 2f, h / 2f + bar / 2f);
                c.drawRoundRect(r, bar / 2f, bar / 2f, p);
                thumb(c, l + (rt - l) * hue / 360f, h / 2f, CustomTheme.fromHsv(hue, 1, 1));
            }

            @Override
            public boolean onTouchEvent(MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        getParent().requestDisallowInterceptTouchEvent(true);
                        // fall through
                    case MotionEvent.ACTION_MOVE:
                        float knob = getHeight() / 2f - Ui.dp(getContext(), 2);
                        float span = Math.max(1, getWidth() - knob * 2);
                        hue = clamp01((e.getX() - knob) / span) * 359.9f;
                        // 회색을 고른 채 색상을 바꾸면 바뀐 것이 보이도록 채도·밝기를 조금 올린다
                        if (sat < 0.05f) sat = 0.6f;
                        if (val < 0.05f) val = 0.6f;
                        fromHsv(this);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    default:
                        return true;
                }
            }
        }

        /** 동그란 색 칸: 지금 색이면 ✓. */
        final class Swatch extends View {
            final int value;
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF r = new RectF();

            Swatch(Context c, int value) {
                super(c);
                this.value = value;
                setClickable(true);
                setFocusable(true);
                setContentDescription(CustomTheme.hex(value));
            }

            @Override
            protected void onDraw(Canvas c) {
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                float rad = Math.min(cx, cy) - Ui.dp(getContext(), 3);
                p.setStyle(Paint.Style.FILL);
                p.setColor(value);
                c.drawCircle(cx, cy, rad, p);
                r.set(cx - rad, cy - rad, cx + rad, cy + rad);
                ring(c, p, r, rad, colors.hint);
                if ((value & 0xFFFFFF) == (color & 0xFFFFFF)) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(Ui.dp(getContext(), 2));
                    p.setStrokeCap(Paint.Cap.ROUND);
                    p.setColor(CustomTheme.onColor(value));
                    c.drawLine(cx - rad * 0.38f, cy + rad * 0.02f, cx - rad * 0.1f, cy + rad * 0.3f, p);
                    c.drawLine(cx - rad * 0.1f, cy + rad * 0.3f, cx + rad * 0.4f, cy - rad * 0.28f, p);
                }
            }
        }

        /** 손잡이: 색을 채운 동그라미에 흰 테두리와 가는 어두운 테두리 (어느 바탕에서도 보이게). */
        private void thumb(Canvas c, float x, float y, int fillColor) {
            float rad = Ui.dp(dc, 11);
            Paint p = thumbPaint;
            p.setStyle(Paint.Style.FILL);
            p.setColor(fillColor);
            c.drawCircle(x, y, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Ui.dp(dc, 3));
            p.setColor(0xFFFFFFFF);
            c.drawCircle(x, y, rad, p);
            p.setStrokeWidth(Ui.dp(dc, 1));
            p.setColor(0x66000000);
            c.drawCircle(x, y, rad + Ui.dp(dc, 2), p);
        }

        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        /** 바탕에 묻히는 색도 보이게 가는 테두리. */
        private void ring(Canvas c, Paint p, RectF r, float rad, int hint) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Ui.dp(dc, 1));
            p.setColor((hint & 0x00FFFFFF) | 0x55000000);
            c.drawRoundRect(r, rad, rad, p);
        }
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    // ---------------------------------------------------------------- 최근에 고른 색

    private static SharedPreferences store(Context c) {
        return c.getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    static List<Integer> recent(Context c) {
        return parseRecent(store(c).getString(RECENT, ""));
    }

    private static void remember(Context c, int color) {
        store(c).edit().putString(RECENT, joinRecent(addRecent(recent(c), color))).apply();
    }

    /** "#RRGGBB,#RRGGBB,…"를 색 목록으로 (읽지 못하는 것은 건너뛴다). */
    static List<Integer> parseRecent(String s) {
        List<Integer> out = new ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        for (String part : s.split(",")) {
            Integer c = CustomTheme.parseHex(part);
            if (c != null && !out.contains(c) && out.size() < MAX_RECENT) out.add(c);
        }
        return out;
    }

    /** 색을 맨 앞에 넣는다 (이미 있으면 앞으로 옮기고, 넘치면 오래된 것부터 버린다). */
    static List<Integer> addRecent(List<Integer> list, int color) {
        List<Integer> out = new ArrayList<>(list);
        Integer c = color | 0xFF000000;
        out.remove(c);
        out.add(0, c);
        while (out.size() > MAX_RECENT) out.remove(out.size() - 1);
        return out;
    }

    static String joinRecent(List<Integer> list) {
        StringBuilder b = new StringBuilder();
        for (int c : list) {
            if (b.length() > 0) b.append(',');
            b.append(CustomTheme.hex(c));
        }
        return b.toString();
    }
}
