package com.codex.colorosaodlyrics;

import static org.junit.Assert.*;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class AodSecureOverrideTest {
    @Test public void enableBacksUpOriginalOnlyOnce() {
        MemoryStore store = new MemoryStore();
        store.put(AodToggleProtocol.DOZE_KEY, "0");
        AodSecureOverride override = new AodSecureOverride(store);
        assertTrue(override.enable());
        assertEquals("0", store.get(AodToggleProtocol.BACKUP_KEY));
        store.put(AodToggleProtocol.DOZE_KEY, "0");
        assertTrue(override.enable());
        assertEquals("0", store.get(AodToggleProtocol.BACKUP_KEY));
        assertEquals("1", store.get(AodToggleProtocol.DOZE_KEY));
    }

    @Test public void disableRestoresExactOriginalValue() {
        MemoryStore store = new MemoryStore();
        store.put(AodToggleProtocol.DOZE_KEY, "2");
        AodSecureOverride override = new AodSecureOverride(store);
        assertTrue(override.enable());
        assertTrue(override.disable());
        assertEquals("2", store.get(AodToggleProtocol.DOZE_KEY));
        assertNull(store.get(AodToggleProtocol.ACTIVE_KEY));
    }

    @Test public void queryUsesOverrideMarkerNotRawDozeValue() {
        MemoryStore store = new MemoryStore();
        store.put(AodToggleProtocol.DOZE_KEY, "1");
        assertFalse(new AodSecureOverride(store).isEnabledByModule());
    }

    @Test public void absentOriginalKeyIsRemovedOnDisable() {
        MemoryStore store = new MemoryStore();
        AodSecureOverride override = new AodSecureOverride(store);
        assertTrue(override.enable());
        assertTrue(override.disable());
        assertNull(store.get(AodToggleProtocol.DOZE_KEY));
    }

    @Test public void suspendRestoresOriginalButKeepsModuleEnabled() {
        MemoryStore store = new MemoryStore();
        store.put(AodToggleProtocol.DOZE_KEY, "0");
        AodSecureOverride override = new AodSecureOverride(store);
        assertTrue(override.enable());
        assertTrue(override.suspend());
        assertEquals("0", store.get(AodToggleProtocol.DOZE_KEY));
        assertTrue(override.isEnabledByModule());
        assertTrue(override.resume());
        assertEquals("1", store.get(AodToggleProtocol.DOZE_KEY));
    }

    private static final class MemoryStore implements AodSecureOverride.Store {
        final Map<String, String> values = new HashMap<>();
        public String get(String key) { return values.get(key); }
        public boolean put(String key, String value) { values.put(key, value); return true; }
        public boolean remove(String key) { values.remove(key); return true; }
    }
}
