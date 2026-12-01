package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.List;

public class MemoryReportTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static MemoryReport.Snapshot snap(long time, String label) {
        return new MemoryReport.Snapshot(time, label, 70_000, 20_000, 15_000, 10_000, 12_000, 1_000, 5_000, 7_000);
    }

    @Test
    public void keepsOnlyTheNewestRecords() throws Exception {
        File dir = tmp.newFolder();
        for (int i = 0; i < MemoryReport.KEEP + 3; i++) MemoryReport.record(dir, snap(i, "s" + i));
        List<MemoryReport.Snapshot> h = MemoryReport.history(dir);
        assertEquals(MemoryReport.KEEP, h.size());
        assertEquals("s3", h.get(0).label);
        assertEquals("s" + (MemoryReport.KEEP + 2), h.get(h.size() - 1).label);
        assertEquals(15_000, h.get(0).nativeHeap);
    }

    @Test
    public void labelCannotBreakTheFile() throws Exception {
        File dir = tmp.newFolder();
        MemoryReport.record(dir, snap(1, "a\tb\nc"));
        List<MemoryReport.Snapshot> h = MemoryReport.history(dir);
        assertEquals(1, h.size());
        assertEquals("a b c", h.get(0).label);
    }

    @Test
    public void brokenLinesAreSkipped() {
        assertNull(MemoryReport.Snapshot.decode("garbage"));
        assertNull(MemoryReport.Snapshot.decode("1\tx\t1\t2\t3\t4\t5\t6\t7\tnope"));
        assertTrue(MemoryReport.history(new File("/nonexistent-dir")).isEmpty());
    }

    @Test
    public void formatsMegabytes() {
        assertEquals("68.4MB", MemoryReport.mb(70_000));
        assertTrue(MemoryReport.format(snap(0, "x")).contains("68.4MB"));
    }
}
