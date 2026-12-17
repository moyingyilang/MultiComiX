package com.multicomix.android.ui.components

import androidx.annotation.StringRes
import com.multicomix.android.R

/** 加载指示器样式。 */
enum class LoadingAnim(@StringRes val labelRes: Int) {
    Classic(R.string.appearance_loading_anim_classic),
    Default(R.string.appearance_loading_anim_default),
    ThreeArc(R.string.appearance_loading_anim_three_arc),
    Off(R.string.appearance_loading_anim_off),
}
