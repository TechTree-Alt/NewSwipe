package com.alternative_studios.newswipe.imagesearch;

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
        assertNull(ImageFiles.sniff(null));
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
    public void sampleSizeHalvesUntilNearMax() {
        assertEquals(1, ImageFiles.sampleSize(1000, 800, 2048));
        assertEquals(1, ImageFiles.sampleSize(4095, 100, 2048));
        assertEquals(2, ImageFiles.sampleSize(4096, 100, 2048));
        assertEquals(4, ImageFiles.sampleSize(100, 9000, 2048));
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
