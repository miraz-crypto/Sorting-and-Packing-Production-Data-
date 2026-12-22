package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DashboardRange
import com.example.model.Formatters
import com.example.ui.components.DailyTrendChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradeLegendRow
import com.example.ui.components.GradeMixDonutChart
import com.example.ui.components.GradeStackedBar
import com.example.ui.components.PlantFilterRow
import com.example.ui.components.PlantGradeComparisonChart
import com.example.ui.components.SectionCard
import com.example.ui.components.SizeOutputBarChart
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGradeColors
import com.example.viewmodel.DashboardMetrics
import com.example.viewmodel.ProductionFilters

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    filters: ProductionFilters,
    canEnterData: Boolean,
    onSelectRange: (DashboardRange) -> Unit,
    onSelectPlant: (String?) -> Unit,
    onNewEntry: () -> Unit,
    hasAnyRecords: Boolean,
    modifier: Modifier = Modifier
) {
    val gradeColors = LocalGradeColors.current
    val summary = metrics.overallSummary

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Time Range Selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DashboardRange.entries.forEach { range ->
                        FilterChip(
                            selected = filters.dashboardRange == range,
                            onClick = { onSelectRange(range) },
                            label = { Text(range.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier.testTag("range_chip_${range.label.lowercase()}")
                        )
                    }
                    if (filters.selectedSize != null || filters.modelQuery.isNotBlank() || filters.selectedModelExact != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "Filtered view",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Plant Filter Row
            item {
                PlantFilterRow(
                    selectedPlant = filters.selectedPlant,
                    onSelectPlant = onSelectPlant
                )
            }

            // Hero Total Production Card (always visible with real numbers)
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_hero_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF0F3D3E),
                                        Color(0xFF19585A),
                                        Color(0xFF0B2C2D)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column {
                                    Text(
                                        text = filters.selectedPlant?.let { "$it · Total Output" }
                                            ?: "Total Production · All 3 Plants",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFD5EAE9)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = Formatters.sqm(summary.totalSqm),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.displaySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "m²",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color(0xFFD5EAE9),
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = "${Formatters.boxes(summary.totalBoxes)} boxes · ${metrics.entryCount} daily logs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = "A Grade Yield",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFD5EAE9)
                                        )
                                        Text(
                                            text = Formatters.pct(summary.aPercent),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF86EFAC)
                                        )
                                    }
                                }
                            }

                            if (summary.totalSqm > 0.0) {
                                GradeStackedBar(
                                    aPercent = summary.aPercent,
                                    bPercent = summary.bPercent,
                                    rejectionPercent = summary.rejectionPercent,
                                    height = 12.dp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeroGradeTile(
                                    label = "A Grade",
                                    pct = Formatters.pct(summary.aPercent),
                                    sqm = "${Formatters.sqm(summary.aSqm)} m²",
                                    accent = Color(0xFF86EFAC),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroGradeTile(
                                    label = "B Grade",
                                    pct = Formatters.pct(summary.bPercent),
                                    sqm = "${Formatters.sqm(summary.bSqm)} m²",
                                    accent = Color(0xFFFDE68A),
                                    modifier = Modifier.weight(1f)
                                )
                                HeroGradeTile(
                                    label = "Rejection",
                                    pct = Formatters.pct(summary.rejectionPercent),
                                    sqm = "${Formatters.sqm(summary.rejectionSqm)} m²",
                                    accent = Color(0xFFFCA5A5),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (!hasAnyRecords) {
                item {
                    SectionCard {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Analytics,
                            title = "No production data yet",
                            subtitle = if (canEnterData) {
                                "Start logging your daily sorting and packing boxes for Plant 1, Plant 2, or Plant 3 to unlock trend charts and live stock totals in m²."
                            } else {
                                "No daily logs have been submitted by operators yet. Reports and charts will appear here automatically."
                            },
                            actionLabel = if (canEnterData) "Add First Entry" else null,
                            onAction = if (canEnterData) onNewEntry else null
                        )
                    }
                }
            } else {
                // Quick KPI Trio
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompactStatCard(
                            icon = Icons.Rounded.Category,
                            label = "Models",
                            value = metrics.activeModelsCount.toString(),
                            sub = "active SKUs",
                            modifier = Modifier.weight(1f)
                        )
                        CompactStatCard(
                            icon = Icons.Rounded.Straighten,
                            label = "Sizes",
                            value = metrics.activeSizesCount.toString(),
                            sub = "logged",
                            modifier = Modifier.weight(1f)
                        )
                        CompactStatCard(
                            icon = Icons.Rounded.CalendarToday,
                            label = "Peak Day",
                            value = metrics.bestDay?.let { Formatters.sqmCompact(it.summary.totalSqm) } ?: "0",
                            sub = metrics.bestDay?.let { Formatters.axisDate(it.date) } ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Daily Production Trend Chart
                item {
                    SectionCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Daily Production Trend",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap any day bar to inspect exact m² & grade split",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Analytics,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            GradeLegendRow()
                            DailyTrendChart(points = metrics.trendPoints)
                        }
                    }
                }

                // Grade Percentage Across 3 Plants
                item {
                    SectionCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "A / B / Rejection Across 3 Plants",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap a plant row to filter the entire dashboard",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                            PlantGradeComparisonChart(
                                plantBreakdowns = metrics.plantBreakdowns,
                                selectedPlant = filters.selectedPlant,
                                onSelectPlant = { plant -> onSelectPlant(plant) }
                            )
                        }
                    }
                }

                // Overall Grade Mix Donut
                item {
                    SectionCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Quality Grade Mix (m²)",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            GradeMixDonutChart(summary = summary)
                        }
                    }
                }

                // Tile Size Breakdown Bars
                item {
                    SectionCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Output by Tile Size (m²)",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = gradeColors.plant1
                                )
                            }
                            SizeOutputBarChart(sizes = metrics.topSizes)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroGradeTile(
    label: String,
    pct: String,
    sqm: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.11f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f)
            )
            Text(
                text = pct,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = sqm,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun CompactStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    SectionCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$label · $sub",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
