package com.alternative_studios.newswipe;

import static org.junit.Assert.*;

import android.os.Looper;
import com.alternative_studios.newswipe.suggest.WordSuggester;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;

@RunWith(RobolectricTestRunner.class)
public class PanelMemoryTest {
    private Object field(NewSwipeIME ime, String name) throws Exception {
        Field f = NewSwipeIME.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(ime);
    }

    private void show(NewSwipeIME ime, String name) throws Exception {
        Method m = NewSwipeIME.class.getDeclaredMethod("showPanel", int.class);
        m.setAccessible(true);
        m.invoke(ime, field(ime, name));
    }

    @Test
    public void lateDictionaryLoadRetiresOnlyTheInactiveLanguage() throws Exception {
        var service = Robolectric.buildService(NewSwipeIME.class).create();
        try {
            NewSwipeIME ime = service.get();
            ime.onCreateInputView();
            Field hidden = NewSwipeIME.class.getDeclaredField("windowHidden");
            hidden.setAccessible(true);
            hidden.setBoolean(ime, false);
            boolean active = (boolean) field(ime, "korean");
            WordSuggester words = (WordSuggester) field(ime, "suggester");
            int gen = words.generation();
            words.warmUp(active, gen);
            words.warmUp(!active, gen);
            Method loaded = NewSwipeIME.class.getDeclaredMethod("trimAfterLoad", boolean.class, int.class);
            loaded.setAccessible(true);
            loaded.invoke(ime, !active, gen);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(4));
            assertTrue(words.isLoaded(!active));
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));
            assertFalse(words.isLoaded(!active));
            assertTrue(words.isLoaded(active));
        } finally {
            service.destroy();
        }
    }

    @Test
    public void trimKeepsVisiblePanelAndDropsHiddenViews() throws Exception {
        var service = Robolectric.buildService(NewSwipeIME.class).create();
        try {
            NewSwipeIME ime = service.get();
            ime.onCreateInputView();
            show(ime, "PANEL_CLIPBOARD");
            Object clipboard = field(ime, "clipPanel");
            assertNotNull(clipboard);
            show(ime, "PANEL_KEYBOARD");
            show(ime, "PANEL_CLIPBOARD");
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
            assertSame(clipboard, field(ime, "clipPanel"));
            show(ime, "PANEL_TEXT_EDIT");
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
            assertNull(field(ime, "clipPanel"));
            assertNotNull(field(ime, "textEditPanel"));
            show(ime, "PANEL_KEYBOARD");
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
            assertNull(field(ime, "textEditPanel"));
            show(ime, "PANEL_CLIPBOARD");
            assertNotSame(clipboard, field(ime, "clipPanel"));
        } finally {
            service.destroy();
        }
    }

    @Test
    public void translationControlsAreRecreatedWithoutRetainingPreviousViewTree() throws Exception {
        var service = Robolectric.buildService(NewSwipeIME.class).create();
        try {
            NewSwipeIME ime = service.get();
            ime.onCreateInputView();
            show(ime, "PANEL_TRANSLATE");
            Object first = field(ime, "translateBar");
            assertNotNull(first);
            show(ime, "PANEL_KEYBOARD");
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3));
            assertNull(field(ime, "translateFixedChips"));
            assertNull(field(ime, "translatePill"));
            show(ime, "PANEL_TRANSLATE");
            assertNotNull(field(ime, "translateBar"));
            assertNotSame(first, field(ime, "translateBar"));
            ime.onCreateInputView();
            assertNull(field(ime, "translateBack"));
            assertNull(field(ime, "translateNote"));
        } finally {
            service.destroy();
        }
    }
}
