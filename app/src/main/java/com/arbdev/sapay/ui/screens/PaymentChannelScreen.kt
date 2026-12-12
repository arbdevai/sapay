package com.arbdev.sapay.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arbdev.sapay.data.model.PaymentChannelGroup
import com.arbdev.sapay.data.model.PaymentChannelItem
import com.arbdev.sapay.ui.components.PaymentExpiryInfo
import com.arbdev.sapay.ui.components.PaymentSteps
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.util.FormatUtil
import com.arbdev.sapay.ui.viewmodel.BillingUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentChannelScreen(
    state: BillingUiState,
    onBackClick: () -> Unit,
    onSelectChannel: (PaymentChannelItem) -> Unit,
    onConfirmPayment: () -> Unit,
    onRetry: () -> Unit = {}
) {
    BackHandler(onBack = onBackClick)
    val pendingBlocked = state.pendingBlocksCustomer(state.customerInfo)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Metode Pembayaran",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrimaryBlue
                )
            )
        },
        bottomBar = {
            Surface(
                color = CardSurface,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Button(
                        onClick = onConfirmPayment,
                        enabled = if (pendingBlocked) !state.isLoading
                            else state.selectedChannel != null && !state.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            val base = state.selectedPackage?.price
                                ?: state.customerInfo?.regionalPackage?.price
                                ?: state.customerInfo?.activeRegionalPackage?.price ?: 0.0
                            val total = base + (state.selectedChannel?.let { channelFeeAmount(it, base) } ?: 0.0)
                            Text(
                                text = when {
                                    pendingBlocked -> "Lihat Transaksi Berjalan"
                                    state.selectedChannel != null ->
                                        "Lanjut Bayar · ${FormatUtil.formatRupiah(total)}"
                                    else -> "Pilih Metode Pembayaran"
                                },
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundLight)
                .padding(paddingValues)
        ) {
            if (state.isLoading && state.paymentChannels.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(BorderColor.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        )
                    }
                }
            } else if (state.paymentChannels.isEmpty() && !state.errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = ErrorRed,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Gagal Memuat Metode Pembayaran",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = onRetry,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Coba Muat Ulang", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    item {
                        PaymentSteps(currentStep = 2)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Pilih Metode Pembayaran",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Biaya admin dan total akhir terlihat di setiap metode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        if (pendingBlocked) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = AccentOrangeLight),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Pembayaran sebelumnya masih aktif",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Pembayaran baru tidak bisa dibuat agar tidak terjadi pembayaran ganda. Selesaikan kode yang berjalan atau tunggu kedaluwarsa.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    PaymentExpiryInfo(
                                        expiryMillis = state.paymentExpiryMillis,
                                        createdMillis = state.paymentCreatedMillis,
                                        paymentMethod = state.currentPayment?.paymentMethod
                                            ?: state.pendingLocal?.paymentMethod
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    items(state.paymentChannels) { group ->
                        if (group.paymentChannels.isNotEmpty()) {
                            PaymentGroupSection(
                                group = group,
                                selectedChannelId = state.selectedChannel?.id,
                                onSelectChannel = onSelectChannel,
                                baseAmount = state.selectedPackage?.price
                                    ?: state.customerInfo?.regionalPackage?.price
                                    ?: state.customerInfo?.activeRegionalPackage?.price ?: 0.0
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

fun channelFeeAmount(channel: PaymentChannelItem, baseAmount: Double): Double {
    val flat = channel.feeFlat?.replace(",", "")?.toDoubleOrNull() ?: 0.0
    if (flat > 0.0) return flat
    val percent = channel.feePercent?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
    if (percent > 0.0 && baseAmount > 0.0) return baseAmount * percent / 100.0
    return 0.0
}

@Composable
fun PaymentGroupSection(
    group: PaymentChannelGroup,
    selectedChannelId: String?,
    onSelectChannel: (PaymentChannelItem) -> Unit,
    baseAmount: Double = 0.0
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val icon = when {
                    group.name?.contains("QRIS", ignoreCase = true) == true -> Icons.Default.QrCode
                    group.name?.contains("Virtual", ignoreCase = true) == true -> Icons.Default.AccountBalance
                    group.name?.contains("Outlet", ignoreCase = true) == true -> Icons.Default.Store
                    else -> Icons.Default.CreditCard
                }

                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = group.name ?: "Metode Lain",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            group.paymentChannels.forEach { channel ->
                val isSelected = channel.id == selectedChannelId

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) PrimaryBlueLight else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) PrimaryBlue else BorderColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectChannel(channel) }
                        .heightIn(min = 60.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSelectChannel(channel) },
                        colors = RadioButtonDefaults.colors(selectedColor = PrimaryBlue)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )

                        val fee = channelFeeAmount(channel, baseAmount)
                        val feeText = if (fee > 0.0) {
                            "Biaya admin ${FormatUtil.formatRupiah(fee)}"
                        } else {
                            "Tanpa biaya admin"
                        }

                        Text(
                            text = feeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (fee > 0.0) TextSecondary else SuccessGreen
                        )
                    }

                    if (baseAmount > 0.0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = FormatUtil.formatRupiah(baseAmount + channelFeeAmount(channel, baseAmount)),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
