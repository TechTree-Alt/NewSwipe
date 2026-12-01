package com.alternative_studios.newswipe.translate;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 사용자가 넣은 DeepL API 키. 설정 파일(Prefs.FILE)과 따로 저장해, 설정 내보내기·백업 파일과 '기본값으로 되돌리기'에
 * 섞이지 않게 한다 (내보낸 파일을 남에게 줘도 키가 따라가지 않는다). 이 앱만 읽을 수 있는 기기 안의 저장 공간에 두며,
 * 앱 데이터 백업도 꺼져 있다.
 */
public final class TranslateKey {
    private TranslateKey() {
    }

    private static final String FILE = "translate_secret", KEY = "deepl_api_key";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** 저장된 키 (없으면 ""). */
    public static String get(Context c) {
        try {
            String v = sp(c).getString(KEY, "");
            return v == null ? "" : v;
        } catch (ClassCastException e) {
            return "";
        }
    }

    public static boolean has(Context c) {
        return !get(c).isEmpty();
    }

    /** 키를 저장한다 (빈 글이면 지운다). */
    public static void set(Context c, String key) {
        if (key == null || key.trim().isEmpty()) sp(c).edit().remove(KEY).apply();
        else sp(c).edit().putString(KEY, key.trim()).apply();
    }

    /** 보여 줄 때 쓰는 가린 키: 끝 네 글자만 (예: "••••1a2b:fx"). */
    public static String masked(String key) {
        if (key == null || key.isEmpty()) return "";
        String k = key.endsWith(":fx") ? key.substring(0, key.length() - 3) : key;
        String tail = k.length() <= 4 ? k : k.substring(k.length() - 4);
        return "••••" + tail + (key.endsWith(":fx") ? ":fx" : "");
    }
}
