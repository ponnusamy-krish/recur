@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.recur.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.recur.data.Category
import com.example.recur.data.Money
import com.example.recur.domain.SubRow
import com.example.recur.domain.UiState

enum class SortBy(val label: String) { NEXT("Next renewal"), PRICE("Monthly cost"), NAME("Name") }

@Composable
fun SubscriptionsTab(
    state: UiState,
    contentPadding: PaddingValues,
    onOpenSub: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onAddSub: () -> Unit,
) {
    if (!state.loaded) return
    if (state.rows.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.Autorenew,
            title = "No subscriptions yet",
            text = "Tap Add to pick Claude, ChatGPT or any other plan. Prices are filled in for you.",
            primary = "Add a subscription" to onAddSub,
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    var sort by rememberSaveable { mutableStateOf(SortBy.NEXT) }
    val categories = remember(state.rows) { state.rows.map { it.sub.category }.distinct().sortedBy { it.ordinal } }
    val (active, ended) = remember(state.rows, filter, sort) {
        val list = state.rows.filter { filter == null || it.sub.category == filter }
        val sorted = when (sort) {
            SortBy.NEXT -> list.sortedWith(compareBy(nullsLast()) { it.next })
            SortBy.PRICE -> list.sortedByDescending { it.monthlyMain }
            SortBy.NAME -> list.sortedBy { it.sub.name.lowercase() }
        }
        sorted.partition { it.active }
    }
    val currency = state.data.settings.mainCurrency
    val monthly = remember(active) { active.sumOf { it.monthlyMain } }

    LazyColumn(
        contentPadding = contentPadding.plus(PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().testTag("sub_list"),
    ) {
        item("summary", contentType = "summary") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("${active.size} active", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${Money.format(monthly, currency)} a month" + if (filter != null) " in ${filter!!.label}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SortMenu(sort) { sort = it }
            }
        }
        if (categories.size > 1) {
            item("filters", contentType = "filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") }) }
                    items(categories, key = { it.name }) { c ->
                        FilterChip(selected = filter == c, onClick = { filter = if (filter == c) null else c }, label = { Text(c.label) })
                    }
                }
            }
        }
        items(active, key = { it.sub.id }, contentType = { "sub" }) { row ->
            SwipeToDelete(onDelete = { onDelete(row.sub.id) }, modifier = Modifier.animateItem()) {
                SubCard(row, onClick = { onOpenSub(row.sub.id) })
            }
        }
        if (ended.isNotEmpty()) {
            item("ended-title", contentType = "title") { SectionTitle("Cancelled", "No longer charging") }
            items(ended, key = { it.sub.id }, contentType = { "sub" }) { row ->
                SwipeToDelete(onDelete = { onDelete(row.sub.id) }, modifier = Modifier.animateItem()) {
                    SubCard(row, onClick = { onOpenSub(row.sub.id) })
                }
            }
        }
    }
}

@Composable
private fun SortMenu(sort: SortBy, onSort: (SortBy) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort: ${sort.label}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortBy.entries.forEach { s ->
                DropdownMenuItem(
                    text = { Text(s.label, fontWeight = if (s == sort) FontWeight.Bold else null) },
                    onClick = { onSort(s); open = false },
                )
            }
        }
    }
}

@Composable
private fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        modifier = modifier,
        backgroundContent = {
            val color by animateColorAsState(
                if (state.targetValue == SwipeToDismissBoxValue.EndToStart) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.errorContainer,
                label = "swipe",
            )
            Box(
                Modifier.fillMaxSize().background(color, RoundedCornerShape(20.dp)).padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onError)
            }
        },
        content = { content() },
    )
}

@Composable
fun SubCard(row: SubRow, onClick: () -> Unit) {
    val s = row.sub
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().sharedContainer("sub-${s.id}", shape).testTag("sub_${s.name}"),
    ) {
        Row(
            Modifier.padding(16.dp).alpha(if (row.active) 1f else 0.6f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(s.name, s.colorIndex, Modifier.sharedItem("avatar-${s.id}"))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${s.cycle.label} · ${s.category.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (row.inTrial) {
                    Spacer(Modifier.height(6.dp))
                    Pill("Free trial", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Money.format(s.price, s.currency),
                    style = MaterialTheme.typography.titleMedium.merge(Tabular),
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                when {
                    !row.active -> Pill("Cancelled", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                    row.next != null && row.daysUntil != null -> DaysPill(row.daysUntil, row.next)
                    else -> Pill("—", Color.Transparent, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
