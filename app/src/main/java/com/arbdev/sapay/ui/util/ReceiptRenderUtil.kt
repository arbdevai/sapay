package com.arbdev.sapay.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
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
     * mengaku LUNAS, dan admin loket dipisah tegas dari tagihan Starlite.
     */
    fun formatWhatsAppReceiptText(data: ReceiptData): String {
        val status = data.receiptStatus
        val sb = StringBuilder()

        if (data.isCopy) sb.append("*SALINAN*\n")
        sb.append("*${status.titleLabel}*\n")
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("*${data.storeName.uppercase()}*\n")
        if (data.storeAddress.isNotBlank()) sb.append("${data.storeAddress}\n")
        if (data.storePhone.isNotBlank() && data.storePhone != "-") {
            sb.append("Telp/WA: ${data.storePhone}\n")
        }
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
        if (data.paymentDate.isNotBlank() && data.paymentDate != "-") {
            sb.append("*Tanggal*     : ${data.paymentDate}\n")
        }
        if (data.trxCode.isNotBlank()) sb.append("*No. Trx*      : ${data.trxCode}\n")
        if (data.paymentMethod.isNotBlank()) sb.append("*Metode*      : ${data.paymentMethod}\n")
        sb.append("*Status*       : *${status.badgeLabel}*\n")
        sb.append("────────────────────────────\n")
        if (data.customerId.isNotBlank()) sb.append("*ID Pelanggan*: `${data.customerId}`\n")
        if (data.customerName.isNotBlank()) sb.append("*Nama*         : *${data.customerName}*\n")
        if (data.packageName.isNotBlank()) sb.append("*Paket WiFi*   : ${data.packageName}\n")
        if (data.billingPeriod.isNotBlank() && data.billingPeriod != "-") {
            sb.append("*${data.billingPeriodLabel}*      : ${data.billingPeriod}\n")
        }
        if (status == ReceiptStatus.MENUNGGU && data.paymentCode.isNotBlank()) {
            sb.append("────────────────────────────\n")
            sb.append("*Kode Bayar*   : `${data.paymentCode}`\n")
            if (data.expiryText.isNotBlank()) {
                sb.append("*Bayar Sebelum*: ${data.expiryText}\n")
            }
        }
        sb.append("────────────────────────────\n")
        sb.append("*Biaya Paket*  : ${formatCurrency(data.packageAmount)}\n")
        if (data.channelFee > 0) {
            sb.append("*Biaya Saluran* : ${formatCurrency(data.channelFee)}\n")
        }
        sb.append("*Total Tagihan Starlite* : *${formatCurrency(data.starliteTotal)}*\n")
        if (data.customAdminFee > 0) {
            sb.append("*Admin Loket*   : ${formatCurrency(data.customAdminFee)} _(di luar tagihan Starlite)_\n")
        }
        sb.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n")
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
     * Gambar struk dirender dari baris monospace yang sama dengan pratinjau
     * dan cetakan thermal, jadi isi dan statusnya selalu konsisten.
     */
    fun renderReceiptBitmap(context: Context, data: ReceiptData, paperWidthMm: Int = 58): Bitmap {
        val columns = ThermalPrinterUtil.columnsFor(paperWidthMm)
        val lines = ReceiptLines.build(data, columns)
        val width = 640
        val margin = 36f
        val charWidth = (width - margin * 2) / columns
        // Lebar karakter monospace kira-kira 0,6 x ukuran font.
        val baseTextSize = charWidth / 0.6f
        val lineHeight = baseTextSize * 1.45f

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

        val logoHeight = if (logoBitmap != null) 120f else 0f
        val height = (logoHeight + lines.size * lineHeight + 72f).toInt().coerceAtLeast(320)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var y = 40f
        if (logoBitmap != null) {
            val maxLogoSize = 100
            val aspect = logoBitmap.width.toFloat() / logoBitmap.height.toFloat().coerceAtLeast(1f)
            val logoW = if (aspect >= 1) maxLogoSize else (maxLogoSize * aspect).toInt().coerceAtLeast(1)
            val logoH = if (aspect >= 1) (maxLogoSize / aspect).toInt().coerceAtLeast(1) else maxLogoSize
            val logoLeft = (width - logoW) / 2
            val src = Rect(0, 0, logoBitmap.width, logoBitmap.height)
            val dest = Rect(logoLeft, y.toInt(), logoLeft + logoW, (y + logoH).toInt())
            canvas.drawBitmap(logoBitmap, src, dest, null)
            y += logoH + 20f
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#171717")
            typeface = Typeface.MONOSPACE
        }
        val statusColor = when (data.receiptStatus) {
            ReceiptStatus.LUNAS -> Color.parseColor("#087A4B")
            ReceiptStatus.MENUNGGU -> Color.parseColor("#8A5200")
            ReceiptStatus.KEDALUWARSA -> Color.parseColor("#C62828")
        }

        for (line in lines) {
            val isStamp = line.text.startsWith("***")
            val isTitle = line.text == data.receiptStatus.titleLabel
            paint.textSize = if (line.doubleSize) baseTextSize * 1.7f else baseTextSize
            paint.typeface = Typeface.create(
                Typeface.MONOSPACE,
                if (line.bold) Typeface.BOLD else Typeface.NORMAL
            )
            paint.color = when {
                isStamp -> statusColor
                isTitle -> Color.parseColor("#084C94")
                else -> Color.parseColor("#171717")
            }
            paint.textAlign = when (line.align) {
                ReceiptAlign.LEFT -> Paint.Align.LEFT
                ReceiptAlign.CENTER -> Paint.Align.CENTER
                ReceiptAlign.RIGHT -> Paint.Align.RIGHT
            }
            val x = when (line.align) {
                ReceiptAlign.LEFT -> margin
                ReceiptAlign.CENTER -> width / 2f
                ReceiptAlign.RIGHT -> width - margin
            }
            if (line.text.isNotBlank()) {
                canvas.drawText(line.text, x, y + paint.textSize, paint)
            }
            y += if (line.doubleSize) lineHeight * 1.7f else lineHeight
        }

        val finalHeight = (y + 24f).toInt().coerceIn(1, height)
        return Bitmap.createBitmap(bitmap, 0, 0, width, finalHeight)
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
                "${data.customerName} (${data.customerId}) - ${data.receiptStatus.badgeLabel}"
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
