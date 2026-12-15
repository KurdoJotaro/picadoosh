package io.github.kurdojotaro.picadoosh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.MoveExperimentUiState
import io.github.kurdojotaro.picadoosh.R

@Composable
fun DeveloperToolsScreen(
    state: MoveExperimentUiState,
    onBack: () -> Unit,
    onDiscoverFixtureImage: () -> Unit,
    onDiscoverFixtureVideo: () -> Unit,
    onSelectMoveTarget: (String) -> Unit,
    onConfirmMove: () -> Unit,
    onDeclineMove: () -> Unit,
    onPrepareUndo: () -> Unit,
    onReconcileMove: () -> Unit,
    selectedFixtureMode: Boolean = false,
    onDiscoverSelectedFixture: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.developer_tools_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.developer_tools_warning), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onBack) { Text(stringResource(R.string.gallery_back)) }
        Text("DEV-04A güvenli taşıma ve geri alma", style = MaterialTheme.typography.titleMedium)
        Text(
            "Yalnız ayrı fixture uygulamasının doğrulanmış tek bir sentetik öğesi kullanılabilir. " +
                "Dosya kopyalanmaz veya silinmez; yalnız klasör konumu değişir. " +
                "Uygulama onayı ve Android sistem onayı ayrıdır.",
            style = MaterialTheme.typography.bodySmall,
        )
        if (selectedFixtureMode) Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy,
            onClick = onDiscoverSelectedFixture,
        ) { Text("Seçili sentetik öğeyi doğrula") }
        if (!selectedFixtureMode) Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy,
            onClick = onDiscoverFixtureImage,
        ) { Text("Sentetik fotoğrafı doğrula") }
        if (!selectedFixtureMode) Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.busy,
            onClick = onDiscoverFixtureVideo,
        ) { Text("Sentetik videoyu doğrula") }
        state.sourceSummary?.let { Text("Kaynak: $it", style = MaterialTheme.typography.bodySmall) }
        if (state.canSelectTarget) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy,
                onClick = { onSelectMoveTarget("ST-01-A") },
            ) { Text("A: DCIM/Silinecekler/") }
            if (!selectedFixtureMode) Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy,
                onClick = { onSelectMoveTarget("ST-01-B") },
            ) { Text("B: medya türü/Silinecekler/") }
        }
        state.targetSummary?.let { Text("Hedef: $it", style = MaterialTheme.typography.bodySmall) }
        if (state.canConfirm) {
            Button(modifier = Modifier.fillMaxWidth(), onClick = onConfirmMove) {
                Text(
                    if (state.selectedTargetOption == "UNDO-FIXTURE-SOURCE") {
                        "Bu tek öğeyi geri almayı açıkça onayla"
                    } else {
                        "Bu tek öğeyi taşımayı açıkça onayla"
                    },
                )
            }
        }
        if (state.canDecline) {
            TextButton(modifier = Modifier.fillMaxWidth(), onClick = onDeclineMove) {
                Text("Vazgeç — medya değişmeyecek")
            }
        }
        if (state.canPrepareUndo) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy,
                onClick = onPrepareUndo,
            ) { Text("Geri alma özetini hazırla") }
        }
        if (state.canReconcile) {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.busy,
                onClick = onReconcileMove,
            ) { Text("Belirsiz işlemi salt-okunur uzlaştır") }
        }
        if (state.busy) CircularProgressIndicator()
        Text("İşlem durumu", style = MaterialTheme.typography.titleSmall)
        Text(state.status, style = MaterialTheme.typography.bodyMedium)
    }
}
