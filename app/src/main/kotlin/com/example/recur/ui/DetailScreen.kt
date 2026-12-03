@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.recur.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.recur.data.Money
import com.example.recur.domain.SubRow
import com.example.recur.domain.chargesBetween
import com.example.recur.domain.startDate
import com.example.recur.domain.trialEnd
import com.example.recur.domain.yearlyEquivalent
import java.time.LocalDate

@Composable
fun SubscriptionDetailScreen(
    row: SubRow?,
    source: String,
    mainCurrency: String,
    today: LocalDate,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    // The plan can disappear (deleted) while this screen is still animating out.
    if (row == null) {
        Box(Modifier.fillMaxSize())
        return
    }
    val s = row.sub
    val shape = RoundedCornerShape(20.dp)
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val history = remember(s, today) { s.chargesBetween(s.startDate, today).asReversed() }
    val paid = history.size * s.price

    Scaffold(
        modifier = Modifier.sharedContainer("${source}sub-${s.id}", shape).nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More options") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (row.active) "Mark as cancelled" else "Resume subscription") },
                                onClick = { menu = false; onToggleCancel() },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = padding.plus(PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("head") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(s.name, s.colorIndex, Modifier.sharedItem("${source}avatar-${s.id}"), size = 80.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(s.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Text(
                        "${Money.format(s.price, s.currency)} / ${s.cycle.noun} · ${s.category.label}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    val cs = MaterialTheme.colorScheme
                    when {
                        !row.active -> Pill("Cancelled", cs.surfaceContainerHighest, cs.onSurfaceVariant)
                        row.inTrial -> Pill("Free trial until ${s.trialEnd!!.format(mediumDate)}", cs.tertiaryContainer, cs.onTertiaryContainer)
                        else -> Pill("Active", cs.primaryContainer, cs.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            item("stats") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                        StatTile(
                            "Next charge",
                            row.next?.let { daysLabel(row.daysUntil ?: 0, it) } ?: "None",
                            Modifier.weight(1f).fillMaxHeight(),
                            sub = row.next?.format(mediumDate) ?: "Not renewing",
                        )
                        StatTile("Per month", Money.format(row.monthlyMain, mainCurrency), Modifier.weight(1f).fillMaxHeight(), sub = "in $mainCurrency")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                        StatTile("Per year", Money.format(s.yearlyEquivalent, s.currency), Modifier.weight(1f).fillMaxHeight(), sub = "${Money.format(s.yearlyEquivalent / 52, s.currency)} a week")
                        StatTile("Paid so far", Money.format(paid, s.currency), Modifier.weight(1f).fillMaxHeight(), sub = "${history.size} payments")
                    }
                }
            }
            if (s.notes.isNotBlank()) {
                item("notes") {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Text(s.notes, Modifier.fillMaxWidth().padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item("history-title") {
                SectionTitle("Payment history", "Since ${s.startDate.format(longDate)}")
            }
            if (history.isEmpty()) {
                item("history-empty") {
                    Text("No payments yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                items(history.take(24), key = { it.toEpochDay() }) { d ->
                    Column {
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Text(d.format(longDate), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(Money.format(s.price, s.currency), style = MaterialTheme.typography.bodyMedium.merge(Tabular), fontWeight = FontWeight.Medium)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
                if (history.size > 24) {
                    item("history-more") {
                        Text(
                            "+ ${history.size - 24} earlier payments",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Outlined.Delete, null) },
            title = { Text("Delete ${s.name}?") },
            text = { Text("Its payment history goes too. You can undo right after. To keep the history, mark it as cancelled instead.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
        )
    }
}
