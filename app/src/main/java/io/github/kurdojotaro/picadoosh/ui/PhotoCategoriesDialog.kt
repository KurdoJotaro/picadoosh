package io.github.kurdojotaro.picadoosh.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.CategoryUiFailure
import io.github.kurdojotaro.picadoosh.PhotoCategoryEditor
import io.github.kurdojotaro.picadoosh.PhotoCategoryMembership
import io.github.kurdojotaro.picadoosh.R
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId

@Composable
internal fun PhotoCategoriesDialog(
    editor: PhotoCategoryEditor,
    onDismiss: () -> Unit,
    onSave: (Set<UserCategoryId>) -> Unit,
) {
    var selected by remember(editor.item, editor.choices) { mutableStateOf(emptySet<UserCategoryId>()) }
    AlertDialog(
        onDismissRequest = { if (!editor.loading) onDismiss() },
        title = { Text(stringResource(R.string.photo_categories_action)) },
        text = {
            Column {
                val message = when {
                    editor.saved -> R.string.photo_categories_saved
                    editor.failure == CategoryUiFailure.STALE_MEDIA -> R.string.photo_categories_unavailable
                    editor.failure == CategoryUiFailure.DECISION_CONFLICT -> R.string.photo_categories_conflict
                    editor.failure != null -> R.string.photo_categories_store_failure
                    editor.loading -> R.string.photo_categories_loading
                    editor.choices.isEmpty() -> R.string.photo_categories_empty
                    else -> R.string.photo_categories_description
                }
                Text(
                    stringResource(message),
                    color = if (editor.failure != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                )
                if (editor.loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                LazyColumn(modifier = Modifier.heightIn(max = 256.dp).fillMaxWidth()) {
                    items(editor.choices, key = { it.category.id.value }) { choice ->
                        val id = choice.category.id
                        val checked = choice.membership == PhotoCategoryMembership.MEMBER || id in selected
                        val editable = choice.membership == PhotoCategoryMembership.AVAILABLE &&
                            !editor.loading && !editor.saved
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(checked, enabled = editable, role = Role.Checkbox) { marked ->
                                    selected = if (marked) selected + id else selected - id
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, enabled = editable, onCheckedChange = null)
                            Column(modifier = Modifier.padding(start = 12.dp)) {
                                Text(choice.category.displayName)
                                val detail = when (choice.membership) {
                                    PhotoCategoryMembership.AVAILABLE -> null
                                    PhotoCategoryMembership.MEMBER -> R.string.photo_categories_member
                                    PhotoCategoryMembership.REJECTED -> R.string.photo_categories_rejected
                                    PhotoCategoryMembership.STALE -> R.string.photo_categories_unverified
                                }
                                if (detail != null) {
                                    Text(stringResource(detail), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (editor.saved) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.photo_categories_done)) }
            } else {
                TextButton(
                    enabled = selected.isNotEmpty() && !editor.loading,
                    onClick = { onSave(selected) },
                ) { Text(stringResource(R.string.photo_categories_save)) }
            }
        },
        dismissButton = {
            if (!editor.saved) {
                TextButton(enabled = !editor.loading, onClick = onDismiss) {
                    Text(stringResource(R.string.photo_categories_skip))
                }
            }
        },
    )
}
