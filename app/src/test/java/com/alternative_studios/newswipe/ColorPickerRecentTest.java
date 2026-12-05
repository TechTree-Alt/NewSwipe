package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 색 고르기 창의 '최근 색': 저장 글 읽고 쓰기, 맨 앞에 넣기, 겹침·넘침. */
public class ColorPickerRecentTest {

    @Test
    public void parseSkipsBadAndDuplicates() {
        List<Integer> l = ColorPickerDialog.parseRecent("#FF0000,nope,#00ff00,#FF0000,,#abc");
        assertEquals(Arrays.asList(0xFFFF0000, 0xFF00FF00, 0xFFAABBCC), l);
        assertTrue(ColorPickerDialog.parseRecent(null).isEmpty());
        assertTrue(ColorPickerDialog.parseRecent("").isEmpty());
    }

    @Test
    public void addMovesToFrontAndCaps() {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < 20; i++) l = ColorPickerDialog.addRecent(l, 0xFF000000 | i);
        assertEquals(0xFF000013, (int) l.get(0));
        assertTrue(l.size() <= 8);
        int size = l.size();
        l = ColorPickerDialog.addRecent(l, l.get(3));
        assertEquals(size, l.size());
        // 알파는 버리고 불투명으로
        l = ColorPickerDialog.addRecent(l, 0x00123456);
        assertEquals(0xFF123456, (int) l.get(0));
    }

    @Test
    public void joinRoundTrip() {
        List<Integer> l = Arrays.asList(0xFF2F62E8, 0xFF000000, 0xFFFFFFFF);
        assertEquals("#2F62E8,#000000,#FFFFFF", ColorPickerDialog.joinRecent(l));
        assertEquals(l, ColorPickerDialog.parseRecent(ColorPickerDialog.joinRecent(l)));
    }
}
