package com.example.data.devoptions

import android.content.Context
import com.example.model.DevDiffEntry
import com.example.model.DevLogLevel
import com.example.model.DevOptionsConfigFile
import com.example.model.DevSettingFilter
import com.example.model.DevTestCheckItem
import com.example.model.DevTestSuiteResult
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class DevBenchmarkItem(
    val name: String,
    val avgMs: Double,
    val minMs: Double,
    val maxMs: Double,
    val detail: String
)

data class DevJsonOperationResult(
    val ok: Boolean,
    val output: String,
    val detail: String,
    val elapsedMicros: Long
)

/**
 * Interactive engineering utilities backing Developer Console, JSON Playground,
 * Diff Viewer, Automated Test Center, and Performance Benchmark Lab.
 */
object DevOptionsToolsEngine {

    // --- Configuration Diff ---
    fun computeDiff(
        leftValues: Map<String, String>,
        rightValues: Map<String, String>,
        includeUnchanged: Boolean = false
    ): List<DevDiffEntry> {
        val allKeys = (leftValues.keys + rightValues.keys + DevOptionsRegistry.defaultValues.keys).toSortedSet()
        val out = ArrayList<DevDiffEntry>()
        for (k in allKeys) {
            val def = DevOptionsRegistry.getSetting(k)
            val l = leftValues[k] ?: def?.defaultValue ?: ""
            val r = rightValues[k] ?: def?.defaultValue ?: ""
            val status = when {
                !leftValues.containsKey(k) && rightValues.containsKey(k) && r != (def?.defaultValue ?: "") -> "ADDED"
                leftValues.containsKey(k) && !rightValues.containsKey(k) && l != (def?.defaultValue ?: "") -> "REMOVED"
                l != r -> "MODIFIED"
                else -> "UNCHANGED"
            }
            if (status == "UNCHANGED" && !includeUnchanged) continue
            out.add(
                DevDiffEntry(
                    settingId = k,
                    title = def?.title ?: k,
                    categoryId = def?.categoryId ?: "unknown",
                    status = status,
                    leftValue = l,
                    rightValue = r
                )
            )
        }
        return out
    }

    // --- Developer Console Commands ---
    val suggestedCommands = listOf(
        "help", "status", "version", "mem", "storage", "flags",
        "search long press", "diff", "validate", "benchmark search", "logs", "clear"
    )

    fun executeConsoleCommand(
        context: Context,
        rawInput: String,
        config: DevOptionsConfigFile,
        onSetValue: (String, String) -> Boolean,
        onResetValue: (String) -> Boolean,
        onClearCache: () -> Long,
        onToggleSafeMode: () -> Unit,
        onClearConsole: () -> Unit,
        recentLogs: List<String>
    ): Pair<String, Boolean> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "" to false
        val parts = trimmed.split(Regex("\\s+"))
        val verb = parts[0].lowercase(Locale.ROOT)
        val args = parts.drop(1)

        return when (verb) {
            "help" -> buildString {
                appendLine("Supported internal commands:")
                appendLine("  help                    Show command reference")
                appendLine("  status                  Show app, memory, storage & dev status")
                appendLine("  version                 Show version & schema info")
                appendLine("  mem                     Show JVM heap & device RAM")
                appendLine("  storage                 Show app files, cache & free disk")
                appendLine("  flags                   Show Developer Catalog totals")
                appendLine("  db                      Inspect Room database table counts")
                appendLine("  get <setting.id>        Read current value of a setting")
                appendLine("  set <setting.id> <val>  Update a setting value")
                appendLine("  reset <setting.id>      Restore a setting to default")
                appendLine("  search <keyword>        Run indexed search across 2,100+ items")
                appendLine("  diff                    List modified settings vs defaults")
                appendLine("  validate                Check catalog IDs & config checksum")
                appendLine("  benchmark search        Measure search engine latency")
                appendLine("  cache clear             Clear safe temporary cache files")
                appendLine("  safe mode               Toggle Safe Mode override")
                appendLine("  logs [LEVEL]            Show recent log buffer entries")
                appendLine("  export report           Preview redacted diagnostic summary")
                appendLine("  clear                   Clear console output")
            }.trimEnd() to false

            "version" -> "MetaTools v3.55.81 (35581) • Schema v${config.schemaVersion} • Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})" to false

            "status" -> {
                val snap = DevOptionsDiagnosticsEngine.captureSnapshot(context)
                val modCount = config.values.count { (k, v) -> DevOptionsRegistry.defaultOf(k) != v }
                buildString {
                    appendLine("Device: ${snap.manufacturer} ${snap.model} | API ${snap.sdkInt}")
                    appendLine("RAM: ${DevOptionsDiagnosticsEngine.formatBytes(snap.availableRamBytes)} / ${DevOptionsDiagnosticsEngine.formatBytes(snap.totalRamBytes)}")
                    appendLine("Heap: ${DevOptionsDiagnosticsEngine.formatBytes(snap.heapUsedBytes)} / ${DevOptionsDiagnosticsEngine.formatBytes(snap.heapMaxBytes)}")
                    appendLine("Display: ${snap.displayWidthPx}x${snap.displayHeightPx} @ ${"%.0f".format(snap.refreshRateHz)}Hz")
                    appendLine("Settings: ${DevOptionsRegistry.totalSettings()} | Modified: $modCount | SafeMode: ${config.safeModeEnabled}")
                }.trimEnd() to false
            }

            "mem" -> {
                val snap = DevOptionsDiagnosticsEngine.captureSnapshot(context)
                "Heap: ${DevOptionsDiagnosticsEngine.formatBytes(snap.heapUsedBytes)} / ${DevOptionsDiagnosticsEngine.formatBytes(snap.heapMaxBytes)} | Native: ${DevOptionsDiagnosticsEngine.formatBytes(snap.nativeHeapBytes)} | RAM free: ${DevOptionsDiagnosticsEngine.formatBytes(snap.availableRamBytes)}" to false
            }

            "storage" -> {
                val snap = DevOptionsDiagnosticsEngine.captureSnapshot(context)
                "Files: ${DevOptionsDiagnosticsEngine.formatBytes(snap.appFilesBytes)} | Cache: ${DevOptionsDiagnosticsEngine.formatBytes(snap.appCacheBytes)} | DevCfg: ${DevOptionsDiagnosticsEngine.formatBytes(snap.devOptionsBytes)} | Disk free: ${DevOptionsDiagnosticsEngine.formatBytes(snap.freeDiskBytes)}" to false
            }

            "flags" -> "Catalog: ${DevOptionsRegistry.totalSettings()} unique (${DevOptionsRegistry.coreCount} core + ${DevOptionsRegistry.extendedCount} extended) across ${DevOptionsRegistry.totalCategories()} categories | Tokens: ${DevOptionsSearchEngine.totalTokens}" to false

            "db" -> {
                val report = DevOptionsDiagnosticsEngine.inspectDatabase(context)
                buildString {
                    appendLine("metatools_cache.db v${report.schemaVersion} (${DevOptionsDiagnosticsEngine.formatBytes(report.dbFileBytes)}) • check=${report.integrityResult} (${report.queryDurationMs}ms)")
                    report.tables.forEach { appendLine("  ${it.tableName}: ${it.rowCount} rows (${it.indexCount} idx)") }
                }.trimEnd() to false
            }

            "get" -> {
                val id = args.firstOrNull() ?: return "Usage: get <setting.id>" to true
                val def = DevOptionsRegistry.getSetting(id) ?: return "Setting not found: $id" to true
                val cur = config.values[id] ?: def.defaultValue
                "$id = $cur (default: ${def.defaultValue}, type: ${def.controlType.label})" to false
            }

            "set" -> {
                if (args.size < 2) return "Usage: set <setting.id> <value>" to true
                val id = args[0]
                val valStr = args.drop(1).joinToString(" ")
                val ok = onSetValue(id, valStr)
                if (ok) "Updated $id = $valStr" to false else "Failed to set $id (not found or invalid value)" to true
            }

            "reset" -> {
                val id = args.firstOrNull() ?: return "Usage: reset <setting.id>" to true
                if (onResetValue(id)) "Reset $id to default (${DevOptionsRegistry.defaultOf(id)})" to false
                else "Setting not found: $id" to true
            }

            "search" -> {
                val q = args.joinToString(" ")
                if (q.isBlank()) return "Usage: search <keyword>" to true
                val res = DevOptionsSearchEngine.search(q, DevSettingFilter.ALL, null, config.values, config.favorites, config.pinned, config.recentlyModified, 15)
                buildString {
                    appendLine("Found ${res.totalMatches} match(es) in ${res.executionTimeMicros} µs:")
                    res.items.forEach { appendLine("  • ${it.id} — ${it.title}") }
                }.trimEnd() to false
            }

            "diff" -> {
                val diffs = computeDiff(DevOptionsRegistry.defaultValues, config.values, includeUnchanged = false)
                if (diffs.isEmpty()) "All settings match factory defaults." to false
                else buildString {
                    appendLine("${diffs.size} modified setting(s):")
                    diffs.take(25).forEach { appendLine("  ~ ${it.settingId}: ${it.leftValue} → ${it.rightValue}") }
                    if (diffs.size > 25) appendLine("  ... +${diffs.size - 25} more")
                }.trimEnd() to false
            }

            "validate" -> {
                val dups = DevOptionsRegistry.duplicateIdsDetected()
                val depsBroken = DevOptionsRegistry.settings.count { it.dependsOnId != null && DevOptionsRegistry.getSetting(it.dependsOnId) == null }
                val expected = DevOptionsStorage.computeConfigChecksum(config.values, config.schemaVersion)
                val chkOk = config.checksumSha256.isBlank() || config.checksumSha256 == expected
                "Duplicates: ${dups.size} | Broken deps: $depsBroken | Checksum OK: $chkOk | Total settings: ${DevOptionsRegistry.totalSettings()}" to (dups.isNotEmpty() || depsBroken > 0 || !chkOk)
            }

            "benchmark" -> {
                val items = runBenchmarks(context, config, iterations = 3)
                buildString {
                    items.forEach { appendLine("  ${it.name}: avg ${"%.2f".format(it.avgMs)} ms (${it.detail})") }
                }.trimEnd() to false
            }

            "cache" -> {
                if (args.firstOrNull()?.lowercase(Locale.ROOT) == "clear") {
                    val freed = onClearCache()
                    "Cleared safe temp cache: reclaimed ${DevOptionsDiagnosticsEngine.formatBytes(freed)}" to false
                } else {
                    val cats = DevOptionsDiagnosticsEngine.inspectCache(context)
                    cats.joinToString("\n") { "  ${it.label}: ${DevOptionsDiagnosticsEngine.formatBytes(it.bytes)} (${it.fileCount} files, ${it.expiredCount} expired)" } to false
                }
            }

            "safe" -> {
                if (args.firstOrNull()?.lowercase(Locale.ROOT) == "mode") {
                    onToggleSafeMode()
                    "Toggled Safe Mode (now ${!config.safeModeEnabled})" to false
                } else "Usage: safe mode" to true
            }

            "logs" -> {
                val filterLvl = args.firstOrNull()?.uppercase(Locale.ROOT)
                val filtered = if (filterLvl != null) recentLogs.filter { it.contains("[$filterLvl]") } else recentLogs
                if (filtered.isEmpty()) "No matching log entries." to false
                else filtered.take(20).joinToString("\n") to false
            }

            "export" -> {
                val preview = DevOptionsDiagnosticsEngine.buildDiagnosticReport(context, config, recentLogs, redact = true)
                preview.lines().take(24).joinToString("\n") + "\n... (use Config → Export for full file)" to false
            }

            "clear" -> {
                onClearConsole()
                "" to false
            }

            else -> "Unknown command '$verb'. Type 'help' for supported commands." to true
        }
    }

    // --- JSON Playground ---
    val sampleJsonPayload = """
        {
          "app": "MetaTools",
          "version": "3.55.81",
          "schemaVersion": 2,
          "summary": {
            "count": 42,
            "categories": ["Camera", "Direct", "Stories"],
            "valid": true
          }
        }
    """.trimIndent()

    fun formatJson(raw: String, indentSpaces: Int = 2): DevJsonOperationResult {
        val start = System.nanoTime()
        return runCatching {
            val trimmed = raw.trim()
            val out = if (trimmed.startsWith("[")) JSONArray(trimmed).toString(indentSpaces)
            else JSONObject(trimmed).toString(indentSpaces)
            val us = (System.nanoTime() - start) / 1_000L
            DevJsonOperationResult(true, out, "Valid JSON • ${out.length} chars • $us µs", us)
        }.getOrElse { e ->
            val us = (System.nanoTime() - start) / 1_000L
            DevJsonOperationResult(false, "", e.message ?: "Invalid JSON syntax", us)
        }
    }

    fun minifyJson(raw: String): DevJsonOperationResult {
        val start = System.nanoTime()
        return runCatching {
            val trimmed = raw.trim()
            val out = if (trimmed.startsWith("[")) JSONArray(trimmed).toString()
            else JSONObject(trimmed).toString()
            val us = (System.nanoTime() - start) / 1_000L
            val saved = (raw.length - out.length).coerceAtLeast(0)
            DevJsonOperationResult(true, out, "Minified • saved $saved chars • $us µs", us)
        }.getOrElse { e ->
            val us = (System.nanoTime() - start) / 1_000L
            DevJsonOperationResult(false, "", e.message ?: "Invalid JSON syntax", us)
        }
    }

    fun lookupJsonPath(raw: String, pathExpr: String): DevJsonOperationResult {
        val start = System.nanoTime()
        return runCatching {
            var current: Any? = if (raw.trim().startsWith("[")) JSONArray(raw.trim()) else JSONObject(raw.trim())
            val parts = pathExpr.trim().removePrefix("$.").removePrefix("$").split('.').filter { it.isNotBlank() }
            for (part in parts) {
                val arrMatch = Regex("^([A-Za-z0-9_\\-]*)\\[(\\d+)]$").matchEntire(part)
                current = if (arrMatch != null) {
                    val key = arrMatch.groupValues[1]
                    val idx = arrMatch.groupValues[2].toInt()
                    val arr = if (key.isNotEmpty()) (current as JSONObject).optJSONArray(key) else (current as JSONArray)
                    arr?.opt(idx)
                } else {
                    (current as? JSONObject)?.opt(part)
                }
                if (current == null) break
            }
            val us = (System.nanoTime() - start) / 1_000L
            val out = when (current) {
                null -> "Path not found: $pathExpr"
                is JSONObject -> current.toString(2)
                is JSONArray -> current.toString(2)
                else -> current.toString()
            }
            DevJsonOperationResult(current != null, out, if (current != null) "Resolved in $us µs" else "Missing node", us)
        }.getOrElse { e ->
            val us = (System.nanoTime() - start) / 1_000L
            DevJsonOperationResult(false, "", e.message ?: "Lookup error", us)
        }
    }

    fun buildJsonTreeSummary(raw: String, maxLines: Int = 60): DevJsonOperationResult {
        val start = System.nanoTime()
        return runCatching {
            val lines = ArrayList<String>(maxLines)
            fun walk(node: Any?, prefix: String, depth: Int) {
                if (lines.size >= maxLines || depth > 8) return
                when (node) {
                    is JSONObject -> {
                        val keys = node.keys()
                        while (keys.hasNext() && lines.size < maxLines) {
                            val k = keys.next()
                            val v = node.opt(k)
                            when (v) {
                                is JSONObject -> {
                                    lines.add("$prefix▸ $k {${v.length()}}")
                                    walk(v, "$prefix  ", depth + 1)
                                }
                                is JSONArray -> {
                                    lines.add("$prefix▸ $k [${v.length()}]")
                                    walk(v, "$prefix  ", depth + 1)
                                }
                                else -> lines.add("$prefix• $k = $v")
                            }
                        }
                    }
                    is JSONArray -> {
                        for (i in 0 until node.length().coerceAtMost(12)) {
                            if (lines.size >= maxLines) break
                            val v = node.opt(i)
                            if (v is JSONObject || v is JSONArray) {
                                lines.add("$prefix▸ [$i]")
                                walk(v, "$prefix  ", depth + 1)
                            } else {
                                lines.add("$prefix• [$i] = $v")
                            }
                        }
                    }
                }
            }
            val root: Any = if (raw.trim().startsWith("[")) JSONArray(raw.trim()) else JSONObject(raw.trim())
            walk(root, "", 0)
            val us = (System.nanoTime() - start) / 1_000L
            DevJsonOperationResult(true, lines.joinToString("\n"), "${lines.size} nodes • $us µs", us)
        }.getOrElse { e ->
            DevJsonOperationResult(false, "", e.message ?: "Invalid JSON", 0L)
        }
    }

    fun compareJsonKeys(leftRaw: String, rightRaw: String): DevJsonOperationResult {
        val start = System.nanoTime()
        return runCatching {
            val l = JSONObject(leftRaw.trim())
            val r = JSONObject(rightRaw.trim())
            val allKeys = buildSet {
                l.keys().forEachRemaining(::add)
                r.keys().forEachRemaining(::add)
            }.toSortedSet()
            val lines = allKeys.mapNotNull { k ->
                when {
                    !l.has(k) -> "+ $k = ${r.opt(k)}"
                    !r.has(k) -> "- $k = ${l.opt(k)}"
                    l.opt(k).toString() != r.opt(k).toString() -> "~ $k: ${l.opt(k)} → ${r.opt(k)}"
                    else -> null
                }
            }
            val us = (System.nanoTime() - start) / 1_000L
            val out = if (lines.isEmpty()) "No top-level key differences." else lines.joinToString("\n")
            DevJsonOperationResult(true, out, "${lines.size} diff(s) • $us µs", us)
        }.getOrElse { e ->
            DevJsonOperationResult(false, "", e.message ?: "Compare failed", 0L)
        }
    }

    // --- Automated Test Center ---
    fun runAutomatedTestSuite(context: Context, config: DevOptionsConfigFile): DevTestSuiteResult {
        val suiteStart = System.currentTimeMillis()
        val checks = mutableListOf<DevTestCheckItem>()

        fun check(name: String, block: () -> Pair<Boolean, String>) {
            val t0 = System.currentTimeMillis()
            val (ok, detail) = runCatching(block).getOrElse { false to "Exception: ${it.message}" }
            checks.add(DevTestCheckItem(name, ok, detail, (System.currentTimeMillis() - t0).coerceAtLeast(0L)))
        }

        check("Catalog Size & Uniqueness") {
            val total = DevOptionsRegistry.totalSettings()
            val dups = DevOptionsRegistry.duplicateIdsDetected()
            (total >= 2000 && dups.isEmpty()) to "$total unique (${DevOptionsRegistry.coreCount} core + ${DevOptionsRegistry.extendedCount} ext), ${dups.size} dups"
        }
        check("Category Count") {
            val cats = DevOptionsRegistry.totalCategories()
            (cats >= 100) to "$cats dedicated categories loaded"
        }
        check("Dependency Integrity") {
            val broken = DevOptionsRegistry.settings.count { it.dependsOnId != null && DevOptionsRegistry.getSetting(it.dependsOnId) == null }
            (broken == 0) to "$broken unresolved parent references"
        }
        check("Inverted Search Engine") {
            DevOptionsSearchEngine.rebuildIndex()
            val res = DevOptionsSearchEngine.search("long press", DevSettingFilter.ALL, null, emptyMap(), emptySet(), emptySet(), emptyList())
            (res.totalMatches > 0) to "${res.totalMatches} match(es) in ${res.executionTimeMicros} µs"
        }
        check("Config JSON Round-Trip") {
            val json = DevOptionsStorage.serializeConfigJson(config, pretty = false)
            val parsed = DevOptionsStorage.parseConfigJson(json)
            (parsed.schemaVersion == DevOptionsConfigFile.CURRENT_SCHEMA_VERSION) to "Schema v${parsed.schemaVersion} round-trip OK"
        }
        check("Schema v1 → v2 Migration") {
            val legacy = """{"schemaVersion":1,"values":{"dev.log_level":"DEBUG","dev.experimental":"true"}}"""
            val preview = DevOptionsStorage.previewMigration(legacy)
            val migrated = DevOptionsStorage.migrateConfig(DevOptionsStorage.parseConfigJson(legacy))
            (preview.migratedKeys.size == 2 && migrated.values["logging.level"] == "DEBUG") to "Migrated ${preview.migratedKeys.size} legacy keys"
        }
        check("JSON Playground Format/Minify") {
            val f = formatJson(sampleJsonPayload)
            val m = minifyJson(f.output)
            (f.ok && m.ok && m.output.length < f.output.length) to "Minified ${f.output.length} → ${m.output.length} chars"
        }
        check("WCAG Contrast Math") {
            val ratio = DevOptionsDiagnosticsEngine.contrastRatio(0xFFFFFFFFL, 0xFF000000L)
            (ratio >= 20.9 && ratio <= 21.1) to "White/Black = ${"%.2f".format(ratio)}:1"
        }
        check("Privacy Redaction Rules") {
            val (out, hits) = DevOptionsDiagnosticsEngine.redactText("Email test@example.com path /data/user/0/com.example/files/a.json Bearer abcdef123456")
            (hits >= 3 && !out.contains("test@example.com")) to "Redacted $hits sensitive token(s)"
        }
        check("Isolated Storage Path") {
            val dir = DevOptionsStorage.rootDir(context)
            (dir.exists() && dir.name == "developer_options") to "Isolated at files/${dir.name}/"
        }

        val passed = checks.count { it.passed }
        return DevTestSuiteResult(
            suiteName = "MetaTools Dev Self-Test Suite",
            passed = passed,
            failed = checks.size - passed,
            durationMs = (System.currentTimeMillis() - suiteStart).coerceAtLeast(1L),
            items = checks
        )
    }

    // --- Performance Benchmark Lab ---
    fun runBenchmarks(
        context: Context,
        config: DevOptionsConfigFile,
        iterations: Int = 5
    ): List<DevBenchmarkItem> {
        val iters = iterations.coerceIn(1, 15)
        fun measure(name: String, detail: String, block: () -> Unit): DevBenchmarkItem {
            val samples = DoubleArray(iters) {
                val t0 = System.nanoTime()
                block()
                (System.nanoTime() - t0) / 1_000_000.0
            }
            return DevBenchmarkItem(
                name = name,
                avgMs = samples.average(),
                minMs = samples.minOrNull() ?: 0.0,
                maxMs = samples.maxOrNull() ?: 0.0,
                detail = detail
            )
        }
        return listOf(
            measure("Search Index Build", "${DevOptionsRegistry.totalSettings()} items") {
                DevOptionsSearchEngine.rebuildIndex()
            },
            measure("10-Query Search Pass", "partial + ID + alias") {
                val queries = listOf("amoled", "long press", "cache", "json", "perf", "logging", "backup", "contrast", "safe", "memory")
                queries.forEach {
                    DevOptionsSearchEngine.search(it, DevSettingFilter.ALL, null, config.values, config.favorites, config.pinned, config.recentlyModified)
                }
            },
            measure("Config JSON Serialize", "schema v2 + SHA-256") {
                DevOptionsStorage.serializeConfigJson(config, pretty = true)
            },
            measure("JSON Format + Minify", "sample payload") {
                val f = formatJson(sampleJsonPayload)
                minifyJson(f.output)
            },
            measure("Storage Directory Walk", "filesDir + cacheDir") {
                DevOptionsDiagnosticsEngine.inspectCache(context)
            },
            measure("WCAG Luminance Batch", "50 contrast checks") {
                repeat(50) { DevOptionsDiagnosticsEngine.contrastRatio(0xFFFFFFFFL, 0xFF121212L) }
            }
        )
    }
}
