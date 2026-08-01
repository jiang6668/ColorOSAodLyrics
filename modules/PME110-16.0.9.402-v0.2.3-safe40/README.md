# PME110 16.0.9.402 模块脚本

设备专用 `files/SystemUI.apk` 不进入 Git 历史，请从 v0.2.3 Release 下载完整 ZIP。仅适用于 `PME110_16.0.9.402(CN01)`。模块在 `boot_completed` 后等待 40 秒，挂载补丁并重启一次 SystemUI。回滚：禁用模块或创建 `/data/adb/modules/coloros_aod_lyrics_systemui/disable`。
