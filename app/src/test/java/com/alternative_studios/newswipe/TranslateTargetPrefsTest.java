package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;

import android.content.SharedPreferences;

import org.junit.Test;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** 번역의 즐겨찾는 언어: 예전 판의 '내 언어'·'번역할 언어'·방향에서 옮겨 담기. */
public class TranslateTargetPrefsTest {
    private static final class FakeSp implements SharedPreferences {
        final Map<String, Object> m = new HashMap<>();
        @Override public Map<String, ?> getAll() { return m; }
        @Override public String getString(String k, String d) { Object o = m.get(k); return o == null ? d : (String) o; }
        @Override public Set<String> getStringSet(String k, Set<String> d) { return d; }
        @Override public int getInt(String k, int d) { Object o = m.get(k); return o == null ? d : (Integer) o; }
        @Override public long getLong(String k, long d) { return d; }
        @Override public float getFloat(String k, float d) { return d; }
        @Override public boolean getBoolean(String k, boolean d) { return d; }
        @Override public boolean contains(String k) { return m.containsKey(k); }
        @Override public Editor edit() { throw new UnsupportedOperationException(); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }
    }

    private static Prefs prefs(FakeSp sp) throws Exception {
        Constructor<Prefs> c = Prefs.class.getDeclaredConstructor(SharedPreferences.class, boolean.class, String.class,
                boolean.class);
        c.setAccessible(true);
        return c.newInstance(sp, false, Prefs.PROFILE_PORTRAIT, false);
    }

    @Test
    public void freshInstallTranslatesIntoEnglishFirst() throws Exception {
        Prefs p = prefs(new FakeSp());
        assertEquals(Arrays.asList("EN-US", "KO"), p.translateTargets());
        assertEquals("EN-US", p.translateTarget());
    }

    @Test
    public void legacyLanguagesBecomeFavorites() throws Exception {
        FakeSp sp = new FakeSp();
        sp.m.put(Prefs.TRANSLATE_MINE, "KO");
        sp.m.put(Prefs.TRANSLATE_THEIRS, "JA");
        sp.m.put(Prefs.TRANSLATE_MODE, 1);
        Prefs p = prefs(sp);
        assertEquals(Arrays.asList("JA", "KO"), p.translateTargets());
        assertEquals("JA", p.translateTarget());
    }

    @Test
    public void legacyReverseDirectionStartsWithMyLanguage() throws Exception {
        FakeSp sp = new FakeSp();
        sp.m.put(Prefs.TRANSLATE_MINE, "KO");
        sp.m.put(Prefs.TRANSLATE_THEIRS, "JA");
        sp.m.put(Prefs.TRANSLATE_MODE, 2);
        assertEquals("KO", prefs(sp).translateTarget());
    }

    @Test
    public void storedTargetMustBeAFavorite() throws Exception {
        FakeSp sp = new FakeSp();
        sp.m.put(Prefs.TRANSLATE_TARGETS, "FR,DE");
        sp.m.put(Prefs.TRANSLATE_TARGET, "DE");
        assertEquals("DE", prefs(sp).translateTarget());
        sp.m.put(Prefs.TRANSLATE_TARGET, "JA");   // 즐겨찾기에서 뺐다
        assertEquals("FR", prefs(sp).translateTarget());
    }
}
