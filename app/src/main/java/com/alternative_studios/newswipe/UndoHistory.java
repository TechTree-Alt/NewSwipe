package com.alternative_studios.newswipe;

import java.util.ArrayDeque;

/**
 * 되돌리기 기록 (테마 편집 화면). 바뀌기 전 모습을 한 단계씩 쌓고, 화면을 한 번 눌렀다 뗄 때까지(슬라이더를 끄는 동안) 바뀐 것은
 * 한 단계로 합친다 (키보드 사용자화의 {@link EditorUndo}와 같은 묶음). Android API를 쓰지 않아 순수 JUnit으로 시험한다.
 */
final class UndoHistory<T> {
    private final int max;
    private final ArrayDeque<T> steps = new ArrayDeque<>();
    /** 지금 누르고 있는 터치의 번호 (0이면 누르고 있지 않다). */
    private int touch, touchSeq;
    /** 마지막 단계를 쌓은 터치의 번호 (0이면 터치 밖에서 쌓았다: 다음 변경은 새 단계). */
    private int lastStepTouch;

    UndoHistory(int max) {
        this.max = Math.max(1, max);
    }

    /** 화면을 누르기 시작했다. 뗄 때까지 바뀐 것은 한 단계가 된다. */
    void touchDown() {
        touch = ++touchSeq;
    }

    /** 화면에서 손을 뗐다 (또는 터치가 취소됐다). */
    void touchUp() {
        touch = 0;
    }

    /** 바뀌기 직전의 모습 before를 기억한다 (같은 터치에서 이미 쌓았으면 그 단계에 합친다: 처음 모습만 남는다). */
    void record(T before) {
        if (touch != 0 && touch == lastStepTouch && !steps.isEmpty()) return;
        steps.push(before);
        while (steps.size() > max) steps.removeLast();
        lastStepTouch = touch;
    }

    boolean canUndo() {
        return !steps.isEmpty();
    }

    /** 마지막 단계의 바뀌기 전 모습을 꺼낸다 (없으면 null). 다음 변경은 새 단계다. */
    T undo() {
        lastStepTouch = 0;
        return steps.poll();
    }
}
