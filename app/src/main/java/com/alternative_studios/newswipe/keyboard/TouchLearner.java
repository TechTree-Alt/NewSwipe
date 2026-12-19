package com.alternative_studios.newswipe.keyboard;

import com.alternative_studios.newswipe.suggest.TypoModel;

import java.util.ArrayList;

/**
 * 입력 흐름에서 '어느 키를 노렸는지'를 알아내 {@link TouchModel}에 알려 준다 (실험실 '적응형 인식 범위').
 *
 * <p>글자 키
 * <ul>
 *   <li>확정한 단어: ⌫ 없이 친 단어를 띄어쓰기·엔터 등으로 끝냈고 자동 수정도 없었다 → 각 터치는 판정된 키 (비중 1).</li>
 *   <li>⌫로 고쳐 치기: A로 판정 → ⌫ 한 번 → 곧바로 A의 이웃 B → 첫 터치는 B를 노렸다 (비중 3). 첫 터치가 A와 B의
 *       경계 근처였을 때만 믿는다. B가 스페이스바 같은 기능키여도 같다.</li>
 *   <li>자동 수정·추천 선택: 친 글자와 고친 단어가 이웃 키 글자 하나만 다르면 그 터치는 고친 쪽 키 (비중 2).
 *       자동 수정을 ⌫로 되돌리면 친 그대로가 맞았다.</li>
 * </ul>
 * 기능키
 * <ul>
 *   <li>스페이스바·엔터: 바로 ⌫로 지우고 이웃 글자 키를 쳤으면 그 글자를 노렸다. 지우지 않았으면 맞게 누른 것.</li>
 *   <li>⌫: 지운 글자를 곧바로 다시 치고 ⌫의 이웃 키를 쳤으면 ⌫가 아니라 그 키를 노렸다 (실수로 지웠다).
 *       그 밖의 ⌫는 맞게 누른 것.</li>
 *   <li>Shift: 켠 뒤 잠시 후 다시 눌러 끄고 곧바로 이웃 글자 키를 쳤으면 그 글자를 노렸다 (빠르게 두 번은 Caps Lock이라 뺀다).
 *       그 밖의 Shift는 맞게 누른 것.</li>
 *   <li>그 밖의 기능키(자판 바꾸기 등): 누르면 맞게 누른 것으로 본다. 글자를 지운 뒤 누른 기능키는 위의 '고쳐 치기'처럼 배운다.</li>
 * </ul>
 * 밀기({@link #swipe}): 시작 키를 고쳐 다시 민 것은 위처럼 배우고, 같은 키를 다른 방향으로 다시 밀거나 누르기·밀기를 바꿔 친
 * 것으로 밀기 판정 비율과 미는 거리를 조금씩 고친다.
 *
 * <p>터치 기록은 지금 단어와 바로 앞 단어 것만 메모리에 둔다 (파일에는 남기지 않는다). 화면 스레드에서만 쓴다.
 */
public final class TouchLearner {
    static final float W_CONFIRMED = 1f, W_CORRECTED = 2f, W_RETYPED = 3f;
    /** ⌫ 뒤 이만큼 안에 다시 쳐야 고쳐 친 것으로 본다. */
    static final long RETYPE_MS = 1500;
    /** Shift를 이보다 빨리 두 번 누르면 Caps Lock (입력기와 같은 값), 이보다 늦게 다시 누르면 끈 것으로 본다. */
    static final long SHIFT_DOUBLE_MS = 350, SHIFT_UNDO_MS = 2000;
    /** 한 단어에서 기억하는 터치 수. */
    static final int MAX_RECORDS = 48;

    /** 기록 종류: 글자 키 누르기, 글자 키 밀기, 키가 아닌 방법으로 넣은 글자, 기능키 누르기. */
    static final int TAP = 0, SWIPE = 1, OTHER = 2, FN = 3;

    static final class Record {
        int kind;
        TouchModel.Board board;
        TouchGeometry geo;
        String profile;
        int idx;
        float x, y, u, v;
        String out;
        long time;
        /** 누르기: 손가락이 움직인 가장 먼 거리 (px). 밀기: 민 방향과 움직임. */
        float move;
        int dir;
        float dx, dy;
        /** 그때의 미는 거리와 판정 비율 (보정 뒤). */
        float threshold, ratio;
        /** 기능키: 글자를 넣는 키인지 (스페이스바·엔터: ⌫로 지울 수 있다). */
        boolean textual;
        /** ⌫ 기록: 그 ⌫가 지운 기록의 키 (없으면 -1), 지운 글자를 다시 쳤는지. */
        int removedIdx = -1;
        boolean restored;
    }

    private final TouchModel model;
    private boolean enabled, tuneSwipes;
    private final ArrayList<Record> word = new ArrayList<>();
    private ArrayList<Record> lastWord;
    private String lastTyped, lastCorrected;
    private String pendingTyped, pendingCorrected;
    private boolean undoNoted;
    /** 방금 ⌫로 지운 기록 (⌫를 한 번만 눌렀을 때). */
    private Record deleted;
    private long deletedTime;
    private int deleteRun;
    /** 아직 맞았는지 모르는 기능키 누르기 (다음 일을 보고 정한다). */
    private Record pendingFn;
    /** 아직 맞았는지 모르는 ⌫ 누르기. */
    private Record pendingDelete;
    /** 아직 맞았는지 모르는 Shift 누르기, 그리고 다시 눌러 끈 Shift (다음 글자를 보고 정한다). */
    private Record pendingShift, undoneShift;
    private final float[] rel = new float[2];

    public TouchLearner(TouchModel model) {
        this.model = model;
    }

    /** 배울지 (실험실 기능을 켰고 비밀번호·학습 금지 칸이 아닐 때), 밀기 판정도 고칠지. 끄면 기록을 버린다. */
    public void setEnabled(boolean on, boolean swipes) {
        if (!on) reset();
        enabled = on;
        tuneSwipes = swipes;
    }

    public boolean enabled() {
        return enabled;
    }

    /** 기록을 모두 버린다 (커서를 옮기는 등 입력 흐름이 끊겼다). */
    public void reset() {
        word.clear();
        lastWord = null;
        lastTyped = lastCorrected = null;
        pendingTyped = pendingCorrected = null;
        undoNoted = false;
        deleted = null;
        deleteRun = 0;
        pendingFn = pendingDelete = pendingShift = undoneShift = null;
    }

    // ---------------------------------------------------------------- 키보드 뷰가 알려 주는 것

    /** 글자 키 idx를 눌렀다 (x, y는 닿은 자리, move는 움직인 가장 먼 거리, threshold는 그때의 미는 거리). */
    public void tap(TouchModel.Board board, TouchGeometry geo, String profile, int idx, float x, float y, float move,
                    float threshold, long now) {
        if (!enabled || geo == null || idx < 0 || idx >= geo.count) return;
        if (settle() && !letter(geo.output[idx])) {
            // 이 문장 부호가 자동 수정을 일으켰다: 수정과 한 묶음이라 (⌫ 한 번에 함께 되돌려진다) 따로 기록하지 않는다.
            resolvePending();
            deleted = null;
            deleteRun = 0;
            return;
        }
        resolveFn();
        resolveShiftBefore(geo, idx, x, y, now);
        boolean deleteRelabeled = resolveDeleteOnTap(geo, idx, now);
        Record r = record(TAP, board, geo, profile, idx, x, y, now);
        r.move = move;
        r.threshold = threshold;
        Record d = retypeTarget(geo, now);
        if (d != null && !deleteRelabeled) {
            if ((d.kind == TAP || d.kind == FN) && d.idx != idx) relabel(d, idx, W_RETYPED);
            else if (d.kind == SWIPE && d.idx == idx && tuneSwipes && d.move < d.threshold * 1.6f) {
                model.tuneDistance(d.profile, true);   // 밀었다가 지우고 같은 키를 눌렀다: 미는 거리가 너무 짧다
            }
        }
        push(r);
    }

    /**
     * 글자 키 idx를 dir로 밀어 글자를 넣었다. (dx, dy)는 움직임, length는 민 방향으로 간 거리, threshold·ratio는 그때의
     * 미는 거리와 그 방향(위·아래일 때)의 판정 비율.
     */
    public void swipe(TouchModel.Board board, TouchGeometry geo, String profile, int idx, float x, float y, int dir,
                      float dx, float dy, float length, float threshold, float ratio, long now) {
        if (!enabled || geo == null || idx < 0 || idx >= geo.count) return;
        settle();
        resolvePending();
        Record r = record(SWIPE, board, geo, profile, idx, x, y, now);
        r.dir = dir;
        r.dx = dx;
        r.dy = dy;
        r.move = length;
        r.threshold = threshold;
        r.ratio = ratio;
        Record d = retypeTarget(geo, now);
        if (d != null) {
            if (d.kind == SWIPE && d.idx != idx && d.dir == dir) {
                relabel(d, idx, W_RETYPED);   // 옆 키에서 밀기 시작했었다
            } else if (d.kind == SWIPE && d.idx == idx && d.dir != dir && tuneSwipes) {
                tuneDirection(d, dir, geo);
            } else if (d.kind == TAP && d.idx == idx && tuneSwipes && d.move >= d.threshold * 0.5f) {
                model.tuneDistance(d.profile, false);   // 눌렀다가 지우고 같은 키를 밀었다: 미는 거리가 너무 길다
            }
        }
        push(r);
    }

    /** 글자 키가 아닌 방법(길게 눌러 고르기 등)으로 글자 하나를 넣었다: ⌫와 짝을 맞추려고 자리만 채운다. */
    public void otherChar(long now) {
        if (!enabled) return;
        settle();
        resolvePending();
        Record r = new Record();
        r.kind = OTHER;
        r.time = now;
        deleted = null;
        deleteRun = 0;
        push(r);
    }

    /**
     * 기능키 idx(스페이스바·엔터·자판 바꾸기 등, ⌫·Shift는 따로)를 눌렀다. endsWord면 단어가 끝난다 (Fn 키는 끊지 않는다).
     * textual이면 글자를 넣는 키라 ⌫로 지울 수 있다 (스페이스바·엔터). idx가 -1이면 자리를 모르는 키 (배우지 않는다).
     */
    public void functionTap(TouchModel.Board board, TouchGeometry geo, String profile, int idx, float x, float y,
                            boolean textual, boolean endsWord, long now) {
        if (!enabled) return;
        settle();
        resolvePending();
        Record d = geo == null ? null : retypeTarget(geo, now);
        deleted = null;
        deleteRun = 0;
        if (endsWord) closeWord(null, null);
        if (geo == null || idx < 0 || idx >= geo.count) return;
        if (d != null && d.kind == TAP && d.idx != idx) relabel(d, idx, W_RETYPED);   // 글자를 지우고 이 키를 눌렀다
        Record r = record(FN, board, geo, profile, idx, x, y, now);
        r.textual = textual;
        pendingFn = r;
    }

    /** Shift(또는 Fn) idx를 눌렀다. 단어는 이어진다. */
    public void shiftTap(TouchModel.Board board, TouchGeometry geo, String profile, int idx, float x, float y, long now) {
        if (!enabled || geo == null || idx < 0 || idx >= geo.count) return;
        settle();
        resolveFn();
        resolveDelete(true);
        Record r = record(FN, board, geo, profile, idx, x, y, now);
        Record prev = pendingShift;
        pendingShift = r;
        undoneShift = null;
        if (prev == null) return;
        long gap = now - prev.time;
        if (prev.idx == idx && prev.geo == geo && gap > SHIFT_DOUBLE_MS && gap <= SHIFT_UNDO_MS) {
            // 켰다가 잠시 뒤 다시 눌러 껐다: 앞의 Shift는 실수였을 수 있다 (다음 글자를 보고 정한다). 지금 누른 것은 맞다.
            undoneShift = prev;
            learnAsIs(r);
            pendingShift = null;
        } else {
            learnAsIs(prev);
        }
    }

    /** ⌫를 한 번 눌렀다. idx·x·y는 ⌫ 키의 번호와 닿은 자리 (자리를 모르면 idx -1). */
    public void delete(TouchModel.Board board, TouchGeometry geo, String profile, int idx, float x, float y, long now) {
        if (!enabled) return;
        resolveShift();
        Record del = geo != null && idx >= 0 && idx < geo.count ? record(FN, board, geo, profile, idx, x, y, now) : null;
        if (undoNoted) {
            // 자동 수정을 되돌렸다: 친 그대로가 맞았다. 이 ⌫도 일부러 누른 것이다.
            undoNoted = false;
            lastCorrected = null;
            finishLastWord();
            pendingFn = null;   // 수정과 함께 넣은 띄어쓰기는 되돌리며 사라졌다
            resolveDelete(true);
            if (del != null) learnAsIs(del);
            deleted = null;
            deleteRun = 0;
            return;
        }
        settle();
        resolveDelete(true);   // ⌫를 잇달아 누르면 앞의 ⌫는 일부러 누른 것이다
        deleteRun++;
        Record removed = null;
        if (pendingFn != null && !pendingFn.textual) resolveFn();   // 글자를 넣지 않는 기능키: 맞게 누른 것
        if (pendingFn != null) {
            // 방금 누른 스페이스바·엔터를 지웠다.
            removed = pendingFn;
            pendingFn = null;
            lastWord = null;   // 끝낸 단어로 돌아간다: 그 단어가 맞았는지 모른다
        } else if (!word.isEmpty()) {
            removed = word.remove(word.size() - 1);
        } else {
            lastWord = null;   // 끝낸 단어를 고치는 중: 그 단어가 맞았는지 모른다
        }
        deleted = deleteRun == 1 ? removed : null;
        deletedTime = now;
        if (del != null) {
            del.removedIdx = removed != null && removed.geo == geo ? removed.idx : -1;
            if (del.removedIdx < 0) learnAsIs(del);   // 지울 기록이 없었다: 앞의 글을 일부러 지우는 중
            else pendingDelete = del;
        }
    }

    /** 띄어쓰기·엔터·자판 바꾸기처럼 단어가 끝났다 (기능키 자리를 모를 때). */
    public void boundary() {
        if (!enabled) return;
        settle();
        resolvePending();
        closeWord(null, null);
        deleted = null;
        deleteRun = 0;
    }

    /** 키보드를 내렸다: 남은 것을 마저 배우고 비운다. */
    public void flush() {
        if (!enabled) return;
        settle();
        resolvePending();
        closeWord(null, null);
        finishLastWord();
        reset();
    }

    // ---------------------------------------------------------------- 입력기가 알려 주는 것

    /** 입력한 단어 typed를 corrected로 바꿨다 (자동 수정, 추천란에서 고르기). 다음 일이 일어날 때 반영한다. */
    public void corrected(String typed, String corrected) {
        if (!enabled || typed == null || corrected == null) return;
        pendingTyped = typed;
        pendingCorrected = corrected;
    }

    /** 자동 수정을 되돌렸다 (바로 뒤에 오는 ⌫에서 반영한다). */
    public void correctionUndone() {
        if (!enabled) return;
        undoNoted = true;
    }

    // ---------------------------------------------------------------- 기능키의 맞고 틀림

    /** 다음 일이 글자 입력이 아니면: 기다리던 기능키·⌫·Shift를 맞게 누른 것으로 정한다 (다시 친 ⌫는 버린다). */
    private void resolvePending() {
        resolveFn();
        resolveDelete(true);
        resolveShift();
    }

    /** 기다리던 기능키 누르기: ⌫로 지우지 않았으니 맞게 누른 것이다. */
    private void resolveFn() {
        if (pendingFn == null) return;
        learnAsIs(pendingFn);
        pendingFn = null;
    }

    /** 기다리던 ⌫: 지운 글자를 다시 치지 않았으면 맞게 누른 것, 다시 쳤으면(restored) 무엇을 노렸는지 모르니 버린다. */
    private void resolveDelete(boolean asIs) {
        Record d = pendingDelete;
        pendingDelete = null;
        if (d != null && asIs && !d.restored) learnAsIs(d);
    }

    /** 기다리던 Shift: 맞게 누른 것이다. 다시 눌러 끈 Shift는 무엇을 노렸는지 모르니 버린다. */
    private void resolveShift() {
        if (pendingShift != null) learnAsIs(pendingShift);
        pendingShift = null;
        undoneShift = null;
    }

    /** 글자 키 idx를 치기 직전: Shift를 켰다 끈 바로 뒤라면 그 Shift는 이 글자를 노렸다. */
    private void resolveShiftBefore(TouchGeometry geo, int idx, float x, float y, long now) {
        Record u = undoneShift;
        undoneShift = null;
        if (pendingShift != null) learnAsIs(pendingShift);   // Shift를 켜고 글자를 쳤다: 맞게 누른 것
        pendingShift = null;
        if (u != null && u.geo == geo && now - u.time <= SHIFT_UNDO_MS + RETYPE_MS) relabel(u, idx, W_RETYPED);
    }

    /**
     * 글자 키 idx를 칠 때 기다리던 ⌫를 정한다. 지운 글자를 그대로 다시 치면 기다리고(restored), 그다음 ⌫의 이웃 키를 치면
     * ⌫ 터치는 그 키를 노린 것이다. 다른 글자를 치면 ⌫는 맞게 누른 것 (고쳐 치는 중). 다시 배웠으면 true.
     */
    private boolean resolveDeleteOnTap(TouchGeometry geo, int idx, long now) {
        Record d = pendingDelete;
        if (d == null) return false;
        if (d.geo != geo || now - d.time > RETYPE_MS * 2) {
            resolveDelete(!d.restored);
            return false;
        }
        if (!d.restored) {
            if (idx == d.removedIdx) {
                d.restored = true;   // 지운 글자를 그대로 다시 쳤다: ⌫는 실수였을 수 있다
                return true;         // 이 글자는 '고쳐 친' 것이 아니다
            }
            resolveDelete(true);
            return false;
        }
        pendingDelete = null;
        relabel(d, idx, W_RETYPED);
        return false;
    }

    private void learnAsIs(Record r) {
        if (r == null || r.board == null || r.geo == null || r.idx < 0) return;
        model.learn(r.board, r.geo.slot[r.idx], r.geo.row[r.idx], r.u, r.v, W_CONFIRMED);
    }

    // ---------------------------------------------------------------- 내부

    private Record record(int kind, TouchModel.Board board, TouchGeometry geo, String profile, int idx, float x, float y,
                          long now) {
        Record r = new Record();
        r.kind = kind;
        r.board = board;
        r.geo = geo;
        r.profile = profile;
        r.idx = idx;
        r.x = x;
        r.y = y;
        geo.relative(idx, x, y, rel);
        r.u = rel[0];
        r.v = rel[1];
        r.out = geo.output[idx];
        r.time = now;
        return r;
    }

    /** 방금 ⌫ 한 번으로 지운 기록이 지금 친 것과 짝이 되면 그 기록 (아니면 null). 짝을 보면 지운 기록을 비운다. */
    private Record retypeTarget(TouchGeometry geo, long now) {
        Record d = deleted;
        boolean single = deleteRun == 1;
        deleted = null;
        deleteRun = 0;
        if (d == null || !single || d.geo != geo || now - deletedTime > RETYPE_MS) return null;
        return d;
    }

    /** 기록 d가 사실은 키 target을 노렸다고 배운다 (이웃이고, 누른 자리가 그 키 가까이일 때만). */
    private void relabel(Record d, int target, float weight) {
        TouchGeometry g = d.geo;
        if (g == null || !g.neighbors(d.idx, target) || g.distToRect(target, d.x, d.y) > TouchGeometry.RELABEL_REACH) return;
        g.relative(target, d.x, d.y, rel);
        model.learn(d.board, g.slot[target], g.row[target], rel[0], rel[1], weight);
    }

    /** 같은 키를 d.dir로 밀었다가 지우고 dir로 다시 밀었다: 위·아래와 좌우의 경계를 그쪽으로 조금 옮긴다. */
    private void tuneDirection(Record d, int dir, TouchGeometry geo) {
        boolean wasVertical = d.dir == Key.SWIPE_DOWN || d.dir == Key.SWIPE_UP;
        boolean nowVertical = dir == Key.SWIPE_DOWN || dir == Key.SWIPE_UP;
        if (wasVertical == nowVertical) return;   // 반대 방향으로 고친 것은 판정 탓이 아니다
        float ax = Math.abs(d.dx), ay = Math.abs(d.dy);
        if (ax < 1f && ay < 1f) return;
        float r = ay / Math.max(1f, ax);
        int side = d.x < geo.width / 2f ? 0 : 1;
        if (nowVertical) {
            // 좌우로 판정됐지만 위·아래를 노렸다: 세로로 움직인 쪽이 맞고, 판정 비율 가까이였을 때만 비율을 낮춘다.
            boolean down = dir == Key.SWIPE_DOWN;
            if ((d.dy > 0) != down) return;
            float need = d.ratio > 0f ? d.ratio : 1f;
            if (r >= need * 0.5f) model.tuneRatio(d.profile, down, side, false);
        } else {
            // 위·아래로 판정됐지만 좌우를 노렸다.
            if ((d.dx > 0) != (dir == Key.SWIPE_RIGHT)) return;
            boolean down = d.dir == Key.SWIPE_DOWN;
            float need = d.ratio > 0f ? d.ratio : 1f;
            if (r <= need * 2f) model.tuneRatio(d.profile, down, side, true);
        }
    }

    private void push(Record r) {
        if (word.isEmpty()) finishLastWord();   // 다음 단어를 치기 시작했다: 앞 단어는 그대로 확정됐다
        if (word.size() >= MAX_RECORDS) word.remove(0);
        word.add(r);
    }

    /** 입력기가 알려 둔 수정이 있으면 지금 단어를 그 수정과 함께 끝낸다. 그랬으면 true. */
    private boolean settle() {
        if (pendingCorrected == null) return false;
        String t = pendingTyped, c = pendingCorrected;
        pendingTyped = pendingCorrected = null;
        closeWord(t, c);
        return true;
    }

    private static boolean letter(String s) {
        return s != null && !s.isEmpty() && Character.isLetterOrDigit(s.codePointAt(0));
    }

    /** 지금 단어를 '앞 단어'로 넘긴다 (앞 단어는 먼저 배운다). 바로 배우지 않고, 자동 수정이 되돌려지는지 본 뒤 배운다. */
    private void closeWord(String typed, String corrected) {
        if (word.isEmpty()) {
            if (corrected != null && lastWord != null && lastCorrected == null) {
                // 단어를 끝낸 뒤에 고쳤다 (띄어쓰기 뒤 추천란에서 고르기 등).
                lastTyped = typed;
                lastCorrected = corrected;
            }
            return;
        }
        finishLastWord();
        lastWord = new ArrayList<>(word);
        lastTyped = typed;
        lastCorrected = corrected;
        word.clear();
    }

    /** 앞 단어를 배운다. */
    private void finishLastWord() {
        ArrayList<Record> w = lastWord;
        lastWord = null;
        if (w == null) return;
        int fix = -1, target = -1;
        if (lastCorrected != null) {
            int[] found = alignOne(w, lastTyped, lastCorrected);
            if (found == null) return;   // 어떻게 고쳤는지 모른다: 이 단어는 배우지 않는다
            fix = found[0];
            target = found[1];
        }
        for (int i = 0; i < w.size(); i++) {
            Record r = w.get(i);
            if (r.kind != TAP) continue;
            if (i == fix) relabel(r, target, W_CORRECTED);
            else learnAsIs(r);
        }
        lastTyped = lastCorrected = null;
    }

    /**
     * 기록 w가 넣은 글자가 typed와 같고, corrected와는 누르기로 넣은 글자 하나만 다르며 그 글자를 넣는 키가 이웃이면
     * {기록 번호, 고친 쪽 키}. 바뀐 글자가 없으면 {-1, -1}. 그 밖에는 null (이 단어에서는 배우지 않는다).
     */
    static int[] alignOne(ArrayList<Record> w, String typed, String corrected) {
        StringBuilder sb = new StringBuilder();
        ArrayList<Integer> owner = new ArrayList<>();
        for (int i = 0; i < w.size(); i++) {
            Record r = w.get(i);
            if (r.kind == OTHER || r.out == null) return null;
            String part = split(r.out);
            for (int k = 0; k < part.length(); k++) owner.add(i);
            sb.append(part);
        }
        String keys = sb.toString();
        if (!keys.equalsIgnoreCase(split(typed))) return null;   // 친 글자와 기록이 맞지 않는다 (연속 탭 조합 등)
        String fixed = split(corrected);
        if (fixed.length() != keys.length()) return null;
        int diff = -1;
        for (int i = 0; i < keys.length(); i++) {
            if (Character.toLowerCase(keys.charAt(i)) == Character.toLowerCase(fixed.charAt(i))) continue;
            if (diff >= 0) return null;
            diff = i;
        }
        if (diff < 0) return new int[]{-1, -1};
        Record r = w.get(owner.get(diff));
        if (r.kind != TAP || split(r.out).length() != 1) return null;
        int target = r.geo.indexOfOutput(String.valueOf(fixed.charAt(diff)));
        if (target < 0 || !r.geo.neighbors(r.idx, target)) return null;
        return new int[]{owner.get(diff), target};
    }

    /** 키 하나로 넣는 단위로 푼다: 한글 음절은 자모로, 겹모음·겹받침은 두 자모로 (ㅘ → ㅗㅏ, ㄺ → ㄹㄱ). */
    static String split(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : TypoModel.letters(s)) {
            int i = COMPOUND.indexOf(c);
            if (i >= 0) sb.append(PARTS, i * 2, i * 2 + 2);
            else sb.append(c);
        }
        return sb.toString();
    }

    private static final String COMPOUND = "ㅘㅙㅚㅝㅞㅟㅢㄳㄵㄶㄺㄻㄼㄽㄾㄿㅀㅄ";
    private static final String PARTS = "ㅗㅏㅗㅐㅗㅣㅜㅓㅜㅔㅜㅣㅡㅣㄱㅅㄴㅈㄴㅎㄹㄱㄹㅁㄹㅂㄹㅅㄹㅌㄹㅍㄹㅎㅂㅅ";
}
