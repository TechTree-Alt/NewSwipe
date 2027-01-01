package com.alternative_studios.newswipe;

import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;

/**
 * 키보드 창의 크기와 하단 바 자리. 삼성 키보드·Gboard와 같은 방식이다.
 *
 * <ul>
 *   <li>창은 늘 화면 전체(상태 표시줄 아래부터 화면 아래 끝까지)이고, 입력 화면은 그 안의 아래쪽에 붙는다. 자판 높이가
 *       바뀌어도 창은 그대로다. 입력 화면 위쪽은 투명하고 터치가 뒤의 앱으로 지나간다 (NewSwipeIME.onComputeInsets).</li>
 *   <li>하단 바 자리는 이 창이 받은 시스템 바 인셋 그대로다. 내비게이션 바·작업 표시줄·시스템이 그리는 키보드 내비게이션 바
 *       (captionBar)가 모두 들어 있고, 숨은 바는 0이다. 인셋이 올 때마다 그 값을 그대로 쓰며, 다른 값과 섞거나 나중에 다시
 *       재지 않는다 (다른 창 기준의 값과 섞으면 자판 아래에 빈 띠가 생긴다).</li>
 * </ul>
 * 카메라 구멍처럼 잘린 화면(displayCutout) 인셋은 쓰지 않는다: 폴더블 등의 가로 모드에서 키보드 한쪽에 넓은 빈 띠가 생겼다.
 */
final class KeyboardWindow {
    private final Window window;
    private final Runnable onBarsChanged;
    private int left, right, bottom;

    /** @param onBarsChanged 시스템 바 자리가 바뀌면 부른다 (레이아웃 전이라 바로 여백을 바꿔도 된다) */
    KeyboardWindow(Window window, Runnable onBarsChanged) {
        this.window = window;
        this.onBarsChanged = onBarsChanged;
        // 창 장식(decor)이 시스템 바 높이만큼 스스로 여백을 두지 않게 한다 (두면 자판 아래 여백이 두 겹이 된다).
        // Android 9~10에는 이 메서드가 없어 NewSwipeIME.applyNavigationBarStyle의 배치 플래그가 같은 일을 한다.
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
        // 잘린 화면 위까지 놓는다. 기본값이면 가로 모드에서 시스템이 창을 그 안쪽에 놓아 한쪽에 앱 화면이 보이는 빈 띠가 생겼다.
        // Android 9~10에는 ALWAYS가 없어 SHORT_EDGES를 쓴다 (가로 모드의 옆쪽처럼 짧은 변은 같게 동작한다).
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        window.setAttributes(lp);
        // decor는 창이 사라질 때까지 하나라, 입력 화면을 다시 만들어도(회전·테마 변경) 여기 한 번만 단다.
        window.getDecorView().setOnApplyWindowInsetsListener((v, insets) -> {
            read(insets);
            return v.onApplyWindowInsets(insets);
        });
    }

    /** 창을 화면 전체로 둔다 (onConfigureWindow). */
    static void fillScreen(Window window) {
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    /** 입력 화면을 담는 칸을 창 높이만큼 늘리고, 입력 화면을 그 아래쪽에 붙인다 (setInputView). */
    static void dockToBottom(View input) {
        ((FrameLayout.LayoutParams) input.getLayoutParams()).gravity = Gravity.BOTTOM;
        View area = (View) input.getParent();
        area.getLayoutParams().height = ViewGroup.LayoutParams.MATCH_PARENT;
        area.requestLayout();
    }

    @SuppressWarnings("deprecation")   // Android 9~10에는 WindowInsets.Type이 없다
    private void read(WindowInsets insets) {
        int l, r, b;
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            l = bars.left;
            r = bars.right;
            b = bars.bottom;
        } else {
            l = insets.getSystemWindowInsetLeft();
            r = insets.getSystemWindowInsetRight();
            b = insets.getSystemWindowInsetBottom();
        }
        if (l == left && r == right && b == bottom) return;
        left = l;
        right = r;
        bottom = b;
        onBarsChanged.run();
    }

    /** 시스템 바 자리만큼 입력 화면에 안쪽 여백을 둔다. 그 자리에는 입력 화면의 배경색이 보인다. */
    void pad(View input) {
        input.setPadding(left, 0, right, bottom);
    }

    int height() {
        return window.getDecorView().getHeight();
    }

    /** 입력 화면의 윗변 (창 좌표). 움직이는 중(translation)이어도 놓일 자리를 준다. 감춰져 있으면 창의 아래 끝이다. */
    int topOf(View input) {
        if (input == null || input.getHeight() == 0 || !input.isAttachedToWindow()
                || ((View) input.getParent()).getVisibility() != View.VISIBLE) return height();
        int top = 0;
        for (View v = input; v != window.getDecorView(); v = (View) v.getParent()) top += v.getTop();
        return top;
    }
}
