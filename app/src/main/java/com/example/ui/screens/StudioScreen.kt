package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.BitmapCanvasBox
import com.example.ui.components.LabCard
import com.example.ui.components.LossSparklineChart
import com.example.ui.components.MetricTile
import com.example.ui.components.NeuralGraphCanvas
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabViolet
import com.example.viewmodel.StudioUiState

@Composable
fun StudioScreen(
    state: StudioUiState,
    onPromptChange: (String) -> Unit,
    onGenerateFromText: (String?) -> Unit,
    onEditByText: (String?) -> Unit,
    onSynthesizePureNeural: () -> Unit,
    onPickPhoto: (Uri) -> Unit,
    onToggleTrain: () -> Unit,
    onTrainBurst: (Int) -> Unit,
    onResetNet: () -> Unit,
    onNcaHeal: () -> Unit,
    onToggleHalf: () -> Unit,
    onToggleNeuron: (Int, Int) -> Unit,
    onRenderHd: (Int) -> Unit,
    onSavePng: () -> Unit,
    onSaveToDataset: () -> Unit,
    onRunAutoTest: () -> Unit,
    onSelectRes: (Int) -> Unit,
    onSelectOutputRes: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickPhoto(uri)
    }

    val quickPrompts = listOf(
        "рыжий кот" to "Кот",
        "черный кот" to "Чёрный кот",
        "добрая собака" to "Собака",
        "красный закат над морем" to "Закат",
        "зелёный лес и горы" to "Лес",
        "ночной неон космос" to "Космос",
        "золотой огонь и пламя" to "Огонь",
        "уютный дом" to "Дом",
        "красная машина" to "Машина",
        "синий робот" to "Робот",
        "ночной город неон" to "Город",
        "розовый цветок" to "Цветок"
    )

    val quickEdits = listOf(
        "сделать теплее и ярче" to "Теплее",
        "холодный синий ночной фильтр" to "Ночь",
        "инверсия цветов негатив" to "Инверсия",
        "чёрно-белый контраст" to "Ч/Б",
        "добавить солнце" to "+Солнце",
        "добавить луну и звезды" to "+Луна",
        "неон киберпанк" to "Неон",
        "сепия винтаж" to "Сепия",
        "края контур" to "Края",
        "резкость" to "Резкость",
        "размытие" to "Размытие",
        "зеркало" to "Зеркало",
        "пиксель арт" to "Пиксели",
        "шум глитч" to "Глитч",
        "виньетка" to "Виньетка"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.isBusy) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        // === 1. Prompt & Generation Card ===
        item {
            LabCard(
                title = "Генерация и правка по тексту",
                icon = Icons.Default.AutoAwesome,
                badge = state.config.architecture.label,
                accentColor = LabCyan
            ) {
                OutlinedTextField(
                    value = state.promptText,
                    onValueChange = onPromptChange,
                    label = { Text("Запрос или команда редактирования") },
                    placeholder = { Text("Например: рыжий кот, ночной космос, сделать теплее...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onGenerateFromText(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("generate_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Создать + Учить", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onEditByText(null) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = LabViolet.copy(alpha = 0.22f),
                            contentColor = LabViolet
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_button")
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Править Img2Img", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSynthesizePureNeural,
                        modifier = Modifier.weight(1f).testTag("pure_synth_button")
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Из нейросети", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).testTag("pick_photo_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Своё фото", maxLines = 1)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Быстрые концепты (Text→Image):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickPrompts.forEach { (full, shortLabel) ->
                        FilterChip(
                            selected = state.promptText.equals(full, ignoreCase = true),
                            onClick = { onGenerateFromText(full) },
                            label = { Text(shortLabel, maxLines = 1) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Быстрые правки (Редактор Img2Img):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickEdits.forEach { (cmd, shortLabel) ->
                        FilterChip(
                            selected = false,
                            onClick = { onEditByText(cmd) },
                            label = { Text(shortLabel, maxLines = 1) }
                        )
                    }
                }
            }
        }

        // === 2. Target & AI Output Canvases + Resolution Selector ===
        item {
            LabCard(
                title = "Эталон и выход нейросети",
                icon = Icons.Default.Psychology,
                badge = "${state.config.trainResolution}px → ${state.config.outputResolution}px",
                accentColor = LabEmerald
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BitmapCanvasBox(
                        bitmap = state.targetBitmap,
                        label = "Эталон / Правка",
                        badgeText = "${state.config.trainResolution}×${state.config.trainResolution}",
                        pixelated = state.config.trainResolution <= 48,
                        accentColor = LabCyan,
                        modifier = Modifier.weight(1f)
                    )
                    BitmapCanvasBox(
                        bitmap = state.outputBitmap,
                        label = "Выход ИИ (реальная сеть)",
                        badgeText = "PSNR ${"%.1f".format(state.stats.metrics.psnrDb)}",
                        pixelated = state.config.trainResolution <= 32,
                        accentColor = LabEmerald,
                        onClick = { onRenderHd(state.config.outputResolution) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.statusBanner,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Обуч.:", style = MaterialTheme.typography.labelSmall, color = LabCyan)
                    listOf(16, 24, 32, 48, 64, 96).forEach { r ->
                        FilterChip(
                            selected = state.config.trainResolution == r,
                            onClick = { onSelectRes(r) },
                            label = { Text("${r}px") }
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("HD:", style = MaterialTheme.typography.labelSmall, color = LabEmerald)
                    listOf(64, 128, 256, 512, 1024).forEach { r ->
                        FilterChip(
                            selected = state.config.outputResolution == r,
                            onClick = { onSelectOutputRes(r) },
                            label = { Text("${r}px") }
                        )
                    }
                }
            }
        }

        // === 3. Live Training Transport Controls ===
        item {
            LabCard(
                title = "Управление обучением",
                icon = Icons.Default.Bolt,
                badge = "${state.stats.optimizerOrFallbackLabel(state.config.optimizer.label)}",
                accentColor = if (state.isTraining) LabEmerald else LabAmber
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleTrain,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isTraining) LabCoral else LabEmerald
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("toggle_train_button")
                    ) {
                        Icon(
                            if (state.isTraining) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isTraining) "Пауза" else "Старт")
                    }
                    FilledTonalButton(
                        onClick = { onTrainBurst(500) },
                        modifier = Modifier.weight(1f).testTag("burst_500_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("+500", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onResetNet,
                        modifier = Modifier.weight(0.9f).testTag("reset_weights_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Сброс", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { onTrainBurst(2000) }) {
                        Text("+2000 шагов")
                    }
                    OutlinedButton(onClick = onRunAutoTest, modifier = Modifier.testTag("run_autotest_btn")) {
                        Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Автотест ИИ")
                    }
                    OutlinedButton(onClick = { onRenderHd(state.config.outputResolution) }) {
                        Icon(Icons.Default.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("HD ${state.config.outputResolution}px")
                    }
                    OutlinedButton(onClick = onNcaHeal) {
                        Icon(Icons.Default.Healing, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("NCA Лечение")
                    }
                    OutlinedButton(onClick = onSaveToDataset) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("В папку")
                    }
                    OutlinedButton(onClick = onSavePng, modifier = Modifier.testTag("save_png_btn")) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PNG")
                    }
                }
            }
        }

        // === 4. Live Interactive Neuron Graph ===
        item {
            LabCard(
                title = "Граф нейросети",
                icon = Icons.Default.Hub,
                badge = "${state.stats.activeNeurons} / ${state.stats.totalRealNeurons} акт.",
                accentColor = LabEmerald
            ) {
                NeuralGraphCanvas(
                    snapshot = state.graphSnapshot,
                    onToggleNode = onToggleNeuron
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.stats.numLayers} сл. × ${state.stats.neuronsPerLayer} нейр. • ${"%,d".format(state.stats.parameterCount)} парам.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onToggleHalf) {
                        Text("Вкл/Выкл 50%")
                    }
                }
                state.stats.clampedNote?.let { note ->
                    Spacer(Modifier.height(4.dp))
                    Text(note, style = MaterialTheme.typography.bodySmall, color = LabAmber)
                }
            }
        }

        // === 5. Telemetry & Live Sparkline Chart ===
        item {
            LabCard(
                title = "Телеметрия и динамика обучения",
                icon = Icons.Default.Science,
                badge = "${state.stats.stepsPerSec} ш/с",
                accentColor = LabCyan
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile("Шаги", "%,d".format(state.stats.steps), LabCyan, Modifier.weight(1f))
                    MetricTile("MSE Loss", "%.4f".format(state.stats.metrics.mse), LabCoral, Modifier.weight(1f))
                    MetricTile("PSNR", "${"%.1f".format(state.stats.metrics.psnrDb)} дБ", LabEmerald, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile("SSIM", "%.3f".format(state.stats.metrics.ssim), LabViolet, Modifier.weight(1f))
                    MetricTile("Точность", "${"%.1f".format(state.stats.metrics.accuracyPct)}%", LabEmerald, Modifier.weight(1f))
                    MetricTile("ОЗУ сети", "${"%.1f".format(state.stats.memoryMb)} МБ", LabAmber, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                LossSparklineChart(
                    lossHistory = state.lossHistory,
                    psnrHistory = state.psnrHistory
                )
            }
        }
    }
}

private fun com.example.engine.NetworkStats.optimizerOrFallbackLabel(opt: String): String =
    "$opt • LR ${"%.4f".format(currentLr)}"
