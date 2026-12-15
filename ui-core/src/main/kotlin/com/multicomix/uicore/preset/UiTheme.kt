package com.multicomix.uicore.preset

/**
 * 中间层交给最底层实现的一份**主题参数**。
 *
 * 中间层只决定「用哪份主题参数 / 展示什么内容」，不规定具体画法；
 * 最底层实现接收 [params] 与显示参数，自行决定「如何显示」。
 * 因此内置的玻璃 / Material Design / Miuix / Endfield UI 只是四份预设，
 * 不是封闭枚举：主题开发者可以新增 id / 参数，实现层自行解释。
 */
data class UiTheme(
    val id: String,
    val label: String,
    val tagline: String = "",
    /** 主题实现自定义的参数（颜色、圆角、材质、动效档位等），由最底层解释。 */
    val params: Map<String, String> = emptyMap(),
) {
    companion object {
        val Glass = UiTheme(
            id = "glass",
            label = "玻璃",
            tagline = "半透明玻璃表面；JMNeXt 风格作为它的第一份实现",
        )

        val Material = UiTheme(
            id = "material",
            label = "Material Design",
            tagline = "Material You 3 的色层与组件语言",
        )

        val Miuix = UiTheme(
            id = "miuix",
            label = "Miuix",
            tagline = "HyperOS / MIUI 的大圆角实心卡片与弹性反馈",
        )

        val Endfield = UiTheme(
            id = "endfield",
            label = "Endfield UI",
            tagline = "工业科幻风格：硬朗几何、警示色与仪表式信息层级",
        )

        /** 项目内置的三加一预设；主题开发者可以继续追加自己的 [UiTheme]。 */
        val builtIns: List<UiTheme> = listOf(Glass, Material, Miuix, Endfield)

        val Default: UiTheme = Glass

        /** 从设置里持久化的 id 还原；认不出来回退默认。 */
        fun fromId(id: String?): UiTheme =
            builtIns.firstOrNull { it.id == id } ?: Default
    }
}
