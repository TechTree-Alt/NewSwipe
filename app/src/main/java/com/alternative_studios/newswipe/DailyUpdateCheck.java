package com.alternative_studios.newswipe;

import java.time.LocalDate;

/** '하루에 한 번 업데이트 확인하기'의 날짜 계산 (기기의 시간대로 날짜를 나눈다). */
public final class DailyUpdateCheck {
    /** 아직 확인한 적이 없을 때 {@link Prefs#LAST_UPDATE_CHECK_DAY}의 기본값. */
    public static final long NEVER = Long.MIN_VALUE;

    private DailyUpdateCheck() {
    }

    /** 오늘 (LocalDate.toEpochDay). */
    public static long today() {
        return LocalDate.now().toEpochDay();
    }

    /**
     * 지금 확인해야 하는지: 켜져 있고 오늘 아직 확인하지 않았으면. 마지막으로 확인한 날이 오늘보다 뒤면 (시계를 되돌렸으면) 다시 확인한다.
     *
     * @param on      '하루에 한 번 업데이트 확인하기'를 켰는지
     * @param lastDay 마지막으로 확인한 날 (없으면 {@link #NEVER})
     * @param today   오늘
     */
    public static boolean due(boolean on, long lastDay, long today) {
        return on && lastDay != today;
    }
}
