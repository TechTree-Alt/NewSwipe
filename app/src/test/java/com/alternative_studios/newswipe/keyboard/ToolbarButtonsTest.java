package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class ToolbarButtonsTest {
    @Test
    public void defaultsWhenNothingStored() {
        String[][] o = ToolbarButtons.order(null);
        assertArrayEquals(ToolbarButtons.DEFAULT_LEFT, o[0]);
        assertArrayEquals(ToolbarButtons.DEFAULT_RIGHT, o[1]);
    }

    @Test
    public void roundTripsBothSides() {
        String[] left = {"settings", "clipboard", "textedit", "translate", "imagesearch", "hanja"};
        String[] right = {"hide", "emoji", "voice", "undo", "onehand", "float"};
        String[][] o = ToolbarButtons.order(ToolbarButtons.join(left, right));
        assertArrayEquals(left, o[0]);
        assertArrayEquals(right, o[1]);
    }

    @Test
    public void emptySideIsKept() {
        String[][] o = ToolbarButtons.order(ToolbarButtons.join(ToolbarButtons.ALL, new String[0]));
        assertArrayEquals(ToolbarButtons.ALL, o[0]);
        assertArrayEquals(new String[0], o[1]);
    }

    @Test
    public void dropsUnknownAndDuplicatesAndAddsMissingToDefaultSide() {
        String[][] o = ToolbarButtons.order("emoji,bogus,emoji|clipboard,emoji");
        assertArrayEquals(new String[]{"emoji", "voice", "undo", "textedit", "translate", "imagesearch", "hanja"}, o[0]);
        assertArrayEquals(new String[]{"clipboard", "onehand", "float", "settings", "hide"}, o[1]);
    }

    @Test
    public void oneHandButtonIsAddedToSavedOrders() {
        // 한 손 모드 버튼이 생기기 전에 저장한 배치에는 오른쪽 끝에 붙는다.
        String[][] o = ToolbarButtons.order("clipboard,emoji,voice,undo|settings,hide");
        assertArrayEquals(new String[]{"clipboard", "emoji", "voice", "undo", "textedit", "translate", "imagesearch", "hanja"}, o[0]);
        assertArrayEquals(new String[]{"settings", "hide", "onehand", "float"}, o[1]);
    }

    @Test
    public void textEditButtonIsAddedToEndOfLeftSide() {
        // 텍스트 편집 버튼이 생기기 전에 저장한 배치에는 왼쪽 끝에 붙는다 (기본으로 꺼져 있어 켜야 보인다).
        String[][] o = ToolbarButtons.order("undo,clipboard|emoji,voice,onehand,float,settings,hide");
        assertArrayEquals(new String[]{"undo", "clipboard", "textedit", "translate", "imagesearch", "hanja"}, o[0]);
        assertArrayEquals(new String[]{"emoji", "voice", "onehand", "float", "settings", "hide"}, o[1]);
    }

    @Test
    public void translateButtonIsAddedToEndOfLeftSide() {
        // 번역 버튼이 생기기 전에 저장한 배치에는 왼쪽 끝에 붙는다 (기본으로 꺼져 있어 켜야 보인다).
        String[][] o = ToolbarButtons.order("undo,clipboard,textedit|emoji,voice,onehand,float,settings,hide");
        assertArrayEquals(new String[]{"undo", "clipboard", "textedit", "translate", "imagesearch", "hanja"}, o[0]);
        assertArrayEquals(new String[]{"emoji", "voice", "onehand", "float", "settings", "hide"}, o[1]);
    }

    @Test
    public void imageSearchButtonIsAddedToEndOfLeftSide() {
        // 이미지 검색 버튼이 생기기 전에 저장한 배치에는 왼쪽 끝에 붙는다 (기본으로 꺼져 있어 켜야 보인다).
        String[][] o = ToolbarButtons.order("translate,undo|clipboard,emoji,voice,textedit,onehand,float,settings,hide");
        assertArrayEquals(new String[]{"translate", "undo", "imagesearch", "hanja"}, o[0]);
        assertArrayEquals(new String[]{"clipboard", "emoji", "voice", "textedit", "onehand", "float", "settings", "hide"}, o[1]);
    }

    @Test
    public void hanjaButtonIsAddedToEndOfLeftSide() {
        // 한자 버튼이 생기기 전에 저장한 배치에는 왼쪽 끝에 붙는다 (한자 팩을 설치해야 보인다).
        String[][] o = ToolbarButtons.order("undo,imagesearch|clipboard,emoji,voice,textedit,translate,onehand,float,settings,hide");
        assertArrayEquals(new String[]{"undo", "imagesearch", "hanja"}, o[0]);
        org.junit.Assert.assertFalse(ToolbarButtons.isOnline(ToolbarButtons.HANJA));
    }

    @Test
    public void onlineButtons() {
        org.junit.Assert.assertTrue(ToolbarButtons.isOnline(ToolbarButtons.TRANSLATE));
        org.junit.Assert.assertTrue(ToolbarButtons.isOnline(ToolbarButtons.IMAGE_SEARCH));
        org.junit.Assert.assertFalse(ToolbarButtons.isOnline(ToolbarButtons.CLIPBOARD));
    }
}
