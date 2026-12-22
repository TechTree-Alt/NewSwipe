package com.alternative_studios.newswipe.suggest;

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

    private String before, after;   // 커서 앞·뒤에서 지운 글 (before가 null이면 기억한 것이 없다)
    private int pos;                // 지운 뒤의 커서 위치 (모르면 -1)
    private long at;
    private boolean echoed;         // 지운 자리의 커서 소식이 왔다
    private boolean strayed;        // 기다리는 동안 마지막으로 온 소식이 다른 자리였다

    private String run = "";        // 지우기 키를 누르고 있는 동안 이어서 지운 글
    private int runPos = -1;

    public boolean active() {
        return before != null;
    }

    public String before() {
        return before;
    }

    public String after() {
        return after;
    }

    /** 새로 키를 눌렀다: 이어서 지운 글을 처음부터 다시 모은다. */
    public void startRun() {
        run = "";
        runPos = -1;
    }

    /**
     * 한 번에 지운 글을 기억한다. 짧거나 너무 길면 앞서 기억한 것까지 버린다.
     * @param cursor 지운 뒤의 커서 위치 (모르면 음수)
     */
    public void deleted(String before, String after, int cursor, long now) {
        int length = before.length() + after.length();
        int chars = before.codePointCount(0, before.length()) + after.codePointCount(0, after.length());
        if (chars < MIN_CHARS || length > MAX_LENGTH) {
            clear();
            return;
        }
        this.before = before;
        this.after = after;
        pos = Math.max(-1, cursor);
        at = now;
        echoed = false;
        strayed = false;
    }

    /** 키를 누르고 있는 동안 커서 앞 글을 이어서 지웠다: 그동안 지운 글을 모두 한 번에 지운 것으로 본다. */
    public void deletedInRun(String text, int cursor, long now) {
        // 이어서 지울 때는 앱의 커서 소식이 늦을 수 있어, 앞서 지운 자리에서 직접 센다.
        runPos = !run.isEmpty() && runPos >= 0 ? Math.max(-1, runPos - text.length()) : cursor;
        if (run.length() <= MAX_LENGTH) run = text + run;
        deleted(run, "", runPos, now);
    }

    public void clear() {
        before = after = null;
    }

    /** 앱이 알려 준 커서 위치. 커서가 지운 자리를 떠났으면 기억을 버리고 true. */
    public boolean onSelection(int start, int end, long now) {
        if (!active() || start < 0 || end < 0) return false;   // 음수: 앱이 위치를 모른다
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
        clear();
        return true;
    }

    /** 지운 뒤 {@link #SETTLE_MS}가 지났다. 마지막 소식이 다른 자리였으면 기억을 버리고 true. */
    public boolean settle() {
        if (!active() || !strayed) return false;
        clear();
        return true;
    }
}
