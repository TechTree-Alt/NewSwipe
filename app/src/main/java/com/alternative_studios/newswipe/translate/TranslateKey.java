package com.alternative_studios.newswipe.translate;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 사용자가 넣은 번역 엔진의 API 키 (엔진마다 따로)와 Microsoft Translator 리소스의 지역. 설정 파일(Prefs.FILE)과 따로 저장해,
 * 설정 내보내기·백업 파일과 '기본값으로 되돌리기'에 섞이지 않게 한다 (내보낸 파일을 남에게 줘도 키가 따라가지 않는다).
 * 이 앱만 읽을 수 있는 기기 안의 저장 공간에 두며, 앱 데이터 백업도 꺼져 있다.
 */
public final class TranslateKey {
    private TranslateKey() {
    }

    private static final String FILE = "translate_secret", REGION = "microsoft_region";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static String keyName(String engine) {
        return TranslateEngines.orDefault(engine) + "_api_key";
    }

    private static String read(Context c, String name) {
        try {
            String v = sp(c).getString(name, "");
            return v == null ? "" : v;
        } catch (ClassCastException e) {
            return "";
        }
    }

    /** 이 엔진의 저장된 키 (없으면 ""). */
    public static String get(Context c, String engine) {
        return read(c, keyName(engine));
    }

    public static boolean has(Context c, String engine) {
        return !get(c, engine).isEmpty();
    }

    /** 어느 엔진이든 키를 넣은 적이 있는지. */
    public static boolean hasAny(Context c) {
        for (String e : TranslateEngines.ALL) if (has(c, e)) return true;
        return false;
    }

    /** 키를 저장한다 (빈 글이면 지운다). */
    public static void set(Context c, String engine, String key) {
        if (key == null || key.trim().isEmpty()) sp(c).edit().remove(keyName(engine)).apply();
        else sp(c).edit().putString(keyName(engine), key.trim()).apply();
    }

    /** Microsoft Translator 리소스의 지역 (없으면 "": 전역 리소스). */
    public static String region(Context c) {
        return read(c, REGION);
    }

    public static void setRegion(Context c, String region) {
        if (region == null || region.isEmpty()) sp(c).edit().remove(REGION).apply();
        else sp(c).edit().putString(REGION, region).apply();
    }

    /** 보여 줄 때 쓰는 가린 키: 끝 네 글자만 (예: "••••1a2b", DeepL 무료 키는 "••••1a2b:fx"). */
    public static String masked(String key) {
        if (key == null || key.isEmpty()) return "";
        String k = key.endsWith(":fx") ? key.substring(0, key.length() - 3) : key;
        String tail = k.length() <= 4 ? k : k.substring(k.length() - 4);
        return "••••" + tail + (key.endsWith(":fx") ? ":fx" : "");
    }
}
