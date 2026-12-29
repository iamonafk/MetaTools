package com.example.model

import java.util.UUID

enum class PdfDocGroup(val label: String) {
    VIEW_EDIT("View & Edit"),
    CONVERT("Convert"),
    ORGANIZE_OPTIMIZE("Organize & Optimize"),
    SECURITY_SIGN("Security & Sign"),
    EXTRACT_OCR("Extract & OCR"),
    DOCS_MANAGE("Documents & Files")
}

/**
 * All 25 independent PDF & Document tools added under the Tools > PDF & Documents category.
 */
enum class PdfDocToolId(
    val key: String,
    val title: String,
    val subtitle: String,
    val group: PdfDocGroup,
    val keywords: String,
    val capabilitySummary: String
) {
    PDF_READER_PRO(
        "pdf_reader_pro", "PDF Reader Pro",
        "View PDFs with zoom, search, bookmarks, thumbnails, rotation, reading modes & history",
        PdfDocGroup.VIEW_EDIT, "reader viewer zoom search bookmarks thumbnails rotate dark mode",
        "Lazy page rendering, pinch/button zoom, text search, bookmarks, notes, page rotation, inverted night reading mode, thumbnails, recent files."
    ),
    PDF_EDITOR(
        "pdf_editor", "PDF Editor",
        "Overlay text, shapes, highlights, comments, images & signatures onto PDF pages",
        PdfDocGroup.VIEW_EDIT, "editor text image shape highlight comment annotate modify",
        "Adds new text blocks, highlight boxes, rectangle/line shapes, comment notes, images & stamps. Clearly distinguishes new overlays from scanned/flattened content."
    ),
    PDF_MERGER(
        "pdf_merger", "PDF Merger",
        "Combine multiple PDFs, reorder files, choose page ranges & export one PDF",
        PdfDocGroup.ORGANIZE_OPTIMIZE, "merge combine join multiple range reorder",
        "Multi-PDF SAF picker, reorder up/down, custom page range per file, total page preview, atomic combined PDF export."
    ),
    PDF_SPLITTER(
        "pdf_splitter", "PDF Splitter",
        "Split PDFs into single pages, custom ranges, or fixed-size chunks (ZIP batch export)",
        PdfDocGroup.ORGANIZE_OPTIMIZE, "split extract pages ranges chunks zip batch",
        "Individual pages, custom page ranges, or equal N-page chunks exported cleanly as a PDF or batched ZIP archive."
    ),
    PDF_COMPRESSOR(
        "pdf_compressor", "PDF Compressor",
        "Reduce PDF size with configurable image resolution & JPEG compression",
        PdfDocGroup.ORGANIZE_OPTIMIZE, "compress shrink optimize size dpi quality",
        "Re-encodes pages/images with selectable DPI & JPEG quality presets, reporting exact before/after size and percentage saved."
    ),
    PDF_TO_WORD(
        "pdf_to_word", "PDF to Word Converter",
        "Convert supported PDF text into editable DOCX preserving headings & paragraphs",
        PdfDocGroup.CONVERT, "pdf word docx convert editable extract",
        "Extracts selectable text per page with heading heuristics and creates a real OOXML .docx file. Scanned PDFs should be run through OCR first."
    ),
    WORD_TO_PDF(
        "word_to_pdf", "Word to PDF Converter",
        "Convert DOCX documents into paginated, printable PDFs preserving headings & tables",
        PdfDocGroup.CONVERT, "word docx pdf convert print layout",
        "Reads OOXML .docx paragraphs, headings, lists & tables and renders a clean multi-page A4 PDF offline."
    ),
    PDF_TO_IMAGE(
        "pdf_to_image", "PDF to Image Converter",
        "Export PDF pages as PNG or JPG with selectable DPI & page range",
        PdfDocGroup.CONVERT, "pdf image png jpg render export zip dpi",
        "Renders chosen pages lazily at 100–300 DPI to PNG/JPG (single image or batch ZIP archive)."
    ),
    IMAGE_TO_PDF(
        "image_to_pdf", "Image to PDF Maker",
        "Combine multiple images into one PDF with page size, margins, orientation & quality",
        PdfDocGroup.CONVERT, "image photo jpg png pdf maker merge scan",
        "Multi-image Photo Picker, reorder, A4/Letter/Fit page sizes, portrait/landscape, margins, fit/fill, JPEG quality."
    ),
    PDF_PAGE_ORGANIZER(
        "pdf_page_organizer", "PDF Page Organizer",
        "Visually reorder, rotate, duplicate, delete, extract & insert blank pages",
        PdfDocGroup.ORGANIZE_OPTIMIZE, "organize reorder rotate duplicate delete insert blank",
        "Thumbnail grid/list with per-page rotate 90°, duplicate, delete, move up/down, insert blank page, and safe copy export."
    ),
    PDF_PROTECTION_MANAGER(
        "pdf_protection_manager", "PDF Protection Manager",
        "Encrypt PDFs with real AES-128 passwords/permissions or unlock authorized files",
        PdfDocGroup.SECURITY_SIGN, "protect password encrypt decrypt unlock permissions aes",
        "Genuine PDFBox AES-128 StandardProtectionPolicy encryption & verified decryption. Never claims protection unless output is actually encrypted."
    ),
    PDF_SIGN_STAMP(
        "pdf_sign_stamp", "PDF Sign & Stamp",
        "Draw handwritten signatures, type signatures, add date/custom stamps & place on any page",
        PdfDocGroup.SECURITY_SIGN, "sign signature draw stamp initials date approve",
        "Touch-draw canvas signature, typed signature, date stamp, custom APPROVED/CONFIDENTIAL/DRAFT stamps, adjustable position & size."
    ),
    PDF_OCR_SCANNER(
        "pdf_ocr_scanner", "PDF OCR Scanner",
        "Extract searchable text from scanned PDFs/images offline using ML Kit OCR",
        PdfDocGroup.EXTRACT_OCR, "ocr scan recognize text searchable pdf mlkit offline",
        "Bundled on-device ML Kit Latin text recognition (offline, zero upload). Exports TXT or searchable PDF with embedded text layer."
    ),
    PDF_TEXT_EXTRACTOR(
        "pdf_text_extractor", "PDF Text Extractor",
        "Extract text preserving page order, paragraphs, stats & export TXT/DOCX/MD",
        PdfDocGroup.EXTRACT_OCR, "text extract copy txt docx word count reading time",
        "Page-range selection, whitespace/line-break cleanup, word/char/reading-time stats, search & export TXT/DOCX/MD."
    ),
    PDF_TABLE_EXTRACTOR(
        "pdf_table_extractor", "PDF Table Extractor",
        "Detect tabular rows/columns from PDFs, edit cells & export CSV or XLSX",
        PdfDocGroup.EXTRACT_OCR, "table csv xlsx excel spreadsheet detect extract grid",
        "Detects column-aligned rows across pages with interactive preview, inline cell editing, and genuine CSV/OOXML .xlsx export."
    ),
    DOCUMENT_SCANNER(
        "document_scanner", "Document Scanner",
        "Capture physical pages with camera, enhance contrast, crop & export clean PDF",
        PdfDocGroup.EXTRACT_OCR, "camera scan document photo contrast crop clean pdf",
        "CameraX capture + Gallery import, B&W/Enhanced/Original filters, contrast slider, multi-page batch queue & clean PDF export."
    ),
    DOCX_EDITOR(
        "docx_editor", "DOCX Document Editor",
        "Create & edit real .docx files with headings, paragraphs, lists, tables & autosave",
        PdfDocGroup.DOCS_MANAGE, "docx word editor create headings lists tables autosave",
        "Real OOXML .docx open/edit/create with undo/redo, live word count, outline, templates & PDF/TXT/MD export."
    ),
    TXT_MANAGER(
        "txt_manager", "TXT Document Manager",
        "Edit, search/replace, detect encoding, sort/dedupe & manage plain-text documents",
        PdfDocGroup.DOCS_MANAGE, "txt plain text editor encoding search replace sort",
        "Encoding detection (UTF-8/UTF-16/ISO-8859-1), find & replace, whitespace cleanup, line sort/dedupe, stats & safe export."
    ),
    MARKDOWN_EDITOR(
        "markdown_editor", "Markdown Editor & Converter",
        "Write Markdown with live formatted preview & export to HTML, PDF, DOCX, or TXT",
        PdfDocGroup.DOCS_MANAGE, "markdown md editor preview html pdf docx code table",
        "Supports headings, bold/italic, code blocks, lists, blockquotes, links & tables with instant preview and multi-format export."
    ),
    DOC_FORMAT_CONVERTER(
        "doc_format_converter", "Document Format Converter",
        "Convert between DOCX, TXT, HTML, Markdown, RTF & PDF with honest limitation notes",
        PdfDocGroup.CONVERT, "convert format docx txt html markdown rtf pdf",
        "Multi-format offline converter clearly indicating formatting limitations before exporting."
    ),
    PDF_COMPARE(
        "pdf_compare", "PDF Compare",
        "Compare two PDFs page-by-page showing added, removed, modified & unchanged lines",
        PdfDocGroup.VIEW_EDIT, "compare diff two pdfs side by side changes",
        "Computes structured line-level diffs per page with change counts, filter toggles, side-by-side preview & diff report export."
    ),
    PDF_METADATA_EDITOR(
        "pdf_metadata_editor", "PDF Metadata Editor",
        "Inspect & edit PDF title, author, subject, keywords, creator & producer",
        PdfDocGroup.SECURITY_SIGN, "metadata title author subject keywords creator info",
        "Reads/writes real PDF DocumentInformation fields and safely exports an updated copy without corrupting page contents."
    ),
    PDF_WATERMARK_STUDIO(
        "pdf_watermark_studio", "PDF Watermark Studio",
        "Stamp text or image watermarks with opacity, rotation, tiling & page range",
        PdfDocGroup.SECURITY_SIGN, "watermark stamp text image opacity tile rotate",
        "Single centered or tiled diagonal text watermarks and image watermarks with configurable opacity, font size, angle & pages."
    ),
    DOC_TEMPLATE_MAKER(
        "doc_template_maker", "Document Template Maker",
        "Reusable templates for notes, reports, letters, invoices & specs with editable fields",
        PdfDocGroup.DOCS_MANAGE, "template invoice report letter notes spec generator",
        "Built-in + custom saved templates with field substitution and direct export to PDF, DOCX, Markdown, HTML, or TXT."
    ),
    DOC_FILE_MANAGER(
        "doc_file_manager", "Document File Manager",
        "Browse, search, sort, favorite, inspect & manage documents via Android SAF",
        PdfDocGroup.DOCS_MANAGE, "file manager browse saf sort favorite duplicate stats",
        "Privacy-first SAF folder/file browser with search, sort, SHA-256 integrity hash, duplicate check, recent files & storage report."
    )
}

data class PdfMetadataInfo(
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val creator: String = "",
    val producer: String = "",
    val pageCount: Int = 0,
    val isEncrypted: Boolean = false,
    val fileSizeBytes: Long = 0L
)

data class PdfTextStats(
    val words: Int,
    val characters: Int,
    val lines: Int,
    val pages: Int,
    val readingMinutes: Int
)

data class PdfPageOverlay(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int, // 0-based
    val kind: String, // "TEXT", "RECT", "HIGHLIGHT", "COMMENT"
    val xFraction: Float = 0.1f,
    val yFraction: Float = 0.15f,
    val widthFraction: Float = 0.35f,
    val heightFraction: Float = 0.08f,
    val text: String = "",
    val fontSize: Float = 14f,
    val colorHex: String = "#0F766E"
)

data class PdfOrganizerPageItem(
    val id: String = UUID.randomUUID().toString(),
    val originalPageIndex: Int, // -1 for inserted blank page
    val rotationDeg: Int = 0,
    val isBlank: Boolean = false
)

data class PdfExtractedTable(
    val pageIndex: Int,
    val rows: List<List<String>>
)

data class PdfDiffLine(
    val kind: String, // "SAME", "ADDED", "REMOVED"
    val text: String
)

data class PdfCompareResult(
    val totalPagesA: Int,
    val totalPagesB: Int,
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int,
    val pageDiffs: List<Pair<Int, List<PdfDiffLine>>>
)

data class DocTemplateItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String,
    val body: String,
    val isBuiltIn: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class DocBookmark(
    val id: String = UUID.randomUUID().toString(),
    val uriString: String,
    val docName: String,
    val pageIndex: Int,
    val label: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class DocFileRecord(
    val uriString: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256Short: String = "",
    val isFavorite: Boolean = false,
    val lastOpenedMs: Long = System.currentTimeMillis(),
    val lastPage: Int = 0
)

data class PdfDocStudioPrefs(
    val favoriteToolKeys: Set<String> = emptySet(),
    val recentToolKeys: List<String> = emptyList(),
    val recentFiles: List<DocFileRecord> = emptyList(),
    val bookmarks: List<DocBookmark> = emptyList(),
    val customTemplates: List<DocTemplateItem> = emptyList(),
    val operationHistory: List<String> = emptyList()
)
