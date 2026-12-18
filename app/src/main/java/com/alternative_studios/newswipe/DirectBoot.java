package com.alternative_studios.newswipe;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;

import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;

/**
 * 재부팅 뒤 아직 한 번도 잠금을 풀지 않은 상태(BFU, Direct Boot)에서 키보드를 쓰기 위한 규칙.
 * <p>
 * 이때는 앱의 일반 저장소(설정 파일, 사전·학습 기록, 클립보드 기록)가 암호화된 채로 잠겨 있어 읽을 수 없다. 그래서 잠금이 풀려 있는
 * 동안 설정 가운데 사용자 정보가 없는 값(테마, 자판 배열, 높이, 진동 등 꾸민 값)을 기기 보호 저장소의 사본({@link #MIRROR_FILE})에
 * 맞춰 두고({@link #startMirror}), 잠금을 풀기 전에는 그 사본을 메모리로 읽어 쓴다 ({@link Prefs#locked()}). 사용자가 적은 글이나
 * 쓴 기록이 담기는 값(단축어 문장, 최근·고정 이모지, 내 테마 보관함의 이름, 번역 설정 등: {@link #mirrored})은 사본에 넣지 않는다.
 * <p>
 * 잠금을 풀기 전에는 사용자 정보가 들어갈 수 있는 기능(단어 추천·학습, 클립보드 기록, 단축어, 자동 완성 칩, 일본어·중국어 사전,
 * 온라인 기능)과 잠금을 풀어야 열 수 있는 화면(설정, 음성 입력)은 쓰지 않는다. 그동안 바꾼 값(한 손 모드 등)은 메모리에만 두고
 * 사본에도 쓰지 않는다. 잠금을 처음 풀면 키보드 프로세스를 끝내고 시스템이 다시 띄워, 저장된 설정과 기록을 쓰는 평소 키보드로 돌아온다.
 * 기기 보호 저장소에는 설정 사본과 키 소리 파일만 둔다.
 */
public final class DirectBoot {
    private DirectBoot() {
    }

    /** 한 번 풀린 것을 본 뒤에는 다시 묻지 않는다 (같은 프로세스에서 사용자 저장소가 다시 잠기지 않는다). */
    private static volatile boolean unlockedSeen;

    /** 사용자 저장소가 아직 잠겨 있는지 (BFU). */
    public static boolean locked(Context c) {
        if (unlockedSeen) return false;
        UserManager um = c.getSystemService(UserManager.class);
        if (um == null || um.isUserUnlocked()) {
            unlockedSeen = true;
            return false;
        }
        return true;
    }

    /**
     * 사용자 정보가 없는 파일(만들어 쓰는 키 소리 등)을 둘 곳. 잠겨 있으면 기기 보호 저장소, 풀려 있으면 평소 저장소.
     */
    public static Context storage(Context c) {
        return locked(c) ? c.createDeviceProtectedStorageContext() : c;
    }

    /** 기기 보호 저장소에 두는 설정 사본의 파일 이름. */
    static final String MIRROR_FILE = "settings_bfu";

    /**
     * 설정 사본에 넣는 값인지. 사용자가 적은 글이나 쓴 기록, 계정에 묶인 값은 넣지 않는다:
     * 단축어(줄임말·문장), 최근·고정 이모지, 내 테마 보관함(테마 이름), 번역 설정, 앱 화면 상태(업데이트 확인 날짜, 메모리 기록 등).
     */
    static boolean mirrored(String key) {
        if (key == null) return false;
        return !(key.startsWith(Prefs.SHORTCUT_PREFIX)
                || Prefs.RECENT_EMOJI.equals(key) || Prefs.PINNED_EMOJI.equals(key)
                || key.startsWith(ThemeLibrary.ENTRY_PREFIX)   // 보관함 차례(IDS)도 이 앞말로 시작한다
                || key.startsWith("translate_")
                || Prefs.INTERNET.equals(key) || Prefs.MEMORY_LOG.equals(key)
                || Prefs.LAST_VERSION_CODE.equals(key) || Prefs.LAST_UPDATE_CHECK_DAY.equals(key)
                || Prefs.DAILY_UPDATE_CHECK.equals(key));
    }

    /** 사본에 넣을 값만 고른다 (잠금을 풀기 전에 사본을 읽을 때도 한 번 더 거른다). */
    static java.util.Map<String, Object> mirrorValues(java.util.Map<String, ?> all) {
        java.util.Map<String, Object> out = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, ?> e : all.entrySet()) {
            if (e.getValue() != null && mirrored(e.getKey())) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** to를 from의 사본으로 맞춘다 (바뀐 값만 쓴다). 바꾼 것이 있으면 true. */
    static boolean copyAll(SharedPreferences from, SharedPreferences to) {
        java.util.Map<String, Object> want = mirrorValues(from.getAll());
        java.util.Map<String, ?> have = to.getAll();
        SharedPreferences.Editor e = to.edit();
        boolean changed = false;
        for (String k : have.keySet()) {
            if (!want.containsKey(k)) {
                e.remove(k);
                changed = true;
            }
        }
        for (java.util.Map.Entry<String, Object> en : want.entrySet()) {
            if (en.getValue().equals(have.get(en.getKey()))) continue;
            changed |= put(e, en.getKey(), en.getValue());
        }
        if (changed) e.apply();
        return changed;
    }

    /** 값 하나를 사본에 맞춘다. */
    static void copyKey(SharedPreferences from, SharedPreferences to, String key) {
        if (!mirrored(key)) return;
        Object v = from.getAll().get(key);
        if (v == null) {
            if (to.contains(key)) to.edit().remove(key).apply();
            return;
        }
        if (v.equals(to.getAll().get(key))) return;
        SharedPreferences.Editor e = to.edit();
        if (put(e, key, v)) e.apply();
    }

    @SuppressWarnings("unchecked")
    private static boolean put(SharedPreferences.Editor e, String k, Object v) {
        if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof Float) e.putFloat(k, (Float) v);
        else if (v instanceof String) e.putString(k, (String) v);
        else if (v instanceof java.util.Set) e.putStringSet(k, (java.util.Set<String>) v);
        else return false;
        return true;
    }

    /** 바뀐 설정을 사본에 옮기는 리스너. SharedPreferences는 리스너를 약하게 붙잡으므로 여기서 붙잡아 둔다. */
    private static SharedPreferences.OnSharedPreferenceChangeListener mirrorListener;

    /**
     * 잠금이 풀려 있을 때 설정 사본을 맞추고, 이후 바뀌는 값도 옮긴다 (프로세스마다 한 번: 설정 화면이든 키보드든 먼저 설정을 연 쪽).
     */
    static synchronized void startMirror(Context c, SharedPreferences settings) {
        if (mirrorListener != null) return;
        final SharedPreferences copy;
        try {
            copy = c.createDeviceProtectedStorageContext().getSharedPreferences(MIRROR_FILE, Context.MODE_PRIVATE);
            copyAll(settings, copy);
        } catch (RuntimeException e) {
            return;   // 사본을 만들지 못하면 잠금을 풀기 전에는 기본 설정으로 뜬다
        }
        mirrorListener = (sp, key) -> {
            try {
                if (key == null) copyAll(sp, copy);   // 설정을 모두 지웠다 (설정 가져오기 등)
                else copyKey(sp, copy, key);
            } catch (RuntimeException ignored) {
                // 다음에 바뀔 때나 다음 프로세스에서 다시 맞춘다
            }
        };
        settings.registerOnSharedPreferenceChangeListener(mirrorListener);
    }

    /** 잠금을 풀기 전: 설정 사본의 값 (읽지 못하면 빈 값: 기본 설정). */
    static java.util.Map<String, Object> readMirror(Context c) {
        try {
            return mirrorValues(c.createDeviceProtectedStorageContext()
                    .getSharedPreferences(MIRROR_FILE, Context.MODE_PRIVATE).getAll());
        } catch (RuntimeException e) {
            return new java.util.HashMap<>();
        }
    }

    /**
     * 잠금을 풀기 전에도 보이는 도구 막대 버튼인지. 클립보드(기록), 음성 입력(다른 앱을 연다), 설정(잠금을 풀어야 열린다),
     * 번역·이미지 검색(온라인 기능)은 숨긴다.
     */
    public static boolean toolAllowed(String id) {
        return !(ToolbarButtons.CLIPBOARD.equals(id) || ToolbarButtons.VOICE.equals(id) || ToolbarButtons.SETTINGS.equals(id)
                || ToolbarButtons.isOnline(id));
    }

    /** 잠금을 풀기 전에도 쓰는 키 기능(밀기·길게 누르기)인지. {@link #toolAllowed}와 같은 기능을 막는다. */
    public static boolean actionAllowed(String id) {
        return !(SwipeAction.CLIPBOARD_OPEN.equals(id) || SwipeAction.CLIPBOARD_PINNED.equals(id) || SwipeAction.VOICE.equals(id)
                || SwipeAction.SETTINGS.equals(id) || SwipeAction.isOnline(id));
    }
}
