package com.codex.colorosaodlyrics;

final class AodSecureOverride {
    interface Store {
        String get(String key);
        boolean put(String key, String value);
        boolean remove(String key);
    }

    private final Store store;
    AodSecureOverride(Store store) { this.store = store; }

    boolean enable() {
        if (!isEnabledByModule()) {
            String original = store.get(AodToggleProtocol.DOZE_KEY);
            if (!store.put(AodToggleProtocol.BACKUP_KEY,
                    original == null ? AodToggleProtocol.ABSENT : original)) return false;
        }
        if (!store.put(AodToggleProtocol.DOZE_KEY, "1")) return false;
        return store.put(AodToggleProtocol.ACTIVE_KEY, "1");
    }

    boolean disable() {
        if (!isEnabledByModule()) return true;
        String original = store.get(AodToggleProtocol.BACKUP_KEY);
        boolean restored = AodToggleProtocol.ABSENT.equals(original)
                ? store.remove(AodToggleProtocol.DOZE_KEY)
                : original != null && store.put(AodToggleProtocol.DOZE_KEY, original);
        if (!restored) return false;
        if (!store.remove(AodToggleProtocol.ACTIVE_KEY)) return false;
        return store.remove(AodToggleProtocol.BACKUP_KEY);
    }

    boolean suspend() {
        if (!isEnabledByModule()) return true;
        String original = store.get(AodToggleProtocol.BACKUP_KEY);
        return AodToggleProtocol.ABSENT.equals(original)
                ? store.remove(AodToggleProtocol.DOZE_KEY)
                : original != null && store.put(AodToggleProtocol.DOZE_KEY, original);
    }

    boolean resume() {
        return !isEnabledByModule() || store.put(AodToggleProtocol.DOZE_KEY, "1");
    }

    boolean isEnabledByModule() {
        return "1".equals(store.get(AodToggleProtocol.ACTIVE_KEY));
    }
}
