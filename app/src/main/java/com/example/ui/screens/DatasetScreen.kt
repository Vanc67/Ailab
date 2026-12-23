package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DatasetItem
import com.example.ui.components.LabCard
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.viewmodel.StudioUiState

@Composable
fun DatasetScreen(
    state: StudioUiState,
    onSwitchFolder: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onSeedStarter: () -> Unit,
    onImportPhotos: (List<Uri>, String) -> Unit,
    onTrainFolder: () -> Unit,
    onStopTraining: () -> Unit,
    onUseAsTarget: (DatasetItem) -> Unit,
    onEditItemLabel: (String, String, String) -> Unit,
    onDeleteItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var importLabel by remember { mutableStateOf("фото") }
    var searchQuery by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<DatasetItem?>(null) }
    var editLabel by remember { mutableStateOf("") }
    var editPrompt by remember { mutableStateOf("") }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) onImportPhotos(uris, importLabel.ifBlank { "фото" })
    }

    val filteredItems = remember(state.datasetItems, searchQuery) {
        if (searchQuery.isBlank()) state.datasetItems
        else state.datasetItems.filter {
            it.label.contains(searchQuery, ignoreCase = true) ||
                it.prompt.contains(searchQuery, ignoreCase = true)
        }
    }

    val currentFolderObj = state.folders.find { it.name == state.activeFolder }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.isBusy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        // === 1. Folder Manager Card ===
        item {
            LabCard(
                title = "Папки датасетов (локальное хранилище)",
                icon = Icons.Default.Folder,
                badge = "${state.datasetItems.size} файлов • ${currentFolderObj?.sizeKb ?: 0} КБ",
                accentColor = LabCyan
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.folders.forEach { folder ->
                        FilterChip(
                            selected = folder.name == state.activeFolder,
                            onClick = { onSwitchFolder(folder.name) },
                            label = { Text("${folder.name} (${folder.itemCount})") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Путь: .../visionlab_datasets/${state.activeFolder}/",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showCreateFolderDialog = true },
                        modifier = Modifier.weight(1f).testTag("create_folder_btn")
                    ) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Новая папка", maxLines = 1)
                    }
                    if (state.folders.size > 1) {
                        OutlinedButton(
                            onClick = { onDeleteFolder(state.activeFolder) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = LabCoral)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить папку", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // === 2. Upload & Train Folder Card ===
        item {
            LabCard(
                title = "Импорт данных и обучение на всей папке",
                icon = Icons.Default.AutoAwesome,
                badge = if (state.isTrainingFolder) "Идёт обучение" else "Cond-SIREN",
                accentColor = LabEmerald
            ) {
                OutlinedTextField(
                    value = importLabel,
                    onValueChange = { importLabel = it },
                    label = { Text("Метка / тег для новых загружаемых фото") },
                    placeholder = { Text("Например: кот, машина, пейзаж") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("import_photos_btn")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Добавить фото", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onSeedStarter,
                        modifier = Modifier.weight(1f).testTag("seed_concepts_btn")
                    ) {
                        Text("+16 концептов", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { if (state.isTrainingFolder) onStopTraining() else onTrainFolder() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isTrainingFolder) LabCoral else LabEmerald
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("train_folder_btn")
                ) {
                    Icon(
                        if (state.isTrainingFolder) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (state.isTrainingFolder) "Остановить обучение на папке"
                        else "Обучить ИИ на всей папке (${state.datasetItems.size} фото)"
                    )
                }
                state.folderTrainProgressText?.let { txt ->
                    Spacer(Modifier.height(6.dp))
                    Text(txt, style = MaterialTheme.typography.bodySmall, color = LabAmber)
                }
            }
        }

        // === 3. Search Bar ===
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Поиск по меткам и промптам") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // === 4. Dataset Items List ===
        if (filteredItems.isEmpty()) {
            item {
                LabCard(accentColor = LabAmber) {
                    Text(
                        text = "В этой папке пока нет изображений. Нажмите «Добавить фото» (до 20 за раз) или «+16 концептов» чтобы создать обучающую выборку с котами, собаками, домами, закатами и космосом.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredItems, key = { it.id }) { item ->
                val thumb = state.datasetThumbnails[item.id]
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUseAsTarget(item) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumb != null && !thumb.isRecycled) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = item.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = LabCyan)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.prompt.ifEmpty { item.fileName },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${item.resolution}×${item.resolution} • ${
                                    when (item.source) {
                                        "starter" -> "базовый"
                                        "user_import" -> "ваше фото"
                                        else -> "выход ИИ"
                                    }
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabCyan
                            )
                        }
                        IconButton(onClick = {
                            editingItem = item
                            editLabel = item.label
                            editPrompt = item.prompt
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Редактировать метку", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteItem(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить изображение", tint = LabCoral, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("Создать папку датасета") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Название папки") },
                    placeholder = { Text("cats_dataset") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateFolder(newFolderName)
                    newFolderName = ""
                    showCreateFolderDialog = false
                }) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Отмена") }
            }
        )
    }

    editingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text("Редактировать метку") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editLabel,
                        onValueChange = { editLabel = it },
                        label = { Text("Короткая метка") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editPrompt,
                        onValueChange = { editPrompt = it },
                        label = { Text("Полный промпт для обучения") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onEditItemLabel(item.id, editLabel, editPrompt)
                    editingItem = null
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) { Text("Отмена") }
            }
        )
    }
}
