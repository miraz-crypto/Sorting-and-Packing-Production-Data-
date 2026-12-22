package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Formatters
import com.example.model.ProductionEntry
import com.example.model.TileCatalog
import com.example.ui.components.GradeStackedBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGradeColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class EntryFormDraft(
    val existingId: String? = null,
    val date: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
    val plant: String = "Plant 1",
    val size: String = "60*60",
    val sqmPerBox: Double = 1.44,
    val model: String = "",
    val aGradeBoxes: String = "",
    val bGradeBoxes: String = "",
    val rejectionBoxes: String = "",
    val notes: String = ""
) {
    companion object {
        fun fromEntry(e: ProductionEntry) = EntryFormDraft(
            existingId = e.id,
            date = e.date,
            plant = e.plant,
            size = e.size,
            sqmPerBox = e.sqmPerBox,
            model = e.model,
            aGradeBoxes = if (e.aGradeBoxes > 0) e.aGradeBoxes.toString() else "",
            bGradeBoxes = if (e.bGradeBoxes > 0) e.bGradeBoxes.toString() else "",
            rejectionBoxes = if (e.rejectionBoxes > 0) e.rejectionBoxes.toString() else "",
            notes = e.notes
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryFormSheet(
    initialDraft: EntryFormDraft,
    knownModels: List<String>,
    isSaving: Boolean,
    onSave: (
        existingId: String?,
        date: String,
        plant: String,
        size: String,
        sqmPerBox: Double,
        model: String,
        aGradeBoxes: Long,
        bGradeBoxes: Long,
        rejectionBoxes: Long,
        notes: String,
        onError: (String) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val gradeColors = LocalGradeColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var date by remember(initialDraft) { mutableStateOf(initialDraft.date) }
    var plant by remember(initialDraft) { mutableStateOf(initialDraft.plant) }
    var sizeText by remember(initialDraft) { mutableStateOf(initialDraft.size) }
    var sqmPerBoxText by remember(initialDraft) { mutableStateOf(Formatters.sqmPerBox(initialDraft.sqmPerBox)) }
    var modelText by remember(initialDraft) { mutableStateOf(initialDraft.model) }
    var aBoxesText by remember(initialDraft) { mutableStateOf(initialDraft.aGradeBoxes) }
    var bBoxesText by remember(initialDraft) { mutableStateOf(initialDraft.bGradeBoxes) }
    var rBoxesText by remember(initialDraft) { mutableStateOf(initialDraft.rejectionBoxes) }
    var notesText by remember(initialDraft) { mutableStateOf(initialDraft.notes) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val sqmPerBox = sqmPerBoxText.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 100.0 } ?: 0.0
    val aBoxes = aBoxesText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val bBoxes = bBoxesText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val rBoxes = rBoxesText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

    val totalBoxes = aBoxes + bBoxes + rBoxes
    val aSqm = aBoxes * sqmPerBox
    val bSqm = bBoxes * sqmPerBox
    val rSqm = rBoxes * sqmPerBox
    val totalSqm = aSqm + bSqm + rSqm

    val aPct = if (totalSqm > 0.0) (aSqm / totalSqm) * 100.0 else 0.0
    val bPct = if (totalSqm > 0.0) (bSqm / totalSqm) * 100.0 else 0.0
    val rPct = if (totalSqm > 0.0) (rSqm / totalSqm) * 100.0 else 0.0

    val modelSuggestions = remember(modelText, knownModels) {
        val q = modelText.trim()
        if (q.isEmpty()) knownModels.take(6)
        else knownModels.filter {
            it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
        }.take(6)
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            date = fmt.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (initialDraft.existingId == null) "New Daily Entry" else "Edit Production Entry",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Enter boxes to auto-calculate m² and grade %",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { if (!isSaving) onDismiss() },
                    modifier = Modifier.testTag("close_entry_sheet")
                ) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.cd_close_dialog))
                }
            }

            // Date & Plant
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("entry_date_button")
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = stringResource(R.string.cd_pick_date), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = Formatters.shortDate(date),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TileCatalog.PLANTS.forEachIndexed { idx, p ->
                        FilterChip(
                            selected = plant == p,
                            onClick = { plant = p },
                            label = { Text(p) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("entry_plant_${idx + 1}")
                        )
                    }
                }
            }

            // Tile Size Presets + Manual Entry
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tile Size (select preset or type manually)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TileCatalog.PRESET_SIZES.forEach { preset ->
                        val selected = sizeText.equals(preset.label, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                sizeText = preset.label
                                sqmPerBoxText = Formatters.sqmPerBox(preset.sqmPerBox)
                                errorText = null
                            },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                            )
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = sizeText,
                        onValueChange = { input ->
                            sizeText = input.take(40)
                            TileCatalog.sqmForSize(input)?.let { matched ->
                                sqmPerBoxText = Formatters.sqmPerBox(matched)
                            }
                            errorText = null
                        },
                        label = { Text("Size (Manual)") },
                        placeholder = { Text("e.g. 60*60 or 45*90") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("entry_size_input")
                    )
                    OutlinedTextField(
                        value = sqmPerBoxText,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                sqmPerBoxText = filtered.take(8)
                                errorText = null
                            }
                        },
                        label = { Text("m² / Box") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("entry_sqm_per_box_input")
                    )
                }
            }

            // Manual Model Input with Quick Suggestions
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = modelText,
                    onValueChange = {
                        modelText = it.take(80)
                        errorText = null
                    },
                    label = { Text("Tile Model (Manual Entry)") },
                    placeholder = { Text("e.g. Statuario Marble 601") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("entry_model_input")
                )
                if (modelSuggestions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        modelSuggestions.forEach { sug ->
                            FilterChip(
                                selected = false,
                                onClick = { modelText = sug },
                                label = { Text(sug, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            // Boxes Inputs (A Grade / B Grade / Rejection)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Production Quantity (in Boxes)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = aBoxesText,
                        onValueChange = {
                            aBoxesText = it.filter(Char::isDigit).take(7)
                            errorText = null
                        },
                        label = { Text("A Grade") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("entry_a_boxes_input")
                    )
                    OutlinedTextField(
                        value = bBoxesText,
                        onValueChange = {
                            bBoxesText = it.filter(Char::isDigit).take(7)
                            errorText = null
                        },
                        label = { Text("B Grade") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("entry_b_boxes_input")
                    )
                    OutlinedTextField(
                        value = rBoxesText,
                        onValueChange = {
                            rBoxesText = it.filter(Char::isDigit).take(7)
                            errorText = null
                        },
                        label = { Text("Rejection") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("entry_r_boxes_input")
                    )
                }
            }

            // Live Result Calculation Panel (m² and %)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, gradeColors.border, RoundedCornerShape(18.dp))
                    .testTag("live_calculation_panel")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Result (m² & %)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${Formatters.sqm(totalSqm)} m² · $totalBoxes box",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    GradeStackedBar(
                        aPercent = aPct,
                        bPercent = bPct,
                        rejectionPercent = rPct,
                        height = 10.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveResultCell(
                            label = "A Grade",
                            sqm = aSqm,
                            pct = aPct,
                            fg = gradeColors.gradeA,
                            bg = gradeColors.gradeASoft,
                            modifier = Modifier.weight(1f)
                        )
                        LiveResultCell(
                            label = "B Grade",
                            sqm = bSqm,
                            pct = bPct,
                            fg = gradeColors.gradeB,
                            bg = gradeColors.gradeBSoft,
                            modifier = Modifier.weight(1f)
                        )
                        LiveResultCell(
                            label = "Rejection",
                            sqm = rSqm,
                            pct = rPct,
                            fg = gradeColors.rejection,
                            bg = gradeColors.rejectionSoft,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Optional Notes
            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it.take(300) },
                label = { Text("Notes (Optional)") },
                placeholder = { Text("Shift, shade code, or defect remarks") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_notes_input")
            )

            if (errorText != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = gradeColors.rejectionSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorText ?: "",
                        color = gradeColors.rejection,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val trimmedSize = sizeText.trim()
                    val trimmedModel = modelText.trim()
                    when {
                        trimmedSize.isEmpty() -> errorText = "Please select or enter a tile size."
                        sqmPerBox <= 0.0 -> errorText = "Enter a valid m² per box value (> 0)."
                        trimmedModel.isEmpty() -> errorText = "Please enter the tile model name."
                        totalBoxes <= 0L -> errorText = "Enter at least 1 box in A Grade, B Grade, or Rejection."
                        else -> {
                            errorText = null
                            onSave(
                                initialDraft.existingId,
                                date,
                                plant,
                                trimmedSize,
                                sqmPerBox,
                                trimmedModel,
                                aBoxes,
                                bBoxes,
                                rBoxes,
                                notesText.trim(),
                                { err -> errorText = err }
                            )
                        }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_entry_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Saving...")
                } else {
                    Icon(Icons.Rounded.Check, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (initialDraft.existingId == null) "Save Production Entry" else "Update Entry",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveResultCell(
    label: String,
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
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
            Text(
                text = Formatters.pct(pct),
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = "${Formatters.sqm(sqm)} m²",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.85f)
            )
        }
    }
}
