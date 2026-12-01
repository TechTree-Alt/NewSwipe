package com.alternative_studios.newswipe.online;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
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
        String json = text(ImageHttp.get(ImageRequests.ddgApiUrl(query, vqd, ImageRequests.ddgRegion(L.ko())), REFERER, MAX_JSON));
        List<Result> out = new ArrayList<>();
        try {
            JSONArray a = new JSONObject(json).optJSONArray("results");
            for (int i = 0; a != null && i < a.length() && out.size() < ImageRequests.MAX_RESULTS; i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String thumb = o.optString("thumbnail"), image = o.optString("image");
                if (!ImageRequests.isWeb(thumb)) continue;
                out.add(new Result(thumb, ImageRequests.isWeb(image) ? image : thumb, o.optString("title"),
                        o.optInt("width"), o.optInt("height")));
            }
        } catch (JSONException e) {
            throw new IOException(L.t("덕덕고의 응답을 읽지 못했습니다", "Couldn't read DuckDuckGo's response"));
        }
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

    private static String text(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }
}
