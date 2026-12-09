package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.AppScreenTarget
import com.example.model.MappingSource
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

@Composable
fun MappingSourceDialog(
    currentSource: MappingSource?,
    hasCustomMapping: Boolean,
    onDismiss: () -> Unit,
    onImportClick: () -> Unit,
    onSwitchToCustom: () -> Unit,
    onRestoreBuiltIn: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val dCfg = theme.config.dialogs
            val borderCol = dCfg.borderColorOverride?.let { androidx.compose.ui.graphics.Color(it) } ?: theme.borderHighlight

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(theme.dialogRadius))
                    .then(
                        if (dCfg.showBorder) {
                            Modifier.border(dCfg.borderWidthDp.coerceIn(0.5f, 3f).dp, borderCol, RoundedCornerShape(theme.dialogRadius))
                        } else Modifier
                    )
                    .testTag("mapping_source_dialog"),
                colors = CardDefaults.cardColors(
                    containerColor = theme.dialog.copy(alpha = dCfg.transparency.coerceIn(0.4f, 1f))
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = dCfg.elevationDp.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(theme.dialogPadding)
                ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = theme.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Mapping Source",
                            color = theme.textPrimary,
                            fontFamily = theme.fontHeading,
                            fontSize = theme.scaledSp(18f),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = theme.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Current Source info card
                if (currentSource != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(theme.cardRadius))
                            .background(theme.background)
                            .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                            .padding(14.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "ACTIVE MAPPING",
                                    color = theme.textTertiary,
                                    fontFamily = theme.fontCategoryHeader,
                                    fontSize = theme.scaledSp(11f),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(theme.accentContainer)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (currentSource.isCustom) "CUSTOM" else "BUILT-IN",
                                        color = theme.accent,
                                        fontFamily = theme.fontButton,
                                        fontSize = theme.scaledSp(10f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = currentSource.name,
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(15f),
                                fontWeight = FontWeight.SemiBold
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row {
                                Text(
                                    text = "${currentSource.totalFlags} universal flags",
                                    color = theme.accent,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(12f),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = " • ${currentSource.totalSubFlags} sub-flags",
                                    color = theme.textSecondary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(12f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = theme.divider)
                Spacer(modifier = Modifier.height(16.dp))

                // Options list
                // 1. Built-in Mapping
                SourceOptionItem(
                    title = "Built-in Mapping",
                    subtitle = "Default Askxtylishh.json bundled in app",
                    icon = Icons.Default.CheckCircle,
                    isSelected = currentSource?.isCustom == false,
                    onClick = {
                        onRestoreBuiltIn()
                        onDismiss()
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // 2. Import Custom Mapping
                SourceOptionItem(
                    title = "Import Custom Mapping",
                    subtitle = "Select a JSON mapping file from device storage",
                    icon = Icons.Default.FileUpload,
                    isSelected = false,
                    onClick = {
                        onImportClick()
                        onDismiss()
                    }
                )

                // 3. Switch Mapping Source (if custom is available and not currently active)
                if (hasCustomMapping && currentSource?.isCustom == false) {
                    Spacer(modifier = Modifier.height(8.dp))
                    SourceOptionItem(
                        title = "Switch to Custom Mapping",
                        subtitle = "Activate previously imported custom mapping",
                        icon = Icons.Default.SwapHoriz,
                        isSelected = false,
                        onClick = {
                            onSwitchToCustom()
                            onDismiss()
                        }
                    )
                }

                // 4. Restore Built-in Mapping (if custom is currently active)
                if (currentSource?.isCustom == true) {
                    Spacer(modifier = Modifier.height(8.dp))
                    SourceOptionItem(
                        title = "Restore Built-in Mapping",
                        subtitle = "Switch back to Askxtylishh.json",
                        icon = Icons.Default.Restore,
                        isSelected = false,
                        onClick = {
                            onRestoreBuiltIn()
                            onDismiss()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(theme.buttonRadius),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = theme.textSecondary
                    ),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(theme.border)
                    )
                ) {
                    Text("Close", fontFamily = theme.fontButton)
                }
            }
        }
        }
    }
}

@Composable
private fun SourceOptionItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val borderColor = if (isSelected) theme.accent else theme.border
    val bg = if (isSelected) theme.cardHover else theme.background

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) theme.accent else theme.textSecondary,
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isSelected) theme.accent else theme.textPrimary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(14f),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11.5f)
            )
        }

        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Active",
                tint = theme.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
