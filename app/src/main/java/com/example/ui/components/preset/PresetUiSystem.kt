package com.example.ui.components.preset

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.theme.LocalAppUiPresetSpec
import com.example.ui.theme.LocalMetaTheme

/**
 * Reusable preset-aware container card:
 * - Preset 2 (Floating): Elevated rounded surface with subtle shadow & crisp border.
 * - Preset 3 (Non-Floating): Strictly flat (0.dp elevation), clean bordered in-layout surface.
 */
@Composable
fun PresetSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accentBorder: Boolean = false,
    padding: Dp = 16.dp,
    tonalContainerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val shape = RoundedCornerShape(spec.cardCornerRadius)
    val bg = tonalContainerColor ?: theme.cardContainerColor()
    val borderColor = if (accentBorder) theme.accent.copy(alpha = if (spec.isFloating) 0.50f else 0.65f) else theme.border
    val elevation = if ((spec.isFloating || spec.usesInstagramGradient) && !theme.config.accessibility.disableDecorativeShadows) spec.cardElevation else 0.dp
    val dotOverlay = if (spec.usesNothingDotMatrix && accentBorder) {
        Modifier.nothingDotMatrixBackground(
            dotColor = theme.textTertiary.copy(alpha = 0.14f),
            spacingDp = 12f,
            radiusDp = 0.9f
        )
    } else Modifier

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = bg,
        shadowElevation = elevation,
        tonalElevation = if (spec.isFloating) 2.dp else 0.dp,
        border = if (accentBorder && spec.usesInstagramGradient) {
            BorderStroke(1.2.dp, PresetThemeDecorations.instagramSubtleBorderBrush(0.65f))
        } else {
            BorderStroke(spec.borderWidth, borderColor)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(dotOverlay)
                .padding(padding),
            content = content
        )
    }
}

/**
 * Consistent section label matching Purple + Indigo typography in Preset 2 & Preset 3.
 */
@Composable
fun PresetSectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title.uppercase(),
                color = theme.accent,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = theme.letterSpacing.takeIf { it.value > 0f } ?: theme.scaledSp(0.8f)
            )
            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(theme.accentContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        color = theme.accent,
                        fontSize = theme.scaledSp(10f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        trailingAction?.invoke()
    }
}

/**
 * Compact stat card used on Home & Profile dashboards.
 */
@Composable
fun PresetStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColor: Color? = null
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val tint = accentColor ?: theme.accent
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(spec.cardCornerRadius),
        color = theme.cardContainerColor(),
        shadowElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) (spec.cardElevation - 1.dp).coerceAtLeast(0.dp) else 0.dp,
        border = BorderStroke(spec.borderWidth, theme.border)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(if (spec.isFloating) 10.dp else 6.dp))
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                color = theme.textPrimary,
                fontFamily = theme.fontHeading,
                fontSize = theme.scaledSp(18f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                color = theme.textSecondary,
                fontFamily = theme.fontBody,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = theme.textTertiary,
                    fontSize = theme.scaledSp(9.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Action row used across Home Quick Actions, Settings, and Profile.
 * Preserves 48.dp+ touch target and adapts cleanly between Floating & Non-Floating.
 */
@Composable
fun PresetActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    accentIconTint: Color? = null,
    testTag: String? = null
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val tint = accentIconTint ?: theme.accent

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(spec.cardCornerRadius),
        color = theme.cardContainerColor(),
        shadowElevation = if (spec.isFloating && !theme.config.accessibility.disableDecorativeShadows) 3.dp else 0.dp,
        border = BorderStroke(spec.borderWidth, theme.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(if (spec.isFloating) 12.dp else 8.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(14f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!badge.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(tint.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badge,
                                color = tint,
                                fontSize = theme.scaledSp(9.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    color = theme.textSecondary,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(11.5f),
                    maxLines = 2,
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

/**
 * Search bar adapting cleanly between Preset 2 (floating pill with subtle shadow)
 * and Preset 3 (strictly flat in-layout search bar).
 */
@Composable
fun PresetSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: () -> Unit = { onQueryChange("") },
    trailingContent: (@Composable () -> Unit)? = null,
    testTag: String? = null
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    val shape = RoundedCornerShape(spec.searchCornerRadius)
    val isFocusedStyle = query.isNotEmpty()
    val elevation = if (spec.floatingSearchBar && !theme.config.accessibility.disableDecorativeShadows) 6.dp else 0.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = shape,
        color = theme.cardContainerColor(),
        shadowElevation = elevation,
        border = BorderStroke(
            width = if (isFocusedStyle) 1.5.dp else spec.borderWidth,
            color = if (isFocusedStyle) theme.accent else theme.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_search),
                contentDescription = "Search",
                tint = if (isFocusedStyle) theme.accent else theme.textSecondary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = theme.textTertiary,
                        fontFamily = theme.fontInput,
                        fontSize = theme.scaledSp(13.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(theme.accent),
                    textStyle = TextStyle(
                        color = theme.textPrimary,
                        fontFamily = theme.fontInput,
                        fontSize = theme.scaledSp(13.5f)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Clear search",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            trailingContent?.invoke()
        }
    }
}

/**
 * Single action item for the Preset 2 Floating Action Menu.
 */
data class FloatingMenuItem(
    val label: String,
    val icon: ImageVector,
    val tint: Color? = null,
    val testTag: String? = null,
    val onClick: () -> Unit
)

/**
 * Material 3 Floating Action Menu exclusively for Preset 2 (Floating UI).
 * Strictly no-op (renders nothing) when Preset 1 or Preset 3 is active.
 */
@Composable
fun FloatingActionMenuFab(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    mainLabel: String,
    items: List<FloatingMenuItem>,
    modifier: Modifier = Modifier,
    mainTestTag: String = "preset2_floating_fab"
) {
    val spec = LocalAppUiPresetSpec.current
    if (!spec.showFabMenus) return

    val theme = LocalMetaTheme.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "fab_rotation"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom) + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom) + scaleOut(targetScale = 0.9f)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = theme.dialog,
                shadowElevation = if (theme.config.accessibility.disableDecorativeShadows) 0.dp else 10.dp,
                border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items.forEach { item ->
                        val col = item.tint ?: theme.textPrimary
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onToggleExpanded()
                                    item.onClick()
                                }
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = col,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = item.label,
                                color = theme.textPrimary,
                                fontFamily = theme.fontButton,
                                fontSize = theme.scaledSp(12.5f),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onToggleExpanded,
            containerColor = theme.accent,
            contentColor = theme.onAccent,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = if (theme.config.accessibility.disableDecorativeShadows) 0.dp else spec.fabElevation,
                pressedElevation = 10.dp
            ),
            shape = RoundedCornerShape(18.dp),
            icon = {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = mainLabel,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(rotation)
                )
            },
            text = {
                Text(
                    text = if (expanded) "Close" else mainLabel,
                    fontFamily = theme.fontButton,
                    fontSize = theme.scaledSp(12.5f),
                    fontWeight = FontWeight.Bold
                )
            },
            modifier = Modifier.testTag(mainTestTag)
        )
    }
}

/**
 * Compact Light / AMOLED Dark quick toggle button shown in App UI Preset settings.
 */
@Composable
fun PresetLightDarkQuickSwitch(
    isLight: Boolean,
    onSelectLight: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(spec.buttonCornerRadius))
            .background(theme.cardHover)
            .border(1.dp, theme.border, RoundedCornerShape(spec.buttonCornerRadius))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ModeSegment(
            label = "AMOLED Dark",
            icon = Icons.Default.DarkMode,
            selected = !isLight,
            onClick = { onSelectLight(false) },
            modifier = Modifier.weight(1f),
            testTag = "preset_mode_amoled_dark"
        )
        ModeSegment(
            label = "Material Light",
            icon = Icons.Default.LightMode,
            selected = isLight,
            onClick = { onSelectLight(true) },
            modifier = Modifier.weight(1f),
            testTag = "preset_mode_light"
        )
    }
}

@Composable
private fun ModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape((spec.buttonCornerRadius - 2.dp).coerceAtLeast(6.dp)),
        color = if (selected) theme.accent else Color.Transparent,
        shadowElevation = if (selected && spec.isFloating) 3.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) theme.onAccent else theme.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) theme.onAccent else theme.textSecondary,
                fontFamily = theme.fontButton,
                fontSize = theme.scaledSp(12f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * Subtle Purple + Indigo brand banner pill for Preset 2 hero headers.
 */
@Composable
fun PresetBrandHeroAccentBar(
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    val spec = LocalAppUiPresetSpec.current
    when {
        spec.usesNothingDotMatrix -> {
            NothingDottedDivider(
                color = theme.textSecondary.copy(alpha = 0.55f),
                dotRadius = 1.2.dp,
                spacing = 6.dp,
                modifier = modifier
            )
        }
        spec.usesInstagramGradient -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(PresetThemeDecorations.instagramBrandBrush())
            )
        }
        else -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(if (spec.isFloating) 4.dp else 2.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(theme.primary, theme.secondary)
                        )
                    )
            )
        }
    }
}
