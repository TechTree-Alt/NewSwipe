package com.alternative_studios.newswipe;

/**
 * 자동 완성 칩을 닫기 버튼으로 닫은 상태. 닫은 입력란에 있는 동안만 이어지고, 다른 입력란으로 가면 풀린다.
 *
 * <p>앱이 같은 입력란을 다시 연결하는 일(restarting)은 글자를 칠 때마다 생기기도 해서 그때는 닫은 채로 둔다. 다만 웹 페이지는
 * 아이디 칸에서 비밀번호 칸으로 옮길 때도 다시 연결로 알리므로, 칸 번호나 입력 종류가 바뀌었으면 다른 칸으로 본다.
 */
final class AutofillDismissal {
    private boolean dismissed;
    private int fieldId, inputType;

    boolean dismissed() {
        return dismissed;
    }

    void dismiss() {
        dismissed = true;
    }

    void reset() {
        dismissed = false;
    }

    /** 입력이 시작됐다. 다른 입력란이라 닫아 둔 것이 풀렸으면 true. */
    boolean enterField(int fieldId, int inputType, boolean restarting) {
        boolean same = restarting && fieldId == this.fieldId && inputType == this.inputType;
        this.fieldId = fieldId;
        this.inputType = inputType;
        if (same || !dismissed) return false;
        dismissed = false;
        return true;
    }
}
