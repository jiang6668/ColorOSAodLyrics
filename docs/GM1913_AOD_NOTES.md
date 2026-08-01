# OnePlus 7 Pro (GM1913) 适配注意事项

## 实机验证 APK

- 下载：[`coloros-aod-lyrics-v1.2.10-gm1913.apk`](../releases/gm1913/coloros-aod-lyrics-v1.2.10-gm1913.apk)
- SHA-256：`CC62E92116A0816CAFF8F646BD9C4E5A8D7DA3578872532BF4296B63631FB23B`

此 APK 是 GM1913 实机调试版本。安装后仍需在 LSPosed 中启用模块，并将作用域限制为 `com.android.systemui`。

## 已验证环境

- 设备：OnePlus 7 Pro（GM1913）
- 作用域：LSPosed 仅勾选 `com.android.systemui`
- 歌词来源：QQ 音乐 + 词幕（CSLyric）
- 当前模块版本：`1.2.10`

不同 ColorOS/OxygenOS 版本的 AOD 类名、布局和生命周期可能不同，不要直接假定此实现可跨版本通用。

## 实现要点

- ColorOS 的 `AodMediaView` 会在 Doze 周期中被隐藏或跳过合成。稳定方案是在常驻的 `AodClockLayout.dispatchDraw()` 末尾直接绘制歌词，并主动 `invalidate()`。
- 每次收到 `ACTION_SCREEN_OFF` 都要恢复最近 5 分钟内的歌词并重新显示、重绘时钟根层，否则首次唤醒后再次息屏可能不显示。
- 不要同时在媒体层和时钟根层绘制，否则会出现重复歌词；时钟根层钩子可用时应停用媒体层的自定义绘制。
- AOD 根布局只做纵向六档移动，横向位移固定为 `0`。累计横向平移会把时钟和歌词推到屏幕右侧并造成文字裁切。
- 双行歌词的基线必须按 Canvas 实际裁剪区域限制，不能只按文本中心计算，否则第二行可能被裁掉。
- 时钟与歌词作为一个整体移动，六档中心为屏幕高度的 `20% / 32% / 44% / 56% / 68% / 80%`；歌词位于时钟下方约 `3%` 屏幕高度。
- 最近歌词及时间戳需要持久化，以便 SystemUI 重建后恢复；连续 5 分钟无有效歌词时恢复原 AOD 设置并停止显示。
- AOD 本身会限制屏幕亮度。当前仅通过白色粗体歌词和时钟层最低 `0.82` Alpha 提升可读性，不应尝试强行修改面板亮度。

## 构建与验证

1. 运行单元测试并构建：`gradle test assembleDebug`。
2. 覆盖安装 APK，确认 LSPosed 作用域仍为 SystemUI，再重启 `com.android.systemui`。
3. 至少验证两轮：息屏显示 -> 唤醒 -> 再次息屏。
4. 使用真实双行文本确认上下两行完整、横向居中且没有重复绘制。
5. 观察 6 个位置轮换，并确认歌词停止 5 分钟后 AOD 按原设置关闭。

## 回退

若出现 SystemUI 循环崩溃、黑屏或无法解锁，请先在 LSPosed 中禁用模块；必要时从安全模式或 Recovery 删除/禁用对应模块，再重启设备。
