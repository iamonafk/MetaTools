package com.example.data.backupchangelog

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.model.BackupChangelogDefaults
import com.example.model.BackupChangelogProject
import com.example.model.BackupChangelogTemplate
import com.example.model.ChangelogCategoryGroup
import com.example.model.ChangelogExportOptions
import com.example.model.ChangelogFilterStatus
import com.example.model.ChangelogIssueSeverity
import com.example.model.ChangelogSearchFilter
import com.example.model.ChangelogSearchScope
import com.example.model.BackupChangelogSortMode
import com.example.model.ChangelogSuggestion
import com.example.model.ChangelogValidationIssue
import com.example.model.SelectedChangelogEntry
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Pure formatting, search, text cleanup, validation, note suggestion,
 * and multi-page PDF export engine for Backup Changelogs.
 */
object BackupChangelogEngine {

    fun groupedVisibleEntries(
        project: BackupChangelogProject,
        options: ChangelogExportOptions = ChangelogExportOptions(
            includeHeader = project.includeHeader,
            includeNote = project.includeNote
        )
    ): List<Pair<String, List<SelectedChangelogEntry>>> {
        val filtered = project.entries.filter { entry ->
            if (entry.category in project.hiddenCategories) return@filter false
            if (options.selectedCategories.isNotEmpty() && entry.category !in options.selectedCategories) return@filter false
            if (options.selectedEntryIds.isNotEmpty() && entry.id !in options.selectedEntryIds) return@filter false
            true
        }
        if (filtered.isEmpty()) return emptyList()

        val grouped = filtered
            .sortedBy { it.order }
            .groupBy { it.category }

        val orderedKeys = buildList {
            for (cat in project.categoryOrder) {
                if (cat in grouped && cat !in this) add(cat)
            }
            for (cat in grouped.keys) {
                if (cat !in this) add(cat)
            }
        }
        return orderedKeys.mapNotNull { key ->
            val list = grouped[key]
            if (list.isNullOrEmpty()) null else key to list
        }
    }

    fun buildHeaderText(project: BackupChangelogProject): String {
        val backupLine = project.resolvedBackupFile().ifEmpty { "" }
        val authorLine = project.resolvedAuthor().ifEmpty { "" }
        val compatLine = project.compatibility.trim()
        val dateLine = project.releaseDate.trim()
        return buildString {
            appendLine("Backup File: $backupLine")
            appendLine("Author: $authorLine")
            appendLine("Channel: ${BackupChangelogDefaults.FIXED_CHANNEL}")
            appendLine("Compatibility: $compatLine")
            append("Release Date: $dateLine")
        }
    }

    fun formatEntryLine(entry: SelectedChangelogEntry): String {
        val title = entry.title.trim()
        val desc = entry.description.trim()
        val num = entry.bracketNumber.coerceAtLeast(1)
        return if (desc.isNotEmpty()) {
            "[ $num ] $title: $desc"
        } else {
            "[ $num ] $title"
        }
    }

    fun buildCategoryText(
        category: String,
        entries: List<SelectedChangelogEntry>,
        separator: String = "—>"
    ): String {
        if (entries.isEmpty()) return ""
        return buildString {
            appendLine("$separator $category")
            entries.sortedBy { it.order }.forEachIndexed { idx, entry ->
                append(formatEntryLine(entry))
                if (idx < entries.lastIndex) appendLine()
            }
        }
    }

    fun buildChangeLogsText(
        project: BackupChangelogProject,
        options: ChangelogExportOptions = ChangelogExportOptions(
            includeHeader = project.includeHeader,
            includeNote = project.includeNote
        )
    ): String {
        val groups = groupedVisibleEntries(project, options)
        if (groups.isEmpty()) return ""
        return buildString {
            appendLine("Change Logs:")
            if (!options.compactFormat) appendLine()
            groups.forEachIndexed { gIdx, (category, items) ->
                append(buildCategoryText(category, items, options.customSeparator))
                if (gIdx < groups.lastIndex) {
                    appendLine()
                    if (!options.compactFormat) appendLine()
                }
            }
        }
    }

    /**
     * Produces the exact requested MetaTools release changelog text format.
     */
    fun buildOutputText(
        project: BackupChangelogProject,
        options: ChangelogExportOptions = ChangelogExportOptions(
            includeHeader = project.includeHeader,
            includeNote = project.includeNote
        )
    ): String {
        val parts = mutableListOf<String>()

        if (options.includeHeader) {
            parts.add(buildHeaderText(project))
        }

        val changeLogs = buildChangeLogsText(project, options)
        if (changeLogs.isNotEmpty()) {
            parts.add(changeLogs)
        }

        val cleanNote = project.note.trim()
        if (options.includeNote && cleanNote.isNotEmpty()) {
            parts.add("Note:\n$cleanNote")
        }

        return parts.joinToString("\n\n")
    }

    fun buildPlainText(
        project: BackupChangelogProject,
        options: ChangelogExportOptions = ChangelogExportOptions(
            includeHeader = project.includeHeader,
            includeNote = project.includeNote
        )
    ): String {
        val parts = mutableListOf<String>()
        if (options.includeHeader) {
            parts.add(
                buildString {
                    appendLine("Backup File: ${project.resolvedBackupFile()}")
                    appendLine("Author: ${project.resolvedAuthor()}")
                    appendLine("Channel: ${BackupChangelogDefaults.FIXED_CHANNEL}")
                    appendLine("Compatibility: ${project.compatibility.trim()}")
                    append("Release Date: ${project.releaseDate.trim()}")
                }
            )
        }
        val groups = groupedVisibleEntries(project, options)
        if (groups.isNotEmpty()) {
            parts.add(buildString {
                appendLine("Change Logs:")
                groups.forEachIndexed { gIdx, (cat, items) ->
                    appendLine()
                    appendLine(cat)
                    items.forEach { e ->
                        val desc = e.description.trim()
                        val line = if (desc.isNotEmpty()) "- ${e.title.trim()}: $desc" else "- ${e.title.trim()}"
                        appendLine(line)
                    }
                    if (gIdx == groups.lastIndex && length > 0 && this[length - 1] == '\n') {
                        deleteCharAt(length - 1)
                    }
                }
            })
        }
        val note = project.note.trim()
        if (options.includeNote && note.isNotEmpty()) {
            parts.add("Note:\n$note")
        }
        return parts.joinToString("\n\n")
    }

    fun buildMarkdown(
        project: BackupChangelogProject,
        options: ChangelogExportOptions = ChangelogExportOptions(
            includeHeader = project.includeHeader,
            includeNote = project.includeNote
        )
    ): String {
        val parts = mutableListOf<String>()
        if (options.includeHeader) {
            val title = project.resolvedBackupFile().ifEmpty { project.projectName }
            parts.add(
                buildString {
                    appendLine("# $title")
                    appendLine()
                    appendLine("- **Backup File:** ${project.resolvedBackupFile()}")
                    appendLine("- **Author:** ${project.resolvedAuthor()}")
                    appendLine("- **Channel:** ${BackupChangelogDefaults.FIXED_CHANNEL}")
                    appendLine("- **Compatibility:** ${project.compatibility.trim()}")
                    append("- **Release Date:** ${project.releaseDate.trim()}")
                }
            )
        }
        val groups = groupedVisibleEntries(project, options)
        if (groups.isNotEmpty()) {
            parts.add(buildString {
                appendLine("## Change Logs")
                groups.forEach { (cat, items) ->
                    appendLine()
                    appendLine("### $cat")
                    items.forEach { e ->
                        val desc = e.description.trim()
                        val line = if (desc.isNotEmpty()) {
                            "- **[ ${e.bracketNumber.coerceAtLeast(1)} ] ${e.title.trim()}**: $desc"
                        } else {
                            "- **[ ${e.bracketNumber.coerceAtLeast(1)} ] ${e.title.trim()}**"
                        }
                        appendLine(line)
                    }
                }
            }.trimEnd())
        }
        val note = project.note.trim()
        if (options.includeNote && note.isNotEmpty()) {
            parts.add("## Note\n\n$note")
        }
        return parts.joinToString("\n\n")
    }

    fun buildHtml(
        project: BackupChangelogProject,
        options: ChangelogExportOptions = ChangelogExportOptions(
            includeHeader = project.includeHeader,
            includeNote = project.includeNote
        )
    ): String {
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val title = esc(project.resolvedBackupFile().ifEmpty { project.projectName })
        val groups = groupedVisibleEntries(project, options)
        return buildString {
            appendLine("<!DOCTYPE html>")
            appendLine("<html lang=\"en\"><head><meta charset=\"UTF-8\">")
            appendLine("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
            appendLine("<title>$title</title>")
            appendLine("<style>")
            appendLine("body{font-family:-apple-system,Segoe UI,Roboto,sans-serif;background:#0a0a0a;color:#f5f5f5;margin:0;padding:24px;line-height:1.55}")
            appendLine(".wrap{max-width:760px;margin:0 auto;background:#121212;border:1px solid #262626;border-radius:14px;padding:24px}")
            appendLine("h1{margin:0 0 12px;font-size:22px;color:#fff}.meta{background:#181818;border:1px solid #2c2c2c;border-radius:10px;padding:12px 16px;font-size:14px}")
            appendLine(".meta div{margin:3px 0}.cat{margin-top:20px;font-size:16px;font-weight:700;color:#4fd1c5}")
            appendLine(".entry{margin:8px 0;padding-left:8px;border-left:2px solid #2d3748}.num{color:#4fd1c5;font-weight:600}")
            appendLine(".note{margin-top:22px;background:#181818;border:1px solid #2c2c2c;border-radius:10px;padding:12px 16px}")
            appendLine("</style></head><body><div class=\"wrap\">")
            appendLine("<h1>$title</h1>")
            if (options.includeHeader) {
                appendLine("<div class=\"meta\">")
                appendLine("<div><strong>Backup File:</strong> ${esc(project.resolvedBackupFile())}</div>")
                appendLine("<div><strong>Author:</strong> ${esc(project.resolvedAuthor())}</div>")
                appendLine("<div><strong>Channel:</strong> ${esc(BackupChangelogDefaults.FIXED_CHANNEL)}</div>")
                appendLine("<div><strong>Compatibility:</strong> ${esc(project.compatibility.trim())}</div>")
                appendLine("<div><strong>Release Date:</strong> ${esc(project.releaseDate.trim())}</div>")
                appendLine("</div>")
            }
            if (groups.isNotEmpty()) {
                appendLine("<h2>Change Logs</h2>")
                groups.forEach { (cat, items) ->
                    appendLine("<div class=\"cat\">&mdash;&gt; ${esc(cat)}</div>")
                    items.forEach { e ->
                        val desc = e.description.trim()
                        val body = if (desc.isNotEmpty()) {
                            "<strong>${esc(e.title.trim())}</strong>: ${esc(desc)}"
                        } else {
                            "<strong>${esc(e.title.trim())}</strong>"
                        }
                        appendLine("<div class=\"entry\"><span class=\"num\">[ ${e.bracketNumber.coerceAtLeast(1)} ]</span> $body</div>")
                    }
                }
            }
            val note = project.note.trim()
            if (options.includeNote && note.isNotEmpty()) {
                appendLine("<div class=\"note\"><strong>Note:</strong><br>${esc(note).replace("\n", "<br>")}</div>")
            }
            appendLine("</div></body></html>")
        }
    }

    /**
     * Multi-page readable PDF export using Android's built-in PdfDocument.
     * Safe to run off the main thread.
     */
    fun exportPdf(
        project: BackupChangelogProject,
        outputStream: OutputStream,
        options: ChangelogExportOptions = ChangelogExportOptions(
            includeHeader = project.includeHeader,
            includeNote = project.includeNote
        )
    ): Int {
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 42f
        val contentWidth = pageWidth - margin * 2f

        val doc = PdfDocument()
        try {
            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = page.canvas
            var y = margin

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5563")
                textSize = 10.5f
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F2937")
                textSize = 10.5f
            }
            val catPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F766E")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F3F4F6")
                style = Paint.Style.FILL
            }
            val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D1D5DB")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 9f
            }

            fun drawFooter() {
                val footerText = "MetaTools • Backup Changelogs • Page $pageNumber"
                canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, boxStroke)
                canvas.drawText(footerText, margin, pageHeight - 22f, footerPaint)
            }

            fun finishAndStartNewPage() {
                drawFooter()
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > pageHeight - 54f) {
                    finishAndStartNewPage()
                }
            }

            fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
                val result = mutableListOf<String>()
                text.split('\n').forEach { para ->
                    if (para.isBlank()) {
                        result.add("")
                    } else {
                        val words = para.split(Regex("\\s+"))
                        var current = ""
                        for (word in words) {
                            val candidate = if (current.isEmpty()) word else "$current $word"
                            if (paint.measureText(candidate) <= maxWidth) {
                                current = candidate
                            } else {
                                if (current.isNotEmpty()) result.add(current)
                                current = word
                            }
                        }
                        if (current.isNotEmpty()) result.add(current)
                    }
                }
                return result
            }

            // Document Header
            val mainTitle = project.resolvedBackupFile().ifEmpty { project.projectName }
            canvas.drawText(mainTitle, margin, y + 14f, titlePaint)
            y += 22f
            canvas.drawText("Release Changelog — Generated by MetaTools", margin, y + 10f, subtitlePaint)
            y += 20f

            if (options.includeHeader) {
                val details = listOf(
                    "Backup File" to project.resolvedBackupFile().ifEmpty { "—" },
                    "Author" to project.resolvedAuthor().ifEmpty { "—" },
                    "Channel" to BackupChangelogDefaults.FIXED_CHANNEL,
                    "Compatibility" to project.compatibility.trim().ifEmpty { "—" },
                    "Release Date" to project.releaseDate.trim().ifEmpty { "—" }
                )
                val boxTop = y
                val boxHeight = details.size * 16f + 16f
                val rect = RectF(margin, boxTop, pageWidth - margin, boxTop + boxHeight)
                canvas.drawRoundRect(rect, 8f, 8f, boxFill)
                canvas.drawRoundRect(rect, 8f, 8f, boxStroke)
                var ly = boxTop + 19f
                for ((k, v) in details) {
                    canvas.drawText("$k:", margin + 12f, ly, labelPaint)
                    val vLines = wrapText(v, bodyPaint, contentWidth - 115f)
                    canvas.drawText(vLines.firstOrNull().orEmpty(), margin + 105f, ly, bodyPaint)
                    ly += 16f
                }
                y = boxTop + boxHeight + 18f
            }

            val groups = groupedVisibleEntries(project, options)
            if (groups.isNotEmpty()) {
                ensureSpace(24f)
                canvas.drawText("Change Logs:", margin, y + 12f, titlePaint.apply { textSize = 14f })
                y += 24f

                for ((cat, items) in groups) {
                    ensureSpace(32f)
                    canvas.drawText("${options.customSeparator} $cat", margin, y + 12f, catPaint)
                    y += 18f
                    for (entry in items) {
                        val line = formatEntryLine(entry)
                        val wrapped = wrapText(line, bodyPaint, contentWidth - 12f)
                        ensureSpace(wrapped.size * 14f + 6f)
                        for (wl in wrapped) {
                            canvas.drawText(wl, margin + 8f, y + 10f, bodyPaint)
                            y += 14f
                        }
                        y += 4f
                    }
                    y += 8f
                }
            }

            val note = project.note.trim()
            if (options.includeNote && note.isNotEmpty()) {
                val wrappedNote = wrapText(note, bodyPaint, contentWidth - 24f)
                val noteBoxHeight = wrappedNote.size * 14f + 34f
                ensureSpace(noteBoxHeight.coerceAtMost(200f))
                canvas.drawText("Note:", margin, y + 12f, labelPaint)
                y += 18f
                for (nl in wrappedNote) {
                    ensureSpace(16f)
                    canvas.drawText(nl, margin + 8f, y + 10f, bodyPaint)
                    y += 14f
                }
            }

            drawFooter()
            doc.finishPage(page)
            doc.writeTo(outputStream)
            return pageNumber
        } finally {
            runCatching { doc.close() }
        }
    }

    /**
     * Global multi-token / exact-phrase / scoped search & sorting across suggestions.
     */
    fun searchAndFilterSuggestions(
        categories: List<ChangelogCategoryGroup>,
        filter: ChangelogSearchFilter,
        addedTitlesNorm: Set<String>,
        favoriteIds: Set<String>,
        usageCounts: Map<String, Int>,
        onlyCategory: String? = null
    ): List<ChangelogSuggestion> {
        val rawQuery = filter.query.trim()
        val queryLower = rawQuery.lowercase(Locale.ROOT)
        val tokens = if (queryLower.isEmpty()) emptyList() else queryLower.split(Regex("\\s+")).filter { it.isNotEmpty() }

        val flat = categories
            .filter { onlyCategory == null || it.name.equals(onlyCategory, ignoreCase = true) }
            .flatMap { it.suggestions }

        val matched = flat.filter { s ->
            when (filter.status) {
                ChangelogFilterStatus.ALL -> true
                ChangelogFilterStatus.ADDED -> s.title.trim().lowercase(Locale.ROOT) in addedTitlesNorm
                ChangelogFilterStatus.UNADDED -> s.title.trim().lowercase(Locale.ROOT) !in addedTitlesNorm
                ChangelogFilterStatus.FAVORITES -> s.id in favoriteIds
                ChangelogFilterStatus.CUSTOM -> s.isCustom
            }
        }.filter { s ->
            if (queryLower.isEmpty()) return@filter true
            val haystack = when (filter.scope) {
                ChangelogSearchScope.ALL -> "${s.title} ${s.description} ${s.category}"
                ChangelogSearchScope.TITLE -> s.title
                ChangelogSearchScope.DESCRIPTION -> s.description
                ChangelogSearchScope.CATEGORY -> s.category
            }.lowercase(Locale.ROOT)

            if (filter.exactPhrase) {
                haystack.contains(queryLower)
            } else {
                tokens.all { haystack.contains(it) }
            }
        }

        return when (filter.sortMode) {
            BackupChangelogSortMode.SOURCE_ORDER -> matched
            BackupChangelogSortMode.A_TO_Z -> matched.sortedBy { it.title.lowercase(Locale.ROOT) }
            BackupChangelogSortMode.Z_TO_A -> matched.sortedByDescending { it.title.lowercase(Locale.ROOT) }
            BackupChangelogSortMode.POPULARITY -> matched.sortedByDescending { usageCounts[it.id] ?: 0 }
            BackupChangelogSortMode.RECENT -> matched.sortedByDescending { it.createdAtMs }
            BackupChangelogSortMode.CATEGORY -> matched.sortedWith(compareBy({ it.category.lowercase(Locale.ROOT) }, { it.title.lowercase(Locale.ROOT) }))
            BackupChangelogSortMode.TITLE_LENGTH -> matched.sortedBy { it.title.length }
        }
    }

    /**
     * Generates factual, category-aware draft note suggestions without making unsupported claims.
     */
    fun generateNoteSuggestions(project: BackupChangelogProject): List<String> {
        val visibleCats = groupedVisibleEntries(project).map { it.first }
        if (visibleCats.isEmpty()) {
            return listOf(
                "Updated changelog for this backup release.",
                "Review the selected categories and compatibility details before importing."
            )
        }
        val top = visibleCats.take(3)
        val joined = when (top.size) {
            1 -> top[0]
            2 -> "${top[0]} and ${top[1]}"
            else -> "${top[0]}, ${top[1]}, and ${top[2]}"
        }
        val count = project.entries.count { it.category !in project.hiddenCategories }
        return listOf(
            "This backup includes $count selected updates focused on $joined.",
            "Highlights in this release cover $joined. Check compatibility (${project.compatibility.ifBlank { "base version" }}) before applying.",
            "Curated changelog covering ${visibleCats.size} categories, led by $joined."
        )
    }

    /**
     * Pre-export quality and validation checklist.
     */
    fun validateProject(project: BackupChangelogProject): List<ChangelogValidationIssue> {
        val issues = mutableListOf<ChangelogValidationIssue>()

        if (project.resolvedBackupFile().isEmpty()) {
            issues.add(
                ChangelogValidationIssue(
                    ChangelogIssueSeverity.WARNING,
                    "Missing Backup File name",
                    "Select or enter a Backup File name before publishing."
                )
            )
        }
        if (project.resolvedAuthor().isEmpty()) {
            issues.add(
                ChangelogValidationIssue(
                    ChangelogIssueSeverity.WARNING,
                    "Missing Author",
                    "Add at least one author handle for proper credit."
                )
            )
        }
        if (project.compatibility.trim().isEmpty()) {
            issues.add(
                ChangelogValidationIssue(
                    ChangelogIssueSeverity.WARNING,
                    "Missing Compatibility",
                    "Specify the compatible Instagram base version (e.g., Instagram Base V461+)."
                )
            )
        }
        if (!isValidDate(project.releaseDate.trim(), project.dateFormat)) {
            issues.add(
                ChangelogValidationIssue(
                    ChangelogIssueSeverity.WARNING,
                    "Invalid Release Date format",
                    "Date '${project.releaseDate}' does not match format ${project.dateFormat}."
                )
            )
        }

        val visible = groupedVisibleEntries(project)
        if (visible.isEmpty()) {
            issues.add(
                ChangelogValidationIssue(
                    ChangelogIssueSeverity.ERROR,
                    "Empty Changelog",
                    "Add at least one changelog entry before exporting."
                )
            )
        }

        val seenNorm = mutableSetOf<String>()
        for (entry in project.entries) {
            if (entry.title.trim().isEmpty()) {
                issues.add(
                    ChangelogValidationIssue(
                        ChangelogIssueSeverity.ERROR,
                        "Empty Entry Title",
                        "An entry in '${entry.category}' has an empty title.",
                        entryId = entry.id
                    )
                )
            }
            if (entry.bracketNumber < 1) {
                issues.add(
                    ChangelogValidationIssue(
                        ChangelogIssueSeverity.ERROR,
                        "Invalid Bracket Number",
                        "Entry '${entry.title}' has bracket number ${entry.bracketNumber} (must be >= 1).",
                        entryId = entry.id
                    )
                )
            }
            if (entry.title.contains("  ") || entry.description.contains("  ")) {
                issues.add(
                    ChangelogValidationIssue(
                        ChangelogIssueSeverity.INFO,
                        "Excessive Whitespace",
                        "Entry '${entry.title.trim()}' has extra spaces — run Whitespace Cleanup.",
                        entryId = entry.id
                    )
                )
            }
            val normKey = "${entry.category.lowercase(Locale.ROOT)}|${entry.title.trim().lowercase(Locale.ROOT)}"
            if (!seenNorm.add(normKey)) {
                issues.add(
                    ChangelogValidationIssue(
                        ChangelogIssueSeverity.WARNING,
                        "Duplicate Entry",
                        "'${entry.title}' appears more than once in '${entry.category}'.",
                        entryId = entry.id
                    )
                )
            }
        }
        return issues
    }

    fun isValidDate(dateStr: String, pattern: String): Boolean {
        if (dateStr.isEmpty()) return false
        return runCatching {
            val sdf = SimpleDateFormat(pattern, Locale.US)
            sdf.isLenient = false
            sdf.parse(dateStr) != null
        }.getOrDefault(false)
    }

    fun cleanWhitespace(text: String): String =
        text.trim().replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n")

    fun capitalizeSentence(text: String): String {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return ""
        return cleaned.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

    fun applyFindAndReplace(
        entries: List<SelectedChangelogEntry>,
        find: String,
        replace: String,
        ignoreCase: Boolean = true
    ): Pair<List<SelectedChangelogEntry>, Int> {
        if (find.isEmpty()) return entries to 0
        var count = 0
        val updated = entries.map { e ->
            val newTitle = if (e.title.contains(find, ignoreCase = ignoreCase)) {
                count++
                e.title.replace(find, replace, ignoreCase = ignoreCase)
            } else e.title
            val newDesc = if (e.description.contains(find, ignoreCase = ignoreCase)) {
                count++
                e.description.replace(find, replace, ignoreCase = ignoreCase)
            } else e.description
            if (newTitle != e.title || newDesc != e.description) e.copy(title = newTitle, description = newDesc) else e
        }
        return updated to count
    }

    fun builtInTemplates(): List<BackupChangelogTemplate> = listOf(
        BackupChangelogTemplate(
            id = "tpl_blank",
            name = "Blank Changelog",
            description = "Clean slate with only your header and fixed channel.",
            isBuiltIn = true,
            compatibilityHint = "Instagram Base V461+"
        ),
        BackupChangelogTemplate(
            id = "tpl_minimal",
            name = "Minimal Release",
            description = "Quick single-category release ready for fast posting.",
            isBuiltIn = true,
            defaultCategories = listOf("BUG FIXES"),
            defaultNote = "Minor update focused on reliability and polish."
        ),
        BackupChangelogTemplate(
            id = "tpl_detailed",
            name = "Detailed Multi-Category",
            description = "Structured template covering Profile, Direct, Reels, and Stories.",
            isBuiltIn = true,
            defaultCategories = listOf("PROFILE & AVATARS", "DIRECT & MESSAGING", "REELS & VIDEO", "STORIES & CREATION"),
            defaultNote = "Comprehensive changelog summarizing the updates in this backup."
        ),
        BackupChangelogTemplate(
            id = "tpl_creator",
            name = "Creator Release",
            description = "Tailored for backup creators publishing to @instaconfigs.",
            isBuiltIn = true,
            backupFileHint = "Askxtylishh_v1",
            compatibilityHint = "Instagram Base V461+",
            defaultCategories = listOf("REELS & VIDEO", "DIRECT & MESSAGING", "PERFORMANCE & STABILITY"),
            defaultNote = "Thank you for using this backup release."
        ),
        BackupChangelogTemplate(
            id = "tpl_bugfix",
            name = "Bug-Fix Release",
            description = "Focused on fixes and stability improvements.",
            isBuiltIn = true,
            defaultCategories = listOf("BUG FIXES", "ADDITIONAL BUG FIXES"),
            defaultNote = "This update addresses reported issues and improves overall stability."
        ),
        BackupChangelogTemplate(
            id = "tpl_feature",
            name = "Feature Update",
            description = "Highlights new feature additions across major Instagram surfaces.",
            isBuiltIn = true,
            defaultCategories = listOf("NOTES & MUSIC", "CAMERA & INSTANTS", "EXPLORE & SEARCH"),
            defaultNote = "Major feature update bringing refreshed controls and UI refinements."
        ),
        BackupChangelogTemplate(
            id = "tpl_performance",
            name = "Performance Update",
            description = "Focused on speed, media pipeline, and smoothness.",
            isBuiltIn = true,
            defaultCategories = listOf("PERFORMANCE & STABILITY", "SYSTEM & INFRASTRUCTURE", "MEDIA & UPLOADS"),
            defaultNote = "Optimized for smoother scrolling, faster loading, and improved reliability."
        )
    )
}
