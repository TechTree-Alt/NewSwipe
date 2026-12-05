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
import android.view.View;

import com.alternative_studios.newswipe.keyboard.CustomTheme;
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
        CustomTheme[] themes = {s.get(1).theme, s.get(2).theme, s.get(3).theme, s.get(4).theme, s.get(5).theme,
                s.get(9).theme.withFilled(false).withBorder(1).withShadow(60), s.get(10).theme, s.get(12).theme.withBold(true),
                s.get(1).theme.withShape(KeyShape.PILL).withBorderQ(3), s.get(5).theme.withShape(KeyShape.SQUIRCLE),
                s.get(2).theme.withShape(KeyShape.LEAF).withShadow(50), s.get(7).theme.withShape(KeyShape.KEYCAP).withShadow(40),
                s.get(4).theme.withShape(KeyShape.KEYCAP).withFilled(false).withBorderQ(5),
                s.get(3).theme.withRadius(CustomTheme.MAX_RADIUS),
                // 다크 모드 (자동으로 맞춘 색)
                CustomTheme.DEFAULT.forMode(true), s.get(5).theme.withShape(KeyShape.SQUIRCLE).forMode(true),
                s.get(1).theme.withShape(KeyShape.KEYCAP).withBorderQ(2).forMode(true)};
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

    /** 테마 화면: 보관함에 테마 셋, 그중 하나를 쓰는 중. */
    @Test
    public void themeScreen() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        ThemeLibrary lib = new ThemeLibrary(new Prefs(context).raw());
        List<CustomTheme.Starter> s = CustomTheme.starters();
        lib.add("블랙 라인", s.get(2).theme);
        ThemeLibrary.Entry used = lib.add("내 벚꽃", s.get(5).theme.withBorder(1));
        lib.add("밤바다 유리", s.get(9).theme.withFilled(false).withBorder(1));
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
        lib.add("블랙 라인", s.get(2).theme.withShape(KeyShape.PILL));
        ThemeLibrary.Entry used = lib.add("내 벚꽃", s.get(5).theme.withBorder(1));
        lib.add("밤바다 유리", s.get(9).theme.withFilled(false).withBorder(1).withShape(KeyShape.KEYCAP));
        lib.apply(used);
        Intent i = new Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, SettingsActivity.MY_THEMES);
        shoot(Robolectric.buildActivity(SettingsActivity.class, i).setup().get(), "custom_my_themes", 1.6f);
    }

    /** 편집 화면 (새 테마). */
    @Test
    public void editor() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        prepare();
        CustomTheme start = CustomTheme.starters().get(7).theme.withShape(KeyShape.SQUIRCLE).withBorder(1);
        Intent i = ThemeEditorActivity.newTheme(context, "내 테마 1", start);
        shoot(Robolectric.buildActivity(ThemeEditorActivity.class, i).setup().get(), "custom_editor", 3.2f);
    }

    /** 색 고르기 창. */
    @Test
    public void colorPicker() throws Exception {
        prepare();
        Context context = RuntimeEnvironment.getApplication();
        Activity a = Robolectric.buildActivity(ThemeEditorActivity.class,
                ThemeEditorActivity.newTheme(context, "내 테마 1", CustomTheme.DEFAULT)).setup().get();
        ColorPickerDialog.show(a, "글자 키", 0xFFE57399, new int[]{0xFFE6E8EC, 0xFF1D1E21, 0xFF2F62E8}, c -> { });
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
