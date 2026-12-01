package com.alternative_studios.newswipe.online;

import android.util.JsonReader;
import android.util.JsonToken;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 덕덕고 이미지 검색. API 키 없이 검색 페이지의 요청 토큰으로 결과(JSON)를 받는다 ({@link ImageRequests}).
 * 보내는 것은 검색어와 지역 코드뿐이다. 미리보기는 덕덕고가 넘겨주는 이미지 서버에서, 원본은 그 이미지가 있는 사이트에서 받는다.
 */
final class DuckDuckGoImages implements ImageSearch {
    /** 붙잡는 것이 없어 하나를 함께 쓴다. */
    static final DuckDuckGoImages INSTANCE = new DuckDuckGoImages();

    private DuckDuckGoImages() {
    }

    private static final String REFERER = "https://duckduckgo.com/";
    private static final int MAX_PAGE = 1024 * 1024, MAX_JSON = 2 * 1024 * 1024;

    @Override
    public List<Result> search(String query) throws IOException {
        String page = text(ImageHttp.get(ImageRequests.ddgPageUrl(query), null, MAX_PAGE));
        String vqd = ImageRequests.ddgVqd(page);
        if (vqd == null) throw new IOException(L.t("덕덕고에서 결과를 받지 못했습니다", "Couldn't get results from DuckDuckGo"));
        // 결과 목록(JSON)은 통째로 문자열·객체 트리로 만들지 않고, 받는 대로 흘려 읽으며 쓰는 칸만 꺼낸다
        // (키보드 프로세스의 힙이 한 번 크게 늘면 쉽게 줄지 않는다).
        List<Result> out = ImageHttp.read(ImageRequests.ddgApiUrl(query, vqd, ImageRequests.ddgRegion(L.ko())), REFERER, MAX_JSON,
                in -> parse(new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8))));
        return out;
    }

    @Override
    public byte[] fetch(String url, int maxBytes) throws IOException {
        return ImageHttp.get(url, null, maxBytes);
    }

    @Override
    public void download(String url, java.io.File dest, long maxBytes, Progress progress) throws IOException {
        ImageHttp.download(url, dest, maxBytes, progress);
    }

    /** {"results":[{"image":…,"thumbnail":…,"title":…,"width":…,"height":…}, …], …}에서 결과를 꺼낸다. */
    private static List<Result> parse(JsonReader r) throws IOException {
        List<Result> out = new ArrayList<>();
        try {
            r.beginObject();
            while (r.hasNext()) {
                if (!"results".equals(r.nextName()) || r.peek() != JsonToken.BEGIN_ARRAY) {
                    r.skipValue();
                    continue;
                }
                r.beginArray();
                while (r.hasNext()) {
                    if (out.size() >= ImageRequests.MAX_RESULTS || r.peek() != JsonToken.BEGIN_OBJECT) {
                        r.skipValue();
                        continue;
                    }
                    String thumb = null, image = null, title = null;
                    int w = 0, h = 0;
                    r.beginObject();
                    while (r.hasNext()) {
                        String name = r.nextName();
                        JsonToken t = r.peek();
                        if (t == JsonToken.STRING && "thumbnail".equals(name)) thumb = r.nextString();
                        else if (t == JsonToken.STRING && "image".equals(name)) image = r.nextString();
                        else if (t == JsonToken.STRING && "title".equals(name)) title = r.nextString();
                        else if (t == JsonToken.NUMBER && "width".equals(name)) w = r.nextInt();
                        else if (t == JsonToken.NUMBER && "height".equals(name)) h = r.nextInt();
                        else r.skipValue();
                    }
                    r.endObject();
                    if (ImageRequests.isWeb(thumb)) out.add(new Result(thumb, ImageRequests.isWeb(image) ? image : thumb, title, w, h));
                }
                r.endArray();
            }
            r.endObject();
        } catch (IllegalStateException | NumberFormatException e) {
            throw new IOException(L.t("덕덕고의 응답을 읽지 못했습니다", "Couldn't read DuckDuckGo's response"));
        }
        return out;
    }

    private static String text(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }
}
