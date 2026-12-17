package com.multicomix.android.ui.screens.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 兼容 JMNeXt 阅读器包下的调用；真实实现位于 `ui.screens` 的通用 ReaderBackdrop。 */
@Composable
fun ReaderBackdrop(modifier: Modifier = Modifier) {
    com.multicomix.android.ui.screens.ReaderBackdrop(modifier)
}
