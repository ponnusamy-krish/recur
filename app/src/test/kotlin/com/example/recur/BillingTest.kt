package com.example.recur

import com.example.recur.data.Cycle
import com.example.recur.data.Subscription
import com.example.recur.domain.chargesBetween
import com.example.recur.domain.inTrialOn
import com.example.recur.domain.isActiveOn
import com.example.recur.domain.monthlyEquivalent
import com.example.recur.domain.nextCharge
import com.example.recur.domain.totalPaidUntil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BillingTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun sub(start: String, cycle: Cycle = Cycle.MONTHLY, price: Double = 20.0, trial: String? = null, cancelled: String? = null) =
        Subscription(
            id = 1, name = "X", price = price, cycle = cycle, startEpochDay = d(start).toEpochDay(),
            trialEndEpochDay = trial?.let { d(it).toEpochDay() }, cancelledEpochDay = cancelled?.let { d(it).toEpochDay() },
        )

    @Test fun monthEndDoesNotDrift() {
        val s = sub("2025-01-31")
        assertEquals(
            listOf("2025-01-31", "2025-02-28", "2025-03-31", "2025-04-30", "2025-05-31").map(::d),
            s.chargesBetween(d("2025-01-01"), d("2025-05-31")),
        )
    }

    @Test fun leapYearFebruary() {
        assertEquals(d("2028-02-29"), sub("2028-01-31").nextCharge(d("2028-02-01")))
    }

    @Test fun yearlyOnLeapDay() {
        val s = sub("2024-02-29", Cycle.YEARLY)
        assertEquals(listOf("2024-02-29", "2025-02-28", "2026-02-28", "2027-02-28", "2028-02-29").map(::d), s.chargesBetween(d("2024-01-01"), d("2028-12-31")))
    }

    @Test fun weeklyAndQuarterly() {
        assertEquals(5, sub("2026-01-01", Cycle.WEEKLY).chargesBetween(d("2026-01-01"), d("2026-01-29")).size)
        assertEquals(
            listOf("2026-01-15", "2026-04-15", "2026-07-15", "2026-10-15").map(::d),
            sub("2026-01-15", Cycle.QUARTERLY).chargesBetween(d("2026-01-01"), d("2026-12-31")),
        )
    }

    @Test fun nextChargeIsTodayOnRenewalDay() {
        assertEquals(d("2026-12-03"), sub("2026-01-03").nextCharge(d("2026-12-03")))
        assertEquals(d("2027-01-03"), sub("2026-01-03").nextCharge(d("2026-12-04")))
    }

    @Test fun futureStartChargesOnStart() {
        assertEquals(d("2027-02-10"), sub("2027-02-10").nextCharge(d("2026-12-03")))
    }

    @Test fun trialMovesFirstCharge() {
        val s = sub("2026-11-26", trial = "2026-12-10")
        assertTrue(s.inTrialOn(d("2026-12-03")))
        assertFalse(s.inTrialOn(d("2026-12-10")))
        assertEquals(d("2026-12-10"), s.nextCharge(d("2026-12-03")))
        assertTrue(s.chargesBetween(d("2026-11-01"), d("2026-12-09")).isEmpty())
        assertEquals(listOf(d("2026-12-10"), d("2027-01-10")), s.chargesBetween(d("2026-11-01"), d("2027-01-31")))
    }

    @Test fun cancelledStopsChargesFromThatDay() {
        val s = sub("2026-01-05", cancelled = "2026-04-05")
        assertEquals(3, s.chargesBetween(d("2026-01-01"), d("2026-12-31")).size) // Jan, Feb, Mar
        assertNull(s.nextCharge(d("2026-04-01")))
        assertFalse(s.isActiveOn(d("2026-04-05")))
        assertTrue(s.isActiveOn(d("2026-04-04")))
    }

    @Test fun monthlyEquivalents() {
        assertEquals(20.0, sub("2026-01-01", Cycle.MONTHLY, 20.0).monthlyEquivalent, 1e-9)
        assertEquals(10.0, sub("2026-01-01", Cycle.YEARLY, 120.0).monthlyEquivalent, 1e-9)
        assertEquals(10.0, sub("2026-01-01", Cycle.QUARTERLY, 30.0).monthlyEquivalent, 1e-9)
        assertEquals(52.0 / 12, sub("2026-01-01", Cycle.WEEKLY, 1.0).monthlyEquivalent, 1e-9)
    }

    @Test fun totalPaid() {
        assertEquals(240.0, sub("2026-01-03").totalPaidUntil(d("2026-12-03")), 1e-9) // 12 charges incl. today
    }

    @Test fun longRunningWeeklyIsFastAndCorrect() {
        val s = sub("2000-01-01", Cycle.WEEKLY, 1.0)
        val t0 = System.nanoTime()
        val charges = s.chargesBetween(d("2026-01-01"), d("2026-12-31"))
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue(charges.size in 52..53)
        assertTrue("took $ms ms", ms < 50)
    }
}
