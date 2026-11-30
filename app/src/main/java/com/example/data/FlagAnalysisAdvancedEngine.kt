package com.example.data

import android.content.Context
import com.example.model.AnalyzedUniversalFlag
import com.example.model.BackupComparisonReport
import com.example.model.BackupDiffEntry
import com.example.model.BackupFileType
import com.example.model.BackupIntegrityReport
import com.example.model.CategoryDistributionStat
import com.example.model.CollectionComparisonResult
import com.example.model.CollectionFlagEntry
import com.example.model.FlagChangeHistoryEntry
import com.example.model.ModifiedStateFilter
import com.example.model.OriginalStateFilter
import com.example.model.ParsedBackupState
import com.example.model.SavedFlagCollection
import com.example.model.UniversalRollupState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FlagAnalysisAdvancedEngine {

    private const val PREFS_NAME = "metatools_flag_analysis_advanced"
    private const val KEY_COLLECTIONS = "saved_flag_collections_v1"
    private const val SESSION_FILE_NAME = "last_flag_analysis_session.json"

    /**
     * #4 Automatic detailed backup type identification.
     */
    fun identifyBackupType(state: ParsedBackupState): String {
        val root = state.rawRootJson
        val hasQe = state.rawBackupJson.has("_qe_overrides_") || state.rawBackupJson.has("qe_overrides")
        val qeSuffix = if (hasQe) " + QE Overrides" else ""
        return when (state.fileType) {
            BackupFileType.IBACKUP -> {
                val ver = state.manifestVersion ?: 2
                val author = state.info?.author?.takeIf { it.isNotBlank() }?.let { " by $it" } ?: ""
                "Instagram iBackup (Manifest v$ver$author$qeSuffix)"
            }
            BackupFileType.JSON -> {
                val keys = state.rawBackupJson.keys()
                var namedCount = 0
                var codeCount = 0
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k == "_qe_overrides_" || k == "qe_overrides") continue
                    if (k.contains(':') && k.substringAfter(':').trim().isNotEmpty()) namedCount++ else codeCount++
                }
                if (namedCount > codeCount) "Name-Based MetaConfig JSON$qeSuffix"
                else "Code-Based MetaConfig JSON$qeSuffix"
            }
        }
    }

    /**
     * #5 Universal flag state rollup.
     */
    fun getUniversalRollupState(flag: AnalyzedUniversalFlag): UniversalRollupState {
        if (flag.subFlags.isEmpty()) return UniversalRollupState.EMPTY
        return when {
            flag.enabledSubFlags == flag.totalSubFlags -> UniversalRollupState.ALL_ENABLED
            flag.disabledSubFlags == flag.totalSubFlags -> UniversalRollupState.ALL_DISABLED
            else -> UniversalRollupState.MIXED
        }
    }

    /**
     * #7, #8, #33 Category-wise enabled/disabled % and modification delta summary.
     */
    fun getCategoryDistributionStats(flags: List<AnalyzedUniversalFlag>): List<CategoryDistributionStat> {
        return flags.groupBy { it.category }
            .map { (cat, list) ->
                val subTotal = list.sumOf { it.totalSubFlags }
                val enabled = list.sumOf { it.enabledSubFlags }
                val disabled = list.sumOf { it.disabledSubFlags }
                val enPct = if (subTotal == 0) 0f else (enabled.toFloat() / subTotal) * 100f
                val disPct = if (subTotal == 0) 0f else (disabled.toFloat() / subTotal) * 100f
                val turnedOn = list.sumOf { f -> f.subFlags.count { it.isModified && it.isEnabled } }
                val turnedOff = list.sumOf { f -> f.subFlags.count { it.isModified && !it.isEnabled } }
                CategoryDistributionStat(
                    category = cat,
                    universalCount = list.size,
                    subFlagCount = subTotal,
                    enabledCount = enabled,
                    disabledCount = disabled,
                    enabledPercent = enPct,
                    disabledPercent = disPct,
                    turnedOnCount = turnedOn,
                    turnedOffCount = turnedOff
                )
            }
            .sortedByDescending { it.subFlagCount }
    }

    /**
     * #2, #3 Backup comparison (supports both before-editing original states and after-editing current states).
     */
    fun compareBackups(
        stateA: ParsedBackupState,
        stateB: ParsedBackupState,
        useCurrentStateA: Boolean = true,
        useCurrentStateB: Boolean = true,
        labelA: String = stateA.fileName,
        labelB: String = stateB.fileName
    ): BackupComparisonReport {
        val mapA = LinkedHashMap<String, Triple<AnalyzedUniversalFlag, String, Boolean>>()
        val namesMapA = HashMap<String, com.example.model.AnalyzedSubFlag>()
        for (u in stateA.flags) {
            for (s in u.subFlags) {
                val key = "${u.code}::${s.subCode}"
                val valA = if (useCurrentStateA) s.isEnabled else s.originalEnabled
                mapA[key] = Triple(u, s.name, valA)
                namesMapA[key] = s
            }
        }

        val mapB = LinkedHashMap<String, Triple<AnalyzedUniversalFlag, String, Boolean>>()
        for (u in stateB.flags) {
            for (s in u.subFlags) {
                val key = "${u.code}::${s.subCode}"
                val valB = if (useCurrentStateB) s.isEnabled else s.originalEnabled
                mapB[key] = Triple(u, s.name, valB)
            }
        }

        val allKeys = LinkedHashSet<String>(mapA.size + mapB.size)
        allKeys.addAll(mapA.keys)
        allKeys.addAll(mapB.keys)

        var shared = 0
        var added = 0
        var removed = 0
        var changed = 0
        val entries = ArrayList<BackupDiffEntry>()

        for (key in allKeys) {
            val a = mapA[key]
            val b = mapB[key]
            val uCode = key.substringBefore("::")
            val sCode = key.substringAfter("::")
            when {
                a == null && b != null -> {
                    added++
                    entries.add(
                        BackupDiffEntry(
                            universalCode = uCode,
                            universalName = b.first.name,
                            subCode = sCode,
                            subName = b.second,
                            category = b.first.category,
                            stateInA = null,
                            stateInB = b.third,
                            diffKind = "ADDED_IN_B"
                        )
                    )
                }
                a != null && b == null -> {
                    removed++
                    entries.add(
                        BackupDiffEntry(
                            universalCode = uCode,
                            universalName = a.first.name,
                            subCode = sCode,
                            subName = a.second,
                            category = a.first.category,
                            stateInA = a.third,
                            stateInB = null,
                            diffKind = "REMOVED_IN_B"
                        )
                    )
                }
                a != null && b != null -> {
                    shared++
                    if (a.third != b.third) {
                        changed++
                        entries.add(
                            BackupDiffEntry(
                                universalCode = uCode,
                                universalName = b.first.name,
                                subCode = sCode,
                                subName = b.second,
                                category = b.first.category,
                                stateInA = a.third,
                                stateInB = b.third,
                                diffKind = "CHANGED_STATE"
                            )
                        )
                    }
                }
            }
        }

        return BackupComparisonReport(
            labelA = labelA,
            labelB = labelB,
            sharedFlagsCount = shared,
            addedInBCount = added,
            removedInBCount = removed,
            changedStateCount = changed,
            entries = entries
        )
    }

    /**
     * #26-#30, #38 Full backup integrity verification (duplicate raw keys, duplicate subflag codes,
     * conflicting flag states, unsupported entries, unknown counts, manifest check, SHA-256).
     */
    fun verifyBackupIntegrity(
        state: ParsedBackupState,
        rawContent: String
    ): BackupIntegrityReport {
        val dupRawKeys = MetaToolsSharedUtils.scanDuplicateJsonKeys(rawContent)
        val dupSubEntries = ArrayList<String>()
        val conflictingStates = ArrayList<String>()
        val unsupportedEntries = ArrayList<String>()

        // Check unsupported non-array properties in backup JSON
        val keys = state.rawBackupJson.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "_qe_overrides_" || k == "qe_overrides") continue
            val v = state.rawBackupJson.opt(k)
            if (v !is JSONArray) {
                unsupportedEntries.add("Key '$k' has non-array value type (${v?.javaClass?.simpleName ?: "null"})")
            } else {
                for (i in 0 until v.length()) {
                    val item = v.opt(i)
                    if (item !is String) {
                        unsupportedEntries.add("Non-string subflag entry at $k[$i]")
                    } else if (!item.contains(':')) {
                        unsupportedEntries.add("Missing ':' delimiter in $k: '$item'")
                    } else {
                        val lower = item.lowercase(Locale.ROOT).trim()
                        val hasBool = lower.endsWith("true") || lower.endsWith("false") ||
                            lower.endsWith(": 1") || lower.endsWith(":1") ||
                            lower.endsWith(": 0") || lower.endsWith(":0")
                        if (!hasBool) {
                            unsupportedEntries.add("Non-boolean value in $k -> '$item'")
                        }
                    }
                }
            }
        }

        // Check duplicate subflag codes & conflicting states inside same universal flag
        for (u in state.flags) {
            val seenSubState = HashMap<String, Boolean>()
            for (s in u.subFlags) {
                val prev = seenSubState[s.subCode]
                if (prev != null) {
                    dupSubEntries.add("${u.name} (${u.code}) has duplicate subflag code ${s.subCode}")
                    if (prev != s.isEnabled) {
                        conflictingStates.add(
                            "Conflicting duplicate subflag ${u.name} -> ${s.name} (${s.subCode}): $prev vs ${s.isEnabled}"
                        )
                    }
                } else {
                    seenSubState[s.subCode] = s.isEnabled
                }
            }
        }

        val unknownUni = state.flags.count { it.isUnknown }
        val unknownSub = state.flags.sumOf { f -> f.subFlags.count { it.isUnknown } }
        val manifestErrors = FlagAnalysisEngine.validateBackup(state)

        val totalCheckBase = maxOf(1, state.totalSubFlags).toFloat()
        val penalty = (dupRawKeys.size * 5f + dupSubEntries.size * 3f + conflictingStates.size * 6f +
            unsupportedEntries.size * 2f + manifestErrors.size * 15f)
        val score = (100f - (penalty / totalCheckBase * 50f).coerceAtMost(90f) - manifestErrors.size * 15f)
            .toInt().coerceIn(0, 100)

        return BackupIntegrityReport(
            detectedSchema = identifyBackupType(state),
            fileChecksum = MetaToolsSharedUtils.sha256(rawContent),
            integrityScore = score,
            duplicateRawKeys = dupRawKeys,
            duplicateSubFlagEntries = dupSubEntries,
            unsupportedEntries = unsupportedEntries,
            conflictingStates = conflictingStates,
            unknownUniversalCount = unknownUni,
            unknownSubFlagCount = unknownSub,
            manifestErrors = manifestErrors
        )
    }

    /**
     * #13-#19 Bulk selection state mutators with automatic change-history capture.
     */
    fun applyBulkStateToSelectedSubFlags(
        flags: List<AnalyzedUniversalFlag>,
        selectedSubKeys: Set<String>, // "uCode::subCode"
        newEnabled: Boolean?, // null = restore originalEnabled
        actionSource: String
    ): Pair<List<AnalyzedUniversalFlag>, List<FlagChangeHistoryEntry>> {
        val historyEntries = ArrayList<FlagChangeHistoryEntry>()
        val updated = flags.map { uFlag ->
            var touched = false
            val nextSubs = uFlag.subFlags.map { sFlag ->
                val key = "${uFlag.code}::${sFlag.subCode}"
                if (selectedSubKeys.contains(key)) {
                    val target = newEnabled ?: sFlag.originalEnabled
                    if (sFlag.isEnabled != target) {
                        touched = true
                        historyEntries.add(
                            FlagChangeHistoryEntry(
                                universalCode = uFlag.code,
                                universalName = uFlag.name,
                                subCode = sFlag.subCode,
                                subName = sFlag.name,
                                category = uFlag.category,
                                previousState = sFlag.isEnabled,
                                newState = target,
                                actionSource = actionSource
                            )
                        )
                        sFlag.copy(isEnabled = target)
                    } else sFlag
                } else sFlag
            }
            if (touched) uFlag.copy(subFlags = nextSubs) else uFlag
        }
        return updated to historyEntries
    }

    fun selectAllInCategory(flags: List<AnalyzedUniversalFlag>, category: String): Set<String> {
        val keys = LinkedHashSet<String>()
        flags.filter { it.category == category }.forEach { u ->
            u.subFlags.forEach { s -> keys.add("${u.code}::${s.subCode}") }
        }
        return keys
    }

    fun selectAllInUniversal(flag: AnalyzedUniversalFlag): Set<String> {
        return flag.subFlags.map { "${flag.code}::${it.subCode}" }.toSet()
    }

    fun invertSelection(flags: List<AnalyzedUniversalFlag>, currentSelection: Set<String>): Set<String> {
        val next = LinkedHashSet<String>()
        for (u in flags) {
            for (s in u.subFlags) {
                val key = "${u.code}::${s.subCode}"
                if (!currentSelection.contains(key)) next.add(key)
            }
        }
        return next
    }

    /**
     * #20 Format selected flag entries for clipboard/share.
     */
    fun formatSelectedEntriesForCopy(
        flags: List<AnalyzedUniversalFlag>,
        selectedSubKeys: Set<String>,
        asJson: Boolean
    ): String {
        if (asJson) {
            val obj = JSONObject()
            for (u in flags) {
                val chosenSubs = u.subFlags.filter { selectedSubKeys.contains("${u.code}::${it.subCode}") }
                if (chosenSubs.isNotEmpty()) {
                    val arr = JSONArray()
                    chosenSubs.forEach { arr.put(FlagAnalysisEngine.formatSubFlagEntry(it.rawEntryString, it.isEnabled)) }
                    obj.put(u.rawKey, arr)
                }
            }
            return obj.toString(2)
        }
        return buildString {
            for (u in flags) {
                val chosenSubs = u.subFlags.filter { selectedSubKeys.contains("${u.code}::${it.subCode}") }
                if (chosenSubs.isNotEmpty()) {
                    appendLine("${u.name} (${u.code}) [${u.category}]")
                    chosenSubs.forEach { s ->
                        appendLine("  • ${s.name} (${s.subCode}) = ${s.isEnabled}")
                    }
                }
            }
        }
    }

    /**
     * #31 & #32 Filter universal flags by Original State & Modified State.
     */
    fun matchesOriginalAndModifiedFilters(
        flag: AnalyzedUniversalFlag,
        origFilter: OriginalStateFilter,
        modFilter: ModifiedStateFilter
    ): Boolean {
        val origMatch = when (origFilter) {
            OriginalStateFilter.ANY -> true
            OriginalStateFilter.ORIG_ENABLED -> flag.subFlags.isNotEmpty() && flag.subFlags.all { it.originalEnabled }
            OriginalStateFilter.ORIG_DISABLED -> flag.subFlags.isNotEmpty() && flag.subFlags.all { !it.originalEnabled }
            OriginalStateFilter.ORIG_MIXED -> flag.subFlags.any { it.originalEnabled } && flag.subFlags.any { !it.originalEnabled }
        }
        val modMatch = when (modFilter) {
            ModifiedStateFilter.ANY -> true
            ModifiedStateFilter.FLIPPED_ON -> flag.subFlags.any { it.isModified && it.isEnabled }
            ModifiedStateFilter.FLIPPED_OFF -> flag.subFlags.any { it.isModified && !it.isEnabled }
            ModifiedStateFilter.UNCHANGED -> flag.subFlags.none { it.isModified }
        }
        return origMatch && modMatch
    }

    /**
     * #5, #6, #34, #35, #36, #37, #39 Specialized Analysis Reports & Filtered Backups.
     */
    fun generateEnabledOnlyBackupJson(state: ParsedBackupState): String {
        val backupJson = JSONObject()
        for (u in state.flags) {
            val enabledSubs = u.subFlags.filter { it.isEnabled }
            if (enabledSubs.isNotEmpty()) {
                val arr = JSONArray()
                enabledSubs.forEach { arr.put(FlagAnalysisEngine.formatSubFlagEntry(it.rawEntryString, true)) }
                backupJson.put(u.rawKey, arr)
            }
        }
        return if (state.fileType == BackupFileType.IBACKUP) {
            JSONObject(state.rawRootJson.toString()).apply { put("backup", backupJson) }.toString(2)
        } else {
            backupJson.toString(2)
        }
    }

    fun generateDisabledOnlyReport(state: ParsedBackupState, asJson: Boolean): String {
        if (asJson) {
            val obj = JSONObject()
            for (u in state.flags) {
                val dis = u.subFlags.filter { !it.isEnabled }
                if (dis.isNotEmpty()) {
                    val arr = JSONArray()
                    dis.forEach { arr.put(FlagAnalysisEngine.formatSubFlagEntry(it.rawEntryString, false)) }
                    obj.put(u.rawKey, arr)
                }
            }
            return obj.toString(2)
        }
        return buildString {
            appendLine("=== Disabled Flags Report (${state.fileName}) ===")
            state.flags.forEach { u ->
                val dis = u.subFlags.filter { !it.isEnabled }
                if (dis.isNotEmpty()) {
                    appendLine("${u.name} (${u.code}) [${u.category}]")
                    dis.forEach { appendLine("  - [${it.subCode}] ${it.name} = false") }
                }
            }
        }
    }

    fun generateModifiedOnlyReport(state: ParsedBackupState, asJson: Boolean): String {
        if (asJson) {
            val obj = JSONObject()
            for (u in state.flags) {
                val mods = u.subFlags.filter { it.isModified }
                if (mods.isNotEmpty()) {
                    val arr = JSONArray()
                    mods.forEach { arr.put(FlagAnalysisEngine.formatSubFlagEntry(it.rawEntryString, it.isEnabled)) }
                    obj.put(u.rawKey, arr)
                }
            }
            return obj.toString(2)
        }
        val modItems = FlagAnalysisEngine.getModifiedFlags(state.flags)
        return buildString {
            appendLine("=== Modified Flags Report (${modItems.size} changes in ${state.fileName}) ===")
            modItems.forEach { m ->
                appendLine("• [${m.category}] ${m.universalName} -> ${m.subName} (${m.subCode}): ${m.originalState} -> ${m.currentState}")
            }
        }
    }

    fun generateUniversalAndSubFlagStateReport(state: ParsedBackupState, asJson: Boolean): String {
        val allEnabledUni = state.flags.count { getUniversalRollupState(it) == UniversalRollupState.ALL_ENABLED }
        val allDisabledUni = state.flags.count { getUniversalRollupState(it) == UniversalRollupState.ALL_DISABLED }
        val mixedUni = state.flags.count { getUniversalRollupState(it) == UniversalRollupState.MIXED }
        if (asJson) {
            return JSONObject().apply {
                put("fileName", state.fileName)
                put("totalUniversalFlags", state.totalUniversalFlags)
                put("allEnabledUniversalCount", allEnabledUni)
                put("allDisabledUniversalCount", allDisabledUni)
                put("mixedUniversalCount", mixedUni)
                put("totalSubFlags", state.totalSubFlags)
                put("enabledSubFlags", state.totalEnabledSubFlags)
                put("disabledSubFlags", state.totalDisabledSubFlags)
                put("modifiedSubFlags", state.totalModifiedSubFlags)
            }.toString(2)
        }
        return buildString {
            appendLine("=== Universal & Subflag State Report (${state.fileName}) ===")
            appendLine("Universal Flags (${state.totalUniversalFlags}): All Enabled=$allEnabledUni | All Disabled=$allDisabledUni | Mixed=$mixedUni")
            appendLine("Subflags (${state.totalSubFlags}): Enabled=${state.totalEnabledSubFlags} | Disabled=${state.totalDisabledSubFlags} | Modified=${state.totalModifiedSubFlags}")
        }
    }

    fun generateChangeHistoryReport(history: List<FlagChangeHistoryEntry>, asJson: Boolean): String {
        if (asJson) {
            return JSONArray().apply {
                history.forEach { h ->
                    put(JSONObject().apply {
                        put("universalCode", h.universalCode)
                        put("universalName", h.universalName)
                        put("subCode", h.subCode)
                        put("subName", h.subName)
                        put("previousState", h.previousState)
                        put("newState", h.newState)
                        put("actionSource", h.actionSource)
                        put("timestamp", h.timestamp)
                    })
                }
            }.toString(2)
        }
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        return buildString {
            appendLine("=== Flag Analysis Session Change History (${history.size} edits) ===")
            history.forEach { h ->
                appendLine("[${fmt.format(Date(h.timestamp))}] (${h.actionSource}) ${h.universalName} -> ${h.subName}: ${h.previousState} -> ${h.newState}")
            }
        }
    }

    fun generateValidationReport(integrity: BackupIntegrityReport, asJson: Boolean): String {
        if (asJson) {
            return JSONObject().apply {
                put("detectedSchema", integrity.detectedSchema)
                put("fileChecksum", integrity.fileChecksum)
                put("integrityScore", integrity.integrityScore)
                put("duplicateRawKeysCount", integrity.duplicateRawKeys.size)
                put("duplicateSubFlagEntriesCount", integrity.duplicateSubFlagEntries.size)
                put("conflictingStatesCount", integrity.conflictingStates.size)
                put("unsupportedEntriesCount", integrity.unsupportedEntries.size)
                put("unknownUniversalCount", integrity.unknownUniversalCount)
                put("unknownSubFlagCount", integrity.unknownSubFlagCount)
                put("manifestErrors", JSONArray(integrity.manifestErrors))
            }.toString(2)
        }
        return buildString {
            appendLine("=== Backup Integrity & Validation Report ===")
            appendLine("Schema: ${integrity.detectedSchema}")
            appendLine("SHA-256: ${integrity.fileChecksum}")
            appendLine("Integrity Score: ${integrity.integrityScore}%")
            appendLine("Duplicate Raw Keys: ${integrity.duplicateRawKeys.size}")
            appendLine("Duplicate Subflags: ${integrity.duplicateSubFlagEntries.size}")
            appendLine("Conflicting States: ${integrity.conflictingStates.size}")
            appendLine("Unsupported Entries: ${integrity.unsupportedEntries.size}")
            appendLine("Unknown Flags/Subflags: ${integrity.unknownUniversalCount} / ${integrity.unknownSubFlagCount}")
        }
    }

    // --- #21-#25 Saved Flag Collections CRUD, Import/Export, Apply & Compare ---

    fun buildCollectionFromSelection(
        name: String,
        description: String,
        flags: List<AnalyzedUniversalFlag>,
        selectedSubKeys: Set<String>
    ): SavedFlagCollection {
        val entries = ArrayList<CollectionFlagEntry>()
        for (u in flags) {
            for (s in u.subFlags) {
                if (selectedSubKeys.contains("${u.code}::${s.subCode}")) {
                    entries.add(
                        CollectionFlagEntry(
                            universalCode = u.code,
                            universalName = u.name,
                            subCode = s.subCode,
                            subName = s.name,
                            category = u.category,
                            desiredEnabled = s.isEnabled
                        )
                    )
                }
            }
        }
        return SavedFlagCollection(name = name, description = description, entries = entries)
    }

    fun applyCollectionToFlags(
        flags: List<AnalyzedUniversalFlag>,
        collection: SavedFlagCollection
    ): Pair<List<AnalyzedUniversalFlag>, List<FlagChangeHistoryEntry>> {
        val desiredByKey = collection.entries.associateBy { "${it.universalCode}::${it.subCode}" }
        val history = ArrayList<FlagChangeHistoryEntry>()
        val updated = flags.map { u ->
            var touched = false
            val nextSubs = u.subFlags.map { s ->
                val targetEntry = desiredByKey["${u.code}::${s.subCode}"]
                if (targetEntry != null && s.isEnabled != targetEntry.desiredEnabled) {
                    touched = true
                    history.add(
                        FlagChangeHistoryEntry(
                            universalCode = u.code,
                            universalName = u.name,
                            subCode = s.subCode,
                            subName = s.name,
                            category = u.category,
                            previousState = s.isEnabled,
                            newState = targetEntry.desiredEnabled,
                            actionSource = "Collection: ${collection.name}"
                        )
                    )
                    s.copy(isEnabled = targetEntry.desiredEnabled)
                } else s
            }
            if (touched) u.copy(subFlags = nextSubs) else u
        }
        return updated to history
    }

    fun compareTwoCollections(
        colA: SavedFlagCollection,
        colB: SavedFlagCollection
    ): CollectionComparisonResult {
        val mapA = colA.entries.associateBy { "${it.universalCode}::${it.subCode}" }
        val mapB = colB.entries.associateBy { "${it.universalCode}::${it.subCode}" }
        val allKeys = (mapA.keys + mapB.keys).distinct()
        var same = 0
        var conflicts = 0
        var onlyA = 0
        var onlyB = 0
        val details = ArrayList<BackupDiffEntry>()

        for (k in allKeys) {
            val a = mapA[k]
            val b = mapB[k]
            when {
                a != null && b == null -> {
                    onlyA++
                    details.add(BackupDiffEntry(a.universalCode, a.universalName, a.subCode, a.subName, a.category, a.desiredEnabled, null, "REMOVED_IN_B"))
                }
                a == null && b != null -> {
                    onlyB++
                    details.add(BackupDiffEntry(b.universalCode, b.universalName, b.subCode, b.subName, b.category, null, b.desiredEnabled, "ADDED_IN_B"))
                }
                a != null && b != null -> {
                    if (a.desiredEnabled == b.desiredEnabled) {
                        same++
                    } else {
                        conflicts++
                        details.add(BackupDiffEntry(b.universalCode, b.universalName, b.subCode, b.subName, b.category, a.desiredEnabled, b.desiredEnabled, "CHANGED_STATE"))
                    }
                }
            }
        }
        return CollectionComparisonResult(colA.name, colB.name, same, conflicts, onlyA, onlyB, details)
    }

    fun saveCollections(context: Context, collections: List<SavedFlagCollection>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_COLLECTIONS, serializeCollectionsJson(collections)).apply()
    }

    fun loadCollections(context: Context): List<SavedFlagCollection> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_COLLECTIONS, null) ?: return emptyList()
        return parseCollectionsJson(raw)
    }

    fun serializeCollectionsJson(collections: List<SavedFlagCollection>): String {
        val arr = JSONArray()
        collections.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("description", c.description)
                put("createdAt", c.createdAt)
                put("entries", JSONArray().apply {
                    c.entries.forEach { e ->
                        put(JSONObject().apply {
                            put("universalCode", e.universalCode)
                            put("universalName", e.universalName)
                            put("subCode", e.subCode)
                            put("subName", e.subName)
                            put("category", e.category)
                            put("desiredEnabled", e.desiredEnabled)
                        })
                    }
                })
            })
        }
        return arr.toString(2)
    }

    fun parseCollectionsJson(rawJson: String): List<SavedFlagCollection> {
        return try {
            val arr = JSONArray(rawJson)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val eArr = o.optJSONArray("entries")
                val entries = if (eArr != null) {
                    (0 until eArr.length()).map { j ->
                        val eo = eArr.getJSONObject(j)
                        CollectionFlagEntry(
                            universalCode = eo.optString("universalCode"),
                            universalName = eo.optString("universalName"),
                            subCode = eo.optString("subCode"),
                            subName = eo.optString("subName"),
                            category = eo.optString("category", "Other"),
                            desiredEnabled = eo.optBoolean("desiredEnabled", false)
                        )
                    }
                } else emptyList()
                SavedFlagCollection(
                    id = o.optString("id"),
                    name = o.optString("name", "Collection"),
                    description = o.optString("description", ""),
                    createdAt = o.optLong("createdAt", 0L),
                    entries = entries
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- #40 Save & Restore Last Analysis Session ---

    fun saveAnalysisSessionSnapshot(
        context: Context,
        state: ParsedBackupState,
        history: List<FlagChangeHistoryEntry>
    ) {
        try {
            val root = JSONObject().apply {
                put("fileName", state.fileName)
                put("exportedContent", FlagAnalysisEngine.generateExportContent(state).getOrNull() ?: "{}")
                put("savedAt", System.currentTimeMillis())
                put("overrides", JSONObject().apply {
                    state.flags.forEach { u ->
                        u.subFlags.filter { it.isModified }.forEach { s ->
                            put("${u.code}::${s.subCode}", s.isEnabled)
                        }
                    }
                })
                put("history", JSONArray(generateChangeHistoryReport(history, asJson = true)))
            }
            File(context.filesDir, SESSION_FILE_NAME).writeText(root.toString())
        } catch (_: Exception) {
        }
    }

    fun hasSavedAnalysisSession(context: Context): Boolean {
        return File(context.filesDir, SESSION_FILE_NAME).exists()
    }

    fun clearSavedAnalysisSession(context: Context) {
        try {
            File(context.filesDir, SESSION_FILE_NAME).delete()
        } catch (_: Exception) {
        }
    }

    fun loadSavedAnalysisSession(
        context: Context,
        mappingFlags: List<com.example.model.UniversalFlag>
    ): Triple<ParsedBackupState, String, List<FlagChangeHistoryEntry>>? {
        val file = File(context.filesDir, SESSION_FILE_NAME)
        if (!file.exists()) return null
        return try {
            val root = JSONObject(file.readText())
            val fileName = root.getString("fileName")
            val content = root.getString("exportedContent")
            val parsed = FlagAnalysisEngine.parseBackup(content, fileName, mappingFlags).getOrNull() ?: return null
            val histArr = root.optJSONArray("history")
            val history = if (histArr != null) {
                (0 until histArr.length()).map { i ->
                    val ho = histArr.getJSONObject(i)
                    FlagChangeHistoryEntry(
                        universalCode = ho.optString("universalCode"),
                        universalName = ho.optString("universalName"),
                        subCode = ho.optString("subCode"),
                        subName = ho.optString("subName"),
                        category = ho.optString("category", "Other"),
                        previousState = ho.optBoolean("previousState"),
                        newState = ho.optBoolean("newState"),
                        actionSource = ho.optString("actionSource", "Session"),
                        timestamp = ho.optLong("timestamp", 0L)
                    )
                }
            } else emptyList()
            Triple(parsed, content, history)
        } catch (_: Exception) {
            null
        }
    }
}
