package com.example.data.devoptions

import com.example.model.DevCategoryDef
import com.example.model.DevCategoryGroup
import com.example.model.DevSettingDef

/**
 * Unified read-only registry combining:
 * - Core Catalog (Parts 1 & 2): 54+ core categories, 1,080+ unique settings
 * - Extended Catalog (Parts 1 & 2): 60+ extended inspector/tool/lab categories, 1,100+ additional unique settings
 * Total: 110+ dedicated categories and 2,180+ genuinely unique settings.
 */
object DevOptionsRegistry {

    val categories: List<DevCategoryDef>
    val settings: List<DevSettingDef>
    val categoryById: Map<String, DevCategoryDef>
    val settingById: Map<String, DevSettingDef>
    val settingsByCategory: Map<String, List<DevSettingDef>>
    val defaultValues: Map<String, String>
    val coreCount: Int
    val extendedCount: Int

    init {
        val coreBuilder = DevCatalogBuilder(isExtended = false)
        buildCoreCatalogPart1(coreBuilder)
        buildCoreCatalogPart2(coreBuilder)

        val extBuilder = DevCatalogBuilder(isExtended = true)
        buildExtendedCatalogPart1(extBuilder)
        buildExtendedCatalogPart2(extBuilder)

        val seenCatIds = LinkedHashSet<String>()
        val dedupCats = ArrayList<DevCategoryDef>(coreBuilder.categories.size + extBuilder.categories.size)
        for (c in coreBuilder.categories + extBuilder.categories) {
            if (seenCatIds.add(c.id)) dedupCats.add(c)
        }

        val seenSettingIds = LinkedHashSet<String>()
        val dedupSettings = ArrayList<DevSettingDef>(coreBuilder.settings.size + extBuilder.settings.size)
        var coreC = 0
        var extC = 0
        for (s in coreBuilder.settings) {
            if (seenSettingIds.add(s.id)) {
                dedupSettings.add(s)
                coreC++
            }
        }
        for (s in extBuilder.settings) {
            if (seenSettingIds.add(s.id)) {
                dedupSettings.add(s)
                extC++
            }
        }

        categories = dedupCats
        settings = dedupSettings
        coreCount = coreC
        extendedCount = extC
        categoryById = categories.associateBy { it.id }
        settingById = settings.associateBy { it.id }
        settingsByCategory = settings.groupBy { it.categoryId }
        defaultValues = settings.associate { it.id to it.defaultValue }
    }

    fun totalCategories(): Int = categories.size
    fun totalSettings(): Int = settings.size

    fun categoriesInGroup(group: DevCategoryGroup): List<DevCategoryDef> =
        categories.filter { it.group == group }

    fun settingsForCategory(categoryId: String): List<DevSettingDef> =
        settingsByCategory[categoryId].orEmpty()

    fun getSetting(id: String): DevSettingDef? = settingById[id]

    fun getCategory(id: String): DevCategoryDef? = categoryById[id]

    fun defaultOf(id: String): String = settingById[id]?.defaultValue ?: ""

    fun isDependencySatisfied(
        setting: DevSettingDef,
        currentValues: Map<String, String>
    ): Boolean {
        val depId = setting.dependsOnId ?: return true
        val expected = setting.dependsOnValue ?: "true"
        val actual = currentValues[depId] ?: defaultOf(depId)
        return actual.equals(expected, ignoreCase = true)
    }

    fun dependentsOf(settingId: String): List<DevSettingDef> =
        settings.filter { it.dependsOnId == settingId }

    fun allDependencies(): List<Pair<DevSettingDef, DevSettingDef>> =
        settings.mapNotNull { child ->
            val pId = child.dependsOnId ?: return@mapNotNull null
            val parent = settingById[pId] ?: return@mapNotNull null
            parent to child
        }

    fun duplicateIdsDetected(): List<String> {
        val coreBuilder = DevCatalogBuilder(isExtended = false)
        buildCoreCatalogPart1(coreBuilder)
        buildCoreCatalogPart2(coreBuilder)
        val extBuilder = DevCatalogBuilder(isExtended = true)
        buildExtendedCatalogPart1(extBuilder)
        buildExtendedCatalogPart2(extBuilder)
        val counts = HashMap<String, Int>()
        for (s in coreBuilder.settings + extBuilder.settings) {
            counts[s.id] = (counts[s.id] ?: 0) + 1
        }
        return counts.filter { it.value > 1 }.keys.toList()
    }
}
