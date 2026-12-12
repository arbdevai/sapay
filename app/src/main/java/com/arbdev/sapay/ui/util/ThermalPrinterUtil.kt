package com.arbdev.sapay.ui.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.arbdev.sapay.data.model.ReceiptData
import com.arbdev.sapay.data.model.StoreConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Keadaan akses printer, dibedakan agar pesan ke pengguna jujur. */
sealed interface PrinterAccess {
    data class Ready(val devices: List<BluetoothDevice>) : PrinterAccess
    data object PermissionDenied : PrinterAccess
    data object BluetoothOff : PrinterAccess
    data object NoAdapter : PrinterAccess
    data object NoBondedDevices : PrinterAccess
}

object ThermalPrinterUtil {

    // Standard Serial Port Profile (SPP) UUID untuk Printer Bluetooth
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun columnsFor(paperWidthMm: Int): Int = if (paperWidthMm >= 80) 48 else 32

    fun logoMaxWidthFor(paperWidthMm: Int): Int = if (paperWidthMm >= 80) 576 else 384

    /** Android 12+ mewajibkan izin runtime BLUETOOTH_CONNECT sebelum akses Bluetooth. */
    fun hasBluetoothPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val adapter = adapter(context) ?: return false
        return adapter.isEnabled
    }

    private fun adapter(context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        @Suppress("DEPRECATION")
        return manager?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    /**
     * Keadaan printer saat ini: izin ditolak, Bluetooth mati, belum ada
     * perangkat terpasang (pairing), atau siap dengan daftar printer.
     */
    @SuppressLint("MissingPermission")
    fun printerAccess(context: Context): PrinterAccess {
        if (!hasBluetoothPermission(context)) return PrinterAccess.PermissionDenied
        val adapter = adapter(context) ?: return PrinterAccess.NoAdapter
        if (!adapter.isEnabled) return PrinterAccess.BluetoothOff
        val bonded = try {
            adapter.bondedDevices?.toList() ?: emptyList()
        } catch (_: SecurityException) {
            return PrinterAccess.PermissionDenied
        }
        if (bonded.isEmpty()) return PrinterAccess.NoBondedDevices
        val printers = bonded.filter { device ->
            val deviceClass = device.bluetoothClass?.majorDeviceClass ?: 0
            val name = device.name?.lowercase() ?: ""
            deviceClass == 1536 || deviceClass == 1664 ||
                name.contains("print") || name.contains("pos") ||
                name.contains("thermal") || name.contains("rpp") ||
                name.contains("mpt") || name.contains("bt") ||
                name.contains("58") || name.contains("80")
        }
        return PrinterAccess.Ready(printers.ifEmpty { bonded })
    }

    fun getPairedPrinters(context: Context): List<BluetoothDevice> =
        (printerAccess(context) as? PrinterAccess.Ready)?.devices ?: emptyList()

    /** Printer tersimpan yang masih terpasang (bonded), atau null bila tidak ketemu. */
    @SuppressLint("MissingPermission")
    fun findBondedPrinter(context: Context, macAddress: String?): BluetoothDevice? {
        if (macAddress.isNullOrBlank()) return null
        val access = printerAccess(context) as? PrinterAccess.Ready ?: return null
        return access.devices.firstOrNull { it.address.equals(macAddress, ignoreCase = true) }
    }

    /**
     * Mengirim struk ESC/POS ke printer. Sukses berarti data terkirim ke
     * printer; kertas habis/cover terbuka tidak bisa dideteksi lewat SPP.
     */
    @SuppressLint("MissingPermission")
    suspend fun printReceipt(
        context: Context,
        device: BluetoothDevice,
        data: ReceiptData,
        paperWidthMm: Int = 58
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runPrint(device) { out ->
            writeHeader(out)
            if (!data.storeLogoPath.isNullOrBlank()) {
                val logo = loadLogoBitmap(context, data.storeLogoPath)
                if (logo != null) {
                    setAlign(out, 1)
                    printEscPosBitmap(out, logo, logoMaxWidthFor(paperWidthMm))
                    out.write("\n".toByteArray(StandardCharsets.US_ASCII))
                }
            }
            ReceiptLines.build(data, columnsFor(paperWidthMm)).forEach { line ->
                writeLine(out, line)
            }
            writeFeedAndCut(out)
        }
    }

    /** Halaman uji: membuktikan sambungan, lebar kertas, dan karakter aman. */
    @SuppressLint("MissingPermission")
    suspend fun printTestPage(
        context: Context,
        device: BluetoothDevice,
        config: StoreConfig
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runPrint(device) { out ->
            writeHeader(out)
            val columns = columnsFor(config.paperWidthMm)
            val now = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())
            val lines = mutableListOf<ReceiptLine>()
            lines += ReceiptLines.divider("=", columns)
            lines += ReceiptLine("TES CETAK SAPAY", ReceiptAlign.CENTER, bold = true)
            lines += ReceiptLines.divider("=", columns)
            ReceiptLines.wrap(config.storeName, columns).forEach {
                lines += ReceiptLine(it, ReceiptAlign.CENTER)
            }
            lines += ReceiptLine("Lebar kertas: ${config.paperWidthMm}mm ($columns kolom)", ReceiptAlign.LEFT)
            lines += ReceiptLine("Waktu: $now", ReceiptAlign.LEFT)
            lines += ReceiptLines.divider("-", columns)
            ReceiptLines.wrap(
                "Jika baris ini terbaca penuh sampai tepi kanan kertas, lebar kertas sudah benar. " +
                    "Angka contoh Rp100.000 dan teks ABCDEFGHIJKLMNOPQRSTUVWXYZ 0123456789.",
                columns
            ).forEach { lines += ReceiptLine(it, ReceiptAlign.LEFT) }
            lines += ReceiptLines.divider("=", columns)
            lines.forEach { writeLine(out, it) }
            writeFeedAndCut(out)
        }
    }

    @SuppressLint("MissingPermission")
    private fun runPrint(device: BluetoothDevice, block: (OutputStream) -> Unit): Result<Unit> {
        var socket: BluetoothSocket? = null
        var outputStream: OutputStream? = null
        return try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            outputStream = socket.outputStream
            block(outputStream)
            outputStream.flush()
            Result.success(Unit)
        } catch (e: SecurityException) {
            Result.failure(
                Exception("Izin Bluetooth belum diberikan. Berikan izin Bluetooth untuk SaPay lalu coba lagi.", e)
            )
        } catch (e: Exception) {
            Result.failure(
                Exception(
                    "Gagal terhubung ke printer. Pastikan printer menyala, kertas terisi, " +
                        "dan HP berada dekat printer, lalu coba lagi.",
                    e
                )
            )
        } finally {
            try {
                outputStream?.close()
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun writeHeader(out: OutputStream) {
        out.write(byteArrayOf(0x1B, 0x40)) // ESC @ init
        out.write(byteArrayOf(0x1B, 0x74, 0x00)) // ESC t 0 code table PC437
    }

    private fun writeFeedAndCut(out: OutputStream) {
        out.write(byteArrayOf(0x1B, 0x64, 0x04)) // feed 4 baris
        // GS V B 0: potong sebagian. Printer tanpa auto-cutter mengabaikannya.
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
    }

    private fun writeLine(out: OutputStream, line: ReceiptLine) {
        setAlign(
            out,
            when (line.align) {
                ReceiptAlign.LEFT -> 0
                ReceiptAlign.CENTER -> 1
                ReceiptAlign.RIGHT -> 2
            }
        )
        setBold(out, line.bold)
        setTextSize(out, doubleWidth = line.doubleSize, doubleHeight = line.doubleSize)
        // Teks sudah disanitasi ASCII oleh ReceiptLines; charset eksplisit.
        out.write((line.text + "\n").toByteArray(StandardCharsets.US_ASCII))
        setTextSize(out, doubleWidth = false, doubleHeight = false)
        setBold(out, false)
    }

    private fun setAlign(out: OutputStream, align: Int) {
        out.write(byteArrayOf(0x1B, 0x61, align.toByte()))
    }

    private fun setBold(out: OutputStream, bold: Boolean) {
        out.write(byteArrayOf(0x1B, 0x45, if (bold) 1 else 0))
    }

    private fun setTextSize(out: OutputStream, doubleWidth: Boolean, doubleHeight: Boolean) {
        var n = 0
        if (doubleHeight) n = n or 0x01
        if (doubleWidth) n = n or 0x10
        out.write(byteArrayOf(0x1D, 0x21, n.toByte()))
    }

    private fun loadLogoBitmap(context: Context, path: String): Bitmap? {
        return try {
            val file = File(path)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else {
                val uri = Uri.parse(path)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Bitmap logo menjadi Raster Bit Image ESC/POS (GS v 0). */
    private fun printEscPosBitmap(out: OutputStream, src: Bitmap, maxWidth: Int) {
        val scale = if (src.width > maxWidth) maxWidth.toFloat() / src.width.toFloat() else 1.0f
        val targetW = (src.width * scale).toInt().coerceAtLeast(1)
        val targetH = (src.height * scale).toInt().coerceAtLeast(1)

        val scaled = Bitmap.createScaledBitmap(src, targetW, targetH, true)
        val widthBytes = (targetW + 7) / 8

        out.write(
            byteArrayOf(
                0x1D, 0x76, 0x30, 0x00,
                (widthBytes and 0xFF).toByte(),
                ((widthBytes shr 8) and 0xFF).toByte(),
                (targetH and 0xFF).toByte(),
                ((targetH shr 8) and 0xFF).toByte()
            )
        )

        val data = ByteArray(widthBytes * targetH)
        var offset = 0
        for (y in 0 until targetH) {
            for (xByte in 0 until widthBytes) {
                var byteVal = 0
                for (b in 0 until 8) {
                    val x = xByte * 8 + b
                    if (x < targetW) {
                        val pixel = scaled.getPixel(x, y)
                        val lum = (Color.red(pixel) * 0.299 +
                            Color.green(pixel) * 0.587 +
                            Color.blue(pixel) * 0.114).toInt()
                        if (lum < 160) {
                            byteVal = byteVal or (1 shl (7 - b))
                        }
                    }
                }
                data[offset++] = byteVal.toByte()
            }
        }
        out.write(data)
    }
}
