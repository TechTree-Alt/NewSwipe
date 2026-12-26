package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * '적응형 인식 범위': 판정(TouchGeometry), 학습 값(TouchModel), 학습 신호(TouchLearner).
 * 학습 전에는 지금과 같게 판정하는지, 고정 영역·이동 한도를 지키는지, 배치가 바뀌면 어떻게 따라가는지, 치우친 사용자의
 * 오타가 실제로 줄어드는지 본다.
 */
public class TouchAdaptTest {
    private static final String[][] QWERTY = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"z", "x", "c", "v", "b", "n", "m"},
    };

    /** 쿼티 글자 줄 (키 폭 kw, 높이 kh, 줄마다 가운데 정렬). */
    static TouchGeometry qwerty(float kw, float kh) {
        List<float[]> rects = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<Integer> rows = new ArrayList<>();
        float width = kw * 10;
        for (int r = 0; r < QWERTY.length; r++) {
            float x = (width - QWERTY[r].length * kw) / 2f;
            for (String s : QWERTY[r]) {
                rects.add(new float[]{x, r * kh, x + kw, (r + 1) * kh});
                names.add(s);
                rows.add(r);
                x += kw;
            }
        }
        int n = rects.size();
        float[] l = new float[n], t = new float[n], rr = new float[n], b = new float[n];
        int[] row = new int[n];
        String[] slot = new String[n];
        for (int i = 0; i < n; i++) {
            l[i] = rects.get(i)[0];
            t[i] = rects.get(i)[1];
            rr[i] = rects.get(i)[2];
            b[i] = rects.get(i)[3];
            row[i] = rows.get(i);
            slot[i] = names.get(i);
        }
        return new TouchGeometry(width, kh * 3, l, t, rr, b, row, slot, slot.clone());
    }

    private static int idx(TouchGeometry g, String s) {
        return g.indexOfOutput(s);
    }

    // ---------------------------------------------------------------- 판정

    @Test
    public void withoutLearningResolvesLikeBefore() {
        TouchGeometry g = qwerty(100, 150);
        Random rnd = new Random(1);
        for (int i = 0; i < 5000; i++) {
            float x = rnd.nextFloat() * g.width, y = rnd.nextFloat() * g.height;
            int k0 = g.rawIndexAt(x, y);
            if (k0 < 0) continue;
            assertEquals(k0, g.resolve(k0, x, y));
        }
    }

    @Test
    public void shiftedKeyTakesNeighborEdgeButNotItsAnchor() {
        TouchGeometry g = qwerty(100, 150);
        int w = idx(g, "w"), s = idx(g, "s");
        // w를 노린 터치가 키 높이의 25%만큼 아래에 떨어진다.
        g.oy[w] = 0.25f * 150;
        float x = 170;   // w(100~200)와 s(150~250)가 함께 걸치는 가로 자리
        assertEquals("s 위쪽 가장자리는 w로", w, g.resolve(s, x, 150 + 10));
        assertEquals("s의 고정 영역은 s 그대로", s, g.resolve(s, x, 150 + 40));
        assertEquals("w의 아래쪽은 여전히 w", w, g.resolve(w, x, 140));
    }

    @Test
    public void anchorAlwaysWins() {
        TouchGeometry g = qwerty(100, 150);
        // 모든 키가 크게 옮겨져도 (한도를 넘은 값이어도) 가운데를 누르면 그 키다.
        for (int i = 0; i < g.count; i++) {
            g.ox[i] = 60;
            g.oy[i] = 70;
        }
        for (int i = 0; i < g.count; i++) assertEquals(i, g.resolve(i, g.cx(i), g.cy(i)));
    }

    @Test
    public void keepsManualDecisionInsideOwnRect() {
        // 원래 판정이 다른 키(수동 '인식 범위 줄이기')였다면, 그 자리의 키가 자기 사각형 안이라고 되찾아 가지 않는다.
        TouchGeometry g = qwerty(100, 150);
        int z = idx(g, "z"), a = idx(g, "a");
        g.oy[z] = -10;   // z가 조금 위로 옮겨졌다
        float x = g.cx(z), y = g.t[z] + 5;   // z의 위쪽 가장자리
        assertEquals(a, g.resolve(a, x, y));
    }

    @Test
    public void neighborsAreTouchingKeys() {
        TouchGeometry g = qwerty(100, 150);
        assertTrue(g.neighbors(idx(g, "s"), idx(g, "d")));
        assertTrue(g.neighbors(idx(g, "s"), idx(g, "w")));
        assertTrue(g.neighbors(idx(g, "s"), idx(g, "x")));
        assertFalse(g.neighbors(idx(g, "s"), idx(g, "f")));
        assertFalse(g.neighbors(idx(g, "q"), idx(g, "z")));
    }

    // ---------------------------------------------------------------- 학습 값

    @Test
    public void estimateBorrowsFromGroupsUntilEnoughData() {
        TouchModel m = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = m.board("", "sig", g, 1);
        // 다른 키에서만 아래로 치우친 터치를 많이 배웠다: 아직 배운 적 없는 키도 전체 값을 따른다.
        for (int i = 0; i < 200; i++) m.learn(b, "e", 0, 0f, 0.3f, 1f);
        float[] e = new float[3];
        m.estimate(b, "q", 0, e);
        assertTrue("같은 줄의 값을 따른다: " + e[1], e[1] > 0.2f);
        m.estimate(b, "z", 2, e);
        assertTrue("다른 줄은 전체 값을 따른다: " + e[1], e[1] > 0.1f && e[1] < 0.3f);
    }

    @Test
    public void offsetsAreClampedToLimit() {
        TouchModel m = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = m.board("", "sig", g, 1);
        for (int i = 0; i < 300; i++) m.learn(b, "s", 1, 0.9f, -0.9f, 1f);
        m.fillOffsets(b, g, 0.25f);
        int s = idx(g, "s");
        assertEquals(25f, g.ox[s], 0.01f);
        assertEquals(-37.5f, g.oy[s], 0.01f);
        m.fillOffsets(b, g, 0f);
        assertEquals(0f, g.ox[s], 0f);
    }

    @Test
    public void ratiosSurviveKeyboardResize() {
        TouchModel m = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = m.board("", "sig", g, 1);
        for (int i = 0; i < 300; i++) m.learn(b, "s", 1, 0f, 0.2f, 1f);
        // 키보드 높이·여백을 바꿔 모든 키가 같은 비율로 커졌다: 같은 세트, 같은 비율.
        TouchGeometry big = qwerty(120, 200);
        TouchModel.Board again = m.board("", "sig", big, 2);
        assertTrue(again == b);
        m.fillOffsets(again, big, 0.25f);
        float ratio = big.oy[idx(big, "s")] / 200f;
        assertTrue("비율이 그대로: " + ratio, ratio > 0.15f);
    }

    @Test
    public void movedKeyForgetsOnlyItself() {
        TouchModel m = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = m.board("", "sig", g, 1);
        for (int i = 0; i < 300; i++) {
            m.learn(b, "s", 1, 0.3f, 0f, 1f);
            m.learn(b, "d", 1, 0.3f, 0f, 1f);
        }
        // s만 오른쪽 끝으로 옮겼다 (같은 배열 이름이지만 자리가 바뀌었다).
        int s = idx(g, "s");
        g.l[s] += 600;
        g.r[s] += 600;
        m.board("", "sig", g, 2);
        assertEquals(0f, m.samples(b, "s"), 0f);
        assertTrue(m.samples(b, "d") > 100f);
    }

    @Test
    public void newBoardInheritsFromRecentBoardOfSameProfile() {
        TouchModel m = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = m.board("land", "one", g, 1);
        for (int i = 0; i < 300; i++) m.learn(b, "s", 1, 0f, 0.3f, 1f);
        TouchModel.Board other = m.board("land", "two", g, 2);
        assertTrue(other != b);
        assertTrue(m.samples(other, "s") > 100f);
        TouchModel.Board portrait = m.board("", "two", g, 3);
        assertEquals("다른 화면은 이어받지 않는다", 0f, m.samples(portrait, "s"), 0f);
    }

    @Test
    public void serializeRoundTrip() {
        TouchModel m = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = m.board("large_port/left", "sig with space", g, 5);
        for (int i = 0; i < 50; i++) m.learn(b, "s", 1, 0.1f, 0.2f, 1f);
        m.learn(b, "%~ ", 1, 0.1f, 0.2f, 1f);
        m.tuneRatio("large_port/left", true, 1, true);
        m.tuneDistance("", false);
        String text = m.serialize();
        TouchModel copy = new TouchModel(null);
        assertTrue(copy.replaceAll(text));
        assertEquals(text, copy.serialize());
        TouchModel.Board c = copy.find("large_port/left", "sig with space");
        assertNotNull(c);
        assertEquals(m.samples(b, "s"), copy.samples(c, "s"), 1e-3f);
        assertEquals(m.samples(b, "%~ "), copy.samples(c, "%~ "), 1e-3f);
        assertEquals(1f + TouchModel.RATIO_STEP, copy.tuning("large_port/left")[TouchModel.T_DOWN_R], 1e-3f);
        assertFalse(copy.replaceAll("garbage"));
    }

    @Test
    public void parseClampsBrokenValues() {
        TouchModel m = new TouchModel(null);
        assertTrue(m.replaceAll("touch 1\nP ~ 9 9 0 0 NaN\nB ~ s 1 1 9999 5 -5\nK a 0 9999 7 -7 0 0 0.1 0.1\nK broken\n"));
        TouchModel.Board b = m.find("", "s");
        assertNotNull(b);
        assertEquals(TouchModel.N_MAX, m.samples(b, "a"), 0f);
        float[] t = m.tuning("");
        assertEquals(TouchModel.RATIO_MAX, t[0], 0f);
        assertEquals(TouchModel.RATIO_MIN, t[2], 0f);
        assertTrue(t[TouchModel.T_DIST] >= TouchModel.DIST_MIN && t[TouchModel.T_DIST] <= TouchModel.DIST_MAX);
    }

    @Test
    public void nothingIsLearnedOrSavedBeforeFileIsRead() throws Exception {
        java.io.File dir = java.nio.file.Files.createTempDirectory("touch").toFile();
        java.io.File file = new java.io.File(dir, "touch_model.txt");
        TouchModel saved = new TouchModel(file);
        saved.load();
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = saved.board("", "sig", g, 1);
        for (int i = 0; i < 100; i++) saved.learn(b, "s", 1, 0f, 0.3f, 1f);
        assertTrue(saved.needsSave());
        saved.save();
        assertFalse(saved.needsSave());
        assertTrue(file.length() > 0);

        // 키보드가 켜지며 파일을 읽기 전에 세트를 만들고 내려갔다: 읽기 전의 빈 내용으로 파일을 덮어쓰지 않는다.
        TouchModel fresh = new TouchModel(file);
        TouchModel.Board early = fresh.board("", "sig", g, 2);
        fresh.learn(early, "s", 1, 0.5f, 0f, 1f);
        assertEquals("읽기 전에는 배우지 않는다", 0f, fresh.samples(early, "s"), 0f);
        assertFalse(fresh.needsSave());
        long size = file.length();
        fresh.save();
        assertEquals(size, file.length());
        fresh.load();
        TouchModel.Board after = fresh.board("", "sig", g, 3);
        assertTrue(fresh.samples(after, "s") > 50f);
        file.delete();
        dir.delete();
    }

    @Test
    public void saveWritesTheNewestValues() throws Exception {
        java.io.File dir = java.nio.file.Files.createTempDirectory("touch").toFile();
        java.io.File file = new java.io.File(dir, "touch_model.txt");
        TouchModel m = new TouchModel(file);
        m.load();
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board b = m.board("", "sig", g, 1);
        m.learn(b, "s", 1, 0f, 0.3f, 1f);
        m.save();
        m.clear();
        m.save();
        m.save();   // 늦게 도착한 저장: 바뀐 것이 없으면 쓰지 않는다
        String onDisk = new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(m.serialize(), onDisk);
        file.delete();
        dir.delete();
    }

    @Test
    public void failedSaveIsTriedAgain() throws Exception {
        java.io.File dir = java.nio.file.Files.createTempDirectory("touch").toFile();
        java.io.File sub = new java.io.File(dir, "files");
        java.io.File file = new java.io.File(sub, "touch_model.txt");
        TouchModel m = new TouchModel(file);
        m.load();
        m.learn(m.board("", "sig", qwerty(100, 150), 1), "s", 1, 0f, 0.3f, 1f);
        m.save();   // 폴더가 없어 쓰지 못한다
        assertFalse(file.exists());
        assertTrue(m.needsSave());
        assertTrue(sub.mkdir());
        m.save();
        assertTrue(file.length() > 0);
        assertFalse(m.needsSave());
        file.delete();
        sub.delete();
        dir.delete();
    }

    @Test
    public void numbersKeepFourDecimals() {
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < 20_000; i++) {
            float f = (rnd.nextFloat() * 2 - 1) * (i % 2 == 0 ? 1f : 300f);
            StringBuilder sb = new StringBuilder();
            TouchModel.nums(sb, f);
            assertTrue(sb.toString(), sb.toString().matches(" -?\\d+\\.\\d{4}"));
            assertEquals(f, Double.parseDouble(sb.substring(1)), 0.000051);
        }
        StringBuilder sb = new StringBuilder();
        TouchModel.nums(sb, 0f, 1f, -0.25f, 0.00001f, -0.00001f, 0.0001f, 299.99999f);
        assertEquals(" 0.0000 1.0000 -0.2500 0.0000 0.0000 0.0001 300.0000", sb.toString());
    }

    @Test
    public void emptyBoardsGoFirstAndAreNotSaved() {
        TouchModel m = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board learned = m.board("p", "learned", g, 1);
        for (int i = 0; i < 30; i++) m.learn(learned, "s", 1, 0f, 0.3f, 1f);
        // 다른 화면에서 보기만 한 자판이 많아도 배운 세트는 남는다 (가장 오래 쓰지 않았어도).
        for (int i = 0; i < TouchModel.MAX_BOARDS * 2; i++) m.board("q" + i, "view" + i, g, 10 + i);
        assertNotNull(m.find("p", "learned"));
        assertFalse(m.serialize().contains("view"));
    }

    // ---------------------------------------------------------------- 학습 신호

    private static final class Rig {
        final TouchModel model = new TouchModel(null);
        final TouchGeometry geo = qwerty(100, 150);
        final TouchModel.Board board = model.board("", "sig", geo, 0);
        final TouchLearner learner = new TouchLearner(model);
        long now = 1000;

        Rig() {
            learner.setEnabled(true, true);
        }

        void tap(String key, float x, float y) {
            now += 150;
            learner.tap(board, geo, "", idx(geo, key), x, y, 0f, 50f, now);
        }

        void tapCenter(String key) {
            int i = idx(geo, key);
            tap(key, geo.cx(i), geo.cy(i));
        }

        void delete() {
            now += 150;
            learner.delete(board, geo, "", -1, 0f, 0f, now);
        }
    }

    @Test
    public void retypedNeighborTeachesFirstTouch() {
        Rig r = new Rig();
        int s = idx(r.geo, "s");
        // s 위쪽 끝을 눌러 s가 나왔는데 지우고 w를 쳤다: 첫 터치는 w를 노린 것.
        r.tap("s", r.geo.cx(s), r.geo.t[s] + 5);
        r.delete();
        r.tapCenter("w");
        assertEquals(TouchLearner.W_RETYPED, r.model.samples(r.board, "w"), 1e-3f);
        float[] e = new float[3];
        r.model.estimate(r.board, "w", 0, e);
        assertTrue("w는 아래쪽으로 치우친다: " + e[1], e[1] > 0f);
    }

    @Test
    public void retypeFarFromBorderIsIgnored() {
        Rig r = new Rig();
        int s = idx(r.geo, "s");
        r.tap("s", r.geo.cx(s), r.geo.b[s] - 5);   // s 아래쪽 끝: w와 먼 자리
        r.delete();
        r.tapCenter("w");
        assertEquals(0f, r.model.samples(r.board, "w"), 0f);
    }

    @Test
    public void slowRetypeOrDoubleDeleteIsIgnored() {
        Rig r = new Rig();
        int s = idx(r.geo, "s");
        r.tap("s", r.geo.cx(s), r.geo.t[s] + 5);
        r.delete();
        r.now += 3000;
        r.tapCenter("w");
        assertEquals(0f, r.model.samples(r.board, "w"), 0f);

        r.tap("s", r.geo.cx(s), r.geo.t[s] + 5);
        r.tap("s", r.geo.cx(s), r.geo.t[s] + 5);
        r.delete();
        r.delete();
        r.tapCenter("w");
        assertEquals(0f, r.model.samples(r.board, "w"), 0f);
    }

    @Test
    public void confirmedWordTeachesEachTouchAfterNextWordStarts() {
        Rig r = new Rig();
        r.tapCenter("h");
        r.tapCenter("i");
        r.learner.boundary();
        assertEquals("되돌릴 수 있는 동안은 아직 배우지 않는다", 0f, r.model.samples(r.board, "h"), 0f);
        r.tapCenter("o");
        assertEquals(TouchLearner.W_CONFIRMED, r.model.samples(r.board, "h"), 1e-3f);
        assertEquals(TouchLearner.W_CONFIRMED, r.model.samples(r.board, "i"), 1e-3f);
        r.learner.flush();
        assertEquals(TouchLearner.W_CONFIRMED, r.model.samples(r.board, "o"), 1e-3f);
    }

    @Test
    public void deletedTouchesAreNotConfirmed() {
        Rig r = new Rig();
        r.tapCenter("h");
        r.tapCenter("u");
        r.delete();
        r.delete();
        r.learner.boundary();
        r.learner.flush();
        assertEquals(0f, r.model.samples(r.board, "u"), 0f);
        assertEquals(0f, r.model.samples(r.board, "h"), 0f);
    }

    @Test
    public void autoCorrectionTeachesNeighborKey() {
        Rig r = new Rig();
        // "tesy"를 쳤는데 "test"로 고쳐졌다: 마지막 y는 t를 노린 것 (y의 왼쪽 끝을 눌렀다).
        r.tapCenter("t");
        r.tapCenter("e");
        r.tapCenter("s");
        int y = idx(r.geo, "y");
        r.tap("y", r.geo.l[y] + 5, r.geo.cy(y));
        r.learner.corrected("tesy", "test");
        r.learner.boundary();
        r.learner.flush();
        assertEquals(TouchLearner.W_CORRECTED, r.model.samples(r.board, "t") - TouchLearner.W_CONFIRMED, 1e-3f);
        assertEquals(0f, r.model.samples(r.board, "y"), 0f);
    }

    @Test
    public void undoneCorrectionConfirmsTypedWord() {
        Rig r = new Rig();
        r.tapCenter("t");
        r.tapCenter("e");
        r.tapCenter("s");
        r.tapCenter("y");
        r.learner.corrected("tesy", "test");
        r.learner.boundary();
        r.learner.correctionUndone();
        r.delete();
        assertEquals(TouchLearner.W_CONFIRMED, r.model.samples(r.board, "y"), 1e-3f);
    }

    @Test
    public void punctuationThatTriggeredCorrectionStaysUndoable() {
        // 자판에 온점 키를 더한 쿼티: "tesy." 에서 온점이 자동 수정을 일으켰고, 바로 ⌫로 되돌렸다.
        Rig r = new Rig();
        r.tapCenter("t");
        r.tapCenter("e");
        r.tapCenter("s");
        r.tapCenter("y");
        r.learner.corrected("tesy", "test");
        TouchGeometry dot = new TouchGeometry(1000, 450, new float[]{900}, new float[]{300}, new float[]{1000},
                new float[]{450}, new int[]{2}, new String[]{"."}, new String[]{"."});
        r.now += 150;
        r.learner.tap(r.board, dot, "", 0, 950, 375, 0f, 50f, r.now);
        assertEquals("온점을 치는 순간 고친 단어를 확정하지 않는다", 0f, r.model.samples(r.board, "t"), 0f);
        r.learner.correctionUndone();
        r.delete();
        assertEquals(TouchLearner.W_CONFIRMED, r.model.samples(r.board, "y"), 1e-3f);
    }

    @Test
    public void unrelatedCorrectionTeachesNothing() {
        Rig r = new Rig();
        r.tapCenter("t");
        r.tapCenter("e");
        r.learner.corrected("te", "the");
        r.learner.boundary();
        r.learner.flush();
        assertEquals(0f, r.model.samples(r.board, "t"), 0f);
    }

    @Test
    public void splitsHangulIntoKeyJamo() {
        assertEquals("ㄱㅗㅏㄴ", TouchLearner.split("관"));
        assertEquals("ㅇㅏㄹㄱ", TouchLearner.split("앍"));
        assertEquals("ab", TouchLearner.split("ab"));
    }

    // ---------------------------------------------------------------- 밀기 보정

    @Test
    public void swipeDirectionRetryMovesBoundary() {
        Rig r = new Rig();
        int s = idx(r.geo, "s");
        float x = r.geo.cx(s), y = r.geo.cy(s);
        // 아래로 밀려 했는데 오른쪽으로 판정됐다 (세로 12, 가로 10: 비율 1.5에 못 미침) → 지우고 아래로 다시 밂.
        r.now += 100;
        r.learner.swipe(r.board, r.geo, "", s, x, y, Key.SWIPE_RIGHT, 10f, 12f, 10f, 50f, 1.5f, r.now);
        r.delete();
        r.now += 100;
        r.learner.swipe(r.board, r.geo, "", s, x, y, Key.SWIPE_DOWN, 2f, 60f, 60f, 50f, 1.5f, r.now);
        float[] t = r.model.tuning("");
        assertEquals(1f - TouchModel.RATIO_STEP, t[TouchModel.T_DOWN_L], 1e-4f);
        assertEquals(1f, t[TouchModel.T_DOWN_R], 0f);
    }

    @Test
    public void swipeThenTapLengthensDistance() {
        Rig r = new Rig();
        int s = idx(r.geo, "s");
        r.now += 100;
        r.learner.swipe(r.board, r.geo, "", s, r.geo.cx(s), r.geo.cy(s), Key.SWIPE_DOWN, 0f, 55f, 55f, 50f, 1.5f, r.now);
        r.delete();
        r.tapCenter("s");
        assertEquals(1f + TouchModel.DIST_STEP, r.model.tuning("")[TouchModel.T_DIST], 1e-4f);
    }

    @Test
    public void tapThenSwipeShortensDistance() {
        Rig r = new Rig();
        int s = idx(r.geo, "s");
        r.now += 100;
        r.learner.tap(r.board, r.geo, "", s, r.geo.cx(s), r.geo.cy(s), 40f, 50f, r.now);
        r.delete();
        r.now += 100;
        r.learner.swipe(r.board, r.geo, "", s, r.geo.cx(s), r.geo.cy(s), Key.SWIPE_DOWN, 0f, 70f, 70f, 50f, 1.5f, r.now);
        assertEquals(1f - TouchModel.DIST_STEP, r.model.tuning("")[TouchModel.T_DIST], 1e-4f);
    }

    @Test
    public void swipeTuningOffKeepsDefaults() {
        Rig r = new Rig();
        r.learner.setEnabled(true, false);
        int s = idx(r.geo, "s");
        r.now += 100;
        r.learner.swipe(r.board, r.geo, "", s, r.geo.cx(s), r.geo.cy(s), Key.SWIPE_DOWN, 0f, 55f, 55f, 50f, 1.5f, r.now);
        r.delete();
        r.tapCenter("s");
        assertEquals(1f, r.model.tuning("")[TouchModel.T_DIST], 0f);
    }

    @Test
    public void disabledLearnerIgnoresEverything() {
        Rig r = new Rig();
        r.learner.setEnabled(false, false);
        r.tapCenter("h");
        r.learner.boundary();
        r.tapCenter("i");
        r.learner.flush();
        assertEquals(0L, r.model.total());
    }

    // ---------------------------------------------------------------- 모의 사용자

    /**
     * 키 높이의 30%만큼 아래로, 폭의 10%만큼 오른쪽으로 치우쳐 누르는 가상 사용자가 학습으로 덜 틀리는지.
     * 사용자는 틀리면 ⌫ 한 번 뒤 바로 노린 키를 다시 치고, 맞으면 단어를 띄어쓰기로 끝낸다.
     */
    @Test
    public void biasedUserMakesFewerErrorsAfterLearning() {
        TouchModel model = new TouchModel(null);
        TouchGeometry g = qwerty(100, 150);
        TouchModel.Board board = model.board("", "sig", g, 0);
        TouchLearner learner = new TouchLearner(model);
        learner.setEnabled(true, false);
        Random rnd = new Random(7);
        long[] now = {0};
        float before = errorRate(g, rnd, 3000);
        for (int i = 0; i < 1500; i++) {
            int aim = rnd.nextInt(g.count);
            float x = aimX(g, aim, rnd), y = aimY(g, aim, rnd);
            int got = decide(g, x, y);
            if (got < 0) continue;
            now[0] += 200;
            learner.tap(board, g, "", got, x, y, 0f, 50f, now[0]);
            if (got != aim) {
                now[0] += 200;
                learner.delete(board, g, "", -1, 0f, 0f, now[0]);
                now[0] += 200;
                learner.tap(board, g, "", aim, g.cx(aim), g.cy(aim), 0f, 50f, now[0]);
            }
            if (i % 5 == 4) learner.boundary();
            if (i % 50 == 49) model.fillOffsets(board, g, 0.25f);
        }
        learner.flush();
        model.fillOffsets(board, g, 0.25f);
        float after = errorRate(g, new Random(7), 3000);
        System.out.println("biased user error rate: " + before + " -> " + after);
        assertTrue("오타율 " + before + " → " + after, after < before * 0.75f);
    }

    private static float aimX(TouchGeometry g, int aim, Random rnd) {
        return g.cx(aim) + g.w(aim) * (0.1f + (float) rnd.nextGaussian() * 0.18f);
    }

    private static float aimY(TouchGeometry g, int aim, Random rnd) {
        return g.cy(aim) + g.h(aim) * (0.3f + (float) rnd.nextGaussian() * 0.15f);
    }

    /** 키보드 뷰처럼: 원래 사각형으로 고른 뒤 (빈 곳이면 가장 가까운 키), 학습한 오프셋으로 다시 판정한다. */
    private static int decide(TouchGeometry g, float x, float y) {
        int k0 = g.rawIndexAt(x, y);
        if (k0 < 0) {
            float best = Float.MAX_VALUE;
            for (int i = 0; i < g.count; i++) {
                float d = g.distToRect(i, x, y);
                if (d < best) {
                    best = d;
                    k0 = i;
                }
            }
        }
        return g.resolve(k0, x, y);
    }

    private static float errorRate(TouchGeometry g, Random rnd, int n) {
        int wrong = 0;
        for (int i = 0; i < n; i++) {
            int aim = rnd.nextInt(g.count);
            if (decide(g, aimX(g, aim, rnd), aimY(g, aim, rnd)) != aim) wrong++;
        }
        return wrong / (float) n;
    }

    // ---------------------------------------------------------------- 기능키

    /** 쿼티 글자 줄 + Shift·⌫(셋째 줄 양 끝), 스페이스바·엔터(맨 아래 줄). 키 폭 100, 높이 150. */
    static TouchGeometry qwertyWithFunctions() {
        TouchGeometry q = qwerty(100, 150);
        int n = q.count + 4;
        float[] l = new float[n], t = new float[n], r = new float[n], b = new float[n];
        int[] row = new int[n];
        String[] slot = new String[n], out = new String[n];
        for (int i = 0; i < q.count; i++) {
            l[i] = q.l[i];
            t[i] = q.t[i];
            r[i] = q.r[i];
            b[i] = q.b[i];
            row[i] = q.row[i];
            slot[i] = q.slot[i];
            out[i] = q.output[i];
        }
        Object[][] extra = {
                {0f, 300f, 150f, 450f, 2, "shift"}, {850f, 300f, 1000f, 450f, 2, "delete"},
                {250f, 450f, 750f, 600f, 3, "space"}, {750f, 450f, 1000f, 600f, 3, "enter"},
        };
        for (int k = 0; k < extra.length; k++) {
            int i = q.count + k;
            l[i] = (float) extra[k][0];
            t[i] = (float) extra[k][1];
            r[i] = (float) extra[k][2];
            b[i] = (float) extra[k][3];
            row[i] = (int) extra[k][4];
            slot[i] = (String) extra[k][5];
        }
        return new TouchGeometry(1000, 600, l, t, r, b, row, slot, out);
    }

    private static int slotIdx(TouchGeometry g, String name) {
        for (int i = 0; i < g.count; i++) if (name.equals(g.slot(i))) return i;
        return -1;
    }

    private static final class FnRig {
        final TouchModel model = new TouchModel(null);
        final TouchGeometry geo = qwertyWithFunctions();
        final TouchModel.Board board = model.board("", "fn", geo, 0);
        final TouchLearner learner = new TouchLearner(model);
        long now = 1000;

        FnRig() {
            learner.setEnabled(true, false);
        }

        int i(String name) {
            return slotIdx(geo, name);
        }

        void tap(String key, float x, float y) {
            now += 200;
            learner.tap(board, geo, "", i(key), x, y, 0f, 50f, now);
        }

        void tapCenter(String key) {
            tap(key, geo.cx(i(key)), geo.cy(i(key)));
        }

        void fn(String key, float x, float y, boolean textual) {
            now += 200;
            learner.functionTap(board, geo, "", i(key), x, y, textual, true, now);
        }

        void delete(float x, float y) {
            now += 200;
            learner.delete(board, geo, "", i("delete"), x, y, now);
        }

        void deleteCenter() {
            delete(geo.cx(i("delete")), geo.cy(i("delete")));
        }

        void shift(float x, float y, long after) {
            now += after;
            learner.shiftTap(board, geo, "", i("shift"), x, y, now);
        }

        float samples(String key) {
            return model.samples(board, key);
        }
    }

    @Test
    public void wideKeysNeverMoveSideways() {
        FnRig r = new FnRig();
        int space = r.i("space");
        assertTrue(r.geo.wide(space));
        assertFalse(r.geo.wide(r.i("shift")));   // 1.5칸: 넓은 키가 아니다
        for (int k = 0; k < 300; k++) r.model.learn(r.board, "space", 3, 0.5f, -0.3f, 1f);
        r.model.fillOffsets(r.board, r.geo, 0.25f);
        assertEquals(0f, r.geo.ox[space], 0f);
        assertTrue(r.geo.oy[space] < 0f);
        // 넓은 키는 가로 치우침을 재지 않는다.
        float[] rel = new float[2];
        r.geo.relative(space, r.geo.r[space] - 5, r.geo.cy(space), rel);
        assertEquals(0f, rel[0], 0f);
    }

    @Test
    public void spaceHitInsteadOfLetterAbove() {
        FnRig r = new FnRig();
        r.tapCenter("h");
        // b를 노렸는데 스페이스바 위쪽 끝이 눌렸다 → ⌫ → b.
        int b = r.i("b");
        r.fn("space", r.geo.cx(b), r.geo.t[r.i("space")] + 8, true);
        r.deleteCenter();
        r.tapCenter("b");
        assertTrue("b가 아래로 치우친 터치를 배운다", r.samples("b") >= TouchLearner.W_RETYPED);
        assertEquals("스페이스바는 맞게 누른 것으로 배우지 않는다", 0f, r.samples("space"), 0f);
        assertTrue("⌫는 일부러 누른 것", r.samples("delete") >= TouchLearner.W_CONFIRMED);
    }

    @Test
    public void spaceKeptIsConfirmed() {
        FnRig r = new FnRig();
        r.tapCenter("h");
        r.fn("space", r.geo.cx(r.i("space")), r.geo.cy(r.i("space")), true);
        r.tapCenter("i");
        assertEquals(TouchLearner.W_CONFIRMED, r.samples("space"), 1e-3f);
    }

    @Test
    public void letterHitInsteadOfSpace() {
        FnRig r = new FnRig();
        int b = r.i("b");
        r.tap("b", r.geo.cx(b), r.geo.b[b] - 8);   // b 아래쪽 끝
        r.deleteCenter();
        r.fn("space", r.geo.cx(r.i("space")), r.geo.cy(r.i("space")), true);
        assertTrue(r.samples("space") >= TouchLearner.W_RETYPED);
    }

    @Test
    public void deleteHitInsteadOfNeighbor() {
        FnRig r = new FnRig();
        r.tapCenter("n");
        // m을 노렸는데 ⌫ 왼쪽 끝이 눌려 n이 지워졌다 → n을 다시 치고 → m.
        int del = r.i("delete");
        r.delete(r.geo.l[del] + 6, r.geo.cy(del));
        r.tapCenter("n");
        r.tapCenter("m");
        assertTrue("m이 오른쪽으로 치우친 터치를 배운다", r.samples("m") >= TouchLearner.W_RETYPED);
        assertEquals("실수한 ⌫는 맞게 누른 것으로 배우지 않는다", 0f, r.samples("delete"), 0f);
    }

    @Test
    public void ordinaryDeleteIsConfirmed() {
        FnRig r = new FnRig();
        r.tapCenter("n");
        r.deleteCenter();
        r.tapCenter("m");
        assertEquals(TouchLearner.W_CONFIRMED, r.samples("delete"), 1e-3f);
    }

    @Test
    public void shiftTurnedOffThenNeighborLetter() {
        FnRig r = new FnRig();
        int shift = r.i("shift");
        float x = r.geo.r[shift] - 6, y = r.geo.cy(shift);   // Shift 오른쪽 끝 (z 쪽)
        r.shift(x, y, 100);
        r.shift(r.geo.cx(shift), y, 700);   // 잠시 뒤 다시 눌러 껐다
        r.tapCenter("z");
        assertTrue(r.samples("z") >= TouchLearner.W_RETYPED);
        assertEquals("끈 Shift만 맞게 누른 것", TouchLearner.W_CONFIRMED, r.samples("shift"), 1e-3f);
    }

    @Test
    public void quickDoubleShiftIsCapsLock() {
        FnRig r = new FnRig();
        int shift = r.i("shift");
        r.shift(r.geo.r[shift] - 6, r.geo.cy(shift), 100);
        r.shift(r.geo.cx(shift), r.geo.cy(shift), 200);   // Caps Lock
        r.tapCenter("z");
        assertEquals("Caps Lock은 실수가 아니다: z로 다시 배우지 않는다", 0f, r.samples("z"), 0f);
        assertEquals(2 * TouchLearner.W_CONFIRMED, r.samples("shift"), 1e-3f);
    }

    @Test
    public void fnKeyKeepsWordAndDeletePopsLetter() {
        FnRig r = new FnRig();
        int h = r.i("h");
        r.tap("h", r.geo.cx(h), r.geo.t[h] + 6);   // h 위쪽 끝 (y 쪽)
        now(r, 100);
        r.learner.functionTap(r.board, r.geo, "", r.i("enter"), 900, 500, false, false, r.now);   // 단어를 끊지 않는 기능키
        r.deleteCenter();
        r.tapCenter("y");
        assertTrue("⌫는 h를 지웠다: h 터치는 y를 노린 것", r.samples("y") >= TouchLearner.W_RETYPED);
    }

    private static void now(FnRig r, long add) {
        r.now += add;
    }

    @Test
    public void encodeDecodeNames() {
        Map<String, String> cases = new HashMap<>();
        cases.put("", "~");
        cases.put("a b", "a%0020b");
        for (Map.Entry<String, String> e : cases.entrySet()) {
            assertEquals(e.getValue(), TouchModel.enc(e.getKey()));
            assertEquals(e.getKey(), TouchModel.dec(e.getValue()));
        }
        assertEquals("ㄱ%~", TouchModel.dec(TouchModel.enc("ㄱ%~")));
    }
}
