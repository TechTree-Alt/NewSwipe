package com.alternative_studios.newswipe.translate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class TranslateTargetsTest {

    @Test
    public void parsesStoredFavorites() {
        assertEquals(Arrays.asList("JA", "EN-US"), TranslateTargets.parse("JA,EN-US", "KO", "EN-US"));
        // 모르는 코드·중복·빈 칸은 버린다
        assertEquals(Arrays.asList("FR", "KO"), TranslateTargets.parse("FR, xx,FR,,KO", null, null));
        // 남는 것이 없으면 기본값
        assertEquals(Arrays.asList("EN-US", "KO"), TranslateTargets.parse("xx", null, null));
    }

    @Test
    public void migratesFromLegacyLanguages() {
        assertEquals(Arrays.asList("EN-US", "KO"), TranslateTargets.parse(null, null, null));
        assertEquals(Arrays.asList("JA", "KO"), TranslateTargets.parse(null, "KO", "JA"));
        assertEquals(Arrays.asList("DE", "EN-GB"), TranslateTargets.parse(null, "EN-GB", "DE"));
        assertEquals(Arrays.asList("EN-US", "KO"), TranslateTargets.parse(null, "old", "EN-US"));
    }

    @Test
    public void joinRoundTrips() {
        List<String> f = Arrays.asList("EN-US", "JA", "ZH-HANS");
        assertEquals("EN-US,JA,ZH-HANS", TranslateTargets.join(f));
        assertEquals(f, TranslateTargets.parse(TranslateTargets.join(f), null, null));
    }

    @Test
    public void currentFallsBackToFirstFavorite() {
        List<String> f = Arrays.asList("EN-US", "JA");
        assertEquals("JA", TranslateTargets.current("JA", f));
        assertEquals("EN-US", TranslateTargets.current("FR", f));   // 즐겨찾기에서 뺐다
        assertEquals("EN-US", TranslateTargets.current(null, f));
    }

    @Test
    public void nextCyclesThroughFavorites() {
        List<String> f = Arrays.asList("EN-US", "JA", "KO");
        assertEquals("JA", TranslateTargets.next("EN-US", f));
        assertEquals("KO", TranslateTargets.next("JA", f));
        assertEquals("EN-US", TranslateTargets.next("KO", f));
        assertEquals("EN-US", TranslateTargets.next("FR", f));   // 즐겨찾기에 없으면 처음부터
        assertEquals("EN-US", TranslateTargets.next("EN-US", Arrays.asList("EN-US")));
    }

    @Test
    public void applyKeepsOrderAndAppendsNew() {
        String[] codes = {"KO", "EN-US", "JA", "FR"};
        List<String> old = Arrays.asList("JA", "KO");
        assertEquals(Arrays.asList("JA", "KO", "EN-US"),
                TranslateTargets.apply(old, codes, new boolean[]{true, true, true, false}));
        assertEquals(Arrays.asList("KO", "FR"),
                TranslateTargets.apply(old, codes, new boolean[]{true, false, false, true}));
        assertNull(TranslateTargets.apply(old, codes, new boolean[4]));
    }

    @Test
    public void labelShowsRegionOnlyWhenNeeded() {
        assertEquals("→ EN", TranslateTargets.label("EN-US", Arrays.asList("EN-US", "KO")));
        assertEquals("→ EN-GB", TranslateTargets.label("EN-GB", Arrays.asList("EN-US", "EN-GB")));
        assertEquals("→ ZH", TranslateTargets.label("ZH-HANS", Arrays.asList("ZH-HANS", "JA")));
    }
}
