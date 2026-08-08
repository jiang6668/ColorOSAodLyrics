# ColorOS AOD Lyrics

把 ColorOS 息屏显示里的音乐卡片改成极简实时歌词显示。

## 效果对比

| 原息屏音乐卡片 | 息屏歌词样式 |
| --- | --- |
| ![原息屏音乐卡片](docs/assets/original-aod-style.jpg) | ![息屏歌词样式](docs/assets/aod-lyrics-style.jpg) |

## ColorOS 16.0.9.042 实测通过

当前推荐包：`ColorOSAodLyrics-SystemUI-MagiskModule-PME110-16.0.9.402-v0.2.3-safe40.zip`

仅确认适用于 OPPO PME110、`PME110_16.0.9.402(CN01)`、SystemUI `16.99.12`（versionCode `169912`）。不同机型或系统版本不要刷入；同一个 SystemUI 版本号也不代表 APK 可以跨系统版本通用。

简要注意事项：

- 模块等待 `boot_completed`，再保留 40 秒操作窗口，然后挂载补丁并重启一次 SystemUI；届时短暂闪屏属于正常现象。
- 先在系统息屏显示设置中开启音乐信息。若系统未提供开关，可确认 Secure 设置 `Setting_AodSceneMusicSwitchEnable=1`。
- 已验证歌词来源为词幕 1.3.3 + QQ 音乐；LSPosed 作用域选择“系统界面”和“QQ 音乐”。
- 词幕在 Android 16 上可能仍显示“未激活”，以 LSPosed 日志和实际歌词输出为准。
- 系统升级后先禁用模块，必须重新提取并适配新版本 SystemUI，不能继续使用本包。
- 异常时在 Magisk / KernelSU / APatch 禁用模块；也可创建 `/data/adb/modules/coloros_aod_lyrics_systemui/disable` 后重启。

完整 ZIP 和 SHA256 校验见 [v0.2.3 Release](https://github.com/jiang6668/ColorOSAodLyrics/releases/tag/v0.2.3)。模块脚本源码位于 [`modules/PME110-16.0.9.402-v0.2.3-safe40`](modules/PME110-16.0.9.402-v0.2.3-safe40)。



# ⚠️ 该版本适用于ColorOS 16.0.7.202版本，其他版本勿刷

这个版本包含一个 Magisk / KernelSU / APatch 一键刷入包：

`ColorOSAodLyrics-SystemUI-MagiskModule-device-v0.2.2-safe.zip`

它会先让官方 SystemUI 正常启动，等系统进桌面并完成启动后，再延迟挂载实机调试成功的 `SystemUI.apk` 补丁，用来让当前设备重启后仍然保持息屏歌词效果。

v0.2.0 的 ZIP 由 Windows 打包，目录分隔符在手机上被识别成反斜杠文件名，导致 Magisk 无法按目录覆盖。v0.2.1 虽修复目录结构，但开机早期处理 SystemUI 仍然偏激进。v0.2.2-safe 改成延迟挂载，是当前推荐版本。

已验证设备信息：

| 项目 | 值 |
| --- | --- |
| 品牌 | OPPO |
| 机型 | PME110 |
| 设备代号 | OP61C1L1 |
| 系统显示版本 | PME110_16.0.7.202(CN01) |
| Android 版本 | 16 / SDK 36 |
| OPlus ROM | V16.1.0 |
| 安全补丁 | 2026-04-01 |
| SystemUI 包名 | com.android.systemui |
| SystemUI versionName | 16.99.12 |
| SystemUI versionCode | 169912 |
| SystemUI APK SHA256 | 50049b655f1c35c534d5d1814358c714a50145b7bb3f36216bd96bc89fcc36e1 |
| 一键包 SHA256 | 458b9a6918470265b6582a7239eceb839debadd7e067ca7e46fbebbed15c3ab7 |

如果你的机型、系统版本、SystemUI 版本任意一项不同，请不要刷一键包。请看 v0.1.0 的 LSPosed 原型和源码，自行适配、编译、测试。

## 一加 7 Pro coloros12版本适用

一加 7 Pro (GM1913) 专属机型 (ColorOS 12 / feature/gm1913-aod 分支)
适用于一加 7 Pro（OnePlus 7 Pro）刷入 ColorOS 12 系统的机型。apk链接

https://github.com/jiang6668/ColorOSAodLyrics/tree/feature/gm1913-aod/releases/gm1913

📱 机型档案与技术规范
品牌机型：一加 7 Pro (OnePlus 7 Pro)
设备代号：GM1913
系统固件：ColorOS 12 / ColorOS 12.1 (Android 12)
存放分支：feature/gm1913-aod
** Hook 核心类**：com.oplusos.systemui.aod.aodclock.off.media.AodMediaLayout
🔹 v1.2.10-gm1913 (一加 7 Pro ColorOS 12 专属版)
实现特性：
复用系统原生 AodMediaLayout 媒体组件与色彩基线；
监听词幕（CSLyric）Lyric_Data 广播实现动态歌词刷新；
智能换行格式化（单行 1-12 字，双行 13-24 字，超长 24 字自动显示单字符省略号 ...）；
遵循原生 AOD 根布局漂移规则实现防烧屏（不独立漂移，避免错位）。
下载资源：
📦 coloros-aod-lyrics-v1.2.10-gm1913.apk (119.14 KB)
分支目录在线浏览：feature/gm1913-aod/releases/gm1913
使用指南：
安装 APK；
在 LSPosed 管理器中启用模块，作用域选中 系统界面 (com.android.systemui)；
重启 SystemUI 或重启手机；
配合 词幕 1.3.3 / CSLyric 发送歌词广播即可在息屏时显示歌词。


## 歌词测试环境与复原

当前实机验证的歌词来源环境是 QQ 音乐 14.11.0.8 旧版 + 词幕 1.3.3。更高版本 QQ 音乐和其他音乐 App 暂未测试，可能需要其他玩家继续验证或适配。

如果刷入后 SystemUI 异常、黑屏或无法正常解锁，请从 Recovery、模块管理器安全模式，或 `/data/adb/modules` 删除模块。



## v0.1.0 通用原型

v0.1.0 是 LSPosed 模块原型，适合其他 ColorOS 玩家研究和自行适配：

1. 安装 `ColorOSAodLyrics-lsposed-debug.apk`。
2. 在 LSPosed 启用模块。
3. 作用域选择 `系统界面` / `com.android.systemui`。
4. 重启 SystemUI 或重启手机。

注意：v0.1.0 不是保证可用的成品，只是通用方向的原型。不同 ColorOS 版本的 AOD 类名、资源 ID、布局结构可能不同，需要二次适配。

## 项目文件

- `app/src/main/java/com/codex/colorosaodlyrics/HookEntry.java`：LSPosed 原型入口。
- `docs/IMPLEMENTATION.md`：实现思路。
- `docs/DEVICE_PATCH_NOTES.md`：v0.2.0 实机补丁记录。
- `docs/BUILD_AND_TEST.md`：构建和测试说明。

## 致谢

这个原型由 Codex 和实机调试，由Gemini整理。欢迎其他 ColorOS 玩家继续改进、适配更多机型。
