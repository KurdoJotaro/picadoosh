package io.github.kurdojotaro.picadoosh

import android.content.Context
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogFilter
import java.nio.charset.StandardCharsets
import java.util.Base64

internal class ProductPreferenceStore(
    context: Context,
    preferenceName: String = PREFERENCES,
) {
    private val preferences = context.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)

    fun loadActiveCriteria(): GalleryFilterCriteria =
        preferences.getString(ACTIVE_FILTER, null)?.let(ProductPreferenceCodec::decodeCriteria)
            ?: GalleryFilterCriteria()

    fun saveActiveCriteria(criteria: GalleryFilterCriteria) {
        preferences.edit().putString(ACTIVE_FILTER, ProductPreferenceCodec.encodeCriteria(criteria)).apply()
    }

    fun loadSavedFilters(): List<SavedGalleryFilter> = preferences.getStringSet(SAVED_FILTERS, emptySet())
        .orEmpty().mapNotNull(ProductPreferenceCodec::decodeSaved).sortedBy { it.name.lowercase() }

    fun saveSavedFilters(filters: List<SavedGalleryFilter>) {
        preferences.edit().putStringSet(
            SAVED_FILTERS,
            filters.mapTo(linkedSetOf(), ProductPreferenceCodec::encodeSaved),
        ).apply()
    }

    fun loadScanScope(): AiScanScope = AiScanScope(
        preferences.getStringSet(EXCLUDED_SCAN_SOURCES, emptySet()).orEmpty(),
    )

    fun saveScanScope(scope: AiScanScope) {
        preferences.edit().putStringSet(EXCLUDED_SCAN_SOURCES, scope.excludedSourceKeys).apply()
    }

    private companion object {
        const val PREFERENCES = "product_preferences_v1"
        const val ACTIVE_FILTER = "active_gallery_filter"
        const val SAVED_FILTERS = "saved_gallery_filters"
        const val EXCLUDED_SCAN_SOURCES = "excluded_ai_scan_sources"
    }
}

internal object ProductPreferenceCodec {
    fun encodeCriteria(criteria: GalleryFilterCriteria): String = listOf(
        criteria.mediaFilter.name,
        criteria.dateFilter.name,
        encodeSet(criteria.sourceKeys),
        encodeSet(criteria.categoryIds),
    ).joinToString("|")

    fun decodeCriteria(value: String): GalleryFilterCriteria? = runCatching {
        val parts = value.split('|')
        require(parts.size == 4)
        GalleryFilterCriteria(
            mediaFilter = MediaCatalogFilter.valueOf(parts[0]),
            dateFilter = GalleryDateFilter.valueOf(parts[1]),
            sourceKeys = decodeSet(parts[2]),
            categoryIds = decodeSet(parts[3]),
        )
    }.getOrNull()

    fun encodeSaved(filter: SavedGalleryFilter): String =
        "${encode(filter.id)}|${encode(filter.name)}|${encode(encodeCriteria(filter.criteria))}"

    fun decodeSaved(value: String): SavedGalleryFilter? = runCatching {
        val parts = value.split('|')
        require(parts.size == 3)
        SavedGalleryFilter(
            id = decode(parts[0]),
            name = decode(parts[1]),
            criteria = requireNotNull(decodeCriteria(decode(parts[2]))),
        )
    }.getOrNull()

    private fun encodeSet(values: Set<String>): String = values.sorted().joinToString(",", transform = ::encode)
    private fun decodeSet(value: String): Set<String> = if (value.isEmpty()) emptySet() else value
        .split(',').mapTo(linkedSetOf(), ::decode)
    private fun encode(value: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))
    private fun decode(value: String): String = String(
        Base64.getUrlDecoder().decode(value),
        StandardCharsets.UTF_8,
    )
}
