package io.github.kurdojotaro.picadoosh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.AppStatusSnapshot
import io.github.kurdojotaro.picadoosh.DiagnosticEvent
import io.github.kurdojotaro.picadoosh.DiagnosticReportPresenter
import io.github.kurdojotaro.picadoosh.PicadooshWidgetKind
import io.github.kurdojotaro.picadoosh.R
import io.github.kurdojotaro.picadoosh.displayLabel

@Composable
internal fun DiagnosticsSettingsSection(
    status: AppStatusSnapshot,
    events: List<DiagnosticEvent>,
    widgetPinSupported: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onPinWidget: (PicadooshWidgetKind) -> Boolean,
) {
    var reportVisible by remember { mutableStateOf(false) }
    var widgetRequestSucceeded by remember { mutableStateOf<Boolean?>(null) }

    Text(
        stringResource(R.string.settings_media_controls_title),
        style = MaterialTheme.typography.titleLarge,
    )
    Text(
        stringResource(
            R.string.settings_media_controls_summary,
            status.permissionScope.displayLabel(),
            status.catalogStatus.displayLabel(),
        ),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onRequestPermission) {
            Text(stringResource(R.string.media_permission_manage))
        }
        Button(onClick = onRefreshCatalog) {
            Text(stringResource(R.string.media_catalog_refresh))
        }
    }

    Text(
        stringResource(R.string.settings_diagnostics_title),
        style = MaterialTheme.typography.titleLarge,
    )
    Text(stringResource(R.string.settings_diagnostics_summary))
    Text(stringResource(R.string.settings_diagnostics_network_off))
    TextButton(onClick = { reportVisible = !reportVisible }) {
        Text(
            stringResource(
                if (reportVisible) {
                    R.string.settings_diagnostics_hide
                } else {
                    R.string.settings_diagnostics_preview
                },
            ),
        )
    }
    if (reportVisible) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DiagnosticReportPresenter.lines(status, events).forEach { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    Text(
        stringResource(R.string.settings_widgets_title),
        style = MaterialTheme.typography.titleLarge,
    )
    Text(stringResource(R.string.settings_widgets_summary))
    if (widgetPinSupported) {
        WidgetPinButton(
            label = stringResource(R.string.settings_widget_pin_minimal),
            onClick = { widgetRequestSucceeded = onPinWidget(PicadooshWidgetKind.MINIMAL) },
        )
        WidgetPinButton(
            label = stringResource(R.string.settings_widget_pin_progress),
            onClick = { widgetRequestSucceeded = onPinWidget(PicadooshWidgetKind.PROGRESS) },
        )
        WidgetPinButton(
            label = stringResource(R.string.settings_widget_pin_diagnostics),
            onClick = { widgetRequestSucceeded = onPinWidget(PicadooshWidgetKind.DIAGNOSTICS) },
        )
        widgetRequestSucceeded?.let { succeeded ->
            Text(
                stringResource(
                    if (succeeded) {
                        R.string.settings_widget_pin_requested
                    } else {
                        R.string.settings_widget_pin_failed
                    },
                ),
            )
        }
    } else {
        Text(stringResource(R.string.settings_widget_pin_unsupported))
    }
}

@Composable
private fun WidgetPinButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label)
    }
}
