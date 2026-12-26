package com.alternative_studios.newswipe.imagesearch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.SecureRandom;
import java.util.function.Predicate;

/**
 * 이미지 검색에서 고른 이미지를 붙여 넣을 파일로 둔다. 원본은 메모리에 통째로 두지 않고 캐시 폴더(cache/imagesearch)로 바로 받고,
 * 형식을 바꾸거나 줄일 때만 목표 크기로 바로 디코딩한다 (ImageDecoder). 파일은
 * {@link com.alternative_studios.newswipe.clipboard.ClipImageProvider}가 받는 앱에만 잠깐 읽기 권한을 주어 건넨다.
 * 받는 앱이 나중에 읽을 수 있도록 한 시간은 남겨 두고, 그보다 오래된 것은 새로 받을 때와 결과 창을 닫거나 키보드를 내려 둘 때
 * ({@link #prune(Context)}) 지운다.
 */
public final class ImageFiles {
    private ImageFiles() {
    }

    private static final String DIR = "imagesearch";
    private static final String PREFIX = "img-", TEMP = "tmp-";
    /** 받을 원본의 최대 크기. */
    public static final int MAX_BYTES = 15 * 1024 * 1024;
    /** 붙여 넣을 이미지의 긴 변 최대 길이. 이보다 크면 줄인다 (움직이는 GIF는 그대로). */
    public static final int MAX_SIDE = 2048;
    private static final long KEEP_MS = 60 * 60 * 1000L;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 파일 이름: "img-" + 16진수 16자리. 경로를 벗어나는 이름을 막는 데도 쓴다. */
    public static boolean isId(String id) {
        if (id == null || id.length() != PREFIX.length() + 16 || !id.startsWith(PREFIX)) return false;
        for (int i = PREFIX.length(); i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(c >= '0' && c <= '9' || c >= 'a' && c <= 'f')) return false;
        }
        return true;
    }

    public static File file(Context context, String id) {
        return new File(dir(context), id);
    }

    private static File dir(Context context) {
        return new File(context.getCacheDir(), DIR);
    }

    /** 미리보기·원본을 받을 임시 파일 (폴더를 만들고 오래된 파일을 지운다). */
    public static File tempFile(Context context) throws IOException {
        File dir = dir(context);
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("cache");
        prune(dir, System.currentTimeMillis());
        return new File(dir, TEMP + randomHex());
    }

    private static String randomHex() {
        byte[] b = new byte[8];
        RANDOM.nextBytes(b);
        StringBuilder s = new StringBuilder(16);
        for (byte x : b) s.append(Character.forDigit((x >> 4) & 0xF, 16)).append(Character.forDigit(x & 0xF, 16));
        return s.toString();
    }

    /** 내용의 첫 바이트로 형식을 알아낸다 (JPEG·PNG·GIF·WebP). 모르는 형식(HTML 오류 페이지, SVG, AVIF 등)이면 null. */
    public static String sniff(byte[] b) {
        if (b == null || b.length < 12) return null;
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') return "image/gif";
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    /** 파일의 첫 12바이트로 형식을 알아낸다 ({@link #sniff(byte[])}). */
    public static String sniff(File f) {
        byte[] head = new byte[12];
        try (InputStream in = new FileInputStream(f)) {
            int n = 0;
            for (int r; n < head.length && (r = in.read(head, n, head.length - n)) > 0; ) n += r;
            return n == head.length ? sniff(head) : null;
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * 입력란에 넣을 형식. 입력란이 그 형식을 받으면 그대로, 아니면 받는 PNG나 JPEG로 바꾼다.
     * 어느 것도 받지 않으면 null (이미지를 바로 받지 않는 입력란: 원래 형식대로 클립보드에 담는다).
     */
    public static String target(String mime, Predicate<String> accepts) {
        if (accepts.test(mime)) return mime;
        if (accepts.test("image/png")) return "image/png";
        if (accepts.test("image/jpeg")) return "image/jpeg";
        return null;
    }

    /** 긴 변이 max를 넘으면 비율을 지켜 줄인 {너비, 높이}, 넘지 않으면 그대로. */
    public static int[] fit(int w, int h, int max) {
        int side = Math.max(w, h);
        if (side <= max) return new int[]{w, h};
        float k = max / (float) side;
        return new int[]{Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k))};
    }

    /**
     * 칸(cellW×cellH)을 빈틈없이 덮을 만큼만 줄인 {너비, 높이} (가운데를 잘라 보이므로 짧은 쪽이 칸에 맞는다). 이미 작으면 그대로.
     */
    public static int[] cover(int w, int h, int cellW, int cellH) {
        float k = Math.max(cellW / (float) w, cellH / (float) h);
        if (k >= 1) return new int[]{w, h};
        return new int[]{Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k))};
    }

    /** Only grid thumbnails are capped. Keep the original bytes for insertion. */
    static int[] previewTarget(int cellHeight) {
        int h = Math.min(240, Math.max(1, cellHeight));
        return new int[]{h * 4 / 3, h};
    }

    /** Visible part of a CENTER_CROP preview, in scaled decoder coordinates. */
    static int[] previewCrop(int w, int h, int cellW, int cellH) {
        int width = Math.min(w, cellW), height = Math.min(h, cellH);
        int x = (w - width) / 2, y = (h - height) / 2;
        return new int[]{x, y, x + width, y + height};
    }

    /**
     * 받은 원본(tempFile)을 붙여 넣을 파일로 만들고 이름을 돌려준다. 형식을 바꾸거나 너무 크면 목표 크기로 다시 인코딩하고,
     * 아니면 이름만 바꾼다 (복사하지 않는다). 받은 파일은 어느 경우든 남기지 않는다. 백그라운드 스레드에서 부른다.
     *
     * @param mime    받은 내용의 형식 ({@link #sniff})
     * @param outMime 넣을 형식 ({@link #target}, 클립보드로 넘길 때는 mime)
     */
    public static String save(Context context, File downloaded, String mime, String outMime) throws IOException {
        File out = new File(dir(context), PREFIX + randomHex());
        try {
            // 형식을 바꾸거나 긴 변이 MAX_SIDE보다 크면 다시 인코딩한다 (움직이는 GIF는 크기 때문에 바꾸지 않는다).
            boolean convert = !mime.equals(outMime);
            boolean big = !"image/gif".equals(mime) && longSide(downloaded) > MAX_SIDE;
            if (!convert && !big) {
                if (!downloaded.renameTo(out)) throw new IOException("rename");
                return out.getName();
            }
            Bitmap b = decode(downloaded, outMime);
            try (OutputStream o = new FileOutputStream(out)) {
                if (!b.compress(format(outMime), "image/png".equals(outMime) ? 100 : 90, o)) throw new IOException("encode");
            } finally {
                b.recycle();
            }
            return out.getName();
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            //noinspection ResultOfMethodCallIgnored
            out.delete();
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        } finally {
            //noinspection ResultOfMethodCallIgnored
            downloaded.delete();
        }
    }

    /** 픽셀을 읽지 않고 크기만 읽는다. */
    private static int longSide(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return Math.max(o.outWidth, o.outHeight);
    }

    /**
     * 긴 변이 MAX_SIDE 이하가 되게 바로 디코딩한다: 큰 사진을 원래 크기로 한 번 풀었다가 줄이지 않는다 (메모리 한 장 분만 쓴다).
     * JPEG로 넣을 때는 투명도가 필요 없어 픽셀당 2바이트로 디코딩해도 된다 (LOW_RAM).
     */
    private static Bitmap decode(File f, String outMime) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), (decoder, info, src) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);   // compress는 소프트웨어 비트맵만 읽는다
            int[] size = fit(info.getSize().getWidth(), info.getSize().getHeight(), MAX_SIDE);
            decoder.setTargetSize(size[0], size[1]);
            if ("image/jpeg".equals(outMime)) decoder.setMemorySizePolicy(ImageDecoder.MEMORY_POLICY_LOW_RAM);
        });
    }

    @SuppressWarnings("deprecation")
    private static Bitmap.CompressFormat format(String mime) {
        if ("image/png".equals(mime)) return Bitmap.CompressFormat.PNG;
        if ("image/webp".equals(mime)) {
            return Build.VERSION.SDK_INT >= 30 ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP;
        }
        return Bitmap.CompressFormat.JPEG;
    }

    /** 기기에 저장할 때의 폴더 (사진 앱에서 보이는 Pictures 아래). */
    public static final String GALLERY_FOLDER = "NewSwipe";

    /** 기기에 저장할 파일 이름: NewSwipe_20261201_153012.jpg (기기 시간대의 날짜·시각, 형식에 맞는 확장자). */
    public static String galleryName(java.util.Calendar time, String mime) {
        String ext = "image/png".equals(mime) ? "png" : "image/gif".equals(mime) ? "gif" : "image/webp".equals(mime) ? "webp" : "jpg";
        return String.format(java.util.Locale.ROOT, "NewSwipe_%1$tY%1$tm%1$td_%1$tH%1$tM%1$tS.%2$s", time, ext);
    }

    /**
     * 받은 원본(tempFile)을 그대로(줄이거나 바꾸지 않고) 기기의 사진 폴더(Pictures/NewSwipe)에 저장하고 파일 이름을 돌려준다.
     * MediaStore에 넣으므로 Android 10 이상에서는 권한이 필요 없다 (그 아래는 부르지 않는다). 받은 파일은 남기지 않는다.
     * 백그라운드 스레드에서 부른다.
     */
    @android.annotation.TargetApi(29)
    public static String saveToGallery(Context context, File downloaded, String mime) throws IOException {
        android.content.ContentResolver cr = context.getContentResolver();
        String name = galleryName(java.util.Calendar.getInstance(), mime);
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
        v.put(android.provider.MediaStore.Images.Media.MIME_TYPE, mime);
        v.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/" + GALLERY_FOLDER);
        v.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);   // 다 쓸 때까지 다른 앱에 보이지 않게
        android.net.Uri uri = null;
        try {
            uri = cr.insert(android.provider.MediaStore.Images.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY), v);
            if (uri == null) throw new IOException("insert");
            try (InputStream in = new FileInputStream(downloaded); OutputStream out = cr.openOutputStream(uri)) {
                if (out == null) throw new IOException("open");
                byte[] buf = new byte[16 * 1024];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            }
            v.clear();
            v.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(uri, v, null, null);
            return name;
        } catch (IOException | RuntimeException e) {
            if (uri != null) {
                try {
                    cr.delete(uri, null, null);   // 반쯤 쓴 항목을 남기지 않는다
                } catch (RuntimeException ignored) {
                    // 지우지 못했다
                }
            }
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        } finally {
            //noinspection ResultOfMethodCallIgnored
            downloaded.delete();
        }
    }

    /** 한 시간보다 오래된 파일을 지운다. */
    /** 한 시간이 지난 파일을 지우고, 폴더가 비면 폴더도 지운다. 파일을 보므로 백그라운드 스레드에서 부른다. */
    public static void prune(Context context) {
        File dir = dir(context);
        prune(dir, System.currentTimeMillis());
        String[] left = dir.list();
        //noinspection ResultOfMethodCallIgnored
        if (left != null && left.length == 0) dir.delete();
    }

    private static void prune(File dir, long now) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (now - f.lastModified() > KEEP_MS) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }
}
