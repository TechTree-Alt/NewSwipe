package com.alternative_studios.newswipe.imagesearch;

import java.io.IOException;
import java.util.List;

/**
 * 이미지 검색 (온라인 기능). 구현은 인터넷 판에만 있다 (src/internet: 덕덕고·구글). 키보드는 {@link com.alternative_studios.newswipe.Online#imageSearch}로만 얻는다.
 * 검색 한 번(키보드의 결과 창이 열려 있는 동안)마다 하나를 만들고, 다 쓰면 {@link #close}로 놓는다.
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
    }

    /**
     * 검색어로 이미지를 찾는다 (백그라운드 스레드에서 부른다). 결과가 없으면 빈 목록.
     * 연결하지 못하거나 응답을 읽지 못하면 IOException (메시지는 사용자에게 그대로 보인다).
     */
    List<Result> search(String query) throws IOException;

    /** 주소의 내용을 받는다 (백그라운드 스레드). maxBytes를 넘으면 IOException. */
    byte[] fetch(String url, int maxBytes) throws IOException;

    /** 진행 중인 일을 멈추고 쓰던 것(구글: 숨은 WebView)을 놓는다. 어느 스레드에서 불러도 된다. */
    void close();
}
