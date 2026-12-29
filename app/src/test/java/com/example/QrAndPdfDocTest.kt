package com.example

import com.example.data.pdfdoc.OfficeAndTextEngine
import com.example.data.pdfdoc.PdfCoreEngine
import com.example.data.pdfdoc.PdfDocStore
import com.example.data.qr.MultiQrEngine
import com.example.data.tools.QrCodeEncoder
import com.example.model.PdfDocStudioPrefs
import com.example.model.PdfDocToolId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrAndPdfDocTest {

    @Test
    fun qrEncoderSupportsLongSingleQrAndRejectsOverflowWithGuidance() {
        val shortRes = QrCodeEncoder.encode("https://example.com/hello", QrCodeEncoder.EccLevel.M)
        assertTrue(shortRes.isSuccess)
        val shortMatrix = shortRes.getOrThrow()
        assertTrue(shortMatrix.version in 1..10)

        val payload1500 = "A".repeat(1500)
        val mediumRes = QrCodeEncoder.encode(payload1500, QrCodeEncoder.EccLevel.M)
        assertTrue("1,500-byte payload should succeed at ECC M", mediumRes.isSuccess)
        assertTrue(mediumRes.getOrThrow().version in 20..40)

        val payload2500 = "B".repeat(2500)
        val largeRes = QrCodeEncoder.encode(payload2500, QrCodeEncoder.EccLevel.L)
        assertTrue("2,500-byte payload should succeed at ECC L", largeRes.isSuccess)
        assertTrue("Expected V1..V40, got ${largeRes.getOrThrow().version}", largeRes.getOrThrow().version in 1..40)

        val overflowRes = QrCodeEncoder.encode("C".repeat(3100), QrCodeEncoder.EccLevel.L)
        assertTrue(overflowRes.isFailure)
        assertTrue(overflowRes.exceptionOrNull()?.message.orEmpty().contains("Multi-QR"))
    }

    @Test
    fun multiQrBuildsReconstructsAnyOrderAndHandlesErrors() {
        val shortPlan = MultiQrEngine.buildPlan("Short note", QrCodeEncoder.EccLevel.M)
        assertTrue(shortPlan.fitsInSingleQr)
        assertTrue(shortPlan.segments.isEmpty())

        // Long non-repetitive + unicode + JSON + emoji payload that definitely spans multiple segments
        val sb = StringBuilder()
        sb.append("""{"title":"MetaTools Report 🚀","notes":"Café naïve résumé 日本語","items":[""")
        repeat(120) { i ->
            val token = Integer.toHexString((i * 2654435761L).toInt())
            if (i > 0) sb.append(',')
            sb.append("""{"id":$i,"hash":"$token","ok":${i % 2 == 0}}""")
        }
        sb.append("]}")
        val original = sb.toString()

        val plan = MultiQrEngine.buildPlan(
            text = original,
            ecc = QrCodeEncoder.EccLevel.M,
            enableCompression = true,
            forceMultiQr = true,
            targetSegmentPayloadBytes = 420
        )
        assertFalse(plan.fitsInSingleQr)
        assertTrue("Expected multiple segments, got ${plan.segments.size}", plan.segments.size >= 2)
        assertEquals(MultiQrEngine.CompressionChoice.GZIP, plan.chosenMode)
        assertNotNull(plan.compressedBytes)
        assertTrue(plan.compressedBytes!! < plan.originalBytes)

        // Feed segments in reversed order (any-order assembly)
        var session: MultiQrEngine.MultiQrSession? = null
        val shuffled = plan.segments.reversed()
        shuffled.forEachIndexed { idx, seg ->
            val parsed = MultiQrEngine.tryParseMultiQrFrame(seg.encodedFrame)
            assertNotNull(parsed)
            val result = MultiQrEngine.addSegmentToSession(session, parsed!!)
            assertTrue(result is MultiQrEngine.AddSegmentResult.Added)
            val added = result as MultiQrEngine.AddSegmentResult.Added
            session = added.session
            assertEquals(idx == shuffled.lastIndex, added.isComplete)
        }

        // Duplicate segment ignored
        val dupResult = MultiQrEngine.addSegmentToSession(session, plan.segments.first())
        assertTrue(dupResult is MultiQrEngine.AddSegmentResult.Duplicate)

        // Corrupted checksum rejected
        val firstSeg = plan.segments.first()
        val corrupted = firstSeg.copy(chunkSha8 = "DEADBEEF")
        val corruptRes = MultiQrEngine.addSegmentToSession(null, corrupted)
        assertTrue(corruptRes is MultiQrEngine.AddSegmentResult.Corrupted)

        // Mismatched docId rejected
        val otherPlan = MultiQrEngine.buildPlan(
            text = "Another document body long enough to split",
            ecc = QrCodeEncoder.EccLevel.M,
            enableCompression = false,
            forceMultiQr = true,
            docId = "OTHER123"
        )
        val mismatchRes = MultiQrEngine.addSegmentToSession(session, otherPlan.segments.first())
        assertTrue(mismatchRes is MultiQrEngine.AddSegmentResult.Mismatch)

        // Exact UTF-8 reconstruction
        val reconstructed = MultiQrEngine.reconstruct(session!!)
        assertTrue(reconstructed.isSuccess)
        assertEquals(original, reconstructed.getOrThrow())
    }

    @Test
    fun payloadAnalyzerClassifiesFormatsAndFlagsSuspiciousUrls() {
        val https = MultiQrEngine.analyzePayload("https://developer.android.com/jetpack")
        assertEquals(MultiQrEngine.PayloadKind.URL, https.kind)
        assertFalse(https.isSuspicious)

        val httpSusp = MultiQrEngine.analyzePayload("http://bit.ly/3xTest")
        assertEquals(MultiQrEngine.PayloadKind.URL, httpSusp.kind)
        assertTrue(httpSusp.isSuspicious)
        assertNotNull(httpSusp.warningMessage)

        val wifi = MultiQrEngine.analyzePayload("WIFI:T:WPA;S:MetaLab;P:secret123;;")
        assertEquals(MultiQrEngine.PayloadKind.WIFI, wifi.kind)

        val vcard = MultiQrEngine.analyzePayload("BEGIN:VCARD\nVERSION:3.0\nFN:Alex Rivera\nTEL:+15551234567\nEND:VCARD")
        assertEquals(MultiQrEngine.PayloadKind.CONTACT, vcard.kind)

        val geo = MultiQrEngine.analyzePayload("geo:37.422,-122.084")
        assertEquals(MultiQrEngine.PayloadKind.LOCATION, geo.kind)

        val phone = MultiQrEngine.analyzePayload("tel:+15550001111")
        assertEquals(MultiQrEngine.PayloadKind.PHONE, phone.kind)

        val email = MultiQrEngine.analyzePayload("mailto:ops@example.com?subject=Hi")
        assertEquals(MultiQrEngine.PayloadKind.EMAIL, email.kind)

        val sms = MultiQrEngine.analyzePayload("smsto:+15550001111:Hello")
        assertEquals(MultiQrEngine.PayloadKind.SMS, sms.kind)

        val upi = MultiQrEngine.analyzePayload("upi://pay?pa=test@upi&pn=Shop&am=10.00")
        assertEquals(MultiQrEngine.PayloadKind.PAYMENT, upi.kind)

        val json = MultiQrEngine.analyzePayload("""{"hello":"world"}""")
        assertEquals(MultiQrEngine.PayloadKind.JSON, json.kind)

        val xml = MultiQrEngine.analyzePayload("<config><flag>true</flag></config>")
        assertEquals(MultiQrEngine.PayloadKind.XML, xml.kind)

        val plain = MultiQrEngine.analyzePayload("Just a plain text note")
        assertEquals(MultiQrEngine.PayloadKind.TEXT, plain.kind)
    }

    @Test
    fun officeAndTextEngineRoundTripsDocxXlsxMarkdownRtfCsvAndEncodings() {
        val docxOut = ByteArrayOutputStream()
        OfficeAndTextEngine.writeDocx("Quarterly Report", "First paragraph.\nSecond paragraph with & <xml>.", docxOut)
        val docxText = OfficeAndTextEngine.readDocxText(ByteArrayInputStream(docxOut.toByteArray()))
        assertTrue(docxText.contains("Quarterly Report"))
        assertTrue(docxText.contains("First paragraph."))
        assertTrue(docxText.contains("Second paragraph with & <xml>."))

        val xlsxOut = ByteArrayOutputStream()
        OfficeAndTextEngine.writeXlsx(listOf(listOf("Item", "Qty"), listOf("PDF Tools", "25")), xlsxOut)
        val entryNames = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(xlsxOut.toByteArray())).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entryNames.add(e.name)
                e = zis.nextEntry
            }
        }
        assertTrue("xl/worksheets/sheet1.xml" in entryNames)
        assertTrue("[Content_Types].xml" in entryNames)

        val csv = OfficeAndTextEngine.rowsToCsv(listOf(listOf("Name", "Note"), listOf("A", "hello, \"world\"")))
        assertTrue(csv.contains("\"hello, \"\"world\"\"\""))

        val html = OfficeAndTextEngine.markdownToHtml("# Title\n\n- Item **bold**", "Doc")
        assertTrue(html.contains("<h1>Title</h1>"))
        assertTrue(html.contains("<strong>bold</strong>"))

        val rtf = OfficeAndTextEngine.textToRtf("Line 1\nLine 2")
        val stripped = OfficeAndTextEngine.stripRtfToText(rtf)
        assertTrue(stripped.contains("Line 1"))
        assertTrue(stripped.contains("Line 2"))

        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "Hello".toByteArray(Charsets.UTF_8)
        val (enc8, dec8) = OfficeAndTextEngine.detectEncodingAndDecode(utf8Bom)
        assertEquals("UTF-8 BOM", enc8)
        assertEquals("Hello", dec8)

        val utf16Be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "Hi".toByteArray(Charsets.UTF_16BE)
        val (enc16, dec16) = OfficeAndTextEngine.detectEncodingAndDecode(utf16Be)
        assertEquals("UTF-16 BE", enc16)
        assertEquals("Hi", dec16)

        assertTrue(OfficeAndTextEngine.builtInTemplates().size >= 6)
    }

    @Test
    fun pdfCoreHelpersAndDocCatalogAndStoreWorkCleanly() {
        assertEquals(25, PdfDocToolId.entries.size)
        assertEquals(25, PdfDocToolId.entries.map { it.key }.toSet().size)

        assertEquals(listOf(0, 2, 3, 4, 9), PdfCoreEngine.parsePageRange("1, 3-5, 10", 12))
        assertEquals(listOf(0, 1, 2, 3), PdfCoreEngine.parsePageRange("", 4))

        val stats = PdfCoreEngine.computeTextStats("One two three four\n\nFive six", pageCount = 2)
        assertEquals(6, stats.words)
        assertEquals(3, stats.lines)
        assertEquals(2, stats.pages)
        assertTrue(stats.readingMinutes >= 1)

        val sanitized = PdfCoreEngine.sanitizePdfWinAnsi("Smart \u201Cquotes\u201D \u2014 dash \u2026")
        assertFalse(sanitized.contains('\u201C'))
        assertFalse(sanitized.contains('\u2014'))

        val ctx = RuntimeEnvironment.getApplication()
        val store = PdfDocStore(ctx)
        val initial = PdfDocStudioPrefs(favoriteToolKeys = setOf("pdf_reader_pro"))
        store.savePrefs(initial)
        val loaded = store.loadPrefs()
        assertTrue("pdf_reader_pro" in loaded.favoriteToolKeys)

        store.saveDraft("note_1", "My Draft", "Draft content body")
        val draft = store.loadDraft("note_1")
        assertNotNull(draft)
        assertEquals("My Draft", draft!!.first)
        assertEquals("Draft content body", draft.second)

        val toggled = store.toggleFavoriteTool("pdf_merger")
        assertTrue("pdf_merger" in toggled.favoriteToolKeys)
    }
}
