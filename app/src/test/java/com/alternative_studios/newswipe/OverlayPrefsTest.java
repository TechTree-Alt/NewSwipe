package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/** 첫 시작 가이드의 자판 그림이 쓰는 읽기 전용 설정: 몇 값만 바꿔 보이고 나머지는 늘 지금 값을 읽는다. */
public class OverlayPrefsTest {
    @Test
    public void overridesOnlyGivenKeysAndReadsLiveValues() {
        Map<String, Object> init = new HashMap<>();
        init.put(Prefs.TOOLBAR, true);
        init.put(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_8);
        SharedPreferences base = new MapPrefs(init);
        Map<String, Object> over = new HashMap<>();
        over.put(Prefs.TOOLBAR, false);
        Prefs p = Prefs.overlay(base, over);

        assertFalse(p.toolbar());
        assertFalse(p.koreanDubeolsik());
        // 바탕 설정을 바꾸면 그대로 보인다 (복사해 두지 않는다)
        base.edit().putString(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_DUBEOLSIK).apply();
        assertTrue(p.koreanDubeolsik());
        // 바꿔 보이는 값은 바탕을 바꿔도 그대로
        base.edit().putBoolean(Prefs.TOOLBAR, true).apply();
        assertFalse(p.toolbar());
        // 읽기 전용: 이 설정으로 써도 바탕은 바뀌지 않는다
        p.raw().edit().putString(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_D7).apply();
        assertEquals(Prefs.KOREAN_LAYOUT_DUBEOLSIK, base.getString(Prefs.KOREAN_LAYOUT, null));
        assertEquals(false, p.raw().getAll().get(Prefs.TOOLBAR));
    }
}
