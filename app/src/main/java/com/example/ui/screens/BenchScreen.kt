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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.BitmapCanvasBox
import com.example.ui.components.LabCard
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabViolet
import com.example.viewmodel.StudioUiState

@Composable
fun BenchScreen(
    state: StudioUiState,
    onRunAutoTest: () -> Unit,
    onRunPromptGallery: () -> Unit,
    onUpdateInterpolation: (String?, String?, Float?) -> Unit,
    onRunSuperResSweep: () -> Unit,
    onRenderHd: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val conceptChoices = listOf("рыжий кот", "добрая собака", "красный закат", "ночной космос", "зелёный лес", "уютный дом", "робот", "огонь")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.isBusy) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        // === 1. 2015 AI Quality Roadmap ===
        item {
            LabCard(
                title = "Цель: качество уровня 2015 (DCGAN+)",
                icon = Icons.Default.EmojiEvents,
                badge = "PSNR ${"%.1f".format(state.stats.metrics.psnrDb)} дБ",
                accentColor = LabAmber
            ) {
                val progress2015 = (state.stats.metrics.psnrDb / 24f).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress2015 },
                    color = if (progress2015 >= 1f) LabEmerald else LabCyan,
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Прогресс до цели 2015 (24 дБ PSNR / 0.80 SSIM): ${(progress2015 * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                state.milestones.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (m.reached) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (m.reached) LabEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.era} — ${m.title}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Порог: PSNR ≥ ${m.targetPsnr.toInt()} дБ, SSIM ≥ ${"%.2f".format(m.targetSsim)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // === 2. Full Auto-Test Suite ===
        item {
            LabCard(
                title = "Полный автотест возможностей ИИ",
                icon = Icons.Default.Science,
                badge = state.autoTestSummary,
                accentColor = LabCyan
            ) {
                Button(
                    onClick = onRunAutoTest,
                    modifier = Modifier.fillMaxWidth().testTag("bench_autotest_btn")
                ) {
                    Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Запустить 4 теста (Gen / Edit / NCA / HD)")
                }
                if (state.autoTestResults.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    state.autoTestResults.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (r.passed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (r.passed) LabEmerald else LabCoral,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.titleSmall)
                                Text(r.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${r.durationMs}мс", style = MaterialTheme.typography.labelSmall, color = LabAmber)
                        }
                    }
                }
            }
        }

        // === 3. Latent Space Interpolation ===
        item {
            LabCard(
                title = "Морфинг / Интерполяция латентного пространства",
                icon = Icons.Default.Compare,
                badge = "α = ${"%.2f".format(state.interpAlpha)}",
                accentColor = LabViolet
            ) {
                Text("Концепт A:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    conceptChoices.forEach { c ->
                        FilterChip(
                            selected = state.interpConceptA == c,
                            onClick = { onUpdateInterpolation(c, null, null) },
                            label = { Text(c) }
                        )
                    }
                }
                Text("Концепт B:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    conceptChoices.forEach { c ->
                        FilterChip(
                            selected = state.interpConceptB == c,
                            onClick = { onUpdateInterpolation(null, c, null) },
                            label = { Text(c) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Slider(
                    value = state.interpAlpha,
                    onValueChange = { onUpdateInterpolation(null, null, it) },
                    valueRange = 0f..1f
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    BitmapCanvasBox(
                        bitmap = state.interpBitmap ?: state.outputBitmap,
                        label = "${state.interpConceptA} ↔ ${state.interpConceptB}",
                        badgeText = "${(state.interpAlpha * 100).toInt()}%",
                        accentColor = LabViolet,
                        modifier = Modifier.width(170.dp)
                    )
                }
            }
        }

        // === 4. Batch Prompt Gallery Test ===
        item {
            LabCard(
                title = "Тест галереи 6 запросов (из весов модели)",
                icon = Icons.Default.AutoAwesome,
                badge = "Cond-SIREN",
                accentColor = LabEmerald
            ) {
                Button(
                    onClick = onRunPromptGallery,
                    modifier = Modifier.fillMaxWidth().testTag("prompt_gallery_btn")
                ) {
                    Text("Сгенерировать 6 образов из нейросети")
                }
                if (state.promptGallery.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    state.promptGallery.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { item ->
                                BitmapCanvasBox(
                                    bitmap = item.bitmap,
                                    label = item.prompt,
                                    accentColor = LabEmerald,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        // === 5. Multi-Resolution Super-Resolution Sweep ===
        item {
            LabCard(
                title = "Тест разрешений Super-Resolution (32 → 512px)",
                icon = Icons.Default.ZoomIn,
                badge = "${state.superResResults.size} тестов",
                accentColor = LabCyan
            ) {
                Button(
                    onClick = onRunSuperResSweep,
                    modifier = Modifier.fillMaxWidth().testTag("superres_sweep_btn")
                ) {
                    Text("Прогнать HD рендер 32 / 64 / 128 / 256 / 512px")
                }
                if (state.superResResults.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.superResResults.forEach { sr ->
                            BitmapCanvasBox(
                                bitmap = sr.bitmap,
                                label = "${sr.resolution}×${sr.resolution}",
                                badgeText = "${sr.renderTimeMs}мс",
                                pixelated = sr.resolution <= 32,
                                accentColor = LabCyan,
                                onClick = { onRenderHd(sr.resolution) },
                                modifier = Modifier.width(104.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
