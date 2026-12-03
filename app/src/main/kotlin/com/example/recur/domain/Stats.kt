package com.example.recur.domain

import androidx.compose.runtime.Immutable
import com.example.recur.data.AppData
import com.example.recur.data.Category
import com.example.recur.data.CreditPool
import com.example.recur.data.Money
import com.example.recur.data.Subscription
import java.time.LocalDate
import java.time.YearMonth

@Immutable data class CategorySlice(val category: Category, val monthly: Double)
/** [amount] already charged; [scheduled] still to come this month (only for the current month). */
@Immutable data class MonthBar(val month: YearMonth, val amount: Double, val scheduled: Double = 0.0)

@Immutable
data class UpcomingCharge(
    val subId: Long,
    val name: String,
    val colorIndex: Int,
    val date: LocalDate,
    val days: Long,
    val amountMain: Double,
    val trialEnds: Boolean,
)

@Immutable
data class Overview(
    val currency: String = "USD",
    val monthly: Double = 0.0,
    val yearly: Double = 0.0,
    val aiMonthly: Double = 0.0,
    val spentThisMonth: Double = 0.0,
    val spentThisYear: Double = 0.0,
    val spentAllTime: Double = 0.0,
    val activeCount: Int = 0,
    val slices: List<CategorySlice> = emptyList(),
    val months: List<MonthBar> = emptyList(),
    val upcoming: List<UpcomingCharge> = emptyList(),
)

@Immutable
data class SubRow(
    val sub: Subscription,
    val next: LocalDate?,
    val daysUntil: Long?,
    val monthlyMain: Double,
    val inTrial: Boolean,
    val active: Boolean,
)

@Immutable
data class PoolRow(
    val pool: CreditPool,
    val fraction: Float,
    val low: Boolean,
    val daysToReset: Long?,
    val perDay: Double?,
    val lastsDays: Double?,
    /** Will run dry before the next refill (or within two weeks for prepaid balances). */
    val runsOutSoon: Boolean,
)

@Immutable
data class UiState(
    val loaded: Boolean = false,
    val data: AppData = AppData(),
    val today: LocalDate = LocalDate.now(),
    val rows: List<SubRow> = emptyList(),
    val pools: List<PoolRow> = emptyList(),
    val overview: Overview = Overview(),
)

fun buildUiState(data: AppData, loaded: Boolean, today: LocalDate, nowMillis: Long): UiState {
    val s = data.settings
    fun main(sub: Subscription, amount: Double) = Money.convert(amount, sub.currency, s.mainCurrency, s.usdPer)

    val rows = data.subscriptions.map { sub ->
        val next = sub.nextCharge(today)
        SubRow(
            sub = sub,
            next = next,
            daysUntil = next?.let { daysBetween(today, it) },
            monthlyMain = main(sub, sub.monthlyEquivalent),
            inTrial = sub.inTrialOn(today),
            active = sub.isActiveOn(today),
        )
    }
    val pools = data.pools.map { p ->
        val perDay = p.dailyBurn(nowMillis)
        val lasts = perDay?.let { p.remaining / it }
        val toReset = p.daysToReset(today)
        PoolRow(
            pool = p,
            fraction = p.fraction,
            low = p.isLow,
            daysToReset = toReset,
            perDay = perDay,
            lastsDays = lasts,
            runsOutSoon = lasts != null && (if (toReset != null) lasts < toReset else lasts < 14),
        )
    }
    return UiState(loaded, data, today, rows, pools, computeOverview(data, today))
}

fun computeOverview(data: AppData, today: LocalDate, monthsBack: Int = 6): Overview {
    val s = data.settings
    fun main(sub: Subscription, amount: Double) = Money.convert(amount, sub.currency, s.mainCurrency, s.usdPer)
    fun spent(from: LocalDate, to: LocalDate) =
        data.subscriptions.sumOf { sub -> sub.chargesBetween(from, to).size * main(sub, sub.price) }

    val active = data.subscriptions.filter { it.isActiveOn(today) }
    val monthly = active.sumOf { main(it, it.monthlyEquivalent) }
    val slices = active.groupBy { it.category }
        .map { (cat, subs) -> CategorySlice(cat, subs.sumOf { main(it, it.monthlyEquivalent) }) }
        .filter { it.monthly > 0 }
        .sortedByDescending { it.monthly }

    val thisMonth = YearMonth.from(today)
    val months = (monthsBack - 1 downTo 0).map { back ->
        val ym = thisMonth.minusMonths(back.toLong())
        val end = if (back == 0) today else ym.atEndOfMonth()
        val later = if (back == 0 && today < ym.atEndOfMonth()) spent(today.plusDays(1), ym.atEndOfMonth()) else 0.0
        MonthBar(ym, spent(ym.atDay(1), end), later)
    }
    val earliest = data.subscriptions.minOfOrNull { it.startEpochDay }?.let(LocalDate::ofEpochDay) ?: today

    val horizon = today.plusDays(30)
    val upcoming = active.mapNotNull { sub ->
        val next = sub.nextCharge(today) ?: return@mapNotNull null
        if (next > horizon) return@mapNotNull null
        UpcomingCharge(sub.id, sub.name, sub.colorIndex, next, daysBetween(today, next), main(sub, sub.price), next == sub.trialEnd)
    }.sortedWith(compareBy({ it.date }, { it.name }))

    return Overview(
        currency = s.mainCurrency,
        monthly = monthly,
        yearly = monthly * 12,
        aiMonthly = slices.firstOrNull { it.category == Category.AI }?.monthly ?: 0.0,
        spentThisMonth = months.last().amount,
        spentThisYear = spent(LocalDate.of(today.year, 1, 1), today),
        spentAllTime = spent(earliest, today),
        activeCount = active.size,
        slices = slices,
        months = months,
        upcoming = upcoming,
    )
}
