package com.alternative_studios.newswipe;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;

import java.util.ArrayList;
import java.util.List;

/**
 * 뒤로 간 채 오래 남은 앱 화면(설정, 처음 설정, 편집 화면)을 닫는다. 키보드가 등록한다 ({@code NewSwipeIME.onCreate}).
 *
 * <p>설정 화면은 키보드와 같은 프로세스에서 돈다. 보통 앱은 화면을 뒤로 보내면 시스템이 곧 그 프로세스를 끝내 화면이 쥔 메모리
 * (뷰, 미리보기 자판, 그림자 비트맵 등)도 함께 돌려주지만, 키보드 프로세스는 키보드로 쓰는 동안 끝나지 않는다. 그래서 설정 화면을
 * 한 번 열고 홈으로 나가면 그 화면이 메모리에 계속 남아 있었다. 앱의 화면이 하나도 보이지 않은 채 {@link #DELAY_MS}가 지나면 그
 * 화면들을 닫는다 (최근 앱 목록에는 남고, 다시 열면 처음부터 연다: 뒤로 가기로 나간 것과 같다).
 */
final class BackgroundActivities implements Application.ActivityLifecycleCallbacks {
    /** 앱 화면이 모두 가려진 뒤 이만큼 지나면 닫는다 (다른 앱에서 키를 복사해 오는 정도의 시간은 넉넉히 기다린다). */
    static final long DELAY_MS = 5 * 60_000;

    private final Handler main;
    /** 닫은 뒤 할 일 (메모리를 거둔다). */
    private final Runnable afterClose;
    private final List<Activity> alive = new ArrayList<>();
    private int started;

    BackgroundActivities(Handler main, Runnable afterClose) {
        this.main = main;
        this.afterClose = afterClose;
    }

    /** 살아 있는 앱 화면 수 (메모리 기록에 함께 남긴다). */
    int aliveCount() {
        return alive.size();
    }

    private final Runnable closeAll = this::closeAll;

    private void closeAll() {
        if (started > 0 || alive.isEmpty()) return;
        for (Activity a : new ArrayList<>(alive)) {
            if (!a.isFinishing()) a.finish();
        }
        main.postDelayed(this::afterCloseIfGone, 3_000);   // 화면들이 onDestroy까지 다 간 뒤에
    }

    private void afterCloseIfGone() {
        if (started == 0 && alive.isEmpty()) afterClose.run();
    }

    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        alive.add(activity);
    }

    @Override
    public void onActivityStarted(Activity activity) {
        started++;
        main.removeCallbacks(closeAll);
    }

    @Override
    public void onActivityStopped(Activity activity) {
        if (started > 0) started--;
        // 화면을 돌리는 등으로 다시 만드는 중이면 곧 다시 시작한다 (그래도 기다렸다가 확인하므로 닫히지 않는다).
        if (started == 0) {
            main.removeCallbacks(closeAll);
            main.postDelayed(closeAll, DELAY_MS);
        }
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
        alive.remove(activity);
    }

    @Override
    public void onActivityResumed(Activity activity) {
    }

    @Override
    public void onActivityPaused(Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
    }
}
