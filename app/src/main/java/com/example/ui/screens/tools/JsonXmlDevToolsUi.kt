package com.example.ui.screens.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.tools.AdvancedToolsStore
import com.example.data.tools.JsonCompareEntry
import com.example.data.tools.JsonPathMatch
import com.example.data.tools.JsonTreeNode
import com.example.data.tools.JsonValidationResult
import com.example.data.tools.JsonXmlDevToolsEngine
import com.example.data.tools.XmlTreeNode
import com.example.model.AdvancedToolId
import com.example.ui.theme.LocalMetaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 11. JSON Formatter
@Composable
fun JsonFormatterScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var undoStack by remember { mutableStateOf<List<String>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<String>>(emptyList()) }
    var indent by remember { mutableIntStateOf(2) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        val payload = com.example.data.filemanager.MetaToolsFileRouter.pendingPayload.value
        if (payload?.action == com.example.model.FmCrossToolAction.JSON_FORMATTER) {
            com.example.data.filemanager.MetaToolsFileRouter.consume(payload.requestId)
            withContext(Dispatchers.IO) { com.example.data.filemanager.MetaToolsFileRouter.readTextSafe(context, payload) }
                .onSuccess { input = it; status = "Loaded ${payload.displayName}." }
                .onFailure { error = it.message }
        }
    }

    fun applyTransform(next: String, label: String) {
        undoStack = undoStack + input
        redoStack = emptyList()
        input = next
        status = label; error = null
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { scope.launch { withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess { applyTransform(it, "Imported JSON.") }.onFailure { error = it.message } } }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            scope.launch {
                withContext(Dispatchers.IO) { writeUriTextSafe(context, it, input) }
                    .onSuccess { status = "Saved formatted JSON."; AdvancedToolsStore.recordActivity(context, toolId.key, "Export", "Saved ${input.length} chars") }
                    .onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null },
        headerActions = {
            IconButton(onClick = { if (undoStack.isNotEmpty()) { redoStack = redoStack + input; input = undoStack.last(); undoStack = undoStack.dropLast(1) } }, enabled = undoStack.isNotEmpty()) {
                Icon(Icons.Default.Undo, contentDescription = "Undo")
            }
            IconButton(onClick = { if (redoStack.isNotEmpty()) { undoStack = undoStack + input; input = redoStack.last(); redoStack = redoStack.dropLast(1) } }, enabled = redoStack.isNotEmpty()) {
                Icon(Icons.Default.Redo, contentDescription = "Redo")
            }
        }
    ) {
        ToolSectionCard("Indent & Actions") {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolSelectableChip("2 Spaces", indent == 2) { indent = 2 }
                ToolSelectableChip("4 Spaces", indent == 4) { indent = 4 }
                ToolSecondaryButton("Import", { importer.launch(arrayOf("application/json", "text/*")) }, icon = Icons.Default.FileOpen)
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Beautify", {
                    JsonXmlDevToolsEngine.formatJson(input, indent).onSuccess { applyTransform(it, "Beautified with $indent spaces.") }.onFailure { error = it.message }
                })
                ToolSecondaryButton("Minify", {
                    JsonXmlDevToolsEngine.minifyJson(input).onSuccess { applyTransform(it, "Minified to single line.") }.onFailure { error = it.message }
                })
                ToolSecondaryButton("Copy", { status = copyToolText(context, "JSON", input) }, icon = Icons.Default.ContentCopy)
                ToolSecondaryButton("Export", { exporter.launch("formatted.json") }, icon = Icons.Default.FileUpload, enabled = input.isNotBlank())
            }
        }
        ToolTextField(input, { input = it }, "JSON Document", minLines = 10, maxLines = 24, monospace = true, placeholder = "{\n  \"key\": \"value\"\n}")
    }
}

// 12. JSON Path Finder
@Composable
fun JsonPathFinderScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var raw by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<JsonPathMatch>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Search JSON Paths") {
            ToolTextField(raw, { raw = it }, "JSON Input", minLines = 5, maxLines = 10, monospace = true)
            ToolTextField(query, { query = it }, "Key or value keyword (blank lists all)", singleLine = true)
            ToolPrimaryButton("Find Paths", {
                JsonXmlDevToolsEngine.findJsonPaths(raw, query).onSuccess {
                    matches = it; status = "Found ${it.size} path(s)."; error = null
                }.onFailure { error = it.message }
            }, icon = Icons.Default.Search)
        }
        if (matches.isEmpty()) {
            ToolEmptyState(Icons.Default.Search, "No paths listed", "Paste JSON and tap Find Paths.")
        } else {
            matches.forEach { m ->
                ToolSectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.path, color = theme.accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(m.preview, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp)
                        }
                        ToolBadgeChip(m.valueType)
                        IconButton(onClick = { status = copyToolText(context, "JSONPath", m.path) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy path", tint = theme.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// 13. JSON Schema Generator
@Composable
fun JsonSchemaGeneratorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("MetaTools Schema") }
    var schema by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { scope.launch { withContext(Dispatchers.IO) { writeUriTextSafe(context, it, schema) }.onSuccess { status = "Saved schema JSON." }.onFailure { error = it.message } } }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Generate Draft-07 Schema") {
            ToolTextField(title, { title = it }, "Schema Title", singleLine = true)
            ToolTextField(raw, { raw = it }, "Sample JSON Document", minLines = 5, maxLines = 10, monospace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Generate", {
                    JsonXmlDevToolsEngine.generateJsonSchema(raw, title).onSuccess {
                        schema = it; status = "Generated Draft-07 JSON Schema."; error = null
                    }.onFailure { error = it.message }
                })
                ToolSecondaryButton("Copy", { status = copyToolText(context, "Schema", schema) }, enabled = schema.isNotBlank(), icon = Icons.Default.ContentCopy)
                ToolSecondaryButton("Export", { exporter.launch("generated.schema.json") }, enabled = schema.isNotBlank(), icon = Icons.Default.FileUpload)
            }
        }
        if (schema.isNotBlank()) ToolSectionCard("Generated Schema") { ToolMonospaceBox(schema) }
    }
}

// 14. JSON Validator Pro
@Composable
fun JsonValidatorProScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    var raw by remember { mutableStateOf("") }
    var schema by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<JsonValidationResult?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        val payload = com.example.data.filemanager.MetaToolsFileRouter.pendingPayload.value
        if (payload?.action == com.example.model.FmCrossToolAction.JSON_VALIDATOR) {
            com.example.data.filemanager.MetaToolsFileRouter.consume(payload.requestId)
            withContext(Dispatchers.IO) { com.example.data.filemanager.MetaToolsFileRouter.readTextSafe(context, payload) }
                .onSuccess { raw = it; result = JsonXmlDevToolsEngine.validateJsonPro(it, schema) }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier) {
        ToolSectionCard("Validate Syntax, Structure & Schema") {
            ToolTextField(raw, { raw = it }, "JSON Document", minLines = 5, maxLines = 10, monospace = true)
            ToolTextField(schema, { schema = it }, "Optional JSON Schema (Draft-07)", minLines = 3, maxLines = 6, monospace = true)
            ToolPrimaryButton("Validate JSON", {
                result = JsonXmlDevToolsEngine.validateJsonPro(raw, schema)
            })
        }
        result?.let { r ->
            ToolSectionCard(if (r.isValid) "Valid JSON" else "Validation Failed") {
                ToolKeyValueRow("Root Type", r.rootType)
                ToolKeyValueRow("Total Keys", "${r.totalKeys}")
                ToolKeyValueRow("Max Nesting Depth", "${r.maxDepth}")
                r.issues.forEach { issue ->
                    val c = if (issue.severity == "ERROR") Color(0xFFFF6B6B) else Color(0xFFFFB74D)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ToolBadgeChip("${issue.severity} L${issue.line}:C${issue.column}", c)
                        Text(issue.message, color = theme.textPrimary, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// 15. JSON Tree Viewer
@Composable
fun JsonTreeViewerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var raw by remember { mutableStateOf("") }
    var rootNode by remember { mutableStateOf<JsonTreeNode?>(null) }
    val expanded = remember { mutableStateMapOf<String, Boolean>("$" to true) }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Load JSON Tree") {
            ToolTextField(raw, { raw = it }, "JSON Input", minLines = 4, maxLines = 8, monospace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Build Tree", {
                    JsonXmlDevToolsEngine.buildJsonTree(raw).onSuccess {
                        rootNode = it; expanded["$"] = true; error = null; status = "Tree ready."
                    }.onFailure { error = it.message }
                })
                ToolTextField(search, { search = it }, "Highlight key", singleLine = true, modifier = Modifier.weight(1f))
            }
        }
        rootNode?.let { node ->
            ToolSectionCard("Interactive Tree") {
                RenderJsonTreeNode(node, 0, search.trim().lowercase(), expanded) { path ->
                    status = copyToolText(context, "JSONPath", path)
                }
            }
        }
    }
}

@Composable
private fun RenderJsonTreeNode(
    node: JsonTreeNode,
    depth: Int,
    query: String,
    expanded: MutableMap<String, Boolean>,
    onCopyPath: (String) -> Unit
) {
    val theme = LocalMetaTheme.current
    val isExpanded = expanded[node.path] ?: false
    val matches = query.isNotEmpty() && (node.label.lowercase().contains(query) || node.valuePreview.lowercase().contains(query))
    Column(modifier = Modifier.padding(start = (depth * 12).dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { if (node.children.isNotEmpty()) expanded[node.path] = !isExpanded else onCopyPath(node.path) }
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (node.children.isNotEmpty()) {
                Icon(
                    if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Toggle node",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Spacer(Modifier.width(16.dp))
            }
            Text(
                node.label,
                color = if (matches) Color(0xFFFFC107) else theme.accent,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(": ${node.valuePreview}", color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
        }
        if (isExpanded && node.children.isNotEmpty()) {
            node.children.take(60).forEach { child ->
                RenderJsonTreeNode(child, depth + 1, query, expanded, onCopyPath)
            }
        }
    }
}

// 16. JSON Compare
@Composable
fun JsonCompareScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    var docTexts by remember { mutableStateOf(listOf("", "")) }
    var diffs by remember { mutableStateOf<List<JsonCompareEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        val payload = com.example.data.filemanager.MetaToolsFileRouter.pendingPayload.value
        if (payload?.action == com.example.model.FmCrossToolAction.JSON_COMPARE) {
            com.example.data.filemanager.MetaToolsFileRouter.consume(payload.requestId)
            withContext(Dispatchers.IO) { com.example.data.filemanager.MetaToolsFileRouter.readTextSafe(context, payload) }
                .onSuccess { loaded -> docTexts = docTexts.toMutableList().also { it[0] = loaded } }
                .onFailure { error = it.message }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, errorMessage = error, onDismissMessages = { error = null }) {
        ToolSectionCard("Multi-Document JSON Compare", "Compare 2 or more JSON documents against Document 1 (baseline).") {
            docTexts.forEachIndexed { idx, txt ->
                ToolTextField(txt, { v -> docTexts = docTexts.toMutableList().also { it[idx] = v } }, if (idx == 0) "Document 1 (Baseline)" else "Document ${idx + 1}", minLines = 3, maxLines = 6, monospace = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Add Doc", { if (docTexts.size < 5) docTexts = docTexts + "" }, icon = Icons.Default.Add)
                ToolPrimaryButton("Compare All", {
                    val named = docTexts.mapIndexed { i, t -> "Doc ${i + 1}" to t }
                    JsonXmlDevToolsEngine.compareJsonDocuments(named).onSuccess {
                        diffs = it; error = null
                    }.onFailure { error = it.message }
                })
            }
        }
        if (diffs.isNotEmpty()) {
            diffs.take(150).forEach { d ->
                val c = when (d.status) {
                    "ADDED" -> Color(0xFF4CAF50)
                    "REMOVED" -> Color(0xFFFF6B6B)
                    else -> Color(0xFFFFB74D)
                }
                ToolSectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${d.documentLabel} • ${d.path}", color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                        ToolBadgeChip(d.status, c)
                    }
                    Text("Base: ${d.baselineValue}", color = theme.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Text("Other: ${d.otherValue}", color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }
    }
}

// 17. XML Viewer
@Composable
fun XmlViewerScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var raw by remember { mutableStateOf("<manifest package=\"com.example\">\n  <application label=\"MetaTools\" />\n</manifest>") }
    var tree by remember { mutableStateOf<XmlTreeNode?>(null) }
    var formatted by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var showRaw by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        val payload = com.example.data.filemanager.MetaToolsFileRouter.pendingPayload.value
        if (payload?.action == com.example.model.FmCrossToolAction.XML_VIEWER) {
            com.example.data.filemanager.MetaToolsFileRouter.consume(payload.requestId)
            withContext(Dispatchers.IO) { com.example.data.filemanager.MetaToolsFileRouter.readTextSafe(context, payload) }
                .onSuccess { loaded ->
                    raw = loaded
                    JsonXmlDevToolsEngine.parseXmlTree(loaded).onSuccess { (root, _) ->
                        tree = root; formatted = JsonXmlDevToolsEngine.formatXml(root); error = null
                    }.onFailure { error = it.message }
                }
                .onFailure { error = it.message }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { scope.launch { withContext(Dispatchers.IO) { readUriTextSafe(context, it) }.onSuccess { raw = it }.onFailure { error = it.message } } }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, errorMessage = error, onDismissMessages = { error = null }) {
        ToolSectionCard("XML Input") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolSecondaryButton("Import XML", { picker.launch(arrayOf("text/xml", "application/xml", "text/*")) }, icon = Icons.Default.FileOpen)
                ToolPrimaryButton("Parse & Format", {
                    JsonXmlDevToolsEngine.parseXmlTree(raw).onSuccess { (root, _) ->
                        tree = root; formatted = JsonXmlDevToolsEngine.formatXml(root); error = null
                    }.onFailure { error = it.message }
                })
                ToolSelectableChip(if (showRaw) "Formatted" else "Tree", true) { showRaw = !showRaw }
            }
            ToolTextField(raw, { raw = it }, "XML Document", minLines = 5, maxLines = 10, monospace = true)
            ToolTextField(search, { search = it }, "Search tag, attribute, or text", singleLine = true)
        }
        if (tree != null) {
            ToolSectionCard("XML View") {
                if (showRaw) ToolMonospaceBox(formatted)
                else RenderXmlNode(tree!!, 0, search.trim().lowercase())
            }
        }
    }
}

@Composable
private fun RenderXmlNode(node: XmlTreeNode, depth: Int, query: String) {
    val theme = LocalMetaTheme.current
    var expanded by remember(node.tag, depth) { mutableStateOf(depth < 2) }
    val match = query.isNotEmpty() && (node.tag.lowercase().contains(query) || node.text.lowercase().contains(query) || node.attributes.any { it.key.lowercase().contains(query) || it.value.lowercase().contains(query) })
    Column(modifier = Modifier.padding(start = (depth * 12).dp)) {
        Row(modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (node.children.isNotEmpty()) {
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(16.dp))
            }
            Text("<${node.tag}>", color = if (match) Color(0xFFFFC107) else theme.accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (node.attributes.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(node.attributes.entries.joinToString(" ") { "${it.key}=\"${it.value}\"" }, color = theme.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }
        if (expanded) {
            if (node.text.isNotBlank()) Text(node.text, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, modifier = Modifier.padding(start = 16.dp))
            node.children.forEach { RenderXmlNode(it, depth + 1, query) }
        }
    }
}

// 18. XML to JSON Converter
@Composable
fun XmlToJsonScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val theme = LocalMetaTheme.current
    var raw by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        val payload = com.example.data.filemanager.MetaToolsFileRouter.pendingPayload.value
        if (payload?.action == com.example.model.FmCrossToolAction.XML_TO_JSON) {
            com.example.data.filemanager.MetaToolsFileRouter.consume(payload.requestId)
            withContext(Dispatchers.IO) { com.example.data.filemanager.MetaToolsFileRouter.readTextSafe(context, payload) }
                .onSuccess { loaded -> raw = loaded; status = "Loaded ${payload.displayName}." }
                .onFailure { error = it.message }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Convert XML to JSON") {
            ToolTextField(raw, { raw = it }, "XML Input", minLines = 5, maxLines = 10, monospace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Convert", {
                    JsonXmlDevToolsEngine.convertXmlToJson(raw).onSuccess {
                        output = it.json; notes = it.notes; error = null; status = "Converted XML to JSON."
                    }.onFailure { error = it.message }
                })
                ToolSecondaryButton("Copy JSON", { status = copyToolText(context, "Converted JSON", output) }, enabled = output.isNotBlank(), icon = Icons.Default.ContentCopy)
            }
        }
        if (notes.isNotEmpty()) {
            ToolSectionCard("Conversion Notes & Limitations") {
                notes.forEach { Text("• $it", color = theme.textSecondary, fontSize = 12.sp) }
            }
        }
        if (output.isNotBlank()) ToolSectionCard("JSON Output") { ToolMonospaceBox(output) }
    }
}

// 19. Base64 Encoder/Decoder
@Composable
fun Base64ToolScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var urlSafe by remember { mutableStateOf(false) }
    var noWrap by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val b = context.contentResolver.openInputStream(it)?.use { s -> s.readBytes() } ?: error("Cannot read file.")
                        require(b.size <= 2 * 1024 * 1024) { "File exceeds 2 MB Base64 text limit." }
                        JsonXmlDevToolsEngine.encodeBase64(b, urlSafe, noWrap)
                    }
                }.onSuccess { output = it; status = "Encoded file to Base64."; error = null }.onFailure { error = it.message }
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, errorMessage = error, onDismissMessages = { status = null; error = null }) {
        ToolSectionCard("Base64 Options") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("URL-Safe Alphabet", color = theme.textPrimary, fontSize = 13.sp)
                Switch(checked = urlSafe, onCheckedChange = { urlSafe = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("No Line Wrapping", color = theme.textPrimary, fontSize = 13.sp)
                Switch(checked = noWrap, onCheckedChange = { noWrap = it })
            }
            ToolTextField(input, { input = it }, "Input Text or Base64", minLines = 4, maxLines = 8, monospace = true)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Encode", { output = JsonXmlDevToolsEngine.encodeBase64(input.toByteArray(Charsets.UTF_8), urlSafe, noWrap); status = "Encoded UTF-8 text."; error = null })
                ToolSecondaryButton("Decode", {
                    JsonXmlDevToolsEngine.decodeBase64(input, urlSafe).onSuccess { output = it.toString(Charsets.UTF_8); status = "Decoded Base64 text."; error = null }.onFailure { error = "Invalid Base64: ${it.message}" }
                })
                ToolSecondaryButton("Encode File", { filePicker.launch(arrayOf("*/*")) }, icon = Icons.Default.FileOpen)
            }
        }
        if (output.isNotBlank()) {
            ToolSectionCard("Result") {
                ToolMonospaceBox(output.take(6000))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolSecondaryButton("Copy", { status = copyToolText(context, "Base64", output) }, icon = Icons.Default.ContentCopy)
                    ToolSecondaryButton("Share", { shareToolText(context, "Base64 Result", output) }, icon = Icons.Default.Share)
                }
            }
        }
    }
}

// 20. Hash Generator
@Composable
fun HashGeneratorScreen(toolId: AdvancedToolId, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = LocalMetaTheme.current
    var text by remember { mutableStateOf("") }
    var expected by remember { mutableStateOf("") }
    var hashes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var sourceLabel by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(it)?.use { s -> s.readBytes() } ?: ByteArray(0)
                    JsonXmlDevToolsEngine.computeHashes(bytes)
                }
                hashes = res; sourceLabel = queryUriDisplayName(context, it); status = "Computed hashes for file."
            }
        }
    }

    AdvancedToolScaffold(toolId, onBack, modifier, statusMessage = status, onDismissMessages = { status = null }) {
        ToolSectionCard("Hash Input") {
            ToolTextField(text, { text = it }, "Text to Hash", minLines = 3, maxLines = 6, monospace = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolPrimaryButton("Hash Text", {
                    hashes = JsonXmlDevToolsEngine.computeHashes(text.toByteArray(Charsets.UTF_8))
                    sourceLabel = "Text (${text.toByteArray(Charsets.UTF_8).size} B)"
                })
                ToolSecondaryButton("Hash File", { picker.launch(arrayOf("*/*")) }, icon = Icons.Default.FileOpen)
            }
            ToolTextField(expected, { expected = it }, "Verify Expected Checksum (optional)", singleLine = true, monospace = true)
        }
        if (hashes.isNotEmpty()) {
            ToolSectionCard("Digests ($sourceLabel)") {
                hashes.forEach { (algo, hex) ->
                    val matchesExpected = expected.isNotBlank() && expected.trim().equals(hex, ignoreCase = true)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(algo, color = theme.accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                if (matchesExpected) ToolBadgeChip("MATCH", Color(0xFF4CAF50))
                            }
                            IconButton(onClick = { status = copyToolText(context, algo, hex) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy $algo", tint = theme.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                        ToolMonospaceBox(hex)
                    }
                }
            }
        }
    }
}
