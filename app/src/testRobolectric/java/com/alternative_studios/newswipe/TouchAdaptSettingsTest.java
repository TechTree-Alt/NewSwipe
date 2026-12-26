package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.alternative_studios.newswipe.keyboard.KeyboardView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowLooper;

/** 설정의 '적응형 인식 범위': 자판 미리보기는 기능을 켰을 때만 만든다. */
@RunWith(RobolectricTestRunner.class)
public class TouchAdaptSettingsTest {

    private static View open(boolean on) {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.TOUCH_ADAPT, on).putBoolean(Prefs.ONBOARDING_DONE, true).commit();
        View root = Robolectric.buildActivity(SettingsActivity.class,
                new Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, "words")).setup().get()
                .getWindow().getDecorView();
        ShadowLooper.idleMainLooper();
        return root;
    }

    private static int keyboards(View v) {
        if (v instanceof KeyboardView) return 1;
        int n = 0;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) n += keyboards(((ViewGroup) v).getChildAt(i));
        return n;
    }

    private static TextView text(View v, String s) {
        if (v instanceof TextView && s.contentEquals(((TextView) v).getText())) return (TextView) v;
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                TextView t = text(((ViewGroup) v).getChildAt(i), s);
                if (t != null) return t;
            }
        }
        return null;
    }

    /** 이름이 label인 스위치 줄을 누른다. */
    private static void toggle(View root, String label) {
        View v = null;
        java.util.ArrayDeque<View> todo = new java.util.ArrayDeque<>();
        todo.add(root);
        while (!todo.isEmpty() && v == null) {
            View at = todo.poll();
            if (at instanceof TextView && label.contentEquals(((TextView) at).getText())) {
                for (View p = at; p != root; p = (View) p.getParent()) {
                    if (p.isClickable()) {
                        v = p;
                        break;
                    }
                }
            }
            if (at instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) at).getChildCount(); i++) todo.add(((ViewGroup) at).getChildAt(i));
        }
        assertTrue(label, v != null);
        v.performClick();
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void previewIsMadeOnlyWhenOn() {
        View off = open(false);
        assertEquals(0, keyboards(off));
        assertTrue("검색에 쓰는 이름은 꺼져 있어도 있다", text(off, L.t("학습된 인식 범위 지우기", "Clear learned touch areas")) != null);
        toggle(off, L.t("적응형 인식 범위", "Adaptive touch areas"));
        assertTrue(new Prefs(RuntimeEnvironment.getApplication()).touchAdapt());
        assertEquals(1, keyboards(off));
        toggle(off, L.t("적응형 인식 범위", "Adaptive touch areas"));
        toggle(off, L.t("적응형 인식 범위", "Adaptive touch areas"));
        assertEquals(1, keyboards(off));   // 다시 켜도 하나만 쓴다

        assertEquals(1, keyboards(open(true)));
    }
}
