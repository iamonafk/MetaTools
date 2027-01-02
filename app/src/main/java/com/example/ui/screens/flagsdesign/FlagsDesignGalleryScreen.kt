package com.example.ui.screens.flagsdesign

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.flagsdesign.FlagsDesignGalleryRepository
import com.example.data.flagsdesign.GalleryPermissionState
import com.example.model.FdGalleryFilter
import com.example.model.FdGalleryPhoto
import com.example.model.FdGallerySort
import com.example.ui.components.telegram.TelegramCompactPopupMenu
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramPopupMenuItem
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FlagsDesignDestination
import com.example.viewmodel.FlagsDesignUiState
import com.example.viewmodel.FlagsDesignViewModel

/**
 * Pinterest-style masonry Gallery entry screen for MetaTools Flags Design.
 * Automatically discovers device photos via MediaStore while respecting Android 14+
 * partial access and offering the zero-permission Android Photo Picker fallback.
 */
@Composable
fun FlagsDesignGalleryScreen(
    state: FlagsDesignUiState,
    viewModel: FlagsDesignViewModel,
    onExitModule: () -> Unit
) {
    val theme = LocalMetaTheme.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showGridSlider by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.onPermissionsResult() }

    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val photo = viewModel.buildSyntheticPhotoForUri(uri)
            viewModel.openPhotoActions(photo)
        }
    }

    val filtered = state.filteredGalleryPhotos

    Scaffold(
        containerColor = theme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.startBlankProject() },
                containerColor = theme.accent,
                contentColor = theme.onAccent,
                modifier = Modifier.testTag("fd_gallery_new_blank_fab")
            ) {
                SolarIcon(SolarBoldIcons.Plus, contentDescription = null, tint = theme.onAccent, size = 18.dp)
                Spacer(Modifier.width(8.dp))
                Text("New Design", fontWeight = FontWeight.Bold)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            // Top bar (switches cleanly when multi-select active)
            if (state.multiSelectMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .background(theme.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.clearMultiSelection() }) {
                        SolarIcon(SolarBoldIcons.Close, contentDescription = "Exit multi-select", tint = theme.textPrimary)
                    }
                    Text(
                        "${state.multiSelectedUris.size} selected",
                        color = theme.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        if (state.multiSelectedUris.size == filtered.size && filtered.isNotEmpty()) {
                            viewModel.clearMultiSelection()
                        } else {
                            viewModel.selectAllFilteredPhotos()
                        }
                    }) {
                        Text(
                            if (state.multiSelectedUris.size == filtered.size && filtered.isNotEmpty()) "None" else "All",
                            color = theme.accent
                        )
                    }
                    Button(
                        onClick = { viewModel.addMultiSelectedAsOverlays() },
                        enabled = state.multiSelectedUris.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                        modifier = Modifier.padding(end = 6.dp).testTag("fd_gallery_add_selected_button")
                    ) {
                        Text("Add (${state.multiSelectedUris.size})")
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onExitModule, modifier = Modifier.testTag("fd_gallery_back_button")) {
                        SolarIcon(SolarBoldIcons.ArrowLeft, contentDescription = "Back", tint = theme.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Flags Design", color = theme.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            "${filtered.size} photos • Studio Gallery",
                            color = theme.textSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = { showSearchBar = !showSearchBar }, modifier = Modifier.testTag("fd_gallery_search_toggle")) {
                        SolarIcon(SolarBoldIcons.Search, contentDescription = "Search photos", tint = theme.textPrimary, size = 20.dp)
                    }
                    IconButton(onClick = { showGridSlider = !showGridSlider }, modifier = Modifier.testTag("fd_gallery_grid_toggle")) {
                        SolarIcon(SolarBoldIcons.Grid, contentDescription = "Grid size", tint = theme.textPrimary, size = 20.dp)
                    }
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }, modifier = Modifier.testTag("fd_gallery_sort_button")) {
                            SolarIcon(SolarBoldIcons.Sort, contentDescription = "Sort photos", tint = theme.textPrimary, size = 20.dp)
                        }
                        TelegramCompactPopupMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            FdGallerySort.entries.forEach { s ->
                                TelegramPopupMenuItem(
                                    text = s.label,
                                    icon = if (state.gallerySort == s) SolarBoldIcons.Check else SolarBoldIcons.Sort,
                                    highlightAccent = state.gallerySort == s,
                                    onClick = { viewModel.setGallerySort(s); sortMenuOpen = false }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { viewModel.navigateTo(FlagsDesignDestination.PROJECTS_TEMPLATES) },
                        modifier = Modifier.testTag("fd_gallery_projects_button")
                    ) {
                        SolarIcon(SolarBoldIcons.Layers, contentDescription = "Projects & Templates", tint = theme.accent, size = 20.dp)
                    }
                }
            }

            // Crash / autosave recovery banner
            state.recoveryProject?.let { rec ->
                TelegramGroupedContainer(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SolarIcon(SolarBoldIcons.Restore, contentDescription = null, tint = theme.accent, size = 20.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Unfinished design found", color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(rec.name, color = theme.textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { viewModel.dismissRecovery() }) { Text("Discard") }
                        Button(
                            onClick = { viewModel.recoverAutosave() },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent)
                        ) { Text("Resume") }
                    }
                }
            }

            // Search bar
            if (showSearchBar) {
                OutlinedTextField(
                    value = state.galleryQuery,
                    onValueChange = { viewModel.setGalleryQuery(it) },
                    placeholder = { Text("Search photo name or album…") },
                    singleLine = true,
                    trailingIcon = {
                        if (state.galleryQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setGalleryQuery("") }) {
                                SolarIcon(SolarBoldIcons.Close, contentDescription = "Clear search", tint = theme.textSecondary, size = 18.dp)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("fd_gallery_search_input")
                )
            }

            // Grid size slider
            if (showGridSlider) {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    FdLabeledSlider(
                        label = "Gallery Grid Columns",
                        value = state.galleryGridColumns.toFloat(),
                        valueRange = 2f..4f,
                        onValueChange = { viewModel.setGalleryGridColumns(it.toInt()) },
                        valueText = "${state.galleryGridColumns} cols"
                    )
                }
            }

            // Quick studio shortcuts row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FdChip(
                    label = "Pick Photo",
                    selected = false,
                    onClick = { pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.testTag("fd_gallery_photo_picker_chip")
                )
                FdChip(
                    label = "Templates (14)",
                    selected = false,
                    onClick = { viewModel.navigateTo(FlagsDesignDestination.PROJECTS_TEMPLATES) },
                    modifier = Modifier.testTag("fd_gallery_templates_chip")
                )
                FdChip(
                    label = "Multi-Select",
                    selected = state.multiSelectMode,
                    onClick = { viewModel.toggleMultiSelectMode() }
                )
                if (state.activeProject.layers.isNotEmpty() || state.activeProject.background.imageUri != null) {
                    FdChip(
                        label = "Return to Editor",
                        selected = true,
                        onClick = { viewModel.navigateTo(FlagsDesignDestination.EDITOR) },
                        modifier = Modifier.testTag("fd_gallery_return_editor_chip")
                    )
                }
            }

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FdGalleryFilter.entries.forEach { f ->
                    FdChip(
                        label = f.label,
                        selected = state.galleryFilter == f,
                        onClick = { viewModel.setGalleryFilter(f) },
                        modifier = Modifier.testTag("fd_filter_${f.name.lowercase()}")
                    )
                }
            }

            // Folder picker chips when Albums/Folders filter active
            if ((state.galleryFilter == FdGalleryFilter.ALBUMS || state.galleryFilter == FdGalleryFilter.FOLDERS) && state.availableFolders.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FdChip("All Folders", state.selectedFolder == null, { viewModel.selectFolder(null) })
                    state.availableFolders.forEach { folder ->
                        FdChip(folder, state.selectedFolder == folder, { viewModel.selectFolder(folder) })
                    }
                }
            }

            // Permission Banner for MediaStore auto-discovery
            if (state.permissionState != GalleryPermissionState.GRANTED_FULL) {
                TelegramGroupedContainer(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SolarIcon(SolarBoldIcons.Image, contentDescription = null, tint = theme.accent, size = 22.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (state.permissionState == GalleryPermissionState.GRANTED_PARTIAL) "Partial photo access active" else "Allow photo access",
                                color = theme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Auto-discover device albums, or use Pick Photo without permission.",
                                color = theme.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Button(
                            onClick = { permissionLauncher.launch(FlagsDesignGalleryRepository.requiredPermissions()) },
                            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                            modifier = Modifier.testTag("fd_gallery_grant_permission_button")
                        ) { Text(if (state.permissionState == GalleryPermissionState.GRANTED_PARTIAL) "Manage" else "Allow") }
                    }
                }
            }

            // Masonry Photo Grid
            if (state.isLoadingGallery) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.accent)
                }
            } else if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    TelegramGroupedContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SolarIcon(SolarBoldIcons.Image, contentDescription = null, tint = theme.textTertiary, size = 36.dp)
                            Text("No photos in this view", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                "Pick any photo from your device or start with a blank canvas or editable Flags template.",
                                color = theme.textSecondary,
                                fontSize = 12.5.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                    Text("Pick Photo")
                                }
                                Button(
                                    onClick = { viewModel.navigateTo(FlagsDesignDestination.PROJECTS_TEMPLATES) },
                                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent)
                                ) {
                                    Text("Browse Templates")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(state.galleryGridColumns),
                    modifier = Modifier.fillMaxSize().testTag("fd_gallery_masonry_grid"),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 92.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalItemSpacing = 8.dp
                ) {
                    items(filtered, key = { it.id }) { photo ->
                        val isFav = photo.uri in state.prefs.favoritePhotoUris
                        val isSelected = photo.uri in state.multiSelectedUris
                        GalleryMasonryCard(
                            photo = photo,
                            isFavorite = isFav,
                            multiSelectMode = state.multiSelectMode,
                            isSelected = isSelected,
                            onTap = {
                                if (state.multiSelectMode) viewModel.toggleMultiSelectPhoto(photo.uri)
                                else viewModel.openPhotoActions(photo)
                            },
                            onEditPencil = {
                                viewModel.openPhotoAsNewBackground(photo.uri)
                            },
                            onToggleFav = { viewModel.togglePhotoFavorite(photo.uri) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryMasonryCard(
    photo: FdGalleryPhoto,
    isFavorite: Boolean,
    multiSelectMode: Boolean,
    isSelected: Boolean,
    onTap: () -> Unit,
    onEditPencil: () -> Unit,
    onToggleFav: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val aspect = remember(photo.id, photo.width, photo.height) {
        if (photo.width > 0 && photo.height > 0) {
            (photo.width.toFloat() / photo.height.toFloat()).coerceIn(0.62f, 1.45f)
        } else {
            val bucket = (photo.id % 4).toInt()
            listOf(0.75f, 1.0f, 0.85f, 1.2f)[bucket]
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onTap),
        shape = RoundedCornerShape(14.dp),
        color = theme.cardContainerColor(),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 0.5.dp,
            color = if (isSelected) theme.accent else theme.border.copy(alpha = 0.7f)
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(aspect)) {
            AsyncImage(
                model = photo.uri,
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Favorite star top-left
            IconButton(
                onClick = onToggleFav,
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorite photo",
                        tint = if (isFavorite) Color(0xFFFFD54F) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Pencil quick-edit or multi-select check top-right
            if (multiSelectMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) theme.accent else Color.Black.copy(alpha = 0.45f))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        SolarIcon(SolarBoldIcons.Check, contentDescription = "Selected", tint = theme.onAccent, size = 14.dp)
                    }
                }
            } else {
                IconButton(
                    onClick = onEditPencil,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("fd_gallery_pencil_edit_${photo.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        SolarIcon(SolarBoldIcons.Edit, contentDescription = "Edit photo in studio", tint = Color.White, size = 15.dp)
                    }
                }
            }

            // Subtle label pill bottom-left
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = photo.folderName,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
