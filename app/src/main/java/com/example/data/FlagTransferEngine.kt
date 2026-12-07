package com.example.data

import com.example.model.ConflictResolutionAction
import com.example.model.PendingTransferRequest
import com.example.model.SubFlagConflictDetail
import com.example.model.TransferConflictItem
import com.example.model.TransferConflictReportEntry
import com.example.model.TransferExportKind
import com.example.model.TransferFileComparisonReport
import com.example.model.TransferFileFormat
import com.example.model.TransferFileMetadata
import com.example.model.TransferFilterType
import com.example.model.TransferFlagChangeEntry
import com.example.model.TransferHistoryEntry
import com.example.model.TransferSortOption
import com.example.model.TransferSubFlag
import com.example.model.TransferUniversalFlag
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class TransferSearchIndex(
    val flags: List<TransferUniversalFlag>
) {
    private data class IndexEntry(
        val flag: TransferUniversalFlag,
        val searchableTextLower: String,
        val numToken: String
    )

    private val entries: List<IndexEntry> = flags.map { f ->
        val sb = StringBuilder(128)
        sb.append(f.sequenceNumber).append(' ')
        sb.append(f.name.lowercase(Locale.ROOT)).append(' ')
        sb.append(f.code.lowercase(Locale.ROOT)).append(' ')
        sb.append(f.category.lowercase(Locale.ROOT))
        for (sub in f.subFlags) {
            sb.append(' ').append(sub.name.lowercase(Locale.ROOT))
            sb.append(' ').append(sub.code.lowercase(Locale.ROOT))
        }
        IndexEntry(
            flag = f,
            searchableTextLower = sb.toString(),
            numToken = f.sequenceNumber.toString()
        )
    }

    fun query(
        rawQuery: String,
        filterType: TransferFilterType,
        categoryFilter: String,
        sortOption: TransferSortOption,
        selectedIds: Set<String>,
        fileBCodes: Set<String>,
        fileBNames: Set<String>,
        duplicateSignatures: Set<String>
    ): List<TransferUniversalFlag> {
        val trimmed = rawQuery.trim().lowercase(Locale.ROOT)
        val keywords = if (trimmed.isEmpty()) emptyList() else trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }

        val result = ArrayList<TransferUniversalFlag>(entries.size.coerceAtMost(512))
        for (entry in entries) {
            val f = entry.flag
            if (categoryFilter != "All Categories" && !f.category.equals(categoryFilter, ignoreCase = true)) {
                continue
            }

            val matchesFilter = when (filterType) {
                TransferFilterType.ALL -> true
                TransferFilterType.SELECTED -> selectedIds.contains(f.id)
                TransferFilterType.UNSELECTED -> !selectedIds.contains(f.id)
                TransferFilterType.HAS_SUBFLAGS -> f.subFlags.isNotEmpty()
                TransferFilterType.NO_SUBFLAGS -> f.subFlags.isEmpty()
                TransferFilterType.NEW_IN_A -> {
                    val codeInB = f.code.isNotBlank() && fileBCodes.contains(f.code)
                    val nameInB = f.name.isNotBlank() && !f.isUnknown && fileBNames.contains(f.name.lowercase(Locale.ROOT))
                    !codeInB && !nameInB
                }
                TransferFilterType.ALREADY_IN_B -> {
                    val codeInB = f.code.isNotBlank() && fileBCodes.contains(f.code)
                    val nameInB = f.name.isNotBlank() && !f.isUnknown && fileBNames.contains(f.name.lowercase(Locale.ROOT))
                    codeInB || nameInB
                }
                TransferFilterType.MODIFIED -> f.isModified || f.subFlags.any { it.isModified }
                TransferFilterType.DUPLICATE -> {
                    val sig = signatureOf(f)
                    duplicateSignatures.contains(sig)
                }
                TransferFilterType.UNKNOWN -> f.isUnknown || f.subFlags.any { it.isUnknown }
                TransferFilterType.RECENTLY_EDITED -> f.lastEditedAt != null
                TransferFilterType.RECENTLY_TRANSFERRED -> f.lastTransferredAt != null || f.transferCount > 0
                TransferFilterType.PINNED -> f.isPinned || f.isBookmarked
            }
            if (!matchesFilter) continue

            if (keywords.isNotEmpty()) {
                var allMatched = true
                for (kw in keywords) {
                    val cleanKw = if (kw.startsWith("#")) kw.drop(1) else kw
                    if (cleanKw.isEmpty()) continue
                    if (!entry.searchableTextLower.contains(cleanKw) && entry.numToken != cleanKw) {
                        allMatched = false
                        break
                    }
                }
                if (!allMatched) continue
            }

            result.add(f)
        }

        when (sortOption) {
            TransferSortOption.FLAG_NUMBER -> result.sortWith(compareByDescending<TransferUniversalFlag> { it.isPinned }.thenBy { it.sequenceNumber })
            TransferSortOption.ALPHABETICAL -> result.sortWith(compareByDescending<TransferUniversalFlag> { it.isPinned }.thenBy { it.name.lowercase(Locale.ROOT) })
            TransferSortOption.UNIVERSAL_CODE -> result.sortWith(compareByDescending<TransferUniversalFlag> { it.isPinned }.thenBy { it.code.toLongOrNull() ?: Long.MAX_VALUE }.thenBy { it.code })
            TransferSortOption.SUBFLAG_CODE -> result.sortWith(compareByDescending<TransferUniversalFlag> { it.isPinned }.thenBy { it.subFlags.firstOrNull()?.code?.toLongOrNull() ?: Long.MAX_VALUE })
            TransferSortOption.SUBFLAG_COUNT -> result.sortWith(compareByDescending<TransferUniversalFlag> { it.isPinned }.thenByDescending { it.subFlags.size }.thenBy { it.sequenceNumber })
            TransferSortOption.LAST_EDITED -> result.sortWith(compareByDescending<TransferUniversalFlag> { it.isPinned }.thenByDescending { it.lastEditedAt ?: 0L }.thenBy { it.sequenceNumber })
        }

        return result
    }

    companion object {
        fun signatureOf(flag: TransferUniversalFlag): String {
            return if (flag.code.isNotBlank()) "C:${flag.code.trim()}" else "N:${flag.name.trim().lowercase(Locale.ROOT)}"
        }
    }
}

object FlagTransferEngine {

    fun computeDuplicateSignatures(flags: List<TransferUniversalFlag>): Set<String> {
        val seen = HashSet<String>(flags.size)
        val dups = HashSet<String>()
        for (f in flags) {
            val sig = TransferSearchIndex.signatureOf(f)
            if (!seen.add(sig)) dups.add(sig)
        }
        return dups
    }

    fun renumberSequences(flags: List<TransferUniversalFlag>): List<TransferUniversalFlag> {
        return flags.mapIndexed { idx, flag ->
            val numberedSubs = flag.subFlags.mapIndexed { sIdx, sub ->
                if (sub.number == sIdx + 1) sub else sub.copy(number = sIdx + 1)
            }
            flag.copy(sequenceNumber = idx + 1, subFlags = numberedSubs)
        }
    }

    // --- Selection Helpers ---

    fun selectByNumberRange(flags: List<TransferUniversalFlag>, startNum: Int, endNum: Int): Set<String> {
        val lo = minOf(startNum, endNum)
        val hi = maxOf(startNum, endNum)
        return flags.filter { it.sequenceNumber in lo..hi }.map { it.id }.toSet()
    }

    fun selectByCodeRange(flags: List<TransferUniversalFlag>, minCode: Long, maxCode: Long): Set<String> {
        val lo = minOf(minCode, maxCode)
        val hi = maxOf(minCode, maxCode)
        return flags.filter {
            val num = it.code.trim().toLongOrNull()
            num != null && num in lo..hi
        }.map { it.id }.toSet()
    }

    fun selectByUniversalNameQuery(flags: List<TransferUniversalFlag>, nameQuery: String): Set<String> {
        val q = nameQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptySet()
        return flags.filter { it.name.lowercase(Locale.ROOT).contains(q) }.map { it.id }.toSet()
    }

    fun selectBySubFlagCount(flags: List<TransferUniversalFlag>, minSubs: Int, maxSubs: Int? = null): Set<String> {
        return flags.filter {
            val count = it.subFlags.size
            count >= minSubs && (maxSubs == null || count <= maxSubs)
        }.map { it.id }.toSet()
    }

    // --- Editing & Validation ---

    fun validateFlagEdit(
        editedFlag: TransferUniversalFlag
    ): List<String> {
        val errors = ArrayList<String>()
        if (editedFlag.name.isBlank()) {
            errors.add("Universal flag name cannot be blank.")
        }
        if (editedFlag.code.isBlank() && editedFlag.name.startsWith("Unknown")) {
            errors.add("Provide at least a valid universal code or flag name.")
        }
        if (editedFlag.code.isNotBlank() && !editedFlag.code.all { it.isDigit() }) {
            errors.add("Universal flag code '${editedFlag.code}' should contain digits only.")
        }
        val seenSubCodes = HashSet<String>()
        val seenSubNames = HashSet<String>()
        editedFlag.subFlags.forEachIndexed { idx, sub ->
            if (sub.name.isBlank() && sub.code.isBlank()) {
                errors.add("Subflag #${idx + 1} cannot have both blank code and name.")
            }
            if (sub.code.isNotBlank() && !seenSubCodes.add(sub.code)) {
                errors.add("Duplicate subflag code '${sub.code}' inside parent.")
            }
            if (sub.name.isNotBlank() && !sub.name.startsWith("Unknown") && !seenSubNames.add(sub.name.lowercase(Locale.ROOT))) {
                errors.add("Duplicate subflag name '${sub.name}' inside parent.")
            }
        }
        return errors
    }

    fun computeEditChangeEntries(
        before: TransferUniversalFlag,
        after: TransferUniversalFlag
    ): List<TransferFlagChangeEntry> {
        val changes = ArrayList<TransferFlagChangeEntry>()
        val now = System.currentTimeMillis()
        if (before.name != after.name) {
            changes.add(TransferFlagChangeEntry(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Universal Name", oldValue = before.name, newValue = after.name, timestamp = now))
        }
        if (before.code != after.code) {
            changes.add(TransferFlagChangeEntry(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Universal Code", oldValue = before.code, newValue = after.code, timestamp = now))
        }
        if (before.category != after.category) {
            changes.add(TransferFlagChangeEntry(flagId = after.id, flagCode = after.code, flagName = after.name, fieldChanged = "Category", oldValue = before.category, newValue = after.category, timestamp = now))
        }
        if (before.subFlags != after.subFlags) {
            changes.add(
                TransferFlagChangeEntry(
                    flagId = after.id,
                    flagCode = after.code,
                    flagName = after.name,
                    fieldChanged = "Subflags (${before.subFlags.size} -> ${after.subFlags.size})",
                    oldValue = before.subFlags.joinToString(", ") { "${it.code}:${it.name}[${it.isEnabled}]" }.take(120),
                    newValue = after.subFlags.joinToString(", ") { "${it.code}:${it.name}[${it.isEnabled}]" }.take(120),
                    timestamp = now
                )
            )
        }
        return changes
    }

    fun setSingleSubFlagEnabled(
        flags: List<TransferUniversalFlag>,
        parentFlagId: String,
        subFlagId: String,
        enabled: Boolean
    ): Pair<List<TransferUniversalFlag>, TransferUniversalFlag?> {
        var updatedFlag: TransferUniversalFlag? = null
        val now = System.currentTimeMillis()
        val updated = flags.map { flag ->
            if (flag.id != parentFlagId) return@map flag
            var subChanged = false
            val newSubs = flag.subFlags.map { sub ->
                if (sub.id == subFlagId && sub.isBooleanValue) {
                    subChanged = true
                    FlagTransferParserEngine.applySubFlagEnabled(sub, enabled)
                } else {
                    sub
                }
            }
            if (subChanged) {
                flag.copy(subFlags = newSubs, isModified = true, lastEditedAt = now).also { updatedFlag = it }
            } else flag
        }
        return updated to updatedFlag
    }

    fun setAllSubFlagsEnabledInParent(
        flags: List<TransferUniversalFlag>,
        parentFlagId: String,
        enabled: Boolean
    ): Pair<List<TransferUniversalFlag>, Int> {
        var count = 0
        val now = System.currentTimeMillis()
        val updated = flags.map { flag ->
            if (flag.id != parentFlagId) return@map flag
            var changed = false
            val newSubs = flag.subFlags.map { sub ->
                if (sub.isBooleanValue) {
                    changed = true
                    count++
                    FlagTransferParserEngine.applySubFlagEnabled(sub, enabled)
                } else sub
            }
            if (changed) flag.copy(subFlags = newSubs, isModified = true, lastEditedAt = now) else flag
        }
        return updated to count
    }

    fun setSelectedSubFlagsEnabled(
        flags: List<TransferUniversalFlag>,
        selectedParentIds: Set<String>,
        selectedSubFlagIdsByParent: Map<String, Set<String>>,
        enabled: Boolean
    ): Pair<List<TransferUniversalFlag>, Int> {
        if (selectedParentIds.isEmpty() && selectedSubFlagIdsByParent.isEmpty()) return flags to 0
        var toggledCount = 0
        val now = System.currentTimeMillis()
        val updated = flags.map { flag ->
            val explicitSubs = selectedSubFlagIdsByParent[flag.id]
            val targetAllInParent = selectedParentIds.contains(flag.id) && explicitSubs == null
            if (explicitSubs.isNullOrEmpty() && !targetAllInParent) return@map flag
            var flagChanged = false
            val newSubs = flag.subFlags.map { sub ->
                if (sub.isBooleanValue && (targetAllInParent || explicitSubs?.contains(sub.id) == true)) {
                    flagChanged = true
                    toggledCount++
                    FlagTransferParserEngine.applySubFlagEnabled(sub, enabled)
                } else sub
            }
            if (flagChanged) flag.copy(subFlags = newSubs, isModified = true, lastEditedAt = now) else flag
        }
        return updated to toggledCount
    }

    fun restoreOriginalFlag(flag: TransferUniversalFlag): TransferUniversalFlag {
        val restoredCode = flag.originalCode.ifBlank { flag.code }
        val restoredName = flag.originalName.ifBlank { if (flag.isUnknown) "Unknown ($restoredCode)" else flag.name }
        val restoredSubs = flag.originalSubFlags.mapIndexed { idx, s ->
            val sCode = s.originalCode.ifBlank { s.code }
            val sName = s.originalName.ifBlank { if (s.isUnknown) "Unknown Subflag ($sCode)" else s.name }
            s.copy(
                number = idx + 1,
                code = sCode,
                name = sName,
                isModified = false,
                lastEditedAt = null
            )
        }
        return flag.copy(
            code = restoredCode,
            name = restoredName,
            subFlags = restoredSubs,
            category = if (restoredName.isNotBlank() && !flag.isUnknown) MetaConfigParser.detectCategory(restoredName) else flag.category,
            isModified = false,
            lastEditedAt = null
        )
    }

    fun applyBulkFindAndReplace(
        flags: List<TransferUniversalFlag>,
        targetIds: Set<String>,
        findText: String,
        replaceText: String,
        targetNames: Boolean,
        targetCodes: Boolean,
        includeSubFlags: Boolean,
        ignoreCase: Boolean = true
    ): Pair<List<TransferUniversalFlag>, Int> {
        if (findText.isEmpty() || targetIds.isEmpty()) return flags to 0
        var updatedCount = 0
        val now = System.currentTimeMillis()
        val updated = flags.map { flag ->
            if (!targetIds.contains(flag.id)) return@map flag
            var changed = false
            var newName = flag.name
            var newCode = flag.code

            if (targetNames && newName.contains(findText, ignoreCase = ignoreCase)) {
                newName = newName.replace(findText, replaceText, ignoreCase = ignoreCase)
                changed = true
            }
            if (targetCodes && newCode.contains(findText, ignoreCase = ignoreCase)) {
                newCode = newCode.replace(findText, replaceText, ignoreCase = ignoreCase)
                changed = true
            }

            val newSubs = if (includeSubFlags) {
                flag.subFlags.map { sub ->
                    var subChanged = false
                    var sName = sub.name
                    var sCode = sub.code
                    if (targetNames && sName.contains(findText, ignoreCase = ignoreCase)) {
                        sName = sName.replace(findText, replaceText, ignoreCase = ignoreCase)
                        subChanged = true
                    }
                    if (targetCodes && sCode.contains(findText, ignoreCase = ignoreCase)) {
                        sCode = sCode.replace(findText, replaceText, ignoreCase = ignoreCase)
                        subChanged = true
                    }
                    if (subChanged) {
                        changed = true
                        sub.copy(name = sName, code = sCode, isModified = true, lastEditedAt = now)
                    } else sub
                }
            } else flag.subFlags

            if (changed) {
                updatedCount++
                flag.copy(
                    name = newName,
                    code = newCode,
                    subFlags = newSubs,
                    category = if (!flag.isUnknown && newName.isNotBlank()) MetaConfigParser.detectCategory(newName) else flag.category,
                    isModified = true,
                    lastEditedAt = now
                )
            } else flag
        }
        return updated to updatedCount
    }

    // --- Duplicate & Conflict Detection + Resolution ---

    fun analyzePendingTransfer(
        title: String,
        candidates: List<TransferUniversalFlag>,
        destinationFlags: List<TransferUniversalFlag>,
        selectedSubFlagIdsByParentId: Map<String, Set<String>> = emptyMap(),
        toFileB: Boolean = true,
        isCopyAllAction: Boolean = false,
        defaultAction: ConflictResolutionAction = ConflictResolutionAction.MERGE_SUBFLAGS,
        destinationFormat: TransferFileFormat = TransferFileFormat.MAPPING_ARRAY
    ): PendingTransferRequest {
        val destByCode = destinationFlags.filter { it.code.isNotBlank() }.associateBy { it.code.trim() }
        val destByName = destinationFlags.filter { it.name.isNotBlank() && !it.isUnknown }
            .associateBy { it.name.trim().lowercase(Locale.ROOT) }

        val nonConflicting = ArrayList<TransferUniversalFlag>()
        val conflicts = ArrayList<TransferConflictItem>()
        val canKeepBothFormat = destinationFormat == TransferFileFormat.MAPPING_ARRAY

        for (candidate in candidates) {
            val subFilter = selectedSubFlagIdsByParentId[candidate.id]
            val scopedCandidate = if (subFilter != null && subFilter.isNotEmpty()) {
                val filteredSubs = candidate.subFlags.filter { subFilter.contains(it.id) }
                    .mapIndexed { idx, s -> s.copy(number = idx + 1) }
                candidate.copy(subFlags = filteredSubs)
            } else {
                candidate
            }

            val byCode = if (scopedCandidate.code.isNotBlank()) destByCode[scopedCandidate.code.trim()] else null
            val byName = if (!scopedCandidate.isUnknown && scopedCandidate.name.isNotBlank()) {
                destByName[scopedCandidate.name.trim().lowercase(Locale.ROOT)]
            } else null

            val existing = byCode ?: byName
            if (existing == null) {
                nonConflicting.add(scopedCandidate)
            } else {
                val matchReason = when {
                    byCode != null && byName != null && byCode.id == byName.id -> "Same universal code & name (${existing.code})"
                    byCode != null -> "Universal code '${existing.code}' already exists in destination (${existing.name})"
                    else -> "Universal name '${existing.name}' already exists in destination (code ${existing.code})"
                }
                val subConflicts = detectSubFlagConflicts(existing.subFlags, scopedCandidate.subFlags)
                conflicts.add(
                    TransferConflictItem(
                        incomingFlag = scopedCandidate,
                        existingFlagInB = existing,
                        matchReason = matchReason,
                        subFlagConflicts = subConflicts,
                        canKeepBoth = canKeepBothFormat,
                        selectedAction = if (defaultAction == ConflictResolutionAction.KEEP_BOTH && !canKeepBothFormat) {
                            ConflictResolutionAction.MERGE_SUBFLAGS
                        } else defaultAction,
                        selectedSubFlagIds = subFilter
                    )
                )
            }
        }

        return PendingTransferRequest(
            title = title,
            flagsToTransfer = candidates,
            selectedSubFlagIdsByParentId = selectedSubFlagIdsByParentId,
            nonConflictingFlags = nonConflicting,
            conflicts = conflicts,
            toFileB = toFileB,
            isCopyAllAction = isCopyAllAction
        )
    }

    fun detectSubFlagConflicts(
        existingSubs: List<TransferSubFlag>,
        incomingSubs: List<TransferSubFlag>
    ): List<SubFlagConflictDetail> {
        val conflicts = ArrayList<SubFlagConflictDetail>()
        val existingByName = existingSubs.filter { it.name.isNotBlank() && !it.isUnknown }
            .associateBy { it.name.trim().lowercase(Locale.ROOT) }
        val existingByCode = existingSubs.filter { it.code.isNotBlank() }
            .associateBy { it.code.trim() }

        for (inc in incomingSubs) {
            val nameMatch = if (!inc.isUnknown && inc.name.isNotBlank()) existingByName[inc.name.trim().lowercase(Locale.ROOT)] else null
            val codeMatch = if (inc.code.isNotBlank()) existingByCode[inc.code.trim()] else null

            when {
                nameMatch != null && inc.code.isNotBlank() && nameMatch.code != inc.code -> {
                    conflicts.add(
                        SubFlagConflictDetail(
                            subCode = inc.code,
                            subName = inc.name,
                            conflictReason = "Same subflag name with different code",
                            existingSubCode = nameMatch.code,
                            existingSubName = nameMatch.name,
                            incomingSubCode = inc.code,
                            incomingSubName = inc.name
                        )
                    )
                }
                codeMatch != null && !inc.isUnknown && codeMatch.name != inc.name -> {
                    conflicts.add(
                        SubFlagConflictDetail(
                            subCode = inc.code,
                            subName = inc.name,
                            conflictReason = "Duplicate subflag code with conflicting name",
                            existingSubCode = codeMatch.code,
                            existingSubName = codeMatch.name,
                            incomingSubCode = inc.code,
                            incomingSubName = inc.name
                        )
                    )
                }
                nameMatch != null -> {
                    conflicts.add(
                        SubFlagConflictDetail(
                            subCode = inc.code,
                            subName = inc.name,
                            conflictReason = "Subflag already exists in destination",
                            existingSubCode = nameMatch.code,
                            existingSubName = nameMatch.name,
                            incomingSubCode = inc.code,
                            incomingSubName = inc.name
                        )
                    )
                }
            }
        }
        return conflicts
    }

    data class ExecutedTransferResult(
        val updatedDestination: List<TransferUniversalFlag>,
        val copiedCount: Int,
        val skippedCount: Int,
        val transferredFlagIds: Set<String>,
        val summaryLines: List<String>
    )

    fun executeTransfer(
        currentDestination: List<TransferUniversalFlag>,
        nonConflicting: List<TransferUniversalFlag>,
        resolvedConflicts: List<TransferConflictItem>,
        renumberAtEnd: Boolean = true
    ): ExecutedTransferResult {
        val resultList = ArrayList<TransferUniversalFlag>(currentDestination.size + nonConflicting.size + resolvedConflicts.size)
        resultList.addAll(currentDestination)
        val indexById = HashMap<String, Int>((resultList.size * 1.4f).toInt().coerceAtLeast(16))
        for (i in resultList.indices) {
            indexById[resultList[i].id] = i
        }

        var copied = 0
        var skipped = 0
        val transferredSourceIds = HashSet<String>(nonConflicting.size + resolvedConflicts.size)
        val summaryLines = ArrayList<String>(minOf(200, nonConflicting.size + resolvedConflicts.size))
        val now = System.currentTimeMillis()

        // 1. Add all non-conflicting incoming entries
        for (incoming in nonConflicting) {
            val newIdx = resultList.size
            val cloned = cloneForDestination(incoming, newIdx + 1, now)
            resultList.add(cloned)
            indexById[cloned.id] = newIdx
            copied++
            transferredSourceIds.add(incoming.id)
            if (summaryLines.size < 200) {
                summaryLines.add("Copied ${incoming.code}:${incoming.name} (${incoming.subFlags.size} subflags)")
            }
        }

        // 2. Apply conflict resolutions in O(1)
        for (conflict in resolvedConflicts) {
            val incoming = conflict.incomingFlag
            val existingIdx = indexById[conflict.existingFlagInB.id] ?: -1
            when (conflict.selectedAction) {
                ConflictResolutionAction.SKIP -> {
                    skipped++
                    if (summaryLines.size < 200) {
                        summaryLines.add("Skipped duplicate ${incoming.code}:${incoming.name}")
                    }
                }
                ConflictResolutionAction.REPLACE -> {
                    val replacement = cloneForDestination(incoming, if (existingIdx >= 0) existingIdx + 1 else resultList.size + 1, now)
                    if (existingIdx >= 0) {
                        resultList[existingIdx] = replacement
                        indexById[replacement.id] = existingIdx
                    } else {
                        val newIdx = resultList.size
                        resultList.add(replacement)
                        indexById[replacement.id] = newIdx
                    }
                    copied++
                    transferredSourceIds.add(incoming.id)
                    if (summaryLines.size < 200) {
                        summaryLines.add("Replaced ${incoming.code}:${incoming.name}")
                    }
                }
                ConflictResolutionAction.MERGE_SUBFLAGS -> {
                    if (existingIdx >= 0) {
                        val existing = resultList[existingIdx]
                        val mergedSubs = mergeSubFlagLists(existing.subFlags, incoming.subFlags)
                        resultList[existingIdx] = existing.copy(
                            subFlags = mergedSubs,
                            isModified = true,
                            lastEditedAt = now,
                            lastTransferredAt = now,
                            transferCount = existing.transferCount + 1
                        )
                        copied++
                        transferredSourceIds.add(incoming.id)
                        if (summaryLines.size < 200) {
                            summaryLines.add("Merged ${incoming.subFlags.size} subflags into ${existing.code}:${existing.name}")
                        }
                    }
                }
                ConflictResolutionAction.KEEP_BOTH -> {
                    val newIdx = resultList.size
                    val cloned = cloneForDestination(incoming, newIdx + 1, now)
                    resultList.add(cloned)
                    indexById[cloned.id] = newIdx
                    copied++
                    transferredSourceIds.add(incoming.id)
                    if (summaryLines.size < 200) {
                        summaryLines.add("Kept both ${incoming.code}:${incoming.name}")
                    }
                }
            }
        }

        val finalDest = if (renumberAtEnd) renumberSequences(resultList) else resultList
        return ExecutedTransferResult(
            updatedDestination = finalDest,
            copiedCount = copied,
            skippedCount = skipped,
            transferredFlagIds = transferredSourceIds,
            summaryLines = summaryLines
        )
    }

    private fun cloneForDestination(
        source: TransferUniversalFlag,
        targetSeq: Int,
        now: Long
    ): TransferUniversalFlag {
        val clonedSubs = source.subFlags.mapIndexed { idx, s ->
            s.copy(id = UUID.randomUUID().toString(), number = idx + 1)
        }
        return source.copy(
            id = UUID.randomUUID().toString(),
            sequenceNumber = targetSeq,
            subFlags = clonedSubs,
            originalSubFlags = clonedSubs,
            lastTransferredAt = now,
            transferCount = source.transferCount + 1
        )
    }

    private fun mergeSubFlagLists(
        existing: List<TransferSubFlag>,
        incoming: List<TransferSubFlag>
    ): List<TransferSubFlag> {
        val merged = ArrayList<TransferSubFlag>(existing.size + incoming.size)
        merged.addAll(existing)
        val byName = HashMap<String, Int>(existing.size * 2 + 4)
        val byCode = HashMap<String, Int>(existing.size * 2 + 4)
        for (i in existing.indices) {
            val cur = existing[i]
            if (cur.name.isNotBlank()) byName.putIfAbsent(cur.name.lowercase(Locale.ROOT), i)
            if (cur.code.isNotBlank()) byCode.putIfAbsent(cur.code, i)
        }
        for (inc in incoming) {
            val nameIdx = if (!inc.isUnknown && inc.name.isNotBlank()) byName[inc.name.lowercase(Locale.ROOT)] else null
            val codeIdx = if (inc.code.isNotBlank()) byCode[inc.code] else null
            val matchIdx = nameIdx ?: codeIdx
            if (matchIdx != null && matchIdx >= 0) {
                merged[matchIdx] = inc.copy(
                    id = merged[matchIdx].id,
                    number = matchIdx + 1,
                    isModified = true
                )
            } else {
                val newIdx = merged.size
                val added = inc.copy(
                    id = UUID.randomUUID().toString(),
                    number = newIdx + 1
                )
                merged.add(added)
                if (added.name.isNotBlank()) byName.putIfAbsent(added.name.lowercase(Locale.ROOT), newIdx)
                if (added.code.isNotBlank()) byCode.putIfAbsent(added.code, newIdx)
            }
        }
        return merged.mapIndexed { idx, s -> if (s.number == idx + 1) s else s.copy(number = idx + 1) }
    }

    // --- File A vs File B Full Comparison & Conflict Analysis ---

    fun compareFiles(
        fileAFlags: List<TransferUniversalFlag>,
        fileBFlags: List<TransferUniversalFlag>
    ): TransferFileComparisonReport {
        val bByCode = fileBFlags.filter { it.code.isNotBlank() }.associateBy { it.code.trim() }
        val bByName = fileBFlags.filter { !it.isUnknown && it.name.isNotBlank() }
            .associateBy { it.name.trim().lowercase(Locale.ROOT) }
        val aByCode = fileAFlags.filter { it.code.isNotBlank() }.associateBy { it.code.trim() }
        val aByName = fileAFlags.filter { !it.isUnknown && it.name.isNotBlank() }
            .associateBy { it.name.trim().lowercase(Locale.ROOT) }

        val missingFromB = ArrayList<TransferUniversalFlag>()
        val identical = ArrayList<TransferUniversalFlag>()
        val modified = ArrayList<Pair<TransferUniversalFlag, TransferUniversalFlag>>()
        val codeConflicts = ArrayList<TransferConflictReportEntry>()
        val nameConflicts = ArrayList<TransferConflictReportEntry>()
        val subConflicts = ArrayList<TransferConflictReportEntry>()
        val renamedCandidates = ArrayList<Pair<TransferUniversalFlag, TransferUniversalFlag>>()

        for (a in fileAFlags) {
            val matchByCode = if (a.code.isNotBlank()) bByCode[a.code.trim()] else null
            val matchByName = if (!a.isUnknown && a.name.isNotBlank()) bByName[a.name.trim().lowercase(Locale.ROOT)] else null

            if (matchByCode != null && !a.isUnknown && !matchByCode.isUnknown && !matchByCode.name.equals(a.name, ignoreCase = true)) {
                nameConflicts.add(
                    TransferConflictReportEntry(
                        universalCode = a.code,
                        universalName = "${a.name} vs ${matchByCode.name}",
                        conflictType = "UNIVERSAL_NAME_CONFLICT",
                        fileASummary = "${a.code}:${a.name}",
                        fileBSummary = "${matchByCode.code}:${matchByCode.name}",
                        severity = "HIGH"
                    )
                )
                renamedCandidates.add(a to matchByCode)
            }
            if (matchByName != null && a.code.isNotBlank() && matchByName.code.isNotBlank() && a.code != matchByName.code) {
                codeConflicts.add(
                    TransferConflictReportEntry(
                        universalCode = "${a.code} vs ${matchByName.code}",
                        universalName = a.name,
                        conflictType = "UNIVERSAL_CODE_CONFLICT",
                        fileASummary = "${a.code}:${a.name}",
                        fileBSummary = "${matchByName.code}:${matchByName.name}",
                        severity = "HIGH"
                    )
                )
            }

            val peer = matchByCode ?: matchByName
            if (peer == null) {
                missingFromB.add(a)
            } else {
                val aSig = a.subFlags.joinToString("|") { "${it.code}:${it.name}:${it.isEnabled}" }
                val bSig = peer.subFlags.joinToString("|") { "${it.code}:${it.name}:${it.isEnabled}" }
                if (a.code == peer.code && a.name == peer.name && aSig == bSig) {
                    identical.add(a)
                } else {
                    modified.add(a to peer)
                }
                val sDiffs = detectSubFlagConflicts(peer.subFlags, a.subFlags)
                for (sd in sDiffs.filter { it.conflictReason != "Subflag already exists in destination" }) {
                    subConflicts.add(
                        TransferConflictReportEntry(
                            universalCode = a.code,
                            universalName = a.name,
                            conflictType = "SUBFLAG_CONFLICT",
                            fileASummary = "${sd.incomingSubCode}:${sd.incomingSubName}",
                            fileBSummary = "${sd.existingSubCode.orEmpty()}:${sd.existingSubName.orEmpty()}",
                            severity = "MEDIUM"
                        )
                    )
                }
            }
        }

        val missingFromA = fileBFlags.filter { b ->
            val inAByCode = b.code.isNotBlank() && aByCode.containsKey(b.code.trim())
            val inAByName = !b.isUnknown && b.name.isNotBlank() && aByName.containsKey(b.name.trim().lowercase(Locale.ROOT))
            !inAByCode && !inAByName
        }

        val dupSigsA = computeDuplicateSignatures(fileAFlags)
        val dupSigsB = computeDuplicateSignatures(fileBFlags)
        val dupUnivA = fileAFlags.filter { dupSigsA.contains(TransferSearchIndex.signatureOf(it)) }
        val dupUnivB = fileBFlags.filter { dupSigsB.contains(TransferSearchIndex.signatureOf(it)) }

        val dupSubA = findDuplicateSubFlagsSummary(fileAFlags)
        val dupSubB = findDuplicateSubFlagsSummary(fileBFlags)

        return TransferFileComparisonReport(
            missingFromB = missingFromB,
            missingFromA = missingFromA,
            identicalFlags = identical,
            modifiedFlags = modified,
            universalCodeConflicts = codeConflicts,
            universalNameConflicts = nameConflicts,
            subFlagConflicts = subConflicts,
            duplicateUniversalInA = dupUnivA,
            duplicateUniversalInB = dupUnivB,
            duplicateSubFlagsInA = dupSubA,
            duplicateSubFlagsInB = dupSubB,
            renamedCandidates = renamedCandidates
        )
    }

    private fun findDuplicateSubFlagsSummary(flags: List<TransferUniversalFlag>): List<String> {
        val out = ArrayList<String>()
        for (f in flags) {
            val seen = HashSet<String>()
            for (s in f.subFlags) {
                val key = "${s.code}:${s.name.lowercase(Locale.ROOT)}"
                if (!seen.add(key)) {
                    out.add("${f.name} -> ${s.code}:${s.name}")
                }
            }
        }
        return out
    }

    // --- Export & Report Generators (Features 101–120 & Section 13) ---

    fun buildExportPayload(
        kind: TransferExportKind,
        fileAFlags: List<TransferUniversalFlag>,
        fileAMeta: TransferFileMetadata?,
        fileBFlags: List<TransferUniversalFlag>,
        fileBMeta: TransferFileMetadata?,
        selectedFlagIds: Set<String>,
        selectedSubFlagIdsByParent: Map<String, Set<String>>,
        selectedCategory: String,
        history: List<TransferHistoryEntry>,
        compareReport: TransferFileComparisonReport?
    ): String {
        val metaA = fileAMeta ?: TransferFileMetadata(fileName = "file_a.json")
        val metaB = fileBMeta ?: TransferFileMetadata(fileName = "file_b.json")
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        return when (kind) {
            TransferExportKind.FILE_A -> {
                FlagTransferParserEngine.serializeToJsonString(fileAFlags, metaA, pretty = true)
            }
            TransferExportKind.FILE_B -> {
                FlagTransferParserEngine.serializeToJsonString(fileBFlags, metaB, pretty = true)
            }
            TransferExportKind.SELECTED_FLAGS,
            TransferExportKind.COLLECTION_EXPORT -> {
                val selected = fileAFlags.filter { selectedFlagIds.contains(it.id) }
                FlagTransferParserEngine.serializeToJsonString(selected, metaA, pretty = true)
            }
            TransferExportKind.SELECTED_SUBFLAGS -> {
                val scoped = fileAFlags.mapNotNull { parent ->
                    val chosen = selectedSubFlagIdsByParent[parent.id]
                    if (chosen.isNullOrEmpty()) null
                    else parent.copy(subFlags = parent.subFlags.filter { chosen.contains(it.id) })
                }
                FlagTransferParserEngine.serializeToJsonString(scoped, metaA, pretty = true)
            }
            TransferExportKind.MODIFIED_FLAGS -> {
                val mod = (fileAFlags + fileBFlags).filter { it.isModified || it.subFlags.any { s -> s.isModified } }
                FlagTransferParserEngine.serializeToJsonString(mod, metaA, pretty = true)
            }
            TransferExportKind.EDITED_DRAFTS -> {
                val edited = fileAFlags.filter { it.isModified || it.isDraft }
                FlagTransferParserEngine.serializeToJsonString(edited, metaA, pretty = true)
            }
            TransferExportKind.CATEGORY_WISE -> {
                val catFlags = if (selectedCategory == "All Categories") fileAFlags
                else fileAFlags.filter { it.category.equals(selectedCategory, ignoreCase = true) }
                FlagTransferParserEngine.serializeToJsonString(catFlags, metaA, pretty = true)
            }
            TransferExportKind.DUPLICATES -> {
                val sigs = computeDuplicateSignatures(fileAFlags)
                val dups = fileAFlags.filter { sigs.contains(TransferSearchIndex.signatureOf(it)) }
                FlagTransferParserEngine.serializeToJsonString(dups, metaA, pretty = true)
            }
            TransferExportKind.CONFLICT_REPORT -> {
                val rep = compareReport ?: compareFiles(fileAFlags, fileBFlags)
                JSONObject().apply {
                    put("generatedAt", fmt.format(Date()))
                    put("universalCodeConflicts", rep.universalCodeConflicts.size)
                    put("universalNameConflicts", rep.universalNameConflicts.size)
                    put("subFlagConflicts", rep.subFlagConflicts.size)
                    put("conflicts", JSONArray().apply {
                        (rep.universalCodeConflicts + rep.universalNameConflicts + rep.subFlagConflicts).forEach { c ->
                            put(JSONObject().apply {
                                put("type", c.conflictType)
                                put("severity", c.severity)
                                put("universalCode", c.universalCode)
                                put("universalName", c.universalName)
                                put("fileA", c.fileASummary)
                                put("fileB", c.fileBSummary)
                            })
                        }
                    })
                }.toString(2)
            }
            TransferExportKind.TRANSFER_REPORT -> {
                JSONObject().apply {
                    put("generatedAt", fmt.format(Date()))
                    put("fileA", metaA.fileName)
                    put("fileATotalFlags", fileAFlags.size)
                    put("fileATotalSubFlags", fileAFlags.sumOf { it.subFlags.size })
                    put("fileB", metaB.fileName)
                    put("fileBTotalFlags", fileBFlags.size)
                    put("fileBTotalSubFlags", fileBFlags.sumOf { it.subFlags.size })
                    put("transferSessionsCount", history.size)
                    put("history", JSONArray().apply {
                        history.forEach { h ->
                            put(JSONObject().apply {
                                put("direction", h.directionLabel)
                                put("copied", h.copiedCount)
                                put("skipped", h.skippedCount)
                                put("errors", h.errorCount)
                                put("flags", JSONArray(h.flagSummaries))
                                put("timestamp", fmt.format(Date(h.timestamp)))
                            })
                        }
                    })
                }.toString(2)
            }
            TransferExportKind.BEFORE_AFTER_REPORT -> {
                val modifiedItems = fileAFlags.filter { it.isModified || it.subFlags.any { s -> s.isModified } }
                JSONObject().apply {
                    put("generatedAt", fmt.format(Date()))
                    put("modifiedCount", modifiedItems.size)
                    put("entries", JSONArray().apply {
                        modifiedItems.forEach { f ->
                            put(JSONObject().apply {
                                put("flagNumber", f.sequenceNumber)
                                put("before", "${f.originalCode}:${f.originalName} (${f.originalSubFlags.size} subs)")
                                put("after", "${f.code}:${f.name} (${f.subFlags.size} subs)")
                            })
                        }
                    })
                }.toString(2)
            }
            TransferExportKind.STATS_REPORT -> {
                JSONObject().apply {
                    put("generatedAt", fmt.format(Date()))
                    put("fileA", JSONObject().apply {
                        put("name", metaA.fileName)
                        put("format", metaA.format.label)
                        put("sizeBytes", metaA.fileSizeBytes)
                        put("universalFlags", fileAFlags.size)
                        put("subFlags", fileAFlags.sumOf { it.subFlags.size })
                        put("unknownEntries", fileAFlags.count { it.isUnknown })
                        put("modifiedEntries", fileAFlags.count { it.isModified })
                    })
                    put("fileB", JSONObject().apply {
                        put("name", metaB.fileName)
                        put("format", metaB.format.label)
                        put("sizeBytes", metaB.fileSizeBytes)
                        put("universalFlags", fileBFlags.size)
                        put("subFlags", fileBFlags.sumOf { it.subFlags.size })
                        put("unknownEntries", fileBFlags.count { it.isUnknown })
                        put("modifiedEntries", fileBFlags.count { it.isModified })
                    })
                }.toString(2)
            }
            TransferExportKind.DIFF_REPORT -> {
                val rep = compareReport ?: compareFiles(fileAFlags, fileBFlags)
                JSONObject().apply {
                    put("generatedAt", fmt.format(Date()))
                    put("missingFromBCount", rep.missingFromB.size)
                    put("missingFromACount", rep.missingFromA.size)
                    put("identicalCount", rep.identicalFlags.size)
                    put("modifiedCount", rep.modifiedFlags.size)
                    put("renamedCandidatesCount", rep.renamedCandidates.size)
                    put("missingFromB", JSONArray(rep.missingFromB.take(500).map { "${it.code}:${it.name}" }))
                    put("missingFromA", JSONArray(rep.missingFromA.take(500).map { "${it.code}:${it.name}" }))
                }.toString(2)
            }
            TransferExportKind.HISTORY_REPORT -> {
                JSONArray().apply {
                    history.forEach { h ->
                        put(JSONObject().apply {
                            put("id", h.id)
                            put("direction", h.directionLabel)
                            put("flagCount", h.flagCount)
                            put("subFlagCount", h.subFlagCount)
                            put("copiedCount", h.copiedCount)
                            put("skippedCount", h.skippedCount)
                            put("errorCount", h.errorCount)
                            put("timestamp", fmt.format(Date(h.timestamp)))
                            put("flags", JSONArray(h.flagSummaries))
                        })
                    }
                }.toString(2)
            }
        }
    }
}
