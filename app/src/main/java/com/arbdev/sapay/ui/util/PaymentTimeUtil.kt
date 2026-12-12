package com.arbdev.sapay.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Parser waktu pembayaran dari server Starlite/Xendit.
 * Format yang diterima: epoch detik/milis, ISO-8601 (Z atau offset),
 * "yyyy-MM-dd HH:mm:ss", dan "yyyy-MM-dd".
 * Tanpa offset dianggap Asia/Jakarta (WIB), sesuai zona server dan pengguna.
 * Tanggal saja (tanpa jam) dianggap akhir hari agar guard anti-double
 * tidak terlepas terlalu dini.
 */
object PaymentTimeUtil {

    private val jakarta: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun parseToMillis(raw: String?): Long? {
        val value = raw?.trim().orEmpty()
        if (value.isBlank() || value.equals("null", ignoreCase = true)) return null

        // Epoch detik (10 digit) atau milis (13 digit)
        if (value.all { it.isDigit() }) {
            val number = value.toLongOrNull() ?: return null
            return when (value.length) {
                in 9..11 -> number * 1000L
                in 12..14 -> number
                else -> null
            }
        }

        // Normalisasi: buang pecahan detik, ubah Z menjadi offset eksplisit
        var normalized = value.replace(Regex("\\.\\d+"), "")
        if (normalized.endsWith("Z", ignoreCase = true)) {
            normalized = normalized.dropLast(1) + "+00:00"
        }

        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mmXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd-MM-yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm:ss"
        )
        for (pattern in patterns) {
            val parsed = tryParse(normalized, pattern)
            if (parsed != null) return parsed
        }

        // Tanggal saja: akhir hari WIB
        val dateOnly = tryParse(normalized, "yyyy-MM-dd")
        if (dateOnly != null) return dateOnly + (24L * 60 * 60 * 1000 - 1000)
        return null
    }

    private fun tryParse(value: String, pattern: String): Long? {
        return try {
            val format = SimpleDateFormat(pattern, Locale.US)
            format.isLenient = false
            format.timeZone = jakarta
            format.parse(value)?.time
        } catch (_: Exception) {
            null
        }
    }

    /** Contoh: 13 Des 2026 17.40 WIB */
    fun formatWib(millis: Long): String {
        val format = SimpleDateFormat("dd MMM yyyy HH.mm 'WIB'", Locale("id", "ID"))
        format.timeZone = jakarta
        return format.format(Date(millis))
    }

    /** Sisa waktu ringkas: 1 hari 23 jam, 5 jam 12 menit, 59 menit 03 detik. */
    fun formatRemaining(remainingMillis: Long): String {
        if (remainingMillis <= 0L) return "0 detik"
        val totalSeconds = remainingMillis / 1000L
        val days = totalSeconds / 86400L
        val hours = (totalSeconds % 86400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            days > 0L -> "$days hari $hours jam"
            hours > 0L -> "$hours jam $minutes menit"
            minutes > 0L -> "$minutes menit ${seconds.toString().padStart(2, '0')} detik"
            else -> "$seconds detik"
        }
    }
}
