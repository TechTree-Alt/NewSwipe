package com.alternative_studios.newswipe.online;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.alternative_studios.newswipe.translate.TranslateEngines;
import com.alternative_studios.newswipe.translate.TranslateLanguages;
import com.alternative_studios.newswipe.translate.Translator;

import org.junit.Test;

public class MicrosoftRequestsTest {
    private static final String KEY = "0123456789abcdef0123456789abcdef";

    @Test
    public void mapsLanguageCodes() {
        assertEquals("ko", MicrosoftRequests.code("KO"));
        assertEquals("en", MicrosoftRequests.code("EN-US"));
        assertEquals("en", MicrosoftRequests.code("EN-GB"));
        assertEquals("zh-Hans", MicrosoftRequests.code("ZH-HANS"));
        assertEquals("zh-Hant", MicrosoftRequests.code("ZH-HANT"));
        assertEquals("pt", MicrosoftRequests.code("PT-BR"));
        assertEquals("pt-pt", MicrosoftRequests.code("PT-PT"));
        assertEquals("nb", MicrosoftRequests.code("NB"));
        // 고를 수 있는 모든 언어가 대문자·밑줄 없는 Microsoft 꼴이 된다
        for (String c : TranslateLanguages.codes()) {
            String m = MicrosoftRequests.code(c);
            assertTrue(c + " → " + m, m.matches("[a-z]{2}(-[A-Za-z]{2,4})?"));
        }
    }

    @Test
    public void buildsUrlAndBody() {
        assertEquals("https://api.cognitive.microsofttranslator.com/translate?api-version=3.0&to=en",
                MicrosoftRequests.translateUrl(null, "EN-US"));
        assertEquals("https://api.cognitive.microsofttranslator.com/translate?api-version=3.0&to=zh-Hans&from=ko",
                MicrosoftRequests.translateUrl("KO", "ZH-HANS"));
        assertEquals("[{\"Text\":\"안녕\\n\\\"하세요\\\"\"}]", MicrosoftRequests.translateBody("안녕\n\"하세요\""));
    }

    @Test
    public void regionHeaderOnlyForRegionalResources() {
        assertTrue(MicrosoftRequests.sendsRegion("koreacentral"));
        assertFalse(MicrosoftRequests.sendsRegion(""));
        assertFalse(MicrosoftRequests.sendsRegion("global"));
        assertFalse(MicrosoftRequests.sendsRegion(null));
    }

    @Test
    public void cleansRegions() {
        assertEquals("koreacentral", TranslateEngines.cleanRegion(" Korea Central "));
        assertEquals("", TranslateEngines.cleanRegion(""));
        assertEquals("", TranslateEngines.cleanRegion(null));
        assertNull(TranslateEngines.cleanRegion("korea-central"));
        assertNull(TranslateEngines.cleanRegion("x\r\nEvil: 1"));
    }

    @Test
    public void readsErrorCodes() {
        assertEquals(403001, MicrosoftRequests.errorCode("{\"error\":{\"code\":403001,\"message\":\"quota\"}}"));
        assertEquals(401000, MicrosoftRequests.errorCode("{\"error\": {\"code\": 401000, \"message\": \"x\"}}"));
        assertEquals(0, MicrosoftRequests.errorCode(""));
        assertEquals(0, MicrosoftRequests.errorCode(null));
        assertEquals(0, MicrosoftRequests.errorCode("{\"code\":\"abc\"}"));
    }

    @Test
    public void mapsFailures() {
        assertEquals(Translator.Failure.AUTH, MicrosoftRequests.failure(401, 401000).kind);
        assertEquals(Translator.Failure.QUOTA, MicrosoftRequests.failure(403, 403001).kind);
        assertEquals(Translator.Failure.AUTH, MicrosoftRequests.failure(403, 403000).kind);
        assertEquals(Translator.Failure.RATE, MicrosoftRequests.failure(429, 429001).kind);
        assertEquals(Translator.Failure.OTHER, MicrosoftRequests.failure(400, 400036).kind);
        assertEquals(Translator.Failure.OTHER, MicrosoftRequests.failure(503, 0).kind);
        assertEquals(Translator.Failure.NETWORK, MicrosoftRequests.offline(new java.io.IOException()).kind);
    }

    @Test
    public void translatorNeedsValidKeyAndRegion() {
        assertTrue(GitHubOnline.INSTANCE.translator(TranslateEngines.MICROSOFT, KEY, "koreacentral") instanceof MicrosoftTranslator);
        assertTrue(GitHubOnline.INSTANCE.translator(TranslateEngines.MICROSOFT, " " + KEY + " ", "") != null);
        assertNull(GitHubOnline.INSTANCE.translator(TranslateEngines.MICROSOFT, "", "koreacentral"));
        assertNull(GitHubOnline.INSTANCE.translator(TranslateEngines.MICROSOFT, "short", ""));
        assertNull(GitHubOnline.INSTANCE.translator(TranslateEngines.MICROSOFT, KEY, "bad/region"));
    }
}
