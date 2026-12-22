package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DailyTrendPoint
import com.example.model.Formatters
import com.example.model.GradeSummary
import com.example.model.PlantBreakdown
import com.example.model.SizeTotal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGradeColors
import kotlin.math.max

/**
 * Stacked bar chart showing daily production (m²) split by A Grade, B Grade, and Rejection,
 * overlaid with a sleek total trend line and interactive tap-to-inspect callout.
 */
@Composable
fun DailyTrendChart(
    points: List<DailyTrendPoint>,
    modifier: Modifier = Modifier
) {
    val gradeColors = LocalGradeColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val trendLineColor = MaterialTheme.colorScheme.primary
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }

    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Add daily entries to visualize trends in m²",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val safeIndex = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[safeIndex]
    val maxTotal = max(points.maxOf { it.summary.totalSqm }, 1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        // Selected point readout pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = Formatters.shortDate(selected.date),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${Formatters.boxes(selected.summary.totalBoxes)} boxes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${Formatters.sqm(selected.summary.totalSqm)} m²",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "A ${Formatters.pct(selected.summary.aPercent)} · B ${Formatters.pct(selected.summary.bPercent)} · R ${Formatters.pct(selected.summary.rejectionPercent)}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Y-axis compact labels
            Column(
                modifier = Modifier
                    .height(168.dp)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    Formatters.sqmCompact(maxTotal),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    Formatters.sqmCompact(maxTotal / 2.0),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "0",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Main chart canvas
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(168.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val step = size.width.toFloat() / points.size.coerceAtLeast(1)
                            val tapped = (offset.x / step).toInt().coerceIn(0, points.lastIndex)
                            selectedIdx = tapped
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val topPad = 12f
                val bottomPad = 6f
                val chartH = h - topPad - bottomPad

                // Horizontal grid lines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = topPad + chartH * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f
                    )
                }

                val count = points.size
                val slotW = w / count
                val barW = (slotW * 0.58f).coerceIn(8f, 44f)
                val linePoints = mutableListOf<Offset>()

                points.forEachIndexed { i, point ->
                    val cx = slotW * i + slotW / 2f
                    val left = cx - barW / 2f
                    val isSelected = i == safeIndex

                    // Subtle highlight backdrop for selected column
                    if (isSelected) {
                        drawRoundRect(
                            color = trendLineColor.copy(alpha = 0.09f),
                            topLeft = Offset(slotW * i + 2f, 0f),
                            size = Size(slotW - 4f, h),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }

                    val aH = ((point.summary.aSqm / maxTotal) * chartH).toFloat()
                    val bH = ((point.summary.bSqm / maxTotal) * chartH).toFloat()
                    val rH = ((point.summary.rejectionSqm / maxTotal) * chartH).toFloat()

                    var curBottom = topPad + chartH

                    if (aH > 0f) {
                        drawRoundRect(
                            color = if (isSelected) gradeColors.gradeA else gradeColors.gradeA.copy(alpha = 0.72f),
                            topLeft = Offset(left, curBottom - aH),
                            size = Size(barW, aH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        curBottom -= aH
                    }
                    if (bH > 0f) {
                        drawRect(
                            color = if (isSelected) gradeColors.gradeB else gradeColors.gradeB.copy(alpha = 0.75f),
                            topLeft = Offset(left, curBottom - bH),
                            size = Size(barW, bH)
                        )
                        curBottom -= bH
                    }
                    if (rH > 0f) {
                        drawRoundRect(
                            color = if (isSelected) gradeColors.rejection else gradeColors.rejection.copy(alpha = 0.78f),
                            topLeft = Offset(left, curBottom - rH),
                            size = Size(barW, rH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        curBottom -= rH
                    }
                    linePoints.add(Offset(cx, curBottom))
                }

                // Total trend line overlay
                if (linePoints.size >= 2) {
                    val path = Path().apply {
                        moveTo(linePoints.first().x, linePoints.first().y)
                        for (i in 1 until linePoints.size) {
                            val prev = linePoints[i - 1]
                            val curr = linePoints[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = trendLineColor,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }

                linePoints.forEachIndexed { i, pt ->
                    val isSelected = i == safeIndex
                    drawCircle(
                        color = Color.White,
                        radius = if (isSelected) 9f else 5f,
                        center = pt
                    )
                    drawCircle(
                        color = trendLineColor,
                        radius = if (isSelected) 6f else 3.5f,
                        center = pt
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // X-axis labels (first, middle, last or all if <= 6)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val labelIndices = when {
                points.size <= 5 -> points.indices.toList()
                else -> listOf(0, points.lastIndex / 2, points.lastIndex)
            }
            labelIndices.forEach { idx ->
                Text(
                    text = Formatters.axisDate(points[idx].date),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == safeIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == safeIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Grouped bar & percentage comparison of A Grade %, B Grade %, and Rejection % across Plants 1, 2, and 3.
 */
@Composable
fun PlantGradeComparisonChart(
    plantBreakdowns: List<PlantBreakdown>,
    selectedPlant: String?,
    onSelectPlant: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val gradeColors = LocalGradeColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        plantBreakdowns.forEach { pb ->
            val isHighlighted = selectedPlant == null || selectedPlant == pb.plant
            val s = pb.summary
            val plantAccent = when (pb.plant) {
                "Plant 1" -> gradeColors.plant1
                "Plant 2" -> gradeColors.plant2
                else -> gradeColors.plant3
            }
            Surface(
                onClick = { onSelectPlant(pb.plant) },
                shape = RoundedCornerShape(14.dp),
                color = if (selectedPlant == pb.plant) {
                    plantAccent.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isHighlighted) 0.42f else 0.18f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(plantAccent)
                            )
                            Text(
                                text = pb.plant,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${pb.entryCount} logs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${Formatters.sqm(s.totalSqm)} m²",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (s.totalSqm > 0.0) {
                        GradeStackedBar(
                            aPercent = s.aPercent,
                            bPercent = s.bPercent,
                            rejectionPercent = s.rejectionPercent,
                            height = 14.dp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniPercentStat("A Grade", s.aPercent, gradeColors.gradeA)
                            MiniPercentStat("B Grade", s.bPercent, gradeColors.gradeB)
                            MiniPercentStat("Rejection", s.rejectionPercent, gradeColors.rejection)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        )
                        Text(
                            text = "No entries recorded in this range",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPercentStat(label: String, pct: Double, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = Formatters.pct(pct),
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

/**
 * Crisp Donut chart summarizing overall A Grade, B Grade, and Rejection mix in m² and %.
 */
@Composable
fun GradeMixDonutChart(
    summary: GradeSummary,
    modifier: Modifier = Modifier
) {
    val gradeColors = LocalGradeColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier.size(138.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(138.dp)) {
                val strokeWidth = 22.dp.toPx()
                val pad = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(pad, pad)

                if (summary.totalSqm <= 0.0) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth)
                    )
                    return@Canvas
                }

                val aSweep = (summary.aPercent / 100.0 * 360.0).toFloat()
                val bSweep = (summary.bPercent / 100.0 * 360.0).toFloat()
                val rSweep = (summary.rejectionPercent / 100.0 * 360.0).toFloat()

                var start = -90f
                if (aSweep > 0f) {
                    drawArc(
                        color = gradeColors.gradeA,
                        startAngle = start,
                        sweepAngle = aSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    start += aSweep
                }
                if (bSweep > 0f) {
                    drawArc(
                        color = gradeColors.gradeB,
                        startAngle = start,
                        sweepAngle = bSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    start += bSweep
                }
                if (rSweep > 0f) {
                    drawArc(
                        color = gradeColors.rejection,
                        startAngle = start,
                        sweepAngle = rSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = Formatters.sqmCompact(summary.totalSqm),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "total m²",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DonutLegendRow(
                label = "A Grade",
                sqm = summary.aSqm,
                pct = summary.aPercent,
                boxes = summary.aBoxes,
                color = gradeColors.gradeA
            )
            DonutLegendRow(
                label = "B Grade",
                sqm = summary.bSqm,
                pct = summary.bPercent,
                boxes = summary.bBoxes,
                color = gradeColors.gradeB
            )
            DonutLegendRow(
                label = "Rejection",
                sqm = summary.rejectionSqm,
                pct = summary.rejectionPercent,
                boxes = summary.rejectionBoxes,
                color = gradeColors.rejection
            )
        }
    }
}

@Composable
private fun DonutLegendRow(
    label: String,
    sqm: Double,
    pct: Double,
    boxes: Long,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${Formatters.boxes(boxes)} boxes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = Formatters.pct(pct),
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = "${Formatters.sqm(sqm)} m²",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Horizontal ranked bar chart for Tile Size output totals in m².
 */
@Composable
fun SizeOutputBarChart(
    sizes: List<SizeTotal>,
    modifier: Modifier = Modifier
) {
    if (sizes.isEmpty()) {
        Text(
            text = "No tile sizes logged yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val maxSqm = max(sizes.maxOf { it.summary.totalSqm }, 1.0)
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        sizes.take(8).forEach { st ->
            val fraction = (st.summary.totalSqm / maxSqm).toFloat().coerceIn(0.03f, 1f)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = st.size,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.sqmPerBox(st.sqmPerBox)} m²/box · ${st.modelCount}m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${Formatters.sqm(st.summary.totalSqm)} m²",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = primary
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(10.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(primary, secondary.copy(alpha = 0.85f))
                                )
                            )
                    )
                }
            }
        }
    }
}
