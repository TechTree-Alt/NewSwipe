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
}
