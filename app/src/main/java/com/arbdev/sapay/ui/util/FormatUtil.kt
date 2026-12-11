package com.arbdev.sapay.ui.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Lapisan format data tunggal: data API dirapikan sebelum tampil. */
object FormatUtil {
    /** Uang tanpa desimal: Rp100.000, bukan Rp100.000,00. */
    fun formatRupiah(amount: Double): String {
        val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val format = DecimalFormat("#,##0", symbols)
        return "Rp" + format.format(amount)
    }

    /** Nama dari API dirapikan kapitalisasinya, kata yang sudah berhuruf besar dipertahankan. */
    fun prettyName(raw: String?): String {
        val name = raw?.trim().orEmpty()
        if (name.isBlank()) return name
        return name.split(Regex("\\s+")).joinToString(" ") { word ->
            if (word.length > 1 && word.any { it.isLowerCase() }) {
                word.lowercase(Locale("id", "ID")).replaceFirstChar { it.uppercase(Locale("id", "ID")) }
            } else {
                word
            }
        }
    }
}
