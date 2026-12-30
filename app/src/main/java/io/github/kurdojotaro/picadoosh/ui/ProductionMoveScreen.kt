package io.github.kurdojotaro.picadoosh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.ProductionMoveHistoryItem
import io.github.kurdojotaro.picadoosh.ProductionMovePhase
import io.github.kurdojotaro.picadoosh.ProductionMoveUiState
import io.github.kurdojotaro.picadoosh.core.contracts.MoveItemOutcome
import io.github.kurdojotaro.picadoosh.core.contracts.MoveScope

/** One-item review; the controller alone decides whether approval may reach the Android dialog. */
@Composable
internal fun ProductionMoveScreen(
    state: ProductionMoveUiState,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    onDecline: () -> Unit,
    onUndo: (MoveScope) -> Unit,
    onReconcile: (MoveScope) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedButton(onClick = onBack) { Text("Geri") }
        Text("Silinecekler'e taşı", style = MaterialTheme.typography.headlineSmall)
        Text(state.message)
        if (state.itemName != null) {
            Text("Öğe: ${state.itemName}")
            Text("Kaynak: ${state.sourcePath}")
            Text("Hedef: ${state.targetPath}")
            Text("Medya kimliği: ${state.volumeName} / ${state.mediaStoreId}")
            Text("Sahip: ${state.ownerPackageName}")
            Text("Yalnız bu öğe için uygulama ve Android onayları ayrıdır.")
        }
        if (state.canConfirm) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onConfirm) { Text("Bu öğeyi açıkça onayla") }
                OutlinedButton(onClick = onDecline) { Text("Vazgeç") }
            }
        }
        if (state.phase == ProductionMovePhase.UNKNOWN) {
            Text("İşlem belirsiz; yeniden taşıma yapılmaz. Geçmişten yalnız son durumu sorgulayın.")
        }
        Text("İşlem geçmişi", style = MaterialTheme.typography.titleMedium)
        if (state.history.isEmpty()) Text("Bu kurulumda kayıtlı işlem yok.")
        state.history.forEach { item ->
            ProductionMoveHistoryRow(item, onUndo, onReconcile)
        }
    }
}

@Composable
private fun ProductionMoveHistoryRow(
    item: ProductionMoveHistoryItem,
    onUndo: (MoveScope) -> Unit,
    onReconcile: (MoveScope) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text("${item.displayName} · ${item.outcome}")
        Text("${item.sourcePath} → ${item.targetPath}")
        if (item.outcome == MoveItemOutcome.SUCCEEDED && !item.isUndo) {
            OutlinedButton(onClick = { onUndo(item.scope) }) {
                Text("Yeni onaylarla geri al")
            }
        } else if (item.canReconcile) {
            OutlinedButton(onClick = { onReconcile(item.scope) }) {
                Text("Son durumu yalnız sorgula")
            }
        }
    }
}
