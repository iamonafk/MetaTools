package com.example.data

import android.content.Context
import com.example.model.BackupConflictResolutionEntry
import com.example.model.BackupConflictRule
import com.example.model.BackupMergeHistoryRecord
import com.example.model.BackupMergePreset
import com.example.model.BackupMergeRuleConfig
import com.example.model.BackupMergeStrategy
import com.example.model.BackupOutputFormat
import com.example.model.BackupStateFilter
import com.example.model.BackupValueType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Atomic file persistence for Backup Merge Tool rule presets, merge history, and session config.
 */
object BackupMergeStorage {

    private const val DIR_NAME = "backup_merge"
    private const val PRESETS_FILE = "presets.json"
    private const val HISTORY_FILE = "history.json"
    private const val MAX_HISTORY = 100

    private fun baseDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    fun loadPresets(context: Context): List<BackupMergePreset> {
        val file = File(baseDir(context), PRESETS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        BackupMergePreset(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Preset"),
                            config = ruleConfigFromJson(obj.optJSONObject("config") ?: JSONObject()),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePresets(context: Context, presets: List<BackupMergePreset>) {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("createdAt", p.createdAt)
                put("config", ruleConfigToJson(p.config))
            })
        }
        StreamingJsonIo.writeFileAtomic(File(baseDir(context), PRESETS_FILE)) { writer ->
            writer.write(arr.toString(2))
        }
    }

    fun loadHistory(context: Context): List<BackupMergeHistoryRecord> {
        val file = File(baseDir(context), HISTORY_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val fmt = runCatching {
                        BackupOutputFormat.valueOf(obj.optString("outputFormat", BackupOutputFormat.JSON.name))
                    }.getOrDefault(BackupOutputFormat.JSON)
                    add(
                        BackupMergeHistoryRecord(
                            id = obj.optString("id"),
                            timestamp = obj.optLong("timestamp", 0L),
                            sourceFileNames = jsonArrayToStrings(obj.optJSONArray("sourceFileNames")),
                            sourceUriStrings = jsonArrayToStrings(obj.optJSONArray("sourceUriStrings")),
                            strategyLabel = obj.optString("strategyLabel"),
                            outputFormat = fmt,
                            outputFileName = obj.optString("outputFileName"),
                            totalUniversal = obj.optInt("totalUniversal", 0),
                            totalSubFlags = obj.optInt("totalSubFlags", 0),
                            totalConflicts = obj.optInt("totalConflicts", 0),
                            unresolvedConflicts = obj.optInt("unresolvedConflicts", 0),
                            resultSummary = obj.optString("resultSummary"),
                            configSnapshot = ruleConfigFromJson(obj.optJSONObject("configSnapshot") ?: JSONObject())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveHistory(context: Context, records: List<BackupMergeHistoryRecord>) {
        val arr = JSONArray()
        records.take(MAX_HISTORY).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("timestamp", r.timestamp)
                put("sourceFileNames", JSONArray(r.sourceFileNames))
                put("sourceUriStrings", JSONArray(r.sourceUriStrings))
                put("strategyLabel", r.strategyLabel)
                put("outputFormat", r.outputFormat.name)
                put("outputFileName", r.outputFileName)
                put("totalUniversal", r.totalUniversal)
                put("totalSubFlags", r.totalSubFlags)
                put("totalConflicts", r.totalConflicts)
                put("unresolvedConflicts", r.unresolvedConflicts)
                put("resultSummary", r.resultSummary)
                put("configSnapshot", ruleConfigToJson(r.configSnapshot))
            })
        }
        StreamingJsonIo.writeFileAtomic(File(baseDir(context), HISTORY_FILE)) { writer ->
            writer.write(arr.toString(2))
        }
    }

    private fun ruleConfigToJson(cfg: BackupMergeRuleConfig): JSONObject = JSONObject().apply {
        put("strategy", cfg.strategy.name)
        if (cfg.selectedPriorityFileId != null) put("selectedPriorityFileId", cfg.selectedPriorityFileId)
        put("globalConflictRule", cfg.globalConflictRule.name)
        put("preserveExistingValues", cfg.preserveExistingValues)
        put("useImportedValues", cfg.useImportedValues)
        put("stateFilter", cfg.stateFilter.name)
        put("includedCategories", JSONArray(cfg.includedCategories.toList()))
        put("excludedCategories", JSONArray(cfg.excludedCategories.toList()))
        put("includedUniversalKeys", JSONArray(cfg.includedUniversalKeys.toList()))
        put("excludedUniversalKeys", JSONArray(cfg.excludedUniversalKeys.toList()))
        put("includedSubFlagKeys", JSONArray(cfg.includedSubFlagKeys.toList()))
        put("excludedSubFlagKeys", JSONArray(cfg.excludedSubFlagKeys.toList()))
        put("perFileStrategies", JSONObject().apply {
            cfg.perFileStrategies.forEach { (k, v) -> put(k, v.name) }
        })
        put("categoryRuleOverrides", JSONObject().apply {
            cfg.categoryRuleOverrides.forEach { (k, v) -> put(k, v.name) }
        })
        put("parentSubFlagRuleOverrides", JSONObject().apply {
            cfg.parentSubFlagRuleOverrides.forEach { (k, v) -> put(k, v.name) }
        })
        put("conflictResolutions", JSONObject().apply {
            cfg.conflictResolutions.forEach { (k, v) ->
                put(k, JSONObject().apply {
                    put("rule", v.rule.name)
                    if (v.chosenSourceFileId != null) put("chosenSourceFileId", v.chosenSourceFileId)
                    if (v.manualRawValue != null) put("manualRawValue", v.manualRawValue)
                    if (v.manualValueType != null) put("manualValueType", v.manualValueType.name)
                })
            }
        })
    }

    private fun ruleConfigFromJson(obj: JSONObject): BackupMergeRuleConfig {
        val strat = runCatching {
            BackupMergeStrategy.valueOf(obj.optString("strategy", BackupMergeStrategy.COMBINE_ALL_UNIQUE.name))
        }.getOrDefault(BackupMergeStrategy.COMBINE_ALL_UNIQUE)
        val rule = runCatching {
            BackupConflictRule.valueOf(obj.optString("globalConflictRule", BackupConflictRule.KEEP_FIRST.name))
        }.getOrDefault(BackupConflictRule.KEEP_FIRST)
        val state = runCatching {
            BackupStateFilter.valueOf(obj.optString("stateFilter", BackupStateFilter.ALL.name))
        }.getOrDefault(BackupStateFilter.ALL)

        val perFile = LinkedHashMap<String, BackupMergeStrategy>()
        obj.optJSONObject("perFileStrategies")?.let { m ->
            m.keys().forEach { k ->
                runCatching { BackupMergeStrategy.valueOf(m.optString(k)) }.getOrNull()?.let { perFile[k] = it }
            }
        }
        val catRules = LinkedHashMap<String, BackupConflictRule>()
        obj.optJSONObject("categoryRuleOverrides")?.let { m ->
            m.keys().forEach { k ->
                runCatching { BackupConflictRule.valueOf(m.optString(k)) }.getOrNull()?.let { catRules[k] = it }
            }
        }
        val parentRules = LinkedHashMap<String, BackupConflictRule>()
        obj.optJSONObject("parentSubFlagRuleOverrides")?.let { m ->
            m.keys().forEach { k ->
                runCatching { BackupConflictRule.valueOf(m.optString(k)) }.getOrNull()?.let { parentRules[k] = it }
            }
        }
        val resolutions = LinkedHashMap<String, BackupConflictResolutionEntry>()
        obj.optJSONObject("conflictResolutions")?.let { m ->
            m.keys().forEach { k ->
                val ro = m.optJSONObject(k) ?: return@forEach
                val rr = runCatching { BackupConflictRule.valueOf(ro.optString("rule")) }.getOrNull() ?: return@forEach
                val vt = ro.optString("manualValueType", "").takeIf { it.isNotBlank() }?.let {
                    runCatching { BackupValueType.valueOf(it) }.getOrNull()
                }
                resolutions[k] = BackupConflictResolutionEntry(
                    rule = rr,
                    chosenSourceFileId = ro.optString("chosenSourceFileId", "").takeIf { it.isNotBlank() },
                    manualRawValue = if (ro.has("manualRawValue")) ro.optString("manualRawValue") else null,
                    manualValueType = vt
                )
            }
        }

        return BackupMergeRuleConfig(
            strategy = strat,
            selectedPriorityFileId = obj.optString("selectedPriorityFileId", "").takeIf { it.isNotBlank() },
            globalConflictRule = rule,
            preserveExistingValues = obj.optBoolean("preserveExistingValues", true),
            useImportedValues = obj.optBoolean("useImportedValues", false),
            stateFilter = state,
            includedCategories = jsonArrayToStrings(obj.optJSONArray("includedCategories")).toSet(),
            excludedCategories = jsonArrayToStrings(obj.optJSONArray("excludedCategories")).toSet(),
            includedUniversalKeys = jsonArrayToStrings(obj.optJSONArray("includedUniversalKeys")).toSet(),
            excludedUniversalKeys = jsonArrayToStrings(obj.optJSONArray("excludedUniversalKeys")).toSet(),
            includedSubFlagKeys = jsonArrayToStrings(obj.optJSONArray("includedSubFlagKeys")).toSet(),
            excludedSubFlagKeys = jsonArrayToStrings(obj.optJSONArray("excludedSubFlagKeys")).toSet(),
            perFileStrategies = perFile,
            categoryRuleOverrides = catRules,
            parentSubFlagRuleOverrides = parentRules,
            conflictResolutions = resolutions
        )
    }

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val v = arr.optString(i)
                if (v.isNotEmpty()) add(v)
            }
        }
    }
}
