package com.example.ui.screens.tools

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ClipboardReadResult
import com.example.data.SafeClipboardHelper
import com.example.data.tools.AdvancedToolsStore
import com.example.data.tools.QrCodeEncoder
import com.example.data.tools.ResearchAndProductivityEngine
import com.example.data.tools.TextDiffLine
import com.example.model.AdvancedToolId
import com.example.model.ClipboardHistoryRecord
import com.example.model.CodeSnippetRecord
import com.example.model.DevNoteRecord
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

// 31. Clipboard Manager
@Composable
fun ClipboardManagerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var history by remember { mutableStateOf(AdvancedToolsStore.loadClipboardHistory(context)) }
    var search by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val shown = remember(history, search) {
        val q = search.trim().lowercase()
        history.filter { q.isEmpty() || it.text.lowercase().contains(q) }
            .sortedWith(compareByDescending<ClipboardHistoryRecord> { it.isPinned }.thenByDescending { it.isFavorite }.thenByDescending { it.capturedAtMs })
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Privacy-Safe Clipboard Capture", "Reads system clipboard only when you tap Capture while MetaTools is open.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Capture Clipboard", {
                    when (val r = SafeClipboardHelper.readClipboardText(context)) {
                        is ClipboardReadResult.Success -> {
                            val rec = ClipboardHistoryRecord(UUID.randomUUID().toString(), r.text, "Captured", capturedAtMs = System.currentTimeMillis())
                            history = listOf(rec) + history.filterNot { it.text == r.text }
                            AdvancedToolsStore.saveClipboardHistory(context, history)
                            status = "Captured ${r.byteSize} bytes."; error = null
                        }
                        ClipboardReadResult.Empty -> error = "Clipboard is empty."
                        is ClipboardReadResult.NonText -> error = "Clipboard contains non-text MIME data."
                        is ClipboardReadResult.TooLarge -> error = r.message
                        is ClipboardReadResult.Error -> error = r.message
                    }
                }, icon = Icons.Default.ContentPaste)
                ToolSecondaryButton("Clear All", { confirmClear = true }, enabled = history.isNotEmpty())
            }
            ToolTextField(search, { search = it }, "Search clipboard history", singleLine = true)
        }
        if (shown.isEmpty()) ToolEmptyState(Icons.Default.ContentPaste, "No saved clips", "Copy text anywhere, then tap Capture Clipboard.")
        shown.forEach { rec ->
            ToolSectionCard {
                Text(rec.text.take(400), color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(formatToolTimestamp(rec.capturedAtMs), color = theme.textTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        history = history.map { if (it.id == rec.id) it.copy(isPinned = !it.isPinned) else it }
                        AdvancedToolsStore.saveClipboardHistory(context, history)
                    }) { Icon(if (rec.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin, contentDescription = "Pin", tint = if (rec.isPinned) theme.accent else theme.textSecondary, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = {
                        history = history.map { if (it.id == rec.id) it.copy(isFavorite = !it.isFavorite) else it }
                        AdvancedToolsStore.saveClipboardHistory(context, history)
                    }) { Icon(if (rec.isFavorite) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = "Favorite", tint = if (rec.isFavorite) Color(0xFFFFC107) else theme.textSecondary, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { status = copyToolText(context, "Clip", rec.text) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = theme.accent, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = {
                        history = history.filterNot { it.id == rec.id }
                        AdvancedToolsStore.saveClipboardHistory(context, history)
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
    if (confirmClear) {
        ToolConfirmDialog("Clear Clipboard History?", "Remove all locally stored clipboard entries?", "Clear", true, {
            history = emptyList(); AdvancedToolsStore.saveClipboardHistory(context, emptyList()); confirmClear = false; status = "Cleared history."
        }, { confirmClear = false })
    }
}

// 32. Text Diff
@Composable
fun TextDiffScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var textA by remember { mutableStateOf("") }
    var textB by remember { mutableStateOf("") }
    var diffLines by remember { mutableStateOf<List<TextDiffLine>>(emptyList()) }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Text Diff Comparison") {
            ToolTextField(textA, { textA = it }, "Document A (Original)", minLines = 4, maxLines = 8, monospace = true)
            ToolTextField(textB, { textB = it }, "Document B (Updated)", minLines = 4, maxLines = 8, monospace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Compare Lines", { diffLines = ResearchAndProductivityEngine.diffTextLines(textA, textB) })
                if (diffLines.isNotEmpty()) {
                    ToolSecondaryButton("Share Diff", {
                        val txt = diffLines.joinToString("\n") { l ->
                            val p = when (l.kind) { "ADD" -> "+ "; "REMOVE" -> "- "; else -> "  " }
                            "$p${l.text}"
                        }
                        shareToolText(context, "Text Diff", txt)
                    }, icon = Icons.Default.Share)
                }
            }
        }
        if (diffLines.isNotEmpty()) {
            val adds = diffLines.count { it.kind == "ADD" }
            val rems = diffLines.count { it.kind == "REMOVE" }
            ToolSectionCard("Diff Output", "+$adds added • −$rems removed") {
                Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    diffLines.take(250).forEach { l ->
                        val bg = when (l.kind) {
                            "ADD" -> Color(0xFF1B3A24)
                            "REMOVE" -> Color(0xFF3E1D1D)
                            else -> Color.Transparent
                        }
                        val fg = when (l.kind) {
                            "ADD" -> Color(0xFF81C784)
                            "REMOVE" -> Color(0xFFFF8A80)
                            else -> theme.textSecondary
                        }
                        val prefix = when (l.kind) { "ADD" -> "+"; "REMOVE" -> "−"; else -> " " }
                        Text(
                            "$prefix ${l.text}",
                            color = fg,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            modifier = Modifier.background(bg).padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

// 33. Markdown Editor
@Composable
fun MarkdownEditorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var md by remember { mutableStateOf("# MetaTools Notes\n\nWrite **Markdown** with live preview.\n\n- Supports headings & lists\n- `inline code`\n- Export to `.md`") }
    var mode by remember { mutableStateOf("Split") }
    var status by remember { mutableStateOf<String?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        uri?.let { scope.launch { withContext(Dispatchers.IO) { writeUriTextSafe(context, it, md) }.onSuccess { status = "Exported Markdown file." } } }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Edit", "Preview", "Split").forEach { m -> ToolSelectableChip(m, mode == m) { mode = m } }
                ToolSecondaryButton("H2", { md += "\n## Heading\n" })
                ToolSecondaryButton("Bold", { md += " **bold**" })
                ToolSecondaryButton("Code", { md += "\n```\ncode\n```" })
                ToolPrimaryButton("Export .md", { exporter.launch("notes.md") }, icon = Icons.Default.FileUpload)
            }
            Text("${md.split(Regex("\\s+")).count { it.isNotBlank() }} words • ${md.length} chars", color = theme.textTertiary, fontSize = 11.sp)
        }
        if (mode == "Edit" || mode == "Split") {
            ToolTextField(md, { md = it }, "Markdown Source", minLines = 8, maxLines = 18, monospace = true)
        }
        if (mode == "Preview" || mode == "Split") {
            ToolSectionCard("Live Preview") {
                md.lines().forEach { line ->
                    val t = line.trimStart()
                    when {
                        t.startsWith("### ") -> Text(t.removePrefix("### "), color = theme.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                        t.startsWith("## ") -> Text(t.removePrefix("## "), color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        t.startsWith("# ") -> Text(t.removePrefix("# "), color = theme.accent, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                        t.startsWith("- ") || t.startsWith("* ") -> Text("• ${t.drop(2)}", color = theme.textPrimary, fontSize = 13.sp)
                        t.startsWith("> ") -> Text(t.drop(2), color = theme.textSecondary, fontSize = 13.sp, modifier = Modifier.border(2.dp, theme.accent).padding(start = 8.dp))
                        else -> Text(line.replace("**", "").replace("`", ""), color = theme.textPrimary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

// 34. Notes Manager
@Composable
fun NotesManagerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var notes by remember { mutableStateOf(AdvancedToolsStore.loadNotes(context)) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<DevNoteRecord?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    val shown = remember(notes, search) {
        val q = search.trim().lowercase()
        notes.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.body.lowercase().contains(q) || it.tags.any { t -> t.lowercase().contains(q) } }
            .sortedWith(compareByDescending<DevNoteRecord> { it.isPinned }.thenByDescending { it.updatedAtMs })
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("New Developer Note") {
            ToolTextField(title, { title = it }, "Title", singleLine = true)
            ToolTextField(body, { body = it }, "Note Body", minLines = 3, maxLines = 6)
            ToolTextField(tags, { tags = it }, "Tags (comma-separated)", singleLine = true)
            ToolPrimaryButton("Save Note", {
                if (title.isNotBlank() || body.isNotBlank()) {
                    val rec = DevNoteRecord(UUID.randomUUID().toString(), title.trim().ifEmpty { "Untitled Note" }, body.trim(), tags.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                    notes = listOf(rec) + notes
                    AdvancedToolsStore.saveNotes(context, notes)
                    title = ""; body = ""; tags = ""; status = "Saved note."
                }
            }, icon = Icons.Default.Add)
        }
        ToolTextField(search, { search = it }, "Search notes & tags", singleLine = true)
        shown.forEach { n ->
            ToolSectionCard(n.title, formatToolTimestamp(n.updatedAtMs)) {
                Text(n.body, color = theme.textPrimary, fontSize = 12.5.sp)
                if (n.tags.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { n.tags.forEach { ToolBadgeChip(it) } }
                Row {
                    IconButton(onClick = {
                        notes = notes.map { if (it.id == n.id) it.copy(isPinned = !it.isPinned) else it }
                        AdvancedToolsStore.saveNotes(context, notes)
                    }) { Icon(if (n.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin, contentDescription = "Pin", tint = if (n.isPinned) theme.accent else theme.textSecondary, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { status = copyToolText(context, n.title, "${n.title}\n\n${n.body}") }) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = theme.accent, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { deleteTarget = n }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
    deleteTarget?.let { t ->
        ToolConfirmDialog("Delete Note?", "Delete '${t.title}' permanently?", "Delete", true, {
            notes = notes.filterNot { it.id == t.id }; AdvancedToolsStore.saveNotes(context, notes); deleteTarget = null
        }, { deleteTarget = null })
    }
}

// 35. Snippet Manager
@Composable
fun SnippetManagerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var snippets by remember { mutableStateOf(AdvancedToolsStore.loadSnippets(context)) }
    var title by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("JSON") }
    var code by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    val shown = remember(snippets, search) {
        val q = search.trim().lowercase()
        snippets.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.language.lowercase().contains(q) || it.code.lowercase().contains(q) }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Save Code Snippet") {
            ToolTextField(title, { title = it }, "Snippet Title", singleLine = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("JSON", "Kotlin", "XML", "Regex", "Bash").forEach { l -> ToolSelectableChip(l, lang == l) { lang = l } }
            }
            ToolTextField(code, { code = it }, "Code", minLines = 3, maxLines = 8, monospace = true)
            ToolPrimaryButton("Save Snippet", {
                if (title.isNotBlank() && code.isNotBlank()) {
                    val rec = CodeSnippetRecord(UUID.randomUUID().toString(), title.trim(), lang, code)
                    snippets = listOf(rec) + snippets
                    AdvancedToolsStore.saveSnippets(context, snippets)
                    title = ""; code = ""; status = "Saved snippet."
                }
            }, icon = Icons.Default.Add)
        }
        ToolTextField(search, { search = it }, "Search snippets", singleLine = true)
        shown.forEach { s ->
            ToolSectionCard(s.title, s.language) {
                ToolMonospaceBox(s.code)
                Row {
                    ToolSecondaryButton("Copy Code", { status = copyToolText(context, s.title, s.code) }, icon = Icons.Default.ContentCopy)
                    IconButton(onClick = {
                        snippets = snippets.filterNot { it.id == s.id }
                        AdvancedToolsStore.saveSnippets(context, snippets)
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

// 36. Regex Tester
@Composable
fun RegexTesterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    var pattern by remember { mutableStateOf("ig_android_[a-z0-9_]+") }
    var sample by remember { mutableStateOf("Flags: ig_android_reels_v2, ig_android_direct_notes, ig_ios_test") }
    var replacement by remember { mutableStateOf("") }
    var ignoreCase by remember { mutableStateOf(true) }
    var multiline by remember { mutableStateOf(false) }

    val summary = remember(pattern, sample, replacement, ignoreCase, multiline) {
        ResearchAndProductivityEngine.evaluateRegex(pattern, sample, replacement, ignoreCase, multiline)
    }

    AdvancedToolScaffold(toolId, onBack, modifier, errorMessage = summary.error) {
        ToolSectionCard("Regex Pattern & Flags") {
            ToolTextField(pattern, { pattern = it }, "Regular Expression", singleLine = true, monospace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSelectableChip("Ignore Case", ignoreCase) { ignoreCase = !ignoreCase }
                ToolSelectableChip("Multiline", multiline) { multiline = !multiline }
            }
            ToolTextField(sample, { sample = it }, "Test Sample Text", minLines = 4, maxLines = 8, monospace = true)
            ToolTextField(replacement, { replacement = it }, "Replacement (optional)", singleLine = true, monospace = true)
        }
        ToolSectionCard("Matches (${summary.matchCount})") {
            if (summary.matches.isEmpty()) Text("No matches found.", color = theme.textSecondary, fontSize = 12.5.sp)
            else ToolMonospaceBox(summary.matches.joinToString("\n"))
            if (summary.groups.isNotEmpty()) ToolMonospaceBox(summary.groups.joinToString("\n"))
            if (replacement.isNotEmpty()) {
                Text("Replacement Preview", color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                ToolMonospaceBox(summary.replacedText)
            }
        }
    }
}

// 37. Timestamp Converter
@Composable
fun TimestampConverterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("${System.currentTimeMillis() / 1000L}") }
    var status by remember { mutableStateOf<String?>(null) }
    val parsedMs = remember(input) { ResearchAndProductivityEngine.parseTimestampInput(input) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Epoch or Date Input") {
            ToolTextField(input, { input = it }, "Unix (s/ms) or ISO/Local Date", singleLine = true, monospace = true)
            ToolPrimaryButton("Use Current Time", { input = "${System.currentTimeMillis()}" })
        }
        parsedMs?.let { ms ->
            val details = ResearchAndProductivityEngine.formatTimestampDetails(ms)
            ToolSectionCard("Converted Values") {
                details.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { ToolKeyValueRow(k, v) }
                        IconButton(onClick = { status = copyToolText(context, k, v) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy $k", tint = themeTint(), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        } ?: ToolSectionCard("Parse Hint") { Text("Enter Unix seconds (e.g. 1735200000), milliseconds, or `yyyy-MM-dd HH:mm:ss`.", fontSize = 12.sp) }
    }
}

@Composable
private fun themeTint(): Color = LocalMetaTheme.current.accent

// 38. Color Code Converter
@Composable
fun ColorCodeConverterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var hexInput by remember { mutableStateOf("#9C6BFF") }
    var r by remember { mutableFloatStateOf(156f) }
    var g by remember { mutableFloatStateOf(107f) }
    var b by remember { mutableFloatStateOf(255f) }
    var status by remember { mutableStateOf<String?>(null) }

    val argb = (0xFF shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
    val converted = remember(argb) { ResearchAndProductivityEngine.convertColor(argb) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Color Preview & Input") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(converted.argbInt))
                    .border(1.dp, theme.border, RoundedCornerShape(12.dp))
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ToolTextField(hexInput, { hexInput = it }, "HEX (#RRGGBB)", singleLine = true, monospace = true, modifier = Modifier.weight(1f))
                ToolPrimaryButton("Apply", {
                    ResearchAndProductivityEngine.parseHexColor(hexInput)?.let { c ->
                        r = ((c ushr 16) and 0xFF).toFloat()
                        g = ((c ushr 8) and 0xFF).toFloat()
                        b = (c and 0xFF).toFloat()
                    }
                })
            }
            Text("R: ${r.toInt()}  G: ${g.toInt()}  B: ${b.toInt()}", color = theme.textSecondary, fontSize = 12.sp)
            Slider(value = r, onValueChange = { r = it }, valueRange = 0f..255f)
            Slider(value = g, onValueChange = { g = it }, valueRange = 0f..255f)
            Slider(value = b, onValueChange = { b = it }, valueRange = 0f..255f)
        }
        ToolSectionCard("Color Formats") {
            val map = linkedMapOf(
                "HEX" to converted.hex,
                "ARGB HEX" to converted.hexArgb,
                "RGB" to "rgb(${converted.r}, ${converted.g}, ${converted.b})",
                "RGBA" to "rgba(${converted.r}, ${converted.g}, ${converted.b}, ${String.format(Locale.US, "%.2f", converted.a / 255.0)})",
                "HSL" to converted.hsl,
                "HSV" to converted.hsv,
                "Contrast on Black" to String.format(Locale.US, "%.2f:1", converted.contrastOnBlack),
                "Contrast on White" to String.format(Locale.US, "%.2f:1", converted.contrastOnWhite)
            )
            map.forEach { (k, v) ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) { ToolKeyValueRow(k, v) }
                    IconButton(onClick = { status = copyToolText(context, k, v) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy $k", tint = theme.accent, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

// 39. Unit Converter
@Composable
fun UnitConverterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    var category by remember { mutableStateOf("Data") }
    var valueText by remember { mutableStateOf("16") }
    var unit by remember { mutableStateOf("MB") }

    val units = when (category) {
        "Data" -> listOf("B", "KB", "MB", "GB", "KiB", "MiB", "GiB")
        "Display" -> listOf("dp", "sp", "px")
        else -> listOf("ms", "s", "min", "hr", "day")
    }
    if (unit !in units) unit = units.first()
    val numeric = valueText.toDoubleOrNull() ?: 0.0
    val results = when (category) {
        "Data" -> ResearchAndProductivityEngine.convertDataBytes(numeric, unit)
        "Display" -> ResearchAndProductivityEngine.convertDisplayUnits(numeric, unit, density.density, density.fontScale)
        else -> ResearchAndProductivityEngine.convertTimeUnits(numeric, unit)
    }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Developer Unit Converter") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Data", "Display", "Time").forEach { c -> ToolSelectableChip(c, category == c) { category = c } }
            }
            ToolTextField(valueText, { valueText = it }, "Input Value", singleLine = true, monospace = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                units.forEach { u -> ToolSelectableChip(u, unit == u) { unit = u } }
            }
        }
        ToolSectionCard("Results") {
            results.forEach { (k, v) -> ToolKeyValueRow(k, v) }
        }
    }
}

// 40. QR Code Generator (pure-Kotlin ISO/IEC 18004)
@Composable
fun QrCodeGeneratorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("https://metatools.local/info") }
    var ecc by remember { mutableStateOf(QrCodeEncoder.EccLevel.M) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val qrResult = remember(text, ecc) { QrCodeEncoder.encode(text, ecc) }
    val exportPng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val matrix = qrResult.getOrNull() ?: return@rememberLauncherForActivityResult
        uri?.let {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val bmp = QrCodeEncoder.renderBitmap(matrix, 720)
                        context.contentResolver.openOutputStream(it)?.use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                        } ?: error("Cannot open output stream.")
                        bmp.recycle()
                    }
                }.onSuccess { status = "Exported QR PNG image." }.onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("QR Payload", "Generated completely offline (ISO/IEC 18004, Versions 1–10).") {
            ToolTextField(text, { text = it }, "Text or URL", minLines = 2, maxLines = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSelectableChip("ECC L (7%)", ecc == QrCodeEncoder.EccLevel.L) { ecc = QrCodeEncoder.EccLevel.L }
                ToolSelectableChip("ECC M (15%)", ecc == QrCodeEncoder.EccLevel.M) { ecc = QrCodeEncoder.EccLevel.M }
            }
            ToolPrimaryButton("Export PNG", { exportPng.launch("metatools_qr.png") }, icon = Icons.Default.FileUpload, enabled = qrResult.isSuccess)
        }
        qrResult.onSuccess { matrix ->
            ToolSectionCard("Live QR Preview (v${matrix.version}, ${matrix.size}×${matrix.size})") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(
                        modifier = Modifier
                            .size(230.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .padding(12.dp)
                    ) {
                        val cell = size.width / matrix.size.toFloat()
                        for (y in 0 until matrix.size) {
                            for (x in 0 until matrix.size) {
                                if (matrix.modules[y][x]) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(x * cell, y * cell),
                                        size = Size(cell + 0.5f, cell + 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }.onFailure { e ->
            ToolSectionCard("Cannot Encode QR") { Text(e.message ?: "Payload invalid.", color = Color(0xFFFF6B6B), fontSize = 12.5.sp) }
        }
    }
}
