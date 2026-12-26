package com.alternative_studios.newswipe.clipboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class ClipboardHistoryTest {
    private static final long HOUR = 60L * 60 * 1000;

    private static File tempFile() throws IOException {
        File f = File.createTempFile("clip", ".txt");
        f.delete();
        f.deleteOnExit();
        return f;
    }

    @Test
    public void newestFirstAndDeduplicated() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.add("a", 1);
        h.add("b", 2);
        h.add("a", 3);
        List<ClipboardHistory.Item> items = h.items(4);
        assertEquals(2, items.size());
        assertEquals("a", items.get(0).text);
        assertEquals("b", items.get(1).text);
    }

    @Test
    public void keepsAtMost30() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        for (int i = 0; i < 40; i++) h.add("t" + i, i);
        List<ClipboardHistory.Item> items = h.items(100);
        assertEquals(30, items.size());
        assertEquals("t39", items.get(0).text);
    }

    @Test
    public void expiresAfter24HoursUnlessPinned() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.add("old", 0);
        h.add("keep", 0);
        h.setPinned(h.items(0).get(0), true);   // "keep"
        h.add("new", 23 * HOUR);
        List<ClipboardHistory.Item> items = h.items(24 * HOUR + 1);
        assertEquals(2, items.size());
        assertEquals("keep", items.get(0).text);   // 고정 항목이 먼저
        assertEquals("new", items.get(1).text);
    }

    @Test
    public void persistsAcrossInstances() throws IOException {
        File f = tempFile();
        ClipboardHistory h = new ClipboardHistory(f);
        h.add("줄\n바꿈\t탭 \\ 역슬래시", 10);
        h.setPinned(h.items(10).get(0), true);
        ClipboardHistory h2 = new ClipboardHistory(f);
        List<ClipboardHistory.Item> items = h2.items(11);
        assertEquals(1, items.size());
        assertEquals("줄\n바꿈\t탭 \\ 역슬래시", items.get(0).text);
        assertTrue(items.get(0).pinned);
    }

    @Test
    public void ignoresBlankText() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.add("   ", 1);
        h.add(null, 1);
        assertEquals(0, h.items(2).size());
    }

    @Test
    public void pinIsLimited() throws IOException {
        File f = File.createTempFile("clip", ".txt");
        f.delete();
        ClipboardHistory h = new ClipboardHistory(f);
        for (int i = 0; i < ClipboardHistory.MAX_PINNED + 1; i++) h.add("t" + i, 1000 + i);
        List<ClipboardHistory.Item> items = h.items(2000);
        for (int i = 0; i < ClipboardHistory.MAX_PINNED; i++) assertTrue(h.setPinned(items.get(i), true));
        assertFalse(h.setPinned(items.get(ClipboardHistory.MAX_PINNED), true));
        assertTrue(h.setPinned(items.get(0), false));   // 하나 풀면 다시 고정할 수 있다
        assertTrue(h.setPinned(items.get(ClipboardHistory.MAX_PINNED), true));
    }

    @Test
    public void customLimits() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.setLimits(100, 30, 120, 30);
        for (int i = 0; i < 120; i++) h.add("t" + i, 1000 + i);
        List<ClipboardHistory.Item> items = h.items(2000);
        assertEquals(100, items.size());
        // 120시간으로 늘렸으니 100시간이 지나도 남아 있다.
        assertEquals(100, h.items(1000 + 100 * HOUR).size());
        for (int i = 0; i < 30; i++) assertTrue(h.setPinned(items.get(i), true));
        assertFalse(h.setPinned(items.get(30), true));
        // 줄이면 넘치는 오래된 항목과 기한이 지난 항목이 지워진다 (고정한 것은 남는다).
        h.setLimits(5, 5, 12, 10);
        assertEquals(35, h.items(2000).size());
        assertEquals(30, h.items(1000 + 13 * HOUR).size());
        assertEquals(10, h.maxPinned());
    }

    @Test
    public void limitsAreClamped() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.setLimits(1000, 1000, 1000, 1000);
        assertEquals(ClipboardHistory.PINNED_LIMIT, h.maxPinned());
        for (int i = 0; i < 150; i++) h.add("t" + i, 1000 + i);
        assertEquals(ClipboardHistory.ITEMS_LIMIT, h.items(2000).size());
        h.setLimits(1, 1, 1, 1);   // 단위보다 작은 값은 가장 작은 칸으로
        assertEquals(ClipboardHistory.COUNT_STEP, h.maxPinned());
        assertEquals(ClipboardHistory.COUNT_STEP, h.items(2000).size());
    }

    @Test
    public void pinAndRemoveWorkAfterReload() throws IOException {
        File f = File.createTempFile("clip", ".txt");
        f.delete();
        ClipboardHistory h = new ClipboardHistory(f);
        h.add("a", 1000);
        h.add("b", 1001);
        List<ClipboardHistory.Item> shown = h.items(2000);   // 화면이 들고 있는 항목
        h.release();                                         // 파일에서 다시 읽게 한다 (객체가 바뀐다)
        h.setPinned(shown.get(1), true);                      // "a"
        assertTrue(h.items(2000).get(0).pinned);
        assertEquals("a", h.items(2000).get(0).text);
        h.release();
        h.remove(shown.get(0));                               // "b"
        assertEquals(1, h.items(2000).size());
    }

    @Test
    public void firstPinnedMatchesTopOfPanel() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        assertEquals(null, h.firstPinned(1));
        h.add("a", 1);
        h.add("b", 2);
        h.add("c", 3);
        assertEquals(null, h.firstPinned(4));            // 고정한 것이 없다
        List<ClipboardHistory.Item> items = h.items(4);   // c, b, a
        h.setPinned(items.get(2), true);                  // a
        h.setPinned(items.get(1), true);                  // b
        assertEquals("b", h.firstPinned(5).text);         // 창 맨 위: 고정한 것 중 가장 최근(b)
        assertEquals("b", h.items(5).get(0).text);
    }

    private static String texts(List<ClipboardHistory.Item> items) {
        StringBuilder b = new StringBuilder();
        for (ClipboardHistory.Item i : items) b.append(i.text).append(i.pinned ? "*" : "").append(' ');
        return b.toString().trim();
    }

    /** a, b, c, d를 복사하고 d, c, b를 차례로 고정한다 → 고정 순서 b, c, d. */
    private static ClipboardHistory pinnedThree(File f) {
        ClipboardHistory h = new ClipboardHistory(f);
        h.add("a", 1);
        h.add("b", 2);
        h.add("c", 3);
        h.add("d", 4);
        for (String t : new String[]{"d", "c", "b"}) {
            for (ClipboardHistory.Item i : h.items(5)) if (i.text.equals(t)) h.setPinned(i, true);
        }
        return h;
    }

    private static ClipboardHistory.Item item(ClipboardHistory h, String text) {
        for (ClipboardHistory.Item i : h.items(5)) if (i.text.equals(text)) return i;
        throw new AssertionError(text);
    }

    @Test
    public void movePinnedReordersAndPersists() throws IOException {
        File f = tempFile();
        ClipboardHistory h = pinnedThree(f);
        assertEquals("b* c* d* a", texts(h.items(5)));
        assertTrue(h.movePinned(item(h, "b"), 2));
        assertEquals("c* d* b* a", texts(h.items(5)));
        assertTrue(h.movePinned(item(h, "b"), 0));
        assertEquals("b* c* d* a", texts(h.items(5)));
        assertTrue(h.movePinned(item(h, "c"), 99));        // 범위 밖은 끝으로
        assertEquals("b* d* c* a", texts(h.items(5)));
        assertEquals("b", h.firstPinned(5).text);
        assertFalse(h.movePinned(item(h, "c"), 2));        // 이미 그 자리
        assertFalse(h.movePinned(item(h, "a"), 0));        // 고정하지 않은 항목은 옮기지 않는다
        assertEquals("b* d* c* a", texts(new ClipboardHistory(f).items(5)));   // 다시 읽어도 같다
    }

    @Test
    public void movePinnedWorksAfterReload() throws IOException {
        ClipboardHistory h = pinnedThree(tempFile());
        ClipboardHistory.Item shown = item(h, "d");
        h.release();
        assertTrue(h.movePinned(shown, 0));
        assertEquals("d* b* c* a", texts(h.items(5)));
    }

    @Test
    public void copyingPinnedItemAgainKeepsItsPlace() throws IOException {
        ClipboardHistory h = pinnedThree(tempFile());
        h.movePinned(item(h, "d"), 0);                      // d b c
        h.add("c", 10);
        h.add("e", 11);
        assertEquals("d* b* c* e a", texts(h.items(12)));
        assertEquals(10, item(h, "c").time);                // 시각은 새로 한다
    }

    @Test
    public void unpinnedItemGoesBackByTime() throws IOException {
        ClipboardHistory h = pinnedThree(tempFile());
        h.add("e", 5);
        h.setPinned(item(h, "c"), false);
        assertEquals("b* d* e c a", texts(h.items(6)));
        h.setPinned(item(h, "a"), true);                    // 새로 고정한 것은 맨 앞
        assertEquals("a* b* d* e c", texts(h.items(6)));
    }

    @Test
    public void oldFileWithMixedOrderIsReadPinnedFirst() throws IOException {
        File f = tempFile();
        try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(f),
                java.nio.charset.StandardCharsets.UTF_8)) {
            w.write("0\t4\tx\n1\t3\tp\n0\t2\ty\n1\t1\tq\n");
        }
        ClipboardHistory h = new ClipboardHistory(f);
        assertEquals("p* q* x y", texts(h.items(5)));
        assertTrue(h.movePinned(item(h, "q"), 0));
        h.add("z", 6);
        assertEquals("q* p* z x y", texts(new ClipboardHistory(f).items(7)));
    }

    @Test
    public void replaceAllKeepsPinnedOrder() throws IOException {
        ClipboardHistory h = pinnedThree(tempFile());
        h.movePinned(item(h, "d"), 0);                      // d b c
        ClipboardHistory other = new ClipboardHistory(tempFile());
        other.add("old", 9);
        other.replaceAll(h.snapshot(5), 5);
        assertEquals("d* b* c* a", texts(other.items(5)));
    }

    @Test
    public void withPinnedMovedMatchesMovePinned() throws IOException {
        ClipboardHistory h = pinnedThree(tempFile());
        List<ClipboardHistory.Item> shown = h.items(5);
        List<ClipboardHistory.Item> moved = ClipboardHistory.withPinnedMoved(shown, shown.get(0), null, 2);
        assertEquals("c* d* b* a", texts(moved));
        assertEquals("b* c* d* a", texts(shown));           // 원래 목록은 그대로
        h.movePinned(shown.get(0), 2);
        assertEquals(texts(moved), texts(h.items(5)));
        assertEquals("c* d* b* a", texts(ClipboardHistory.withPinnedMoved(moved, shown.get(3), null, 0)));   // 고정 안 된 항목은 그대로
    }

    @Test
    public void movePinnedFollowsItemBeforeEvenIfPinsChanged() throws IOException {
        ClipboardHistory h = pinnedThree(tempFile());          // b c d a
        List<ClipboardHistory.Item> shown = h.items(5);        // 화면이 그린 목록
        // 화면을 그린 뒤 a가 고정되어 맨 앞에 들어왔다 (화면은 아직 모른다).
        h.setPinned(item(h, "a"), true);                         // a b c d
        // 화면에서 b를 c 뒤(고정 항목 사이 1번째)로 옮겼다.
        assertTrue(h.movePinned(shown.get(0), shown.get(1), 1));
        assertEquals("a* c* b* d*", texts(h.items(5)));          // 번호(1)가 아니라 c 바로 뒤
        // 기준 항목이 사라졌으면 번호로 옮긴다.
        h.remove(item(h, "c"));
        assertTrue(h.movePinned(item(h, "d"), shown.get(1), 0));
        assertEquals("d* a* b*", texts(h.items(5)));
        // 기준 항목이 고정돼 있지 않아도 번호로 옮긴다.
        h.add("e", 6);
        assertTrue(h.movePinned(item(h, "b"), item(h, "e"), 0));
        assertEquals("b* d* a* e", texts(h.items(7)));
    }

    @Test
    public void pinningDoesNotChangeItemsTheScreenHolds() throws IOException {
        ClipboardHistory h = pinnedThree(tempFile());
        ClipboardHistory.Item a = item(h, "a");
        ClipboardHistory.Item b = item(h, "b");
        h.setPinned(a, true);
        h.setPinned(b, false);
        assertFalse(a.pinned);                                  // 화면의 객체는 그대로 (다른 스레드에서 바뀌지 않는다)
        assertTrue(b.pinned);
        assertTrue(item(h, "a").pinned);
        assertFalse(item(h, "b").pinned);
    }

    @Test
    public void snapshotAndReplaceAllKeepPinnedAndTabs() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.add("a\tb\nc", 1);
        h.add("b", 2);
        h.setPinned(h.items(3).get(1), true);             // a\tb\nc 고정
        List<String[]> snap = h.snapshot(3);

        ClipboardHistory other = new ClipboardHistory(tempFile());
        other.add("old", 1);
        assertEquals(2, other.replaceAll(snap, 3));
        List<ClipboardHistory.Item> items = other.items(3);
        assertEquals("a\tb\nc", items.get(0).text);      // 고정 항목이 먼저
        assertTrue(items.get(0).pinned);
        assertEquals("b", items.get(1).text);
        assertFalse(items.get(1).pinned);
    }

    // ---------------------------------------------------------------- 사진

    private static File tempDir() throws IOException {
        File d = File.createTempFile("clipdir", "");
        d.delete();
        d.mkdirs();
        return d;
    }

    private static String id(int n) {
        return String.format("%032x", n);
    }

    /** ClipImages가 하는 것처럼 원본·미리보기 파일을 둔다. */
    private static void putImage(ClipboardHistory h, int n) throws IOException {
        h.imageDir().mkdirs();
        ClipboardHistory.original(h.imageDir(), id(n)).createNewFile();
        ClipboardHistory.thumbnail(h.imageDir(), id(n)).createNewFile();
    }

    private static boolean hasFiles(ClipboardHistory h, int n) {
        return ClipboardHistory.original(h.imageDir(), id(n)).exists()
                || ClipboardHistory.thumbnail(h.imageDir(), id(n)).exists();
    }

    @Test
    public void imagesPersistAndDeduplicate() throws IOException {
        File f = new File(tempDir(), "clipboard.txt");
        ClipboardHistory h = new ClipboardHistory(f);
        putImage(h, 1);
        h.addImage(id(1), "image/png", 1);
        h.add("text", 2);
        h.addImage(id(1), "image/png", 3);   // 같은 사진은 앞으로 옮긴다
        List<ClipboardHistory.Item> items = new ClipboardHistory(f).items(4);
        assertEquals(2, items.size());
        assertTrue(items.get(0).isImage());
        assertEquals(id(1), items.get(0).text);
        assertEquals("image/png", items.get(0).mime);
        assertFalse(items.get(1).isImage());
    }

    @Test
    public void textEqualToImageNameIsSeparate() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        putImage(h, 1);
        h.addImage(id(1), "image/jpeg", 1);
        h.add(id(1), 2);
        assertEquals(2, h.items(3).size());
        h.remove(h.items(3).get(0));         // 텍스트만 지운다
        assertEquals(1, h.items(3).size());
        assertTrue(h.items(3).get(0).isImage());
        assertTrue(hasFiles(h, 1));
    }

    @Test
    public void keepsAtMost5UnpinnedImagesAndDeletesFiles() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        putImage(h, 0);
        h.addImage(id(0), "image/png", 0);
        h.setPinned(h.items(0).get(0), true);   // 고정한 사진은 개수에 넣지 않는다
        for (int i = 1; i <= 7; i++) {
            putImage(h, i);
            h.addImage(id(i), "image/png", i);
            h.add("t" + i, i);
        }
        List<ClipboardHistory.Item> items = h.items(10);
        int images = 0;
        for (ClipboardHistory.Item i : items) if (i.isImage()) images++;
        assertEquals(ClipboardHistory.MAX_IMAGES + 1, images);
        assertEquals(7 + ClipboardHistory.MAX_IMAGES + 1, items.size());   // 텍스트는 그대로
        assertTrue(hasFiles(h, 0));
        assertFalse(hasFiles(h, 1));
        assertFalse(hasFiles(h, 2));
        assertTrue(hasFiles(h, 3));
    }

    @Test
    public void expiredImageFilesAreDeleted() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        putImage(h, 1);
        putImage(h, 2);
        h.addImage(id(1), "image/png", 0);
        h.addImage(id(2), "image/png", 0);
        h.setPinned(h.items(0).get(0), true);   // 2 고정
        h.prune(24 * HOUR + 1);
        assertFalse(hasFiles(h, 1));
        assertTrue(hasFiles(h, 2));
        assertEquals(1, h.items(24 * HOUR + 1).size());
    }

    @Test
    public void removeAndClearDeleteFiles() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        for (int i = 1; i <= 3; i++) {
            putImage(h, i);
            h.addImage(id(i), "image/gif", i);
        }
        h.setPinned(h.items(4).get(0), true);   // 3 고정
        h.remove(h.items(4).get(1));            // 2 삭제
        assertFalse(hasFiles(h, 2));
        h.clearUnpinned();                      // 1 삭제
        assertFalse(hasFiles(h, 1));
        assertTrue(hasFiles(h, 3));
        h.clearAll();
        assertFalse(hasFiles(h, 3));
        assertFalse(h.imageDir().exists());
    }

    @Test
    public void pruneDeletesOrphansAndMissingOriginals() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        putImage(h, 1);
        putImage(h, 2);
        h.addImage(id(1), "image/png", 1);
        h.addImage(id(2), "image/png", 1);
        putImage(h, 9);                                                  // 기록에 없는 파일
        ClipboardHistory.original(h.imageDir(), id(2)).delete();         // 원본이 사라진 사진
        h.prune(2);
        assertFalse(hasFiles(h, 9));
        assertFalse(hasFiles(h, 2));
        assertEquals(1, h.items(2).size());
    }

    @Test
    public void backupSkipsImagesAndImportKeepsThem() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        putImage(h, 1);
        h.add("old", 1);
        h.addImage(id(1), "image/png", 2);
        List<String[]> snap = h.snapshot(3);
        assertEquals(1, snap.size());
        assertEquals("old", snap.get(0)[0]);
        h.replaceAll(java.util.Collections.singletonList(new String[]{"new", "3", "0"}), 4);
        List<ClipboardHistory.Item> items = h.items(4);
        assertEquals(2, items.size());
        assertEquals("new", items.get(0).text);
        assertTrue(items.get(1).isImage());
    }

    @Test
    public void rejectsBadNamesAndTypes() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        h.addImage("../../etc", "image/png", 1);
        h.addImage(id(1), "text/plain", 1);
        assertEquals(0, h.items(2).size());
        assertFalse(ClipboardHistory.isImageId(id(1).toUpperCase().replace('0', 'A')));
        assertEquals("image/png", ClipboardHistory.cleanMime("image/PNG"));
        assertEquals(null, ClipboardHistory.cleanMime("image/png\tx"));
    }

    @Test
    public void clearImagesRemovesPinnedImagesAndKeepsText() throws IOException {
        ClipboardHistory h = new ClipboardHistory(new File(tempDir(), "clipboard.txt"));
        putImage(h, 1);
        putImage(h, 2);
        h.addImage(id(1), "image/png", 1);
        h.addImage(id(2), "image/png", 2);
        h.add("text", 3);
        h.setPinned(h.items(4).get(1), true);   // 사진 2 고정
        h.clearImages();
        List<ClipboardHistory.Item> items = h.items(4);
        assertEquals(1, items.size());
        assertEquals("text", items.get(0).text);
        assertFalse(hasFiles(h, 1));
        assertFalse(hasFiles(h, 2));
        assertFalse(h.imageDir().exists());
    }

    // ---------------------------------------------------------------- 서식(HTML)

    @Test
    public void htmlSurvivesReloadPinAndMove() throws IOException {
        File f = tempFile();
        ClipboardHistory h = new ClipboardHistory(f);
        String html = "<h1>제목</h1>\n<p>a\tb \\n</p>";
        h.add("제목\na\tb", html, 1);
        h.add("plain", 2);
        ClipboardHistory.Item it = item(new ClipboardHistory(f), "제목\na\tb");
        assertEquals(html, it.html);
        assertEquals(null, item(h, "plain").html);
        h.setPinned(it, true);
        h.setPinned(item(h, "plain"), true);
        h.movePinned(it, 0);
        List<ClipboardHistory.Item> items = new ClipboardHistory(f).items(3);
        assertEquals("제목\na\tb", items.get(0).text);
        assertEquals(html, items.get(0).html);
        assertTrue(items.get(0).pinned);
        assertFalse(items.get(0).isImage());
    }

    @Test
    public void latestCopyDecidesHtml() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.add("a", "<b>a</b>", 1);
        h.add("a", 2);
        assertEquals(1, h.items(3).size());
        assertEquals(null, item(h, "a").html);
        h.add("a", "<i>a</i>", 3);
        assertEquals("<i>a</i>", item(h, "a").html);
    }

    @Test
    public void tooLongHtmlIsDroppedButTextKept() throws IOException {
        ClipboardHistory h = new ClipboardHistory(tempFile());
        h.add("a", "x".repeat(ClipboardHistory.MAX_HTML + 1), 1);
        assertEquals(null, item(h, "a").html);
        h.add("t".repeat(ClipboardHistory.MAX_LENGTH + 1), "<p>t</p>", 2);
        assertEquals(null, h.items(3).get(0).html);   // 잘린 텍스트에 전체 서식을 붙이지 않는다
        // 모두 합친 한도를 넘으면 오래된 항목의 서식부터 뺀다
        String big = "y".repeat(ClipboardHistory.MAX_HTML);
        int fit = ClipboardHistory.MAX_HTML_TOTAL / ClipboardHistory.MAX_HTML;
        for (int i = 0; i <= fit; i++) h.add("n" + i, big, 3 + i);
        assertEquals(null, item(h, "n0").html);
        for (int i = 1; i <= fit; i++) assertEquals(big, item(h, "n" + i).html);
    }
}
