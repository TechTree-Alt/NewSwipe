package com.alternative_studios.newswipe;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 설정 파일을 그대로 읽되 몇 값만 바꿔 보이는 읽기 전용 설정 ({@link Prefs#overlay}: 첫 시작 가이드의 자판 그림처럼 지금 설정을
 * 따르면서 도구 막대 줄만 빼고 그릴 때). 파일 전체를 복사하지 않으므로 만들 때 드는 것이 없고, 늘 지금 값을 읽는다.
 * 쓰기는 하지 않는다 (edit()는 아무것도 저장하지 않는 편집기). 바뀜 알림은 바탕 설정의 것을 그대로 쓴다.
 */
final class OverlayPrefs implements SharedPreferences {
    private final SharedPreferences base;
    private final Map<String, Object> over;

    OverlayPrefs(SharedPreferences base, Map<String, ?> over) {
        this.base = base;
        this.over = new HashMap<>(over);
    }

    @Override public Map<String, ?> getAll() {
        Map<String, Object> m = new HashMap<>(base.getAll());
        m.putAll(over);
        return m;
    }

    @Override public String getString(String key, String defValue) {
        return over.containsKey(key) ? (String) over.get(key) : base.getString(key, defValue);
    }

    @SuppressWarnings("unchecked")
    @Override public Set<String> getStringSet(String key, Set<String> defValues) {
        return over.containsKey(key) ? (Set<String>) over.get(key) : base.getStringSet(key, defValues);
    }

    @Override public int getInt(String key, int defValue) {
        return over.containsKey(key) ? (Integer) over.get(key) : base.getInt(key, defValue);
    }

    @Override public long getLong(String key, long defValue) {
        return over.containsKey(key) ? (Long) over.get(key) : base.getLong(key, defValue);
    }

    @Override public float getFloat(String key, float defValue) {
        return over.containsKey(key) ? (Float) over.get(key) : base.getFloat(key, defValue);
    }

    @Override public boolean getBoolean(String key, boolean defValue) {
        return over.containsKey(key) ? (Boolean) over.get(key) : base.getBoolean(key, defValue);
    }

    @Override public boolean contains(String key) {
        return over.containsKey(key) || base.contains(key);
    }

    /** 읽기 전용: 저장하지 않는 편집기. */
    @Override public Editor edit() {
        return new MapPrefs(new HashMap<>()).edit();
    }

    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        base.registerOnSharedPreferenceChangeListener(l);
    }

    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        base.unregisterOnSharedPreferenceChangeListener(l);
    }
}
