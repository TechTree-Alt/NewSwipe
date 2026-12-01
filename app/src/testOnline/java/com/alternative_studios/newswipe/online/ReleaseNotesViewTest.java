package com.alternative_studios.newswipe.online;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReleaseNotesViewTest {

    @Test
    public void acceptsOnlyImages() {
        assertEquals("image/png", ReleaseNotesView.imageType("image/png", "/a"));
        assertEquals("image/jpeg", ReleaseNotesView.imageType("image/jpeg; charset=binary", "/a"));
        // raw.githubusercontent.com은 SVG 등을 text/plain으로 준다: 확장자로 정한다
        assertEquals("image/svg+xml", ReleaseNotesView.imageType("text/plain; charset=utf-8", "/docs/get-it-googleplay.svg"));
        assertEquals("image/png", ReleaseNotesView.imageType("application/octet-stream", "/x/shot.PNG"));
        assertNull(ReleaseNotesView.imageType("text/html", "/evil.png"));
        assertNull(ReleaseNotesView.imageType("text/plain", "/script.js"));
        assertNull(ReleaseNotesView.imageType(null, "/readme"));
    }

    @Test
    public void escapesHeader() {
        assertEquals("&lt;b&gt;2.7&amp;&quot;&#39;", ReleaseNotesView.escape("<b>2.7&\"'"));
    }

    @Test
    public void pageLocksDownAndKeepsBody() {
        String page = ReleaseNotesView.page(0xFF000000, 0xFF666666, 0xFF2D9CFF, "지금 버전 <2.6.0>", "<h2>새 기능</h2>");
        assertTrue(page.contains("Content-Security-Policy"));
        assertTrue(page.contains("default-src 'none'"));
        assertTrue(page.contains("<h2>새 기능</h2>"));
        assertTrue(page.contains("지금 버전 &lt;2.6.0&gt;"));
        assertFalse(page.contains("<script"));
    }
}
