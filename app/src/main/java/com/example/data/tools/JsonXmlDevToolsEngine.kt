package com.example.data.tools

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.security.MessageDigest
import java.util.Locale

data class JsonPathMatch(
    val path: String,
    val valueType: String,
    val preview: String
)

data class JsonValidationIssue(
    val severity: String, // ERROR, WARNING
    val line: Int,
    val column: Int,
    val message: String
)

data class JsonValidationResult(
    val isValid: Boolean,
    val rootType: String,
    val totalKeys: Int,
    val maxDepth: Int,
    val issues: List<JsonValidationIssue>
)

data class JsonTreeNode(
    val path: String,
    val label: String,
    val valueType: String,
    val valuePreview: String,
    val rawJson: String,
    val children: List<JsonTreeNode> = emptyList()
)

data class JsonCompareEntry(
    val path: String,
    val status: String, // ADDED, REMOVED, CHANGED
    val baselineValue: String,
    val otherValue: String,
    val documentLabel: String
)

data class XmlTreeNode(
    val tag: String,
    val attributes: Map<String, String>,
    val text: String,
    val children: List<XmlTreeNode>
)

data class XmlToJsonResult(
    val json: String,
    val notes: List<String>
)

object JsonXmlDevToolsEngine {

    // ---- JSON Formatter ----
    fun formatJson(raw: String, indentSpaces: Int = 2): Result<String> = runCatching {
        val t = raw.trim()
        require(t.isNotEmpty()) { "Input JSON is empty." }
        if (t.startsWith("[")) JSONArray(t).toString(indentSpaces)
        else JSONObject(t).toString(indentSpaces)
    }

    fun minifyJson(raw: String): Result<String> = runCatching {
        val t = raw.trim()
        require(t.isNotEmpty()) { "Input JSON is empty." }
        if (t.startsWith("[")) JSONArray(t).toString()
        else JSONObject(t).toString()
    }

    // ---- JSON Path Finder ----
    fun findJsonPaths(raw: String, query: String, maxResults: Int = 150): Result<List<JsonPathMatch>> = runCatching {
        val t = raw.trim()
        require(t.isNotEmpty()) { "Input JSON is empty." }
        val q = query.trim().lowercase(Locale.ROOT)
        val out = ArrayList<JsonPathMatch>()
        val root: Any = if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
        walkPaths("$", root, q, out, maxResults)
        out
    }

    private fun walkPaths(path: String, node: Any?, query: String, out: MutableList<JsonPathMatch>, max: Int) {
        if (out.size >= max) return
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext() && out.size < max) {
                    val k = keys.next()
                    val childPath = if (k.matches(Regex("^[a-zA-Z_][a-zA-Z0-9_]*$"))) "$path.$k" else "$path[\"$k\"]"
                    val v = node.opt(k)
                    val preview = valuePreview(v)
                    if (query.isEmpty() || k.lowercase(Locale.ROOT).contains(query) || preview.lowercase(Locale.ROOT).contains(query)) {
                        out += JsonPathMatch(childPath, valueTypeName(v), preview)
                    }
                    if (v is JSONObject || v is JSONArray) walkPaths(childPath, v, query, out, max)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= max) break
                    val childPath = "$path[$i]"
                    val v = node.opt(i)
                    val preview = valuePreview(v)
                    if (query.isEmpty() || preview.lowercase(Locale.ROOT).contains(query)) {
                        out += JsonPathMatch(childPath, valueTypeName(v), preview)
                    }
                    if (v is JSONObject || v is JSONArray) walkPaths(childPath, v, query, out, max)
                }
            }
        }
    }

    // ---- JSON Schema Generator (Draft-07) ----
    fun generateJsonSchema(raw: String, title: String = "MetaTools Generated Schema"): Result<String> = runCatching {
        val t = raw.trim()
        require(t.isNotEmpty()) { "Input JSON is empty." }
        val root: Any = if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
        val schema = inferSchema(root).apply {
            put("\$schema", "http://json-schema.org/draft-07/schema#")
            put("title", title)
        }
        schema.toString(2)
    }

    private fun inferSchema(node: Any?): JSONObject {
        val obj = JSONObject()
        when (node) {
            null, JSONObject.NULL -> obj.put("type", "null")
            is Boolean -> obj.put("type", "boolean")
            is Int, is Long -> obj.put("type", "integer")
            is Number -> obj.put("type", "number")
            is String -> obj.put("type", "string")
            is JSONArray -> {
                obj.put("type", "array")
                if (node.length() > 0) {
                    obj.put("items", inferSchema(node.opt(0)))
                }
            }
            is JSONObject -> {
                obj.put("type", "object")
                val props = JSONObject()
                val req = JSONArray()
                node.keys().forEach { k ->
                    props.put(k, inferSchema(node.opt(k)))
                    req.put(k)
                }
                obj.put("properties", props)
                if (req.length() > 0) obj.put("required", req)
            }
            else -> obj.put("type", "string")
        }
        return obj
    }

    // ---- JSON Validator Pro ----
    fun validateJsonPro(raw: String, optionalSchemaJson: String = ""): JsonValidationResult {
        val t = raw.trim()
        if (t.isEmpty()) {
            return JsonValidationResult(false, "None", 0, 0, listOf(JsonValidationIssue("ERROR", 1, 1, "JSON input is empty.")))
        }
        val issues = ArrayList<JsonValidationIssue>()
        val root: Any = try {
            if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
        } catch (e: Exception) {
            val (line, col) = extractLineCol(t, e.message)
            return JsonValidationResult(
                isValid = false,
                rootType = "Invalid",
                totalKeys = 0,
                maxDepth = 0,
                issues = listOf(JsonValidationIssue("ERROR", line, col, e.message ?: "Syntax error"))
            )
        }
        val stats = intArrayOf(0, 0) // keys, maxDepth
        measureJson(root, 1, stats)
        if (stats[1] > 16) {
            issues += JsonValidationIssue("WARNING", 1, 1, "Deep nesting detected (depth ${stats[1]}).")
        }
        // Check duplicate keys in raw string heuristically
        val keyRegex = Regex(""""([^"]+)"\s*:""")
        val counts = keyRegex.findAll(t).map { it.groupValues[1] }.groupingBy { it }.eachCount()
        if (root is JSONObject && t.lines().size < 200) {
            counts.filter { it.value > 1 }.keys.take(5).forEach { dup ->
                issues += JsonValidationIssue("WARNING", 1, 1, "Key \"$dup\" appears ${counts[dup]} times (verify nested objects vs duplicates).")
            }
        }
        // Optional simple schema validation (type & required keys)
        if (optionalSchemaJson.isNotBlank()) {
            runCatching {
                val schema = JSONObject(optionalSchemaJson.trim())
                validateAgainstSchema("$", root, schema, issues)
            }.onFailure {
                issues += JsonValidationIssue("ERROR", 1, 1, "Schema parse error: ${it.message}")
            }
        }
        return JsonValidationResult(
            isValid = issues.none { it.severity == "ERROR" },
            rootType = if (root is JSONArray) "Array (${root.length()})" else "Object (${(root as JSONObject).length()})",
            totalKeys = stats[0],
            maxDepth = stats[1],
            issues = issues
        )
    }

    private fun validateAgainstSchema(path: String, value: Any?, schema: JSONObject, issues: MutableList<JsonValidationIssue>) {
        val expectedType = schema.optString("type")
        if (expectedType.isNotBlank()) {
            val actualType = when (value) {
                null, JSONObject.NULL -> "null"
                is Boolean -> "boolean"
                is Int, is Long -> "integer"
                is Number -> "number"
                is String -> "string"
                is JSONArray -> "array"
                is JSONObject -> "object"
                else -> "string"
            }
            val matches = expectedType == actualType || (expectedType == "number" && actualType == "integer")
            if (!matches) {
                issues += JsonValidationIssue("ERROR", 1, 1, "Schema mismatch at $path: expected '$expectedType' but got '$actualType'.")
            }
        }
        if (value is JSONObject) {
            val req = schema.optJSONArray("required")
            if (req != null) {
                for (i in 0 until req.length()) {
                    val key = req.optString(i)
                    if (!value.has(key)) {
                        issues += JsonValidationIssue("ERROR", 1, 1, "Missing required property '$key' at $path.")
                    }
                }
            }
            val props = schema.optJSONObject("properties")
            props?.keys()?.forEach { k ->
                if (value.has(k)) {
                    props.optJSONObject(k)?.let { childSchema ->
                        validateAgainstSchema("$path.$k", value.opt(k), childSchema, issues)
                    }
                }
            }
        }
    }

    private fun measureJson(node: Any?, depth: Int, stats: IntArray) {
        if (depth > stats[1]) stats[1] = depth
        when (node) {
            is JSONObject -> {
                node.keys().forEach { k ->
                    stats[0]++
                    measureJson(node.opt(k), depth + 1, stats)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    measureJson(node.opt(i), depth + 1, stats)
                }
            }
        }
    }

    private fun extractLineCol(raw: String, errorMsg: String?): Pair<Int, Int> {
        val charMatch = Regex("character\\s+(\\d+)").find(errorMsg.orEmpty())
        val pos = charMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, raw.length) ?: 0
        val before = raw.substring(0, pos)
        val line = before.count { it == '\n' } + 1
        val col = pos - (before.lastIndexOf('\n') + 1) + 1
        return line to col.coerceAtLeast(1)
    }

    // ---- JSON Tree Viewer ----
    fun buildJsonTree(raw: String): Result<JsonTreeNode> = runCatching {
        val t = raw.trim()
        require(t.isNotEmpty()) { "Input JSON is empty." }
        val root: Any = if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
        toTreeNode("$", "root", root, 0)
    }

    private fun toTreeNode(path: String, label: String, value: Any?, depth: Int): JsonTreeNode {
        if (depth > 10) {
            return JsonTreeNode(path, label, valueTypeName(value), valuePreview(value), value?.toString() ?: "null")
        }
        return when (value) {
            is JSONObject -> {
                val children = ArrayList<JsonTreeNode>()
                value.keys().forEach { k ->
                    val cp = if (k.matches(Regex("^[a-zA-Z_][a-zA-Z0-9_]*$"))) "$path.$k" else "$path[\"$k\"]"
                    children += toTreeNode(cp, k, value.opt(k), depth + 1)
                }
                JsonTreeNode(path, label, "Object", "{ ${children.size} keys }", value.toString(2), children)
            }
            is JSONArray -> {
                val children = (0 until minOf(value.length(), 150)).map { idx ->
                    toTreeNode("$path[$idx]", "[$idx]", value.opt(idx), depth + 1)
                }
                JsonTreeNode(path, label, "Array", "[ ${value.length()} items ]", value.toString(2), children)
            }
            else -> JsonTreeNode(path, label, valueTypeName(value), valuePreview(value), value?.toString() ?: "null")
        }
    }

    // ---- JSON Compare (multi-document) ----
    fun compareJsonDocuments(docs: List<Pair<String, String>>): Result<List<JsonCompareEntry>> = runCatching {
        require(docs.size >= 2) { "Provide at least 2 JSON documents to compare." }
        val baseMap = flattenAnyJson(docs.first().second)
        val entries = ArrayList<JsonCompareEntry>()
        for (i in 1 until docs.size) {
            val (label, raw) = docs[i]
            val otherMap = flattenAnyJson(raw)
            val allPaths = (baseMap.keys + otherMap.keys).toSortedSet()
            allPaths.forEach { path ->
                val a = baseMap[path]
                val b = otherMap[path]
                when {
                    a == null && b != null -> entries += JsonCompareEntry(path, "ADDED", "—", b, label)
                    a != null && b == null -> entries += JsonCompareEntry(path, "REMOVED", a, "—", label)
                    a != b -> entries += JsonCompareEntry(path, "CHANGED", a.orEmpty(), b.orEmpty(), label)
                }
            }
        }
        entries
    }

    private fun flattenAnyJson(raw: String): Map<String, String> {
        val t = raw.trim()
        val out = LinkedHashMap<String, String>()
        if (t.isEmpty()) return out
        val root: Any = if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
        flattenNode("$", root, out)
        return out
    }

    private fun flattenNode(path: String, node: Any?, out: MutableMap<String, String>) {
        when (node) {
            is JSONObject -> {
                if (node.length() == 0) out[path] = "{}"
                else node.keys().forEach { k -> flattenNode("$path.$k", node.opt(k), out) }
            }
            is JSONArray -> {
                if (node.length() == 0) out[path] = "[]"
                else for (i in 0 until node.length()) flattenNode("$path[$i]", node.opt(i), out)
            }
            else -> out[path] = "${valueTypeName(node)}: ${node?.toString() ?: "null"}"
        }
    }

    // ---- XML Parser, Formatter, and XML -> JSON ----
    fun parseXmlTree(rawXml: String): Result<Pair<XmlTreeNode, List<String>>> = runCatching {
        val trimmed = rawXml.trim()
        require(trimmed.isNotEmpty()) { "XML input is empty." }
        val notes = ArrayList<String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(trimmed))

        val stack = ArrayDeque<MutableXmlNode>()
        var root: MutableXmlNode? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val attrs = LinkedHashMap<String, String>()
                    for (i in 0 until parser.attributeCount) {
                        attrs[parser.getAttributeName(i)] = parser.getAttributeValue(i)
                    }
                    val node = MutableXmlNode(parser.name, attrs)
                    if (stack.isEmpty()) root = node else stack.last().children += node
                    stack.addLast(node)
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text?.trim().orEmpty()
                    if (txt.isNotEmpty() && stack.isNotEmpty()) {
                        stack.last().text.append(txt)
                    }
                }
                XmlPullParser.COMMENT -> {
                    notes += "Comment ignored inside XML."
                }
                XmlPullParser.PROCESSING_INSTRUCTION -> {
                    notes += "Processing instruction skipped."
                }
                XmlPullParser.END_TAG -> {
                    if (stack.isNotEmpty()) stack.removeLast()
                }
            }
            event = parser.next()
        }
        val built = root?.freeze() ?: error("No XML root element found.")
        built to notes.distinct()
    }

    fun formatXml(node: XmlTreeNode, indent: Int = 0): String {
        val pad = "  ".repeat(indent)
        val attrsStr = if (node.attributes.isEmpty()) "" else node.attributes.entries.joinToString("") { " ${it.key}=\"${it.value}\"" }
        return when {
            node.children.isEmpty() && node.text.isEmpty() -> "$pad<${node.tag}$attrsStr />"
            node.children.isEmpty() -> "$pad<${node.tag}$attrsStr>${node.text}</${node.tag}>"
            else -> buildString {
                appendLine("$pad<${node.tag}$attrsStr>")
                if (node.text.isNotEmpty()) appendLine("$pad  ${node.text}")
                node.children.forEach { appendLine(formatXml(it, indent + 1)) }
                append("$pad</${node.tag}>")
            }
        }
    }

    fun convertXmlToJson(rawXml: String): Result<XmlToJsonResult> = runCatching {
        val (root, notes) = parseXmlTree(rawXml).getOrThrow()
        val allNotes = notes.toMutableList()
        allNotes += "Attributes are stored under '@attributes'; text alongside children uses '#text'."
        allNotes += "XML element ordering among mixed sibling tag names is grouped by tag name in JSON objects."
        val rootJson = JSONObject().put(root.tag, xmlNodeToJson(root))
        XmlToJsonResult(rootJson.toString(2), allNotes)
    }

    private fun xmlNodeToJson(node: XmlTreeNode): Any {
        if (node.attributes.isEmpty() && node.children.isEmpty()) {
            return node.text
        }
        val obj = JSONObject()
        if (node.attributes.isNotEmpty()) {
            val attrsObj = JSONObject()
            node.attributes.forEach { (k, v) -> attrsObj.put(k, v) }
            obj.put("@attributes", attrsObj)
        }
        if (node.text.isNotEmpty()) {
            obj.put("#text", node.text)
        }
        val grouped = node.children.groupBy { it.tag }
        grouped.forEach { (tag, list) ->
            if (list.size == 1) {
                obj.put(tag, xmlNodeToJson(list.first()))
            } else {
                val arr = JSONArray()
                list.forEach { arr.put(xmlNodeToJson(it)) }
                obj.put(tag, arr)
            }
        }
        return obj
    }

    private class MutableXmlNode(
        val tag: String,
        val attributes: Map<String, String>,
        val text: StringBuilder = StringBuilder(),
        val children: MutableList<MutableXmlNode> = mutableListOf()
    ) {
        fun freeze(): XmlTreeNode = XmlTreeNode(tag, attributes, text.toString(), children.map { it.freeze() })
    }

    // ---- Base64 Encoder / Decoder ----
    fun encodeBase64(bytes: ByteArray, urlSafe: Boolean = false, noWrap: Boolean = true): String {
        var flags = 0
        if (urlSafe) flags = flags or Base64.URL_SAFE
        if (noWrap) flags = flags or Base64.NO_WRAP
        return Base64.encodeToString(bytes, flags)
    }

    fun decodeBase64(encoded: String, urlSafe: Boolean = false): Result<ByteArray> = runCatching {
        val flags = if (urlSafe) Base64.URL_SAFE else Base64.DEFAULT
        Base64.decode(encoded.trim(), flags)
    }

    // ---- Hash Generator ----
    fun computeHashes(bytes: ByteArray): Map<String, String> = linkedMapOf(
        "SHA-256" to digest(bytes, "SHA-256"),
        "SHA-512" to digest(bytes, "SHA-512"),
        "SHA-1" to digest(bytes, "SHA-1"),
        "MD5" to digest(bytes, "MD5")
    )

    private fun digest(bytes: ByteArray, algorithm: String): String {
        val md = MessageDigest.getInstance(algorithm)
        return md.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun valueTypeName(v: Any?): String = when (v) {
        null, JSONObject.NULL -> "null"
        is Boolean -> "boolean"
        is Int, is Long -> "integer"
        is Number -> "number"
        is String -> "string"
        is JSONArray -> "array"
        is JSONObject -> "object"
        else -> "string"
    }

    private fun valuePreview(v: Any?): String = when (v) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> "{ ${v.length()} keys }"
        is JSONArray -> "[ ${v.length()} items ]"
        is String -> "\"${v.take(64)}\""
        else -> v.toString().take(64)
    }
}
