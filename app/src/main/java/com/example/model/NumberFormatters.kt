package com.example.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object NumberFormatters {
  private val symbols = DecimalFormatSymbols(Locale.US)
  private val twoDecimals = DecimalFormat("#,##0.00", symbols)
  private val zeroDecimals = DecimalFormat("#,##0", symbols)

  fun formatAccounting(value: Double, decimals: Int = 2): String {
    val clean = if (abs(value) < 0.004) 0.0 else value
    val formatted =
      if (decimals == 0) {
        zeroDecimals.format(abs(clean).roundToLong())
      } else {
        twoDecimals.format(abs(clean))
      }
    return if (clean < 0) "($formatted)" else formatted
  }

  fun formatPlain(value: Double, decimals: Int = 2): String {
    val clean = if (abs(value) < 0.004) 0.0 else value
    return if (decimals == 0) {
      zeroDecimals.format(clean.roundToLong())
    } else {
      twoDecimals.format(clean)
    }
  }

  fun formatMillionsShort(value: Double): String {
    val m = abs(value) / 1_000_000.0
    val sign = if (value < -0.005) "-" else "+"
    return String.format(Locale.US, "%.2fM%s", m, sign)
  }

  fun formatGroupBreakdown(purchases: Double, sales: Double): String {
    return "مشتريات ${formatMillionsShort(purchases)} ، مبيعات ${formatMillionsShort(sales)}"
  }

  fun parseFlexibleNumber(raw: String?): Double? {
    if (raw.isNullOrBlank()) return null
    var s = normalizeDigits(raw.trim())
    val isNegativeParens = s.startsWith("(") && s.endsWith(")")
    if (isNegativeParens) {
      s = s.substring(1, s.length - 1)
    }
    s = s.replace(",", "")
      .replace("٬", "")
      .replace("٫", ".")
      .replace("$", "")
      .replace("ج.م", "")
      .replace("EGP", "", ignoreCase = true)
      .replace("USD", "", ignoreCase = true)
      .replace(" ", "")
      .trim()
    val parsed = s.toDoubleOrNull() ?: return null
    return if (isNegativeParens) -abs(parsed) else parsed
  }

  fun normalizeDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      when (ch) {
        in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
        in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }
}
