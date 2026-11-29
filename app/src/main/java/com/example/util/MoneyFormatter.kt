package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

object MoneyFormatter {

    const val INTERNAL_SCALE = 6
    const val DISPLAY_SCALE = 2

    private val venezuelanSymbols: DecimalFormatSymbols
        get() = DecimalFormatSymbols().apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }

    /**
     * Formats a BigDecimal using Venezuelan conventions: 1.087,00
     */
    fun formatNumber(value: BigDecimal, decimals: Int = DISPLAY_SCALE): String {
        val pattern = if (decimals <= 0) "#,##0" else "#,##0.${"0".repeat(decimals)}"
        val formatter = DecimalFormat(pattern, venezuelanSymbols).apply {
            roundingMode = RoundingMode.HALF_UP
        }
        return formatter.format(value.setScale(decimals, RoundingMode.HALF_UP))
    }

    fun formatUsd(value: BigDecimal, signed: Boolean = false): String {
        val absFormatted = formatNumber(value.abs())
        return when {
            value < BigDecimal.ZERO -> "-$absFormatted USD"
            signed && value > BigDecimal.ZERO -> "+$absFormatted USD"
            else -> "$absFormatted USD"
        }
    }

    fun formatUsdt(value: BigDecimal): String {
        return "${formatNumber(value)} USDT"
    }

    fun formatBs(value: BigDecimal): String {
        return "${formatNumber(value)} Bs"
    }

    fun formatRate(rate: BigDecimal): String {
        return formatNumber(rate, DISPLAY_SCALE)
    }

    /**
     * Converts a BigDecimal into an editable Venezuelan string (comma decimal, no thousands dots)
     * e.g. 1087.50 -> "1087,50"
     */
    fun toEditableString(value: BigDecimal, decimals: Int = DISPLAY_SCALE): String {
        return value.setScale(decimals, RoundingMode.HALF_UP)
            .toPlainString()
            .replace('.', ',')
    }

    /**
     * Parses a user-entered Venezuelan number string into a BigDecimal.
     * Supports comma as decimal separator (e.g. "600,00", "1.087,50") and plain integers ("600").
     * Also tolerates a single dot decimal if no comma is present and <= 2 decimal digits,
     * while rejecting invalid characters or malformed strings.
     */
    fun parseInput(raw: String): BigDecimal? {
        val trimmed = raw.trim().replace(" ", "")
        if (trimmed.isEmpty()) return null
        if (!trimmed.all { it.isDigit() || it == ',' || it == '.' || it == '-' }) return null
        if (trimmed.contains('-') && !trimmed.startsWith('-')) return null

        val commaCount = trimmed.count { it == ',' }
        if (commaCount > 1) return null

        val normalized = if (commaCount == 1) {
            val commaIdx = trimmed.indexOf(',')
            val beforeComma = trimmed.substring(0, commaIdx)
            val afterComma = trimmed.substring(commaIdx + 1)
            if (afterComma.contains('.')) return null
            if (beforeComma.isEmpty() && afterComma.isEmpty()) return null
            "${beforeComma.replace(".", "")}.$afterComma"
        } else {
            val dotCount = trimmed.count { it == '.' }
            when {
                dotCount == 0 -> trimmed
                dotCount > 1 -> trimmed.replace(".", "")
                else -> {
                    val dotIdx = trimmed.indexOf('.')
                    val afterDot = trimmed.substring(dotIdx + 1)
                    // Treat single dot with 3 digits after and non-zero before as thousands separator if looks like "1.087"
                    // Wait: if someone types "0.125" that's decimal; if "1.087" wait - in Venezuela "1.087" is thousands
                    // whereas "10.50" is decimal. Better: if starts with "0." it's decimal, else if 1-2 digits after dot it's decimal,
                    // if 3 digits after dot and integer part > 0, check strictly:
                    if (trimmed.startsWith("0.") || trimmed.startsWith("-0.") || afterDot.length != 3) {
                        trimmed
                    } else {
                        trimmed.replace(".", "")
                    }
                }
            }
        }

        return try {
            BigDecimal(normalized)
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun parseStrictDecimal(raw: String?): BigDecimal? {
        if (raw.isNullOrBlank()) return null
        return try {
            BigDecimal(raw.trim())
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun parsePositiveAmount(raw: String): BigDecimal? {
        val parsed = parseInput(raw) ?: return null
        return if (parsed > BigDecimal.ZERO) parsed else null
    }

    fun parseNonNegativeAmount(raw: String): BigDecimal? {
        val parsed = parseInput(raw) ?: return null
        return if (parsed >= BigDecimal.ZERO) parsed else null
    }

    /**
     * Converts Bolívares to USD using BigDecimal division, preserving internal precision (scale 6).
     */
    fun convertBsToUsd(bsAmount: BigDecimal, rate: BigDecimal): BigDecimal {
        require(rate > BigDecimal.ZERO) { "La tasa debe ser mayor que cero" }
        return bsAmount.divide(rate, INTERNAL_SCALE, RoundingMode.HALF_UP)
    }

    /**
     * Converts USD to Bolívares using BigDecimal multiplication.
     */
    fun convertUsdToBs(usdAmount: BigDecimal, rate: BigDecimal): BigDecimal {
        require(rate > BigDecimal.ZERO) { "La tasa debe ser mayor que cero" }
        return usdAmount.multiply(rate).setScale(DISPLAY_SCALE, RoundingMode.HALF_UP)
    }

    /**
     * Calculates median of positive BigDecimal prices.
     * For even count, averages the two central values with BigDecimal division.
     */
    fun calculateMedian(values: List<BigDecimal>): BigDecimal? {
        val valid = values.filter { it > BigDecimal.ZERO }.sorted()
        if (valid.isEmpty()) return null
        val mid = valid.size / 2
        return if (valid.size % 2 == 1) {
            valid[mid]
        } else {
            valid[mid - 1]
                .add(valid[mid])
                .divide(BigDecimal(2), INTERNAL_SCALE, RoundingMode.HALF_UP)
        }
    }

    fun BigDecimal.toStorageString(): String = stripTrailingZeros().toPlainString()
}
