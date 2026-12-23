package com.example.ui.components.changelog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMetaTheme
import java.util.Locale

private val CHANGELOG_SWATCH_COLORS: List<Long> = listOf(
    0xFF000000, 0xFF0B0E14, 0xFF0E1018, 0xFF161B22,
    0xFF241B38, 0xFF2B2640, 0xFF1F2937, 0xFF2B3441,
    0xFFFFFFFF, 0xFFE6EDF3, 0xFFCDB4FF, 0xFFD2A8FF,
    0xFF7C4DFF, 0xFF58A6FF, 0xFF3FB950, 0xFF22C55E,
    0xFFD29922, 0xFFE3B341, 0xFFF85149, 0xFFEF4444,
    0xFF9AA3B2, 0xFFF3E8FF, 0xFFEDE9FE, 0xFF1E293B
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangelogColorPickerDialog(
    title: String,
    initialColorArgb: Long,
    onDismiss: () -> Unit,
    onColorSelected: (Long) -> Unit
) {
    val theme = LocalMetaTheme.current
    var red by remember(initialColorArgb) { mutableIntStateOf(((initialColorArgb shr 16) and 0xFFL).toInt()) }
    var green by remember(initialColorArgb) { mutableIntStateOf(((initialColorArgb shr 8) and 0xFFL).toInt()) }
    var blue by remember(initialColorArgb) { mutableIntStateOf((initialColorArgb and 0xFFL).toInt()) }
    var alpha by remember(initialColorArgb) {
        val a = ((initialColorArgb shr 24) and 0xFFL).toInt()
        mutableIntStateOf(if (a == 0) 255 else a)
    }

    fun currentArgb(): Long =
        ((alpha.toLong() and 0xFFL) shl 24) or
            ((red.toLong() and 0xFFL) shl 16) or
            ((green.toLong() and 0xFFL) shl 8) or
            (blue.toLong() and 0xFFL)

    var hexDraft by remember(initialColorArgb) {
        mutableStateOf(String.format(Locale.US, "#%06X", (initialColorArgb and 0xFFFFFFL).toInt()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = theme.dialog,
        titleContentColor = theme.textPrimary,
        textContentColor = theme.textSecondary,
        title = {
            Text(text = title, fontFamily = theme.fontHeading, fontWeight = FontWeight.Bold, fontSize = theme.scaledSp(15f))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Live color preview bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(currentArgb()))
                        .border(1.dp, theme.border, RoundedCornerShape(8.dp)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val luminance = (0.299 * red + 0.587 * green + 0.114 * blue) / 255.0
                    Text(
                        text = String.format(Locale.US, "#%06X", (currentArgb() and 0xFFFFFFL).toInt()),
                        color = if (luminance > 0.55) Color.Black else Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = theme.scaledSp(12f)
                    )
                }

                // Hex input
                OutlinedTextField(
                    value = hexDraft,
                    onValueChange = { input ->
                        hexDraft = input
                        val cleaned = input.trim().removePrefix("#")
                        if (cleaned.length == 6) {
                            cleaned.toLongOrNull(16)?.let { rgb ->
                                red = ((rgb shr 16) and 0xFFL).toInt()
                                green = ((rgb shr 8) and 0xFFL).toInt()
                                blue = (rgb and 0xFFL).toInt()
                                alpha = 255
                            }
                        }
                    },
                    label = { Text("Hex Color (#RRGGBB)", fontSize = theme.scaledSp(11f)) },
                    singleLine = true,
                    colors = theme.outlinedFieldColors(theme.inputBackground),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("color_picker_hex_input")
                )

                // Preset Swatches
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CHANGELOG_SWATCH_COLORS.forEach { swatch ->
                        val isMatch = (swatch and 0xFFFFFFL) == (currentArgb() and 0xFFFFFFL)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .border(
                                    width = if (isMatch) 2.5.dp else 1.dp,
                                    color = if (isMatch) theme.accent else theme.border,
                                    shape = CircleShape
                                )
                                .clickable {
                                    red = ((swatch shr 16) and 0xFFL).toInt()
                                    green = ((swatch shr 8) and 0xFFL).toInt()
                                    blue = (swatch and 0xFFL).toInt()
                                    alpha = 255
                                    hexDraft = String.format(Locale.US, "#%06X", (swatch and 0xFFFFFFL).toInt())
                                }
                        )
                    }
                }

                // RGB Sliders
                RgbSliderRow("R", red, Color(0xFFEF4444)) {
                    red = it
                    hexDraft = String.format(Locale.US, "#%06X", (currentArgb() and 0xFFFFFFL).toInt())
                }
                RgbSliderRow("G", green, Color(0xFF22C55E)) {
                    green = it
                    hexDraft = String.format(Locale.US, "#%06X", (currentArgb() and 0xFFFFFFL).toInt())
                }
                RgbSliderRow("B", blue, Color(0xFF3B82F6)) {
                    blue = it
                    hexDraft = String.format(Locale.US, "#%06X", (currentArgb() and 0xFFFFFFL).toInt())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onColorSelected(currentArgb()) },
                colors = theme.primaryButtonColors(),
                modifier = Modifier.testTag("color_picker_apply_button")
            ) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = theme.textSecondary)
            }
        }
    )
}

@Composable
private fun RgbSliderRow(
    label: String,
    value: Int,
    trackTint: Color,
    onChange: (Int) -> Unit
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = theme.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = theme.scaledSp(11.5f),
            modifier = Modifier.size(16.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = trackTint, activeTrackColor = trackTint),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toString().padStart(3, ' '),
            color = theme.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = theme.scaledSp(11f)
        )
    }
}
