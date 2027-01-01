package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Color;
import android.view.Window;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;

import java.lang.reflect.Method;

/** 하단 바 뒤로 키보드 배경색이 그대로 보이는지: 하단 바가 투명하고 시스템이 그 위에 막을 깔지 않아야 한다 (#251). */
@RunWith(RobolectricTestRunner.class)
public class NavigationBarImeTest {
    private ServiceController<NewSwipeIME> controller;
    private NewSwipeIME ime;
    private Window window;

    @Before
    public void setUp() {
        controller = Robolectric.buildService(NewSwipeIME.class).create();
        ime = controller.get();
        ime.setInputView(ime.onCreateInputView());
        window = ime.getWindow().getWindow();
    }

    @After
    public void tearDown() {
        controller.destroy();
    }

    @Test
    public void dockedKeyboardHasNoScrimBehindNavigationBar() {
        assertEquals(Color.TRANSPARENT, window.getNavigationBarColor());
        assertFalse(window.isNavigationBarContrastEnforced());
    }

    /** 떠 있는 키보드는 하단 바 뒤가 앱 화면이라 막을 두고, 아래 키보드로 돌아오면 다시 없앤다. */
    @Test
    public void scrimFollowsFloating() throws Exception {
        Method m = NewSwipeIME.class.getDeclaredMethod("applyFloating", boolean.class);
        m.setAccessible(true);
        m.invoke(ime, true);
        assertTrue(window.isNavigationBarContrastEnforced());
        m.invoke(ime, false);
        assertFalse(window.isNavigationBarContrastEnforced());
    }

    /**
     * 키보드 창이 받은 하단 바 높이가 0인데 버튼 탐색의 하단 바가 창을 덮고 있으면 그만큼 띄운다 (#250).
     * 창 장식이 이미 비운 만큼은 빼고, 하단 바가 사라지면 여백도 없앤다 (여백이 두 겹이 되지 않게).
     */
    @Test
    public void coveredKeyboardIsRaisedOnce() throws Exception {
        // 시스템이 주는 창 토큰이 있어야 키보드 창이 뜬다
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(ime.getWindow(), "setToken",
                org.robolectric.util.ReflectionHelpers.ClassParameter.from(android.os.IBinder.class, new android.os.Binder()));
        ime.getWindow().show();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        android.view.View decor = window.getDecorView();
        android.util.DisplayMetrics dm = ime.getResources().getDisplayMetrics();
        decor.measure(android.view.View.MeasureSpec.makeMeasureSpec(dm.widthPixels, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(300, android.view.View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, dm.widthPixels, 300);
        int[] loc = new int[2];
        decor.getLocationOnScreen(loc);
        assertTrue(decor.getHeight() > 0);
        android.view.View root = (android.view.View) field("root").get(ime);
        assertTrue("창에 붙어 있어야 한다", root.getRootWindowInsets() != null);
        assertEquals(0, root.getPaddingBottom());

        field("serverGesture").setBoolean(ime, false);
        field("serverScreenBottom").setInt(ime, loc[1] + decor.getHeight());
        field("serverNavBottom").setInt(ime, 48);
        apply();
        assertEquals(48, root.getPaddingBottom());
        apply();
        assertEquals(48, root.getPaddingBottom());

        android.view.View parent = (android.view.View) root.getParent();
        parent.setPadding(0, 0, 0, 48);
        apply();
        assertEquals(0, root.getPaddingBottom());
        parent.setPadding(0, 0, 0, 0);

        field("serverNavBottom").setInt(ime, 0);
        apply();
        assertEquals(0, root.getPaddingBottom());
    }

    /** 가로 모드에서 옆에 붙은 버튼 탐색 바를 제스처 탐색으로 잘못 보지 않는지. */
    @Test
    public void sideButtonBarIsNotGestureNavigation() throws Exception {
        assertFalse(gesture(insets(0, 126, 126)));   // 오른쪽 버튼 바
        assertFalse(gesture(insets(0, 0, 0)));       // 아래쪽 버튼 바
        assertTrue(gesture(insets(80, 80, 0)));      // 제스처: 양옆 뒤로 가기 영역
    }

    private static android.view.WindowInsets insets(int left, int right, int barRight) {
        return new android.view.WindowInsets.Builder()
                .setInsets(android.view.WindowInsets.Type.systemGestures(), android.graphics.Insets.of(left, 0, right, 0))
                .setInsets(android.view.WindowInsets.Type.mandatorySystemGestures(), android.graphics.Insets.of(0, 0, barRight, 0))
                .build();
    }

    private static boolean gesture(android.view.WindowInsets insets) throws Exception {
        Method m = NewSwipeIME.class.getDeclaredMethod("gestureNavigation", android.view.WindowInsets.class);
        m.setAccessible(true);
        return (boolean) m.invoke(null, insets);
    }

    private void apply() throws Exception {
        Method m = NewSwipeIME.class.getDeclaredMethod("applySystemInsets");
        m.setAccessible(true);
        m.invoke(ime);
    }

    private static java.lang.reflect.Field field(String name) throws Exception {
        java.lang.reflect.Field f = NewSwipeIME.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
