package com.alternative_studios.newswipe.online;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;


public class ImageRequestsTest {

    @Test
    public void duckDuckGoUrlsEncodeTheQuery() {
        assertEquals("https://duckduckgo.com/?q=%EA%B3%A0%EC%96%91%EC%9D%B4+%EC%82%AC%EC%A7%84&iax=images&ia=images",
                ImageRequests.ddgPageUrl("고양이 사진"));
        assertEquals("https://duckduckgo.com/i.js?l=kr-kr&o=json&q=a%26b&vqd=4-123&f=,,,,,&p=1",
                ImageRequests.ddgApiUrl("a&b", "4-123", ImageRequests.ddgRegion(true)));
        assertEquals("wt-wt", ImageRequests.ddgRegion(false));
    }

    @Test
    public void readsVqdInItsVariousForms() {
        assertEquals("4-1234567890", ImageRequests.ddgVqd("<script>vqd=\"4-1234567890\";</script>"));
        assertEquals("4-98765432101234", ImageRequests.ddgVqd("...&vqd=4-98765432101234&p=1"));
        assertEquals("4-555555", ImageRequests.ddgVqd("{\"vqd\":\"4-555555\"}"));
        assertEquals("4-777777", ImageRequests.ddgVqd("vqd=\\\"4-777777\\\""));
        assertNull(ImageRequests.ddgVqd("<html>no token</html>"));
        assertNull(ImageRequests.ddgVqd(null));
    }

    @Test
    public void onlyWebUrlsAreFetched() {
        assertTrue(ImageRequests.isWeb("https://a.b/c.jpg"));
        assertFalse(ImageRequests.isWeb("http://a.b/c.jpg"));   // 평문 통신은 받지 않는다
        assertFalse(ImageRequests.isWeb("file:///data/data/x"));
        assertFalse(ImageRequests.isWeb("content://x/y"));
        assertFalse(ImageRequests.isWeb("javascript:alert(1)"));
        assertFalse(ImageRequests.isWeb(null));
    }

}
