package org.openokeyboard.input

import java.text.DecimalFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

data class CalcSuggestion(
    val replaceLength: Int,
    val display: String,
    val value: String,
)

object InlineCalculator {

    private val fmt = DecimalFormat("0.######")

    /**
     * Evaluates either a trailing arithmetic expression ending with `=` (e.g. `(1+2)*3=`)
     * or a trailing unit conversion (e.g. `10kg`, `70lb`, `180cm`, `1.8m`, `100℃`, `212℉`, `10km`, `5mi`).
     */
    fun evaluateSuffix(textBeforeCursor: String): CalcSuggestion? {
        if (textBeforeCursor.isEmpty()) return null
        if (textBeforeCursor.endsWith('=')) {
            val expr = extractExpressionBeforeEquals(textBeforeCursor.dropLast(1)) ?: return null
            val result = evaluateExpression(expr) ?: return null
            if (!result.isFinite()) return null
            val formatted = formatNumber(result)
            return CalcSuggestion(
                replaceLength = expr.length + 1,
                display = "= $formatted",
                value = formatted,
            )
        }
        return evaluateUnitConversion(textBeforeCursor)
    }

    /**
     * Evaluates a live trailing arithmetic expression without requiring a trailing `=`
     * (e.g., `10-3+7` -> `= 14`), matching Multiling O's live candidate-bar calculator.
     */
    fun evaluateLive(textBeforeCursor: String): CalcSuggestion? {
        evaluateSuffix(textBeforeCursor)?.let { return it }
        if (textBeforeCursor.isEmpty()) return null
        val trimmed = textBeforeCursor.trimEnd()
        if (trimmed.isEmpty() || !trimmed.last().isDigit() && trimmed.last() != ')') return null
        val expr = extractExpressionBeforeEquals(trimmed) ?: return null
        if (!Regex("""[\d)]\s*[+\-－×*÷/^%]\s*[\d(]""").containsMatchIn(expr)) return null
        val result = evaluateExpression(expr) ?: return null
        if (!result.isFinite()) return null
        val formatted = formatNumber(result)
        val exprStart = trimmed.lastIndexOf(expr).coerceAtLeast(0)
        return CalcSuggestion(
            replaceLength = textBeforeCursor.length - exprStart,
            display = "= $formatted",
            value = formatted,
        )
    }

    private fun extractExpressionBeforeEquals(s: String): String? {
        val trimmed = s.trimEnd()
        if (trimmed.isEmpty()) return null
        var start = trimmed.length
        while (start > 0) {
            val ch = trimmed[start - 1]
            if (ch.isDigit() || ch in "+-－×*÷/^%.() ") {
                start--
            } else {
                break
            }
        }
        val candidate = trimmed.substring(start).trim()
        if (candidate.isEmpty()) return null
        if (!candidate.any { it in "+-－×*÷/^%" }) return null
        return candidate
    }

    fun evaluateExpression(raw: String): Double? {
        val clean = raw
            .replace('×', '*')
            .replace('÷', '/')
            .replace('－', '-')
            .replace(" ", "")
        if (clean.isEmpty()) return null
        return runCatching {
            val parser = ExprParser(clean)
            val v = parser.parseExpression()
            if (parser.isAtEnd()) v else null
        }.getOrNull()
    }

    private fun evaluateUnitConversion(s: String): CalcSuggestion? {
        val trimmed = s.trimEnd()
        val match = Regex("""(-?\d+(?:\.\d+)?)\s*(kg|lb|lbs|cm|m|km|mi|℃|℉|°c|°f)$""", RegexOption.IGNORE_CASE)
            .find(trimmed) ?: return null
        val num = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = match.groupValues[2].lowercase(Locale.ENGLISH)
        val replaceLen = s.length - match.range.first
        val out = when (unit) {
            "lb", "lbs" -> "${formatNumber(num / 2.20462)}kg"
            "kg" -> "${formatNumber(num * 2.20462)}lb"
            "m" -> {
                val totalIn = num * 3.28084 * 12.0
                "${(totalIn / 12.0).toInt()}'${formatNumber(abs(totalIn % 12.0))}\""
            }
            "cm" -> {
                val totalIn = num * 0.0328084 * 12.0
                "${(totalIn / 12.0).toInt()}'${formatNumber(abs(totalIn % 12.0))}\""
            }
            "km" -> "${formatNumber(num * 0.621371)}mi"
            "mi" -> "${formatNumber(num / 0.621371)}km"
            "℃", "°c" -> "${formatNumber(num * 1.8 + 32.0)}℉"
            "℉", "°f" -> "${formatNumber((num - 32.0) / 1.8)}℃"
            else -> return null
        }
        return CalcSuggestion(replaceLength = replaceLen, display = "→ $out", value = out)
    }

    fun formatNumber(value: Double): String {
        val clean = if (abs(value) < 1e-12) 0.0 else value
        return fmt.format(clean)
    }

    private class ExprParser(private val s: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        private fun peek(): Char? = if (pos < s.length) s[pos] else null

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> { pos++; left += parseTerm() }
                    '-' -> { pos++; left -= parseTerm() }
                    else -> return left
                }
            }
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (true) {
                when (peek()) {
                    '*' -> { pos++; left *= parsePower() }
                    '/' -> { pos++; left /= parsePower() }
                    '%' -> { pos++; left %= parsePower() }
                    else -> return left
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (peek() == '^') {
                pos++
                base.pow(parsePower())
            } else {
                base
            }
        }

        private fun parseUnary(): Double = when (peek()) {
            '+' -> { pos++; parseUnary() }
            '-' -> { pos++; -parseUnary() }
            else -> parsePrimary()
        }

        private fun parsePrimary(): Double {
            if (peek() == '(') {
                pos++
                val v = parseExpression()
                if (peek() != ')') throw IllegalArgumentException("Missing ')'")
                pos++
                return v
            }
            val start = pos
            var hasDot = false
            while (pos < s.length && (s[pos].isDigit() || (s[pos] == '.' && !hasDot))) {
                if (s[pos] == '.') hasDot = true
                pos++
            }
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            return s.substring(start, pos).toDouble()
        }
    }
}
