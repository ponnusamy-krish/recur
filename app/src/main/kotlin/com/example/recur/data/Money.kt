package com.example.recur.data

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object Money {
    val Currencies = listOf("USD", "EUR", "GBP", "INR", "JPY", "CAD", "AUD", "SGD", "AED", "CHF", "CNY", "BRL")

    /** Approximate starting rates (1 unit in USD). Users can correct them in Settings. */
    val DefaultUsdPer: Map<String, Double> = mapOf(
        "USD" to 1.0, "EUR" to 1.16, "GBP" to 1.33, "INR" to 0.0113, "JPY" to 0.0066, "CAD" to 0.72,
        "AUD" to 0.65, "SGD" to 0.77, "AED" to 0.2723, "CHF" to 1.24, "CNY" to 0.14, "BRL" to 0.18,
    )

    fun isCurrency(code: String) = code in Currencies

    fun defaultMainCurrency(locale: Locale = Locale.getDefault()): String =
        runCatching { Currency.getInstance(locale).currencyCode }.getOrNull()?.takeIf { it in Currencies } ?: "USD"

    fun convert(amount: Double, from: String, to: String, usdPer: Map<String, Double>): Double {
        if (from == to) return amount
        val f = usdPer[from] ?: DefaultUsdPer[from] ?: 1.0
        val t = usdPer[to] ?: DefaultUsdPer[to] ?: 1.0
        return amount * f / t
    }

    private val formatters = ConcurrentHashMap<String, NumberFormat>()

    fun format(amount: Double, currency: String, locale: Locale = Locale.getDefault()): String {
        val nf = formatters.getOrPut("$currency|$locale") {
            NumberFormat.getCurrencyInstance(locale).apply {
                runCatching { this.currency = Currency.getInstance(currency) }
            }
        }
        return synchronized(nf) { nf.format(amount) }
    }

    /** Whole amounts without decimals, e.g. "$120" for compact chart labels. */
    fun formatShort(amount: Double, currency: String, locale: Locale = Locale.getDefault()): String {
        val nf = formatters.getOrPut("short|$currency|$locale") {
            NumberFormat.getCurrencyInstance(locale).apply {
                runCatching { this.currency = Currency.getInstance(currency) }
                maximumFractionDigits = 0
            }
        }
        return synchronized(nf) { nf.format(amount) }
    }

    /** Parses "20", "20.5" or "20,50". Returns null for anything else or negatives. */
    fun parse(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

    /** Plain numbers for credit units: 1,250 or 3.5. */
    fun formatUnits(value: Double, locale: Locale = Locale.getDefault()): String {
        val nf = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = if (value >= 100) 0 else 1 }
        return nf.format(value)
    }

    fun formatPool(value: Double, unit: String): String =
        if (isCurrency(unit)) format(value, unit) else formatUnits(value)
}
