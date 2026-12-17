package com.multicomix.android.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.multicomix.android.R
import com.multicomix.uicore.model.UiCapability
import com.multicomix.uicore.preset.UiNavEntry
import com.multicomix.uicore.preset.missingHintableCapabilities

@StringRes
private fun capabilityRes(cap: UiCapability): Int = when (cap) {
    UiCapability.LOGIN -> R.string.mc_cap_login
    UiCapability.SEARCH -> R.string.mc_cap_search
    UiCapability.FAVORITES -> R.string.mc_cap_favorites
    UiCapability.HISTORY -> R.string.mc_cap_history
    UiCapability.HOME -> R.string.mc_cap_home
    UiCapability.DOWNLOAD -> R.string.mc_cap_download
    UiCapability.FAVORITE_WRITE -> R.string.mc_cap_favorite_write
    UiCapability.FOLLOW -> R.string.mc_cap_follow
    UiCapability.LYRICS -> R.string.mc_cap_lyrics
    UiCapability.COMMENTS -> R.string.mc_cap_comments
}

@Composable
fun capabilityLabel(cap: UiCapability): String = stringResource(capabilityRes(cap))

@Composable
fun capabilityHintText(caps: Set<UiCapability>): String {
    val missing = missingHintableCapabilities(caps)
    if (missing.isEmpty()) return ""
    val labels = mutableListOf<String>()
    for (cap in missing) labels += stringResource(capabilityRes(cap))
    return stringResource(R.string.mc_capability_hint_fmt, labels.joinToString("、"))
}

@Composable
fun uiNavLabel(entry: UiNavEntry): String = stringResource(
    when (entry.labelKey) {
        "mc_cap_home" -> R.string.mc_cap_home
        "mc_cap_search" -> R.string.mc_cap_search
        "mc_cap_favorites" -> R.string.mc_cap_favorites
        "mc_cap_history" -> R.string.mc_cap_history
        "mc_cap_follow" -> R.string.mc_cap_follow
        else -> R.string.mc_cap_search
    },
)
