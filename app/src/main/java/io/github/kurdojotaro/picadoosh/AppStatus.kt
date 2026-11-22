package io.github.kurdojotaro.picadoosh

import android.content.Context
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot

internal enum class CatalogDiagnosticStatus {
    NOT_RUN,
    LOADING,
    READY,
    PARTIAL_WINDOW,
    PERMISSION_REQUIRED,
    ACCESS_CHANGED,
    REFRESH_REQUIRED,
    FAILED,
}

internal enum class BackupDiagnosticStatus {
    NOT_RUN,
    RUNNING,
    VERIFIED,
    RESTORED,
    FAILED,
}

internal enum class DiagnosticEventCode {
    PERMISSION_CHANGED,
    CATALOG_CHANGED,
    MODEL_CHANGED,
    AI_TASK_CHANGED,
    BACKUP_CHANGED,
}

internal data class DiagnosticEvent(
    val timestampEpochMillis: Long,
    val code: DiagnosticEventCode,
)

internal data class AppStatusSnapshot(
    val permissionScope: MediaPermissionScope = MediaPermissionScope.NONE,
    val catalogStatus: CatalogDiagnosticStatus = CatalogDiagnosticStatus.NOT_RUN,
    val catalogLoadedCount: Int = 0,
    val catalogTotalCount: Int? = null,
    val modelStatus: LocalAiModelStatus = LocalAiModelStatus.UNCHECKED,
    val aiTaskStatus: LocalAiTaskStatus = LocalAiTaskStatus.IDLE,
    val aiProgressPercent: Int = 0,
    val indexedCount: Int = 0,
    val backupStatus: BackupDiagnosticStatus = BackupDiagnosticStatus.NOT_RUN,
    val updatedAtEpochMillis: Long = 0,
) {
    init {
        require(catalogLoadedCount >= 0)
        require(catalogTotalCount == null || catalogTotalCount >= catalogLoadedCount)
        require(aiProgressPercent in 0..100)
        require(indexedCount >= 0)
        require(updatedAtEpochMillis >= 0)
    }

    fun sameRedactedState(other: AppStatusSnapshot): Boolean =
        copy(updatedAtEpochMillis = 0) == other.copy(updatedAtEpochMillis = 0)
}

internal fun buildAppStatusSnapshot(
    permission: MediaPermissionSnapshot,
    catalogResult: MediaCatalogResult?,
    catalogLoading: Boolean,
    localAiState: LocalAiSearchUiState,
    backupState: BackupUiState,
): AppStatusSnapshot {
    val available = catalogResult as? MediaCatalogResult.Available
    val catalogStatus = when {
        catalogLoading -> CatalogDiagnosticStatus.LOADING
        catalogResult == null -> CatalogDiagnosticStatus.NOT_RUN
        available != null && available.isTruncated -> CatalogDiagnosticStatus.PARTIAL_WINDOW
        available != null -> CatalogDiagnosticStatus.READY
        catalogResult == MediaCatalogResult.PermissionRequired ->
            CatalogDiagnosticStatus.PERMISSION_REQUIRED
        catalogResult == MediaCatalogResult.AccessRevokedOrMissing ->
            CatalogDiagnosticStatus.ACCESS_CHANGED
        catalogResult == MediaCatalogResult.RefreshRequired ->
            CatalogDiagnosticStatus.REFRESH_REQUIRED
        else -> CatalogDiagnosticStatus.FAILED
    }
    val progress = if (localAiState.total <= 0) {
        0
    } else {
        (localAiState.completed * 100 / localAiState.total).coerceIn(0, 100)
    }
    val backupStatus = when {
        backupState.busy -> BackupDiagnosticStatus.RUNNING
        backupState.failure != null -> BackupDiagnosticStatus.FAILED
        backupState.restoreSummary != null -> BackupDiagnosticStatus.RESTORED
        backupState.exportSummary != null -> BackupDiagnosticStatus.VERIFIED
        else -> BackupDiagnosticStatus.NOT_RUN
    }
    return AppStatusSnapshot(
        permissionScope = permission.scope,
        catalogStatus = catalogStatus,
        catalogLoadedCount = available?.items?.size ?: 0,
        catalogTotalCount = available?.totalCount,
        modelStatus = localAiState.modelStatus,
        aiTaskStatus = localAiState.taskStatus,
        aiProgressPercent = progress,
        indexedCount = localAiState.indexedCount,
        backupStatus = backupStatus,
    )
}

/** Stores only redacted status enums, counts, and timestamps for diagnostics/widgets. */
internal class AppStatusStore(
    context: Context,
    private val preferenceName: String = PREFERENCE_NAME,
    private val now: () -> Long = System::currentTimeMillis,
    private val notifyWidgets: (Context) -> Unit = PicadooshWidgetUpdater::updateAll,
) {
    private val applicationContext = context.applicationContext
    private val preferences = applicationContext.getSharedPreferences(preferenceName, Context.MODE_PRIVATE)

    @Synchronized
    fun publish(candidate: AppStatusSnapshot): AppStatusSnapshot {
        val previous = read()
        val retainedBackup = if (
            candidate.backupStatus == BackupDiagnosticStatus.NOT_RUN &&
            previous.backupStatus in setOf(
                BackupDiagnosticStatus.VERIFIED,
                BackupDiagnosticStatus.RESTORED,
            )
        ) {
            previous.backupStatus
        } else {
            candidate.backupStatus
        }
        val effective = coalesceHighFrequencyStatus(
            previous = previous,
            candidate = candidate.copy(backupStatus = retainedBackup),
        )
        if (effective.sameRedactedState(previous)) return previous

        val published = effective.copy(updatedAtEpochMillis = now())
        preferences.edit()
            .putString(KEY_PERMISSION, published.permissionScope.name)
            .putString(KEY_CATALOG, published.catalogStatus.name)
            .putInt(KEY_CATALOG_LOADED, published.catalogLoadedCount)
            .apply {
                if (published.catalogTotalCount == null) remove(KEY_CATALOG_TOTAL)
                else putInt(KEY_CATALOG_TOTAL, published.catalogTotalCount)
            }
            .putString(KEY_MODEL, published.modelStatus.name)
            .putString(KEY_AI_TASK, published.aiTaskStatus.name)
            .putInt(KEY_AI_PROGRESS, published.aiProgressPercent)
            .putInt(KEY_INDEXED_COUNT, published.indexedCount)
            .putString(KEY_BACKUP, published.backupStatus.name)
            .putLong(KEY_UPDATED_AT, published.updatedAtEpochMillis)
            .putString(KEY_EVENTS, updatedEvents(previous, published))
            .apply()
        notifyWidgets(applicationContext)
        return published
    }

    fun read(): AppStatusSnapshot {
        val loadedCount = preferences.getInt(KEY_CATALOG_LOADED, 0).coerceAtLeast(0)
        val totalCount = preferences.takeIf { it.contains(KEY_CATALOG_TOTAL) }
            ?.getInt(KEY_CATALOG_TOTAL, 0)
            ?.coerceAtLeast(loadedCount)
        return AppStatusSnapshot(
            permissionScope = enumValue(KEY_PERMISSION, MediaPermissionScope.NONE),
            catalogStatus = enumValue(KEY_CATALOG, CatalogDiagnosticStatus.NOT_RUN),
            catalogLoadedCount = loadedCount,
            catalogTotalCount = totalCount,
            modelStatus = enumValue(KEY_MODEL, LocalAiModelStatus.UNCHECKED),
            aiTaskStatus = enumValue(KEY_AI_TASK, LocalAiTaskStatus.IDLE),
            aiProgressPercent = preferences.getInt(KEY_AI_PROGRESS, 0).coerceIn(0, 100),
            indexedCount = preferences.getInt(KEY_INDEXED_COUNT, 0).coerceAtLeast(0),
            backupStatus = enumValue(KEY_BACKUP, BackupDiagnosticStatus.NOT_RUN),
            updatedAtEpochMillis = preferences.getLong(KEY_UPDATED_AT, 0).coerceAtLeast(0),
        )
    }

    fun recentEvents(): List<DiagnosticEvent> = preferences.getString(KEY_EVENTS, null)
        .orEmpty()
        .lineSequence()
        .mapNotNull(::parseEvent)
        .toList()

    private fun updatedEvents(
        previous: AppStatusSnapshot,
        next: AppStatusSnapshot,
    ): String {
        val timestamp = next.updatedAtEpochMillis
        val newCodes = buildList {
            if (previous.permissionScope != next.permissionScope) add(DiagnosticEventCode.PERMISSION_CHANGED)
            if (
                previous.catalogStatus != next.catalogStatus ||
                previous.catalogLoadedCount != next.catalogLoadedCount ||
                previous.catalogTotalCount != next.catalogTotalCount
            ) add(DiagnosticEventCode.CATALOG_CHANGED)
            if (previous.modelStatus != next.modelStatus) add(DiagnosticEventCode.MODEL_CHANGED)
            if (
                previous.aiTaskStatus != next.aiTaskStatus ||
                previous.aiProgressPercent != next.aiProgressPercent
            ) add(DiagnosticEventCode.AI_TASK_CHANGED)
            if (previous.backupStatus != next.backupStatus) add(DiagnosticEventCode.BACKUP_CHANGED)
        }
        return (recentEvents() + newCodes.map { DiagnosticEvent(timestamp, it) })
            .takeLast(MAX_EVENTS)
            .joinToString("\n") { event -> "${event.timestampEpochMillis},${event.code.name}" }
    }

    private fun parseEvent(value: String): DiagnosticEvent? {
        val parts = value.split(',', limit = 2)
        val timestamp = parts.getOrNull(0)?.toLongOrNull()?.takeIf { it >= 0 } ?: return null
        val code = parts.getOrNull(1)?.let { enumValueOrNull<DiagnosticEventCode>(it) } ?: return null
        return DiagnosticEvent(timestamp, code)
    }

    private inline fun <reified T : Enum<T>> enumValue(key: String, fallback: T): T =
        preferences.getString(key, null)?.let { enumValueOrNull<T>(it) } ?: fallback

    private companion object {
        const val PREFERENCE_NAME = "picadoosh.redacted_status"
        const val KEY_PERMISSION = "permission"
        const val KEY_CATALOG = "catalog"
        const val KEY_CATALOG_LOADED = "catalog_loaded"
        const val KEY_CATALOG_TOTAL = "catalog_total"
        const val KEY_MODEL = "model"
        const val KEY_AI_TASK = "ai_task"
        const val KEY_AI_PROGRESS = "ai_progress"
        const val KEY_INDEXED_COUNT = "indexed_count"
        const val KEY_BACKUP = "backup"
        const val KEY_UPDATED_AT = "updated_at"
        const val KEY_EVENTS = "events"
        const val MAX_EVENTS = 12
    }
}

/** Limits app-widget writes during large indexing runs to visible percentage changes. */
internal fun coalesceHighFrequencyStatus(
    previous: AppStatusSnapshot,
    candidate: AppStatusSnapshot,
): AppStatusSnapshot = if (
    candidate.aiTaskStatus == LocalAiTaskStatus.INDEXING &&
    previous.aiTaskStatus == LocalAiTaskStatus.INDEXING &&
    candidate.aiProgressPercent == previous.aiProgressPercent
) {
    candidate.copy(indexedCount = previous.indexedCount)
} else {
    candidate
}

private inline fun <reified T : Enum<T>> enumValueOrNull(value: String): T? =
    enumValues<T>().firstOrNull { it.name == value }

internal object DiagnosticReportPresenter {
    fun lines(snapshot: AppStatusSnapshot, events: List<DiagnosticEvent>): List<String> = listOf(
        "Medya erişimi: ${snapshot.permissionScope.displayLabel()}",
        "Katalog: ${snapshot.catalogStatus.displayLabel()} (${snapshot.catalogCountLabel()})",
        "Yerel model: ${snapshot.modelStatus.displayLabel()}",
        "AI görevi: ${snapshot.aiTaskStatus.displayLabel()} • indeks: ${snapshot.indexedCount}",
        "Yedek: ${snapshot.backupStatus.displayLabel()}",
        "Son yerel olay sayısı: ${events.size}",
        "Ağ gönderimi: kapalı",
    )
}

internal fun MediaPermissionScope.displayLabel(): String = when (this) {
    MediaPermissionScope.NONE -> "izin yok"
    MediaPermissionScope.SELECTED -> "yalnız seçili medya"
    MediaPermissionScope.IMAGES_ONLY -> "fotoğraflar"
    MediaPermissionScope.VIDEOS_ONLY -> "videolar"
    MediaPermissionScope.MIXED -> "kısmi"
    MediaPermissionScope.FULL -> "tam"
}

internal fun CatalogDiagnosticStatus.displayLabel(): String = when (this) {
    CatalogDiagnosticStatus.NOT_RUN -> "henüz taranmadı"
    CatalogDiagnosticStatus.LOADING -> "salt okunur taranıyor"
    CatalogDiagnosticStatus.READY -> "güncel"
    CatalogDiagnosticStatus.PARTIAL_WINDOW -> "sayfalı görünüm"
    CatalogDiagnosticStatus.PERMISSION_REQUIRED -> "izin gerekli"
    CatalogDiagnosticStatus.ACCESS_CHANGED -> "erişim değişti"
    CatalogDiagnosticStatus.REFRESH_REQUIRED -> "yenileme gerekli"
    CatalogDiagnosticStatus.FAILED -> "okunamadı"
}

internal fun LocalAiModelStatus.displayLabel(): String = when (this) {
    LocalAiModelStatus.UNCHECKED -> "doğrulanmadı"
    LocalAiModelStatus.VERIFYING -> "doğrulanıyor"
    LocalAiModelStatus.VERIFIED -> "doğrulandı"
    LocalAiModelStatus.INITIALIZING -> "hazırlanıyor"
    LocalAiModelStatus.MISSING -> "bulunamadı"
    LocalAiModelStatus.READY -> "hazır"
    LocalAiModelStatus.INVALID -> "geçersiz"
}

internal fun LocalAiTaskStatus.displayLabel(): String = when (this) {
    LocalAiTaskStatus.IDLE -> "bekliyor"
    LocalAiTaskStatus.INDEXING -> "indeksleniyor"
    LocalAiTaskStatus.PAUSING -> "duraklatılıyor"
    LocalAiTaskStatus.PAUSED -> "duraklatıldı"
    LocalAiTaskStatus.CANCELLING -> "iptal ediliyor"
    LocalAiTaskStatus.SEARCHING -> "aranıyor"
    LocalAiTaskStatus.COMPLETED -> "tamamlandı"
    LocalAiTaskStatus.CANCELLED -> "iptal edildi"
    LocalAiTaskStatus.FAILED -> "başarısız"
}

internal fun BackupDiagnosticStatus.displayLabel(): String = when (this) {
    BackupDiagnosticStatus.NOT_RUN -> "henüz doğrulanmadı"
    BackupDiagnosticStatus.RUNNING -> "işlem sürüyor"
    BackupDiagnosticStatus.VERIFIED -> "son dışa aktarma doğrulandı"
    BackupDiagnosticStatus.RESTORED -> "son geri yükleme tamamlandı"
    BackupDiagnosticStatus.FAILED -> "son işlem başarısız"
}

private fun AppStatusSnapshot.catalogCountLabel(): String = when (val total = catalogTotalCount) {
    null -> "$catalogLoadedCount yüklü"
    else -> "$catalogLoadedCount / $total yüklü"
}
