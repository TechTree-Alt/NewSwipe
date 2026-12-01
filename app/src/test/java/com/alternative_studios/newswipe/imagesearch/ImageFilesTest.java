package com.alternative_studios.newswipe.imagesearch;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

public class ImageFilesTest {

    private static byte[] head(int... b) {
        byte[] out = new byte[16];
        for (int i = 0; i < b.length; i++) out[i] = (byte) b[i];
        return out;
    }

    @Test
    public void sniffsCommonFormats() {
        assertEquals("image/jpeg", ImageFiles.sniff(head(0xFF, 0xD8, 0xFF, 0xE0)));
        assertEquals("image/png", ImageFiles.sniff(head(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)));
        assertEquals("image/gif", ImageFiles.sniff(head('G', 'I', 'F', '8', '9', 'a')));
        assertEquals("image/webp", ImageFiles.sniff(head('R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P')));
    }

    @Test
    public void unknownOrShortIsNull() {
        assertNull(ImageFiles.sniff((byte[]) null));
        assertNull(ImageFiles.sniff(new byte[3]));
        assertNull(ImageFiles.sniff("<!DOCTYPE html><html>".getBytes()));
        assertNull(ImageFiles.sniff(head('R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'A', 'V', 'E')));
    }

    private static Predicate<String> accepts(String... mimes) {
        Set<String> set = new HashSet<>(Arrays.asList(mimes));
        return set::contains;
    }

    @Test
    public void targetKeepsAcceptedFormat() {
        assertEquals("image/webp", ImageFiles.target("image/webp", accepts("image/webp", "image/png")));
        assertEquals("image/gif", ImageFiles.target("image/gif", accepts("image/gif", "image/png")));
    }

    @Test
    public void targetConvertsToPngThenJpeg() {
        assertEquals("image/png", ImageFiles.target("image/webp", accepts("image/png", "image/jpeg")));
        assertEquals("image/jpeg", ImageFiles.target("image/webp", accepts("image/jpeg")));
        assertNull(ImageFiles.target("image/webp", accepts()));
    }

    @Test
    public void fitShrinksOnlyLargeImages() {
        assertArrayEquals(new int[]{1000, 800}, ImageFiles.fit(1000, 800, 2048));
        assertArrayEquals(new int[]{2048, 1024}, ImageFiles.fit(4096, 2048, 2048));
        assertArrayEquals(new int[]{683, 2048}, ImageFiles.fit(1000, 3000, 2048));
    }

    @Test
    public void coverFillsTheCellWithTheShortSide() {
        // 가로로 긴 사진: 높이가 칸에 맞고 너비는 넘친다 (가운데를 잘라 보인다).
        assertArrayEquals(new int[]{400, 200}, ImageFiles.cover(1600, 800, 300, 200));
        // 세로로 긴 사진: 너비가 칸에 맞는다.
        assertArrayEquals(new int[]{300, 600}, ImageFiles.cover(1000, 2000, 300, 200));
        // 이미 칸보다 작으면 늘리지 않는다.
        assertArrayEquals(new int[]{100, 80}, ImageFiles.cover(100, 80, 300, 200));
    }

    @Test
    public void idsCannotEscapeTheFolder() {
        assertTrue(ImageFiles.isId("img-0123456789abcdef"));
        assertFalse(ImageFiles.isId("img-0123456789ABCDEF"));
        assertFalse(ImageFiles.isId("img-../../../etc/pas"));
        assertFalse(ImageFiles.isId("0123456789abcdef0123456789abcdef"));
        assertFalse(ImageFiles.isId(null));
    }

    @Test
    public void engines() {
        assertEquals(ImageSearchEngines.DUCKDUCKGO, ImageSearchEngines.DEFAULT);
        assertEquals(ImageSearchEngines.DUCKDUCKGO, ImageSearchEngines.orDefault(null));
        assertEquals(ImageSearchEngines.DUCKDUCKGO, ImageSearchEngines.orDefault("bing"));
        assertEquals(ImageSearchEngines.GOOGLE, ImageSearchEngines.orDefault("google"));
        assertEquals(ImageSearchEngines.GOOGLE, ImageSearchEngines.other(ImageSearchEngines.DUCKDUCKGO));
        assertEquals(ImageSearchEngines.DUCKDUCKGO, ImageSearchEngines.other(ImageSearchEngines.GOOGLE));
    }
}
