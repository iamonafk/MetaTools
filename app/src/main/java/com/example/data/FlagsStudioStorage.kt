package com.example.data

import android.content.Context
import com.example.model.*
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import okio.Buffer
import okio.buffer
import okio.sink
import okio.source
import java.io.File

/**
 * Atomic, memory-efficient persistence layer for Flags Studio metadata, working drafts,
 * history, snapshots, filter presets, selection groups, and favorites.
 */
object FlagsStudioStorage {

    private const val DIR = "flags_studio"
    private const val META_FILE = "studio_meta.json"
    private const val DRAFT_FILE = "working_draft.json"
    private const val HISTORY_FILE = "history.json"
    private const val SNAPSHOTS_FILE = "snapshots.json"
    private const val PROVENANCE_FILE = "backup_provenance.json"
    private const val ENVELOPE_FILE = "preserved_envelope.json"
    private val ioLock = Any()

    private fun rootDir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    private fun writeAtomic(target: File, writeBlock: (JsonWriter) -> Unit) {
        synchronized(ioLock) {
            val tmp = File(target.parentFile, "${target.name}.${java.util.UUID.randomUUID()}.tmp")
            tmp.sink().buffer().use { sink ->
                val writer = JsonWriter.of(sink)
                writer.indent = "  "
                writeBlock(writer)
                writer.flush()
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun builtInFilterPresets(): List<FlagsFilterPreset> = listOf(
        FlagsFilterPreset(id = "bp_enabled", name = "Enabled Only", isBuiltIn = true, filterMode = FlagsFilterMode.ENABLED),
        FlagsFilterPreset(id = "bp_disabled", name = "Disabled Only", isBuiltIn = true, filterMode = FlagsFilterMode.DISABLED),
        FlagsFilterPreset(id = "bp_modified", name = "Modified Only", isBuiltIn = true, filterMode = FlagsFilterMode.MODIFIED),
        FlagsFilterPreset(id = "bp_favorites", name = "Favorites Only", isBuiltIn = true, filterMode = FlagsFilterMode.FAVORITES),
        FlagsFilterPreset(id = "bp_recent", name = "Recently Modified", isBuiltIn = true, searchScope = FlagsSearchScope.RECENTLY_MODIFIED, sortMode = FlagsSortMode.RECENTLY_MODIFIED_DESC),
        FlagsFilterPreset(id = "bp_new", name = "New Flags", isBuiltIn = true, filterMode = FlagsFilterMode.NEW),
        FlagsFilterPreset(id = "bp_removed", name = "Removed Flags", isBuiltIn = true, filterMode = FlagsFilterMode.REMOVED),
        FlagsFilterPreset(id = "bp_updated", name = "Updated Flags", isBuiltIn = true, filterMode = FlagsFilterMode.UPDATED),
        FlagsFilterPreset(id = "bp_invalid", name = "Invalid Flags", isBuiltIn = true, filterMode = FlagsFilterMode.INVALID),
        FlagsFilterPreset(id = "bp_bool", name = "Boolean Params", isBuiltIn = true, filterMode = FlagsFilterMode.TYPE_BOOLEAN),
        FlagsFilterPreset(id = "bp_string", name = "String Params", isBuiltIn = true, filterMode = FlagsFilterMode.TYPE_STRING),
        FlagsFilterPreset(id = "bp_int", name = "Numeric (Int)", isBuiltIn = true, filterMode = FlagsFilterMode.TYPE_INTEGER)
    )

    data class StudioPersistedMeta(
        val preferences: FlagsStudioPreferences = FlagsStudioPreferences(),
        val favoriteUniversalCodes: Set<String> = emptySet(),
        val favoriteSubKeys: Set<String> = emptySet(),
        val pinnedCodes: Set<String> = emptySet(),
        val favoriteLabels: Map<String, String> = emptyMap(),
        val favoriteNotes: Map<String, String> = emptyMap(),
        val categoryOverrides: Map<String, String> = emptyMap(),
        val recentlyViewedCodes: List<String> = emptyList(),
        val recentlyEnabledCodes: List<String> = emptyList(),
        val recentlyDisabledCodes: List<String> = emptyList(),
        val recentlyResetCodes: List<String> = emptyList(),
        val favoriteSearches: List<String> = emptyList(),
        val customPresets: List<FlagsFilterPreset> = emptyList(),
        val recentPresetIds: List<String> = emptyList(),
        val selectionGroups: List<FlagsSelectionGroup> = emptyList(),
        val savedHistoryFilterOp: String? = null
    )

    fun saveMeta(context: Context, meta: StudioPersistedMeta) {
        val file = File(rootDir(context), META_FILE)
        runCatching {
            writeAtomic(file) { w ->
                w.beginObject()
                w.name("preferences").beginObject()
                val p = meta.preferences
                w.name("cardDensity").value(p.cardDensity.name)
                w.name("showMetadataBadges").value(p.showMetadataBadges)
                w.name("showSubFlagCodes").value(p.showSubFlagCodes)
                w.name("showTimestamps").value(p.showTimestamps)
                w.name("confirmBulkOperations").value(p.confirmBulkOperations)
                w.name("confirmClearHistory").value(p.confirmClearHistory)
                w.name("confirmDestructiveImport").value(p.confirmDestructiveImport)
                w.name("autosaveEnabled").value(p.autosaveEnabled)
                w.name("rememberSearchPreferences").value(p.rememberSearchPreferences)
                w.name("rememberExpandedCards").value(p.rememberExpandedCards)
                w.name("blockExportOnValidationError").value(p.blockExportOnValidationError)
                w.name("lastOpenedCategory").value(p.lastOpenedCategory)
                w.name("customCategoryOrder").beginArray()
                p.customCategoryOrder.forEach { w.value(it) }
                w.endArray()
                w.endObject()

                fun writeStrArray(name: String, col: Collection<String>) {
                    w.name(name).beginArray()
                    col.forEach { w.value(it) }
                    w.endArray()
                }
                fun writeStrMap(name: String, map: Map<String, String>) {
                    w.name(name).beginObject()
                    map.forEach { (k, v) -> w.name(k).value(v) }
                    w.endObject()
                }

                writeStrArray("favoriteUniversalCodes", meta.favoriteUniversalCodes)
                writeStrArray("favoriteSubKeys", meta.favoriteSubKeys)
                writeStrArray("pinnedCodes", meta.pinnedCodes)
                writeStrMap("favoriteLabels", meta.favoriteLabels)
                writeStrMap("favoriteNotes", meta.favoriteNotes)
                writeStrMap("categoryOverrides", meta.categoryOverrides)
                writeStrArray("recentlyViewedCodes", meta.recentlyViewedCodes)
                writeStrArray("recentlyEnabledCodes", meta.recentlyEnabledCodes)
                writeStrArray("recentlyDisabledCodes", meta.recentlyDisabledCodes)
                writeStrArray("recentlyResetCodes", meta.recentlyResetCodes)
                writeStrArray("favoriteSearches", meta.favoriteSearches)
                writeStrArray("recentPresetIds", meta.recentPresetIds)
                w.name("savedHistoryFilterOp").value(meta.savedHistoryFilterOp)

                w.name("customPresets").beginArray()
                meta.customPresets.forEach { fp ->
                    w.beginObject()
                    w.name("id").value(fp.id)
                    w.name("name").value(fp.name)
                    w.name("isFavorite").value(fp.isFavorite)
                    w.name("searchQuery").value(fp.searchQuery)
                    w.name("searchMode").value(fp.searchMode.name)
                    w.name("searchScope").value(fp.searchScope.name)
                    w.name("filterMode").value(fp.filterMode.name)
                    w.name("sortMode").value(fp.sortMode.name)
                    w.name("categoryFilter").value(fp.categoryFilter)
                    w.name("createdAt").value(fp.createdAt)
                    w.endObject()
                }
                w.endArray()

                w.name("selectionGroups").beginArray()
                meta.selectionGroups.forEach { sg ->
                    w.beginObject()
                    w.name("id").value(sg.id)
                    w.name("name").value(sg.name)
                    w.name("isFavorite").value(sg.isFavorite)
                    w.name("createdAt").value(sg.createdAt)
                    writeStrArray("universalCodes", sg.universalCodes)
                    writeStrArray("subFlagKeys", sg.subFlagKeys)
                    w.endObject()
                }
                w.endArray()

                w.endObject()
            }
        }
    }

    fun loadMeta(context: Context): StudioPersistedMeta = synchronized(ioLock) {
        val file = File(rootDir(context), META_FILE)
        if (!file.exists()) return@synchronized StudioPersistedMeta()
        return@synchronized runCatching {
            file.source().buffer().use { src ->
                val r = JsonReader.of(src)
                r.isLenient = true
                var prefs = FlagsStudioPreferences()
                val favU = LinkedHashSet<String>()
                val favS = LinkedHashSet<String>()
                val pinned = LinkedHashSet<String>()
                val labels = LinkedHashMap<String, String>()
                val notes = LinkedHashMap<String, String>()
                val catOv = LinkedHashMap<String, String>()
                val recView = ArrayList<String>()
                val recEn = ArrayList<String>()
                val recDis = ArrayList<String>()
                val recRes = ArrayList<String>()
                val favSearches = ArrayList<String>()
                val recPresets = ArrayList<String>()
                var savedHistOp: String? = null
                val customPresets = ArrayList<FlagsFilterPreset>()
                val selGroups = ArrayList<FlagsSelectionGroup>()

                fun readStrArray(dest: MutableCollection<String>) {
                    r.beginArray()
                    while (r.hasNext()) {
                        if (r.peek() == JsonReader.Token.STRING) dest.add(r.nextString()) else r.skipValue()
                    }
                    r.endArray()
                }
                fun readStrMap(dest: MutableMap<String, String>) {
                    r.beginObject()
                    while (r.hasNext()) {
                        val k = r.nextName()
                        if (r.peek() == JsonReader.Token.STRING) dest[k] = r.nextString() else r.skipValue()
                    }
                    r.endObject()
                }

                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "preferences" -> {
                            var density = FlagCardDensity.COMFORTABLE
                            var showMeta = true
                            var showCodes = true
                            var showTs = true
                            var confBulk = true
                            var confHist = true
                            var confImp = true
                            var autoSave = true
                            var remSearch = true
                            var remExp = true
                            var blockExp = true
                            var lastCat: String? = null
                            val customCatOrd = ArrayList<String>()
                            r.beginObject()
                            while (r.hasNext()) {
                                when (r.nextName()) {
                                    "cardDensity" -> density = runCatching { FlagCardDensity.valueOf(r.nextString()) }.getOrDefault(FlagCardDensity.COMFORTABLE)
                                    "showMetadataBadges" -> showMeta = r.nextBoolean()
                                    "showSubFlagCodes" -> showCodes = r.nextBoolean()
                                    "showTimestamps" -> showTs = r.nextBoolean()
                                    "confirmBulkOperations" -> confBulk = r.nextBoolean()
                                    "confirmClearHistory" -> confHist = r.nextBoolean()
                                    "confirmDestructiveImport" -> confImp = r.nextBoolean()
                                    "autosaveEnabled" -> autoSave = r.nextBoolean()
                                    "rememberSearchPreferences" -> remSearch = r.nextBoolean()
                                    "rememberExpandedCards" -> remExp = r.nextBoolean()
                                    "blockExportOnValidationError" -> blockExp = r.nextBoolean()
                                    "lastOpenedCategory" -> lastCat = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                                    "customCategoryOrder" -> readStrArray(customCatOrd)
                                    else -> r.skipValue()
                                }
                            }
                            r.endObject()
                            prefs = FlagsStudioPreferences(
                                cardDensity = density,
                                showMetadataBadges = showMeta,
                                showSubFlagCodes = showCodes,
                                showTimestamps = showTs,
                                confirmBulkOperations = confBulk,
                                confirmClearHistory = confHist,
                                confirmDestructiveImport = confImp,
                                autosaveEnabled = autoSave,
                                rememberSearchPreferences = remSearch,
                                rememberExpandedCards = remExp,
                                blockExportOnValidationError = blockExp,
                                customCategoryOrder = customCatOrd,
                                lastOpenedCategory = lastCat
                            )
                        }
                        "favoriteUniversalCodes" -> readStrArray(favU)
                        "favoriteSubKeys" -> readStrArray(favS)
                        "pinnedCodes" -> readStrArray(pinned)
                        "favoriteLabels" -> readStrMap(labels)
                        "favoriteNotes" -> readStrMap(notes)
                        "categoryOverrides" -> readStrMap(catOv)
                        "recentlyViewedCodes" -> readStrArray(recView)
                        "recentlyEnabledCodes" -> readStrArray(recEn)
                        "recentlyDisabledCodes" -> readStrArray(recDis)
                        "recentlyResetCodes" -> readStrArray(recRes)
                        "favoriteSearches" -> readStrArray(favSearches)
                        "recentPresetIds" -> readStrArray(recPresets)
                        "savedHistoryFilterOp" -> savedHistOp = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                        "customPresets" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                var id = ""
                                var name = ""
                                var isFav = false
                                var q = ""
                                var sMode = FlagsSearchMode.GLOBAL
                                var sScope = FlagsSearchScope.ALL_FLAGS
                                var fMode = FlagsFilterMode.ALL
                                var sort = FlagsSortMode.DEFAULT_MAPPING
                                var catF: String? = null
                                var cAt = System.currentTimeMillis()
                                r.beginObject()
                                while (r.hasNext()) {
                                    when (r.nextName()) {
                                        "id" -> id = r.nextString()
                                        "name" -> name = r.nextString()
                                        "isFavorite" -> isFav = r.nextBoolean()
                                        "searchQuery" -> q = r.nextString()
                                        "searchMode" -> sMode = runCatching { FlagsSearchMode.valueOf(r.nextString()) }.getOrDefault(FlagsSearchMode.GLOBAL)
                                        "searchScope" -> sScope = runCatching { FlagsSearchScope.valueOf(r.nextString()) }.getOrDefault(FlagsSearchScope.ALL_FLAGS)
                                        "filterMode" -> fMode = runCatching { FlagsFilterMode.valueOf(r.nextString()) }.getOrDefault(FlagsFilterMode.ALL)
                                        "sortMode" -> sort = runCatching { FlagsSortMode.valueOf(r.nextString()) }.getOrDefault(FlagsSortMode.DEFAULT_MAPPING)
                                        "categoryFilter" -> catF = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                                        "createdAt" -> cAt = r.nextLong()
                                        else -> r.skipValue()
                                    }
                                }
                                r.endObject()
                                if (name.isNotBlank()) {
                                    customPresets.add(FlagsFilterPreset(id, name, false, isFav, q, sMode, sScope, fMode, sort, catF, cAt))
                                }
                            }
                            r.endArray()
                        }
                        "selectionGroups" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                var id = ""
                                var name = ""
                                var isFav = false
                                var cAt = System.currentTimeMillis()
                                val uSet = LinkedHashSet<String>()
                                val sSet = LinkedHashSet<String>()
                                r.beginObject()
                                while (r.hasNext()) {
                                    when (r.nextName()) {
                                        "id" -> id = r.nextString()
                                        "name" -> name = r.nextString()
                                        "isFavorite" -> isFav = r.nextBoolean()
                                        "createdAt" -> cAt = r.nextLong()
                                        "universalCodes" -> readStrArray(uSet)
                                        "subFlagKeys" -> readStrArray(sSet)
                                        else -> r.skipValue()
                                    }
                                }
                                r.endObject()
                                if (name.isNotBlank()) {
                                    selGroups.add(FlagsSelectionGroup(id, name, isFav, uSet, sSet, cAt))
                                }
                            }
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                StudioPersistedMeta(
                    preferences = prefs,
                    favoriteUniversalCodes = favU,
                    favoriteSubKeys = favS,
                    pinnedCodes = pinned,
                    favoriteLabels = labels,
                    favoriteNotes = notes,
                    categoryOverrides = catOv,
                    recentlyViewedCodes = recView,
                    recentlyEnabledCodes = recEn,
                    recentlyDisabledCodes = recDis,
                    recentlyResetCodes = recRes,
                    favoriteSearches = favSearches,
                    customPresets = customPresets,
                    recentPresetIds = recPresets,
                    selectionGroups = selGroups,
                    savedHistoryFilterOp = savedHistOp
                )
            }
        }.getOrDefault(StudioPersistedMeta())
    }

    fun saveWorkingDraft(
        context: Context,
        baseline: Map<String, Map<String, BaselineSubParam>>,
        edits: Map<String, WorkingSubEdit>,
        sourceLabel: String?
    ) {
        val file = File(rootDir(context), DRAFT_FILE)
        runCatching {
            writeAtomic(file) { w ->
                w.beginObject()
                w.name("sourceLabel").value(sourceLabel)
                w.name("savedAt").value(System.currentTimeMillis())

                w.name("baseline").beginObject()
                baseline.forEach { (uCode, subs) ->
                    w.name(uCode).beginArray()
                    subs.values.forEach { p ->
                        w.beginObject()
                        w.name("subCode").value(p.subCode)
                        w.name("subName").value(p.subName)
                        w.name("type").value(p.value.type.name)
                        w.name("rawText").value(p.value.rawText)
                        w.name("rawKeyPrefix").value(p.rawKeyPrefix)
                        w.name("isUnknownSub").value(p.isUnknownSub)
                        w.endObject()
                    }
                    w.endArray()
                }
                w.endObject()

                w.name("edits").beginArray()
                edits.values.forEach { e ->
                    w.beginObject()
                    w.name("universalCode").value(e.universalCode)
                    w.name("universalName").value(e.universalName)
                    w.name("subCode").value(e.subCode)
                    w.name("subName").value(e.subName)
                    w.name("category").value(e.category)
                    w.name("type").value(e.currentValue?.type?.name ?: StudioParamDataType.UNSET.name)
                    w.name("rawText").value(e.currentValue?.rawText ?: "")
                    w.name("firstModifiedAt").value(e.firstModifiedAt)
                    w.name("lastModifiedAt").value(e.lastModifiedAt)
                    w.name("modificationCount").value(e.modificationCount)
                    w.name("lastModifiedSummary").value(e.lastModifiedSummary)
                    w.endObject()
                }
                w.endArray()
                w.endObject()
            }
        }
    }

    data class LoadedDraft(
        val sourceLabel: String?,
        val savedAt: Long,
        val baseline: Map<String, Map<String, BaselineSubParam>>,
        val edits: Map<String, WorkingSubEdit>
    )

    fun loadWorkingDraft(context: Context): LoadedDraft? = synchronized(ioLock) {
        val file = File(rootDir(context), DRAFT_FILE)
        if (!file.exists()) return@synchronized null
        return@synchronized runCatching {
            file.source().buffer().use { src ->
                val r = JsonReader.of(src)
                r.isLenient = true
                var srcLabel: String? = null
                var savedAt = 0L
                val baseline = LinkedHashMap<String, MutableMap<String, BaselineSubParam>>()
                val edits = LinkedHashMap<String, WorkingSubEdit>()

                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "sourceLabel" -> srcLabel = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                        "savedAt" -> savedAt = r.nextLong()
                        "baseline" -> {
                            r.beginObject()
                            while (r.hasNext()) {
                                val uCode = r.nextName()
                                val subMap = LinkedHashMap<String, BaselineSubParam>()
                                r.beginArray()
                                while (r.hasNext()) {
                                    var sCode = ""
                                    var sName = ""
                                    var type = StudioParamDataType.UNSET
                                    var raw = ""
                                    var prefix = ""
                                    var unk = false
                                    r.beginObject()
                                    while (r.hasNext()) {
                                        when (r.nextName()) {
                                            "subCode" -> sCode = r.nextString()
                                            "subName" -> sName = r.nextString()
                                            "type" -> type = runCatching { StudioParamDataType.valueOf(r.nextString()) }.getOrDefault(StudioParamDataType.STRING)
                                            "rawText" -> raw = r.nextString()
                                            "rawKeyPrefix" -> prefix = r.nextString()
                                            "isUnknownSub" -> unk = r.nextBoolean()
                                            else -> r.skipValue()
                                        }
                                    }
                                    r.endObject()
                                    val valObj = FlagsStudioEngine.validateTypedInput(type, raw).first ?: FlagParamValue(type, raw)
                                    subMap[sCode] = BaselineSubParam(sCode, sName, valObj, prefix.ifBlank { sCode }, isUnknownSub = unk)
                                }
                                r.endArray()
                                baseline[uCode] = subMap
                            }
                            r.endObject()
                        }
                        "edits" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                var uCode = ""
                                var uName = ""
                                var sCode = ""
                                var sName = ""
                                var cat = "Other"
                                var type = StudioParamDataType.UNSET
                                var raw = ""
                                var fAt = 0L
                                var lAt = 0L
                                var cnt = 1
                                var summary = ""
                                r.beginObject()
                                while (r.hasNext()) {
                                    when (r.nextName()) {
                                        "universalCode" -> uCode = r.nextString()
                                        "universalName" -> uName = r.nextString()
                                        "subCode" -> sCode = r.nextString()
                                        "subName" -> sName = r.nextString()
                                        "category" -> cat = r.nextString()
                                        "type" -> type = runCatching { StudioParamDataType.valueOf(r.nextString()) }.getOrDefault(StudioParamDataType.STRING)
                                        "rawText" -> raw = r.nextString()
                                        "firstModifiedAt" -> fAt = r.nextLong()
                                        "lastModifiedAt" -> lAt = r.nextLong()
                                        "modificationCount" -> cnt = r.nextInt()
                                        "lastModifiedSummary" -> summary = r.nextString()
                                        else -> r.skipValue()
                                    }
                                }
                                r.endObject()
                                val valObj = if (type == StudioParamDataType.UNSET) null else FlagsStudioEngine.validateTypedInput(type, raw).first ?: FlagParamValue(type, raw)
                                edits[FlagsStudioEngine.compositeKey(uCode, sCode)] = WorkingSubEdit(
                                    uCode, uName, sCode, sName, cat, valObj, fAt, lAt, cnt, summary
                                )
                            }
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                LoadedDraft(srcLabel, savedAt, baseline, edits)
            }
        }.getOrNull()
    }

    fun saveHistory(context: Context, entries: List<FlagsHistoryEntry>) {
        val file = File(rootDir(context), HISTORY_FILE)
        runCatching {
            writeAtomic(file) { w ->
                w.beginArray()
                entries.take(500).forEach { e ->
                    w.beginObject()
                    w.name("id").value(e.id)
                    w.name("timestamp").value(e.timestamp)
                    w.name("universalCode").value(e.universalCode)
                    w.name("universalName").value(e.universalName)
                    w.name("subCode").value(e.subCode)
                    w.name("subName").value(e.subName)
                    w.name("category").value(e.category)
                    w.name("operation").value(e.operation.name)
                    w.name("previousValueSummary").value(e.previousValueSummary)
                    w.name("newValueSummary").value(e.newValueSummary)
                    w.name("sourceLabel").value(e.sourceLabel)
                    w.name("isUndone").value(e.isUndone)
                    w.endObject()
                }
                w.endArray()
            }
        }
    }

    fun loadHistory(context: Context): List<FlagsHistoryEntry> = synchronized(ioLock) {
        val file = File(rootDir(context), HISTORY_FILE)
        if (!file.exists()) return@synchronized emptyList()
        return@synchronized runCatching {
            file.source().buffer().use { src ->
                val r = JsonReader.of(src)
                r.isLenient = true
                val list = ArrayList<FlagsHistoryEntry>()
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""
                    var ts = 0L
                    var uCode = ""
                    var uName = ""
                    var sCode: String? = null
                    var sName: String? = null
                    var cat = "Other"
                    var op = FlagsHistoryOperation.EDIT_VALUE
                    var prev = ""
                    var next = ""
                    var srcLbl = "Manual"
                    var undone = false
                    r.beginObject()
                    while (r.hasNext()) {
                        when (r.nextName()) {
                            "id" -> id = r.nextString()
                            "timestamp" -> ts = r.nextLong()
                            "universalCode" -> uCode = r.nextString()
                            "universalName" -> uName = r.nextString()
                            "subCode" -> sCode = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                            "subName" -> sName = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                            "category" -> cat = r.nextString()
                            "operation" -> op = runCatching { FlagsHistoryOperation.valueOf(r.nextString()) }.getOrDefault(FlagsHistoryOperation.EDIT_VALUE)
                            "previousValueSummary" -> prev = r.nextString()
                            "newValueSummary" -> next = r.nextString()
                            "sourceLabel" -> srcLbl = r.nextString()
                            "isUndone" -> undone = r.nextBoolean()
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                    list.add(FlagsHistoryEntry(id, ts, uCode, uName, sCode, sName, cat, op, prev, next, srcLbl, null, undone))
                }
                r.endArray()
                list
            }
        }.getOrDefault(emptyList())
    }

    fun saveSnapshots(context: Context, snapshots: List<FlagsSnapshotRecord>) {
        val file = File(rootDir(context), SNAPSHOTS_FILE)
        runCatching {
            writeAtomic(file) { w ->
                w.beginArray()
                snapshots.take(25).forEach { s ->
                    w.beginObject()
                    w.name("id").value(s.id)
                    w.name("label").value(s.label)
                    w.name("timestamp").value(s.timestamp)
                    w.name("isAutoCheckpoint").value(s.isAutoCheckpoint)
                    w.name("modifiedCount").value(s.modifiedCount)
                    w.name("edits").beginArray()
                    s.edits.values.forEach { e ->
                        w.beginObject()
                        w.name("universalCode").value(e.universalCode)
                        w.name("universalName").value(e.universalName)
                        w.name("subCode").value(e.subCode)
                        w.name("subName").value(e.subName)
                        w.name("category").value(e.category)
                        w.name("type").value(e.currentValue?.type?.name ?: StudioParamDataType.UNSET.name)
                        w.name("rawText").value(e.currentValue?.rawText ?: "")
                        w.name("firstModifiedAt").value(e.firstModifiedAt)
                        w.name("lastModifiedAt").value(e.lastModifiedAt)
                        w.name("modificationCount").value(e.modificationCount)
                        w.name("lastModifiedSummary").value(e.lastModifiedSummary)
                        w.endObject()
                    }
                    w.endArray()
                    w.endObject()
                }
                w.endArray()
            }
        }
    }

    fun loadSnapshots(context: Context): List<FlagsSnapshotRecord> = synchronized(ioLock) {
        val file = File(rootDir(context), SNAPSHOTS_FILE)
        if (!file.exists()) return@synchronized emptyList()
        return@synchronized runCatching {
            file.source().buffer().use { src ->
                val r = JsonReader.of(src)
                r.isLenient = true
                val list = ArrayList<FlagsSnapshotRecord>()
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""
                    var label = ""
                    var ts = 0L
                    var auto = false
                    var modCnt = 0
                    val edits = LinkedHashMap<String, WorkingSubEdit>()
                    r.beginObject()
                    while (r.hasNext()) {
                        when (r.nextName()) {
                            "id" -> id = r.nextString()
                            "label" -> label = r.nextString()
                            "timestamp" -> ts = r.nextLong()
                            "isAutoCheckpoint" -> auto = r.nextBoolean()
                            "modifiedCount" -> modCnt = r.nextInt()
                            "edits" -> {
                                r.beginArray()
                                while (r.hasNext()) {
                                    var uCode = ""
                                    var uName = ""
                                    var sCode = ""
                                    var sName = ""
                                    var cat = "Other"
                                    var type = StudioParamDataType.UNSET
                                    var raw = ""
                                    var fAt = 0L
                                    var lAt = 0L
                                    var cnt = 1
                                    var summary = ""
                                    r.beginObject()
                                    while (r.hasNext()) {
                                        when (r.nextName()) {
                                            "universalCode" -> uCode = r.nextString()
                                            "universalName" -> uName = r.nextString()
                                            "subCode" -> sCode = r.nextString()
                                            "subName" -> sName = r.nextString()
                                            "category" -> cat = r.nextString()
                                            "type" -> type = runCatching { StudioParamDataType.valueOf(r.nextString()) }.getOrDefault(StudioParamDataType.STRING)
                                            "rawText" -> raw = r.nextString()
                                            "firstModifiedAt" -> fAt = r.nextLong()
                                            "lastModifiedAt" -> lAt = r.nextLong()
                                            "modificationCount" -> cnt = r.nextInt()
                                            "lastModifiedSummary" -> summary = r.nextString()
                                            else -> r.skipValue()
                                        }
                                    }
                                    r.endObject()
                                    val valObj = if (type == StudioParamDataType.UNSET) null else FlagsStudioEngine.validateTypedInput(type, raw).first ?: FlagParamValue(type, raw)
                                    edits[FlagsStudioEngine.compositeKey(uCode, sCode)] = WorkingSubEdit(
                                        uCode, uName, sCode, sName, cat, valObj, fAt, lAt, cnt, summary
                                    )
                                }
                                r.endArray()
                            }
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                    list.add(FlagsSnapshotRecord(id, label, ts, auto, modCnt, edits))
                }
                r.endArray()
                list
            }
        }.getOrDefault(emptyList())
    }

    fun exportFilterPresetJson(preset: FlagsFilterPreset): String {
        val buf = Buffer()
        val w = JsonWriter.of(buf).apply { indent = "  " }
        w.beginObject()
        w.name("metatools_filter_preset").value(true)
        w.name("name").value(preset.name)
        w.name("searchQuery").value(preset.searchQuery)
        w.name("searchMode").value(preset.searchMode.name)
        w.name("searchScope").value(preset.searchScope.name)
        w.name("filterMode").value(preset.filterMode.name)
        w.name("sortMode").value(preset.sortMode.name)
        w.name("categoryFilter").value(preset.categoryFilter)
        w.endObject()
        return buf.readUtf8()
    }

    fun importFilterPresetJson(rawJson: String): FlagsFilterPreset? = runCatching {
        val r = JsonReader.of(Buffer().writeUtf8(rawJson))
        r.isLenient = true
        var name = ""
        var q = ""
        var sMode = FlagsSearchMode.GLOBAL
        var sScope = FlagsSearchScope.ALL_FLAGS
        var fMode = FlagsFilterMode.ALL
        var sort = FlagsSortMode.DEFAULT_MAPPING
        var catF: String? = null
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "name" -> name = r.nextString()
                "searchQuery" -> q = r.nextString()
                "searchMode" -> sMode = runCatching { FlagsSearchMode.valueOf(r.nextString()) }.getOrDefault(FlagsSearchMode.GLOBAL)
                "searchScope" -> sScope = runCatching { FlagsSearchScope.valueOf(r.nextString()) }.getOrDefault(FlagsSearchScope.ALL_FLAGS)
                "filterMode" -> fMode = runCatching { FlagsFilterMode.valueOf(r.nextString()) }.getOrDefault(FlagsFilterMode.ALL)
                "sortMode" -> sort = runCatching { FlagsSortMode.valueOf(r.nextString()) }.getOrDefault(FlagsSortMode.DEFAULT_MAPPING)
                "categoryFilter" -> catF = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                else -> r.skipValue()
            }
        }
        r.endObject()
        if (name.isBlank()) null
        else FlagsFilterPreset(name = name, searchQuery = q, searchMode = sMode, searchScope = sScope, filterMode = fMode, sortMode = sort, categoryFilter = catF)
    }.getOrNull()

    data class PersistedBackupProvenanceState(
        val subProvenance: Map<String, BackupProvenanceRecord> = emptyMap(),
        val universalProvenance: Map<String, BackupProvenanceRecord> = emptyMap(),
        val sessions: List<BackupImportSession> = emptyList()
    )

    private fun writeFlagParamVal(w: JsonWriter, name: String, value: FlagParamValue?) {
        if (value == null) {
            w.name(name).nullValue()
        } else {
            w.name(name).beginObject()
            w.name("type").value(value.type.name)
            w.name("rawText").value(value.rawText)
            w.endObject()
        }
    }

    private fun readFlagParamVal(r: JsonReader): FlagParamValue? {
        if (r.peek() == JsonReader.Token.NULL) {
            r.nextNull<Any?>()
            return null
        }
        var type = StudioParamDataType.UNSET
        var raw = ""
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "type" -> type = runCatching { StudioParamDataType.valueOf(r.nextString()) }.getOrDefault(StudioParamDataType.STRING)
                "rawText" -> raw = r.nextString()
                else -> r.skipValue()
            }
        }
        r.endObject()
        return if (type == StudioParamDataType.UNSET) null
        else FlagsStudioEngine.validateTypedInput(type, raw).first ?: FlagParamValue(type, raw)
    }

    private fun writeProvenanceRecord(w: JsonWriter, rec: BackupProvenanceRecord) {
        w.beginObject()
        w.name("key").value(rec.key)
        w.name("universalCode").value(rec.universalCode)
        w.name("subCode").value(rec.subCode)
        w.name("includedInBackup").value(rec.includedInBackup)
        w.name("enabledByBackup").value(rec.enabledByBackup)
        writeFlagParamVal(w, "originalPreImportValue", rec.originalPreImportValue)
        writeFlagParamVal(w, "importedBackupValue", rec.importedBackupValue)
        w.name("manuallyModifiedAfterImport").value(rec.manuallyModifiedAfterImport)
        w.name("lastModificationSource").value(rec.lastModificationSource.name)
        w.name("lastModificationTimestamp").value(rec.lastModificationTimestamp)
        w.name("importSessionId").value(rec.importSessionId)
        w.name("backupName").value(rec.backupName)
        w.name("backupFormat").value(rec.backupFormat.name)
        w.endObject()
    }

    private fun readProvenanceRecord(r: JsonReader): BackupProvenanceRecord {
        var key = ""
        var uCode = ""
        var sCode: String? = null
        var included = true
        var enabled = false
        var origVal: FlagParamValue? = null
        var impVal: FlagParamValue? = null
        var modAfter = false
        var src = FlagsModificationSource.BACKUP_IMPORT
        var ts = 0L
        var sessId = ""
        var bName = ""
        var bFmt = StudioConfigFormat.FLAT_JSON
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "key" -> key = r.nextString()
                "universalCode" -> uCode = r.nextString()
                "subCode" -> sCode = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                "includedInBackup" -> included = r.nextBoolean()
                "enabledByBackup" -> enabled = r.nextBoolean()
                "originalPreImportValue" -> origVal = readFlagParamVal(r)
                "importedBackupValue" -> impVal = readFlagParamVal(r)
                "manuallyModifiedAfterImport" -> modAfter = r.nextBoolean()
                "lastModificationSource" -> src = runCatching { FlagsModificationSource.valueOf(r.nextString()) }.getOrDefault(FlagsModificationSource.BACKUP_IMPORT)
                "lastModificationTimestamp" -> ts = r.nextLong()
                "importSessionId" -> sessId = r.nextString()
                "backupName" -> bName = r.nextString()
                "backupFormat" -> bFmt = runCatching { StudioConfigFormat.valueOf(r.nextString()) }.getOrDefault(StudioConfigFormat.FLAT_JSON)
                else -> r.skipValue()
            }
        }
        r.endObject()
        return BackupProvenanceRecord(
            key = key,
            universalCode = uCode,
            subCode = sCode,
            includedInBackup = included,
            enabledByBackup = enabled,
            originalPreImportValue = origVal,
            importedBackupValue = impVal,
            manuallyModifiedAfterImport = modAfter,
            lastModificationSource = src,
            lastModificationTimestamp = ts,
            importSessionId = sessId,
            backupName = bName,
            backupFormat = bFmt
        )
    }

    fun saveBackupProvenance(context: Context, state: PersistedBackupProvenanceState) {
        val file = File(rootDir(context), PROVENANCE_FILE)
        runCatching {
            writeAtomic(file) { w ->
                w.beginObject()
                w.name("subProvenance").beginArray()
                state.subProvenance.values.forEach { writeProvenanceRecord(w, it) }
                w.endArray()
                w.name("universalProvenance").beginArray()
                state.universalProvenance.values.forEach { writeProvenanceRecord(w, it) }
                w.endArray()
                w.name("sessions").beginArray()
                state.sessions.take(50).forEach { s ->
                    w.beginObject()
                    w.name("sessionId").value(s.sessionId)
                    w.name("backupName").value(s.backupName)
                    w.name("backupFormat").value(s.backupFormat.name)
                    w.name("importedAt").value(s.importedAt)
                    w.name("checksumSha256").value(s.checksumSha256)
                    w.name("mergeMode").value(s.mergeMode.name)
                    w.name("enabledUniversalCount").value(s.enabledUniversalCount)
                    w.name("enabledSubFlagCount").value(s.enabledSubFlagCount)
                    w.name("disabledUniversalCount").value(s.disabledUniversalCount)
                    w.name("disabledSubFlagCount").value(s.disabledSubFlagCount)
                    w.name("totalAppliedCount").value(s.totalAppliedCount)
                    w.name("unmatchedCount").value(s.unmatchedCount)
                    w.name("conflictCount").value(s.conflictCount)
                    w.endObject()
                }
                w.endArray()
                w.endObject()
            }
        }
    }

    fun loadBackupProvenance(context: Context): PersistedBackupProvenanceState = synchronized(ioLock) {
        val file = File(rootDir(context), PROVENANCE_FILE)
        if (!file.exists()) return@synchronized PersistedBackupProvenanceState()
        return@synchronized runCatching {
            file.source().buffer().use { src ->
                val r = JsonReader.of(src)
                r.isLenient = true
                val subMap = LinkedHashMap<String, BackupProvenanceRecord>()
                val uniMap = LinkedHashMap<String, BackupProvenanceRecord>()
                val sessions = ArrayList<BackupImportSession>()
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "subProvenance" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                val rec = readProvenanceRecord(r)
                                if (rec.key.isNotBlank()) subMap[rec.key] = rec
                            }
                            r.endArray()
                        }
                        "universalProvenance" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                val rec = readProvenanceRecord(r)
                                if (rec.key.isNotBlank()) uniMap[rec.key] = rec
                            }
                            r.endArray()
                        }
                        "sessions" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                var sId = ""
                                var bName = ""
                                var bFmt = StudioConfigFormat.FLAT_JSON
                                var impAt = 0L
                                var sha = ""
                                var mode = StudioImportMergeMode.MERGE_COMPATIBLE
                                var enU = 0
                                var enS = 0
                                var disU = 0
                                var disS = 0
                                var tot = 0
                                var unm = 0
                                var conf = 0
                                r.beginObject()
                                while (r.hasNext()) {
                                    when (r.nextName()) {
                                        "sessionId" -> sId = r.nextString()
                                        "backupName" -> bName = r.nextString()
                                        "backupFormat" -> bFmt = runCatching { StudioConfigFormat.valueOf(r.nextString()) }.getOrDefault(StudioConfigFormat.FLAT_JSON)
                                        "importedAt" -> impAt = r.nextLong()
                                        "checksumSha256" -> sha = r.nextString()
                                        "mergeMode" -> mode = runCatching { StudioImportMergeMode.valueOf(r.nextString()) }.getOrDefault(StudioImportMergeMode.MERGE_COMPATIBLE)
                                        "enabledUniversalCount" -> enU = r.nextInt()
                                        "enabledSubFlagCount" -> enS = r.nextInt()
                                        "disabledUniversalCount" -> disU = r.nextInt()
                                        "disabledSubFlagCount" -> disS = r.nextInt()
                                        "totalAppliedCount" -> tot = r.nextInt()
                                        "unmatchedCount" -> unm = r.nextInt()
                                        "conflictCount" -> conf = r.nextInt()
                                        else -> r.skipValue()
                                    }
                                }
                                r.endObject()
                                if (sId.isNotBlank()) {
                                    sessions.add(
                                        BackupImportSession(
                                            sessionId = sId,
                                            backupName = bName,
                                            backupFormat = bFmt,
                                            importedAt = impAt,
                                            checksumSha256 = sha,
                                            mergeMode = mode,
                                            enabledUniversalCount = enU,
                                            enabledSubFlagCount = enS,
                                            disabledUniversalCount = disU,
                                            disabledSubFlagCount = disS,
                                            totalAppliedCount = tot,
                                            unmatchedCount = unm,
                                            conflictCount = conf
                                        )
                                    )
                                }
                            }
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                PersistedBackupProvenanceState(subMap, uniMap, sessions)
            }
        }.getOrDefault(PersistedBackupProvenanceState())
    }

    fun savePreservedEnvelope(context: Context, envelope: PreservedBackupEnvelope) {
        val file = File(rootDir(context), ENVELOPE_FILE)
        runCatching {
            writeAtomic(file) { w ->
                w.beginObject()
                w.name("fileName").value(envelope.fileName)
                w.name("detectedFormat").value(envelope.detectedFormat.name)
                w.name("qeOverridesRaw").value(envelope.qeOverridesRaw)
                w.name("checksumSha256").value(envelope.checksumSha256)

                w.name("rawRootHeaderExtra").beginObject()
                envelope.rawRootHeaderExtra.forEach { (k, v) -> w.name(k).value(v) }
                w.endObject()

                w.name("rawBackupExtra").beginObject()
                envelope.rawBackupExtra.forEach { (k, v) -> w.name(k).value(v) }
                w.endObject()

                w.name("orderedUniversalKeys").beginArray()
                envelope.orderedUniversalKeys.forEach { w.value(it) }
                w.endArray()

                w.name("duplicateIdentifiers").beginArray()
                envelope.duplicateIdentifiers.forEach { w.value(it) }
                w.endArray()

                w.name("unmappedBackupFlags").beginArray()
                envelope.unmappedBackupFlags.forEach { u ->
                    w.beginObject()
                    w.name("code").value(u.code)
                    w.name("name").value(u.name)
                    w.name("category").value(u.category)
                    w.name("subFlags").beginArray()
                    u.subFlags.forEach { s ->
                        w.beginObject()
                        w.name("code").value(s.code)
                        w.name("name").value(s.name)
                        w.name("parentFlagCode").value(s.parentFlagCode)
                        w.name("parentFlagName").value(s.parentFlagName)
                        w.endObject()
                    }
                    w.endArray()
                    w.endObject()
                }
                w.endArray()

                w.name("unmappedBaselineParams").beginObject()
                envelope.unmappedBaselineParams.forEach { (uCode, subs) ->
                    w.name(uCode).beginArray()
                    subs.values.forEach { p ->
                        w.beginObject()
                        w.name("subCode").value(p.subCode)
                        w.name("subName").value(p.subName)
                        w.name("type").value(p.value.type.name)
                        w.name("rawText").value(p.value.rawText)
                        w.name("rawKeyPrefix").value(p.rawKeyPrefix)
                        w.name("isUnknownSub").value(p.isUnknownSub)
                        w.endObject()
                    }
                    w.endArray()
                }
                w.endObject()

                w.endObject()
            }
        }
    }

    fun loadPreservedEnvelope(context: Context): PreservedBackupEnvelope? = synchronized(ioLock) {
        val file = File(rootDir(context), ENVELOPE_FILE)
        if (!file.exists()) return@synchronized null
        return@synchronized runCatching {
            file.source().buffer().use { src ->
                val r = JsonReader.of(src)
                r.isLenient = true
                var fileName = ""
                var format = StudioConfigFormat.FLAT_JSON
                var qeRaw: String? = null
                var sha = ""
                val rootExtra = LinkedHashMap<String, String>()
                val backupExtra = LinkedHashMap<String, String>()
                val orderedKeys = ArrayList<String>()
                val dupIds = ArrayList<String>()
                val unmappedFlags = ArrayList<UniversalFlag>()
                val unmappedParams = LinkedHashMap<String, Map<String, BaselineSubParam>>()

                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "fileName" -> fileName = r.nextString()
                        "detectedFormat" -> format = runCatching { StudioConfigFormat.valueOf(r.nextString()) }.getOrDefault(StudioConfigFormat.FLAT_JSON)
                        "qeOverridesRaw" -> qeRaw = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); null } else r.nextString()
                        "checksumSha256" -> sha = r.nextString()
                        "rawRootHeaderExtra" -> {
                            r.beginObject()
                            while (r.hasNext()) {
                                val k = r.nextName()
                                rootExtra[k] = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); "null" } else r.nextString()
                            }
                            r.endObject()
                        }
                        "rawBackupExtra" -> {
                            r.beginObject()
                            while (r.hasNext()) {
                                val k = r.nextName()
                                backupExtra[k] = if (r.peek() == JsonReader.Token.NULL) { r.nextNull<Any?>(); "null" } else r.nextString()
                            }
                            r.endObject()
                        }
                        "orderedUniversalKeys" -> {
                            r.beginArray()
                            while (r.hasNext()) orderedKeys.add(r.nextString())
                            r.endArray()
                        }
                        "duplicateIdentifiers" -> {
                            r.beginArray()
                            while (r.hasNext()) dupIds.add(r.nextString())
                            r.endArray()
                        }
                        "unmappedBackupFlags" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                var code = ""
                                var name = ""
                                var cat = "Other"
                                val subs = ArrayList<SubFlag>()
                                r.beginObject()
                                while (r.hasNext()) {
                                    when (r.nextName()) {
                                        "code" -> code = r.nextString()
                                        "name" -> name = r.nextString()
                                        "category" -> cat = r.nextString()
                                        "subFlags" -> {
                                            r.beginArray()
                                            while (r.hasNext()) {
                                                var sc = ""
                                                var sn = ""
                                                var pc = ""
                                                var pn = ""
                                                r.beginObject()
                                                while (r.hasNext()) {
                                                    when (r.nextName()) {
                                                        "code" -> sc = r.nextString()
                                                        "name" -> sn = r.nextString()
                                                        "parentFlagCode" -> pc = r.nextString()
                                                        "parentFlagName" -> pn = r.nextString()
                                                        else -> r.skipValue()
                                                    }
                                                }
                                                r.endObject()
                                                subs.add(SubFlag(sc, sn, pc, pn, cat))
                                            }
                                            r.endArray()
                                        }
                                        else -> r.skipValue()
                                    }
                                }
                                r.endObject()
                                if (code.isNotBlank()) {
                                    val resolvedName = name.ifBlank { code }
                                    unmappedFlags.add(
                                        UniversalFlag(
                                            code = code,
                                            name = resolvedName,
                                            subFlags = subs,
                                            category = cat,
                                            originalEntry = "$code:$resolvedName"
                                        )
                                    )
                                }
                            }
                            r.endArray()
                        }
                        "unmappedBaselineParams" -> {
                            r.beginObject()
                            while (r.hasNext()) {
                                val uCode = r.nextName()
                                val map = LinkedHashMap<String, BaselineSubParam>()
                                r.beginArray()
                                while (r.hasNext()) {
                                    var sc = ""
                                    var sn = ""
                                    var type = StudioParamDataType.UNSET
                                    var raw = ""
                                    var prefix = ""
                                    var unk = false
                                    r.beginObject()
                                    while (r.hasNext()) {
                                        when (r.nextName()) {
                                            "subCode" -> sc = r.nextString()
                                            "subName" -> sn = r.nextString()
                                            "type" -> type = runCatching { StudioParamDataType.valueOf(r.nextString()) }.getOrDefault(StudioParamDataType.STRING)
                                            "rawText" -> raw = r.nextString()
                                            "rawKeyPrefix" -> prefix = r.nextString()
                                            "isUnknownSub" -> unk = r.nextBoolean()
                                            else -> r.skipValue()
                                        }
                                    }
                                    r.endObject()
                                    val valObj = FlagsStudioEngine.validateTypedInput(type, raw).first ?: FlagParamValue(type, raw)
                                    map[sc] = BaselineSubParam(sc, sn, valObj, prefix.ifBlank { sc }, isUnknownSub = unk)
                                }
                                r.endArray()
                                unmappedParams[uCode] = map
                            }
                            r.endObject()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                if (fileName.isBlank()) null else PreservedBackupEnvelope(
                    fileName = fileName,
                    detectedFormat = format,
                    rawRootHeaderExtra = rootExtra,
                    rawBackupExtra = backupExtra,
                    qeOverridesRaw = qeRaw,
                    unmappedBackupFlags = unmappedFlags,
                    unmappedBaselineParams = unmappedParams,
                    orderedUniversalKeys = orderedKeys,
                    duplicateIdentifiers = dupIds,
                    checksumSha256 = sha
                )
            }
        }.getOrNull()
    }
}
