package com.example.data

import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.*
import com.squareup.moshi.JsonReader
import okio.Buffer
import okio.HashingSource
import okio.buffer
import okio.source
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Streaming multi-format parser, strict validator, diff analyzer, and idempotent merge engine
 * for Settings -> Mapping File Options -> Merge Mapping (Part A).
 */
object MappingMergeEngine {

    private data class IncomingParseResult(
        val format: IncomingMappingFormat,
        val flags: List<UniversalFlag>,
        val rawEntryCount: Int,
        val byteSize: Long,
        val sha256: String,
        val lineIssues: List<MergeLineIssue>,
        val duplicateInIncomingCount: Int,
        val duplicateEntries: List<MergePreviewEntry>,
        val errorMessage: String? = null
    )

    fun analyzeMergeFromText(
        rawJson: String,
        incomingName: String,
        baseFlags: List<UniversalFlag>,
        baseSourceName: String,
        baseIsCustom: Boolean
    ): MergePreviewReport {
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        return analyzeMergeFromStream(
            inputStream = ByteArrayInputStream(bytes),
            incomingName = incomingName,
            knownByteSize = bytes.size.toLong(),
            baseFlags = baseFlags,
            baseSourceName = baseSourceName,
            baseIsCustom = baseIsCustom
        )
    }

    fun analyzeMergeFromStream(
        inputStream: InputStream,
        incomingName: String,
        knownByteSize: Long = -1L,
        baseFlags: List<UniversalFlag>,
        baseSourceName: String,
        baseIsCustom: Boolean
    ): MergePreviewReport {
        val startNs = System.nanoTime()
        val parsed = parseIncomingStream(inputStream, knownByteSize)
        if (parsed.flags.isEmpty() || parsed.errorMessage != null) {
            val durMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
            PerformanceDiagnosticsManager.recordTiming("merge_mapping", ProcessingStage.PARSING_JSON, durMs, 0, parsed.byteSize, success = false)
            return MergePreviewReport(
                incomingSourceName = incomingName,
                incomingFormat = parsed.format,
                incomingByteSize = parsed.byteSize,
                incomingSha256 = parsed.sha256,
                baseSourceName = baseSourceName,
                baseIsCustom = baseIsCustom,
                baseUniversalCount = baseFlags.size,
                baseSubFlagCount = baseFlags.sumOf { it.subFlags.size },
                isValid = false,
                validationError = parsed.errorMessage ?: "Incoming mapping file contains no valid MetaConfig mapping entries",
                rawIncomingEntriesCount = parsed.rawEntryCount,
                parsedIncomingUniversalCount = 0,
                parsedIncomingSubFlagCount = 0,
                lineIssues = parsed.lineIssues,
                invalidCount = parsed.lineIssues.size
            )
        }

        val report = computeDiffPreview(
            incomingName = incomingName,
            parsed = parsed,
            baseFlags = baseFlags,
            baseSourceName = baseSourceName,
            baseIsCustom = baseIsCustom
        )
        val durMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        PerformanceDiagnosticsManager.recordTiming(
            toolId = "merge_mapping",
            stage = ProcessingStage.COMPARING_FILES,
            durationMs = durMs,
            itemCount = report.entries.size,
            byteSize = parsed.byteSize,
            success = true
        )
        return report
    }

    private fun parseIncomingStream(inputStream: InputStream, knownByteSize: Long): IncomingParseResult {
        val issues = ArrayList<MergeLineIssue>()
        val dupEntries = ArrayList<MergePreviewEntry>()
        val dedupedFlags = ArrayList<UniversalFlag>(2048)
        val seenCodes = HashMap<String, Int>()
        var rawCount = 0
        var dupCount = 0
        var format = IncomingMappingFormat.UNKNOWN

        return try {
            val hashing = HashingSource.sha256(inputStream.source())
            val counting = CountingOkioSource(hashing)
            val buffered = counting.buffer()

            buffered.use { src ->
                val reader = JsonReader.of(src)
                reader.isLenient = false
                val rootTok = reader.peek()

                fun acceptUniversalFlag(candidate: UniversalFlag, rawIdx: Int, rawSnippet: String) {
                    val code = candidate.code.trim()
                    val name = candidate.name.trim()
                    if (code.isEmpty() || name.isEmpty()) {
                        issues.add(
                            MergeLineIssue(
                                entryIndex = rawIdx,
                                rawSnippet = rawSnippet.take(120),
                                reason = "Missing Universal Flag Stable ID or Name"
                            )
                        )
                        return
                    }
                    // Deduplicate sub-flags inside the incoming entry cleanly
                    val subMap = LinkedHashMap<String, SubFlag>(candidate.subFlags.size)
                    for (sf in candidate.subFlags) {
                        val sCode = sf.code.trim()
                        val sName = sf.name.trim()
                        if (sCode.isEmpty() || sName.isEmpty()) {
                            issues.add(
                                MergeLineIssue(
                                    entryIndex = rawIdx,
                                    rawSnippet = "${sf.code}:${sf.name}",
                                    reason = "Incomplete Sub-Flag inside '$name'",
                                    severity = "WARNING"
                                )
                            )
                            continue
                        }
                        if (subMap.containsKey(sCode)) {
                            dupCount++
                            dupEntries.add(
                                MergePreviewEntry(
                                    id = "dup_sub_${rawIdx}_${code}_$sCode",
                                    diffKind = MergeDiffKind.DUPLICATE,
                                    universalCode = code,
                                    universalName = name,
                                    category = candidate.category,
                                    subCode = sCode,
                                    subName = sName,
                                    baseSummary = "First occurrence retained",
                                    incomingSummary = "Duplicate sub-code $sCode ($sName)",
                                    conflictKind = MergeConflictKind.DUPLICATE_IN_INCOMING,
                                    isSelectable = false,
                                    isSelected = false
                                )
                            )
                        } else {
                            subMap[sCode] = sf.copy(code = sCode, name = sName, parentFlagCode = code, parentFlagName = name)
                        }
                    }

                    val normalizedFlag = candidate.copy(
                        code = code,
                        name = name,
                        subFlags = subMap.values.toList(),
                        category = candidate.category.ifBlank { MetaConfigParser.detectCategory(name) }
                    )

                    val existingIdx = seenCodes[code]
                    if (existingIdx != null) {
                        dupCount++
                        val prev = dedupedFlags[existingIdx]
                        dupEntries.add(
                            MergePreviewEntry(
                                id = "dup_u_${rawIdx}_$code",
                                diffKind = MergeDiffKind.DUPLICATE,
                                universalCode = code,
                                universalName = name,
                                category = normalizedFlag.category,
                                baseSummary = "${prev.name} (${prev.subFlags.size} subs)",
                                incomingSummary = "$name (${normalizedFlag.subFlags.size} subs)",
                                conflictKind = MergeConflictKind.DUPLICATE_IN_INCOMING,
                                isSelectable = false,
                                isSelected = false
                            )
                        )
                        // Merge unique sub-flags from duplicate into first instance in incoming
                        val mergedSubs = LinkedHashMap<String, SubFlag>()
                        prev.subFlags.forEach { mergedSubs[it.code] = it }
                        normalizedFlag.subFlags.forEach { mergedSubs.putIfAbsent(it.code, it) }
                        dedupedFlags[existingIdx] = prev.copy(subFlags = mergedSubs.values.toList())
                    } else {
                        seenCodes[code] = dedupedFlags.size
                        dedupedFlags.add(normalizedFlag)
                    }
                }

                when (rootTok) {
                    JsonReader.Token.BEGIN_ARRAY -> {
                        format = IncomingMappingFormat.METATOOLS_COLON_ARRAY
                        parseColonArrayReader(reader, issues, { rawCount = it }, ::acceptUniversalFlag)
                    }
                    JsonReader.Token.BEGIN_OBJECT -> {
                        parseObjectMappingReader(
                            reader = reader,
                            issues = issues,
                            onFormatDetected = { format = it },
                            onRawCount = { rawCount = it },
                            onAccept = ::acceptUniversalFlag
                        )
                    }
                    else -> {
                        return IncomingParseResult(
                            format = IncomingMappingFormat.UNKNOWN,
                            flags = emptyList(),
                            rawEntryCount = 0,
                            byteSize = 0L,
                            sha256 = "",
                            lineIssues = listOf(MergeLineIssue(0, rootTok.name, "Expected JSON array [...] or structured object {...}")),
                            duplicateInIncomingCount = 0,
                            duplicateEntries = emptyList(),
                            errorMessage = "Unsupported file format: expected JSON array [...] or object {...}"
                        )
                    }
                }
            }

            val bytesTotal = if (knownByteSize >= 0L) knownByteSize else counting.bytesReadCount
            val sha = hashing.hash.hex()
            val errorMsg = when {
                rawCount == 0 -> "Incoming mapping file is empty"
                dedupedFlags.isEmpty() -> "No valid MetaConfig mapping entries found (${issues.size} error(s))"
                else -> null
            }

            IncomingParseResult(
                format = format,
                flags = dedupedFlags,
                rawEntryCount = rawCount,
                byteSize = bytesTotal,
                sha256 = sha,
                lineIssues = issues,
                duplicateInIncomingCount = dupCount,
                duplicateEntries = dupEntries,
                errorMessage = errorMsg
            )
        } catch (e: Exception) {
            IncomingParseResult(
                format = if (format == IncomingMappingFormat.UNKNOWN) IncomingMappingFormat.UNKNOWN else format,
                flags = emptyList(),
                rawEntryCount = rawCount,
                byteSize = knownByteSize.coerceAtLeast(0L),
                sha256 = "",
                lineIssues = issues + MergeLineIssue(rawCount, "", e.localizedMessage ?: "JSON syntax error"),
                duplicateInIncomingCount = dupCount,
                duplicateEntries = dupEntries,
                errorMessage = "Invalid mapping JSON: ${e.localizedMessage ?: "Syntax error"}"
            )
        }
    }

    private fun parseColonArrayReader(
        reader: JsonReader,
        issues: ArrayList<MergeLineIssue>,
        onRawCount: (Int) -> Unit,
        onAccept: (UniversalFlag, Int, String) -> Unit
    ) {
        var rawCount = 0
        reader.beginArray()
        while (reader.hasNext()) {
            val idx = rawCount++
            if (reader.peek() != JsonReader.Token.STRING) {
                val tok = reader.peek()
                reader.skipValue()
                issues.add(MergeLineIssue(idx, "<$tok>", "Expected colon-delimited mapping string at entry #$idx"))
                continue
            }
            val raw = reader.nextString()
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                issues.add(MergeLineIssue(idx, raw, "Blank entry at #$idx"))
                continue
            }
            val parts = trimmed.split(':')
            if (parts.size < 2) {
                issues.add(MergeLineIssue(idx, trimmed, "Missing ':' separator between code and name"))
                continue
            }
            val uCode = parts[0].trim()
            val uName = parts[1].trim()
            if (uCode.isEmpty() || uName.isEmpty()) {
                issues.add(MergeLineIssue(idx, trimmed, "Missing Universal code or name"))
                continue
            }
            val cat = MetaConfigParser.detectCategory(uName)
            val subs = ArrayList<SubFlag>((parts.size - 2).coerceAtLeast(0) / 2)
            var i = 2
            while (i < parts.size) {
                val sc = parts[i].trim()
                if (i + 1 >= parts.size) {
                    if (sc.isNotEmpty()) {
                        issues.add(MergeLineIssue(idx, trimmed, "Trailing sub-flag code '$sc' missing name", severity = "WARNING"))
                    }
                    break
                }
                val sn = parts[i + 1].trim()
                if (sc.isEmpty() || sn.isEmpty()) {
                    issues.add(MergeLineIssue(idx, "$sc:$sn", "Blank sub-flag code or name inside '$uName'", severity = "WARNING"))
                } else {
                    subs.add(SubFlag(sc, sn, uCode, uName, cat))
                }
                i += 2
            }
            onAccept(UniversalFlag(uCode, uName, subs, cat, trimmed), idx, trimmed)
        }
        reader.endArray()
        onRawCount(rawCount)
    }

    private fun parseObjectMappingReader(
        reader: JsonReader,
        issues: ArrayList<MergeLineIssue>,
        onFormatDetected: (IncomingMappingFormat) -> Unit,
        onRawCount: (Int) -> Unit,
        onAccept: (UniversalFlag, Int, String) -> Unit
    ) {
        var rawCount = 0
        var detected = IncomingMappingFormat.KEYED_OBJECT_MAP
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            val tok = reader.peek()
            when {
                (key == "flags" || key == "mapping" || key == "mappings" || key == "entries" || key == "items" || key == "data") &&
                    tok == JsonReader.Token.BEGIN_ARRAY -> {
                    detected = IncomingMappingFormat.STRUCTURED_MAPPING_JSON
                    reader.beginArray()
                    while (reader.hasNext()) {
                        val idx = rawCount++
                        when (reader.peek()) {
                            JsonReader.Token.STRING -> {
                                val raw = reader.nextString().trim()
                                val parsed = MetaConfigParser.parseEntry(raw)
                                if (parsed != null) {
                                    onAccept(parsed, idx, raw)
                                } else {
                                    issues.add(MergeLineIssue(idx, raw, "Malformed string inside '$key' array"))
                                }
                            }
                            JsonReader.Token.BEGIN_OBJECT -> {
                                val objFlag = readStructuredFlagObject(reader, idx, issues)
                                if (objFlag != null) onAccept(objFlag, idx, "${objFlag.code}:${objFlag.name}")
                            }
                            else -> {
                                reader.skipValue()
                                issues.add(MergeLineIssue(idx, "<invalid>", "Unsupported item in '$key'"))
                            }
                        }
                    }
                    reader.endArray()
                }
                tok == JsonReader.Token.BEGIN_ARRAY -> {
                    // Keyed map: "12345:ig_name": ["1:sub_a", "2:sub_b"]
                    val idx = rawCount++
                    val uCode = key.substringBefore(':').trim()
                    val uName = key.substringAfter(':', "").trim()
                    val cat = if (uName.isNotEmpty()) MetaConfigParser.detectCategory(uName) else "Other"
                    val subs = ArrayList<SubFlag>()
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() == JsonReader.Token.STRING) {
                            val subRaw = reader.nextString().trim()
                            val subCode = subRaw.substringBefore(':').trim()
                            val subName = subRaw.substringAfter(':', "").trim()
                            if (subCode.isNotEmpty() && subName.isNotEmpty()) {
                                subs.add(SubFlag(subCode, subName, uCode, uName, cat))
                            } else if (subCode.isNotEmpty()) {
                                issues.add(MergeLineIssue(idx, subRaw, "Missing sub-flag name for '$subCode'", severity = "WARNING"))
                            }
                        } else {
                            reader.skipValue()
                        }
                    }
                    reader.endArray()
                    if (uCode.isNotEmpty() && uName.isNotEmpty()) {
                        onAccept(UniversalFlag(uCode, uName, subs, cat, ""), idx, key)
                    } else {
                        issues.add(MergeLineIssue(idx, key, "Keyed entry missing 'code:name' format"))
                    }
                }
                tok == JsonReader.Token.BEGIN_OBJECT &&
                    !key.equals("metadata", ignoreCase = true) &&
                    !key.equals("info", ignoreCase = true) &&
                    !key.equals("_qe_overrides_", ignoreCase = true) -> {
                    // Keyed object map: "600": {"name": "ig_foo", "sub_flags": {"1": "enabled"}}
                    val idx = rawCount++
                    val defaultCode = key.substringBefore(':').trim()
                    val defaultName = key.substringAfter(':', "").trim()
                    val objFlag = readStructuredFlagObject(
                        reader = reader,
                        idx = idx,
                        issues = issues,
                        fallbackCode = defaultCode,
                        fallbackName = defaultName
                    )
                    if (objFlag != null) onAccept(objFlag, idx, key)
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        onFormatDetected(detected)
        onRawCount(rawCount)
    }

    private fun readStructuredFlagObject(
        reader: JsonReader,
        idx: Int,
        issues: ArrayList<MergeLineIssue>,
        fallbackCode: String = "",
        fallbackName: String = ""
    ): UniversalFlag? {
        var code = fallbackCode
        var name = fallbackName
        var category = ""
        val subs = ArrayList<SubFlag>()
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "code", "id", "stable_id" -> if (reader.peek() == JsonReader.Token.STRING) code = reader.nextString().trim() else reader.skipValue()
                "name", "universe", "flag_name" -> if (reader.peek() == JsonReader.Token.STRING) name = reader.nextString().trim() else reader.skipValue()
                "category" -> if (reader.peek() == JsonReader.Token.STRING) category = reader.nextString().trim() else reader.skipValue()
                "subFlags", "sub_flags", "params" -> {
                    when (reader.peek()) {
                        JsonReader.Token.BEGIN_ARRAY -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                when (reader.peek()) {
                                    JsonReader.Token.BEGIN_OBJECT -> {
                                        var sc = ""
                                        var sn = ""
                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            when (reader.nextName()) {
                                                "code", "param_id" -> if (reader.peek() == JsonReader.Token.STRING) sc = reader.nextString().trim() else reader.skipValue()
                                                "name", "param_name" -> if (reader.peek() == JsonReader.Token.STRING) sn = reader.nextString().trim() else reader.skipValue()
                                                else -> reader.skipValue()
                                            }
                                        }
                                        reader.endObject()
                                        if (sc.isNotEmpty() && sn.isNotEmpty()) {
                                            subs.add(SubFlag(sc, sn, code, name, category.ifBlank { MetaConfigParser.detectCategory(name) }))
                                        }
                                    }
                                    JsonReader.Token.STRING -> {
                                        val raw = reader.nextString().trim()
                                        val sc = raw.substringBefore(':').trim()
                                        val sn = raw.substringAfter(':', "").trim()
                                        if (sc.isNotEmpty() && sn.isNotEmpty()) {
                                            subs.add(SubFlag(sc, sn, code, name, category.ifBlank { MetaConfigParser.detectCategory(name) }))
                                        }
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endArray()
                        }
                        JsonReader.Token.BEGIN_OBJECT -> {
                            reader.beginObject()
                            while (reader.hasNext()) {
                                val sc = reader.nextName().trim()
                                val sn = when (reader.peek()) {
                                    JsonReader.Token.STRING -> reader.nextString().trim()
                                    JsonReader.Token.BEGIN_OBJECT -> {
                                        var nestedName = ""
                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            when (reader.nextName()) {
                                                "name", "param_name" -> if (reader.peek() == JsonReader.Token.STRING) nestedName = reader.nextString().trim() else reader.skipValue()
                                                else -> reader.skipValue()
                                            }
                                        }
                                        reader.endObject()
                                        nestedName
                                    }
                                    else -> {
                                        reader.skipValue()
                                        ""
                                    }
                                }
                                if (sc.isNotEmpty() && sn.isNotEmpty()) {
                                    subs.add(SubFlag(sc, sn, code, name, category.ifBlank { MetaConfigParser.detectCategory(name) }))
                                }
                            }
                            reader.endObject()
                        }
                        else -> reader.skipValue()
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        if (code.isEmpty() || name.isEmpty()) {
            issues.add(MergeLineIssue(idx, "$code:$name", "Structured flag object missing code or name"))
            return null
        }
        val finalCat = category.ifBlank { MetaConfigParser.detectCategory(name) }
        val normalizedSubs = subs.map { it.copy(parentFlagCode = code, parentFlagName = name, category = finalCat) }
        return UniversalFlag(code, name, normalizedSubs, finalCat, "")
    }

    private fun computeDiffPreview(
        incomingName: String,
        parsed: IncomingParseResult,
        baseFlags: List<UniversalFlag>,
        baseSourceName: String,
        baseIsCustom: Boolean
    ): MergePreviewReport {
        val baseByCode = HashMap<String, UniversalFlag>(baseFlags.size * 4 / 3 + 16)
        val baseByNameLower = HashMap<String, UniversalFlag>(baseFlags.size * 4 / 3 + 16)
        for (bf in baseFlags) {
            baseByCode.putIfAbsent(bf.code, bf)
            baseByNameLower.putIfAbsent(bf.name.lowercase(Locale.ROOT), bf)
        }

        val entries = ArrayList<MergePreviewEntry>(parsed.flags.size + 64)
        entries.addAll(parsed.duplicateEntries)

        val matchedBaseCodes = HashSet<String>(parsed.flags.size)
        var newU = 0
        var newS = 0
        var updU = 0
        var updS = 0
        var unch = 0
        var conf = 0

        val catStats = LinkedHashMap<String, IntArray>() // [new, upd, conf, rem, unch]
        fun bumpCat(cat: String, slot: Int) {
            val arr = catStats.getOrPut(cat) { IntArray(5) }
            arr[slot]++
        }

        for (inc in parsed.flags) {
            val byCode = baseByCode[inc.code]
            val byName = baseByNameLower[inc.name.lowercase(Locale.ROOT)]

            when {
                // Case 1: Identical code match
                byCode != null -> {
                    matchedBaseCodes.add(byCode.code)
                    if (!byCode.name.equals(inc.name, ignoreCase = false)) {
                        conf++
                        bumpCat(inc.category, 2)
                        entries.add(
                            MergePreviewEntry(
                                id = "conf_code_${inc.code}",
                                diffKind = MergeDiffKind.CONFLICT,
                                universalCode = inc.code,
                                universalName = inc.name,
                                category = inc.category,
                                baseSummary = "Base: ${byCode.name} (${byCode.code})",
                                incomingSummary = "Incoming: ${inc.name} (${inc.code})",
                                conflictKind = MergeConflictKind.SAME_CODE_DIFF_NAME,
                                isSelectable = true,
                                isSelected = false,
                                incomingSubFlags = inc.subFlags,
                                matchedBaseCode = byCode.code
                            )
                        )
                    } else if (byCode.category != inc.category) {
                        updU++
                        bumpCat(inc.category, 1)
                        entries.add(
                            MergePreviewEntry(
                                id = "upd_u_${inc.code}",
                                diffKind = MergeDiffKind.UPDATED_UNIVERSAL,
                                universalCode = inc.code,
                                universalName = inc.name,
                                category = inc.category,
                                baseSummary = "Category: ${byCode.category}",
                                incomingSummary = "Category: ${inc.category}",
                                isSelectable = true,
                                isSelected = true,
                                matchedBaseCode = byCode.code
                            )
                        )
                    }

                    // Compare sub-flags inside matching universal flag
                    val baseSubsByCode = byCode.subFlags.associateBy { it.code }
                    val baseSubsByName = byCode.subFlags.associateBy { it.name.lowercase(Locale.ROOT) }
                    var anySubDiff = false
                    for (incSub in inc.subFlags) {
                        val bSub = baseSubsByCode[incSub.code]
                        when {
                            bSub == null -> {
                                val sameNameSub = baseSubsByName[incSub.name.lowercase(Locale.ROOT)]
                                if (sameNameSub != null) {
                                    anySubDiff = true
                                    conf++
                                    bumpCat(inc.category, 2)
                                    entries.add(
                                        MergePreviewEntry(
                                            id = "conf_sub_${inc.code}_${incSub.code}",
                                            diffKind = MergeDiffKind.CONFLICT,
                                            universalCode = inc.code,
                                            universalName = inc.name,
                                            category = inc.category,
                                            subCode = incSub.code,
                                            subName = incSub.name,
                                            baseSummary = "Base Sub: ${sameNameSub.name} (${sameNameSub.code})",
                                            incomingSummary = "Incoming Sub: ${incSub.name} (${incSub.code})",
                                            conflictKind = MergeConflictKind.SUBFLAG_COLLISION,
                                            isSelectable = true,
                                            isSelected = false,
                                            matchedBaseCode = byCode.code
                                        )
                                    )
                                } else {
                                    anySubDiff = true
                                    newS++
                                    bumpCat(inc.category, 0)
                                    entries.add(
                                        MergePreviewEntry(
                                            id = "new_sub_${inc.code}_${incSub.code}",
                                            diffKind = MergeDiffKind.NEW_SUBFLAG,
                                            universalCode = inc.code,
                                            universalName = inc.name,
                                            category = inc.category,
                                            subCode = incSub.code,
                                            subName = incSub.name,
                                            baseSummary = "Not in active mapping",
                                            incomingSummary = "Add sub-flag ${incSub.code}:${incSub.name}",
                                            isSelectable = true,
                                            isSelected = true,
                                            matchedBaseCode = byCode.code
                                        )
                                    )
                                }
                            }
                            bSub.name != incSub.name -> {
                                anySubDiff = true
                                updS++
                                bumpCat(inc.category, 1)
                                entries.add(
                                    MergePreviewEntry(
                                        id = "upd_sub_${inc.code}_${incSub.code}",
                                        diffKind = MergeDiffKind.UPDATED_SUBFLAG,
                                        universalCode = inc.code,
                                        universalName = inc.name,
                                        category = inc.category,
                                        subCode = incSub.code,
                                        subName = incSub.name,
                                        baseSummary = bSub.name,
                                        incomingSummary = incSub.name,
                                        isSelectable = true,
                                        isSelected = true,
                                        matchedBaseCode = byCode.code
                                    )
                                )
                            }
                        }
                    }

                    if (!anySubDiff && byCode.name == inc.name && byCode.category == inc.category) {
                        unch++
                        bumpCat(inc.category, 4)
                        if (entries.size < 4500) {
                            entries.add(
                                MergePreviewEntry(
                                    id = "unch_${inc.code}",
                                    diffKind = MergeDiffKind.UNCHANGED,
                                    universalCode = inc.code,
                                    universalName = inc.name,
                                    category = inc.category,
                                    baseSummary = "${byCode.subFlags.size} sub-flag(s)",
                                    incomingSummary = "Identical in both mappings",
                                    isSelectable = false,
                                    isSelected = false,
                                    matchedBaseCode = byCode.code
                                )
                            )
                        }
                    }
                }

                // Case 2: Name matches existing base universal, but Stable ID differs!
                byName != null -> {
                    matchedBaseCodes.add(byName.code)
                    conf++
                    bumpCat(inc.category, 2)
                    entries.add(
                        MergePreviewEntry(
                            id = "conf_name_${byName.code}_${inc.code}",
                            diffKind = MergeDiffKind.CONFLICT,
                            universalCode = inc.code,
                            universalName = inc.name,
                            category = inc.category,
                            baseSummary = "Base ID: ${byName.code} (${byName.subFlags.size} subs)",
                            incomingSummary = "Incoming ID: ${inc.code} (${inc.subFlags.size} subs)",
                            conflictKind = MergeConflictKind.SAME_NAME_DIFF_CODE,
                            isSelectable = true,
                            isSelected = false,
                            incomingSubFlags = inc.subFlags,
                            matchedBaseCode = byName.code
                        )
                    )
                }

                // Case 3: Brand-new Universal Flag
                else -> {
                    newU++
                    newS += inc.subFlags.size
                    bumpCat(inc.category, 0)
                    entries.add(
                        MergePreviewEntry(
                            id = "new_u_${inc.code}",
                            diffKind = MergeDiffKind.NEW_UNIVERSAL,
                            universalCode = inc.code,
                            universalName = inc.name,
                            category = inc.category,
                            baseSummary = "Not present in active mapping",
                            incomingSummary = "+${inc.subFlags.size} sub-flag(s)",
                            isSelectable = true,
                            isSelected = true,
                            incomingSubFlags = inc.subFlags
                        )
                    )
                }
            }
        }

        // Case 4: Entries present in base but absent from incoming (preserved unless explicit confirmed removal)
        var remCnt = 0
        for (bf in baseFlags) {
            if (!matchedBaseCodes.contains(bf.code)) {
                remCnt++
                bumpCat(bf.category, 3)
                entries.add(
                    MergePreviewEntry(
                        id = "rem_${bf.code}",
                        diffKind = MergeDiffKind.REMOVED_OUTDATED,
                        universalCode = bf.code,
                        universalName = bf.name,
                        category = bf.category,
                        baseSummary = "Active base (${bf.subFlags.size} sub-flag(s))",
                        incomingSummary = "Absent from incoming file (Preserved by default)",
                        isSelectable = true,
                        isSelected = false,
                        matchedBaseCode = bf.code
                    )
                )
            }
        }

        // Add invalid lines into preview
        parsed.lineIssues.forEachIndexed { idx, issue ->
            entries.add(
                MergePreviewEntry(
                    id = "inv_${idx}_${issue.entryIndex}",
                    diffKind = MergeDiffKind.INVALID,
                    universalCode = "Line ${issue.entryIndex}",
                    universalName = issue.rawSnippet.ifBlank { "<invalid entry>" },
                    category = "Validation",
                    baseSummary = "Rejected",
                    incomingSummary = issue.reason,
                    isSelectable = false,
                    isSelected = false
                )
            )
        }

        val breakdown = catStats.entries.map { (cat, counts) ->
            MergeCategoryBreakdown(
                category = cat,
                newCount = counts[0],
                updatedCount = counts[1],
                conflictCount = counts[2],
                removedCount = counts[3],
                unchangedCount = counts[4]
            )
        }.sortedByDescending { it.newCount + it.updatedCount + it.conflictCount }

        return MergePreviewReport(
            incomingSourceName = incomingName,
            incomingFormat = parsed.format,
            incomingByteSize = parsed.byteSize,
            incomingSha256 = parsed.sha256,
            baseSourceName = baseSourceName,
            baseIsCustom = baseIsCustom,
            baseUniversalCount = baseFlags.size,
            baseSubFlagCount = baseFlags.sumOf { it.subFlags.size },
            isValid = true,
            rawIncomingEntriesCount = parsed.rawEntryCount,
            parsedIncomingUniversalCount = parsed.flags.size,
            parsedIncomingSubFlagCount = parsed.flags.sumOf { it.subFlags.size },
            lineIssues = parsed.lineIssues,
            newUniversalCount = newU,
            newSubFlagCount = newS,
            updatedUniversalCount = updU,
            updatedSubFlagCount = updS,
            unchangedCount = unch,
            removedOutdatedCount = remCnt,
            duplicateCount = parsed.duplicateInIncomingCount,
            conflictCount = conf,
            invalidCount = parsed.lineIssues.size,
            skippedCount = 0,
            categoryBreakdown = breakdown,
            entries = entries,
            incomingParsedFlags = parsed.flags
        )
    }

    /**
     * Pure deterministic merge transformation combining [baseFlags] + [preview] under [mode] & [conflictResolution].
     * Guarantees zero duplicate universal codes or sub-flag codes, preserves untouched base items,
     * and supports idempotent repeated runs.
     */
    fun applyMergeTransform(
        baseFlags: List<UniversalFlag>,
        preview: MergePreviewReport,
        mode: MergeExecutionMode,
        conflictResolution: MergeConflictResolution
    ): Pair<List<UniversalFlag>, MergeTransformStats> {
        val workingMap = LinkedHashMap<String, UniversalFlag>(baseFlags.size + preview.newUniversalCount + 16)
        for (bf in baseFlags) {
            workingMap.putIfAbsent(bf.code, bf)
        }

        val incomingByCode = preview.incomingParsedFlags.associateBy { it.code }
        var addedU = 0
        var addedS = 0
        var updated = 0
        var removed = 0
        var skipped = 0

        for (entry in preview.entries) {
            when (entry.diffKind) {
                MergeDiffKind.NEW_UNIVERSAL -> {
                    if (!entry.isSelected || mode == MergeExecutionMode.NEW_SUBFLAGS_ONLY) {
                        skipped++
                        continue
                    }
                    if (!workingMap.containsKey(entry.universalCode)) {
                        val incFlag = incomingByCode[entry.universalCode] ?: UniversalFlag(
                            code = entry.universalCode,
                            name = entry.universalName,
                            subFlags = entry.incomingSubFlags,
                            category = entry.category,
                            originalEntry = ""
                        )
                        val rebuilt = incFlag.copy(
                            originalEntry = MappingMergeStorage.buildCanonicalEntryString(incFlag)
                        )
                        workingMap[rebuilt.code] = rebuilt
                        addedU++
                        addedS += rebuilt.subFlags.size
                    }
                }

                MergeDiffKind.NEW_SUBFLAG -> {
                    if (!entry.isSelected || mode == MergeExecutionMode.NEW_FLAGS_ONLY) {
                        skipped++
                        continue
                    }
                    val targetCode = entry.matchedBaseCode ?: entry.universalCode
                    val existing = workingMap[targetCode] ?: continue
                    val subCode = entry.subCode ?: continue
                    val subName = entry.subName ?: continue
                    if (existing.subFlags.none { it.code == subCode }) {
                        val updatedSubs = existing.subFlags + SubFlag(
                            code = subCode,
                            name = subName,
                            parentFlagCode = existing.code,
                            parentFlagName = existing.name,
                            category = existing.category
                        )
                        val nextFlag = existing.copy(subFlags = updatedSubs)
                        workingMap[targetCode] = nextFlag.copy(
                            originalEntry = MappingMergeStorage.buildCanonicalEntryString(nextFlag)
                        )
                        addedS++
                    }
                }

                MergeDiffKind.UPDATED_UNIVERSAL -> {
                    if (!entry.isSelected || (mode != MergeExecutionMode.UPDATE_METADATA && mode != MergeExecutionMode.STRICT_CONFIRMED_SYNC)) {
                        skipped++
                        continue
                    }
                    val targetCode = entry.matchedBaseCode ?: entry.universalCode
                    val existing = workingMap[targetCode] ?: continue
                    val incFlag = incomingByCode[entry.universalCode] ?: continue
                    if (existing.name != incFlag.name || existing.category != incFlag.category) {
                        val nextFlag = existing.copy(
                            name = incFlag.name,
                            category = incFlag.category,
                            subFlags = existing.subFlags.map { it.copy(parentFlagName = incFlag.name, category = incFlag.category) }
                        )
                        workingMap[targetCode] = nextFlag.copy(
                            originalEntry = MappingMergeStorage.buildCanonicalEntryString(nextFlag)
                        )
                        updated++
                    }
                }

                MergeDiffKind.UPDATED_SUBFLAG -> {
                    if (!entry.isSelected || (mode != MergeExecutionMode.UPDATE_METADATA && mode != MergeExecutionMode.STRICT_CONFIRMED_SYNC)) {
                        skipped++
                        continue
                    }
                    val targetCode = entry.matchedBaseCode ?: entry.universalCode
                    val existing = workingMap[targetCode] ?: continue
                    val subCode = entry.subCode ?: continue
                    val newSubName = entry.subName ?: continue
                    var changed = false
                    val nextSubs = existing.subFlags.map { sf ->
                        if (sf.code == subCode && sf.name != newSubName) {
                            changed = true
                            sf.copy(name = newSubName)
                        } else sf
                    }
                    if (changed) {
                        val nextFlag = existing.copy(subFlags = nextSubs)
                        workingMap[targetCode] = nextFlag.copy(
                            originalEntry = MappingMergeStorage.buildCanonicalEntryString(nextFlag)
                        )
                        updated++
                    }
                }

                MergeDiffKind.CONFLICT -> {
                    if (!entry.isSelected || conflictResolution != MergeConflictResolution.PREFER_INCOMING) {
                        skipped++
                        continue
                    }
                    val baseCode = entry.matchedBaseCode ?: entry.universalCode
                    val existing = workingMap[baseCode]
                    when (entry.conflictKind) {
                        MergeConflictKind.SAME_CODE_DIFF_NAME -> {
                            if (existing != null) {
                                val mergedSubs = LinkedHashMap<String, SubFlag>()
                                existing.subFlags.forEach { mergedSubs[it.code] = it.copy(parentFlagName = entry.universalName) }
                                entry.incomingSubFlags.forEach { mergedSubs.putIfAbsent(it.code, it) }
                                val nextFlag = existing.copy(
                                    name = entry.universalName,
                                    category = entry.category,
                                    subFlags = mergedSubs.values.toList()
                                )
                                workingMap[baseCode] = nextFlag.copy(
                                    originalEntry = MappingMergeStorage.buildCanonicalEntryString(nextFlag)
                                )
                                updated++
                            }
                        }
                        MergeConflictKind.SUBFLAG_COLLISION -> {
                            if (existing != null && entry.subCode != null && entry.subName != null) {
                                val nextSubs = existing.subFlags.filterNot { it.name.equals(entry.subName, true) } +
                                    SubFlag(entry.subCode, entry.subName, existing.code, existing.name, existing.category)
                                val nextFlag = existing.copy(subFlags = nextSubs.distinctBy { it.code })
                                workingMap[baseCode] = nextFlag.copy(
                                    originalEntry = MappingMergeStorage.buildCanonicalEntryString(nextFlag)
                                )
                                updated++
                            }
                        }
                        MergeConflictKind.SAME_NAME_DIFF_CODE -> {
                            if (existing != null) {
                                val mergedSubs = LinkedHashMap<String, SubFlag>()
                                existing.subFlags.forEach {
                                    mergedSubs[it.code] = it.copy(parentFlagCode = entry.universalCode, parentFlagName = entry.universalName)
                                }
                                entry.incomingSubFlags.forEach { mergedSubs.putIfAbsent(it.code, it) }
                                workingMap.remove(baseCode)
                                val nextFlag = UniversalFlag(
                                    code = entry.universalCode,
                                    name = entry.universalName,
                                    subFlags = mergedSubs.values.toList(),
                                    category = entry.category,
                                    originalEntry = ""
                                )
                                workingMap[nextFlag.code] = nextFlag.copy(
                                    originalEntry = MappingMergeStorage.buildCanonicalEntryString(nextFlag)
                                )
                                updated++
                            }
                        }
                        else -> skipped++
                    }
                }

                MergeDiffKind.REMOVED_OUTDATED -> {
                    if (mode == MergeExecutionMode.STRICT_CONFIRMED_SYNC && entry.isSelected) {
                        if (workingMap.remove(entry.universalCode) != null) removed++
                    }
                }

                else -> Unit
            }
        }

        val finalFlags = workingMap.values.toList()
        val preserved = (baseFlags.size - removed).coerceAtLeast(0)
        return finalFlags to MergeTransformStats(
            addedUniversals = addedU,
            addedSubFlags = addedS,
            updatedEntries = updated,
            removedEntries = removed,
            preservedEntries = preserved,
            skippedEntries = skipped
        )
    }

    fun exportMergeReportText(preview: MergePreviewReport): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return buildString {
            appendLine("MetaTools v3.55.81 — Mapping Merge Preview Report")
            appendLine("Generated: ${df.format(Date())}")
            appendLine("Active Base: ${preview.baseSourceName} (${preview.baseUniversalCount} flags / ${preview.baseSubFlagCount} subs)")
            appendLine("Incoming File: ${preview.incomingSourceName} (${preview.incomingFormat.label})")
            appendLine("Incoming SHA-256: ${preview.incomingSha256}")
            appendLine("=".repeat(56))
            appendLine("New Universal Flags: ${preview.newUniversalCount}")
            appendLine("New Sub-Flags: ${preview.newSubFlagCount}")
            appendLine("Updated Flags / Sub-Flags: ${preview.updatedUniversalCount} / ${preview.updatedSubFlagCount}")
            appendLine("Unchanged: ${preview.unchangedCount}")
            appendLine("Removed / Outdated (Preserved): ${preview.removedOutdatedCount}")
            appendLine("Duplicates: ${preview.duplicateCount} | Conflicts: ${preview.conflictCount} | Invalid: ${preview.invalidCount}")
            appendLine()
            preview.entries.take(250).forEach { e ->
                appendLine("[${e.diffKind.label}] ${e.universalCode} • ${e.universalName}${if (e.subName != null) " > ${e.subCode}:${e.subName}" else ""} | ${e.baseSummary} -> ${e.incomingSummary}")
            }
        }
    }
}

data class MergeTransformStats(
    val addedUniversals: Int,
    val addedSubFlags: Int,
    val updatedEntries: Int,
    val removedEntries: Int,
    val preservedEntries: Int,
    val skippedEntries: Int
)
