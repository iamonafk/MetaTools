package com.example.ui.screens.devoptions

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.devoptions.DevOptionsRegistry
import com.example.model.DevCategoryDef
import com.example.model.DevCategoryGroup
import com.example.model.DevControlType
import com.example.model.DevSettingDef
import com.example.model.DevSettingFilter
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.DevOptionsViewModel

@Composable
fun DevOptionsSettingsTab(
    viewModel: DevOptionsViewModel
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val config by viewModel.config.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val expandedIds by viewModel.expandedCategoryIds.collectAsStateWithLifecycle()
    val searchResult by viewModel.searchResult.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()

    var selectedGroup by remember { mutableStateOf<DevCategoryGroup?>(null) }
    var editingSetting by remember { mutableStateOf<Pair<DevSettingDef, String>?>(null) }
    var noteTargetId by remember { mutableStateOf<String?>(null) }
    var pendingRisky by remember { mutableStateOf<Triple<DevSettingDef, String, String>?>(null) }
    var visibleLimit by remember(searchQuery, activeFilter, selectedCategoryId, selectedGroup) { mutableIntStateOf(60) }

    val notesById = remember(notes) { notes.associateBy { it.targetId } }
    val isSearchMode = searchQuery.isNotBlank() || activeFilter != DevSettingFilter.ALL || selectedCategoryId != null

    val groupedCategories = remember(selectedGroup) {
        if (selectedGroup == null) DevOptionsRegistry.categories
        else DevOptionsRegistry.categories.filter { it.group == selectedGroup }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dev_settings_lazy_list"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Group filter bar (when browsing categories)
        if (!isSearchMode) {
            item(key = "group_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DevGroupPill("All (${DevOptionsRegistry.totalCategories()})", selectedGroup == null) {
                        selectedGroup = null
                    }
                    DevCategoryGroup.entries.forEach { grp ->
                        val count = DevOptionsRegistry.categories.count { it.group == grp }
                        DevGroupPill("${grp.shortLabel} ($count)", selectedGroup == grp) {
                            selectedGroup = grp
                        }
                    }
                }
            }
            item(key = "expand_controls") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${DevOptionsRegistry.totalSettings()} unique settings • ${groupedCategories.size} categories",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(11f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Collapse All",
                            color = theme.accent,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { viewModel.collapseAllCategories() }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            }

            items(groupedCategories, key = { "cat_${it.id}" }) { cat ->
                val isExpanded = expandedIds.contains(cat.id)
                val catSettings = remember(cat.id) { DevOptionsRegistry.settingsForCategory(cat.id) }
                val modCount = catSettings.count { (config.values[it.id] ?: it.defaultValue) != it.defaultValue }

                DevCategoryCard(
                    category = cat,
                    totalCount = catSettings.size,
                    modifiedCount = modCount,
                    isExpanded = isExpanded,
                    onToggle = { viewModel.toggleCategoryExpanded(cat.id) },
                    onResetCategory = { viewModel.resetCategory(cat.id) }
                )

                if (isExpanded) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                    ) {
                        catSettings.forEach { def ->
                            DevSettingRow(
                                def = def,
                                currentValue = config.values[def.id] ?: def.defaultValue,
                                isFavorite = config.favorites.contains(def.id),
                                isPinned = config.pinned.contains(def.id),
                                hasNote = notesById.containsKey(def.id),
                                dependencySatisfied = isDependencySatisfied(def, config.values),
                                onValueChange = { next ->
                                    if ((def.isRisky || def.isExperimental) && viewModel.valueBool("general.confirm_risky", true) && next != def.defaultValue && def.controlType == DevControlType.SWITCH && next == "true") {
                                        pendingRisky = Triple(def, next, if (def.isRisky) "Risky Setting" else "Experimental Setting")
                                    } else {
                                        viewModel.setValue(def.id, next)
                                    }
                                },
                                onOpenEditor = { editingSetting = def to (config.values[def.id] ?: def.defaultValue) },
                                onAction = { def.actionId?.let(viewModel::executeAction) },
                                onToggleFavorite = { viewModel.toggleFavorite(def.id) },
                                onTogglePinned = { viewModel.togglePinned(def.id) },
                                onReset = { viewModel.resetSetting(def.id) },
                                onCopy = {
                                    copyToClipboard(context, "${def.id}=${config.values[def.id] ?: def.defaultValue}")
                                    viewModel.emitToast("Copied ${def.id}")
                                },
                                onOpenNote = { noteTargetId = def.id }
                            )
                        }
                    }
                }
            }
        } else {
            // Instant Search / Filter Flat Results
            if (searchResult.items.isEmpty()) {
                item(key = "empty_search") {
                    DevCard {
                        Text("No matching developer settings", color = theme.textPrimary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Try another keyword, ID, alias, or reset the active filter chip.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(12f)
                        )
                    }
                }
            } else {
                val slice = searchResult.items.take(visibleLimit)
                items(slice, key = { "res_${it.id}" }) { def ->
                    val catTitle = DevOptionsRegistry.getCategory(def.categoryId)?.title ?: def.categoryId
                    DevSettingRow(
                        def = def,
                        categoryLabel = catTitle,
                        currentValue = config.values[def.id] ?: def.defaultValue,
                        isFavorite = config.favorites.contains(def.id),
                        isPinned = config.pinned.contains(def.id),
                        hasNote = notesById.containsKey(def.id),
                        dependencySatisfied = isDependencySatisfied(def, config.values),
                        onValueChange = { next ->
                            if ((def.isRisky || def.isExperimental) && viewModel.valueBool("general.confirm_risky", true) && next != def.defaultValue && def.controlType == DevControlType.SWITCH && next == "true") {
                                pendingRisky = Triple(def, next, if (def.isRisky) "Risky Setting" else "Experimental Setting")
                            } else {
                                viewModel.setValue(def.id, next)
                            }
                        },
                        onOpenEditor = { editingSetting = def to (config.values[def.id] ?: def.defaultValue) },
                        onAction = { def.actionId?.let(viewModel::executeAction) },
                        onToggleFavorite = { viewModel.toggleFavorite(def.id) },
                        onTogglePinned = { viewModel.togglePinned(def.id) },
                        onReset = { viewModel.resetSetting(def.id) },
                        onCopy = {
                            copyToClipboard(context, "${def.id}=${config.values[def.id] ?: def.defaultValue}")
                            viewModel.emitToast("Copied ${def.id}")
                        },
                        onOpenNote = { noteTargetId = def.id }
                    )
                }
                if (searchResult.items.size > visibleLimit) {
                    item(key = "load_more") {
                        DevGhostButton(
                            text = "Show More (${searchResult.items.size - visibleLimit} remaining)",
                            onClick = { visibleLimit += 60 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        item(key = "bottom_pad") { Spacer(Modifier.height(28.dp)) }
    }

    editingSetting?.let { (def, cur) ->
        DevEditValueDialog(
            setting = def,
            currentValue = cur,
            onSave = { viewModel.setValue(def.id, it) },
            onDismiss = { editingSetting = null }
        )
    }

    noteTargetId?.let { id ->
        DevNoteDialog(
            targetId = id,
            existingContent = notesById[id]?.content.orEmpty(),
            onSave = { viewModel.saveNote(id, "SETTING", it) },
            onDismiss = { noteTargetId = null }
        )
    }

    pendingRisky?.let { (def, next, label) ->
        DevConfirmDialog(
            title = "Enable $label?",
            message = "${def.title} (${def.id})\n\n${def.description}\n\nYou can disable it anytime or turn on Safe Mode.",
            confirmLabel = "Enable",
            isDestructive = def.isRisky,
            onConfirm = { viewModel.setValue(def.id, next) },
            onDismiss = { pendingRisky = null }
        )
    }
}

private fun isDependencySatisfied(def: DevSettingDef, currentValues: Map<String, String>): Boolean {
    val parentId = def.dependsOnId ?: return true
    val req = def.dependsOnValue ?: return true
    val actual = currentValues[parentId] ?: DevOptionsRegistry.defaultOf(parentId)
    return actual.equals(req, ignoreCase = true)
}

@Composable
private fun DevGroupPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val theme = LocalMetaTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) theme.accentContainer else theme.cardHover,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) theme.accent else theme.border),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(
                text = label,
                color = if (selected) theme.accent else theme.textSecondary,
                fontSize = theme.scaledSp(11f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DevCategoryCard(
    category: DevCategoryDef,
    totalCount: Int,
    modifiedCount: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onResetCategory: () -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(
                1.dp,
                if (isExpanded) theme.accent.copy(alpha = 0.65f) else theme.border,
                RoundedCornerShape(theme.cardRadius)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .heightIn(min = 48.dp)
            .testTag("dev_cat_${category.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = category.title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(13.5f),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (category.isExtended) DevBadge("EXT", theme.infoColor)
                if (modifiedCount > 0) DevBadge("$modifiedCount mod", theme.warningColor)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${category.description} • $totalCount items",
                color = theme.textSecondary,
                fontSize = theme.scaledSp(11f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (modifiedCount > 0) {
            IconButton(onClick = onResetCategory, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset category", tint = theme.warningColor, modifier = Modifier.size(18.dp))
            }
        }
        Icon(
            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (isExpanded) "Collapse" else "Expand",
            tint = if (isExpanded) theme.accent else theme.textSecondary
        )
    }
}

@Composable
private fun DevSettingRow(
    def: DevSettingDef,
    currentValue: String,
    isFavorite: Boolean,
    isPinned: Boolean,
    hasNote: Boolean,
    dependencySatisfied: Boolean,
    onValueChange: (String) -> Unit,
    onOpenEditor: () -> Unit,
    onAction: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePinned: () -> Unit,
    onReset: () -> Unit,
    onCopy: () -> Unit,
    onOpenNote: () -> Unit,
    categoryLabel: String? = null
) {
    val theme = LocalMetaTheme.current
    val isModified = currentValue != def.defaultValue
    val enabled = def.isSupportedOnDevice && dependencySatisfied
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.58f)
            .clip(RoundedCornerShape(12.dp))
            .background(theme.cardHover.copy(alpha = 0.72f))
            .border(
                1.dp,
                if (isModified) theme.accent.copy(alpha = 0.55f) else theme.border,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("dev_setting_${def.id}")
    ) {
        // Title + badges + primary inline control
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = def.title,
                    color = theme.textPrimary,
                    fontSize = theme.scaledSp(12.8f),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    if (categoryLabel != null) DevBadge(categoryLabel, theme.textTertiary)
                    if (isModified) DevBadge("MOD", theme.accent)
                    if (def.isExperimental) DevBadge("EXP", theme.warningColor)
                    if (def.isRisky) DevBadge("RISKY", theme.errorColor)
                    if (def.requiresRestart) DevBadge("RESTART", theme.infoColor)
                    if (!def.isSupportedOnDevice) DevBadge("N/A", theme.errorColor)
                    if (!dependencySatisfied) DevBadge("LOCKED", theme.textTertiary)
                }
            }
            Spacer(Modifier.width(8.dp))
            when (def.controlType) {
                DevControlType.SWITCH -> Switch(
                    checked = currentValue.equals("true", true),
                    onCheckedChange = { if (enabled) onValueChange(it.toString()) },
                    enabled = enabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = theme.accent,
                        uncheckedTrackColor = theme.border
                    )
                )
                DevControlType.ACTION -> DevPrimaryButton(
                    text = "Run",
                    icon = Icons.Default.PlayArrow,
                    onClick = onAction
                )
                DevControlType.DROPDOWN -> Box {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = theme.cardContainerColor(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(enabled = enabled) { menuExpanded = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = currentValue,
                                color = theme.accent,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(11f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        def.options.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt) },
                                onClick = {
                                    menuExpanded = false
                                    onValueChange(opt)
                                }
                            )
                        }
                    }
                }
                DevControlType.NUMBER, DevControlType.TEXT, DevControlType.COLOR -> Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = theme.cardContainerColor(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(enabled = enabled, onClick = onOpenEditor)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        if (def.controlType == DevControlType.COLOR) {
                            val swatch = runCatching { Color(android.graphics.Color.parseColor(currentValue)) }.getOrDefault(theme.accent)
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(swatch)
                                    .border(1.dp, theme.border, RoundedCornerShape(3.dp))
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = currentValue.take(14),
                            color = theme.accent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = theme.textSecondary, modifier = Modifier.size(13.dp))
                    }
                }
                else -> {}
            }
        }

        // Secondary controls for SEGMENTED and SLIDER
        if (def.controlType == DevControlType.SEGMENTED) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                def.options.forEach { opt ->
                    val sel = opt.equals(currentValue, true)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (sel) theme.accentContainer else theme.cardContainerColor(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (sel) theme.accent else theme.border),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(enabled = enabled) { onValueChange(opt) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                opt,
                                color = if (sel) theme.accent else theme.textSecondary,
                                fontSize = theme.scaledSp(11f),
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
        if (def.controlType == DevControlType.SLIDER) {
            Spacer(Modifier.height(4.dp))
            val curF = currentValue.toFloatOrNull()?.coerceIn(def.minValue, def.maxValue) ?: def.minValue
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = curF,
                    onValueChange = { if (enabled) onValueChange(if (def.step >= 1f) it.toInt().toString() else "%.2f".format(it)) },
                    valueRange = def.minValue..def.maxValue.coerceAtLeast(def.minValue + 0.1f),
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = theme.accent,
                        activeTrackColor = theme.accent,
                        inactiveTrackColor = theme.border
                    )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$currentValue${if (def.unit.isNotBlank()) " ${def.unit}" else ""}",
                    color = theme.accent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = theme.scaledSp(11f),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = def.description,
            color = theme.textSecondary,
            fontSize = theme.scaledSp(11f),
            lineHeight = theme.scaledSp(15f)
        )
        if (!def.isSupportedOnDevice && def.unsupportedReason != null) {
            Text(
                text = "Unsupported: ${def.unsupportedReason}",
                color = theme.errorColor,
                fontSize = theme.scaledSp(10.5f)
            )
        } else if (!dependencySatisfied) {
            Text(
                text = "Requires ${def.dependsOnId} = ${def.dependsOnValue}",
                color = theme.warningColor,
                fontSize = theme.scaledSp(10.5f)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "ID: ${def.id} • Default: ${def.defaultValue} • Scope: ${def.effectScope}",
            color = theme.textTertiary,
            fontFamily = FontFamily.Monospace,
            fontSize = theme.scaledSp(9.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(color = theme.divider.copy(alpha = 0.4f), modifier = Modifier.padding(top = 6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite",
                    tint = if (isFavorite) theme.warningColor else theme.textTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onTogglePinned, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                    contentDescription = "Pin",
                    tint = if (isPinned) theme.accent else theme.textTertiary,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onOpenNote, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Outlined.NoteAdd,
                    contentDescription = "Note",
                    tint = if (hasNote) theme.successColor else theme.textTertiary,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy ID/Value", tint = theme.textTertiary, modifier = Modifier.size(16.dp))
            }
            if (isModified) {
                IconButton(onClick = onReset, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset to default", tint = theme.accent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("MetaTools Dev Option", text))
}
