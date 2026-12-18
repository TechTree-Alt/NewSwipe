package com.alternative_studios.newswipe;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 파일에 저장하지 않고 메모리의 값만 읽고 쓰는 설정 ({@link Prefs#detached}: 테마 편집 화면의 미리보기처럼 아직 적용하지 않은 설정을 그려 볼 때).
 * 타입이 다른 값을 읽으면 SharedPreferences처럼 ClassCastException을 던진다 (바깥의 SafePrefs가 기본값으로 바꾼다).
 * 바뀜 알림(리스너)은 notify로 만든 것만 보낸다 (잠금을 처음 풀기 전의 설정: {@link Prefs#locked()}).
 */
final class MapPrefs implements SharedPreferences {
    private final Map<String, Object> values;
    /** 리스너에 바뀐 키를 알리는지. 알린다면 SharedPreferences처럼 메인 스레드에서 알린다. */
    private final boolean notify;
    private final java.util.List<OnSharedPreferenceChangeListener> listeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    MapPrefs(Map<String, ?> values) {
        this(values, false);
    }

    MapPrefs(Map<String, ?> values, boolean notify) {
        this.values = new HashMap<>(values);
        this.notify = notify;
    }

    @Override public Map<String, ?> getAll() { return new HashMap<>(values); }

    @Override public String getString(String key, String defValue) {
        Object v = values.get(key);
        return v == null ? defValue : (String) v;
    }

    @SuppressWarnings("unchecked")
    @Override public Set<String> getStringSet(String key, Set<String> defValues) {
        Object v = values.get(key);
        return v == null ? defValues : (Set<String>) v;
    }

    @Override public int getInt(String key, int defValue) {
        Object v = values.get(key);
        return v == null ? defValue : (Integer) v;
    }

    @Override public long getLong(String key, long defValue) {
        Object v = values.get(key);
        return v == null ? defValue : (Long) v;
    }

    @Override public float getFloat(String key, float defValue) {
        Object v = values.get(key);
        return v == null ? defValue : (Float) v;
    }

    @Override public boolean getBoolean(String key, boolean defValue) {
        Object v = values.get(key);
        return v == null ? defValue : (Boolean) v;
    }

    @Override public boolean contains(String key) { return values.containsKey(key); }

    @Override public Editor edit() { return new MapEditor(); }

    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        if (notify && l != null && !listeners.contains(l)) listeners.add(l);
    }

    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {
        listeners.remove(l);
    }

    /** 바뀐 키를 리스너에 알린다 (key가 null이면 모두 지웠다). */
    private void changed(java.util.Collection<String> keys) {
        if (listeners.isEmpty() || keys.isEmpty()) return;
        Runnable r = () -> {
            for (String k : keys) for (OnSharedPreferenceChangeListener l : listeners) l.onSharedPreferenceChanged(this, k);
        };
        android.os.Looper main = android.os.Looper.getMainLooper();
        if (main == null || main.isCurrentThread()) r.run();
        else new android.os.Handler(main).post(r);
    }

    private final class MapEditor implements Editor {
        private final Map<String, Object> puts = new HashMap<>();
        private final Set<String> removes = new java.util.HashSet<>();
        private boolean clear;

        @Override public Editor putString(String key, String value) { return put(key, value); }
        @Override public Editor putStringSet(String key, Set<String> values) { return put(key, values); }
        @Override public Editor putInt(String key, int value) { return put(key, value); }
        @Override public Editor putLong(String key, long value) { return put(key, value); }
        @Override public Editor putFloat(String key, float value) { return put(key, value); }
        @Override public Editor putBoolean(String key, boolean value) { return put(key, value); }

        private Editor put(String key, Object value) {
            if (value == null) return remove(key);
            puts.put(key, value);
            removes.remove(key);
            return this;
        }

        @Override public Editor remove(String key) {
            removes.add(key);
            puts.remove(key);
            return this;
        }

        @Override public Editor clear() {
            clear = true;
            return this;
        }

        @Override public boolean commit() {
            java.util.List<String> keys = new java.util.ArrayList<>();
            synchronized (values) {
                if (clear) {
                    values.clear();
                    keys.add(null);
                }
                for (String k : removes) if (values.remove(k) != null) keys.add(k);
                for (Map.Entry<String, Object> e : puts.entrySet()) {
                    if (!e.getValue().equals(values.put(e.getKey(), e.getValue()))) keys.add(e.getKey());
                }
            }
            if (notify) changed(keys);
            return true;
        }

        @Override public void apply() { commit(); }
    }
}
