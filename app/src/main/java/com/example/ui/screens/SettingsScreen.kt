package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import com.example.viewmodel.ThemeViewModel

@Composable
fun SettingsScreen(
    viewModel: MetaToolsViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    themeViewModel: ThemeViewModel = viewModel()
) {
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val isMergedActive by viewModel.isMergedMappingActive.collectAsStateWithLifecycle()
    val activeTheme by themeViewModel.activeConfig.collectAsStateWithLifecycle()
    var showThemesAndAppearance by remember { mutableStateOf(false) }

    if (showThemesAndAppearance) {
        ThemeAppearanceScreen(
            themeViewModel = themeViewModel,
            onBack = { showThemesAndAppearance = false },
            modifier = modifier
        )
        return
    }

    val theme = LocalMetaTheme.current
    val scrollState = rememberScrollState()
    val cardColor = theme.cardContainerColor()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(
                horizontal = theme.screenHorizontalPadding,
                vertical = theme.screenVerticalPadding
            ),
        verticalArrangement = Arrangement.spacedBy(theme.sectionSpacing)
    ) {
        // Top row with title and close button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Settings",
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.headingSize,
                fontWeight = FontWeight.Bold
            )

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .testTag("settings_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close settings",
                    tint = theme.textPrimary
                )
            }
        }

        // Appearance & Personalization
        Text(
            text = "APPEARANCE & PERSONALIZATION",
            color = theme.textTertiary,
            fontFamily = theme.fontCategoryHeader,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.Bold,
            letterSpacing = theme.letterSpacing
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .background(cardColor)
                .then(
                    if (theme.config.cards.showBorder) {
                        Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    } else Modifier
                )
                .clickable { showThemesAndAppearance = true }
                .padding(14.dp)
                .testTag("settings_themes_appearance"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = theme.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Themes & Appearance",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14.5f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${activeTheme.themeName} • Custom photos, fonts & 500 UI controls",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(11.5f)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(activeTheme.colors.backgroundColor))
                        .border(1.dp, theme.borderHighlight, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(activeTheme.colors.accentColor))
                )
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = theme.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Active Mapping Info
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cardRadius))
                .then(
                    if (theme.config.cards.showBorder) {
                        Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                    } else Modifier
                ),
            colors = CardDefaults.cardColors(containerColor = cardColor),
            elevation = CardDefaults.cardElevation(defaultElevation = theme.cardElevation)
        ) {
            Column(modifier = Modifier.padding(theme.cardPadding)) {
                Text(
                    text = "ACTIVE MAPPING",
                    color = theme.textTertiary,
                    fontFamily = theme.fontCategoryHeader,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = theme.letterSpacing
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mappingSource?.name ?: "Askxtylishh.json",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(15f),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isMergedActive) {
                        com.example.ui.components.flags.StatusPill(
                            text = "MERGED",
                            color = theme.infoColor,
                            modifier = Modifier.testTag("settings_active_merged_badge")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row {
                    Text(
                        text = "${mappingSource?.totalFlags ?: 0} universal flags",
                        color = theme.accent,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = " • ${mappingSource?.totalSubFlags ?: 0} sub-flags",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f)
                    )
                }
            }
        }

        // Mapping options
        Text(
            text = "MAPPING FILE OPTIONS",
            color = theme.textTertiary,
            fontFamily = theme.fontCategoryHeader,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.Bold,
            letterSpacing = theme.letterSpacing
        )

        SettingsActionRow(
            title = "Manage Mapping Source",
            subtitle = "Switch or import custom mapping file",
            icon = Icons.Default.Layers,
            onClick = { viewModel.openSourceDialog() },
            testTag = "settings_manage_source"
        )

        SettingsActionRow(
            title = "Restore Built-in Mapping",
            subtitle = "Revert to default Askxtylishh.json",
            icon = Icons.Default.Restore,
            onClick = { viewModel.restoreBuiltInMapping() },
            testTag = "settings_restore_builtin"
        )

        SettingsActionRow(
            title = "Merge Mapping",
            subtitle = "Compare & safely merge an incoming mapping into active mapping",
            icon = Icons.Default.MergeType,
            onClick = { viewModel.openMergeMappingDialog() },
            testTag = "settings_merge_mapping"
        )

        Text(
            text = "SEARCH PREFERENCES",
            color = theme.textTertiary,
            fontFamily = theme.fontCategoryHeader,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.Bold,
            letterSpacing = theme.letterSpacing
        )

        SettingsActionRow(
            title = "Clear Search History",
            subtitle = "Remove saved recent search queries",
            icon = Icons.Default.DeleteSweep,
            onClick = { viewModel.clearRecentSearches() },
            testTag = "settings_clear_search_history"
        )

        Text(
            text = "DEVELOPER TOOLS",
            color = theme.textTertiary,
            fontFamily = theme.fontCategoryHeader,
            fontSize = theme.scaledSp(11f),
            fontWeight = FontWeight.Bold,
            letterSpacing = theme.letterSpacing
        )

        SettingsActionRow(
            title = "Performance Diagnostics",
            subtitle = "Heap usage, cache metrics, stage timings & background jobs",
            icon = Icons.Default.Speed,
            onClick = { viewModel.openDiagnostics() },
            testTag = "settings_performance_diagnostics"
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .then(
                if (theme.config.cards.showBorder) {
                    Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                } else Modifier
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = theme.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(14.5f),
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f)
                )
            }
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = theme.textTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}
