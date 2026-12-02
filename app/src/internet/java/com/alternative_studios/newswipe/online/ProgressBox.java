package com.alternative_studios.newswipe.online;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.alternative_studios.newswipe.AppDialog;
import com.alternative_studios.newswipe.AppTheme;
import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.ui.Ui;

import java.util.Locale;

/**
 * 받는 동안 띄우는 창: 상태 글과 진행 막대, 취소 버튼. 창을 닫으면(취소·뒤로 가기) 받기를 멈춘다.
 * UI 스레드에서 만들고 부른다. 받는 양은 {@link #track}이 0.1초마다 읽어 그린다.
 */
final class ProgressBox {
    private static final long POLL_MS = 100;

    private final Activity activity;
    private final AppDialog dialog;
    private final TextView status;
    private final ProgressBar bar;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean cancelled;
    private boolean finished;
    private Transfer download;
    private Runnable onCancel;
    private String label = "";

    ProgressBox(Activity activity, String title, String text) {
        this.activity = activity;
        AppTheme colors = AppTheme.of(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int side = Ui.dp(activity, 24);
        box.setPadding(side, 0, side, Ui.dp(activity, 16));
        status = new TextView(activity);
        status.setTextColor(colors.hint);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        status.setText(text);
        box.addView(status);
        bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        bar.setMax(1000);
        bar.setProgressTintList(ColorStateList.valueOf(colors.accent));
        bar.setIndeterminateTintList(ColorStateList.valueOf(colors.accent));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(activity, 12);
        box.addView(bar, lp);
        dialog = AppTheme.dialogBuilder(activity)
                .setTitle(title)
                .setView(box)
                .setNegativeButton(L.t("취소", "Cancel"), null)
                .setOnDismissListener(d -> {
                    if (!finished) cancel();
                })
                .show();
    }

    /** 받는 중인 것: 받은 양과 전체 크기(모르면 -1)를 읽고, 취소할 수 있다. */
    interface Transfer {
        long bytesRead();

        long total();

        void cancel();
    }

    /** 사용자가 창을 닫아 취소하면 할 일 (UI 스레드에서). */
    void onCancel(Runnable r) {
        onCancel = r;
    }

    /** 사용자가 취소했는지 (창을 닫았는지). 백그라운드 스레드에서도 읽는다. */
    boolean cancelled() {
        return cancelled;
    }

    /** 창이 떠 있던 화면이 아직 살아 있는지 (결과를 그 화면에 보여도 되는지). */
    boolean alive() {
        return !activity.isFinishing() && !activity.isDestroyed();
    }

    private void cancel() {
        cancelled = true;
        Transfer d = download;
        if (d != null) d.cancel();
        ui.removeCallbacksAndMessages(null);
        if (onCancel != null) onCancel.run();
    }

    /** 상태 글을 바꾼다 (아무 스레드에서나). */
    void status(String text) {
        ui.post(() -> {
            label = text;
            status.setText(text);
        });
    }

    /** 받는 양을 진행 막대와 상태 글(받은 MB / 전체 MB)로 보인다 (아무 스레드에서나). */
    void track(Transfer d) {
        download = d;
        if (cancelled) d.cancel();
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (finished || cancelled) return;
                long done = d.bytesRead(), total = d.total();
                String mb = total > 0
                        ? String.format(Locale.ROOT, "%.1f / %.1fMB", done / 1048576.0, total / 1048576.0)
                        : String.format(Locale.ROOT, "%.1fMB", done / 1048576.0);
                status.setText(label.isEmpty() ? mb : label + "\n" + mb);
                if (total > 0) {
                    bar.setIndeterminate(false);
                    bar.setProgress((int) Math.min(1000, done * 1000 / total));
                }
                ui.postDelayed(this, POLL_MS);
            }
        });
    }

    /** 끝났다: 창을 닫는다 (취소로 치지 않는다). UI 스레드에서 부른다. */
    void finish() {
        finished = true;
        ui.removeCallbacksAndMessages(null);
        if (dialog.isShowing() && alive()) dialog.dismiss();
    }
}
