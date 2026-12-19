package com.alternative_studios.newswipe;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.keyboard.KeyboardView;
import com.alternative_studios.newswipe.keyboard.TouchGeometry;
import com.alternative_studios.newswipe.keyboard.TouchModel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 실험실 '적응형 인식 범위'의 '인식 범위 보기': 키 아래쪽·오른쪽으로 치우쳐 누르는 사용자를 흉내 내 배운 뒤 미리보기에
 * 겹쳐 그린 모습을 PNG로 남긴다 (app/build/screenshots/touch_map_*.png).
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class TouchMapScreenshotTest {
    @Test
    public void korean() throws Exception { shoot(KeyboardPreview.TAB_KOREAN, "touch_map_korean"); }

    @Test
    public void english() throws Exception { shoot(KeyboardPreview.TAB_ENGLISH, "touch_map_english"); }

    @Test
    public void neumorphism() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.NEUMORPHISM, true).putInt(Prefs.ACCENT_COLOR, 0xFFF39C12).commit();
        try {
            shoot(KeyboardPreview.TAB_KOREAN, "touch_map_neumorphism_orange");
        } finally {
            new Prefs(context).raw().edit().remove(Prefs.NEUMORPHISM).remove(Prefs.ACCENT_COLOR).commit();
        }
    }

    private static void shoot(int tab, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        Prefs prefs = new Prefs(context);
        KeyboardPreview preview = KeyboardPreview.display(context, prefs, KeyboardTheme.of(context));
        preview.setTab(tab);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());

        TouchModel model = TouchModel.shared(context.getFilesDir());
        model.clear();
        KeyboardView kv = preview.keyView();
        kv.setTouchAdapt(model, true, "test");
        TouchGeometry g = kv.touchGeometry();
        TouchModel.Board board = kv.touchBoard();
        assertNotNull(g);
        assertNotNull(board);
        // 아래로 키 높이의 30%, 오른쪽으로 폭의 10% 치우쳐 누른다. 첫 줄 키 몇 개는 데이터가 적게.
        for (int i = 0; i < g.count; i++) {
            int times = i < 3 ? 4 : 60;
            for (int k = 0; k < times; k++) model.learn(board, g.slot(i), g.row(i), 0.1f, 0.3f, 1f);
        }
        kv.setTouchMap(true);
        kv.refreshTouchMap();
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());

        Bitmap bitmap = Bitmap.createBitmap(preview.getMeasuredWidth(), preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.WHITE);
        preview.draw(canvas);
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File out = new File(dir, name + ".png");
        try (FileOutputStream os = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
        model.clear();
        System.out.println("screenshot: " + out.getAbsolutePath());
    }
}
