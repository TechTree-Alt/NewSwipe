package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

import com.alternative_studios.newswipe.Prefs;
import com.alternative_studios.newswipe.suggest.GlideKeys;
import com.alternative_studios.newswipe.suggest.UsageHistory;
import com.alternative_studios.newswipe.suggest.UserDictionary;
import com.alternative_studios.newswipe.suggest.WordSuggester;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 자판 뷰에 터치 이벤트를 넣어 밀기와 그어 쓰기가 갈리는지 본다 (판정 자체는 GlideStartTest).
 * 손끝의 느낌까지는 알 수 없다: 이벤트를 넣은 대로 어떤 입력이 나가는지만 확인한다.
 */
@RunWith(RobolectricTestRunner.class)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class GlideTouchTest {
    private static WordSuggester suggester;
    private final List<String> out = new ArrayList<>();
    private boolean ready = true, korean;
    private KeyboardView view;
    private KeyboardLayout layout;
    private long now = 10_000;

    private final KeyboardView.Listener listener = new KeyboardView.Listener() {
        @Override public void onKeyPress(Key key) {}
        @Override public void onKeyTap(Key key) { out.add("tap " + key.label); }
        @Override public void onKeySwipe(Key key, String text) { out.add("swipe " + text); }
        @Override public void onPopupChar(Key key, String text) { out.add("popup " + text); }
        @Override public void onKeyRepeat(Key key) {}
        @Override public void onKeyFunction(Key key, String actionId) { out.add("fn " + actionId); }
        @Override public void onDeleteRepeat(boolean word) {}
        @Override public void onCursorMove(int direction) {}
        @Override public void onCursorMoveVertical(int direction) {}
        @Override public void onShiftChordEnd() {}
        @Override public boolean glideReady() { return ready; }
        @Override public void onGlideKeys(GlideKeys keys) { suggester.prepareGlide(keys, korean); }
        @Override public boolean glideStraightWord(GlideKeys keys, float x0, float y0, float x1, float y1) {
            return suggester.glideStraightWord(keys, x0, y0, x1, y1, korean);
        }
        @Override public void onGlide(GlideKeys keys, float[] xs, float[] ys, int n) { out.add("glide"); }
    };

    @Before
    public void setUp() {
        if (suggester == null) {
            Context context = RuntimeEnvironment.getApplication();
            suggester = new WordSuggester(context, UserDictionary.shared(context.getFilesDir()),
                    UsageHistory.shared(context.getFilesDir()));
        }
        use(false);
    }

    private void use(boolean ko) {
        Context context = RuntimeEnvironment.getApplication();
        Prefs prefs = new Prefs(context);
        prefs.raw().edit().putBoolean(Prefs.NUMBER_ROW, true).commit();
        korean = ko;
        layout = ko ? KeyboardLayout.korean(prefs) : KeyboardLayout.english(prefs);
        view = new KeyboardView(context);
        view.setListener(listener);
        view.setTheme(KeyboardTheme.of(context));
        view.setLayout(layout);
        view.setGlide(true, true, 200, true, true);
        int w = context.getResources().getDisplayMetrics().widthPixels, h = 800;
        view.setKeyboardHeight(h);
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, w, h);
    }

    private Key key(String label) {
        for (KeyboardLayout.Row r : layout.rows) for (Key k : r.keys) if (k.type == Key.CHAR && !k.hidden && label.equals(k.label)) return k;
        throw new AssertionError(label);
    }

    private void send(int action, long down, float... xy) {
        int n = xy.length / 2;
        MotionEvent.PointerProperties[] pp = new MotionEvent.PointerProperties[n];
        MotionEvent.PointerCoords[] pc = new MotionEvent.PointerCoords[n];
        for (int i = 0; i < n; i++) {
            pp[i] = new MotionEvent.PointerProperties();
            pp[i].id = i;
            pc[i] = new MotionEvent.PointerCoords();
            pc[i].x = xy[2 * i];
            pc[i].y = xy[2 * i + 1];
        }
        MotionEvent e = MotionEvent.obtain(down, now, action, n, pp, pc, 0, 0, 1, 1, 0, 0, 0, 0);
        view.onTouchEvent(e);
        e.recycle();
    }

    private static final int FLICK = 0, SETTLE = 1;

    /** 키들의 가운데를 차례로 지나 마지막에서 뗀다. FLICK: 고른 빠르기로 가다 바로, SETTLE: 줄이며 멈춰서. */
    private String slide(int style, int msPerLeg, String... labels) {
        float[] pts = new float[labels.length * 2];
        for (int i = 0; i < labels.length; i++) {
            pts[2 * i] = key(labels[i]).rect.centerX();
            pts[2 * i + 1] = key(labels[i]).rect.centerY();
        }
        return path(style, msPerLeg, pts);
    }

    private String path(int style, int ms, float... p) {
        out.clear();
        long down = now;
        send(MotionEvent.ACTION_DOWN, down, p[0], p[1]);
        for (int i = 0; i + 3 < p.length; i += 2) {
            for (int t = 8; t <= ms; t += 8) {
                double f = t / (double) ms;
                if (style == SETTLE) f = f * f * f * (10 - 15 * f + 6 * f * f);
                now += 8;
                send(MotionEvent.ACTION_MOVE, down, (float) (p[i] + (p[i + 2] - p[i]) * f), (float) (p[i + 1] + (p[i + 3] - p[i + 1]) * f));
            }
        }
        now += 8;
        send(MotionEvent.ACTION_UP, down, p[p.length - 2], p[p.length - 1]);
        now += 200;
        return String.join(",", out);
    }

    @Test
    public void directionWithoutSwipeGlidesAtOnce() {
        key("s").swipeDown = "S";
        assertEquals("glide", slide(FLICK, 80, "s", "a"));
        assertEquals("tap s", path(FLICK, 80, key("s").rect.centerX(), key("s").rect.centerY(),
                key("s").rect.centerX() - key("s").rect.width() * 0.6f, key("s").rect.centerY()));   // 옆 키로 조금 미끄러진 누르기
    }

    @Test
    public void swipeDirectionDependsOnLiftSpeed() {
        key("w").swipeRight = "W";
        assertEquals("swipe W", slide(FLICK, 80, "w", "e"));
        assertEquals("glide", slide(SETTLE, 200, "w", "e"));
        key("f").swipeRight = "F";
        assertEquals("swipe F", slide(SETTLE, 200, "f", "g"));   // fg로 된 말은 없다
    }

    @Test
    public void bentPathGlides() {
        Key w = key("w");
        w.swipeDown = w.swipeUp = w.swipeLeft = w.swipeRight = "W";
        assertEquals("glide", slide(FLICK, 100, "w", "a", "s"));
    }

    @Test
    public void slowDoubleConsonantSwipeStays() {
        use(true);
        for (String[] p : new String[][]{{"ㅂ", "ㅁ"}, {"ㅈ", "ㄴ"}, {"ㄷ", "ㅇ"}, {"ㄱ", "ㄹ"}, {"ㅅ", "ㅎ"}}) {
            String s = key(p[0]).swipeText(Key.SWIPE_DOWN);
            assertTrue(p[0], s != null);
            float x = key(p[0]).rect.centerX(), y = key(p[0]).rect.centerY();
            assertEquals("swipe " + s, path(SETTLE, 250, x, y, x, key(p[1]).rect.centerY()));
        }
    }

    @Test
    public void numbersAndPunctuationDoNotGlide() {
        assertEquals("tap 1", slide(FLICK, 80, "1", "2"));
        assertEquals("tap 1", slide(SETTLE, 200, "1", "2"));
        assertEquals("tap q", slide(FLICK, 80, "q", "1"));
    }

    @Test
    public void fieldsWithoutGlideKeepTaps() {
        ready = false;
        assertEquals("tap s", slide(FLICK, 80, "s", "a"));
        assertEquals("tap w", slide(FLICK, 100, "w", "a", "s", "d", "f"));
    }

    /** 밀어 두고 멈춘 채 다른 손가락이 다음 키를 누르면 밀기로 남는다. */
    @Test
    public void swipeHeldWhileNextKeyIsPressedStays() {
        key("w").swipeRight = "W";
        Key w = key("w"), e = key("e"), l = key("l");
        long down = now;
        float y = w.rect.centerY();
        send(MotionEvent.ACTION_DOWN, down, w.rect.centerX(), y);
        for (int i = 1; i <= 10; i++) {
            now += 10;
            send(MotionEvent.ACTION_MOVE, down, w.rect.centerX() + (e.rect.centerX() - w.rect.centerX()) * i / 10f, y);
        }
        now += 150;
        send(MotionEvent.ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, down, e.rect.centerX(), y, l.rect.centerX(), l.rect.centerY());
        assertEquals("swipe W", String.join(",", out));
    }

    /** 아무렇게나 움직여도 멈추지 않고, 한 번 누를 때마다 꼭 하나만 입력된다 (누른 글자가 사라지지 않는다). */
    @Test
    public void everyGestureProducesExactlyOneInput() {
        Random r = new Random(7);
        for (boolean ko : new boolean[]{false, true}) {
            use(ko);
            List<Key> letters = new ArrayList<>();
            for (KeyboardLayout.Row row : layout.rows) for (Key k : row.keys) if (k.type == Key.CHAR && !k.hidden) letters.add(k);
            for (int i = 0; i < 3000; i++) {
                Key a = letters.get(r.nextInt(letters.size()));
                int legs = 1 + r.nextInt(3);
                float[] p = new float[2 * legs + 2];
                p[0] = a.rect.centerX() + (r.nextFloat() - 0.5f) * a.rect.width() * 0.8f;
                p[1] = a.rect.centerY() + (r.nextFloat() - 0.5f) * a.rect.height() * 0.8f;
                for (int j = 2; j < p.length; j += 2) {
                    p[j] = Math.max(1, Math.min(view.getWidth() - 2, p[j - 2] + (float) r.nextGaussian() * a.rect.width() * 1.5f));
                    p[j + 1] = Math.max(1, Math.min(view.getHeight() - 2, p[j - 1] + (float) r.nextGaussian() * a.rect.height()));
                }
                String got = path(r.nextInt(2), 16 + r.nextInt(300), p);
                assertEquals(a.label + " " + java.util.Arrays.toString(p) + " → " + got, 1, out.size());
            }
        }
    }

    /** 두 손가락이 겹쳐도 (빠르게 번갈아 치기, 두 손가락 밀기) 글자가 사라지거나 두 번 들어가지 않는다. */
    @Test
    public void overlappingFingersEachProduceOneInput() {
        view.setKeyboardSwipes(KeyboardSwipes.load(null));
        Random r = new Random(11);
        String[] row = {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "a", "s", "d", "f", "g", "h", "j", "k", "l"};
        for (int i = 0; i < 3000; i++) {
            out.clear();
            Key a = key(row[r.nextInt(row.length)]), b = key(row[r.nextInt(row.length)]);
            float w = a.rect.width();
            float ax = a.rect.centerX(), ay = a.rect.centerY(), bx = b.rect.centerX(), by = b.rect.centerY();
            float adx = (float) r.nextGaussian() * w, ady = (float) r.nextGaussian() * w * 0.5f;
            float bdx = (float) r.nextGaussian() * w, bdy = (float) r.nextGaussian() * w * 0.5f;
            int before = r.nextInt(6);
            long down = now;
            send(MotionEvent.ACTION_DOWN, down, ax, ay);
            for (int s = 1; s <= 12; s++) {
                now += 8;
                float af = s / 12f, bf = Math.max(0, (s - before) / (12f - before));
                if (s < before) {
                    send(MotionEvent.ACTION_MOVE, down, ax + adx * af, ay + ady * af);
                } else if (s == Math.max(1, before)) {
                    send(MotionEvent.ACTION_POINTER_DOWN | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, down, ax + adx * af, ay + ady * af, bx, by);
                } else {
                    send(MotionEvent.ACTION_MOVE, down, ax + adx * af, ay + ady * af, bx + bdx * bf, by + bdy * bf);
                }
            }
            now += 8;
            send(MotionEvent.ACTION_POINTER_UP | 1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT, down, ax + adx, ay + ady, bx + bdx, by + bdy);
            now += 8;
            send(MotionEvent.ACTION_UP, down, ax + adx, ay + ady);
            now += 200;
            boolean twoFinger = out.size() == 1 && out.get(0).startsWith("fn ");
            assertTrue(a.label + b.label + " " + out, twoFinger || out.size() == 2);
        }
    }

    @Test
    public void releaseInvalidatesQueuedWorkAndAllowsReopening() throws Exception {
        GlideKeys keys = GlideKeys.grid(new String[][]{{"a", "s", "d", "f"}}, null);
        int gen = suggester.generation();
        suggester.prepareGlide(keys, false, gen);
        assertTrue(suggester.isLoaded(false));
        java.lang.reflect.Field saved = WordSuggester.class.getDeclaredField("glideUserEn");
        saved.setAccessible(true);
        org.junit.Assert.assertNotNull(saved.get(suggester));
        suggester.release();
        suggester.prepareGlide(keys, false, gen);
        org.junit.Assert.assertNull(saved.get(suggester));
        org.junit.Assert.assertFalse(suggester.isLoaded(false));
        suggester.prepareGlide(keys, false);
        assertTrue(suggester.isLoaded(false));
    }

    @Test
    public void inactiveLanguageCanBeReopenedWithoutDroppingActiveDictionary() {
        int generation = suggester.generation();
        suggester.warmUp(true, generation);
        suggester.warmUp(false, generation);
        assertTrue(suggester.isLoaded(true) && suggester.isLoaded(false));
        suggester.releaseInactive(false);
        assertTrue(!suggester.isLoaded(true) && suggester.isLoaded(false));
        suggester.warmUp(true, suggester.generation());
        suggester.releaseInactive(true);
        assertTrue(suggester.isLoaded(true) && !suggester.isLoaded(false));
        suggester.warmUp(false, suggester.generation());
    }
}
