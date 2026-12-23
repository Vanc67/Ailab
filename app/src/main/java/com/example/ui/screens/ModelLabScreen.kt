package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.ArchitectureType
import com.example.engine.AugmentationConfig
import com.example.engine.LossType
import com.example.engine.LrScheduleType
import com.example.engine.NetworkConfig
import com.example.engine.OptimizerType
import com.example.engine.QuantizationMode
import com.example.engine.WeightInitType
import com.example.ui.components.LabCard
import com.example.ui.components.WeightHistogramBar
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabViolet
import com.example.viewmodel.StudioUiState

@Composable
fun ModelLabScreen(
    state: StudioUiState,
    onApplyConfig: (NetworkConfig, Boolean) -> Unit,
    onUpdateAugmentation: (AugmentationConfig) -> Unit,
    onPruneRandom: (Float) -> Unit,
    onPruneMagnitude: (Float) -> Unit,
    onInjectNoise: (Float) -> Unit,
    onToggleHalf: () -> Unit,
    onNcaHeal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.config
    var neuronInput by remember(cfg.targetTotalNeurons) {
        mutableStateOf(cfg.targetTotalNeurons.toString())
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // === 1. Architecture ===
        item {
            LabCard(
                title = "Архитектура нейросети",
                icon = Icons.Default.Memory,
                badge = "${state.stats.numLayers}×${state.stats.neuronsPerLayer}",
                accentColor = LabCyan
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArchitectureType.entries.forEach { arch ->
                        FilterChip(
                            selected = cfg.architecture == arch,
                            onClick = { onApplyConfig(cfg.copy(architecture = arch), true) },
                            label = {
                                Text("${arch.label} — ${arch.subtitle}", maxLines = 1)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // === 2. Neuron Count (1 – 100,000) & Layers (1 – 5) ===
        item {
            LabCard(
                title = "Число нейронов (1 – 100 000) и слои",
                icon = Icons.Default.Tune,
                badge = "${"%,d".format(state.stats.parameterCount)} парам.",
                accentColor = LabEmerald
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = neuronInput,
                        onValueChange = { s -> neuronInput = s.filter { it.isDigit() }.take(6) },
                        label = { Text("Нейроны (1–100000)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("neuron_count_input")
                    )
                    Button(
                        onClick = {
                            val v = (neuronInput.toIntOrNull() ?: 128).coerceIn(1, 100_000)
                            neuronInput = v.toString()
                            onApplyConfig(cfg.copy(targetTotalNeurons = v), true)
                        },
                        modifier = Modifier.testTag("apply_neurons_button")
                    ) {
                        Text("Применить")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 5, 32, 64, 128, 256, 512, 1024, 2048, 10_000, 50_000, 100_000).forEach { n ->
                        FilterChip(
                            selected = cfg.targetTotalNeurons == n,
                            onClick = {
                                neuronInput = n.toString()
                                onApplyConfig(cfg.copy(targetTotalNeurons = n), true)
                            },
                            label = { Text(if (n >= 1000) "${n / 1000}k" else "$n") }
                        )
                    }
                }
                state.stats.clampedNote?.let { note ->
                    Spacer(Modifier.height(4.dp))
                    Text(note, style = MaterialTheme.typography.bodySmall, color = LabAmber)
                }

                Spacer(Modifier.height(10.dp))
                Text("Скрытых слоёв (1–5):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..5).forEach { l ->
                        FilterChip(
                            selected = cfg.numLayers == l,
                            onClick = { onApplyConfig(cfg.copy(numLayers = l), true) },
                            label = { Text("$l") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Частота SIREN ω₀: ${cfg.omega0.toInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = cfg.omega0,
                    onValueChange = { onApplyConfig(cfg.copy(omega0 = it), false) },
                    valueRange = 4f..60f
                )

                Text("Fourier Scale: ${"%.1f".format(cfg.fourierScale)}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = cfg.fourierScale,
                    onValueChange = { onApplyConfig(cfg.copy(fourierScale = it), false) },
                    valueRange = 1f..24f
                )
            }
        }

        // === 3. Optimizer, Loss, Schedule, Init, Quantization ===
        item {
            LabCard(
                title = "Оптимизатор, функция потерь и квантизация",
                icon = Icons.Default.Build,
                badge = cfg.optimizer.label,
                accentColor = LabViolet
            ) {
                Text("Оптимизатор:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OptimizerType.entries.forEach { opt ->
                        FilterChip(
                            selected = cfg.optimizer == opt,
                            onClick = { onApplyConfig(cfg.copy(optimizer = opt), false) },
                            label = { Text(opt.label) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Функция потерь (Loss):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LossType.entries.forEach { loss ->
                        FilterChip(
                            selected = cfg.lossType == loss,
                            onClick = { onApplyConfig(cfg.copy(lossType = loss), false) },
                            label = { Text(loss.label) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Расписание LR:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LrScheduleType.entries.forEach { sch ->
                        FilterChip(
                            selected = cfg.lrSchedule == sch,
                            onClick = { onApplyConfig(cfg.copy(lrSchedule = sch), false) },
                            label = { Text(sch.label) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Инициализация весов:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WeightInitType.entries.forEach { wi ->
                        FilterChip(
                            selected = cfg.weightInit == wi,
                            onClick = { onApplyConfig(cfg.copy(weightInit = wi), true) },
                            label = { Text(wi.label) }
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Квантизация весов (тест точности):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuantizationMode.entries.forEach { q ->
                        FilterChip(
                            selected = cfg.quantization == q,
                            onClick = { onApplyConfig(cfg.copy(quantization = q), false) },
                            label = { Text(q.label) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Learning Rate: ${"%.4f".format(cfg.baseLearningRate)}", style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.001f, 0.003f, 0.005f, 0.008f, 0.015f, 0.025f, 0.04f).forEach { lr ->
                        FilterChip(
                            selected = kotlin.math.abs(cfg.baseLearningRate - lr) < 0.0005f,
                            onClick = { onApplyConfig(cfg.copy(baseLearningRate = lr), false) },
                            label = { Text("$lr") }
                        )
                    }
                }

                Text("Размер батча: ${cfg.batchSize}", style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(16, 32, 64, 128, 256).forEach { b ->
                        FilterChip(
                            selected = cfg.batchSize == b,
                            onClick = { onApplyConfig(cfg.copy(batchSize = b), false) },
                            label = { Text("$b") }
                        )
                    }
                }

                Text("Gradient Clip: ${"%.2f".format(cfg.gradClip)}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = cfg.gradClip,
                    onValueChange = { onApplyConfig(cfg.copy(gradClip = it), false) },
                    valueRange = 0.2f..5.0f
                )

                Text("Weight Decay (AdamW/L2): ${"%.5f".format(cfg.weightDecay)}", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = cfg.weightDecay,
                    onValueChange = { onApplyConfig(cfg.copy(weightDecay = it), false) },
                    valueRange = 0f..0.005f
                )
            }
        }

        // === 4. Augmentation & Resolution Settings ===
        item {
            LabCard(
                title = "Аугментации и разрешения",
                icon = Icons.Default.Tune,
                badge = if (cfg.augmentation.anyEnabled()) "Аугм. ВКЛ" else "Выкл",
                accentColor = LabCyan
            ) {
                Text("Разрешение обучения:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(16, 24, 32, 48, 64, 96, 128).forEach { r ->
                        FilterChip(
                            selected = cfg.trainResolution == r,
                            onClick = { onApplyConfig(cfg.copy(trainResolution = r), false) },
                            label = { Text("${r}×$r") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Разрешение генерации / экспорта (HD):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(32, 64, 128, 256, 512, 1024).forEach { r ->
                        FilterChip(
                            selected = cfg.outputResolution == r,
                            onClick = { onApplyConfig(cfg.copy(outputResolution = r), false) },
                            label = { Text("${r}×$r") }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                AugRow("Горизонтальный флип", cfg.augmentation.horizontalFlip) {
                    onUpdateAugmentation(cfg.augmentation.copy(horizontalFlip = it))
                }
                AugRow("Яркость и контраст (±12%)", cfg.augmentation.brightnessJitter) {
                    onUpdateAugmentation(cfg.augmentation.copy(brightnessJitter = it))
                }
                AugRow("Сдвиг цвета (Color Jitter)", cfg.augmentation.colorShift) {
                    onUpdateAugmentation(cfg.augmentation.copy(colorShift = it))
                }
                AugRow("Гауссовский шум", cfg.augmentation.gaussianNoise) {
                    onUpdateAugmentation(cfg.augmentation.copy(gaussianNoise = it))
                }
                AugRow("Случайный микро-сдвиг (Crop)", cfg.augmentation.randomCrop) {
                    onUpdateAugmentation(cfg.augmentation.copy(randomCrop = it))
                }
            }
        }

        // === 5. Pruning, Surgery & Weight Distribution Histogram ===
        item {
            LabCard(
                title = "Хирургия сети, прунинг и веса",
                icon = Icons.Default.BarChart,
                badge = "${state.stats.activeNeurons}/${state.stats.totalRealNeurons}",
                accentColor = LabAmber
            ) {
                WeightHistogramBar(bins = state.stats.weightHistogram)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onToggleHalf) { Text("Вкл/Выкл 50%") }
                    OutlinedButton(onClick = { onPruneRandom(0.25f) }) { Text("Дропаут 25%") }
                    OutlinedButton(onClick = { onPruneMagnitude(0.35f) }) { Text("L2 Прунинг 35%") }
                    OutlinedButton(onClick = { onInjectNoise(0.08f) }) { Text("Шум ±0.08") }
                    Button(onClick = onNcaHeal) {
                        Icon(Icons.Default.Healing, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("NCA Лечение")
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Гистограмма показывает реальное распределение весов [-1.6 .. +1.6] в активной нейросети.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabCoral.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun AugRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
