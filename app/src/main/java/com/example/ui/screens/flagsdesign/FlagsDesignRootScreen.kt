package com.example.ui.screens.flagsdesign

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.model.FdGalleryPhoto
import com.example.ui.components.telegram.TelegramGroupedContainer
import com.example.ui.components.telegram.TelegramNavigationRow
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.FlagsDesignDestination
import com.example.viewmodel.FlagsDesignViewModel
import java.util.Locale

/**
 * Root container for MetaTools Flags Design Studio inside the Tools tab.
 * Handles destination routing with Android BackHandler, snackbar feedback,
 * and the Pinterest-style Photo Action Bottom Sheet (Set as Background, Add as Overlay,
 * Edit Photo [pencil], Crop, Replace Layer, View Image Info).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlagsDesignRootScreen(
    onBack: () -> Unit,
    vm: FlagsDesignViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val theme = LocalMetaTheme.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showPhotoInfoDialog by remember { mutableStateOf<FdGalleryPhoto?>(null) }

    LaunchedEffect(state.statusToast) {
        val msg = state.statusToast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.consumeToast()
    }

    BackHandler {
        when {
            state.fullScreenPreview -> vm.toggleFullScreenPreview(false)
            state.eyedropperMode -> vm.toggleEyedropperMode(false)
            state.pickedActionPhoto != null -> vm.openPhotoActions(null)
            state.destination == FlagsDesignDestination.EXPORT -> vm.navigateTo(FlagsDesignDestination.EDITOR)
            state.destination == FlagsDesignDestination.PROJECTS_TEMPLATES -> vm.navigateTo(FlagsDesignDestination.GALLERY)
            state.destination == FlagsDesignDestination.EDITOR -> vm.navigateTo(FlagsDesignDestination.GALLERY)
            else -> onBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(theme.background)) {
        when (state.destination) {
            FlagsDesignDestination.GALLERY -> FlagsDesignGalleryScreen(
                state = state,
                viewModel = vm,
                onExitModule = onBack
            )
            FlagsDesignDestination.EDITOR -> FlagsDesignEditorScreen(
                state = state,
                viewModel = vm,
                onBack = { vm.navigateTo(FlagsDesignDestination.GALLERY) }
            )
            FlagsDesignDestination.PROJECTS_TEMPLATES -> FlagsDesignProjectsTemplatesScreen(
                state = state,
                viewModel = vm,
                onBack = { vm.navigateTo(FlagsDesignDestination.GALLERY) }
            )
            FlagsDesignDestination.EXPORT -> FlagsDesignExportScreen(
                state = state,
                viewModel = vm,
                onBack = { vm.navigateTo(FlagsDesignDestination.EDITOR) }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        )
    }

    // Photo Selection Action Sheet
    state.pickedActionPhoto?.let { photo ->
        ModalBottomSheet(
            onDismissRequest = { vm.openPhotoActions(null) },
            containerColor = theme.dialog
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = photo.uri,
                        contentDescription = photo.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(photo.displayName, color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                        Text(
                            "${photo.folderName}${if (photo.width > 0) " • ${photo.width}×${photo.height}" else ""}",
                            color = theme.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = { vm.openPhotoAsNewBackground(photo.uri) }, modifier = Modifier.testTag("fd_sheet_pencil_edit")) {
                        SolarIcon(SolarBoldIcons.Edit, contentDescription = "Edit photo", tint = theme.accent, size = 20.dp)
                    }
                }

                TelegramGroupedContainer {
                    TelegramNavigationRow(
                        title = "Edit Photo in Studio",
                        subtitle = "Open full editor with this image as canvas background",
                        icon = SolarBoldIcons.Edit,
                        iconTint = theme.accent,
                        showDivider = true,
                        onClick = { vm.openPhotoAsNewBackground(photo.uri) }
                    )
                    TelegramNavigationRow(
                        title = "Set as Background",
                        subtitle = "Keep current layers and update only the background",
                        icon = SolarBoldIcons.Image,
                        showDivider = true,
                        onClick = { vm.setAsCurrentBackground(photo.uri) }
                    )
                    TelegramNavigationRow(
                        title = "Add as Overlay",
                        subtitle = "Place on top with drag, resize, radius, border & 34 masks",
                        icon = SolarBoldIcons.Plus,
                        showDivider = true,
                        onClick = { vm.addPhotoAsOverlay(photo.uri) }
                    )
                    TelegramNavigationRow(
                        title = "Crop Photo",
                        subtitle = "Open directly in Crop & Transform controls",
                        icon = SolarBoldIcons.Palette,
                        showDivider = true,
                        onClick = { vm.openPhotoAsNewBackground(photo.uri, openCrop = true) }
                    )
                    if (state.selectedLayer != null) {
                        TelegramNavigationRow(
                            title = "Replace Selected Layer",
                            subtitle = "Swap image inside ${state.selectedLayer?.name}",
                            icon = SolarBoldIcons.Refresh,
                            showDivider = true,
                            onClick = { vm.replaceSelectedLayerImage(photo.uri) }
                        )
                    }
                    TelegramNavigationRow(
                        title = "View Image Info",
                        subtitle = "Dimensions, format, folder & file size",
                        icon = SolarBoldIcons.InfoCircle,
                        onClick = {
                            vm.openPhotoActions(null)
                            showPhotoInfoDialog = photo
                        }
                    )
                }
            }
        }
    }

    showPhotoInfoDialog?.let { info ->
        AlertDialog(
            onDismissRequest = { showPhotoInfoDialog = null },
            title = { Text("Image Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${info.displayName}", fontSize = 13.sp)
                    Text("Folder: ${info.folderName}", fontSize = 13.sp)
                    Text("Resolution: ${if (info.width > 0) "${info.width} × ${info.height} px" else "Unknown"}", fontSize = 13.sp)
                    Text("MIME Type: ${info.mimeType}", fontSize = 13.sp)
                    if (info.sizeBytes > 0) {
                        Text("File Size: ${String.format(Locale.US, "%.2f MB", info.sizeBytes / (1024f * 1024f))}", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoInfoDialog = null }) { Text("Close") }
            }
        )
    }
}
