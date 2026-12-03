package com.example.recur

import com.example.recur.data.AppData
import com.example.recur.data.Category
import com.example.recur.data.CreditPoint
import com.example.recur.data.CreditPool
import com.example.recur.data.Cycle
import com.example.recur.data.Money
import com.example.recur.data.Settings
import com.example.recur.data.Store
import com.example.recur.data.Subscription
import com.example.recur.data.sampleData
import com.example.recur.domain.DAY_MS
import com.example.recur.domain.buildUiState
import com.example.recur.domain.computeOverview
import com.example.recur.domain.dailyBurn
import com.example.recur.domain.dueReminders
import com.example.recur.domain.isLow
import com.example.recur.domain.rollover
import com.example.recur.domain.withRemaining
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatsAndCreditsTest {
    private val today = LocalDate.parse("2026-12-03")
    private fun day(s: String) = LocalDate.parse(s).toEpochDay()

    private val usdOnly = Settings(mainCurrency = "USD")

    @Test fun overviewTotalsConvertCurrencies() {
        val data = AppData(
            subscriptions = listOf(
                Subscription(1, "Claude", 20.0, "USD", Cycle.MONTHLY, Category.AI, day("2026-01-10")),
                Subscription(2, "Music", 10.0, "EUR", Cycle.MONTHLY, Category.ENTERTAINMENT, day("2026-06-01")),
                Subscription(3, "Storage", 120.0, "USD", Cycle.YEARLY, Category.CLOUD, day("2026-03-01")),
                Subscription(4, "Old", 50.0, "USD", Cycle.MONTHLY, Category.AI, day("2025-01-01"), cancelledEpochDay = day("2026-02-01")),
            ),
            settings = Settings(mainCurrency = "USD", usdPer = mapOf("USD" to 1.0, "EUR" to 1.2)),
        )
        val o = computeOverview(data, today)
        assertEquals(20.0 + 12.0 + 10.0, o.monthly, 1e-9)
        assertEquals(3, o.activeCount)
        assertEquals(20.0, o.aiMonthly, 1e-9)
        assertEquals(listOf(Category.AI, Category.ENTERTAINMENT, Category.CLOUD), o.slices.map { it.category })
        // This month so far (Dec 1-3): Music on Dec 1 = 12 USD
        assertEquals(12.0, o.spentThisMonth, 1e-9)
        assertEquals(6, o.months.size)
        // Claude renews Dec 10, Music Jan 1; yearly Storage (Mar 1) and the cancelled plan are out of range.
        assertEquals(listOf("Claude" to 7L, "Music" to 29L), o.upcoming.map { it.name to it.days })
        assertEquals(12.0, o.upcoming[1].amountMain, 1e-9)
    }

    @Test fun upcomingIsSortedAndLimitedTo30Days() {
        val data = AppData(
            subscriptions = listOf(
                Subscription(1, "B", 5.0, startEpochDay = day("2026-01-20")),
                Subscription(2, "A", 5.0, startEpochDay = day("2026-01-05")),
                Subscription(3, "Yearly", 5.0, cycle = Cycle.YEARLY, startEpochDay = day("2026-06-01")),
            ),
            settings = usdOnly,
        )
        val o = computeOverview(data, today)
        assertEquals(listOf("A", "B"), o.upcoming.map { it.name })
        assertEquals(listOf(2L, 17L), o.upcoming.map { it.days })
    }

    @Test fun currencyConversion() {
        val rates = mapOf("USD" to 1.0, "INR" to 0.0125, "EUR" to 1.25)
        assertEquals(1600.0, Money.convert(20.0, "USD", "INR", rates), 1e-6)
        assertEquals(16.0, Money.convert(20.0, "USD", "EUR", rates), 1e-9)
        assertEquals(20.0, Money.convert(20.0, "GBP", "GBP", rates), 0.0)
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-3"))
        assertEquals(9.99, Money.parse(" 9,99 ")!!, 1e-9)
    }

    @Test fun poolRefillsOnResetDayAndMovesForward() {
        val p = CreditPool(1, "Cursor", "requests", 500.0, 12.0, Cycle.MONTHLY, day("2026-11-15"))
        val r = p.rollover(today, 0L)
        assertEquals(500.0, r.remaining, 0.0)
        assertEquals(day("2026-12-15"), r.nextResetEpochDay)
        assertEquals(r, r.rollover(today, 0L)) // idempotent
        val prepaid = CreditPool(2, "API", "USD", 50.0, 5.0)
        assertEquals(prepaid, prepaid.rollover(today, 0L))
    }

    @Test fun burnRateIgnoresTopUps() {
        val now = 100 * DAY_MS
        val p = CreditPool(
            1, "API", "USD", 50.0, 30.0,
            history = listOf(
                CreditPoint(now - 10 * DAY_MS, 50.0),
                CreditPoint(now - 6 * DAY_MS, 40.0), // used 10
                CreditPoint(now - 4 * DAY_MS, 50.0), // top-up: ignored
                CreditPoint(now, 30.0), // used 20
            ),
        )
        assertEquals(3.0, p.dailyBurn(now)!!, 1e-9) // 30 used over 10 days
        assertNull(p.copy(history = listOf(CreditPoint(now, 30.0))).dailyBurn(now))
    }

    @Test fun lowAndHistoryCap() {
        val p = CreditPool(1, "X", total = 100.0, remaining = 20.0, lowPercent = 20)
        assertTrue(p.isLow)
        assertFalse(p.copy(remaining = 21.0).isLow)
        var q = p
        repeat(200) { q = q.withRemaining(it.toDouble(), it.toLong()) }
        assertEquals(120, q.history.size)
        assertEquals(0.0, p.withRemaining(-5.0, 0).remaining, 0.0)
    }

    @Test fun runsOutBeforeRefillIsFlagged() {
        val now = System.currentTimeMillis()
        val pool = CreditPool(
            1, "Fast hours", "hours", 15.0, 2.0, Cycle.MONTHLY, today.plusDays(17).toEpochDay(),
            history = listOf(CreditPoint(now - 7 * DAY_MS, 9.0), CreditPoint(now, 2.0)),
        )
        val row = buildUiState(AppData(pools = listOf(pool), settings = usdOnly), true, today, now).pools.single()
        assertEquals(1.0, row.perDay!!, 1e-6)
        assertTrue(row.runsOutSoon)
        assertEquals(17L, row.daysToReset)
    }

    @Test fun remindersForRenewalTrialAndLowCredits() {
        val data = AppData(
            subscriptions = listOf(
                Subscription(1, "Claude Pro", 20.0, startEpochDay = day("2026-01-05"), remindDaysBefore = 3), // in 2 days
                Subscription(2, "Netflix", 10.0, startEpochDay = day("2026-01-20"), remindDaysBefore = 3), // in 17 days
                Subscription(3, "Trial", 9.0, startEpochDay = day("2026-11-27"), trialEndEpochDay = day("2026-12-04"), remindDaysBefore = 0),
                Subscription(4, "Quiet", 5.0, startEpochDay = day("2026-01-04"), remindDaysBefore = 0), // tomorrow but off
                Subscription(5, "Gone", 5.0, startEpochDay = day("2026-01-04"), cancelledEpochDay = day("2026-11-01")),
            ),
            pools = listOf(CreditPool(9, "OpenAI API", "USD", 25.0, 2.0)),
            settings = usdOnly,
        )
        val r = dueReminders(data, today)
        assertEquals(
            listOf("renew:1:2026-12-05", "trial:3:2026-12-04", "low:9:null"),
            r.map { it.key },
        )
        assertEquals("Claude Pro renews in 2 days", r[0].title)
        assertEquals("Trial trial ends tomorrow", r[1].title)
    }

    @Test fun firstPaymentWording() {
        fun remind(startDaysFromToday: Long) = dueReminders(
            AppData(listOf(Subscription(1, "New", 5.0, startEpochDay = today.plusDays(startDaysFromToday).toEpochDay())), settings = usdOnly),
            today,
        )
        assertTrue("just signed up: no alert", remind(0).isEmpty())
        assertEquals("New: first payment in 2 days", remind(2).single().title)
        // Started Nov 6, so Dec 6 is a renewal, not a first payment.
        val renewing = AppData(listOf(Subscription(1, "New", 5.0, startEpochDay = day("2026-11-06"))), settings = usdOnly)
        assertEquals("New renews in 3 days", dueReminders(renewing, today).single().title)
    }

    @Test fun jsonRoundTripAndForwardCompatible() {
        val data = sampleData(today, 1_000_000L, Settings(mainCurrency = "INR"))
        val text = Store.json.encodeToString(AppData.serializer(), data)
        assertEquals(data, Store.json.decodeFromString(AppData.serializer(), text))
        // A future version adds a field: older app must still read the file.
        val withExtra = text.replaceFirst("{", "{\"futureField\":42,")
        assertEquals(data, Store.json.decodeFromString(AppData.serializer(), withExtra))
        // Missing optional fields fall back to defaults.
        val minimal = """{"subscriptions":[{"id":1,"name":"A","price":5.0,"startEpochDay":20000}]}"""
        val m = Store.json.decodeFromString(AppData.serializer(), minimal)
        assertEquals(Cycle.MONTHLY, m.subscriptions.single().cycle)
        assertEquals("USD", m.settings.mainCurrency)
    }

    @Test fun sampleDataLooksRight() {
        val state = buildUiState(sampleData(today, System.currentTimeMillis(), usdOnly), true, today, System.currentTimeMillis())
        assertEquals(8, state.overview.activeCount)
        assertTrue(state.rows.single { it.sub.name == "Perplexity Pro" }.inTrial)
        assertFalse(state.rows.single { it.sub.name == "Midjourney" }.active)
        assertTrue(state.pools.single { it.pool.name == "Midjourney fast hours" }.low)
    }
}
