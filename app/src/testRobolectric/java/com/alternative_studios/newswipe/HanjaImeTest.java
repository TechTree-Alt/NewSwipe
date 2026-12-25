package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.Selection;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.EditText;

import com.alternative_studios.newswipe.cjk.CjkLearning;
import com.alternative_studios.newswipe.cjk.CjkPack;
import com.alternative_studios.newswipe.keyboard.Key;
import com.alternative_studios.newswipe.keyboard.KeyboardLayout;
import com.alternative_studios.newswipe.keyboard.SwipeAction;
import com.alternative_studios.newswipe.keyboard.ToolbarButtons;
import com.alternative_studios.newswipe.ui.CandidateView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;

/**
 * 한자 변환: 저장소의 한자 팩을 설치하고, 실제 키보드 서비스에 흉내 낸 입력란을 붙여 후보 막대 → 교체를 확인한다.
 * ./gradlew testOnlineDebugUnitTest -Probolectric --tests '*HanjaImeTest' → app/build/screenshots/hanja_*.png
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ko-rKR-w411dp-h891dp-xxhdpi")
public class HanjaImeTest {
    private static final long LAG_MS = 20;   // 입력란의 커서 소식이 늦게 오는 만큼
    private static final int TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;

    private Context context;
    private Prefs prefs;
    private ServiceController<NewSwipeIME> controller;
    private NewSwipeIME ime;
    private EditText field;
    private int lastStart, lastEnd;

    @Before
    public void setUp() throws Exception {
        context = RuntimeEnvironment.getApplication();
        prefs = new Prefs(context);
        try (InputStream in = new FileInputStream("../dict/packs/hanja-standard.zip")) {
            CjkPack.install(in, context.getFilesDir(), CjkPack.HANJA);
        }
        assertFalse("팩을 설치해도 한자 버튼은 꺼져 있다", prefs.toolShown(ToolbarButtons.HANJA));
        prefs.setToolShown(ToolbarButtons.HANJA, true);
        CjkLearning.shared(context.getFilesDir(), CjkPack.HANJA).clear();
        controller = Robolectric.buildService(NewSwipeIME.class).create();
        ime = controller.get();
        field = new EditText(context);
    }

    @After
    public void tearDown() {
        controller.destroy();
        CjkPack.remove(context.getFilesDir(), CjkPack.HANJA);
    }

    private void start(String text, int selStart, int selEnd, int inputType) {
        field.setText(text);
        Selection.setSelection(field.getText(), selStart, selEnd);
        lastStart = selStart;
        lastEnd = selEnd;
        InputConnection ic = new BaseInputConnection(field, true) {
            @Override
            public android.text.Editable getEditable() {
                return field.getText();
            }

            @Override
            public boolean commitText(CharSequence t, int c) {
                boolean ok = super.commitText(t, c);
                tell();
                return ok;
            }

            @Override
            public boolean setComposingText(CharSequence t, int c) {
                boolean ok = super.setComposingText(t, c);
                tell();
                return ok;
            }

            @Override
            public boolean deleteSurroundingText(int b, int a) {
                boolean ok = super.deleteSurroundingText(b, a);
                tell();
                return ok;
            }
        };
        EditorInfo info = new EditorInfo();
        info.packageName = "test";
        info.inputType = inputType;
        info.initialSelStart = selStart;
        info.initialSelEnd = selEnd;
        set("mStartedInputConnection", ic);
        set("mInputEditorInfo", info);
        View v = ime.onCreateInputView();
        ime.setInputView(v);
        ime.onStartInput(info, false);
        ime.onStartInputView(info, false);
        idle(300);
    }

    /** 앱이 커서 위치를 조금 늦게 알려 온다. */
    private void tell() {
        int s = Selection.getSelectionStart(field.getText()), e = Selection.getSelectionEnd(field.getText());
        int c = BaseInputConnection.getComposingSpanStart(field.getText()), d = BaseInputConnection.getComposingSpanEnd(field.getText());
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (s == lastStart && e == lastEnd) return;
            int os = lastStart, oe = lastEnd;
            lastStart = s;
            lastEnd = e;
            ime.onUpdateSelection(os, oe, s, e, c, d);
        }, LAG_MS);
    }

    private static void idle(long ms) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private void startText(String text) {
        start(text, text.length(), text.length(), TEXT);
    }

    private void set(String name, Object value) {
        try {
            Field f = android.inputmethodservice.InputMethodService.class.getDeclaredField(name);
            f.setAccessible(true);
            f.set(ime, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Object get(Object o, Class<?> c, String name) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private Object ime(String name) {
        return get(ime, NewSwipeIME.class, name);
    }

    /** 두벌식 자판의 글자 키를 하나씩 누른다. */
    private void type(String jamo) {
        KeyboardLayout l = KeyboardLayout.korean(prefs);
        for (int i = 0; i < jamo.length(); i++) {
            Key key = null;
            for (KeyboardLayout.Row r : l.rows) for (Key k : r.keys) if (jamo.substring(i, i + 1).equals(k.output)) key = k;
            ime.onKeyPress(key);
            ime.onKeyTap(key);
            idle(30);
        }
        idle(100);
    }

    /** 도구 막대의 한자 버튼을 누른다. */
    private void tapHanja() {
        ((View) ime("hanjaButton")).performClick();
        idle(100);
    }

    private boolean shown() {
        CandidateView bar = (CandidateView) ime("candidateBar");
        boolean shown = bar != null && bar.getVisibility() == View.VISIBLE;
        assertEquals("막대와 상태가 어긋났다", ime("hanjaTarget") != null, shown);
        if (shown) assertEquals(View.GONE, ((View) ime("suggestBar")).getVisibility());
        return shown;
    }

    @SuppressWarnings("unchecked")
    private void pick(String hanja) {
        CandidateView bar = (CandidateView) ime("candidateBar");
        int i = ((List<String>) get(bar, CandidateView.class, "items")).indexOf(hanja);
        assertTrue(hanja + " 없음", i >= 0);
        ((CandidateView.Listener) get(bar, CandidateView.class, "listener")).onCandidate(i);
        idle(100);
    }

    @SuppressWarnings("unchecked")
    private String first() {
        return ((List<String>) get(ime("candidateBar"), CandidateView.class, "items")).get(0);
    }

    private String text() {
        return field.getText().toString();
    }

    @Test
    public void convertsWordBeforeCursorAndKeepsParticle() {
        startText("어제 학교에서");
        tapHanja();
        assertTrue(shown());
        assertEquals("學校", first());
        pick("學校");
        assertEquals("어제 學校에서", text());
        assertEquals(text().length(), Selection.getSelectionEnd(field.getText()));
        assertFalse(shown());
    }

    @Test
    public void convertsSyllableStillBeingComposed() {
        startText("");
        type("ㅇㅡㅣㅅㅏ");
        assertEquals("의사", text());
        tapHanja();
        assertTrue(shown());
        idle(500);   // 늦게 온 커서 소식과 추천 단어가 후보를 거두거나 덮지 않는다
        assertTrue(shown());
        pick("意思");
        assertEquals("意思", text());
        idle(500);
        assertFalse(shown());
    }

    @Test
    public void convertsSelection() {
        start("우리 역사 시간", 3, 5, TEXT);
        tapHanja();
        assertTrue(shown());
        pick("歷史");
        assertEquals("우리 歷史 시간", text());
    }

    @Test
    public void pickedHanjaComesFirstNextTime() {
        startText("의사");
        tapHanja();
        assertEquals("醫師", first());
        pick("意思");
        startText("의사");
        tapHanja();
        assertEquals("意思", first());
    }

    @Test
    public void closesWhenTextOrCursorChanges() {
        startText("의사");
        tapHanja();
        assertTrue(shown());
        tapHanja();   // 다시 누르면 닫힌다
        assertFalse(shown());

        tapHanja();
        type("ㄱ");
        assertFalse(shown());
        assertEquals("의사ㄱ", text());

        startText("의사 학교");
        tapHanja();
        assertTrue(shown());
        Selection.setSelection(field.getText(), 2);   // 앱에서 커서를 옮겼다
        tell();
        idle(100);
        assertFalse(shown());
        assertEquals("의사 학교", text());
    }

    @Test
    public void doesNotReplaceTextThatChangedMeanwhile() {
        startText("의사");
        tapHanja();
        field.setText("가나");   // 앱이 소식 없이 글을 바꿨다
        Selection.setSelection(field.getText(), 2);
        pick("醫師");
        assertEquals("가나", text());
        assertFalse(shown());
    }

    @Test
    public void nothingToConvert() {
        startText("hello ");
        tapHanja();
        assertFalse(shown());
        start("의사", 2, 2, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tapHanja();
        assertFalse(shown());
    }

    @Test
    public void asksForPackAndOpensSettings() throws Exception {
        CjkPack.remove(context.getFilesDir(), CjkPack.HANJA);
        assertTrue(prefs.toolAvailable(ToolbarButtons.HANJA));
        assertTrue(prefs.actionAvailable(SwipeAction.HANJA));
        startText("의사");
        shootKeyboard("hanja_6_before");   // 도구 막대가 화면에 있어야 묻는다
        android.app.Activity host = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        View root = (View) ime("root");
        if (root.getParent() != null) ((android.view.ViewGroup) root.getParent()).removeView(root);
        host.setContentView(root);
        tapHanja();
        assertFalse(shown());
        assertNull(ime("hanjaDict"));
        assertNull("쓰지 않으면 후보 막대도 만들지 않는다", ime("candidateBar"));
        View bar = (View) ime("forgetBar");
        assertEquals(View.VISIBLE, bar.getVisibility());
        assertEquals("한자 입력을 위한 한자 팩이 필요합니다.", ((android.widget.TextView) ime("forgetText")).getText().toString());
        shootKeyboard("hanja_6_need_pack");
        android.widget.TextView t = (android.widget.TextView) ime("forgetText");
        assertEquals("안내가 잘린다", 0, t.getLayout().getEllipsisCount(0));
        ((View) ime("forgetOk")).performClick();
        android.content.Intent i = Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
        assertEquals("lab", i.getStringExtra(SettingsActivity.EXTRA_SECTION));
        assertEquals("한자 변환", i.getStringExtra(SettingsActivity.EXTRA_HIGHLIGHT));
    }

    @Test
    public void hanjaKeyInBottomRow() throws Exception {
        prefs.setBottomKeyShown(com.alternative_studios.newswipe.keyboard.BottomKeys.HANJA, true);
        startText("학교");
        shootKeyboard("hanja_7_key");
        Key key = null;
        for (KeyboardLayout.Row r : KeyboardLayout.korean(prefs).rows) for (Key k : r.keys) if (k.type == Key.HANJA) key = k;
        ime.onKeyTap(key);
        idle(100);
        assertTrue(shown());
        pick("學校");
        assertEquals("學校", text());
    }

    // ---------------------------------------------------------------- 화면

    private void shootKeyboard(String name) throws Exception {
        View v = (View) ime("root");
        int w = context.getResources().getDisplayMetrics().widthPixels;
        for (int i = 0; i < 2; i++) {
            v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
            idle(400);
        }
        shoot(v, name);
    }

    private static void shoot(View v, String name) throws Exception {
        Bitmap bitmap = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bitmap));
        File dir = new File(System.getProperty("newswipe.screenshotDir", "build/screenshots"));
        assertTrue(dir.isDirectory() || dir.mkdirs());
        try (FileOutputStream os = new FileOutputStream(new File(dir, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, os);
        }
    }

    @Test
    public void screenshots() throws Exception {
        startText("의사");
        shootKeyboard("hanja_0_toolbar");
        tapHanja();
        shootKeyboard("hanja_1_word");
        startText("안");
        tapHanja();
        shootKeyboard("hanja_2_syllable");
        ((CandidateView.Listener) get(ime("candidateBar"), CandidateView.class, "listener")).onExpand();
        idle(100);
        shootKeyboard("hanja_3_grid");
    }

    /** 실험실 '한자 변환': 팩이 있을 때와 없을 때. */
    @Test
    public void settingsScreenshots() throws Exception {
        prefs.raw().edit().putBoolean(Prefs.ONBOARDING_DONE, true).commit();
        shootLab("hanja_4_settings");
        CjkPack.remove(context.getFilesDir(), CjkPack.HANJA);
        shootLab("hanja_5_settings_none");
    }

    private void shootLab(String name) throws Exception {
        android.content.Intent intent = new android.content.Intent(context, SettingsActivity.class).putExtra(SettingsActivity.EXTRA_SECTION, "lab");
        View v = Robolectric.buildActivity(SettingsActivity.class, intent).setup().get().getWindow().getDecorView();
        for (int i = 0; i < 2; i++) {
            v.measure(View.MeasureSpec.makeMeasureSpec(context.getResources().getDisplayMetrics().widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(5000, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
            idle(300);
        }
        shoot(v, name);
    }
}
