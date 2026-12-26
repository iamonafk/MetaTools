package com.example.ui.screens.devoptions

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.devoptions.DevOptionsRegistry
import com.example.model.DevModuleSection
import com.example.model.DevSettingFilter
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.DevOptionsEvent
import com.example.viewmodel.DevOptionsViewModel

@Composable
fun DevOptionsScreen(
    viewModel: DevOptionsViewModel,
    onClose: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val activeSection by viewModel.activeSection.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
    val searchResult by viewModel.searchResult.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val startupNotice by viewModel.startupNotice.collectAsStateWithLifecycle()
    val showPalette by viewModel.showCommandPalette.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is DevOptionsEvent.Toast -> Toast.makeText(context, ev.message, Toast.LENGTH_SHORT).show()
                is DevOptionsEvent.ShareText -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, ev.text)
                    }
                    context.startActivity(Intent.createChooser(intent, ev.title))
                }
            }
        }
    }

    BackHandler {
        when {
            showPalette -> viewModel.toggleCommandPalette(false)
            activeSection == DevModuleSection.SETTINGS && searchQuery.isNotEmpty() -> viewModel.clearSearch()
            activeSection != DevModuleSection.SETTINGS -> viewModel.setSection(DevModuleSection.SETTINGS)
            else -> onClose()
        }
    }

    if (!isUnlocked) {
        DevPinLockScreen(
            onUnlock = { viewModel.unlockWithPin(it) },
            onClose = onClose
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("developer_options_screen")
    ) {
        // Header bar matching MetaTools AMOLED aesthetic
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.cardContainerColor())
                .border(width = 0.5.dp, color = theme.border)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_metatools_logo),
                contentDescription = "MetaTools",
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Developer Options",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(16f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    DevBadge("v3.55.81", theme.accent)
                    if (config.safeModeEnabled) DevBadge("SAFE", theme.warningColor)
                }
                Text(
                    text = "${DevOptionsRegistry.totalSettings()} settings • ${DevOptionsRegistry.totalCategories()} categories • ${viewModel.modifiedCount()} modified",
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(10f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (canUndo) {
                IconButton(onClick = { viewModel.undo() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Undo, contentDescription = "Undo", tint = theme.accent, modifier = Modifier.size(18.dp))
                }
            }
            if (canRedo) {
                IconButton(onClick = { viewModel.redo() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Redo, contentDescription = "Redo", tint = theme.accent, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(
                onClick = { viewModel.toggleCommandPalette(true) },
                modifier = Modifier.size(48.dp).testTag("dev_open_palette_btn")
            ) {
                Icon(Icons.Default.Terminal, contentDescription = "Command Palette", tint = theme.accent, modifier = Modifier.size(19.dp))
            }
            if (config.accessLockEnabled) {
                IconButton(onClick = { viewModel.lockNow() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = "Lock", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(48.dp).testTag("dev_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Hide Developer Options", tint = theme.textPrimary, modifier = Modifier.size(20.dp))
            }
        }

        // Recovery / migration notice banner if any
        startupNotice?.let { notice ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.warningColor.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(notice, color = theme.warningColor, fontSize = theme.scaledSp(11f), modifier = Modifier.weight(1f))
                Text(
                    "Dismiss",
                    color = theme.warningColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = theme.scaledSp(11f),
                    modifier = Modifier.heightIn(min = 48.dp).clickable { viewModel.dismissStartupNotice() }.padding(12.dp)
                )
            }
        }

        // Large rounded-edge top search bar ("Search developer settings...")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(theme.cardContainerColor())
                    .border(
                        width = if (searchQuery.isNotBlank()) 1.5.dp else 1.dp,
                        color = if (searchQuery.isNotBlank()) theme.accent else theme.border,
                        shape = RoundedCornerShape(26.dp)
                    )
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = "Search",
                    tint = theme.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search developer settings...",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(14f)
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = {
                            viewModel.onSearchQueryChange(it)
                            if (activeSection != DevModuleSection.SETTINGS) {
                                viewModel.setSection(DevModuleSection.SETTINGS)
                            }
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(theme.accent),
                        textStyle = TextStyle(
                            color = theme.textPrimary,
                            fontFamily = theme.fontBody,
                            fontSize = theme.scaledSp(14f)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.commitSearchTerm(searchQuery) }),
                        modifier = Modifier.fillMaxWidth().testTag("dev_search_bar")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.clearSearch() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Live search metrics & suggestions / recent searches
            if (activeSection == DevModuleSection.SETTINGS) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank() || activeFilter != DevSettingFilter.ALL)
                            "${searchResult.totalMatches} match(es) in ${searchResult.executionTimeMicros} µs"
                        else "Instant partial, alias & ID search",
                        color = theme.textTertiary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = theme.scaledSp(10f)
                    )
                    if (activeFilter != DevSettingFilter.ALL) {
                        Text(
                            text = "Clear Filter",
                            color = theme.accent,
                            fontSize = theme.scaledSp(10.5f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { viewModel.setFilter(DevSettingFilter.ALL) }
                        )
                    }
                }

                // Suggestions or recent search pills
                val quickTerms = if (searchQuery.isNotBlank() && searchResult.suggestions.isNotEmpty()) {
                    searchResult.suggestions
                } else if (searchQuery.isBlank()) {
                    config.recentSearches.take(5)
                } else emptyList()

                if (quickTerms.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickTerms.forEach { term ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = theme.cardHover,
                                border = androidx.compose.foundation.BorderStroke(1.dp, theme.border),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { viewModel.commitSearchTerm(term) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text(term, color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                }
                            }
                        }
                    }
                }

                // Filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DevSettingFilter.entries.forEach { f ->
                        val sel = activeFilter == f
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (sel) theme.accentContainer else theme.cardHover,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (sel) theme.accent else theme.border),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { viewModel.setFilter(f) }
                                .testTag("dev_filter_${f.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text(
                                    f.label,
                                    color = if (sel) theme.accent else theme.textSecondary,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5 internal Developer Options section tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DevModuleSection.entries.forEach { sec ->
                val selected = sec == activeSection
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) theme.accent else theme.cardContainerColor(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) theme.accent else theme.border),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { viewModel.setSection(sec) }
                        .testTag("dev_tab_${sec.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                        Text(
                            text = sec.shortLabel,
                            color = if (selected) androidx.compose.ui.graphics.Color.Black else theme.textSecondary,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeSection) {
                DevModuleSection.SETTINGS -> DevOptionsSettingsTab(viewModel)
                DevModuleSection.DASHBOARD -> DevOptionsDashboardTab(viewModel)
                DevModuleSection.INSPECTORS -> DevOptionsInspectorsTab(viewModel)
                DevModuleSection.TOOLS -> DevOptionsToolsTab(viewModel)
                DevModuleSection.CONFIG -> DevOptionsConfigTab(viewModel)
            }
        }
    }

    if (showPalette) {
        DevCommandPaletteDialog(
            onExecuteAction = {
                viewModel.toggleCommandPalette(false)
                viewModel.executeAction(it)
            },
            onDismiss = { viewModel.toggleCommandPalette(false) }
        )
    }
}
