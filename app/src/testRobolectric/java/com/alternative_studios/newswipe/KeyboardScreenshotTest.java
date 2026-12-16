package com.alternative_studios.newswipe;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/**
 * 설정 화면의 키보드 미리보기(KeyboardPreview)를 그려 PNG로 남긴다. 에뮬레이터 없이 자판 모양을 눈으로 확인할 때 쓴다.
 * ./gradlew testDebugUnitTest -Probolectric --tests '*KeyboardScreenshotTest' → app/build/screenshots/*.png
 * 기본 설정 그대로 그린다. 실제 키보드 창(NewSwipeIME)과 같은 그리기 코드(KeyboardView)를 쓰지만, 인셋·도구 막대 등은 다를 수 있다.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class KeyboardScreenshotTest {
    private static final KeyboardPreview.Listener NO_OP = new KeyboardPreview.Listener() {
        @Override public void onTap(KeyboardPreview.Selection s) {}
        @Override public void onSizeChanged(String prefKey) {}
    };

    @Test
    public void korean() throws Exception { shoot(KeyboardPreview.TAB_KOREAN, "keyboard_korean"); }

    @Test
    public void english() throws Exception { shoot(KeyboardPreview.TAB_ENGLISH, "keyboard_english"); }

    @Test
    public void symbols() throws Exception { shoot(KeyboardPreview.TAB_SYMBOLS, "keyboard_symbols"); }

    /** Nothing 모드 (라이트·다크) 한글 자판: 바탕과 키의 대비를 눈으로 확인한다. */
    @Test
    public void nothingLight() throws Exception { shootNothing(Prefs.THEME_LIGHT, "keyboard_nothing_light"); }

    @Test
    public void nothingDark() throws Exception { shootNothing(Prefs.THEME_DARK, "keyboard_nothing_dark"); }

    /** 밀기 힌트: 키의 네 변 가운데에 밀어서 입력할 글자, 길게 누르기 힌트(위쪽 가운데로 저장)는 꼭짓점(오른쪽 위)으로 옮겨 그린다. */
    @Test
    public void swipeHintsKorean() throws Exception {
        shootSwipeHints(KeyboardPreview.TAB_KOREAN, "keyboard_swipe_hints_korean", false);
    }

    /** 영어 자판의 밀기 힌트와 두벌식 자모 힌트 (왼쪽 중간으로 저장 → 왼쪽 위), 글자 키 색·더 크게. */
    @Test
    public void swipeHintsEnglish() throws Exception {
        shootSwipeHints(KeyboardPreview.TAB_ENGLISH, "keyboard_swipe_hints_english", true);
    }

    /** 그어 쓰기 자판의 기본 모양 (두 묶음: 자음 3×3 + 단모음 모음)과 그 밀기 힌트 (좌우로 밀어 거센소리·된소리·ㅎ). */
    @Test
    public void sebeol() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putString(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_SEBEOL).commit();
        try {
            shoot(KeyboardPreview.TAB_KOREAN, "keyboard_sebeol");
            shootSwipeHints(KeyboardPreview.TAB_KOREAN, "keyboard_sebeol_swipe_hints", false);
        } finally {
            new Prefs(context).raw().edit().remove(Prefs.KOREAN_LAYOUT).commit();
        }
    }

    /** 세벌 그어 쓰기의 세 줄 모양 (초성 줄·모음 줄·받침 줄). */
    @Test
    public void sebeolRows() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putString(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_SEBEOL)
                .putString(Prefs.KOREAN_SEBEOL_SHAPE, com.alternative_studios.newswipe.hangul.Sebeol.SHAPE_ROWS).commit();
        try {
            shoot(KeyboardPreview.TAB_KOREAN, "keyboard_sebeol_rows");
        } finally {
            new Prefs(context).raw().edit().remove(Prefs.KOREAN_LAYOUT).remove(Prefs.KOREAN_SEBEOL_SHAPE).commit();
        }
    }

    /** 세벌 그어 쓰기의 세 묶음 배열 (왼쪽 초성·가운데 모음·오른쪽 받침, ⌫는 스페이스바 오른쪽)과 그 밀기 힌트 (위아래). */
    @Test
    public void sebeolBlocks() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putString(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_SEBEOL)
                .putString(Prefs.KOREAN_SEBEOL_SHAPE, com.alternative_studios.newswipe.hangul.Sebeol.SHAPE_BLOCKS).commit();
        try {
            shoot(KeyboardPreview.TAB_KOREAN, "keyboard_sebeol_blocks");
            shootSwipeHints(KeyboardPreview.TAB_KOREAN, "keyboard_sebeol_blocks_swipe_hints", false);
        } finally {
            new Prefs(context).raw().edit().remove(Prefs.KOREAN_LAYOUT).remove(Prefs.KOREAN_SEBEOL_SHAPE).commit();
        }
    }

    private static void shootSwipeHints(int tab, String name, boolean styled) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.SWIPE_HINT, true).putBoolean(Prefs.SWIPE_HINT_KEY_COLOR, styled)
                .putBoolean(Prefs.SWIPE_HINT_LARGE, styled).putInt(Prefs.POPUP_HINT_POSITION, Prefs.HINT_POS_TOP)
                .putBoolean(Prefs.DUBEOLSIK_HINT, true).putInt(Prefs.DUBEOLSIK_HINT_POSITION, Prefs.HINT_POS_LEFT)
                .putBoolean(Prefs.ENGLISH_SWIPE_UPPER, true).commit();
        try {
            shoot(tab, name);
        } finally {
            new Prefs(context).raw().edit().remove(Prefs.SWIPE_HINT).remove(Prefs.SWIPE_HINT_KEY_COLOR).remove(Prefs.SWIPE_HINT_LARGE)
                    .remove(Prefs.POPUP_HINT_POSITION).remove(Prefs.DUBEOLSIK_HINT).remove(Prefs.DUBEOLSIK_HINT_POSITION)
                    .remove(Prefs.ENGLISH_SWIPE_UPPER).commit();
        }
    }

    private static void shootNothing(String themeMode, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.NOTHING, true).putString(Prefs.THEME_MODE, themeMode).commit();
        try {
            AppTheme.of(context);   // Nothing 상태(글꼴·토큰)를 맞춘다
            shoot(KeyboardPreview.TAB_KOREAN, name);
        } finally {
            new Prefs(context).raw().edit().remove(Prefs.NOTHING).remove(Prefs.THEME_MODE).commit();
            AppTheme.of(context);
        }
    }

    private static void shoot(int tab, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        KeyboardPreview preview = new KeyboardPreview(context, new Prefs(context), NO_OP);
        preview.setTab(tab);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        assertTrue("preview has no height", preview.getMeasuredHeight() > 0);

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
        System.out.println("screenshot: " + out.getAbsolutePath());
    }
}
