package com.alternative_studios.newswipe;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.TextView;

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

/**
 * 설정 메인 화면의 머리글(앱 이름)을 기본 모드와 Nothing 모드(점 행렬 제목)로 그려 PNG로 남기고, 이름이 한 줄에 다 보이는지 확인한다.
 * 판마다 이름이 다르므로 판의 작업으로 돌린다.
 * ./gradlew testOfflineDebugUnitTest -Probolectric --tests '*SettingsTitleScreenshotTest' → app/build/screenshots/settings_title_*.png
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class SettingsTitleScreenshotTest {

    @Test
    public void nothingMainTitle() throws Exception {
        shoot(true, "settings_title_nothing");
    }

    @Test
    public void defaultMainTitle() throws Exception {
        shoot(false, "settings_title_default");
    }

    private static void shoot(boolean nothing, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.NOTHING, nothing).putBoolean(Prefs.ONBOARDING_DONE, true).commit();
        Activity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        View root = activity.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        ShadowLooper.idleMainLooper();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);

        TextView title = findTitle(root, context.getString(R.string.app_name));
        assertTrue("title not found", title != null);
        System.out.println("title: '" + title.getText() + "' lines=" + title.getLineCount() + " size=" + title.getTextSize()
                + " width=" + title.getWidth());

        Bitmap bitmap = Bitmap.createBitmap(width, height / 3, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File out = new File(dir, name + ".png");
        try (FileOutputStream os = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
        System.out.println("screenshot: " + out.getAbsolutePath());
        assertTrue("title wraps to " + title.getLineCount() + " lines", title.getLineCount() == 1);
    }

    /** 앱 이름을 쓴 큰 제목 (Nothing은 대문자 영어 이름). */
    private static TextView findTitle(View v, String appName) {
        if (v instanceof TextView) {
            String t = ((TextView) v).getText().toString();
            if (t.equals(appName) || t.startsWith("NEWSWIPE")) return (TextView) v;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = findTitle(g.getChildAt(i), appName);
                if (t != null) return t;
            }
        }
        return null;
    }
}
