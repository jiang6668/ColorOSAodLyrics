# GM1913 All-Day AOD Toggle Design

## Scope

Add an opt-in all-day AOD switch to the standalone GM1913 LSPosed module. The switch is independent from AOD lyrics and defaults to off.

## Architecture

The module app exposes one activity with an all-day AOD switch. The app sends a control broadcast protected by a signature-level permission. The module code injected into `com.android.systemui` receives the command and performs the secure-setting write with SystemUI authority.

Enabling first tries the existing Android 12 setting path only. A GM1913 capability hook is added only if device evidence proves that the setting is ignored. The module must not claim ramless AOD support and must not patch `Aod.apk` or `SystemUI.apk`.

## State And Restore

- Default module state is off.
- Before the first enable, SystemUI stores the current `Settings.Secure.doze_always_on` value in a module-specific Secure key.
- Enable writes `doze_always_on=1` and requests the narrowest available AOD configuration refresh.
- Disable restores the saved value and clears the backup key.
- A failed write or refresh restores the previous value and reports failure to the module activity.
- The user must turn the switch off before disabling or uninstalling the module so the original policy is restored.

## Safety

The feature retains native burn-in movement, low-battery handling, proximity behavior, and pocket detection. It does not spoof `oplus.software.display.aod_ramless_support`.

If the secure setting alone is insufficient, logs must identify the exact GM1913 lifetime gate before a hook is added. Broad feature spoofing or unconditional Doze wake locks are out of scope.

## Verification

- Switch defaults off and reflects the applied secure setting.
- Enable persists across reboot.
- AOD remains visible beyond the stock timeout when enabled.
- Disable restores the exact pre-module value and stock timeout behavior.
- A failed command rolls back both UI and secure state.
- AOD lyrics remain functional regardless of toggle state.
- Clock, lyric, and battery retain native whole-layout burn-in movement.
- No SystemUI or AOD process crash occurs.
