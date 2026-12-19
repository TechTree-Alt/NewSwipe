package com.alternative_studios.newswipe.keyboard;

/**
 * '적응형 인식 범위'(실험실)이 보는 글자 키들의 자리 (px). 자판을 배치할 때마다 새로 만든다.
 * 순수 Java라 단위 테스트에서 RectF 없이 쓴다.
 *
 * <p>판정 방식: 그리는 키는 그대로 두고, 판정할 때만 키마다 학습한 오프셋({@link #ox}, {@link #oy})만큼 옮긴 사각형으로 비교한다.
 * <ul>
 *   <li>오프셋이 모두 0이면 지금까지의 판정과 똑같다 (옮긴 사각형이 서로 겹치지 않는다).</li>
 *   <li>고정 영역: 원래 판정된 키의 가운데 부분(폭·높이의 {@link #ANCHOR})을 누르면 늘 그 키다.</li>
 *   <li>기능키(⌫·Shift·스페이스바 등)도 같은 방식으로 옮긴다. 다만 스페이스바처럼 넓은 키({@link #wide})는 키의 어느 쪽을
 *       눌러도 되므로 가로로는 옮기지 않고 세로로만 옮긴다.</li>
 * </ul>
 */
public final class TouchGeometry {
    /** 고정 영역: 키 폭·높이에서 가운데 이만큼은 늘 그 키로 판정한다. */
    public static final float ANCHOR = 0.5f;
    /** 이웃 키로 보는 거리: 두 키 사이가 작은 키 폭(높이)의 이 비율 안이다. */
    static final float NEIGHBOR_GAP = 0.5f;
    /**
     * 고쳐 친 이웃 키로 다시 배울 때: 누른 자리가 그 키 사각형에서 키 크기의 이 비율 안이어야 한다 (경계 근처의 실수만).
     * 고정 영역 밖의 띠(키 크기의 25%)와 키 사이 간격을 조금 넘는 정도.
     */
    static final float RELABEL_REACH = 0.3f;

    private static int nextGeneration = 1;

    public final int count;
    final float[] l, t, r, b;
    final int[] row;
    final String[] slot, output;
    /** 키보드 뷰의 크기 (px). */
    final float width, height;
    /** 판정에 쓰는 오프셋 (px). TouchModel이 채운다. */
    final float[] ox, oy;
    /** 같은 배치인지 가리는 번호 (배치할 때마다 새 번호). */
    final int generation;
    /** 넓은 키 (보통 키 폭의 WIDE배 넘게 넓다: 스페이스바 등). 가로로는 배우지도 옮기지도 않는다. */
    final boolean[] wide;
    static final float WIDE = 1.6f;

    public TouchGeometry(float width, float height, float[] l, float[] t, float[] r, float[] b, int[] row,
                         String[] slot, String[] output) {
        this.count = l.length;
        this.width = width;
        this.height = height;
        this.l = l;
        this.t = t;
        this.r = r;
        this.b = b;
        this.row = row;
        this.slot = slot;
        this.output = output;
        this.ox = new float[count];
        this.oy = new float[count];
        synchronized (TouchGeometry.class) {
            this.generation = nextGeneration++;
        }
        // 보통 키 폭: 키 폭의 가운데 값 (자판 대부분이 글자 키라 글자 키 폭이 된다).
        float[] widths = new float[count];
        for (int i = 0; i < count; i++) widths[i] = r[i] - l[i];
        java.util.Arrays.sort(widths);
        float normal = count == 0 ? 0f : widths[count / 2];
        this.wide = new boolean[count];
        for (int i = 0; i < count; i++) wide[i] = normal > 0f && r[i] - l[i] > normal * WIDE;
    }

    /** 넓은 키인지 (가로로는 옮기지 않는다). */
    public boolean wide(int i) {
        return wide[i];
    }

    float cx(int i) {
        return (l[i] + r[i]) / 2f;
    }

    float cy(int i) {
        return (t[i] + b[i]) / 2f;
    }

    float w(int i) {
        return Math.max(1f, r[i] - l[i]);
    }

    float h(int i) {
        return Math.max(1f, b[i] - t[i]);
    }

    public String slot(int i) {
        return slot[i];
    }

    public int row(int i) {
        return row[i];
    }

    /** 판정에 쓰는 오프셋 (키 크기에 대한 비율). 시각화용. */
    public float offsetX(int i) {
        return ox[i] / w(i);
    }

    public float offsetY(int i) {
        return oy[i] / h(i);
    }

    /** 키 i의 사각형을 (dx, dy)만큼 옮긴 것에 (x, y)가 드는지 (왼쪽·위는 포함, 오른쪽·아래는 뺀다). */
    private boolean inside(int i, float dx, float dy, float x, float y) {
        return x >= l[i] + dx && x < r[i] + dx && y >= t[i] + dy && y < b[i] + dy;
    }

    /** (x, y)가 키 i의 고정 영역(가운데) 안인지. */
    boolean inAnchor(int i, float x, float y) {
        float half = (1f - ANCHOR) / 2f;
        return x >= l[i] + w(i) * half && x <= r[i] - w(i) * half && y >= t[i] + h(i) * half && y <= b[i] - h(i) * half;
    }

    /** (x, y)에서 키 i 사각형까지의 거리 (키 크기로 나눈 값, 안이면 0). */
    float distToRect(int i, float x, float y) {
        float dx = Math.max(0f, Math.max(l[i] - x, x - r[i])) / w(i);
        float dy = Math.max(0f, Math.max(t[i] - y, y - b[i])) / h(i);
        return (float) Math.hypot(dx, dy);
    }

    /** 두 키가 맞닿아 있는지 (사이가 작은 키 크기의 NEIGHBOR_GAP 안). */
    boolean neighbors(int a, int c) {
        if (a == c || a < 0 || c < 0) return false;
        float gx = Math.max(0f, Math.max(l[a] - r[c], l[c] - r[a]));
        float gy = Math.max(0f, Math.max(t[a] - b[c], t[c] - b[a]));
        return gx <= Math.min(w(a), w(c)) * NEIGHBOR_GAP && gy <= Math.min(h(a), h(c)) * NEIGHBOR_GAP;
    }

    /** 입력하는 글자가 out인 키 (없으면 -1). 대소문자는 가리지 않는다. */
    int indexOfOutput(String out) {
        if (out == null) return -1;
        for (int i = 0; i < count; i++) if (output[i] != null && output[i].equalsIgnoreCase(out)) return i;
        return -1;
    }

    /**
     * 원래 판정이 키 k0인 터치 (x, y)를 학습한 오프셋으로 다시 판정한다.
     * k0의 고정 영역 안이면 k0. 옮긴 사각형 가운데 (x, y)가 든 다른 키가 있으면, k0의 옮긴 사각형에도 들 때는 옮긴 가운데까지
     * 더 가까운 쪽을, 아니면 그 키를 고른다. 아무 데도 들지 않으면 k0.
     */
    public int resolve(int k0, float x, float y) {
        if (k0 < 0 || k0 >= count) return k0;
        if (inAnchor(k0, x, y)) return k0;
        boolean inK0 = inside(k0, ox[k0], oy[k0], x, y);
        float bestD = inK0 ? centerDist(k0, x, y) : Float.MAX_VALUE;
        int best = k0;
        for (int i = 0; i < count; i++) {
            // 다른 키는 옮겨서 새로 덮은 자리만 가져온다. 원래 사각형 안인데도 k0로 판정됐다면 그건 수동 설정
            // ('인식 범위 줄이기' 등)이 정한 것이라 그대로 둔다. 오프셋이 없는 키는 새로 덮은 자리가 없다.
            if (i == k0 || ox[i] == 0f && oy[i] == 0f) continue;
            if (!inside(i, ox[i], oy[i], x, y) || inside(i, 0f, 0f, x, y)) continue;
            float d = centerDist(i, x, y);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** 키 i의 옮긴 가운데까지의 거리 제곱 (키 크기로 나눈 값). */
    private float centerDist(int i, float x, float y) {
        float u = (x - cx(i) - ox[i]) / w(i), v = (y - cy(i) - oy[i]) / h(i);
        return u * u + v * v;
    }

    /** (x, y)가 원래 사각형으로 든 키 (없으면 -1). */
    public int rawIndexAt(float x, float y) {
        for (int i = 0; i < count; i++) if (inside(i, 0f, 0f, x, y)) return i;
        return -1;
    }

    /** 키 i의 가운데에서 (x, y)까지 (키 크기에 대한 비율). out[0] 가로, out[1] 세로. */
    void relative(int i, float x, float y, float[] out) {
        out[0] = wide[i] ? 0f : (x - cx(i)) / w(i);   // 넓은 키는 어디를 눌러도 되니 가로 치우침을 재지 않는다
        out[1] = (y - cy(i)) / h(i);
    }
}
