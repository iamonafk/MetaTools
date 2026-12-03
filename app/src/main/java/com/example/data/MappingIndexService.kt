package com.example.data

import android.content.Context
import android.util.LruCache
import com.example.data.db.CachedUniversalFlagEntity
import com.example.data.db.MappingCategoryEntity
import com.example.data.db.MappingSourceEntity
import com.example.data.db.MetaToolsDatabase
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.data.perf.ProcessingStage
import com.example.model.FlagCategory
import com.example.model.FlagSearchResult
import com.example.model.MatchType
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.buffer
import okio.source
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Immutable, pre-indexed mapping lookup structure shared across all MetaTools modules.
 * All code/name/subflag/category lookups are O(1). Search uses normalized compact keys + bounded LRU cache.
 */
class MappingIndex internal constructor(
    val sourceName: String,
    val isCustom: Boolean,
    val fingerprint: String,
    val byteSize: Long,
    val flags: List<UniversalFlag>,
    val totalSubFlags: Int,
    val categoriesSummary: List<FlagCategory>,
    val flagsByCategory: Map<String, List<UniversalFlag>>,
    val universalByCode: Map<String, UniversalFlag>,
    val universalByName: Map<String, UniversalFlag>,
    val universalByNameLower: Map<String, UniversalFlag>,
    val subByParentAndCode: Map<String, SubFlag>,
    val subByParentAndNameLower: Map<String, SubFlag>,
    val subFlagsByParentCode: Map<String, List<SubFlag>>,
    val subByGlobalCode: Map<String, List<SubFlag>>,
    val categoryByUniversalName: Map<String, String>,
    private val normalizedFlagSearchKeys: Array<String>,
    private val normalizedSubSearchKeys: Array<Array<String>>
) {
    private val queryCache = LruCache<String, List<FlagSearchResult>>(128)

    fun resolveUniversal(codeOrName: String): UniversalFlag? {
        val key = codeOrName.trim()
        if (key.isEmpty()) return null
        return universalByCode[key]
            ?: universalByName[key]
            ?: universalByNameLower[key.lowercase(Locale.ROOT)]
    }

    fun resolveSubFlag(parentCode: String, subCodeOrName: String): SubFlag? {
        val pCode = parentCode.trim()
        val sKey = subCodeOrName.trim()
        if (pCode.isEmpty() || sKey.isEmpty()) return null
        return subByParentAndCode[composeKey(pCode, sKey)]
            ?: subByParentAndNameLower[composeKey(pCode, sKey.lowercase(Locale.ROOT))]
    }

    fun lookupByCodePrefixOrExact(rawQuery: String, limit: Int = 80): List<Pair<String, String>> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return emptyList()
        val results = ArrayList<Pair<String, String>>(minOf(limit, 32))

        // 1. O(1) exact matches first
        universalByCode[q]?.let { u ->
            results.add("Universal ${u.code}: ${u.name}" to "Category: ${u.category} (${u.subFlags.size} subflags)")
        }
        subByGlobalCode[q]?.forEach { sf ->
            if (results.size < limit) {
                results.add("Subflag ${sf.code}: ${sf.name}" to "Parent: ${sf.parentFlagName} (${sf.parentFlagCode})")
            }
        }
        if (results.size >= limit) return results

        // 2. Partial scan if needed (fast primitive iteration)
        for (u in flags) {
            if (u.code != q && u.code.contains(q)) {
                results.add("Universal ${u.code}: ${u.name}" to "Category: ${u.category}")
                if (results.size >= limit) break
            }
            for (sf in u.subFlags) {
                if (sf.code != q && sf.code.contains(q)) {
                    results.add("Subflag ${sf.code}: ${sf.name}" to "Parent: ${u.name} (${u.code})")
                    if (results.size >= limit) break
                }
            }
            if (results.size >= limit) break
        }
        return results
    }

    fun search(rawQuery: String, maxResults: Int = 150): List<FlagSearchResult> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()

        val cacheKey = "$maxResults|$trimmed"
        queryCache.get(cacheKey)?.let { cached ->
            PerformanceDiagnosticsManager.recordCacheHit()
            return cached
        }
        PerformanceDiagnosticsManager.recordCacheMiss()

        val queryLower = trimmed.lowercase(Locale.ROOT)
        val queryTokens = tokenizeQuery(queryLower)
        val isNumericQuery = queryLower.all { it.isDigit() }
        val results = ArrayList<FlagSearchResult>(minOf(maxResults, 128))
        val seenKeys = HashSet<String>(minOf(maxResults * 2, 512))

        // 1. Instant O(1) exact universal code & exact name & exact subflag code hits
        if (isNumericQuery) {
            universalByCode[queryLower]?.let { u ->
                if (seenKeys.add("u_${u.code}")) {
                    results.add(FlagSearchResult(universalFlag = u, matchType = MatchType.UNIVERSAL_CODE, score = 1000))
                }
            }
            subByGlobalCode[queryLower]?.forEach { sf ->
                universalByCode[sf.parentFlagCode]?.let { parent ->
                    val k = "sub_${parent.code}_${sf.code}_${sf.name}"
                    if (seenKeys.add(k)) {
                        results.add(
                            FlagSearchResult(
                                universalFlag = parent,
                                matchedSubFlag = sf,
                                matchType = MatchType.SUBFLAG_CODE,
                                score = 620
                            )
                        )
                    }
                }
            }
        }
        universalByNameLower[queryLower]?.let { u ->
            if (seenKeys.add("u_${u.code}")) {
                results.add(FlagSearchResult(universalFlag = u, matchType = MatchType.UNIVERSAL_NAME, score = 950))
            }
        }

        // 2. Pre-normalized single-pass scan across compact parallel arrays
        val total = flags.size
        val firstToken = queryTokens.firstOrNull()
        val cap = maxResults * 2
        for (i in 0 until total) {
            val flag = flags[i]
            val normUName = normalizedFlagSearchKeys[i]

            if (queryTokens.isNotEmpty() && allTokensMatch(normUName, queryTokens)) {
                val key = "u_${flag.code}"
                if (seenKeys.add(key)) {
                    val score = if (firstToken != null && normUName.startsWith(firstToken)) 800 else 700
                    results.add(FlagSearchResult(universalFlag = flag, matchType = MatchType.UNIVERSAL_NAME, score = score))
                }
            }

            if (isNumericQuery && flag.code.contains(queryLower)) {
                val key = "u_${flag.code}"
                if (seenKeys.add(key)) {
                    results.add(FlagSearchResult(universalFlag = flag, matchType = MatchType.UNIVERSAL_CODE, score = 650))
                }
            }

            val subNorms = normalizedSubSearchKeys[i]
            val subs = flag.subFlags
            for (j in subs.indices) {
                val sf = subs[j]
                if (isNumericQuery && sf.code == queryLower) {
                    val key = "sub_${flag.code}_${sf.code}_${sf.name}"
                    if (seenKeys.add(key)) {
                        results.add(
                            FlagSearchResult(
                                universalFlag = flag,
                                matchedSubFlag = sf,
                                matchType = MatchType.SUBFLAG_CODE,
                                score = 600
                            )
                        )
                    }
                }
                if (queryTokens.isNotEmpty() && allTokensMatch(subNorms[j], queryTokens)) {
                    val key = "sub_${flag.code}_${sf.code}_${sf.name}"
                    if (seenKeys.add(key)) {
                        val score = if (sf.name.equals(queryLower, ignoreCase = true)) 750 else 550
                        results.add(
                            FlagSearchResult(
                                universalFlag = flag,
                                matchedSubFlag = sf,
                                matchType = MatchType.SUBFLAG_NAME,
                                score = score
                            )
                        )
                    }
                }
            }

            if (flag.category.lowercase(Locale.ROOT).contains(queryLower)) {
                val key = "u_${flag.code}"
                if (seenKeys.add(key)) {
                    results.add(FlagSearchResult(universalFlag = flag, matchType = MatchType.CATEGORY, score = 400))
                }
            }

            if (results.size >= cap) break
        }

        results.sortByDescending { it.score }
        val finalResults = if (results.size > maxResults) results.subList(0, maxResults).toList() else results
        queryCache.put(cacheKey, finalResults)
        return finalResults
    }

    private fun allTokensMatch(haystack: String, tokens: List<String>): Boolean {
        for (idx in tokens.indices) {
            if (!haystack.contains(tokens[idx])) return false
        }
        return true
    }

    private fun tokenizeQuery(lower: String): List<String> {
        val raw = lower.split(' ', '_', '-', ':', '.')
        val list = ArrayList<String>(raw.size)
        for (part in raw) {
            val t = part.trim()
            if (t.isNotEmpty()) list.add(t)
        }
        return list
    }

    companion object {
        fun composeKey(parentCode: String, subKey: String): String = "$parentCode\u0000$subKey"

        fun normalizeForSearch(text: String): String =
            text.lowercase(Locale.ROOT).replace('_', ' ').replace('-', ' ')

        fun build(
            flags: List<UniversalFlag>,
            sourceName: String,
            isCustom: Boolean,
            fingerprint: String,
            byteSize: Long = 0L
        ): MappingIndex {
            val count = flags.size
            val byCode = HashMap<String, UniversalFlag>(count * 4 / 3 + 16)
            val byName = HashMap<String, UniversalFlag>(count * 4 / 3 + 16)
            val byNameLower = HashMap<String, UniversalFlag>(count * 4 / 3 + 16)
            val subByParentCode = HashMap<String, SubFlag>(count * 2 + 16)
            val subByParentName = HashMap<String, SubFlag>(count * 2 + 16)
            val subsByParent = HashMap<String, List<SubFlag>>(count * 4 / 3 + 16)
            val globalSubByCode = HashMap<String, MutableList<SubFlag>>(1024)
            val catByUniversal = HashMap<String, String>(count * 4 / 3 + 16)
            val catBuckets = LinkedHashMap<String, ArrayList<UniversalFlag>>(80)

            val normUKeys = Array(count) { "" }
            val normSKeys = Array(count) { emptyArray<String>() }
            var totalSub = 0

            for (i in 0 until count) {
                val f = flags[i]
                val c = f.code.trim()
                val n = f.name.trim()
                val nLower = n.lowercase(Locale.ROOT)
                normUKeys[i] = normalizeForSearch(n)

                if (c.isNotEmpty() && !byCode.containsKey(c)) byCode[c] = f
                if (n.isNotEmpty()) {
                    if (!byName.containsKey(n)) byName[n] = f
                    if (!byNameLower.containsKey(nLower)) byNameLower[nLower] = f
                    if (!catByUniversal.containsKey(n)) catByUniversal[n] = f.category
                }
                catBuckets.getOrPut(f.category) { ArrayList() }.add(f)

                val subs = f.subFlags
                totalSub += subs.size
                if (c.isNotEmpty() && !subsByParent.containsKey(c)) {
                    subsByParent[c] = subs
                }
                val sNormArr = Array(subs.size) { "" }
                for (j in subs.indices) {
                    val sf = subs[j]
                    val sc = sf.code.trim()
                    val snLower = sf.name.trim().lowercase(Locale.ROOT)
                    sNormArr[j] = normalizeForSearch(sf.name)
                    if (c.isNotEmpty() && sc.isNotEmpty()) {
                        subByParentCode[composeKey(c, sc)] = sf
                    }
                    if (c.isNotEmpty() && snLower.isNotEmpty()) {
                        subByParentName[composeKey(c, snLower)] = sf
                    }
                    if (sc.isNotEmpty()) {
                        globalSubByCode.getOrPut(sc) { ArrayList(2) }.add(sf)
                    }
                }
                normSKeys[i] = sNormArr
            }

            val categories = MetaConfigParser.CATEGORY_NAMES.map { catName ->
                if (catName == "See All Flags") {
                    FlagCategory(
                        id = catName,
                        name = "Show all overridden MetaConfigs",
                        flagCount = count,
                        isAllFlagsSpecial = true
                    )
                } else {
                    FlagCategory(
                        id = catName,
                        name = catName,
                        flagCount = catBuckets[catName]?.size ?: 0,
                        isAllFlagsSpecial = false
                    )
                }
            }

            return MappingIndex(
                sourceName = sourceName,
                isCustom = isCustom,
                fingerprint = fingerprint,
                byteSize = byteSize,
                flags = flags,
                totalSubFlags = totalSub,
                categoriesSummary = categories,
                flagsByCategory = catBuckets,
                universalByCode = byCode,
                universalByName = byName,
                universalByNameLower = byNameLower,
                subByParentAndCode = subByParentCode,
                subByParentAndNameLower = subByParentName,
                subFlagsByParentCode = subsByParent,
                subByGlobalCode = globalSubByCode,
                categoryByUniversalName = catByUniversal,
                normalizedFlagSearchKeys = normUKeys,
                normalizedSubSearchKeys = normSKeys
            )
        }
    }
}

/**
 * Shared singleton mapping index service used across all MetaTools modules.
 * Guarantees each mapping source (built-in & custom) is parsed once, cached with fingerprint validation,
 * persisted cleanly to Room, and never parsed twice concurrently.
 */
object MappingIndexService {

    private const val SOURCE_TYPE_BUILT_IN = "BUILT_IN"
    private const val SOURCE_TYPE_CUSTOM = "CUSTOM"
    private const val BUILTIN_ASSET = "Askxtylishh.json"
    private const val CUSTOM_FILE_NAME = "custom_mapping.json"
    private const val PREFS_NAME = "metatools_prefs"
    private const val KEY_USE_CUSTOM = "key_use_custom_mapping"
    private const val KEY_CUSTOM_FILENAME = "key_custom_filename"

    @Volatile
    private var builtInIndex: MappingIndex? = null

    @Volatile
    private var customIndex: MappingIndex? = null

    private val builtInMutex = Mutex()
    private val customMutex = Mutex()

    @Volatile
    private var inFlightBuiltIn: CompletableDeferred<MappingIndex>? = null

    @Volatile
    private var inFlightCustom: CompletableDeferred<MappingIndex>? = null

    fun getCachedActiveIndex(context: Context): MappingIndex? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val useCustom = prefs.getBoolean(KEY_USE_CUSTOM, false)
        return if (useCustom) customIndex ?: builtInIndex else builtInIndex
    }

    fun getCachedIndexByType(useCustom: Boolean): MappingIndex? {
        return if (useCustom) customIndex else builtInIndex
    }

    fun invalidateAll() {
        builtInIndex = null
        customIndex = null
    }

    fun invalidateCustom() {
        customIndex = null
    }

    suspend fun getOrLoadActiveIndex(context: Context): MappingIndex {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val useCustom = prefs.getBoolean(KEY_USE_CUSTOM, false)
        if (useCustom) {
            val customFile = File(appCtx.filesDir, CUSTOM_FILE_NAME)
            if (customFile.exists()) {
                return try {
                    getOrLoadIndex(appCtx, useCustom = true)
                } catch (_: Exception) {
                    prefs.edit().putBoolean(KEY_USE_CUSTOM, false).apply()
                    getOrLoadIndex(appCtx, useCustom = false)
                }
            } else {
                prefs.edit().putBoolean(KEY_USE_CUSTOM, false).apply()
            }
        }
        return getOrLoadIndex(appCtx, useCustom = false)
    }

    suspend fun getOrLoadIndex(context: Context, useCustom: Boolean): MappingIndex {
        val appCtx = context.applicationContext
        return if (useCustom) {
            loadCustomSingleFlight(appCtx)
        } else {
            loadBuiltInSingleFlight(appCtx)
        }
    }

    suspend fun installPreParsedCustomIndex(
        context: Context,
        flags: List<UniversalFlag>,
        sourceName: String,
        byteSize: Long,
        fingerprint: String
    ): MappingIndex = customMutex.withLock {
        val built = withContext(Dispatchers.Default) {
            PerformanceDiagnosticsManager.measureStage(
                toolId = "mapping_index",
                stage = ProcessingStage.BUILDING_INDEX,
                itemCountProvider = { it.flags.size },
                byteSize = byteSize
            ) {
                MappingIndex.build(
                    flags = flags,
                    sourceName = sourceName,
                    isCustom = true,
                    fingerprint = fingerprint,
                    byteSize = byteSize
                )
            }
        }
        customIndex = built
        PerformanceDiagnosticsManager.recordMappingContext(sourceName, fingerprint, cacheHit = false)
        persistToRoomSafe(context.applicationContext, SOURCE_TYPE_CUSTOM, built)
        built
    }

    private suspend fun loadBuiltInSingleFlight(context: Context): MappingIndex {
        builtInIndex?.let { cached ->
            PerformanceDiagnosticsManager.recordMappingContext(cached.sourceName, cached.fingerprint, cacheHit = true)
            return cached
        }
        inFlightBuiltIn?.let { return it.await() }

        return builtInMutex.withLock {
            builtInIndex?.let {
                PerformanceDiagnosticsManager.recordMappingContext(it.sourceName, it.fingerprint, cacheHit = true)
                return@withLock it
            }
            val deferred = CompletableDeferred<MappingIndex>()
            inFlightBuiltIn = deferred
            try {
                val loaded = loadAndIndexSource(
                    context = context,
                    sourceType = SOURCE_TYPE_BUILT_IN,
                    sourceName = BUILTIN_ASSET,
                    isCustom = false
                )
                builtInIndex = loaded
                deferred.complete(loaded)
                loaded
            } catch (t: Throwable) {
                deferred.completeExceptionally(t)
                throw t
            } finally {
                inFlightBuiltIn = null
            }
        }
    }

    private suspend fun loadCustomSingleFlight(context: Context): MappingIndex {
        val customFile = File(context.filesDir, CUSTOM_FILE_NAME)
        if (!customFile.exists()) {
            return loadBuiltInSingleFlight(context)
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val displayName = prefs.getString(KEY_CUSTOM_FILENAME, "Custom Mapping") ?: "Custom Mapping"
        val currentFp = "custom:${customFile.length()}:${customFile.lastModified()}:$displayName"

        customIndex?.let { cached ->
            if (cached.fingerprint == currentFp) {
                PerformanceDiagnosticsManager.recordMappingContext(cached.sourceName, cached.fingerprint, cacheHit = true)
                return cached
            }
        }
        inFlightCustom?.let { return it.await() }

        return customMutex.withLock {
            customIndex?.let { cached ->
                if (cached.fingerprint == currentFp) {
                    PerformanceDiagnosticsManager.recordMappingContext(cached.sourceName, cached.fingerprint, cacheHit = true)
                    return@withLock cached
                }
            }
            val deferred = CompletableDeferred<MappingIndex>()
            inFlightCustom = deferred
            try {
                val loaded = loadAndIndexSource(
                    context = context,
                    sourceType = SOURCE_TYPE_CUSTOM,
                    sourceName = displayName,
                    isCustom = true,
                    knownFingerprint = currentFp,
                    knownByteSize = customFile.length()
                )
                customIndex = loaded
                deferred.complete(loaded)
                loaded
            } catch (t: Throwable) {
                deferred.completeExceptionally(t)
                throw t
            } finally {
                inFlightCustom = null
            }
        }
    }

    private suspend fun loadAndIndexSource(
        context: Context,
        sourceType: String,
        sourceName: String,
        isCustom: Boolean,
        knownFingerprint: String? = null,
        knownByteSize: Long = -1L
    ): MappingIndex = withContext(Dispatchers.IO) {
        val fp = knownFingerprint ?: computeBuiltInFingerprint(context)
        val dao = runCatching { MetaToolsDatabase.getInstance(context).metaToolsDao() }.getOrNull()

        // 1. Check Room cache if fingerprint matches cleanly
        if (dao != null) {
            val meta = runCatching { dao.getMappingSource(sourceType) }.getOrNull()
            if (meta != null && meta.fingerprint == fp && meta.universalCount > 0) {
                val rows = runCatching { dao.getAllFlagsForSource(sourceType) }.getOrNull()
                if (rows != null && rows.size == meta.universalCount) {
                    val flags = withContext(Dispatchers.Default) {
                        PerformanceDiagnosticsManager.measureStage(
                            toolId = "mapping_index",
                            stage = ProcessingStage.BUILDING_INDEX,
                            itemCountProvider = { it.size },
                            byteSize = meta.byteSize
                        ) {
                            rows.mapNotNull { row ->
                                MetaConfigParser.parseEntry(row.originalEntry)
                            }
                        }
                    }
                    if (flags.size == meta.universalCount) {
                        val idx = withContext(Dispatchers.Default) {
                            MappingIndex.build(
                                flags = flags,
                                sourceName = meta.name,
                                isCustom = isCustom,
                                fingerprint = fp,
                                byteSize = meta.byteSize
                            )
                        }
                        PerformanceDiagnosticsManager.recordMappingContext(meta.name, fp, cacheHit = true)
                        PerformanceDiagnosticsManager.recordFileMetrics(meta.byteSize, idx.flags.size, idx.totalSubFlags)
                        return@withContext idx
                    }
                }
            }
        }

        // 2. Cache miss -> stream parse directly from source using Moshi JsonReader
        val customFile = if (isCustom) File(context.filesDir, CUSTOM_FILE_NAME) else null
        val byteSize = when {
            knownByteSize >= 0L -> knownByteSize
            customFile != null -> customFile.length()
            else -> runCatching { context.assets.openFd(BUILTIN_ASSET).length }.getOrDefault(0L)
        }

        val parsedFlags = PerformanceDiagnosticsManager.measureStage(
            toolId = "mapping_index",
            stage = ProcessingStage.PARSING_JSON,
            itemCountProvider = { it.size },
            byteSize = byteSize
        ) {
            val stream = if (isCustom && customFile != null) {
                customFile.inputStream()
            } else {
                context.assets.open(BUILTIN_ASSET)
            }
            stream.use { parseFlagsStreaming(it) }
        }

        val builtIndex = withContext(Dispatchers.Default) {
            PerformanceDiagnosticsManager.measureStage(
                toolId = "mapping_index",
                stage = ProcessingStage.BUILDING_INDEX,
                itemCountProvider = { it.flags.size },
                byteSize = byteSize
            ) {
                MappingIndex.build(
                    flags = parsedFlags,
                    sourceName = sourceName,
                    isCustom = isCustom,
                    fingerprint = fp,
                    byteSize = byteSize
                )
            }
        }

        PerformanceDiagnosticsManager.recordMappingContext(sourceName, fp, cacheHit = false)
        PerformanceDiagnosticsManager.recordFileMetrics(byteSize, builtIndex.flags.size, builtIndex.totalSubFlags)
        persistToRoomSafe(context, sourceType, builtIndex)
        builtIndex
    }

    /**
     * Fault-tolerant streaming parser using Okio + Moshi JsonReader.
     * Handles lenient formatting, skips malformed non-string entries without aborting valid flags.
     */
    fun parseFlagsStreaming(inputStream: InputStream): List<UniversalFlag> {
        val flags = ArrayList<UniversalFlag>(6000)
        inputStream.source().buffer().use { bufferedSource ->
            val reader = JsonReader.of(bufferedSource)
            reader.isLenient = true
            if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
                throw IllegalArgumentException("Mapping JSON must start with a JSON array '['.")
            }
            reader.beginArray()
            while (reader.hasNext()) {
                when (reader.peek()) {
                    JsonReader.Token.STRING -> {
                        val raw = reader.nextString()
                        MetaConfigParser.parseEntry(raw)?.let { flags.add(it) }
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endArray()
        }
        return flags
    }

    fun computeFingerprintForFile(file: File, name: String): String =
        "file:${file.length()}:${file.lastModified()}:$name"

    fun computeFingerprintForBytes(bytes: ByteArray, name: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(bytes, 0, minOf(bytes.size, 16384))
        val hash = md.digest().take(8).joinToString("") { "%02x".format(it) }
        return "bytes:${bytes.size}:$hash:$name"
    }

    private fun computeBuiltInFingerprint(context: Context): String {
        val size = runCatching { context.assets.openFd(BUILTIN_ASSET).length }.getOrDefault(0L)
        return "builtin:$BUILTIN_ASSET:$size:v1"
    }

    private suspend fun persistToRoomSafe(
        context: Context,
        sourceType: String,
        index: MappingIndex
    ) {
        withContext(Dispatchers.IO) {
            runCatching {
                val dao = MetaToolsDatabase.getInstance(context).metaToolsDao()
                val sourceEntity = MappingSourceEntity(
                    sourceType = sourceType,
                    name = index.sourceName,
                    fingerprint = index.fingerprint,
                    byteSize = index.byteSize,
                    universalCount = index.flags.size,
                    subFlagCount = index.totalSubFlags,
                    categoryCount = index.categoriesSummary.size,
                    updatedAt = System.currentTimeMillis()
                )
                val catEntities = index.categoriesSummary.mapIndexed { idx, cat ->
                    val subCount = if (cat.isAllFlagsSpecial) {
                        index.totalSubFlags
                    } else {
                        index.flagsByCategory[cat.id]?.sumOf { it.subFlags.size } ?: 0
                    }
                    MappingCategoryEntity(
                        sourceType = sourceType,
                        categoryName = cat.id,
                        universalCount = cat.flagCount,
                        subFlagCount = subCount,
                        sortOrder = idx
                    )
                }
                val flagEntities = index.flags.mapIndexed { idx, flag ->
                    CachedUniversalFlagEntity(
                        sourceType = sourceType,
                        sortIndex = idx,
                        code = flag.code,
                        name = flag.name,
                        nameLower = flag.name.lowercase(Locale.ROOT),
                        category = flag.category,
                        subCount = flag.subFlags.size,
                        originalEntry = flag.originalEntry
                    )
                }
                dao.replaceMappingSnapshot(sourceEntity, catEntities, flagEntities)
            }
        }
    }
}
