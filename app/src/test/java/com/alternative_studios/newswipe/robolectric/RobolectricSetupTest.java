package com.alternative_studios.newswipe.robolectric;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Build;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.io.InputStream;

/** Robolectric이 미리 받아 둔 android-all로 오프라인에서 돌고, 앱 assets를 읽는지 확인한다. */
@RunWith(RobolectricTestRunner.class)
public class RobolectricSetupTest {
    @Test
    public void runsOnSdk36AndReadsAssets() throws Exception {
        assertEquals(36, Build.VERSION.SDK_INT);
        Context context = RuntimeEnvironment.getApplication();
        assertEquals("com.alternative_studios.newswipe", context.getPackageName());
        try (InputStream in = context.getAssets().open("dict_ko.bin")) {
            assertTrue(in.read() >= 0);
        }
    }
}
