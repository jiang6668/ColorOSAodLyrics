# ColorOS AOD Lyrics

把 ColorOS 息屏显示里的音乐卡片改成极简实时歌词显示。

> 文档由 **codex** 根据实机调试结果整理。请先确认机型、ColorOS 版本和 SystemUI 版本，再选择对应资源。

## 效果对比

| 原息屏音乐卡片 | 息屏歌词样式 |
| --- | --- |
| ![原息屏音乐卡片](docs/assets/original-aod-style.jpg) | ![息屏歌词样式](docs/assets/aod-lyrics-style.jpg) |

## 当前推荐：ColorOS 16 系列通用探针

v0.1.0 通用 LSPosed 探针已在以下 ColorOS 16 实机验证：

- OPPO PHY110 / ColorOS 16.0.10
- OPPO PME110 / `PME110_16.0.9.402(CN01)`

在 PME110 上，卸载原 40M SystemUI 息屏模块后，直接安装探针 APK 即恢复同样的息屏歌词效果。因此对于 ColorOS 16 系列，优先尝试探针方案，不需要反编译或覆盖 SystemUI.apk。

安装步骤：

1. 安装发布页中的 `ColorOSAodLyrics-lsposed-debug.apk`。
2. 在 LSPosed 启用模块，作用域选择 `系统界面 / com.android.systemui`。
3. 重启 SystemUI 或重启手机。
4. 在系统息屏显示设置中开启音乐信息/播放控件。
5. 配合已激活并能输出状态栏歌词的词幕（CSLyric）和实测可用的 QQ 音乐旧版。

已验证效果：息屏显示两行歌词，切换到第二首后继续更新，原生时钟、位置移动和防烧屏逻辑保持正常，外部歌词框不会漂移。

### 安全与兼容性

- 探针通过 LSPosed 注入，不替换系统 APK，风险低于 SystemUI 覆盖包。
- ColorOS 16 各机型的 AOD 类名、资源 ID 和布局仍可能存在差异；“通用”表示当前探针入口可复用，不保证所有版本无需测试。
- 词幕必须确实向状态栏输出歌词；探针本身不提供歌词数据。
- 当前歌词来源环境为词幕 1.3.3 + QQ 音乐旧版14.10.5.8，其他音乐 App/版本需要自行验证。
- 系统升级后请重新确认兼容性，不要直接沿用旧的 SystemUI 覆盖包。

## PME110 / ColorOS 16.0.9.402（旧版覆盖方案）

目录和发布页中的 `ColorOSAodLyrics-SystemUI-MagiskModule-PME110-16.0.9.402-v0.2.3-safe40.zip` 仅用于 PME110 `16.0.9.402` 的研究和实机适配。该方案不是 ColorOS 16 的首选，也不是 PHY110 的推荐方案。

它会在开机完成后延迟挂载补丁并重启一次 SystemUI。不同机型、不同 ColorOS 版本或不同 SystemUI 版本不要刷入；出现 SystemUI/桌面异常时应立即在 Magisk、KernelSU 或 APatch 中禁用模块并重启。

## 一加 7 Pro / GM1913 / ColorOS 12

一加 7 Pro 专用资源位于 `feature/gm1913-aod` 分支的 `releases/gm1913` 目录：

- `coloros-aod-lyrics-v1.2.10-gm1913.apk`
- LSPosed 作用域：`com.android.systemui`
- 配合词幕/CSLyric 广播输出歌词。

## v0.1.0 通用原型

v0.1.0 是跨版本研究用的 LSPosed 探针。不同系统的 AOD 类名、资源 ID 和布局结构可能不同，需结合日志和实机截图二次适配。

源码入口：`app/src/main/java/com/codex/colorosaodlyrics/HookEntry.java`

## 项目文件

- `app/`：LSPosed 模块源码。
- `docs/`：实现思路、设备适配和构建记录。
- `modules/`：按机型和 SystemUI 版本拆分的覆盖模块。

## 致谢

感谢实机测试与反馈。项目整理与本次实测说明署名：**codex**。
