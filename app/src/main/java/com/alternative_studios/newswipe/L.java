package com.alternative_studios.newswipe;

import android.content.Context;
import android.os.Build;

import java.util.Locale;

/**
 * 화면에 보이는 글의 언어. 앱 언어(설정 › 언어 › 앱 언어, 시스템을 따르면 시스템 언어)가 한국어면 한국어로,
 * 그 밖의 언어면 영어로 보인다.
 *
 * <p>글은 쓰는 자리에서 두 언어를 나란히 적는다: {@code L.t("설정", "Settings")}. 같은 말은 어디서나 같은 영어로 옮긴다
 * (용어는 저장소의 docs/TERMS.md 참고).
 *
 * <p>Android 13 이상에서는 앱 언어를 시스템의 앱별 언어로 저장하고, {@link #init}이 앱별 언어와 시스템 언어를
 * {@link android.app.LocaleManager}에서 읽어 둔다. {@link Locale#getDefault()}는 쓰지 않는다: 프로세스 전체가 함께 쓰는 값이라
 * 같은 프로세스의 키보드(IME) 창 설정이 바뀔 때 앱별 언어가 빠진 시스템 언어로 덮어써질 수 있고, 그 뒤에 다시 그린 화면
 * (언어 팩 설치·삭제 뒤처럼)이 다른 언어로 보였다. 그보다 낮은 버전에서는 설정값으로 저장하고 {@link #init}이 읽어 둔 값을 쓴다. 언어를 바꾸면 다시 그리는 화면부터 새 언어로
 * 보이므로, 글을 static final 값에 담아 두지 않는다.
 */
public final class L {

    private L() { }

    /** Android 12 이하에서 쓰는 앱 언어 설정 키 ("": 시스템, "ko", "en"). */
    static final String PREF_UI_LANGUAGE = "ui_language";

    /** 고른 앱 언어 ("ko"·"en", null이면 시스템). */
    private static volatile String override;

    /** Android 13 이상: init 때 읽은 시스템 언어 (앱별 언어가 없을 때 쓴다). null이면 Locale.getDefault(). */
    private static volatile String system;

    /** 저장된 앱 언어를 읽어 둔다 (화면과 키보드가 만들어질 때, 키보드의 설정이 바뀔 때 부른다). */
    public static void init(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            override = appLocale(c);
            system = systemLanguage(c);
            return;
        }
        String v = new Prefs(c).raw().getString(PREF_UI_LANGUAGE, "");
        override = v.isEmpty() ? null : v;
    }

    /** 고른 앱 언어: "" (시스템), "ko", "en". */
    static String language(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            String l = appLocale(c);
            return l == null ? "" : l;
        }
        return new Prefs(c).raw().getString(PREF_UI_LANGUAGE, "");
    }

    /** 앱 언어를 바꾼다 ("": 시스템을 따름). */
    static void setLanguage(Context c, String tag) {
        if (Build.VERSION.SDK_INT >= 33) {
            android.app.LocaleManager lm = c.getSystemService(android.app.LocaleManager.class);
            if (lm != null) lm.setApplicationLocales(tag.isEmpty()
                    ? android.os.LocaleList.getEmptyLocaleList() : android.os.LocaleList.forLanguageTags(tag));
            override = tag.isEmpty() ? null : tag;
            return;
        }
        new Prefs(c).raw().edit().putString(PREF_UI_LANGUAGE, tag).apply();
        override = tag.isEmpty() ? null : tag;
    }

    /** 지금 화면 언어가 한국어인지. */
    public static boolean ko() {
        String o = override;
        if (o == null) o = system;
        return "ko".equals(o != null ? o : Locale.getDefault().getLanguage());
    }

    /** Android 13 이상: 시스템에 저장된 이 앱의 앱별 언어 ("ko"·"en", 없으면 null). */
    @android.annotation.TargetApi(33)
    private static String appLocale(Context c) {
        android.app.LocaleManager lm = c.getSystemService(android.app.LocaleManager.class);
        android.os.LocaleList l = lm == null ? null : lm.getApplicationLocales();
        if (l == null || l.isEmpty()) return null;
        return "ko".equals(l.get(0).getLanguage()) ? "ko" : "en";
    }

    /** Android 13 이상: 기기(시스템) 언어. 앱별 언어가 섞이지 않은 값을 읽는다. 못 읽으면 null. */
    @android.annotation.TargetApi(33)
    private static String systemLanguage(Context c) {
        android.os.LocaleList l = null;
        if (Build.VERSION.SDK_INT >= 34) {
            android.app.LocaleManager lm = c.getSystemService(android.app.LocaleManager.class);
            if (lm != null) l = lm.getSystemLocales();
        } else {
            l = android.content.res.Resources.getSystem().getConfiguration().getLocales();
        }
        return l == null || l.isEmpty() ? null : l.get(0).getLanguage();
    }

    /** 지금 화면 언어의 글: 한국어면 ko, 그 밖에는 en. */
    public static String t(String ko, String en) {
        return ko() ? ko : en;
    }
}
