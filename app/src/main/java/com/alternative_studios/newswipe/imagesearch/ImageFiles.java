package com.alternative_studios.newswipe.imagesearch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.SecureRandom;
import java.util.function.Predicate;

/**
 * 이미지 검색에서 고른 이미지를 붙여 넣을 파일로 둔다. 파일은 캐시 폴더(cache/imagesearch)에 두고
 * {@link com.alternative_studios.newswipe.clipboard.ClipImageProvider}가 받는 앱에만 잠깐 읽기 권한을 주어 건넨다.
 * 받는 앱이 나중에 읽을 수 있도록 한 시간은 남겨 두고, 그보다 오래된 것은 새로 둘 때 지운다.
 */
public final class ImageFiles {
    private ImageFiles() {
    }

    private static final String DIR = "imagesearch";
    private static final String PREFIX = "img-";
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
        return new File(new File(context.getCacheDir(), DIR), id);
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

    /** 긴 변을 max 이하로 줄이는 2의 거듭제곱 표본 간격 (디코딩할 때 쓴다: 메모리를 아낀다). */
    public static int sampleSize(int w, int h, int max) {
        int s = 1;
        while (Math.max(w, h) / (s * 2) >= max) s *= 2;
        return s;
    }

    /**
     * 받은 이미지를 붙여 넣을 파일로 쓰고 이름을 돌려준다. 형식을 바꾸거나 너무 크면 다시 인코딩한다.
     * 파일 IO를 하므로 백그라운드 스레드에서 부른다. 쓰지 못하면 IOException.
     *
     * @param mime    받은 내용의 형식 ({@link #sniff})
     * @param outMime 넣을 형식 ({@link #target}, 클립보드로 넘길 때는 mime)
     */
    public static String save(Context context, byte[] data, String mime, String outMime) throws IOException {
        File dir = new File(context.getCacheDir(), DIR);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cache");
        prune(dir, System.currentTimeMillis());
        byte[] idBytes = new byte[8];
        RANDOM.nextBytes(idBytes);
        StringBuilder id = new StringBuilder(PREFIX);
        for (byte x : idBytes) id.append(Character.forDigit((x >> 4) & 0xF, 16)).append(Character.forDigit(x & 0xF, 16));
        File f = new File(dir, id.toString());
        try (OutputStream out = new FileOutputStream(f)) {
            // 형식을 바꾸거나 긴 변이 MAX_SIDE보다 크면 다시 인코딩한다 (움직이는 GIF는 크기 때문에 바꾸지 않는다).
            boolean convert = !mime.equals(outMime);
            boolean big = !"image/gif".equals(mime) && longSide(data) > MAX_SIDE;
            if (!convert && !big) {
                out.write(data);
            } else {
                Bitmap b = decode(data);
                if (b == null) throw new IOException("decode");
                boolean ok = b.compress(format(outMime), "image/png".equals(outMime) ? 100 : 90, out);
                b.recycle();
                if (!ok) throw new IOException("encode");
            }
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            throw e instanceof IOException ? (IOException) e : new IOException(e.toString());
        }
        return id.toString();
    }

    private static int longSide(byte[] data) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        return Math.max(o.outWidth, o.outHeight);
    }

    /** 긴 변이 MAX_SIDE 이하가 되게 디코딩한다 (크면 표본 간격으로 먼저 줄여 메모리를 아낀다). 읽지 못하면 null. */
    private static Bitmap decode(byte[] data) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        int sample = sampleSize(o.outWidth, o.outHeight, MAX_SIDE);
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
        if (b == null) return null;
        int side = Math.max(b.getWidth(), b.getHeight());
        if (side <= MAX_SIDE) return b;
        float k = MAX_SIDE / (float) side;
        Bitmap s = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
        if (s != b) b.recycle();
        return s;
    }

    @SuppressWarnings("deprecation")
    private static Bitmap.CompressFormat format(String mime) {
        if ("image/png".equals(mime)) return Bitmap.CompressFormat.PNG;
        if ("image/webp".equals(mime)) {
            return Build.VERSION.SDK_INT >= 30 ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP;
        }
        return Bitmap.CompressFormat.JPEG;
    }

    /** 한 시간보다 오래된 파일을 지운다. */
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
