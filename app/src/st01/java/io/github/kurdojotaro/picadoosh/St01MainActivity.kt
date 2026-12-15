package io.github.kurdojotaro.picadoosh

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.activity.result.contract.ActivityResultContracts
import io.github.kurdojotaro.picadoosh.core.contracts.M0SyntheticMovePolicy
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.ProductionMovePolicy

/** Separate .st01 launcher; the release MainActivity never exposes a move action. */
class St01MainActivity : MainActivity() {
    private val moveLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) onVerifiedMoveResult()
    }

    override fun canMoveSelectedItem(item: MediaCatalogItem): Boolean {
        if (packageName != "io.github.kurdojotaro.picadoosh.st01" ||
            applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0 ||
            item.volumeName != M0SyntheticMovePolicy.EXTERNAL_PRIMARY_VOLUME) return false
        val fixture = M0SyntheticMovePolicy.all.singleOrNull {
            it.mediaKind == item.kind && it.displayName == item.displayName &&
                it.mimeType == item.mimeType && it.sizeBytes == item.sizeBytes
        } ?: return false
        val exactId = if (fixture == M0SyntheticMovePolicy.image) 1000000019L else 1000000023L
        return item.mediaStoreId == exactId && item.relativePath in setOf(
            fixture.sourceRelativePath, ProductionMovePolicy.TARGET_PATH,
        )
    }

    override val onMoveSelectedItem: ((MediaCatalogItem) -> Unit) = { selected ->
        if (canMoveSelectedItem(selected)) {
                moveLauncher.launch(
                    Intent(this, St01ProductionMoveActivity::class.java)
                        .putExtra("selected_uri", selected.contentUri)
                        .putExtra("selected_kind", selected.kind.name)
                        .putExtra("selected_id", selected.mediaStoreId)
                        .putExtra("selected_name", selected.displayName)
                        .putExtra("selected_mime", selected.mimeType)
                        .putExtra("selected_size", selected.sizeBytes)
                        .putExtra("selected_modified", selected.modifiedEpochSeconds)
                        .putExtra("selected_path", selected.relativePath),
                )
        }
    }
}
