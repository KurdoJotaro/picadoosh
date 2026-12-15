package io.github.kurdojotaro.picadoosh.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kurdojotaro.picadoosh.CategorySuggestionStatus
import io.github.kurdojotaro.picadoosh.CategorySuggestionSelection
import io.github.kurdojotaro.picadoosh.CategoryUiFailure
import io.github.kurdojotaro.picadoosh.CategoryUiState
import io.github.kurdojotaro.picadoosh.catalogStableKey
import io.github.kurdojotaro.picadoosh.LocalAiModelStatus
import io.github.kurdojotaro.picadoosh.MediaThumbnailLoader
import io.github.kurdojotaro.picadoosh.SourceFolderCategory
import io.github.kurdojotaro.picadoosh.UserCategoryContent
import io.github.kurdojotaro.picadoosh.core.contracts.MediaCatalogItem
import io.github.kurdojotaro.picadoosh.core.contracts.MediaKind
import io.github.kurdojotaro.picadoosh.core.contracts.UserCategoryId

@Composable
internal fun CategoriesScreen(
    state: CategoryUiState,
    localAiModelStatus: LocalAiModelStatus,
    selectedItem: MediaCatalogItem?,
    thumbnailLoader: MediaThumbnailLoader,
    onRefreshCatalog: () -> Unit,
    onLoadNextCatalogPage: () -> Unit,
    onSelectItem: (MediaCatalogItem) -> Unit,
    onCloseViewer: () -> Unit,
    onEditPhotoCategories: ((MediaCatalogItem) -> Unit)? = null,
    onMoveSelectedItem: ((MediaCatalogItem) -> Unit)? = null,
    onCreateCategory: (String, MediaCatalogItem) -> Unit,
    onAcceptSuggestion: (UserCategoryId, MediaCatalogItem) -> Unit,
    onRejectSuggestion: (UserCategoryId, MediaCatalogItem) -> Unit,
    onAcceptSelectedSuggestions: (UserCategoryId, List<MediaCatalogItem>) -> Unit,
    onRejectSelectedSuggestions: (UserCategoryId, List<MediaCatalogItem>) -> Unit,
    onOpenLocalAi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSourceKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedUserCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val overviewListState = rememberLazyListState()
    val sourceGridState = rememberLazyGridState()
    val userCategoryListState = rememberLazyListState()
    val source = state.sourceFolders.firstOrNull { it.key == selectedSourceKey }
    val userCategory = state.userCategories.firstOrNull {
        it.category.id.value == selectedUserCategoryId
    }
    LaunchedEffect(selectedSourceKey) {
        if (selectedSourceKey != null) sourceGridState.scrollToItem(0)
    }
    LaunchedEffect(selectedUserCategoryId) {
        if (selectedUserCategoryId != null) userCategoryListState.scrollToItem(0)
    }

    BackHandler(enabled = selectedItem != null) { onCloseViewer() }
    BackHandler(enabled = selectedItem == null && (source != null || userCategory != null)) {
        selectedSourceKey = null
        selectedUserCategoryId = null
    }

    Surface(modifier = modifier.fillMaxSize()) {
        when {
            selectedItem != null -> MediaViewer(
                selectedItem, thumbnailLoader, onCloseViewer, onEditPhotoCategories,
                onMoveSelectedItem,
            )
            source != null -> MediaCollectionScreen(
                title = source.displayName,
                items = source.items,
                thumbnailLoader = thumbnailLoader,
                onBack = { selectedSourceKey = null },
                onSelectItem = onSelectItem,
                gridState = sourceGridState,
            )
            userCategory != null -> UserCategoryDetail(
                content = userCategory,
                thumbnailLoader = thumbnailLoader,
                onBack = { selectedUserCategoryId = null },
                onSelectItem = onSelectItem,
                onAccept = { onAcceptSuggestion(userCategory.category.id, it) },
                onReject = { onRejectSuggestion(userCategory.category.id, it) },
                onAcceptSelected = {
                    onAcceptSelectedSuggestions(userCategory.category.id, it)
                },
                onRejectSelected = {
                    onRejectSelectedSuggestions(userCategory.category.id, it)
                },
                listState = userCategoryListState,
            )
            else -> CategoryOverview(
                state = state,
                localAiModelStatus = localAiModelStatus,
                thumbnailLoader = thumbnailLoader,
                onRefreshCatalog = onRefreshCatalog,
                onLoadNextCatalogPage = onLoadNextCatalogPage,
                onOpenSource = { selectedSourceKey = it.key },
                onOpenUserCategory = { selectedUserCategoryId = it.category.id.value },
                onCreateCategory = onCreateCategory,
                onOpenLocalAi = onOpenLocalAi,
                listState = overviewListState,
            )
        }
    }
}

@Composable
private fun CategoryOverview(
    state: CategoryUiState,
    localAiModelStatus: LocalAiModelStatus,
    thumbnailLoader: MediaThumbnailLoader,
    onRefreshCatalog: () -> Unit,
    onLoadNextCatalogPage: () -> Unit,
    onOpenSource: (SourceFolderCategory) -> Unit,
    onOpenUserCategory: (UserCategoryContent) -> Unit,
    onCreateCategory: (String, MediaCatalogItem) -> Unit,
    onOpenLocalAi: () -> Unit,
    listState: LazyListState,
) {
    var categoryName by rememberSaveable { mutableStateOf("") }
    var exampleUri by rememberSaveable { mutableStateOf<String?>(null) }
    val images = remember(state.sourceFolders) {
        state.sourceFolders.flatMap { it.items }
            .filter { it.kind == MediaKind.IMAGE }
            .distinctBy { "${it.volumeName}:${it.mediaStoreId}" }
    }
    val example = images.firstOrNull { it.contentUri == exampleUri }
    LaunchedEffect(state.userCategories.size) {
        categoryName = ""
        exampleUri = null
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Kategoriler", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (state.catalogComplete) {
                    "Yüklü katalog: ${state.loadedMediaCount} öğe. Katalog sonuna ulaşıldı."
                } else {
                    "Yüklü katalog: ${state.loadedMediaCount} öğe. Bu görünüm henüz tüm arşiv değildir."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "AI indeksiyle eşleşen güncel fotoğraf: ${state.indexedCurrentImageCount}. " +
                    "Kaynak klasörleri MediaStore metadata'sından gelir.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                localAiAvailabilityText(localAiModelStatus, state.indexedCurrentImageCount),
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = onOpenLocalAi) { Text("Yerel AI indeksini yönet") }
        }
        if (!state.catalogLoaded) {
            item {
                CategoryMessage("Kategori içeriği için erişilebilir medya kataloğunu yükleyin.")
                Button(onClick = onRefreshCatalog) { Text("Erişilebilir medyayı tara") }
            }
        } else if (!state.catalogComplete) {
            item {
                OutlinedButton(onClick = onLoadNextCatalogPage) {
                    Text("Arşivin sonraki bölümünü yükle")
                }
            }
        }
        if (state.loading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text("Kategoriler hazırlanıyor…", modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
        state.failure?.let { failure ->
            item { CategoryMessage(failureText(failure), error = true) }
        }
        item {
            Text("Kişisel kategoriler", style = MaterialTheme.typography.titleLarge)
            Text(
                "Bir fotoğrafı açıkça örnek seçerek kategori oluşturun. Öneriler kendiliğinden etiketlenmez.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = categoryName,
                onValueChange = { categoryName = it.take(80) },
                label = { Text("Kategori adı") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (images.isNotEmpty()) {
            item {
                Text("İlk olumlu örneği seçin", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(images, key = MediaCatalogItem::catalogStableKey) { item ->
                        ExampleThumbnail(
                            item = item,
                            selected = item.contentUri == exampleUri,
                            thumbnailLoader = thumbnailLoader,
                            onClick = { exampleUri = item.contentUri },
                        )
                    }
                }
                Button(
                    enabled = categoryName.trim().isNotEmpty() && example != null,
                    onClick = {
                        val chosen = example ?: return@Button
                        onCreateCategory(categoryName, chosen)
                    },
                    modifier = Modifier.padding(top = 8.dp),
                ) { Text("Kategoriyi oluştur") }
            }
        }
        items(state.userCategories, key = { it.category.id.value }) { content ->
            CategoryCard(
                title = content.category.displayName,
                detail = "Kullanıcı kararı: ${content.acceptedItems.size} görünür fotoğraf • " +
                    "öneri: ${content.suggestions.size}",
                onClick = { onOpenUserCategory(content) },
            )
        }
        item {
            Text("Kaynak klasörleri", style = MaterialTheme.typography.titleLarge)
            Text(
                "Bunlar AI kategorisi değildir; cihazın MediaStore klasör metadata'sını gösterir.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        items(state.sourceFolders, key = { it.key }) { folder ->
            CategoryCard(
                title = folder.displayName,
                detail = "${folder.items.size} erişilebilir medya",
                onClick = { onOpenSource(folder) },
            )
        }
        item {
            Text("Hazır AI kategorileri", style = MaterialTheme.typography.titleLarge)
            CategoryMessage(
                "Onaylı kategori taksonomisi ve güven eşiği henüz belirlenmedi. " +
                    "Picadoosh kanıtsız hazır kategoriler üretmez.",
            )
        }
    }
}

@Composable
private fun UserCategoryDetail(
    content: UserCategoryContent,
    thumbnailLoader: MediaThumbnailLoader,
    onBack: () -> Unit,
    onSelectItem: (MediaCatalogItem) -> Unit,
    onAccept: (MediaCatalogItem) -> Unit,
    onReject: (MediaCatalogItem) -> Unit,
    onAcceptSelected: (List<MediaCatalogItem>) -> Unit,
    onRejectSelected: (List<MediaCatalogItem>) -> Unit,
    listState: LazyListState,
) {
    val suggestionKeys = content.suggestions.map { it.item.catalogStableKey() }
    var selection by rememberSaveable(
        content.category.id.value,
        stateSaver = CategorySuggestionSelectionSaver,
    ) {
        mutableStateOf(CategorySuggestionSelection.initial(suggestionKeys))
    }
    LaunchedEffect(suggestionKeys) {
        selection = selection.reconcile(suggestionKeys)
    }
    val selectedSuggestions = content.suggestions.filter {
        it.item.catalogStableKey() in selection.selectedKeys
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("Geri") }
            Text(content.category.displayName, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Bu kategori kullanıcı kararlarıyla oluşur. AI yalnız sıralı aday önerir.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (content.unavailableDecisionCount > 0) {
            item {
                CategoryMessage(
                    "${content.unavailableDecisionCount} kullanıcı kararı şu anki erişilebilir katalogda yok; " +
                        "silinmedi ve başka medyaya aktarılmadı.",
                )
            }
        }
        item { Text("Kabul edilen fotoğraflar", style = MaterialTheme.typography.titleLarge) }
        if (content.acceptedItems.isEmpty()) {
            item { CategoryMessage("Şu anda erişilebilir kabul edilmiş fotoğraf yok.") }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(content.acceptedItems, key = MediaCatalogItem::catalogStableKey) { item ->
                        ExampleThumbnail(item, false, thumbnailLoader) { onSelectItem(item) }
                    }
                }
            }
        }
        item { Text("Akıllı öneriler", style = MaterialTheme.typography.titleLarge) }
        item { CategorySuggestionExplanation(content) }
        if (content.suggestions.isNotEmpty()) {
            item {
                Text(
                    "Öneriler başlangıçta seçilidir. Toplu işlem yalnız seçili adayları etkiler.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onAcceptSelected(selectedSuggestions.map { it.item }) },
                        enabled = selectedSuggestions.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    ) { Text("Seçilenleri kabul et (${selectedSuggestions.size})") }
                    OutlinedButton(
                        onClick = { onRejectSelected(selectedSuggestions.map { it.item }) },
                        enabled = selectedSuggestions.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    ) { Text("Seçilenleri reddet") }
                }
            }
            items(
                items = content.suggestions.chunked(SUGGESTION_GRID_COLUMNS),
                key = { row -> row.joinToString("|") { it.item.catalogStableKey() } },
            ) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { suggestion ->
                        CategorySuggestionCard(
                            suggestion = suggestion,
                            selected = suggestion.item.catalogStableKey() in selection.selectedKeys,
                            thumbnailLoader = thumbnailLoader,
                            onToggle = {
                                selection = selection.toggle(suggestion.item.catalogStableKey())
                            },
                            onOpen = { onSelectItem(suggestion.item) },
                            onAccept = { onAccept(suggestion.item) },
                            onReject = { onReject(suggestion.item) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(SUGGESTION_GRID_COLUMNS - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySuggestionCard(
    suggestion: io.github.kurdojotaro.picadoosh.CategorySuggestionItem,
    selected: Boolean,
    thumbnailLoader: MediaThumbnailLoader,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        tonalElevation = 2.dp,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box {
                AsyncThumbnail(
                    contentUri = suggestion.item.contentUri,
                    loader = thumbnailLoader,
                    requestedEdge = 256,
                    contentDescription = suggestion.item.displayName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpen),
                )
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                )
            }
            Text(
                suggestion.item.displayName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "Yerel benzerlik adayı; kesin sınıflandırma değildir.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) { Text("Kabul et") }
            OutlinedButton(onClick = onReject, modifier = Modifier.fillMaxWidth()) {
                Text("Reddet")
            }
        }
    }
}

@Composable
private fun CategorySuggestionExplanation(content: UserCategoryContent) {
    val text = when (content.status) {
        CategorySuggestionStatus.AVAILABLE -> if (content.suggestions.isEmpty()) {
            "İncelenecek yeni aday kalmadı."
        } else {
            "${content.suggestions.size} aday, olumlu ve reddedilmiş örneklere göre yerel olarak sıralandı."
        }
        CategorySuggestionStatus.WAITING_FOR_INDEX ->
            "Yüklü katalogla eşleşen yerel AI indeks kaydı yok. Önce Akıllı ekranından fotoğrafları indeksleyin."
        CategorySuggestionStatus.MISSING_POSITIVE_EXAMPLE ->
            "Geçerli olumlu örnek erişilebilir olmadığı için öneri üretilemedi."
        CategorySuggestionStatus.INDEX_FAILURE ->
            "Yerel AI indeksi güvenle okunamadı; kullanıcı kararları korunuyor."
    }
    CategoryMessage(text, error = content.status == CategorySuggestionStatus.INDEX_FAILURE)
}

@Composable
private fun MediaCollectionScreen(
    title: String,
    items: List<MediaCatalogItem>,
    thumbnailLoader: MediaThumbnailLoader,
    onBack: () -> Unit,
    onSelectItem: (MediaCatalogItem) -> Unit,
    gridState: LazyGridState,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Geri") }
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        }
        if (items.isEmpty()) {
            CategoryMessage("Bu kategoride erişilebilir medya yok.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(104.dp),
                modifier = Modifier.fillMaxSize(),
                state = gridState,
                contentPadding = PaddingValues(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                gridItems(items, key = MediaCatalogItem::catalogStableKey) { item ->
                    MediaGridCell(item, thumbnailLoader, onSelectItem)
                }
            }
        }
    }
}

@Composable
private fun ExampleThumbnail(
    item: MediaCatalogItem,
    selected: Boolean,
    thumbnailLoader: MediaThumbnailLoader,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .padding(if (selected) 4.dp else 0.dp)
            .clickable(onClick = onClick),
    ) {
        AsyncThumbnail(
            contentUri = item.contentUri,
            loader = thumbnailLoader,
            requestedEdge = 192,
            contentDescription = item.displayName,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun CategoryCard(title: String, detail: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        tonalElevation = 2.dp,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CategoryMessage(text: String, error: Boolean = false) {
    Text(
        text = text,
        color = if (error) MaterialTheme.colorScheme.error else Color.Unspecified,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun failureText(failure: CategoryUiFailure): String = when (failure) {
    CategoryUiFailure.INVALID_NAME -> "Kategori adı boş, çok uzun veya geçersiz."
    CategoryUiFailure.DUPLICATE_CATEGORY -> "Bu adla bir kategori zaten var."
    CategoryUiFailure.STALE_MEDIA -> "Seçilen fotoğraf değişti veya artık erişilebilir değil."
    CategoryUiFailure.STORE_UNAVAILABLE ->
        "Kullanıcı kararları güvenle okunamadı; otomatik sıfırlama yapılmadı."
    CategoryUiFailure.DECISION_CONFLICT ->
        "Seçili öğelerden biri artık geçerli bir öneri değil veya farklı bir kararla çakışıyor; " +
            "hiçbir yeni karar kaydedilmedi."
    CategoryUiFailure.CATALOG_REFRESH_REQUIRED ->
        "Medya kataloğu tarama sırasında değişti. Kategorileri yeniden tarayın."
    CategoryUiFailure.CATALOG_QUERY_FAILED ->
        "Kategori kataloğu güvenle okunamadı. Kullanıcı kararları korunuyor."
    CategoryUiFailure.CATALOG_CAPACITY_EXCEEDED ->
        "Kategori kataloğu 12.000 öğelik güvenli sınırı aşıyor; eksik sonuç gösterilmedi."
}

private fun localAiAvailabilityText(status: LocalAiModelStatus, indexedCount: Int): String = when {
    indexedCount > 0 && status in setOf(LocalAiModelStatus.MISSING, LocalAiModelStatus.INVALID) ->
        "Mevcut yerel indeks önerilerde kullanılabilir; model hazır olmadığı için yeni fotoğraflar indekslenemez."
    indexedCount > 0 ->
        "Mevcut yerel indeks önerilerde kullanılabilir. Yeni fotoğraflar yalnız açıkça indekslendiğinde eklenir."
    status == LocalAiModelStatus.MISSING || status == LocalAiModelStatus.INVALID ->
        "Yerel model hazır değil; kaynak klasörleri çalışır, AI önerisi üretilemez."
    else ->
        "Yüklü katalogla eşleşen AI indeks kaydı yok; kaynak klasörleri yine kullanılabilir."
}

private const val SUGGESTION_GRID_COLUMNS = 2

private val CategorySuggestionSelectionSaver = listSaver<CategorySuggestionSelection, String>(
    save = { state ->
        val known = state.knownKeys.sorted()
        listOf(known.size.toString()) + known + state.selectedKeys.sorted()
    },
    restore = { values ->
        val knownCount = values.firstOrNull()?.toIntOrNull() ?: return@listSaver null
        if (knownCount < 0 || values.size < knownCount + 1) return@listSaver null
        val known = values.drop(1).take(knownCount).toSet()
        val selected = values.drop(knownCount + 1).toSet().intersect(known)
        CategorySuggestionSelection(known, selected)
    },
)
