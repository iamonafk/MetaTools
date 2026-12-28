package com.example.data.registry

import com.example.model.FeatureModuleId
import com.example.model.FeatureRecord

/**
 * Unified lazy singleton aggregating all audited MetaTools Central Feature Registry records.
 * Never double-counts records and never inserts filler items.
 */
object FeatureRegistryCatalog {

    val allRecords: List<FeatureRecord> by lazy {
        buildCoreModuleRecords() + buildToolModuleRecords()
    }

    val recordById: Map<String, FeatureRecord> by lazy {
        allRecords.associateBy { it.id }
    }

    fun recordsForModule(module: FeatureModuleId): List<FeatureRecord> =
        allRecords.filter { it.module == module }

    fun categoriesForModule(module: FeatureModuleId?): List<String> =
        (if (module == null) allRecords else recordsForModule(module))
            .map { it.category }
            .distinct()
            .sorted()
}
