package com.alternative_studios.newswipe;

import android.app.Activity;

import java.io.InputStream;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 인터넷을 쓰는 기능. NewSwipe+(plus 판)에만 구현이 있고, NewSwipe(standard 판)에는 인터넷 권한도 이 구현도 없다.
 * {@link Edition#online}이 null이면 (NewSwipe이거나, NewSwipe+에서 '인터넷 연결 권한'을 껐으면) 공통 코드는
 * 지금처럼 웹 브라우저로 릴리스 페이지를 연다.
 */
public interface Online {

    /** 최신 앱 릴리스를 확인해, 새 버전이 있으면 변경 사항과 다운로드 버튼을 보이고 받아서 설치한다. */
    void checkForUpdate(Activity activity);

    /**
     * 이름이 {@code assetPrefix-<버전>.zip}인 최신 팩을 GitHub 릴리스에서 찾아 받으면서 install에 흘려 넣는다.
     * install은 백그라운드 스레드에서 불리며 예외를 던지지 않고 결과를 돌려준다. done은 UI 스레드에서 그 결과로 불린다.
     * 팩을 찾지 못했거나 연결이 실패했거나 사용자가 취소하면 done은 불리지 않고 직접 알린다.
     *
     * @param title 받는 동안 띄우는 창의 제목 (예: "사전 팩 받기")
     */
    <T> void downloadPack(Activity activity, String assetPrefix, String title,
                          Function<InputStream, T> install, Consumer<T> done);

    /** 설정 화면이 다시 보일 때 (예: 시스템 설정에서 앱 설치를 허용하고 돌아왔을 때 받아 둔 업데이트를 이어서 설치한다). */
    default void onResume(Activity activity) {
    }
}
