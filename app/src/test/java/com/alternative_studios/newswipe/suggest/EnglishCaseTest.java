package com.alternative_studios.newswipe.suggest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class EnglishCaseTest {
    @Test
    public void capitalizesWellKnownProperNouns() {
        assertEquals("English", EnglishCase.proper("english"));
        assertEquals("Korean", EnglishCase.proper("korean"));
        assertEquals("Monday", EnglishCase.proper("monday"));
        assertEquals("I'll", EnglishCase.proper("i'll"));
        assertEquals("YouTube", EnglishCase.proper("youtube"));
        assertEquals("Korea's", EnglishCase.proper("korea's"));
    }

    @Test
    public void leavesCommonWordsAndTypedCaseAlone() {
        assertNull(EnglishCase.proper("may"));
        assertNull(EnglishCase.proper("march"));
        assertNull(EnglishCase.proper("china"));
        assertNull(EnglishCase.proper("hello"));
        assertNull(EnglishCase.proper("English"));
        assertNull(EnglishCase.proper(""));
        assertEquals("hello", EnglishCase.apply("hello"));
    }
}
