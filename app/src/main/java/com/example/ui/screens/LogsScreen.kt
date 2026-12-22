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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Formatters
import com.example.model.GradeSummary
import com.example.model.ProductionEntry
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradePill
import com.example.ui.components.GradeStackedBar
import com.example.ui.components.ModelSearchField
import com.example.ui.components.PlantBadge
import com.example.ui.components.PlantFilterRow
import com.example.ui.components.SectionCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGradeColors
import com.example.viewmodel.ProductionFilters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(
    entries: List<ProductionEntry>,
    knownModels: List<String>,
    knownSizes: List<String>,
    filters: ProductionFilters,
    canEnterData: Boolean,
    canExportData: Boolean,
    onSelectPlant: (String?) -> Unit,
    onSelectSize: (String?) -> Unit,
    onModelQueryChange: (String) -> Unit,
    onSelectModelExact: (String?) -> Unit,
    onSelectDate: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onEditEntry: (ProductionEntry) -> Unit,
    onDeleteEntry: (ProductionEntry) -> Unit,
    onOpenExport: () -> Unit,
    onNewEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradeColors = LocalGradeColors.current
    var showDatePicker by remember { mutableStateOf(false) }
    val filteredSummary = remember(entries) { GradeSummary.fromEntries(entries) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onSelectDate(fmt.format(Date(millis)))
                        }
                        showDatePicker = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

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
                    placeholder = "Search model, size or plant..."
                )
            }

            item {
                PlantFilterRow(
                    selectedPlant = filters.selectedPlant,
                    onSelectPlant = onSelectPlant
                )
            }

            // Size & Date Filter Bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = filters.selectedDate != null,
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(Icons.Rounded.CalendarToday, null, Modifier.size(16.dp))
                        },
                        label = {
                            Text(filters.selectedDate?.let { Formatters.shortDate(it) } ?: "Pick Date")
                        },
                        trailingIcon = if (filters.selectedDate != null) {
                            {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Clear date",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("logs_date_filter_chip")
                    )

                    if (filters.selectedDate != null) {
                        TextButton(onClick = { onSelectDate(null) }) {
                            Text("All Dates")
                        }
                    }

                    knownSizes.forEach { size ->
                        FilterChip(
                            selected = filters.selectedSize.equals(size, ignoreCase = true),
                            onClick = { onSelectSize(size) },
                            label = { Text(size) }
                        )
                    }
                }
            }

            // Model Exact Filter Chips (from user's manually entered models!)
            if (knownModels.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Filter by Model",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = filters.selectedModelExact == null,
                                onClick = { onSelectModelExact(null) },
                                label = { Text("All Models") }
                            )
                            knownModels.forEach { model ->
                                FilterChip(
                                    selected = filters.selectedModelExact.equals(model, ignoreCase = true),
                                    onClick = { onSelectModelExact(model) },
                                    label = { Text(model) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Filtered Total Strip + Export Button
            item {
                SectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${Formatters.sqm(filteredSummary.totalSqm)} m² (${entries.size} entries)",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "A ${Formatters.pct(filteredSummary.aPercent)} · B ${Formatters.pct(filteredSummary.bPercent)} · Rej ${Formatters.pct(filteredSummary.rejectionPercent)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canExportData) {
                            OutlinedButton(
                                onClick = onOpenExport,
                                enabled = entries.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("logs_export_csv_button")
                            ) {
                                Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CSV")
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "Export: Mgr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    SectionCard {
                        val hasFilter = filters.selectedPlant != null ||
                            filters.selectedSize != null ||
                            filters.selectedModelExact != null ||
                            filters.selectedDate != null ||
                            filters.modelQuery.isNotBlank()
                        EmptyStatePanel(
                            icon = Icons.Rounded.ReceiptLong,
                            title = if (hasFilter) "No logs match filters" else "No daily logs recorded",
                            subtitle = when {
                                hasFilter -> "Try clearing one of your active filters to see all production entries."
                                canEnterData -> "Tap New Entry to record A Grade, B Grade, and Rejection boxes for any plant, size, and model."
                                else -> "No operator production logs have been recorded yet."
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
                items(entries, key = { it.id }) { entry ->
                    SectionCard(modifier = Modifier.testTag("log_entry_${entry.id}")) {
                        Column(
                            modifier = Modifier.padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PlantBadge(plant = entry.plant)
                                        Text(
                                            text = Formatters.shortDate(entry.date),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = entry.model,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${entry.size} (${Formatters.sqmPerBox(entry.sqmPerBox)} m²/box) · ${Formatters.boxes(entry.totalBoxes)} boxes · ${entry.createdByLabel.ifBlank { "Operator" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${Formatters.sqm(entry.totalSqm)} m²",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (canEnterData) {
                                        Row {
                                            IconButton(
                                                onClick = { onEditEntry(entry) },
                                                modifier = Modifier.testTag("edit_entry_${entry.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = stringResource(R.string.cd_edit_entry),
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteEntry(entry) },
                                                modifier = Modifier.testTag("delete_entry_${entry.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = stringResource(R.string.cd_delete_entry),
                                                    modifier = Modifier.size(18.dp),
                                                    tint = gradeColors.rejection
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            GradeStackedBar(
                                aPercent = entry.aGradePercent,
                                bPercent = entry.bGradePercent,
                                rejectionPercent = entry.rejectionPercent,
                                height = 8.dp
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GradePill(
                                    label = "A",
                                    value = "${entry.aGradeBoxes}b · ${Formatters.sqm(entry.aGradeSqm)}m² · ${Formatters.pct(entry.aGradePercent)}",
                                    fg = gradeColors.gradeA,
                                    bg = gradeColors.gradeASoft
                                )
                                GradePill(
                                    label = "B",
                                    value = "${entry.bGradeBoxes}b · ${Formatters.sqm(entry.bGradeSqm)}m² · ${Formatters.pct(entry.bGradePercent)}",
                                    fg = gradeColors.gradeB,
                                    bg = gradeColors.gradeBSoft
                                )
                                GradePill(
                                    label = "Rej",
                                    value = "${entry.rejectionBoxes}b · ${Formatters.sqm(entry.rejectionSqm)}m² · ${Formatters.pct(entry.rejectionPercent)}",
                                    fg = gradeColors.rejection,
                                    bg = gradeColors.rejectionSoft
                                )
                            }

                            if (entry.notes.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = entry.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
