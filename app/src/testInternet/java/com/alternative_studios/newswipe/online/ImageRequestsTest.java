package com.alternative_studios.newswipe.online;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import org.junit.Test;

import java.util.List;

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
    public void googleUrlUsesImageTabAndSafeSearch() {
        String u = ImageRequests.googleUrl("cat & dog", true);
        assertTrue(u.startsWith("https://www.google.com/search?q=cat+%26+dog&"));
        assertTrue(u.contains("udm=2"));
        assertTrue(u.contains("safe=active"));
        assertTrue(u.endsWith("hl=ko"));
    }

    @Test
    public void readsGoogleThumbnailOriginalPairs() {
        String html = "<script>var d=[1,[\"https://encrypted-tbn0.gstatic.com/images?q\\u003dtbn:ANd9GcA\\u0026s\\u003d10\",183,275],"
                + "[\"https://example.com/cat.jpg\",800,1200],null],"
                + "[\"https://encrypted-tbn1.gstatic.com/images?q\\u003dtbn:ANd9GcB\",100,150],[\"https://example.org/a\\/b.png?x\\u003d1\",50,60],"
                + "[\"https://encrypted-tbn0.gstatic.com/images?q\\u003dtbn:dup\",1,1],[\"https://example.com/cat.jpg\",800,1200]</script>";
        List<ImageSearch.Result> r = ImageRequests.googleResults(html);
        assertEquals(2, r.size());
        assertEquals("https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcA&s=10", r.get(0).thumb);
        assertEquals("https://example.com/cat.jpg", r.get(0).image);
        assertEquals(1200, r.get(0).width);
        assertEquals(800, r.get(0).height);
        assertEquals("https://example.org/a/b.png?x=1", r.get(1).image);
    }

    @Test
    public void fallsBackToThumbnailsInThePage() {
        String html = "<img src=\"https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcX&amp;s=0\" alt=\"\">"
                + "<img src=\"https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcX&amp;s=0\">"
                + "<img src=\"https://encrypted-tbn2.gstatic.com/images?q=tbn:ANd9GcY\">";
        List<ImageSearch.Result> r = ImageRequests.googleResults(html);
        assertEquals(2, r.size());
        assertEquals("https://encrypted-tbn0.gstatic.com/images?q=tbn:ANd9GcX&s=0", r.get(0).thumb);
        assertEquals(r.get(0).thumb, r.get(0).image);
        assertEquals("https://encrypted-tbn2.gstatic.com/images?q=tbn:ANd9GcY", r.get(1).image);
    }

    @Test
    public void nothingFound() {
        assertTrue(ImageRequests.googleResults("<html>Our systems have detected unusual traffic</html>").isEmpty());
        assertTrue(ImageRequests.googleResults(null).isEmpty());
    }

    @Test
    public void onlyWebUrlsAreFetched() {
        assertTrue(ImageRequests.isWeb("https://a.b/c.jpg"));
        assertTrue(ImageRequests.isWeb("http://a.b/c.jpg"));
        assertFalse(ImageRequests.isWeb("file:///data/data/x"));
        assertFalse(ImageRequests.isWeb("content://x/y"));
        assertFalse(ImageRequests.isWeb("javascript:alert(1)"));
        assertFalse(ImageRequests.isWeb(null));
    }

    @Test
    public void unescapesScriptStrings() {
        assertEquals("a=b&c/d\"", ImageRequests.unescape("a\\u003db\\x26c\\/d\\\""));
        assertEquals("x&y", ImageRequests.unescape("x&amp;y"));
        assertEquals("plain", ImageRequests.unescape("plain"));
        assertEquals("bad\\u00zz", ImageRequests.unescape("bad\\u00zz"));
    }

    @Test
    public void readsWhatThePageScriptReturns() {
        // GOOGLE_EXTRACT_JS가 돌려주는 꼴: 찾은 쌍을 쉼표로 이은 것 ("P" 뒤), 또는 미리보기 주소를 띄어 쓴 것 ("T" 뒤).
        String pairs = "[\"https://encrypted-tbn0.gstatic.com/images?q\\u003dtbn:A\",1,2],[\"https://x.com/a.jpg\",10,20],"
                + "[\"https://encrypted-tbn0.gstatic.com/images?q\\u003dtbn:B\",1,2],[\"https://x.com/b.jpg\",10,20]";
        List<ImageSearch.Result> r = ImageRequests.googleResults(pairs);
        assertEquals(2, r.size());
        assertEquals("https://x.com/b.jpg", r.get(1).image);
        String thumbs = "https://encrypted-tbn0.gstatic.com/images?q=tbn:A&s=0 https://encrypted-tbn0.gstatic.com/images?q=tbn:B";
        r = ImageRequests.googleResults(thumbs);
        assertEquals(2, r.size());
        assertEquals("https://encrypted-tbn0.gstatic.com/images?q=tbn:A&s=0", r.get(0).thumb);
    }

    @Test
    public void webViewUserAgentLooksLikeChrome() {
        String wv = "Mozilla/5.0 (Linux; Android 14; Pixel 8; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.0.0 Mobile Safari/537.36";
        assertEquals("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
                ImageRequests.chromeUserAgent(wv));
        assertEquals(ImageHttp.USER_AGENT, ImageRequests.chromeUserAgent(null));
    }
}
