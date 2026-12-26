package com.alternative_studios.newswipe;

import android.os.Debug;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 키보드 프로세스의 메모리 내역 (정보 › 메모리 사용량). ADB 없이도 어디에 메모리를 쓰는지 볼 수 있게 한다.
 *
 * <p>키보드는 내려가 있는 동안 15초가 지나면 다시 만들 수 있는 것(사전, 이모지·클립보드 창, 그림자 비트맵 등)을 놓아 준다
 * ({@code NewSwipeIME.releaseWhileHidden}). 사용자가 메모리 사용량 창에서 기록을 켰으면({@link Prefs#memoryLog}) 그때 놓기 전과,
 * 놓고 GC를 돌린 뒤를 한 번씩 재어 여기에 남긴다 (내려간 동안 한 번, 백그라운드 스레드에서). 재는 데 /proc를 읽어 시간이 걸리므로
 * 기록을 켜지 않으면 재지 않는다. 설정 화면은 키보드와 같은 프로세스라서 화면을 연 채 잰 '지금' 값에는 설정 화면의 몫도 들어간다.
 *
 * <p>기록은 이 앱만 읽는 파일에 최근 {@link #KEEP}개만 둔다 (설정 내보내기·백업에 섞이지 않는다). 숫자는 KB.
 */
public final class MemoryReport {
    private MemoryReport() {
    }

    static final String FILE = "memory_log.txt";
    static final int KEEP = 16;

    /** 잰 값 하나 (KB). */
    public static final class Snapshot {
        public final long time;
        /** 언제 잰 것인지 (화면에 그대로 보인다). 줄바꿈·탭은 넣지 않는다. */
        public final String label;
        public final int total, java, nativeHeap, graphics, code, stack, other, system;

        public Snapshot(long time, String label, int total, int java, int nativeHeap, int graphics, int code,
                        int stack, int other, int system) {
            this.time = time;
            this.label = label.replace('\t', ' ').replace('\n', ' ');
            this.total = total;
            this.java = java;
            this.nativeHeap = nativeHeap;
            this.graphics = graphics;
            this.code = code;
            this.stack = stack;
            this.other = other;
            this.system = system;
        }

        String encode() {
            return time + "\t" + label + "\t" + total + "\t" + java + "\t" + nativeHeap + "\t" + graphics + "\t" + code
                    + "\t" + stack + "\t" + other + "\t" + system;
        }

        /** 깨진 줄이면 null. */
        static Snapshot decode(String line) {
            String[] f = line.split("\t", -1);
            if (f.length != 10) return null;
            try {
                int[] n = new int[8];
                for (int i = 0; i < 8; i++) n[i] = Integer.parseInt(f[i + 2]);
                return new Snapshot(Long.parseLong(f[0]), f[1], n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7]);
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    /** 이 프로세스의 메모리를 잰다 (/proc를 읽어 수십 ms가 걸릴 수 있으니 백그라운드 스레드에서). */
    public static Snapshot measure(String label) {
        Debug.MemoryInfo mi = new Debug.MemoryInfo();
        Debug.getMemoryInfo(mi);
        // Allocator bytes are diagnostic only. They overlap PSS and must not be added to it.
        String allocation = L.t("네이티브 할당 ", "Native allocated ")
                + mb((int) (Debug.getNativeHeapAllocatedSize() / 1024));
        Runtime runtime = Runtime.getRuntime();
        String used = L.t("Java 사용 ", "Java used ")
                + mb((int) ((runtime.totalMemory() - runtime.freeMemory()) / 1024));
        return new Snapshot(System.currentTimeMillis(), label + " · " + allocation + " · " + used, mi.getTotalPss(),
                stat(mi, "summary.java-heap"), stat(mi, "summary.native-heap"), stat(mi, "summary.graphics"),
                stat(mi, "summary.code"), stat(mi, "summary.stack"), stat(mi, "summary.private-other"),
                stat(mi, "summary.system"));
    }

    private static int stat(Debug.MemoryInfo mi, String key) {
        try {
            String v = mi.getMemoryStat(key);
            return v == null ? 0 : Integer.parseInt(v.trim());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** 기록에 더한다 (최근 KEEP개만 남긴다). */
    public static synchronized void record(File filesDir, Snapshot s) {
        List<String> lines = new ArrayList<>();
        for (Snapshot old : history(filesDir)) lines.add(old.encode());
        lines.add(s.encode());
        while (lines.size() > KEEP) lines.remove(0);
        StringBuilder b = new StringBuilder();
        for (String l : lines) b.append(l).append('\n');
        File f = new File(filesDir, FILE), tmp = new File(filesDir, FILE + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp)) {
            out.write(b.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            return;
        }
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(f);
    }

    /** 남겨 둔 기록을 지운다 (기록을 끌 때). */
    public static synchronized void clear(File filesDir) {
        //noinspection ResultOfMethodCallIgnored
        new File(filesDir, FILE).delete();
        //noinspection ResultOfMethodCallIgnored
        new File(filesDir, FILE + ".tmp").delete();
    }

    /** 남겨 둔 기록 (오래된 것부터). */
    public static synchronized List<Snapshot> history(File filesDir) {
        List<Snapshot> out = new ArrayList<>();
        File f = new File(filesDir, FILE);
        if (!f.isFile() || f.length() > 64 * 1024) return out;
        String text;
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int n = 0;
            for (int r; n < buf.length && (r = in.read(buf, n, buf.length - n)) > 0; ) n += r;
            text = new String(buf, 0, n, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return out;
        }
        for (String line : text.split("\n")) {
            Snapshot s = Snapshot.decode(line);
            if (s != null) out.add(s);
        }
        return out;
    }

    /** 화면에 보일 글 (두 줄: 이름과 합계, 내역). */
    public static String format(Snapshot s) {
        String when = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.ROOT).format(new Date(s.time));
        return s.label + "  " + when + "\n"
                + L.t("  합계 ", "  Total ") + mb(s.total) + "\n"
                + "  " + L.t("Java 힙 ", "Java heap ") + mb(s.java) + " · " + L.t("네이티브 ", "Native ") + mb(s.nativeHeap)
                + " · " + L.t("그래픽 ", "Graphics ") + mb(s.graphics) + "\n"
                + "  " + L.t("코드 ", "Code ") + mb(s.code) + " · " + L.t("스택 ", "Stack ") + mb(s.stack)
                + " · " + L.t("기타 ", "Other ") + mb(s.other) + " · " + L.t("시스템 ", "System ") + mb(s.system);
    }

    static String mb(int kb) {
        return String.format(Locale.ROOT, "%.1fMB", kb / 1024.0);
    }
}
