package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.GraphNodeSnapshot
import com.example.engine.GraphSnapshot
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabCoral
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabViolet
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

@Composable
fun LabCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    badge: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (badge != null) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f))
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BitmapCanvasBox(
    bitmap: Bitmap?,
    label: String,
    badgeText: String? = null,
    pixelated: Boolean = false,
    accentColor: Color = LabCyan,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .let { m -> if (onClick != null) m.clickable { onClick() } else m },
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null && !bitmap.isRecycled) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.FillBounds,
                    filterQuality = if (pixelated) FilterQuality.None else FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NeuralGraphCanvas(
    snapshot: GraphSnapshot,
    onToggleNode: (layer: Int, neuronIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp
) {
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val bg = MaterialTheme.colorScheme.surfaceContainerLowest

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .testTag("neural_graph_canvas")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(snapshot) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val totalCols = snapshot.numLayers + 2
                        if (totalCols < 3 || snapshot.nodesByLayer.isEmpty()) return@detectTapGestures
                        var best: GraphNodeSnapshot? = null
                        var bestDist = 42f
                        snapshot.nodesByLayer.forEachIndexed { lIdx, nodes ->
                            val cx = 36f + ((lIdx + 1) * (w - 72f)) / (totalCols - 1).coerceAtLeast(1)
                            val count = nodes.size
                            nodes.forEachIndexed { j, node ->
                                val cy = if (count <= 1) h * 0.5f else 20f + (j * (h - 40f)) / (count - 1)
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val d = sqrt(dx * dx + dy * dy)
                                if (d < bestDist) {
                                    bestDist = d
                                    best = node
                                }
                            }
                        }
                        best?.let { onToggleNode(it.layer, it.neuronIndex) }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val totalCols = snapshot.numLayers + 2
            if (totalCols < 3 || snapshot.nodesByLayer.isEmpty()) return@Canvas

            val colX = FloatArray(totalCols) { c ->
                36f + (c * (w - 72f)) / (totalCols - 1).coerceAtLeast(1)
            }

            // Input nodes (XY + optional text embedding indicator)
            val inCount = min(4, snapshot.inputCount)
            val inPoints = (0 until inCount).map { i ->
                Offset(colX[0], if (inCount == 1) h * 0.5f else h * (0.24f + i * (0.52f / (inCount - 1))))
            }

            val hiddenPoints = snapshot.nodesByLayer.mapIndexed { lIdx, nodes ->
                val count = nodes.size
                nodes.mapIndexed { j, node ->
                    val cy = if (count <= 1) h * 0.5f else 20f + (j * (h - 40f)) / (count - 1)
                    node to Offset(colX[lIdx + 1], cy)
                }
            }

            val outPoints = listOf(
                Color(0xFFEF4444) to Offset(colX[totalCols - 1], h * 0.26f),
                Color(0xFF22C55E) to Offset(colX[totalCols - 1], h * 0.50f),
                Color(0xFF38BDF8) to Offset(colX[totalCols - 1], h * 0.74f)
            )

            // Draw connections
            val firstHidden = hiddenPoints.firstOrNull().orEmpty()
            inPoints.forEach { ip ->
                firstHidden.forEachIndexed { idx, (_, hp) ->
                    if (firstHidden.size <= 14 || idx % 2 == 0) {
                        drawLine(lineColor, ip, hp, strokeWidth = 1f)
                    }
                }
            }
            for (l in 0 until hiddenPoints.size - 1) {
                val aList = hiddenPoints[l]
                val bList = hiddenPoints[l + 1]
                val stride = if (aList.size > 10) 2 else 1
                for (i in aList.indices step stride) {
                    val (na, pa) = aList[i]
                    for (j in bList.indices step stride) {
                        val (nb, pb) = bList[j]
                        val alpha = if (na.active && nb.active) 0.22f else 0.05f
                        drawLine(lineColor.copy(alpha = alpha), pa, pb, strokeWidth = 0.9f)
                    }
                }
            }
            val lastHidden = hiddenPoints.lastOrNull().orEmpty()
            lastHidden.forEachIndexed { idx, (n, hp) ->
                if (lastHidden.size <= 14 || idx % 2 == 0) {
                    outPoints.forEach { (_, op) ->
                        drawLine(lineColor.copy(alpha = if (n.active) 0.24f else 0.06f), hp, op, strokeWidth = 1f)
                    }
                }
            }

            // Input circles
            inPoints.forEach { p ->
                drawCircle(LabCyan, radius = 6.dp.toPx(), center = p)
                drawCircle(Color.White.copy(alpha = 0.45f), radius = 2.dp.toPx(), center = p)
            }

            // Hidden neuron circles (tap to toggle!)
            val nodeRadius = if (snapshot.neuronsPerLayer > 14) 3.8.dp.toPx() else 5.5.dp.toPx()
            hiddenPoints.forEach { col ->
                col.forEach { (node, p) ->
                    val c = if (node.active) LabEmerald else LabCoral
                    drawCircle(c, radius = nodeRadius, center = p)
                    if (node.active) {
                        drawCircle(Color.White.copy(alpha = 0.25f), radius = nodeRadius * 0.4f, center = p)
                    }
                }
            }

            // Output RGB circles
            outPoints.forEach { (c, p) ->
                drawCircle(c, radius = 6.dp.toPx(), center = p)
            }
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
        ) {
            Text(
                text = "Тап по узлу = Вкл/Выкл",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun LossSparklineChart(
    lossHistory: List<Float>,
    psnrHistory: List<Float>,
    modifier: Modifier = Modifier,
    height: Dp = 90.dp
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLowest
    val border = MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
    ) {
        if (lossHistory.size < 2) {
            Text(
                text = "График обучения (MSE / PSNR) появится после шагов",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp)) {
                val w = size.width
                val h = size.height
                val maxLoss = max(0.01f, lossHistory.maxOrNull() ?: 1f)
                val maxPsnr = max(30f, psnrHistory.maxOrNull() ?: 30f)

                val lossPath = Path()
                val fillPath = Path()
                lossHistory.forEachIndexed { idx, v ->
                    val x = (idx.toFloat() / (lossHistory.size - 1)) * w
                    val y = h - (v / maxLoss).coerceIn(0f, 1f) * h
                    if (idx == 0) {
                        lossPath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        lossPath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(LabCoral.copy(alpha = 0.28f), Color.Transparent))
                )
                drawPath(
                    path = lossPath,
                    color = LabCoral,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )

                if (psnrHistory.size >= 2) {
                    val psnrPath = Path()
                    psnrHistory.forEachIndexed { idx, v ->
                        val x = (idx.toFloat() / (psnrHistory.size - 1)) * w
                        val y = h - (v / maxPsnr).coerceIn(0f, 1f) * h
                        if (idx == 0) psnrPath.moveTo(x, y) else psnrPath.lineTo(x, y)
                    }
                    drawPath(
                        path = psnrPath,
                        color = LabEmerald,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("● MSE", style = MaterialTheme.typography.labelSmall, color = LabCoral)
                Text("● PSNR", style = MaterialTheme.typography.labelSmall, color = LabEmerald)
            }
        }
    }
}

@Composable
fun WeightHistogramBar(
    bins: List<Float>,
    modifier: Modifier = Modifier,
    height: Dp = 74.dp
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerLowest
    val border = MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(8.dp)
    ) {
        if (bins.isEmpty()) {
            Text(
                "Нет данных весов",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barW = size.width / bins.size.toFloat()
                bins.forEachIndexed { idx, norm ->
                    val bh = (norm.coerceIn(0.03f, 1f)) * size.height
                    val color = when {
                        idx < 5 -> LabViolet
                        idx > 10 -> LabCyan
                        else -> LabEmerald
                    }
                    drawRect(
                        color = color.copy(alpha = 0.85f),
                        topLeft = Offset(idx * barW + 2f, size.height - bh),
                        size = Size((barW - 4f).coerceAtLeast(2f), bh)
                    )
                }
            }
        }
    }
}

@Composable
fun HdPreviewDialog(
    bitmap: Bitmap,
    resolution: Int,
    renderTimeMs: Long,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "HD Super-Resolution $resolution×$resolution",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Прямой инференс нейросети за ${renderTimeMs}мс",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabAmber
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "HD результат $resolution x $resolution",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Закрыть")
                    }
                    Button(
                        onClick = {
                            onSave()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).testTag("save_hd_png_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Сохранить PNG")
                    }
                }
            }
        }
    }
}
