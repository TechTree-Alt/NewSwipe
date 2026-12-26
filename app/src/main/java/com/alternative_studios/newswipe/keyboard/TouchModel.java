package com.alternative_studios.newswipe.keyboard;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * '적응형 인식 범위'의 학습 값. 키마다 '실제로 누르는 자리'가 키 가운데에서 얼마나 떨어져 있는지를
 * 키 폭·높이에 대한 비율로 기억한다 (픽셀이 아니므로 키보드 높이·여백·키 간격을 바꿔도 그대로 쓴다).
 *
 * <ul>
 *   <li>세트: 화면(프로필)·자세(한 손 모드 등)·자판 배열마다 따로 둔다 ({@link Board}). 최근에 쓴 {@link #MAX_BOARDS}개만 남긴다.</li>
 *   <li>묶음 보정: 키마다의 값은 데이터가 적을 때 같은 줄의 값을, 줄의 값은 자판 전체의 값을 따른다 (PRIOR개만큼 섞는다).
 *       손가락이 전체적으로 아래로 치우치는 사람은 몇십 타만 쳐도 전체 값이 먼저 반영된다.</li>
 *   <li>최근 위주: 키마다 최근 N_MAX번 정도의 터치가 주로 반영된다 (쥐는 법이 바뀌어도 따라간다).</li>
 *   <li>배치 변경: 키가 키 크기의 절반 넘게 옮겨지면 그 키의 값만 버린다. 크기가 20% 넘게 바뀌면 절반만 믿는다.</li>
 *   <li>밀기 보정({@link #tuning}): 화면·자세마다 아래·위 밀기 판정 비율(왼쪽·오른쪽 절반)과 미는 거리에 곱할 값.</li>
 * </ul>
 * 글자 내용이나 치는 순서는 기억하지 않는다. 키보드 서비스와 설정 화면이 같은 프로세스에서 하나를 같이 쓴다.
 */
public final class TouchModel {
    static final int MAX_BOARDS = 16;
    static final int MAX_KEYS = 160;
    static final int MAX_ROWS = 16;
    /**
     * 인식 범위가 옮겨 갈 수 있는 가장 먼 거리 (키 크기에 대한 비율). 키 가운데 50%(고정 영역)는 늘 그 키라, 이웃 키의
     * 가장자리 25% 띠까지만 가져올 수 있다. 얼마나 옮길지는 배운 값과 데이터 양(묶음 보정)이 정한다.
     */
    public static final float LIMIT = 0.25f;
    /** 묶음 값과 섞는 양 (이만큼 터치가 쌓이면 자기 값과 묶음 값을 반씩 믿는다). */
    static final float PRIOR = 20f;
    /** 키마다 셈하는 터치 수의 상한 (넘으면 오래된 것의 비중이 줄어든다). */
    static final float N_MAX = 300f;
    /** 한 번의 관찰이 가질 수 있는 가장 큰 차이 (키 크기에 대한 비율). */
    static final float OBS_MAX = 1f;
    /** 밀기 판정 비율에 곱하는 값의 범위와 한 번에 바꾸는 비율. */
    static final float RATIO_MIN = 0.8f, RATIO_MAX = 1.2f, RATIO_STEP = 0.05f;
    /** 미는 거리에 곱하는 값의 범위와 한 번에 바꾸는 비율. */
    static final float DIST_MIN = 0.75f, DIST_MAX = 1.25f, DIST_STEP = 0.05f;

    /** tuning() 배열의 자리: 아래 판정 비율(왼쪽, 오른쪽 절반), 위 판정 비율(왼쪽, 오른쪽), 미는 거리. */
    public static final int T_DOWN_L = 0, T_DOWN_R = 1, T_UP_L = 2, T_UP_R = 3, T_DIST = 4, T_SIZE = 5;

    static final class KeyStat {
        int row;
        float n, mx, my;
        /** 마지막으로 본 자리와 크기 (키보드 폭·높이에 대한 비율). */
        float cx, cy, w, h;
    }

    /** 자판 배열 하나(화면·자세별)의 학습 값. */
    public static final class Board {
        final String profile, signature;
        long lastUsed;
        /** 학습에 쓴 터치 수 (상한 없음, 설정 화면에 보인다). */
        long total;
        float gN, gX, gY;
        final float[] rN = new float[MAX_ROWS], rX = new float[MAX_ROWS], rY = new float[MAX_ROWS];
        final Map<String, KeyStat> keys = new LinkedHashMap<>();

        Board(String profile, String signature) {
            this.profile = profile;
            this.signature = signature;
        }

        public long total() {
            return total;
        }
    }

    private static TouchModel shared;

    public static synchronized TouchModel shared(File filesDir) {
        if (shared == null) shared = new TouchModel(new File(filesDir, "touch_model.txt"));
        return shared;
    }

    private final File file;
    private final List<Board> boards = new ArrayList<>();
    private final Map<String, float[]> tunings = new LinkedHashMap<>();
    private boolean loaded, dirty;
    private int version;
    /** 세트가 통째로 바뀔 때(파일 읽기, 가져오기, 초기화)마다 늘어난다: 쓰던 세트를 다시 찾아야 한다. */
    private int epoch;

    /** 파일 쓰기를 한 번에 하나씩 한다. 이것을 먼저 잡고 this를 잡는다 (거꾸로 잡으면 서로 기다릴 수 있다). */
    private final Object writeLock = new Object();

    TouchModel(File file) {
        this.file = file;
        this.loaded = file == null;   // 파일이 없는 모델(테스트)은 읽을 것이 없다
    }

    /** 바뀔 때마다 늘어나는 번호 (판정용 오프셋을 다시 구할지 정한다). */
    public synchronized int version() {
        return version;
    }

    public synchronized int epoch() {
        return epoch;
    }

    private void changed() {
        version++;
        dirty = true;
    }

    // ---------------------------------------------------------------- 세트

    /**
     * 화면·자세 profile에서 배열 signature의 세트를 쓴다 (없으면 만든다). 지금 자리 geo와 견주어 옮겨진 키의 값은 버린다.
     * 새로 만들 때는 같은 화면·자세에서 가장 최근에 쓴 세트의 전체·줄 값과, 이름과 자리가 같은 키의 값을 이어받는다.
     */
    public synchronized Board board(String profile, String signature, TouchGeometry geo, long now) {
        Board found = null;
        for (Board b : boards) {
            if (b.profile.equals(profile) && b.signature.equals(signature)) {
                found = b;
                break;
            }
        }
        boolean fresh = found == null;
        if (fresh) {
            found = new Board(profile, signature);
            Board seed = null;
            for (Board b : boards) if (b.profile.equals(profile) && (seed == null || b.lastUsed > seed.lastUsed)) seed = b;
            if (seed != null) {
                found.gN = seed.gN;
                found.gX = seed.gX;
                found.gY = seed.gY;
                System.arraycopy(seed.rN, 0, found.rN, 0, MAX_ROWS);
                System.arraycopy(seed.rX, 0, found.rX, 0, MAX_ROWS);
                System.arraycopy(seed.rY, 0, found.rY, 0, MAX_ROWS);
                for (int i = 0; i < geo.count; i++) {
                    KeyStat s = seed.keys.get(geo.slot[i]);
                    if (s == null || moved(s, geo, i)) continue;
                    KeyStat c = new KeyStat();
                    c.row = geo.row[i];
                    c.n = s.n;
                    c.mx = s.mx;
                    c.my = s.my;
                    found.keys.put(geo.slot[i], c);
                }
            }
            boards.add(found);
            if (boards.size() > MAX_BOARDS) {
                // 배운 것이 없는 세트(보기만 한 기호 자판 등)를 먼저, 그다음 가장 오래 쓰지 않은 세트를 버린다.
                Board oldest = null;
                for (Board b : boards) {
                    if (b == found) continue;
                    if (oldest == null || empty(b) && !empty(oldest)
                            || empty(b) == empty(oldest) && b.lastUsed < oldest.lastUsed) oldest = b;
                }
                boards.remove(oldest);
            }
        }
        found.lastUsed = now;
        boolean any = fresh;
        for (int i = 0; i < geo.count; i++) {
            KeyStat s = found.keys.get(geo.slot[i]);
            if (s == null) {
                // 자리를 먼저 적어 둔다: 배우기 시작한 뒤에 키가 옮겨지면 알아챈다.
                if (found.keys.size() >= MAX_KEYS) continue;
                s = new KeyStat();
                found.keys.put(geo.slot[i], s);
            }
            if (s.w > 0f && moved(s, geo, i)) {
                s.n = 0f;
                s.mx = s.my = 0f;
                any = true;
            } else if (s.w > 0f && resized(s, geo, i)) {
                s.n *= 0.5f;
                any = true;
            }
            float cx = geo.cx(i) / geo.width, cy = geo.cy(i) / geo.height, w = geo.w(i) / geo.width, h = geo.h(i) / geo.height;
            if (s.cx != cx || s.cy != cy || s.w != w || s.h != h || s.row != geo.row[i]) any = true;
            s.cx = cx;
            s.cy = cy;
            s.w = w;
            s.h = h;
            s.row = geo.row[i];
        }
        if (any) changed();
        return found;
    }

    /** 배운 것이 없는 세트 (자리만 적어 두었다). */
    private static boolean empty(Board b) {
        return b.gN <= 0f;
    }

    /** 키가 키 크기의 절반 넘게 옮겨졌는지. */
    private static boolean moved(KeyStat s, TouchGeometry geo, int i) {
        if (s.w <= 0f) return false;
        float cx = geo.cx(i) / geo.width, cy = geo.cy(i) / geo.height;
        return Math.abs(cx - s.cx) > s.w * 0.5f || Math.abs(cy - s.cy) > s.h * 0.5f;
    }

    /** 키 크기가 20% 넘게 바뀌었는지. */
    private static boolean resized(KeyStat s, TouchGeometry geo, int i) {
        float w = geo.w(i) / geo.width, h = geo.h(i) / geo.height;
        return Math.abs(w - s.w) > s.w * 0.2f || Math.abs(h - s.h) > s.h * 0.2f;
    }

    // ---------------------------------------------------------------- 학습

    /**
     * 세트 b의 키 slot(줄 row)을 노렸는데 키 가운데에서 (u, v)(키 크기에 대한 비율)만큼 떨어진 자리를 눌렀다고 배운다.
     * weight는 그 관찰을 얼마나 믿는지 (확정한 단어 1, 고쳐 친 키 3 등).
     */
    public synchronized void learn(Board b, String slot, int row, float u, float v, float weight) {
        // 파일을 읽기 전에는 배우지 않는다: 읽으며 같은 세트를 파일의 것으로 바꾸므로 그사이 배운 것은 어차피 사라진다.
        if (!loaded || b == null || slot == null || weight <= 0f || !Float.isFinite(u) || !Float.isFinite(v)) return;
        u = clamp(u, -OBS_MAX, OBS_MAX);
        v = clamp(v, -OBS_MAX, OBS_MAX);
        KeyStat s = b.keys.get(slot);
        if (s == null) {
            if (b.keys.size() >= MAX_KEYS) return;
            s = new KeyStat();
            s.row = row;
            b.keys.put(slot, s);
        }
        s.n = Math.min(N_MAX, s.n + weight);
        s.mx += weight / s.n * (u - s.mx);
        s.my += weight / s.n * (v - s.my);
        if (row >= 0 && row < MAX_ROWS) {
            b.rN[row] = Math.min(N_MAX, b.rN[row] + weight);
            b.rX[row] += weight / b.rN[row] * (u - b.rX[row]);
            b.rY[row] += weight / b.rN[row] * (v - b.rY[row]);
        }
        b.gN = Math.min(N_MAX, b.gN + weight);
        b.gX += weight / b.gN * (u - b.gX);
        b.gY += weight / b.gN * (v - b.gY);
        b.total++;
        changed();
    }

    /** 세트 b에서 키 slot의 오프셋 (키 크기에 대한 비율, 묶음 보정 뒤, 한도 전). out[0] 가로, out[1] 세로, out[2] 터치 수. */
    synchronized void estimate(Board b, String slot, int row, float[] out) {
        float gx = b.gN * b.gX / (b.gN + PRIOR), gy = b.gN * b.gY / (b.gN + PRIOR);
        float rx = gx, ry = gy;
        if (row >= 0 && row < MAX_ROWS) {
            float n = b.rN[row];
            rx = (n * b.rX[row] + PRIOR * gx) / (n + PRIOR);
            ry = (n * b.rY[row] + PRIOR * gy) / (n + PRIOR);
        }
        KeyStat s = b.keys.get(slot);
        float n = s == null ? 0f : s.n;
        out[0] = s == null ? rx : (n * s.mx + PRIOR * rx) / (n + PRIOR);
        out[1] = s == null ? ry : (n * s.my + PRIOR * ry) / (n + PRIOR);
        out[2] = n;
    }

    /** geo의 판정용 오프셋(px)을 세트 b의 값으로 채운다. limit은 키 크기에 대한 이동 한도. b가 null이면 모두 0. */
    public synchronized void fillOffsets(Board b, TouchGeometry geo, float limit) {
        float[] e = new float[3];
        for (int i = 0; i < geo.count; i++) {
            if (b == null || limit <= 0f) {
                geo.ox[i] = geo.oy[i] = 0f;
                continue;
            }
            estimate(b, geo.slot[i], geo.row[i], e);
            geo.ox[i] = geo.wide[i] ? 0f : clamp(e[0], -limit, limit) * geo.w(i);
            geo.oy[i] = clamp(e[1], -limit, limit) * geo.h(i);
        }
    }

    /** 세트 b에서 키 slot에 쌓인 터치 수 (시각화에서 데이터가 적은 키를 흐리게 그린다). */
    public synchronized float samples(Board b, String slot) {
        KeyStat s = b == null ? null : b.keys.get(slot);
        return s == null ? 0f : s.n;
    }

    // ---------------------------------------------------------------- 밀기 보정

    /** 화면·자세 profile의 밀기 보정 값 (T_* 자리, 처음에는 모두 1). 고쳐 쓰지 말고 읽기만 한다. */
    public synchronized float[] tuning(String profile) {
        float[] t = tunings.get(profile);
        if (t == null) return new float[]{1f, 1f, 1f, 1f, 1f};
        return t.clone();
    }

    private float[] tuningFor(String profile) {
        float[] t = tunings.get(profile);
        if (t == null) {
            t = new float[]{1f, 1f, 1f, 1f, 1f};
            tunings.put(profile, t);
        }
        return t;
    }

    /** 아래(down true)·위 밀기 판정 비율을 한 단계 올리거나(raise) 내린다. side 0 왼쪽 절반, 1 오른쪽 절반. */
    public synchronized void tuneRatio(String profile, boolean down, int side, boolean raise) {
        if (!loaded) return;
        float[] t = tuningFor(profile);
        int i = (down ? T_DOWN_L : T_UP_L) + (side == 0 ? 0 : 1);
        t[i] = clamp(t[i] * (raise ? 1f + RATIO_STEP : 1f - RATIO_STEP), RATIO_MIN, RATIO_MAX);
        changed();
    }

    /** 미는 거리를 한 단계 늘리거나(raise) 줄인다. */
    public synchronized void tuneDistance(String profile, boolean raise) {
        if (!loaded) return;
        float[] t = tuningFor(profile);
        t[T_DIST] = clamp(t[T_DIST] * (raise ? 1f + DIST_STEP : 1f - DIST_STEP), DIST_MIN, DIST_MAX);
        changed();
    }

    // ---------------------------------------------------------------- 설정 화면

    /** 화면·자세 profile에서 학습에 쓴 터치 수의 합. */
    public synchronized long total(String profile) {
        long n = 0;
        for (Board b : boards) if (b.profile.equals(profile)) n += b.total;
        return n;
    }

    /** 모든 화면·자세에서 학습에 쓴 터치 수의 합. */
    public synchronized long total() {
        long n = 0;
        for (Board b : boards) n += b.total;
        return n;
    }

    /** 이미 있는 세트만 찾는다 (시각화용: 없으면 만들지 않고 null). */
    public synchronized Board find(String profile, String signature) {
        for (Board b : boards) if (b.profile.equals(profile) && b.signature.equals(signature)) return b;
        return null;
    }

    /** 모두 잊는다. */
    public synchronized void clear() {
        boards.clear();
        tunings.clear();
        loaded = true;
        epoch++;
        changed();
    }

    // ---------------------------------------------------------------- 저장

    /** 파일을 읽는다 (한 번만). 읽기 전에 배운 것은 버리지 않고, 파일의 같은 세트를 그대로 덮어쓰지 않는다. */
    public synchronized void load() {
        if (loaded) return;
        loaded = true;
        if (file == null || !file.exists()) return;
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            char[] buf = new char[4096];
            int n;
            while ((n = r.read(buf)) > 0 && sb.length() < 1 << 20) sb.append(buf, 0, n);
        } catch (IOException ignored) {
            return;
        }
        List<Board> readBoards = new ArrayList<>();
        Map<String, float[]> readTunings = new LinkedHashMap<>();
        if (!parse(sb.toString(), readBoards, readTunings)) return;
        for (Board b : readBoards) {
            Board now = find(b.profile, b.signature);
            if (now == null) {
                if (boards.size() < MAX_BOARDS) boards.add(b);
            } else if (now.total == 0) {
                boards.set(boards.indexOf(now), b);   // 읽기 전에 만들어 두기만 한 세트는 파일의 것으로
            }
        }
        for (Map.Entry<String, float[]> e : readTunings.entrySet()) {
            if (!tunings.containsKey(e.getKey())) tunings.put(e.getKey(), e.getValue());
        }
        version++;
        epoch++;
    }

    /** 저장할 것이 있는지. 파일을 읽기 전의 내용으로 파일을 덮어쓰지 않도록, 읽기 전에는 늘 false다. */
    public synchronized boolean needsSave() {
        return dirty && loaded;
    }

    /**
     * 바뀐 것이 있으면 파일에 쓴다 (화면 스레드가 아닌 곳에서 부른다). 글로 만드는 것까지 여기서 하므로 늘 가장 새 값이 쓰인다.
     * 쓰지 못했으면 '바뀜' 표시를 되살려 다음에 다시 쓴다.
     */
    public void save() {
        if (file == null) return;
        synchronized (writeLock) {
            String text;
            synchronized (this) {
                if (!needsSave()) return;
                dirty = false;
                text = serialize();
            }
            if (write(text)) return;
            synchronized (this) {
                dirty = true;
            }
        }
    }

    private boolean write(String text) {
        File tmp = new File(file.getPath() + ".tmp");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8)) {
            w.write(text);
        } catch (IOException e) {
            tmp.delete();
            return false;
        }
        if (tmp.renameTo(file)) return true;
        tmp.delete();
        return false;
    }

    /** 내보내기용 글 (설정 백업). */
    public synchronized String serialize() {
        StringBuilder sb = new StringBuilder("touch 1\n");
        for (Map.Entry<String, float[]> e : tunings.entrySet()) {
            sb.append("P ").append(enc(e.getKey()));
            nums(sb, e.getValue());
            sb.append('\n');
        }
        for (Board b : boards) {
            if (empty(b)) continue;   // 자리만 적어 둔 세트
            sb.append("B ").append(enc(b.profile)).append(' ').append(enc(b.signature)).append(' ').append(b.lastUsed)
                    .append(' ').append(b.total);
            nums(sb, b.gN, b.gX, b.gY);
            sb.append('\n');
            for (int r = 0; r < MAX_ROWS; r++) {
                if (b.rN[r] <= 0f) continue;
                sb.append("R ").append(r);
                nums(sb, b.rN[r], b.rX[r], b.rY[r]);
                sb.append('\n');
            }
            for (Map.Entry<String, KeyStat> e : b.keys.entrySet()) {
                KeyStat s = e.getValue();
                if (s.n <= 0f) continue;   // 자리만 적어 둔 키 (배운 것이 없다)
                sb.append("K ").append(enc(e.getKey())).append(' ').append(s.row);
                nums(sb, s.n, s.mx, s.my, s.cx, s.cy, s.w, s.h);
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    /** 가져오기용: 전부 text(serialize와 같은 모양)로 바꾸고 파일에 쓴다. 읽을 수 없는 글이면 바꾸지 않고 false. */
    public boolean replaceAll(String text) {
        List<Board> readBoards = new ArrayList<>();
        Map<String, float[]> readTunings = new LinkedHashMap<>();
        if (text == null || !parse(text, readBoards, readTunings)) return false;
        synchronized (this) {
            boards.clear();
            boards.addAll(readBoards);
            tunings.clear();
            tunings.putAll(readTunings);
            loaded = true;
            epoch++;
            changed();
        }
        save();
        return true;
    }

    /** text를 읽어 채운다. 첫 줄이 맞지 않으면 false. 깨진 줄은 건너뛰고, 값은 범위 안으로 맞춘다. */
    static boolean parse(String text, List<Board> outBoards, Map<String, float[]> outTunings) {
        String[] lines = text.split("\n");
        if (lines.length == 0 || !lines[0].trim().equals("touch 1")) return false;
        Board cur = null;
        for (int li = 1; li < lines.length; li++) {
            String[] p = lines[li].trim().split(" ");
            try {
                switch (p[0]) {
                    case "P": {
                        if (p.length != 2 + T_SIZE || outTunings.size() >= MAX_BOARDS) break;
                        float[] t = new float[T_SIZE];
                        for (int i = 0; i < T_SIZE; i++) {
                            float f = Float.parseFloat(p[2 + i]);
                            t[i] = i == T_DIST ? clamp(f, DIST_MIN, DIST_MAX) : clamp(f, RATIO_MIN, RATIO_MAX);
                        }
                        outTunings.put(dec(p[1]), t);
                        break;
                    }
                    case "B": {
                        cur = null;
                        if (p.length != 8 || outBoards.size() >= MAX_BOARDS) break;
                        Board b = new Board(dec(p[1]), dec(p[2]));
                        b.lastUsed = Long.parseLong(p[3]);
                        b.total = Math.max(0L, Long.parseLong(p[4]));
                        b.gN = clamp(Float.parseFloat(p[5]), 0f, N_MAX);
                        b.gX = clamp(Float.parseFloat(p[6]), -OBS_MAX, OBS_MAX);
                        b.gY = clamp(Float.parseFloat(p[7]), -OBS_MAX, OBS_MAX);
                        outBoards.add(b);
                        cur = b;
                        break;
                    }
                    case "R": {
                        if (cur == null || p.length != 5) break;
                        int r = Integer.parseInt(p[1]);
                        if (r < 0 || r >= MAX_ROWS) break;
                        cur.rN[r] = clamp(Float.parseFloat(p[2]), 0f, N_MAX);
                        cur.rX[r] = clamp(Float.parseFloat(p[3]), -OBS_MAX, OBS_MAX);
                        cur.rY[r] = clamp(Float.parseFloat(p[4]), -OBS_MAX, OBS_MAX);
                        break;
                    }
                    case "K": {
                        if (cur == null || p.length != 10 || cur.keys.size() >= MAX_KEYS) break;
                        KeyStat s = new KeyStat();
                        s.row = Integer.parseInt(p[2]);
                        s.n = clamp(Float.parseFloat(p[3]), 0f, N_MAX);
                        s.mx = clamp(Float.parseFloat(p[4]), -OBS_MAX, OBS_MAX);
                        s.my = clamp(Float.parseFloat(p[5]), -OBS_MAX, OBS_MAX);
                        s.cx = clamp(Float.parseFloat(p[6]), -1f, 2f);
                        s.cy = clamp(Float.parseFloat(p[7]), -1f, 2f);
                        s.w = clamp(Float.parseFloat(p[8]), 0f, 1f);
                        s.h = clamp(Float.parseFloat(p[9]), 0f, 1f);
                        cur.keys.put(dec(p[1]), s);
                        break;
                    }
                    default:
                        break;
                }
            } catch (RuntimeException ignored) {
                // 깨진 줄은 건너뛴다 (숫자가 아니거나 이름을 풀 수 없다).
            }
        }
        return true;
    }

    private static float clamp(float v, float lo, float hi) {
        if (!Float.isFinite(v)) return 0f >= lo && 0f <= hi ? 0f : lo;
        return Math.max(lo, Math.min(hi, v));
    }

    /** 값마다 앞에 빈칸을 두고 소수점 아래 네 자리까지 적는다 (키마다 일곱 개라 String.format은 느리다). */
    static void nums(StringBuilder sb, float... values) {
        for (float f : values) {
            long v = Math.round(Math.abs((double) f) * 10_000);
            sb.append(' ');
            if (f < 0 && v != 0) sb.append('-');
            sb.append(v / 10_000).append('.');
            long frac = v % 10_000;
            for (long d = 1000; d > 0; d /= 10) sb.append((char) ('0' + frac / d % 10));
        }
    }

    /** 이름을 빈칸 없는 한 낱말로 (빈 이름은 ~). %·빈칸·~와 제어 문자는 %XXXX로 쓴다. */
    static String enc(String s) {
        if (s.isEmpty()) return "~";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' || c == '~' || Character.isWhitespace(c) || Character.isISOControl(c)) {
                sb.append('%').append(String.format(Locale.ROOT, "%04x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    static String dec(String s) {
        if (s.equals("~")) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 5 <= s.length()) {
                sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                i += 4;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
