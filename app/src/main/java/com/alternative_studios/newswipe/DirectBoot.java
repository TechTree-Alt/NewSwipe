package com.alternative_studios.newswipe;

import android.content.Context;
import android.os.UserManager;

import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;

/**
 * 재부팅 뒤 아직 한 번도 잠금을 풀지 않은 상태(BFU, Direct Boot)에서 키보드를 쓰기 위한 규칙.
 * <p>
 * 이때는 앱의 일반 저장소(설정 파일, 사전·학습 기록, 클립보드 기록)가 암호화된 채로 잠겨 있어 읽을 수 없다. 키보드는 저장된 설정 대신
 * 메모리에만 두는 기본 설정({@link Prefs#locked()})으로 뜨고, 사용자 정보가 들어갈 수 있는 기능(단어 추천·학습, 클립보드 기록,
 * 단축어, 자동 완성 칩, 일본어·중국어 사전, 온라인 기능)과 잠금을 풀어야 열 수 있는 화면(설정, 음성 입력)은 쓰지 않는다.
 * 잠금을 처음 풀면 키보드 프로세스를 끝내고 시스템이 다시 띄워, 저장된 설정과 기록을 쓰는 평소 키보드로 돌아온다.
 * 이 상태에서는 아무것도 기기에 남기지 않는다 (키 소리 파일만 기기 보호 저장소의 캐시에 만든다: 사용자 정보가 없다).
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
