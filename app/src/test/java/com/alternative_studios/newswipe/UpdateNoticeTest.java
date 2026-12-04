package com.alternative_studios.newswipe;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UpdateNoticeTest {
    @Test
    public void newerVersionShows() {
        assertTrue(UpdateNotice.shouldShow(29, 30, true));
        assertTrue(UpdateNotice.shouldShow(29, 30, false));
    }

    @Test
    public void sameOrOlderVersionDoesNotShow() {
        assertFalse(UpdateNotice.shouldShow(30, 30, true));
        assertFalse(UpdateNotice.shouldShow(31, 30, true));   // 예전 버전으로 되돌려 설치
    }

    @Test
    public void noStoredVersion_showsOnlyAfterUpdate() {
        assertTrue(UpdateNotice.shouldShow(-1, 30, true));    // 이 기능이 없던 버전에서 업데이트
        assertFalse(UpdateNotice.shouldShow(-1, 30, false));  // 새로 설치
    }
}
