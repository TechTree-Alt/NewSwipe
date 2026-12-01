package com.alternative_studios.newswipe.imagesearch;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.Ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 이미지 검색 결과 창: 자판 자리에 미리보기 격자를 보인다. 누르면 {@link Listener#onImagePicked}로 알린다 (받아서 붙여 넣는 것은 키보드가 한다).
 *
 * <p>가볍게 두려고: 격자는 화면에 보이는 칸만 만들어 다시 쓰고(GridView), 미리보기는 보이는 칸의 것만 칸 크기로 줄여 디코딩하며,
 * 디코딩한 것은 크기를 정한 캐시에만 둔다. 미리보기를 받는 스레드는 쉬면 남기지 않는다. 창을 닫으면 모두 놓는다 ({@link #clear}).
 */
public final class ImagePanel extends FrameLayout {

    public interface Listener {
        void onImagePicked(ImageSearch.Result result);

        /** 칸을 눌렀다 (소리·진동). */
        void onImagePress();
    }

    private static final int COLUMNS = 3;
    /** 미리보기 하나의 최대 크기. */
    private static final int MAX_THUMB_BYTES = 2 * 1024 * 1024;

    private final KeyboardTheme theme;
    private final Listener listener;
    private final GridView grid;
    private final ProgressBar progress;
    private final TextView note;
    private final Adapter adapter = new Adapter();
    private final Handler main = new Handler(Looper.getMainLooper());
    /** 미리보기 받기·디코딩. 나중에 맡긴 것(지금 보이는 칸)부터 한다. */
    private final ThreadPoolExecutor io = new ThreadPoolExecutor(0, 3, 10, TimeUnit.SECONDS,
            new LinkedBlockingDeque<Runnable>() {
                @Override
                public boolean offer(Runnable r) {
                    return offerFirst(r);
                }
            }, r -> new Thread(() -> {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                r.run();
            }, "NewSwipe-images"));
    private final LruCache<String, Bitmap> cache;

    private ImageSearch search;
    private List<ImageSearch.Result> results = Collections.emptyList();
    /** 검색할 때마다(와 비울 때) 올린다. 늦게 끝난 이전 일의 결과는 버린다. */
    private volatile int generation;
    /** 받는 중인 미리보기 주소 (같은 칸을 다시 그려도 두 번 받지 않게). 화면 스레드에서만. */
    private final java.util.HashSet<String> pending = new java.util.HashSet<>();
    /** 받는 중인 결과 (그 칸을 흐리게 보인다). */
    private ImageSearch.Result busy;

    public ImagePanel(Context context, KeyboardTheme theme, Listener listener) {
        super(context);
        this.theme = theme;
        this.listener = listener;
        int max = (int) Math.min(Runtime.getRuntime().maxMemory() / 16, 12L * 1024 * 1024);
        cache = new LruCache<String, Bitmap>(max) {
            @Override
            protected int sizeOf(String key, Bitmap b) {
                return b.getAllocationByteCount();
            }
        };
        int gap = Ui.dp(context, 4);
        grid = new GridView(context);
        grid.setNumColumns(COLUMNS);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(gap);
        grid.setVerticalSpacing(gap);
        grid.setPadding(gap * 2, gap, gap * 2, gap);
        grid.setClipToPadding(false);
        grid.setVerticalScrollBarEnabled(false);
        grid.setOverScrollMode(OVER_SCROLL_NEVER);
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> {
            if (busy != null || position >= results.size()) return;
            listener.onImagePress();
            listener.onImagePicked(results.get(position));
        });
        addView(grid, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new ProgressBar(context);
        progress.setIndeterminate(true);
        progress.setIndeterminateTintList(ColorStateList.valueOf(theme.accent));
        int p = Ui.dp(context, 36);
        addView(progress, new LayoutParams(p, p, Gravity.CENTER));

        note = new TextView(context);
        note.setTextColor(theme.hint);
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        note.setGravity(Gravity.CENTER);
        int np = Ui.dp(context, 24);
        note.setPadding(np, 0, np, 0);
        addView(note, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        show(null);
    }

    /** 검색을 시작한다. 지난 결과는 버린다. 다 쓴 search는 부르는 쪽이 닫는다 ({@link #clear} 뒤에). */
    public void search(ImageSearch s, String query) {
        clear();
        search = s;
        final int gen = generation;
        progress.setVisibility(VISIBLE);
        note.setVisibility(GONE);
        run(() -> {
            List<ImageSearch.Result> found;
            String error = null;
            try {
                found = s.search(query);
            } catch (IOException | RuntimeException e) {
                found = Collections.emptyList();
                error = e.getMessage() == null || e.getMessage().isEmpty() ? L.t("검색하지 못했습니다", "Search failed") : e.getMessage();
            }
            final List<ImageSearch.Result> list = found;
            final String err = error;
            main.post(() -> {
                if (gen != generation) return;
                results = new ArrayList<>(list);
                adapter.notifyDataSetChanged();
                grid.setSelection(0);
                show(err != null ? err : list.isEmpty() ? L.t("검색 결과가 없습니다", "No results") : null);
            });
        });
    }

    /** 결과와 미리보기를 모두 버린다 (진행 중인 일의 결과도). */
    public void clear() {
        generation++;
        search = null;
        busy = null;
        results = Collections.emptyList();
        adapter.notifyDataSetChanged();
        cache.evictAll();
        io.getQueue().clear();
        pending.clear();
        progress.setVisibility(GONE);
        note.setVisibility(GONE);
    }

    /** 키보드가 끝날 때: 스레드도 멈춘다. */
    public void release() {
        clear();
        io.shutdownNow();
    }

    /** 고른 이미지를 받는 동안 그 칸을 흐리게 하고 다른 칸을 막는다 (null이면 푼다). */
    public void setBusy(ImageSearch.Result r) {
        busy = r;
        adapter.notifyDataSetChanged();
    }

    /** 안내를 보인다 (null이면 격자만). */
    private void show(String message) {
        progress.setVisibility(GONE);
        note.setText(message);
        note.setVisibility(message == null ? GONE : VISIBLE);
    }

    private void run(Runnable r) {
        try {
            io.execute(r);
        } catch (RejectedExecutionException ignored) {
            // 키보드가 끝나는 중
        }
    }

    /** 칸 높이: 칸 너비의 3/4 (가로로 긴 사진이 많다). */
    private int cellHeight() {
        int w = grid.getColumnWidth();
        if (w <= 0) w = Math.max(1, (getWidth() - grid.getPaddingLeft() - grid.getPaddingRight()) / COLUMNS);
        return Math.max(1, w * 3 / 4);
    }

    private final class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            return results.size();
        }

        @Override
        public Object getItem(int position) {
            return results.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ImageView v = (ImageView) convertView;
            if (v == null) {
                v = new ImageView(getContext());
                v.setScaleType(ImageView.ScaleType.CENTER_CROP);
                v.setBackground(Ui.round(theme.key, Ui.dp(getContext(), 8)));
                v.setClipToOutline(true);
            }
            int h = cellHeight();
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp == null || lp.height != h) v.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
            ImageSearch.Result r = results.get(position);
            v.setAlpha(busy == null || busy == r ? (busy == r ? 0.4f : 1f) : 0.7f);
            v.setContentDescription(r.title);
            v.setTag(r.thumb);
            Bitmap b = cache.get(r.thumb);
            v.setImageBitmap(b);
            if (b == null) load(v, r.thumb, h);
            return v;
        }
    }

    /** 미리보기를 받아 칸 크기로 줄여 디코딩한다. 그사이 칸이 다른 결과에 쓰이면 넣지 않는다. */
    private void load(ImageView v, String url, int targetPx) {
        final ImageSearch s = search;
        final int gen = generation;
        if (s == null || !pending.add(url)) return;
        run(() -> {
            Bitmap b = null;
            if (gen == generation && url.equals(v.getTag())) {   // 아니면 이미 지나간 칸
                try {
                    byte[] data = s.fetch(url, MAX_THUMB_BYTES);
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(data, 0, data.length, o);
                    o.inSampleSize = Math.max(1, Math.min(o.outWidth, o.outHeight) / Math.max(1, targetPx));
                    o.inJustDecodeBounds = false;
                    b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                } catch (IOException | RuntimeException | OutOfMemoryError ignored) {
                    // 칸은 빈 채로 둔다
                }
            }
            final Bitmap bitmap = b;
            main.post(() -> {
                if (gen != generation) return;
                pending.remove(url);
                if (bitmap == null) return;
                cache.put(url, bitmap);
                if (url.equals(v.getTag())) v.setImageBitmap(bitmap);
            });
        });
    }
}
