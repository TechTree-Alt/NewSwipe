package com.alternative_studios.newswipe;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;

/** 홈페이지용 임시 스크린샷: 모드별 자판과 설정 첫 화면. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class HomepageShotsTest {

    @Test public void basicLight() throws Exception { run(null, Prefs.THEME_LIGHT, "hp_basic_light"); }
    @Test public void basicDark() throws Exception { run(null, Prefs.THEME_DARK, "hp_basic_dark"); }
    @Test public void neuLight() throws Exception { run(Prefs.NEUMORPHISM, Prefs.THEME_LIGHT, "hp_neu_light"); }
    @Test public void neuDark() throws Exception { run(Prefs.NEUMORPHISM, Prefs.THEME_DARK, "hp_neu_dark"); }
    @Test public void metroLight() throws Exception { run(Prefs.METRO, Prefs.THEME_LIGHT, "hp_metro_light"); }
    @Test public void metroDark() throws Exception { run(Prefs.METRO, Prefs.THEME_DARK, "hp_metro_dark"); }
    @Test public void nothingLight() throws Exception { run(Prefs.NOTHING, Prefs.THEME_LIGHT, "hp_nothing_light"); }
    @Test public void nothingDark() throws Exception { run(Prefs.NOTHING, Prefs.THEME_DARK, "hp_nothing_dark"); }

    @Test public void dubeolsik() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, Prefs.THEME_LIGHT)
                .putString(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_DUBEOLSIK)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).commit();
        AppTheme.of(context);
        keyboard(context, "hp_dubeolsik_kb");
    }

    @Test public void feedbackScreen() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, Prefs.THEME_LIGHT).commit();
        AppTheme.of(context);
        android.content.Intent i = new android.content.Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, "feedback");
        Activity a = Robolectric.buildActivity(SettingsActivity.class, i).setup().get();
        screen(a, "hp_feedback");
    }

    private static void run(String mode, String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences.Editor e = new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true)
                .putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false);
        if (mode != null) e.putBoolean(mode, true);
        e.commit();
        AppTheme.of(context);
        keyboard(context, name + "_kb");
    }

    private static void keyboard(Context context, String name) throws Exception {
        KeyboardPreview preview = KeyboardPreview.display(context, new Prefs(context),
                com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(context));
        preview.setTab(KeyboardPreview.TAB_KOREAN);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(preview.getMeasuredWidth(), preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        preview.draw(c);
        save(b, name);
    }

    private static void screen(Activity activity, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        View root = activity.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < 2; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);
            ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        }
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        save(b, name);
    }

    private static void save(Bitmap bitmap, String name) throws Exception {
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        try (FileOutputStream os = new FileOutputStream(new File(dir, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
    }
}
