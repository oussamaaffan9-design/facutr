package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InvoiceFormatters {

    fun parseColorSafe(hex: String, fallback: Int): Int {
        return runCatching {
            val cleaned = if (hex.startsWith("#")) hex else "#$hex"
            Color.parseColor(cleaned)
        }.getOrDefault(fallback)
    }

    fun formatDate(millis: Long, pattern: String = "dd/MM/yyyy"): String {
        return runCatching {
            SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
        }.getOrElse {
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun safeFileName(title: String, ext: String): String {
        val cleaned = title.trim()
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "tableau" }
        return "Fatura_${cleaned}.${ext}"
    }

    fun loadCairoTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull() ?: Typeface.SANS_SERIF
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }
}
