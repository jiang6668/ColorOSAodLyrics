package com.codex.colorosaodlyrics;

final class AodToggleProtocol {
    static final String PERMISSION = "com.codex.colorosaodlyrics.permission.CONTROL_AOD";
    static final String ACTION_COMMAND = "com.codex.colorosaodlyrics.action.AOD_COMMAND";
    static final String ACTION_RESULT = "com.codex.colorosaodlyrics.action.AOD_RESULT";
    static final String EXTRA_COMMAND = "command";
    static final String EXTRA_SUCCESS = "success";
    static final String EXTRA_ENABLED = "enabled";
    static final String EXTRA_MESSAGE = "message";
    static final String QUERY = "query";
    static final String ENABLE = "enable";
    static final String DISABLE = "disable";
    static final String DOZE_KEY = "doze_always_on";
    static final String BACKUP_KEY = "codex_aod_original_doze_always_on";
    static final String ACTIVE_KEY = "codex_aod_override_active";
    static final String LAST_LYRIC_KEY = "codex_aod_last_lyric";
    static final String LAST_LYRIC_AT_KEY = "codex_aod_last_lyric_at";
    static final String ABSENT = "__ABSENT__";
    private AodToggleProtocol() {}
}
