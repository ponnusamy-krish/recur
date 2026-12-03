package com.example.recur.domain

import com.example.recur.data.AppData
import com.example.recur.data.Money
import java.time.LocalDate

data class Reminder(val key: String, val title: String, val text: String)

fun dayWord(days: Long): String = when (days) {
    0L -> "today"
    1L -> "tomorrow"
    else -> "in $days days"
}

/**
 * Everything worth a notification today. Keys are unique per event (plan + date), so the caller can
 * skip ones it already showed even if it runs several times a day.
 */
fun dueReminders(data: AppData, today: LocalDate): List<Reminder> {
    val out = mutableListOf<Reminder>()
    for (s in data.subscriptions) {
        if (!s.isActiveOn(today)) continue
        val trialEnd = s.trialEnd
        if (trialEnd != null && today <= trialEnd) {
            val days = daysBetween(today, trialEnd)
            if (days <= maxOf(s.remindDaysBefore, 1)) {
                out += Reminder(
                    key = "trial:${s.id}:$trialEnd",
                    title = "${s.name} trial ends ${dayWord(days)}",
                    text = "You'll be charged ${Money.format(s.price, s.currency)} unless you cancel.",
                )
            }
            continue
        }
        if (s.remindDaysBefore <= 0) continue
        val next = s.nextCharge(today) ?: continue
        val days = daysBetween(today, next)
        val first = next == s.anchor
        // A plan that starts today was just paid for: nothing to warn about.
        if (first && days == 0L) continue
        if (days <= s.remindDaysBefore) {
            out += Reminder(
                key = "renew:${s.id}:$next",
                title = if (first) "${s.name}: first payment ${dayWord(days)}" else "${s.name} renews ${dayWord(days)}",
                text = "${Money.format(s.price, s.currency)} · ${s.cycle.label.lowercase()}",
            )
        }
    }
    for (p in data.pools) {
        if (!p.isLow) continue
        out += Reminder(
            key = "low:${p.id}:${p.nextResetEpochDay}",
            title = "${p.name} is running low",
            text = "${Money.formatPool(p.remaining, p.unit)} of ${Money.formatPool(p.total, p.unit)}" +
                (if (Money.isCurrency(p.unit)) "" else " ${p.unit}") + " left",
        )
    }
    return out
}
