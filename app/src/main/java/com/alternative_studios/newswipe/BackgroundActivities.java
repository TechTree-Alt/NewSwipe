package com.alternative_studios.newswipe;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/**
 * 살아 있는 앱 화면(설정, 처음 설정, 편집 화면) 수를 센다 (메모리 기록에 함께 남긴다). {@link NewSwipeApplication}에서 등록한다.
 *
 * <p>예전에는 앱 화면이 모두 가려진 채 5분이 지나면 닫았지만, 테마를 만들다 다른 앱을 잠깐 보고 오면 고치던 것이 날아가므로
 * 닫지 않는다. 뒤에 남은 화면은 시스템이 알아서 거둔다.
 */
final class BackgroundActivities implements Application.ActivityLifecycleCallbacks {
    private int alive, started;

    int startedCount() {
        return started;
    }

    /** 살아 있는 앱 화면 수. */
    int aliveCount() {
        return alive;
    }

    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        alive++;
    }

    @Override
    public void onActivityDestroyed(Activity activity) {
        if (alive > 0) alive--;
    }

    @Override
    public void onActivityStarted(Activity activity) {
        started++;
    }

    @Override
    public void onActivityStopped(Activity activity) {
        if (started > 0) started--;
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
