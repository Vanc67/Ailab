package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavedModelMeta
import com.example.ui.components.LabCard
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabViolet
import com.example.viewmodel.StudioUiState

@Composable
fun SavesScreen(
    state: StudioUiState,
    onSaveCheckpoint: (String) -> Unit,
    onLoadCheckpoint: (SavedModelMeta) -> Unit,
    onDeleteCheckpoint: (String) -> Unit,
    onShareExport: (String) -> Unit,
    onDeleteExport: (String) -> Unit,
    onSaveCurrentPng: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    var checkpointName by remember { mutableStateOf("my_model_v1") }
    LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // === 1. Save Checkpoint Card ===
        item {
            LabCard(
                title = "Сохранить веса нейросети (.vlm)",
                icon = Icons.Default.BookmarkAdd,
                badge = "${state.savedModels.size} сохр.",
                accentColor = LabEmerald
            ) {
                OutlinedTextField(
                    value = checkpointName,
                    onValueChange = { checkpointName = it },
                    label = { Text("Имя чекпоинта") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveCheckpoint(checkpointName) },
                        modifier = Modifier.weight(1f).testTag("save_checkpoint_btn")
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Сохранить модель")
                    }
                    OutlinedButton(onClick = onSaveCurrentPng) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Экспорт PNG")
                    }
                }
            }
        }

        // === 2. Saved Checkpoints List ===
        item {
            Text(
                "Сохранённые модели",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        if (state.savedModels.isEmpty()) {
            item {
                LabCard(accentColor = LabCyan) {
                    Text(
                        "Чекпоинты пока не сохранены. Обучите сеть и сохраните её бинарные веса в формате .vlm — их можно загружать в любой момент.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.savedModels, key = { it.fileName }) { meta ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(meta.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${meta.architecture} • ${meta.layers} сл. • ${meta.neurons} нейр. • ${meta.steps} шаг.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "PSNR ${"%.1f".format(meta.psnrDb)} дБ • SSIM ${"%.2f".format(meta.ssim)} • ${meta.sizeKb} КБ",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabEmerald
                            )
                        }
                        IconButton(onClick = { onLoadCheckpoint(meta) }) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Загрузить модель", tint = LabCyan)
                        }
                        IconButton(onClick = { onDeleteCheckpoint(meta.fileName) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить модель", tint = LabCoral)
                        }
                    }
                }
            }
        }

        // === 3. Exported PNG Gallery ===
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                "Экспортированные PNG (${state.exportedImages.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        if (state.exportedImages.isEmpty()) {
            item {
                LabCard(accentColor = LabViolet) {
                    Text(
                        "Здесь появятся все сохранённые картинки, которые можно переслать или открыть в галерее телефона.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.exportedImages, key = { it.fileName }) { exp ->
                val thumb = state.exportedThumbnails[exp.fileName]
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumb != null && !thumb.isRecycled) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = exp.prompt,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.Image, contentDescription = null, tint = LabViolet)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exp.prompt, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${exp.resolution}×${exp.resolution} • ${exp.sizeKb} КБ",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabAmber
                            )
                        }
                        IconButton(onClick = { onShareExport(exp.filePath) }) {
                            Icon(Icons.Default.Share, contentDescription = "Поделиться PNG", tint = LabCyan)
                        }
                        IconButton(onClick = { onDeleteExport(exp.fileName) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить PNG", tint = LabCoral)
                        }
                    }
                }
            }
        }

        // === 4. Studio Settings ===
        item {
            Spacer(Modifier.height(4.dp))
            LabCard(
                title = "Настройки студии",
                icon = Icons.Default.Settings,
                accentColor = LabCyan
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Тёмная тема Neural Lab", style = MaterialTheme.typography.bodyMedium)
                        Text("Высокий контраст для работы с графиками", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.darkTheme, onCheckedChange = { onToggleTheme() })
                }
            }
        }
    }
}
