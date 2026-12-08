package com.alternative_studios.newswipe;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;

import com.alternative_studios.newswipe.keyboard.BottomKeys;
import com.alternative_studios.newswipe.keyboard.CustomTheme;
import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.keyboard.Key;
import com.alternative_studios.newswipe.keyboard.KeyboardLayout;
import com.alternative_studios.newswipe.keyboard.KeyboardView;
import com.alternative_studios.newswipe.ui.ClipChip;
import com.alternative_studios.newswipe.ui.EditChip;
import com.alternative_studios.newswipe.ui.Neu;
import com.alternative_studios.newswipe.ui.Ui;
import com.alternative_studios.newswipe.keyboard.KeyShape;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 내 테마: 여러 테마로 그린 키보드, 테마 화면(모드 줄·내 테마 카드), 테마 편집 화면, 색 고르기 창을 그려 PNG로 남긴다.
 * ./gradlew testOnlineDebugUnitTest -Probolectric --tests '*CustomThemeScreenshotTest' → app/build/screenshots/custom_*.png
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class CustomThemeScreenshotTest {

    /** 추천 스타일 몇 개와 여러 형태, 다크 모드로 그린 자판을 위아래로 잇는다. */
    @Test
    public void keyboards() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        List<CustomTheme.Starter> s = CustomTheme.starters();
        CustomTheme[] themes = {s.get(1).theme, s.get(5).theme, s.get(4).theme, s.get(6).theme, s.get(7).theme,
                s.get(12).theme.withFilled(false).withBorder(1).withShadow(60), s.get(18).theme, s.get(14).theme.withBold(true),
                s.get(1).theme.withShape(KeyShape.PILL).withBorderQ(3), s.get(7).theme.withShape(KeyShape.SQUIRCLE),
                s.get(1).theme.withShape(KeyShape.UNDERLINE).withStyle(CustomTheme.STYLE_FILLED).withLineQ(12).withLineLen(90).withLineRound(false), s.get(9).theme.withShape(KeyShape.KEYCAP).withShadow(40),
                s.get(6).theme.withShape(KeyShape.KEYCAP).withFilled(false).withBorderQ(5),
                s.get(4).theme.withRadius(CustomTheme.MAX_RADIUS),
                // 다크 모드 (자동으로 맞춘 색)
                CustomTheme.DEFAULT.forMode(true), s.get(7).theme.withShape(KeyShape.SQUIRCLE).forMode(true),
                s.get(1).theme.withShape(KeyShape.KEYCAP).withBorderQ(2).forMode(true),
                // 밑줄 추천 스타일 (노트는 라이트·다크)
                s.get(s.size() - 3).theme, s.get(s.size() - 2).theme, s.get(s.size() - 3).theme.forMode(true)};
        int width = context.getResources().getDisplayMetrics().widthPixels;
        Bitmap[] parts = new Bitmap[themes.length];
        int total = 0;
        for (int i = 0; i < themes.length; i++) {
            Map<String, Object> values = new HashMap<>(new Prefs(context).raw().getAll());
            values.put(Prefs.THEME_CUSTOM, true);
            values.putAll(themes[i].toValues());
            KeyboardPreview preview = KeyboardPreview.display(context, Prefs.detached(values), KeyboardTheme.custom(themes[i]));
            preview.setTab(i % 2 == 0 ? KeyboardPreview.TAB_KOREAN : KeyboardPreview.TAB_ENGLISH);
            preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
            assertTrue(preview.getMeasuredHeight() > 0);
            parts[i] = Bitmap.createBitmap(width, preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(parts[i]);
            c.drawColor(Color.WHITE);
            preview.draw(c);
            total += parts[i].getHeight();
        }
        Bitmap all = Bitmap.createBitmap(width, total, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(all);
        int y = 0;
        for (Bitmap b : parts) {
            c.drawBitmap(b, 0, y, null);
            y += b.getHeight();
        }
        save(all, "custom_keyboards");
    }

    /** 숫자 줄·도구 막대 색을 따로 고른 추천 스타일 (숫자 줄을 켜고): 라이트, 다크를 나란히 위아래로. */
    @Test
    public void numberAndToolbarColors() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        List<CustomTheme> themes = new java.util.ArrayList<>();
        for (CustomTheme.Starter st : CustomTheme.starters()) {
            boolean own = false;
            for (int i = CustomTheme.SLOT_NUMBER; i < CustomTheme.SLOTS; i++) {
                own |= st.theme.mode(i) != CustomTheme.defaultMode(i);
            }
            if (!own) continue;
            themes.add(st.theme);
            themes.add(st.theme.forMode(true));
        }
        assertTrue(themes.size() > 0);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        List<Bitmap> parts = new java.util.ArrayList<>();
        int total = 0;
        for (int i = 0; i < themes.size(); i++) {
            Map<String, Object> values = new HashMap<>(new Prefs(context).raw().getAll());
            values.put(Prefs.THEME_CUSTOM, true);
            values.put(Prefs.NUMBER_ROW, true);
            values.putAll(themes.get(i).toValues());
            KeyboardPreview preview = KeyboardPreview.display(context, Prefs.detached(values), KeyboardTheme.custom(themes.get(i)));
            preview.setTab(KeyboardPreview.TAB_ENGLISH);
            preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
            Bitmap b = Bitmap.createBitmap(width, preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.drawColor(Color.WHITE);
            preview.draw(c);
            parts.add(b);
            total += b.getHeight();
        }
        Bitmap all = Bitmap.createBitmap(width, total, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(all);
        int y = 0;
        for (Bitmap b : parts) {
            c.drawBitmap(b, 0, y, null);
            y += b.getHeight();
        }
        save(all, "custom_number_toolbar");
    }

    /**
     * 키캡 테마로 그린 자판 (커서 이동 조이스틱을 켜고): 그대로, 키를 누른 채 (누름 말풍선), 길게 누른 채 (길게 누름 말풍선),
     * 조이스틱에 파인 엔터 키를 누른 채, 조이스틱을 누른 채.
     * 아래에는 도구 막대 자리의 칩들 (복사한 내용, 선택 편집, 글자 버튼).
     */
    @Test
    public void keycapTouch() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        List<CustomTheme.Starter> s = CustomTheme.starters();
        CustomTheme[] themes = {s.get(1).theme.withShape(KeyShape.KEYCAP).withBorderQ(3),
                s.get(6).theme.withShape(KeyShape.KEYCAP).withFilled(false).withBorderQ(5),
                s.get(7).theme.withShape(KeyShape.SQUIRCLE).withBorderQ(4).forMode(true)};
        int width = context.getResources().getDisplayMetrics().widthPixels;
        List<Bitmap> parts = new java.util.ArrayList<>();
        for (CustomTheme t : themes) {
            for (int state = 0; state < 5; state++) {
                Map<String, Object> values = new HashMap<>(new Prefs(context).raw().getAll());
                values.put(Prefs.THEME_CUSTOM, true);
                values.put(Prefs.BOTTOM_CURSOR_KEY, true);
                values.put(Prefs.CURSOR_KEY_MODE, BottomKeys.CURSOR_MODE_JOYSTICK);
                values.putAll(t.toValues());
                KeyboardTheme kt = KeyboardTheme.custom(t);
                KeyboardPreview preview = KeyboardPreview.display(context, Prefs.detached(values), kt);
                preview.setTab(KeyboardPreview.TAB_ENGLISH);
                preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
                if (state > 0) {
                    java.lang.reflect.Field f = KeyboardPreview.class.getDeclaredField("keys");
                    f.setAccessible(true);
                    KeyboardView kv = (KeyboardView) f.get(preview);
                    kv.configure(350, 30, true, 100);   // 미리보기는 누름 말풍선을 끄고 그린다
                    Key target = null;
                    for (Key k : kv.getLayout().rows[1].keys) {
                        if (k.type == Key.CHAR && k.popup != null && k.popup.length > 1) {
                            target = k;
                            break;
                        }
                    }
                    // 3: 조이스틱에 파인 엔터 키, 4: 조이스틱
                    for (KeyboardLayout.Row row : kv.getLayout().rows) {
                        for (Key k : row.keys) {
                            if ((state == 3 && k.type == Key.ENTER) || (state == 4 && k.isJoystick())) target = k;
                        }
                    }
                    assertNotNull(target);
                    float x = target.rect.centerX(), y = target.rect.centerY();
                    long now = android.os.SystemClock.uptimeMillis();
                    kv.onTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0));
                    if (state == 2) ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS);
                }
                Bitmap b = Bitmap.createBitmap(width, preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(b);
                c.drawColor(Color.WHITE);
                preview.draw(c);
                parts.add(b);
            }
            parts.add(chips(context, KeyboardTheme.custom(t), width, false));
            parts.add(chips(context, KeyboardTheme.custom(t), width, true));
        }
        int total = 0;
        for (Bitmap b : parts) total += b.getHeight();
        Bitmap all = Bitmap.createBitmap(width, total, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(all);
        int y = 0;
        for (Bitmap b : parts) {
            c.drawBitmap(b, 0, y, null);
            y += b.getHeight();
        }
        save(all, "custom_keycap_touch");
    }

    /** 키캡 테마의 검색창 줄 (아이콘 + 글자 칸): 화면에 붙여 그린다 (글자가 그려지게). */
    @Test
    public void keycapSearchPill() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        KeyboardTheme t = KeyboardTheme.custom(CustomTheme.starters().get(1).theme.withShape(KeyShape.KEYCAP).withBorderQ(3));
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        int barH = Ui.dp(context, 48);
        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(t.background);
        LinearLayout[] pills = new LinearLayout[2];
        for (int n = 0; n < 2; n++) {
            LinearLayout row = new LinearLayout(context);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout pill = new LinearLayout(context);
            pill.setGravity(android.view.Gravity.CENTER_VERTICAL);
            pill.setBackground(Ui.round(t.functionKey, Ui.chipRadius(context)));
            Neu.apply(pill, t, t.functionKey, Ui.chipRadius(context));
            pill.setPadding(Ui.dp(context, 10), 0, Ui.dp(context, 12), 0);
            com.alternative_studios.newswipe.ui.IconButton glass = new com.alternative_studios.newswipe.ui.IconButton(context,
                    Icons.SEARCH, t.hint, t.keyPressed, null);
            glass.setClickable(false);
            pill.addView(glass, new LinearLayout.LayoutParams(Ui.dp(context, 28), LinearLayout.LayoutParams.MATCH_PARENT));
            android.widget.TextView text = new android.widget.TextView(context);
            text.setText(n == 0 ? "이모지 검색 (한글·영어)" : "번역할 내용 입력");
            text.setTextColor(t.hint);
            text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
            text.setGravity(android.view.Gravity.CENTER_VERTICAL);
            text.setPadding(Ui.dp(context, 6), 0, 0, 0);
            pill.addView(text, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.chipHeight(context, barH), 1f);
            row.addView(pill, lp);
            bar.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, barH));
            pills[n] = pill;
        }
        a.setContentView(bar);
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        View root = a.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        for (int i = 0; i < 3; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(barH * 2 + Ui.dp(context, 100), View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, barH * 2 + Ui.dp(context, 100));
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        }
        System.out.println("pill padding top=" + pills[0].getPaddingTop() + " bottom=" + pills[0].getPaddingBottom()
                + " h=" + pills[0].getHeight());
        Bitmap b = Bitmap.createBitmap(width, barH * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int[] at = new int[2];
        bar.getLocationInWindow(at);
        c.translate(-at[0], -at[1]);
        root.draw(c);
        save(b, "custom_keycap_search");
        assertTrue(pills[0].getPaddingBottom() > pills[0].getPaddingTop());
        // 여백만 바뀌고 안의 뷰가 옮겨지지 않으면 안 된다 (레이아웃 중에 바꾼 여백은 반영되지 않는다)
        View glass = pills[0].getChildAt(0);
        org.junit.Assert.assertEquals(pills[0].getHeight() - pills[0].getPaddingBottom(), glass.getBottom());
    }

    /** 도구 막대 자리의 칩들과 도구 버튼을 한 줄에 (pressed: 모두 누른 채). */
    private static Bitmap chips(Context context, KeyboardTheme t, int width, boolean pressed) {
        int barH = Ui.dp(context, 48);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(t.background);
        row.setPadding(Ui.dp(context, 6), 0, Ui.dp(context, 6), 0);
        ClipChip clip = new ClipChip(context, t.text, t.hint, t.key, t.keyPressed);
        clip.setLabel("복사한 글");
        row.addView(clip, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, barH));
        Neu.apply(clip, t, t.key, Ui.chipRadius(context));
        EditChip edit = new EditChip(context, Icons.COPY, "복사", t.text, t.key, t.keyPressed);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.chipHeight(context, barH), 1f);
        lp.leftMargin = lp.rightMargin = Ui.dp(context, 2);
        row.addView(edit, lp);
        Neu.apply(edit, t, t.key, Ui.chipRadius(context));
        android.widget.TextView cancel = Ui.chipButton(context, "취소", t.text, t.functionKey, barH);
        row.addView(cancel);
        Neu.apply(cancel, t, t.functionKey, Ui.chipRadius(context));
        android.widget.TextView ok = Ui.chipButton(context, "확인", t.onAccent, t.accent, barH);
        row.addView(ok);
        Neu.apply(ok, t, t.accent, Ui.chipRadius(context));
        com.alternative_studios.newswipe.ui.IconButton tool = new com.alternative_studios.newswipe.ui.IconButton(context,
                Icons.CLIPBOARD, t.text, t.keyPressed, "");
        tool.setToolbarStyle(t, barH);
        row.addView(tool, new LinearLayout.LayoutParams(Ui.dp(context, 44), barH));
        for (int i = 0; i < 2; i++) {
            row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(barH, View.MeasureSpec.EXACTLY));
            row.layout(0, 0, width, barH);
        }
        if (pressed) {
            for (int i = 0; i < row.getChildCount(); i++) row.getChildAt(i).setPressed(true);
            row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(barH, View.MeasureSpec.EXACTLY));
            row.layout(0, 0, width, barH);
            if (t.custom.shape == KeyShape.KEYCAP) {
                // 눌린 동안은 내려앉은 윗면 가운데로 (위 여백이 조금 크다)
                assertTrue(cancel.getPaddingTop() > cancel.getPaddingBottom());
            }
        }
        Bitmap b = Bitmap.createBitmap(width, barH, Bitmap.Config.ARGB_8888);
        row.draw(new Canvas(b));
        return b;
    }

    /** 테마 화면: 보관함에 테마 셋, 그중 하나를 쓰는 중. */
    @Test
    public void themeScreen() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        ThemeLibrary lib = new ThemeLibrary(new Prefs(context).raw());
        List<CustomTheme.Starter> s = CustomTheme.starters();
        lib.add("블랙 라인", s.get(5).theme);
        ThemeLibrary.Entry used = lib.add("내 벚꽃", s.get(7).theme.withBorder(1));
        lib.add("밤바다 유리", s.get(12).theme.withFilled(false).withBorder(1));
        lib.apply(used);
        Intent i = new Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, "theme");
        shoot(Robolectric.buildActivity(SettingsActivity.class, i).setup().get(), "custom_theme_screen", 2.4f);
    }

    /** 테마 사용자화 화면: 내 테마 + 테마 갤러리. */
    @Test
    public void myThemesScreen() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        ThemeLibrary lib = new ThemeLibrary(new Prefs(context).raw());
        List<CustomTheme.Starter> s = CustomTheme.starters();
        lib.add("블랙 라인", s.get(5).theme.withShape(KeyShape.PILL));
        ThemeLibrary.Entry used = lib.add("내 벚꽃", s.get(7).theme.withBorder(1));
        lib.add("밤바다 유리", s.get(12).theme.withFilled(false).withBorder(1).withShape(KeyShape.KEYCAP));
        lib.apply(used);
        Intent i = new Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, SettingsActivity.MY_THEMES);
        shoot(Robolectric.buildActivity(SettingsActivity.class, i).setup().get(), "custom_my_themes", 1.6f);
    }

    /** 편집 화면 (새 테마). */
    @Test
    public void editor() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        CustomTheme start = CustomTheme.starters().get(9).theme.withShape(KeyShape.SQUIRCLE).withBorder(1);
        Intent i = ThemeEditorActivity.newTheme(context, "내 테마 1", start);
        shoot(Robolectric.buildActivity(ThemeEditorActivity.class, i).setup().get(), "custom_editor", 3.2f);
        // 채우기 없는 테마: 쓰이지 않는 키 면 색 칸이 흐려진다
        CustomTheme textOnly = null;
        for (CustomTheme.Starter st : CustomTheme.starters()) if (st.en.equals("Text only")) textOnly = st.theme;
        Intent outline = ThemeEditorActivity.newTheme(RuntimeEnvironment.getApplication(), "내 테마 2", textOnly);
        shoot(Robolectric.buildActivity(ThemeEditorActivity.class, outline).setup().get(), "custom_editor_outline", 3.2f);
        // 영역 묶음을 펼친 모습: 네온 (숫자 줄·도구 막대의 글자·테두리를 따로 골랐다)
        CustomTheme neon = null;
        for (CustomTheme.Starter st : CustomTheme.starters()) if (st.en.equals("Neon")) neon = st.theme;
        Activity a = Robolectric.buildActivity(ThemeEditorActivity.class,
                ThemeEditorActivity.newTheme(RuntimeEnvironment.getApplication(), "내 테마 3", neon)).setup().get();
        View root = a.getWindow().getDecorView();
        assertTrue(clickText(root, "숫자 줄"));
        assertTrue(clickText(root, "도구 막대"));
        shoot(a, "custom_editor_areas", 3.2f);
    }

    /** text를 글자 그대로 보이는 뷰를 찾아 그 뷰나 눌리는 부모를 누른다. */
    private static boolean clickText(View v, String text) {
        if (v instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView) v).getText())) {
            for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) {
                if (p.isClickable()) return p.performClick();
            }
            return false;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (clickText(g.getChildAt(i), text)) return true;
        }
        return false;
    }

    /** 받은 테마 미리보기 화면: 갤러리 테마 (제작자·제작일·설명이 있는 것)와 이미 내 테마에 있는 코드 테마 (정보 없음). */
    @Test
    public void themePreview() throws Exception {
        prepare();
        Context context = RuntimeEnvironment.getApplication();
        CustomTheme t = CustomTheme.starters().get(7).theme.withShape(KeyShape.SQUIRCLE).withBorderQ(3);
        SharedTheme gallery = new SharedTheme("42", "gildong", "벚꽃 라떼", "홍길동", "분홍빛이 살짝 도는 부드러운 파스텔 테마입니다.\n"
                + "둥근 키와 얇은 테두리로 단정하게 꾸몄어요.", "2026-12-05", "3.0.0", t);
        shoot(Robolectric.buildActivity(ThemePreviewActivity.class, ThemePreviewActivity.intent(context, gallery)).setup().get(),
                "custom_theme_preview", 1f);
        CustomTheme other = CustomTheme.starters().get(5).theme;
        new ThemeLibrary(new Prefs(context).raw()).add("미드나이트", other);
        SharedTheme code = new SharedTheme("", "", "미드나이트", "", "", "", "", other);
        Activity a = Robolectric.buildActivity(ThemePreviewActivity.class, ThemePreviewActivity.intent(context, code)).setup().get();
        shoot(a, "custom_theme_preview_same", 1f);
    }

    /** 다크 모드 색: '라이트 모드와 동일하게'를 끈 모습과 켠 모습 (켜면 그 아래 색 설정이 모두 사라진다). */
    @Test
    public void editorDarkSame() throws Exception {
        prepare();
        Context context = RuntimeEnvironment.getApplication();
        for (boolean same : new boolean[]{false, true}) {
            Activity a = Robolectric.buildActivity(ThemeEditorActivity.class,
                    ThemeEditorActivity.newTheme(context, "내 테마 1", CustomTheme.DEFAULT.withDarkSame(same))).setup().get();
            java.lang.reflect.Field dark = ThemeEditorActivity.class.getDeclaredField("editDark");
            dark.setAccessible(true);
            dark.setBoolean(a, true);
            java.lang.reflect.Method render = ThemeEditorActivity.class.getDeclaredMethod("render");
            render.setAccessible(true);
            render.invoke(a);
            shoot(a, same ? "custom_editor_dark_same" : "custom_editor_dark", 2.4f);
        }
    }

    /** 색 고르기 창. */
    @Test
    public void colorPicker() throws Exception {
        prepare();
        Context context = RuntimeEnvironment.getApplication();
        Activity a = Robolectric.buildActivity(ThemeEditorActivity.class,
                ThemeEditorActivity.newTheme(context, "내 테마 1", CustomTheme.DEFAULT)).setup().get();
        // 글자·아이콘 칸: 왼쪽 아래에 '키 색에 알맞게'·'글자 키와 같게'
        ColorPickerDialog.show(a, "숫자 줄 글자", 0xFFE57399, new int[]{0xFFE6E8EC, 0xFF1D1E21, 0xFF2F62E8}, c -> { },
                new ColorPickerDialog.Extra("키 색에 알맞게", () -> { }), new ColorPickerDialog.Extra("글자 키와 같게", () -> { }));
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull(d);
        View root = d.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, root.getMeasuredWidth()), Math.max(1, root.getMeasuredHeight()),
                Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        c.drawColor(0xFF777777);
        root.draw(c);
        save(bitmap, "custom_color_picker");
    }

    // ----------------------------------------------------------------

    private static void prepare() {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).commit();
    }

    private static void shoot(Activity activity, String name, float heightScreens) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        View root = activity.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = Math.round(context.getResources().getDisplayMetrics().heightPixels * heightScreens);
        for (int i = 0; i < 2; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);
            ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        save(bitmap, name);
    }

    private static void save(Bitmap bitmap, String name) throws Exception {
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File out = new File(dir, name + ".png");
        try (FileOutputStream os = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
        System.out.println("screenshot: " + out.getAbsolutePath());
    }
}
