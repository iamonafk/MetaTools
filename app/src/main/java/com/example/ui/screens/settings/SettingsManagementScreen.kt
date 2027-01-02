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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ui.UiPreferencesRepository
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramSectionHeader
import com.example.ui.components.telegram.TelegramStatTile
import com.example.ui.components.telegram.TelegramSwitchRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import java.util.Locale

@Composable
fun SettingsManagementScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val gov by UiPreferencesRepository.state.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var hiddenOnly by remember { mutableStateOf(false) }
    var showGroupsMode by remember { mutableStateOf(false) }

    val allSettings = remember { SettingsSearchRegistry.allSettings }
    val allGroups = remember { SettingsSearchRegistry.allGroups }

    val hiddenSettingsCount = remember(gov.hiddenSettingIds, gov.hiddenSettingGroupIds) {
        gov.hiddenSettingIds.size + gov.hiddenSettingGroupIds.size
    }

    val filteredSettings = remember(query, hiddenOnly, gov.hiddenSettingIds) {
        SettingsSearchRegistry.search(query).filter { desc ->
            !hiddenOnly || desc.id in gov.hiddenSettingIds
        }
    }

    val filteredGroups = remember(query, hiddenOnly, gov.hiddenSettingGroupIds) {
        val q = query.trim().lowercase(Locale.ROOT)
        allGroups.filter { g ->
            val matchHidden = !hiddenOnly || g.id in gov.hiddenSettingGroupIds
            val matchQuery = q.isEmpty() ||
                g.title.lowercase(Locale.ROOT).contains(q) ||
                g.description.lowercase(Locale.ROOT).contains(q)
            matchHidden && matchQuery
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            SettingsSubHeader(
                title = "Settings Management",
                subtitle = "Hide optional settings while keeping core recovery locked",
                onBack = onBack,
                backTestTag = "settings_mgmt_back_button"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelegramStatTile(
                    value = "${allSettings.size - gov.hiddenSettingIds.size}",
                    label = "Visible Items",
                    icon = SolarBoldIcons.Eye,
                    modifier = Modifier.weight(1f)
                )
                TelegramStatTile(
                    value = "$hiddenSettingsCount",
                    label = "Hidden",
                    icon = SolarBoldIcons.EyeOff,
                    accentColor = if (hiddenSettingsCount > 0) theme.warningColor else theme.textSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search settings or groups…") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Search, null, theme.textSecondary, 18.dp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_mgmt_search_input")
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
                    selected = !showGroupsMode,
                    onClick = { showGroupsMode = false },
                    label = { Text("Items") }
                )
                FilterChip(
                    selected = showGroupsMode,
                    onClick = { showGroupsMode = true },
                    label = { Text("Groups") }
                )
                FilterChip(
                    selected = hiddenOnly,
                    onClick = { hiddenOnly = !hiddenOnly },
                    label = { Text("Hidden Only") },
                    modifier = Modifier.testTag("settings_mgmt_hidden_filter")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = { UiPreferencesRepository.restoreDefaultSettingsVisibility(context) },
                    modifier = Modifier.testTag("settings_mgmt_enable_all")
                ) {
                    Text("Enable All", color = theme.accent, fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = {
                        UiPreferencesRepository.hideOptionalSettings(
                            optionalSettingIds = SettingsSearchRegistry.optionalSettingIds(),
                            optionalGroupIds = SettingsSearchRegistry.optionalGroupIds(),
                            context = context
                        )
                    },
                    modifier = Modifier.testTag("settings_mgmt_disable_optional")
                ) {
                    Text("Hide Optional", color = theme.textSecondary)
                }
                TextButton(
                    onClick = { UiPreferencesRepository.restoreDefaultSettingsVisibility(context) },
                    modifier = Modifier.testTag("settings_mgmt_restore_defaults")
                ) {
                    Text("Restore Defaults", color = theme.textPrimary)
                }
            }
        }

        if (showGroupsMode) {
            item {
                TelegramSectionHeader("SETTINGS GROUPS")
            }
            item {
                TelegramGroupedContainer {
                    filteredGroups.forEachIndexed { idx, group ->
                        val isVisible = group.id !in gov.hiddenSettingGroupIds
                        TelegramSwitchRow(
                            title = group.title,
                            subtitle = group.description,
                            icon = if (group.isProtected) SolarBoldIcons.Lock else SolarBoldIcons.ToggleOn,
                            iconTint = if (group.isProtected) theme.textSecondary else theme.accent,
                            badgeText = if (group.isProtected) "REQUIRED" else null,
                            badgeColor = theme.textSecondary,
                            checked = isVisible || group.isProtected,
                            enabled = !group.isProtected,
                            onCheckedChange = { checked ->
                                UiPreferencesRepository.setSettingGroupVisible(group.id, checked, context)
                            },
                            showDivider = idx < filteredGroups.lastIndex,
                            testTag = "settings_mgmt_group_${group.id}"
                        )
                    }
                }
            }
        } else {
            val byGroup = filteredSettings.groupBy { it.groupTitle }
            if (byGroup.isEmpty()) {
                item {
                    TelegramGroupedContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SolarIcon(SolarBoldIcons.CheckCircle, null, theme.accent, 24.dp)
                            Text(
                                text = if (hiddenOnly) "No hidden settings" else "No matching settings",
                                color = theme.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Core theme, storage, settings management, and about entries stay protected.",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(12f)
                            )
                        }
                    }
                }
            } else {
                byGroup.forEach { (groupTitle, items) ->
                    item(key = "sg_header_$groupTitle") {
                        TelegramSectionHeader(groupTitle.uppercase(Locale.ROOT))
                    }
                    item(key = "sg_card_$groupTitle") {
                        TelegramGroupedContainer {
                            items.forEachIndexed { idx, setting ->
                                val isVisible = setting.id !in gov.hiddenSettingIds
                                TelegramSwitchRow(
                                    title = setting.title,
                                    subtitle = setting.description,
                                    icon = if (setting.isProtected) SolarBoldIcons.Lock else SolarBoldIcons.Sliders,
                                    iconTint = if (setting.isProtected) theme.textSecondary else theme.accent,
                                    badgeText = if (setting.isProtected) "LOCKED" else null,
                                    badgeColor = theme.textSecondary,
                                    checked = isVisible || setting.isProtected,
                                    enabled = !setting.isProtected,
                                    onCheckedChange = { checked ->
                                        UiPreferencesRepository.setSettingVisible(setting.id, checked, context)
                                    },
                                    showDivider = idx < items.lastIndex,
                                    testTag = "settings_mgmt_item_${setting.id}"
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }
}
