package com.example.data.tools

import com.example.model.UniversalFlag
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class CategoryStatRow(
    val category: String,
    val flagCount: Int,
    val subFlagCount: Int,
    val avgSubPerFlag: Float
)

data class TextDiffLine(
    val oldLineNum: Int?,
    val newLineNum: Int?,
    val kind: String, // ADD, REMOVE, SAME
    val text: String
)

data class RegexMatchSummary(
    val matchCount: Int,
    val matches: List<String>,
    val groups: List<String>,
    val replacedText: String,
    val error: String? = null
)

data class ConvertedColor(
    val argbInt: Int,
    val hex: String,
    val hexArgb: String,
    val r: Int,
    val g: Int,
    val b: Int,
    val a: Int,
    val hsl: String,
    val hsv: String,
    val contrastOnBlack: Double,
    val contrastOnWhite: Double
)

object ResearchAndProductivityEngine {

    // ---- Flag Category Analyzer ----
    fun analyzeCategories(flags: List<UniversalFlag>): List<CategoryStatRow> =
        flags.groupBy { it.category.ifBlank { "Uncategorized" } }
            .map { (cat, list) ->
                val subTotal = list.sumOf { it.subFlags.size }
                val avg = if (list.isNotEmpty()) subTotal.toFloat() / list.size else 0f
                CategoryStatRow(cat, list.size, subTotal, avg)
            }
            .sortedByDescending { it.subFlagCount }

    fun exportCategoryStatsCsv(rows: List<CategoryStatRow>): String = buildString {
        appendLine("Category,UniversalFlags,SubFlags,AvgSubFlagsPerFlag")
        rows.forEach {
            appendLine("\"${it.category.replace("\"", "\"\"")}\",${it.flagCount},${it.subFlagCount},${String.format(Locale.US, "%.2f", it.avgSubPerFlag)}")
        }
    }

    // ---- Flag Name Generator (suggestions only; never modifies mapping) ----
    fun generateFlagNameSuggestions(description: String, areaPrefix: String = "ig_android"): List<String> {
        val stop = setOf("a", "an", "the", "for", "and", "or", "to", "of", "in", "on", "with", "that", "this", "is", "are", "be", "when", "user", "enable", "feature")
        val tokens = description.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]+"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stop }
            .distinct()
            .take(5)
        if (tokens.isEmpty()) return emptyList()
        val prefix = areaPrefix.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]+"), "_").trim('_').ifEmpty { "ig_android" }
        val core = tokens.joinToString("_")
        val pascal = tokens.joinToString("") { it.replaceFirstChar { c -> c.titlecase(Locale.ROOT) } }
        return listOf(
            "${prefix}_$core",
            "${prefix}_${core}_enabled",
            "${prefix}_${core}_v2",
            "is_${core}_enabled",
            "${core}_launcher",
            "should_show_$core",
            "${prefix}_enable$pascal"
        ).distinct()
    }

    // ---- Instagram Build Comparator ----
    fun compareBuildMetadata(rawA: String, rawB: String): List<Triple<String, String, String>> {
        val mapA = parseKeyValues(rawA)
        val mapB = parseKeyValues(rawB)
        return (mapA.keys + mapB.keys).toSortedSet().map { k ->
            Triple(k, mapA[k] ?: "—", mapB[k] ?: "—")
        }
    }

    private fun parseKeyValues(raw: String): Map<String, String> {
        val t = raw.trim()
        if (t.isEmpty()) return emptyMap()
        if (t.startsWith("{")) {
            return runCatching {
                val o = JSONObject(t)
                buildMap {
                    o.keys().forEach { k -> put(k, o.opt(k)?.toString() ?: "") }
                }
            }.getOrDefault(emptyMap())
        }
        return buildMap {
            t.lineSequence().forEach { line ->
                val l = line.trim()
                val sep = when {
                    l.contains("=") -> "="
                    l.contains(":") -> ":"
                    else -> null
                }
                if (sep != null) {
                    val k = l.substringBefore(sep).trim()
                    val v = l.substringAfter(sep).trim()
                    if (k.isNotEmpty()) put(k, v)
                }
            }
        }
    }

    // ---- Feature Changelog Maker ----
    fun buildChangelogMarkdown(
        appName: String,
        version: String,
        categoryTitle: String,
        newFlags: String,
        updatedSubFlags: String,
        removedEntries: String,
        notes: String
    ): String = buildString {
        appendLine("# ${appName.ifBlank { "Instagram" }} v${version.ifBlank { "0.0.0" }} — Changelog")
        appendLine()
        appendLine("**Category:** ${categoryTitle.ifBlank { "General" }}")
        appendLine()
        if (newFlags.isNotBlank()) {
            appendLine("## Added Flags")
            newFlags.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { appendLine("- `$it`") }
            appendLine()
        }
        if (updatedSubFlags.isNotBlank()) {
            appendLine("## Updated SubFlags")
            updatedSubFlags.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { appendLine("- `$it`") }
            appendLine()
        }
        if (removedEntries.isNotBlank()) {
            appendLine("## Removed Entries")
            removedEntries.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { appendLine("- ~~`$it`~~") }
            appendLine()
        }
        if (notes.isNotBlank()) {
            appendLine("## Research Notes")
            appendLine(notes.trim())
        }
    }.trimEnd()

    // ---- Line-level Text Diff (LCS-bounded) ----
    fun diffTextLines(textA: String, textB: String): List<TextDiffLine> {
        val a = if (textA.isEmpty()) emptyList() else textA.lines()
        val b = if (textB.isEmpty()) emptyList() else textB.lines()
        val maxN = 400
        if (a.size > maxN || b.size > maxN) {
            // Fast index comparison fallback for very large files
            val out = ArrayList<TextDiffLine>()
            val limit = max(a.size, b.size)
            for (i in 0 until limit) {
                val la = a.getOrNull(i)
                val lb = b.getOrNull(i)
                when {
                    la == lb -> out += TextDiffLine(i + 1, i + 1, "SAME", la.orEmpty())
                    la == null -> out += TextDiffLine(null, i + 1, "ADD", lb.orEmpty())
                    lb == null -> out += TextDiffLine(i + 1, null, "REMOVE", la)
                    else -> {
                        out += TextDiffLine(i + 1, null, "REMOVE", la)
                        out += TextDiffLine(null, i + 1, "ADD", lb)
                    }
                }
            }
            return out
        }
        val m = a.size
        val n = b.size
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else max(dp[i + 1][j], dp[i][j + 1])
            }
        }
        val out = ArrayList<TextDiffLine>()
        var i = 0; var j = 0
        while (i < m && j < n) {
            when {
                a[i] == b[j] -> { out += TextDiffLine(i + 1, j + 1, "SAME", a[i]); i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> { out += TextDiffLine(i + 1, null, "REMOVE", a[i]); i++ }
                else -> { out += TextDiffLine(null, j + 1, "ADD", b[j]); j++ }
            }
        }
        while (i < m) { out += TextDiffLine(i + 1, null, "REMOVE", a[i]); i++ }
        while (j < n) { out += TextDiffLine(null, j + 1, "ADD", b[j]); j++ }
        return out
    }

    // ---- Regex Tester ----
    fun evaluateRegex(
        pattern: String,
        sample: String,
        replacement: String = "",
        ignoreCase: Boolean = false,
        multiline: Boolean = false,
        dotAll: Boolean = false
    ): RegexMatchSummary {
        if (pattern.isEmpty()) return RegexMatchSummary(0, emptyList(), emptyList(), sample)
        return try {
            val opts = buildSet {
                if (ignoreCase) add(RegexOption.IGNORE_CASE)
                if (multiline) add(RegexOption.MULTILINE)
                if (dotAll) add(RegexOption.DOT_MATCHES_ALL)
            }
            val regex = Regex(pattern, opts)
            val allMatches = regex.findAll(sample).take(100).toList()
            val groups = ArrayList<String>()
            allMatches.take(15).forEachIndexed { idx, mr ->
                mr.groupValues.drop(1).forEachIndexed { gIdx, gv ->
                    groups += "Match #${idx + 1} Group ${gIdx + 1}: \"$gv\""
                }
            }
            val replaced = if (replacement.isNotEmpty()) {
                runCatching { regex.replace(sample, replacement) }.getOrDefault(sample)
            } else sample
            RegexMatchSummary(
                matchCount = allMatches.size,
                matches = allMatches.map { "\"${it.value}\" [${it.range.first}..${it.range.last}]" },
                groups = groups,
                replacedText = replaced
            )
        } catch (e: Exception) {
            RegexMatchSummary(0, emptyList(), emptyList(), sample, e.message ?: "Invalid regex pattern")
        }
    }

    // ---- Timestamp Converter ----
    fun formatTimestampDetails(epochMs: Long): Map<String, String> {
        val d = Date(epochMs)
        val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val localFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = d }
        val year = cal.get(Calendar.YEAR)
        val isLeap = (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
        val deltaSec = (System.currentTimeMillis() - epochMs) / 1000L
        val relative = when {
            abs(deltaSec) < 5 -> "Just now"
            deltaSec > 0 && deltaSec < 60 -> "${deltaSec}s ago"
            deltaSec > 0 && deltaSec < 3600 -> "${deltaSec / 60}m ago"
            deltaSec > 0 && deltaSec < 86400 -> "${deltaSec / 3600}h ago"
            deltaSec > 0 -> "${deltaSec / 86400}d ago"
            abs(deltaSec) < 60 -> "In ${abs(deltaSec)}s"
            abs(deltaSec) < 3600 -> "In ${abs(deltaSec) / 60}m"
            else -> "In ${abs(deltaSec) / 86400}d"
        }
        return linkedMapOf(
            "Unix Seconds" to "${epochMs / 1000L}",
            "Unix Milliseconds" to "$epochMs",
            "UTC (ISO-8601)" to utcFmt.format(d),
            "Local Time" to localFmt.format(d),
            "Relative" to relative,
            "Day of Year" to "${cal.get(Calendar.DAY_OF_YEAR)}",
            "Leap Year" to if (isLeap) "Yes ($year)" else "No ($year)"
        )
    }

    fun parseTimestampInput(raw: String): Long? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        t.toLongOrNull()?.let { n ->
            return if (abs(n) < 10_000_000_000L) n * 1000L else n
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        patterns.forEach { p ->
            runCatching {
                SimpleDateFormat(p, Locale.US).apply {
                    if (p.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                }.parse(t)?.time
            }.getOrNull()?.let { return it }
        }
        return null
    }

    // ---- Color Code Converter ----
    fun parseHexColor(raw: String): Int? {
        val clean = raw.trim().removePrefix("#")
        return when (clean.length) {
            6 -> runCatching { (0xFF000000L or clean.toLong(16)).toInt() }.getOrNull()
            8 -> runCatching { clean.toLong(16).toInt() }.getOrNull()
            3 -> {
                val r = clean[0]; val g = clean[1]; val b = clean[2]
                runCatching { (0xFF000000L or "$r$r$g$g$b$b".toLong(16)).toInt() }.getOrNull()
            }
            else -> null
        }
    }

    fun convertColor(argb: Int): ConvertedColor {
        val a = (argb ushr 24) and 0xFF
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC
        val h = when {
            delta == 0.0 -> 0.0
            maxC == rf -> 60.0 * (((gf - bf) / delta) % 6.0)
            maxC == gf -> 60.0 * (((bf - rf) / delta) + 2.0)
            else -> 60.0 * (((rf - gf) / delta) + 4.0)
        }.let { if (it < 0) it + 360.0 else it }
        val l = (maxC + minC) / 2.0
        val sHsl = if (delta == 0.0) 0.0 else delta / (1.0 - abs(2.0 * l - 1.0))
        val sHsv = if (maxC == 0.0) 0.0 else delta / maxC
        val lum = relativeLuminance(rf, gf, bf)
        val onBlack = (max(lum, 0.0) + 0.05) / (min(lum, 0.0) + 0.05)
        val onWhite = (max(lum, 1.0) + 0.05) / (min(lum, 1.0) + 0.05)
        return ConvertedColor(
            argbInt = argb,
            hex = String.format(Locale.US, "#%02X%02X%02X", r, g, b),
            hexArgb = String.format(Locale.US, "#%02X%02X%02X%02X", a, r, g, b),
            r = r, g = g, b = b, a = a,
            hsl = "hsl(${h.roundToInt()}, ${(sHsl * 100).roundToInt()}%, ${(l * 100).roundToInt()}%)",
            hsv = "hsv(${h.roundToInt()}, ${(sHsv * 100).roundToInt()}%, ${(maxC * 100).roundToInt()}%)",
            contrastOnBlack = onBlack,
            contrastOnWhite = onWhite
        )
    }

    private fun relativeLuminance(r: Double, g: Double, b: Double): Double {
        fun lin(c: Double) = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    // ---- Unit Converter ----
    fun convertDataBytes(value: Double, fromUnit: String): Map<String, String> {
        val bytes = when (fromUnit) {
            "B" -> value
            "KB" -> value * 1_000.0
            "MB" -> value * 1_000_000.0
            "GB" -> value * 1_000_000_000.0
            "KiB" -> value * 1024.0
            "MiB" -> value * 1024.0 * 1024.0
            "GiB" -> value * 1024.0 * 1024.0 * 1024.0
            else -> value
        }
        return linkedMapOf(
            "Bytes (B)" to formatNum(bytes),
            "Kilobytes (KB)" to formatNum(bytes / 1_000.0),
            "Megabytes (MB)" to formatNum(bytes / 1_000_000.0),
            "Gigabytes (GB)" to formatNum(bytes / 1_000_000_000.0),
            "Kibibytes (KiB)" to formatNum(bytes / 1024.0),
            "Mebibytes (MiB)" to formatNum(bytes / (1024.0 * 1024.0)),
            "Gibibytes (GiB)" to formatNum(bytes / (1024.0 * 1024.0 * 1024.0))
        )
    }

    fun convertDisplayUnits(value: Double, fromUnit: String, density: Float, fontScale: Float): Map<String, String> {
        val px = when (fromUnit) {
            "px" -> value
            "dp" -> value * density
            "sp" -> value * density * fontScale
            else -> value
        }
        return linkedMapOf(
            "Pixels (px)" to formatNum(px),
            "Density-independent (dp)" to formatNum(px / density.coerceAtLeast(0.5f)),
            "Scale-independent (sp)" to formatNum(px / (density * fontScale).coerceAtLeast(0.5f))
        )
    }

    fun convertTimeUnits(value: Double, fromUnit: String): Map<String, String> {
        val ms = when (fromUnit) {
            "ms" -> value
            "s" -> value * 1_000.0
            "min" -> value * 60_000.0
            "hr" -> value * 3_600_000.0
            "day" -> value * 86_400_000.0
            else -> value
        }
        return linkedMapOf(
            "Milliseconds" to formatNum(ms),
            "Seconds" to formatNum(ms / 1_000.0),
            "Minutes" to formatNum(ms / 60_000.0),
            "Hours" to formatNum(ms / 3_600_000.0),
            "Days" to formatNum(ms / 86_400_000.0)
        )
    }

    private fun formatNum(v: Double): String =
        if (abs(v) >= 100 || v == 0.0 || abs(v) == kotlin.math.floor(abs(v))) String.format(Locale.US, "%.2f", v).removeSuffix(".00")
        else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
}
