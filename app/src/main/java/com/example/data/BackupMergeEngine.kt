package com.example.data

import com.example.model.BackupCategoryMergeSummary
import com.example.model.BackupConflictItem
import com.example.model.BackupConflictResolutionEntry
import com.example.model.BackupConflictRule
import com.example.model.BackupConflictScope
import com.example.model.BackupConflictValueOption
import com.example.model.BackupFileContribution
import com.example.model.BackupMergeExportMetadata
import com.example.model.BackupMergePreviewEntry
import com.example.model.BackupMergePreviewFilterState
import com.example.model.BackupMergePreviewStats
import com.example.model.BackupMergePreviewStatus
import com.example.model.BackupMergeResult
import com.example.model.BackupMergeRuleConfig
import com.example.model.BackupMergeSourceFile
import com.example.model.BackupMergeStrategy
import com.example.model.BackupMergeSubFlag
import com.example.model.BackupMergeSubFlagPreview
import com.example.model.BackupMergeUniversalFlag
import com.example.model.BackupOutputFormat
import com.example.model.BackupOutputValidationReport
import com.example.model.BackupStateFilter
import com.example.model.BackupValueType
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import kotlinx.coroutines.ensureActive
import okio.Buffer
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.Locale
import kotlin.coroutines.coroutineContext
import okio.buffer
import okio.source

/**
 * Core multi-file backup merge engine supporting 2 to 50+ mixed JSON & iBackup inputs,
 * conflict detection/resolution, rule overrides, preview generation, streaming export,
 * and final output re-parse validation.
 */
object BackupMergeEngine {

    suspend fun merge(
        sourceFiles: List<BackupMergeSourceFile>,
        config: BackupMergeRuleConfig,
        exportMetadata: BackupMergeExportMetadata,
        onProgress: ((processed: Int, total: Int, detail: String) -> Unit)? = null
    ): BackupMergeResult {
        val activeFiles = sourceFiles.filter { file ->
            file.isValid && (!file.isDuplicateContent || file.includeExplicitDuplicate)
        }
        val validationErrors = ArrayList<String>()
        val validationWarnings = ArrayList<String>()

        sourceFiles.filter { !it.isValid }.forEach { bad ->
            validationWarnings.add("Skipped invalid file '${bad.effectiveName}': ${bad.errors.firstOrNull()?.message ?: "parse error"}")
        }

        if (activeFiles.isEmpty()) {
            validationErrors.add("No valid backup files available to merge.")
            return BackupMergeResult(
                stats = BackupMergePreviewStats(totalInputFiles = sourceFiles.size),
                previewEntries = emptyList(),
                conflicts = emptyList(),
                mergedFlags = LinkedHashMap(),
                mergedMetadata = exportMetadata,
                availableCategories = emptyList(),
                validationErrors = validationErrors,
                validationWarnings = validationWarnings
            )
        }

        val orderedFiles = activeFiles.sortedBy { it.priorityIndex }
        val baseFile = orderedFiles.first()

        // Track occurrences across files using O(1) LinkedHashMaps
        data class SubOccurrence(
            val sub: BackupMergeSubFlag,
            val file: BackupMergeSourceFile,
            val fileStrategy: BackupMergeStrategy
        )

        data class UniversalAccumulator(
            val reliableKey: String,
            var code: String,
            var name: String,
            var rawBackupKey: String,
            var category: String,
            var isUnknown: Boolean,
            var isObjectValue: Boolean,
            var rawNonArrayValueJson: String?,
            val sourceFiles: LinkedHashSet<String> = LinkedHashSet(),
            val sourceFileNames: LinkedHashSet<String> = LinkedHashSet(),
            val subOccurrences: LinkedHashMap<String, MutableList<SubOccurrence>> = LinkedHashMap()
        )

        val accumulators = LinkedHashMap<String, UniversalAccumulator>(
            orderedFiles.maxOf { it.flagsByKey.size }.coerceAtLeast(32)
        )
        var totalUniversalFound = 0
        var totalSubFlagsFound = 0

        val totalFiles = orderedFiles.size
        orderedFiles.forEachIndexed { idx, file ->
            coroutineContext.ensureActive()
            onProgress?.invoke(idx + 1, totalFiles, "Indexing ${file.effectiveName}")
            val fileStrat = config.perFileStrategies[file.id] ?: config.strategy
            for ((uKey, uFlag) in file.flagsByKey) {
                totalUniversalFound++
                totalSubFlagsFound += uFlag.subFlags.size

                val existing = accumulators[uKey]
                if (existing == null) {
                    // Strategy ONLY_NEW_SUBFLAGS does not introduce Universal Flags absent from base
                    if (file.id != baseFile.id && fileStrat == BackupMergeStrategy.ONLY_NEW_SUBFLAGS && !baseFile.flagsByKey.containsKey(uKey)) {
                        continue
                    }
                    val acc = UniversalAccumulator(
                        reliableKey = uFlag.reliableKey,
                        code = uFlag.code,
                        name = uFlag.name,
                        rawBackupKey = uFlag.rawBackupKey,
                        category = uFlag.category,
                        isUnknown = uFlag.isUnknown,
                        isObjectValue = uFlag.isObjectValue,
                        rawNonArrayValueJson = uFlag.rawNonArrayValueJson
                    )
                    acc.sourceFiles.add(file.id)
                    acc.sourceFileNames.add(file.effectiveName)
                    for ((sKey, sFlag) in uFlag.subFlags) {
                        acc.subOccurrences.getOrPut(sKey) { ArrayList(2) }.add(SubOccurrence(sFlag, file, fileStrat))
                    }
                    accumulators[uKey] = acc
                } else {
                    // Enrich metadata/code/name if base was missing it while keeping reliable identity
                    if (existing.code.isBlank() && uFlag.code.isNotBlank()) existing.code = uFlag.code
                    if (existing.name.startsWith("Unknown") && !uFlag.name.startsWith("Unknown")) {
                        existing.name = uFlag.name
                        existing.category = uFlag.category
                        existing.isUnknown = uFlag.isUnknown
                    }
                    if (existing.rawBackupKey.isBlank() && uFlag.rawBackupKey.isNotBlank()) {
                        existing.rawBackupKey = uFlag.rawBackupKey
                    }
                    existing.sourceFiles.add(file.id)
                    existing.sourceFileNames.add(file.effectiveName)

                    // Strategy ONLY_NEW_UNIVERSAL skips subflag additions on flags already present in base
                    if (file.id != baseFile.id && fileStrat == BackupMergeStrategy.ONLY_NEW_UNIVERSAL && baseFile.flagsByKey.containsKey(uKey)) {
                        continue
                    }
                    for ((sKey, sFlag) in uFlag.subFlags) {
                        existing.subOccurrences.getOrPut(sKey) { ArrayList(2) }.add(SubOccurrence(sFlag, file, fileStrat))
                    }
                }
            }
        }

        // Detect metadata conflicts (version, author, name, release_date)
        val conflicts = ArrayList<BackupConflictItem>()
        detectMetadataConflicts(orderedFiles, config, conflicts)

        val mergedFlags = LinkedHashMap<String, BackupMergeUniversalFlag>(accumulators.size)
        val previewEntries = ArrayList<BackupMergePreviewEntry>(accumulators.size)
        val availableCategories = LinkedHashSet<String>()

        var duplicateUniversal = 0
        var newUniversal = 0
        var uniqueSubFlags = 0
        var newSubFlags = 0
        var duplicateSubFlags = 0
        var unchangedSettings = 0
        var excludedEntries = 0
        var autoResolvedConflicts = 0
        var unresolvedConflicts = 0

        val fileContribUni = HashMap<String, Int>()
        val fileContribSub = HashMap<String, Int>()
        val fileContribConflict = HashMap<String, Int>()
        orderedFiles.forEach {
            fileContribUni[it.id] = 0
            fileContribSub[it.id] = 0
            fileContribConflict[it.id] = 0
        }

        var flagCounter = 0
        val totalAcc = accumulators.size
        for ((uKey, acc) in accumulators) {
            if (++flagCounter % 256 == 0) {
                coroutineContext.ensureActive()
                onProgress?.invoke(flagCounter, totalAcc, "Merging ${acc.name}")
            }
            availableCategories.add(acc.category)

            val isPresentInBase = baseFile.flagsByKey.containsKey(uKey)
            if (acc.sourceFiles.size > 1) duplicateUniversal++
            if (!isPresentInBase && orderedFiles.size > 1) newUniversal++
            if (acc.sourceFiles.size == 1 && orderedFiles.size == 1) {
                // Single valid file merge
            }

            // Inclusion / exclusion rules for Universal Flag & Category
            val categoryAllowed = isCategoryAllowed(acc.category, config)
            val universalAllowed = isUniversalAllowed(uKey, acc.name, acc.code, config)
            if (!categoryAllowed || !universalAllowed) {
                excludedEntries += maxOf(1, acc.subOccurrences.size)
                previewEntries.add(
                    BackupMergePreviewEntry(
                        reliableKey = uKey,
                        code = acc.code,
                        name = acc.name,
                        rawBackupKey = acc.rawBackupKey,
                        category = acc.category,
                        status = BackupMergePreviewStatus.EXCLUDED,
                        sourceFileNames = acc.sourceFileNames.toList(),
                        subFlags = emptyList(),
                        newSubCount = 0,
                        conflictSubCount = 0,
                        isObjectValue = acc.isObjectValue
                    )
                )
                continue
            }

            val mergedSubs = LinkedHashMap<String, BackupMergeSubFlag>(acc.subOccurrences.size)
            val subPreviews = ArrayList<BackupMergeSubFlagPreview>(acc.subOccurrences.size)
            var flagHasNewSub = false
            var flagHasConflict = false
            var flagNewSubCount = 0
            var flagConflictSubCount = 0
            val contributingFileIds = HashSet<String>()

            for ((sKey, occList) in acc.subOccurrences) {
                if (occList.isEmpty()) continue
                val firstOcc = occList.first()
                if (occList.size > 1) duplicateSubFlags++
                val isNewSub = !isPresentInBase || baseFile.flagsByKey[uKey]?.subFlags?.containsKey(sKey) == false

                val fullSubId = "$uKey::$sKey"
                val subAllowed = isSubFlagAllowed(sKey, fullSubId, firstOcc.sub.name, firstOcc.sub.code, config)
                if (!subAllowed) {
                    excludedEntries++
                    subPreviews.add(
                        BackupMergeSubFlagPreview(
                            reliableKey = sKey,
                            code = firstOcc.sub.code,
                            name = firstOcc.sub.name,
                            displayValue = firstOcc.sub.displayValue,
                            valueType = firstOcc.sub.valueType,
                            isEnabledBool = firstOcc.sub.isEnabledBool,
                            status = BackupMergePreviewStatus.EXCLUDED,
                            sourceFileNames = occList.map { it.file.effectiveName }.distinct()
                        )
                    )
                    continue
                }

                // Determine whether values conflict across files
                val distinctSignatures = occList.map { valueSignature(it.sub) }.distinct()
                val hasValueConflict = distinctSignatures.size > 1

                val chosenSub: BackupMergeSubFlag?
                val previewStatus: BackupMergePreviewStatus
                var conflictIdRef: String? = null

                if (!hasValueConflict) {
                    chosenSub = firstOcc.sub
                    if (isNewSub && orderedFiles.size > 1) {
                        newSubFlags++
                        flagHasNewSub = true
                        flagNewSubCount++
                        previewStatus = BackupMergePreviewStatus.NEW
                    } else {
                        unchangedSettings++
                        previewStatus = BackupMergePreviewStatus.UNCHANGED
                    }
                    contributingFileIds.add(firstOcc.file.id)
                } else {
                    flagHasConflict = true
                    flagConflictSubCount++
                    val conflictId = "SUB::$uKey::$sKey"
                    conflictIdRef = conflictId
                    occList.forEach { fileContribConflict[it.file.id] = (fileContribConflict[it.file.id] ?: 0) + 1 }

                    val hasReliableTs = occList.count { it.file.hasReliableTimestamp && it.file.lastModifiedMillis != null } >= 2 &&
                        occList.filter { it.file.hasReliableTimestamp }.mapNotNull { it.file.lastModifiedMillis }.distinct().size >= 2

                    val effectiveRule = resolveEffectiveRule(
                        conflictId = conflictId,
                        category = acc.category,
                        parentFlagKey = uKey,
                        config = config
                    )

                    val options = occList.map { occ ->
                        BackupConflictValueOption(
                            sourceFileId = occ.file.id,
                            sourceFileName = occ.file.effectiveName,
                            sourcePriority = occ.file.priorityIndex,
                            rawValueJson = occ.sub.rawValueJson,
                            displayValue = occ.sub.displayValue,
                            valueType = occ.sub.valueType,
                            rawEntry = occ.sub.rawEntry,
                            timestampMillis = occ.file.lastModifiedMillis,
                            hasReliableTimestamp = occ.file.hasReliableTimestamp
                        )
                    }

                    val manualOverride = config.conflictResolutions[conflictId]
                    val resolution = applyConflictRule(
                        rule = effectiveRule,
                        options = options,
                        occList = occList.map { it.sub to it.file },
                        selectedPriorityFileId = manualOverride?.chosenSourceFileId ?: config.selectedPriorityFileId,
                        manualRawValue = manualOverride?.manualRawValue,
                        manualValueType = manualOverride?.manualValueType,
                        hasReliableTimestamps = hasReliableTs,
                        preserveExisting = config.preserveExistingValues && !config.useImportedValues
                    )

                    val isManualOverride = manualOverride != null
                    if (resolution.isResolved) {
                        if (isManualOverride) {
                            // Explicitly resolved by user
                        } else {
                            autoResolvedConflicts++
                        }
                    } else {
                        unresolvedConflicts++
                    }

                    conflicts.add(
                        BackupConflictItem(
                            conflictId = conflictId,
                            scope = BackupConflictScope.SUBFLAG,
                            reliableKey = sKey,
                            parentFlagKey = uKey,
                            parentFlagName = acc.name,
                            parentFlagCode = acc.code,
                            subFlagKey = sKey,
                            subFlagName = firstOcc.sub.name,
                            subFlagCode = firstOcc.sub.code,
                            category = acc.category,
                            options = options,
                            hasReliableTimestamps = hasReliableTs,
                            isResolved = resolution.isResolved,
                            isAutoResolved = resolution.isResolved && !isManualOverride,
                            appliedRule = effectiveRule,
                            chosenSourceFileId = resolution.chosenFileId,
                            resolvedDisplayValue = resolution.displayValue,
                            note = resolution.note
                        )
                    )

                    chosenSub = resolution.selectedSub
                    previewStatus = when {
                        !resolution.isResolved -> BackupMergePreviewStatus.CONFLICTING
                        effectiveRule == BackupConflictRule.SKIP_ENTRY -> BackupMergePreviewStatus.EXCLUDED
                        else -> BackupMergePreviewStatus.UPDATED
                    }
                    resolution.chosenFileId?.let { contributingFileIds.add(it) }
                }

                // Apply state filter (Enabled / Disabled / All)
                if (chosenSub != null && !matchesStateFilter(chosenSub, config.stateFilter)) {
                    excludedEntries++
                    subPreviews.add(
                        BackupMergeSubFlagPreview(
                            reliableKey = sKey,
                            code = chosenSub.code,
                            name = chosenSub.name,
                            displayValue = chosenSub.displayValue,
                            valueType = chosenSub.valueType,
                            isEnabledBool = chosenSub.isEnabledBool,
                            status = BackupMergePreviewStatus.EXCLUDED,
                            sourceFileNames = occList.map { it.file.effectiveName }.distinct(),
                            conflictId = conflictIdRef,
                            rawComparisonValues = occList.associate { it.file.effectiveName to it.sub.displayValue }
                        )
                    )
                    continue
                }

                if (chosenSub != null && previewStatus != BackupMergePreviewStatus.EXCLUDED) {
                    mergedSubs[sKey] = chosenSub
                    uniqueSubFlags++
                    fileContribSub[chosenSub.sourceFileId] = (fileContribSub[chosenSub.sourceFileId] ?: 0) + 1
                }

                subPreviews.add(
                    BackupMergeSubFlagPreview(
                        reliableKey = sKey,
                        code = chosenSub?.code ?: firstOcc.sub.code,
                        name = chosenSub?.name ?: firstOcc.sub.name,
                        displayValue = chosenSub?.displayValue ?: "(skipped/unresolved)",
                        valueType = chosenSub?.valueType ?: firstOcc.sub.valueType,
                        isEnabledBool = chosenSub?.isEnabledBool,
                        status = previewStatus,
                        sourceFileNames = occList.map { it.file.effectiveName }.distinct(),
                        conflictId = conflictIdRef,
                        rawComparisonValues = occList.associate { it.file.effectiveName to it.sub.displayValue }
                    )
                )
            }

            // Preserve empty Universal Flag arrays too (Requirement #80)
            val shouldKeepEmptyFlag = acc.subOccurrences.isEmpty() && config.stateFilter == BackupStateFilter.ALL
            if (mergedSubs.isNotEmpty() || shouldKeepEmptyFlag || acc.isObjectValue) {
                mergedFlags[uKey] = BackupMergeUniversalFlag(
                    reliableKey = uKey,
                    code = acc.code,
                    name = acc.name,
                    rawBackupKey = acc.rawBackupKey,
                    category = acc.category,
                    isUnknown = acc.isUnknown,
                    isObjectValue = acc.isObjectValue,
                    rawNonArrayValueJson = acc.rawNonArrayValueJson,
                    subFlags = mergedSubs,
                    sourceFileId = contributingFileIds.firstOrNull() ?: acc.sourceFiles.first(),
                    sourceFileName = acc.sourceFileNames.first()
                )
                val ownerFile = contributingFileIds.firstOrNull() ?: acc.sourceFiles.first()
                fileContribUni[ownerFile] = (fileContribUni[ownerFile] ?: 0) + 1
            }

            val entryStatus = when {
                flagHasConflict && subPreviews.any { it.status == BackupMergePreviewStatus.CONFLICTING } ->
                    BackupMergePreviewStatus.CONFLICTING
                !isPresentInBase && orderedFiles.size > 1 -> BackupMergePreviewStatus.NEW
                flagHasNewSub || flagHasConflict -> BackupMergePreviewStatus.UPDATED
                else -> BackupMergePreviewStatus.UNCHANGED
            }

            previewEntries.add(
                BackupMergePreviewEntry(
                    reliableKey = uKey,
                    code = acc.code,
                    name = acc.name,
                    rawBackupKey = acc.rawBackupKey,
                    category = acc.category,
                    status = entryStatus,
                    sourceFileNames = acc.sourceFileNames.toList(),
                    subFlags = subPreviews,
                    newSubCount = flagNewSubCount,
                    conflictSubCount = flagConflictSubCount,
                    isObjectValue = acc.isObjectValue,
                    objectSummary = if (acc.isObjectValue) "${mergedSubs.size} properties" else ""
                )
            )
        }

        // Merge _qe_overrides_ safely across all active files (never discard entries)
        val (qeKeyName, mergedQeJson) = mergeQeOverrides(orderedFiles)

        // Merge preserved unknown backup sections across all active files
        val mergedExtras = LinkedHashMap<String, String>()
        orderedFiles.forEach { file ->
            file.preservedBackupExtras.forEach { (k, v) ->
                if (!mergedExtras.containsKey(k)) {
                    mergedExtras[k] = v
                }
            }
        }

        // Build merged export metadata strictly from available source info or user input — NEVER inventing IDs/hashes
        val effectiveMeta = resolveMergedMetadata(orderedFiles, exportMetadata)

        val categorySummaries = previewEntries
            .groupBy { it.category }
            .entries
            .sortedBy { it.key.lowercase(Locale.ROOT) }
            .map { (cat, list) ->
                BackupCategoryMergeSummary(
                    category = cat,
                    totalFlags = list.size,
                    newFlags = list.count { it.status == BackupMergePreviewStatus.NEW },
                    updatedFlags = list.count { it.status == BackupMergePreviewStatus.UPDATED },
                    conflictFlags = list.count { it.status == BackupMergePreviewStatus.CONFLICTING },
                    excludedFlags = list.count { it.status == BackupMergePreviewStatus.EXCLUDED }
                )
            }

        val fileContribs = orderedFiles.map { f ->
            BackupFileContribution(
                fileId = f.id,
                fileName = f.effectiveName,
                format = f.detectedFormat,
                universalContributed = fileContribUni[f.id] ?: 0,
                subFlagsContributed = fileContribSub[f.id] ?: 0,
                conflictsInvolved = fileContribConflict[f.id] ?: 0
            )
        }

        val stats = BackupMergePreviewStats(
            totalInputFiles = sourceFiles.size,
            validInputFiles = orderedFiles.size,
            totalUniversalFound = totalUniversalFound,
            uniqueUniversal = mergedFlags.size,
            newUniversal = newUniversal,
            duplicateUniversal = duplicateUniversal,
            totalSubFlagsFound = totalSubFlagsFound,
            uniqueSubFlags = uniqueSubFlags,
            newSubFlags = newSubFlags,
            duplicateSubFlags = duplicateSubFlags,
            totalConflicts = conflicts.size,
            autoResolvedConflicts = autoResolvedConflicts,
            unresolvedConflicts = unresolvedConflicts,
            unchangedSettings = unchangedSettings,
            excludedEntries = excludedEntries,
            preservedExtraKeys = mergedExtras.size,
            hasQeOverrides = mergedQeJson != null,
            categorySummaries = categorySummaries,
            fileContributions = fileContribs
        )

        return BackupMergeResult(
            stats = stats,
            previewEntries = previewEntries,
            conflicts = conflicts,
            mergedFlags = mergedFlags,
            qeOverridesKeyName = qeKeyName,
            mergedQeOverridesJson = mergedQeJson,
            mergedBackupExtras = mergedExtras,
            mergedMetadata = effectiveMeta,
            availableCategories = availableCategories.sortedBy { it.lowercase(Locale.ROOT) },
            validationErrors = validationErrors,
            validationWarnings = validationWarnings
        )
    }

    private fun detectMetadataConflicts(
        orderedFiles: List<BackupMergeSourceFile>,
        config: BackupMergeRuleConfig,
        outConflicts: MutableList<BackupConflictItem>
    ) {
        if (orderedFiles.size < 2) return
        val fields = listOf(
            "version" to { f: BackupMergeSourceFile -> f.backupVersion },
            "author" to { f: BackupMergeSourceFile -> f.author },
            "name" to { f: BackupMergeSourceFile -> f.infoName },
            "release_date" to { f: BackupMergeSourceFile -> f.releaseDate }
        )
        for ((fieldName, extractor) in fields) {
            val present = orderedFiles.mapNotNull { f ->
                val v = extractor(f).trim()
                if (v.isEmpty()) null else f to v
            }
            val distinctVals = present.map { it.second }.distinct()
            if (distinctVals.size > 1) {
                val cid = "META::$fieldName"
                val options = present.map { (f, v) ->
                    BackupConflictValueOption(
                        sourceFileId = f.id,
                        sourceFileName = f.effectiveName,
                        sourcePriority = f.priorityIndex,
                        rawValueJson = JSONObject.quote(v),
                        displayValue = v,
                        valueType = BackupValueType.STRING,
                        rawEntry = "$fieldName=$v",
                        timestampMillis = f.lastModifiedMillis,
                        hasReliableTimestamp = f.hasReliableTimestamp
                    )
                }
                val override = config.conflictResolutions[cid]
                val rule = override?.rule ?: config.globalConflictRule
                val chosen = when {
                    override?.manualRawValue != null -> override.manualRawValue
                    rule == BackupConflictRule.KEEP_LAST -> options.last().displayValue
                    rule == BackupConflictRule.KEEP_SELECTED_FILE ->
                        options.firstOrNull { it.sourceFileId == (override?.chosenSourceFileId ?: config.selectedPriorityFileId) }?.displayValue
                            ?: options.first().displayValue
                    else -> options.first().displayValue
                }
                outConflicts.add(
                    BackupConflictItem(
                        conflictId = cid,
                        scope = BackupConflictScope.METADATA,
                        reliableKey = fieldName,
                        parentFlagKey = "metadata",
                        parentFlagName = "Backup Metadata",
                        parentFlagCode = "",
                        subFlagName = fieldName,
                        category = "Metadata",
                        options = options,
                        hasReliableTimestamps = present.count { it.first.hasReliableTimestamp } >= 2,
                        isResolved = rule != BackupConflictRule.ASK_EVERY_CONFLICT || override != null,
                        isAutoResolved = override == null && rule != BackupConflictRule.ASK_EVERY_CONFLICT,
                        appliedRule = rule,
                        resolvedDisplayValue = chosen
                    )
                )
            }
        }
    }

    private data class ConflictResolutionOutcome(
        val selectedSub: BackupMergeSubFlag?,
        val chosenFileId: String?,
        val isResolved: Boolean,
        val displayValue: String,
        val note: String = ""
    )

    private fun resolveEffectiveRule(
        conflictId: String,
        category: String,
        parentFlagKey: String,
        config: BackupMergeRuleConfig
    ): BackupConflictRule {
        config.conflictResolutions[conflictId]?.let { return it.rule }
        config.parentSubFlagRuleOverrides[parentFlagKey]?.let { return it }
        config.categoryRuleOverrides[category]?.let { return it }
        return when (config.strategy) {
            BackupMergeStrategy.FIRST_FILE_PRIORITY -> BackupConflictRule.KEEP_FIRST
            BackupMergeStrategy.LAST_FILE_PRIORITY -> BackupConflictRule.KEEP_LAST
            BackupMergeStrategy.SELECTED_FILE_PRIORITY -> BackupConflictRule.KEEP_SELECTED_FILE
            BackupMergeStrategy.MANUAL_CONFLICT_RESOLUTION -> BackupConflictRule.ASK_EVERY_CONFLICT
            BackupMergeStrategy.KEEP_EXISTING_ADD_NEW -> BackupConflictRule.KEEP_EXISTING
            else -> config.globalConflictRule
        }
    }

    private fun applyConflictRule(
        rule: BackupConflictRule,
        options: List<BackupConflictValueOption>,
        occList: List<Pair<BackupMergeSubFlag, BackupMergeSourceFile>>,
        selectedPriorityFileId: String?,
        manualRawValue: String?,
        manualValueType: BackupValueType?,
        hasReliableTimestamps: Boolean,
        preserveExisting: Boolean
    ): ConflictResolutionOutcome {
        return when (rule) {
            BackupConflictRule.KEEP_FIRST, BackupConflictRule.KEEP_EXISTING -> {
                val (sub, file) = occList.first()
                ConflictResolutionOutcome(sub, file.id, true, sub.displayValue)
            }
            BackupConflictRule.KEEP_LAST -> {
                val (sub, file) = occList.last()
                ConflictResolutionOutcome(sub, file.id, true, sub.displayValue)
            }
            BackupConflictRule.KEEP_SELECTED_FILE -> {
                val match = occList.firstOrNull { it.second.id == selectedPriorityFileId } ?: occList.first()
                ConflictResolutionOutcome(
                    match.first,
                    match.second.id,
                    true,
                    match.first.displayValue,
                    if (occList.any { it.second.id == selectedPriorityFileId }) "" else "Selected file did not contain entry; fell back to first."
                )
            }
            BackupConflictRule.USE_NEWEST_TIMESTAMP -> {
                if (hasReliableTimestamps) {
                    val newest = occList.filter { it.second.hasReliableTimestamp && it.second.lastModifiedMillis != null }
                        .maxByOrNull { it.second.lastModifiedMillis!! }
                    if (newest != null) {
                        ConflictResolutionOutcome(newest.first, newest.second.id, true, newest.first.displayValue, "Chosen by newest reliable timestamp")
                    } else {
                        ConflictResolutionOutcome(occList.first().first, null, false, "(unresolved)", "No reliable timestamp available")
                    }
                } else {
                    ConflictResolutionOutcome(
                        occList.first().first,
                        null,
                        false,
                        "(unresolved)",
                        "Timestamps are missing or unreliable; please resolve manually."
                    )
                }
            }
            BackupConflictRule.MANUAL_VALUE -> {
                val base = occList.first().first
                if (manualRawValue != null) {
                    val vType = manualValueType ?: inferValueType(manualRawValue)
                    val rawJson = encodeManualValueAsJson(manualRawValue, vType)
                    val boolVal = if (vType == BackupValueType.BOOLEAN) manualRawValue.equals("true", true) else null
                    val rebuiltEntry = rebuildSubEntryString(base, manualRawValue)
                    val manualSub = base.copy(
                        rawEntry = rebuiltEntry,
                        valueType = vType,
                        rawValueJson = rawJson,
                        displayValue = manualRawValue,
                        isEnabledBool = boolVal
                    )
                    ConflictResolutionOutcome(manualSub, null, true, manualRawValue, "Manual override applied")
                } else {
                    ConflictResolutionOutcome(base, null, false, "(awaiting manual value)")
                }
            }
            BackupConflictRule.SKIP_ENTRY -> {
                ConflictResolutionOutcome(null, null, true, "(skipped)", "Conflicting entry excluded")
            }
            BackupConflictRule.ASK_EVERY_CONFLICT, BackupConflictRule.MERGE_NON_CONFLICTING -> {
                val fallback = if (preserveExisting) occList.first().first else occList.last().first
                ConflictResolutionOutcome(
                    selectedSub = if (rule == BackupConflictRule.MERGE_NON_CONFLICTING) null else fallback,
                    chosenFileId = null,
                    isResolved = false,
                    displayValue = "(unresolved)",
                    note = "Requires user decision"
                )
            }
        }
    }

    private fun mergeQeOverrides(orderedFiles: List<BackupMergeSourceFile>): Pair<String, String?> {
        val qeFiles = orderedFiles.filter { !it.qeOverridesRawJson.isNullOrBlank() }
        if (qeFiles.isEmpty()) return "_qe_overrides_" to null
        val keyName = qeFiles.first().qeOverridesKeyName.ifBlank { "_qe_overrides_" }
        if (qeFiles.size == 1) return keyName to qeFiles.first().qeOverridesRawJson

        // Merge JSONObject keys without losing any existing override entries
        val mergedObj = JSONObject()
        var allObjects = true
        for (f in qeFiles) {
            val raw = f.qeOverridesRawJson ?: continue
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            if (obj == null) {
                allObjects = false
                break
            }
            obj.keys().forEach { k ->
                if (!mergedObj.has(k)) {
                    mergedObj.put(k, obj.get(k))
                } else {
                    val existingVal = mergedObj.opt(k)
                    val incomingVal = obj.opt(k)
                    if (existingVal is JSONArray && incomingVal is JSONArray) {
                        val seen = HashSet<String>(existingVal.length() + incomingVal.length())
                        for (i in 0 until existingVal.length()) seen.add(existingVal.optString(i))
                        for (i in 0 until incomingVal.length()) {
                            val item = incomingVal.opt(i)
                            if (seen.add(incomingVal.optString(i))) existingVal.put(item)
                        }
                    }
                }
            }
        }
        return if (allObjects) {
            keyName to mergedObj.toString()
        } else {
            keyName to qeFiles.first().qeOverridesRawJson
        }
    }

    private fun resolveMergedMetadata(
        orderedFiles: List<BackupMergeSourceFile>,
        requested: BackupMergeExportMetadata
    ): BackupMergeExportMetadata {
        val firstName = requested.name.ifBlank {
            orderedFiles.firstOrNull { it.infoName.isNotBlank() }?.infoName ?: "Askxtylishh_Merged_Backup"
        }
        val author = requested.author.ifBlank {
            orderedFiles.firstOrNull { it.author.isNotBlank() }?.author.orEmpty()
        }
        val version = requested.version.ifBlank {
            orderedFiles.firstOrNull { it.backupVersion.isNotBlank() }?.backupVersion.orEmpty()
        }
        val releaseDate = requested.releaseDate.ifBlank {
            orderedFiles.firstOrNull { it.releaseDate.isNotBlank() }?.releaseDate.orEmpty()
        }
        val changelog = requested.changelog.ifBlank {
            orderedFiles.firstOrNull { it.changelog.isNotBlank() }?.changelog.orEmpty()
        }
        // IMPORTANT (Requirement #191): Never invent author_id, release_id, version codes, or hashes.
        // Only preserve if explicitly supplied by the user or uniquely carried from source.
        val singleAuthorId = requested.authorId.ifBlank {
            val distinct = orderedFiles.map { it.authorId }.filter { it.isNotBlank() }.distinct()
            if (distinct.size == 1) distinct.first() else ""
        }
        val singleReleaseId = requested.releaseId.ifBlank {
            val distinct = orderedFiles.map { it.releaseId }.filter { it.isNotBlank() }.distinct()
            if (distinct.size == 1) distinct.first() else ""
        }

        return requested.copy(
            name = firstName,
            author = author,
            authorId = singleAuthorId,
            releaseId = singleReleaseId,
            version = version,
            releaseDate = releaseDate,
            changelog = changelog
        )
    }

    private fun valueSignature(sub: BackupMergeSubFlag): String {
        return "${sub.valueType.name}::${sub.rawValueJson}"
    }

    private fun isCategoryAllowed(category: String, config: BackupMergeRuleConfig): Boolean {
        if (config.excludedCategories.contains(category)) return false
        if (config.includedCategories.isNotEmpty() && !config.includedCategories.contains(category)) return false
        return true
    }

    private fun isUniversalAllowed(
        key: String,
        name: String,
        code: String,
        config: BackupMergeRuleConfig
    ): Boolean {
        val excl = config.excludedUniversalKeys
        if (excl.contains(key) || excl.contains(name) || (code.isNotEmpty() && excl.contains(code))) return false
        val incl = config.includedUniversalKeys
        if (incl.isNotEmpty()) {
            return incl.contains(key) || incl.contains(name) || (code.isNotEmpty() && incl.contains(code))
        }
        return true
    }

    private fun isSubFlagAllowed(
        subKey: String,
        fullSubId: String,
        name: String,
        code: String,
        config: BackupMergeRuleConfig
    ): Boolean {
        val excl = config.excludedSubFlagKeys
        if (excl.contains(fullSubId) || excl.contains(subKey) || excl.contains(name) || (code.isNotEmpty() && excl.contains(code))) {
            return false
        }
        val incl = config.includedSubFlagKeys
        if (incl.isNotEmpty()) {
            return incl.contains(fullSubId) || incl.contains(subKey) || incl.contains(name) || (code.isNotEmpty() && incl.contains(code))
        }
        return true
    }

    private fun matchesStateFilter(sub: BackupMergeSubFlag, filter: BackupStateFilter): Boolean {
        return when (filter) {
            BackupStateFilter.ALL -> true
            BackupStateFilter.ENABLED_ONLY -> sub.isEnabledBool == true
            BackupStateFilter.DISABLED_ONLY -> sub.isEnabledBool == false
        }
    }

    private fun inferValueType(raw: String): BackupValueType {
        val t = raw.trim()
        return when {
            t.equals("true", true) || t.equals("false", true) -> BackupValueType.BOOLEAN
            t.equals("null", true) -> BackupValueType.NULL
            t.isEmpty() -> BackupValueType.EMPTY
            t.toLongOrNull() != null -> BackupValueType.INTEGER
            t.toDoubleOrNull() != null -> BackupValueType.DECIMAL
            t.startsWith("{") && t.endsWith("}") -> BackupValueType.OBJECT
            t.startsWith("[") && t.endsWith("]") -> BackupValueType.ARRAY
            else -> BackupValueType.STRING
        }
    }

    private fun encodeManualValueAsJson(raw: String, type: BackupValueType): String {
        return when (type) {
            BackupValueType.BOOLEAN -> if (raw.equals("true", true)) "true" else "false"
            BackupValueType.NULL -> "null"
            BackupValueType.INTEGER -> raw.trim().toLongOrNull()?.toString() ?: JSONObject.quote(raw)
            BackupValueType.DECIMAL -> raw.trim().toDoubleOrNull()?.toString() ?: JSONObject.quote(raw)
            BackupValueType.ARRAY, BackupValueType.OBJECT -> raw.trim()
            BackupValueType.EMPTY -> "\"\""
            BackupValueType.STRING -> JSONObject.quote(raw)
        }
    }

    private fun rebuildSubEntryString(base: BackupMergeSubFlag, newValue: String): String {
        val sep = if (base.separator.isNotEmpty()) base.separator else "="
        return if (base.rawKeyToken.isNotEmpty()) "${base.rawKeyToken}$sep$newValue" else newValue
    }

    /**
     * Streams the merged output directly into any Okio BufferedSink in either JSON or iBackup v2 format.
     */
    suspend fun writeMergedOutput(
        result: BackupMergeResult,
        metadata: BackupMergeExportMetadata,
        sink: BufferedSink
    ) {
        val writer = StreamingJsonIo.createJsonWriter(sink, pretty = metadata.prettyPrint)
        when (metadata.outputFormat) {
            BackupOutputFormat.JSON -> {
                writeBackupObjectContent(writer, result)
            }
            BackupOutputFormat.IBACKUP -> {
                writer.beginObject()
                if (metadata.includeManifestVersion2) {
                    writer.name("manifest_version").value(2)
                }
                writer.name("info")
                writer.beginObject()
                val outName = metadata.name.ifBlank { result.mergedMetadata.name }.trim()
                val outAuthor = metadata.author.ifBlank { result.mergedMetadata.author }.trim()
                val outAuthorId = metadata.authorId.ifBlank { result.mergedMetadata.authorId }.trim()
                val outReleaseId = metadata.releaseId.ifBlank { result.mergedMetadata.releaseId }.trim()
                val outVersion = metadata.version.ifBlank { result.mergedMetadata.version }.trim()
                val outReleaseDate = metadata.releaseDate.ifBlank { result.mergedMetadata.releaseDate }.trim()
                val outChangelog = metadata.changelog.ifBlank { result.mergedMetadata.changelog }.trim()
                if (outName.isNotEmpty()) writer.name("name").value(outName)
                if (outAuthor.isNotEmpty()) writer.name("author").value(outAuthor)
                if (outAuthorId.isNotEmpty()) writer.name("author_id").value(outAuthorId)
                if (outReleaseId.isNotEmpty()) writer.name("release_id").value(outReleaseId)
                if (outVersion.isNotEmpty()) writer.name("version").value(outVersion)
                if (outReleaseDate.isNotEmpty()) writer.name("release_date").value(outReleaseDate)
                if (outChangelog.isNotEmpty()) writer.name("changelog").value(outChangelog)
                writer.endObject()

                writer.name("backup")
                writeBackupObjectContent(writer, result)
                writer.endObject()
            }
        }
        writer.flush()
    }

    private suspend fun writeBackupObjectContent(writer: JsonWriter, result: BackupMergeResult) {
        writer.beginObject()
        var counter = 0
        for ((_, flag) in result.mergedFlags) {
            if (++counter % 256 == 0) coroutineContext.ensureActive()
            val outKey = flag.rawBackupKey.ifBlank {
                if (flag.code.isNotBlank()) "${flag.code}:${flag.name}" else flag.name
            }
            writer.name(outKey)
            if (flag.isObjectValue) {
                writer.beginObject()
                for ((_, sub) in flag.subFlags) {
                    writer.name(sub.rawKeyToken.ifBlank { sub.name })
                    StreamingJsonIo.writeRawJsonValue(writer, sub.rawValueJson)
                }
                writer.endObject()
            } else {
                writer.beginArray()
                for ((_, sub) in flag.subFlags) {
                    if (sub.isStringArrayItem) {
                        writer.value(sub.rawEntry)
                    } else {
                        StreamingJsonIo.writeRawJsonValue(writer, sub.rawValueJson)
                    }
                }
                writer.endArray()
            }
        }

        // Preserve _qe_overrides_
        result.mergedQeOverridesJson?.let { qeRaw ->
            writer.name(result.qeOverridesKeyName.ifBlank { "_qe_overrides_" })
            StreamingJsonIo.writeRawJsonValue(writer, qeRaw)
        }

        // Preserve unknown backup sections verbatim
        for ((extraKey, extraRaw) in result.mergedBackupExtras) {
            writer.name(extraKey)
            StreamingJsonIo.writeRawJsonValue(writer, extraRaw)
        }
        writer.endObject()
    }

    suspend fun serializeToString(
        result: BackupMergeResult,
        metadata: BackupMergeExportMetadata
    ): String {
        val buf = Buffer()
        writeMergedOutput(result, metadata, buf)
        return buf.readUtf8()
    }

    /**
     * Streaming validation confirming serialized output parses cleanly and matches expected structure.
     */
    fun validateOutputStream(
        inputStream: InputStream,
        expectedFormat: BackupOutputFormat,
        byteSize: Long = -1L
    ): BackupOutputValidationReport {
        val errors = ArrayList<String>()
        val warnings = ArrayList<String>()
        var hasBackup = false
        var hasQe = false
        var manifestVersion: Int? = null
        var universalCount = 0
        var subCount = 0

        try {
            inputStream.source().buffer().use { src ->
                val reader = JsonReader.of(src)
                reader.isLenient = false
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    return BackupOutputValidationReport(
                        isValid = false,
                        format = expectedFormat,
                        byteSize = byteSize,
                        universalFlagCount = 0,
                        subFlagCount = 0,
                        hasQeOverrides = false,
                        hasBackupObject = false,
                        errors = listOf("Output root is not a valid JSON object.")
                    )
                }
                reader.beginObject()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    val token = reader.peek()
                    when {
                        key == "manifest_version" -> {
                            manifestVersion = runCatching { reader.nextInt() }.getOrNull()
                        }
                        key == "backup" && token == JsonReader.Token.BEGIN_OBJECT -> {
                            hasBackup = true
                            reader.beginObject()
                            while (reader.hasNext()) {
                                val bKey = reader.nextName()
                                val bTok = reader.peek()
                                when {
                                    bKey == "_qe_overrides_" || bKey == "qe_overrides" -> {
                                        hasQe = true
                                        reader.skipValue()
                                    }
                                    bTok == JsonReader.Token.BEGIN_ARRAY -> {
                                        universalCount++
                                        reader.beginArray()
                                        while (reader.hasNext()) {
                                            subCount++
                                            reader.skipValue()
                                        }
                                        reader.endArray()
                                    }
                                    bTok == JsonReader.Token.BEGIN_OBJECT -> {
                                        universalCount++
                                        reader.beginObject()
                                        while (reader.hasNext()) {
                                            reader.nextName()
                                            subCount++
                                            reader.skipValue()
                                        }
                                        reader.endObject()
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                        }
                        key == "_qe_overrides_" || key == "qe_overrides" -> {
                            hasQe = true
                            reader.skipValue()
                        }
                        token == JsonReader.Token.BEGIN_ARRAY && expectedFormat == BackupOutputFormat.JSON -> {
                            universalCount++
                            reader.beginArray()
                            while (reader.hasNext()) {
                                subCount++
                                reader.skipValue()
                            }
                            reader.endArray()
                        }
                        token == JsonReader.Token.BEGIN_OBJECT && expectedFormat == BackupOutputFormat.JSON && key != "info" -> {
                            universalCount++
                            reader.beginObject()
                            while (reader.hasNext()) {
                                reader.nextName()
                                subCount++
                                reader.skipValue()
                            }
                            reader.endObject()
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (reader.peek() != JsonReader.Token.END_DOCUMENT) {
                    errors.add("Trailing unexpected tokens after JSON root.")
                }
            }
        } catch (e: Exception) {
            errors.add("Output JSON failed validation: ${e.message ?: "malformed"}")
        }

        if (expectedFormat == BackupOutputFormat.IBACKUP) {
            if (!hasBackup) errors.add("Missing required 'backup' object in iBackup output.")
            if (manifestVersion != 2) warnings.add("iBackup manifest_version is ${manifestVersion ?: "missing"}.")
        }

        return BackupOutputValidationReport(
            isValid = errors.isEmpty(),
            format = expectedFormat,
            byteSize = byteSize,
            universalFlagCount = universalCount,
            subFlagCount = subCount,
            hasQeOverrides = hasQe,
            hasBackupObject = hasBackup,
            manifestVersion = manifestVersion,
            errors = errors,
            warnings = warnings
        )
    }

    fun filterPreviewEntries(
        entries: List<BackupMergePreviewEntry>,
        filter: BackupMergePreviewFilterState
    ): List<BackupMergePreviewEntry> {
        val q = filter.searchQuery.trim().lowercase(Locale.ROOT)
        val uq = filter.universalFilter.trim().lowercase(Locale.ROOT)
        val sq = filter.subFlagFilter.trim().lowercase(Locale.ROOT)
        return entries.filter { entry ->
            if (filter.selectedCategory != null && entry.category != filter.selectedCategory) return@filter false
            if (filter.selectedSourceFileName != null && !entry.sourceFileNames.contains(filter.selectedSourceFileName)) return@filter false
            if (filter.statusFilter != null && entry.status != filter.statusFilter) return@filter false
            if (filter.conflictsOnly && entry.conflictSubCount == 0 && entry.status != BackupMergePreviewStatus.CONFLICTING) return@filter false
            if (uq.isNotEmpty() && !entry.name.lowercase(Locale.ROOT).contains(uq) && !entry.code.contains(uq)) return@filter false
            if (sq.isNotEmpty() && entry.subFlags.none { it.name.lowercase(Locale.ROOT).contains(sq) || it.code.contains(sq) }) return@filter false
            if (filter.stateFilter == BackupStateFilter.ENABLED_ONLY && entry.subFlags.none { it.isEnabledBool == true }) return@filter false
            if (filter.stateFilter == BackupStateFilter.DISABLED_ONLY && entry.subFlags.none { it.isEnabledBool == false }) return@filter false
            if (q.isNotEmpty()) {
                val hit = entry.name.lowercase(Locale.ROOT).contains(q) ||
                    entry.code.contains(q) ||
                    entry.category.lowercase(Locale.ROOT).contains(q) ||
                    entry.subFlags.any { it.name.lowercase(Locale.ROOT).contains(q) || it.code.contains(q) || it.displayValue.lowercase(Locale.ROOT).contains(q) }
                if (!hit) return@filter false
            }
            true
        }
    }

    fun formatMergeSummaryText(result: BackupMergeResult, format: BackupOutputFormat): String {
        val s = result.stats
        return buildString {
            appendLine("=== MetaTools Backup Merge Summary ===")
            appendLine("Output Format: ${format.label} (.${format.extension})")
            appendLine("Input Files: ${s.validInputFiles}/${s.totalInputFiles} valid")
            appendLine("Universal Flags: ${s.uniqueUniversal} unique (${s.totalUniversalFound} found, ${s.newUniversal} new, ${s.duplicateUniversal} duplicate)")
            appendLine("SubFlags: ${s.uniqueSubFlags} unique (${s.totalSubFlagsFound} found, ${s.newSubFlags} new, ${s.duplicateSubFlags} duplicate)")
            appendLine("Conflicts: ${s.totalConflicts} total (${s.autoResolvedConflicts} auto-resolved, ${s.unresolvedConflicts} unresolved)")
            appendLine("Unchanged: ${s.unchangedSettings} | Excluded: ${s.excludedEntries}")
            appendLine("_qe_overrides_ preserved: ${if (s.hasQeOverrides) "Yes" else "No"} | Extra sections: ${s.preservedExtraKeys}")
            if (s.categorySummaries.isNotEmpty()) {
                appendLine()
                appendLine("Category Breakdown:")
                s.categorySummaries.forEach { c ->
                    appendLine("- ${c.category}: ${c.totalFlags} total (${c.newFlags} new, ${c.updatedFlags} updated, ${c.conflictFlags} conflicts, ${c.excludedFlags} excluded)")
                }
            }
            if (s.fileContributions.isNotEmpty()) {
                appendLine()
                appendLine("File Contributions:")
                s.fileContributions.forEach { fc ->
                    appendLine("- ${fc.fileName} [${fc.format.badge}]: ${fc.universalContributed} universal, ${fc.subFlagsContributed} subflags, ${fc.conflictsInvolved} conflicts")
                }
            }
        }.trimEnd()
    }

    fun buildSafeOutputFileName(baseName: String, format: BackupOutputFormat): String {
        val clean = baseName.trim()
            .removeSuffix(".json")
            .removeSuffix(".ibackup")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "Askxtylishh_Merged_Backup" }
        return "$clean.${format.extension}"
    }
}
