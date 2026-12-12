package com.arbdev.sapay.data.model

import kotlinx.serialization.Serializable

/** Status jujur struk, tampil sebagai baris biasa di bawah Metode. */
enum class ReceiptStatus {
    LUNAS, MENUNGGU, KEDALUWARSA;

    val statusLabel: String
        get() = when (this) {
            LUNAS -> "Lunas"
            MENUNGGU -> "Belum Lunas"
            KEDALUWARSA -> "Kedaluwarsa"
        }

    val titleLabel: String
        get() = when (this) {
            LUNAS -> "BUKTI PEMBAYARAN"
            MENUNGGU -> "BUKTI PEMBUATAN PEMBAYARAN"
            KEDALUWARSA -> "BUKTI PEMBAYARAN"
        }

    companion object {
        fun fromRaw(raw: String?): ReceiptStatus {
            val s = raw?.trim()?.uppercase() ?: return MENUNGGU
            return when {
                s == "LUNAS" || s == "SETTLE" || s == "SETTLED" || s == "SUCCESS" ||
                    s == "PAID" || s == "SUCCEEDED" -> LUNAS
                s.contains("KEDALUWARSA") || s.contains("EXPIRE") || s.contains("CANCEL") ||
                    s.contains("FAIL") || s.contains("DENY") -> KEDALUWARSA
                else -> MENUNGGU
            }
        }
    }
}

@Serializable
data class ReceiptData(
    val storeName: String = "SaPay",
    val storeAddress: String = "Layanan Pembayaran WiFi Starlite",
    val storePhone: String = "-",
    val storeLogoPath: String? = null,
    val trxCode: String = "",
    val paymentDate: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val packageName: String = "",
    val billingPeriod: String = "",
    val billingPeriodLabel: String = "Periode",
    val packageAmount: Double = 0.0,
    val channelFee: Double = 0.0,
    /** False bila fee metode tidak diketahui (struk riwayat): baris fee disembunyikan. */
    val channelFeeKnown: Boolean = true,
    val customAdminFee: Double = 2500.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = "",
    val status: String = "MENUNGGU",
    val paymentCode: String = "",
    val expiryText: String = "",
    val isCopy: Boolean = false,
    val footerMessage: String = "Terima kasih atas pembayaran Anda. Simpan struk ini sebagai bukti pembayaran yang sah."
) {
    val receiptStatus: ReceiptStatus
        get() = ReceiptStatus.fromRaw(status)

    /** Yang dibayar ke Starlite: paket + biaya saluran, tanpa biaya admin. */
    val starliteTotal: Double
        get() = packageAmount + channelFee

    val grandTotal: Double
        get() = starliteTotal + customAdminFee

    /** Label fee sesuai metode terpilih, mis. "Biaya Admin QRIS". */
    val methodFeeLabel: String
        get() {
            val method = paymentMethod.trim().replace('_', ' ').replace(Regex("\\s+"), " ")
            return if (method.isBlank()) "Biaya Admin Metode" else "Biaya Admin $method"
        }
}

data class StoreConfig(
    val storeName: String = "SaPay",
    val storeAddress: String = "Layanan Pembayaran WiFi Starlite",
    val storePhone: String = "-",
    val storeFooter: String = "Terima kasih atas pembayaran Anda. Simpan struk ini sebagai bukti pembayaran yang sah.",
    val customAdminFee: Double = 2500.0,
    val storeLogoUri: String? = null,
    val printerMac: String? = null,
    val printerName: String? = null,
    val paperWidthMm: Int = 58
) {
    /** Kolom karakter monospace: 58mm = 32, 80mm = 48. */
    val paperColumns: Int
        get() = if (paperWidthMm >= 80) 48 else 32

    val logoMaxWidthPx: Int
        get() = if (paperWidthMm >= 80) 576 else 384
}
