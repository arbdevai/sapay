package com.arbdev.sapay.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arbdev.sapay.ui.theme.OnAccentOrangeLight
import com.arbdev.sapay.ui.theme.TextPrimary
import com.arbdev.sapay.ui.theme.TextSecondary
import com.arbdev.sapay.ui.util.PaymentTimeUtil
import kotlinx.coroutines.delay

/**
 * Batas waktu pembayaran dari server + hitung mundur hidup.
 * Bila server tidak mengirim expiry, tidak ada jam yang dikarang:
 * tampil waktu dibuat (bila ada) dan keterangan ketentuan gateway.
 */
@Composable
fun PaymentExpiryInfo(
    expiryMillis: Long?,
    createdMillis: Long?,
    paymentMethod: String?,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(expiryMillis) {
        if (expiryMillis == null) return@LaunchedEffect
        while (true) {
            now = System.currentTimeMillis()
            val remaining = expiryMillis - now
            if (remaining <= 0L) break
            // Detik-an hanya saat mendekati batas, selain itu per 30 detik.
            delay(if (remaining <= 60L * 60 * 1000) 1000L else 30_000L)
        }
    }

    Column(modifier = modifier) {
        when {
            expiryMillis != null && expiryMillis > now -> {
                val remaining = expiryMillis - now
                val urgent = remaining <= 60L * 60 * 1000
                Text(
                    text = "Bayar sebelum ${PaymentTimeUtil.formatWib(expiryMillis)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (urgent) OnAccentOrangeLight else TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Sisa waktu ${PaymentTimeUtil.formatRemaining(remaining)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (urgent) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (urgent) OnAccentOrangeLight else TextSecondary
                )
            }
            expiryMillis != null -> {
                Text(
                    text = "Batas waktu pembayaran sudah lewat (${PaymentTimeUtil.formatWib(expiryMillis)}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            createdMillis != null && createdMillis > 0L -> {
                Text(
                    text = "Transaksi dibuat ${PaymentTimeUtil.formatWib(createdMillis)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = gatewayNote(paymentMethod),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            else -> {
                Text(
                    text = gatewayNote(paymentMethod),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

private fun gatewayNote(paymentMethod: String?): String {
    return if (paymentMethod?.contains("QRIS", ignoreCase = true) == true) {
        "Batas waktu mengikuti ketentuan gateway pembayaran (QRIS dinamis Xendit maks. 48 jam sejak dibuat)."
    } else {
        "Batas waktu mengikuti ketentuan gateway pembayaran."
    }
}
