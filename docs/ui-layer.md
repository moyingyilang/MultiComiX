# 中间层：UI 定义 / 预设

> 上方输入层给「数据」，中间层定义「该显示什么」，最底层接收参数决定「如何显示」。
> 中间层不写死外观；最底层实现接收主题与显示参数，主题开发和显示实现都有最大自由。

## 一、三加一主题预设

中间层提供四份内置的**主题参数**（`UiTheme`），交给最底层实现解释：

| id | 名称 | 说明 |
| --- | --- | --- |
| `glass` | 玻璃 | 半透明玻璃表面；JMNeXt 现有风格作为其第一份实现 |
| `material` | Material Design | Material You 3 的色层/组件语言 |
| `miuix` | Miuix | HyperOS / MIUI 的大圆角实心卡片与弹性反馈 |
| `endfield` | Endfield UI | 工业科幻风格：硬朗几何、警示色、仪表式信息层级 |

四份预设只是 `UiTheme` 数据（`id / label / params`），**不是封闭枚举**：
主题开发者可以新增 id 与 `params`，由最底层实现自行解释。
JMNeXt 的五个旧风格（WindowGlass/Translucent/FlatBlur/Miuix/Material）是最底层的实现参数，
不在中间层当定义。

## 二、中间层包含什么

- 定义「显示什么」：`UiContent`、`UiUnit`、`UiDetail`、`UiMedia` 等展示模型；
- 预设：主题参数（`UiPresets.theme` / `UiTheme`）、阅读器的画质/预取窗口（`UiPresets.reader`）；
- 中转：`UiSourceSession` / `ContentSourceBridge`，把 `ContentSource` 结果转成 UI 模型；
- 界面定义：导航项（`UiNavEntry`）、能力剪空、登录字段展示、媒体档位展示。

## 三、边界（从下往上）

- **最底层（显示实现）**：接收主题参数与显示参数，实现「如何显示」。
  Compose 主题/组件、列表/详情/播放页与 Image/Audio/Video/Text 播放器都在这里；
- **中间层（UI 定义/预设）**：定义「该显示什么」——UI 模型、中转、预设、导航与能力显隐；
  不 import Compose/Android，不写死具体主题外观；
- **输入层（数据源标准化接口）**：`ContentSource` 与可选扩展接口，只负责内容与媒体，不含界面语言。

`app-android/ui/theme` 的 `JmTheme(theme = UiTheme)` 已按第二层参数分派：
`glass → WindowGlass`、`material → Material`、`miuix → Miuix`、`endfield → Endfield`。
JMNeXt 遗留的 Translucent / FlatBlur 仅作为底层内部的实现参数保留，不在第二层的预设里；
主题开发者仍可通过 `UiTheme.params` 指定/扩展实现。
