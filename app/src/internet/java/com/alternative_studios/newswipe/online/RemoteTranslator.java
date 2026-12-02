package com.alternative_studios.newswipe.online;

import android.content.Context;
import android.os.Parcel;

import com.alternative_studios.newswipe.translate.Translator;

/**
 * 키보드·설정 화면이 쓰는 번역 엔진: 실제 HTTPS 호출({@link DeepL}, {@link MicrosoftTranslator})은 인터넷 프로세스
 * ({@link NetService})에서 하고, 여기서는 요청을 넘기고 결과를 받는다. 그래서 번역을 써도 키보드 프로세스에는 TLS·연결 풀 같은
 * 메모리가 남지 않는다. 만드는 데 드는 일은 없다 (인터넷 프로세스는 처음 부를 때 뜬다).
 */
final class RemoteTranslator implements Translator {
    private final Context app;
    private final String engine, key, region;

    RemoteTranslator(Context context, String engine, String key, String region) {
        this.app = context.getApplicationContext();
        this.engine = engine;
        this.key = key;
        this.region = region;
    }

    @Override
    public Result translate(String text, String sourceLang, String targetLang) throws Failure {
        return run(NetService.TRANSLATE, new NetLink.Call<Result>() {
            @Override
            public void write(Parcel data) {
                writeEngine(data);
                data.writeString(text);
                data.writeString(sourceLang);
                data.writeString(targetLang);
            }

            @Override
            public Result read(Parcel reply) {
                String translated = reply.readString();
                return new Result(translated, reply.readString());
            }
        });
    }

    @Override
    public Usage check() throws Failure {
        return run(NetService.CHECK, new NetLink.Call<Usage>() {
            @Override
            public void write(Parcel data) {
                writeEngine(data);
            }

            @Override
            public Usage read(Parcel reply) {
                boolean has = reply.readInt() != 0;
                long count = reply.readLong(), limit = reply.readLong();
                return has ? new Usage(count, limit) : null;
            }
        });
    }

    private void writeEngine(Parcel data) {
        data.writeString(engine);
        data.writeString(key);
        data.writeString(region);
    }

    private <T> T run(int code, NetLink.Call<T> call) throws Failure {
        try {
            return NetLink.run(app, code, call);
        } catch (NetLink.Failed f) {
            throw new Failure(f.kind == NetService.CANCELLED ? Failure.OTHER : f.kind, f.getMessage(), f.getCause());
        }
    }
}
