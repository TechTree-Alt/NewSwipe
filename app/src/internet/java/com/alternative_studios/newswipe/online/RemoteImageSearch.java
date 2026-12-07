package com.alternative_studios.newswipe.online;

import android.content.Context;
import android.os.Parcel;

import com.alternative_studios.newswipe.L;
import com.alternative_studios.newswipe.imagesearch.ImageFiles;
import com.alternative_studios.newswipe.imagesearch.ImageSearch;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 키보드가 쓰는 이미지 검색: 검색과 미리보기·원본 받기(HTTPS)는 인터넷 프로세스({@link NetService}, DuckDuckGo)에서 하고, 여기서는 요청을
 * 넘기고 결과를 받는다. 그래서 이미지 검색을 써도 키보드 프로세스에는 TLS·연결 풀 같은 메모리가 남지 않는다. 받은 내용은 Binder로
 * 넘기지 않고 앱 캐시 폴더의 파일로 받는다 (미리보기는 읽고 바로 지운다).
 */
final class RemoteImageSearch implements ImageSearch {
    private final Context app;

    RemoteImageSearch(Context context) {
        app = context.getApplicationContext();
    }

    @Override
    public List<Result> search(String query) throws IOException {
        boolean korean = L.ko();
        return NetLink.run(app, NetService.IMAGE_SEARCH, new NetLink.Call<List<Result>>() {
            @Override
            public void write(Parcel data) {
                data.writeString(query);
                data.writeInt(korean ? 1 : 0);
            }

            @Override
            public List<Result> read(Parcel reply) {
                int n = reply.readInt();
                List<Result> out = new ArrayList<>(Math.max(0, n));
                for (int i = 0; i < n; i++) {
                    String thumb = reply.readString(), image = reply.readString(), title = reply.readString();
                    int w = reply.readInt(), h = reply.readInt();
                    out.add(new Result(thumb, image, title, w, h));
                }
                return out;
            }
        });
    }

    @Override
    public byte[] fetch(String url, int maxBytes) throws IOException {
        File tmp = ImageFiles.tempFile(app);
        try {
            download(url, tmp, maxBytes, null);
            long length = tmp.length();
            if (length > maxBytes) throw new IOException("too large");
            byte[] b = new byte[(int) length];
            try (InputStream in = new FileInputStream(tmp)) {
                int n = 0;
                for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r;
                if (n != b.length) throw new IOException("short read");
            }
            return b;
        } finally {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
    }

    @Override
    public void download(String url, File dest, long maxBytes, Progress progress) throws IOException {
        try {
            NetLink.run(app, NetService.IMAGE_FETCH, new NetLink.Call<Void>() {
                @Override
                public void write(Parcel data) {
                    data.writeString(url);
                    data.writeLong(maxBytes);
                    data.writeString(dest.getAbsolutePath());
                    data.writeStrongBinder(progress != null ? new NetLink.ProgressBinder(progress) : null);
                }

                @Override
                public Void read(Parcel reply) {
                    return null;
                }
            });
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            throw e;
        }
    }
}
