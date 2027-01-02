package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.tools.AdvancedToolCatalog
import com.example.data.ui.UiPreferencesRepository
import com.example.model.PdfDocToolId
import com.example.ui.components.telegram.SolarCategoryIconMapper
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramSectionHeader
import com.example.ui.components.telegram.TelegramStatTile
import com.example.ui.components.telegram.TelegramSwitchRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import java.util.Locale

private data class ManagedToolRow(
    val key: String,
    val title: String,
    val subtitle: String,
    val groupLabel: String,
    val icon: ImageVector,
    val keywords: String
)

@Composable
fun ToolsManagementScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val gov by UiPreferencesRepository.state.collectAsStateWithLifecycle()

    val allManaged = remember {
        val adv = AdvancedToolCatalog.allTools.map { t ->
            ManagedToolRow(
                key = t.key,
                title = t.title,
                subtitle = t.shortDescription,
                groupLabel = t.category.title,
                icon = SolarCategoryIconMapper.forAdvancedToolCategory(t.category),
                keywords = t.keywords
            )
        }
        val pdf = PdfDocToolId.entries.map { p ->
            ManagedToolRow(
                key = p.key,
                title = p.title,
                subtitle = p.subtitle,
                groupLabel = "PDF & Documents",
                icon = SolarCategoryIconMapper.forPdfCategory(p.group),
                keywords = p.keywords
            )
        }
        adv + pdf
    }

    val allKeys = remember(allManaged) { allManaged.map { it.key } }
    val groupNames = remember(allManaged) { listOf("All") + allManaged.map { it.groupLabel }.distinct() }

    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("All") }
    var disabledOnly by remember { mutableStateOf(false) }

    val disabledCount = remember(gov.disabledToolKeys, allKeys) {
        allKeys.count { it in gov.disabledToolKeys }
    }
    val enabledCount = allKeys.size - disabledCount

    val filtered = remember(allManaged, query, selectedGroup, disabledOnly, gov.disabledToolKeys) {
        val q = query.trim().lowercase(Locale.ROOT)
        allManaged.filter { tool ->
            val matchGroup = selectedGroup == "All" || tool.groupLabel == selectedGroup
            val matchDisabled = !disabledOnly || tool.key in gov.disabledToolKeys
            val matchQuery = q.isEmpty() ||
                tool.title.lowercase(Locale.ROOT).contains(q) ||
                tool.subtitle.lowercase(Locale.ROOT).contains(q) ||
                tool.keywords.lowercase(Locale.ROOT).contains(q) ||
                tool.groupLabel.lowercase(Locale.ROOT).contains(q)
            matchGroup && matchDisabled && matchQuery
        }
    }

    val grouped = remember(filtered) { filtered.groupBy { it.groupLabel } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            SettingsSubHeader(
                title = "Tools Management",
                subtitle = "Disable tools non-destructively without losing any data",
                onBack = onBack,
                backTestTag = "tools_mgmt_back_button"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelegramStatTile(
                    value = "$enabledCount",
                    label = "Enabled",
                    icon = SolarBoldIcons.CheckCircle,
                    modifier = Modifier.weight(1f)
                )
                TelegramStatTile(
                    value = "$disabledCount",
                    label = "Disabled",
                    icon = SolarBoldIcons.EyeOff,
                    accentColor = if (disabledCount > 0) theme.warningColor else theme.textSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search tools by name or description…") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Search, null, theme.textSecondary, 18.dp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_mgmt_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = disabledOnly,
                    onClick = { disabledOnly = !disabledOnly },
                    label = { Text("Disabled Only") },
                    modifier = Modifier.testTag("tools_mgmt_disabled_filter")
                )
                groupNames.forEach { group ->
                    FilterChip(
                        selected = selectedGroup == group,
                        onClick = { selectedGroup = group },
                        label = { Text(group) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = { UiPreferencesRepository.setAllToolsEnabled(allKeys, true, context) },
                    modifier = Modifier.testTag("tools_mgmt_enable_all")
                ) {
                    Text("Enable All", color = theme.accent, fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = { UiPreferencesRepository.setAllToolsEnabled(allKeys, false, context) },
                    modifier = Modifier.testTag("tools_mgmt_disable_all")
                ) {
                    Text("Disable All", color = theme.textSecondary)
                }
                TextButton(
                    onClick = { UiPreferencesRepository.restoreDefaultToolVisibility(context) },
                    modifier = Modifier.testTag("tools_mgmt_restore_defaults")
                ) {
                    Text("Restore Defaults", color = theme.textPrimary)
                }
            }
        }

        if (grouped.isEmpty()) {
            item {
                TelegramGroupedContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SolarIcon(SolarBoldIcons.InfoCircle, null, theme.textSecondary, 24.dp)
                        Text(
                            text = if (disabledOnly) "No disabled tools" else "No matching tools found",
                            color = theme.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "All saved data, files, and tool configurations remain intact.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(12f)
                        )
                    }
                }
            }
        } else {
            grouped.forEach { (groupTitle, items) ->
                item(key = "header_$groupTitle") {
                    TelegramSectionHeader(groupTitle.uppercase(Locale.ROOT))
                }
                item(key = "card_$groupTitle") {
                    TelegramGroupedContainer {
                        items.forEachIndexed { idx, tool ->
                            val enabled = tool.key !in gov.disabledToolKeys
                            TelegramSwitchRow(
                                title = tool.title,
                                subtitle = tool.subtitle,
                                icon = tool.icon,
                                iconTint = if (enabled) theme.accent else theme.textTertiary,
                                checked = enabled,
                                onCheckedChange = { checked ->
                                    UiPreferencesRepository.setToolEnabled(tool.key, checked, context)
                                },
                                showDivider = idx < items.lastIndex,
                                testTag = "tools_mgmt_switch_${tool.key}"
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }
}
