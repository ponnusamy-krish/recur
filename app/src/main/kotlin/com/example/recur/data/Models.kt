package com.example.recur.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class Cycle(val label: String, val noun: String, val perYear: Double) {
    WEEKLY("Weekly", "week", 52.0),
    MONTHLY("Monthly", "month", 12.0),
    QUARTERLY("Quarterly", "quarter", 4.0),
    YEARLY("Yearly", "year", 1.0),
}

@Serializable
enum class Category(val label: String) {
    AI("AI tools"),
    ENTERTAINMENT("Entertainment"),
    PRODUCTIVITY("Productivity"),
    CLOUD("Cloud & dev"),
    OTHER("Other"),
}

/** Dates are stored as epoch days so the JSON stays simple and time-zone free. */
@Immutable
@Serializable
data class Subscription(
    val id: Long,
    val name: String,
    val price: Double,
    val currency: String = "USD",
    val cycle: Cycle = Cycle.MONTHLY,
    val category: Category = Category.AI,
    val startEpochDay: Long,
    /** First paid day when the plan starts with a free trial. */
    val trialEndEpochDay: Long? = null,
    /** No charges on or after this day. */
    val cancelledEpochDay: Long? = null,
    val colorIndex: Int = 0,
    /** 0 = no reminder. */
    val remindDaysBefore: Int = 3,
    val notes: String = "",
)

@Immutable
@Serializable
data class CreditPoint(val atMillis: Long, val remaining: Double)

/** A balance or usage allowance on some platform: API credit, monthly requests, fast hours... */
@Immutable
@Serializable
data class CreditPool(
    val id: Long,
    val name: String,
    /** "credits", "requests", ... or a currency code such as "USD" for money balances. */
    val unit: String = "credits",
    val total: Double,
    val remaining: Double,
    /** null = never resets (prepaid balance). */
    val resetCycle: Cycle? = null,
    val nextResetEpochDay: Long? = null,
    val colorIndex: Int = 0,
    val lowPercent: Int = 20,
    val history: List<CreditPoint> = emptyList(),
)

@Immutable
@Serializable
data class Settings(
    val mainCurrency: String = "USD",
    /** Value of one unit of each currency in US dollars. Editable, because rates move. */
    val usdPer: Map<String, Double> = Money.DefaultUsdPer,
    val remindersEnabled: Boolean = true,
)

@Immutable
@Serializable
data class AppData(
    val subscriptions: List<Subscription> = emptyList(),
    val pools: List<CreditPool> = emptyList(),
    val settings: Settings = Settings(),
)
