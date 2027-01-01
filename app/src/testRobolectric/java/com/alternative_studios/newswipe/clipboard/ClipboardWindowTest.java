package com.alternative_studios.newswipe.clipboard;

import static org.junit.Assert.*;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.Ui;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class ClipboardWindowTest implements ClipboardPanel.Listener {
    private final List<String> reads = new ArrayList<>();
    private final List<Consumer<Bitmap>> pending = new ArrayList<>();
    private boolean defer;

    @Override public void onClipThumbnail(ClipboardHistory.Item item, Consumer<Bitmap> done) {
        reads.add(item.text);
        if (defer) pending.add(done);
        else done.accept(bitmap());
    }

    private Bitmap bitmap() {
        return Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888);
    }

    @Override public void onClipPaste(String text) {}
    @Override public void onClipPasteFormatted(String text, String html) {}
    @Override public void onClipPasteImage(ClipboardHistory.Item item) {}
    @Override public void onClipBack() {}
    @Override public void onClipChipPress() {}
    @Override public void onClipPin(ClipboardHistory.Item item, boolean pinned) {}
    @Override public void onClipDelete(ClipboardHistory.Item item) {}
    @Override public void onClipClear() {}
    @Override public void onClipMovePinned(ClipboardHistory.Item item, ClipboardHistory.Item after, int to) {}

    private ClipboardPanel attach(Activity activity) {
        ClipboardPanel panel = new ClipboardPanel(activity, KeyboardTheme.of(activity), Ui.dp(activity, 44), this);
        FrameLayout root = new FrameLayout(activity);
        root.addView(panel, new FrameLayout.LayoutParams(-1, Ui.dp(activity, 320)));
        activity.setContentView(root);
        return panel;
    }

    private static List<ClipboardHistory.Item> images() {
        List<ClipboardHistory.Item> result = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            result.add(ClipboardHistory.Item.image(String.format(Locale.ROOT, "%032x", i), "image/png", i));
        }
        return result;
    }

    private static void settle() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400));
    }

    @Test public void scrollLoadsNearbyImagesAndReusesUnchangedRows() {
        try (var activity = Robolectric.buildActivity(Activity.class).setup()) {
            ClipboardPanel panel = attach(activity.get());
            List<ClipboardHistory.Item> items = images();
            panel.show(items, true, null);
            settle();
            int first = reads.size();
            System.out.println("Initial thumbnail reads out of 30 = " + first);
            assertTrue(first > 0 && first < items.size());
            assertTrue(reads.contains(items.get(0).text));
            assertFalse(reads.contains(items.get(29).text));
            ScrollView viewport = (ScrollView) panel.getChildAt(panel.getChildCount() - 2);
            View row = ((android.view.ViewGroup) viewport.getChildAt(0)).getChildAt(0);
            panel.show(new ArrayList<>(items), true, null);
            settle();
            assertSame(row, ((android.view.ViewGroup) viewport.getChildAt(0)).getChildAt(0));
            assertEquals(first, reads.size());
            viewport.scrollTo(0, viewport.getChildAt(0).getHeight());
            settle();
            assertTrue(reads.contains(items.get(29).text));
            assertTrue(panel.thumbnailBytes() < reads.size() * bitmap().getAllocationByteCount());
            viewport.scrollTo(0, 0);
            settle();
            assertEquals(2, java.util.Collections.frequency(reads, items.get(0).text));
        }
    }

    @Test public void splitPinnedTabLoadsWhenSelected() throws Exception {
        try (var activity = Robolectric.buildActivity(Activity.class).setup()) {
            ClipboardPanel panel = attach(activity.get());
            List<ClipboardHistory.Item> items = images();
            String pinned = items.get(0).text;
            items.set(0, new ClipboardHistory.Item(pinned, "image/png", null, 0, true));
            panel.setSplitPinned(true);
            panel.show(items, true, null);
            settle();
            assertFalse(reads.contains(pinned));
            java.lang.reflect.Field tab = ClipboardPanel.class.getDeclaredField("tabPinned");
            tab.setAccessible(true);
            ((View) tab.get(panel)).performClick();
            settle();
            assertTrue(reads.contains(pinned));
            panel.setSplitPinned(false);
            panel.show(items, true, null);
            settle();
            assertEquals(1, java.util.Collections.frequency(reads, pinned));
        }
    }

    @Test public void lateResultsDoNotRestoreDeletedItems() {
        try (var activity = Robolectric.buildActivity(Activity.class).setup()) {
            ClipboardPanel panel = attach(activity.get());
            List<ClipboardHistory.Item> items = images();
            defer = true;
            panel.show(items, true, null);
            settle();
            panel.show(items, true, null);
            settle();
            assertEquals(2, pending.size());
            panel.show(java.util.Collections.emptyList(), true, null);
            for (Consumer<Bitmap> callback : pending) callback.accept(bitmap());
            settle();
            assertEquals(0, panel.thumbnailBytes());
        }
    }
}
