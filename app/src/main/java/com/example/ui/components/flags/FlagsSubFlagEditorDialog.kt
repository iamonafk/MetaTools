package com.example.ui.components.flags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.FlagsStudioEngine
import com.example.model.*
import com.example.ui.theme.LocalMetaTheme
import com.example.ui.theme.ScreenThemeScope

@Composable
fun FlagsSubFlagEditorDialog(
    universalFlag: UniversalFlag,
    subState: SubFlagRuntimeState,
    historyEntries: List<FlagsHistoryEntry>,
    onDismiss: () -> Unit,
    onSave: (StudioParamDataType, String) -> String?,
    onReset: () -> Unit,
    onCopyText: (String, String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ScreenThemeScope(AppScreenTarget.DIALOGS) {
            val theme = LocalMetaTheme.current
            val editableTypes = remember {
                listOf(
                    StudioParamDataType.BOOLEAN,
                    StudioParamDataType.STRING,
                    StudioParamDataType.INTEGER,
                    StudioParamDataType.LONG,
                    StudioParamDataType.FLOAT,
                    StudioParamDataType.DOUBLE,
                    StudioParamDataType.JSON,
                    StudioParamDataType.NULL,
                    StudioParamDataType.UNSET
                )
            }
            var selectedType by remember(subState) {
                mutableStateOf(
                    if (subState.effectiveType == StudioParamDataType.UNSET) StudioParamDataType.BOOLEAN
                    else subState.effectiveType
                )
            }
            var rawInput by remember(subState) {
                mutableStateOf(
                    when (subState.effectiveType) {
                        StudioParamDataType.BOOLEAN -> if (subState.isEnabledOrNull == true) "true" else "false"
                        StudioParamDataType.NULL -> "null"
                        StudioParamDataType.UNSET -> "true"
                        else -> subState.effectiveValue?.rawText ?: ""
                    }
                )
            }

            val validationPair = remember(selectedType, rawInput) {
                FlagsStudioEngine.validateTypedInput(selectedType, rawInput)
            }
            val parsedPreview = validationPair.first
            val validationError = validationPair.second
            var submitError by remember { mutableStateOf<String?>(null) }

            val subHistory = remember(historyEntries, subState.parentCode, subState.subCode) {
                historyEntries.filter {
                    it.universalCode == subState.parentCode && it.subCode == subState.subCode
                }.take(10)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.background.copy(alpha = 0.72f))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(theme.dialogRadius))
                        .background(theme.dialog)
                        .border(1.dp, theme.border, RoundedCornerShape(theme.dialogRadius))
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("subflag_editor_dialog")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Edit Sub-Flag Parameter",
                                color = theme.accent,
                                fontFamily = theme.fontHeading,
                                fontSize = theme.scaledSp(12.5f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = subState.subName,
                                color = theme.textPrimary,
                                fontFamily = theme.fontFlagName,
                                fontSize = theme.scaledSp(15f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${universalFlag.name} • Sub Code: ${subState.subCode}",
                                color = theme.textSecondary,
                                fontFamily = theme.fontFlagCode,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close editor", tint = theme.textPrimary)
                        }
                    }

                    if (subState.isDuplicateWarning) {
                        Spacer(modifier = Modifier.height(6.dp))
                        StatusPill(text = "Warning: Duplicate parameter code in mapping", color = theme.warningColor)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Data Type Selector
                    Text(
                        text = "Data Type",
                        color = theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        editableTypes.forEach { t ->
                            QuickStudioChip(
                                label = t.label,
                                color = if (t == selectedType) theme.accent else theme.textSecondary,
                                onClick = {
                                    selectedType = t
                                    submitError = null
                                    when (t) {
                                        StudioParamDataType.BOOLEAN -> if (rawInput != "true" && rawInput != "false") rawInput = "false"
                                        StudioParamDataType.NULL -> rawInput = "null"
                                        StudioParamDataType.UNSET -> rawInput = ""
                                        StudioParamDataType.INTEGER, StudioParamDataType.LONG -> if (rawInput.toLongOrNull() == null) rawInput = "0"
                                        StudioParamDataType.FLOAT, StudioParamDataType.DOUBLE -> if (rawInput.toDoubleOrNull() == null) rawInput = "0.0"
                                        StudioParamDataType.JSON -> if (!FlagsStudioEngine.isStrictJsonValid(rawInput)) rawInput = "{}"
                                        else -> Unit
                                    }
                                },
                                testTag = "editor_type_${t.name}"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Editor Controls per Type
                    when (selectedType) {
                        StudioParamDataType.BOOLEAN -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.card)
                                    .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (rawInput.equals("true", true)) "Boolean: true (Enabled)" else "Boolean: false (Disabled)",
                                    color = theme.textPrimary,
                                    fontFamily = theme.fontFlagCode,
                                    fontWeight = FontWeight.Bold
                                )
                                Switch(
                                    checked = rawInput.equals("true", true),
                                    onCheckedChange = { rawInput = if (it) "true" else "false" },
                                    colors = theme.switchColors()
                                )
                            }
                        }
                        StudioParamDataType.NULL -> {
                            Text(
                                text = "Explicit null value will be saved for ${subState.subCode}.",
                                color = theme.infoColor,
                                fontSize = theme.scaledSp(12f)
                            )
                        }
                        StudioParamDataType.UNSET -> {
                            Text(
                                text = "Removes parameter override and resets to unset baseline state.",
                                color = theme.warningColor,
                                fontSize = theme.scaledSp(12f)
                            )
                        }
                        else -> {
                            OutlinedTextField(
                                value = rawInput,
                                onValueChange = {
                                    rawInput = it
                                    submitError = null
                                },
                                label = { Text("Enter ${selectedType.label} value") },
                                singleLine = selectedType != StudioParamDataType.JSON && selectedType != StudioParamDataType.STRING,
                                minLines = if (selectedType == StudioParamDataType.JSON) 3 else 1,
                                maxLines = if (selectedType == StudioParamDataType.JSON) 7 else 3,
                                colors = theme.outlinedFieldColors(),
                                isError = validationError != null || submitError != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_value_input")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (selectedType == StudioParamDataType.STRING) {
                                    QuickStudioChip("Empty \"\"", theme.textSecondary, { rawInput = "" }, "preset_empty_str")
                                } else if (selectedType == StudioParamDataType.INTEGER || selectedType == StudioParamDataType.LONG) {
                                    QuickStudioChip("0", theme.textSecondary, { rawInput = "0" }, "preset_zero")
                                    QuickStudioChip("1", theme.textSecondary, { rawInput = "1" }, "preset_one")
                                    QuickStudioChip("100", theme.textSecondary, { rawInput = "100" }, "preset_100")
                                } else if (selectedType == StudioParamDataType.JSON) {
                                    QuickStudioChip("{}", theme.textSecondary, { rawInput = "{}" }, "preset_empty_obj")
                                    QuickStudioChip("[]", theme.textSecondary, { rawInput = "[]" }, "preset_empty_arr")
                                }
                            }
                        }
                    }

                    val activeErr = submitError ?: validationError
                    if (!activeErr.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = activeErr,
                            color = theme.errorColor,
                            fontSize = theme.scaledSp(12f),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Before vs After Preview
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.card)
                            .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "Before vs After Preview",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(10.5f),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Original: ${subState.originalValue?.displayValue ?: "Unset"}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontFlagCode,
                            fontSize = theme.scaledSp(11.5f)
                        )
                        Text(
                            text = "Current: ${subState.effectiveValue?.displayValue ?: "Unset"}",
                            color = theme.textSecondary,
                            fontFamily = theme.fontFlagCode,
                            fontSize = theme.scaledSp(11.5f)
                        )
                        Text(
                            text = "After Save: ${parsedPreview?.displayValue ?: "Unset"} [${selectedType.shortTag}]",
                            color = theme.accent,
                            fontFamily = theme.fontFlagCode,
                            fontSize = theme.scaledSp(11.5f),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (subHistory.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Recent Parameter History (${subHistory.size})",
                            color = theme.textTertiary,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold
                        )
                        subHistory.take(3).forEach { h ->
                            Text(
                                text = "• ${h.operation.label}: ${h.previousValueSummary} → ${h.newValueSummary}",
                                color = theme.textSecondary,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCopyText(rawInput, "Copied value") },
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Copy Value", color = theme.textPrimary, fontSize = theme.scaledSp(12f))
                        }
                        if (subState.isModified) {
                            OutlinedButton(
                                onClick = {
                                    onReset()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(theme.buttonRadius),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_reset_btn")
                            ) {
                                Text("Reset", color = theme.warningColor, fontSize = theme.scaledSp(12f))
                            }
                        }
                        Button(
                            onClick = {
                                val err = onSave(selectedType, rawInput)
                                if (err != null) submitError = err else onDismiss()
                            },
                            enabled = validationError == null,
                            colors = theme.primaryButtonColors(),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("editor_save_btn")
                        ) {
                            Text("Save", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
