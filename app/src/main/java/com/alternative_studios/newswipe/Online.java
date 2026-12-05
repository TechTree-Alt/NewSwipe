package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;

import com.alternative_studios.newswipe.imagesearch.ImageSearch;
import com.alternative_studios.newswipe.translate.Translator;

import java.io.InputStream;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 온라인 기능 (인터넷을 쓰는 기능). 인터넷 판(NewSwipe online flavor, Google Play 판 play flavor)에만 구현이 있고
 * (src/internet의 NetOnline과 판마다의 GitHubOnline·PlayOnline), 오프라인 판(NewSwipe (오프라인), offline flavor)에는
 * 인터넷 권한도 이 구현도 없다.
 *
 * <p>온라인 기능은 하나의 관문 {@link Edition#online}으로만 연다. 이것이 null이면 (오프라인 판이거나, 온라인 판에서
 * '인터넷 연결 권한'을 껐으면) 오프라인 판과 똑같이 보이고 동작해야 한다:
 * <ul>
 *   <li>오프라인 판에도 있는 기능(업데이트 확인, 사전·언어 팩 받기)은 웹 브라우저로 릴리스 페이지를 연다.</li>
 *   <li>온라인 판에만 있는 기능(번역, 이미지 검색 등)은 설정 항목, 키보드의 버튼·도구 막대 버튼·기능 목록 어디에도 보이지 않는다.
 *       그런 기능은 여기에 메서드를 더하고(구현은 src/internet), 화면을 그릴 때마다 online이 null인지 보고 항목을 넣거나 뺀다.
 *       설정값을 {@link Edition#ONLINE}이나 Prefs.INTERNET으로 따로 묻지 않는다.</li>
 * </ul>
 */
public interface Online {

    /**
     * 앱 업데이트를 확인한다. 온라인 판: 최신 앱 릴리스를 확인해, 새 버전이 있으면 변경 사항과 다운로드 버튼을 보이고 받아서 설치한다.
     * Google Play 판: Play 스토어의 NewSwipe 페이지를 연다 (업데이트는 Play 스토어가 한다).
     */
    void checkForUpdate(Activity activity);

    /**
     * 최신 앱 릴리스의 변경 사항을 GitHub에서 받아 보인다 (업데이트한 뒤 처음 열 때 뜨는 '업데이트 완료' 창의 '변경사항 보기').
     * 판과 상관없이 같다.
     */
    void showReleaseNotes(Activity activity);

    /**
     * 이름이 {@code assetPrefix-<버전>.zip}인 최신 팩을 GitHub 릴리스에서 찾아, 확인 창을 거쳐 받으면서 install에 흘려 넣는다.
     * <ul>
     *   <li>설치하지 않았으면 (installedVersion이 null): 버전과 크기를 보이고 받을지 묻는다.</li>
     *   <li>설치했으면: 더 새 팩이 없으면 '이미 최신 버전입니다.'를, 있으면 크기와 함께 업데이트할지 묻는다.</li>
     * </ul>
     * install은 백그라운드 스레드에서 불리며 예외를 던지지 않고 결과를 돌려준다. done은 UI 스레드에서 그 결과로 불린다.
     * 팩을 찾지 못했거나 연결이 실패했거나 사용자가 취소하면 done은 불리지 않고 직접 알린다.
     *
     * @param packName         창에 쓰는 팩 이름 (예: "사전 팩", "일본어 언어 팩")
     * @param installedVersion 설치한 팩의 버전 (설치하지 않았으면 null)
     */
    <T> void getPack(Activity activity, String assetPrefix, String packName, String installedVersion,
                     Function<InputStream, T> install, Consumer<T> done);

    /**
     * 번역 엔진 ({@link com.alternative_studios.newswipe.translate.TranslateEngines}: Microsoft Translator, DeepL).
     * 사용자가 설정에 넣은 자기 API 키를 쓴다. 키가 비었거나 형식이 맞지 않으면 (공백·제어 문자 등) null.
     * 키가 실제로 맞는지는 {@link Translator#check()}를 불러 봐야 안다. 만드는 데 드는 일은 없다 (연결은 부를 때 맺는다).
     * 실제 HTTPS 호출은 따로 떨어진 인터넷 프로세스에서 하고, 잠시 쓰지 않으면 그 프로세스를 끝낸다 (키보드 프로세스에 TLS 등의
     * 메모리가 남지 않게).
     *
     * @param region Microsoft Translator 리소스의 지역 (예: "koreacentral". 전역 리소스면 ""). 다른 엔진은 쓰지 않는다.
     */
    Translator translator(Context context, String engine, String apiKey, String region);

    /**
     * 이미지 검색 (덕덕고). 붙잡는 것이 없어 닫을 필요가 없다. 번역처럼 실제 HTTPS 호출은 따로 떨어진 인터넷 프로세스에서 하고,
     * 받은 미리보기·원본은 앱 캐시 폴더의 파일로 넘겨받는다 (키보드 프로세스에 TLS 등의 메모리가 남지 않게).
     */
    ImageSearch imageSearch(Context context);

    /**
     * 프리셋 갤러리를 GitHub에서 받아 그 내용(JSON 글, {@link Preset#parseGallery}로 읽는다)을 done에 넘긴다. 받는 동안 진행 창을 보인다.
     * 갤러리는 저장소의 presets 브랜치에 있는 gallery.json이다 (프리셋 제출 이슈를 관리자가 승인하면 워크플로가 더한다).
     * done은 UI 스레드에서 불린다. 연결이 실패했거나 사용자가 취소하면 done은 불리지 않고 직접 알린다.
     */
    void getPresetGallery(Activity activity, Consumer<String> done);

    /**
     * 테마 갤러리를 GitHub에서 받아 그 내용(JSON 글, 프리셋 갤러리와 같은 꼴: {@link Preset#parseGallery})을 done에 넘긴다.
     * 갤러리는 저장소의 themes 브랜치에 있는 themes.json이다 (테마 제출 이슈를 관리자가 승인하면 워크플로가 더한다).
     * {@link #getPresetGallery}처럼 진행 창을 보이고, 실패·취소하면 done은 불리지 않는다.
     */
    void getThemeGallery(Activity activity, Consumer<String> done);

    /** 설정 화면이 다시 보일 때 (예: 시스템 설정에서 앱 설치를 허용하고 돌아왔을 때 받아 둔 업데이트를 이어서 설치한다). */
    default void onResume(Activity activity) {
    }
}
