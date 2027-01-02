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
import com.example.model.AdvancedToolCategory
import com.example.model.FlagCategory
import com.example.model.PdfDocGroup
import com.example.ui.components.telegram.SolarCategoryIconMapper
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramSectionHeader
import com.example.ui.components.telegram.TelegramSwitchRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import java.util.Locale

@Composable
fun CategoriesManagementScreen(
    flagCategories: List<FlagCategory>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    val gov by UiPreferencesRepository.state.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var activeScope by remember { mutableStateOf("All") }
    val q = query.trim().lowercase(Locale.ROOT)

    val sortedFlags = remember(flagCategories, q, gov.categorySortAlphabetical) {
        val base = flagCategories.filter { c ->
            q.isEmpty() || c.name.lowercase(Locale.ROOT).contains(q)
        }
        if (gov.categorySortAlphabetical) base.sortedBy { it.name.lowercase(Locale.ROOT) } else base
    }

    val sortedTools = remember(q, gov.categorySortAlphabetical) {
        val base = AdvancedToolCategory.entries.filter { c ->
            q.isEmpty() || c.title.lowercase(Locale.ROOT).contains(q) || c.subtitle.lowercase(Locale.ROOT).contains(q)
        }
        if (gov.categorySortAlphabetical) base.sortedBy { it.title.lowercase(Locale.ROOT) } else base
    }

    val sortedPdf = remember(q, gov.categorySortAlphabetical) {
        val base = PdfDocGroup.entries.filter { c ->
            q.isEmpty() || c.label.lowercase(Locale.ROOT).contains(q)
        }
        if (gov.categorySortAlphabetical) base.sortedBy { it.label.lowercase(Locale.ROOT) } else base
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
                title = "Categories Management",
                subtitle = "Hide or sort categories without deleting any flags or tools",
                onBack = onBack,
                backTestTag = "categories_mgmt_back_button"
            )
        }

        item {
            TelegramGroupedContainer {
                TelegramSwitchRow(
                    title = "Show Category Icons",
                    subtitle = "Display Solar Bold icons beside category rows",
                    icon = SolarBoldIcons.CategoryGrid,
                    checked = gov.showCategoryIcons,
                    onCheckedChange = { checked ->
                        UiPreferencesRepository.update(context) { it.copy(showCategoryIcons = checked) }
                    },
                    showDivider = true,
                    testTag = "categories_mgmt_show_icons"
                )
                TelegramSwitchRow(
                    title = "Sort Alphabetically",
                    subtitle = "Order Flags, Tools & PDF categories A–Z",
                    icon = SolarBoldIcons.Sort,
                    checked = gov.categorySortAlphabetical,
                    onCheckedChange = { checked ->
                        UiPreferencesRepository.update(context) { it.copy(categorySortAlphabetical = checked) }
                    },
                    testTag = "categories_mgmt_sort_alpha"
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search categories…") },
                leadingIcon = { SolarIcon(SolarBoldIcons.Search, null, theme.textSecondary, 18.dp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("categories_mgmt_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Flags", "Tools", "PDF").forEach { tab ->
                    FilterChip(
                        selected = activeScope == tab,
                        onClick = { activeScope = tab },
                        label = { Text(tab) }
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
                    onClick = { UiPreferencesRepository.restoreDefaultCategoryVisibility(context) },
                    modifier = Modifier.testTag("categories_mgmt_enable_all")
                ) {
                    Text("Enable All", color = theme.accent, fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = {
                        UiPreferencesRepository.hideOptionalCategories(
                            flagIds = flagCategories.drop(1).map { it.name },
                            toolKeys = AdvancedToolCategory.entries.drop(1).map { it.id },
                            pdfKeys = PdfDocGroup.entries.drop(1).map { it.name },
                            context = context
                        )
                    },
                    modifier = Modifier.testTag("categories_mgmt_disable_optional")
                ) {
                    Text("Hide Optional", color = theme.textSecondary)
                }
                TextButton(
                    onClick = { UiPreferencesRepository.restoreDefaultCategoryVisibility(context) },
                    modifier = Modifier.testTag("categories_mgmt_restore_defaults")
                ) {
                    Text("Restore Defaults", color = theme.textPrimary)
                }
            }
        }

        if ((activeScope == "All" || activeScope == "Tools") && sortedTools.isNotEmpty()) {
            item { TelegramSectionHeader("TOOL CATEGORIES") }
            item {
                TelegramGroupedContainer {
                    sortedTools.forEachIndexed { idx, cat ->
                        val visible = cat.id !in gov.hiddenToolCategoryKeys
                        TelegramSwitchRow(
                            title = cat.title,
                            subtitle = cat.subtitle,
                            icon = if (gov.showCategoryIcons) SolarCategoryIconMapper.forAdvancedToolCategory(cat) else null,
                            checked = visible,
                            onCheckedChange = { checked ->
                                UiPreferencesRepository.setToolCategoryVisible(cat.id, checked, context)
                            },
                            showDivider = idx < sortedTools.lastIndex,
                            testTag = "cat_tool_${cat.id}"
                        )
                    }
                }
            }
        }

        if ((activeScope == "All" || activeScope == "PDF") && sortedPdf.isNotEmpty()) {
            item { TelegramSectionHeader("PDF & DOCUMENTS CATEGORIES") }
            item {
                TelegramGroupedContainer {
                    sortedPdf.forEachIndexed { idx, group ->
                        val visible = group.name !in gov.hiddenPdfCategoryKeys
                        TelegramSwitchRow(
                            title = group.label,
                            icon = if (gov.showCategoryIcons) SolarCategoryIconMapper.forPdfCategory(group) else null,
                            checked = visible,
                            onCheckedChange = { checked ->
                                UiPreferencesRepository.setPdfCategoryVisible(group.name, checked, context)
                            },
                            showDivider = idx < sortedPdf.lastIndex,
                            testTag = "cat_pdf_${group.name}"
                        )
                    }
                }
            }
        }

        if ((activeScope == "All" || activeScope == "Flags") && sortedFlags.isNotEmpty()) {
            item { TelegramSectionHeader("FLAG CATEGORIES (${sortedFlags.size})") }
            item {
                TelegramGroupedContainer {
                    sortedFlags.forEachIndexed { idx, cat ->
                        val visible = cat.name !in gov.hiddenFlagCategoryIds
                        TelegramSwitchRow(
                            title = cat.name,
                            subtitle = "${cat.flagCount} flags",
                            icon = if (gov.showCategoryIcons) SolarCategoryIconMapper.forFlagCategory(cat.name) else null,
                            checked = visible,
                            onCheckedChange = { checked ->
                                UiPreferencesRepository.setFlagCategoryVisible(cat.name, checked, context)
                            },
                            showDivider = idx < sortedFlags.lastIndex,
                            testTag = "cat_flag_${idx}"
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }
}
