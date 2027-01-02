package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LocalProfileStore
import com.example.data.MetaToolsSharedUtils
import com.example.data.theme.LocalAppUiPreset
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.ui.components.preset.NothingDottedDivider
import com.example.ui.components.preset.PresetBrandHeroAccentBar
import com.example.ui.components.preset.PresetSearchBar
import com.example.ui.components.preset.PresetSectionLabel
import com.example.ui.components.preset.PresetStatCard
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.components.preset.PresetThemeDecorations
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel
import java.io.File
import java.util.Locale

private val AVATAR_ICON_PRESETS: List<Pair<String, ImageVector>> = listOf(
    "User" to SolarBoldIcons.User,
    "Explorer" to SolarBoldIcons.Compass,
    "Builder" to SolarBoldIcons.Sliders,
    "Code" to SolarBoldIcons.CodeBrackets,
    "Layers" to SolarBoldIcons.Layers,
    "Shield" to SolarBoldIcons.ShieldCheck
)

@Composable
fun ProfileScreen(
    viewModel: MetaToolsViewModel,
    modifier: Modifier = Modifier,
    searchActive: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenSettingsTarget: (com.example.viewmodel.SettingsRouteTarget) -> Unit = { onOpenSettings() }
) {
    val context = LocalContext.current
    LaunchedEffect(context) {
        LocalProfileStore.ensureLoaded(context)
    }

    val profile by LocalProfileStore.profile.collectAsStateWithLifecycle()
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val isMergedActive by viewModel.isMergedMappingActive.collectAsStateWithLifecycle()
    val workingEdits by viewModel.flagsStudio.workingEdits.collectAsStateWithLifecycle()
    val backupSessions by viewModel.flagsStudio.backupSessions.collectAsStateWithLifecycle()
    val modifiedEditsCount = workingEdits.size

    val theme = LocalMetaTheme.current
    val preset = LocalAppUiPreset.current
    val spec = LocalAppUiPresetSpec.current
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val cardBg = if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.88f) else theme.cardContainerColor()

    var showEditDialog by remember { mutableStateOf(false) }

    val versionName = remember(context) {
        LocalProfileStore.readAppVersionName(context)
    }

    val recentOpsCount = remember(modifiedEditsCount, backupSessions.size, mappingSource) {
        MetaToolsSharedUtils.getRecentOperations(context).size
    }
    val recentFilesCount = remember(backupSessions.size, mappingSource) {
        MetaToolsSharedUtils.getRecentFiles(context).size
    }
    val totalBackupsReal = backupSessions.size + recentFilesCount

    val avatarBitmap = remember(profile.avatarFilePath) {
        profile.avatarFilePath?.let { path ->
            runCatching {
                val file = File(path)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
            }.getOrNull()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            LocalProfileStore.saveAvatarFromUri(context, uri)
        }
    }

    val q = searchQuery.trim().lowercase(Locale.ROOT)
    fun matches(vararg texts: String): Boolean {
        if (q.isEmpty()) return true
        return texts.any { it.lowercase(Locale.ROOT).contains(q) }
    }

    val showProfileCard = matches(profile.displayName, profile.username, "profile", "avatar", "edit")
    val showStatsSection = matches("activity", "statistics", "backups", "flags", "mapping", "tools", "stats")
    val prefItems = listOf(
        Triple("Appearance & Theme", "Customize colors, fonts & backgrounds", SolarBoldIcons.Palette),
        Triple("Active UI Preset", "${preset.displayName} • ${if (theme.isLightSurface) "Light" else "Dark"}", SolarBoldIcons.Layers),
        Triple("Display & Visual Preferences", "Manage layout density, borders & contrast", SolarBoldIcons.Sliders)
    ).filter { (t, s, _) -> matches(t, s, "preferences", "theme", "preset", "display", "appearance") }
    val showAbout = matches("about", "metatools", "version", versionName, "instagram metaconfig workspace")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = theme.screenHorizontalPadding.coerceAtLeast(14.dp),
                vertical = 12.dp
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Profile Page Heading
        Text(
            text = "Profile",
            color = theme.textPrimary,
            fontFamily = theme.fontHeading,
            fontSize = theme.headingSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag("profile_heading")
        )

        // Context-aware Profile Search bar (triggered from Top App Bar Search icon)
        if (searchActive) {
            PresetSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Search profile preferences...",
                onClear = {
                    if (searchQuery.isEmpty()) onCloseSearch() else onSearchQueryChange("")
                },
                testTag = "profile_search_input"
            )
        }

        // 2. Personal Profile Header
        if (showProfileCard) {
            PresetSurfaceCard(
                accentBorder = spec.isFloating || spec.usesInstagramGradient || spec.usesNothingDotMatrix,
                tonalContainerColor = cardBg,
                padding = 16.dp,
                modifier = Modifier.testTag("profile_card")
            ) {
                PresetBrandHeroAccentBar()
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val avatarBrush = when {
                        spec.usesInstagramGradient -> PresetThemeDecorations.instagramBrandBrush()
                        spec.usesNothingDotMatrix -> Brush.linearGradient(listOf(theme.textPrimary, theme.textSecondary))
                        else -> Brush.linearGradient(listOf(theme.accent, theme.secondary))
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(avatarBrush)
                            .padding(2.5.dp)
                            .clickable { showEditDialog = true }
                            .testTag("profile_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(theme.cardContainerColor()),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = "Custom Profile Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                val icon = AVATAR_ICON_PRESETS.getOrElse(profile.avatarPresetIndex) { AVATAR_ICON_PRESETS.first() }.second
                                Icon(
                                    imageVector = icon,
                                    contentDescription = "Profile Avatar",
                                    tint = if (spec.usesNothingDotMatrix) theme.textPrimary else theme.accent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val shownName = profile.displayName.ifBlank { "MetaTools Workspace" }
                        Text(
                            text = shownName,
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(17.5f),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile.username.isNotBlank()) {
                            Text(
                                text = "@${profile.username}",
                                color = if (spec.usesNothingDotMatrix) theme.textSecondary else theme.accent,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(12.5f),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Tap Edit Profile to personalize",
                                color = theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(12f)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(spec.buttonCornerRadius),
                        color = theme.accentContainer,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(spec.buttonCornerRadius))
                            .clickable { showEditDialog = true }
                            .testTag("profile_edit_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Profile",
                                tint = theme.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Edit",
                                color = theme.accent,
                                fontSize = theme.scaledSp(12f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // 3. Activity / Statistics (real local data only)
        if (showStatsSection) {
            PresetSectionLabel(title = "Activity & Statistics")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PresetStatCard(
                    label = "Total Backups",
                    value = "$totalBackupsReal",
                    icon = Icons.Default.FolderZip,
                    accentColor = theme.accent,
                    subtitle = "Saved & imported",
                    modifier = Modifier.weight(1f)
                )
                PresetStatCard(
                    label = "Flags Activity",
                    value = "$modifiedEditsCount",
                    icon = Icons.Default.Flag,
                    accentColor = theme.secondary,
                    subtitle = "Active edits",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PresetStatCard(
                    label = "Mapping Activity",
                    value = when {
                        isMergedActive -> "Merged"
                        mappingSource?.isCustom == true -> "Custom"
                        mappingSource != null -> "Built-in"
                        else -> "None"
                    },
                    icon = Icons.Default.Layers,
                    accentColor = theme.secondary,
                    subtitle = mappingSource?.let { "${it.totalFlags} universal flags" } ?: "No mapping loaded",
                    modifier = Modifier.weight(1f)
                )
                PresetStatCard(
                    label = "Tool Activity",
                    value = "$recentOpsCount",
                    icon = Icons.Default.Build,
                    accentColor = theme.accent,
                    subtitle = "Logged operations",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. My Preferences
        if (prefItems.isNotEmpty()) {
            PresetSectionLabel(title = "My Preferences")
            PresetSurfaceCard(
                tonalContainerColor = cardBg,
                padding = 0.dp,
                modifier = Modifier.testTag("profile_preferences_card")
            ) {
                prefItems.forEachIndexed { idx, (title, subtitle, icon) ->
                    if (idx > 0) {
                        if (spec.usesNothingDotMatrix) {
                            NothingDottedDivider(
                                color = theme.divider,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        } else {
                            HorizontalDivider(
                                color = theme.divider,
                                thickness = 0.8.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clickable {
                                val target = when (title) {
                                    "Appearance & Theme" -> com.example.viewmodel.SettingsRouteTarget.THEMES_APPEARANCE
                                    "Active UI Preset" -> com.example.viewmodel.SettingsRouteTarget.APP_UI_PRESET
                                    "Display & Visual Preferences" -> com.example.viewmodel.SettingsRouteTarget.DISPLAY_PREFERENCES
                                    else -> com.example.viewmodel.SettingsRouteTarget.ROOT
                                }
                                onOpenSettingsTarget(target)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(if (spec.isFloating) 11.dp else 8.dp))
                                .background(theme.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = theme.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(14f),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                color = theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = theme.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 5. About MetaTools Card
        if (showAbout) {
            PresetSectionLabel(title = "About MetaTools")
            PresetSurfaceCard(
                tonalContainerColor = cardBg,
                padding = 15.dp,
                modifier = Modifier.testTag("profile_about_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_metatools_logo),
                        contentDescription = "MetaTools Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column {
                        Text(
                            text = "MetaTools",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(15.5f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Version $versionName",
                            color = if (spec.usesNothingDotMatrix) theme.textSecondary else theme.accent,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Instagram MetaConfig Workspace",
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12.5f)
                )
            }
        }

        if (q.isNotEmpty() && !showProfileCard && !showStatsSection && prefItems.isEmpty() && !showAbout) {
            PresetSurfaceCard(tonalContainerColor = cardBg, padding = 16.dp) {
                Text(
                    text = "No profile items match \"$searchQuery\"",
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(13f)
                )
            }
        }

        if (spec.bottomContentExtraPadding > 0.dp) {
            Spacer(modifier = Modifier.height(spec.bottomContentExtraPadding))
        }
    }

    if (showEditDialog) {
        var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
        var handleInput by remember(profile.username) { mutableStateOf(profile.username) }
        var selectedIconIdx by remember(profile.avatarPresetIndex) { mutableIntStateOf(profile.avatarPresetIndex) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = theme.dialog,
            title = {
                Text(
                    text = "Edit Local Profile",
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_name_input")
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("Username / Handle (optional)") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_handle_input")
                    )

                    Text(
                        text = "Avatar",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = theme.accentContainer,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("profile_pick_photo_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = "Choose photo",
                                    tint = theme.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Choose Photo",
                                    color = theme.accent,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (profile.avatarFilePath != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = theme.errorContainer,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { LocalProfileStore.clearCustomAvatar(context) }
                                    .testTag("profile_remove_photo_button")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remove photo",
                                        tint = theme.errorContent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AVATAR_ICON_PRESETS.forEachIndexed { idx, (label, icon) ->
                            val isSel = selectedIconIdx == idx && profile.avatarFilePath == null
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (isSel) theme.accentContainer else theme.cardHover)
                                    .border(
                                        width = if (isSel) 1.5.dp else 1.dp,
                                        color = if (isSel) theme.accent else theme.border,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        if (profile.avatarFilePath != null) {
                                            LocalProfileStore.clearCustomAvatar(context)
                                        }
                                        selectedIconIdx = idx
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSel) theme.accent else theme.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        LocalProfileStore.updateProfile(
                            context = context,
                            displayName = nameInput,
                            username = handleInput,
                            avatarPresetIndex = selectedIconIdx
                        )
                        showEditDialog = false
                    },
                    modifier = Modifier.testTag("profile_edit_save_button")
                ) {
                    Text("Save", color = theme.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = theme.textSecondary)
                }
            }
        )
    }
}
