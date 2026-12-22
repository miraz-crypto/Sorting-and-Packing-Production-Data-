package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Formatters
import com.example.model.SizeTotal
import com.example.model.StockItem
import com.example.model.StockSort
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradeStackedBar
import com.example.ui.components.ModelSearchField
import com.example.ui.components.PlantBadge
import com.example.ui.components.PlantFilterRow
import com.example.ui.components.SectionCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGradeColors
import com.example.viewmodel.ProductionFilters

@Composable
fun StockScreen(
    stockItems: List<StockItem>,
    sizeTotals: List<SizeTotal>,
    knownSizes: List<String>,
    filters: ProductionFilters,
    canEnterData: Boolean,
    onSelectPlant: (String?) -> Unit,
    onSelectSize: (String?) -> Unit,
    onModelQueryChange: (String) -> Unit,
    onSelectSort: (StockSort) -> Unit,
    onClearFilters: () -> Unit,
    onQuickLog: (plant: String, size: String, sqmPerBox: Double, model: String) -> Unit,
    onNewEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradeColors = LocalGradeColors.current
    val totalSqmAll = stockItems.sumOf { it.summary.totalSqm }
    val totalBoxesAll = stockItems.sumOf { it.summary.totalBoxes }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ModelSearchField(
                    query = filters.modelQuery,
                    onQueryChange = onModelQueryChange,
                    placeholder = "Filter stock by model name or size..."
                )
            }

            item {
                PlantFilterRow(
                    selectedPlant = filters.selectedPlant,
                    onSelectPlant = onSelectPlant
                )
            }

            // Size Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filters.selectedSize == null,
                        onClick = { onSelectSize(null) },
                        label = { Text("All Sizes") }
                    )
                    knownSizes.forEach { size ->
                        FilterChip(
                            selected = filters.selectedSize.equals(size, ignoreCase = true),
                            onClick = { onSelectSize(size) },
                            label = { Text(size) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }
            }

            // Summary Header + Sort
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${Formatters.sqm(totalSqmAll)} m² in stock",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${stockItems.size} model groups · ${Formatters.boxes(totalBoxesAll)} boxes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Sort,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StockSort.entries.forEach { sort ->
                            FilterChip(
                                selected = filters.stockSort == sort,
                                onClick = { onSelectSort(sort) },
                                label = { Text(sort.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            // Horizontal Size Totals Strip
            if (sizeTotals.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Totals by Tile Size",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            sizeTotals.forEach { st ->
                                val isSelected = filters.selectedSize.equals(st.size, ignoreCase = true)
                                Surface(
                                    onClick = { onSelectSize(st.size) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.width(146.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = st.size,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${Formatters.sqm(st.summary.totalSqm)} m²",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${st.modelCount} models · A ${Formatters.pct(st.summary.aPercent)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (stockItems.isEmpty()) {
                item {
                    val hasFilter = filters.selectedPlant != null || filters.selectedSize != null || filters.modelQuery.isNotBlank()
                    SectionCard {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Inventory2,
                            title = "No matching stock items",
                            subtitle = if (canEnterData) {
                                "Adjust your plant, size, or model filter — or add a new daily sorting & packing production entry."
                            } else {
                                "Adjust your plant, size, or model filter to inspect operator-logged inventory."
                            },
                            actionLabel = when {
                                hasFilter -> "Clear Filters"
                                canEnterData -> "New Entry"
                                else -> null
                            },
                            onAction = when {
                                hasFilter -> onClearFilters
                                canEnterData -> onNewEntry
                                else -> null
                            }
                        )
                    }
                }
            } else {
                items(stockItems, key = { it.key }) { item ->
                    val s = item.summary
                    SectionCard(modifier = Modifier.testTag("stock_card_${item.key}")) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = item.model,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PlantBadge(plant = item.plant)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = "${item.size} · ${Formatters.sqmPerBox(item.sqmPerBox)} m²",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${Formatters.sqm(s.totalSqm)} m²",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${Formatters.boxes(s.totalBoxes)} boxes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            GradeStackedBar(
                                aPercent = s.aPercent,
                                bPercent = s.bPercent,
                                rejectionPercent = s.rejectionPercent,
                                height = 9.dp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StockGradeBox(
                                    title = "A Grade",
                                    boxes = s.aBoxes,
                                    sqm = s.aSqm,
                                    pct = s.aPercent,
                                    fg = gradeColors.gradeA,
                                    bg = gradeColors.gradeASoft,
                                    modifier = Modifier.weight(1f)
                                )
                                StockGradeBox(
                                    title = "B Grade",
                                    boxes = s.bBoxes,
                                    sqm = s.bSqm,
                                    pct = s.bPercent,
                                    fg = gradeColors.gradeB,
                                    bg = gradeColors.gradeBSoft,
                                    modifier = Modifier.weight(1f)
                                )
                                StockGradeBox(
                                    title = "Rejection",
                                    boxes = s.rejectionBoxes,
                                    sqm = s.rejectionSqm,
                                    pct = s.rejectionPercent,
                                    fg = gradeColors.rejection,
                                    bg = gradeColors.rejectionSoft,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.entryCount} logs · Last: ${Formatters.shortDate(item.lastDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (canEnterData) {
                                    TextButton(
                                        onClick = { onQuickLog(item.plant, item.size, item.sqmPerBox, item.model) }
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Daily Log")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StockGradeBox(
    title: String,
    boxes: Long,
    sqm: Double,
    pct: Double,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg
                )
                Text(
                    text = Formatters.pct(pct),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
            }
            Text(
                text = "${Formatters.sqm(sqm)} m²",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = "${Formatters.boxes(boxes)} box",
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.85f)
            )
        }
    }
}
