# 构建和测试

## 本次产物

已构建调试 APK：

```text
ColorOSAodLyrics-lsposed-debug.apk
```

这是 LSPosed 模块原型，不是普通独立 App。

## 构建命令

在项目根目录执行：

```powershell
$env:JAVA_HOME='C:\Users\Administrator\.jdks\jbr-17.0.14'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
C:\Users\Administrator\.gradle\wrapper\dists\gradle-8.7-bin\bhs2wmbdwecv87pi65oeuq5iu\gradle-8.7\bin\gradle.bat assembleDebug --offline
```

生成路径：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 测试步骤

1. 安装 APK。
2. 打开 LSPosed，启用模块。
3. 作用域选择 `com.android.systemui`。
4. 重启 SystemUI 或手机。
5. 播放音乐并进入息屏显示。
6. 查看 LSPosed 日志或 logcat：

```text
ColorOSAodLyrics
```

## 注意

当前 APK 是原型版本，尚未在其他 ColorOS 机型验证。  
如果启用后 SystemUI 异常，先在 LSPosed 中禁用模块并重启。
# GM1913 Android 12 AOD Lyrics

Build with Gradle 8.7:

```powershell
gradle.bat :app:testDebugUnitTest :app:assembleDebug
powershell -ExecutionPolicy Bypass -File scripts/verify-gm1913-hook.ps1
```

Install `app/build/outputs/apk/debug/app-debug.apk`, enable the module only for
`com.android.systemui` in LSPosed, then restart SystemUI or reboot the phone.

The module reads production lyrics directly from CSLyric's tagged lyric view and
its `handleText(String)` method. `Codex_AOD_LYRIC` remains available only for a
diagnostic broadcast:

```powershell
adb shell am broadcast -a Codex_AOD_LYRIC --es lyric "1234567890123456789012345"
```

Open the module app to control the default-off all-day AOD override. Disabling
the switch restores the exact previous `doze_always_on` value, including an
originally absent key.

Rollback: turn off the all-day AOD switch, disable the module in LSPosed, and
restart SystemUI. No system APK is replaced.
