package com.alternative_studios.newswipe.cjk;

import com.alternative_studios.newswipe.L;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 한자 팩의 사전: 한글 읽기("의사") → 한자(醫師, 意思 …). 파일 형식은 {@link ConversionDictionary}와 같고, 한 글자짜리는
 * 글자 뒤에 탭과 뜻·음이 붙는다 ("可\t옳을 가").
 *
 * <p>조합하는 동안 계속 찾는 일본어·중국어와 달리 한자는 버튼을 누를 때 한 번만 찾으므로, 사전을 메모리에 올리지 않고 파일을
 * 메모리 맵으로 열어 필요한 곳만 읽는다. 파일은 설치할 때 {@link CjkPack}이 끝까지 검사했으므로 여기서는 크기만 확인한다.
 */
public final class HanjaDictionary {
    /** 사전에 담긴 가장 긴 읽기 (글자 수). */
    public static final int MAX_SYLLABLES = 5;

    /** 한자 후보 하나. */
    public static final class Entry {
        public final String text;
        /** 뜻과 음 ("옳을 가"). 없으면 빈 문자열. */
        public final String meaning;

        Entry(String text, String meaning) {
            this.text = text;
            this.meaning = meaning;
        }

        /** 뜻이 여럿이면 첫 번째 ("다스릴 리, 바를 리" → "다스릴 리"). */
        public String shortMeaning() {
            int comma = meaning.indexOf(',');
            return comma < 0 ? meaning : meaning.substring(0, comma).trim();
        }

        static Entry parse(String s) {
            int tab = s.indexOf('\t');
            return tab < 0 ? new Entry(s, "") : new Entry(s.substring(0, tab), s.substring(tab + 1));
        }
    }

    private final ByteBuffer b;
    private final int size, keyOff, valOff, keys, vals;

    HanjaDictionary(ByteBuffer data) throws IOException {
        b = data;   // ByteBuffer는 처음부터 빅 엔디언이다 (파일도 같다)
        int length = b.limit();
        if (length < 16 || b.getInt(0) != ConversionDictionary.MAGIC) throw damaged();
        long n = b.getInt(4), kl = b.getInt(8), vl = b.getInt(12);
        if (n < 0 || kl < 0 || vl < 0 || 16 + 8 * (n + 1) + kl + vl != length) throw damaged();
        size = (int) n;
        keyOff = 16;
        valOff = keyOff + 4 * (size + 1);
        keys = valOff + 4 * (size + 1);
        vals = keys + (int) kl;
    }

    private static IOException damaged() {
        return new IOException(L.t("한자 사전이 깨졌습니다", "The Hanja dictionary is damaged"));
    }

    /** 파일을 메모리 맵으로 연다. 연 뒤에 팩을 지우거나 바꿔도 (이름만 바뀌므로) 이 사전은 계속 읽을 수 있다. */
    public static HanjaDictionary open(File file) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(file, "r")) {
            return new HanjaDictionary(f.getChannel().map(FileChannel.MapMode.READ_ONLY, 0, f.length()));
        }
    }

    /** 이 읽기의 한자가 있는지. */
    public boolean contains(String reading) {
        return find(reading) >= 0;
    }

    /** 이 읽기의 한자를 사전 순서(자주 쓰는 것부터)로. 없으면 빈 목록. */
    public List<Entry> lookup(String reading) {
        int i = find(reading);
        if (i < 0) return Collections.emptyList();
        List<Entry> out = new ArrayList<>();
        try {
            int p = vals + b.getInt(valOff + 4 * i), end = vals + b.getInt(valOff + 4 * i + 4);
            while (p < end) {
                byte[] t = new byte[b.get(p + 1) & 0xFF];
                for (int j = 0; j < t.length; j++) t[j] = b.get(p + 2 + j);
                out.add(Entry.parse(new String(t, StandardCharsets.UTF_8)));
                p += 2 + t.length;
            }
        } catch (IndexOutOfBoundsException e) {
            return Collections.emptyList();   // 설치한 뒤에 파일이 깨졌다
        }
        return out;
    }

    private int find(String reading) {
        if (reading == null || reading.isEmpty() || reading.length() > MAX_SYLLABLES) return -1;
        byte[] q = ConversionDictionary.utf8(reading);
        int lo = 0, hi = size - 1;
        try {
            while (lo <= hi) {
                int mid = (lo + hi) >>> 1, c = compare(mid, q);
                if (c == 0) return mid;
                if (c < 0) lo = mid + 1;
                else hi = mid - 1;
            }
        } catch (IndexOutOfBoundsException e) {
            return -1;
        }
        return -1;
    }

    private int compare(int i, byte[] q) {
        int a = b.getInt(keyOff + 4 * i), len = b.getInt(keyOff + 4 * i + 4) - a;
        int n = Math.min(len, q.length);
        for (int j = 0; j < n; j++) {
            int c = (b.get(keys + a + j) & 0xFF) - (q[j] & 0xFF);
            if (c != 0) return c;
        }
        return len - q.length;
    }

    /** 자주 고른 한자(picked, 자주 고른 것부터)를 앞으로 옮긴다. 사전에 없는 것은 무시한다. */
    public static List<Entry> pickedFirst(List<Entry> list, List<String> picked) {
        if (picked.isEmpty() || list.size() < 2) return list;
        Map<String, Entry> rest = new LinkedHashMap<>();
        for (Entry e : list) rest.putIfAbsent(e.text, e);
        List<Entry> out = new ArrayList<>(list.size());
        for (String t : picked) {
            Entry e = rest.remove(t);
            if (e != null) out.add(e);
        }
        out.addAll(rest.values());
        return out;
    }
}
