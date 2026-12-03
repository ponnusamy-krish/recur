@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.recur.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.recur.data.Money
import com.example.recur.data.Settings

@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onChange: ((Settings) -> Settings) -> Unit,
    onLoadSample: () -> Unit,
    onClearAll: () -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val main = settings.mainCurrency
    val others = remember(main) { Money.Currencies.filter { it != main } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = padding.plus(PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("currency") {
                SectionTitle("Currency", "Totals and charts use this currency")
                CurrencyPicker(main, { c -> onChange { it.copy(mainCurrency = c) } }, Modifier.fillMaxWidth(), label = "Show totals in")
            }
            item("reminders") {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    ListItem(
                        headlineContent = { Text("Reminders") },
                        supportingContent = { Text("Renewals, trials ending and low credits") },
                        trailingContent = {
                            Switch(
                                checked = settings.remindersEnabled,
                                onCheckedChange = { on ->
                                    if (on && Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    onChange { it.copy(remindersEnabled = on) }
                                },
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    )
                }
            }
            item("rates-title") {
                SectionTitle("Exchange rates", "Approximate. Fix any rate to match what your bank charges.")
            }
            items(others, key = { it }) { code ->
                RateRow(code, main, settings) { value ->
                    // Store as "USD per unit" so changing the main currency keeps every rate meaningful.
                    val usdPerMain = settings.usdPer[main] ?: Money.DefaultUsdPer[main] ?: 1.0
                    onChange { s -> s.copy(usdPer = s.usdPer + (code to value * usdPerMain)) }
                }
            }
            item("data") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    SectionTitle("Data", "Everything stays on this phone")
                    OutlinedButton(onClick = { confirm = "sample" }, modifier = Modifier.fillMaxWidth()) { Text("Replace with sample data") }
                    OutlinedButton(onClick = { confirm = "clear" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete all subscriptions and credits", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    confirm?.let { what ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (what == "sample") "Load sample data?" else "Delete everything?") },
            text = { Text("This replaces all your subscriptions and credits and can't be undone. Settings are kept.") },
            confirmButton = {
                TextButton(onClick = { if (what == "sample") onLoadSample() else onClearAll(); confirm = null }) {
                    Text(if (what == "sample") "Load" else "Delete")
                }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RateRow(code: String, main: String, settings: Settings, onRate: (Double) -> Unit) {
    val current = Money.convert(1.0, code, main, settings.usdPer)
    var text by remember(code, main) { mutableStateOf(formatRate(current)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("1 $code =", modifier = Modifier.width(88.dp), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            value = text,
            onValueChange = { t ->
                text = t
                Money.parse(t)?.takeIf { it > 0 }?.let(onRate)
            },
            suffix = { Text(main) },
            singleLine = true,
            isError = Money.parse(text)?.takeIf { it > 0 } == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("rate_$code"),
        )
    }
}

private fun formatRate(v: Double): String = when {
    v >= 100 -> "%.2f".format(java.util.Locale.US, v)
    v >= 1 -> "%.4f".format(java.util.Locale.US, v).trimEnd('0').trimEnd('.')
    else -> "%.6f".format(java.util.Locale.US, v).trimEnd('0').trimEnd('.')
}
