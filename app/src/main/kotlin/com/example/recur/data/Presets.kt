package com.example.recur.data

import com.example.recur.domain.DAY_MS
import java.time.LocalDate

/** Quick-fill choices. Prices are typical US list prices and only a starting point: users edit them. */
data class SubPreset(val name: String, val price: Double, val cycle: Cycle, val category: Category, val colorIndex: Int)

val SubPresets = listOf(
    SubPreset("Claude Pro", 20.0, Cycle.MONTHLY, Category.AI, 0),
    SubPreset("Claude Max", 100.0, Cycle.MONTHLY, Category.AI, 0),
    SubPreset("ChatGPT Plus", 20.0, Cycle.MONTHLY, Category.AI, 1),
    SubPreset("ChatGPT Pro", 200.0, Cycle.MONTHLY, Category.AI, 1),
    SubPreset("Google AI Pro", 19.99, Cycle.MONTHLY, Category.AI, 2),
    SubPreset("Perplexity Pro", 20.0, Cycle.MONTHLY, Category.AI, 7),
    SubPreset("Cursor Pro", 20.0, Cycle.MONTHLY, Category.AI, 9),
    SubPreset("GitHub Copilot", 10.0, Cycle.MONTHLY, Category.AI, 8),
    SubPreset("Midjourney", 10.0, Cycle.MONTHLY, Category.AI, 3),
    SubPreset("Netflix", 17.99, Cycle.MONTHLY, Category.ENTERTAINMENT, 4),
    SubPreset("Spotify", 11.99, Cycle.MONTHLY, Category.ENTERTAINMENT, 5),
    SubPreset("YouTube Premium", 13.99, Cycle.MONTHLY, Category.ENTERTAINMENT, 4),
    SubPreset("Google One", 9.99, Cycle.MONTHLY, Category.CLOUD, 2),
)

data class PoolPreset(val name: String, val unit: String, val total: Double, val reset: Cycle?, val colorIndex: Int)

val PoolPresets = listOf(
    PoolPreset("Anthropic API", "USD", 50.0, null, 0),
    PoolPreset("OpenAI API", "USD", 25.0, null, 1),
    PoolPreset("Cursor requests", "requests", 500.0, Cycle.MONTHLY, 9),
    PoolPreset("Midjourney fast hours", "hours", 15.0, Cycle.MONTHLY, 3),
    PoolPreset("ElevenLabs", "credits", 100_000.0, Cycle.MONTHLY, 6),
    PoolPreset("Higgsfield", "credits", 1_000.0, Cycle.MONTHLY, 8),
    PoolPreset("Runway", "credits", 625.0, Cycle.MONTHLY, 2),
)

val UnitSuggestions = listOf("credits", "USD", "requests", "messages", "hours", "tokens", "images")

/** Example data so people can explore the app before entering their own. */
fun sampleData(today: LocalDate, nowMillis: Long, settings: Settings): AppData {
    fun day(daysAgo: Long) = today.minusDays(daysAgo).toEpochDay()
    fun history(vararg pts: Pair<Int, Double>) = pts.map { (daysAgo, v) -> CreditPoint(nowMillis - daysAgo * DAY_MS, v) }
    val subs = listOf(
        Subscription(1, "Claude Max", 100.0, "USD", Cycle.MONTHLY, Category.AI, day(265), colorIndex = 0),
        Subscription(2, "ChatGPT Plus", 20.0, "USD", Cycle.MONTHLY, Category.AI, day(398), colorIndex = 1),
        Subscription(3, "Cursor Pro", 20.0, "USD", Cycle.MONTHLY, Category.AI, day(180), colorIndex = 9),
        Subscription(4, "GitHub Copilot", 100.0, "USD", Cycle.YEARLY, Category.AI, day(300), colorIndex = 8),
        Subscription(
            5, "Perplexity Pro", 20.0, "USD", Cycle.MONTHLY, Category.AI, day(9),
            trialEndEpochDay = today.plusDays(5).toEpochDay(), colorIndex = 7,
        ),
        Subscription(6, "Netflix", 17.99, "USD", Cycle.MONTHLY, Category.ENTERTAINMENT, day(720), colorIndex = 4),
        Subscription(7, "Spotify", 11.99, "USD", Cycle.MONTHLY, Category.ENTERTAINMENT, day(530), colorIndex = 5),
        Subscription(8, "Google One", 9.99, "USD", Cycle.MONTHLY, Category.CLOUD, day(410), colorIndex = 2),
        Subscription(
            9, "Midjourney", 10.0, "USD", Cycle.MONTHLY, Category.AI, day(240),
            cancelledEpochDay = day(40), colorIndex = 3,
        ),
    )
    val pools = listOf(
        CreditPool(
            101, "Anthropic API", "USD", total = 50.0, remaining = 37.5, colorIndex = 0,
            history = history(12 to 50.0, 8 to 46.2, 5 to 43.0, 2 to 40.1, 0 to 37.5),
        ),
        CreditPool(
            102, "OpenAI API", "USD", total = 25.0, remaining = 12.2, colorIndex = 1,
            history = history(10 to 15.0, 4 to 13.9, 0 to 12.2),
        ),
        CreditPool(
            103, "Cursor requests", "requests", total = 500.0, remaining = 180.0,
            resetCycle = Cycle.MONTHLY, nextResetEpochDay = today.plusDays(9).toEpochDay(), colorIndex = 9,
            history = history(13 to 420.0, 9 to 350.0, 6 to 300.0, 3 to 230.0, 0 to 180.0),
        ),
        CreditPool(
            104, "Midjourney fast hours", "hours", total = 15.0, remaining = 2.4,
            resetCycle = Cycle.MONTHLY, nextResetEpochDay = today.plusDays(17).toEpochDay(), colorIndex = 3,
            history = history(7 to 6.0, 3 to 4.1, 0 to 2.4),
        ),
    )
    return AppData(subs, pools, settings)
}
