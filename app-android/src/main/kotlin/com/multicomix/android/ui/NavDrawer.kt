package com.multicomix.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.multicomix.android.R
import com.multicomix.android.ui.components.GlassSurface
import com.multicomix.uicore.model.UiCapability
import com.multicomix.uicore.model.UiSourceInfo
import com.multicomix.uicore.preset.visibleNavEntries

/**
 * 侧栏导航（做法搬迁自 `moyingyilang.github.io` 的 `SideNav.astro` + `NavTree.astro` + `utils/nav.ts`）。
 *
 * 图源列表来自组成根（[sources]），导航项按中间 UI 层的能力定义剪空；
 * 本组件不认识任何具体图源，也不写死源名。
 */
@Composable
fun GlassSideNav(
    sources: List<UiSourceInfo>,
    currentSourceId: String,
    caps: Set<UiCapability>,
    currentRoute: String,
    loginLabel: String,
    onSelectSource: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entries = visibleNavEntries(caps)
    val content = entries.filter { it.route !in setOf("settings", "about") }

    GlassSurface(modifier = modifier.width(268.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // 图源切换（列表与显示名来自源信息）
            Text(stringResource(R.string.mc_nav_sources), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            sources.forEach { info ->
                val active = info.id == currentSourceId
                NavRow(
                    label = info.displayName,
                    active = active,
                    trailing = if (active) stringResource(R.string.profile_current) else null,
                    onClick = { onSelectSource(info.id) },
                )
            }

            // 登录状态
            Text(
                stringResource(R.string.auth_login),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp),
            )
            NavRow(label = loginLabel, active = false, trailing = null, onClick = onLoginClick)

            // 内容入口
            Text(
                stringResource(R.string.mc_nav_content),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp),
            )
            content.forEach { entry ->
                NavRow(
                    label = uiNavLabel(entry),
                    active = entry.route == currentRoute,
                    trailing = null,
                    onClick = { onNavigate(entry.route) },
                )
            }

            // 设置与关于
            Text(
                stringResource(R.string.mc_nav_other),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp),
            )
            listOf(
                stringResource(R.string.mc_nav_settings) to "settings",
                stringResource(R.string.nav_downloads) to "downloads",
                stringResource(R.string.profile_block_title) to "block",
                stringResource(R.string.webdav_title) to "webdav",
                stringResource(R.string.about_entry) to "about",
            ).forEach { (label, route) ->
                NavRow(
                    label = label,
                    active = route == currentRoute,
                    trailing = null,
                    onClick = { onNavigate(route) },
                )
            }

            Text(
                stringResource(R.string.mc_nav_capability_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** 一行导航项：高亮、可点、右侧可带说明。 */
@Composable
private fun NavRow(
    label: String,
    active: Boolean,
    trailing: String?,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                MaterialTheme.shapes.small,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        )
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}
