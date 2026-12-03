package com.example.recur.domain

import com.example.recur.data.Cycle
import com.example.recur.data.Subscription
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The k-th cycle after [d]. Always computed from the anchor, so Jan 31 → Feb 28 → Mar 31 (no drift). */
fun Cycle.advance(d: LocalDate, k: Long): LocalDate = when (this) {
    Cycle.WEEKLY -> d.plusWeeks(k)
    Cycle.MONTHLY -> d.plusMonths(k)
    Cycle.QUARTERLY -> d.plusMonths(3 * k)
    Cycle.YEARLY -> d.plusYears(k)
}

private fun Cycle.wholeCyclesBetween(a: LocalDate, b: LocalDate): Long = when (this) {
    Cycle.WEEKLY -> ChronoUnit.WEEKS.between(a, b)
    Cycle.MONTHLY -> ChronoUnit.MONTHS.between(a, b)
    Cycle.QUARTERLY -> ChronoUnit.MONTHS.between(a, b) / 3
    Cycle.YEARLY -> ChronoUnit.YEARS.between(a, b)
}

val Subscription.startDate: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
val Subscription.trialEnd: LocalDate? get() = trialEndEpochDay?.let(LocalDate::ofEpochDay)
val Subscription.cancelledOn: LocalDate? get() = cancelledEpochDay?.let(LocalDate::ofEpochDay)

/** First paid day: the trial end if there is one, otherwise the start date. */
val Subscription.anchor: LocalDate get() = trialEnd ?: startDate

fun Subscription.isActiveOn(today: LocalDate): Boolean = cancelledOn.let { it == null || it > today }
fun Subscription.inTrialOn(today: LocalDate): Boolean = trialEnd.let { it != null && today < it }

val Subscription.monthlyEquivalent: Double get() = price * cycle.perYear / 12.0
val Subscription.yearlyEquivalent: Double get() = price * cycle.perYear

/** Every billing date in [from, to] (inclusive). */
fun Subscription.chargesBetween(from: LocalDate, to: LocalDate): List<LocalDate> {
    val start = anchor
    val last = cancelledOn?.let { minOf(to, it.minusDays(1)) } ?: to
    if (last < from || last < start) return emptyList()
    // Jump close to `from` instead of walking from the anchor (old weekly plans have hundreds of charges).
    var k = if (from > start) (cycle.wholeCyclesBetween(start, from) - 1).coerceAtLeast(0) else 0L
    val out = ArrayList<LocalDate>()
    while (true) {
        val d = cycle.advance(start, k)
        if (d > last) break
        if (d >= from) out += d
        k++
    }
    return out
}

/** The next billing date on or after [today], or null when the plan is cancelled. */
fun Subscription.nextCharge(today: LocalDate): LocalDate? {
    val windowEnd = cycle.advance(maxOf(today, anchor), 1)
    return chargesBetween(today, windowEnd).firstOrNull()
}

fun Subscription.totalPaidUntil(today: LocalDate): Double = chargesBetween(startDate, today).size * price

fun daysBetween(a: LocalDate, b: LocalDate): Long = ChronoUnit.DAYS.between(a, b)
