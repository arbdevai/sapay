package com.arbdev.sapay.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.arbdev.sapay.ui.components.PaymentExpiryInfo
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.util.FormatUtil
import com.arbdev.sapay.ui.viewmodel.BillingUiState
import com.arbdev.sapay.ui.viewmodel.isExpiredStatus
import com.arbdev.sapay.ui.viewmodel.isSettledStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransactionScreen(
    state: BillingUiState,
    onContinuePayment: () -> Unit,
    onCheckStatus: () -> Unit,
    onCreateNewPayment: () -> Unit,
    onGoCheckBill: () -> Unit,
    onPrintReceipt: () -> Unit,
    onRefresh: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit
) {
    val payment = state.currentPayment
    val pending = state.pendingLocal
    val settled = state.isPaymentSuccess || isSettledStatus(payment?.paymentStatus)
    val expired = !settled &&
        (isExpiredStatus(payment?.paymentStatus) || state.isLocallyExpired)
    val hasPending = !settled && !expired &&
        ((payment != null && !payment.trxCode.isNullOrBlank()) || pending != null)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Transaksi",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Pembayaran terakhir Anda tersimpan di sini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Muat ulang transaksi",
                    tint = PrimaryBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            state.isLoadingTransaction && payment == null && pending == null -> {
                // Skeleton sederhana, bukan spinner layar penuh
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (it == 0) 120.dp else 56.dp)
                            .background(BorderColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            settled && (payment != null || pending != null) -> {
                StatusCard(
                    badge = "LUNAS",
                    badgeBg = SuccessGreenLight,
                    badgeFg = SuccessGreen,
                    amount = payment?.grandTotal ?: pending?.amount ?: 0.0,
                    method = payment?.paymentMethod ?: pending?.paymentMethod ?: "-",
                    trxCode = payment?.trxCode ?: pending?.trxCode ?: "-"
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onPrintReceipt,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cetak Nota", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onGoCheckBill,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Cek Tagihan", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                }
            }

            expired && (payment != null || pending != null) -> {
                StatusCard(
                    badge = "KEDALUWARSA",
                    badgeBg = ErrorRedLight,
                    badgeFg = ErrorRed,
                    amount = payment?.grandTotal ?: pending?.amount ?: 0.0,
                    method = payment?.paymentMethod ?: pending?.paymentMethod ?: "-",
                    trxCode = payment?.trxCode ?: pending?.trxCode ?: "-",
                    expiryMillis = state.paymentExpiryMillis,
                    createdMillis = state.paymentCreatedMillis
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Kode pembayaran lama sudah tidak berlaku. Buat pembayaran baru untuk melanjutkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onCreateNewPayment,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Buat Pembayaran Baru", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }

            hasPending -> {
                StatusCard(
                    badge = "MENUNGGU PEMBAYARAN",
                    badgeBg = AccentOrangeLight,
                    badgeFg = OnAccentOrangeLight,
                    amount = payment?.grandTotal ?: pending?.amount ?: 0.0,
                    method = payment?.paymentMethod?.ifBlank { null } ?: pending?.paymentMethod?.ifBlank { null } ?: "-",
                    trxCode = payment?.trxCode ?: pending?.trxCode ?: "-",
                    savedAtMillis = pending?.savedAtMillis ?: 0L,
                    expiryMillis = state.paymentExpiryMillis,
                    createdMillis = state.paymentCreatedMillis
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onContinuePayment,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Lanjut Bayar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onCheckStatus,
                    enabled = !state.isCheckingStatus,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    if (state.isCheckingStatus) {
                        CircularProgressIndicator(
                            color = PrimaryBlue,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Cek Status", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Lanjut Bayar memakai kode yang sama, tidak membuat transaksi baru.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            else -> {
                EmptyTransactionCard(
                    state = state,
                    onGoCheckBill = onGoCheckBill,
                    onQueryChanged = onQueryChanged,
                    onSubmitQuery = onSubmitQuery
                )
            }
        }
    }
}

@Composable
private fun StatusCard(
    badge: String,
    badgeBg: androidx.compose.ui.graphics.Color,
    badgeFg: androidx.compose.ui.graphics.Color,
    amount: Double,
    method: String,
    trxCode: String,
    savedAtMillis: Long = 0L,
    expiryMillis: Long? = null,
    createdMillis: Long? = null
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = FormatUtil.formatRupiah(amount),
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = BorderColor)
            DetailItem(label = "Metode", value = method)
            DetailItem(label = "Kode Transaksi", value = trxCode)
            if (savedAtMillis > 0L && createdMillis == null) {
                val formatted = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
                    .format(Date(savedAtMillis))
                DetailItem(label = "Dibuat", value = formatted)
            }
            if (badge != "LUNAS") {
                Spacer(modifier = Modifier.height(8.dp))
                PaymentExpiryInfo(
                    expiryMillis = expiryMillis,
                    createdMillis = createdMillis,
                    paymentMethod = method
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmptyTransactionCard(
    state: BillingUiState,
    onGoCheckBill: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onSubmitQuery: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.ReceiptLong,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Belum ada transaksi",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pembayaran yang belum selesai akan muncul di sini agar bisa dilanjutkan.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (state.queryInput.isBlank()) {
                OutlinedTextField(
                    value = state.queryInput,
                    onValueChange = onQueryChanged,
                    placeholder = { Text("08xxxxxxxxxx", maxLines = 1) },
                    label = { Text("Nomor Pelanggan / HP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            onSubmitQuery()
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryBlue,
                        unfocusedBorderColor = BorderColor,
                        focusedContainerColor = CardSurface,
                        unfocusedContainerColor = CardSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Button(
                onClick = {
                    if (state.queryInput.isBlank()) onGoCheckBill() else onSubmitQuery()
                },
                enabled = !state.isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Cek Tagihan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}
