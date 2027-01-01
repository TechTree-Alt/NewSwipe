package com.alternative_studios.newswipe.imagesearch;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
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

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 이미지 검색 결과 창: 자판 자리에 미리보기 격자를 보인다. 누르면 {@link Listener#onImagePicked}로 알린다 (받아서 붙여 넣는 것은 키보드가 한다).
 *
 * <p>가볍게 두려고: 격자는 화면에 보이는 칸만 만들어 다시 쓰고(GridView), 미리보기는 칸을 덮을 크기로 바로 디코딩하며
 * (불투명한 사진은 픽셀당 2바이트), 디코딩한 것은 크기를 정한 캐시(두세 화면 분)에만 둔다. 받은 미리보기 파일(압축된 JPEG 등, 하나에
 * 64 KiB 이하)은 창이 열려 있는 동안 메모리에만 최대 1MiB까지 남긴다. 두 캐시에서 모두 밀려난 것은 다시 받는다. 미리보기를 받는 스레드는 쉬면 남기지 않는다. 키보드는 결과 창을 닫을 때 이 창을 통째로 버린다 ({@link #release}).
 */
public final class ImagePanel extends FrameLayout {

    public interface Listener {
        void onImagePicked(ImageSearch.Result result);

        /** 칸을 눌렀다 (소리·진동). */
        void onImagePress();

        /** 칸을 길게 눌렀다: 원본을 기기에 저장한다. */
        void onImageLongPress(ImageSearch.Result result);

        /** 받는 중 안내의 '취소'를 눌렀다. */
        void onPickCancel();
    }

    private static final int COLUMNS = 3;
    /** 미리보기 하나의 최대 크기. */
    private static final int MAX_THUMB_BYTES = 2 * 1024 * 1024;
    // Keep scroll-back for small previews. Larger downloads decode from the existing file.
    private static final int MAX_RAW_ENTRY = 64 * 1024;
    private static final int MAX_RAW_BYTES = 1 * 1024 * 1024;

    private final KeyboardTheme theme;
    private final Listener listener;
    private final GridView grid;
    private final ProgressBar progress;
    private final TextView note;
    private final Adapter adapter = new Adapter();
    private final Handler main = new Handler(Looper.getMainLooper());
    /**
     * 미리보기 받기·디코딩 (둘까지 함께). 맡긴 차례대로 한다: 격자는 칸을 왼쪽 위부터 오른쪽 아래로 그리므로 그 순서로 보인다.
     * 스크롤해 지나간 칸의 일은 차례가 와도 받지 않고 바로 끝난다 ({@link #load}). 쉬는 스레드는 3초 뒤 끝난다.
     */
    private final ThreadPoolExecutor io = new ThreadPoolExecutor(2, 2, 3, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(), r -> new Thread(() -> {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                r.run();
            }, "NewSwipe-images"));
    // Downloads can overlap, but do not start another decode until the main
    // thread has consumed or discarded the previous bitmap.
    private final java.util.concurrent.Semaphore decodeSlot = new java.util.concurrent.Semaphore(1);
    private final LruCache<String, Bitmap> cache;
    private final android.widget.LinearLayout pick;
    private final TextView pickText;
    private final ProgressBar pickBar;

    private ImageSearch search;
    private List<ImageSearch.Result> results = Collections.emptyList();
    /** 검색할 때마다(와 비울 때) 올린다. 늦게 끝난 이전 일의 결과는 버린다. */
    private volatile int generation;
    // Memory only. Queued downloads must not pin evicted data after a trim.
    private final LruCache<String, byte[]> raw = new LruCache<String, byte[]>(MAX_RAW_BYTES) {
        @Override protected int sizeOf(String key, byte[] data) { return data.length; }
    };
    private final java.util.Map<String, List<ImageView>> pending = new java.util.HashMap<>();
    private int cacheEpoch;
    /** 받는 중인 결과 (그 칸을 흐리게 보인다). */
    private ImageSearch.Result busy;

    public ImagePanel(Context context, KeyboardTheme theme, Listener listener) {
        super(context);
        io.allowCoreThreadTimeOut(true);   // 쉬면 스레드를 남기지 않는다
        this.theme = theme;
        this.listener = listener;
        // Visible cells hold their own drawables. Bound additional scroll-back memory.
        int max = (int) Math.min(Runtime.getRuntime().maxMemory() / 64, 2L * 1024 * 1024);
        // Detached GridView cells may still own drawables. Do not recycle on eviction.
        cache = new LruCache<String, Bitmap>(max) {
            @Override
            protected int sizeOf(String key, Bitmap b) {
                return b.getAllocationByteCount();
            }
        };
        int gap = Ui.dp(context, 4);
        grid = new GridView(context);
        grid.setNumColumns(COLUMNS);
        grid.setRecyclerListener(view -> {
            if (view instanceof ImageView) detachThumbnail((ImageView) view);
        });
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
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            if (busy != null || position >= results.size()) return true;
            listener.onImagePress();
            listener.onImageLongPress(results.get(position));
            return true;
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

        // 고른 이미지를 받는 동안 아래에 뜨는 안내: [글자 · 진행률][취소], 그 아래 진행 막대.
        pick = new android.widget.LinearLayout(context);
        pick.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pp = Ui.dp(context, 12);
        pick.setPadding(pp + Ui.dp(context, 4), Ui.dp(context, 6), Ui.dp(context, 4), pp - Ui.dp(context, 2));
        pick.setBackground(Ui.round(theme.popup, Ui.dp(context, 16)));
        pick.setElevation(Ui.dp(context, 6));
        pick.setClickable(true);   // 아래 격자로 누름이 새지 않게
        android.widget.LinearLayout line = new android.widget.LinearLayout(context);
        line.setGravity(Gravity.CENTER_VERTICAL);
        pickText = new TextView(context);
        pickText.setTextColor(theme.text);
        pickText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        line.addView(pickText, new android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView cancel = new TextView(context);
        cancel.setText(L.t("취소", "Cancel"));
        cancel.setTextColor(theme.accent);
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cancel.setGravity(Gravity.CENTER);
        int cp = Ui.dp(context, 10);
        cancel.setPadding(cp, cp, cp, cp);
        cancel.setBackground(Ui.keyPress(theme.keyPressed, null, Ui.dp(context, 12)));
        cancel.setOnClickListener(v -> listener.onPickCancel());
        line.addView(cancel);
        pick.addView(line);
        pickBar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        pickBar.setMax(100);
        pickBar.setProgressTintList(ColorStateList.valueOf(theme.accent));
        pickBar.setIndeterminateTintList(ColorStateList.valueOf(theme.accent));
        pickBar.setProgressBackgroundTintList(ColorStateList.valueOf(theme.hint));
        android.widget.LinearLayout.LayoutParams barLp = new android.widget.LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 4));
        barLp.rightMargin = Ui.dp(context, 8);
        pick.addView(pickBar, barLp);
        LayoutParams pickLp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        int m = Ui.dp(context, 12);
        pickLp.setMargins(m, m, m, m);
        pick.setVisibility(GONE);
        addView(pick, pickLp);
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
        pick.setVisibility(GONE);
        results = Collections.emptyList();
        // 칸에서 그림을 먼저 떼어야 캐시를 비울 때 모두 바로 놓을 수 있다 (그리는 중인 비트맵은 놓을 수 없다).
        for (int i = 0; i < grid.getChildCount(); i++) {
            if (grid.getChildAt(i) instanceof ImageView) detachThumbnail((ImageView) grid.getChildAt(i));
        }
        adapter.notifyDataSetChanged();
        cache.evictAll();
        io.getQueue().clear();
        pending.clear();
        raw.evictAll();
        progress.setVisibility(GONE);
        note.setVisibility(GONE);
    }

    /** 결과 창을 버릴 때 (화면에서 뗀 뒤에 부른다): 미리보기를 모두 놓고 스레드도 멈춘다. */
    public void release() {
        clear();
        io.shutdownNow();
    }

    /** Only cache entries, excluding visible evictions and in-flight downloads. */
    public int cacheBytes() {
        return raw.size() + cache.size();
    }

    /** 메모리가 모자랄 때 두 캐시를 비우되 화면에 보이는 그림은 유지한다. */
    public void trimMemory() {
        cacheEpoch++;
        cache.evictAll();
        raw.evictAll();
    }

    /** 고른 이미지를 받는 동안 그 칸을 흐리게 하고 다른 칸을 막으며 아래에 받는 중 안내를 띄운다 (null이면 푼다). */
    public void setBusy(ImageSearch.Result r) {
        setBusy(r, false);
    }

    /** {@link #setBusy(ImageSearch.Result)}. saving이면 붙여 넣지 않고 기기에 저장하는 중이다 (마지막 안내가 '저장하는 중'). */
    public void setBusy(ImageSearch.Result r, boolean saving) {
        this.saving = saving;
        busy = r;
        adapter.notifyDataSetChanged();
        if (r != null) setPickProgress(-1);
        pick.setVisibility(r != null ? VISIBLE : GONE);
    }

    /** 저장하는 중인지 (아니면 붙여 넣는 중). */
    private boolean saving;

    /** 받는 중 안내의 진행률 (0~100, 모르면 -1). 100이면 '붙여 넣는 중'(저장이면 '저장하는 중'). */
    public void setPickProgress(int percent) {
        if (percent >= 100) {
            pickText.setText(saving ? L.t("저장하는 중…", "Saving…") : L.t("붙여 넣는 중…", "Pasting…"));
            pickBar.setIndeterminate(true);
        } else if (percent < 0) {
            pickText.setText(L.t("이미지를 받는 중…", "Downloading image…"));
            pickBar.setIndeterminate(true);
        } else {
            pickText.setText(L.t("이미지를 받는 중… ", "Downloading image… ") + percent + "%");
            pickBar.setIndeterminate(false);
            pickBar.setProgress(percent);
        }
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

    private void detachThumbnail(ImageView cell) {
        List<ImageView> targets = pending.get(cell.getTag());
        if (targets != null) targets.remove(cell);
        cell.setTag(null);
        cell.setImageDrawable(null);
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
            Cell v = (Cell) convertView;
            if (v == null) {
                v = new Cell(getContext());
                v.setScaleType(ImageView.ScaleType.CENTER_CROP);
                v.setBackground(Ui.round(theme.key, Ui.dp(getContext(), 8)));
                v.setClipToOutline(true);
            }
            int h = cellHeight();
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp == null || lp.height != h) v.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
            ImageSearch.Result r = results.get(position);
            v.setGif(r.isGif());
            v.setAlpha(busy == null || busy == r ? (busy == r ? 0.4f : 1f) : 0.7f);
            v.setContentDescription(r.title);
            if (r.thumb.equals(v.getTag())) {
                // Updating progress or selection must not fetch visible evictions again.
                if (v.getDrawable() instanceof android.graphics.drawable.BitmapDrawable
                        && ((android.graphics.drawable.BitmapDrawable) v.getDrawable()).getBitmap() != null) return v;
            } else {
                detachThumbnail(v);
            }
            v.setTag(r.thumb);
            Bitmap b = cache.get(r.thumb);
            v.setImageBitmap(b);
            if (b == null) {
                int[] target = ImageFiles.previewTarget(h);
                load(v, r.thumb, target[0], target[1]);
            }
            return v;
        }
    }

    /**
     * 압축 캐시에 없는 미리보기는 임시 파일로 받아 디코딩한 뒤 파일을 지운다.
     * 그사이 칸이 다른 결과에 쓰이면 넣지 않는다.
     */
    private void load(ImageView v, String url, int targetW, int targetH) {
        final ImageSearch s = search;
        final int gen = generation;
        if (s == null) return;
        List<ImageView> waiting = pending.get(url);
        if (waiting != null) {
            if (!waiting.contains(v)) waiting.add(v);
            return;
        }
        List<ImageView> targets = new java.util.concurrent.CopyOnWriteArrayList<>();
        targets.add(v);
        pending.put(url, targets);
        final int epoch = cacheEpoch;
        run(() -> {
            Bitmap b = null;
            byte[] fetched = null;
            File tmp = null;
            boolean acquired = false;
            boolean skipped = targets.isEmpty();
            if (gen == generation && !skipped) {
                try {
                    byte[] data = raw.get(url);
                    if (data == null) {
                        tmp = ImageFiles.tempFile(getContext());
                        s.download(url, tmp, MAX_THUMB_BYTES, null);
                    }
                    decodeSlot.acquire();
                    acquired = true;
                    if (gen != generation) {
                        decodeSlot.release();
                        return;
                    }
                    if (targets.isEmpty()) skipped = true;
                    else {
                        if (data == null) {
                            long length = tmp.length();
                            if (length <= 0 || length > MAX_THUMB_BYTES) throw new IOException("invalid preview size");
                            if (length <= MAX_RAW_ENTRY) {
                                data = fetched = new byte[(int) length];
                                try (DataInputStream in = new DataInputStream(new FileInputStream(tmp))) {
                                    in.readFully(data);
                                }
                            }
                        }
                        android.graphics.ImageDecoder.Source source = data == null
                                ? android.graphics.ImageDecoder.createSource(tmp)
                                : android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data));
                        b = android.graphics.ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
                            int[] size = ImageFiles.cover(info.getSize().getWidth(), info.getSize().getHeight(), targetW, targetH);
                            decoder.setTargetSize(size[0], size[1]);
                            int[] crop = ImageFiles.previewCrop(size[0], size[1], targetW, targetH);
                            decoder.setCrop(new android.graphics.Rect(crop[0], crop[1], crop[2], crop[3]));
                            decoder.setMemorySizePolicy(android.graphics.ImageDecoder.MEMORY_POLICY_LOW_RAM);   // 불투명하면 픽셀당 2바이트
                            decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
                        });
                    }
                } catch (InterruptedException cancelled) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (IOException | RuntimeException | OutOfMemoryError ignored) {
                    // 칸은 빈 채로 둔다
                } finally {
                    //noinspection ResultOfMethodCallIgnored
                    if (tmp != null) tmp.delete();
                }
            }
            final boolean releaseSlot = acquired;
            final boolean retryIfVisible = skipped;
            final Bitmap bitmap = b;
            final byte[] got = bitmap != null ? fetched : null;
            boolean posted = main.post(() -> {
                try {
                    deliver(gen, epoch, url, targets, targetW, targetH, retryIfVisible, bitmap, got);
                } finally {
                    if (releaseSlot) decodeSlot.release();
                }
            });
            if (!posted && releaseSlot) decodeSlot.release();
        });
    }

    private void deliver(int gen, int epoch, String url, List<ImageView> targets, int targetW, int targetH,
                         boolean skipped, Bitmap bitmap, byte[] got) {
        if (gen != generation) {   // 그사이 비웠거나 버렸다: 쓰지 않을 미리보기는 바로 놓는다
            if (bitmap != null) bitmap.recycle();
            return;
        }
        pending.remove(url);
        if (skipped) {
            for (ImageView target : targets) load(target, url, targetW, targetH);
            return;
        }
        if (bitmap == null) return;
        if (targets.isEmpty()) {
            bitmap.recycle();
            return;
        }
        if (epoch == cacheEpoch) {
            if (got != null) raw.put(url, got);
            if (bitmap.getAllocationByteCount() <= cache.maxSize()) cache.put(url, bitmap);
        }
        for (ImageView cell : targets) {
            if (url.equals(cell.getTag())) cell.setImageBitmap(bitmap);
        }
    }

    /** 결과 칸: 미리보기, 원본이 GIF면 오른쪽 아래에 'GIF' 라벨 (뷰를 더 만들지 않고 칸이 직접 그린다). */
    private static final class Cell extends ImageView {
        private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint text = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF box = new android.graphics.RectF();
        private final float margin, padH, padV, radius;
        private boolean gif;

        Cell(Context c) {
            super(c);
            fill.setColor(0x99000000);
            text.setColor(0xFFFFFFFF);
            text.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10, c.getResources().getDisplayMetrics()));
            text.setTypeface(Ui.bold(c));
            text.setLetterSpacing(0.05f);
            margin = Ui.dp(c, 5);
            padH = Ui.dp(c, 5);
            padV = Ui.dp(c, 2);
            radius = com.alternative_studios.newswipe.ui.Metro.on ? 0 : Ui.dp(c, 4);
        }

        void setGif(boolean on) {
            if (gif == on) return;
            gif = on;
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            if (!gif) return;
            android.graphics.Paint.FontMetrics fm = text.getFontMetrics();
            float tw = text.measureText("GIF"), th = fm.descent - fm.ascent;
            float right = getWidth() - margin, bottom = getHeight() - margin;
            box.set(right - tw - 2 * padH, bottom - th - 2 * padV, right, bottom);
            canvas.drawRoundRect(box, radius, radius, fill);
            canvas.drawText("GIF", box.left + padH, box.top + padV - fm.ascent, text);
        }
    }
}
