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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.R
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogResult
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionChange
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionScope
import io.github.kurdojotaro.picadoosh.core.contracts.MediaPermissionSnapshot

@Composable
fun GalleryEmptyScreen(
    permission: MediaPermissionSnapshot,
    permissionChange: MediaPermissionChange,
    catalogResult: MediaCatalogResult?,
    catalogLoading: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.gallery_title),
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                text = permission.summaryText(),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = permission.detailText(),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.media_permission_rationale),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (permissionChange != MediaPermissionChange.INITIAL &&
                permissionChange != MediaPermissionChange.UNCHANGED
            ) {
                Text(
                    text = permissionChange.messageText(),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = onRequestPermission,
            ) {
                Text(stringResource(R.string.media_permission_manage))
            }
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = permission.canReadVisualMedia && !catalogLoading,
                onClick = onRefreshCatalog,
            ) {
                Text(stringResource(R.string.media_catalog_refresh))
            }
            if (catalogLoading) {
                CircularProgressIndicator()
                Text(stringResource(R.string.media_catalog_loading))
            }
            CatalogResultContent(catalogResult)
        }
    }
}

@Composable
private fun CatalogResultContent(result: MediaCatalogResult?) {
    when (result) {
        null -> Text(stringResource(R.string.media_catalog_not_started))
        MediaCatalogResult.PermissionRequired -> Text(stringResource(R.string.media_permission_required))
        MediaCatalogResult.AccessRevokedOrMissing -> Text(
            stringResource(R.string.media_access_revoked_or_missing),
            color = MaterialTheme.colorScheme.error,
        )
        MediaCatalogResult.RefreshRequired -> Text(
            stringResource(R.string.media_catalog_refresh_required),
            color = MaterialTheme.colorScheme.primary,
        )
        MediaCatalogResult.QueryFailed -> Text(
            stringResource(R.string.media_catalog_failed),
            color = MaterialTheme.colorScheme.error,
        )
        is MediaCatalogResult.Available -> {
            if (result.items.isEmpty()) {
                Text(stringResource(R.string.media_catalog_empty))
            } else {
                Text(
                    text = stringResource(R.string.media_catalog_count, result.items.size),
                    style = MaterialTheme.typography.titleMedium,
                )
                result.items.take(DISPLAY_ITEM_LIMIT).forEach { item ->
                    val kind = if (item.kind == MediaKind.IMAGE) {
                        stringResource(R.string.media_kind_image)
                    } else {
                        stringResource(R.string.media_kind_video)
                    }
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        text = "$kind • ID ${item.mediaStoreId} • ${item.volumeName} • ${item.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaPermissionSnapshot.summaryText(): String = when (scope) {
    MediaPermissionScope.NONE -> stringResource(R.string.media_scope_none)
    MediaPermissionScope.SELECTED -> stringResource(R.string.media_scope_selected)
    MediaPermissionScope.IMAGES_ONLY -> stringResource(R.string.media_scope_images)
    MediaPermissionScope.VIDEOS_ONLY -> stringResource(R.string.media_scope_videos)
    MediaPermissionScope.MIXED -> stringResource(R.string.media_scope_mixed)
    MediaPermissionScope.FULL -> stringResource(R.string.media_scope_full)
}

@Composable
private fun MediaPermissionSnapshot.detailText(): String = stringResource(
    R.string.media_scope_detail,
    fullImageAccess.yesNoText(),
    fullVideoAccess.yesNoText(),
    selectedVisualAccess.yesNoText(),
)

@Composable
private fun Boolean.yesNoText(): String = if (this) {
    stringResource(R.string.yes)
} else {
    stringResource(R.string.no)
}

@Composable
private fun MediaPermissionChange.messageText(): String = when (this) {
    MediaPermissionChange.INITIAL,
    MediaPermissionChange.UNCHANGED,
    -> ""
    MediaPermissionChange.GRANTED -> stringResource(R.string.media_permission_granted)
    MediaPermissionChange.REVOKED -> stringResource(R.string.media_permission_revoked)
    MediaPermissionChange.SCOPE_CHANGED -> stringResource(R.string.media_permission_changed)
}

private const val DISPLAY_ITEM_LIMIT = 8
