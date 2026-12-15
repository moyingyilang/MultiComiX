package com.multicomix.uicore.preset

/**
 * 第二层（UI 定义/预设）的四套 UI 风格：三加一。
 *
 * 这里只定义「有哪些 UI、叫什么、默认选哪套」；具体颜色、圆角、材质、组件与动效
 * 由最底层（实现层）的 UI 提供。实现按本枚举注册，不得再自行发明第五套或按源名分支。
 */
enum class UiStyle(
    val id: String,
    val label: String,
    val tagline: String,
) {
    GLASS(
        id = "glass",
        label = "玻璃",
        tagline = "半透明玻璃表面；JMNeXt 风格作为它的第一份实现",
    ),
    MATERIAL(
        id = "material",
        label = "Material Design",
        tagline = "Material You 3 的色层与组件语言",
    ),
    MIUIX(
        id = "miuix",
        label = "Miuix",
        tagline = "HyperOS / MIUI 的大圆角实心卡片与弹性反馈",
    ),
    ENDFIELD(
        id = "endfield",
        label = "Endfield UI",
        tagline = "工业科幻风格：硬朗几何、警示色与仪表式信息层级",
    ),
    ;

    companion object {
        val Default: UiStyle = GLASS

        /** 从设置里持久化的 id 还原；无法识别的值回退默认。 */
        fun fromId(id: String?): UiStyle =
            entries.firstOrNull { it.id == id } ?: Default
    }
}

/** 一套 UI 风格的展示描述；界面生成风格选择器时用。 */
data class UiStylePreset(
    val style: UiStyle,
    val label: String = style.label,
    val tagline: String = style.tagline,
)

val uiStylePresets: List<UiStylePreset> =
    UiStyle.entries.map { UiStylePreset(it) }
