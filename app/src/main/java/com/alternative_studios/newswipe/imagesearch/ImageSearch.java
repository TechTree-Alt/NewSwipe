package com.alternative_studios.newswipe.imagesearch;

import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * 이미지 검색 (온라인 기능). 구현은 인터넷 판에만 있다 (src/internet: DuckDuckGo). 키보드는 {@link com.alternative_studios.newswipe.Online#imageSearch}로만 얻는다.
 * 붙잡는 것(연결·뷰)이 없어 닫을 필요가 없다. 모든 메서드는 백그라운드 스레드에서 부른다.
 */
public interface ImageSearch {

    /** 검색 결과 하나. thumb은 작은 미리보기, image는 원본 주소 (모르면 thumb과 같다). */
    final class Result {
        public final String thumb, image, title;
        public final int width, height;

        public Result(String thumb, String image, String title, int width, int height) {
            this.thumb = thumb;
            this.image = image == null || image.isEmpty() ? thumb : image;
            this.title = title == null ? "" : title;
            this.width = width;
            this.height = height;
        }

        /** 원본이 GIF인지 (주소의 확장자로 본다: 미리보기는 정지 이미지라 그것으로는 알 수 없다). */
        public boolean isGif() {
            return isGifUrl(image);
        }
    }

    /** 주소의 경로가 .gif로 끝나는지 (?·# 뒤는 보지 않고, 대소문자를 가리지 않는다). */
    static boolean isGifUrl(String url) {
        if (url == null) return false;
        int end = url.length();
        int q = url.indexOf('?'), h = url.indexOf('#');
        if (q >= 0) end = q;
        if (h >= 0 && h < end) end = h;
        return end >= 4 && url.regionMatches(true, end - 4, ".gif", 0, 4);
    }

    /** 받기 진행. total을 모르면 -1. false를 돌려주면 받기를 멈춘다 (IOException). */
    interface Progress {
        boolean update(long read, long total);
    }

    /**
     * 검색어로 이미지를 찾는다 (백그라운드 스레드에서 부른다). 결과가 없으면 빈 목록.
     * 연결하지 못하거나 응답을 읽지 못하면 IOException (메시지는 사용자에게 그대로 보인다).
     */
    List<Result> search(String query) throws IOException;

    /** 주소의 내용을 메모리로 받는다 (미리보기처럼 작은 것, 백그라운드 스레드). maxBytes를 넘으면 IOException. */
    byte[] fetch(String url, int maxBytes) throws IOException;

    /** 주소의 내용을 파일로 받는다 (원본, 백그라운드 스레드). 메모리에 통째로 두지 않는다. 실패하면 IOException (파일은 지운다). */
    void download(String url, File dest, long maxBytes, Progress progress) throws IOException;

}
