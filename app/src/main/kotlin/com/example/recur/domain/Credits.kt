package com.example.recur.domain

import com.example.recur.data.CreditPoint
import com.example.recur.data.CreditPool
import java.time.LocalDate

const val DAY_MS = 86_400_000L
private const val MAX_HISTORY = 120

val CreditPool.fraction: Float
    get() = if (total <= 0.0) 0f else (remaining / total).toFloat().coerceIn(0f, 1f)

val CreditPool.isLow: Boolean get() = total > 0 && fraction * 100f <= lowPercent

fun CreditPool.withRemaining(value: Double, nowMillis: Long): CreditPool =
    copy(
        remaining = value.coerceAtLeast(0.0),
        history = (history + CreditPoint(nowMillis, value.coerceAtLeast(0.0))).takeLast(MAX_HISTORY),
    )

/** Refills the pool when its reset day has passed and moves the reset date forward. */
fun CreditPool.rollover(today: LocalDate, nowMillis: Long): CreditPool {
    val cycle = resetCycle ?: return this
    var next = LocalDate.ofEpochDay(nextResetEpochDay ?: return this)
    if (today < next) return this
    while (next <= today) next = cycle.advance(next, 1)
    return withRemaining(total, nowMillis).copy(nextResetEpochDay = next.toEpochDay())
}

/**
 * Average amount used per day over the last [windowDays], counting only drops in balance,
 * so top-ups and resets don't hide real usage. Null when there is not enough history.
 */
fun CreditPool.dailyBurn(nowMillis: Long, windowDays: Int = 14): Double? {
    val since = nowMillis - windowDays * DAY_MS
    val points = history.filter { it.atMillis >= since }.sortedBy { it.atMillis }
    if (points.size < 2) return null
    var used = 0.0
    for (i in 1 until points.size) {
        val drop = points[i - 1].remaining - points[i].remaining
        if (drop > 0) used += drop
    }
    if (used <= 0.0) return null
    val spanDays = ((nowMillis - points.first().atMillis).toDouble() / DAY_MS).coerceAtLeast(1.0)
    return used / spanDays
}

fun CreditPool.daysToReset(today: LocalDate): Long? =
    if (resetCycle == null) null else nextResetEpochDay?.let { daysBetween(today, LocalDate.ofEpochDay(it)) }
