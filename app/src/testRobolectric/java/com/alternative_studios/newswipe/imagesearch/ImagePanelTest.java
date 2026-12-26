package com.alternative_studios.newswipe.imagesearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Looper;
import android.widget.GridView;
import android.widget.ImageView;

import com.alternative_studios.newswipe.keyboard.KeyboardTheme;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.GraphicsMode;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner.class)
public class ImagePanelTest {
    private static boolean loaded(ImageView view) {
        return view.getDrawable() instanceof BitmapDrawable
                && ((BitmapDrawable) view.getDrawable()).getBitmap() != null;
    }

    private static void await(BooleanSupplier ready) throws InterruptedException {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!ready.getAsBoolean() && System.nanoTime() < end) {
            Thread.sleep(10);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
        assertTrue(ready.getAsBoolean());
    }

    @Test
    public void largePreviewDecodesFromFileAndDeletesItEvenOnFailure() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        ImagePanel panel = new ImagePanel(context, KeyboardTheme.of(context), null);
        GridView grid = (GridView) panel.getChildAt(0);
        grid.setColumnWidth(160);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Bitmap source = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888);
        assertTrue(source.compress(Bitmap.CompressFormat.PNG, 100, out));
        source.recycle();
        var files = new java.util.concurrent.ConcurrentHashMap<String, File>();
        try {
            panel.search(new ImageSearch() {
                @Override public List<Result> search(String query) {
                    return Arrays.asList(new Result("large", "original", "", 160, 120),
                            new Result("failed", "original", "", 160, 120));
                }

                @Override public void download(String url, File dest, long limit, Progress progress) throws IOException {
                    Files.write(dest.toPath(), Arrays.copyOf(out.toByteArray(), 128 * 1024));
                    files.put(url, dest);
                    if (url.equals("failed")) throw new IOException("interrupted download");
                }
            }, "test");
            await(() -> grid.getAdapter().getCount() == 2);
            ImageView cell = (ImageView) grid.getAdapter().getView(0, null, grid);
            grid.getAdapter().getView(1, null, grid);
            await(() -> loaded(cell) && files.size() == 2 && files.values().stream().noneMatch(File::exists));
            Bitmap b = ((BitmapDrawable) cell.getDrawable()).getBitmap();
            assertEquals(b.getAllocationByteCount(), panel.cacheBytes());
        } finally {
            panel.release();
        }
    }

    @Test
    public void duplicateCellsSharePreviewAndTrimDoesNotRecycleDisplayedPixels() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        ImagePanel panel = new ImagePanel(context, KeyboardTheme.of(context), null);
        GridView grid = (GridView) panel.getChildAt(0);
        grid.setColumnWidth(160);
        AtomicInteger downloads = new AtomicInteger();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Bitmap source = Bitmap.createBitmap(2400, 120, Bitmap.Config.ARGB_8888);
        assertTrue(source.compress(Bitmap.CompressFormat.PNG, 100, out));
        source.recycle();
        try {
            panel.search(new ImageSearch() {
                @Override public List<Result> search(String query) {
                    Result r = new Result("preview", "original", "test", 2400, 120);
                    return Arrays.asList(r, r, new Result("other", "original", "other", 2400, 120));
                }

                @Override public void download(String url, File dest, long limit, Progress progress) throws IOException {
                    assertFalse("original".equals(url));
                    downloads.incrementAndGet();
                    Files.write(dest.toPath(), out.toByteArray());
                }
            }, "test");
            await(() -> grid.getAdapter().getCount() == 3);
            ImageView a = (ImageView) grid.getAdapter().getView(0, null, grid);
            ImageView b = (ImageView) grid.getAdapter().getView(1, null, grid);
            panel.trimMemory();
            await(() -> loaded(a) && loaded(b));
            Bitmap bitmap = ((BitmapDrawable) a.getDrawable()).getBitmap();
            assertSame(bitmap, ((BitmapDrawable) b.getDrawable()).getBitmap());
            assertTrue(bitmap.getWidth() <= 160);
            assertEquals(1, downloads.get());
            ImageView c = (ImageView) grid.getAdapter().getView(0, null, grid);
            ImageView d = (ImageView) grid.getAdapter().getView(2, null, grid);
            await(() -> loaded(c) && loaded(d));
            assertEquals(3, downloads.get());
            assertTrue(panel.cacheBytes() > 0);
            panel.trimMemory();
            assertEquals(0, panel.cacheBytes());
            assertSame(c, grid.getAdapter().getView(0, c, grid));
            assertTrue(loaded(c));
            assertFalse(((BitmapDrawable) c.getDrawable()).getBitmap().isRecycled());
        } finally {
            panel.release();
        }
    }
}
