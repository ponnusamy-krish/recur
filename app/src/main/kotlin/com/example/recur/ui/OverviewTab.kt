package com.example.recur.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.recur.data.Money
import com.example.recur.domain.Overview
import com.example.recur.domain.PoolRow
import com.example.recur.domain.UiState
import com.example.recur.domain.UpcomingCharge
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OverviewTab(
    state: UiState,
    contentPadding: PaddingValues,
    onOpenSub: (Long) -> Unit,
    onAddSub: () -> Unit,
    onLoadSample: () -> Unit,
    onOpenCredits: () -> Unit,
) {
    if (!state.loaded) return
    if (state.data.subscriptions.isEmpty() && state.data.pools.isEmpty()) {
        EmptyState(
            icon = Icons.Outlined.Autorenew,
            title = "Every subscription, one place",
            text = "Add Claude, ChatGPT, Netflix and the rest to see what you really spend each month, and get a heads-up before anything renews.",
            primary = "Add a subscription" to onAddSub,
            secondary = "Explore with sample data" to onLoadSample,
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    val o = state.overview
    val watch = remember(state.pools) { state.pools.filter { it.low || it.runsOutSoon } }
    LazyColumn(
        contentPadding = contentPadding.plus(PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("overview_list"),
    ) {
        item("hero", contentType = "hero") { HeroCard(o) }
        if (o.slices.isNotEmpty()) item("split", contentType = "card") { SplitCard(o) }
        item("months", contentType = "card") { MonthsCard(o) }
        if (o.upcoming.isNotEmpty()) {
            item("upcoming-title", contentType = "title") { SectionTitle("Coming up", "Next 30 days") }
            items(o.upcoming, key = { "up-${it.subId}" }, contentType = { "upcoming" }) { u ->
                UpcomingRow(u, o.currency, onClick = { onOpenSub(u.subId) }, modifier = Modifier.animateItem())
            }
        }
        if (watch.isNotEmpty()) {
            item("watch-title", contentType = "title") {
                SectionTitle("Credits to watch", "Low or running out soon", action = "See all" to onOpenCredits)
            }
            items(watch, key = { "watch-${it.pool.id}" }, contentType = { "pool" }) { p ->
                PoolMiniRow(p, onClick = onOpenCredits, modifier = Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun HeroCard(o: Overview) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(cs.primaryContainer, cs.tertiaryContainer)))
            .padding(24.dp),
    ) {
        Column {
            Text("You pay each month", style = MaterialTheme.typography.labelLarge, color = cs.onPrimaryContainer.copy(alpha = 0.8f))
            AnimatedMoney(
                o.monthly, o.currency,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = cs.onPrimaryContainer,
                modifier = Modifier.testTag("monthly_total"),
            )
            Text(
                "≈ ${Money.formatShort(o.yearly, o.currency)} a year · ${o.activeCount} active",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onPrimaryContainer.copy(alpha = 0.85f),
            )
            if (o.aiMonthly > 0 && o.monthly > 0) {
                Spacer(Modifier.height(12.dp))
                val pct = (o.aiMonthly / o.monthly * 100).roundToInt()
                Pill(
                    "AI tools ${Money.format(o.aiMonthly, o.currency)}/mo · $pct%",
                    bg = cs.surface.copy(alpha = 0.6f), fg = cs.onSurface,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroStat("Paid this month", o.spentThisMonth, o.currency, Modifier.weight(1f))
                HeroStat("Paid this year", o.spentThisYear, o.currency, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: Double, currency: String, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), modifier = modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedMoney(value, currency, MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SplitCard(o: Overview) {
    val slices = remember(o.slices) { o.slices.map { it.category.color to it.monthly.toFloat() } }
    val description = remember(o.slices) {
        "Monthly spend by category: " + o.slices.joinToString { "${it.category.label} ${Money.format(it.monthly, o.currency)}" }
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp)) {
            Text("Where it goes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                DonutChart(slices, Modifier.size(128.dp), description = description) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Money.formatShort(o.monthly, o.currency), style = MaterialTheme.typography.titleMedium.merge(Tabular), fontWeight = FontWeight.Bold)
                        Text("per month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    o.slices.forEach { s ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).background(s.category.color, CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(s.category.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${(s.monthly / o.monthly * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge.merge(Tabular),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthsCard(o: Overview) {
    val locale = Locale.getDefault()
    val values = remember(o.months) { o.months.map { it.amount.toFloat() } }
    val pending = remember(o.months) { o.months.map { it.scheduled.toFloat() } }
    val current = o.months.lastOrNull()
    val labels = remember(o.months) { o.months.map { it.month.month.getDisplayName(TextStyle.SHORT, locale) } }
    val description = remember(o.months) {
        "Paid per month: " + o.months.joinToString { "${it.month.month.getDisplayName(TextStyle.FULL, locale)} ${Money.format(it.amount, o.currency)}" }
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Last 6 months", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${Money.format(o.spentAllTime, o.currency)} paid since you started",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (current != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            Money.formatShort(current.amount + current.scheduled, o.currency),
                            style = MaterialTheme.typography.titleMedium.merge(Tabular),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (current.scheduled > 0) "${Money.formatShort(current.scheduled, o.currency)} still to come" else "this month",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            BarChart(values, labels, MaterialTheme.colorScheme.primary, description, pending = pending)
        }
    }
}

@Composable
private fun UpcomingRow(u: UpcomingCharge, currency: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().sharedContainer("up-sub-${u.subId}", shape),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(u.name, u.colorIndex, Modifier.sharedItem("up-avatar-${u.subId}"), size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(u.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    u.date.format(mediumDate) + if (u.trialEnds) " · trial ends" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.format(u.amountMain, currency), style = MaterialTheme.typography.titleSmall.merge(Tabular), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                DaysPill(u.days, u.date)
            }
        }
    }
}

@Composable
private fun PoolMiniRow(row: PoolRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = row.pool
    val progress by animateFloatAsState(row.fraction, label = "pool")
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name, p.colorIndex, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = if (row.low) MaterialTheme.colorScheme.error else accent(p.colorIndex),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                Money.formatPool(p.remaining, p.unit) + if (Money.isCurrency(p.unit)) "" else " ${p.unit}",
                style = MaterialTheme.typography.titleSmall.merge(Tabular),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
