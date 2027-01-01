package com.alternative_studios.newswipe;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.alternative_studios.newswipe.ui.Metro;
import com.alternative_studios.newswipe.ui.Ui;

/**
 * 설정에서 여는 편집 화면(기능키 순서·유무, 도구 막대 버튼, 단축어)의 틀: 앱 테마 색, 제목 줄({@link SettingsFrame}) 아래로
 * 스크롤되는 목록, 테마가 바뀌면 다시 만들기, 뒤로 가기. 화면 내용은 {@link #render()}가 {@link #list}에 채운다.
 */
abstract class EditorActivity extends Activity {
    Prefs prefs;
    /** 화면 내용을 담는 세로 목록 (render가 비우고 다시 채운다). */
    LinearLayout list;
    int bg, cardColor, textColor, hintColor, accentColor, onAccentColor;
    private String themeSignature;

    /** 제목 줄에 보일 화면 이름. */
    abstract String title();

    /** 화면 내용을 (다시) 만든다. */
    abstract void render();

    /** onCreate에서 처음 render하기 전에 할 일. */
    void prepare() {
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppTheme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppTheme.applyFonts(this);   // Nothing 모드: 화면의 기본 글꼴 (화면을 만들기 전에)
        prefs = new Prefs(this);
        AppTheme colors = AppTheme.of(this);
        themeSignature = AppTheme.signature(this);
        bg = colors.bg;
        cardColor = colors.card;
        textColor = colors.text;
        hintColor = colors.hint;
        accentColor = colors.accent;
        onAccentColor = colors.onAccent;

        ScrollView scroll = new ScrollView(this);
        Metro.scrollIndicator(scroll);   // Metro: WP8처럼 끄는 동안만 보이는 가는 표시
        scroll.setBackgroundColor(bg);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Metro.pagePad(this, 16);
        list.setPadding(pad, 0, pad, Ui.dp(this, 32));
        scroll.addView(list);
        setContentView(new SettingsFrame(this, title(), getString(R.string.app_name)).wrap(scroll));
        prepare();
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!themeSignature.equals(AppTheme.signature(this))) SettingsFrame.recreateQuietly(this);   // 옛 색이 한 프레임 보이지 않게
    }

    TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    /** 뒤로 가기: 검색창이나 키보드 시험 입력창이 열려 있으면 그것부터 닫고, 그다음에 이전 화면으로 간다 (Android 12 이하). */
    @Override
    @android.annotation.SuppressLint("GestureBackNavigation") // Legacy fallback. API 33+ uses platform callbacks.
    public void onBackPressed() {
        if (!SettingsFrame.consumeBack(this) && !SettingsFrame.metroBack(this)) super.onBackPressed();
    }
}
