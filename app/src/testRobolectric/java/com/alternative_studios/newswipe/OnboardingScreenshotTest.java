package com.alternative_studios.newswipe;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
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
import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

/**
 * 첫 시작 가이드의 첫 화면(왼쪽 아래 앱 언어)과 고르는 화면들(한글 자판, 테마, 인터넷 연결 권한)과, 고른 입력 방식으로 바뀌는 연습 화면을 그려 PNG로 남긴다.
 * 인터넷 연결 권한 화면은 인터넷 권한이 있는 판에만 있으므로 온라인 판으로 돌린다.
 * ./gradlew testOnlineDebugUnitTest -Probolectric --tests '*OnboardingScreenshotTest' → app/build/screenshots/onboarding_*.png
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class OnboardingScreenshotTest {
    // OnboardingActivity의 화면 번호
    private static final int PAGE_SETUP = 1, PAGE_KOREAN = 2, PAGE_SWIPE = 3, PAGE_VOWEL = 4, PAGE_THEME = 5, PAGE_INTERNET = 6;

    @Test
    public void welcomePage() throws Exception {
        shoot(open(0), "onboarding_welcome");
    }

    @Test
    public void setupPage() throws Exception {
        shoot(open(PAGE_SETUP), "onboarding_setup");
    }

    @Test
    public void koreanPage() throws Exception {
        shoot(open(PAGE_KOREAN), "onboarding_korean");
    }

    @Test
    public void koreanPageDubeolsik() throws Exception {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setKoreanLayout(Prefs.KOREAN_LAYOUT_DUBEOLSIK);
        prefs.setConsonantInputModes(Prefs.INPUT_SWIPE | Prefs.INPUT_LONG);
        shoot(open(PAGE_KOREAN), "onboarding_korean_dubeolsik");
    }

    @Test
    public void themePage() throws Exception {
        shoot(open(PAGE_THEME), "onboarding_theme");
    }

    @Test
    public void themePageChosen() throws Exception {
        Activity a = open(PAGE_THEME);
        Method choose = OnboardingActivity.class.getDeclaredMethod("chooseTheme", int.class);
        choose.setAccessible(true);
        choose.invoke(a, 8);   // 벚꽃 (여덟째 추천 스타일. 0은 기본)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS);
        assertTrue("theme not applied", new Prefs(a).customThemeOn());
        shoot(a, "onboarding_theme_chosen");
    }

    @Test
    public void internetPage() throws Exception {
        shoot(open(PAGE_INTERNET), "onboarding_internet");
    }

    /** 쌍자음을 길게 누르기로만, 이중모음을 두 번 누르기로만 고르면 연습 화면의 설명과 시연이 그에 맞게 바뀐다. */
    @Test
    public void practicePagesFollowModes() throws Exception {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setConsonantInputModes(Prefs.INPUT_LONG);
        prefs.setVowelInputModes(Prefs.INPUT_TAP);
        // 애니메이션을 끄면 시연 그림은 말풍선이 뜬 순간을 멈춰 보여 준다.
        Method scale = android.animation.ValueAnimator.class.getDeclaredMethod("setDurationScale", float.class);
        scale.setAccessible(true);
        scale.invoke(null, 0f);
        try {
            shoot(open(PAGE_SWIPE), "onboarding_swipe_long");
            shoot(open(PAGE_VOWEL), "onboarding_vowel_tap");
        } finally {
            scale.invoke(null, 1f);
        }
    }

    /** savedInstanceState의 쪽 번호로 그 화면부터 연다 (등장 애니메이션 없이). */
    private static Activity open(int page) {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, false).commit();
        Bundle state = new Bundle();
        state.putInt("page", page);
        Activity activity = Robolectric.buildActivity(OnboardingActivity.class).setup(state).get();
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS);
        return activity;
    }

    private static void shoot(Activity activity, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        View root = activity.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < 2; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS);
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File out = new File(dir, name + ".png");
        try (FileOutputStream os = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
        System.out.println("screenshot: " + out.getAbsolutePath());
    }
}
