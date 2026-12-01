package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 이미지 검색의 요청 주소를 만들고 응답에서 결과를 뽑는 부분 (네트워크·WebView·org.json 없이 시험할 수 있게 떼어 냈다).
 *
 * <p>덕덕고: 검색 페이지에서 요청 토큰(vqd)을 읽고, 그 토큰으로 이미지 결과(JSON, i.js)를 받는다.
 * 구글: 결과 페이지가 스크립트로 그려지므로 보이지 않는 WebView로 열고, 페이지 안의 데이터에서
 * [미리보기 주소, 높이, 너비], [원본 주소, 높이, 너비] 쌍을 읽는다. 둘 다 세이프서치를 켠다.
 */
final class ImageRequests {
    private ImageRequests() {
    }

    /** 결과를 이만큼까지만 쓴다. */
    static final int MAX_RESULTS = 100;

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, StandardCharsets.UTF_8.name());
        } catch (java.io.UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    /** 덕덕고의 지역 코드: 한국어로 쓰면 한국 결과를 앞세운다. */
    static String ddgRegion(boolean korean) {
        return korean ? "kr-kr" : "wt-wt";
    }

    static String ddgPageUrl(String query) {
        return "https://duckduckgo.com/?q=" + enc(query) + "&iax=images&ia=images";
    }

    private static final Pattern VQD = Pattern.compile("vqd\\\\?[\"']?\\s*[=:]\\s*\\\\?[\"']?([0-9][0-9-]{4,})");

    /** 검색 페이지에서 요청 토큰을 읽는다 (vqd="4-…", vqd=4-…, "vqd":"4-…"). 없으면 null. */
    static String ddgVqd(String html) {
        if (html == null) return null;
        Matcher m = VQD.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    /** 이미지 결과 주소. p=1: 세이프서치 (보통). */
    static String ddgApiUrl(String query, String vqd, String region) {
        return "https://duckduckgo.com/i.js?l=" + region + "&o=json&q=" + enc(query) + "&vqd=" + enc(vqd) + "&f=,,,,,&p=1";
    }

    /** 구글 이미지 검색 주소 (udm=2: 이미지 탭, safe=active: 세이프서치). */
    static String googleUrl(String query, boolean korean) {
        return "https://www.google.com/search?q=" + enc(query) + "&udm=2&safe=active&hl=" + (korean ? "ko" : "en");
    }

    /**
     * 구글 결과 페이지 안에서 돌리는 스크립트: 결과 데이터(미리보기·원본 쌍)를 찾아 그 부분만 "P…"로 돌려준다.
     * 쌍이 아직 없으면 페이지의 미리보기 이미지 주소만 "T…"로 돌려준다. 페이지 전체(수백 KB~수 MB)를 앱으로 넘기지 않는다.
     * 돌려준 글은 {@link #googleResults}가 읽는다 (같은 꼴이라 같은 규칙으로 읽힌다).
     */
    static final String GOOGLE_EXTRACT_JS = "(function(){try{"
            + "var h=document.documentElement.innerHTML,"
            + "re=/\\[\"https:\\/\\/encrypted-tbn\\d?\\.gstatic\\.com\\/images\\?[^\"]+\",\\d+,\\d+\\],\\[\"https?:\\/\\/[^\"]+\",\\d+,\\d+\\]/g,"
            + "o=[],m;while((m=re.exec(h))&&o.length<" + (MAX_RESULTS + 20) + ")o.push(m[0]);"
            + "if(o.length)return 'P'+o.join(',');"
            + "var t=[],im=document.images;for(var i=0;i<im.length&&t.length<" + MAX_RESULTS + ";i++){"
            + "var u=im[i].getAttribute('src')||im[i].getAttribute('data-src')||'';"
            + "if(u.indexOf('encrypted-tbn')>=0)t.push(u);}"
            + "return 'T'+t.join(' ');}catch(e){return 'E';}})()";

    /**
     * WebView의 User-Agent를 일반 Chrome과 같게 한다: WebView 표시("; wv")와 "Version/4.0"을 뗀다.
     * 구글은 WebView라고 밝힌 요청에 결과가 다르거나 빈 페이지를 주는 일이 있다.
     */
    static String chromeUserAgent(String webViewUa) {
        if (webViewUa == null || webViewUa.isEmpty()) return ImageHttp.USER_AGENT;
        return webViewUa.replace("; wv)", ")").replace(" Version/4.0", "");
    }

    /** 미리보기와 원본이 이어진 쌍: ["https://encrypted-tbn….gstatic.com/images?…",h,w],["원본",h,w] */
    private static final Pattern GOOGLE_PAIR = Pattern.compile(
            "\\[\"(https://encrypted-tbn[0-9]?\\.gstatic\\.com/images\\?[^\"]+)\",(\\d+),(\\d+)\\],\\[\"(https?://[^\"]+)\",(\\d+),(\\d+)\\]");
    /** 쌍을 찾지 못했을 때: 페이지의 미리보기 이미지만이라도 쓴다 (원본 대신 미리보기를 붙여 넣는다). */
    private static final Pattern GOOGLE_THUMB = Pattern.compile(
            "https://encrypted-tbn[0-9]?\\.gstatic\\.com/images\\?[^\"'\\s<>]+");

    /** 구글 결과 페이지(HTML과 그 안의 스크립트)에서 결과를 뽑는다. */
    static List<ImageSearch.Result> googleResults(String html) {
        List<ImageSearch.Result> out = new ArrayList<>();
        if (html == null) return out;
        Set<String> seen = new LinkedHashSet<>();
        Matcher m = GOOGLE_PAIR.matcher(html);
        while (m.find() && out.size() < MAX_RESULTS) {
            String thumb = unescape(m.group(1)), image = unescape(m.group(4));
            if (!isWeb(image) || !seen.add(image)) continue;
            out.add(new ImageSearch.Result(thumb, image, "", parse(m.group(6)), parse(m.group(5))));
        }
        if (!out.isEmpty()) return out;
        m = GOOGLE_THUMB.matcher(html);
        while (m.find() && out.size() < MAX_RESULTS) {
            String thumb = unescape(m.group());
            if (seen.add(thumb)) out.add(new ImageSearch.Result(thumb, thumb, "", 0, 0));
        }
        return out;
    }

    /** 스크립트·HTML 안의 이스케이프를 푼다: \\uXXXX, \\xXX, \\/, &amp;. */
    static String unescape(String s) {
        if (s.indexOf('\\') < 0 && !s.contains("&amp;")) return s;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                if (n == 'u' && i + 5 < s.length() && hex(s, i + 2, 4) >= 0) {
                    b.append((char) hex(s, i + 2, 4));
                    i += 5;
                    continue;
                }
                if (n == 'x' && i + 3 < s.length() && hex(s, i + 2, 2) >= 0) {
                    b.append((char) hex(s, i + 2, 2));
                    i += 3;
                    continue;
                }
                if (n == '/' || n == '\\' || n == '"') {
                    b.append(n);
                    i++;
                    continue;
                }
            }
            if (c == '&' && s.startsWith("&amp;", i)) {
                b.append('&');
                i += 4;
                continue;
            }
            b.append(c);
        }
        return b.toString();
    }

    private static int hex(String s, int from, int len) {
        if (from + len > s.length()) return -1;
        int v = 0;
        for (int i = from; i < from + len; i++) {
            int d = Character.digit(s.charAt(i), 16);
            if (d < 0) return -1;
            v = v * 16 + d;
        }
        return v;
    }

    private static int parse(String digits) {
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 받아도 되는 주소인지: http·https만 (결과는 남의 서버가 준 것이라 file: 등은 받지 않는다). */
    static boolean isWeb(String url) {
        return url != null && (url.startsWith("https://") || url.startsWith("http://")) && url.length() < 4096;
    }
}
