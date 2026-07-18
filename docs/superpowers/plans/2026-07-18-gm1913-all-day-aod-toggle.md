# GM1913 All-Day AOD Toggle Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a default-off module UI switch that safely enables the stock `doze_always_on` setting through injected SystemUI code and restores the exact original value when disabled.

**Architecture:** A launcher activity sends signature-permission-protected query/enable/disable broadcasts. A receiver registered from the SystemUI hook owns all Secure setting reads and writes, stores the original value before overriding it, and sends explicit result broadcasts back to the module UI. The first device pass uses only the native setting; capability hooks require separate evidence and a follow-up plan.

**Tech Stack:** Java 8, Android SDK 34, LSPosed/Xposed API 93, Android `Settings.Secure`, JUnit 4, ADB.

---

## File Structure

- Create `app/src/main/java/com/codex/colorosaodlyrics/AodToggleProtocol.java`: action, permission, command, result, and Secure key constants.
- Create `app/src/main/java/com/codex/colorosaodlyrics/AodSecureOverride.java`: transactional original-value backup, enable, disable, and query logic.
- Create `app/src/main/java/com/codex/colorosaodlyrics/MainActivity.java`: one-switch module UI and result handling.
- Modify `app/src/main/java/com/codex/colorosaodlyrics/HookEntry.java`: register the protected SystemUI command receiver.
- Modify `app/src/main/AndroidManifest.xml`: signature permission and launcher activity.
- Modify `app/src/main/res/values/strings.xml`: concise switch and status text.
- Create `app/src/test/java/com/codex/colorosaodlyrics/AodSecureOverrideTest.java`: transaction semantics with an in-memory store.
- Modify `docs/BUILD_AND_TEST.md`: toggle, rollback, and evidence procedure.

### Task 1: Define And Test Transactional Override Semantics

**Files:**
- Create: `app/src/main/java/com/codex/colorosaodlyrics/AodToggleProtocol.java`
- Create: `app/src/main/java/com/codex/colorosaodlyrics/AodSecureOverride.java`
- Create: `app/src/test/java/com/codex/colorosaodlyrics/AodSecureOverrideTest.java`

- [ ] **Step 1: Write failing transaction tests**

```java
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

    private static final class MemoryStore implements AodSecureOverride.Store {
        final Map<String, String> values = new HashMap<>();
        public String get(String key) { return values.get(key); }
        public boolean put(String key, String value) { values.put(key, value); return true; }
        public boolean remove(String key) { values.remove(key); return true; }
    }
}
```

- [ ] **Step 2: Run and verify RED**

Run: `gradle.bat :app:testDebugUnitTest --tests com.codex.colorosaodlyrics.AodSecureOverrideTest`

Expected: compilation fails because protocol and override classes do not exist.

- [ ] **Step 3: Implement constants and transaction logic**

```java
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
    static final String ABSENT = "__ABSENT__";
    private AodToggleProtocol() {}
}
```

```java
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
                : store.put(AodToggleProtocol.DOZE_KEY, original);
        if (!restored) return false;
        if (!store.remove(AodToggleProtocol.ACTIVE_KEY)) return false;
        return store.remove(AodToggleProtocol.BACKUP_KEY);
    }

    boolean isEnabledByModule() {
        return "1".equals(store.get(AodToggleProtocol.ACTIVE_KEY));
    }
}
```

- [ ] **Step 4: Run tests and verify GREEN**

Run: `gradle.bat :app:testDebugUnitTest`

Expected: all existing lyric tests and three override tests pass.

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/com/codex/colorosaodlyrics/AodToggleProtocol.java app/src/main/java/com/codex/colorosaodlyrics/AodSecureOverride.java app/src/test/java/com/codex/colorosaodlyrics/AodSecureOverrideTest.java
git commit -m "feat: model reversible all-day AOD override"
```

### Task 2: Add The Module Switch Activity

**Files:**
- Create: `app/src/main/java/com/codex/colorosaodlyrics/MainActivity.java`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/res/values/strings.xml`

- [ ] **Step 1: Declare the protected protocol and launcher activity**

Add under `<manifest>`:

```xml
<permission
    android:name="com.codex.colorosaodlyrics.permission.CONTROL_AOD"
    android:protectionLevel="signature" />
<uses-permission android:name="com.codex.colorosaodlyrics.permission.CONTROL_AOD" />
```

Add under `<application>`:

```xml
<activity android:name=".MainActivity" android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity>
```

- [ ] **Step 2: Add UI strings**

```xml
<string name="all_day_aod">All-day AOD</string>
<string name="all_day_aod_summary">Keep the native AOD active beyond the stock timeout</string>
<string name="waiting_for_systemui">Waiting for SystemUI</string>
<string name="apply_failed">Could not apply the AOD setting</string>
```

- [ ] **Step 3: Implement the one-switch activity**

Create `MainActivity.java`:

```java
package com.codex.colorosaodlyrics;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private Switch toggle;
    private TextView status;
    private boolean applying;

    private final BroadcastReceiver resultReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            boolean success = intent.getBooleanExtra(AodToggleProtocol.EXTRA_SUCCESS, false);
            boolean enabled = intent.getBooleanExtra(AodToggleProtocol.EXTRA_ENABLED, false);
            String message = intent.getStringExtra(AodToggleProtocol.EXTRA_MESSAGE);
            applying = true;
            toggle.setChecked(enabled);
            toggle.setEnabled(true);
            applying = false;
            status.setText(success ? "" : (message == null
                    ? getString(R.string.apply_failed) : message));
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        toggle = new Switch(this);
        toggle.setText(R.string.all_day_aod);
        TextView summary = new TextView(this);
        summary.setText(R.string.all_day_aod_summary);
        status = new TextView(this);
        root.addView(toggle);
        root.addView(summary);
        root.addView(status);
        setContentView(root);
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (applying) return;
            toggle.setEnabled(false);
            sendCommand(checked ? AodToggleProtocol.ENABLE : AodToggleProtocol.DISABLE);
        });
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(AodToggleProtocol.ACTION_RESULT);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(resultReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(resultReceiver, filter);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        toggle.setEnabled(false);
        sendCommand(AodToggleProtocol.QUERY);
    }

    @Override protected void onStop() {
        unregisterReceiver(resultReceiver);
        super.onStop();
    }

private void sendCommand(String command) {
    Intent intent = new Intent(AodToggleProtocol.ACTION_COMMAND);
    intent.setPackage("com.android.systemui");
    intent.putExtra(AodToggleProtocol.EXTRA_COMMAND, command);
    sendBroadcast(intent);
    status.setText(R.string.waiting_for_systemui);
}
}
```

- [ ] **Step 4: Compile and launch locally**

Run: `gradle.bat :app:assembleDebug`

Expected: APK builds and contains launcher activity `.MainActivity`.

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/AndroidManifest.xml app/src/main/res/values/strings.xml app/src/main/java/com/codex/colorosaodlyrics/MainActivity.java
git commit -m "feat: add all-day AOD module switch"
```

### Task 3: Handle Toggle Commands In SystemUI

**Files:**
- Modify: `app/src/main/java/com/codex/colorosaodlyrics/HookEntry.java`

- [ ] **Step 1: Add a SystemUI-backed Secure store**

```java
private static AodSecureOverride createOverride(Context context) {
    ContentResolver resolver = context.getContentResolver();
    return new AodSecureOverride(new AodSecureOverride.Store() {
        public String get(String key) {
            return Settings.Secure.getString(resolver, key);
        }
        public boolean put(String key, String value) {
            return Settings.Secure.putString(resolver, key, value);
        }
        public boolean remove(String key) {
            return Settings.Secure.putString(resolver, key, null);
        }
    });
}
```

- [ ] **Step 2: Register the protected command receiver once**

Register with:

```java
context.getApplicationContext().registerReceiver(
        receiver,
        new IntentFilter(AodToggleProtocol.ACTION_COMMAND),
        AodToggleProtocol.PERMISSION,
        new Handler(Looper.getMainLooper()));
```

For `query`, return current module override state. For `enable` or `disable`, call the corresponding transaction and return its actual result.

- [ ] **Step 3: Send explicit results to the module app**

```java
private static void sendToggleResult(Context context, boolean success,
        boolean enabled, String message) {
    Intent result = new Intent(AodToggleProtocol.ACTION_RESULT);
    result.setPackage("com.codex.colorosaodlyrics");
    result.putExtra(AodToggleProtocol.EXTRA_SUCCESS, success);
    result.putExtra(AodToggleProtocol.EXTRA_ENABLED, enabled);
    result.putExtra(AodToggleProtocol.EXTRA_MESSAGE, message);
    context.sendBroadcast(result);
}
```

- [ ] **Step 4: Preserve lyric hook independence**

Call command receiver registration from the same successful SystemUI initialization path as the AOD lyric hook, but wrap each initializer in its own `try/catch`. A toggle receiver failure must not prevent `AodMediaLayout` hooks from installing.

- [ ] **Step 5: Run tests and build**

Run: `gradle.bat :app:testDebugUnitTest :app:assembleDebug`

Expected: tests pass and APK builds.

- [ ] **Step 6: Commit**

```powershell
git add app/src/main/java/com/codex/colorosaodlyrics/HookEntry.java
git commit -m "feat: apply all-day AOD setting from SystemUI"
```

### Task 4: Verify Native Setting Behavior Before Any Capability Hook

**Files:**
- Modify: `docs/BUILD_AND_TEST.md`
- Modify after evidence: `docs/DEVICE_PATCH_NOTES.md`

- [ ] **Step 1: Install and enable the module scopes**

Install the debug APK, enable only `com.android.systemui` in LSPosed, and restart SystemUI.

- [ ] **Step 2: Record baseline values**

```powershell
adb shell settings get secure doze_always_on
adb shell settings get secure codex_aod_override_active
adb shell settings get secure codex_aod_original_doze_always_on
```

- [ ] **Step 3: Toggle on and verify transaction state**

Expected after enabling:

```text
doze_always_on=1
codex_aod_override_active=1
codex_aod_original_doze_always_on=<the exact baseline value>
```

- [ ] **Step 4: Verify actual lifetime**

Turn the screen off with media stopped and observe beyond the stock AOD timeout. Record AOD visibility transitions from logcat and local screenshots. Do not load screenshots into the conversation.

If AOD remains visible, no capability hook is permitted. If it turns off, capture the exact class/method log path that makes the decision and stop this plan at the evidence checkpoint; use systematic debugging and a new narrow follow-up plan for that verified gate.

- [ ] **Step 5: Toggle off and verify exact restore**

Expected: `doze_always_on` equals the baseline, `codex_aod_override_active=0`, and the backup key is absent.

- [ ] **Step 6: Verify lyrics remain independent**

With the toggle both off and on, play music and confirm AOD lyrics still show, pause hides them, and SystemUI has no fatal exception.

- [ ] **Step 7: Document and commit evidence**

Add the baseline, enabled, restored values, timeout observation, build hash, and relevant log lines to `docs/DEVICE_PATCH_NOTES.md` and the user procedure to `docs/BUILD_AND_TEST.md`.

```powershell
git add docs/BUILD_AND_TEST.md docs/DEVICE_PATCH_NOTES.md
git commit -m "docs: verify GM1913 all-day AOD toggle"
```
