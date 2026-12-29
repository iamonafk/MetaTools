package com.example.data.pdfdoc

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.model.DocTemplateItem
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin Office/Document engine:
 * - Genuine OOXML `.docx` reader & writer (paragraphs, headings, lists, tables)
 * - Genuine OOXML `.xlsx` writer (for PDF Table Extractor)
 * - Markdown -> HTML / Plain Text / PDF
 * - RTF text extraction & clean RTF export
 * - Text encoding detection & cleanup utilities
 * - Built-in reusable Document Templates
 */
object OfficeAndTextEngine {

    // --- Pure-Kotlin DOCX Reader ---

    fun readDocxText(input: InputStream): String {
        var xmlBytes: ByteArray? = null
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    xmlBytes = zis.readBytes()
                    break
                }
                entry = zis.nextEntry
            }
        }
        val bytes = xmlBytes ?: error("Not a valid DOCX file (missing word/document.xml).")
        val sb = StringBuilder()
        var inTableCell = false
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.substringAfter(':')
            when (ev) {
                XmlPullParser.START_TAG -> {
                    when (tag) {
                        "tc" -> inTableCell = true
                        "tab" -> sb.append('\t')
                        "br" -> sb.append('\n')
                        "t" -> sb.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tag) {
                        "tc" -> {
                            inTableCell = false
                            sb.append(" | ")
                        }
                        "tr" -> sb.append('\n')
                        "p" -> if (!inTableCell) sb.append("\n\n")
                    }
                }
            }
            ev = parser.next()
        }
        return sb.toString().replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    // --- Pure-Kotlin DOCX Writer ---

    fun writeDocx(title: String, bodyText: String, output: OutputStream) {
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val paragraphsXml = buildString {
            if (title.isNotBlank()) {
                append("<w:p><w:pPr><w:pStyle w:val=\"Heading1\"/></w:pPr>")
                append("<w:r><w:rPr><w:b/><w:sz w:val=\"32\"/></w:rPr><w:t xml:space=\"preserve\">${esc(title)}</w:t></w:r></w:p>")
            }
            bodyText.lines().forEach { line ->
                val t = line.trimEnd()
                when {
                    t.startsWith("### ") -> {
                        append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"24\"/></w:rPr><w:t xml:space=\"preserve\">${esc(t.removePrefix("### "))}</w:t></w:r></w:p>")
                    }
                    t.startsWith("## ") -> {
                        append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"28\"/></w:rPr><w:t xml:space=\"preserve\">${esc(t.removePrefix("## "))}</w:t></w:r></w:p>")
                    }
                    t.startsWith("# ") -> {
                        append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"32\"/></w:rPr><w:t xml:space=\"preserve\">${esc(t.removePrefix("# "))}</w:t></w:r></w:p>")
                    }
                    t.startsWith("- ") || t.startsWith("* ") -> {
                        append("<w:p><w:r><w:t xml:space=\"preserve\">• ${esc(t.substring(2))}</w:t></w:r></w:p>")
                    }
                    else -> {
                        append("<w:p><w:r><w:t xml:space=\"preserve\">${esc(t)}</w:t></w:r></w:p>")
                    }
                }
            }
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$paragraphsXml<w:sectPr><w:pgSz w:w="11906" w:h="16838"/></w:sectPr></w:body>
</w:document>"""

        ZipOutputStream(output).use { zos ->
            fun put(name: String, xml: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("word/document.xml", docXml)
        }
    }

    // --- Pure-Kotlin XLSX Writer (for Table Extractor) ---

    fun writeXlsx(rows: List<List<String>>, output: OutputStream, sheetName: String = "Table1") {
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        fun colName(index: Int): String {
            var n = index
            val sb = StringBuilder()
            do {
                sb.insert(0, ('A' + (n % 26)))
                n = n / 26 - 1
            } while (n >= 0)
            return sb.toString()
        }

        val sheetRowsXml = buildString {
            rows.forEachIndexed { rIdx, cols ->
                append("<row r=\"${rIdx + 1}\">")
                cols.forEachIndexed { cIdx, cellVal ->
                    val ref = "${colName(cIdx)}${rIdx + 1}"
                    append("<c r=\"$ref\" t=\"inlineStr\"><is><t>${esc(cellVal)}</t></is></c>")
                }
                append("</row>")
            }
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${esc(sheetName.take(28))}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val sheet = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>$sheetRowsXml</sheetData>
</worksheet>"""

        ZipOutputStream(output).use { zos ->
            fun put(name: String, xml: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("xl/_rels/workbook.xml.rels", workbookRels)
            put("xl/workbook.xml", workbook)
            put("xl/worksheets/sheet1.xml", sheet)
        }
    }

    fun rowsToCsv(rows: List<List<String>>): String =
        rows.joinToString("\n") { cols ->
            cols.joinToString(",") { cell ->
                if (cell.contains(',') || cell.contains('"') || cell.contains('\n')) {
                    "\"${cell.replace("\"", "\"\"")}\""
                } else cell
            }
        }

    // --- Text / Markdown -> Paginated PDF ---

    fun exportTextToPdf(title: String, body: String, output: OutputStream): Int {
        val pageW = 595
        val pageH = 842
        val margin = 44f
        val maxW = pageW - margin * 2f

        val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subHPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 10.5f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 9f
        }

        val doc = PdfDocument()
        try {
            var pageNum = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var canvas = page.canvas
            var y = margin

            fun footer() {
                canvas.drawText("MetaTools Document • Page $pageNum", margin, pageH - 22f, footerPaint)
            }
            fun nextPage() {
                footer()
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                y = margin
            }
            fun drawWrapped(text: String, paint: Paint, lineH: Float) {
                if (text.isBlank()) {
                    y += lineH * 0.6f
                    if (y > pageH - 48f) nextPage()
                    return
                }
                val words = text.split(Regex("\\s+"))
                var cur = ""
                for (w in words) {
                    val cand = if (cur.isEmpty()) w else "$cur $w"
                    if (paint.measureText(cand) <= maxW) {
                        cur = cand
                    } else {
                        if (y + lineH > pageH - 48f) nextPage()
                        canvas.drawText(cur, margin, y + lineH * 0.8f, paint)
                        y += lineH
                        cur = w
                    }
                }
                if (cur.isNotEmpty()) {
                    if (y + lineH > pageH - 48f) nextPage()
                    canvas.drawText(cur, margin, y + lineH * 0.8f, paint)
                    y += lineH
                }
            }

            if (title.isNotBlank()) {
                drawWrapped(title, hPaint, 22f)
                y += 8f
            }
            body.lines().forEach { line ->
                when {
                    line.startsWith("# ") -> {
                        y += 6f
                        drawWrapped(line.removePrefix("# "), hPaint, 20f)
                    }
                    line.startsWith("## ") || line.startsWith("### ") -> {
                        y += 4f
                        drawWrapped(line.trimStart('#').trim(), subHPaint, 17f)
                    }
                    else -> drawWrapped(line, bodyPaint, 14f)
                }
            }
            footer()
            doc.finishPage(page)
            doc.writeTo(output)
            return pageNum
        } finally {
            runCatching { doc.close() }
        }
    }

    // --- Markdown -> HTML ---

    fun markdownToHtml(md: String, title: String = "Document"): String {
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        fun inlineFmt(s: String): String = esc(s)
            .replace(Regex("""\*\*(.+?)\*\*"""), "<strong>$1</strong>")
            .replace(Regex("""\*(.+?)\*"""), "<em>$1</em>")
            .replace(Regex("""`([^`]+)`"""), "<code>$1</code>")
            .replace(Regex("""\[([^\]]+)]\(([^)]+)\)"""), "<a href=\"$2\">$1</a>")

        val bodyHtml = buildString {
            var inCode = false
            md.lines().forEach { raw ->
                val line = raw.trimEnd()
                when {
                    line.startsWith("```") -> {
                        if (!inCode) {
                            appendLine("<pre><code>")
                            inCode = true
                        } else {
                            appendLine("</code></pre>")
                            inCode = false
                        }
                    }
                    inCode -> appendLine(esc(line))
                    line.startsWith("### ") -> appendLine("<h3>${inlineFmt(line.removePrefix("### "))}</h3>")
                    line.startsWith("## ") -> appendLine("<h2>${inlineFmt(line.removePrefix("## "))}</h2>")
                    line.startsWith("# ") -> appendLine("<h1>${inlineFmt(line.removePrefix("# "))}</h1>")
                    line.startsWith("> ") -> appendLine("<blockquote>${inlineFmt(line.removePrefix("> "))}</blockquote>")
                    line.startsWith("- ") || line.startsWith("* ") -> appendLine("<li>${inlineFmt(line.substring(2))}</li>")
                    line.isBlank() -> appendLine("<br>")
                    else -> appendLine("<p>${inlineFmt(line)}</p>")
                }
            }
            if (inCode) appendLine("</code></pre>")
        }
        return """<!DOCTYPE html><html><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${esc(title)}</title>
<style>body{font-family:system-ui,-apple-system,sans-serif;max-width:780px;margin:24px auto;padding:0 16px;line-height:1.6;background:#0a0a0a;color:#f3f4f6}
h1,h2,h3{color:#2dd4bf}pre{background:#18181b;padding:12px;border-radius:8px;overflow:auto}code{font-family:monospace;background:#1f2937;padding:2px 4px;border-radius:4px}
blockquote{border-left:3px solid #2dd4bf;padding-left:12px;color:#9ca3af}a{color:#5eead4}</style></head><body>$bodyHtml</body></html>"""
    }

    // --- Lightweight RTF Export & Strip ---

    fun textToRtf(text: String): String {
        val escaped = text
            .replace("\\", "\\\\")
            .replace("{", "\\{")
            .replace("}", "\\}")
            .replace("\n", "\\par\n")
        return "{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Helvetica;}}\\fs22 $escaped}"
    }

    fun stripRtfToText(rtf: String): String =
        rtf.replace("\\par", "\n")
            .replace(Regex("""\\[a-zA-Z]+-?\d*\s?"""), "")
            .replace("{", "")
            .replace("}", "")
            .trim()

    // --- Encoding Detection ---

    fun detectEncodingAndDecode(bytes: ByteArray): Pair<String, String> = when {
        bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
            "UTF-8 BOM" to String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
            "UTF-16 BE" to String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16BE"))
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
            "UTF-16 LE" to String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16LE"))
        else -> "UTF-8" to String(bytes, Charsets.UTF_8)
    }

    // --- Built-in Document Templates ---

    fun builtInTemplates(): List<DocTemplateItem> = listOf(
        DocTemplateItem(
            id = "dt_notes", name = "Structured Notes", category = "Notes", isBuiltIn = true,
            body = "# {{TITLE}}\nDate: {{DATE}}\n\n## Key Points\n- Point 1\n- Point 2\n\n## Summary\nWrite your concise summary here."
        ),
        DocTemplateItem(
            id = "dt_report", name = "Technical Report", category = "Report", isBuiltIn = true,
            body = "# {{TITLE}}\nAuthor: {{AUTHOR}}\nDate: {{DATE}}\n\n## Executive Summary\nOverview of findings.\n\n## Details\nDetailed analysis.\n\n## Conclusion\nRecommended next steps."
        ),
        DocTemplateItem(
            id = "dt_letter", name = "Formal Letter", category = "Letter", isBuiltIn = true,
            body = "Date: {{DATE}}\n\nTo: {{RECIPIENT}}\nSubject: {{TITLE}}\n\nDear {{RECIPIENT}},\n\nWrite your message here.\n\nSincerely,\n{{AUTHOR}}"
        ),
        DocTemplateItem(
            id = "dt_invoice", name = "Simple Invoice", category = "Invoice", isBuiltIn = true,
            body = "# INVOICE — {{TITLE}}\nDate: {{DATE}}\nFrom: {{AUTHOR}}\nBill To: {{RECIPIENT}}\n\n## Line Items\n- Item A | Qty: 1 | Price: $100\n- Item B | Qty: 2 | Price: $50\n\n## Total\nSubtotal: $200\nNotes: Payment due within 14 days."
        ),
        DocTemplateItem(
            id = "dt_spec", name = "Project Spec", category = "Project", isBuiltIn = true,
            body = "# {{TITLE}} Specification\nOwner: {{AUTHOR}}\nDate: {{DATE}}\n\n## Goals\n- Goal 1\n\n## Scope\nDefine inclusions and limits.\n\n## Milestones\n- Phase 1\n- Phase 2"
        ),
        DocTemplateItem(
            id = "dt_minutes", name = "Meeting Minutes", category = "Notes", isBuiltIn = true,
            body = "# Meeting: {{TITLE}}\nDate: {{DATE}}\nFacilitator: {{AUTHOR}}\n\n## Agenda\n- Topic 1\n\n## Decisions\n- Decision 1\n\n## Action Items\n- Owner: Task"
        )
    )
}
