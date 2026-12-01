package com.alternative_studios.newswipe.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class SwipeActionOnlineTest {
    @Test
    public void openTranslationAndImageSearchAreOnlineActions() {
        assertTrue(SwipeAction.isOnline(SwipeAction.TRANSLATE_OPEN));
        assertTrue(SwipeAction.isOnline(SwipeAction.IMAGE_SEARCH_OPEN));
        assertFalse(SwipeAction.isOnline(SwipeAction.EMOJI_OPEN));
        assertFalse(SwipeAction.isOnline(null));
    }

    @Test
    public void offeredForSwipesLongPressAndToolbar() {
        for (String id : new String[]{SwipeAction.TRANSLATE_OPEN, SwipeAction.IMAGE_SEARCH_OPEN}) {
            assertTrue(SwipeAction.isKnown(id));
            assertTrue(Arrays.asList(SwipeAction.idsForKeyboard(true)).contains(id));
            assertTrue(Arrays.asList(SwipeAction.idsForLongPress()).contains(id));
            assertTrue(Arrays.asList(SwipeAction.idsForLongSwipe()).contains(id));
            assertTrue(Arrays.asList(SwipeAction.idsForToolbar()).contains(id));
            assertTrue(Arrays.asList(SwipeAction.idsFor(FunctionSwipes.SPACE)).contains(id));
            // 기능 고르는 창에서는 '자판·창 전환' 갈래에 보인다.
            assertEquals(SwipeAction.category(SwipeAction.TEXT_EDIT_OPEN), SwipeAction.category(id));
        }
    }
}
