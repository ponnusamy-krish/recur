@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.recur.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.recur.data.Category
import com.example.recur.data.Cycle
import com.example.recur.data.Money
import com.example.recur.data.SubPresets
import com.example.recur.data.Subscription
import java.time.LocalDate

private val ReminderChoices = listOf(0, 1, 3, 7)

/** Add ([existing] null) or edit a subscription. */
@Composable
fun SubscriptionEditorScreen(
    existing: Subscription?,
    defaultCurrency: String,
    newId: () -> Long,
    onSave: (Subscription) -> Unit,
    onClose: () -> Unit,
) {
    val today = LocalDate.now()
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var priceText by rememberSaveable { mutableStateOf(existing?.price?.let { trimPrice(it) } ?: "") }
    var currency by rememberSaveable { mutableStateOf(existing?.currency ?: defaultCurrency) }
    var cycle by rememberSaveable { mutableStateOf(existing?.cycle ?: Cycle.MONTHLY) }
    var category by rememberSaveable { mutableStateOf(existing?.category ?: Category.AI) }
    var startDay by rememberSaveable { mutableLongStateOf(existing?.startEpochDay ?: today.toEpochDay()) }
    var trialOn by rememberSaveable { mutableStateOf(existing?.trialEndEpochDay != null) }
    var trialDay by rememberSaveable { mutableLongStateOf(existing?.trialEndEpochDay ?: today.plusDays(7).toEpochDay()) }
    var remind by rememberSaveable { mutableIntStateOf(existing?.remindDaysBefore ?: 3) }
    var color by rememberSaveable { mutableIntStateOf(existing?.colorIndex ?: 0) }
    var colorTouched by rememberSaveable { mutableStateOf(existing != null) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes ?: "") }
    var datePicker by rememberSaveable { mutableStateOf<String?>(null) } // "start" | "trial"

    val price = Money.parse(priceText)?.takeIf { it > 0 }
    val valid = name.isNotBlank() && price != null && (!trialOn || trialDay >= startDay)

    val ctx = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun save() {
        if (!valid) return
        if ((remind > 0 || trialOn) && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        onSave(
            Subscription(
                id = existing?.id ?: newId(),
                name = name.trim(),
                price = price!!,
                currency = currency,
                cycle = cycle,
                category = category,
                startEpochDay = startDay,
                trialEndEpochDay = if (trialOn) trialDay else null,
                cancelledEpochDay = existing?.cancelledEpochDay,
                colorIndex = color,
                remindDaysBefore = remind,
                notes = notes.trim(),
            ),
        )
    }

    val shape = RoundedCornerShape(16.dp)
    Scaffold(
        modifier = if (existing == null) Modifier.sharedContainer("fab-add", shape) else Modifier,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "New subscription" else "Edit subscription") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close") } },
                actions = {
                    TextButton(onClick = ::save, enabled = valid, modifier = Modifier.testTag("save")) { Text("Save") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (existing == null) {
                Text("Popular", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubPresets.forEach { p ->
                        FilterChip(
                            selected = name == p.name,
                            onClick = {
                                name = p.name; priceText = trimPrice(p.price); currency = "USD"
                                cycle = p.cycle; category = p.category; color = p.colorIndex; colorTouched = true
                            },
                            label = { Text(p.name) },
                            leadingIcon = { Avatar(p.name, p.colorIndex, size = 20.dp) },
                            modifier = Modifier.testTag("preset_${p.name}"),
                        )
                    }
                }
                Text(
                    "Preset prices are typical US list prices. Change them to match your bill.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(name.ifBlank { "?" }, color, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (!colorTouched) color = (it.trim().lowercase().hashCode() and 0x7fffffff) % Accents.size
                    },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.weight(1f).testTag("name"),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Price") },
                    singleLine = true,
                    isError = priceText.isNotBlank() && price == null,
                    supportingText = if (priceText.isNotBlank() && price == null) ({ Text("Enter an amount like 20 or 9.99") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("price"),
                )
                CurrencyPicker(currency, { currency = it }, Modifier.width(132.dp))
            }

            Label("Billed")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Cycle.entries.forEachIndexed { i, c ->
                    SegmentedButton(
                        selected = cycle == c,
                        onClick = { cycle = c },
                        shape = SegmentedButtonDefaults.itemShape(i, Cycle.entries.size),
                        label = { Text(c.label, maxLines = 1) },
                    )
                }
            }
            if (price != null && cycle != Cycle.MONTHLY) {
                Text(
                    "≈ ${Money.format(price * cycle.perYear / 12, currency)} a month",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Label("Category")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                }
            }

            DateRow("Started", LocalDate.ofEpochDay(startDay)) { datePicker = "start" }

            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    ListItem(
                        headlineContent = { Text("Free trial") },
                        supportingContent = { Text("First charge when the trial ends") },
                        trailingContent = { Switch(checked = trialOn, onCheckedChange = { trialOn = it }, modifier = Modifier.testTag("trial_switch")) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    )
                    AnimatedVisibility(trialOn) {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                            DateRow("Trial ends", LocalDate.ofEpochDay(trialDay)) { datePicker = "trial" }
                            if (trialDay < startDay) {
                                Text("Trial can't end before the start date", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            Label("Remind me before it renews")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ReminderChoices.forEachIndexed { i, d ->
                    SegmentedButton(
                        selected = remind == d,
                        onClick = { remind = d },
                        shape = SegmentedButtonDefaults.itemShape(i, ReminderChoices.size),
                        label = { Text(if (d == 0) "Off" else "${d}d", maxLines = 1) },
                    )
                }
            }

            Label("Colour")
            ColorPicker(color) { color = it; colorTouched = true }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = ::save, enabled = valid, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(if (existing == null) "Add subscription" else "Save changes")
            }
        }
    }

    datePicker?.let { which ->
        val initial = if (which == "start") startDay else trialDay
        val dp = rememberDatePickerState(initialSelectedDateMillis = initial * 86_400_000L)
        DatePickerDialog(
            onDismissRequest = { datePicker = null },
            confirmButton = {
                TextButton(onClick = {
                    dp.selectedDateMillis?.let { ms ->
                        val day = ms / 86_400_000L
                        if (which == "start") startDay = day else trialDay = day
                    }
                    datePicker = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { datePicker = null }) { Text("Cancel") } },
        ) { DatePicker(dp) }
    }
}

private fun trimPrice(p: Double): String = if (p % 1.0 == 0.0) p.toLong().toString() else "%.2f".format(java.util.Locale.US, p)

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DateRow(label: String, date: LocalDate, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(label, modifier = Modifier.weight(1f))
            Text(date.format(longDate), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun CurrencyPicker(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, label: String = "Currency") {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable).testTag("currency_$label"),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Money.Currencies.forEach { c ->
                DropdownMenuItem(text = { Text(c) }, onClick = { onChange(c); open = false })
            }
        }
    }
}

@Composable
fun ColorPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Accents.indices.forEach { i ->
            val isSel = i == selected
            Box(
                Modifier
                    .size(40.dp)
                    .border(if (isSel) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    .padding(if (isSel) 5.dp else 0.dp)
                    .background(accent(i), CircleShape)
                    .semantics { contentDescription = "Colour ${i + 1}"; this.selected = isSel }
                    .clickable(role = Role.RadioButton) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSel) Icon(Icons.Rounded.Check, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}
