package com.example.ui.components.telegram

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ui.LocalUiGovernance
import com.example.model.AdvancedToolCategory
import com.example.model.FmCategory
import com.example.model.PdfDocGroup
import com.example.ui.icons.SolarBoldIcons
import com.example.ui.icons.SolarIcon
import com.example.ui.theme.LocalMetaTheme
import java.util.Locale

/**
 * Unified Telegram-inspired section label placed subtly above grouped containers.
 */
@Composable
fun TelegramSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = theme.accent,
            fontFamily = theme.fontCategoryHeader,
            fontSize = theme.scaledSp(12.5f),
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingActionLabel != null && onTrailingAction != null) {
            Text(
                text = trailingActionLabel,
                color = theme.textSecondary,
                fontFamily = theme.fontButton,
                fontSize = theme.scaledSp(12f),
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onTrailingAction)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Continuous rounded grouped container matching Telegram's signature settings & list look:
 * - Outer top/bottom corners smoothly rounded using the active corner preset
 * - Internal rows remain flat with subtle inset dividers (zero nested floating boxes)
 */
@Composable
fun TelegramGroupedContainer(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalMetaTheme.current
    val gov = LocalUiGovernance.current
    val radius = cornerRadius ?: gov.cornerPreset.radiusDp.dp
    val bg = containerColor ?: theme.cardContainerColor()
    val borderStroke = if (theme.isLightSurface) {
        BorderStroke(0.6.dp, theme.border.copy(alpha = 0.85f))
    } else {
        BorderStroke(0.5.dp, theme.border.copy(alpha = 0.65f))
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        color = bg,
        border = borderStroke,
        shadowElevation = if (theme.isLightSurface && !theme.config.accessibility.disableDecorativeShadows) 1.dp else 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/**
 * Inset hairline divider aligned under the row text (after leading icon slot).
 */
@Composable
fun TelegramRowDivider(startInset: Dp = 58.dp) {
    val theme = LocalMetaTheme.current
    HorizontalDivider(
        modifier = Modifier.padding(start = startInset),
        thickness = 0.6.dp,
        color = theme.divider.copy(alpha = if (theme.isLightSurface) 0.9f else 0.72f)
    )
}

/**
 * Standardized Telegram-inspired row inside [TelegramGroupedContainer].
 * Supports icons with subtle tinted badges, title, optional subtitle, status badge,
 * trailing widget (chevron/switch/checkmark/value), enabled/disabled visual states, and ripple.
 */
@Composable
fun TelegramGroupedRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    iconBadgeColor: Color? = null,
    subtitle: String? = null,
    valueText: String? = null,
    badgeText: String? = null,
    badgeColor: Color? = null,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    testTag: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    val gov = LocalUiGovernance.current
    val resolvedIconTint = iconTint ?: theme.accent
    val iconSize = (20f * gov.iconSizeScale).coerceIn(17f, 24f).dp
    val minHeight = gov.cardDensity.rowHeightDp.dp.coerceAtLeast(48.dp)
    val vPad = gov.cardDensity.verticalPaddingDp.dp

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .alpha(if (enabled) 1f else 0.50f)
                .then(
                    if (testTag != null) Modifier.testTag(testTag) else Modifier
                )
                .then(
                    if (onClick != null && enabled) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else Modifier
                )
                .padding(horizontal = 14.dp, vertical = vPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(iconBadgeColor ?: resolvedIconTint.copy(alpha = if (theme.isLightSurface) 0.12f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    SolarIcon(
                        icon = icon,
                        contentDescription = null,
                        tint = resolvedIconTint,
                        size = iconSize
                    )
                }
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        color = theme.textPrimary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(14.5f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeText.isNullOrBlank()) {
                        val c = badgeColor ?: theme.accent
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(c.copy(alpha = 0.15f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = badgeText,
                                color = c,
                                fontSize = theme.scaledSp(9.5f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        lineHeight = theme.scaledSp(15.5f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!valueText.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = valueText,
                    color = theme.textSecondary,
                    fontSize = theme.scaledSp(12.5f),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
        if (showDivider) {
            TelegramRowDivider(startInset = if (icon != null) 58.dp else 14.dp)
        }
    }
}

@Composable
fun TelegramNavigationRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueText: String? = null,
    badgeText: String? = null,
    badgeColor: Color? = null,
    iconTint: Color? = null,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    testTag: String? = null
) {
    val theme = LocalMetaTheme.current
    TelegramGroupedRow(
        title = title,
        subtitle = subtitle,
        valueText = valueText,
        badgeText = badgeText,
        badgeColor = badgeColor,
        icon = icon,
        iconTint = iconTint,
        enabled = enabled,
        showDivider = showDivider,
        testTag = testTag,
        onClick = onClick,
        modifier = modifier,
        trailing = {
            SolarIcon(
                icon = SolarBoldIcons.ChevronRight,
                contentDescription = null,
                tint = theme.textTertiary,
                size = 17.dp
            )
        }
    )
}

@Composable
fun TelegramSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeColor: Color? = null,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    testTag: String? = null
) {
    val theme = LocalMetaTheme.current
    TelegramGroupedRow(
        title = title,
        subtitle = subtitle,
        badgeText = badgeText,
        badgeColor = badgeColor,
        icon = icon,
        iconTint = iconTint,
        enabled = enabled,
        showDivider = showDivider,
        testTag = testTag,
        onClick = if (enabled) ({ onCheckedChange(!checked) }) else null,
        modifier = modifier,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = if (enabled) onCheckedChange else null,
                enabled = enabled,
                colors = theme.switchColors()
            )
        }
    )
}

@Composable
fun TelegramSelectionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    showDivider: Boolean = false,
    testTag: String? = null
) {
    val theme = LocalMetaTheme.current
    TelegramGroupedRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconTint = if (selected) theme.accent else iconTint,
        enabled = enabled,
        showDivider = showDivider,
        testTag = testTag,
        onClick = onClick,
        modifier = modifier,
        trailing = if (selected) {
            {
                SolarIcon(
                    icon = SolarBoldIcons.Check,
                    contentDescription = "Selected",
                    tint = theme.accent,
                    size = 18.dp
                )
            }
        } else null
    )
}

/**
 * Compact dashboard statistics tile adhering to the unified Telegram surface system.
 */
@Composable
fun TelegramStatTile(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val theme = LocalMetaTheme.current
    val gov = LocalUiGovernance.current
    val c = accentColor ?: theme.accent
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(gov.cornerPreset.radiusDp.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(gov.cornerPreset.radiusDp.dp),
        color = theme.cardContainerColor(),
        border = BorderStroke(0.6.dp, theme.border.copy(alpha = 0.7f)),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                SolarIcon(icon = icon, contentDescription = null, tint = c, size = 16.dp)
            }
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
                fontSize = theme.scaledSp(11.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact anchored Telegram-style popup menu.
 * Limits initial visible height to ~6–7 rows while enabling smooth internal vertical scrolling
 * for all remaining actions so popups never take over the entire screen.
 */
@Composable
fun TelegramCompactPopupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 244.dp,
    maxHeight: Dp = 324.dp, // ~6.5–7 compact rows visible before internal scrolling
    content: @Composable ColumnScope.() -> Unit
) {
    val theme = LocalMetaTheme.current
    val gov = LocalUiGovernance.current
    val shape = RoundedCornerShape(gov.cornerPreset.radiusDp.coerceIn(12, 18).dp)

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = theme.dialog,
        border = BorderStroke(0.7.dp, theme.border),
        shadowElevation = if (theme.isLightSurface) 6.dp else 10.dp,
        modifier = modifier
            .width(width)
            .heightIn(max = maxHeight)
            .testTag("telegram_compact_popup_menu")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            content = content
        )
    }
}

@Composable
fun TelegramPopupMenuItem(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    isDestructive: Boolean = false,
    highlightAccent: Boolean = false
) {
    val theme = LocalMetaTheme.current
    val contentColor = when {
        isDestructive -> theme.errorColor
        highlightAccent -> theme.accent
        tint != null -> tint
        else -> theme.textPrimary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SolarIcon(
            icon = icon,
            contentDescription = null,
            tint = if (tint != null && !isDestructive) tint else contentColor,
            size = 19.dp
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            color = contentColor,
            fontFamily = theme.fontBody,
            fontSize = theme.scaledSp(13.5f),
            fontWeight = if (highlightAccent || isDestructive) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun TelegramPopupDivider() {
    val theme = LocalMetaTheme.current
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 3.dp),
        thickness = 0.6.dp,
        color = theme.divider.copy(alpha = 0.8f)
    )
}

/**
 * Consistent Solar Bold iconography mapping for every MetaTools category family.
 * Never touches the 8 protected primary icons (Search, Direct, Settings, Files, Home, Flags, Tools, Profile).
 */
object SolarCategoryIconMapper {

    fun forFlagCategory(name: String): ImageVector {
        val n = name.lowercase(Locale.ROOT)
        return when {
            n.contains("all") -> SolarBoldIcons.Layers
            n.contains("reel") || n.contains("video") || n.contains("clip") -> SolarBoldIcons.Video
            n.contains("story") || n.contains("stories") || n.contains("camera") -> SolarBoldIcons.Image
            n.contains("direct") || n.contains("dm") || n.contains("chat") || n.contains("messag") -> SolarBoldIcons.Share
            n.contains("audio") || n.contains("music") || n.contains("sound") || n.contains("voice") -> SolarBoldIcons.Music
            n.contains("feed") || n.contains("home") || n.contains("timeline") -> SolarBoldIcons.ListRows
            n.contains("search") || n.contains("explore") || n.contains("discover") -> SolarBoldIcons.Compass
            n.contains("notif") || n.contains("alert") -> SolarBoldIcons.Bell
            n.contains("privacy") || n.contains("security") || n.contains("lock") || n.contains("auth") -> SolarBoldIcons.ShieldCheck
            n.contains("profile") || n.contains("user") || n.contains("account") -> SolarBoldIcons.User
            n.contains("ui") || n.contains("theme") || n.contains("color") || n.contains("design") -> SolarBoldIcons.Palette
            n.contains("perf") || n.contains("speed") || n.contains("cache") || n.contains("battery") -> SolarBoldIcons.Zap
            n.contains("backup") || n.contains("save") || n.contains("export") -> SolarBoldIcons.Backup
            n.contains("upload") || n.contains("media") || n.contains("photo") -> SolarBoldIcons.Upload
            n.contains("download") -> SolarBoldIcons.Download
            n.contains("code") || n.contains("dev") || n.contains("debug") || n.contains("json") -> SolarBoldIcons.CodeBrackets
            n.contains("analytic") || n.contains("stat") || n.contains("log") -> SolarBoldIcons.ChartBar
            else -> SolarBoldIcons.Flag
        }
    }

    fun forAdvancedToolCategory(category: AdvancedToolCategory): ImageVector = when (category) {
        AdvancedToolCategory.METACONFIG_FLAGS -> SolarBoldIcons.Flag
        AdvancedToolCategory.BACKUP_FILES -> SolarBoldIcons.Backup
        AdvancedToolCategory.JSON_DEV -> SolarBoldIcons.CodeBrackets
        AdvancedToolCategory.INSTAGRAM_RESEARCH -> SolarBoldIcons.Compass
        AdvancedToolCategory.PRODUCTIVITY -> SolarBoldIcons.Sparkle
        AdvancedToolCategory.ANDROID_SYSTEM -> SolarBoldIcons.ApkBox
        AdvancedToolCategory.DIRECT_METATOOLS -> SolarBoldIcons.Share
    }

    fun forPdfCategory(category: PdfDocGroup): ImageVector = when (category) {
        PdfDocGroup.VIEW_EDIT -> SolarBoldIcons.Pdf
        PdfDocGroup.CONVERT -> SolarBoldIcons.Refresh
        PdfDocGroup.ORGANIZE_OPTIMIZE -> SolarBoldIcons.Layers
        PdfDocGroup.SECURITY_SIGN -> SolarBoldIcons.ShieldCheck
        PdfDocGroup.EXTRACT_OCR -> SolarBoldIcons.Document
        PdfDocGroup.DOCS_MANAGE -> SolarBoldIcons.FolderBold
    }

    fun forFileCategory(category: FmCategory): ImageVector = when (category) {
        FmCategory.ALL -> SolarBoldIcons.Layers
        FmCategory.RECENT -> SolarBoldIcons.Clock
        FmCategory.DOWNLOADS -> SolarBoldIcons.Download
        FmCategory.DOCUMENTS -> SolarBoldIcons.Document
        FmCategory.IMAGES -> SolarBoldIcons.Image
        FmCategory.VIDEOS -> SolarBoldIcons.Video
        FmCategory.AUDIO -> SolarBoldIcons.Music
        FmCategory.ARCHIVES -> SolarBoldIcons.Archive
        FmCategory.APK -> SolarBoldIcons.ApkBox
        FmCategory.BACKUPS -> SolarBoldIcons.Backup
        FmCategory.JSON -> SolarBoldIcons.CodeBrackets
        FmCategory.XML -> SolarBoldIcons.CodeBrackets
        FmCategory.TEXT -> SolarBoldIcons.Document
        FmCategory.PDF -> SolarBoldIcons.Pdf
        FmCategory.OFFICE -> SolarBoldIcons.DocumentAdd
        FmCategory.CODE -> SolarBoldIcons.CodeBrackets
        FmCategory.OTHER -> SolarBoldIcons.Document
    }
}
