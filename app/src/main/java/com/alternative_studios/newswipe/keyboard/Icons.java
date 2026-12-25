package com.alternative_studios.newswipe.keyboard;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * 키보드 아이콘을 코드로 그린다. 이미지 리소스를 쓰지 않아 앱이 가볍다.
 * 좌표는 24×24 칸 기준이다. Metro UI 모드에서는 같은 아이콘을 {@link MetroIcons}가 Windows Phone 글리프 모양으로 그린다.
 */
public final class Icons {
    public static final int SHIFT = 1;
    public static final int SHIFT_ON = 2;
    public static final int SHIFT_LOCK = 3;
    public static final int DELETE = 4;
    public static final int ENTER = 5;
    public static final int GLOBE = 6;
    public static final int EMOJI = 7;
    public static final int CLIPBOARD = 8;
    public static final int MIC = 9;
    public static final int SETTINGS = 10;
    public static final int HIDE = 11;
    public static final int SEARCH = 12;
    public static final int BACK = 13;
    public static final int PIN = 14;
    public static final int CLOSE = 15;
    public static final int SEND = 16;
    public static final int NEXT = 17;
    public static final int DONE = 18;
    public static final int RECENT = 19;
    public static final int TRASH = 20;
    /** 속이 채워진 핀 (고정된 상태). */
    public static final int PIN_FILLED = 21;
    /** 실행 취소 (왼쪽 위로 되돌아가는 화살표). */
    public static final int UNDO = 22;

    // 설정 메뉴의 항목 아이콘
    public static final int MENU_KEYBOARD = 23;   // 키보드 사용자화 (자판)
    public static final int MENU_THEME = 24;      // 테마 (팔레트)
    public static final int MENU_MOVE = 28;       // 사방 화살표 (커서 이동 키)
    public static final int MENU_WORDS = 29;      // 단어 추천 (전구)
    public static final int MENU_SOUND = 30;      // 소리 및 진동
    public static final int MENU_INFO = 32;       // 정보
    public static final int MENU_BACKUP = 33;     // 백업 및 복원
    public static final int EXPORT = 35;          // 설정 내보내기 (받침 위로 나가는 화살표)
    public static final int IMPORT = 36;          // 설정 가져오기 (받침으로 들어오는 화살표)
    public static final int ONE_HAND = 38;        // 한 손 모드 (휴대폰 아래 한쪽에 몰린 자판)
    public static final int EXPAND = 39;          // 한 손 모드 끄기 (양쪽으로 펼치는 화살표)
    public static final int MENU_LAB = 40;        // 실험실 (삼각 플라스크)
    // 글자를 선택했을 때 뜨는 편집 칩
    public static final int CUT = 41;             // 잘라내기 (가위)
    public static final int COPY = 42;            // 복사 (겹친 두 장)
    public static final int PASTE = 43;           // 붙여넣기 (아래 화살표가 든 클립보드)
    public static final int SELECT_ALL = 44;      // 전체 선택 (점선 테두리 안의 네모)
    public static final int CHEVRON_UP = 45;      // 위 꺾쇠 (HIDE를 뒤집은 것: 접은 미리보기 펼치기)
    public static final int FLOAT = 46;           // 떠 있는 키보드 (휴대폰 화면 가운데에 뜬 작은 자판)
    // 텍스트 편집 창. 방향이 있는 아이콘은 위쪽을 향한 모양 하나를 그려 돌린다 (오른쪽 = 90도, 시계 방향).
    public static final int TEXT_EDIT = 47;       // 텍스트 편집 (I자 커서 양옆의 꺾쇠)
    public static final int CHEVRON_LEFT = 48, CHEVRON_RIGHT = 49, CHEVRON_DOWN = 50;
    /** 단어 단위 이동: 겹친 꺾쇠 («, »). */
    public static final int WORD_LEFT = 59, WORD_RIGHT = 60;
    /** 커서 뒤 글자 지우기 (⌫를 좌우로 뒤집은 ⌦). */
    public static final int FORWARD_DELETE = 61;
    /** 다시 실행 (실행 취소를 좌우로 뒤집은 것). */
    public static final int REDO = 62;
    /** 탭 (막대를 향한 화살표 →|). */
    public static final int TAB = 63;
    /** 키보드 미리보기 숨기기·보이기: 위에 작은 자판, 아래에 아래(숨기기)·위(보이기) 꺾쇠. */
    public static final int KEYBOARD_HIDE = 64, KEYBOARD_SHOW = 65;
    /** 번역 (위왼쪽의 한자 꼴 글자와 아래오른쪽의 A). */
    public static final int TRANSLATE = 66;
    /** 이미지 검색 (사진 틀 안의 산과 해). */
    public static final int IMAGE_SEARCH = 67;
    /** 새로 고침 (시계 방향으로 돌아 오른쪽 위에서 끝나는 원호와 ㄱ자 화살촉). */
    public static final int REFRESH = 69;
    /** 키보드 사용자화 목록의 영역 아이콘: 도구 막대(버튼 셋이 든 긴 띠), 숫자 줄(123), 글자 키(ㄱ/A 키), 기능키(엔터 키). */
    public static final int MENU_TOOLBAR = 70, MENU_NUMBER_ROW = 71, MENU_LETTER_KEY = 72, MENU_FUNCTION_KEY = 73;
    /** 그어 쓰기 (왼쪽 아래에서 물결치며 오른쪽 위로 그은 자취와 그 끝의 손가락 점). */
    public static final int MENU_GLIDE = 74;
    /** 한자 변환 (한자 字). */
    public static final int HANJA = 75;
    /** 위쪽을 향한 겹친 꺾쇠 (돌리기 전의 모양). 패키지 밖에서 쓰지 않는다 (MetroIcons도 그린다). */
    static final int WORD_UP = 1001;

    private static final Path path = new Path();
    private static final RectF oval = new RectF();

    private Icons() {
    }

    /**
     * 돌리거나 뒤집어 그리는 아이콘: 캔버스를 돌리고(뒤집고) 실제로 그릴 모양을 돌려준다. 나머지는 그대로.
     * 캔버스는 24칸 좌표로 옮긴 뒤이고, draw()가 마지막에 되돌린다.
     */
    private static int shape(Canvas c, int icon) {
        int base, deg;
        switch (icon) {
            case CHEVRON_RIGHT: base = CHEVRON_UP; deg = 90; break;
            case CHEVRON_DOWN: base = CHEVRON_UP; deg = 180; break;
            case CHEVRON_LEFT: base = CHEVRON_UP; deg = 270; break;
            case WORD_RIGHT: base = WORD_UP; deg = 90; break;
            case WORD_LEFT: base = WORD_UP; deg = 270; break;
            case FORWARD_DELETE:
                c.scale(-1, 1, 12, 12);
                return DELETE;
            case REDO:
                c.scale(-1, 1, 12, 12);
                return UNDO;
            default:
                return icon;
        }
        c.rotate(deg, 12, 12);
        return base;
    }

    /** 번역 아이콘: 위왼쪽에 '文' 꼴 글자(가로획, 위 점, 엇갈린 두 삐침), 아래오른쪽에 A. MetroIcons도 같은 모양을 쓴다. */
    static void drawTranslate(Canvas c, Paint p, Path path) {
        c.drawLine(2.5f, 5.5f, 14.5f, 5.5f, p);
        c.drawLine(8.5f, 3, 8.5f, 5.5f, p);
        path.moveTo(12, 5.5f);
        path.quadTo(10.5f, 11.5f, 4, 16.5f);
        path.moveTo(6, 8.5f);
        path.quadTo(8, 12.5f, 11.5f, 15);
        path.moveTo(12.5f, 21);
        path.lineTo(16.5f, 11);
        path.lineTo(20.5f, 21);
        c.drawPath(path, p);
        c.drawLine(14, 17.5f, 19, 17.5f, p);
    }

    private static final RectF REFRESH_ARC = new RectF(4, 4, 20, 20);

    /** 새로 고침 아이콘 (MetroIcons도 같은 모양: 선 끝·꺾인 곳만 Paint 설정대로 다르다). */
    static void drawRefresh(Canvas c, Paint p, Path path) {
        path.reset();
        path.arcTo(REFRESH_ARC, 0, 315, true);
        path.lineTo(20, 8.5f);
        path.moveTo(20, 3.5f);
        path.lineTo(20, 8.5f);
        path.lineTo(15, 8.5f);
        c.drawPath(path, p);
        path.reset();
    }

    /** 한자 변환 아이콘: 한자 字 (갓머리 아래의 子). Metro도 이 모양을 그대로 쓴다. */
    static void drawHanja(Canvas c, Paint p, Path path) {
        c.drawLine(12, 3, 12, 5.8f, p);
        path.moveTo(4, 9.2f);
        path.lineTo(4, 5.8f);
        path.lineTo(20, 5.8f);
        path.lineTo(20, 9.2f);
        path.moveTo(7.8f, 9.8f);
        path.lineTo(16.2f, 9.8f);
        path.lineTo(12, 13);
        path.lineTo(12, 20.5f);
        path.lineTo(9.4f, 20.5f);
        c.drawPath(path, p);
        c.drawLine(4, 15, 20, 15, p);
    }

    /** 이미지 검색 아이콘: 둥근 사진 틀, 그 안의 산 두 봉우리와 해. (Metro는 각진 모양을 따로 그린다: MetroIcons) */
    private static void drawImage(Canvas c, Paint p, Path path) {
        oval.set(3.5f, 5, 20.5f, 19);
        c.drawRoundRect(oval, 2.5f, 2.5f, p);
        path.moveTo(3.5f, 16.5f);
        path.lineTo(9, 11);
        path.lineTo(13.5f, 15.5f);
        path.lineTo(16, 13);
        path.lineTo(20.5f, 17.5f);
        c.drawPath(path, p);
        c.drawCircle(15.5f, 9.3f, 1.4f, p);
    }

    /** 아이콘 칸 안에 굵은 글자 text를 (cx, cy) 가운데에 크기 size(24칸 기준)로 채워 쓴다. Paint의 글자 설정은 되돌려 둔다. */
    private static void drawLabel(Canvas c, Paint p, String text, float cx, float cy, float size) {
        float oldSize = p.getTextSize();
        Paint.Align oldAlign = p.getTextAlign();
        android.graphics.Typeface oldFace = p.getTypeface();
        p.setStyle(Paint.Style.FILL);
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText(text, cx, cy - (fm.ascent + fm.descent) / 2f, p);
        p.setTextSize(oldSize);
        p.setTextAlign(oldAlign);
        p.setTypeface(oldFace);
        p.setStyle(Paint.Style.STROKE);
    }

    /** 톱니바퀴 아이콘의 점: 가운데(12, 12)에서 반지름 r, 위쪽(12시)에서 시계 방향으로 deg도. */
    private static float gearX(float r, float deg) {
        return 12 + r * (float) Math.cos(Math.toRadians(deg - 90));
    }

    private static float gearY(float r, float deg) {
        return 12 + r * (float) Math.sin(Math.toRadians(deg - 90));
    }

    /**
     * @param size 아이콘 한 변 길이(px)
     * @param p    색이 지정된 Paint. 선 굵기·스타일은 이 메서드가 정한다.
     */
    public static void draw(Canvas c, int icon, float cx, float cy, float size, Paint p) {
        // Nothing: 1.5칸 굵기의 가는 단선 아이콘 (Nothing 지침: 24칸에 1.5px 선, 둥근 끝).
        draw(c, icon, cx, cy, size, p, com.alternative_studios.newswipe.ui.Nothing.on ? 1.5f : 1.9f);
    }

    /** @param stroke 선 굵기 (24칸짜리 아이콘 그림 기준. 기본 1.9). */
    public static void draw(Canvas c, int icon, float cx, float cy, float size, Paint p, float stroke) {
        float u = size / 24f;
        c.save();
        c.translate(cx - size / 2f, cy - size / 2f);
        c.scale(u, u);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        path.reset();
        int base = shape(c, icon);
        if (com.alternative_studios.newswipe.ui.Metro.on) {   // Metro UI: Windows Phone 글리프 모양 (MetroIcons)
            MetroIcons.draw(c, base, icon, p);
            c.restore();
            return;
        }
        switch (base) {
            case SHIFT:
            case SHIFT_ON:
            case SHIFT_LOCK:
                path.moveTo(12, 3.5f);
                path.lineTo(20.5f, 12.5f);
                path.lineTo(15.5f, 12.5f);
                path.lineTo(15.5f, 18.5f);
                path.lineTo(8.5f, 18.5f);
                path.lineTo(8.5f, 12.5f);
                path.lineTo(3.5f, 12.5f);
                path.close();
                if (icon != SHIFT) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                if (icon == SHIFT_LOCK) {
                    p.setStyle(Paint.Style.STROKE);
                    c.drawLine(8.5f, 21.5f, 15.5f, 21.5f, p);
                }
                break;
            case DELETE:
                path.moveTo(8, 5);
                path.lineTo(21, 5);
                path.lineTo(21, 19);
                path.lineTo(8, 19);
                path.lineTo(2.5f, 12);
                path.close();
                c.drawPath(path, p);
                c.drawLine(11.5f, 9, 17, 15, p);
                c.drawLine(17, 9, 11.5f, 15, p);
                break;
            case ENTER:
                path.moveTo(19.5f, 5);
                path.lineTo(19.5f, 13);
                path.lineTo(5, 13);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(9, 8.5f);
                path.lineTo(4.5f, 13);
                path.lineTo(9, 17.5f);
                c.drawPath(path, p);
                break;
            case SEND:
                path.moveTo(3.5f, 4.5f);
                path.lineTo(21, 12);
                path.lineTo(3.5f, 19.5f);
                path.lineTo(6.5f, 12);
                path.close();
                c.drawPath(path, p);
                c.drawLine(6.5f, 12, 12, 12, p);
                break;
            case NEXT:
                c.drawLine(4, 12, 19, 12, p);
                path.moveTo(13.5f, 6.5f);
                path.lineTo(19.5f, 12);
                path.lineTo(13.5f, 17.5f);
                c.drawPath(path, p);
                break;
            case DONE:
                path.moveTo(4.5f, 12.5f);
                path.lineTo(9.5f, 17.5f);
                path.lineTo(19.5f, 6.5f);
                c.drawPath(path, p);
                break;
            case GLOBE:
                c.drawCircle(12, 12, 9, p);
                oval.set(7.8f, 3, 16.2f, 21);
                c.drawOval(oval, p);
                c.drawLine(3, 12, 21, 12, p);
                c.drawLine(12, 3, 12, 21, p);
                break;
            case EMOJI:
                c.drawCircle(12, 12, 9, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(9, 10, 1.2f, p);
                c.drawCircle(15, 10, 1.2f, p);
                p.setStyle(Paint.Style.STROKE);
                oval.set(7.5f, 9, 16.5f, 17);
                c.drawArc(oval, 20, 140, false, p);
                break;
            case CLIPBOARD:
                oval.set(5, 5, 19, 21);
                c.drawRoundRect(oval, 2, 2, p);
                // 클립은 속을 채워서, 그 밑을 지나가는 판의 윗변이 비쳐 보이지 않게 한다.
                oval.set(9, 3, 15, 7);
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawRoundRect(oval, 1, 1, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(8.5f, 12, 15.5f, 12, p);
                c.drawLine(8.5f, 16, 13.5f, 16, p);
                break;
            case MIC:
                oval.set(9, 3, 15, 15);
                c.drawRoundRect(oval, 3, 3, p);
                oval.set(5.5f, 6.5f, 18.5f, 17.5f);
                c.drawArc(oval, 0, 180, false, p);
                c.drawLine(12, 17.5f, 12, 21, p);
                break;
            case SETTINGS: {
                // 톱니바퀴: 톱니 8개를 한 붓으로 잇고(톱니 끝·골은 원호), 가운데에 구멍.
                float outer = 9.6f, inner = 7.4f, halfTop = 10f, halfBase = 15f;
                path.moveTo(gearX(inner, -halfBase), gearY(inner, -halfBase));
                for (int i = 0; i < 8; i++) {
                    float mid = 45f * i;   // 이 톱니의 가운데 각도
                    path.lineTo(gearX(outer, mid - halfTop), gearY(outer, mid - halfTop));
                    oval.set(12 - outer, 12 - outer, 12 + outer, 12 + outer);
                    path.arcTo(oval, mid - halfTop - 90, 2 * halfTop, false);
                    path.lineTo(gearX(inner, mid + halfBase), gearY(inner, mid + halfBase));
                    oval.set(12 - inner, 12 - inner, 12 + inner, 12 + inner);
                    path.arcTo(oval, mid + halfBase - 90, 45 - 2 * halfBase, false);
                }
                path.close();
                c.drawPath(path, p);
                c.drawCircle(12, 12, 3.1f, p);
                break;
            }
            case HIDE:
                path.moveTo(6, 9.5f);
                path.lineTo(12, 15.5f);
                path.lineTo(18, 9.5f);
                c.drawPath(path, p);
                break;
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 6, p);
                c.drawLine(15, 15, 20.5f, 20.5f, p);
                break;
            case BACK:
                c.drawLine(5, 12, 20, 12, p);
                path.moveTo(10.5f, 6.5f);
                path.lineTo(5, 12);
                path.lineTo(10.5f, 17.5f);
                c.drawPath(path, p);
                break;
            case PIN:
            case PIN_FILLED:
                path.moveTo(9, 3.5f);
                path.lineTo(15, 3.5f);
                path.lineTo(14, 10);
                path.lineTo(17.5f, 14);
                path.lineTo(6.5f, 14);
                path.lineTo(10, 10);
                path.close();
                if (icon == PIN_FILLED) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(12, 14, 12, 21, p);
                break;
            case CLOSE:
                c.drawLine(6, 6, 18, 18, p);
                c.drawLine(18, 6, 6, 18, p);
                break;
            case TRASH:
                c.drawLine(4, 7, 20, 7, p);
                path.moveTo(9, 7);
                path.lineTo(9, 4.5f);
                path.lineTo(15, 4.5f);
                path.lineTo(15, 7);
                c.drawPath(path, p);
                path.reset();
                path.moveTo(6, 7);
                path.lineTo(7, 19.5f);
                path.lineTo(17, 19.5f);
                path.lineTo(18, 7);
                c.drawPath(path, p);
                c.drawLine(10, 11, 10, 16, p);
                c.drawLine(14, 11, 14, 16, p);
                break;
            case RECENT:
                c.drawCircle(12, 12, 9, p);
                path.moveTo(12, 7);
                path.lineTo(12, 12);
                path.lineTo(15.5f, 14);
                c.drawPath(path, p);
                break;
            case UNDO:
                // 화살촉(왼쪽)과, 거기서 오른쪽으로 갔다가 아래로 돌아오는 꼬리.
                // 다른 아이콘과 크기가 맞도록 (5.5~18.5, 6~18)의 칸 가운데(12, 12)에 놓는다.
                path.moveTo(9.5f, 6);
                path.lineTo(5.5f, 10);
                path.lineTo(9.5f, 14);
                path.moveTo(5.5f, 10);
                path.lineTo(13.5f, 10);
                path.cubicTo(16.3f, 10, 18.5f, 11.8f, 18.5f, 14);
                path.cubicTo(18.5f, 16.2f, 16.3f, 18, 13.5f, 18);
                path.lineTo(9.5f, 18);
                c.drawPath(path, p);
                break;
            case MENU_KEYBOARD:
                oval.set(2, 5.5f, 22, 18.5f);
                c.drawRoundRect(oval, 2.5f, 2.5f, p);
                p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 5; i++) c.drawCircle(5.5f + i * 3.25f, 9, 0.9f, p);      // 윗줄 키
                for (int i = 0; i < 4; i++) c.drawCircle(7.1f + i * 3.25f, 12, 0.9f, p);     // 가운뎃줄 키 (반 칸 어긋나게)
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(8, 15.3f, 16, 15.3f, p);                                          // 스페이스바
                break;
            case MENU_TOOLBAR:
                // 긴 띠(도구 막대) 안에 버튼 셋
                oval.set(2, 7.5f, 22, 16.5f);
                c.drawRoundRect(oval, 2.5f, 2.5f, p);
                p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 3; i++) c.drawCircle(7 + i * 5, 12, 1.4f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case MENU_NUMBER_ROW:
                // 1·2·3을 다른 아이콘과 같은 굵기의 선으로 그린다 (글꼴 글자는 얇아 보인다)
                path.moveTo(3.4f, 9.3f);           // 1
                path.lineTo(5.2f, 7.5f);
                path.lineTo(5.2f, 16.5f);
                path.moveTo(8.1f, 9.9f);           // 2
                path.cubicTo(8.1f, 8.5f, 9.1f, 7.5f, 10.35f, 7.5f);
                path.cubicTo(11.6f, 7.5f, 12.6f, 8.5f, 12.6f, 9.8f);
                path.cubicTo(12.6f, 11, 12, 11.8f, 11.2f, 12.6f);
                path.lineTo(8.1f, 16.5f);
                path.lineTo(12.7f, 16.5f);
                path.moveTo(15.7f, 9);             // 3
                path.cubicTo(16.1f, 8, 16.9f, 7.5f, 17.8f, 7.5f);
                path.cubicTo(19.1f, 7.5f, 20, 8.4f, 20, 9.6f);
                path.cubicTo(20, 10.9f, 19, 11.8f, 17.6f, 11.8f);
                path.cubicTo(19.3f, 11.8f, 20.3f, 12.8f, 20.3f, 14.2f);
                path.cubicTo(20.3f, 15.6f, 19.2f, 16.5f, 17.8f, 16.5f);
                path.cubicTo(16.8f, 16.5f, 15.9f, 16, 15.5f, 15);
                c.drawPath(path, p);
                break;
            case MENU_LETTER_KEY:
                // 키 하나(둥근 네모)에 ㄱ (영어 화면은 A)
                oval.set(3.5f, 3.5f, 20.5f, 20.5f);
                c.drawRoundRect(oval, 3, 3, p);
                if (com.alternative_studios.newswipe.L.ko()) {
                    // ㄱ은 글꼴의 낱자모가 작게 그려져서 선으로 직접 그린다
                    path.moveTo(8.5f, 8.5f);
                    path.lineTo(15.5f, 8.5f);
                    path.lineTo(15.5f, 15);
                    c.drawPath(path, p);
                } else {
                    drawLabel(c, p, "A", 12, 12, 11);
                }
                break;
            case MENU_FUNCTION_KEY:
                // 키 하나(둥근 네모)에 엔터 화살표
                oval.set(3.5f, 3.5f, 20.5f, 20.5f);
                c.drawRoundRect(oval, 3, 3, p);
                path.moveTo(16, 8);
                path.lineTo(16, 13.5f);
                path.lineTo(8, 13.5f);
                path.moveTo(10.5f, 11);
                path.lineTo(8, 13.5f);
                path.lineTo(10.5f, 16);
                c.drawPath(path, p);
                break;
            case KEYBOARD_HIDE:
            case KEYBOARD_SHOW:
                // MENU_KEYBOARD를 위로 줄여 올리고, 아래에 꺾쇠.
                oval.set(2, 2.5f, 22, 14);
                c.drawRoundRect(oval, 2.3f, 2.3f, p);
                p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 5; i++) c.drawCircle(5.5f + i * 3.25f, 5.6f, 0.85f, p);
                for (int i = 0; i < 4; i++) c.drawCircle(7.1f + i * 3.25f, 8.3f, 0.85f, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(8, 11.2f, 16, 11.2f, p);
                path.reset();
                if (base == KEYBOARD_HIDE) {
                    path.moveTo(8, 17.3f);
                    path.lineTo(12, 21.3f);
                    path.lineTo(16, 17.3f);
                } else {
                    path.moveTo(8, 21.3f);
                    path.lineTo(12, 17.3f);
                    path.lineTo(16, 21.3f);
                }
                c.drawPath(path, p);
                break;
            case ONE_HAND:
                // 휴대폰 화면 아래 왼쪽에 작게 몰린 자판(점 네 개)과, 오른쪽의 빈 곳.
                oval.set(5, 2.5f, 19, 21.5f);
                c.drawRoundRect(oval, 2.6f, 2.6f, p);
                p.setStyle(Paint.Style.FILL);
                for (int r = 0; r < 2; r++) {
                    for (int col = 0; col < 2; col++) {
                        oval.set(7.6f + col * 3.6f, 12.4f + r * 3.6f, 10.2f + col * 3.6f, 15f + r * 3.6f);
                        c.drawRoundRect(oval, 0.7f, 0.7f, p);
                    }
                }
                p.setStyle(Paint.Style.STROKE);
                break;
            case EXPAND:
                // 가운데에서 오른쪽 위·왼쪽 아래로 펼치는 두 화살표.
                c.drawLine(13.5f, 10.5f, 19.5f, 4.5f, p);
                path.moveTo(14, 4.5f);
                path.lineTo(19.5f, 4.5f);
                path.lineTo(19.5f, 10);
                c.drawPath(path, p);
                c.drawLine(10.5f, 13.5f, 4.5f, 19.5f, p);
                path.reset();
                path.moveTo(4.5f, 14);
                path.lineTo(4.5f, 19.5f);
                path.lineTo(10, 19.5f);
                c.drawPath(path, p);
                break;
            case MENU_THEME:
                // 화가의 팔레트: 오른쪽 아래가 움푹 들어간 둥근 판, 엄지 구멍, 물감 자리
                path.moveTo(12, 3);
                path.cubicTo(6.5f, 3, 3, 7, 3, 12);
                path.cubicTo(3, 17, 7, 21, 12, 21);
                path.cubicTo(13.6f, 21, 14.6f, 20, 14.6f, 18.6f);
                path.cubicTo(14.6f, 17, 15.8f, 16, 17.2f, 16);
                path.cubicTo(19.5f, 16, 21, 14.5f, 21, 12);
                path.cubicTo(21, 7, 17, 3, 12, 3);
                path.close();
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(6.9f, 10.2f, 1.35f, p);
                c.drawCircle(9.8f, 7.2f, 1.35f, p);
                c.drawCircle(14.4f, 6.9f, 1.35f, p);
                c.drawCircle(17.2f, 10.3f, 1.35f, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawCircle(8.6f, 15, 2, p);      // 엄지 구멍
                break;
            case MENU_MOVE:
                c.drawLine(12, 3.5f, 12, 20.5f, p);
                c.drawLine(3.5f, 12, 20.5f, 12, p);
                path.moveTo(9.6f, 6);   // 위
                path.lineTo(12, 3.5f);
                path.lineTo(14.4f, 6);
                path.moveTo(9.6f, 18);  // 아래
                path.lineTo(12, 20.5f);
                path.lineTo(14.4f, 18);
                path.moveTo(6, 9.6f);   // 왼쪽
                path.lineTo(3.5f, 12);
                path.lineTo(6, 14.4f);
                path.moveTo(18, 9.6f);  // 오른쪽
                path.lineTo(20.5f, 12);
                path.lineTo(18, 14.4f);
                c.drawPath(path, p);
                break;
            case MENU_WORDS:
                oval.set(6.5f, 3.5f, 17.5f, 14.5f);
                c.drawArc(oval, 125, 290, false, p);
                path.moveTo(8.85f, 13.5f);
                path.lineTo(9.6f, 16.5f);
                path.lineTo(14.4f, 16.5f);
                path.lineTo(15.15f, 13.5f);
                c.drawPath(path, p);
                c.drawLine(10, 19.3f, 14, 19.3f, p);
                break;
            case MENU_SOUND:
                path.moveTo(3.5f, 9.5f);
                path.lineTo(7.5f, 9.5f);
                path.lineTo(12, 5.5f);
                path.lineTo(12, 18.5f);
                path.lineTo(7.5f, 14.5f);
                path.lineTo(3.5f, 14.5f);
                path.close();
                c.drawPath(path, p);
                oval.set(7.5f, 7.5f, 16.5f, 16.5f);
                c.drawArc(oval, -45, 90, false, p);
                oval.set(4, 4, 20, 20);
                c.drawArc(oval, -40, 80, false, p);
                break;
            case MENU_INFO:
                c.drawCircle(12, 12, 9, p);
                c.drawLine(12, 11, 12, 16.5f, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 7.8f, 1.15f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case EXPORT:
            case IMPORT:
                // 백업 및 복원 메뉴 아이콘과 같은 받침에, 가운데 화살표 하나 (내보내기 = 위로, 가져오기 = 아래로).
                path.moveTo(4, 15);
                path.lineTo(4, 20);
                path.lineTo(20, 20);
                path.lineTo(20, 15);
                path.moveTo(12, 4);
                path.lineTo(12, 15);
                if (icon == EXPORT) {
                    path.moveTo(8, 8);
                    path.lineTo(12, 4);
                    path.lineTo(16, 8);
                } else {
                    path.moveTo(8, 11);
                    path.lineTo(12, 15);
                    path.lineTo(16, 11);
                }
                c.drawPath(path, p);
                break;
            case MENU_GLIDE:
                // 왼쪽 아래에서 시작해 한 번 꺾였다가 오른쪽 위로 올라가는 자취, 그 끝에 손가락 점.
                path.moveTo(4, 18.5f);
                path.cubicTo(6, 9, 10, 8, 11.5f, 13);
                path.cubicTo(13, 18, 16.5f, 15, 18, 8.5f);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(18.5f, 6, 2.2f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case MENU_LAB:
                // 좁은 목 아래로 넓어지는 삼각 플라스크, 입구 테두리와 안에 담긴 액체의 수면.
                path.moveTo(8, 3.5f);
                path.lineTo(16, 3.5f);
                path.moveTo(10, 3.5f);
                path.lineTo(10, 9.5f);
                path.lineTo(4.5f, 19);
                path.quadTo(4, 20.5f, 5.6f, 20.5f);
                path.lineTo(18.4f, 20.5f);
                path.quadTo(20, 20.5f, 19.5f, 19);
                path.lineTo(14, 9.5f);
                path.lineTo(14, 3.5f);
                path.moveTo(7.2f, 14.5f);
                path.lineTo(16.8f, 14.5f);
                c.drawPath(path, p);
                break;
            case REFRESH:
                // 오른쪽(0도)에서 시계 방향으로 315도 돈 원호가 오른쪽 위로 이어지고, 그 끝에 ㄱ자 화살촉 (위에서 내려와 왼쪽으로 꺾인다).
                drawRefresh(c, p, path);
                break;
            case MENU_BACKUP:
                // 받침 위에 나란히 선 위쪽 화살표(내보내기)와 아래쪽 화살표(가져오기).
                // 두 화살표는 가운데(x=12)를 기준으로 좌우 대칭이고 길이가 같으며, 받침에 닿지 않는다.
                path.moveTo(4, 15);
                path.lineTo(4, 20);
                path.lineTo(20, 20);
                path.lineTo(20, 15);
                path.moveTo(8.5f, 13);
                path.lineTo(8.5f, 4);
                path.moveTo(5.75f, 6.75f);
                path.lineTo(8.5f, 4);
                path.lineTo(11.25f, 6.75f);
                path.moveTo(15.5f, 4);
                path.lineTo(15.5f, 13);
                path.moveTo(12.75f, 10.25f);
                path.lineTo(15.5f, 13);
                path.lineTo(18.25f, 10.25f);
                c.drawPath(path, p);
                break;
            case CUT:
                // 가위: 아래쪽 두 손잡이(원)에서 올라간 날이 가운데에서 엇갈린다.
                c.drawCircle(7, 17.5f, 3, p);
                c.drawCircle(17, 17.5f, 3, p);
                c.drawLine(8.8f, 15.1f, 17, 3.5f, p);
                c.drawLine(15.2f, 15.1f, 7, 3.5f, p);
                break;
            case COPY:
                // 앞장은 온전한 둥근 네모, 뒷장은 앞장에 가리지 않는 왼쪽 위 부분만.
                oval.set(8.5f, 8.5f, 20, 20);
                c.drawRoundRect(oval, 2, 2, p);
                path.moveTo(8.5f, 15.5f);
                path.lineTo(6, 15.5f);
                path.quadTo(4, 15.5f, 4, 13.5f);
                path.lineTo(4, 6);
                path.quadTo(4, 4, 6, 4);
                path.lineTo(13.5f, 4);
                path.quadTo(15.5f, 4, 15.5f, 6);
                path.lineTo(15.5f, 8.5f);
                c.drawPath(path, p);
                break;
            case PASTE:
                // 클립보드(CLIPBOARD와 같은 판과 클립) 안에 아래쪽 화살표.
                oval.set(5, 5, 19, 21);
                c.drawRoundRect(oval, 2, 2, p);
                oval.set(9, 3, 15, 7);
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawRoundRect(oval, 1, 1, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(12, 10, 12, 17, p);
                path.moveTo(9, 14);
                path.lineTo(12, 17);
                path.lineTo(15, 14);
                c.drawPath(path, p);
                break;
            case SELECT_ALL:
                // 네 모서리와 각 변 가운데의 짧은 선으로 그린 점선 테두리, 그 안에 꽉 찬 네모.
                dashedFrame(path);
                c.drawPath(path, p);
                oval.set(8.5f, 8.5f, 15.5f, 15.5f);
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawRoundRect(oval, 1, 1, p);
                break;
            case FLOAT:
                // 휴대폰 화면 가운데에 뜬 작은 자판(점 네 개가 든 둥근 네모)과 그 아래 손잡이.
                oval.set(5, 2.5f, 19, 21.5f);
                c.drawRoundRect(oval, 2.6f, 2.6f, p);
                p.setStyle(Paint.Style.FILL);
                for (int r = 0; r < 2; r++) {
                    for (int col = 0; col < 2; col++) {
                        oval.set(9.2f + col * 3.2f, 8.2f + r * 3.2f, 11.6f + col * 3.2f, 10.6f + r * 3.2f);
                        c.drawRoundRect(oval, 0.6f, 0.6f, p);
                    }
                }
                oval.set(10, 16, 14, 17.2f);
                c.drawRoundRect(oval, 0.6f, 0.6f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case CHEVRON_UP:
                path.moveTo(6, 14.5f);
                path.lineTo(12, 8.5f);
                path.lineTo(18, 14.5f);
                c.drawPath(path, p);
                break;
            case WORD_UP:
                path.moveTo(7, 11);
                path.lineTo(12, 6);
                path.lineTo(17, 11);
                path.moveTo(7, 17);
                path.lineTo(12, 12);
                path.lineTo(17, 17);
                c.drawPath(path, p);
                break;
            case TAB:
                c.drawLine(3.5f, 12, 16.5f, 12, p);
                path.moveTo(12, 7.5f);
                path.lineTo(16.5f, 12);
                path.lineTo(12, 16.5f);
                c.drawPath(path, p);
                c.drawLine(20.5f, 6.5f, 20.5f, 17.5f, p);
                break;
            case TRANSLATE:
                drawTranslate(c, p, path);
                break;
            case IMAGE_SEARCH:
                drawImage(c, p, path);
                break;
            case HANJA:
                drawHanja(c, p, path);
                break;
            case TEXT_EDIT:
                // 가운데의 I자 커서와 양옆으로 옮기는 꺾쇠
                c.drawLine(12, 5, 12, 19, p);
                c.drawLine(9.8f, 5, 14.2f, 5, p);
                c.drawLine(9.8f, 19, 14.2f, 19, p);
                path.moveTo(6.5f, 8.5f);
                path.lineTo(3, 12);
                path.lineTo(6.5f, 15.5f);
                path.moveTo(17.5f, 8.5f);
                path.lineTo(21, 12);
                path.lineTo(17.5f, 15.5f);
                c.drawPath(path, p);
                break;
            default:
                break;
        }
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** 전체 선택 아이콘의 점선 테두리 (24 격자의 4~20 네모: 네 모서리와 각 변 가운데의 짧은 선). */
    static void dashedFrame(Path path) {
        path.moveTo(4, 7);
        path.lineTo(4, 4);
        path.lineTo(7, 4);
        path.moveTo(17, 4);
        path.lineTo(20, 4);
        path.lineTo(20, 7);
        path.moveTo(20, 17);
        path.lineTo(20, 20);
        path.lineTo(17, 20);
        path.moveTo(7, 20);
        path.lineTo(4, 20);
        path.lineTo(4, 17);
        path.moveTo(11, 4);
        path.lineTo(13, 4);
        path.moveTo(20, 11);
        path.lineTo(20, 13);
        path.moveTo(11, 20);
        path.lineTo(13, 20);
        path.moveTo(4, 11);
        path.lineTo(4, 13);
    }
}
