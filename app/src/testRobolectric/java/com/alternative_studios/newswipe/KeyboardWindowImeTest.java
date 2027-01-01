package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.graphics.Insets;
import android.inputmethodservice.InputMethodService;
import android.os.Binder;
import android.os.IBinder;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import java.util.concurrent.TimeUnit;

/** 키보드 창은 화면 전체이고 자판은 그 아래쪽에 붙으며, 아래 여백은 창이 받은 시스템 바 인셋 그대로인지 (#250). */
@RunWith(RobolectricTestRunner.class)
public class KeyboardWindowImeTest {
    private static final int W = 1080, H = 2200, BAR = 126;
    private ServiceController<NewSwipeIME> controller;
    private NewSwipeIME ime;
    private Window window;

    @Before
    public void setUp() {
        controller = Robolectric.buildService(NewSwipeIME.class).create();
        ime = controller.get();
        window = ime.getWindow().getWindow();
        // 시스템이 주는 창 토큰이 있어야 키보드 창이 뜬다
        ReflectionHelpers.callInstanceMethod(ime.getWindow(), "setToken", ClassParameter.from(IBinder.class, new Binder()));
        ime.setInputView(ime.onCreateInputView());
        ime.updateFullscreenMode();
        ime.getWindow().show();
        window.getDecorView().setVisibility(View.VISIBLE);   // 토큰을 받으면 시스템이 감춰 둔다
        ShadowLooper.idleMainLooper();
        area().setVisibility(View.VISIBLE);   // 시스템이 자판을 보일 때 하는 일
        layout();
    }

    @After
    public void tearDown() {
        controller.destroy();
    }

    @Test
    public void windowFillsScreenAndKeyboardSitsAtBottom() {
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, window.getAttributes().width);
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, window.getAttributes().height);
        assertEquals(H, area().getHeight());
        assertTrue(root().getHeight() > 0 && root().getHeight() < H);
        assertEquals(H, root().getBottom());
    }

    /** 여백은 늘 마지막에 받은 값 하나다: 더해지지 않고, 바가 숨으면 없어지고, 다시 나타나면 돌아온다. */
    @Test
    public void paddingIsExactlyTheLatestInset() {
        int keys = root().getHeight() - root().getPaddingBottom();
        for (int bar : new int[]{BAR, BAR, 0, BAR, 48, 0}) {
            receive(bar, 0);
            assertEquals(bar, root().getPaddingBottom());
            assertEquals(keys + bar, root().getHeight());
            assertEquals(H, root().getBottom());
        }
    }

    /** 시스템이 그리는 키보드 내비게이션 바(captionBar)와 하단 바는 더하지 않고 큰 쪽이다. */
    @Test
    public void imeNavigationBarIsNotAddedToNavigationBar() {
        receive(63, BAR);
        assertEquals(BAR, root().getPaddingBottom());
    }

    /** 화면을 돌리거나 테마를 바꾸면 입력 화면을 새로 만든다. 새 화면도 처음부터 하단 바 위에 놓인다. */
    @Test
    public void recreatedInputViewKeepsTheInset() {
        receive(BAR, 0);
        View before = root();
        ime.setInputView(ime.onCreateInputView());
        layout();
        assertNotSame(before, root());
        assertEquals(BAR, root().getPaddingBottom());
        assertEquals(H, root().getBottom());
    }

    /** 앱 화면은 입력 화면의 윗변에서 끝나고 터치도 그 아래만 받는다. 감춰지면 아무것도 가리지 않는다. */
    @Test
    public void appAreaEndsAtKeyboardTop() {
        receive(BAR, 0);
        InputMethodService.Insets out = new InputMethodService.Insets();
        ime.onComputeInsets(out);
        assertEquals(H - root().getHeight(), out.contentTopInsets);
        assertEquals(out.contentTopInsets, out.visibleTopInsets);
        assertEquals(InputMethodService.Insets.TOUCHABLE_INSETS_VISIBLE, out.touchableInsets);

        area().setVisibility(View.GONE);
        layout();
        ime.onComputeInsets(out);
        assertEquals(H, out.contentTopInsets);
        assertEquals(H, out.visibleTopInsets);
    }

    /** 떠 있는 키보드: 앱 화면을 줄이지 않고 카드만 터치를 받으며, 아래 키보드로 돌아오면 다시 아래쪽에 붙는다. */
    @Test
    public void floatingKeyboardTakesOnlyItsCard() {
        receive(BAR, 0);
        int docked = root().getHeight();
        setOneHand(Prefs.ONE_HAND_FLOAT);
        InputMethodService.Insets out = new InputMethodService.Insets();
        ime.onComputeInsets(out);
        assertEquals(H, out.contentTopInsets);
        assertEquals(InputMethodService.Insets.TOUCHABLE_INSETS_REGION, out.touchableInsets);
        View column = ReflectionHelpers.getField(ime, "column");
        int[] at = new int[2];
        column.getLocationInWindow(at);
        assertEquals(new android.graphics.Rect(at[0], at[1], at[0] + column.getWidth(), at[1] + column.getHeight()),
                out.touchableRegion.getBounds());
        assertTrue(at[1] >= 0 && at[1] + column.getHeight() <= H - BAR);

        // 외장 키보드로 타자를 쳐 자판이 감춰지면 카드가 있던 자리도 터치를 받지 않는다
        area().setVisibility(View.GONE);
        layout();
        ime.onComputeInsets(out);
        assertEquals(H, out.visibleTopInsets);
        assertEquals(InputMethodService.Insets.TOUCHABLE_INSETS_VISIBLE, out.touchableInsets);
        area().setVisibility(View.VISIBLE);

        setOneHand(Prefs.ONE_HAND_OFF);
        ime.onComputeInsets(out);
        assertEquals(docked, root().getHeight());
        assertEquals(H - docked, out.contentTopInsets);
    }

    private void setOneHand(String side) {
        ReflectionHelpers.callInstanceMethod(ime, "setOneHand", ClassParameter.from(String.class, side));
        layout();
        ShadowLooper.idleMainLooper();
        layout();
    }

    /** 키보드를 내리면 움직임이 끝난 뒤 창을 숨겨 그래픽 메모리를 반환하고, 다시 올리면 새로 받은 인셋대로 놓인다. */
    @Test
    public void hiddenWindowIsReleased() {
        View decor = window.getDecorView();
        receive(BAR, 0);
        ime.onWindowShown();
        ime.onWindowHidden();
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertEquals(View.VISIBLE, decor.getVisibility());   // 아직 내려가는 중
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS);
        assertEquals(View.GONE, decor.getVisibility());

        ime.onWindowShown();   // 시스템이 올릴 때의 순서
        ime.getWindow().show();
        receive(63, 0);
        assertEquals(View.VISIBLE, decor.getVisibility());
        assertEquals(63, root().getPaddingBottom());
        assertEquals(H, root().getBottom());
    }

    /** 내리자마자 다시 올리면 숨기지 않는다. */
    @Test
    public void quicklyReshownWindowStays() {
        ime.onWindowShown();
        ime.onWindowHidden();
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS);
        ime.onWindowShown();
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS);
        assertEquals(View.VISIBLE, window.getDecorView().getVisibility());
    }

    private View root() {
        return ReflectionHelpers.getField(ime, "root");
    }

    private View area() {
        return (View) root().getParent();
    }

    private void receive(int navigationBar, int captionBar) {
        window.getDecorView().dispatchApplyWindowInsets(new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, navigationBar))
                .setInsets(WindowInsets.Type.captionBar(), Insets.of(0, 0, 0, captionBar)).build());
        layout();
    }

    private void layout() {
        View decor = window.getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
    }
}
