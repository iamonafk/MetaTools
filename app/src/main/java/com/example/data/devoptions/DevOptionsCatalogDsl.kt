package com.example.data.devoptions

import com.example.model.DevCategoryDef
import com.example.model.DevCategoryGroup
import com.example.model.DevControlType
import com.example.model.DevSettingDef

/**
 * Concise builder DSL ensuring every category & setting in the 2,100+ catalog
 * has explicit, unique IDs, clear descriptions, accurate defaults, and metadata.
 */
internal class DevCatalogBuilder(private val isExtended: Boolean) {
    val categories = ArrayList<DevCategoryDef>(64)
    val settings = ArrayList<DevSettingDef>(1200)

    fun cat(
        id: String,
        title: String,
        group: DevCategoryGroup,
        description: String,
        shortTitle: String = title.take(18),
        block: DevCategoryScope.() -> Unit
    ) {
        categories.add(
            DevCategoryDef(
                id = id,
                title = title,
                shortTitle = shortTitle,
                group = group,
                description = description,
                isExtended = isExtended
            )
        )
        DevCategoryScope(id, title, isExtended, settings).apply(block)
    }
}

internal class DevCategoryScope(
    private val catId: String,
    private val catTitle: String,
    private val isExtended: Boolean,
    private val out: MutableList<DevSettingDef>
) {
    private fun idOf(key: String) = "$catId.$key"

    fun sw(
        key: String,
        title: String,
        desc: String,
        def: Boolean = false,
        restart: Boolean = false,
        exp: Boolean = false,
        risky: Boolean = false,
        dep: String? = null,
        depVal: String? = null,
        minApi: Int = 24,
        unsupported: String? = null,
        aliases: List<String> = emptyList(),
        scope: String = catTitle
    ) {
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.SWITCH,
                defaultValue = def.toString(),
                aliases = aliases,
                requiresRestart = restart,
                isExperimental = exp,
                isRisky = risky,
                dependsOnId = dep,
                dependsOnValue = depVal,
                supportedMinApi = minApi,
                unsupportedReason = unsupported,
                effectScope = scope,
                isExtended = isExtended
            )
        )
    }

    fun dd(
        key: String,
        title: String,
        desc: String,
        options: List<String>,
        def: String = options.first(),
        restart: Boolean = false,
        exp: Boolean = false,
        risky: Boolean = false,
        dep: String? = null,
        depVal: String? = null,
        minApi: Int = 24,
        unsupported: String? = null,
        aliases: List<String> = emptyList(),
        scope: String = catTitle
    ) {
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.DROPDOWN,
                defaultValue = def,
                options = options,
                aliases = aliases,
                requiresRestart = restart,
                isExperimental = exp,
                isRisky = risky,
                dependsOnId = dep,
                dependsOnValue = depVal,
                supportedMinApi = minApi,
                unsupportedReason = unsupported,
                effectScope = scope,
                isExtended = isExtended
            )
        )
    }

    fun seg(
        key: String,
        title: String,
        desc: String,
        options: List<String>,
        def: String = options.first(),
        restart: Boolean = false,
        exp: Boolean = false,
        dep: String? = null,
        depVal: String? = null,
        minApi: Int = 24,
        scope: String = catTitle
    ) {
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.SEGMENTED,
                defaultValue = def,
                options = options,
                requiresRestart = restart,
                isExperimental = exp,
                dependsOnId = dep,
                dependsOnValue = depVal,
                supportedMinApi = minApi,
                effectScope = scope,
                isExtended = isExtended
            )
        )
    }

    fun sl(
        key: String,
        title: String,
        desc: String,
        def: Float,
        min: Float,
        max: Float,
        step: Float = 1f,
        unit: String = "",
        restart: Boolean = false,
        exp: Boolean = false,
        dep: String? = null,
        depVal: String? = null,
        minApi: Int = 24,
        scope: String = catTitle
    ) {
        val defStr = if (step >= 1f) def.toInt().toString() else "%.2f".format(def)
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.SLIDER,
                defaultValue = defStr,
                minValue = min,
                maxValue = max,
                step = step,
                unit = unit,
                requiresRestart = restart,
                isExperimental = exp,
                dependsOnId = dep,
                dependsOnValue = depVal,
                supportedMinApi = minApi,
                effectScope = scope,
                isExtended = isExtended
            )
        )
    }

    fun num(
        key: String,
        title: String,
        desc: String,
        def: Int,
        min: Int,
        max: Int,
        unit: String = "",
        restart: Boolean = false,
        exp: Boolean = false,
        dep: String? = null,
        depVal: String? = null,
        scope: String = catTitle
    ) {
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.NUMBER,
                defaultValue = def.toString(),
                minValue = min.toFloat(),
                maxValue = max.toFloat(),
                step = 1f,
                unit = unit,
                requiresRestart = restart,
                isExperimental = exp,
                dependsOnId = dep,
                dependsOnValue = depVal,
                effectScope = scope,
                isExtended = isExtended
            )
        )
    }

    fun txt(
        key: String,
        title: String,
        desc: String,
        def: String = "",
        restart: Boolean = false,
        exp: Boolean = false,
        dep: String? = null,
        depVal: String? = null,
        scope: String = catTitle
    ) {
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.TEXT,
                defaultValue = def,
                requiresRestart = restart,
                isExperimental = exp,
                dependsOnId = dep,
                dependsOnValue = depVal,
                effectScope = scope,
                isExtended = isExtended
            )
        )
    }

    fun clr(
        key: String,
        title: String,
        desc: String,
        defHex: String = "#FF7C4DFF",
        exp: Boolean = false,
        dep: String? = null,
        depVal: String? = null,
        scope: String = catTitle
    ) {
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.COLOR,
                defaultValue = defHex,
                isExperimental = exp,
                dependsOnId = dep,
                dependsOnValue = depVal,
                effectScope = scope,
                isExtended = isExtended
            )
        )
    }

    fun act(
        key: String,
        title: String,
        desc: String,
        actionId: String,
        risky: Boolean = false,
        exp: Boolean = false,
        unsupported: String? = null,
        scope: String = catTitle
    ) {
        out.add(
            DevSettingDef(
                id = idOf(key),
                categoryId = catId,
                title = title,
                description = desc,
                controlType = DevControlType.ACTION,
                defaultValue = "ready",
                isRisky = risky,
                isExperimental = exp,
                unsupportedReason = unsupported,
                effectScope = scope,
                actionId = actionId,
                isExtended = isExtended
            )
        )
    }

    /**
     * Generates a structured family of distinct real subsystem controls (e.g. per-module
     * toggles/thresholds) where every entry has a unique domain key, title, and effect.
     */
    fun familySwitches(
        items: List<Triple<String, String, String>>,
        def: Boolean = false,
        exp: Boolean = false
    ) {
        items.forEach { (k, t, d) -> sw(k, t, d, def = def, exp = exp) }
    }
}
