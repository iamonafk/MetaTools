package com.example.data.jsonviewer

import com.example.model.JsonDiagnostic
import com.example.model.JsonFlatRow
import com.example.model.JsonNodeType
import com.example.model.JsonParseResult
import com.example.model.JsonSearchFilter
import com.example.model.JsonSearchMatch
import com.example.model.JsonSearchScope
import com.example.model.JsonStats
import com.example.model.JsonTreeNode
import java.util.Locale
import java.util.regex.Pattern

/**
 * Pure-Kotlin strict JSON parser, virtualized tree builder, path engine, duplicate-key detector,
 * line:column diagnostic reporter, advanced searcher, formatter, validator, schema generator,
 * and CSV/XML exporter powering JSON Viewer Pro.
 */
object JsonViewerEngine {

    private class Cursor(val src: String) {
        var pos = 0
        var line = 1
        var col = 1
        var nodeSeq = 0
        var objects = 0
        var arrays = 0
        var strings = 0
        var numbers = 0
        var booleans = 0
        var nulls = 0
        var maxDepth = 0
        var duplicateKeys = 0
        val diagnostics = mutableListOf<JsonDiagnostic>()

        fun eof(): Boolean = pos >= src.length
        fun peek(): Char = if (eof()) '\u0000' else src[pos]
        fun advance(): Char {
            val c = src[pos++]
            if (c == '\n') { line++; col = 1 } else col++
            return c
        }
        fun skipWs() {
            while (!eof()) {
                when (src[pos]) {
                    ' ', '\t', '\r', '\n', '\uFEFF' -> advance()
                    else -> return
                }
            }
        }
        fun nextId(): String = "n${++nodeSeq}"
        fun fail(msg: String, path: String): Nothing {
            diagnostics.add(JsonDiagnostic("ERROR", line, col, msg, path))
            throw JsonParseException(msg, line, col, path)
        }
    }

    class JsonParseException(msg: String, val line: Int, val col: Int, val path: String) : Exception("$msg (Line $line, Col $col)")

    fun parse(rawInput: String, maxDepthGuard: Int = 64): JsonParseResult {
        val startMs = System.currentTimeMillis()
        val text = rawInput.removePrefix("\uFEFF")
        val byteCount = text.toByteArray(Charsets.UTF_8).size
        val lineCount = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1
        val hasQe = text.contains("\"_qe_overrides_\"")
        val isBackup = hasQe || (text.contains("\"stable_id\"") || text.contains("\"subflags\""))

        if (text.isBlank()) {
            val stats = JsonStats(totalBytes = byteCount, lineCount = lineCount, isMetaConfigBackup = isBackup, hasQeOverrides = hasQe)
            return JsonParseResult(
                root = null,
                diagnostics = listOf(JsonDiagnostic("WARNING", 1, 1, "Document is empty.")),
                stats = stats,
                parseTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                isValid = false
            )
        }

        val c = Cursor(text)
        val rootNode = try {
            c.skipWs()
            val n = parseValue(c, key = null, path = "$", depth = 0, maxDepthGuard = maxDepthGuard)
            c.skipWs()
            if (!c.eof()) {
                c.diagnostics.add(JsonDiagnostic("ERROR", c.line, c.col, "Unexpected trailing character '${c.peek()}'.", "$"))
            }
            n
        } catch (_: JsonParseException) {
            null
        } catch (t: Throwable) {
            c.diagnostics.add(JsonDiagnostic("ERROR", c.line, c.col, t.message ?: "Malformed JSON syntax.", "$"))
            null
        }

        val hasErrors = c.diagnostics.any { it.severity == "ERROR" }
        val totalNodes = c.objects + c.arrays + c.strings + c.numbers + c.booleans + c.nulls
        val stats = JsonStats(
            totalBytes = byteCount,
            lineCount = lineCount,
            totalNodes = totalNodes,
            objectCount = c.objects,
            arrayCount = c.arrays,
            stringCount = c.strings,
            numberCount = c.numbers,
            booleanCount = c.booleans,
            nullCount = c.nulls,
            maxDepth = c.maxDepth,
            duplicateKeyCount = c.duplicateKeys,
            topLevelKeys = rootNode?.childCount ?: 0,
            isMetaConfigBackup = isBackup,
            hasQeOverrides = hasQe
        )
        return JsonParseResult(
            root = rootNode,
            diagnostics = c.diagnostics,
            stats = stats,
            parseTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
            isValid = rootNode != null && !hasErrors
        )
    }

    private fun parseValue(c: Cursor, key: String?, path: String, depth: Int, maxDepthGuard: Int): JsonTreeNode {
        if (depth > maxDepthGuard) c.fail("Maximum nesting depth ($maxDepthGuard) exceeded.", path)
        if (depth > c.maxDepth) c.maxDepth = depth
        c.skipWs()
        if (c.eof()) c.fail("Unexpected end of JSON input.", path)
        return when (c.peek()) {
            '{' -> parseObject(c, key, path, depth, maxDepthGuard)
            '[' -> parseArray(c, key, path, depth, maxDepthGuard)
            '"' -> {
                val s = parseString(c, path)
                c.strings++
                JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.STRING, primitiveValue = s)
            }
            't' -> {
                expectLiteral(c, "true", path)
                c.booleans++
                JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.BOOLEAN, primitiveValue = "true")
            }
            'f' -> {
                expectLiteral(c, "false", path)
                c.booleans++
                JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.BOOLEAN, primitiveValue = "false")
            }
            'n' -> {
                expectLiteral(c, "null", path)
                c.nulls++
                JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.NULL, primitiveValue = "null")
            }
            '-', in '0'..'9' -> {
                val num = parseNumber(c, path)
                c.numbers++
                JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.NUMBER, primitiveValue = num)
            }
            else -> c.fail("Unexpected token '${c.peek()}'.", path)
        }
    }

    private fun parseObject(c: Cursor, key: String?, path: String, depth: Int, maxDepthGuard: Int): JsonTreeNode {
        c.advance() // '{'
        c.objects++
        val children = mutableListOf<JsonTreeNode>()
        val seenKeys = HashSet<String>()
        c.skipWs()
        if (!c.eof() && c.peek() == '}') {
            c.advance()
            return JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.OBJECT, childCount = 0, children = emptyList())
        }
        while (true) {
            c.skipWs()
            if (c.eof()) c.fail("Unterminated object — expected '}'.", path)
            if (c.peek() != '"') c.fail("Expected string property key, found '${c.peek()}'.", path)
            val keyLine = c.line
            val keyCol = c.col
            val propName = parseString(c, path)
            val childPath = appendObjectPath(path, propName)
            if (!seenKeys.add(propName)) {
                c.duplicateKeys++
                c.diagnostics.add(
                    JsonDiagnostic("WARNING", keyLine, keyCol, "Duplicate key \"$propName\" inside object.", childPath)
                )
            }
            c.skipWs()
            if (c.eof() || c.advance() != ':') c.fail("Expected ':' after property \"$propName\".", childPath)
            val valueNode = parseValue(c, propName, childPath, depth + 1, maxDepthGuard)
            children.add(valueNode)
            c.skipWs()
            if (c.eof()) c.fail("Unterminated object — expected ',' or '}'.", path)
            when (val sep = c.advance()) {
                ',' -> {
                    c.skipWs()
                    if (!c.eof() && c.peek() == '}') {
                        c.fail("Trailing comma before '}' is invalid in strict JSON.", path)
                    }
                }
                '}' -> return JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.OBJECT, childCount = children.size, children = children)
                else -> c.fail("Expected ',' or '}', found '$sep'.", path)
            }
        }
    }

    private fun parseArray(c: Cursor, key: String?, path: String, depth: Int, maxDepthGuard: Int): JsonTreeNode {
        c.advance() // '['
        c.arrays++
        val children = mutableListOf<JsonTreeNode>()
        c.skipWs()
        if (!c.eof() && c.peek() == ']') {
            c.advance()
            return JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.ARRAY, childCount = 0, children = emptyList())
        }
        var idx = 0
        while (true) {
            val childPath = "$path[$idx]"
            val elem = parseValue(c, "[$idx]", childPath, depth + 1, maxDepthGuard)
            children.add(elem)
            idx++
            c.skipWs()
            if (c.eof()) c.fail("Unterminated array — expected ',' or ']'.", path)
            when (val sep = c.advance()) {
                ',' -> {
                    c.skipWs()
                    if (!c.eof() && c.peek() == ']') {
                        c.fail("Trailing comma before ']' is invalid in strict JSON.", path)
                    }
                }
                ']' -> return JsonTreeNode(c.nextId(), key, path, depth, JsonNodeType.ARRAY, childCount = children.size, children = children)
                else -> c.fail("Expected ',' or ']', found '$sep'.", path)
            }
        }
    }

    private fun parseString(c: Cursor, path: String): String {
        c.advance() // '"'
        val sb = StringBuilder()
        while (!c.eof()) {
            val ch = c.advance()
            when {
                ch == '"' -> return sb.toString()
                ch == '\\' -> {
                    if (c.eof()) c.fail("Incomplete escape sequence.", path)
                    when (val esc = c.advance()) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = buildString {
                                repeat(4) {
                                    if (c.eof()) c.fail("Incomplete \\uXXXX escape.", path)
                                    append(c.advance())
                                }
                            }
                            val code = hex.toIntOrNull(16) ?: c.fail("Invalid unicode escape \\u$hex.", path)
                            sb.append(code.toChar())
                        }
                        else -> c.fail("Invalid escape sequence '\\$esc'.", path)
                    }
                }
                ch.code < 0x20 -> c.fail("Unescaped control character in string.", path)
                else -> sb.append(ch)
            }
        }
        c.fail("Unterminated string literal.", path)
    }

    private fun parseNumber(c: Cursor, path: String): String {
        val start = c.pos
        if (c.peek() == '-') c.advance()
        if (c.eof()) c.fail("Invalid number.", path)
        if (c.peek() == '0') {
            c.advance()
        } else if (c.peek() in '1'..'9') {
            while (!c.eof() && c.peek() in '0'..'9') c.advance()
        } else {
            c.fail("Invalid number format.", path)
        }
        if (!c.eof() && c.peek() == '.') {
            c.advance()
            if (c.eof() || c.peek() !in '0'..'9') c.fail("Expected digit after decimal point.", path)
            while (!c.eof() && c.peek() in '0'..'9') c.advance()
        }
        if (!c.eof() && (c.peek() == 'e' || c.peek() == 'E')) {
            c.advance()
            if (!c.eof() && (c.peek() == '+' || c.peek() == '-')) c.advance()
            if (c.eof() || c.peek() !in '0'..'9') c.fail("Expected digit in exponent.", path)
            while (!c.eof() && c.peek() in '0'..'9') c.advance()
        }
        return c.src.substring(start, c.pos)
    }

    private fun expectLiteral(c: Cursor, lit: String, path: String) {
        for (ch in lit) {
            if (c.eof() || c.advance() != ch) c.fail("Expected '$lit'.", path)
        }
    }

    private fun appendObjectPath(parent: String, prop: String): String {
        val simpleIdent = prop.matches(Regex("^[A-Za-z_][A-Za-z0-9_]*$"))
        return if (simpleIdent) {
            if (parent == "$") "$.$prop" else "$parent.$prop"
        } else {
            val escaped = prop.replace("\\", "\\\\").replace("\"", "\\\"")
            "$parent[\"$escaped\"]"
        }
    }

    // --- Virtualized Flat Tree Rows ---

    fun flattenVisibleRows(
        root: JsonTreeNode?,
        expandedIds: Set<String>,
        matchIds: Set<String> = emptySet(),
        activeMatchId: String? = null
    ): List<JsonFlatRow> {
        if (root == null) return emptyList()
        val out = ArrayList<JsonFlatRow>(256)
        fun walk(node: JsonTreeNode) {
            val expanded = node.isContainer && node.id in expandedIds
            out.add(
                JsonFlatRow(
                    node = node,
                    isExpanded = expanded,
                    isMatch = node.id in matchIds,
                    isActiveMatch = node.id == activeMatchId
                )
            )
            if (expanded) {
                for (child in node.children) walk(child)
            }
        }
        walk(root)
        return out
    }

    fun collectExpandableIds(root: JsonTreeNode?, maxDepth: Int = Int.MAX_VALUE): Set<String> {
        if (root == null) return emptySet()
        val set = HashSet<String>()
        fun walk(node: JsonTreeNode) {
            if (node.isContainer && node.depth <= maxDepth) {
                set.add(node.id)
                node.children.forEach(::walk)
            }
        }
        walk(root)
        return set
    }

    fun collectBranchIds(node: JsonTreeNode): Set<String> {
        val set = HashSet<String>()
        fun walk(n: JsonTreeNode) {
            if (n.isContainer) {
                set.add(n.id)
                n.children.forEach(::walk)
            }
        }
        walk(node)
        return set
    }

    fun ancestorIdsForNode(root: JsonTreeNode?, targetId: String): Set<String> {
        if (root == null) return emptySet()
        val path = mutableListOf<String>()
        fun find(n: JsonTreeNode): Boolean {
            if (n.id == targetId) return true
            if (n.isContainer) {
                path.add(n.id)
                for (c in n.children) {
                    if (find(c)) return true
                }
                path.removeAt(path.lastIndex)
            }
            return false
        }
        find(root)
        return path.toSet()
    }

    fun findNodeByPath(root: JsonTreeNode?, rawQueryPath: String): JsonTreeNode? {
        if (root == null) return null
        val target = rawQueryPath.trim()
            .removePrefix("$.")
            .removePrefix("$")
            .trim()
        if (target.isEmpty()) return root

        // Direct match on formatted path first
        fun direct(n: JsonTreeNode): JsonTreeNode? {
            if (n.path.equals(rawQueryPath.trim(), ignoreCase = false)) return n
            if (n.path.removePrefix("$.").equals(target, ignoreCase = false)) return n
            for (c in n.children) {
                direct(c)?.let { return it }
            }
            return null
        }
        direct(root)?.let { return it }

        // Token-by-token fallback (supports backup.50769[0] style)
        val tokens = Regex("""\[(\d+)\]|\[["']([^"']+)["']\]|([^.\[\]]+)""")
            .findAll(target)
            .map { m -> m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } } }
            .toList()
        var current: JsonTreeNode = root
        for (tok in tokens) {
            val next = if (current.type == JsonNodeType.ARRAY) {
                tok.toIntOrNull()?.let { idx -> current.children.getOrNull(idx) }
            } else {
                current.children.firstOrNull { it.key == tok }
            } ?: return null
            current = next
        }
        return current
    }

    // --- Advanced Search ---

    fun search(
        root: JsonTreeNode?,
        filter: JsonSearchFilter,
        maxMatches: Int = 500,
        isCancelled: () -> Boolean = { false }
    ): List<JsonSearchMatch> {
        if (root == null) return emptyList()
        val hasText = filter.query.isNotBlank()
        if (!hasText && filter.typeFilter == null && !filter.numberOnly && !filter.booleanOnly) {
            return emptyList()
        }
        val regex: Pattern? = if (filter.useRegex && hasText) {
            runCatching {
                Pattern.compile(
                    filter.query,
                    if (filter.caseSensitive) 0 else Pattern.CASE_INSENSITIVE
                )
            }.getOrNull() ?: return emptyList()
        } else null

        val out = mutableListOf<JsonSearchMatch>()
        val needle = if (filter.caseSensitive) filter.query else filter.query.lowercase(Locale.US)

        fun matchesText(candidate: String): Boolean {
            if (!hasText) return true
            if (regex != null) return regex.matcher(candidate).find()
            val hay = if (filter.caseSensitive) candidate else candidate.lowercase(Locale.US)
            return if (filter.exactMatch) hay == needle else hay.contains(needle)
        }

        fun walk(n: JsonTreeNode) {
            if (out.size >= maxMatches || isCancelled()) return
            if (filter.maxDepthFilter != null && n.depth > filter.maxDepthFilter) return

            val typeOk = when {
                filter.numberOnly -> n.type == JsonNodeType.NUMBER
                filter.booleanOnly -> n.type == JsonNodeType.BOOLEAN
                filter.typeFilter != null -> n.type == filter.typeFilter
                else -> true
            }
            if (typeOk) {
                val keyOk = n.key != null && matchesText(n.key)
                val valOk = n.primitiveValue != null && matchesText(n.primitiveValue)
                val hit = when {
                    !hasText -> true
                    filter.scope == JsonSearchScope.KEYS -> keyOk
                    filter.scope == JsonSearchScope.VALUES -> valOk
                    else -> keyOk || valOk
                }
                if (hit) {
                    val preview = when {
                        n.type == JsonNodeType.OBJECT -> "{${n.childCount} keys}"
                        n.type == JsonNodeType.ARRAY -> "[${n.childCount} items]"
                        n.type == JsonNodeType.STRING -> "\"${n.primitiveValue.orEmpty().take(80)}\""
                        else -> n.primitiveValue.orEmpty()
                    }
                    out.add(JsonSearchMatch(n.id, n.path, n.key, preview, n.type))
                }
            }
            for (c in n.children) walk(c)
        }
        walk(root)
        return out
    }

    // --- Serialization, Beautify, Minify & Sort Keys ---

    fun serializeNode(node: JsonTreeNode, indentSpaces: Int = 2, sortKeys: Boolean = false): String {
        val sb = StringBuilder()
        val unit = when {
            indentSpaces < 0 -> "\t"
            indentSpaces == 0 -> ""
            else -> " ".repeat(indentSpaces)
        }
        val pretty = indentSpaces != 0

        fun writeStr(s: String) {
            sb.append('"')
            for (ch in s) {
                when (ch) {
                    '"' -> sb.append("\\\"")
                    '\\' -> sb.append("\\\\")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> if (ch.code < 0x20) sb.append("\\u%04x".format(ch.code)) else sb.append(ch)
                }
            }
            sb.append('"')
        }

        fun writeNode(n: JsonTreeNode, level: Int) {
            when (n.type) {
                JsonNodeType.STRING -> writeStr(n.primitiveValue.orEmpty())
                JsonNodeType.NUMBER, JsonNodeType.BOOLEAN, JsonNodeType.NULL -> sb.append(n.primitiveValue ?: "null")
                JsonNodeType.OBJECT -> {
                    val kids = if (sortKeys) n.children.sortedBy { it.key.orEmpty().lowercase(Locale.US) } else n.children
                    if (kids.isEmpty()) { sb.append("{}"); return }
                    sb.append('{')
                    if (pretty) sb.append('\n')
                    kids.forEachIndexed { idx, child ->
                        if (pretty) repeat(level + 1) { sb.append(unit) }
                        writeStr(child.key.orEmpty())
                        sb.append(if (pretty) ": " else ":")
                        writeNode(child, level + 1)
                        if (idx < kids.lastIndex) sb.append(',')
                        if (pretty) sb.append('\n')
                    }
                    if (pretty) repeat(level) { sb.append(unit) }
                    sb.append('}')
                }
                JsonNodeType.ARRAY -> {
                    if (n.children.isEmpty()) { sb.append("[]"); return }
                    sb.append('[')
                    if (pretty) sb.append('\n')
                    n.children.forEachIndexed { idx, child ->
                        if (pretty) repeat(level + 1) { sb.append(unit) }
                        writeNode(child, level + 1)
                        if (idx < n.children.lastIndex) sb.append(',')
                        if (pretty) sb.append('\n')
                    }
                    if (pretty) repeat(level) { sb.append(unit) }
                    sb.append(']')
                }
            }
        }
        writeNode(node, 0)
        return sb.toString()
    }

    fun format(raw: String, indentSpaces: Int = 2, sortKeys: Boolean = false): Result<String> = runCatching {
        val parsed = parse(raw)
        val root = parsed.root ?: error(parsed.diagnostics.firstOrNull()?.message ?: "Invalid JSON syntax.")
        serializeNode(root, indentSpaces, sortKeys)
    }

    // --- Export / Conversion Utilities ---

    fun toDraft07Schema(node: JsonTreeNode, title: String = "GeneratedSchema"): String {
        fun schemaOf(n: JsonTreeNode): Map<String, Any> = when (n.type) {
            JsonNodeType.STRING -> mapOf("type" to "string")
            JsonNodeType.NUMBER -> mapOf("type" to if (n.primitiveValue?.contains(Regex("[.eE]")) == true) "number" else "integer")
            JsonNodeType.BOOLEAN -> mapOf("type" to "boolean")
            JsonNodeType.NULL -> mapOf("type" to "null")
            JsonNodeType.ARRAY -> {
                val itemSchema = n.children.firstOrNull()?.let { schemaOf(it) } ?: emptyMap()
                if (itemSchema.isEmpty()) mapOf("type" to "array")
                else mapOf("type" to "array", "items" to itemSchema)
            }
            JsonNodeType.OBJECT -> {
                val props = linkedMapOf<String, Any>()
                n.children.forEach { child -> props[child.key.orEmpty()] = schemaOf(child) }
                mapOf(
                    "type" to "object",
                    "properties" to props,
                    "required" to n.children.map { it.key.orEmpty() }
                )
            }
        }
        val rootMap = linkedMapOf<String, Any>(
            "\$schema" to "http://json-schema.org/draft-07/schema#",
            "title" to title
        )
        rootMap.putAll(schemaOf(node))
        return org.json.JSONObject(rootMap).toString(2)
    }

    fun toCsv(root: JsonTreeNode): String {
        val rows = if (root.type == JsonNodeType.ARRAY) {
            root.children
        } else {
            listOf(root)
        }
        fun csvCell(v: String): String {
            val escaped = v.replace("\"", "\"\"")
            return if (v.contains(',') || v.contains('"') || v.contains('\n')) "\"$escaped\"" else escaped
        }
        val objectRows = rows.filter { it.type == JsonNodeType.OBJECT }
        return if (objectRows.isNotEmpty()) {
            val headers = linkedSetOf<String>()
            objectRows.forEach { obj -> obj.children.forEach { headers.add(it.key.orEmpty()) } }
            buildString {
                appendLine(headers.joinToString(",") { csvCell(it) })
                objectRows.forEach { obj ->
                    val map = obj.children.associateBy { it.key.orEmpty() }
                    appendLine(headers.joinToString(",") { h ->
                        val cell = map[h]
                        val text = when {
                            cell == null -> ""
                            cell.isContainer -> serializeNode(cell, indentSpaces = 0)
                            else -> cell.primitiveValue.orEmpty()
                        }
                        csvCell(text)
                    })
                }
            }
        } else {
            buildString {
                appendLine("path,type,value")
                fun walk(n: JsonTreeNode) {
                    if (!n.isContainer) appendLine("${csvCell(n.path)},${n.type.label},${csvCell(n.primitiveValue.orEmpty())}")
                    n.children.forEach(::walk)
                }
                walk(root)
            }
        }
    }

    fun toXml(node: JsonTreeNode, rootTag: String = "root"): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        fun safeTag(raw: String): String {
            val cleaned = raw.replace(Regex("[^A-Za-z0-9_.-]"), "_")
            return if (cleaned.isEmpty() || cleaned.first().isDigit()) "n_$cleaned" else cleaned
        }
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        fun write(n: JsonTreeNode, tag: String, depth: Int) {
            val pad = "  ".repeat(depth)
            val t = safeTag(tag)
            when (n.type) {
                JsonNodeType.OBJECT -> {
                    if (n.children.isEmpty()) sb.appendLine("$pad<$t />")
                    else {
                        sb.appendLine("$pad<$t>")
                        n.children.forEach { write(it, it.key ?: "entry", depth + 1) }
                        sb.appendLine("$pad</$t>")
                    }
                }
                JsonNodeType.ARRAY -> {
                    sb.appendLine("$pad<$t>")
                    n.children.forEach { write(it, "item", depth + 1) }
                    sb.appendLine("$pad</$t>")
                }
                else -> sb.appendLine("$pad<$t>${esc(n.primitiveValue.orEmpty())}</$t>")
            }
        }
        write(node, rootTag, 0)
        return sb.toString()
    }
}
