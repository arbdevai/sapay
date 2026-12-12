package com.arbdev.sapay.data.model

import kotlinx.serialization.Serializable

/** Status jujur struk. Cap di kertas/WA mengikuti ini, tidak pernah ditulis mati. */
enum class ReceiptStatus {
    LUNAS, MENUNGGU, KEDALUWARSA;

    val badgeLabel: String
        get() = when (this) {
            LUNAS -> "LUNAS"
            MENUNGGU -> "MENUNGGU PEMBAYARAN"
            KEDALUWARSA -> "KEDALUWARSA"
        }

    val stampLabel: String
        get() = when (this) {
            LUNAS -> "*** L U N A S ***"
            MENUNGGU -> "*** BELUM LUNAS ***"
            KEDALUWARSA -> "*** KEDALUWARSA ***"
        }

    val titleLabel: String
        get() = when (this) {
            LUNAS -> "BUKTI PEMBAYARAN WIFI"
            MENUNGGU -> "BUKTI PEMBUATAN PEMBAYARAN"
            KEDALUWARSA -> "BUKTI PEMBAYARAN WIFI"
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
    val storeName: String = "SaPay / Starlite Outlet",
    val storeAddress: String = "Layanan Pembayaran Resmi",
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

    /** Yang dibayar ke Starlite: paket + biaya saluran, tanpa admin loket. */
    val starliteTotal: Double
        get() = packageAmount + channelFee

    val grandTotal: Double
        get() = starliteTotal + customAdminFee
}

data class StoreConfig(
    val storeName: String = "SaPay / Starlite Outlet",
    val storeAddress: String = "Layanan Pembayaran Resmi",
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
