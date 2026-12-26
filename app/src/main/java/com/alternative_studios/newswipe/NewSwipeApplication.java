package com.alternative_studios.newswipe;

import android.app.Application;

/** Track app windows even when settings starts before the keyboard service. */
public final class NewSwipeApplication extends Application {
    final BackgroundActivities activities = new BackgroundActivities();

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(activities);
    }
}
