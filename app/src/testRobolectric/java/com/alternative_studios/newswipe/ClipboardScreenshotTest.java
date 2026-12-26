package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.alternative_studios.newswipe.clipboard.ClipboardHistory;
import com.alternative_studios.newswipe.clipboard.ClipboardPanel;
import com.alternative_studios.newswipe.keyboard.KeyboardTheme;
import com.alternative_studios.newswipe.ui.Ui;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.function.Consumer;

/**
 * 클립보드 화면(ClipboardPanel)에서 고정 항목을 길게 눌러 끌어 순서를 바꾸는 과정을 PNG로 남긴다.
 * ./gradlew testOnlineDebugUnitTest -Probolectric --tests '*ClipboardScreenshotTest'
 * → app/build/screenshots/clipboard_1_before.png, clipboard_2_dragging.png, clipboard_3_after.png
 * 터치는 패널에 MotionEvent를 직접 보내 흉내 낸다 (실제 기기의 손가락 움직임과 같지는 않다).
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class ClipboardScreenshotTest {
    private ClipboardHistory.Item moved;
    private ClipboardHistory.Item movedAfter;
    private int movedTo = -1;

    @Test
    public void dragPinnedItem() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Context c = activity;
        ClipboardPanel panel = new ClipboardPanel(c, KeyboardTheme.of(c), Ui.dp(c, 44), new ClipboardPanel.Listener() {
            @Override public void onClipPaste(String text) {}
            @Override public void onClipPasteFormatted(String text, String html) {}
            @Override public void onClipPasteImage(ClipboardHistory.Item item) {}
            @Override public void onClipThumbnail(ClipboardHistory.Item item, Consumer<Bitmap> done) {}
            @Override public void onClipBack() {}
            @Override public void onClipChipPress() {}
            @Override public void onClipPin(ClipboardHistory.Item item, boolean pinned) {}
            @Override public void onClipDelete(ClipboardHistory.Item item) {}
            @Override public void onClipClear() {}
            @Override public void onClipMovePinned(ClipboardHistory.Item item, ClipboardHistory.Item after, int to) {
                moved = item;
                movedAfter = after;
                movedTo = to;
            }
        });
        int pad = Ui.dp(c, 6);
        panel.setInsets(pad, pad, pad, pad, pad, pad);
        FrameLayout root = new FrameLayout(c);
        root.addView(panel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 400)));
        activity.setContentView(root);

        File file = File.createTempFile("clip", ".txt");
        file.delete();
        file.deleteOnExit();
        ClipboardHistory history = new ClipboardHistory(file);
        String[] texts = {"최근 복사한 글", "회의 링크 https://example.com/meet", "주소: 서울시 중구 세종대로 110",
                "계좌 123-456-789012", "이메일 서명\n감사합니다.", "자주 쓰는 인사말: 안녕하세요!"};
        for (int i = 0; i < texts.length; i++) history.add(texts[i], i + 1);
        // 서명 → 계좌 → 주소 → 링크 순으로 고정하면 고정 순서는 링크, 주소, 계좌, 서명
        for (String t : new String[]{texts[4], texts[3], texts[2], texts[1]}) {
            for (ClipboardHistory.Item it : history.items(10)) if (it.text.equals(t)) history.setPinned(it, true);
        }
        List<ClipboardHistory.Item> items = history.items(10);
        panel.show(items, true, null);
        layout(activity);
        shoot(panel, "clipboard_1_before");

        // 첫째 고정 항목(링크)을 길게 눌러 넷째 칸(서명 자리)으로 끈다.
        View first = findByTag(panel, items.get(0).key());
        View fourth = findByTag(panel, items.get(3).key());
        assertNotNull(first);
        assertNotNull(fourth);
        float[] from = center(panel, first), to = center(panel, fourth);
        long t0 = SystemClock.uptimeMillis();
        send(panel, t0, MotionEvent.ACTION_DOWN, from[0], from[1]);
        assertTrue("long press did not start a drag", first.performLongClick());
        for (int i = 1; i <= 10; i++) {
            float f = i / 10f;
            send(panel, t0 + 600 + i * 16, MotionEvent.ACTION_MOVE,
                    from[0] + (to[0] - from[0]) * f, from[1] + (to[1] - from[1]) * f);
            ShadowLooper.idleMainLooper(16, java.util.concurrent.TimeUnit.MILLISECONDS);
        }
        ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS);   // 비켜 주는 움직임이 끝날 때까지
        shoot(panel, "clipboard_2_dragging");

        send(panel, t0 + 1200, MotionEvent.ACTION_UP, to[0], to[1]);
        ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS);
        layout(activity);
        shoot(panel, "clipboard_3_after");

        assertEquals(items.get(0).text, moved.text);
        assertEquals(3, movedTo);
        assertEquals(texts[4], movedAfter.text);   // 서명 뒤로
        history.movePinned(moved, movedAfter, movedTo);
        List<ClipboardHistory.Item> after = history.items(10);
        assertEquals(texts[2], after.get(0).text);
        assertEquals(texts[1], after.get(3).text);
    }

    private static void layout(Activity activity) {
        View decor = activity.getWindow().getDecorView();
        Context c = activity;
        int w = c.getResources().getDisplayMetrics().widthPixels, h = c.getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < 2; i++) {
            decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, w, h);
            ShadowLooper.idleMainLooper();
        }
    }

    private static void send(View panel, long time, int action, float x, float y) {
        MotionEvent e = MotionEvent.obtain(time, time, action, x, y, 0);
        panel.dispatchTouchEvent(e);
        e.recycle();
    }

    private static float[] center(View panel, View v) {
        int[] a = new int[2], b = new int[2];
        panel.getLocationInWindow(a);
        v.getLocationInWindow(b);
        return new float[]{b[0] - a[0] + v.getWidth() / 2f, b[1] - a[1] + v.getHeight() / 2f};
    }

    private static View findByTag(View v, Object tag) {
        if (tag.equals(v.getTag())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = findByTag(g.getChildAt(i), tag);
                if (f != null) return f;
            }
        }
        return null;
    }

    private static void shoot(View view, String name) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File out = new File(dir, name + ".png");
        try (FileOutputStream os = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
        System.out.println("screenshot: " + out.getAbsolutePath());
    }
}
