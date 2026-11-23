package io.github.kurdojotaro.picadoosh

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.kurdojotaro.picadoosh.core.contracts.AppDestination

enum class PicadooshWidgetKind(
    val destination: AppDestination,
    val layoutId: Int,
    val requestCode: Int,
) {
    MINIMAL(AppDestination.GALLERY, R.layout.widget_picadoosh_minimal, 4101),
    PROGRESS(AppDestination.SMART, R.layout.widget_picadoosh_progress, 4102),
    DIAGNOSTICS(AppDestination.SETTINGS, R.layout.widget_picadoosh_diagnostics, 4103),
}

internal data class WidgetStatusText(
    val title: String,
    val status: String,
    val detail: String,
)

internal object WidgetStatusPresenter {
    private const val STALE_AFTER_MILLIS = 30 * 60 * 1000L

    fun present(
        kind: PicadooshWidgetKind,
        snapshot: AppStatusSnapshot,
        nowEpochMillis: Long,
    ): WidgetStatusText {
        val freshness = when {
            snapshot.updatedAtEpochMillis == 0L -> "Uygulamayı açarak durumu yenileyin"
            nowEpochMillis - snapshot.updatedAtEpochMillis > STALE_AFTER_MILLIS ->
                "Son durum güncel olmayabilir"
            else -> "Yerel durum güncel"
        }
        return when (kind) {
            PicadooshWidgetKind.MINIMAL -> WidgetStatusText(
                title = "Picadoosh",
                status = if (snapshot.permissionScope.canReadMedia()) "Galeri hazır" else "Medya izni gerekli",
                detail = freshness,
            )
            PicadooshWidgetKind.PROGRESS -> WidgetStatusText(
                title = "Picadoosh • Akıllı",
                status = when (snapshot.aiTaskStatus) {
                    LocalAiTaskStatus.INDEXING,
                    LocalAiTaskStatus.PAUSING,
                    LocalAiTaskStatus.PAUSED,
                    LocalAiTaskStatus.CANCELLING,
                    -> "${snapshot.aiTaskStatus.displayLabel()} • %${snapshot.aiProgressPercent}"
                    else -> "İndeks: ${snapshot.indexedCount} • ${snapshot.aiTaskStatus.displayLabel()}"
                },
                detail = "Otomatik çalışma kapalı; $freshness",
            )
            PicadooshWidgetKind.DIAGNOSTICS -> WidgetStatusText(
                title = "Picadoosh • Durum",
                status = "İzin: ${snapshot.permissionScope.displayLabel()} • ${snapshot.catalogStatus.displayLabel()}",
                detail = "Model: ${snapshot.modelStatus.displayLabel()} • Yedek: ${snapshot.backupStatus.displayLabel()} • $freshness",
            )
        }
    }

    private fun io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope.canReadMedia(): Boolean =
        this != io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope.NONE
}

internal object PicadooshWidgetViews {
    fun create(
        context: Context,
        kind: PicadooshWidgetKind,
        snapshot: AppStatusSnapshot,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): RemoteViews {
        val text = WidgetStatusPresenter.present(kind, snapshot, nowEpochMillis)
        return RemoteViews(context.packageName, kind.layoutId).apply {
            setTextViewText(R.id.widget_title, text.title)
            setTextViewText(R.id.widget_status, text.status)
            setTextViewText(R.id.widget_detail, text.detail)
            setOnClickPendingIntent(R.id.widget_root, launchIntent(context, kind))
        }
    }

    private fun launchIntent(context: Context, kind: PicadooshWidgetKind): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_FROM_WIDGET
            putExtra(EXTRA_WIDGET_DESTINATION, kind.destination.name)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            kind.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

internal object PicadooshWidgetUpdater {
    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        update(context, manager, MinimalPicadooshWidgetProvider::class.java, PicadooshWidgetKind.MINIMAL)
        update(context, manager, ProgressPicadooshWidgetProvider::class.java, PicadooshWidgetKind.PROGRESS)
        update(
            context,
            manager,
            DiagnosticsPicadooshWidgetProvider::class.java,
            PicadooshWidgetKind.DIAGNOSTICS,
        )
    }

    fun requestPin(context: Context, kind: PicadooshWidgetKind): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return manager.requestPinAppWidget(ComponentName(context, kind.providerClass()), null, null)
    }

    private fun update(
        context: Context,
        manager: AppWidgetManager,
        providerClass: Class<out AppWidgetProvider>,
        kind: PicadooshWidgetKind,
    ) {
        val component = ComponentName(context, providerClass)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return
        val snapshot = AppStatusStore(context).read()
        ids.forEach { id -> manager.updateAppWidget(id, PicadooshWidgetViews.create(context, kind, snapshot)) }
    }

    private fun PicadooshWidgetKind.providerClass(): Class<out AppWidgetProvider> = when (this) {
        PicadooshWidgetKind.MINIMAL -> MinimalPicadooshWidgetProvider::class.java
        PicadooshWidgetKind.PROGRESS -> ProgressPicadooshWidgetProvider::class.java
        PicadooshWidgetKind.DIAGNOSTICS -> DiagnosticsPicadooshWidgetProvider::class.java
    }
}

abstract class BasePicadooshWidgetProvider(
    private val kind: PicadooshWidgetKind,
) : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val snapshot = AppStatusStore(context).read()
        appWidgetIds.forEach { appWidgetId ->
            appWidgetManager.updateAppWidget(
                appWidgetId,
                PicadooshWidgetViews.create(context, kind, snapshot),
            )
        }
    }
}

class MinimalPicadooshWidgetProvider : BasePicadooshWidgetProvider(PicadooshWidgetKind.MINIMAL)

class ProgressPicadooshWidgetProvider : BasePicadooshWidgetProvider(PicadooshWidgetKind.PROGRESS)

class DiagnosticsPicadooshWidgetProvider :
    BasePicadooshWidgetProvider(PicadooshWidgetKind.DIAGNOSTICS)

internal const val ACTION_OPEN_FROM_WIDGET = "io.github.kurdojotaro.picadoosh.OPEN_FROM_WIDGET"
internal const val EXTRA_WIDGET_DESTINATION = "io.github.kurdojotaro.picadoosh.widget.DESTINATION"
