package com.alternative_studios.newswipe;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;

/** 홈페이지용 임시 스크린샷: 모드별 자판과 설정 첫 화면. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class HomepageShotsTest {

    @Test public void basicLight() throws Exception { run(null, Prefs.THEME_LIGHT, "hp_basic_light"); }
    @Test public void basicDark() throws Exception { run(null, Prefs.THEME_DARK, "hp_basic_dark"); }
    @Test public void neuLight() throws Exception { run(Prefs.NEUMORPHISM, Prefs.THEME_LIGHT, "hp_neu_light"); }
    @Test public void neuDark() throws Exception { run(Prefs.NEUMORPHISM, Prefs.THEME_DARK, "hp_neu_dark"); }
    @Test public void metroLight() throws Exception { run(Prefs.METRO, Prefs.THEME_LIGHT, "hp_metro_light"); }
    @Test public void metroDark() throws Exception { run(Prefs.METRO, Prefs.THEME_DARK, "hp_metro_dark"); }
    @Test public void nothingLight() throws Exception { run(Prefs.NOTHING, Prefs.THEME_LIGHT, "hp_nothing_light"); }
    @Test public void nothingDark() throws Exception { run(Prefs.NOTHING, Prefs.THEME_DARK, "hp_nothing_dark"); }

    @Test public void dubeolsik() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, Prefs.THEME_LIGHT)
                .putString(Prefs.KOREAN_LAYOUT, Prefs.KOREAN_LAYOUT_DUBEOLSIK)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).commit();
        AppTheme.of(context);
        keyboard(context, "hp_dubeolsik_kb");
    }

    @Test public void feedbackScreen() throws Exception { feedback(Prefs.THEME_LIGHT, "hp_feedback"); }
    @Test public void feedbackScreenDark() throws Exception { feedback(Prefs.THEME_DARK, "hp_feedback_dark"); }

    private static void feedback(String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme).commit();
        AppTheme.of(context);
        android.content.Intent i = new android.content.Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, "feedback");
        Activity a = Robolectric.buildActivity(SettingsActivity.class, i).setup().get();
        screen(a, name);
    }

    @Test public void textEditAndSwipes() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, Prefs.THEME_LIGHT).commit();
        AppTheme.of(context);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        com.alternative_studios.newswipe.edit.TextEditPanel panel = new com.alternative_studios.newswipe.edit.TextEditPanel(
                context, com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(context), 120,
                new com.alternative_studios.newswipe.edit.TextEditPanel.Listener() {
                    @Override public void onEditBack() {}
                    @Override public void onEditPress(boolean repeat) {}
                    @Override public void onEditAction(int action) {}
                    @Override public void onEditDrag(int dx, int dy) {}
                });
        panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY));
        panel.layout(0, 0, width, 900);
        Bitmap b = Bitmap.createBitmap(width, 900, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        panel.draw(c);
        save(b, "hp_textedit");

        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        View cards = KeyboardSwipeCards.create(a, new Prefs(context), (t, v) -> {});
        android.widget.FrameLayout box = new android.widget.FrameLayout(context);
        box.setBackgroundColor(0xFFF4F5F8);
        box.setPadding(36, 36, 36, 36);
        box.addView(cards);
        box.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        box.layout(0, 0, width, box.getMeasuredHeight());
        Bitmap b2 = Bitmap.createBitmap(width, box.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        box.draw(new Canvas(b2));
        save(b2, "hp_swipecards");
    }

    @Test public void translateLight() throws Exception { translate(Prefs.THEME_LIGHT, "hp_translate_light"); }
    @Test public void translateDark() throws Exception { translate(Prefs.THEME_DARK, "hp_translate_dark"); }

    /** 번역 줄: 실제 IME의 입력 화면을 만들어 번역 줄을 열고, 원문을 친 상태로 그린다 (번역 엔진은 부르지 않는다). */
    private static void translate(String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).commit();
        AppTheme.of(context);
        NewSwipeIME ime = Robolectric.buildService(NewSwipeIME.class).create().get();
        View root = ime.onCreateInputView();
        call(ime, "showPanel", new Class<?>[]{int.class}, 5);   // PANEL_TRANSLATE
        com.alternative_studios.newswipe.translate.Translator none = (com.alternative_studios.newswipe.translate.Translator)
                java.lang.reflect.Proxy.newProxyInstance(HomepageShotsTest.class.getClassLoader(),
                        new Class<?>[]{com.alternative_studios.newswipe.translate.Translator.class}, (pr, m, a) -> null);
        java.lang.reflect.Field tf = NewSwipeIME.class.getDeclaredField("translator");
        tf.setAccessible(true);
        tf.set(ime, none);   // API 키를 넣은 상태
        java.lang.reflect.Field sf = NewSwipeIME.class.getDeclaredField("search");
        sf.setAccessible(true);
        ((StringBuilder) sf.get(ime)).append("내일 세 시에 만나요");
        call(ime, "updateTranslate", new Class<?>[0]);
        call(ime, "updateTranslateChips", new Class<?>[0]);
        int w = context.getResources().getDisplayMetrics().widthPixels;
        for (int i = 0; i < 3; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            root.layout(0, 0, w, root.getMeasuredHeight());
            ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS);
        }
        Bitmap b = Bitmap.createBitmap(w, root.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        root.draw(cv);
        save(b, name);
    }

    private static void call(Object o, String method, Class<?>[] types, Object... args) throws Exception {
        java.lang.reflect.Method m = o.getClass().getDeclaredMethod(method, types);
        m.setAccessible(true);
        m.invoke(o, args);
    }

    /** 그어 쓰기 그림의 바탕: 자취 없는 영어 자판 (자취는 홈페이지가 앱과 같은 모양의 선으로 그린다). */
    @Test public void englishLight() throws Exception { english(Prefs.THEME_LIGHT, "hp_english_light"); }
    @Test public void englishDark() throws Exception { english(Prefs.THEME_DARK, "hp_english_dark"); }

    private static void english(String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_ENGLISH), false).commit();
        AppTheme.of(context);
        KeyboardPreview preview = KeyboardPreview.display(context, new Prefs(context),
                com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(context));
        preview.setTab(KeyboardPreview.TAB_ENGLISH);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(preview.getMeasuredWidth(), preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        preview.draw(cv);
        save(b, name);
    }

    @Test public void forestAndGraphite() throws Exception {
        themeShot("숲", KeyboardPreview.TAB_KOREAN, "hp_forest");
        themeShot("그래파이트", KeyboardPreview.TAB_ENGLISH, "hp_graphite");
        themeShot("노트", KeyboardPreview.TAB_KOREAN, "hp_note");
        themeShot("레트로", KeyboardPreview.TAB_KOREAN, "hp_retro");
    }

    @Test public void clipboardLight() throws Exception { clipboard(Prefs.THEME_LIGHT, "hp_clip_light"); }
    @Test public void clipboardDark() throws Exception { clipboard(Prefs.THEME_DARK, "hp_clip_dark"); }
    @Test public void glideLight() throws Exception { glide(Prefs.THEME_LIGHT, "hp_glide_light"); }
    @Test public void glideDark() throws Exception { glide(Prefs.THEME_DARK, "hp_glide_dark"); }

    private static void clipboard(String theme, String name) throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Context c = activity;
        new Prefs(c).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme).commit();
        AppTheme.of(c);
        com.alternative_studios.newswipe.clipboard.ClipboardPanel panel = new com.alternative_studios.newswipe.clipboard.ClipboardPanel(
                c, com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(c), com.alternative_studios.newswipe.ui.Ui.dp(c, 44),
                new com.alternative_studios.newswipe.clipboard.ClipboardPanel.Listener() {
                    @Override public void onClipPaste(String text) {}
                    @Override public void onClipPasteFormatted(String text, String html) {}
                    @Override public void onClipPasteImage(com.alternative_studios.newswipe.clipboard.ClipboardHistory.Item item) {}
                    @Override public void onClipThumbnail(com.alternative_studios.newswipe.clipboard.ClipboardHistory.Item item, java.util.function.Consumer<Bitmap> done) {}
                    @Override public void onClipBack() {}
                    @Override public void onClipChipPress() {}
                    @Override public void onClipPin(com.alternative_studios.newswipe.clipboard.ClipboardHistory.Item item, boolean pinned) {}
                    @Override public void onClipDelete(com.alternative_studios.newswipe.clipboard.ClipboardHistory.Item item) {}
                    @Override public void onClipClear() {}
                    @Override public void onClipMovePinned(com.alternative_studios.newswipe.clipboard.ClipboardHistory.Item item, com.alternative_studios.newswipe.clipboard.ClipboardHistory.Item after, int to) {}
                });
        int pad = com.alternative_studios.newswipe.ui.Ui.dp(c, 6);
        panel.setInsets(pad, pad, pad, pad, pad, pad);
        android.widget.FrameLayout root = new android.widget.FrameLayout(c);
        int h = com.alternative_studios.newswipe.ui.Ui.dp(c, 260);
        root.addView(panel, new android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, h));
        activity.setContentView(root);
        File file = File.createTempFile("clip", ".txt");
        file.delete();
        file.deleteOnExit();
        com.alternative_studios.newswipe.clipboard.ClipboardHistory history = new com.alternative_studios.newswipe.clipboard.ClipboardHistory(file);
        String[] texts = {"안녕하세요, 확인 후 연락드리겠습니다.", "회의 링크 https://example.com/meet", "010-1234-5678",
                "서울시 중구 세종대로 110", "감사합니다. 좋은 하루 보내세요!", "내일 오후 3시에 만나요"};
        for (int i = 0; i < texts.length; i++) history.add(texts[i], i + 1);
        for (String t : new String[]{texts[4], texts[1]}) {
            for (com.alternative_studios.newswipe.clipboard.ClipboardHistory.Item it : history.items(10)) if (it.text.equals(t)) history.setPinned(it, true);
        }
        panel.show(history.items(10), true, null);
        View decor = activity.getWindow().getDecorView();
        int w = c.getResources().getDisplayMetrics().widthPixels;
        int hh = c.getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < 3; i++) {
            decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hh, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, w, hh);
            ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        panel.draw(cv);
        save(b, name);
    }

    private static void glide(String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_ENGLISH), false).commit();
        AppTheme.of(context);
        KeyboardPreview preview = KeyboardPreview.display(context, new Prefs(context),
                com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(context));
        preview.setTab(KeyboardPreview.TAB_ENGLISH);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        com.alternative_studios.newswipe.keyboard.KeyboardView keys = preview.keyView();
        Class<?> li = com.alternative_studios.newswipe.keyboard.KeyboardView.Listener.class;
        Object proxy = java.lang.reflect.Proxy.newProxyInstance(li.getClassLoader(), new Class<?>[]{li}, (pr, m, a) -> {
            Class<?> r = m.getReturnType();
            if (r == boolean.class) return false;
            if (r == int.class) return 0;
            if (r == float.class) return 0f;
            if (r == long.class) return 0L;
            return null;
        });
        keys.setListener((com.alternative_studios.newswipe.keyboard.KeyboardView.Listener) proxy);
        keys.setGlide(true, true, 200, true, true);
        float top = keys.getTop();
        // 그어 쓰기 자취: 영어 자판에서 h → e → l → l → o
        java.lang.reflect.Field lf = com.alternative_studios.newswipe.keyboard.KeyboardView.class.getDeclaredField("layout");
        lf.setAccessible(true);
        com.alternative_studios.newswipe.keyboard.KeyboardLayout layout = (com.alternative_studios.newswipe.keyboard.KeyboardLayout) lf.get(keys);
        java.util.Map<String, float[]> pos = new java.util.HashMap<>();
        for (com.alternative_studios.newswipe.keyboard.KeyboardLayout.Row row : layout.rows) {
            for (com.alternative_studios.newswipe.keyboard.Key k : row.keys) {
                if (k.output != null && k.output.length() == 1) pos.put(k.output, new float[]{k.rect.centerX(), k.rect.centerY()});
            }
        }
        String word = "hello";
        java.util.List<float[]> pts = new java.util.ArrayList<>();
        for (int i = 0; i < word.length(); i++) {
            float[] c = pos.get(String.valueOf(word.charAt(i)));
            assertTrue("key " + word.charAt(i), c != null);
            float[] pt = c.clone();
            if (i == 3) { pt[0] += keysUnit(c, pos) * 0.3f; pt[1] += keysUnit(c, pos) * 0.12f; }   // 두 번째 l: 같은 키 안에서 살짝 비껴
            if (i == 1) {   // e: 되돌아가는 모서리가 e 키 안에서 둥글게 돌도록 앞뒤로 점을 둔다
                float u = keysUnit(c, pos);
                pts.add(new float[]{c[0] + u * 0.12f, c[1] + u * 0.2f});
                pts.add(new float[]{c[0] - u * 0.18f, c[1] + u * 0.02f});
                pts.add(new float[]{c[0] + u * 0.1f, c[1] - u * 0.18f});
                continue;
            }
            pts.add(pt);
        }
        // 손가락이 그린 것처럼 부드럽게: 키 가운데를 꺾어 잇지 않고 모서리를 둥글게 깎는다 (Chaikin)
        java.util.List<float[]> curve = new java.util.ArrayList<>(pts);
        for (int round = 0; round < 3; round++) {
            java.util.List<float[]> next = new java.util.ArrayList<>();
            next.add(curve.get(0));
            for (int i = 0; i < curve.size() - 1; i++) {
                float[] p = curve.get(i), q = curve.get(i + 1);
                next.add(new float[]{0.8f * p[0] + 0.2f * q[0], 0.8f * p[1] + 0.2f * q[1]});
                next.add(new float[]{0.2f * p[0] + 0.8f * q[0], 0.2f * p[1] + 0.8f * q[1]});
            }
            next.add(curve.get(curve.size() - 1));
            curve = next;
        }
        // 같은 간격으로 100점을 뽑는다 (앱은 가장 오래된 점부터 세 토막으로 옅게 그리므로, 손가락을 댄 자리에서 잠깐 머물다 움직이게
        // 해서 가장 옅은 토막이 h 앞의 머무른 자리에만 걸치게 한다)
        float total = 0;
        for (int i = 0; i < curve.size() - 1; i++) total += (float) Math.hypot(curve.get(i + 1)[0] - curve.get(i)[0], curve.get(i + 1)[1] - curve.get(i)[1]);
        java.util.List<float[]> samples = new java.util.ArrayList<>();
        float step = total / 100f, walked = 0, next = 0;
        for (int i = 0; i < curve.size() - 1; i++) {
            float[] p1 = curve.get(i), p2 = curve.get(i + 1);
            float len = (float) Math.hypot(p2[0] - p1[0], p2[1] - p1[1]);
            while (next <= walked + len + 1e-3f && samples.size() <= 100) {
                float f = len == 0 ? 0 : (next - walked) / len;
                samples.add(new float[]{p1[0] + (p2[0] - p1[0]) * f, p1[1] + (p2[1] - p1[1]) * f});
                next += step;
            }
            walked += len;
        }
        samples.add(curve.get(curve.size() - 1));
        long t0 = android.os.SystemClock.uptimeMillis();
        long tt = t0;
        float[] st = samples.get(0);
        send(keys, tt, android.view.MotionEvent.ACTION_DOWN, st[0], st[1]);
        for (int i = 1; i <= 46; i++) {   // 처음 자리에서 머무름 (몇 픽셀씩 흔들려 점이 쌓이게)
            tt += 2;
            send(keys, tt, android.view.MotionEvent.ACTION_MOVE, st[0] + (i % 2 == 0 ? 0.4f : -0.4f), st[1] + (i % 3) * 0.2f);
        }
        for (int i = 1; i < samples.size(); i++) {
            tt += 16;
            send(keys, tt, android.view.MotionEvent.ACTION_MOVE, samples.get(i)[0], samples.get(i)[1]);
        }
        Bitmap b = Bitmap.createBitmap(preview.getMeasuredWidth(), preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        preview.draw(cv);
        save(b, name);
    }

    private static float keysUnit(float[] c, java.util.Map<String, float[]> pos) {
        float[] q = pos.get("q"), w = pos.get("w");
        return q != null && w != null ? Math.abs(w[0] - q[0]) : 100f;
    }

    private static void send(View v, long time, int action, float x, float y) {
        android.view.MotionEvent e = android.view.MotionEvent.obtain(time, time, action, x, y, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
    }

    @Test public void emojiLight() throws Exception { emoji(Prefs.THEME_LIGHT, "hp_emoji_light"); }
    @Test public void emojiDark() throws Exception { emoji(Prefs.THEME_DARK, "hp_emoji_dark"); }
    @Test public void suggestLight() throws Exception { suggest(Prefs.THEME_LIGHT, "hp_suggest_light"); }
    @Test public void suggestDark() throws Exception { suggest(Prefs.THEME_DARK, "hp_suggest_dark"); }
    @Test public void layoutsLight() throws Exception { layouts(Prefs.THEME_LIGHT, "light"); }
    @Test public void layoutsDark() throws Exception { layouts(Prefs.THEME_DARK, "dark"); }
    @Config(qualifiers = "ko-rKR-w1000dp-h640dp-land-xhdpi")
    @Test public void splitLight() throws Exception { split(Prefs.THEME_LIGHT, "hp_split_light"); }
    @Config(qualifiers = "ko-rKR-w1000dp-h640dp-land-xhdpi")
    @Test public void splitDark() throws Exception { split(Prefs.THEME_DARK, "hp_split_dark"); }

    private static void emoji(String theme, String name) throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        Context c = activity;
        new Prefs(c).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme).commit();
        AppTheme.of(c);
        com.alternative_studios.newswipe.emoji.EmojiPanel panel = new com.alternative_studios.newswipe.emoji.EmojiPanel(c,
                com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(c), com.alternative_studios.newswipe.ui.Ui.dp(c, 44),
                new com.alternative_studios.newswipe.emoji.EmojiPanel.Listener() {
                    @Override public void onEmoji(String emoji) {}
                    @Override public void onEmojiDelete() {}
                    @Override public void onEmojiBack() {}
                    @Override public void onEmojiSearch() {}
                    @Override public void onEmojiKeyPress() {}
                    @Override public void onEmojiChipPress() {}
                    @Override public void onEmojiPinToggle(String emoji) {}
                });
        int pad = com.alternative_studios.newswipe.ui.Ui.dp(c, 6);
        panel.setInsets(pad, pad, pad, pad, pad, pad);
        panel.setBackLabel("ABC");
        com.alternative_studios.newswipe.emoji.EmojiData[] got = new com.alternative_studios.newswipe.emoji.EmojiData[1];
        new com.alternative_studios.newswipe.emoji.EmojiRepository(c, Runnable::run).load(d -> got[0] = d);
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        assertTrue(got[0] != null);
        panel.setData(got[0], new java.util.ArrayList<>(), new java.util.ArrayList<>());
        shootPanel(activity, panel, name);
    }

    private static void shootPanel(Activity activity, View panel, String name) throws Exception {
        Context c = activity;
        android.widget.FrameLayout root = new android.widget.FrameLayout(c);
        int h = com.alternative_studios.newswipe.ui.Ui.dp(c, 260);
        root.addView(panel, new android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, h));
        activity.setContentView(root);
        View decor = activity.getWindow().getDecorView();
        int w = c.getResources().getDisplayMetrics().widthPixels;
        int hh = c.getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < 3; i++) {
            decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hh, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, w, hh);
            ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        panel.draw(cv);
        save(b, name);
    }

    /** 추천 단어 줄: 도구 막대 왼쪽 버튼 넷 뒤의 자리에 추천 셋을 IME와 같은 글자(16sp, 테마 글자색)로 그린다. */
    private static void suggest(String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).commit();
        AppTheme.of(context);
        com.alternative_studios.newswipe.keyboard.KeyboardTheme kt = com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(context);
        KeyboardPreview preview = KeyboardPreview.display(context, new Prefs(context), kt);
        preview.setTab(KeyboardPreview.TAB_KOREAN);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(preview.getMeasuredWidth(), preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.WHITE);
        preview.draw(cv);
        int bg = b.getPixel(width / 2, 4);
        int left = 495, top = 0, bottom = preview.keyView().getTop() - 4;
        android.graphics.Paint fill = new android.graphics.Paint();
        fill.setColor(bg);
        cv.drawRect(left, top, width, bottom, fill);
        android.graphics.Paint tp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        tp.setColor(kt.text);
        tp.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 16, context.getResources().getDisplayMetrics()));
        tp.setTextAlign(android.graphics.Paint.Align.CENTER);
        String[] words = {"감사해요", "감소해요", "감사해야"};
        float cell = (width - left - 12) / 3f;
        float cy = (top + bottom) / 2f - (tp.descent() + tp.ascent()) / 2f;
        for (int i = 0; i < 3; i++) cv.drawText(words[i], left + cell * (i + 0.5f), cy, tp);
        save(b, name);
    }

    private static void layouts(String theme, String suffix) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        String[][] list = {{Prefs.KOREAN_LAYOUT_8, "hp_l_danmoeum_"}, {Prefs.KOREAN_LAYOUT_D7, "hp_l_newswipe_"}, {Prefs.KOREAN_LAYOUT_DUBEOLSIK, "hp_l_dubeolsik_"}};
        for (String[] l : list) {
            new Prefs(context).raw().edit().clear().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme)
                    .putString(Prefs.KOREAN_LAYOUT, l[0])
                    .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).commit();
            AppTheme.of(context);
            keyboard(context, l[1] + suffix);
        }
        new Prefs(context).raw().edit().clear().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).commit();
        new Prefs(context).setDetailMode(Prefs.BOARD_KOREAN, Prefs.DETAIL_BALANCED);
        AppTheme.of(context);
        keyboard(context, "hp_l_balanced_" + suffix);
    }

    private static void split(String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false).commit();
        new Prefs(context).setDetailMode(Prefs.BOARD_KOREAN, Prefs.DETAIL_SPLIT);
        Prefs pf = new Prefs(context);
        // 펼친 화면에서 쓰는 실제 모습에 가깝게: 두 묶음을 좁히고 바깥쪽 가장자리 가까이에 둔다
        pf.raw().edit().putInt(pf.balancedConsonantWidthKey(), 56).putInt(pf.balancedVowelWidthKey(), 56)
                .putInt(pf.balancedConsonantPosKey(), -44).putInt(pf.balancedVowelPosKey(), 44).commit();
        AppTheme.of(context);
        keyboard(context, name);
    }

    private static void themeShot(String name, int tab, String file) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).commit();
        com.alternative_studios.newswipe.keyboard.CustomTheme t = null;
        for (com.alternative_studios.newswipe.keyboard.CustomTheme.Starter st : com.alternative_studios.newswipe.keyboard.CustomTheme.starters()) {
            if (name.equals(st.ko)) t = st.theme;
        }
        if ("레트로".equals(name)) {
            t = t.withBold(true);
        }
        assertTrue(t != null);
        java.util.Map<String, Object> values = new java.util.HashMap<>(new Prefs(context).raw().getAll());
        values.put(Prefs.THEME_CUSTOM, true);
        values.putAll(t.toValues());
        values.put(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false);
        values.put(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_ENGLISH), false);
        KeyboardPreview preview = KeyboardPreview.display(context, Prefs.detached(values),
                com.alternative_studios.newswipe.keyboard.KeyboardTheme.custom(t));
        preview.setTab(tab);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(width, preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        preview.draw(c);
        save(b, file);
    }

    @Test public void customBasic() throws Exception { custom(null, "hp_c_basic"); }
    @Test public void customNeu() throws Exception { custom(Prefs.NEUMORPHISM, "hp_c_neu"); }
    @Test public void customMetro() throws Exception { custom(Prefs.METRO, "hp_c_metro"); }
    @Test public void customNothing() throws Exception { custom(Prefs.NOTHING, "hp_c_nothing"); }
    @Test public void customBasicDark() throws Exception { custom(null, "hp_cd_basic", Prefs.THEME_DARK); }
    @Test public void customNeuDark() throws Exception { custom(Prefs.NEUMORPHISM, "hp_cd_neu", Prefs.THEME_DARK); }
    @Test public void customMetroDark() throws Exception { custom(Prefs.METRO, "hp_cd_metro", Prefs.THEME_DARK); }
    @Test public void customNothingDark() throws Exception { custom(Prefs.NOTHING, "hp_cd_nothing", Prefs.THEME_DARK); }

    private static void custom(String mode, String name) throws Exception { custom(mode, name, Prefs.THEME_LIGHT); }

    private static void custom(String mode, String name, String theme) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences.Editor e = new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true)
                .putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false);
        if (mode != null) e.putBoolean(mode, true);
        e.commit();
        AppTheme.of(context);
        keyboard(context, name + "_kb");
        android.content.Intent i = new android.content.Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, "keyboard");
        Activity a = Robolectric.buildActivity(SettingsActivity.class, i).setup().get();
        screen(a, name + "_set");
    }

    private static void run(String mode, String theme, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        SharedPreferences.Editor e = new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true)
                .putString(Prefs.THEME_MODE, theme)
                .putBoolean(Prefs.swipeHintKey(Prefs.HINT_LAYOUT_KOREAN), false);
        if (mode != null) e.putBoolean(mode, true);
        e.commit();
        AppTheme.of(context);
        keyboard(context, name + "_kb");
    }

    private static void keyboard(Context context, String name) throws Exception {
        KeyboardPreview preview = KeyboardPreview.display(context, new Prefs(context),
                com.alternative_studios.newswipe.keyboard.KeyboardTheme.of(context));
        preview.setTab(KeyboardPreview.TAB_KOREAN);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        preview.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        preview.layout(0, 0, preview.getMeasuredWidth(), preview.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(preview.getMeasuredWidth(), preview.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        preview.draw(c);
        save(b, name);
    }

    private static void screen(Activity activity, String name) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        View root = activity.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        for (int i = 0; i < 2; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);
            ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        }
        Bitmap b = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        save(b, name);
    }

    private static void save(Bitmap bitmap, String name) throws Exception {
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        try (FileOutputStream os = new FileOutputStream(new File(dir, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
    }
}
