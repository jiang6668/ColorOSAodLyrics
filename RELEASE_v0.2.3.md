# ColorOS AOD Lyrics v0.2.3-safe40

> 设备专用一键包：仅确认适用于 OPPO PME110 / `PME110_16.0.9.402(CN01)` / SystemUI `16.99.12`。

## 更新内容

- 使用 16.0.9.402 原厂 SystemUI 重新适配补丁，不沿用 16.0.7 APK。
- 等待系统报告启动完成后，再额外等待 40 秒挂载补丁并重启 SystemUI。
- 保留最多两行歌词，隐藏息屏音乐卡片中不需要的封面、图标和歌手信息。
- 已在 PME110 实机验证状态栏歌词、QQ 音乐歌词来源和息屏歌词显示。

## 使用前注意

- 不要跨机型、跨系统版本刷入。即使 SystemUI 的 versionName/versionCode 相同，APK 也可能不兼容。
- 系统息屏显示必须开启音乐信息；对应 Secure 设置为 `Setting_AodSceneMusicSwitchEnable=1`。
- 已验证组合为词幕 1.3.3 + QQ 音乐，LSPosed 作用域选择“系统界面”和“QQ 音乐”。
- 词幕在 Android 16 上可能显示“未激活”，实际注入状态应以 LSPosed 日志和歌词输出为准。
- 首次重启后，进桌面约 40 秒会短暂闪屏一次，这是模块切换 SystemUI 补丁的正常现象。
- 系统 OTA 前先禁用模块；OTA 后必须重新适配，不要直接重新启用旧包。

## 回滚

在 Magisk / KernelSU / APatch 中禁用或删除模块并重启。无法进入界面时，可在 Root Shell 或 Recovery 中执行：

```sh
touch /data/adb/modules/coloros_aod_lyrics_systemui/disable
```

## 下载与校验

- 文件：`ColorOSAodLyrics-SystemUI-MagiskModule-PME110-16.0.9.402-v0.2.3-safe40.zip`
- SHA256：`715dbd92541e022f78ca7c22916b3d38cefd68154d7bf1430860b55e4ab2ba67`

完整 ZIP 作为 GitHub Release 附件发布；仓库仅提交模块脚本和说明，不提交设备专用 SystemUI APK。
