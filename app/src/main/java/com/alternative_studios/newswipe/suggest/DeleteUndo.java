package com.alternative_studios.newswipe.suggest;

import java.util.ArrayDeque;

/**
 * 한 번에 많이 지운 글을 기억해 두었다가 '되돌리기' 칩으로 다시 넣게 한다. 앱의 실행 취소(Ctrl+Z)에 기대지 않는다.
 *
 * <p>커서가 지운 자리를 떠나면 기억을 버린다. 다만 지운 직후에는 지우기 전이나 도중의 커서 소식이 늦게 올 수 있어,
 * 지운 자리의 소식이 올 때까지 {@link #SETTLE_MS} 동안은 다른 자리의 소식을 기다려 본다.
 */
public final class DeleteUndo {
    /** 이만큼(글자 수) 이상 지웠을 때만 기억한다. */
    public static final int MIN_CHARS = 10;
    /** 이보다 길면 입력 연결로 한 번에 다시 넣기 어려워 기억하지 않는다 (UTF-16 단위). */
    public static final int MAX_LENGTH = 100_000;
    public static final long SETTLE_MS = 500;

    /**
     * 커서 앞·뒤에서 지운 글 (before가 null이면 기억한 것이 없다). 커서 앞 글은 before의 beforeFrom부터다: 한 글자씩 지울 때마다
     * 새 글을 만들지 않으려고, 읽어 둔 글과 시작 자리만 기억한다. beforeIsRun이면 before 대신 runParts를 이은 글이다.
     */
    private String before, after;
    private int beforeFrom;
    private boolean beforeIsRun;
    private String inserted = "";   // 선택한 글을 지우며 그 자리에 대신 들어간 글 (지우기만 했으면 빈 글)
    private int pos;                // 지운 뒤의 커서 위치 (모르면 -1)
    private long at;
    private boolean echoed;         // 지운 자리의 커서 소식이 왔다
    private boolean strayed;        // 기다리는 동안 마지막으로 온 소식이 다른 자리였다

    /** 지우기 키를 누르고 있는 동안 이어서 지운 글. 나중에 지운(앞쪽) 글이 앞에 온다. 너무 길어지면 비우고 길이만 센다. */
    private final ArrayDeque<String> runParts = new ArrayDeque<>();
    private int runLength;
    private int runPos = -1;

    /** 한 글자씩 이어서 지우기 시작할 때 읽어 둘 커서 앞 글의 길이. */
    public static final int HOLD_KEEP = 10_000;
    /** 마지막으로 지우기 키를 보낸 뒤 이 시간 안에 온 커서 소식은 그 키의 결과로 본다. */
    static final long HOLD_ECHO_MS = 300;
    private String holdText;        // 누르기 시작할 때 커서 앞의 글 (null이면 따라가는 중이 아니다)
    private int holdEnd, holdPos;   // 그때의 커서 위치와, 지금까지 지워진 자리
    private long holdAt;

    public boolean active() {
        return before != null;
    }

    public String before() {
        settleBefore();
        return before;
    }

    /** 자리나 조각으로만 기억하던 글을 온전한 글로 만든다. */
    private void settleBefore() {
        if (before == null) return;
        if (beforeIsRun) before = joinRun();
        else if (beforeFrom > 0) before = before.substring(beforeFrom);
        beforeIsRun = false;
        beforeFrom = 0;
    }

    private String joinRun() {
        StringBuilder sb = new StringBuilder(runLength);
        for (String s : runParts) sb.append(s);
        return sb.toString();
    }

    public String after() {
        return after;
    }

    /** 되돌릴 때 먼저 지울 글: 선택한 글 대신 들어간 글 (없으면 빈 글). */
    public String inserted() {
        return inserted;
    }

    /**
     * 선택한 글 위에 입력해 그 글이 inserted로 바뀌었다.
     * @param cursor 바뀐 뒤의 커서 위치, 곧 inserted의 끝 (모르면 음수)
     */
    public void replaced(String text, String inserted, int cursor, long now) {
        deleted(text, "", cursor, now);
        if (active()) this.inserted = inserted;
    }

    /** 커서가 지운 자리를 떠났다: 칩의 글도, 이어서 모으던 글도 버린다 (떨어진 자리의 글이 이어 붙지 않게). */
    private void leave() {
        clear();
        endRun();
    }

    /** 이어서 지우던 것이 끝났다 (새로 키를 눌렀다, 입력했다, 손을 떼고 시간이 지났다 등): 모으던 글을 놓는다. 칩의 글은 그대로다. */
    public void endRun() {
        if (beforeIsRun) settleBefore();   // 칩의 글은 남는다
        runParts.clear();
        runLength = 0;
        runPos = -1;
        holdText = null;
    }

    /**
     * 지우기 키를 누르고 있어 한 글자씩 지우기 시작한다 (첫 글자를 지우기 전에 부른다). 키를 받은 앱이 얼마나 지웠는지는
     * 커서 소식으로만 알 수 있으므로, 처음의 글을 기억해 두고 커서가 물러난 만큼을 지운 글로 본다.
     * @param text 커서 앞의 글 (선택 영역이 있으면 그것까지)
     * @param end text가 끝나는 위치
     */
    public void startHold(String text, int end) {
        holdText = text;
        holdEnd = holdPos = end;
    }

    /** 한 글자씩 이어서 지우는 것을 따라가는 중인지. */
    public boolean holding() {
        return holdText != null;
    }

    /** 이어서 지우는 글을 붙잡고 있는지 (다 끝났으면 놓아야 한다). */
    boolean holdsRun() {
        return holdText != null || runLength > 0;
    }

    /** 누르고 있는 동안 지우기 키를 한 번 보냈다. */
    public void holdTick(long now) {
        holdAt = now;
    }

    /** 누르고 있는 동안의 커서 소식. 지우기의 결과로 보아 처리했으면 true. */
    private boolean followHold(int start, int end, long now) {
        if (holdText == null) return false;
        if (now - holdAt >= HOLD_ECHO_MS) {   // 손을 뗀 뒤 커서를 옮긴 것이다
            holdText = null;
            return false;
        }
        if (start != end) {   // 지우기 전의 선택 영역 소식이 늦게 왔다 (그 뒤로 소식이 없으면 사용자가 선택한 것이다)
            strayed = true;
            return true;
        }
        int n = holdEnd - start;
        if (start > holdPos || n > holdText.length()) {   // 지우기로는 갈 수 없는 자리거나, 읽어 둔 글보다 많이 지웠다
            leave();
            return true;
        }
        holdPos = start;
        strayed = false;
        if (n == 0) return true;
        remember(holdText, holdText.length() - n, "", start, now);
        echoed = true;
        return true;
    }

    /**
     * 한 번에 지운 글을 기억한다. 짧거나 너무 길면 앞서 기억한 것까지 버린다.
     * @param cursor 지운 뒤의 커서 위치 (모르면 음수)
     */
    public void deleted(String before, String after, int cursor, long now) {
        remember(before, 0, after, cursor, now);
    }

    /** 커서 앞에서 지운 글이 text의 from부터인 {@link #deleted}. */
    private void remember(String text, int from, String after, int cursor, long now) {
        int length = text.length() - from + after.length();
        // 두 배가 넘으면 이모지뿐이어도 글자 수가 모자라지 않으므로 세지 않는다.
        boolean few = length < MIN_CHARS * 2
                && text.codePointCount(from, text.length()) + after.codePointCount(0, after.length()) < MIN_CHARS;
        if (few || length > MAX_LENGTH) {
            clear();
            return;
        }
        set(text, from, false, after, cursor, now);
    }

    private void set(String text, int from, boolean isRun, String after, int cursor, long now) {
        before = text;
        beforeFrom = from;
        beforeIsRun = isRun;
        this.after = after;
        inserted = "";
        pos = Math.max(-1, cursor);
        at = now;
        echoed = false;
        strayed = false;
    }

    /** 키를 누르고 있는 동안 커서 앞 글을 이어서 지웠다: 그동안 지운 글을 모두 한 번에 지운 것으로 본다. */
    public void deletedInRun(String text, int cursor, long now) {
        // 이어서 지울 때는 앱의 커서 소식이 늦을 수 있어, 앞서 지운 자리에서 직접 센다.
        runPos = runLength > 0 && runPos >= 0 ? Math.max(-1, runPos - text.length()) : cursor;
        if (runLength <= MAX_LENGTH) {
            runLength += text.length();
            if (runLength <= MAX_LENGTH) runParts.addFirst(text);
            else runParts.clear();   // 되돌릴 수 없는 길이다: 글은 놓고 넘었다는 것만 기억한다
        }
        if (runLength > MAX_LENGTH) {
            clear();
        } else if (runLength < MIN_CHARS * 2) {
            deleted(joinRun(), "", runPos, now);
        } else {
            set("", 0, true, "", runPos, now);
        }
    }

    public void clear() {
        before = after = null;
        beforeFrom = 0;
        beforeIsRun = false;
        inserted = "";
    }

    /**
     * 앱이 알려 준 커서 위치. 커서가 지운 자리를 떠났으면 기억을 버리고 true.
     * 한 글자씩 이어서 지우는 중이면 지운 글을 새로 기억하거나 버릴 수도 있다 ({@link #active}로 확인한다).
     */
    public boolean onSelection(int start, int end, long now) {
        if (start < 0 || end < 0) return false;   // 앱이 위치를 모른다
        if (followHold(start, end, now)) return false;
        if (!active()) return false;
        if (pos < 0 && start == end) pos = start;   // 자리를 모르고 지웠다: 처음 알려 준 자리를 기준으로 삼는다
        if (start == pos && end == pos) {
            echoed = true;
            strayed = false;
            return false;
        }
        if (!echoed && now - at < SETTLE_MS) {
            strayed = true;
            return false;
        }
        leave();
        return true;
    }

    /**
     * 마지막으로 지운 뒤 {@link #SETTLE_MS}가 지났다: 한 글자씩 지우는 것을 따라가려고 읽어 둔 글을 놓는다.
     * 마지막 소식이 다른 자리였으면 기억을 버리고 true.
     */
    public boolean settle() {
        holdText = null;
        settleBefore();   // 읽어 둔 글을 통째로 붙잡지 않고 지운 만큼만 남긴다
        if (!active() || !strayed) return false;
        leave();
        return true;
    }
}
