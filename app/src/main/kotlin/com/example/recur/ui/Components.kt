@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example.recur.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.recur.data.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// ---- Shared-element plumbing -------------------------------------------------------------

val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Container transform: the same [key] on two screens morphs one into the other during navigation. */
@Composable
fun Modifier.sharedContainer(key: Any, shape: Shape): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    return with(shared) {
        this@sharedContainer.sharedBounds(
            rememberSharedContentState(key),
            nav,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

@Composable
fun Modifier.sharedItem(key: Any): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    return with(shared) { this@sharedItem.sharedElement(rememberSharedContentState(key), nav) }
}

// ---- Small building blocks ---------------------------------------------------------------

@Composable
fun Avatar(name: String, colorIndex: Int, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier
            .size(size)
            .background(accent(colorIndex), CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            style = if (size >= 64.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
        )
    }
}

private val shortDate = DateTimeFormatter.ofPattern("MMM d")
val longDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
val mediumDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

/** "today", "tomorrow", "in 5 days" for use inside a sentence. */
fun daysPhrase(days: Long, date: LocalDate): String = when {
    days <= 0L -> "today"
    days == 1L -> "tomorrow"
    days < 60 -> "in $days days"
    else -> "on " + date.format(shortDate)
}

fun daysLabel(days: Long, date: LocalDate): String = when {
    days <= 0L -> "Today"
    days == 1L -> "Tomorrow"
    days < 60 -> "In $days days"
    else -> date.format(shortDate)
}

@Composable
fun DaysPill(days: Long, date: LocalDate, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when {
        days <= 1 -> cs.errorContainer to cs.onErrorContainer
        days <= 3 -> cs.tertiaryContainer to cs.onTertiaryContainer
        else -> cs.secondaryContainer to cs.onSecondaryContainer
    }
    Pill(daysLabel(days, date), bg, fg, modifier)
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        maxLines = 1,
        modifier = modifier
            .background(bg, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Counts up/down to [amount] whenever it changes. */
@Composable
fun AnimatedMoney(
    amount: Double,
    currency: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(amount) { anim.animateTo(amount.toFloat(), tween(800, easing = FastOutSlowInEasing)) }
    Text(
        Money.format(anim.value.toDouble(), currency),
        style = style.merge(Tabular),
        color = color,
        fontWeight = fontWeight,
        modifier = modifier,
        maxLines = 1,
    )
}

@Composable
fun AnimatedUnits(value: Double, unit: String, style: TextStyle, modifier: Modifier = Modifier, fontWeight: FontWeight? = null) {
    val anim = remember { Animatable(value.toFloat()) }
    LaunchedEffect(value) { anim.animateTo(value.toFloat(), tween(700, easing = FastOutSlowInEasing)) }
    Text(
        Money.formatPool(anim.value.toDouble(), unit),
        style = style.merge(Tabular),
        fontWeight = fontWeight,
        modifier = modifier,
        maxLines = 1,
    )
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null, action: Pair<String, () -> Unit>? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (action != null) TextButton(onClick = action.second) { Text(action.first) }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    primary: Pair<String, () -> Unit>,
    secondary: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 420.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(104.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = primary.second) { Text(primary.first) }
            if (secondary != null) TextButton(onClick = secondary.second) { Text(secondary.first) }
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, sub: String? = null) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge.merge(Tabular), fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PaddingValues.plus(extra: PaddingValues): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(dir) + extra.calculateStartPadding(dir),
        top = calculateTopPadding() + extra.calculateTopPadding(),
        end = calculateEndPadding(dir) + extra.calculateEndPadding(dir),
        bottom = calculateBottomPadding() + extra.calculateBottomPadding(),
    )
}
