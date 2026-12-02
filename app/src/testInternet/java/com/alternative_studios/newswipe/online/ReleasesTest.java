package com.alternative_studios.newswipe.online;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ReleasesTest {

    private static Releases.Asset asset(String name) {
        return new Releases.Asset(name, "https://example.invalid/" + name, 100);
    }

    private static Releases.Release release(String tag, String published, String... assets) {
        Releases.Asset[] a = new Releases.Asset[assets.length];
        for (int i = 0; i < assets.length; i++) a[i] = asset(assets[i]);
        return new Releases.Release(tag, tag, "", "", published, Arrays.asList(a));
    }

    @Test
    public void comparesVersions() {
        assertTrue(Releases.compareVersions("v2.7.0", "2.6.0") > 0);
        assertTrue(Releases.compareVersions("2.6.0", "v2.6.1") < 0);
        assertEquals(0, Releases.compareVersions("v2.6", "2.6.0"));
        assertTrue(Releases.compareVersions("2.10.0", "2.9.9") > 0);
        assertEquals(0, Releases.compareVersions("v2.7.0-beta1", "2.7.0"));
        assertTrue(Releases.compareVersions("2026.11.1", "2026.10.3") > 0);
    }

    @Test
    public void newerOnlyForHigherNumericTags() {
        assertTrue(Releases.isNewer("v2.7.0", "2.6.0"));
        assertFalse(Releases.isNewer("v2.6.0", "2.6.0"));
        assertFalse(Releases.isNewer("v2.5.9", "2.6.0"));
        assertFalse(Releases.isNewer("dict-2026.10.3", "2.6.0"));   // 숫자로 시작하지 않는 태그는 앱 버전이 아니다
        assertFalse(Releases.isNewer("", "2.6.0"));
    }

    @Test
    public void picksOnlineApkOnly() {
        Releases.Release r = release("v2.7.0", "2026-12-01T00:00:00Z", "NewSwipe-Offline-v2.7.0.apk", "NewSwipe-v2.7.0.apk");
        assertEquals("NewSwipe-v2.7.0.apk", Releases.onlineApk(r).name);
        assertNull(Releases.onlineApk(release("v2.7.0", "2026-12-01T00:00:00Z", "NewSwipe-Offline-v2.7.0.apk")));
    }

    @Test
    public void packVersionFromFileName() {
        assertEquals("2026.10.3", Releases.packVersion("ko-standard-2026.10.3.zip", "ko-standard"));
        assertNull(Releases.packVersion("ko-standard-LICENSE.txt", "ko-standard"));
        assertNull(Releases.packVersion("ja-standard-2026.11.1.zip", "ko-standard"));
        assertNull(Releases.packVersion("ko-standard-.zip", "ko-standard"));
    }

    @Test
    public void latestPackIsNewestReleaseHoldingIt() {
        List<Releases.Release> list = Arrays.asList(
                release("v2.7.0", "2026-12-01T00:00:00Z", "NewSwipe-v2.7.0.apk"),
                release("cjk-2026.11.1", "2026-11-20T00:00:00Z", "ja-standard-2026.11.1.zip", "zh-standard-2026.11.1.zip"),
                release("dict-2026.10.3", "2026-10-30T00:00:00Z", "ko-standard-2026.10.3.zip"),
                release("dict-2026.11.0", "2026-11-10T00:00:00Z", "ko-standard-2026.11.0.zip"),
                release("cjk-2026.10.1", "2026-10-01T00:00:00Z", "ja-standard-2026.10.1.zip", "zh-standard-2026.10.1.zip"));
        assertEquals("ko-standard-2026.11.0.zip", Releases.latestPack(list, "ko-standard").asset.name);
        assertEquals("ja-standard-2026.11.1.zip", Releases.latestPack(list, "ja-standard").asset.name);
        assertEquals("zh-standard-2026.11.1.zip", Releases.latestPack(list, "zh-standard").asset.name);
        assertNull(Releases.latestPack(list, "fr-standard"));
        assertNull(Releases.latestPack(Collections.emptyList(), "ko-standard"));
    }

    @Test
    public void cleansGeneratedReleaseNotes() {
        String body = "<!-- Release notes generated using configuration in .github/release.yml -->\r\n\r\n"
                + "## What's Changed\r\n"
                + "* 추가 언어 입력: 설명 문구 변경 by @someone in https://github.com/TechTree-Alt/NewSwipe/pull/164\r\n"
                + "- **굵게** 쓴 [링크](https://example.com) 항목\r\n\r\n\r\n"
                + "**Full Changelog**: https://github.com/TechTree-Alt/NewSwipe/compare/v2.5.0...v2.6.0";
        assertEquals("What's Changed\n• 추가 언어 입력: 설명 문구 변경\n• 굵게 쓴 링크 항목", Releases.notes(body));
        assertEquals("", Releases.notes(null));
        assertEquals("", Releases.notes("**Full Changelog**: https://example.com"));
    }

    @Test
    public void dropsIntroAboveFirstRule() {
        String md = "[⬇️ 다운로드](https://x/a.apk)\r\n[💬 의견 보내기](https://x/issues)\r\n\r\n<img src=\"b.svg\" />\r\n\r\n---\r\n\r\n"
                + "## 새 기능\r\n내용\r\n\r\n---\r\n\r\n## 고친 것";
        assertEquals("## 새 기능\n내용\n\n---\n\n## 고친 것", Releases.markdownAfterFirstRule(md));
        assertEquals("새 기능\n내용\n\n---\n\n고친 것", Releases.notes(md));
        // 글 바로 아래의 ---는 제목 밑줄, 코드 블록 안의 ---는 글자다
        assertEquals("제목\n---\n내용", Releases.markdownAfterFirstRule("제목\n---\n내용"));
        assertEquals("```\n\n---\n```", Releases.markdownAfterFirstRule("```\n\n---\n```"));
        assertEquals("끝", Releases.markdownAfterFirstRule("* * *\n끝"));
        assertEquals("구분선 없음", Releases.markdownAfterFirstRule("구분선 없음"));
    }

    @Test
    public void splitsNotesIntoSimpleStructure() {
        String md = "## 새 기능\n\n* **한글** 자판: 설명 by @a in https://github.com/x/pull/1\n  - 안쪽 `항목`\n1. 첫째\n\n\n<img src=\"a.png\">\n그냥 글";
        java.util.List<Releases.NoteLine> l = Releases.noteLines(md);
        assertEquals(7, l.size());
        assertEquals(Releases.NoteLine.HEADING, l.get(0).kind);
        assertEquals("새 기능", l.get(0).text);
        assertEquals(Releases.NoteLine.BLANK, l.get(1).kind);
        assertEquals(Releases.NoteLine.BULLET, l.get(2).kind);
        assertEquals("한글 자판: 설명", l.get(2).text);
        assertArrayEquals(new int[]{0, 2}, l.get(2).bold);
        assertEquals(0, l.get(2).depth);
        assertEquals("안쪽 항목", l.get(3).text);
        assertEquals(1, l.get(3).depth);
        assertEquals(Releases.NoteLine.NUMBERED, l.get(4).kind);
        assertEquals("1.", l.get(4).marker);
        assertEquals(Releases.NoteLine.BLANK, l.get(5).kind);   // 빈 줄 여럿과 태그만 있던 줄은 빈 줄 하나로
        assertEquals("그냥 글", l.get(6).text);
        assertEquals("새 기능\n\n• 한글 자판: 설명\n• 안쪽 항목\n1. 첫째\n\n그냥 글", Releases.notes(md));
    }
}
