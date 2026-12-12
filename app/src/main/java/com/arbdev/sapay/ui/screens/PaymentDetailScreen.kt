package com.arbdev.sapay.ui.screens

import com.arbdev.sapay.ui.util.FormatUtil

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arbdev.sapay.data.model.ReceiptData
import com.arbdev.sapay.data.model.StoreConfig
import com.arbdev.sapay.ui.components.NotificationType
import com.arbdev.sapay.ui.components.PaymentExpiryInfo
import com.arbdev.sapay.ui.components.PaymentSteps
import com.arbdev.sapay.ui.components.ReceiptPreviewModal
import com.arbdev.sapay.ui.theme.*
import com.arbdev.sapay.ui.util.QrisDownloadUtil
import com.arbdev.sapay.ui.util.PaymentTimeUtil
import com.arbdev.sapay.ui.util.QrCodeGenerator
import com.arbdev.sapay.ui.viewmodel.BillingUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentDetailScreen(
    state: BillingUiState,
    onBackClick: () -> Unit,
    onCheckStatus: (String) -> Unit,
    onSaveStoreConfig: (StoreConfig) -> Unit = {},
    onShowNotification: (String, NotificationType) -> Unit = { _, _ -> },
    onCreateNewPayment: () -> Unit = {},
    onRefresh: () -> Unit = {}
) {
    BackHandler(onBack = onBackClick)
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val payment = state.currentPayment
    var showReceiptModal by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Instruksi Pembayaran",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrimaryBlue
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundLight)
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(16.dp)
        ) {
            if (payment == null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Data pembayaran belum termuat",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Transaksi Anda tetap tersimpan di tab Transaksi. Coba muat ulang.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("Muat Ulang", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                return@Scaffold
            }

            PaymentSteps(currentStep = 3)
            Spacer(modifier = Modifier.height(12.dp))

            // Total Amount Card
            val settledNow = state.isPaymentSuccess ||
                com.arbdev.sapay.ui.viewmodel.isSettledStatus(payment.paymentStatus)
            val expiredNow = !settledNow &&
                (com.arbdev.sapay.ui.viewmodel.isExpiredStatus(payment.paymentStatus) ||
                    state.isLocallyExpired)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, BorderColor, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            settledNow -> SuccessGreenLight
                            expiredNow -> ErrorRedLight
                            else -> AccentOrangeLight
                        }
                    ) {
                        Text(
                            text = when {
                                settledNow -> "LUNAS"
                                expiredNow -> "KEDALUWARSA"
                                else -> "MENUNGGU PEMBAYARAN"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                settledNow -> SuccessGreen
                                expiredNow -> ErrorRed
                                else -> OnAccentOrangeLight
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Total Pembayaran",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FormatUtil.formatRupiah(payment.grandTotal ?: 0.0),
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary
                    )
                    if (!payment.paymentMethod.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = payment.paymentMethod,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (!payment.trxCode.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Kode Transaksi: ${payment.trxCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (!settledNow) {
                        Spacer(modifier = Modifier.height(12.dp))
                        PaymentExpiryInfo(
                            expiryMillis = state.paymentExpiryMillis,
                            createdMillis = state.paymentCreatedMillis,
                            paymentMethod = payment.paymentMethod
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (expiredNow) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ErrorRedLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Kode pembayaran sudah kedaluwarsa",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Buat pembayaran baru untuk mendapatkan kode yang berlaku.",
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
                }
                return@Column
            }

            // Success Card if paid
            if (settledNow) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SuccessGreenLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SuccessGreen.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Pembayaran Berhasil!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tagihan WiFi Anda telah lunas dan layanan internet aktif normal.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = TextPrimary
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { showReceiptModal = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cetak Nota / Struk Kasir",
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
                // Jika pembayaran sudah sukses, jangan render petunjuk transfer lagi
                return@Column
            }

            // Method Specific Display
            val isQris = payment.paymentMethod?.contains("QRIS", ignoreCase = true) == true
            val isVa = payment.paymentMethod?.contains("VIRTUAL_ACCOUNT", ignoreCase = true) == true || payment.va?.va != null
            val isOutlet = payment.paymentMethod?.contains("INDOMARET", ignoreCase = true) == true ||
                    payment.paymentMethod?.contains("ALFAMART", ignoreCase = true) == true

            if (isQris) {
                val qrisPayload = payment.paymentNumber
                    ?: payment.paymentPayload?.actions?.firstOrNull()?.value
                    ?: ""

                QrisPaymentCard(
                    qrisPayload = qrisPayload,
                    customerName = state.customerInfo?.name ?: "",
                    customerId = state.customerInfo?.customerId ?: state.queryInput,
                    amount = payment.grandTotal ?: 0.0,
                    trxCode = payment.trxCode ?: "",
                    onShowNotification = onShowNotification
                )
            } else if (isVa) {
                val vaNumber = payment.va?.va ?: payment.paymentNumber ?: ""
                VaPaymentCard(
                    bankName = payment.paymentMethod ?: "Virtual Account",
                    vaNumber = vaNumber,
                    context = context
                )
            } else if (isOutlet) {
                val code = payment.paymentCode ?: payment.paymentNumber ?: ""
                OutletPaymentCard(
                    storeName = payment.paymentMethod ?: "Minimarket",
                    paymentCode = code,
                    context = context
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Check Status Button
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Status Pembayaran",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Setelah mentransfer, klik tombol di bawah untuk verifikasi status secara otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    if (!state.statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val code = payment.trxCode ?: ""
                            if (code.isNotBlank()) {
                                onCheckStatus(code)
                            }
                        },
                        enabled = !state.isCheckingStatus,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (state.isCheckingStatus) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cek Status Pembayaran",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Tombol Pratinjau Nota untuk Kasir
                    OutlinedButton(
                        onClick = { showReceiptModal = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pratinjau & Cetak Nota Kasir",
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryBlue
                        )
                    }
                }
            }
        }
    }

    if (showReceiptModal && payment != null) {
        val todayStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())
        val pkg = state.selectedPackage ?: state.customerInfo?.activeRegionalPackage ?: state.customerInfo?.regionalPackage
        val packageName = pkg?.packageInfo?.name ?: pkg?.name
            ?: state.customerInfo?.packageDisplayName ?: ""
        val packagePrice = pkg?.price ?: payment.grandTotal ?: 0.0
        val channelFee = ((payment.grandTotal ?: 0.0) - packagePrice).coerceAtLeast(0.0)
        val billingPeriod = state.customerInfo?.activePackageExpireDate ?: ""
        val customAdminFee = state.storeConfig.customAdminFee
        val totalAmount = (payment.grandTotal ?: packagePrice) + customAdminFee
        val settledReceipt = state.isPaymentSuccess ||
            com.arbdev.sapay.ui.viewmodel.isSettledStatus(payment.paymentStatus)
        val expiredReceipt = !settledReceipt &&
            (com.arbdev.sapay.ui.viewmodel.isExpiredStatus(payment.paymentStatus) ||
                state.isLocallyExpired)
        // Kode bayar untuk struk pending: VA/gerai saja. Payload QRIS tidak
        // dicetak sebagai teks karena sangat panjang dan bukan kode ketik.
        val receiptPaymentCode = payment.paymentCode
            ?: payment.va?.va
            ?: if (payment.paymentMethod?.contains("INDOMARET", ignoreCase = true) == true ||
                payment.paymentMethod?.contains("ALFAMART", ignoreCase = true) == true
            ) {
                payment.paymentNumber ?: ""
            } else {
                ""
            }

        ReceiptPreviewModal(
            receiptData = ReceiptData(
                storeName = state.storeConfig.storeName,
                storeAddress = state.storeConfig.storeAddress,
                storePhone = state.storeConfig.storePhone,
                storeLogoPath = state.storeConfig.storeLogoUri,
                trxCode = payment.trxCode ?: "",
                paymentDate = todayStr,
                customerId = state.customerInfo?.customerId ?: state.queryInput,
                customerName = state.customerInfo?.name ?: "",
                packageName = packageName,
                billingPeriod = billingPeriod,
                billingPeriodLabel = "Jatuh Tempo",
                packageAmount = packagePrice,
                channelFee = channelFee,
                customAdminFee = customAdminFee,
                totalAmount = totalAmount,
                paymentMethod = payment.paymentMethod ?: "",
                status = when {
                    settledReceipt -> "LUNAS"
                    expiredReceipt -> "KEDALUWARSA"
                    else -> "MENUNGGU"
                },
                paymentCode = receiptPaymentCode,
                expiryText = state.paymentExpiryMillis?.let { PaymentTimeUtil.formatWib(it) } ?: "",
                footerMessage = state.storeConfig.storeFooter
            ),
            storeConfig = state.storeConfig,
            onDismiss = { showReceiptModal = false },
            onSaveStoreConfig = onSaveStoreConfig,
            onShowNotification = onShowNotification
        )
    }
}

@Composable
fun QrisPaymentCard(
    qrisPayload: String,
    customerName: String = "",
    customerId: String = "",
    amount: Double = 0.0,
    trxCode: String = "",
    onShowNotification: (String, NotificationType) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Scan QRIS Starlite",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlueDark
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Bisa di-scan dari semua m-Banking & E-Wallet",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(16.dp))

            val bitmap = remember(qrisPayload) {
                if (qrisPayload.isNotBlank()) {
                    QrCodeGenerator.generateQrBitmap(qrisPayload, 600)
                } else null
            }

            if (bitmap != null) {
                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "QRIS Code",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tombol Unduh & Bagikan QRIS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val poster = QrisDownloadUtil.createQrisPosterBitmap(
                                qrBitmap = bitmap,
                                customerName = customerName,
                                customerId = customerId,
                                amount = amount,
                                trxCode = trxCode
                            )
                            val saveResult = QrisDownloadUtil.saveQrisToGallery(context, poster, trxCode)
                            if (saveResult.isSuccess) {
                                onShowNotification("Gambar QRIS berhasil disimpan ke Galeri!", NotificationType.SUCCESS)
                            } else {
                                onShowNotification(
                                    saveResult.exceptionOrNull()?.message ?: "Gagal menyimpan QRIS",
                                    NotificationType.ERROR
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Unduh QRIS",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryBlue
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            val poster = QrisDownloadUtil.createQrisPosterBitmap(
                                qrBitmap = bitmap,
                                customerName = customerName,
                                customerId = customerId,
                                amount = amount,
                                trxCode = trxCode
                            )
                            val caption = "Kode QRIS Pembayaran WiFi Starlite\nAtas Nama: $customerName ($customerId)\nTotal Tagihan: ${FormatUtil.formatRupiah(amount)}"
                            val shareResult = QrisDownloadUtil.shareQrisImage(context, poster, caption)
                            if (!shareResult.isSuccess) {
                                onShowNotification(
                                    shareResult.exceptionOrNull()?.message ?: "Gagal membagikan QRIS",
                                    NotificationType.ERROR
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kirim ke WA",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(BorderColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Memuat QRIS...", color = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Dukungan: BCA, Mandiri Livin, BRImo, BNI, GoPay, OVO, Dana, ShopeePay, LinkAja",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun VaPaymentCard(bankName: String, vaNumber: String, context: Context) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Nomor Virtual Account",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = bankName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlueDark
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PrimaryBlueLight)
                    .border(1.dp, PrimaryBlue.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (vaNumber.isNotBlank()) vaNumber else "-",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )

                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("VA Number", vaNumber))
                            Toast.makeText(context, "Nomor VA berhasil disalin!", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Salin Nomor VA",
                            tint = PrimaryBlue
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Transfer tepat sesuai nominal tagihan melalui ATM, Mobile Banking, atau Internet Banking ke nomor Virtual Account di atas.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}

@Composable
fun OutletPaymentCard(storeName: String, paymentCode: String, context: Context) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Kode Pembayaran Gerai",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = storeName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlueDark
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PrimaryBlueLight)
                    .border(1.dp, PrimaryBlue.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (paymentCode.isNotBlank()) paymentCode else "-",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )

                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Kode Pembayaran", paymentCode))
                            Toast.makeText(context, "Kode pembayaran berhasil disalin!", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Salin",
                            tint = PrimaryBlue
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Tunjukkan kode ini kepada kasir minimarket dan bayar sesuai total tagihan.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}
