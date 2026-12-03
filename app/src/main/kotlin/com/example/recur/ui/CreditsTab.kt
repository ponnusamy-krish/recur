@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.recur.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.recur.data.CreditPool
import com.example.recur.data.Cycle
import com.example.recur.data.Money
import com.example.recur.data.PoolPresets
import com.example.recur.data.UnitSuggestions
import com.example.recur.domain.PoolRow
import com.example.recur.domain.UiState
import com.example.recur.domain.advance
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun CreditsTab(
    state: UiState,
    contentPadding: PaddingValues,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onSetRemaining: (Long, Double) -> Unit,
) {
    if (!state.loaded) return
    if (state.pools.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.Toll,
            title = "Keep an eye on AI credits",
            text = "Track API balances, monthly request limits or fast hours. Copy the number from each platform's billing page; Recur works out how fast you use it and warns you before you run out.",
            primary = "Add credits" to onAdd,
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    var updating by rememberSaveable { mutableStateOf<Long?>(null) }
    LazyColumn(
        contentPadding = contentPadding.plus(PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("pool_list"),
    ) {
        items(state.pools, key = { it.pool.id }, contentType = { "pool" }) { row ->
            PoolCard(row, onUpdate = { updating = row.pool.id }, onEdit = { onEdit(row.pool.id) }, modifier = Modifier.animateItem())
        }
    }
    updating?.let { id ->
        val pool = state.pools.find { it.pool.id == id }?.pool
        if (pool == null) updating = null
        else UpdateBalanceDialog(pool, onDismiss = { updating = null }, onSave = { onSetRemaining(id, it); updating = null })
    }
}

@Composable
private fun PoolCard(row: PoolRow, onUpdate: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val p = row.pool
    val cs = MaterialTheme.colorScheme
    val progress by animateFloatAsState(row.fraction, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow), label = "fill")
    Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerLow, modifier = modifier.fillMaxWidth().testTag("pool_${p.name}")) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(p.name, p.colorIndex, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            p.resetCycle == null -> "Prepaid balance"
                            row.daysToReset != null -> "Refills ${daysPhrase(row.daysToReset, LocalDate.ofEpochDay(p.nextResetEpochDay!!))} · ${p.resetCycle.label.lowercase()}"
                            else -> p.resetCycle.label
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (row.low) Pill("Low", cs.errorContainer, cs.onErrorContainer)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedUnits(p.remaining, p.unit, MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Text(
                    "of ${Money.formatPool(p.total, p.unit)}" + if (Money.isCurrency(p.unit)) "" else " ${p.unit}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                Spacer(Modifier.weight(1f))
                Text("${(row.fraction * 100).roundToInt()}%", style = MaterialTheme.typography.titleSmall.merge(Tabular), color = cs.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = if (row.low) cs.error else accent(p.colorIndex),
                trackColor = cs.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )
            if (row.perDay != null) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (row.runsOutSoon) Icons.Rounded.WarningAmber else Icons.Rounded.TrendingDown,
                        contentDescription = null,
                        tint = if (row.runsOutSoon) cs.error else cs.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    val lasts = row.lastsDays?.let { if (it < 1) "less than a day" else "~${it.roundToInt()} days" } ?: "—"
                    Text(
                        "Using ≈ ${Money.formatPool(row.perDay, p.unit)}/day · lasts $lasts" +
                            if (row.runsOutSoon && row.daysToReset != null) ", before it refills" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (row.runsOutSoon) cs.error else cs.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onUpdate, modifier = Modifier.testTag("update_${p.name}")) { Text("Update balance") }
                TextButton(onClick = onEdit) { Text("Edit") }
            }
        }
    }
}

@Composable
private fun UpdateBalanceDialog(pool: CreditPool, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf(Money.formatUnits(pool.remaining).replace(",", "")) }
    val value = Money.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${pool.name}") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Remaining " + if (Money.isCurrency(pool.unit)) "(${pool.unit})" else pool.unit) },
                    supportingText = { Text("Was ${Money.formatPool(pool.remaining, pool.unit)} of ${Money.formatPool(pool.total, pool.unit)}") },
                    isError = value == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("remaining_field"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { text = Money.formatUnits(pool.total).replace(",", "") }, label = { Text("Full") })
                    AssistChip(onClick = { text = "0" }, label = { Text("Empty") })
                }
            }
        },
        confirmButton = { TextButton(onClick = { value?.let(onSave) }, enabled = value != null) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Add or edit a credit pool. [existing] null means a new one. */
@Composable
fun PoolEditorSheet(
    existing: CreditPool?,
    newId: () -> Long,
    onDismiss: () -> Unit,
    onSave: (CreditPool) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val today = LocalDate.now()
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var unit by rememberSaveable { mutableStateOf(existing?.unit ?: "credits") }
    var totalText by rememberSaveable { mutableStateOf(existing?.total?.let { Money.formatUnits(it).replace(",", "") } ?: "") }
    var remainingText by rememberSaveable { mutableStateOf(existing?.remaining?.let { Money.formatUnits(it).replace(",", "") } ?: "") }
    var reset by rememberSaveable { mutableStateOf(existing?.resetCycle) }
    var resetDay by rememberSaveable { mutableLongStateOf(existing?.nextResetEpochDay ?: Cycle.MONTHLY.advance(today, 1).toEpochDay()) }
    var color by rememberSaveable { mutableIntStateOf(existing?.colorIndex ?: 0) }
    var low by rememberSaveable { mutableFloatStateOf((existing?.lowPercent ?: 20).toFloat()) }
    var pickDate by rememberSaveable { mutableStateOf(false) }

    val total = Money.parse(totalText)?.takeIf { it > 0 }
    val remaining = if (remainingText.isBlank()) total else Money.parse(remainingText)
    val valid = name.isNotBlank() && total != null && remaining != null

    fun save() {
        val t = total ?: return
        if (!valid) return
        onSave(
            CreditPool(
                id = existing?.id ?: newId(),
                name = name.trim(),
                unit = unit,
                total = t,
                remaining = (remaining ?: t).coerceAtMost(t * 10),
                resetCycle = reset,
                nextResetEpochDay = if (reset != null) resetDay else null,
                colorIndex = color,
                lowPercent = low.roundToInt(),
                history = existing?.history ?: emptyList(),
            ),
        )
    }

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Save sits in the header so it is reachable without scrolling.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (existing == null) "Add credits" else "Edit credits",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                Button(enabled = valid, onClick = ::save, modifier = Modifier.testTag("pool_save")) { Text("Save") }
            }
            if (existing == null) {
                Text("Quick pick", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PoolPresets.forEach { pr ->
                        FilterChip(
                            selected = name == pr.name,
                            onClick = {
                                name = pr.name; unit = pr.unit; color = pr.colorIndex; reset = pr.reset
                                totalText = Money.formatUnits(pr.total).replace(",", ""); remainingText = ""
                            },
                            label = { Text(pr.name) },
                        )
                    }
                }
            }
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("pool_name"))
            Text("Unit", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitSuggestions.forEach { u -> FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(if (u == "USD") "US dollars" else u) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    totalText, { totalText = it }, label = { Text("Total") }, singleLine = true,
                    isError = totalText.isNotBlank() && total == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("pool_total"),
                )
                OutlinedTextField(
                    remainingText, { remainingText = it }, label = { Text("Remaining") }, singleLine = true,
                    placeholder = { Text("= total") },
                    isError = remainingText.isNotBlank() && Money.parse(remainingText) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("pool_remaining"),
                )
            }
            Text("Refills", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val resetOptions = listOf<Cycle?>(null, Cycle.WEEKLY, Cycle.MONTHLY, Cycle.YEARLY)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                resetOptions.forEachIndexed { i, c ->
                    SegmentedButton(
                        selected = reset == c,
                        onClick = { reset = c },
                        shape = SegmentedButtonDefaults.itemShape(i, resetOptions.size),
                        label = { Text(c?.label ?: "Never", maxLines = 1) },
                    )
                }
            }
            if (reset != null) {
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Next refill: " + LocalDate.ofEpochDay(resetDay).format(longDate))
                }
            }
            Text("Warn me below ${low.roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(value = low, onValueChange = { low = it }, valueRange = 5f..50f, steps = 8)
            Text("Colour", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ColorPicker(color) { color = it }
            if (existing != null) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = { onDelete(existing.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete ${existing.name}", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (pickDate) {
        val dp = rememberDatePickerState(initialSelectedDateMillis = resetDay * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = { dp.selectedDateMillis?.let { resetDay = it / 86_400_000L }; pickDate = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(dp) }
    }
}
