package com.example.ui.components.flags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ProvenanceClearAction {
    CLEAR_SELECTED,
    CLEAR_SESSION,
    CLEAR_ALL
}

@Composable
fun BackupProvenanceManagerDialog(
    sessions: List<BackupImportSession>,
    universalProvenance: Map<String, BackupProvenanceRecord>,
    subProvenance: Map<String, BackupProvenanceRecord>,
    activeSessionFilterId: String?,
    activeFilterMode: FlagsFilterMode,
    selectedUniversalCount: Int,
    onSelectFilterMode: (FlagsFilterMode) -> Unit,
    onSelectSessionFilter: (String?) -> Unit,
    onClearSelectedProvenance: () -> Unit,
    onClearSessionProvenance: (String) -> Unit,
    onClearAllProvenance: () -> Unit,
    onDismiss: () -> Unit
) {
    var pendingClear by remember { mutableStateOf<Pair<ProvenanceClearAction, String?>?>(null) }
    val df = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val backupUniversalsCount = remember(universalProvenance) {
                universalProvenance.values.count { it.enabledByBackup }
            }
            val backupSubsCount = remember(subProvenance) {
                subProvenance.values.count { it.enabledByBackup }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background.copy(alpha = 0.74f))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.88f)
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(14.dp)
                        .testTag("backup_provenance_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Backup Source Indicators",
                                color = theme.textPrimary,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(16f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$backupUniversalsCount Universals • $backupSubsCount Sub-Flags marked BACKUP • ${sessions.size} session(s)",
                                color = theme.infoColor,
                                fontSize = theme.scaledSp(11.5f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close backup manager", tint = theme.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick Provenance Filters
                    Text(
                        text = "PROVENANCE FILTERS",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val provenanceModes = listOf(
                            FlagsFilterMode.ALL,
                            FlagsFilterMode.BACKUP_SOURCE_ONLY,
                            FlagsFilterMode.HIDE_BACKUP_SOURCE,
                            FlagsFilterMode.BACKUP_UNIVERSALS,
                            FlagsFilterMode.BACKUP_SUBFLAGS,
                            FlagsFilterMode.BACKUP_MODIFIED_POST_IMPORT,
                            FlagsFilterMode.BACKUP_UNCHANGED_POST_IMPORT,
                            FlagsFilterMode.BACKUP_DIFFERS_FROM_IMPORTED
                        )
                        provenanceModes.forEach { fm ->
                            QuickStudioChip(
                                label = fm.label,
                                color = if (activeFilterMode == fm) theme.accent else theme.textSecondary,
                                onClick = { onSelectFilterMode(fm) },
                                testTag = "prov_filter_${fm.name}"
                            )
                        }
                    }

                    if (activeSessionFilterId != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activeSess = sessions.firstOrNull { it.sessionId == activeSessionFilterId }
                            StatusPill(
                                text = "Session Filter: ${activeSess?.backupName ?: activeSessionFilterId}",
                                color = theme.infoColor
                            )
                            QuickStudioChip(
                                label = "Clear Session Filter",
                                color = theme.warningColor,
                                onClick = { onSelectSessionFilter(null) },
                                testTag = "prov_clear_session_filter_btn"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "IMPORTED BACKUP SESSIONS (${sessions.size})",
                        color = theme.textTertiary,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (sessions.isEmpty()) {
                            item {
                                Text(
                                    text = "No imported backup sessions tracked yet. Use Flags → Import to load a backup file and mark enabled flags with BACKUP.",
                                    color = theme.textSecondary,
                                    fontSize = theme.scaledSp(12f),
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            items(sessions, key = { it.sessionId }) { session ->
                                val isActive = activeSessionFilterId == session.sessionId
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.card)
                                        .border(
                                            1.dp,
                                            if (isActive) theme.infoColor else theme.border,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = session.backupName,
                                            color = theme.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = theme.scaledSp(12.5f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(text = session.backupFormat.label, color = theme.accent)
                                    }
                                    Text(
                                        text = "${df.format(Date(session.importedAt))} • +${session.enabledUniversalCount}U / +${session.enabledSubFlagCount}S enabled • ${session.disabledUniversalCount + session.disabledSubFlagCount} disabled • ${session.conflictCount} conflicts",
                                        color = theme.textSecondary,
                                        fontSize = theme.scaledSp(11f)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                onSelectSessionFilter(if (isActive) null else session.sessionId)
                                                onDismiss()
                                            },
                                            shape = RoundedCornerShape(theme.buttonRadius),
                                            modifier = Modifier.testTag("prov_filter_session_${session.sessionId}")
                                        ) {
                                            Icon(Icons.Default.FilterAlt, contentDescription = null, tint = theme.infoColor, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (isActive) "Show All" else "Filter by Session", color = theme.infoColor, fontSize = theme.scaledSp(11f))
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                pendingClear = ProvenanceClearAction.CLEAR_SESSION to session.sessionId
                                            },
                                            shape = RoundedCornerShape(theme.buttonRadius),
                                            modifier = Modifier.testTag("prov_clear_session_${session.sessionId}")
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = theme.warningColor, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Clear Indicator", color = theme.warningColor, fontSize = theme.scaledSp(11f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Provenance cleanup footer (never modifies active flag toggle values!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedUniversalCount > 0) {
                            OutlinedButton(
                                onClick = { pendingClear = ProvenanceClearAction.CLEAR_SELECTED to null },
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("prov_clear_selected_btn")
                            ) {
                                Text("Clear Selected ($selectedUniversalCount)", color = theme.warningColor, fontSize = theme.scaledSp(11.5f))
                            }
                        }
                        OutlinedButton(
                            onClick = { pendingClear = ProvenanceClearAction.CLEAR_ALL to null },
                            enabled = backupUniversalsCount > 0 || backupSubsCount > 0 || sessions.isNotEmpty(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("prov_clear_all_btn")
                        ) {
                            Text("Clear All Indicators", color = theme.errorColor, fontSize = theme.scaledSp(11.5f))
                        }
                    }
                }
            }

            pendingClear?.let { (action, sessId) ->
                AlertDialog(
                    onDismissRequest = { pendingClear = null },
                    title = {
                        Text(
                            text = when (action) {
                                ProvenanceClearAction.CLEAR_SELECTED -> "Clear Selected BACKUP Indicators?"
                                ProvenanceClearAction.CLEAR_SESSION -> "Clear Session BACKUP Indicators?"
                                ProvenanceClearAction.CLEAR_ALL -> "Clear All BACKUP Indicators?"
                            }
                        )
                    },
                    text = {
                        Text("Only BACKUP provenance badges and session history metadata will be removed. Active flag ON/OFF states and edited values remain completely untouched.")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                when (action) {
                                    ProvenanceClearAction.CLEAR_SELECTED -> onClearSelectedProvenance()
                                    ProvenanceClearAction.CLEAR_SESSION -> if (sessId != null) onClearSessionProvenance(sessId)
                                    ProvenanceClearAction.CLEAR_ALL -> onClearAllProvenance()
                                }
                                pendingClear = null
                            },
                            modifier = Modifier.testTag("prov_confirm_clear_btn")
                        ) {
                            Text("Clear Indicators")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingClear = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}
