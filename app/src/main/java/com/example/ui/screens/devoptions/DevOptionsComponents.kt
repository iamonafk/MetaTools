package com.example.ui.screens.devoptions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DevCard(
    modifier: Modifier = Modifier,
    paddingDp: Int = 14,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cardRadius))
            .background(theme.cardContainerColor())
            .border(1.dp, theme.border, RoundedCornerShape(theme.cardRadius))
            .padding(paddingDp.dp),
        content = content
    )
}

@Composable
fun DevBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = LocalMetaTheme.current.scaledSp(9.5f),
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun DevSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                color = theme.textTertiary,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = theme.letterSpacing
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(11f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun DevStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    valueColor: Color? = null
) {
    val theme = LocalMetaTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(theme.cardHover)
            .border(1.dp, theme.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = theme.textTertiary,
            fontSize = theme.scaledSp(10f),
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = valueColor ?: theme.textPrimary,
            fontFamily = FontFamily.Monospace,
            fontSize = theme.scaledSp(13.5f),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!sub.isNullOrBlank()) {
            Text(
                text = sub,
                color = theme.textSecondary,
                fontSize = theme.scaledSp(9.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DevKeyValueRow(
    label: String,
    value: String,
    mono: Boolean = true,
    valueColor: Color? = null
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = theme.textSecondary,
            fontSize = theme.scaledSp(11.5f),
            modifier = Modifier.weight(0.46f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = valueColor ?: theme.textPrimary,
            fontFamily = if (mono) FontFamily.Monospace else theme.fontBody,
            fontSize = theme.scaledSp(11.5f),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.54f)
        )
    }
}

@Composable
fun DevPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
    testTag: String? = null
) {
    val theme = LocalMetaTheme.current
    val bg = containerColor ?: theme.accent
    val fg = contentColor ?: Color.Black
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(theme.buttonRadius),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = theme.scaledSp(12f),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DevGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color? = null,
    testTag: String? = null
) {
    val theme = LocalMetaTheme.current
    val fg = tint ?: theme.textPrimary
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(theme.buttonRadius),
        border = androidx.compose.foundation.BorderStroke(1.dp, (tint ?: theme.border).copy(alpha = 0.7f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = fg),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = theme.scaledSp(11.5f),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DevMiniChipRow(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    tagPrefix: String = "dev_chip"
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (key, label) ->
            val selected = key == selectedKey
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (selected) theme.accentContainer else theme.cardHover,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (selected) theme.accent else theme.border
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onSelect(key) }
                    .testTag("${tagPrefix}_$key")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) theme.accent else theme.textSecondary,
                        fontSize = theme.scaledSp(11.5f),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
