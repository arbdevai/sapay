package com.arbdev.sapay.ui.util

import com.arbdev.sapay.data.model.ReceiptData
import com.arbdev.sapay.data.model.ReceiptStatus
import java.text.Normalizer

enum class ReceiptAlign { LEFT, CENTER, RIGHT }

/**
 * Satu baris struk monospace. Pratinjau di layar dan hasil cetak thermal
 * dibangun dari daftar baris yang sama, jadi wrap/pemotongan identik.
 */
data class ReceiptLine(
    val text: String,
    val align: ReceiptAlign = ReceiptAlign.LEFT,
    val bold: Boolean = false,
    val doubleSize: Boolean = false
)

object ReceiptLines {

    fun build(data: ReceiptData, columns: Int): List<ReceiptLine> {
        val lines = mutableListOf<ReceiptLine>()
        val status = data.receiptStatus

        if (data.isCopy) {
            lines += center("** SALINAN **", columns, bold = true)
        }

        // Header toko: nama ukuran ganda, jadi lebar efektif separuh kolom.
        wrap(data.storeName.uppercase(), columns / 2).forEach {
            lines += ReceiptLine(it, ReceiptAlign.CENTER, bold = true, doubleSize = true)
        }
        if (data.storeAddress.isNotBlank()) {
            wrap(data.storeAddress, columns).forEach { lines += center(it, columns) }
        }
        if (data.storePhone.isNotBlank() && data.storePhone != "-") {
            wrap("Telp: ${data.storePhone}", columns).forEach { lines += center(it, columns) }
        }

        lines += divider("=", columns)
        wrap(status.titleLabel, columns).forEach { lines += center(it, columns, bold = true) }
        lines += divider("-", columns)

        if (data.paymentDate.isNotBlank() && data.paymentDate != "-") {
            lines += row("Waktu", data.paymentDate, columns)
        }
        if (data.trxCode.isNotBlank()) {
            lines += row("No. Trx", data.trxCode, columns)
        }
        if (data.paymentMethod.isNotBlank()) {
            lines += row("Metode", data.paymentMethod, columns)
        }

        lines += divider("-", columns)

        if (data.customerId.isNotBlank()) {
            lines += row("ID Pelanggan", data.customerId, columns, boldValue = true)
        }
        if (data.customerName.isNotBlank()) {
            lines += row("Nama", data.customerName, columns, boldValue = true)
        }
        if (data.packageName.isNotBlank()) {
            lines += row("Paket WiFi", data.packageName, columns)
        }
        if (data.billingPeriod.isNotBlank() && data.billingPeriod != "-") {
            lines += row(data.billingPeriodLabel, data.billingPeriod, columns)
        }

        if (status == ReceiptStatus.MENUNGGU && data.paymentCode.isNotBlank()) {
            lines += divider("-", columns)
            lines += row("Kode Bayar", data.paymentCode, columns, boldValue = true)
            if (data.expiryText.isNotBlank()) {
                lines += row("Bayar Sebelum", data.expiryText, columns)
            }
        }

        lines += divider("-", columns)

        lines += row("Biaya Paket", FormatUtil.formatRupiah(data.packageAmount), columns)
        if (data.channelFee > 0) {
            lines += row("Biaya Saluran", FormatUtil.formatRupiah(data.channelFee), columns)
        }
        lines += row(
            "Total Tagihan Starlite",
            FormatUtil.formatRupiah(data.starliteTotal),
            columns,
            boldValue = true
        )
        if (data.customAdminFee > 0) {
            lines += row("Admin Loket", FormatUtil.formatRupiah(data.customAdminFee), columns)
            lines += ReceiptLine("(di luar tagihan Starlite)", ReceiptAlign.LEFT)
        }

        lines += divider("=", columns)
        lines += center("TOTAL DIBAYAR", columns, bold = true)
        wrap(FormatUtil.formatRupiah(data.grandTotal), columns / 2).forEach {
            lines += ReceiptLine(it, ReceiptAlign.CENTER, bold = true, doubleSize = true)
        }
        lines += divider("=", columns)

        lines += ReceiptLine("", ReceiptAlign.CENTER)
        lines += center(status.stampLabel, columns, bold = true)
        lines += ReceiptLine("", ReceiptAlign.CENTER)

        if (data.footerMessage.isNotBlank()) {
            wrap(data.footerMessage, columns).forEach { lines += center(it, columns) }
        }
        lines += center("SaPay - Starlite Indonesia", columns)

        return lines
    }

    fun divider(char: String, columns: Int): ReceiptLine =
        ReceiptLine(char.repeat(columns), ReceiptAlign.LEFT)

    private fun center(text: String, columns: Int, bold: Boolean = false): ReceiptLine =
        ReceiptLine(text.take(columns), ReceiptAlign.CENTER, bold = bold)

    /**
     * Baris dua kolom. Bila nilai tidak muat di samping label, nilai dibungkus
     * ke baris berikutnya rata kanan — tidak dipotong diam-diam.
     */
    private fun row(
        label: String,
        value: String,
        columns: Int,
        boldValue: Boolean = false
    ): List<ReceiptLine> {
        val cleanLabel = sanitize(label)
        val cleanValue = sanitize(value)
        if (cleanLabel.length + 1 + cleanValue.length <= columns) {
            val spaces = " ".repeat(columns - cleanLabel.length - cleanValue.length)
            return listOf(ReceiptLine("$cleanLabel$spaces$cleanValue", ReceiptAlign.LEFT, bold = boldValue))
        }
        val out = mutableListOf(ReceiptLine(cleanLabel.take(columns), ReceiptAlign.LEFT))
        wrap(cleanValue, columns).forEach { part ->
            out += ReceiptLine(part.padStart(columns), ReceiptAlign.RIGHT, bold = boldValue)
        }
        return out
    }

    /** Bungkus teks per kata; kata yang lebih panjang dari kolom dipecah paksa. */
    fun wrap(raw: String, columns: Int): List<String> {
        val text = sanitize(raw).trim()
        if (text.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        var current = ""
        for (word in text.split(Regex("\\s+"))) {
            var rest = word
            while (rest.length > columns) {
                if (current.isNotEmpty()) {
                    out += current
                    current = ""
                }
                out += rest.take(columns)
                rest = rest.drop(columns)
            }
            current = when {
                current.isEmpty() -> rest
                current.length + 1 + rest.length <= columns -> "$current $rest"
                else -> {
                    out += current
                    rest
                }
            }
        }
        if (current.isNotEmpty()) out += current
        return out
    }

    /**
     * Teks aman printer thermal: simbol dekoratif diganti padanan ASCII dan
     * huruf beraksen ditransliterasi ke huruf dasarnya. Pratinjau memakai teks
     * yang sama persis dengan yang dikirim ke printer.
     */
    fun sanitize(raw: String): String {
        val replaced = raw
            .replace('•', '-')
            .replace('★', ' ')
            .replace('–', '-')
            .replace('—', '-')
            .replace('“', '"')
            .replace('”', '"')
            .replace('‘', '\'')
            .replace('’', '\'')
        val normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD)
        val sb = StringBuilder()
        for (ch in normalized) {
            when {
                ch.code in 32..126 -> sb.append(ch)
                Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> Unit
                else -> sb.append(' ')
            }
        }
        return sb.toString().replace(Regex(" {2,}"), " ").trim()
    }
}
