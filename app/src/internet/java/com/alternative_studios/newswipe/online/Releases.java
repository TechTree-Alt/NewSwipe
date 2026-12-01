package com.alternative_studios.newswipe.online;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GitHub 릴리스에서 받을 것을 고르는 규칙 (Android API 없이 순수 Java라 단위 테스트로 검사한다: src/testOnline).
 * <ul>
 *   <li>앱: 'Latest' 릴리스(v* 태그)의 온라인 판 APK. 이름에 'offline'이 없는 .apk (CI가 NewSwipe-v2.7.0.apk로 올리고,
 *       오프라인 판은 NewSwipe-Offline-v2.7.0.apk로 올린다).</li>
 *   <li>사전·언어 팩: 이름이 {@code <팩>-<버전>.zip}인 파일(ko-standard-2026.10.3.zip 등)이 든 릴리스 중 가장 최근 것.
 *       팩 릴리스는 'Latest'로 표시하지 않으므로(dict-pack.yml, cjk-pack.yml) 릴리스 목록에서 찾는다.</li>
 * </ul>
 */
public final class Releases {
    private Releases() {
    }

    /** 릴리스에 붙은 파일. */
    public static final class Asset {
        public final String name, url;
        public final long size;

        public Asset(String name, String url, long size) {
            this.name = name;
            this.url = url;
            this.size = size;
        }
    }

    /**
     * 릴리스 하나. body는 마크다운 원문, bodyHtml은 GitHub가 바꿔 준 HTML(요청했을 때만, 아니면 빈 문자열).
     * publishedAt은 ISO 8601(UTC) 문자열이라 문자열 순서가 곧 시간 순서다.
     */
    public static final class Release {
        public final String tag, name, body, bodyHtml, pageUrl, publishedAt;
        public final List<Asset> assets;

        public Release(String tag, String name, String body, String bodyHtml, String pageUrl, String publishedAt, List<Asset> assets) {
            this.tag = tag == null ? "" : tag;
            this.name = name == null ? "" : name;
            this.body = body == null ? "" : body;
            this.bodyHtml = bodyHtml == null ? "" : bodyHtml;
            this.pageUrl = pageUrl == null ? "" : pageUrl;
            this.publishedAt = publishedAt == null ? "" : publishedAt;
            this.assets = assets == null ? Collections.emptyList() : Collections.unmodifiableList(new ArrayList<>(assets));
        }
    }

    /** 릴리스와 그 안에서 고른 파일. */
    public static final class Pick {
        public final Release release;
        public final Asset asset;

        Pick(Release release, Asset asset) {
            this.release = release;
            this.asset = asset;
        }
    }

    // ---------------------------------------------------------------- 앱

    /**
     * 버전 문자열을 비교한다 (음수: a가 낮음, 0: 같음, 양수: a가 높음). 앞의 'v'와 '-' 뒤의 꼬리(-beta 등)는 보지 않고
     * 점으로 나눈 숫자를 차례로 비교하며, 모자란 자리는 0으로 본다 (2.6 = 2.6.0).
     */
    public static int compareVersions(String a, String b) {
        long[] x = numbers(a), y = numbers(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            long p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static long[] numbers(String v) {
        if (v == null) return new long[0];
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int cut = s.length();
        for (char c : new char[]{'-', '+', ' '}) {
            int i = s.indexOf(c);
            if (i >= 0) cut = Math.min(cut, i);
        }
        s = s.substring(0, cut);
        if (s.isEmpty()) return new long[0];
        String[] parts = s.split("\\.");
        long[] out = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            Matcher m = LEADING_DIGITS.matcher(parts[i]);
            if (!m.find()) return java.util.Arrays.copyOf(out, i);
            try {
                out[i] = Long.parseLong(m.group());
            } catch (NumberFormatException e) {
                return java.util.Arrays.copyOf(out, i);
            }
        }
        return out;
    }

    private static final Pattern LEADING_DIGITS = Pattern.compile("^\\d+");

    /** 릴리스 태그(v2.7.0)가 지금 버전(2.6.0)보다 새로운지. */
    public static boolean isNewer(String tag, String current) {
        return numbers(tag).length > 0 && compareVersions(tag, current) > 0;
    }

    /** 릴리스에 든 온라인 판 APK (없으면 null: 오프라인 판 APK를 온라인 판 위에 덮어 설치하지 않는다). */
    public static Asset onlineApk(Release r) {
        for (Asset a : r.assets) {
            String n = a.name.toLowerCase(Locale.ROOT);
            if (n.endsWith(".apk") && !n.contains("offline")) return a;
        }
        return null;
    }

    // ---------------------------------------------------------------- 팩

    /** 이름이 {@code prefix-<버전>.zip}인 파일 (prefix는 ko-standard처럼 팩의 이름). */
    public static Asset packAsset(Release r, String prefix) {
        for (Asset a : r.assets) {
            if (packVersion(a.name, prefix) != null) return a;
        }
        return null;
    }

    /** 팩 파일 이름의 버전 (ko-standard-2026.10.3.zip → 2026.10.3). 그 팩이 아니면 null. */
    public static String packVersion(String fileName, String prefix) {
        String head = prefix + "-";
        if (!fileName.startsWith(head) || !fileName.endsWith(".zip")) return null;
        String v = fileName.substring(head.length(), fileName.length() - 4);
        return v.isEmpty() || !Character.isDigit(v.charAt(0)) ? null : v;
    }

    /** 그 팩이 든 릴리스 중 가장 최근에 낸 것 (게시 시각, 같으면 팩 버전으로 고른다). 없으면 null. */
    public static Pick latestPack(List<Release> releases, String prefix) {
        Pick best = null;
        for (Release r : releases) {
            Asset a = packAsset(r, prefix);
            if (a == null) continue;
            if (best == null) {
                best = new Pick(r, a);
                continue;
            }
            int c = r.publishedAt.compareTo(best.release.publishedAt);
            if (c == 0) c = compareVersions(packVersion(a.name, prefix), packVersion(best.asset.name, prefix));
            if (c > 0) best = new Pick(r, a);
        }
        return best;
    }

    // ---------------------------------------------------------------- 변경 사항

    /*
     * 릴리스 노트 맨 위(첫 구분선 ---까지)에는 GitHub 웹에서 보는 사람을 위한 다운로드·의견 보내기 링크와 Google Play 배지가 있다.
     * 앱 안에서는 필요 없으므로 첫 구분선과 그 위를 떼고 보인다. 구분선이 없으면 모두 보인다.
     */

    private static final Pattern HR_TAG = Pattern.compile("<hr\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern MD_RULE = Pattern.compile("^ {0,3}([-*_])(?:[ \\t]*\\1){2,}[ \\t]*$");
    private static final Pattern MD_FENCE = Pattern.compile("^ {0,3}(```|~~~)");

    /** GitHub가 바꿔 준 HTML에서 첫 &lt;hr&gt;과 그 앞을 뗀다. */
    public static String htmlAfterFirstRule(String html) {
        if (html == null) return "";
        Matcher m = HR_TAG.matcher(html);
        return m.find() ? html.substring(m.end()).trim() : html;
    }

    /**
     * 마크다운에서 첫 구분선 줄(---, ***, ___)과 그 위를 뗀다. 글 바로 아래의 ---는 구분선이 아니라 제목 밑줄이므로
     * 빈 줄 다음(또는 맨 처음)에 있는 것만 구분선으로 본다. 코드 블록 안은 보지 않는다.
     */
    public static String markdownAfterFirstRule(String md) {
        if (md == null) return "";
        String[] lines = md.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        boolean fence = false, prevBlank = true;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (MD_FENCE.matcher(line).find()) fence = !fence;
            else if (!fence && prevBlank && MD_RULE.matcher(line).matches()) {
                StringBuilder rest = new StringBuilder();
                for (int j = i + 1; j < lines.length; j++) rest.append(lines[j]).append('\n');
                return rest.toString().trim();
            }
            prevBlank = line.trim().isEmpty();
        }
        return md;
    }

    private static final Pattern PR_CREDIT = Pattern.compile(" by @[\\w.-]+ in https?://\\S+");
    private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\((https?://[^)]+)\\)");
    private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    /**
     * 릴리스 설명(마크다운)을 대화상자에 그대로 보일 글로 다듬는다: 첫 구분선과 그 위를 떼고, 제목 기호·굵게·링크 문법과 GitHub가 자동으로 붙이는
     * 'by @사람 in 링크', 'Full Changelog' 줄을 뺀다. 남는 것이 없으면 빈 문자열.
     */
    public static String notes(String body) {
        if (body == null) return "";
        String s = COMMENT.matcher(markdownAfterFirstRule(body)).replaceAll("");
        StringBuilder out = new StringBuilder();
        for (String line : s.split("\n", -1)) {
            String t = line.trim();
            if (t.startsWith("**Full Changelog**") || t.startsWith("Full Changelog:")) continue;
            if (t.startsWith("#")) {
                t = t.replaceFirst("^#+\\s*", "");
            } else if (t.startsWith("* ") || t.startsWith("- ") || t.startsWith("+ ")) {
                t = "• " + t.substring(2).trim();
            }
            t = PR_CREDIT.matcher(t).replaceAll("");
            t = BOLD.matcher(t).replaceAll("$1");
            t = LINK.matcher(t).replaceAll("$1");
            out.append(t).append('\n');
        }
        return out.toString().replaceAll("\n{3,}", "\n\n").trim();
    }
}
