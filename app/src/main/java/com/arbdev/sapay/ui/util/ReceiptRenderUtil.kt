package com.arbdev.sapay.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.arbdev.sapay.data.model.ReceiptData
import com.arbdev.sapay.data.model.ReceiptStatus
import java.io.File
import java.io.FileOutputStream

object ReceiptRenderUtil {

    private fun formatCurrency(amount: Double): String = FormatUtil.formatRupiah(amount)

    /**
     * Teks struk WhatsApp dengan status jujur: struk pending tidak pernah
     * mengaku Lunas, dan biaya admin dipisah tegas dari tagihan Starlite.
     */
    fun formatWhatsAppReceiptText(data: ReceiptData): String {
        val status = data.receiptStatus
        val sb = StringBuilder()

        if (data.isCopy) sb.append("*SALINAN*\n")
        sb.append("*${status.titleLabel}*\n")
        sb.append("------------------------------\n")
        sb.append("*${data.storeName}*\n")
        if (data.storeAddress.isNotBlank()) sb.append("${data.storeAddress}\n")
        if (data.storePhone.isNotBlank() && data.storePhone != "-") {
            sb.append("Telp/WA: ${data.storePhone}\n")
        }
        sb.append("------------------------------\n")
        if (data.paymentDate.isNotBlank() && data.paymentDate != "-") {
            sb.append("*Tanggal*     : ${data.paymentDate}\n")
        }
        if (data.trxCode.isNotBlank()) sb.append("*No. Trx*      : ${data.trxCode}\n")
        if (data.paymentMethod.isNotBlank()) sb.append("*Metode*      : ${data.paymentMethod}\n")
        sb.append("*Status*       : *${status.statusLabel}*\n")
        sb.append("------------------------------\n")
        if (data.customerId.isNotBlank()) sb.append("*ID Pelanggan*: `${data.customerId}`\n")
        if (data.customerName.isNotBlank()) sb.append("*Nama*         : *${data.customerName}*\n")
        if (data.packageName.isNotBlank()) sb.append("*Paket*        : ${data.packageName}\n")
        if (data.billingPeriod.isNotBlank() && data.billingPeriod != "-") {
            sb.append("*${data.billingPeriodLabel}*      : ${data.billingPeriod}\n")
        }
        if (status == ReceiptStatus.MENUNGGU && data.paymentCode.isNotBlank()) {
            sb.append("------------------------------\n")
            sb.append("*Kode Bayar*   : `${data.paymentCode}`\n")
            if (data.expiryText.isNotBlank()) {
                sb.append("*Bayar Sebelum*: ${data.expiryText}\n")
            }
        }
        sb.append("------------------------------\n")
        sb.append("*Biaya Paket*  : ${formatCurrency(data.packageAmount)}\n")
        if (data.channelFeeKnown) {
            sb.append("*${data.methodFeeLabel}* : ${formatCurrency(data.channelFee)}\n")
        }
        sb.append("*Total Tagihan Starlite* : *${formatCurrency(data.starliteTotal)}*\n")
        if (data.customAdminFee > 0) {
            sb.append("*Biaya Admin Toko* : ${formatCurrency(data.customAdminFee)} _(di luar tagihan Starlite)_\n")
        }
        sb.append("------------------------------\n")
        sb.append("*TOTAL DIBAYAR*  : *${formatCurrency(data.grandTotal)}*\n")
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n")
        if (data.footerMessage.isNotBlank()) {
            sb.append("_\"${data.footerMessage}\"_\n\n")
        }
        sb.append("_Diterbitkan oleh SaPay - Starlite Indonesia_")

        return sb.toString()
    }

    fun shareReceiptAsText(context: Context, data: ReceiptData) {
        val text = formatWhatsAppReceiptText(data)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(sendIntent)
        } catch (_: Exception) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                },
                "Bagikan Struk"
            )
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    /**
     * Gambar struk WA: kanvas 1080px, padding 64px, desain sama dengan kartu
     * kertas di layar. Semua baris dibungkus dan diukur dulu, lalu bitmap
     * dibuat setinggi total isi + padding — footer tidak pernah kepotong.
     */
    fun renderReceiptBitmap(context: Context, data: ReceiptData, paperWidthMm: Int = 58): Bitmap {
        val width = 1080
        val padding = 64f
        val contentWidth = width - padding * 2
        val status = data.receiptStatus

        val ink = Color.parseColor("#171717")
        val grey = Color.parseColor("#5B6472")
        val blue = Color.parseColor("#084C94")
        val border = Color.parseColor("#E1E6EE")
        val statusColor = when (status) {
            ReceiptStatus.LUNAS -> Color.parseColor("#087A4B")
            ReceiptStatus.MENUNGGU -> Color.parseColor("#8A5200")
            ReceiptStatus.KEDALUWARSA -> Color.parseColor("#C62828")
        }

        fun paint(size: Float, bold: Boolean, color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            this.color = color
        }

        // Bungkus teks per kata memakai ukuran font sebenarnya.
        fun wrapText(text: String, p: Paint, maxWidth: Float): List<String> {
            val out = mutableListOf<String>()
            var current = ""
            for (word in text.trim().split(Regex("\\s+"))) {
                if (word.isEmpty()) continue
                var rest = word
                while (p.measureText(rest) > maxWidth && rest.length > 1) {
                    var cut = rest.length - 1
                    while (cut > 1 && p.measureText(rest.substring(0, cut)) > maxWidth) cut--
                    if (current.isNotEmpty()) { out += current; current = "" }
                    out += rest.substring(0, cut)
                    rest = rest.substring(cut)
                }
                current = when {
                    current.isEmpty() -> rest
                    p.measureText("$current $rest") <= maxWidth -> "$current $rest"
                    else -> { out += current; rest }
                }
            }
            if (current.isNotEmpty()) out += current
            return out
        }

        // Satu blok gambar: tinggi diketahui sebelum bitmap dibuat.
        class Block(val height: Float, val draw: (Canvas, Float) -> Unit)
        val blocks = mutableListOf<Block>()

        fun centered(text: String, size: Float, bold: Boolean, color: Int, lineHeight: Float, spaceAfter: Float = 0f) {
            if (text.isBlank()) return
            val p = paint(size, bold, color)
            val lines = wrapText(text, p, contentWidth)
            blocks += Block(lines.size * lineHeight + spaceAfter) { canvas, top ->
                var y = top
                for (line in lines) {
                    canvas.drawText(line, (width - p.measureText(line)) / 2f, y + size, p)
                    y += lineHeight
                }
            }
        }

        fun divider() {
            blocks += Block(41f) { canvas, top ->
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = border
                    strokeWidth = 2f
                    pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f)
                }
                canvas.drawLine(padding, top + 20f, width - padding, top + 20f, p)
            }
        }

        fun row(label: String, value: String, boldLabel: Boolean = false, boldValue: Boolean = false, valueColor: Int = ink) {
            if (value.isBlank()) return
            val labelPaint = paint(37f, boldLabel, if (boldLabel) ink else grey)
            val valuePaint = paint(37f, boldValue, valueColor)
            val labelWidth = contentWidth * 0.42f
            val valueWidth = contentWidth - labelWidth - 24f
            val labelLines = wrapText(label, labelPaint, labelWidth)
            val valueLines = wrapText(value, valuePaint, valueWidth)
            val count = maxOf(labelLines.size, valueLines.size)
            blocks += Block(count * 52f) { canvas, top ->
                var y = top
                for (i in 0 until count) {
                    if (i < labelLines.size) {
                        canvas.drawText(labelLines[i], padding, y + 37f, labelPaint)
                    }
                    if (i < valueLines.size) {
                        val line = valueLines[i]
                        canvas.drawText(line, width - padding - valuePaint.measureText(line), y + 37f, valuePaint)
                    }
                    y += 52f
                }
            }
        }

        var logoBitmap: Bitmap? = null
        if (!data.storeLogoPath.isNullOrBlank()) {
            try {
                val file = File(data.storeLogoPath)
                logoBitmap = if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    val uri = Uri.parse(data.storeLogoPath)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
            } catch (_: Exception) {
                logoBitmap = null
            }
        }
        if (logoBitmap != null) {
            val logo = logoBitmap
            val maxSide = 150f
            val scale = minOf(maxSide / logo.width, maxSide / logo.height, 1f)
            val logoW = (logo.width * scale).coerceAtLeast(1f)
            val logoH = (logo.height * scale).coerceAtLeast(1f)
            blocks += Block(logoH + 20f) { canvas, top ->
                val dest = android.graphics.RectF(
                    (width - logoW) / 2f, top, (width + logoW) / 2f, top + logoH
                )
                canvas.drawBitmap(logo, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            }
        }

        if (data.isCopy) centered("SALINAN", 32f, true, grey, 44f, 6f)
        centered(data.storeName, 50f, true, ink, 62f, 4f)
        centered(data.storeAddress, 36f, false, grey, 48f)
        if (data.storePhone.isNotBlank() && data.storePhone != "-") {
            centered("Telp: ${data.storePhone}", 36f, false, grey, 48f)
        }
        divider()
        centered(status.titleLabel, 32f, true, blue, 44f)
        divider()
        if (data.paymentDate.isNotBlank() && data.paymentDate != "-") row("Waktu", data.paymentDate)
        row("No. Transaksi", data.trxCode)
        row("Metode", data.paymentMethod)
        row("Status", status.statusLabel, boldValue = true, valueColor = statusColor)
        divider()
        row("ID Pelanggan", data.customerId)
        row("Nama", data.customerName)
        row("Paket", data.packageName)
        if (data.billingPeriod.isNotBlank() && data.billingPeriod != "-") {
            row(data.billingPeriodLabel, data.billingPeriod)
        }
        if (status == ReceiptStatus.MENUNGGU && data.paymentCode.isNotBlank()) {
            divider()
            row("Kode Bayar", data.paymentCode, boldValue = true)
            row("Bayar Sebelum", data.expiryText)
        }
        divider()
        row("Biaya Paket", formatCurrency(data.packageAmount))
        if (data.channelFeeKnown) row(data.methodFeeLabel, formatCurrency(data.channelFee))
        row(
            "Total Tagihan Starlite",
            formatCurrency(data.starliteTotal),
            boldLabel = true,
            boldValue = true
        )
        if (data.customAdminFee > 0) row("Biaya Admin Toko", formatCurrency(data.customAdminFee))
        divider()

        // Total: label kecil kiri, nominal besar kanan, satu baris.
        blocks += Block(96f) { canvas, top ->
            val labelPaint = paint(32f, true, grey)
            val totalPaint = paint(76f, true, ink)
            val total = formatCurrency(data.grandTotal)
            canvas.drawText("TOTAL DIBAYAR", padding, top + 72f, labelPaint)
            canvas.drawText(
                total,
                width - padding - totalPaint.measureText(total),
                top + 76f,
                totalPaint
            )
        }

        if (data.footerMessage.isNotBlank()) {
            centered(data.footerMessage, 34f, false, grey, 46f, 0f)
        }

        // Tinggi bitmap = padding atas + semua blok + padding bawah.
        val height = (padding + blocks.sumOf { it.height.toDouble() } + padding).toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        var y = padding
        for (block in blocks) {
            block.draw(canvas, y)
            y += block.height
        }
        return bitmap
    }

    fun shareReceiptAsImage(
        context: Context,
        data: ReceiptData,
        paperWidthMm: Int = 58
    ): Result<Unit> {
        return try {
            val bitmap = renderReceiptBitmap(context, data, paperWidthMm)
            val safeCode = data.trxCode.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                .ifBlank { "wifi" }
            val cacheFile = File(context.cacheDir, "struk_$safeCode.png")
            FileOutputStream(cacheFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                cacheFile
            )
            val caption = "${data.receiptStatus.titleLabel} WiFi Starlite - " +
                "${data.customerName} (${data.customerId}) - ${data.receiptStatus.statusLabel}"
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.whatsapp")
            }
            try {
                context.startActivity(shareIntent)
            } catch (_: Exception) {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, caption)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    "Bagikan Gambar Struk"
                )
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception("Gagal membagikan gambar struk: ${e.message}", e))
        }
    }
}
