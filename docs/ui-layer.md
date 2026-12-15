# 第二层：UI 定义/预设

> 这一层只定义「界面要显示什么、用哪套界面语言」，不依赖 Android/Compose；
> 最底层是**实现层**：负责把第二层的定义渲染成具体组件，播放器负责图像/音频/视频/文本。

## 一、三加一 UI 风格

第二层固定四套 UI 风格（`UiStyle`）：

| id | 名称 | 说明 |
| --- | --- | --- |
| `glass` | 玻璃 | 半透明玻璃表面；JMNeXt 现有风格作为其第一份实现 |
| `material` | Material Design | Material You 3 的色层/组件语言 |
| `miuix` | Miuix | HyperOS / MIUI 的大圆角实心卡片与弹性反馈 |
| `endfield` | Endfield UI | 工业科幻风格：硬朗几何、警示色、仪表式信息层级 |

这四套风格只在第二层定义（`ui-core` 的 `UiStyle` / `UiStylePreset`），
最底层实现按它们注册；不再把 JMNeXt 的五个旧风格（WindowGlass/Translucent/FlatBlur/
Miuix/Material）当作第二层的定义。

## 二、第二层包含什么

- 内容到展示的映射：`UiContent`、`UiUnit`、`UiDetail`、`UiMedia`；
- 预设：UI 风格（`UiStyle`）、阅读器的画质/预取窗口（`UiPresets.reader`）；
- 中转：`UiSourceSession` / `ContentSourceBridge`，把 `ContentSource` 结果转成 UI 模型；
- 界面定义：导航项（`UiNavEntry`）、能力剪空、登录字段展示、媒体档位展示。

## 三、边界（从下往上）

- **最底层（实现）**：Compose 主题、组件、列表/详情/播放页与 Image/Audio/Video/Text 播放器；
- **中间层（UI 定义/预设）**：只声明风格、预设、UI 模型与中转，不 import Compose/Android；
- **输入层（数据源标准化接口）**：`ContentSource` 与可选扩展接口，只负责内容与媒体，不含界面语言。

当前 `app-android/ui/theme` 里的 `ThemeStyle` 是 JMNeXt 遗留下来的五套实现参数；
在补最底层实现时收敛为这四套，第二层的 `UiStyle` 是唯一来源。
