package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ui.UiPreferencesRepository
import com.example.model.ToolListLayoutMode
import com.example.model.UiAnimationIntensity
import com.example.model.UiCardDensity
import com.example.model.UiCornerPreset
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramRowDivider
import com.example.ui.components.telegram.TelegramSectionHeader
import com.example.ui.components.telegram.TelegramSelectionRow
import com.example.ui.components.telegram.TelegramSwitchRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.theme.LocalMetaTheme
import kotlin.math.roundToInt

@Composable
fun PersonalizationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val gov by UiPreferencesRepository.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsSubHeader(
            title = "Personalization",
            subtitle = "Fine-tune density, corners, motion, scales & Home sections",
            onBack = onBack,
            backTestTag = "personalization_back_button"
        )

        TelegramSectionHeader("CARD & ROW DENSITY")
        TelegramGroupedContainer {
            UiCardDensity.entries.forEachIndexed { idx, density ->
                TelegramSelectionRow(
                    title = density.label,
                    subtitle = "Minimum row height ${density.rowHeightDp}dp",
                    icon = SolarBoldIcons.ListRows,
                    selected = gov.cardDensity == density,
                    onClick = {
                        UiPreferencesRepository.update(context) { it.copy(cardDensity = density) }
                        UiPreferencesRepository.selectThemeVariant(gov.themeVariant, context, syncEngine = true)
                    },
                    showDivider = idx < UiCardDensity.entries.lastIndex,
                    testTag = "personalization_density_${density.id}"
                )
            }
        }

        TelegramSectionHeader("CORNER RADIUS PRESET")
        TelegramGroupedContainer {
            UiCornerPreset.entries.forEachIndexed { idx, preset ->
                TelegramSelectionRow(
                    title = preset.label,
                    icon = SolarBoldIcons.Layers,
                    selected = gov.cornerPreset == preset,
                    onClick = {
                        UiPreferencesRepository.update(context) { it.copy(cornerPreset = preset) }
                        UiPreferencesRepository.selectThemeVariant(gov.themeVariant, context, syncEngine = true)
                    },
                    showDivider = idx < UiCornerPreset.entries.lastIndex,
                    testTag = "personalization_corner_${preset.id}"
                )
            }
        }

        TelegramSectionHeader("ANIMATION INTENSITY")
        TelegramGroupedContainer {
            UiAnimationIntensity.entries.forEachIndexed { idx, intensity ->
                TelegramSelectionRow(
                    title = intensity.label,
                    icon = SolarBoldIcons.Zap,
                    selected = gov.animationIntensity == intensity,
                    onClick = {
                        UiPreferencesRepository.update(context) { it.copy(animationIntensity = intensity) }
                        UiPreferencesRepository.selectThemeVariant(gov.themeVariant, context, syncEngine = true)
                    },
                    showDivider = idx < UiAnimationIntensity.entries.lastIndex,
                    testTag = "personalization_anim_${intensity.id}"
                )
            }
        }

        TelegramSectionHeader("ICON & TEXT SCALING")
        TelegramGroupedContainer {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Secondary Icon Scale", color = theme.textPrimary, fontWeight = FontWeight.Medium)
                    Text("${(gov.iconSizeScale * 100).roundToInt()}%", color = theme.accent, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = gov.iconSizeScale,
                    onValueChange = { v ->
                        UiPreferencesRepository.update(context) { it.copy(iconSizeScale = (v * 20).roundToInt() / 20f) }
                    },
                    valueRange = 0.85f..1.25f
                )
            }
            TelegramRowDivider(startInset = 16.dp)
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Interface Text Scale", color = theme.textPrimary, fontWeight = FontWeight.Medium)
                    Text("${(gov.textSizeScale * 100).roundToInt()}%", color = theme.accent, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = gov.textSizeScale,
                    onValueChange = { v ->
                        val rounded = (v * 20).roundToInt() / 20f
                        UiPreferencesRepository.update(context) { it.copy(textSizeScale = rounded) }
                    },
                    onValueChangeFinished = {
                        UiPreferencesRepository.selectThemeVariant(gov.themeVariant, context, syncEngine = true)
                    },
                    valueRange = 0.85f..1.25f
                )
            }
        }

        TelegramSectionHeader("TOOLS LIST LAYOUT")
        TelegramGroupedContainer {
            ToolListLayoutMode.entries.forEachIndexed { idx, mode ->
                TelegramSelectionRow(
                    title = mode.label,
                    icon = if (mode == ToolListLayoutMode.GROUPED_LIST) SolarBoldIcons.ListRows else SolarBoldIcons.Grid,
                    selected = gov.toolListLayout == mode,
                    onClick = {
                        UiPreferencesRepository.update(context) { it.copy(toolListLayout = mode) }
                    },
                    showDivider = idx < ToolListLayoutMode.entries.lastIndex,
                    testTag = "personalization_tools_layout_${mode.id}"
                )
            }
        }

        TelegramSectionHeader("HOME DASHBOARD SECTIONS")
        TelegramGroupedContainer {
            TelegramSwitchRow(
                title = "Summary Statistics",
                icon = SolarBoldIcons.ChartBar,
                checked = gov.homeShowStats,
                onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(homeShowStats = c) } },
                showDivider = true
            )
            TelegramSwitchRow(
                title = "Quick Actions",
                icon = SolarBoldIcons.Sparkle,
                checked = gov.homeShowQuickActions,
                onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(homeShowQuickActions = c) } },
                showDivider = true
            )
            TelegramSwitchRow(
                title = "Recent Tools",
                icon = SolarBoldIcons.Clock,
                checked = gov.homeShowRecentTools,
                onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(homeShowRecentTools = c) } },
                showDivider = true
            )
            TelegramSwitchRow(
                title = "Recent Backups",
                icon = SolarBoldIcons.Backup,
                checked = gov.homeShowRecentBackups,
                onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(homeShowRecentBackups = c) } },
                showDivider = true
            )
            TelegramSwitchRow(
                title = "Recent Activity",
                icon = SolarBoldIcons.Refresh,
                checked = gov.homeShowRecentActivity,
                onCheckedChange = { c -> UiPreferencesRepository.update(context) { it.copy(homeShowRecentActivity = c) } }
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}
