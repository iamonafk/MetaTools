package com.example.data.qr

import android.util.Base64
import com.example.data.tools.QrCodeEncoder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Reliable Multi-QR splitting, optional GZIP compression, integrity verification,
 * reconstruction engine, and safe QR payload analyzer.
 *
 * Frame format:
 *   MTQR1|<docId>|<index1Based>|<total>|<mode:R|Z>|<chunkSha8>|<fullSha8>|<chunkBase64>
 *
 * Guarantees byte-for-byte preservation of arbitrary-length UTF-8 content.
 */
object MultiQrEngine {

    const val PROTOCOL_PREFIX = "MTQR1"

    enum class CompressionChoice(val code: String, val label: String) {
        RAW("R", "Uncompressed"),
        GZIP("Z", "GZIP Compressed")
    }

    data class MultiQrSegment(
        val docId: String,
        val index: Int, // 1-based
        val total: Int,
        val mode: CompressionChoice,
        val chunkSha8: String,
        val fullSha8: String,
        val chunkBase64: String,
        val encodedFrame: String
    )

    data class MultiQrPlan(
        val docId: String,
        val originalText: String,
        val originalBytes: Int,
        val chosenMode: CompressionChoice,
        val compressedBytes: Int?,
        val payloadBytes: Int,
        val fullSha8: String,
        val fitsInSingleQr: Boolean,
        val recommendedEcc: QrCodeEncoder.EccLevel,
        val segments: List<MultiQrSegment>
    )

    data class MultiQrSession(
        val docId: String,
        val total: Int,
        val mode: CompressionChoice,
        val fullSha8: String,
        val receivedChunks: Map<Int, MultiQrSegment> = emptyMap(),
        val createdAtMs: Long = System.currentTimeMillis()
    ) {
        val isComplete: Boolean get() = receivedChunks.size == total && total > 0
        val missingIndices: List<Int> get() = (1..total).filter { it !in receivedChunks }
        val progressFraction: Float get() = if (total <= 0) 0f else receivedChunks.size.toFloat() / total.toFloat()
    }

    sealed class AddSegmentResult {
        data class Added(val session: MultiQrSession, val isComplete: Boolean) : AddSegmentResult()
        data class Duplicate(val index: Int, val session: MultiQrSession) : AddSegmentResult()
        data class Corrupted(val reason: String) : AddSegmentResult()
        data class Mismatch(val reason: String) : AddSegmentResult()
    }

    enum class PayloadKind(val label: String) {
        MULTI_QR("MetaTools Multi-QR"),
        URL("Website URL"),
        WIFI("Wi-Fi Network"),
        CONTACT("Contact Card (vCard)"),
        EMAIL("Email"),
        PHONE("Phone Number"),
        SMS("SMS Message"),
        LOCATION("Location / Geo"),
        PAYMENT("Payment Request"),
        JSON("JSON Data"),
        XML("XML Data"),
        TEXT("Plain Text")
    }

    data class ParsedQrPayload(
        val raw: String,
        val kind: PayloadKind,
        val title: String,
        val summary: String,
        val fields: List<Pair<String, String>> = emptyList(),
        val actionUri: String? = null,
        val isSuspicious: Boolean = false,
        val warningMessage: String? = null,
        val multiQrSegment: MultiQrSegment? = null
    )

    /**
     * Generates a single-QR or multi-QR plan with automatic GZIP comparison when enabled.
     * Never truncates or silently drops any character.
     */
    fun buildPlan(
        text: String,
        ecc: QrCodeEncoder.EccLevel,
        enableCompression: Boolean = true,
        forceMultiQr: Boolean = false,
        targetSegmentPayloadBytes: Int? = null,
        docId: String = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
    ): MultiQrPlan {
        require(text.isNotEmpty()) { "Content cannot be empty." }
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val fullSha8 = sha256Hex8(rawBytes)
        val singleCap = QrCodeEncoder.maxByteCapacity(ecc)

        val compressedBytes = if (enableCompression && rawBytes.size >= 48) {
            runCatching { gzipCompress(rawBytes) }.getOrNull()
        } else null

        val useGzip = enableCompression && compressedBytes != null && compressedBytes.size < rawBytes.size
        val chosenMode = if (useGzip) CompressionChoice.GZIP else CompressionChoice.RAW
        val payloadBytesArray = if (useGzip) compressedBytes!! else rawBytes

        val fitsSingleRaw = rawBytes.size <= singleCap && !forceMultiQr
        if (fitsSingleRaw) {
            return MultiQrPlan(
                docId = docId,
                originalText = text,
                originalBytes = rawBytes.size,
                chosenMode = CompressionChoice.RAW,
                compressedBytes = compressedBytes?.size,
                payloadBytes = rawBytes.size,
                fullSha8 = fullSha8,
                fitsInSingleQr = true,
                recommendedEcc = ecc,
                segments = emptyList()
            )
        }

        // Frame overhead ~46 bytes (`MTQR1|XXXXXXXX|999|999|Z|XXXXXXXX|XXXXXXXX|`)
        val overhead = 56
        val safeMaxFrameBytes = (singleCap - overhead).coerceAtLeast(120)
        // Base64 expands by 4/3; keep chunk readable on phone cameras (default cap 720–900 raw bytes unless custom)
        val cameraFriendlyRawCap = (safeMaxFrameBytes * 3) / 4
        val rawChunkSize = (targetSegmentPayloadBytes ?: minOf(cameraFriendlyRawCap, 640))
            .coerceIn(64, cameraFriendlyRawCap)

        val b64FullChunks = mutableListOf<String>()
        var offset = 0
        while (offset < payloadBytesArray.size) {
            val end = minOf(offset + rawChunkSize, payloadBytesArray.size)
            val slice = payloadBytesArray.copyOfRange(offset, end)
            val b64 = Base64.encodeToString(slice, Base64.NO_WRAP)
            b64FullChunks.add(b64)
            offset = end
        }
        val total = b64FullChunks.size
        val segments = b64FullChunks.mapIndexed { idx, chunkB64 ->
            val chunkHash = sha256Hex8(chunkB64.toByteArray(Charsets.UTF_8))
            val frame = "$PROTOCOL_PREFIX|$docId|${idx + 1}|$total|${chosenMode.code}|$chunkHash|$fullSha8|$chunkB64"
            MultiQrSegment(
                docId = docId,
                index = idx + 1,
                total = total,
                mode = chosenMode,
                chunkSha8 = chunkHash,
                fullSha8 = fullSha8,
                chunkBase64 = chunkB64,
                encodedFrame = frame
            )
        }

        return MultiQrPlan(
            docId = docId,
            originalText = text,
            originalBytes = rawBytes.size,
            chosenMode = chosenMode,
            compressedBytes = compressedBytes?.size,
            payloadBytes = payloadBytesArray.size,
            fullSha8 = fullSha8,
            fitsInSingleQr = false,
            recommendedEcc = ecc,
            segments = segments
        )
    }

    fun tryParseMultiQrFrame(raw: String): MultiQrSegment? {
        if (!raw.startsWith("$PROTOCOL_PREFIX|")) return null
        val parts = raw.split('|', limit = 8)
        if (parts.size != 8) return null
        val docId = parts[1].trim()
        val index = parts[2].toIntOrNull() ?: return null
        val total = parts[3].toIntOrNull() ?: return null
        val mode = when (parts[4]) {
            "R" -> CompressionChoice.RAW
            "Z" -> CompressionChoice.GZIP
            else -> return null
        }
        val chunkSha = parts[5]
        val fullSha = parts[6]
        val b64 = parts[7]
        if (docId.isEmpty() || index < 1 || total < 1 || index > total || b64.isEmpty()) return null
        return MultiQrSegment(
            docId = docId,
            index = index,
            total = total,
            mode = mode,
            chunkSha8 = chunkSha,
            fullSha8 = fullSha,
            chunkBase64 = b64,
            encodedFrame = raw
        )
    }

    fun validateSegmentIntegrity(segment: MultiQrSegment): Boolean {
        val computed = sha256Hex8(segment.chunkBase64.toByteArray(Charsets.UTF_8))
        return computed.equals(segment.chunkSha8, ignoreCase = true)
    }

    fun addSegmentToSession(existing: MultiQrSession?, segment: MultiQrSegment): AddSegmentResult {
        if (!validateSegmentIntegrity(segment)) {
            return AddSegmentResult.Corrupted("Segment #${segment.index} failed checksum verification (damaged QR data).")
        }
        val session = existing ?: MultiQrSession(
            docId = segment.docId,
            total = segment.total,
            mode = segment.mode,
            fullSha8 = segment.fullSha8
        )
        if (session.docId != segment.docId || session.total != segment.total || session.fullSha8 != segment.fullSha8) {
            return AddSegmentResult.Mismatch("This QR belongs to session ${segment.docId}, not active session ${session.docId}.")
        }
        if (segment.index in session.receivedChunks) {
            return AddSegmentResult.Duplicate(segment.index, session)
        }
        val updated = session.copy(receivedChunks = session.receivedChunks + (segment.index to segment))
        return AddSegmentResult.Added(updated, updated.isComplete)
    }

    fun reconstruct(session: MultiQrSession): Result<String> = runCatching {
        require(session.isComplete) {
            "Missing segment(s): ${session.missingIndices.joinToString(", ")}"
        }
        val combined = ByteArrayOutputStream()
        for (i in 1..session.total) {
            val seg = session.receivedChunks[i] ?: error("Segment #$i missing.")
            require(validateSegmentIntegrity(seg)) { "Segment #$i checksum invalid." }
            val decoded = Base64.decode(seg.chunkBase64, Base64.NO_WRAP)
            combined.write(decoded)
        }
        val rawOrCompressed = combined.toByteArray()
        val finalBytes = when (session.mode) {
            CompressionChoice.RAW -> rawOrCompressed
            CompressionChoice.GZIP -> gzipDecompress(rawOrCompressed)
        }
        val computedSha = sha256Hex8(finalBytes)
        require(computedSha.equals(session.fullSha8, ignoreCase = true)) {
            "Full payload integrity mismatch (expected ${session.fullSha8}, got $computedSha)."
        }
        finalBytes.toString(Charsets.UTF_8)
    }

    /**
     * Classifies scanned QR content and flags suspicious/unusual URLs without ever auto-opening them.
     */
    fun analyzePayload(raw: String): ParsedQrPayload {
        val trimmed = raw.trim()

        // 1. MetaTools Multi-QR frame
        tryParseMultiQrFrame(trimmed)?.let { seg ->
            val ok = validateSegmentIntegrity(seg)
            return ParsedQrPayload(
                raw = raw,
                kind = PayloadKind.MULTI_QR,
                title = "Multi-QR Segment ${seg.index} of ${seg.total}",
                summary = "Session ${seg.docId} • ${seg.mode.label}",
                fields = listOf(
                    "Session ID" to seg.docId,
                    "Segment" to "${seg.index} / ${seg.total}",
                    "Mode" to seg.mode.label,
                    "Checksum" to if (ok) "Valid (${seg.chunkSha8})" else "CORRUPTED (${seg.chunkSha8})",
                    "Full Hash" to seg.fullSha8
                ),
                isSuspicious = !ok,
                warningMessage = if (!ok) "Checksum mismatch — try rescanning this QR code clearly." else null,
                multiQrSegment = seg
            )
        }

        val lower = trimmed.lowercase()

        // 2. Wi-Fi configuration
        if (lower.startsWith("wifi:")) {
            val map = parseSemicolonKv(trimmed.substring(5))
            val ssid = map["S"].orEmpty()
            val auth = map["T"].orEmpty().ifBlank { "None" }
            val pass = map["P"].orEmpty()
            return ParsedQrPayload(
                raw = raw,
                kind = PayloadKind.WIFI,
                title = "Wi-Fi: ${ssid.ifBlank { "Unknown network" }}",
                summary = "Security: $auth",
                fields = buildList {
                    if (ssid.isNotEmpty()) add("Network (SSID)" to ssid)
                    add("Security" to auth)
                    if (pass.isNotEmpty()) add("Password" to pass)
                    if (map["H"]?.equals("true", true) == true) add("Hidden" to "Yes")
                }
            )
        }

        // 3. vCard / Contact
        if (lower.startsWith("begin:vcard")) {
            val fields = mutableListOf<Pair<String, String>>()
            trimmed.lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val key = line.substring(0, idx).substringBefore(';').uppercase()
                    val valTxt = line.substring(idx + 1).trim()
                    if (valTxt.isNotEmpty()) when (key) {
                        "FN" -> fields.add("Name" to valTxt)
                        "TEL" -> fields.add("Phone" to valTxt)
                        "EMAIL" -> fields.add("Email" to valTxt)
                        "ORG" -> fields.add("Organization" to valTxt)
                        "URL" -> fields.add("Website" to valTxt)
                    }
                }
            }
            val name = fields.firstOrNull { it.first == "Name" }?.second ?: "Contact Card"
            return ParsedQrPayload(raw = raw, kind = PayloadKind.CONTACT, title = name, summary = "${fields.size} contact fields", fields = fields)
        }

        // 4. Email
        if (lower.startsWith("mailto:") || lower.startsWith("matmsg:")) {
            return ParsedQrPayload(
                raw = raw,
                kind = PayloadKind.EMAIL,
                title = "Email Address",
                summary = trimmed.substringAfter(":").substringBefore("?"),
                fields = listOf("Payload" to trimmed.substringAfter(":")),
                actionUri = if (lower.startsWith("mailto:")) trimmed else null
            )
        }

        // 5. Phone / SMS / Geo
        if (lower.startsWith("tel:")) {
            val num = trimmed.substring(4)
            return ParsedQrPayload(raw = raw, kind = PayloadKind.PHONE, title = "Phone Number", summary = num, fields = listOf("Number" to num), actionUri = trimmed)
        }
        if (lower.startsWith("smsto:") || lower.startsWith("sms:")) {
            return ParsedQrPayload(raw = raw, kind = PayloadKind.SMS, title = "SMS Message", summary = trimmed.substringAfter(":"), actionUri = trimmed)
        }
        if (lower.startsWith("geo:")) {
            val coords = trimmed.substring(4).substringBefore("?")
            return ParsedQrPayload(raw = raw, kind = PayloadKind.LOCATION, title = "Location Coordinates", summary = coords, fields = listOf("Coordinates" to coords), actionUri = trimmed)
        }

        // 6. Payment payloads
        if (lower.startsWith("upi://") || lower.startsWith("bitcoin:") || lower.startsWith("ethereum:")) {
            return ParsedQrPayload(
                raw = raw,
                kind = PayloadKind.PAYMENT,
                title = "Payment Request",
                summary = trimmed.substringBefore(":").uppercase() + " payload",
                fields = listOf("Raw Payload" to trimmed),
                isSuspicious = true,
                warningMessage = "Verify recipient and amount carefully before completing any payment in another app."
            )
        }

        // 7. URL (with safety checks, never auto-opened)
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            val isHttpOnly = lower.startsWith("http://")
            val host = trimmed.substringAfter("://").substringBefore("/").substringBefore("?")
            val hasIpHost = Regex("""^\d{1,3}(\.\d{1,3}){3}(:\d+)?$""").matches(host)
            val hasAtTrick = host.contains("@")
            val shortener = listOf("bit.ly", "tinyurl.com", "t.co", "rb.gy", "is.gd").any { host.equals(it, true) }
            val warning = when {
                hasAtTrick -> "URL contains '@' which can disguise the true destination domain."
                hasIpHost -> "URL points directly to a raw IP address ($host)."
                shortener -> "Shortened link — final destination cannot be confirmed offline."
                isHttpOnly -> "Uses unencrypted HTTP instead of HTTPS."
                else -> null
            }
            return ParsedQrPayload(
                raw = raw,
                kind = PayloadKind.URL,
                title = host.ifBlank { "Website Link" },
                summary = if (isHttpOnly) "Unencrypted HTTP link" else "HTTPS link — tap Open only if trusted",
                fields = listOf("Host" to host, "Full URL" to trimmed),
                actionUri = trimmed,
                isSuspicious = warning != null,
                warningMessage = warning
            )
        }

        // 8. JSON / XML detection
        if ((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
            return ParsedQrPayload(raw = raw, kind = PayloadKind.JSON, title = "JSON Payload", summary = "${raw.length} characters", fields = listOf("Length" to "${raw.toByteArray().size} bytes"))
        }
        if (trimmed.startsWith("<") && trimmed.endsWith(">")) {
            return ParsedQrPayload(raw = raw, kind = PayloadKind.XML, title = "XML Payload", summary = "${raw.length} characters", fields = listOf("Length" to "${raw.toByteArray().size} bytes"))
        }

        // 9. Plain Text
        val preview = trimmed.replace('\n', ' ').take(80)
        return ParsedQrPayload(
            raw = raw,
            kind = PayloadKind.TEXT,
            title = "Text Content",
            summary = if (trimmed.length > 80) "$preview…" else preview,
            fields = listOf("Characters" to "${raw.length}", "UTF-8 Bytes" to "${raw.toByteArray(Charsets.UTF_8).size}")
        )
    }

    private fun parseSemicolonKv(body: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        body.split(';').forEach { part ->
            val idx = part.indexOf(':')
            if (idx > 0) {
                result[part.substring(0, idx).uppercase()] = part.substring(idx + 1)
            }
        }
        return result
    }

    fun gzipCompress(data: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(data) }
        return bos.toByteArray()
    }

    fun gzipDecompress(data: ByteArray): ByteArray {
        val bis = ByteArrayInputStream(data)
        return GZIPInputStream(bis).use { it.readBytes() }
    }

    fun sha256Hex8(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return digest.take(4).joinToString("") { "%02X".format(it) }
    }
}
