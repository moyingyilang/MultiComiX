package com.multicomix.android.ui.components

/**
 * 玻璃质量：真实背景模糊的代价档位。
 * 具体渲染实现读取此枚举；这里只给出与实现无关的档位与文案。
 */
enum class GlassQuality(val label: String, val desc: String) {
    High("高", "真实模糊，半径 12dp —— 最好看，低端机可能掉帧"),
    Medium("中", "真实模糊，半径 8dp —— 默认，观感与性能折中"),
    Off("关", "不做背景采样，退回半透明填充 —— 最省电，适合低端机"),
}
