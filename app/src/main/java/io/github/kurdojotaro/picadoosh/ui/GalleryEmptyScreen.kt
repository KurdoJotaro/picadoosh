package io.github.kurdojotaro.picadoosh.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.R

@Composable
fun GalleryEmptyScreen(modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                modifier = Modifier.padding(top = 24.dp),
                text = stringResource(R.string.gallery_title),
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(
                modifier = Modifier.padding(top = 16.dp),
                text = stringResource(R.string.gallery_empty_message),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                modifier = Modifier.padding(top = 8.dp),
                text = stringResource(R.string.gallery_permission_note),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
