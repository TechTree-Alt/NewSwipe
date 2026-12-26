package com.alternative_studios.newswipe.clipboard;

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
import java.util.Collections;
import java.util.List;

/**
 * 클립보드 기록. 최근 항목(기본 30개, 그중 이미지는 기본 5개)을 앱 전용 저장소에 보관하고,
 * 고정하지 않은 항목은 정한 시간(기본 24시간)이 지나면 지운다. 개수·시간은 {@link #setLimits}로 바꾼다.
 * 이미지는 원본 파일과 작은 미리보기 파일을 {@link #IMAGE_DIR}에 두고, 항목이 사라지면 파일도 함께 지운다.
 * 안드로이드 의존성이 없어 단위 테스트할 수 있다 (파일 복사와 미리보기 만들기는 {@link ClipImages}).
 * <p>
 * 목록은 늘 고정 항목(사용자가 정한 순서, {@link #movePinned}) 다음에 고정하지 않은 항목(최신순)이 오게 둔다.
 * 파일도 이 순서로 저장하므로 고정 항목의 순서가 그대로 남는다.
 */
public final class ClipboardHistory {
    /** 보관할 항목 수의 기본값. 설정에서 ITEMS_LIMIT까지 늘릴 수 있다. */
    public static final int MAX_ITEMS = 30;
    /** 설정에서 개수(항목·이미지·고정 항목)를 정하는 단위와 지우는 시간을 정하는 단위(시간). 가장 작은 값이기도 하다. */
    public static final int COUNT_STEP = 5, HOURS_STEP = 12;
    public static final int ITEMS_LIMIT = 100;
    /** 고정하지 않은 항목을 지우기까지의 시간 기본값(시간 단위). 설정에서 EXPIRE_HOURS_LIMIT까지 늘릴 수 있다. */
    public static final int EXPIRE_HOURS = 24;
    public static final int EXPIRE_HOURS_LIMIT = 120;
    public static final long EXPIRE_MS = EXPIRE_HOURS * 60L * 60 * 1000;
    /** 너무 긴 텍스트는 잘라서 저장한다. */
    public static final int MAX_LENGTH = 20_000;
    /** 텍스트와 함께 보관하는 서식(HTML)의 한도: 항목 하나와 기록 전체. 넘으면 서식 없이 텍스트만 둔다. */
    public static final int MAX_HTML = 100_000, MAX_HTML_TOTAL = 500_000;
    /** 고정할 수 있는 항목 수의 기본값. 이미 이보다 많이 고정돼 있던 기록은 그대로 두고, 새로 고정하는 것만 막는다. */
    public static final int MAX_PINNED = 10;
    public static final int PINNED_LIMIT = 30;
    /** 고정하지 않은 이미지는 최근 이만큼만 둔다 (항목 수 안에 함께 센다). 기본값. */
    public static final int MAX_IMAGES = 5;
    public static final int IMAGES_LIMIT = 30;
    /** 이보다 큰 이미지는 저장하지 않는다. */
    public static final long MAX_IMAGE_BYTES = 30L * 1024 * 1024;
    /** 이미지 파일을 두는 폴더 (기록 파일과 같은 폴더 아래). */
    public static final String IMAGE_DIR = "clip_images";
    private static final String THUMB_SUFFIX = ".t";

    public static final class Item {
        /** 텍스트. 이미지면 이미지 파일 이름(내용의 해시). */
        public final String text;
        /** 이미지의 형식 (예: image/png). 텍스트 항목이면 null. */
        public final String mime;
        /** 텍스트와 함께 복사된 서식(HTML). 없거나 이미지면 null. */
        public final String html;
        public final long time;
        /** 바꾸지 않는다: 화면(메인 스레드)이 같은 객체를 들고 있으므로, 고정 여부가 바뀌면 새 객체로 바꿔 넣는다. */
        public final boolean pinned;

        Item(String text, long time, boolean pinned) {
            this(text, null, null, time, pinned);
        }

        Item(String text, String mime, String html, long time, boolean pinned) {
            this.text = text;
            this.mime = mime;
            this.html = html;
            this.time = time;
            this.pinned = pinned;
        }

        public boolean isImage() {
            return mime != null;
        }

        /** 기록에 넣지 않고 붙여 넣기만 할 이미지 항목 (방금 복사한 이미지 칩). 이름이나 형식이 바르지 않으면 null. */
        public static Item image(String id, String mime, long time) {
            String m = cleanMime(mime);
            return isImageId(id) && m != null ? new Item(id, m, null, time, false) : null;
        }

        /** 화면에서 항목을 구별하는 값 (텍스트와 이미지 이름이 겹치지 않게). */
        public String key() {
            return isImage() ? "\0img:" + text : text;
        }
    }

    private final File file;
    private final File imageDir;
    private final List<Item> items = new ArrayList<>();   // 고정 항목(정한 순서) 다음에 나머지(최신 항목이 앞)
    private boolean loaded;
    private long knownStamp;
    private int maxItems = MAX_ITEMS, maxImages = MAX_IMAGES, maxPinned = MAX_PINNED;
    private long expireMs = EXPIRE_MS;

    public ClipboardHistory(File file) {
        this.file = file;
        this.imageDir = file == null ? null : new File(file.getAbsoluteFile().getParentFile(), IMAGE_DIR);
    }

    /**
     * 보관 개수와 지우는 시간을 정한다 (범위를 벗어난 값은 가장 가까운 값으로). 줄인 한도는 다음에 기록을 읽거나 쓸 때 반영된다.
     */
    public synchronized void setLimits(int items, int images, int expireHours, int pinned) {
        maxItems = clamp(items, COUNT_STEP, ITEMS_LIMIT);
        maxImages = clamp(images, COUNT_STEP, IMAGES_LIMIT);
        expireMs = clamp(expireHours, HOURS_STEP, EXPIRE_HOURS_LIMIT) * 60L * 60 * 1000;
        maxPinned = clamp(pinned, COUNT_STEP, PINNED_LIMIT);
    }

    public synchronized int maxPinned() {
        return maxPinned;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /** filesDir 아래의 이미지 폴더 (이미지를 내보내는 ContentProvider용). */
    public static File imageDir(File filesDir) {
        return new File(filesDir, IMAGE_DIR);
    }

    public File imageDir() {
        return imageDir;
    }

    /** 이미지 원본 파일. */
    public static File original(File imageDir, String id) {
        return new File(imageDir, id);
    }

    /** 이미지 미리보기 파일 (긴 변 256px). */
    public static File thumbnail(File imageDir, String id) {
        return new File(imageDir, id + THUMB_SUFFIX);
    }

    /** 이미지 이름은 내용 해시의 16진수 32자리다. 경로를 벗어나는 이름을 막는 데도 쓴다. */
    public static boolean isImageId(String id) {
        if (id == null || id.length() != 32) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) return false;
        }
        return true;
    }

    /** image/로 시작하고 형식 이름에 쓰는 글자만 있으면 그대로, 아니면 null. */
    public static String cleanMime(String mime) {
        if (mime == null || !mime.startsWith("image/") || mime.length() <= 6 || mime.length() > 100) return null;
        for (int i = 0; i < mime.length(); i++) {
            char c = mime.charAt(i);
            if (!(Character.isLetterOrDigit(c) && c < 128 || c == '/' || c == '.' || c == '+' || c == '-' || c == '_')) {
                return null;
            }
        }
        return mime.toLowerCase(java.util.Locale.ROOT);
    }

    /** 새로 복사된 텍스트를 맨 앞에 넣는다. 같은 텍스트가 있으면 앞으로 옮긴다. */
    public synchronized void add(String text, long now) {
        add(text, null, now);
    }

    /** 서식(HTML)이 있으면 함께 넣는다. 텍스트를 잘라 저장하거나 서식이 너무 길면 서식은 빼고 텍스트만 넣는다. */
    public synchronized void add(String text, String html, long now) {
        load();
        if (text == null || text.trim().isEmpty()) return;
        if (html != null && (html.isEmpty() || html.length() > MAX_HTML || text.length() > MAX_LENGTH)) html = null;
        if (text.length() > MAX_LENGTH) text = text.substring(0, MAX_LENGTH);
        putFront(new Item(text, null, html, now, false));
        trim(now);
        save();
    }

    /**
     * 이미지를 맨 앞에 넣는다. 원본과 미리보기 파일은 이미 {@link #imageDir()}에 있어야 한다.
     * 같은 이미지(같은 이름)이 있으면 고정 여부를 이어받아 앞으로 옮긴다.
     */
    public synchronized void addImage(String id, String mime, long now) {
        load();
        mime = cleanMime(mime);
        if (!isImageId(id) || mime == null) return;
        putFront(new Item(id, mime, null, now, false));
        trim(now);
        save();
    }

    /**
     * 새로 복사한 항목을 넣는다. 같은 항목이 고정돼 있으면 고정 순서의 제자리에서 시각만 새로 하고,
     * 아니면 고정하지 않은 항목의 맨 앞(가장 최근)에 둔다.
     */
    private void putFront(Item fresh) {
        int at = -1;
        boolean pinned = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            Item it = items.get(i);
            if (it.isImage() == fresh.isImage() && it.text.equals(fresh.text)) {
                if (it.pinned && !pinned) {
                    pinned = true;
                    at = i;
                }
                items.remove(i);
                if (at > i) at--;
            }
        }
        if (pinned) {
            items.add(at, new Item(fresh.text, fresh.mime, fresh.html, fresh.time, true));
        } else {
            items.add(pinnedCount(), fresh);
        }
    }

    /** 현재 항목 (고정 항목을 정한 순서대로 먼저, 그다음 최신순). */
    public synchronized List<Item> items(long now) {
        load();
        if (trim(now)) save();
        return Collections.unmodifiableList(new ArrayList<>(items));
    }

    /** 클립보드 창 맨 위에 보이는 고정 항목(고정 순서의 첫째). 없으면 null. */
    public synchronized Item firstPinned(long now) {
        load();
        if (trim(now)) save();
        for (Item i : items) if (i.pinned) return i;
        return null;
    }

    /** 기한이 지난 항목을 지우고, 기록에 없는 이미지 파일(복사 중에 끊긴 것 등)도 지운다. 저장 공간 정리용. */
    public synchronized void prune(long now) {
        load();
        if (trim(now)) save();
        if (imageDir == null) return;
        File[] files = imageDir.listFiles();
        if (files == null) return;
        java.util.Set<String> keep = new java.util.HashSet<>();
        for (Item i : items) {
            if (!i.isImage()) continue;
            keep.add(i.text);
            keep.add(i.text + THUMB_SUFFIX);
        }
        for (File f : files) {
            //noinspection ResultOfMethodCallIgnored
            if (!keep.contains(f.getName())) f.delete();
        }
        if (keep.isEmpty()) {
            //noinspection ResultOfMethodCallIgnored
            imageDir.delete();   // 빈 폴더도 남기지 않는다
        }
    }

    /**
     * 고정하거나 고정을 푼다. 화면이 들고 있던 항목은 그사이 파일을 다시 읽었으면 다른 객체일 수 있어
     * 텍스트(이미지는 이름)로 찾는다 (같은 텍스트는 add에서 하나로 합치므로 텍스트가 곧 항목이다).
     * 새로 고정한 항목은 고정 항목의 맨 앞에, 고정을 푼 항목은 고정하지 않은 항목 사이의 시각 순서 자리에 놓는다.
     * 이미 고정 한도만큼 고정했으면 고정하지 않고 false를 돌려준다.
     */
    public synchronized boolean setPinned(Item item, boolean pinned) {
        load();
        Item it = find(item);
        if (it == null || it.pinned == pinned) return true;
        if (pinned && pinnedCount() >= maxPinned) return false;
        items.remove(it);
        it = new Item(it.text, it.mime, it.html, it.time, pinned);
        if (pinned) {
            items.add(0, it);
        } else {
            int at = pinnedCount();
            while (at < items.size() && items.get(at).time >= it.time) at++;
            items.add(at, it);
        }
        save();
        return true;
    }

    /** {@link #movePinned(Item, Item, int)}에서 기준 항목 없이 자리 번호로만 옮긴다. */
    public synchronized boolean movePinned(Item item, int to) {
        return movePinned(item, null, to);
    }

    /**
     * 고정 항목을 옮긴다 (길게 눌러 끌어 순서 바꾸기). after가 고정 항목으로 있으면 그 바로 뒤로 옮기고, 아니면
     * 고정 항목 사이의 to번째 자리(0이 맨 앞, 범위 밖은 가장 가까운 자리)로 옮긴다. 화면을 그린 뒤 다른 고정 항목이
     * 더해지거나 빠져도 사용자가 놓은 자리(앞 항목의 바로 뒤)를 지키려고 앞 항목을 기준으로 삼는다.
     * 옮겼으면 true, 항목이 없거나 고정돼 있지 않거나 이미 그 자리면 false.
     */
    public synchronized boolean movePinned(Item item, Item after, int to) {
        load();
        int from = indexOf(items, item);
        if (from < 0 || !items.get(from).pinned) return false;
        List<Item> moved = moved(items, from, after, to);
        if (moved.equals(items)) return false;
        items.clear();
        items.addAll(moved);
        save();
        return true;
    }

    /**
     * 화면에 보이는 목록(고정 항목 먼저)에 {@link #movePinned(Item, Item, int)}와 같은 옮기기를 한 새 목록.
     * 저장을 기다리지 않고 바로 보여 줄 때 쓴다. 항목이 없거나 고정돼 있지 않으면 같은 내용의 목록을 돌려준다.
     */
    public static List<Item> withPinnedMoved(List<Item> shown, Item item, Item after, int to) {
        int from = indexOf(shown, item);
        if (from < 0 || !shown.get(from).pinned) return new ArrayList<>(shown);
        return moved(shown, from, after, to);
    }

    /** list(고정 항목이 앞에 모여 있다)의 from번째 고정 항목을 after 뒤(없으면 고정 항목 사이의 to번째)로 옮긴 새 목록. */
    private static List<Item> moved(List<Item> list, int from, Item after, int to) {
        List<Item> out = new ArrayList<>(list);
        Item it = out.remove(from);
        int pinned = 0;
        while (pinned < out.size() && out.get(pinned).pinned) pinned++;
        int at = -1;
        if (after != null) {
            int a = indexOf(out, after);
            if (a >= 0 && a < pinned) at = a + 1;
        }
        if (at < 0) at = clamp(to, 0, pinned);
        out.add(at, it);
        return out;
    }

    /** 같은 항목(텍스트, 이미지는 이름)의 자리. 없으면 -1. */
    private static int indexOf(List<Item> list, Item item) {
        for (int i = 0; i < list.size(); i++) {
            Item it = list.get(i);
            if (it.isImage() == item.isImage() && it.text.equals(item.text)) return i;
        }
        return -1;
    }

    public synchronized void remove(Item item) {
        load();
        Item it = find(item);
        if (it == null) return;
        items.remove(it);
        deleteFiles(it);
        save();
    }

    /**
     * 백업용: 보관 중인 텍스트 항목 {텍스트, 시각, 고정 여부("1"/"0")}. 고정 여부와 상관없이 저장된 순서(최신이 앞) 그대로.
     * 이미지는 백업에 넣지 않는다.
     */
    public synchronized List<String[]> snapshot(long now) {
        load();
        if (trim(now)) save();
        List<String[]> out = new ArrayList<>(items.size());
        for (Item i : items) {
            if (!i.isImage()) out.add(new String[]{i.text, Long.toString(i.time), i.pinned ? "1" : "0"});
        }
        return out;
    }

    /**
     * 백업에서 가져온 항목으로 텍스트 기록 전체를 바꾼다 (snapshot과 같은 형식). 이미지는 백업에 없으므로 그대로 둔다.
     * 바뀐 뒤의 항목 수를 돌려준다.
     */
    public synchronized int replaceAll(List<String[]> entries, long now) {
        load();
        for (int i = items.size() - 1; i >= 0; i--) {
            if (!items.get(i).isImage()) items.remove(i);
        }
        for (String[] e : entries) {
            if (e.length != 3 || e[0] == null || e[0].trim().isEmpty()) continue;
            String text = e[0].length() > MAX_LENGTH ? e[0].substring(0, MAX_LENGTH) : e[0];
            try {
                items.add(new Item(text, Long.parseLong(e[1]), "1".equals(e[2])));
            } catch (NumberFormatException ignored) {
                // 깨진 항목은 건너뛴다.
            }
        }
        // 고정 항목은 백업 순서(정한 순서) 그대로 앞에 두고, 나머지는 남겨 둔 이미지와 함께 최신순으로 합친다
        // (sort는 안정 정렬이라 같은 시각은 순서를 지킨다). 고정한 이미지는 가져온 고정 텍스트 뒤에 둔다.
        List<Item> pinnedImages = new ArrayList<>();
        for (Item i : items) if (i.pinned && i.isImage()) pinnedImages.add(i);
        items.removeAll(pinnedImages);
        items.addAll(pinnedImages);
        partition();
        int p = pinnedCount();
        items.subList(p, items.size()).sort((a, b) -> Long.compare(b.time, a.time));
        trim(now);
        save();
        return items.size();
    }

    private Item find(Item item) {
        for (Item i : items) {
            if (i.isImage() == item.isImage() && i.text.equals(item.text)) return i;
        }
        return null;
    }

    /** 고정 항목을 (서로의 순서를 지키며) 앞으로 모은다. 이 순서를 지키기 전에 저장한 기록 파일도 이렇게 읽는다. */
    private void partition() {
        List<Item> pinned = new ArrayList<>(), rest = new ArrayList<>();
        for (Item i : items) (i.pinned ? pinned : rest).add(i);
        if (rest.isEmpty() || pinned.isEmpty()) return;
        items.clear();
        items.addAll(pinned);
        items.addAll(rest);
    }

    private int pinnedCount() {
        int n = 0;
        for (Item i : items) if (i.pinned) n++;
        return n;
    }

    /** 메모리에서 내린다. 다음에 쓸 때 파일에서 다시 읽는다 (항목 하나가 최대 MAX_LENGTH자라 들고 있지 않는다). */
    public synchronized void release() {
        items.clear();
        loaded = false;
    }

    /** 고정하지 않은 항목을 모두 지운다. */
    public synchronized void clearUnpinned() {
        load();
        for (int i = items.size() - 1; i >= 0; i--) {
            if (!items.get(i).pinned) deleteFiles(items.remove(i));
        }
        save();
    }

    /** 보관 중인 이미지가 있는지 (고정한 것 포함). */
    public synchronized boolean hasImages(long now) {
        load();
        if (trim(now)) save();
        for (Item i : items) if (i.isImage()) return true;
        return false;
    }

    /** 이미지 항목을 고정한 것까지 모두 지우고 이미지 폴더도 비운다 (이미지 저장을 껐을 때). */
    public synchronized void clearImages() {
        load();
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).isImage()) items.remove(i);
        }
        save();
        prune(Long.MIN_VALUE / 2);   // 기록에 없는 이미지 파일이 되었으니 모두 지워진다
    }

    public synchronized void clearAll() {
        load();
        items.clear();
        save();
        prune(Long.MIN_VALUE / 2);   // 이미지 폴더를 통째로 비운다
    }

    /**
     * 오래된 항목, 개수 초과분, 원본 파일이 사라진 이미지를 지운다. 바뀌었으면 true.
     * 이미지는 고정하지 않은 것 중 최근 maxImages개만 남기고, maxItems에도 함께 센다.
     */
    private boolean trim(long now) {
        boolean changed = false;
        int unpinned = 0;
        int images = 0;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            if (it.isImage() && imageDir != null && !original(imageDir, it.text).exists()) {
                items.remove(i--);
                deleteFiles(it);
                changed = true;
                continue;
            }
            if (it.pinned) continue;
            if (now - it.time > expireMs || unpinned >= maxItems || it.isImage() && images >= maxImages) {
                items.remove(i--);
                deleteFiles(it);
                changed = true;
            } else {
                unpinned++;
                if (it.isImage()) images++;
            }
        }
        return trimHtml() || changed;
    }

    /** 서식을 모두 합쳐 MAX_HTML_TOTAL을 넘으면 목록의 뒤쪽(고정하지 않은 오래된 항목)부터 서식만 뺀다. 바뀌었으면 true. */
    private boolean trimHtml() {
        int total = 0;
        for (Item i : items) if (i.html != null) total += i.html.length();
        boolean changed = false;
        for (int i = items.size() - 1; i >= 0 && total > MAX_HTML_TOTAL; i--) {
            Item it = items.get(i);
            if (it.html == null) continue;
            total -= it.html.length();
            items.set(i, new Item(it.text, it.time, it.pinned));
            changed = true;
        }
        return changed;
    }

    /** 이미지 항목의 원본·미리보기 파일을 지운다. 같은 이미지가 아직 기록에 남아 있으면 두지 않으므로 바로 지워도 된다. */
    private void deleteFiles(Item it) {
        if (!it.isImage() || imageDir == null || !isImageId(it.text)) return;
        //noinspection ResultOfMethodCallIgnored
        original(imageDir, it.text).delete();
        //noinspection ResultOfMethodCallIgnored
        thumbnail(imageDir, it.text).delete();
    }

    // ---------------------------------------------------------------- 저장 (한 줄에 하나, 탭 구분)
    // 텍스트: 고정(1/0) \t 시각 \t 텍스트(이스케이프)
    // 서식 있는 텍스트: h + 고정(1/0) \t 시각 \t 텍스트(이스케이프) \t HTML(이스케이프)
    // 이미지:   i + 고정(1/0) \t 시각 \t 이름 \t 형식

    /** 파일이 다른 곳(설정 화면)에서 바뀌었으면 다시 읽는다. */
    private void load() {
        long stamp = stamp();
        if (loaded && stamp == knownStamp) return;
        loaded = true;
        knownStamp = stamp;
        items.clear();
        if (file == null || !file.exists()) return;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(file),
                StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", 4);
                if (f.length < 3) continue;
                try {
                    if (f[0].startsWith("i")) {
                        String mime = f.length == 4 ? cleanMime(f[3]) : null;
                        if (!isImageId(f[2]) || mime == null) continue;
                        items.add(new Item(f[2], mime, null, Long.parseLong(f[1]), "i1".equals(f[0])));
                    } else if (f[0].startsWith("h")) {
                        String html = f.length == 4 && !f[3].isEmpty() ? unescape(f[3]) : null;
                        items.add(new Item(unescape(f[2]), null, html, Long.parseLong(f[1]), "h1".equals(f[0])));
                    } else {
                        // 텍스트에 탭은 이스케이프되어 있으므로 셋째 칸부터 끝까지가 텍스트다.
                        String text = f.length == 4 ? f[2] + "\t" + f[3] : f[2];
                        items.add(new Item(unescape(text), Long.parseLong(f[1]), "1".equals(f[0])));
                    }
                } catch (NumberFormatException ignored) {
                    // 깨진 줄은 건너뛴다.
                }
            }
        } catch (IOException ignored) {
            // 읽을 수 없으면 빈 기록으로 시작한다.
        }
        partition();
    }

    private void save() {
        if (file == null) return;
        File tmp = new File(file.getPath() + ".tmp");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8)) {
            for (Item i : items) {
                if (i.isImage()) w.write('i');
                else if (i.html != null) w.write('h');
                w.write(i.pinned ? "1" : "0");
                w.write('\t');
                w.write(Long.toString(i.time));
                w.write('\t');
                w.write(i.isImage() ? i.text + "\t" + i.mime : escape(i.text));
                if (i.html != null) {
                    w.write('\t');
                    w.write(escape(i.html));
                }
                w.write('\n');
            }
        } catch (IOException e) {
            return;
        }
        if (!tmp.renameTo(file)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
        knownStamp = stamp();
    }

    private long stamp() {
        if (file == null || !file.exists()) return 0;
        return file.lastModified() * 31 + file.length();
    }

    static String escape(String s) {
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') b.append("\\\\");
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') b.append("\\r");
            else if (c == '\t') b.append("\\t");
            else b.append(c);
        }
        return b.toString();
    }

    static String unescape(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                b.append(n == 'n' ? '\n' : n == 'r' ? '\r' : n == 't' ? '\t' : n);
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }
}
