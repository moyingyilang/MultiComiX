package com.multicomix.android.ui

/** 列表入口带到详情页的最少信息（共享元素的起始位置）。 */
data class ComicTarget(
    val id: String,
    val coverUrl: String = "",
    val title: String = "",
)
