package com.example.data.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/**
 * Lightweight, safe arithmetic formula evaluator for Excel-like custom table columns.
 * Supports column references A..Z, +, -, *, /, parentheses, and decimal numbers (dot or comma).
 * Never uses reflection or dynamic code execution.
 */
object FormulaEngine {

    fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace("DH", "", ignoreCase = true)
            .replace("MAD", "", ignoreCase = true)
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace(",", ".")
            .trim()
        return cleaned.toDoubleOrNull()
    }

    fun formatNumber(value: Double, currencySymbol: String = "", includeCurrency: Boolean = false): String {
        val symbols = DecimalFormatSymbols(Locale.FRANCE).apply {
            groupingSeparator = ' '
            decimalSeparator = ','
        }
        val isWhole = abs(value - floor(value)) < 0.0001
        val pattern = if (isWhole) "#,##0" else "#,##0.00"
        val formatted = DecimalFormat(pattern, symbols).format(value)
        return if (includeCurrency && currencySymbol.isNotBlank()) {
            "$formatted $currencySymbol"
        } else {
            formatted
        }
    }

    fun evaluateCellNumeric(
        table: CustomTable,
        row: TableRow,
        colIndex: Int,
        visited: MutableSet<Int> = mutableSetOf()
    ): Double? {
        val col = table.columns.getOrNull(colIndex) ?: return null
        if (col.type != ColumnType.FORMULA) {
            return parseNumber(row.cells[col.id])
        }
        val expr = col.formula.trim()
        if (expr.isEmpty()) return null
        if (!visited.add(colIndex)) return null // prevent circular references

        return runCatching {
            val parser = ExprParser(expr) { refName ->
                val targetIndex = letterToIndex(refName)
                if (targetIndex != null && targetIndex in table.columns.indices) {
                    evaluateCellNumeric(table, row, targetIndex, visited) ?: 0.0
                } else {
                    0.0
                }
            }
            val result = parser.parse()
            if (result.isFinite()) result else null
        }.getOrNull().also {
            visited.remove(colIndex)
        }
    }

    fun displayCellValue(table: CustomTable, row: TableRow, colIndex: Int): String {
        val col = table.columns.getOrNull(colIndex) ?: return ""
        return when (col.type) {
            ColumnType.FORMULA -> {
                val result = evaluateCellNumeric(table, row, colIndex)
                if (result == null) "" else formatNumber(result, table.currencySymbol, includeCurrency = true)
            }
            ColumnType.CURRENCY -> {
                val num = parseNumber(row.cells[col.id])
                if (num != null) formatNumber(num, table.currencySymbol, includeCurrency = true)
                else row.cells[col.id].orEmpty()
            }
            ColumnType.NUMBER -> {
                val num = parseNumber(row.cells[col.id])
                if (num != null) formatNumber(num)
                else row.cells[col.id].orEmpty()
            }
            else -> row.cells[col.id].orEmpty()
        }
    }

    fun computeColumnTotal(table: CustomTable, colIndex: Int): Double? {
        val col = table.columns.getOrNull(colIndex) ?: return null
        if (!col.showTotal) return null
        var hasAny = false
        var sum = 0.0
        for (row in table.rows) {
            val v = evaluateCellNumeric(table, row, colIndex)
            if (v != null) {
                sum += v
                hasAny = true
            }
        }
        return if (hasAny) sum else 0.0
    }

    fun formatColumnTotal(table: CustomTable, colIndex: Int): String {
        val col = table.columns.getOrNull(colIndex) ?: return ""
        val total = computeColumnTotal(table, colIndex) ?: return ""
        val includeCur = col.type == ColumnType.CURRENCY || col.type == ColumnType.FORMULA
        return formatNumber(total, table.currencySymbol, includeCurrency = includeCur)
    }

    fun hasAnyTotalRow(table: CustomTable): Boolean = table.columns.any { it.showTotal }

    /** Finds a friendly first summary total for dashboard cards (e.g. rightmost total column). */
    fun primarySummaryTotal(table: CustomTable): String? {
        val idx = table.columns.indexOfLast { it.showTotal && (it.type == ColumnType.CURRENCY || it.type == ColumnType.FORMULA || it.type == ColumnType.NUMBER) }
        if (idx < 0) return null
        val total = computeColumnTotal(table, idx) ?: return null
        val col = table.columns[idx]
        val showCur = col.type == ColumnType.CURRENCY || col.type == ColumnType.FORMULA
        return formatNumber(total, table.currencySymbol, includeCurrency = showCur)
    }

    private fun letterToIndex(letters: String): Int? {
        val clean = letters.uppercase(Locale.US).trim()
        if (clean.isEmpty() || clean.any { it !in 'A'..'Z' }) return null
        var result = 0
        for (ch in clean) {
            result = result * 26 + (ch - 'A' + 1)
        }
        return result - 1
    }

    private class ExprParser(
        rawExpr: String,
        private val resolveRef: (String) -> Double
    ) {
        private val s: String = rawExpr
            .replace("×", "*")
            .replace("x", "*", ignoreCase = false)
            .replace("÷", "/")
            .replace(",", ".")
            .replace(" ", "")
        private var pos = 0

        fun parse(): Double {
            val v = parseExpression()
            return v
        }

        private fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < s.length) {
                val ch = s[pos]
                if (ch == '+' || ch == '-') {
                    pos++
                    val right = parseTerm()
                    left = if (ch == '+') left + right else left - right
                } else break
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (pos < s.length) {
                val ch = s[pos]
                if (ch == '*' || ch == '/') {
                    pos++
                    val right = parseFactor()
                    left = if (ch == '*') left * right else if (right != 0.0) left / right else 0.0
                } else break
            }
            return left
        }

        private fun parseFactor(): Double {
            if (pos >= s.length) return 0.0
            val ch = s[pos]
            if (ch == '+') { pos++; return parseFactor() }
            if (ch == '-') { pos++; return -parseFactor() }
            if (ch == '(') {
                pos++
                val v = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return v
            }
            if (ch.isLetter()) {
                val start = pos
                while (pos < s.length && s[pos].isLetter()) pos++
                return resolveRef(s.substring(start, pos))
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (pos == start) return 0.0
            return s.substring(start, pos).toDoubleOrNull() ?: 0.0
        }
    }
}
