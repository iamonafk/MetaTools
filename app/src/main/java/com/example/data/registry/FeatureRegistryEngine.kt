package com.example.data.registry

import android.content.Context
import com.example.data.devoptions.DevOptionsRegistry
import com.example.data.direct.DirectPreferencesRegistry
import com.example.data.theme.ThemeFeatureRegistry
import com.example.data.tools.AdvancedToolCatalog
import com.example.model.FeatureModuleId
import com.example.model.FeatureRecord
import com.example.model.FeatureRegistryPrefs
import com.example.model.FeatureRegistryQuickFilter
import com.example.model.FeatureRegistryStats
import com.example.model.FeatureStatus
import com.example.model.LinkedSubCatalogStats
import com.example.model.ModuleAuditSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Audit, search, filter, export, and local preference engine for the MetaTools
 * Central Feature Registry. Strictly counts unique feature IDs and never counts
 * duplicate IDs or linked sub-catalog items twice.
 */
object FeatureRegistryEngine {

    private const val PREFS_DIR = "feature_registry"
    private const val PREFS_FILE = "registry_prefs.json"
    private const val PREFS_BAK = "registry_prefs.json.bak"

    private val _prefsFlow = MutableStateFlow(FeatureRegistryPrefs())
    val prefsFlow: StateFlow<FeatureRegistryPrefs> = _prefsFlow.asStateFlow()

    @Volatile
    private var prefsLoaded = false

    fun computeStats(
        records: List<FeatureRecord> = FeatureRegistryCatalog.allRecords,
        includeLinkedSubCatalogs: Boolean = true
    ): FeatureRegistryStats {
        val idCounts = records.groupingBy { it.id }.eachCount()
        val duplicates = idCounts.filter { it.value > 1 }.keys.sorted()

        // Deduplicate by ID for honest counting (keep first occurrence)
        val uniqueRecords = LinkedHashMap<String, FeatureRecord>(records.size)
        for (r in records) {
            uniqueRecords.putIfAbsent(r.id, r)
        }
        val uniqueList = uniqueRecords.values.toList()

        val moduleSummaries = FeatureModuleId.entries.map { module ->
            val modRecords = uniqueList.filter { it.module == module }
            val tested = modRecords.count { it.status == FeatureStatus.TESTED }
            val impl = modRecords.count { it.status == FeatureStatus.IMPLEMENTED }
            val inDev = modRecords.count { it.status == FeatureStatus.IN_DEVELOPMENT }
            val planned = modRecords.count { it.status == FeatureStatus.PLANNED }
            val unsupported = modRecords.count { it.status == FeatureStatus.UNSUPPORTED }
            val deprecated = modRecords.count { it.status == FeatureStatus.DEPRECATED }
            val missingImpl = inDev + planned
            val missingTests = impl + inDev + planned
            ModuleAuditSummary(
                module = module,
                targetCount = module.targetCount,
                registeredCount = modRecords.size,
                testedCount = tested,
                implementedCount = impl,
                inDevelopmentCount = inDev,
                plannedCount = planned,
                unsupportedCount = unsupported,
                deprecatedCount = deprecated,
                missingImplementationCount = missingImpl,
                missingTestsCount = missingTests
            )
        }

        val linked = if (includeLinkedSubCatalogs) {
            runCatching {
                LinkedSubCatalogStats(
                    devOptionsSettings = DevOptionsRegistry.totalSettings(),
                    directLocalControls = DirectPreferencesRegistry.totalCount,
                    themeFeatures = ThemeFeatureRegistry.allFeatures.size,
                    advancedToolsCount = AdvancedToolCatalog.allTools.size
                )
            }.getOrElse {
                LinkedSubCatalogStats(0, 0, 0, 0)
            }
        } else {
            LinkedSubCatalogStats(0, 0, 0, 0)
        }

        return FeatureRegistryStats(
            totalTarget = FeatureModuleId.entries.sumOf { it.targetCount },
            totalUniqueRegistered = uniqueList.size,
            duplicateIdsCount = duplicates.size,
            duplicateIds = duplicates,
            testedCount = uniqueList.count { it.status == FeatureStatus.TESTED },
            implementedCount = uniqueList.count { it.status == FeatureStatus.IMPLEMENTED },
            inDevelopmentCount = uniqueList.count { it.status == FeatureStatus.IN_DEVELOPMENT },
            plannedCount = uniqueList.count { it.status == FeatureStatus.PLANNED },
            unsupportedCount = uniqueList.count { it.status == FeatureStatus.UNSUPPORTED },
            deprecatedCount = uniqueList.count { it.status == FeatureStatus.DEPRECATED },
            missingImplementationCount = moduleSummaries.sumOf { it.missingImplementationCount },
            missingTestsCount = moduleSummaries.sumOf { it.missingTestsCount },
            moduleSummaries = moduleSummaries,
            linkedSubCatalogs = linked
        )
    }

    fun filterRecords(
        records: List<FeatureRecord>,
        query: String,
        selectedModule: FeatureModuleId? = null,
        selectedStatus: FeatureStatus? = null,
        quickFilter: FeatureRegistryQuickFilter = FeatureRegistryQuickFilter.ALL,
        requiresNoPermissionOnly: Boolean = false,
        prefs: FeatureRegistryPrefs = _prefsFlow.value
    ): List<FeatureRecord> {
        val tokens = query.trim().lowercase(Locale.ROOT)
            .replace('_', ' ')
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val filtered = records.filter { rec ->
            if (selectedModule != null && rec.module != selectedModule) return@filter false
            if (selectedStatus != null && rec.status != selectedStatus) return@filter false
            if (requiresNoPermissionOnly && !rec.requiredPermissions.equals("None", ignoreCase = true)) {
                return@filter false
            }
            when (quickFilter) {
                FeatureRegistryQuickFilter.ALL -> Unit
                FeatureRegistryQuickFilter.FAVORITES -> if (rec.id !in prefs.favoriteIds) return@filter false
                FeatureRegistryQuickFilter.PINNED -> if (rec.id !in prefs.pinnedIds) return@filter false
                FeatureRegistryQuickFilter.RECENT -> if (rec.id !in prefs.recentTimestamps.keys) return@filter false
            }
            if (tokens.isEmpty()) return@filter true
            val haystack = "${rec.id} ${rec.name} ${rec.module.title} ${rec.category} ${rec.description} ${rec.dependencies} ${rec.status.label} ${rec.requiredPermissions}"
                .lowercase(Locale.ROOT)
                .replace('_', ' ')
            tokens.all { haystack.contains(it) }
        }

        return when (quickFilter) {
            FeatureRegistryQuickFilter.RECENT -> filtered.sortedByDescending { prefs.recentTimestamps[it.id] ?: 0L }
            else -> filtered.sortedWith(
                compareByDescending<FeatureRecord> { it.id in prefs.pinnedIds }
                    .thenBy { it.module.ordinal }
                    .thenBy { it.status.ordinal }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        }
    }

    fun exportJson(stats: FeatureRegistryStats, records: List<FeatureRecord>): String {
        val root = JSONObject().apply {
            put("app", "MetaTools")
            put("developer", "Askxtylishh")
            put("version", "4.14.97")
            put("summary", JSONObject().apply {
                put("totalTarget", stats.totalTarget)
                put("totalUniqueRegistered", stats.totalUniqueRegistered)
                put("remainingToTarget", stats.remainingToTarget)
                put("duplicateIdsCount", stats.duplicateIdsCount)
                put("tested", stats.testedCount)
                put("implemented", stats.implementedCount)
                put("inDevelopment", stats.inDevelopmentCount)
                put("planned", stats.plannedCount)
                put("unsupported", stats.unsupportedCount)
                put("deprecated", stats.deprecatedCount)
                put("missingImplementation", stats.missingImplementationCount)
                put("missingTests", stats.missingTestsCount)
            })
            put("linkedSubCatalogsNotDoubleCounted", JSONObject().apply {
                put("devOptionsSettings", stats.linkedSubCatalogs.devOptionsSettings)
                put("directLocalControls", stats.linkedSubCatalogs.directLocalControls)
                put("themeFeatures", stats.linkedSubCatalogs.themeFeatures)
                put("advancedToolsCount", stats.linkedSubCatalogs.advancedToolsCount)
            })
            put("modules", JSONArray().apply {
                stats.moduleSummaries.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.module.id)
                        put("title", m.module.title)
                        put("target", m.targetCount)
                        put("registered", m.registeredCount)
                        put("tested", m.testedCount)
                        put("implemented", m.implementedCount)
                        put("inDevelopment", m.inDevelopmentCount)
                        put("planned", m.plannedCount)
                        put("unsupported", m.unsupportedCount)
                        put("deprecated", m.deprecatedCount)
                        put("remainingToTarget", m.remainingToTarget)
                    })
                }
            })
            put("features", JSONArray().apply {
                records.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("name", r.name)
                        put("module", r.module.id)
                        put("category", r.category)
                        put("description", r.description)
                        put("status", r.status.name)
                        put("requiredPermissions", r.requiredPermissions)
                        put("dependencies", r.dependencies)
                        put("compatibility", r.compatibility)
                        put("errorHandling", r.errorHandling)
                        put("testCoverage", r.testCoverage)
                        put("phase", r.phase)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun exportMarkdown(stats: FeatureRegistryStats, records: List<FeatureRecord>): String = buildString {
        appendLine("# MetaTools Feature Registry Audit Report")
        appendLine("- **Developer**: Askxtylishh")
        appendLine("- **Version**: 4.14.97")
        appendLine("- **Total Target**: ${stats.totalTarget}")
        appendLine("- **Unique Registered Records**: ${stats.totalUniqueRegistered}")
        appendLine("- **Remaining to 5,000 Target**: ${stats.remainingToTarget}")
        appendLine("- **Duplicate IDs**: ${stats.duplicateIdsCount}")
        appendLine()
        appendLine("## Status Breakdown")
        appendLine("| Status | Count |")
        appendLine("| --- | ---: |")
        appendLine("| Tested | ${stats.testedCount} |")
        appendLine("| Implemented | ${stats.implementedCount} |")
        appendLine("| In Development | ${stats.inDevelopmentCount} |")
        appendLine("| Planned | ${stats.plannedCount} |")
        appendLine("| Unsupported | ${stats.unsupportedCount} |")
        appendLine("| Deprecated | ${stats.deprecatedCount} |")
        appendLine("| Missing Implementation | ${stats.missingImplementationCount} |")
        appendLine("| Missing Tests | ${stats.missingTestsCount} |")
        appendLine()
        appendLine("## Module Allocations")
        appendLine("| Module | Target | Registered | Tested | Impl | Planned | Unsup | Gap |")
        appendLine("| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |")
        stats.moduleSummaries.forEach { m ->
            appendLine("| ${m.module.title} | ${m.targetCount} | ${m.registeredCount} | ${m.testedCount} | ${m.implementedCount} | ${m.plannedCount} | ${m.unsupportedCount} | ${m.remainingToTarget} |")
        }
        appendLine()
        appendLine("## Linked Sub-Catalogs (Counted Separately)")
        appendLine("- Developer Options Settings: ${stats.linkedSubCatalogs.devOptionsSettings}")
        appendLine("- Local Direct Controls: ${stats.linkedSubCatalogs.directLocalControls}")
        appendLine("- Theme Features: ${stats.linkedSubCatalogs.themeFeatures}")
        appendLine("- Advanced Tools Modules: ${stats.linkedSubCatalogs.advancedToolsCount}")
        appendLine()
        appendLine("## Registered Records (${records.size})")
        records.forEach { r ->
            appendLine("- **`${r.id}`** — ${r.name} (*${r.module.shortTitle}* / ${r.category}) — **${r.status.label}**")
        }
    }

    fun exportCsv(records: List<FeatureRecord>): String = buildString {
        appendLine("id,name,module,category,status,phase,permissions,dependencies,test_coverage")
        records.forEach { r ->
            appendLine(
                listOf(
                    r.id, r.name, r.module.id, r.category, r.status.name,
                    r.phase.toString(), r.requiredPermissions, r.dependencies, r.testCoverage
                ).joinToString(",") { escapeCsv(it) }
            )
        }
    }

    private fun escapeCsv(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }

    // ---- Atomic Local Preferences (Favorites, Pinned, Recent) ----
    private fun prefsDir(context: Context): File =
        File(context.applicationContext.filesDir, PREFS_DIR).apply { mkdirs() }

    fun ensurePrefsLoaded(context: Context): FeatureRegistryPrefs {
        if (prefsLoaded) return _prefsFlow.value
        synchronized(this) {
            if (prefsLoaded) return _prefsFlow.value
            val loaded = loadPrefs(context)
            _prefsFlow.value = loaded
            prefsLoaded = true
            return loaded
        }
    }

    fun loadPrefs(context: Context): FeatureRegistryPrefs {
        val file = File(prefsDir(context), PREFS_FILE)
        val raw = if (file.exists()) {
            runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
        } else {
            null
        } ?: return FeatureRegistryPrefs()

        return runCatching {
            val o = JSONObject(raw)
            val favs = o.optJSONArray("favoriteIds")?.toStringSet().orEmpty()
            val pins = o.optJSONArray("pinnedIds")?.toStringSet().orEmpty()
            val recObj = o.optJSONObject("recentTimestamps")
            val recents = buildMap {
                recObj?.keys()?.forEach { k -> put(k, recObj.optLong(k, 0L)) }
            }
            FeatureRegistryPrefs(
                favoriteIds = favs,
                pinnedIds = pins,
                recentTimestamps = recents
            )
        }.getOrDefault(FeatureRegistryPrefs())
    }

    fun savePrefs(context: Context, prefs: FeatureRegistryPrefs) {
        val dir = prefsDir(context)
        val target = File(dir, PREFS_FILE)
        if (target.exists() && target.length() > 0L) {
            runCatching { target.copyTo(File(dir, PREFS_BAK), overwrite = true) }
        }
        val json = JSONObject().apply {
            put("favoriteIds", JSONArray(prefs.favoriteIds.sorted()))
            put("pinnedIds", JSONArray(prefs.pinnedIds.sorted()))
            put("recentTimestamps", JSONObject().apply {
                prefs.recentTimestamps.forEach { (k, v) -> put(k, v) }
            })
        }.toString(2)
        val tmp = File(dir, "$PREFS_FILE.tmp")
        tmp.writeText(json, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        _prefsFlow.value = prefs
        prefsLoaded = true
    }

    fun toggleFavorite(context: Context, featureId: String) {
        val cur = ensurePrefsLoaded(context)
        val next = cur.favoriteIds.toMutableSet().apply {
            if (!add(featureId)) remove(featureId)
        }
        savePrefs(context, cur.copy(favoriteIds = next))
    }

    fun togglePinned(context: Context, featureId: String) {
        val cur = ensurePrefsLoaded(context)
        val next = cur.pinnedIds.toMutableSet().apply {
            if (!add(featureId)) remove(featureId)
        }
        savePrefs(context, cur.copy(pinnedIds = next))
    }

    fun markOpened(context: Context, featureId: String) {
        val cur = ensurePrefsLoaded(context)
        val next = cur.recentTimestamps.toMutableMap().apply {
            put(featureId, System.currentTimeMillis())
        }.entries.sortedByDescending { it.value }.take(100).associate { it.key to it.value }
        savePrefs(context, cur.copy(recentTimestamps = next))
    }

    private fun JSONArray.toStringSet(): Set<String> = buildSet {
        for (i in 0 until length()) {
            val v = optString(i)
            if (v.isNotBlank()) add(v)
        }
    }
}
