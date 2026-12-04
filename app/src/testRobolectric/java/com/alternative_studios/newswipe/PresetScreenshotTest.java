package com.alternative_studios.newswipe;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

import com.alternative_studios.newswipe.keyboard.Icons;
import com.alternative_studios.newswipe.ui.Metro;

import org.json.JSONArray;
import org.json.JSONObject;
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

/**
 * 프리셋 화면(목록·갤러리 카드·자세히, Metro 피벗의 두 페이지), Metro 타일 첫 화면, 설정 메뉴 아이콘을 그려 PNG로 남긴다.
 * 갤러리는 받지 않고 보기용 프리셋 셋을 넣어 그린다. 온라인 판에서 돌린다 (갤러리 카드는 온라인 기능).
 * ./gradlew testOnlineDebugUnitTest -Probolectric --tests '*PresetScreenshotTest' → app/build/screenshots/preset_*.png
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class PresetScreenshotTest {

    @Test
    public void list() throws Exception {
        prepare(false, false);
        setGallery(sampleGallery());
        shoot(Robolectric.buildActivity(PresetActivity.class).setup().get(), "preset_list", 3.2f);
    }

    @Test
    public void detail() throws Exception {
        prepare(false, false);
        Preset p = Preset.parseGallery(sampleGallery()).presets.get(0);
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PresetActivity.class).putExtra(PresetActivity.EXTRA_PRESET, p.toJson(true));
        shoot(Robolectric.buildActivity(PresetActivity.class, i).setup().get(), "preset_detail", 1.9f);
    }

    @Test
    public void metroList() throws Exception {
        prepare(true, false);
        setGallery(sampleGallery());
        shoot(Robolectric.buildActivity(PresetActivity.class).setup().get(), "preset_list_metro", 1f);
    }

    /** Metro 피벗의 두 번째 페이지 (갤러리). */
    @Test
    public void metroGallery() throws Exception {
        prepare(true, false);
        setGallery(sampleGallery());
        android.os.Bundle state = new android.os.Bundle();
        state.putInt("pivot_page", 1);
        shoot(Robolectric.buildActivity(PresetActivity.class).setup(state).get(), "preset_gallery_metro", 3.2f);
    }

    @Test
    public void metroTiles() throws Exception {
        prepare(true, true);
        shoot(Robolectric.buildActivity(SettingsActivity.class).setup().get(), "preset_metro_tiles", 1.6f);
    }

    /** 설정 메뉴 아이콘 (위: 기본 모드, 아래: Metro): 키보드, 테마, 프리셋, 새로 고침, 백업, 실험실, 정보. */
    @Test
    public void icons() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        int[] icons = {Icons.MENU_KEYBOARD, Icons.MENU_THEME, Icons.MENU_PRESET, Icons.REFRESH, Icons.MENU_BACKUP, Icons.MENU_LAB,
                Icons.MENU_INFO};
        float d = context.getResources().getDisplayMetrics().density;
        int cell = Math.round(72 * d), big = Math.round(48 * d), small = Math.round(24 * d);
        Bitmap bitmap = Bitmap.createBitmap(cell * icons.length, cell * 4, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bitmap);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean was = Metro.on;
        try {
            for (int row = 0; row < 4; row++) {
                boolean metro = row >= 2;
                Metro.on = metro;
                p.setColor(metro ? 0xFF1BA1E2 : 0xFFE8F0FE);
                p.setStyle(Paint.Style.FILL);
                c.drawRect(0, row * cell, bitmap.getWidth(), (row + 1) * cell, p);
                for (int i = 0; i < icons.length; i++) {
                    p.setColor(metro ? Color.WHITE : 0xFF1A73E8);
                    Icons.draw(c, icons[i], i * cell + cell / 2f, row * cell + cell / 2f, row % 2 == 0 ? big : small, p);
                }
            }
        } finally {
            Metro.on = was;
        }
        save(bitmap, "preset_icons");
    }

    // ---------------------------------------------------------------- 준비

    private static void prepare(boolean metro, boolean tiles) {
        Context context = RuntimeEnvironment.getApplication();
        new Prefs(context).raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).putBoolean(Prefs.METRO, metro)
                .putBoolean(Prefs.METRO_TILES, tiles).commit();
        setGallery(null);
    }

    private static void setGallery(String json) {
        try {
            java.lang.reflect.Field f = PresetActivity.class.getDeclaredField("gallery");
            f.setAccessible(true);
            f.set(null, json == null ? null : Preset.parseGallery(json));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static String sampleGallery() throws Exception {
        JSONArray presets = new JSONArray();
        presets.put(preset("12", "새벽 남색", "민트", "minty", "2026-12-03",
                "어두운 남색 바탕에 둥근 키. 밤에 눈이 편한 테마입니다.\n강조색은 차분한 하늘색으로 맞췄습니다.",
                new String[]{PresetParts.THEME},
                new Object[][]{{Prefs.THEME_MODE, "string", Prefs.THEME_DARK}, {Prefs.ACCENT_COLOR, "int", 0xFF5C9DFF},
                        {Prefs.KEY_RADIUS, "int", 14}}));
        presets.put(preset("9", "숫자 줄 기본 자판", "", "keyfan", "2026-11-28", "숫자 줄을 켠 기본 자판입니다.",
                new String[]{PresetParts.LAYOUT}, new Object[][]{{Prefs.NUMBER_ROW, "bool", true}}));
        presets.put(preset("7", "둥근 파스텔", "봄날", "spring", "2026-11-20", "",
                new String[]{PresetParts.LAYOUT, PresetParts.THEME},
                new Object[][]{{Prefs.THEME_MODE, "string", Prefs.THEME_LIGHT}, {Prefs.ACCENT_COLOR, "int", 0xFFE57399},
                        {Prefs.KEY_RADIUS, "int", 20}, {Prefs.NUMBER_ROW, "bool", true}}));
        return new JSONObject().put("app", Preset.GALLERY_APP).put("version", 1).put("updated", "2026-12-04T09:00:00Z")
                .put("presets", presets).toString();
    }

    private static JSONObject preset(String id, String name, String author, String github, String created, String desc,
                                     String[] parts, Object[][] values) throws Exception {
        JSONObject s = new JSONObject();
        for (Object[] v : values) s.put((String) v[0], new JSONObject().put("type", v[1]).put("value", v[2]));
        return new JSONObject().put("app", Preset.APP).put("version", 1).put("id", id).put("name", name).put("author", author)
                .put("github", github).put("url", "https://github.com/TechTree-Alt/NewSwipe/issues/" + id)
                .put("created", created).put("description", desc).put("app_version", "3.2.0")
                .put("parts", new JSONArray(parts)).put("settings", s);
    }

    // ---------------------------------------------------------------- 찍기

    /** 화면 높이의 heightScreens배로 펼쳐 그린다 (스크롤해야 보이는 아래쪽까지). */
    private static void shoot(Activity activity, String name, float heightScreens) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);   // 들어오는 움직임이 끝나게
        View root = activity.getWindow().getDecorView();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = Math.round(context.getResources().getDisplayMetrics().heightPixels * heightScreens);
        for (int i = 0; i < 2; i++) {
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, width, height);
            ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS);
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        save(bitmap, name);
    }

    private static void save(Bitmap bitmap, String name) throws Exception {
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File out = new File(dir, name + ".png");
        try (FileOutputStream os = new FileOutputStream(out)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
        System.out.println("screenshot: " + out.getAbsolutePath());
    }
}
