package com.example.ui.icons

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Consistent Solar Bold–style rounded, filled 24dp vector icon registry used across
 * MetaTools File Manager, JSON Viewer Pro, Tools hub, menus, and dialogs.
 *
 * Permanent user-supplied XML assets in res/drawable/ (ic_file_manager.xml, ic_home.xml,
 * ic_flags.xml, ic_tools.xml, ic_profile.xml, ic_search.xml, ic_settings.xml, inbox.xml,
 * inbox_unread.xml) remain preserved and continue to render via painterResource().
 *
 * Note: Because no external Solar Bold XML icon pack was supplied in this project,
 * these vectors provide a unified rounded-solid fallback style matching Solar Bold
 * proportions (24x24 viewport, bold filled silhouettes, soft rounded corners) so the
 * UI never mixes outlined/sharp/unrelated icon styles.
 */
object SolarBoldIcons {

    private fun boldIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = "SolarBold.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private fun ImageVector.Builder.solidPath(
        fillType: PathFillType = PathFillType.EvenOdd,
        block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit
    ) {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineMiter = 4f,
            pathFillType = fillType,
            pathBuilder = block
        )
    }

    // Navigation & Chrome
    val ArrowLeft: ImageVector by lazy {
        boldIcon("ArrowLeft") {
            solidPath {
                moveTo(20f, 11f)
                lineTo(7.83f, 11f)
                lineTo(13.42f, 5.41f)
                curveTo(13.81f, 5.02f, 13.81f, 4.39f, 13.42f, 4f)
                curveTo(13.03f, 3.61f, 12.4f, 3.61f, 12.01f, 4f)
                lineTo(4.71f, 11.29f)
                curveTo(4.32f, 11.68f, 4.32f, 12.32f, 4.71f, 12.71f)
                lineTo(12.01f, 20f)
                curveTo(12.4f, 20.39f, 13.03f, 20.39f, 13.42f, 20f)
                curveTo(13.81f, 19.61f, 13.81f, 18.98f, 13.42f, 18.59f)
                lineTo(7.83f, 13f)
                lineTo(20f, 13f)
                curveTo(20.55f, 13f, 21f, 12.55f, 21f, 12f)
                curveTo(21f, 11.45f, 20.55f, 11f, 20f, 11f)
                close()
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        boldIcon("ArrowRight") {
            solidPath {
                moveTo(4f, 11f)
                lineTo(16.17f, 11f)
                lineTo(10.58f, 5.41f)
                curveTo(10.19f, 5.02f, 10.19f, 4.39f, 10.58f, 4f)
                curveTo(10.97f, 3.61f, 11.6f, 3.61f, 11.99f, 4f)
                lineTo(19.29f, 11.29f)
                curveTo(19.68f, 11.68f, 19.68f, 12.32f, 19.29f, 12.71f)
                lineTo(11.99f, 20f)
                curveTo(11.6f, 20.39f, 10.97f, 20.39f, 10.58f, 20f)
                curveTo(10.19f, 19.61f, 10.19f, 18.98f, 10.58f, 18.59f)
                lineTo(16.17f, 13f)
                lineTo(4f, 13f)
                curveTo(3.45f, 13f, 3f, 12.55f, 3f, 12f)
                curveTo(3f, 11.45f, 3.45f, 11f, 4f, 11f)
                close()
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        boldIcon("ChevronDown") {
            solidPath {
                moveTo(5.29f, 8.71f)
                curveTo(5.68f, 8.32f, 6.32f, 8.32f, 6.71f, 8.71f)
                lineTo(12f, 14f)
                lineTo(17.29f, 8.71f)
                curveTo(17.68f, 8.32f, 18.32f, 8.32f, 18.71f, 8.71f)
                curveTo(19.1f, 9.1f, 19.1f, 9.73f, 18.71f, 10.12f)
                lineTo(12.71f, 16.12f)
                curveTo(12.32f, 16.51f, 11.68f, 16.51f, 11.29f, 16.12f)
                lineTo(5.29f, 10.12f)
                curveTo(4.9f, 9.73f, 4.9f, 9.1f, 5.29f, 8.71f)
                close()
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        boldIcon("ChevronUp") {
            solidPath {
                moveTo(5.29f, 15.29f)
                curveTo(5.68f, 15.68f, 6.32f, 15.68f, 6.71f, 15.29f)
                lineTo(12f, 10f)
                lineTo(17.29f, 15.29f)
                curveTo(17.68f, 15.68f, 18.32f, 15.68f, 18.71f, 15.29f)
                curveTo(19.1f, 14.9f, 19.1f, 14.27f, 18.71f, 13.88f)
                lineTo(12.71f, 7.88f)
                curveTo(12.32f, 7.49f, 11.68f, 7.49f, 11.29f, 7.88f)
                lineTo(5.29f, 13.88f)
                curveTo(4.9f, 14.27f, 4.9f, 14.9f, 5.29f, 15.29f)
                close()
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        boldIcon("ChevronRight") {
            solidPath {
                moveTo(8.71f, 5.29f)
                curveTo(9.1f, 4.9f, 9.73f, 4.9f, 10.12f, 5.29f)
                lineTo(16.12f, 11.29f)
                curveTo(16.51f, 11.68f, 16.51f, 12.32f, 16.12f, 12.71f)
                lineTo(10.12f, 18.71f)
                curveTo(9.73f, 19.1f, 9.1f, 19.1f, 8.71f, 18.71f)
                curveTo(8.32f, 18.32f, 8.32f, 17.68f, 8.71f, 17.29f)
                lineTo(14f, 12f)
                lineTo(8.71f, 6.71f)
                curveTo(8.32f, 6.32f, 8.32f, 5.68f, 8.71f, 5.29f)
                close()
            }
        }
    }

    val Close: ImageVector by lazy {
        boldIcon("Close") {
            solidPath {
                moveTo(6.34f, 4.93f)
                curveTo(5.95f, 4.54f, 5.32f, 4.54f, 4.93f, 4.93f)
                curveTo(4.54f, 5.32f, 4.54f, 5.95f, 4.93f, 6.34f)
                lineTo(10.59f, 12f)
                lineTo(4.93f, 17.66f)
                curveTo(4.54f, 18.05f, 4.54f, 18.68f, 4.93f, 19.07f)
                curveTo(5.32f, 19.46f, 5.95f, 19.46f, 6.34f, 19.07f)
                lineTo(12f, 13.41f)
                lineTo(17.66f, 19.07f)
                curveTo(18.05f, 19.46f, 18.68f, 19.46f, 19.07f, 19.07f)
                curveTo(19.46f, 18.68f, 19.46f, 18.05f, 19.07f, 17.66f)
                lineTo(13.41f, 12f)
                lineTo(19.07f, 6.34f)
                curveTo(19.46f, 5.95f, 19.46f, 5.32f, 19.07f, 4.93f)
                curveTo(18.68f, 4.54f, 18.05f, 4.54f, 17.66f, 4.93f)
                lineTo(12f, 10.59f)
                close()
            }
        }
    }

    val MoreDots: ImageVector by lazy {
        boldIcon("MoreDots") {
            solidPath {
                moveTo(12f, 4f)
                curveTo(13.1f, 4f, 14f, 4.9f, 14f, 6f)
                curveTo(14f, 7.1f, 13.1f, 8f, 12f, 8f)
                curveTo(10.9f, 8f, 10f, 7.1f, 10f, 6f)
                curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f)
                close()
                moveTo(12f, 10f)
                curveTo(13.1f, 10f, 14f, 10.9f, 14f, 12f)
                curveTo(14f, 13.1f, 13.1f, 14f, 12f, 14f)
                curveTo(10.9f, 14f, 10f, 13.1f, 10f, 12f)
                curveTo(10f, 10.9f, 10.9f, 10f, 12f, 10f)
                close()
                moveTo(12f, 16f)
                curveTo(13.1f, 16f, 14f, 16.9f, 14f, 18f)
                curveTo(14f, 19.1f, 13.1f, 20f, 12f, 20f)
                curveTo(10.9f, 20f, 10f, 19.1f, 10f, 18f)
                curveTo(10f, 16.9f, 10.9f, 16f, 12f, 16f)
                close()
            }
        }
    }

    // Folders & Storage
    val FolderBold: ImageVector by lazy {
        boldIcon("FolderBold") {
            solidPath {
                moveTo(2f, 7.5f)
                curveTo(2f, 5.01f, 4.01f, 3f, 6.5f, 3f)
                lineTo(9.1f, 3f)
                curveTo(9.9f, 3f, 10.66f, 3.36f, 11.17f, 3.98f)
                lineTo(12.24f, 5.29f)
                curveTo(12.56f, 5.68f, 13.04f, 5.9f, 13.54f, 5.9f)
                lineTo(17.5f, 5.9f)
                curveTo(19.99f, 5.9f, 22f, 7.91f, 22f, 10.4f)
                lineTo(22f, 16.5f)
                curveTo(22f, 18.99f, 19.99f, 21f, 17.5f, 21f)
                lineTo(6.5f, 21f)
                curveTo(4.01f, 21f, 2f, 18.99f, 2f, 16.5f)
                close()
            }
        }
    }

    val FolderOpen: ImageVector by lazy {
        boldIcon("FolderOpen") {
            solidPath {
                moveTo(2f, 7.5f)
                curveTo(2f, 5.01f, 4.01f, 3f, 6.5f, 3f)
                lineTo(9f, 3f)
                curveTo(9.8f, 3f, 10.56f, 3.35f, 11.08f, 3.96f)
                lineTo(12.1f, 5.15f)
                curveTo(12.43f, 5.53f, 12.91f, 5.75f, 13.41f, 5.75f)
                lineTo(17.5f, 5.75f)
                curveTo(19.4f, 5.75f, 21f, 7.1f, 21.35f, 8.9f)
                lineTo(5.6f, 8.9f)
                curveTo(3.9f, 8.9f, 2.45f, 10.05f, 2f, 11.6f)
                close()
                moveTo(2.4f, 13.5f)
                curveTo(2.65f, 11.9f, 4.03f, 10.7f, 5.65f, 10.7f)
                lineTo(19.2f, 10.7f)
                curveTo(21.15f, 10.7f, 22.58f, 12.53f, 22.1f, 14.42f)
                lineTo(20.9f, 18.8f)
                curveTo(20.52f, 20.1f, 19.33f, 21f, 17.98f, 21f)
                lineTo(5.5f, 21f)
                curveTo(3.6f, 21f, 2.15f, 19.3f, 2.4f, 17.4f)
                close()
            }
        }
    }

    val FolderAdd: ImageVector by lazy {
        boldIcon("FolderAdd") {
            solidPath {
                moveTo(2f, 7.5f)
                curveTo(2f, 5.01f, 4.01f, 3f, 6.5f, 3f)
                lineTo(9.1f, 3f)
                curveTo(9.9f, 3f, 10.66f, 3.36f, 11.17f, 3.98f)
                lineTo(12.24f, 5.29f)
                curveTo(12.56f, 5.68f, 13.04f, 5.9f, 13.54f, 5.9f)
                lineTo(17.5f, 5.9f)
                curveTo(19.99f, 5.9f, 22f, 7.91f, 22f, 10.4f)
                lineTo(22f, 16.5f)
                curveTo(22f, 18.99f, 19.99f, 21f, 17.5f, 21f)
                lineTo(6.5f, 21f)
                curveTo(4.01f, 21f, 2f, 18.99f, 2f, 16.5f)
                close()
                moveTo(12f, 9.75f)
                curveTo(11.45f, 9.75f, 11f, 10.2f, 11f, 10.75f)
                lineTo(11f, 12.5f)
                lineTo(9.25f, 12.5f)
                curveTo(8.7f, 12.5f, 8.25f, 12.95f, 8.25f, 13.5f)
                curveTo(8.25f, 14.05f, 8.7f, 14.5f, 9.25f, 14.5f)
                lineTo(11f, 14.5f)
                lineTo(11f, 16.25f)
                curveTo(11f, 16.8f, 11.45f, 17.25f, 12f, 17.25f)
                curveTo(12.55f, 17.25f, 13f, 16.8f, 13f, 16.25f)
                lineTo(13f, 14.5f)
                lineTo(14.75f, 14.5f)
                curveTo(15.3f, 14.5f, 15.75f, 14.05f, 15.75f, 13.5f)
                curveTo(15.75f, 12.95f, 15.3f, 12.5f, 14.75f, 12.5f)
                lineTo(13f, 12.5f)
                lineTo(13f, 10.75f)
                curveTo(13f, 10.2f, 12.55f, 9.75f, 12f, 9.75f)
                close()
            }
        }
    }

    val Storage: ImageVector by lazy {
        boldIcon("Storage") {
            solidPath {
                moveTo(4f, 6.5f)
                curveTo(4f, 4.57f, 5.57f, 3f, 7.5f, 3f)
                lineTo(16.5f, 3f)
                curveTo(18.43f, 3f, 20f, 4.57f, 20f, 6.5f)
                lineTo(20f, 8.5f)
                curveTo(20f, 10.43f, 18.43f, 12f, 16.5f, 12f)
                lineTo(7.5f, 12f)
                curveTo(5.57f, 12f, 4f, 10.43f, 4f, 8.5f)
                close()
                moveTo(7.5f, 7.5f)
                curveTo(7.5f, 8.33f, 8.17f, 9f, 9f, 9f)
                curveTo(9.83f, 9f, 10.5f, 8.33f, 10.5f, 7.5f)
                curveTo(10.5f, 6.67f, 9.83f, 6f, 9f, 6f)
                curveTo(8.17f, 6f, 7.5f, 6.67f, 7.5f, 7.5f)
                close()
                moveTo(4f, 15.5f)
                curveTo(4f, 14.12f, 5.12f, 13f, 6.5f, 13f)
                lineTo(17.5f, 13f)
                curveTo(18.88f, 13f, 20f, 14.12f, 20f, 15.5f)
                lineTo(20f, 17.5f)
                curveTo(20f, 19.43f, 18.43f, 21f, 16.5f, 21f)
                lineTo(7.5f, 21f)
                curveTo(5.57f, 21f, 4f, 19.43f, 4f, 17.5f)
                close()
                moveTo(7.5f, 17f)
                curveTo(7.5f, 17.83f, 8.17f, 18.5f, 9f, 18.5f)
                curveTo(9.83f, 18.5f, 10.5f, 17.83f, 10.5f, 17f)
                curveTo(10.5f, 16.17f, 9.83f, 15.5f, 9f, 15.5f)
                curveTo(8.17f, 15.5f, 7.5f, 16.17f, 7.5f, 17f)
                close()
            }
        }
    }

    val SdCard: ImageVector by lazy {
        boldIcon("SdCard") {
            solidPath {
                moveTo(9.17f, 2f)
                lineTo(17.5f, 2f)
                curveTo(19.43f, 2f, 21f, 3.57f, 21f, 5.5f)
                lineTo(21f, 18.5f)
                curveTo(21f, 20.43f, 19.43f, 22f, 17.5f, 22f)
                lineTo(6.5f, 22f)
                curveTo(4.57f, 22f, 3f, 20.43f, 3f, 18.5f)
                lineTo(3f, 8.17f)
                curveTo(3f, 7.24f, 3.37f, 6.35f, 4.03f, 5.7f)
                lineTo(6.7f, 3.03f)
                curveTo(7.35f, 2.37f, 8.24f, 2f, 9.17f, 2f)
                close()
                moveTo(9f, 6f)
                lineTo(11f, 6f)
                lineTo(11f, 10f)
                lineTo(9f, 10f)
                close()
                moveTo(13f, 6f)
                lineTo(15f, 6f)
                lineTo(15f, 10f)
                lineTo(13f, 10f)
                close()
                moveTo(17f, 6f)
                lineTo(18.5f, 6f)
                lineTo(18.5f, 10f)
                lineTo(17f, 10f)
                close()
            }
        }
    }

    // Files & Categories
    val Document: ImageVector by lazy {
        boldIcon("Document") {
            solidPath {
                moveTo(6.5f, 2f)
                lineTo(13.5f, 2f)
                curveTo(14.3f, 2f, 15.06f, 2.32f, 15.62f, 2.88f)
                lineTo(19.12f, 6.38f)
                curveTo(19.68f, 6.94f, 20f, 7.7f, 20f, 8.5f)
                lineTo(20f, 18.5f)
                curveTo(20f, 20.43f, 18.43f, 22f, 16.5f, 22f)
                lineTo(6.5f, 22f)
                curveTo(4.57f, 22f, 3f, 20.43f, 3f, 18.5f)
                lineTo(3f, 5.5f)
                curveTo(3f, 3.57f, 4.57f, 2f, 6.5f, 2f)
                close()
                moveTo(7f, 12f)
                lineTo(16f, 12f)
                curveTo(16.55f, 12f, 17f, 12.45f, 17f, 13f)
                curveTo(17f, 13.55f, 16.55f, 14f, 16f, 14f)
                lineTo(7f, 14f)
                curveTo(6.45f, 14f, 6f, 13.55f, 6f, 13f)
                curveTo(6f, 12.45f, 6.45f, 12f, 7f, 12f)
                close()
                moveTo(7f, 16f)
                lineTo(13f, 16f)
                curveTo(13.55f, 16f, 14f, 16.45f, 14f, 17f)
                curveTo(14f, 17.55f, 13.55f, 18f, 13f, 18f)
                lineTo(7f, 18f)
                curveTo(6.45f, 18f, 6f, 17.55f, 6f, 17f)
                curveTo(6f, 16.45f, 6.45f, 16f, 7f, 16f)
                close()
            }
        }
    }

    val DocumentAdd: ImageVector by lazy {
        boldIcon("DocumentAdd") {
            solidPath {
                moveTo(6.5f, 2f)
                lineTo(13.5f, 2f)
                curveTo(14.3f, 2f, 15.06f, 2.32f, 15.62f, 2.88f)
                lineTo(19.12f, 6.38f)
                curveTo(19.68f, 6.94f, 20f, 7.7f, 20f, 8.5f)
                lineTo(20f, 18.5f)
                curveTo(20f, 20.43f, 18.43f, 22f, 16.5f, 22f)
                lineTo(6.5f, 22f)
                curveTo(4.57f, 22f, 3f, 20.43f, 3f, 18.5f)
                lineTo(3f, 5.5f)
                curveTo(3f, 3.57f, 4.57f, 2f, 6.5f, 2f)
                close()
                moveTo(11.5f, 10f)
                curveTo(10.95f, 10f, 10.5f, 10.45f, 10.5f, 11f)
                lineTo(10.5f, 13f)
                lineTo(8.5f, 13f)
                curveTo(7.95f, 13f, 7.5f, 13.45f, 7.5f, 14f)
                curveTo(7.5f, 14.55f, 7.95f, 15f, 8.5f, 15f)
                lineTo(10.5f, 15f)
                lineTo(10.5f, 17f)
                curveTo(10.5f, 17.55f, 10.95f, 18f, 11.5f, 18f)
                curveTo(12.05f, 18f, 12.5f, 17.55f, 12.5f, 17f)
                lineTo(12.5f, 15f)
                lineTo(14.5f, 15f)
                curveTo(15.05f, 15f, 15.5f, 14.55f, 15.5f, 14f)
                curveTo(15.5f, 13.45f, 15.05f, 13f, 14.5f, 13f)
                lineTo(12.5f, 13f)
                lineTo(12.5f, 11f)
                curveTo(12.5f, 10.45f, 12.05f, 10f, 11.5f, 10f)
                close()
            }
        }
    }

    val Pdf: ImageVector by lazy {
        boldIcon("Pdf") {
            solidPath {
                moveTo(6.5f, 2f)
                lineTo(13.5f, 2f)
                curveTo(14.3f, 2f, 15.06f, 2.32f, 15.62f, 2.88f)
                lineTo(19.12f, 6.38f)
                curveTo(19.68f, 6.94f, 20f, 7.7f, 20f, 8.5f)
                lineTo(20f, 18.5f)
                curveTo(20f, 20.43f, 18.43f, 22f, 16.5f, 22f)
                lineTo(6.5f, 22f)
                curveTo(4.57f, 22f, 3f, 20.43f, 3f, 18.5f)
                lineTo(3f, 5.5f)
                curveTo(3f, 3.57f, 4.57f, 2f, 6.5f, 2f)
                close()
                moveTo(7f, 13f)
                lineTo(11f, 13f)
                lineTo(11f, 15f)
                lineTo(9f, 15f)
                lineTo(9f, 18f)
                lineTo(7f, 18f)
                close()
                moveTo(12f, 13f)
                lineTo(16f, 13f)
                curveTo(16.55f, 13f, 17f, 13.45f, 17f, 14f)
                lineTo(17f, 17f)
                curveTo(17f, 17.55f, 16.55f, 18f, 16f, 18f)
                lineTo(12f, 18f)
                close()
                moveTo(14f, 14.8f)
                lineTo(14f, 16.2f)
                lineTo(15.2f, 16.2f)
                lineTo(15.2f, 14.8f)
                close()
            }
        }
    }

    val CodeBrackets: ImageVector by lazy {
        boldIcon("CodeBrackets") {
            solidPath {
                moveTo(7.5f, 4f)
                curveTo(5.84f, 4f, 4.5f, 5.34f, 4.5f, 7f)
                lineTo(4.5f, 9.5f)
                curveTo(4.5f, 10.33f, 3.83f, 11f, 3f, 11f)
                curveTo(2.45f, 11f, 2f, 11.45f, 2f, 12f)
                curveTo(2f, 12.55f, 2.45f, 13f, 3f, 13f)
                curveTo(3.83f, 13f, 4.5f, 13.67f, 4.5f, 14.5f)
                lineTo(4.5f, 17f)
                curveTo(4.5f, 18.66f, 5.84f, 20f, 7.5f, 20f)
                lineTo(8.5f, 20f)
                curveTo(9.05f, 20f, 9.5f, 19.55f, 9.5f, 19f)
                curveTo(9.5f, 18.45f, 9.05f, 18f, 8.5f, 18f)
                lineTo(7.5f, 18f)
                curveTo(6.95f, 18f, 6.5f, 17.55f, 6.5f, 17f)
                lineTo(6.5f, 14.5f)
                curveTo(6.5f, 13.4f, 6f, 12.42f, 5.2f, 12f)
                curveTo(6f, 11.58f, 6.5f, 10.6f, 6.5f, 9.5f)
                lineTo(6.5f, 7f)
                curveTo(6.5f, 6.45f, 6.95f, 6f, 7.5f, 6f)
                lineTo(8.5f, 6f)
                curveTo(9.05f, 6f, 9.5f, 5.55f, 9.5f, 5f)
                curveTo(9.5f, 4.45f, 9.05f, 4f, 8.5f, 4f)
                close()
                moveTo(16.5f, 4f)
                lineTo(15.5f, 4f)
                curveTo(14.95f, 4f, 14.5f, 4.45f, 14.5f, 5f)
                curveTo(14.5f, 5.55f, 14.95f, 6f, 15.5f, 6f)
                lineTo(16.5f, 6f)
                curveTo(17.05f, 6f, 17.5f, 6.45f, 17.5f, 7f)
                lineTo(17.5f, 9.5f)
                curveTo(17.5f, 10.6f, 18f, 11.58f, 18.8f, 12f)
                curveTo(18f, 12.42f, 17.5f, 13.4f, 17.5f, 14.5f)
                lineTo(17.5f, 17f)
                curveTo(17.5f, 17.55f, 17.05f, 18f, 16.5f, 18f)
                lineTo(15.5f, 18f)
                curveTo(14.95f, 18f, 14.5f, 18.45f, 14.5f, 19f)
                curveTo(14.5f, 19.55f, 14.95f, 20f, 15.5f, 20f)
                lineTo(16.5f, 20f)
                curveTo(18.16f, 20f, 19.5f, 18.66f, 19.5f, 17f)
                lineTo(19.5f, 14.5f)
                curveTo(19.5f, 13.67f, 20.17f, 13f, 21f, 13f)
                curveTo(21.55f, 13f, 22f, 12.55f, 22f, 12f)
                curveTo(22f, 11.45f, 21.55f, 11f, 21f, 11f)
                curveTo(20.17f, 11f, 19.5f, 10.33f, 19.5f, 9.5f)
                lineTo(19.5f, 7f)
                curveTo(19.5f, 5.34f, 18.16f, 4f, 16.5f, 4f)
                close()
                moveTo(10.5f, 12f)
                curveTo(10.5f, 11.17f, 11.17f, 10.5f, 12f, 10.5f)
                curveTo(12.83f, 10.5f, 13.5f, 11.17f, 13.5f, 12f)
                curveTo(13.5f, 12.83f, 12.83f, 13.5f, 12f, 13.5f)
                curveTo(11.17f, 13.5f, 10.5f, 12.83f, 10.5f, 12f)
                close()
            }
        }
    }

    val Image: ImageVector by lazy {
        boldIcon("Image") {
            solidPath {
                moveTo(6f, 3f)
                lineTo(18f, 3f)
                curveTo(20.21f, 3f, 22f, 4.79f, 22f, 7f)
                lineTo(22f, 17f)
                curveTo(22f, 19.21f, 20.21f, 21f, 18f, 21f)
                lineTo(6f, 21f)
                curveTo(3.79f, 21f, 2f, 19.21f, 2f, 17f)
                lineTo(2f, 7f)
                curveTo(2f, 4.79f, 3.79f, 3f, 6f, 3f)
                close()
                moveTo(7f, 8.5f)
                curveTo(7f, 9.6f, 7.9f, 10.5f, 9f, 10.5f)
                curveTo(10.1f, 10.5f, 11f, 9.6f, 11f, 8.5f)
                curveTo(11f, 7.4f, 10.1f, 6.5f, 9f, 6.5f)
                curveTo(7.9f, 6.5f, 7f, 7.4f, 7f, 8.5f)
                close()
                moveTo(5f, 17f)
                lineTo(19f, 17f)
                lineTo(14.8f, 11.4f)
                curveTo(14.4f, 10.87f, 13.6f, 10.87f, 13.2f, 11.4f)
                lineTo(10.2f, 15.4f)
                lineTo(8.6f, 13.4f)
                curveTo(8.2f, 12.9f, 7.45f, 12.9f, 7.05f, 13.4f)
                close()
            }
        }
    }

    val Video: ImageVector by lazy {
        boldIcon("Video") {
            solidPath {
                moveTo(5.5f, 4f)
                lineTo(14.5f, 4f)
                curveTo(16.43f, 4f, 18f, 5.57f, 18f, 7.5f)
                lineTo(18f, 8.7f)
                lineTo(20.9f, 6.95f)
                curveTo(21.6f, 6.52f, 22.5f, 7.03f, 22.5f, 7.85f)
                lineTo(22.5f, 16.15f)
                curveTo(22.5f, 16.97f, 21.6f, 17.48f, 20.9f, 17.05f)
                lineTo(18f, 15.3f)
                lineTo(18f, 16.5f)
                curveTo(18f, 18.43f, 16.43f, 20f, 14.5f, 20f)
                lineTo(5.5f, 20f)
                curveTo(3.57f, 20f, 2f, 18.43f, 2f, 16.5f)
                lineTo(2f, 7.5f)
                curveTo(2f, 5.57f, 3.57f, 4f, 5.5f, 4f)
                close()
            }
        }
    }

    val Music: ImageVector by lazy {
        boldIcon("Music") {
            solidPath {
                moveTo(19f, 3f)
                curveTo(19.55f, 3f, 20f, 3.45f, 20f, 4f)
                lineTo(20f, 15.5f)
                curveTo(20f, 17.43f, 18.43f, 19f, 16.5f, 19f)
                curveTo(14.57f, 19f, 13f, 17.43f, 13f, 15.5f)
                curveTo(13f, 13.57f, 14.57f, 12f, 16.5f, 12f)
                curveTo(17.04f, 12f, 17.55f, 12.12f, 18f, 12.34f)
                lineTo(18f, 7.2f)
                lineTo(10f, 8.9f)
                lineTo(10f, 17.5f)
                curveTo(10f, 19.43f, 8.43f, 21f, 6.5f, 21f)
                curveTo(4.57f, 21f, 3f, 19.43f, 3f, 17.5f)
                curveTo(3f, 15.57f, 4.57f, 14f, 6.5f, 14f)
                curveTo(7.04f, 14f, 7.55f, 14.12f, 8f, 14.34f)
                lineTo(8f, 6.2f)
                curveTo(8f, 5.26f, 8.65f, 4.45f, 9.57f, 4.25f)
                lineTo(18.57f, 2.35f)
                curveTo(18.72f, 2.31f, 18.86f, 3f, 19f, 3f)
                close()
            }
        }
    }

    val Archive: ImageVector by lazy {
        boldIcon("Archive") {
            solidPath {
                moveTo(4f, 3f)
                lineTo(20f, 3f)
                curveTo(21.1f, 3f, 22f, 3.9f, 22f, 5f)
                lineTo(22f, 7f)
                curveTo(22f, 8.1f, 21.1f, 9f, 20f, 9f)
                lineTo(4f, 9f)
                curveTo(2.9f, 9f, 2f, 8.1f, 2f, 7f)
                lineTo(2f, 5f)
                curveTo(2f, 3.9f, 2.9f, 3f, 4f, 3f)
                close()
                moveTo(3.5f, 10.5f)
                lineTo(20.5f, 10.5f)
                lineTo(20.5f, 17.5f)
                curveTo(20.5f, 19.43f, 18.93f, 21f, 17f, 21f)
                lineTo(7f, 21f)
                curveTo(5.07f, 21f, 3.5f, 19.43f, 3.5f, 17.5f)
                close()
                moveTo(9.5f, 13.5f)
                curveTo(8.95f, 13.5f, 8.5f, 13.95f, 8.5f, 14.5f)
                curveTo(8.5f, 15.05f, 8.95f, 15.5f, 9.5f, 15.5f)
                lineTo(14.5f, 15.5f)
                curveTo(15.05f, 15.5f, 15.5f, 15.05f, 15.5f, 14.5f)
                curveTo(15.5f, 13.95f, 15.05f, 13.5f, 14.5f, 13.5f)
                close()
            }
        }
    }

    val ApkBox: ImageVector by lazy {
        boldIcon("ApkBox") {
            solidPath {
                moveTo(12f, 2f)
                lineTo(20.5f, 6.5f)
                lineTo(12f, 11f)
                lineTo(3.5f, 6.5f)
                close()
                moveTo(3f, 8.2f)
                lineTo(11.1f, 12.5f)
                lineTo(11.1f, 21.6f)
                lineTo(3f, 17.3f)
                close()
                moveTo(21f, 8.2f)
                lineTo(21f, 17.3f)
                lineTo(12.9f, 21.6f)
                lineTo(12.9f, 12.5f)
                close()
            }
        }
    }

    val Backup: ImageVector by lazy {
        boldIcon("Backup") {
            solidPath {
                moveTo(12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.72f, 21f, 4.14f, 18.01f, 3.22f, 14f)
                curveTo(3.09f, 13.46f, 3.43f, 12.92f, 3.97f, 12.8f)
                curveTo(4.51f, 12.67f, 5.05f, 13.01f, 5.17f, 13.55f)
                curveTo(5.89f, 16.67f, 8.68f, 19f, 12f, 19f)
                curveTo(15.87f, 19f, 19f, 15.87f, 19f, 12f)
                curveTo(19f, 8.13f, 15.87f, 5f, 12f, 5f)
                curveTo(9.84f, 5f, 7.91f, 5.98f, 6.62f, 7.52f)
                lineTo(8.5f, 7.52f)
                curveTo(9.05f, 7.52f, 9.5f, 7.97f, 9.5f, 8.52f)
                curveTo(9.5f, 9.07f, 9.05f, 9.52f, 8.5f, 9.52f)
                lineTo(4f, 9.52f)
                curveTo(3.45f, 9.52f, 3f, 9.07f, 3f, 8.52f)
                lineTo(3f, 4f)
                curveTo(3f, 3.45f, 3.45f, 3f, 4f, 3f)
                curveTo(4.55f, 3f, 5f, 3.45f, 5f, 4f)
                lineTo(5f, 6.2f)
                curveTo(6.65f, 4.24f, 9.18f, 3f, 12f, 3f)
                close()
                moveTo(12f, 7.5f)
                curveTo(12.55f, 7.5f, 13f, 7.95f, 13f, 8.5f)
                lineTo(13f, 11.59f)
                lineTo(15.2f, 13.79f)
                curveTo(15.59f, 14.18f, 15.59f, 14.81f, 15.2f, 15.2f)
                curveTo(14.81f, 15.59f, 14.18f, 15.59f, 13.79f, 15.2f)
                lineTo(11.29f, 12.7f)
                curveTo(11.1f, 12.52f, 11f, 12.26f, 11f, 12f)
                lineTo(11f, 8.5f)
                curveTo(11f, 7.95f, 11.45f, 7.5f, 12f, 7.5f)
                close()
            }
        }
    }

    val Download: ImageVector by lazy {
        boldIcon("Download") {
            solidPath {
                moveTo(12f, 2f)
                curveTo(12.55f, 2f, 13f, 2.45f, 13f, 3f)
                lineTo(13f, 12.59f)
                lineTo(15.79f, 9.79f)
                curveTo(16.18f, 9.4f, 16.82f, 9.4f, 17.21f, 9.79f)
                curveTo(17.6f, 10.18f, 17.6f, 10.82f, 17.21f, 11.21f)
                lineTo(12.71f, 15.71f)
                curveTo(12.32f, 16.1f, 11.68f, 16.1f, 11.29f, 15.71f)
                lineTo(6.79f, 11.21f)
                curveTo(6.4f, 10.82f, 6.4f, 10.18f, 6.79f, 9.79f)
                curveTo(7.18f, 9.4f, 7.82f, 9.4f, 8.21f, 9.79f)
                lineTo(11f, 12.59f)
                lineTo(11f, 3f)
                curveTo(11f, 2.45f, 11.45f, 2f, 12f, 2f)
                close()
                moveTo(4f, 16f)
                curveTo(4.55f, 16f, 5f, 16.45f, 5f, 17f)
                lineTo(5f, 18.5f)
                curveTo(5f, 19.33f, 5.67f, 20f, 6.5f, 20f)
                lineTo(17.5f, 20f)
                curveTo(18.33f, 20f, 19f, 19.33f, 19f, 18.5f)
                lineTo(19f, 17f)
                curveTo(19f, 16.45f, 19.45f, 16f, 20f, 16f)
                curveTo(20.55f, 16f, 21f, 16.45f, 21f, 17f)
                lineTo(21f, 18.5f)
                curveTo(21f, 20.43f, 19.43f, 22f, 17.5f, 22f)
                lineTo(6.5f, 22f)
                curveTo(4.57f, 22f, 3f, 20.43f, 3f, 18.5f)
                lineTo(3f, 17f)
                curveTo(3f, 16.45f, 3.45f, 16f, 4f, 16f)
                close()
            }
        }
    }

    // Actions
    val Search: ImageVector by lazy {
        boldIcon("Search") {
            solidPath {
                moveTo(11f, 3f)
                curveTo(15.42f, 3f, 19f, 6.58f, 19f, 11f)
                curveTo(19f, 12.85f, 18.37f, 14.55f, 17.32f, 15.9f)
                lineTo(20.71f, 19.29f)
                curveTo(21.1f, 19.68f, 21.1f, 20.32f, 20.71f, 20.71f)
                curveTo(20.32f, 21.1f, 19.68f, 21.1f, 19.29f, 20.71f)
                lineTo(15.9f, 17.32f)
                curveTo(14.55f, 18.37f, 12.85f, 19f, 11f, 19f)
                curveTo(6.58f, 19f, 3f, 15.42f, 3f, 11f)
                curveTo(3f, 6.58f, 6.58f, 3f, 11f, 3f)
                close()
                moveTo(11f, 5.5f)
                curveTo(7.96f, 5.5f, 5.5f, 7.96f, 5.5f, 11f)
                curveTo(5.5f, 14.04f, 7.96f, 16.5f, 11f, 16.5f)
                curveTo(14.04f, 16.5f, 16.5f, 14.04f, 16.5f, 11f)
                curveTo(16.5f, 7.96f, 14.04f, 5.5f, 11f, 5.5f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        boldIcon("Refresh") {
            solidPath {
                moveTo(12f, 4f)
                curveTo(14.42f, 4f, 16.59f, 5.07f, 18.06f, 6.76f)
                lineTo(20f, 4.82f)
                lineTo(20f, 10f)
                lineTo(14.82f, 10f)
                lineTo(16.64f, 8.18f)
                curveTo(15.53f, 6.85f, 13.86f, 6f, 12f, 6f)
                curveTo(8.69f, 6f, 6f, 8.69f, 6f, 12f)
                curveTo(6f, 15.31f, 8.69f, 18f, 12f, 18f)
                curveTo(14.61f, 18f, 16.83f, 16.33f, 17.65f, 14f)
                lineTo(19.75f, 14f)
                curveTo(18.87f, 17.45f, 15.73f, 20f, 12f, 20f)
                curveTo(7.58f, 20f, 4f, 16.42f, 4f, 12f)
                curveTo(4f, 7.58f, 7.58f, 4f, 12f, 4f)
                close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        boldIcon("Copy") {
            solidPath {
                moveTo(9f, 3f)
                lineTo(17.5f, 3f)
                curveTo(19.43f, 3f, 21f, 4.57f, 21f, 6.5f)
                lineTo(21f, 15f)
                curveTo(21f, 16.93f, 19.43f, 18.5f, 17.5f, 18.5f)
                lineTo(17f, 18.5f)
                lineTo(17f, 17.5f)
                curveTo(17f, 15.01f, 14.99f, 13f, 12.5f, 13f)
                lineTo(12.5f, 13f)
                lineTo(12.5f, 7.5f)
                curveTo(12.5f, 6.12f, 11.38f, 5f, 10f, 5f)
                lineTo(6.5f, 5f)
                curveTo(6.85f, 3.84f, 7.83f, 3f, 9f, 3f)
                close()
                moveTo(6.5f, 6.5f)
                lineTo(12f, 6.5f)
                curveTo(13.93f, 6.5f, 15.5f, 8.07f, 15.5f, 10f)
                lineTo(15.5f, 17.5f)
                curveTo(15.5f, 19.43f, 13.93f, 21f, 12f, 21f)
                lineTo(6.5f, 21f)
                curveTo(4.57f, 21f, 3f, 19.43f, 3f, 17.5f)
                lineTo(3f, 10f)
                curveTo(3f, 8.07f, 4.57f, 6.5f, 6.5f, 6.5f)
                close()
            }
        }
    }

    val Cut: ImageVector by lazy {
        boldIcon("Cut") {
            solidPath {
                moveTo(7f, 4f)
                curveTo(8.66f, 4f, 10f, 5.34f, 10f, 7f)
                curveTo(10f, 7.89f, 9.61f, 8.69f, 9f, 9.24f)
                lineTo(12f, 11.2f)
                lineTo(19.5f, 5.5f)
                curveTo(20.1f, 5.05f, 20.95f, 5.47f, 20.95f, 6.22f)
                curveTo(20.95f, 6.5f, 20.82f, 6.76f, 20.6f, 6.94f)
                lineTo(13.65f, 12.2f)
                lineTo(20.6f, 17.06f)
                curveTo(20.82f, 17.24f, 20.95f, 17.5f, 20.95f, 17.78f)
                curveTo(20.95f, 18.53f, 20.1f, 18.95f, 19.5f, 18.5f)
                lineTo(12f, 13.2f)
                lineTo(9f, 15.16f)
                curveTo(9.61f, 15.71f, 10f, 16.51f, 10f, 17.4f)
                curveTo(10f, 19.06f, 8.66f, 20.4f, 7f, 20.4f)
                curveTo(5.34f, 20.4f, 4f, 19.06f, 4f, 17.4f)
                curveTo(4f, 15.74f, 5.34f, 14.4f, 7f, 14.4f)
                curveTo(7.37f, 14.4f, 7.72f, 14.47f, 8.05f, 14.59f)
                lineTo(10.6f, 12.2f)
                lineTo(8.05f, 9.81f)
                curveTo(7.72f, 9.93f, 7.37f, 10f, 7f, 10f)
                curveTo(5.34f, 10f, 4f, 8.66f, 4f, 7f)
                curveTo(4f, 5.34f, 5.34f, 4f, 7f, 4f)
                close()
                moveTo(7f, 5.8f)
                curveTo(6.34f, 5.8f, 5.8f, 6.34f, 5.8f, 7f)
                curveTo(5.8f, 7.66f, 6.34f, 8.2f, 7f, 8.2f)
                curveTo(7.66f, 8.2f, 8.2f, 7.66f, 8.2f, 7f)
                curveTo(8.2f, 6.34f, 7.66f, 5.8f, 7f, 5.8f)
                close()
                moveTo(7f, 16.2f)
                curveTo(6.34f, 16.2f, 5.8f, 16.74f, 5.8f, 17.4f)
                curveTo(5.8f, 18.06f, 6.34f, 18.6f, 7f, 18.6f)
                curveTo(7.66f, 18.6f, 8.2f, 18.06f, 8.2f, 17.4f)
                curveTo(8.2f, 16.74f, 7.66f, 16.2f, 7f, 16.2f)
                close()
            }
        }
    }

    val MoveFolder: ImageVector by lazy {
        boldIcon("MoveFolder") {
            solidPath {
                moveTo(2f, 7.5f)
                curveTo(2f, 5.01f, 4.01f, 3f, 6.5f, 3f)
                lineTo(9.1f, 3f)
                curveTo(9.9f, 3f, 10.66f, 3.36f, 11.17f, 3.98f)
                lineTo(12.24f, 5.29f)
                curveTo(12.56f, 5.68f, 13.04f, 5.9f, 13.54f, 5.9f)
                lineTo(17.5f, 5.9f)
                curveTo(19.99f, 5.9f, 22f, 7.91f, 22f, 10.4f)
                lineTo(22f, 16.5f)
                curveTo(22f, 18.99f, 19.99f, 21f, 17.5f, 21f)
                lineTo(6.5f, 21f)
                curveTo(4.01f, 21f, 2f, 18.99f, 2f, 16.5f)
                close()
                moveTo(12.5f, 10.2f)
                lineTo(16.2f, 13.5f)
                lineTo(12.5f, 16.8f)
                lineTo(12.5f, 14.5f)
                lineTo(8f, 14.5f)
                lineTo(8f, 12.5f)
                lineTo(12.5f, 12.5f)
                close()
            }
        }
    }

    val Edit: ImageVector by lazy {
        boldIcon("Edit") {
            solidPath {
                moveTo(15.29f, 3.29f)
                curveTo(16.46f, 2.12f, 18.36f, 2.12f, 19.53f, 3.29f)
                lineTo(20.71f, 4.47f)
                curveTo(21.88f, 5.64f, 21.88f, 7.54f, 20.71f, 8.71f)
                lineTo(10.05f, 19.37f)
                curveTo(9.45f, 19.97f, 8.69f, 20.38f, 7.86f, 20.55f)
                lineTo(4.15f, 21.29f)
                curveTo(3.26f, 21.47f, 2.53f, 20.74f, 2.71f, 19.85f)
                lineTo(3.45f, 16.14f)
                curveTo(3.62f, 15.31f, 4.03f, 14.55f, 4.63f, 13.95f)
                close()
            }
        }
    }

    val Trash: ImageVector by lazy {
        boldIcon("Trash") {
            solidPath {
                moveTo(9.5f, 2.5f)
                lineTo(14.5f, 2.5f)
                curveTo(15.33f, 2.5f, 16f, 3.17f, 16f, 4f)
                lineTo(16f, 5f)
                lineTo(20f, 5f)
                curveTo(20.55f, 5f, 21f, 5.45f, 21f, 6f)
                curveTo(21f, 6.55f, 20.55f, 7f, 20f, 7f)
                lineTo(4f, 7f)
                curveTo(3.45f, 7f, 3f, 6.55f, 3f, 6f)
                curveTo(3f, 5.45f, 3.45f, 5f, 4f, 5f)
                lineTo(8f, 5f)
                lineTo(8f, 4f)
                curveTo(8f, 3.17f, 8.67f, 2.5f, 9.5f, 2.5f)
                close()
                moveTo(5.2f, 8.5f)
                lineTo(18.8f, 8.5f)
                lineTo(18.1f, 18.6f)
                curveTo(17.98f, 20.51f, 16.4f, 22f, 14.48f, 22f)
                lineTo(9.52f, 22f)
                curveTo(7.6f, 22f, 6.02f, 20.51f, 5.9f, 18.6f)
                close()
                moveTo(10f, 11.5f)
                lineTo(10f, 18f)
                lineTo(11.6f, 18f)
                lineTo(11.6f, 11.5f)
                close()
                moveTo(12.4f, 11.5f)
                lineTo(12.4f, 18f)
                lineTo(14f, 18f)
                lineTo(14f, 11.5f)
                close()
            }
        }
    }

    val Restore: ImageVector by lazy {
        boldIcon("Restore") {
            solidPath {
                moveTo(12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
                lineTo(5.2f, 12f)
                curveTo(5.2f, 15.75f, 8.25f, 18.8f, 12f, 18.8f)
                curveTo(15.75f, 18.8f, 18.8f, 15.75f, 18.8f, 12f)
                curveTo(18.8f, 8.25f, 15.75f, 5.2f, 12f, 5.2f)
                curveTo(9.9f, 5.2f, 8.02f, 6.16f, 6.77f, 7.66f)
                lineTo(9.2f, 7.66f)
                lineTo(9.2f, 9.7f)
                lineTo(3.2f, 9.7f)
                lineTo(3.2f, 3.7f)
                lineTo(5.24f, 3.7f)
                lineTo(5.24f, 6.1f)
                curveTo(6.9f, 4.2f, 9.31f, 3f, 12f, 3f)
                close()
            }
        }
    }

    val Share: ImageVector by lazy {
        boldIcon("Share") {
            solidPath {
                moveTo(17.5f, 2.5f)
                curveTo(19.43f, 2.5f, 21f, 4.07f, 21f, 6f)
                curveTo(21f, 7.93f, 19.43f, 9.5f, 17.5f, 9.5f)
                curveTo(16.47f, 9.5f, 15.55f, 9.05f, 14.9f, 8.34f)
                lineTo(9.86f, 11.1f)
                curveTo(9.95f, 11.39f, 10f, 11.69f, 10f, 12f)
                curveTo(10f, 12.31f, 9.95f, 12.61f, 9.86f, 12.9f)
                lineTo(14.9f, 15.66f)
                curveTo(15.55f, 14.95f, 16.47f, 14.5f, 17.5f, 14.5f)
                curveTo(19.43f, 14.5f, 21f, 16.07f, 21f, 18f)
                curveTo(21f, 19.93f, 19.43f, 21.5f, 17.5f, 21.5f)
                curveTo(15.57f, 21.5f, 14f, 19.93f, 14f, 18f)
                curveTo(14f, 17.69f, 14.05f, 17.39f, 14.14f, 17.1f)
                lineTo(9.1f, 14.34f)
                curveTo(8.45f, 15.05f, 7.53f, 15.5f, 6.5f, 15.5f)
                curveTo(4.57f, 15.5f, 3f, 13.93f, 3f, 12f)
                curveTo(3f, 10.07f, 4.57f, 8.5f, 6.5f, 8.5f)
                curveTo(7.53f, 8.5f, 8.45f, 8.95f, 9.1f, 9.66f)
                lineTo(14.14f, 6.9f)
                curveTo(14.05f, 6.61f, 14f, 6.31f, 14f, 6f)
                curveTo(14f, 4.07f, 15.57f, 2.5f, 17.5f, 2.5f)
                close()
            }
        }
    }

    val Star: ImageVector by lazy {
        boldIcon("Star") {
            solidPath {
                moveTo(12f, 2.5f)
                lineTo(14.94f, 8.45f)
                lineTo(21.5f, 9.41f)
                lineTo(16.75f, 14.04f)
                lineTo(17.87f, 20.57f)
                lineTo(12f, 17.48f)
                lineTo(6.13f, 20.57f)
                lineTo(7.25f, 14.04f)
                lineTo(2.5f, 9.41f)
                lineTo(9.06f, 8.45f)
                close()
            }
        }
    }

    val Pin: ImageVector by lazy {
        boldIcon("Pin") {
            solidPath {
                moveTo(9f, 3f)
                lineTo(15f, 3f)
                curveTo(15.55f, 3f, 16f, 3.45f, 16f, 4f)
                curveTo(16f, 4.55f, 15.55f, 5f, 15f, 5f)
                lineTo(14.6f, 5f)
                lineTo(15.5f, 11f)
                lineTo(17.5f, 12.6f)
                curveTo(17.82f, 12.85f, 18f, 13.24f, 18f, 13.65f)
                lineTo(18f, 14.5f)
                curveTo(18f, 15.05f, 17.55f, 15.5f, 17f, 15.5f)
                lineTo(13f, 15.5f)
                lineTo(13f, 21f)
                curveTo(13f, 21.55f, 12.55f, 22f, 12f, 22f)
                curveTo(11.45f, 22f, 11f, 21.55f, 11f, 21f)
                lineTo(11f, 15.5f)
                lineTo(7f, 15.5f)
                curveTo(6.45f, 15.5f, 6f, 15.05f, 6f, 14.5f)
                lineTo(6f, 13.65f)
                curveTo(6f, 13.24f, 6.18f, 12.85f, 6.5f, 12.6f)
                lineTo(8.5f, 11f)
                lineTo(9.4f, 5f)
                lineTo(9f, 5f)
                curveTo(8.45f, 5f, 8f, 4.55f, 8f, 4f)
                curveTo(8f, 3.45f, 8.45f, 3f, 9f, 3f)
                close()
            }
        }
    }

    val InfoCircle: ImageVector by lazy {
        boldIcon("InfoCircle") {
            solidPath {
                moveTo(12f, 2f)
                curveTo(17.52f, 2f, 22f, 6.48f, 22f, 12f)
                curveTo(22f, 17.52f, 17.52f, 22f, 12f, 22f)
                curveTo(6.48f, 22f, 2f, 17.52f, 2f, 12f)
                curveTo(2f, 6.48f, 6.48f, 2f, 12f, 2f)
                close()
                moveTo(12f, 10.25f)
                curveTo(11.45f, 10.25f, 11f, 10.7f, 11f, 11.25f)
                lineTo(11f, 16.5f)
                curveTo(11f, 17.05f, 11.45f, 17.5f, 12f, 17.5f)
                curveTo(12.55f, 17.5f, 13f, 17.05f, 13f, 16.5f)
                lineTo(13f, 11.25f)
                curveTo(13f, 10.7f, 12.55f, 10.25f, 12f, 10.25f)
                close()
                moveTo(12f, 6.5f)
                curveTo(11.31f, 6.5f, 10.75f, 7.06f, 10.75f, 7.75f)
                curveTo(10.75f, 8.44f, 11.31f, 9f, 12f, 9f)
                curveTo(12.69f, 9f, 13.25f, 8.44f, 13.25f, 7.75f)
                curveTo(13.25f, 7.06f, 12.69f, 6.5f, 12f, 6.5f)
                close()
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        boldIcon("ShieldCheck") {
            solidPath {
                moveTo(12f, 2f)
                lineTo(19.5f, 5.2f)
                curveTo(20.1f, 5.45f, 20.5f, 6.04f, 20.5f, 6.7f)
                lineTo(20.5f, 11.6f)
                curveTo(20.5f, 16.4f, 16.95f, 20.55f, 12f, 22f)
                curveTo(7.05f, 20.55f, 3.5f, 16.4f, 3.5f, 11.6f)
                lineTo(3.5f, 6.7f)
                curveTo(3.5f, 6.04f, 3.9f, 5.45f, 4.5f, 5.2f)
                close()
                moveTo(10.8f, 15.6f)
                lineTo(16.2f, 10.2f)
                lineTo(14.8f, 8.8f)
                lineTo(10.8f, 12.8f)
                lineTo(9.1f, 11.1f)
                lineTo(7.7f, 12.5f)
                close()
            }
        }
    }

    val WarningTriangle: ImageVector by lazy {
        boldIcon("WarningTriangle") {
            solidPath {
                moveTo(10.26f, 3.99f)
                curveTo(11.03f, 2.65f, 12.97f, 2.65f, 13.74f, 3.99f)
                lineTo(21.74f, 17.99f)
                curveTo(22.51f, 19.32f, 21.55f, 21f, 20f, 21f)
                lineTo(4f, 21f)
                curveTo(2.45f, 21f, 1.49f, 19.32f, 2.26f, 17.99f)
                close()
                moveTo(12f, 8.5f)
                curveTo(11.45f, 8.5f, 11f, 8.95f, 11f, 9.5f)
                lineTo(11f, 13.5f)
                curveTo(11f, 14.05f, 11.45f, 14.5f, 12f, 14.5f)
                curveTo(12.55f, 14.5f, 13f, 14.05f, 13f, 13.5f)
                lineTo(13f, 9.5f)
                curveTo(13f, 8.95f, 12.55f, 8.5f, 12f, 8.5f)
                close()
                moveTo(12f, 16f)
                curveTo(11.31f, 16f, 10.75f, 16.56f, 10.75f, 17.25f)
                curveTo(10.75f, 17.94f, 11.31f, 18.5f, 12f, 18.5f)
                curveTo(12.69f, 18.5f, 13.25f, 17.94f, 13.25f, 17.25f)
                curveTo(13.25f, 16.56f, 12.69f, 16f, 12f, 16f)
                close()
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        boldIcon("CheckCircle") {
            solidPath {
                moveTo(12f, 2f)
                curveTo(17.52f, 2f, 22f, 6.48f, 22f, 12f)
                curveTo(22f, 17.52f, 17.52f, 22f, 12f, 22f)
                curveTo(6.48f, 22f, 2f, 17.52f, 2f, 12f)
                curveTo(2f, 6.48f, 6.48f, 2f, 12f, 2f)
                close()
                moveTo(10.7f, 15.8f)
                lineTo(16.6f, 9.9f)
                lineTo(15.2f, 8.5f)
                lineTo(10.7f, 13f)
                lineTo(8.8f, 11.1f)
                lineTo(7.4f, 12.5f)
                close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        boldIcon("Lock") {
            solidPath {
                moveTo(12f, 2f)
                curveTo(15.04f, 2f, 17.5f, 4.46f, 17.5f, 7.5f)
                lineTo(17.5f, 9.5f)
                lineTo(18f, 9.5f)
                curveTo(19.93f, 9.5f, 21.5f, 11.07f, 21.5f, 13f)
                lineTo(21.5f, 18.5f)
                curveTo(21.5f, 20.43f, 19.93f, 22f, 18f, 22f)
                lineTo(6f, 22f)
                curveTo(4.07f, 22f, 2.5f, 20.43f, 2.5f, 18.5f)
                lineTo(2.5f, 13f)
                curveTo(2.5f, 11.07f, 4.07f, 9.5f, 6f, 9.5f)
                lineTo(6.5f, 9.5f)
                lineTo(6.5f, 7.5f)
                curveTo(6.5f, 4.46f, 8.96f, 2f, 12f, 2f)
                close()
                moveTo(12f, 4.2f)
                curveTo(10.18f, 4.2f, 8.7f, 5.68f, 8.7f, 7.5f)
                lineTo(8.7f, 9.5f)
                lineTo(15.3f, 9.5f)
                lineTo(15.3f, 7.5f)
                curveTo(15.3f, 5.68f, 13.82f, 4.2f, 12f, 4.2f)
                close()
                moveTo(12f, 14f)
                curveTo(11.17f, 14f, 10.5f, 14.67f, 10.5f, 15.5f)
                curveTo(10.5f, 16.33f, 11.17f, 17f, 12f, 17f)
                curveTo(12.83f, 17f, 13.5f, 16.33f, 13.5f, 15.5f)
                curveTo(13.5f, 14.67f, 12.83f, 14f, 12f, 14f)
                close()
            }
        }
    }

    val Sort: ImageVector by lazy {
        boldIcon("Sort") {
            solidPath {
                moveTo(3f, 6f)
                curveTo(3f, 5.45f, 3.45f, 5f, 4f, 5f)
                lineTo(20f, 5f)
                curveTo(20.55f, 5f, 21f, 5.45f, 21f, 6f)
                curveTo(21f, 6.55f, 20.55f, 7f, 20f, 7f)
                lineTo(4f, 7f)
                curveTo(3.45f, 7f, 3f, 6.55f, 3f, 6f)
                close()
                moveTo(6f, 12f)
                curveTo(6f, 11.45f, 6.45f, 11f, 7f, 11f)
                lineTo(17f, 11f)
                curveTo(17.55f, 11f, 18f, 11.45f, 18f, 12f)
                curveTo(18f, 12.55f, 17.55f, 13f, 17f, 13f)
                lineTo(7f, 13f)
                curveTo(6.45f, 13f, 6f, 12.55f, 6f, 12f)
                close()
                moveTo(9f, 18f)
                curveTo(9f, 17.45f, 9.45f, 17f, 10f, 17f)
                lineTo(14f, 17f)
                curveTo(14.55f, 17f, 15f, 17.45f, 15f, 18f)
                curveTo(15f, 18.55f, 14.55f, 19f, 14f, 19f)
                lineTo(10f, 19f)
                curveTo(9.45f, 19f, 9f, 18.55f, 9f, 18f)
                close()
            }
        }
    }

    val Grid: ImageVector by lazy {
        boldIcon("Grid") {
            solidPath {
                moveTo(3f, 5.5f)
                curveTo(3f, 4.12f, 4.12f, 3f, 5.5f, 3f)
                lineTo(8.5f, 3f)
                curveTo(9.88f, 3f, 11f, 4.12f, 11f, 5.5f)
                lineTo(11f, 8.5f)
                curveTo(11f, 9.88f, 9.88f, 11f, 8.5f, 11f)
                lineTo(5.5f, 11f)
                curveTo(4.12f, 11f, 3f, 9.88f, 3f, 8.5f)
                close()
                moveTo(13f, 5.5f)
                curveTo(13f, 4.12f, 14.12f, 3f, 15.5f, 3f)
                lineTo(18.5f, 3f)
                curveTo(19.88f, 3f, 21f, 4.12f, 21f, 5.5f)
                lineTo(21f, 8.5f)
                curveTo(21f, 9.88f, 19.88f, 11f, 18.5f, 11f)
                lineTo(15.5f, 11f)
                curveTo(14.12f, 11f, 13f, 9.88f, 13f, 8.5f)
                close()
                moveTo(3f, 15.5f)
                curveTo(3f, 14.12f, 4.12f, 13f, 5.5f, 13f)
                lineTo(8.5f, 13f)
                curveTo(9.88f, 13f, 11f, 14.12f, 11f, 15.5f)
                lineTo(11f, 18.5f)
                curveTo(11f, 19.88f, 9.88f, 21f, 8.5f, 21f)
                lineTo(5.5f, 21f)
                curveTo(4.12f, 21f, 3f, 19.88f, 3f, 18.5f)
                close()
                moveTo(13f, 15.5f)
                curveTo(13f, 14.12f, 14.12f, 13f, 15.5f, 13f)
                lineTo(18.5f, 13f)
                curveTo(19.88f, 13f, 21f, 14.12f, 21f, 15.5f)
                lineTo(21f, 18.5f)
                curveTo(21f, 19.88f, 19.88f, 21f, 18.5f, 21f)
                lineTo(15.5f, 21f)
                curveTo(14.12f, 21f, 13f, 19.88f, 13f, 18.5f)
                close()
            }
        }
    }

    val ListRows: ImageVector by lazy {
        boldIcon("ListRows") {
            solidPath {
                moveTo(3f, 6f)
                curveTo(3f, 4.9f, 3.9f, 4f, 5f, 4f)
                lineTo(19f, 4f)
                curveTo(20.1f, 4f, 21f, 4.9f, 21f, 6f)
                curveTo(21f, 7.1f, 20.1f, 8f, 19f, 8f)
                lineTo(5f, 8f)
                curveTo(3.9f, 8f, 3f, 7.1f, 3f, 6f)
                close()
                moveTo(3f, 12f)
                curveTo(3f, 10.9f, 3.9f, 10f, 5f, 10f)
                lineTo(19f, 10f)
                curveTo(20.1f, 10f, 21f, 10.9f, 21f, 12f)
                curveTo(21f, 13.1f, 20.1f, 14f, 19f, 14f)
                lineTo(5f, 14f)
                curveTo(3.9f, 14f, 3f, 13.1f, 3f, 12f)
                close()
                moveTo(3f, 18f)
                curveTo(3f, 16.9f, 3.9f, 16f, 5f, 16f)
                lineTo(19f, 16f)
                curveTo(20.1f, 16f, 21f, 16.9f, 21f, 18f)
                curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f)
                lineTo(5f, 20f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f)
                close()
            }
        }
    }

    val OpenExternal: ImageVector by lazy {
        boldIcon("OpenExternal") {
            solidPath {
                moveTo(14f, 3f)
                lineTo(20f, 3f)
                curveTo(20.55f, 3f, 21f, 3.45f, 21f, 4f)
                lineTo(21f, 10f)
                curveTo(21f, 10.55f, 20.55f, 11f, 20f, 11f)
                curveTo(19.45f, 11f, 19f, 10.55f, 19f, 10f)
                lineTo(19f, 6.41f)
                lineTo(11.71f, 13.71f)
                curveTo(11.32f, 14.1f, 10.68f, 14.1f, 10.29f, 13.71f)
                curveTo(9.9f, 13.32f, 9.9f, 12.68f, 10.29f, 12.29f)
                lineTo(17.59f, 5f)
                lineTo(14f, 5f)
                curveTo(13.45f, 5f, 13f, 4.55f, 13f, 4f)
                curveTo(13f, 3.45f, 13.45f, 3f, 14f, 3f)
                close()
                moveTo(6.5f, 5f)
                lineTo(10f, 5f)
                curveTo(10.55f, 5f, 11f, 5.45f, 11f, 6f)
                curveTo(11f, 6.55f, 10.55f, 7f, 10f, 7f)
                lineTo(6.5f, 7f)
                curveTo(5.67f, 7f, 5f, 7.67f, 5f, 8.5f)
                lineTo(5f, 17.5f)
                curveTo(5f, 18.33f, 5.67f, 19f, 6.5f, 19f)
                lineTo(15.5f, 19f)
                curveTo(16.33f, 19f, 17f, 18.33f, 17f, 17.5f)
                lineTo(17f, 14f)
                curveTo(17f, 13.45f, 17.45f, 13f, 18f, 13f)
                curveTo(18.55f, 13f, 19f, 13.45f, 19f, 14f)
                lineTo(19f, 17.5f)
                curveTo(19f, 19.43f, 17.43f, 21f, 15.5f, 21f)
                lineTo(6.5f, 21f)
                curveTo(4.57f, 21f, 3f, 19.43f, 3f, 17.5f)
                lineTo(3f, 8.5f)
                curveTo(3f, 6.57f, 4.57f, 5f, 6.5f, 5f)
                close()
            }
        }
    }

    val HashFingerprint: ImageVector by lazy {
        boldIcon("HashFingerprint") {
            solidPath {
                moveTo(8.5f, 3f)
                lineTo(10.5f, 3f)
                lineTo(9.7f, 8f)
                lineTo(14.7f, 8f)
                lineTo(15.5f, 3f)
                lineTo(17.5f, 3f)
                lineTo(16.7f, 8f)
                lineTo(20.5f, 8f)
                lineTo(20.5f, 10f)
                lineTo(16.38f, 10f)
                lineTo(15.75f, 14f)
                lineTo(19.5f, 14f)
                lineTo(19.5f, 16f)
                lineTo(15.43f, 16f)
                lineTo(14.63f, 21f)
                lineTo(12.63f, 21f)
                lineTo(13.43f, 16f)
                lineTo(8.43f, 16f)
                lineTo(7.63f, 21f)
                lineTo(5.63f, 21f)
                lineTo(6.43f, 16f)
                lineTo(3.5f, 16f)
                lineTo(3.5f, 14f)
                lineTo(6.75f, 14f)
                lineTo(7.38f, 10f)
                lineTo(4.5f, 10f)
                lineTo(4.5f, 8f)
                lineTo(7.7f, 8f)
                close()
                moveTo(9.38f, 10f)
                lineTo(8.75f, 14f)
                lineTo(13.75f, 14f)
                lineTo(14.38f, 10f)
                close()
            }
        }
    }

    val CheckSquare: ImageVector by lazy {
        boldIcon("CheckSquare") {
            solidPath {
                moveTo(6.5f, 3f)
                lineTo(17.5f, 3f)
                curveTo(19.43f, 3f, 21f, 4.57f, 21f, 6.5f)
                lineTo(21f, 17.5f)
                curveTo(21f, 19.43f, 19.43f, 21f, 17.5f, 21f)
                lineTo(6.5f, 21f)
                curveTo(4.57f, 21f, 3f, 19.43f, 3f, 17.5f)
                lineTo(3f, 6.5f)
                curveTo(3f, 4.57f, 4.57f, 3f, 6.5f, 3f)
                close()
                moveTo(10.6f, 15.8f)
                lineTo(16.6f, 9.8f)
                lineTo(15.2f, 8.4f)
                lineTo(10.6f, 13f)
                lineTo(8.8f, 11.2f)
                lineTo(7.4f, 12.6f)
                close()
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        boldIcon("Bookmark") {
            solidPath {
                moveTo(7f, 2.5f)
                lineTo(17f, 2.5f)
                curveTo(18.66f, 2.5f, 20f, 3.84f, 20f, 5.5f)
                lineTo(20f, 20.3f)
                curveTo(20f, 21.14f, 19.04f, 21.62f, 18.37f, 21.11f)
                lineTo(12f, 16.3f)
                lineTo(5.63f, 21.11f)
                curveTo(4.96f, 21.62f, 4f, 21.14f, 4f, 20.3f)
                lineTo(4f, 5.5f)
                curveTo(4f, 3.84f, 5.34f, 2.5f, 7f, 2.5f)
                close()
            }
        }
    }

    val Clock: ImageVector by lazy {
        boldIcon("Clock") {
            solidPath {
                moveTo(12f, 2f)
                curveTo(17.52f, 2f, 22f, 6.48f, 22f, 12f)
                curveTo(22f, 17.52f, 17.52f, 22f, 12f, 22f)
                curveTo(6.48f, 22f, 2f, 17.52f, 2f, 12f)
                curveTo(2f, 6.48f, 6.48f, 2f, 12f, 2f)
                close()
                moveTo(12f, 6.5f)
                curveTo(11.45f, 6.5f, 11f, 6.95f, 11f, 7.5f)
                lineTo(11f, 12.2f)
                curveTo(11f, 12.55f, 11.18f, 12.87f, 11.48f, 13.05f)
                lineTo(15f, 15.2f)
                curveTo(15.47f, 15.49f, 16.08f, 15.34f, 16.37f, 14.87f)
                curveTo(16.66f, 14.4f, 16.51f, 13.79f, 16.04f, 13.5f)
                lineTo(13f, 11.64f)
                lineTo(13f, 7.5f)
                curveTo(13f, 6.95f, 12.55f, 6.5f, 12f, 6.5f)
                close()
            }
        }
    }

    val Plus: ImageVector by lazy {
        boldIcon("Plus") {
            solidPath {
                moveTo(12f, 4f)
                curveTo(12.55f, 4f, 13f, 4.45f, 13f, 5f)
                lineTo(13f, 11f)
                lineTo(19f, 11f)
                curveTo(19.55f, 11f, 20f, 11.45f, 20f, 12f)
                curveTo(20f, 12.55f, 19.55f, 13f, 19f, 13f)
                lineTo(13f, 13f)
                lineTo(13f, 19f)
                curveTo(13f, 19.55f, 12.55f, 20f, 12f, 20f)
                curveTo(11.45f, 20f, 11f, 19.55f, 11f, 19f)
                lineTo(11f, 13f)
                lineTo(5f, 13f)
                curveTo(4.45f, 13f, 4f, 12.55f, 4f, 12f)
                curveTo(4f, 11.45f, 4.45f, 11f, 5f, 11f)
                lineTo(11f, 11f)
                lineTo(11f, 5f)
                curveTo(11f, 4.45f, 11.45f, 4f, 12f, 4f)
                close()
            }
        }
    }

    val Save: ImageVector by lazy {
        boldIcon("Save") {
            solidPath {
                moveTo(5.5f, 3f)
                lineTo(16.17f, 3f)
                curveTo(16.97f, 3f, 17.73f, 3.32f, 18.29f, 3.88f)
                lineTo(20.12f, 5.71f)
                curveTo(20.68f, 6.27f, 21f, 7.03f, 21f, 7.83f)
                lineTo(21f, 18.5f)
                curveTo(21f, 19.88f, 19.88f, 21f, 18.5f, 21f)
                lineTo(5.5f, 21f)
                curveTo(4.12f, 21f, 3f, 19.88f, 3f, 18.5f)
                lineTo(3f, 5.5f)
                curveTo(3f, 4.12f, 4.12f, 3f, 5.5f, 3f)
                close()
                moveTo(8f, 5f)
                lineTo(8f, 9f)
                lineTo(15f, 9f)
                lineTo(15f, 5f)
                close()
                moveTo(7.5f, 13.5f)
                curveTo(7.5f, 12.67f, 8.17f, 12f, 9f, 12f)
                lineTo(15f, 12f)
                curveTo(15.83f, 12f, 16.5f, 12.67f, 16.5f, 13.5f)
                lineTo(16.5f, 19f)
                lineTo(7.5f, 19f)
                close()
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        boldIcon("Sparkle") {
            solidPath {
                moveTo(12f, 2f)
                lineTo(14.3f, 9.7f)
                lineTo(22f, 12f)
                lineTo(14.3f, 14.3f)
                lineTo(12f, 22f)
                lineTo(9.7f, 14.3f)
                lineTo(2f, 12f)
                lineTo(9.7f, 9.7f)
                close()
            }
        }
    }

    val Play: ImageVector by lazy {
        boldIcon("Play") {
            solidPath {
                moveTo(7f, 4.8f)
                curveTo(7f, 3.63f, 8.27f, 2.9f, 9.27f, 3.49f)
                lineTo(19.6f, 9.69f)
                curveTo(20.57f, 10.28f, 20.57f, 11.72f, 19.6f, 12.31f)
                lineTo(9.27f, 18.51f)
                curveTo(8.27f, 19.1f, 7f, 18.37f, 7f, 17.2f)
                close()
            }
        }
    }

    val Stop: ImageVector by lazy {
        boldIcon("Stop") {
            solidPath {
                moveTo(6.5f, 4.5f)
                lineTo(17.5f, 4.5f)
                curveTo(18.6f, 4.5f, 19.5f, 5.4f, 19.5f, 6.5f)
                lineTo(19.5f, 17.5f)
                curveTo(19.5f, 18.6f, 18.6f, 19.5f, 17.5f, 19.5f)
                lineTo(6.5f, 19.5f)
                curveTo(5.4f, 19.5f, 4.5f, 18.6f, 4.5f, 17.5f)
                lineTo(4.5f, 6.5f)
                curveTo(4.5f, 5.4f, 5.4f, 4.5f, 6.5f, 4.5f)
                close()
            }
        }
    }

    val ChartBar: ImageVector by lazy {
        boldIcon("ChartBar") {
            solidPath {
                moveTo(4f, 11f)
                curveTo(4f, 9.9f, 4.9f, 9f, 6f, 9f)
                lineTo(7f, 9f)
                curveTo(8.1f, 9f, 9f, 9.9f, 9f, 11f)
                lineTo(9f, 19f)
                curveTo(9f, 20.1f, 8.1f, 21f, 7f, 21f)
                lineTo(6f, 21f)
                curveTo(4.9f, 21f, 4f, 20.1f, 4f, 19f)
                close()
                moveTo(10f, 5f)
                curveTo(10f, 3.9f, 10.9f, 3f, 12f, 3f)
                lineTo(13f, 3f)
                curveTo(14.1f, 3f, 15f, 3.9f, 15f, 5f)
                lineTo(15f, 19f)
                curveTo(15f, 20.1f, 14.1f, 21f, 13f, 21f)
                lineTo(12f, 21f)
                curveTo(10.9f, 21f, 10f, 20.1f, 10f, 19f)
                close()
                moveTo(16f, 9f)
                curveTo(16f, 7.9f, 16.9f, 7f, 18f, 7f)
                lineTo(19f, 7f)
                curveTo(20.1f, 7f, 21f, 7.9f, 21f, 9f)
                lineTo(21f, 19f)
                curveTo(21f, 20.1f, 20.1f, 21f, 19f, 21f)
                lineTo(18f, 21f)
                curveTo(16.9f, 21f, 16f, 20.1f, 16f, 19f)
                close()
            }
        }
    }

    val TreeBranch: ImageVector by lazy {
        boldIcon("TreeBranch") {
            solidPath {
                moveTo(6f, 3f)
                curveTo(7.66f, 3f, 9f, 4.34f, 9f, 6f)
                curveTo(9f, 7.3f, 8.17f, 8.4f, 7f, 8.82f)
                lineTo(7f, 12f)
                lineTo(14f, 12f)
                curveTo(14f, 10.34f, 15.34f, 9f, 17f, 9f)
                curveTo(18.66f, 9f, 20f, 10.34f, 20f, 12f)
                curveTo(20f, 13.66f, 18.66f, 15f, 17f, 15f)
                curveTo(15.7f, 15f, 14.59f, 14.17f, 14.18f, 13f)
                lineTo(7f, 13f)
                lineTo(7f, 16.18f)
                curveTo(8.17f, 16.6f, 9f, 17.7f, 9f, 19f)
                curveTo(9f, 20.66f, 7.66f, 22f, 6f, 22f)
                curveTo(4.34f, 22f, 3f, 20.66f, 3f, 19f)
                curveTo(3f, 17.7f, 3.83f, 16.6f, 5f, 16.18f)
                lineTo(5f, 8.82f)
                curveTo(3.83f, 8.4f, 3f, 7.3f, 3f, 6f)
                curveTo(3f, 4.34f, 4.34f, 3f, 6f, 3f)
                close()
            }
        }
    }

    val Undo: ImageVector by lazy {
        boldIcon("Undo") {
            solidPath {
                moveTo(9f, 5f)
                lineTo(9f, 8f)
                lineTo(14.5f, 8f)
                curveTo(18.09f, 8f, 21f, 10.91f, 21f, 14.5f)
                curveTo(21f, 16.4f, 20.18f, 18.1f, 18.88f, 19.29f)
                lineTo(17.4f, 17.78f)
                curveTo(18.3f, 16.96f, 18.88f, 15.79f, 18.88f, 14.5f)
                curveTo(18.88f, 12.08f, 16.92f, 10.12f, 14.5f, 10.12f)
                lineTo(9f, 10.12f)
                lineTo(9f, 13.12f)
                lineTo(3.5f, 9.06f)
                close()
            }
        }
    }

    val Layers: ImageVector by lazy {
        boldIcon("Layers") {
            solidPath {
                moveTo(12f, 2.5f)
                lineTo(21f, 7f)
                lineTo(12f, 11.5f)
                lineTo(3f, 7f)
                close()
                moveTo(3f, 12f)
                lineTo(12f, 16.5f)
                lineTo(21f, 12f)
                lineTo(21f, 14.2f)
                lineTo(12f, 18.7f)
                lineTo(3f, 14.2f)
                close()
                moveTo(3f, 16.6f)
                lineTo(12f, 21.1f)
                lineTo(21f, 16.6f)
                lineTo(21f, 18.5f)
                lineTo(12f, 23f)
                lineTo(3f, 18.5f)
                close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        boldIcon("Upload") {
            solidPath {
                moveTo(12f, 3f)
                lineTo(17.2f, 8.2f)
                lineTo(15.79f, 9.61f)
                lineTo(13f, 6.83f)
                lineTo(13f, 15.5f)
                curveTo(13f, 16.05f, 12.55f, 16.5f, 12f, 16.5f)
                curveTo(11.45f, 16.5f, 11f, 16.05f, 11f, 15.5f)
                lineTo(11f, 6.83f)
                lineTo(8.21f, 9.61f)
                lineTo(6.8f, 8.2f)
                close()
                moveTo(4f, 16f)
                curveTo(4.55f, 16f, 5f, 16.45f, 5f, 17f)
                lineTo(5f, 18.5f)
                curveTo(5f, 19.33f, 5.67f, 20f, 6.5f, 20f)
                lineTo(17.5f, 20f)
                curveTo(18.33f, 20f, 19f, 19.33f, 19f, 18.5f)
                lineTo(19f, 17f)
                curveTo(19f, 16.45f, 19.45f, 16f, 20f, 16f)
                curveTo(20.55f, 16f, 21f, 16.45f, 21f, 17f)
                lineTo(21f, 18.5f)
                curveTo(21f, 20.43f, 19.43f, 22f, 17.5f, 22f)
                lineTo(6.5f, 22f)
                curveTo(4.57f, 22f, 3f, 20.43f, 3f, 18.5f)
                lineTo(3f, 17f)
                curveTo(3f, 16.45f, 3.45f, 16f, 4f, 16f)
                close()
            }
        }
    }

    val Palette: ImageVector by lazy {
        boldIcon("Palette") {
            solidPath {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.26f, 2f, 11.5f)
                curveTo(2f, 16.4f, 5.9f, 20.5f, 10.75f, 20.95f)
                curveTo(12.2f, 21.08f, 13.4f, 19.95f, 13.4f, 18.5f)
                curveTo(13.4f, 17.85f, 13.14f, 17.25f, 12.73f, 16.82f)
                curveTo(12.27f, 16.34f, 12.6f, 15.5f, 13.27f, 15.5f)
                lineTo(15.5f, 15.5f)
                curveTo(19.09f, 15.5f, 22f, 12.82f, 22f, 9.5f)
                curveTo(22f, 5.36f, 17.52f, 2f, 12f, 2f)
                close()
                moveTo(7.5f, 11.5f)
                curveTo(6.67f, 11.5f, 6f, 10.83f, 6f, 10f)
                curveTo(6f, 9.17f, 6.67f, 8.5f, 7.5f, 8.5f)
                curveTo(8.33f, 8.5f, 9f, 9.17f, 9f, 10f)
                curveTo(9f, 10.83f, 8.33f, 11.5f, 7.5f, 11.5f)
                close()
                moveTo(10.5f, 7.5f)
                curveTo(9.67f, 7.5f, 9f, 6.83f, 9f, 6f)
                curveTo(9f, 5.17f, 9.67f, 4.5f, 10.5f, 4.5f)
                curveTo(11.33f, 4.5f, 12f, 5.17f, 12f, 6f)
                curveTo(12f, 6.83f, 11.33f, 7.5f, 10.5f, 7.5f)
                close()
                moveTo(15f, 7.5f)
                curveTo(14.17f, 7.5f, 13.5f, 6.83f, 13.5f, 6f)
                curveTo(13.5f, 5.17f, 14.17f, 4.5f, 15f, 4.5f)
                curveTo(15.83f, 4.5f, 16.5f, 5.17f, 16.5f, 6f)
                curveTo(16.5f, 6.83f, 15.83f, 7.5f, 15f, 7.5f)
                close()
                moveTo(18f, 11.5f)
                curveTo(17.17f, 11.5f, 16.5f, 10.83f, 16.5f, 10f)
                curveTo(16.5f, 9.17f, 17.17f, 8.5f, 18f, 8.5f)
                curveTo(18.83f, 8.5f, 19.5f, 9.17f, 19.5f, 10f)
                curveTo(19.5f, 10.83f, 18.83f, 11.5f, 18f, 11.5f)
                close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        boldIcon("Sun") {
            solidPath(PathFillType.NonZero) {
                moveTo(12f, 7f)
                curveTo(9.24f, 7f, 7f, 9.24f, 7f, 12f)
                curveTo(7f, 14.76f, 9.24f, 17f, 12f, 17f)
                curveTo(14.76f, 17f, 17f, 14.76f, 17f, 12f)
                curveTo(17f, 9.24f, 14.76f, 7f, 12f, 7f)
                close()
                moveTo(12f, 2f)
                curveTo(12.55f, 2f, 13f, 2.45f, 13f, 3f)
                lineTo(13f, 4.5f)
                curveTo(13f, 5.05f, 12.55f, 5.5f, 12f, 5.5f)
                curveTo(11.45f, 5.5f, 11f, 5.05f, 11f, 4.5f)
                lineTo(11f, 3f)
                curveTo(11f, 2.45f, 11.45f, 2f, 12f, 2f)
                close()
                moveTo(12f, 18.5f)
                curveTo(12.55f, 18.5f, 13f, 18.95f, 13f, 19.5f)
                lineTo(13f, 21f)
                curveTo(13f, 21.55f, 12.55f, 22f, 12f, 22f)
                curveTo(11.45f, 22f, 11f, 21.55f, 11f, 21f)
                lineTo(11f, 19.5f)
                curveTo(11f, 18.95f, 11.45f, 18.5f, 12f, 18.5f)
                close()
                moveTo(2f, 12f)
                curveTo(2f, 11.45f, 2.45f, 11f, 3f, 11f)
                lineTo(4.5f, 11f)
                curveTo(5.05f, 11f, 5.5f, 11.45f, 5.5f, 12f)
                curveTo(5.5f, 12.55f, 5.05f, 13f, 4.5f, 13f)
                lineTo(3f, 13f)
                curveTo(2.45f, 13f, 2f, 12.55f, 2f, 12f)
                close()
                moveTo(18.5f, 12f)
                curveTo(18.5f, 11.45f, 18.95f, 11f, 19.5f, 11f)
                lineTo(21f, 11f)
                curveTo(21.55f, 11f, 22f, 11.45f, 22f, 12f)
                curveTo(22f, 12.55f, 21.55f, 13f, 21f, 13f)
                lineTo(19.5f, 13f)
                curveTo(18.95f, 13f, 18.5f, 12.55f, 18.5f, 12f)
                close()
            }
        }
    }

    val Moon: ImageVector by lazy {
        boldIcon("Moon") {
            solidPath(PathFillType.NonZero) {
                moveTo(20.6f, 14.3f)
                curveTo(19.6f, 14.7f, 18.5f, 14.9f, 17.4f, 14.9f)
                curveTo(12.82f, 14.9f, 9.1f, 11.18f, 9.1f, 6.6f)
                curveTo(9.1f, 5.5f, 9.3f, 4.4f, 9.7f, 3.4f)
                curveTo(10.02f, 2.62f, 9.31f, 1.84f, 8.51f, 2.13f)
                curveTo(4.71f, 3.51f, 2f, 7.15f, 2f, 11.43f)
                curveTo(2f, 17.0f, 6.57f, 21.57f, 12.14f, 21.57f)
                curveTo(16.42f, 21.57f, 20.06f, 18.86f, 21.44f, 15.06f)
                curveTo(21.73f, 14.26f, 20.95f, 13.55f, 20.6f, 14.3f)
                close()
            }
        }
    }

    val Eye: ImageVector by lazy {
        boldIcon("Eye") {
            solidPath {
                moveTo(12f, 4.5f)
                curveTo(7f, 4.5f, 2.73f, 7.61f, 1f, 12f)
                curveTo(2.73f, 16.39f, 7f, 19.5f, 12f, 19.5f)
                curveTo(17f, 19.5f, 21.27f, 16.39f, 23f, 12f)
                curveTo(21.27f, 7.61f, 17f, 4.5f, 12f, 4.5f)
                close()
                moveTo(12f, 15.5f)
                curveTo(10.07f, 15.5f, 8.5f, 13.93f, 8.5f, 12f)
                curveTo(8.5f, 10.07f, 10.07f, 8.5f, 12f, 8.5f)
                curveTo(13.93f, 8.5f, 15.5f, 10.07f, 15.5f, 12f)
                curveTo(15.5f, 13.93f, 13.93f, 15.5f, 12f, 15.5f)
                close()
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        boldIcon("EyeOff") {
            solidPath(PathFillType.NonZero) {
                moveTo(3.27f, 2f)
                lineTo(2f, 3.27f)
                lineTo(5.2f, 6.47f)
                curveTo(3.38f, 7.91f, 1.94f, 9.81f, 1f, 12f)
                curveTo(2.73f, 16.39f, 7f, 19.5f, 12f, 19.5f)
                curveTo(13.86f, 19.5f, 15.63f, 19.07f, 17.2f, 18.3f)
                lineTo(20.73f, 21.83f)
                lineTo(22f, 20.56f)
                lineTo(3.27f, 2f)
                close()
                moveTo(12f, 4.5f)
                curveTo(17f, 4.5f, 21.27f, 7.61f, 23f, 12f)
                curveTo(22.3f, 13.78f, 21.23f, 15.35f, 19.9f, 16.62f)
                lineTo(15.35f, 12.07f)
                curveTo(15.39f, 10.18f, 13.84f, 8.63f, 11.95f, 8.67f)
                lineTo(8.38f, 5.1f)
                curveTo(9.52f, 4.71f, 10.74f, 4.5f, 12f, 4.5f)
                close()
            }
        }
    }

    val Sliders: ImageVector by lazy {
        boldIcon("Sliders") {
            solidPath(PathFillType.NonZero) {
                moveTo(3f, 6f)
                curveTo(3f, 5.45f, 3.45f, 5f, 4f, 5f)
                lineTo(11f, 5f)
                curveTo(11.55f, 5f, 12f, 5.45f, 12f, 6f)
                curveTo(12f, 6.55f, 11.55f, 7f, 11f, 7f)
                lineTo(4f, 7f)
                curveTo(3.45f, 7f, 3f, 6.55f, 3f, 6f)
                close()
                moveTo(14f, 6f)
                curveTo(14f, 4.62f, 15.12f, 3.5f, 16.5f, 3.5f)
                curveTo(17.88f, 3.5f, 19f, 4.62f, 19f, 6f)
                curveTo(19f, 7.38f, 17.88f, 8.5f, 16.5f, 8.5f)
                curveTo(15.12f, 8.5f, 14f, 7.38f, 14f, 6f)
                close()
                moveTo(3f, 12f)
                curveTo(3f, 11.45f, 3.45f, 11f, 4f, 11f)
                lineTo(5f, 11f)
                curveTo(5.55f, 11f, 6f, 11.45f, 6f, 12f)
                curveTo(6f, 12.55f, 5.55f, 13f, 5f, 13f)
                lineTo(4f, 13f)
                curveTo(3.45f, 13f, 3f, 12.55f, 3f, 12f)
                close()
                moveTo(7f, 12f)
                curveTo(7f, 10.62f, 8.12f, 9.5f, 9.5f, 9.5f)
                curveTo(10.88f, 9.5f, 12f, 10.62f, 12f, 12f)
                curveTo(12f, 13.38f, 10.88f, 14.5f, 9.5f, 14.5f)
                curveTo(8.12f, 14.5f, 7f, 13.38f, 7f, 12f)
                close()
                moveTo(13f, 12f)
                curveTo(13f, 11.45f, 13.45f, 11f, 14f, 11f)
                lineTo(20f, 11f)
                curveTo(20.55f, 11f, 21f, 11.45f, 21f, 12f)
                curveTo(21f, 12.55f, 20.55f, 13f, 20f, 13f)
                lineTo(14f, 13f)
                curveTo(13.45f, 13f, 13f, 12.55f, 13f, 12f)
                close()
                moveTo(3f, 18f)
                curveTo(3f, 17.45f, 3.45f, 17f, 4f, 17f)
                lineTo(13f, 17f)
                curveTo(13.55f, 17f, 14f, 17.45f, 14f, 18f)
                curveTo(14f, 18.55f, 13.55f, 19f, 13f, 19f)
                lineTo(4f, 19f)
                curveTo(3.45f, 19f, 3f, 18.55f, 3f, 18f)
                close()
                moveTo(15f, 18f)
                curveTo(15f, 16.62f, 16.12f, 15.5f, 17.5f, 15.5f)
                curveTo(18.88f, 15.5f, 20f, 16.62f, 20f, 18f)
                curveTo(20f, 19.38f, 18.88f, 20.5f, 17.5f, 20.5f)
                curveTo(16.12f, 20.5f, 15f, 19.38f, 15f, 18f)
                close()
            }
        }
    }

    val Bell: ImageVector by lazy {
        boldIcon("Bell") {
            solidPath(PathFillType.NonZero) {
                moveTo(12f, 2f)
                curveTo(8.69f, 2f, 6f, 4.69f, 6f, 8f)
                lineTo(6f, 12.2f)
                lineTo(4.3f, 14.9f)
                curveTo(3.85f, 15.62f, 4.37f, 16.5f, 5.2f, 16.5f)
                lineTo(18.8f, 16.5f)
                curveTo(19.63f, 16.5f, 20.15f, 15.62f, 19.7f, 14.9f)
                lineTo(18f, 12.2f)
                lineTo(18f, 8f)
                curveTo(18f, 4.69f, 15.31f, 2f, 12f, 2f)
                close()
                moveTo(9.5f, 18f)
                curveTo(9.5f, 19.38f, 10.62f, 20.5f, 12f, 20.5f)
                curveTo(13.38f, 20.5f, 14.5f, 19.38f, 14.5f, 18f)
                lineTo(9.5f, 18f)
                close()
            }
        }
    }

    val Zap: ImageVector by lazy {
        boldIcon("Zap") {
            solidPath(PathFillType.NonZero) {
                moveTo(13.5f, 2f)
                lineTo(5f, 13.5f)
                lineTo(11f, 13.5f)
                lineTo(10.5f, 22f)
                lineTo(19f, 10.5f)
                lineTo(13f, 10.5f)
                close()
            }
        }
    }

    val Accessibility: ImageVector by lazy {
        boldIcon("Accessibility") {
            solidPath(PathFillType.NonZero) {
                moveTo(12f, 2.5f)
                curveTo(13.2f, 2.5f, 14.15f, 3.45f, 14.15f, 4.65f)
                curveTo(14.15f, 5.85f, 13.2f, 6.8f, 12f, 6.8f)
                curveTo(10.8f, 6.8f, 9.85f, 5.85f, 9.85f, 4.65f)
                curveTo(9.85f, 3.45f, 10.8f, 2.5f, 12f, 2.5f)
                close()
                moveTo(4f, 8.5f)
                curveTo(4f, 7.95f, 4.45f, 7.5f, 5f, 7.5f)
                lineTo(19f, 7.5f)
                curveTo(19.55f, 7.5f, 20f, 7.95f, 20f, 8.5f)
                curveTo(20f, 9.05f, 19.55f, 9.5f, 19f, 9.5f)
                lineTo(14.5f, 9.5f)
                lineTo(14.5f, 20.5f)
                curveTo(14.5f, 21.05f, 14.05f, 21.5f, 13.5f, 21.5f)
                curveTo(12.95f, 21.5f, 12.5f, 21.05f, 12.5f, 20.5f)
                lineTo(12.5f, 15.5f)
                lineTo(11.5f, 15.5f)
                lineTo(11.5f, 20.5f)
                curveTo(11.5f, 21.05f, 11.05f, 21.5f, 10.5f, 21.5f)
                curveTo(9.95f, 21.5f, 9.5f, 21.05f, 9.5f, 20.5f)
                lineTo(9.5f, 9.5f)
                lineTo(5f, 9.5f)
                curveTo(4.45f, 9.5f, 4f, 9.05f, 4f, 8.5f)
                close()
            }
        }
    }

    val Flag: ImageVector by lazy {
        boldIcon("Flag") {
            solidPath(PathFillType.NonZero) {
                moveTo(5f, 3f)
                curveTo(5.55f, 3f, 6f, 3.45f, 6f, 4f)
                lineTo(6f, 4.5f)
                lineTo(18.5f, 4.5f)
                curveTo(19.35f, 4.5f, 19.8f, 5.5f, 19.22f, 6.12f)
                lineTo(16.6f, 9f)
                lineTo(19.22f, 11.88f)
                curveTo(19.8f, 12.5f, 19.35f, 13.5f, 18.5f, 13.5f)
                lineTo(6f, 13.5f)
                lineTo(6f, 20f)
                curveTo(6f, 20.55f, 5.55f, 21f, 5f, 21f)
                curveTo(4.45f, 21f, 4f, 20.55f, 4f, 20f)
                lineTo(4f, 4f)
                curveTo(4f, 3.45f, 4.45f, 3f, 5f, 3f)
                close()
            }
        }
    }

    val User: ImageVector by lazy {
        boldIcon("User") {
            solidPath(PathFillType.NonZero) {
                moveTo(12f, 3f)
                curveTo(14.76f, 3f, 17f, 5.24f, 17f, 8f)
                curveTo(17f, 10.76f, 14.76f, 13f, 12f, 13f)
                curveTo(9.24f, 13f, 7f, 10.76f, 7f, 8f)
                curveTo(7f, 5.24f, 9.24f, 3f, 12f, 3f)
                close()
                moveTo(4f, 19.2f)
                curveTo(4f, 16.3f, 7.58f, 14.5f, 12f, 14.5f)
                curveTo(16.42f, 14.5f, 20f, 16.3f, 20f, 19.2f)
                curveTo(20f, 20.19f, 19.19f, 21f, 18.2f, 21f)
                lineTo(5.8f, 21f)
                curveTo(4.81f, 21f, 4f, 20.19f, 4f, 19.2f)
                close()
            }
        }
    }

    val CategoryGrid: ImageVector by lazy {
        boldIcon("CategoryGrid") {
            solidPath(PathFillType.NonZero) {
                moveTo(3f, 5.5f)
                curveTo(3f, 4.12f, 4.12f, 3f, 5.5f, 3f)
                lineTo(8.5f, 3f)
                curveTo(9.88f, 3f, 11f, 4.12f, 11f, 5.5f)
                lineTo(11f, 8.5f)
                curveTo(11f, 9.88f, 9.88f, 11f, 8.5f, 11f)
                lineTo(5.5f, 11f)
                curveTo(4.12f, 11f, 3f, 9.88f, 3f, 8.5f)
                close()
                moveTo(13f, 5.5f)
                curveTo(13f, 4.12f, 14.12f, 3f, 15.5f, 3f)
                lineTo(18.5f, 3f)
                curveTo(19.88f, 3f, 21f, 4.12f, 21f, 5.5f)
                lineTo(21f, 8.5f)
                curveTo(21f, 9.88f, 19.88f, 11f, 18.5f, 11f)
                lineTo(15.5f, 11f)
                curveTo(14.12f, 11f, 13f, 9.88f, 13f, 8.5f)
                close()
                moveTo(3f, 15.5f)
                curveTo(3f, 14.12f, 4.12f, 13f, 5.5f, 13f)
                lineTo(8.5f, 13f)
                curveTo(9.88f, 13f, 11f, 14.12f, 11f, 15.5f)
                lineTo(11f, 18.5f)
                curveTo(11f, 19.88f, 9.88f, 21f, 8.5f, 21f)
                lineTo(5.5f, 21f)
                curveTo(4.12f, 21f, 3f, 19.88f, 3f, 18.5f)
                close()
                moveTo(13f, 15.5f)
                curveTo(13f, 14.12f, 14.12f, 13f, 15.5f, 13f)
                lineTo(18.5f, 13f)
                curveTo(19.88f, 13f, 21f, 14.12f, 21f, 15.5f)
                lineTo(21f, 18.5f)
                curveTo(21f, 19.88f, 19.88f, 21f, 18.5f, 21f)
                lineTo(15.5f, 21f)
                curveTo(14.12f, 21f, 13f, 19.88f, 13f, 18.5f)
                close()
            }
        }
    }

    val ToggleOn: ImageVector by lazy {
        boldIcon("ToggleOn") {
            solidPath {
                moveTo(7f, 6f)
                lineTo(17f, 6f)
                curveTo(20.31f, 6f, 23f, 8.69f, 23f, 12f)
                curveTo(23f, 15.31f, 20.31f, 18f, 17f, 18f)
                lineTo(7f, 18f)
                curveTo(3.69f, 18f, 1f, 15.31f, 1f, 12f)
                curveTo(1f, 8.69f, 3.69f, 6f, 7f, 6f)
                close()
                moveTo(17f, 8.75f)
                curveTo(15.2f, 8.75f, 13.75f, 10.2f, 13.75f, 12f)
                curveTo(13.75f, 13.8f, 15.2f, 15.25f, 17f, 15.25f)
                curveTo(18.8f, 15.25f, 20.25f, 13.8f, 20.25f, 12f)
                curveTo(20.25f, 10.2f, 18.8f, 8.75f, 17f, 8.75f)
                close()
            }
        }
    }

    val Compass: ImageVector by lazy {
        boldIcon("Compass") {
            solidPath {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
                curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
                curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
                close()
                moveTo(16.24f, 7.76f)
                lineTo(14.12f, 14.12f)
                lineTo(7.76f, 16.24f)
                lineTo(9.88f, 9.88f)
                close()
            }
        }
    }

    val Check: ImageVector by lazy {
        boldIcon("Check") {
            solidPath(PathFillType.NonZero) {
                moveTo(9.2f, 16.6f)
                lineTo(4.9f, 12.3f)
                curveTo(4.5f, 11.9f, 4.5f, 11.27f, 4.9f, 10.88f)
                curveTo(5.3f, 10.48f, 5.93f, 10.48f, 6.32f, 10.88f)
                lineTo(9.9f, 14.46f)
                lineTo(17.68f, 6.68f)
                curveTo(18.07f, 6.28f, 18.71f, 6.28f, 19.1f, 6.68f)
                curveTo(19.5f, 7.07f, 19.5f, 7.71f, 19.1f, 8.1f)
                lineTo(10.6f, 16.6f)
                curveTo(10.22f, 17f, 9.58f, 17f, 9.2f, 16.6f)
                close()
            }
        }
    }
}

@Composable
fun SolarIcon(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
    )
}

@Composable
fun SolarIcon(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size)
    )
}
