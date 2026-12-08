package com.example.ui.components.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.theme.ThemeColorMath
import com.example.data.theme.ThemeFeatureDescriptor
import com.example.ui.theme.LocalMetaTheme
import kotlin.math.roundToInt

@Composable
fun ThemeAccordionCategory(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onResetSection: (() -> Unit)? = null,
    testTag: String = "",
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalMetaTheme.current
    val settingsUi = theme.config.settingsUi
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "cat_chev")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .then(
                if (theme.config.cards.showBorder) {
                    Modifier.border(theme.cardBorderWidth, theme.border, RoundedCornerShape(theme.cardRadius))
                } else Modifier
            )
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = if (settingsUi.compactSettingsRows) 10.dp else 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (settingsUi.showCategoryIcons) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(theme.accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = theme.textPrimary,
                    fontFamily = theme.fontHeading,
                    fontSize = theme.scaledSp(settingsUi.itemTitleSizeSp),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(settingsUi.itemSubtitleSizeSp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (settingsUi.showFeatureCountBadges && badgeText.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.background.copy(alpha = 0.7f))
                        .border(1.dp, theme.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = theme.accent,
                        fontFamily = theme.fontFlagCode,
                        fontSize = theme.scaledSp(10.5f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (expanded && onResetSection != null && settingsUi.showResetShortcutPerSection) {
                IconButton(
                    onClick = onResetSection,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Reset $title",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = theme.textSecondary,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(20.dp)
                    .rotate(rotation)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (settingsUi.groupDividersVisible) {
                    HorizontalDivider(color = theme.divider, thickness = 1.dp)
                }
                content()
            }
        }
    }
}

@Composable
fun ThemeToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.background.copy(alpha = 0.45f))
            .border(1.dp, theme.border.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = theme.textPrimary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(13.5f),
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11f)
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = theme.config.controls.switchActiveThumbOverride?.let { Color(it) } ?: theme.background,
                checkedTrackColor = theme.switchTrackActive,
                uncheckedThumbColor = theme.config.controls.switchInactiveThumbOverride?.let { Color(it) } ?: theme.textSecondary,
                uncheckedTrackColor = theme.config.controls.switchInactiveTrackOverride?.let { Color(it) } ?: theme.cardHover
            )
        )
    }
}

@Composable
fun ThemeSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    steps: Int = 0
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.background.copy(alpha = 0.45f))
            .border(1.dp, theme.border.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = theme.textPrimary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(13f),
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                color = theme.accent,
                fontFamily = theme.fontFlagCode,
                fontSize = theme.scaledSp(12f),
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = theme.config.controls.sliderThumbOverride?.let { Color(it) } ?: theme.sliderActive,
                activeTrackColor = theme.sliderActive,
                inactiveTrackColor = theme.border
            )
        )
    }
}

@Composable
fun <T> ThemeChoiceChipsRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            color = theme.textSecondary,
            fontFamily = theme.fontCategoryHeader,
            fontSize = theme.scaledSp(11.5f),
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (key, label) ->
                val active = key == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(theme.config.controls.chipRadiusDp.coerceIn(4, 20).dp))
                        .background(if (active) theme.accentContainer else theme.background.copy(alpha = 0.55f))
                        .border(
                            width = 1.dp,
                            color = if (active) theme.accent else theme.border,
                            shape = RoundedCornerShape(theme.config.controls.chipRadiusDp.coerceIn(4, 20).dp)
                        )
                        .clickable { onSelect(key) }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) theme.accent else theme.textSecondary,
                        fontFamily = theme.fontButton,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun ThemeColorSwatchRow(
    label: String,
    colorArgb: Long,
    onPickClick: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val hex = ThemeColorMath.formatHex(colorArgb)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(theme.background.copy(alpha = 0.45f))
            .border(1.dp, theme.border.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
            .clickable(onClick = onPickClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = theme.textPrimary,
            fontFamily = theme.fontBody,
            fontSize = theme.scaledSp(13f),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = hex,
                color = theme.textSecondary,
                fontFamily = theme.fontFlagCode,
                fontSize = theme.scaledSp(11.5f)
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(colorArgb))
                    .border(1.5.dp, theme.textPrimary.copy(alpha = 0.55f), CircleShape)
            )
        }
    }
}

@Composable
fun ThemeColorPickerDialog(
    title: String,
    initialColorArgb: Long,
    contrastReferenceArgb: Long,
    onDismiss: () -> Unit,
    onColorSelected: (Long) -> Unit
) {
    val theme = LocalMetaTheme.current
    var red by remember(initialColorArgb) { mutableStateOf(((initialColorArgb shr 16) and 0xFF).toFloat()) }
    var green by remember(initialColorArgb) { mutableStateOf(((initialColorArgb shr 8) and 0xFF).toFloat()) }
    var blue by remember(initialColorArgb) { mutableStateOf((initialColorArgb and 0xFF).toFloat()) }

    val previewArgb = (0xFFL shl 24) or
        ((red.roundToInt().coerceIn(0, 255).toLong()) shl 16) or
        ((green.roundToInt().coerceIn(0, 255).toLong()) shl 8) or
        (blue.roundToInt().coerceIn(0, 255).toLong())

    var hexInput by remember(previewArgb) { mutableStateOf(ThemeColorMath.formatHex(previewArgb)) }
    val contrastAudit = remember(previewArgb, contrastReferenceArgb) {
        ThemeColorMath.auditContrast(previewArgb, contrastReferenceArgb)
    }

    val quickSwatches = listOf(
        0xFF000000L, 0xFF121212L, 0xFF1F2937L, 0xFFFFFFFFL, 0xFFE5E7EBL, 0xFFA8A8A8L,
        0xFF00E676L, 0xFF22C55EL, 0xFF38BDF8L, 0xFF60A5FAL, 0xFFA855F7L, 0xFFF43F5EL,
        0xFFFB923CL, 0xFFFACC15L
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.dialogRadius))
                .border(1.dp, theme.borderHighlight, RoundedCornerShape(theme.dialogRadius)),
            colors = CardDefaults.cardColors(containerColor = theme.dialog)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = theme.textSecondary)
                    }
                }

                // Live Preview Swatch & WCAG ratio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(previewArgb))
                        .border(1.dp, theme.border, RoundedCornerShape(10.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sampleTextCol = if (ThemeColorMath.isLightColor(previewArgb)) Color.Black else Color.White
                    Text(
                        text = ThemeColorMath.formatHex(previewArgb),
                        color = sampleTextCol,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = contrastAudit.summary,
                        color = sampleTextCol.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Hex direct entry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.background)
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HEX:", color = theme.textTertiary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            hexInput = raw
                            ThemeColorMath.parseHexColor(raw)?.let { parsed ->
                                red = ((parsed shr 16) and 0xFF).toFloat()
                                green = ((parsed shr 8) and 0xFF).toFloat()
                                blue = (parsed and 0xFF).toFloat()
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = theme.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        ),
                        cursorBrush = SolidColor(theme.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // RGB Sliders
                ThemeSliderRow("Red", "${red.roundToInt()}", red, 0f..255f, { red = it })
                ThemeSliderRow("Green", "${green.roundToInt()}", green, 0f..255f, { green = it })
                ThemeSliderRow("Blue", "${blue.roundToInt()}", blue, 0f..255f, { blue = it })

                // Quick swatches
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickSwatches.forEach { sw ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(sw))
                                .border(
                                    width = if (sw == previewArgb) 2.5.dp else 1.dp,
                                    color = if (sw == previewArgb) theme.accent else theme.borderHighlight,
                                    shape = CircleShape
                                )
                                .clickable {
                                    red = ((sw shr 16) and 0xFF).toFloat()
                                    green = ((sw shr 8) and 0xFF).toFloat()
                                    blue = (sw and 0xFF).toFloat()
                                }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = theme.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onColorSelected(previewArgb) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.buttonBg,
                            contentColor = theme.buttonContent
                        ),
                        shape = RoundedCornerShape(theme.buttonRadius)
                    ) {
                        Text("Use Color", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeSectionSubtleNote(text: String) {
    val theme = LocalMetaTheme.current
    Text(
        text = text,
        color = theme.textTertiary,
        fontFamily = theme.fontBody,
        fontSize = theme.scaledSp(11f)
    )
}

@Composable
fun ThemeSearchMatchedChips(features: List<ThemeFeatureDescriptor>) {
    if (features.isEmpty()) return
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        features.forEach { f ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.accentContainer)
                    .border(1.dp, theme.accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "#${f.globalNumber} ${f.title}",
                    color = theme.accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
